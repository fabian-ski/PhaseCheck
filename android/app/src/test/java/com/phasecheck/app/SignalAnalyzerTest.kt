package com.phasecheck.app

import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.OverallVerdict
import com.phasecheck.app.audio.PolarityVerdict
import com.phasecheck.app.audio.SignalAnalyzer
import com.phasecheck.app.audio.TestMode
import com.phasecheck.app.audio.TestSignals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

class SignalAnalyzerTest {

    private fun toStereoFloat(interleaved: ShortArray): Pair<FloatArray, FloatArray> {
        val frames = interleaved.size / 2
        val l = FloatArray(frames)
        val r = FloatArray(frames)
        for (i in 0 until frames) {
            l[i] = interleaved[i * 2] / 32767f
            r[i] = interleaved[i * 2 + 1] / 32767f
        }
        return l to r
    }

    /**
     * Simulates a living room recording with arbitrary Bluetooth/HDMI latency,
     * optional polarity flip on Right speaker, optional chain-wide inversion,
     * optional L/R cable swap, optional slight acoustic delay, and ambient noise.
     */
    private fun simulateRoom(
        seq: TestSignals.StereoSequence,
        latencyMs: Double = 240.0,
        gainL: Float = 0.45f,
        gainR: Float = 0.45f,
        invertRight: Boolean = false,
        invertBothChain: Boolean = false,
        swapLR: Boolean = false,
        rightDelaySamples: Int = 6, // ~4 cm off-center
        noiseAmp: Float = 0.004f,
        reflectionGain: Float = 0.22f,
        reflectionDelaySamples: Int = 180 // ~1.3 m wall bounce
    ): FloatArray {
        val (rawL, rawR) = toStereoFloat(seq.interleavedPcm)
        val chL = if (swapLR) rawR else rawL
        val chR = if (swapLR) rawL else rawR

        val lat = (latencyMs * 0.001 * TestSignals.SAMPLE_RATE).roundToInt()
        val total = lat + seq.totalFrames + reflectionDelaySamples + rightDelaySamples + 4800
        val out = FloatArray(total)
        val rng = Random(1234)

        val signL = if (invertBothChain) -1f else 1f
        val signR = (if (invertBothChain) -1f else 1f) * (if (invertRight) -1f else 1f)

        for (i in 0 until seq.totalFrames) {
            val lSample = chL[i] * gainL * signL
            val rSample = chR[i] * gainR * signR
            val dstL = lat + i
            val dstR = lat + i + rightDelaySamples
            out[dstL] += lSample
            out[dstR] += rSample
            // Early wall reflection
            out[dstL + reflectionDelaySamples] += lSample * reflectionGain
            out[dstR + reflectionDelaySamples + 24] += rSample * reflectionGain * 0.85f
        }

        if (noiseAmp > 0f) {
            for (i in out.indices) {
                out[i] += (rng.nextFloat() * 2f - 1f) * noiseAmp
            }
        }
        return out
    }

    @Test
    fun pulseIsDcBalancedAndAsymmetric() {
        val p = TestSignals.pulseTemplate
        val avg = p.average()
        val peakPos = p.maxOrNull() ?: 0f
        val peakNeg = p.minOrNull() ?: 0f
        assertTrue("Expected near-zero DC offset, got $avg", abs(avg) < 1e-4)
        assertTrue("Expected ~4:1 positive peak asymmetry, got ${peakPos / abs(peakNeg)}", peakPos / abs(peakNeg) > 3.8f)
    }

    @Test
    fun markerDetectionHandlesBluetoothLatency() {
        val seq = TestSignals.buildFullSequence()
        val room = simulateRoom(seq, latencyMs = 310.0)
        val latSamples = (0.310 * TestSignals.SAMPLE_RATE).roundToInt()

        val lMatch = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.LEFT)
        val rMatch = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.RIGHT, startSample = (lMatch?.sampleIndex ?: 0) + 48000)
        val pMatch = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.PHASE, startSample = (rMatch?.sampleIndex ?: 0) + 48000)

        assertNotNull(lMatch)
        assertNotNull(rMatch)
        assertNotNull(pMatch)

        // Accurate within 2 ms (96 samples) even with reflection + noise + 310 ms latency
        assertTrue("Left marker off by ${abs(lMatch!!.sampleIndex - (latSamples + seq.leftMarkerSample))}",
            abs(lMatch.sampleIndex - (latSamples + seq.leftMarkerSample)) < 96)
        assertTrue("Right marker off by ${abs(rMatch!!.sampleIndex - (latSamples + seq.rightMarkerSample))}",
            abs(rMatch.sampleIndex - (latSamples + seq.rightMarkerSample)) < 96)
        assertTrue("Phase marker off by ${abs(pMatch!!.sampleIndex - (latSamples + seq.phaseMarkerSample))}",
            abs(pMatch.sampleIndex - (latSamples + seq.phaseMarkerSample)) < 96)
    }

    @Test
    fun fullCheckPassesNormalWiringEvenIfChainInvertsPolarity() {
        val seq = TestSignals.buildFullSequence()
        // Phone mic + amplifier globally invert polarity — wiring itself IS correct!
        val room = simulateRoom(seq, invertRight = false, invertBothChain = true, latencyMs = 220.0)

        val l = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.LEFT)!!
        val r = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.RIGHT, startSample = l.sampleIndex + 96000)!!
        val p = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.PHASE, startSample = r.sampleIndex + 96000)!!

        val report = SignalAnalyzer.analyzeFullRecording(
            room, TestMode.DIRECT, l.sampleIndex, r.sampleIndex, p.sampleIndex, ChannelConfirm.MATCHED
        )
        assertEquals(OverallVerdict.PASS, report.overallVerdict)
        assertEquals(PolarityVerdict.IN_PHASE, report.phaseSumVerdict)
        assertTrue("Expected strongly positive phase delta, got ${report.combinedPhaseDeltaDb}", report.combinedPhaseDeltaDb > 6f)
        assertEquals(PolarityVerdict.IN_PHASE, report.pulsePolarity?.verdict)
    }

    @Test
    fun fullCheckDetectsSwappedPolarity() {
        val seq = TestSignals.buildFullSequence()
        val room = simulateRoom(seq, invertRight = true, latencyMs = 180.0)

        val l = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.LEFT)!!
        // Right speaker is disconnected, so right-only marker is silent — mirror TestRunner fallback offset
        val rIdx = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.RIGHT, startSample = l.sampleIndex + 96000)?.sampleIndex
            ?: (l.sampleIndex + (seq.rightMarkerSample - seq.leftMarkerSample))
        val p = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.PHASE, startSample = rIdx + 96000)!!

        val report = SignalAnalyzer.analyzeFullRecording(
            room, TestMode.DIRECT, l.sampleIndex, rIdx, p.sampleIndex
        )
        assertEquals(OverallVerdict.POLARITY_SWAPPED, report.overallVerdict)
        assertEquals(PolarityVerdict.OUT_OF_PHASE, report.phaseSumVerdict)
        assertTrue("Expected strongly negative phase delta, got ${report.combinedPhaseDeltaDb}", report.combinedPhaseDeltaDb < -6f)
        assertEquals(PolarityVerdict.OUT_OF_PHASE, report.pulsePolarity?.verdict)
    }

    @Test
    fun fullCheckDetectsDisconnectedSpeaker() {
        val seq = TestSignals.buildFullSequence()
        val room = simulateRoom(seq, gainR = 0.0f)

        val l = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.LEFT)!!
        // Right speaker is disconnected, so right-only marker is silent — mirror TestRunner fallback offset
        val rIdx = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.RIGHT, startSample = l.sampleIndex + 96000)?.sampleIndex
            ?: (l.sampleIndex + (seq.rightMarkerSample - seq.leftMarkerSample))
        val p = SignalAnalyzer.findMarker(room, SignalAnalyzer.MarkerKind.PHASE, startSample = rIdx + 96000)!!

        val report = SignalAnalyzer.analyzeFullRecording(
            room, TestMode.DIRECT, l.sampleIndex, rIdx, p.sampleIndex
        )
        assertEquals(OverallVerdict.SPEAKER_MISSING, report.overallVerdict)
        assertTrue(report.leftPresent)
        assertTrue(!report.rightPresent)
    }

    @Test
    fun closeMicDetectsSwapAndInvertedPolarityAutomatically() {
        val seq = TestSignals.buildCloseMicSinglePassSequence()
        // Correctly placed & wired
        val atLeftOk = simulateRoom(seq, gainL = 0.70f, gainR = 0.14f, invertRight = false, reflectionGain = 0.06f)
        val atRightOk = simulateRoom(seq, gainL = 0.14f, gainR = 0.70f, invertRight = false, reflectionGain = 0.06f)

        val l1 = SignalAnalyzer.findMarker(atLeftOk, SignalAnalyzer.MarkerKind.LEFT)!!
        val r1 = SignalAnalyzer.findMarker(atLeftOk, SignalAnalyzer.MarkerKind.RIGHT, startSample = l1.sampleIndex + 48000)!!
        val l2 = SignalAnalyzer.findMarker(atRightOk, SignalAnalyzer.MarkerKind.LEFT)!!
        val r2 = SignalAnalyzer.findMarker(atRightOk, SignalAnalyzer.MarkerKind.RIGHT, startSample = l2.sampleIndex + 48000)!!

        val okReport = SignalAnalyzer.analyzeCloseMicTwoStep(
            atLeftOk, l1.sampleIndex, r1.sampleIndex,
            atRightOk, l2.sampleIndex, r2.sampleIndex
        )
        assertEquals(OverallVerdict.PASS, okReport.overallVerdict)
        assertEquals(false, okReport.channelsSwapped)
        assertEquals(PolarityVerdict.IN_PHASE, okReport.pulsePolarity.verdict)

        // Swapped L/R cables!
        val atLeftSwapped = simulateRoom(seq, gainL = 0.70f, gainR = 0.14f, swapLR = true, reflectionGain = 0.06f)
        val atRightSwapped = simulateRoom(seq, gainL = 0.14f, gainR = 0.70f, swapLR = true, reflectionGain = 0.06f)
        val ls1 = SignalAnalyzer.findMarker(atLeftSwapped, SignalAnalyzer.MarkerKind.LEFT)!!
        val rs1 = SignalAnalyzer.findMarker(atLeftSwapped, SignalAnalyzer.MarkerKind.RIGHT, startSample = ls1.sampleIndex + 48000)!!
        val ls2 = SignalAnalyzer.findMarker(atRightSwapped, SignalAnalyzer.MarkerKind.LEFT)!!
        val rs2 = SignalAnalyzer.findMarker(atRightSwapped, SignalAnalyzer.MarkerKind.RIGHT, startSample = ls2.sampleIndex + 48000)!!

        val swapReport = SignalAnalyzer.analyzeCloseMicTwoStep(
            atLeftSwapped, ls1.sampleIndex, rs1.sampleIndex,
            atRightSwapped, ls2.sampleIndex, rs2.sampleIndex
        )
        assertEquals(OverallVerdict.CHANNELS_SWAPPED, swapReport.overallVerdict)
        assertEquals(true, swapReport.channelsSwapped)

        // Inverted polarity only!
        val atLeftInv = simulateRoom(seq, gainL = 0.70f, gainR = 0.14f, invertRight = true, reflectionGain = 0.06f)
        val atRightInv = simulateRoom(seq, gainL = 0.14f, gainR = 0.70f, invertRight = true, reflectionGain = 0.06f)
        val li1 = SignalAnalyzer.findMarker(atLeftInv, SignalAnalyzer.MarkerKind.LEFT)!!
        val ri1 = SignalAnalyzer.findMarker(atLeftInv, SignalAnalyzer.MarkerKind.RIGHT, startSample = li1.sampleIndex + 48000)!!
        val li2 = SignalAnalyzer.findMarker(atRightInv, SignalAnalyzer.MarkerKind.LEFT)!!
        val ri2 = SignalAnalyzer.findMarker(atRightInv, SignalAnalyzer.MarkerKind.RIGHT, startSample = li2.sampleIndex + 48000)!!

        val invReport = SignalAnalyzer.analyzeCloseMicTwoStep(
            atLeftInv, li1.sampleIndex, ri1.sampleIndex,
            atRightInv, li2.sampleIndex, ri2.sampleIndex
        )
        assertEquals(OverallVerdict.POLARITY_SWAPPED, invReport.overallVerdict)
        assertEquals(false, invReport.channelsSwapped)
        assertEquals(PolarityVerdict.OUT_OF_PHASE, invReport.pulsePolarity.verdict)
    }

    @Test
    fun generatedWavFileMatchesKotlinAnalyzerEndToEnd() {
        val wavFile = File("src/main/res/raw/stereo_check_full.wav")
        assertTrue("Bundled WAV missing at ${wavFile.absolutePath}", wavFile.exists())
        val bytes = wavFile.readBytes()
        val dataStart = 44 // standard PCM header
        val frames = (bytes.size - dataStart) / 4
        val bb = ByteBuffer.wrap(bytes, dataStart, frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        val monoInPhase = FloatArray(frames)
        val monoSwappedPolarity = FloatArray(frames)
        for (i in 0 until frames) {
            val l = bb.short / 32767f
            val r = bb.short / 32767f
            monoInPhase[i] = 0.5f * (l + r)
            monoSwappedPolarity[i] = 0.5f * (l - r)
        }

        val lOk = SignalAnalyzer.findMarker(monoInPhase, SignalAnalyzer.MarkerKind.LEFT)!!
        val rOk = SignalAnalyzer.findMarker(monoInPhase, SignalAnalyzer.MarkerKind.RIGHT, startSample = lOk.sampleIndex + 96000)!!
        val pOk = SignalAnalyzer.findMarker(monoInPhase, SignalAnalyzer.MarkerKind.PHASE, startSample = rOk.sampleIndex + 96000)!!
        val okReport = SignalAnalyzer.analyzeFullRecording(monoInPhase, TestMode.TV_LISTEN, lOk.sampleIndex, rOk.sampleIndex, pOk.sampleIndex)
        assertEquals(OverallVerdict.PASS, okReport.overallVerdict)

        val lBad = SignalAnalyzer.findMarker(monoSwappedPolarity, SignalAnalyzer.MarkerKind.LEFT)!!
        val rBad = SignalAnalyzer.findMarker(monoSwappedPolarity, SignalAnalyzer.MarkerKind.RIGHT, startSample = lBad.sampleIndex + 96000)!!
        val pBad = SignalAnalyzer.findMarker(monoSwappedPolarity, SignalAnalyzer.MarkerKind.PHASE, startSample = rBad.sampleIndex + 96000)!!
        val badReport = SignalAnalyzer.analyzeFullRecording(monoSwappedPolarity, TestMode.TV_LISTEN, lBad.sampleIndex, rBad.sampleIndex, pBad.sampleIndex)
        assertEquals(OverallVerdict.POLARITY_SWAPPED, badReport.overallVerdict)
    }

    /** Simple 1st-order RC high-pass filter simulating speaker port + Samsung VOICE_RECOGNITION DSP. */
    private fun applyHighPass(samples: FloatArray, cutoffHz: Double): FloatArray {
        val dt = 1.0 / TestSignals.SAMPLE_RATE
        val rc = 1.0 / (2.0 * Math.PI * cutoffHz)
        val alpha = rc / (rc + dt)
        val out = FloatArray(samples.size)
        var prevX = 0.0
        var prevY = 0.0
        for (i in samples.indices) {
            val x = samples[i].toDouble()
            val y = alpha * (prevY + x - prevX)
            prevX = x
            prevY = y
            out[i] = y.toFloat()
        }
        return out
    }

    @Test
    fun closeMicSurvivesHeavyHighPassPhaseRotationAndBluetoothLatency() {
        val seq = TestSignals.buildCloseMicSinglePassSequence()
        // Cascaded 2x 160 Hz high-pass dramatically warps asymmetric pulse shape & phase
        fun distort(buf: FloatArray): FloatArray = applyHighPass(applyHighPass(buf, 160.0), 160.0)

        // Normal wiring, 340 ms Bluetooth latency, heavy noise & room bounce
        val atLeft = distort(simulateRoom(seq, latencyMs = 340.0, gainL = 0.65f, gainR = 0.12f, invertRight = false, reflectionGain = 0.18f, noiseAmp = 0.012f))
        val atRight = distort(simulateRoom(seq, latencyMs = 365.0, gainL = 0.12f, gainR = 0.65f, invertRight = false, reflectionGain = 0.18f, noiseAmp = 0.012f))

        val l1 = SignalAnalyzer.findMarker(atLeft, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.18f)!!
        val r1 = SignalAnalyzer.findMarker(atLeft, SignalAnalyzer.MarkerKind.RIGHT, startSample = l1.sampleIndex + 48000, minScore = 0.18f)?.sampleIndex
            ?: (l1.sampleIndex + (seq.rightMarkerSample - seq.leftMarkerSample))
        val l2 = SignalAnalyzer.findMarker(atRight, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.18f)?.sampleIndex
            ?: (SignalAnalyzer.findMarker(atRight, SignalAnalyzer.MarkerKind.RIGHT, minScore = 0.18f)!!.sampleIndex - (seq.rightMarkerSample - seq.leftMarkerSample))
        val r2 = SignalAnalyzer.findMarker(atRight, SignalAnalyzer.MarkerKind.RIGHT, startSample = l2 + 48000, minScore = 0.18f)!!.sampleIndex

        val okReport = SignalAnalyzer.analyzeCloseMicTwoStep(atLeft, l1.sampleIndex, r1, atRight, l2, r2)
        assertEquals("Expected PASS under phase rotation + BT latency, got ${okReport.overallVerdict} (${okReport.summary})", OverallVerdict.PASS, okReport.overallVerdict)
        assertEquals(false, okReport.channelsSwapped)
        assertEquals(PolarityVerdict.IN_PHASE, okReport.pulsePolarity.verdict)

        // Inverted polarity under same harsh high-pass + Bluetooth latency
        val atLeftInv = distort(simulateRoom(seq, latencyMs = 340.0, gainL = 0.65f, gainR = 0.12f, invertRight = true, reflectionGain = 0.18f, noiseAmp = 0.012f))
        val atRightInv = distort(simulateRoom(seq, latencyMs = 365.0, gainL = 0.12f, gainR = 0.65f, invertRight = true, reflectionGain = 0.18f, noiseAmp = 0.012f))
        val li1 = SignalAnalyzer.findMarker(atLeftInv, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.18f)!!
        val ri1 = SignalAnalyzer.findMarker(atLeftInv, SignalAnalyzer.MarkerKind.RIGHT, startSample = li1.sampleIndex + 48000, minScore = 0.18f)?.sampleIndex
            ?: (li1.sampleIndex + (seq.rightMarkerSample - seq.leftMarkerSample))
        val ri2 = SignalAnalyzer.findMarker(atRightInv, SignalAnalyzer.MarkerKind.RIGHT, minScore = 0.18f)!!.sampleIndex
        val li2 = SignalAnalyzer.findMarker(atRightInv, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.18f)?.sampleIndex
            ?: (ri2 - (seq.rightMarkerSample - seq.leftMarkerSample))

        val invReport = SignalAnalyzer.analyzeCloseMicTwoStep(atLeftInv, li1.sampleIndex, ri1, atRightInv, li2, ri2)
        assertEquals("Expected POLARITY_SWAPPED, got ${invReport.overallVerdict} (${invReport.summary})", OverallVerdict.POLARITY_SWAPPED, invReport.overallVerdict)
        assertEquals(false, invReport.channelsSwapped)
        assertEquals(PolarityVerdict.OUT_OF_PHASE, invReport.pulsePolarity.verdict)
    }

    @Test
    fun threeSpeakerCloseMicDetectsMatchingAndFlippedCenterEvenAcrossDifferentSpeakerLine() {
        val lrSeq = TestSignals.buildCloseMicSinglePassSequence()
        val cSeq = TestSignals.buildCenterSinglePassSequence()

        // Main L/R roll off gently at ~120 Hz; compact Center cabinet rolls off higher (~180 Hz)
        val atLeft = applyHighPass(simulateRoom(lrSeq, latencyMs = 310.0, gainL = 0.65f, gainR = 0.12f, reflectionGain = 0.14f, noiseAmp = 0.008f), 120.0)
        val atRight = applyHighPass(simulateRoom(lrSeq, latencyMs = 335.0, gainL = 0.12f, gainR = 0.65f, reflectionGain = 0.14f, noiseAmp = 0.008f), 120.0)

        val l1 = SignalAnalyzer.findMarker(atLeft, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.18f)!!
        val r1 = SignalAnalyzer.findMarker(atLeft, SignalAnalyzer.MarkerKind.RIGHT, startSample = l1.sampleIndex + 48000, minScore = 0.18f)?.sampleIndex
            ?: (l1.sampleIndex + (lrSeq.rightMarkerSample - lrSeq.leftMarkerSample))
        val r2 = SignalAnalyzer.findMarker(atRight, SignalAnalyzer.MarkerKind.RIGHT, minScore = 0.18f)!!
        val l2 = SignalAnalyzer.findMarker(atRight, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.18f)?.sampleIndex
            ?: (r2.sampleIndex - (lrSeq.rightMarkerSample - lrSeq.leftMarkerSample))

        // Normal Center (+)
        val atCenterOk = applyHighPass(simulateRoom(cSeq, latencyMs = 350.0, gainL = 0.35f, gainR = 0.35f, invertBothChain = false, reflectionGain = 0.14f, noiseAmp = 0.008f), 180.0)
        val cOkIdx = SignalAnalyzer.findMarker(atCenterOk, SignalAnalyzer.MarkerKind.PHASE, minScore = 0.16f)!!.sampleIndex
        val okReport = SignalAnalyzer.analyzeCloseMicThreeSpeaker(atLeft, l1.sampleIndex, r1, atRight, l2, r2.sampleIndex, atCenterOk, cOkIdx)
        assertEquals("Expected PASS for L+/R+/C+, got ${okReport.overallVerdict} (${okReport.summary})", OverallVerdict.PASS, okReport.overallVerdict)
        assertEquals(PolarityVerdict.IN_PHASE, okReport.centerResult?.verdict)

        // Flipped Center (−)
        val atCenterInv = applyHighPass(simulateRoom(cSeq, latencyMs = 350.0, gainL = 0.35f, gainR = 0.35f, invertBothChain = true, reflectionGain = 0.14f, noiseAmp = 0.008f), 180.0)
        val cInvIdx = SignalAnalyzer.findMarker(atCenterInv, SignalAnalyzer.MarkerKind.PHASE, minScore = 0.16f)!!.sampleIndex
        val invReport = SignalAnalyzer.analyzeCloseMicThreeSpeaker(atLeft, l1.sampleIndex, r1, atRight, l2, r2.sampleIndex, atCenterInv, cInvIdx)
        assertEquals("Expected POLARITY_SWAPPED for L+/R+/C-, got ${invReport.overallVerdict} (${invReport.summary})", OverallVerdict.POLARITY_SWAPPED, invReport.overallVerdict)
        assertEquals(PolarityVerdict.OUT_OF_PHASE, invReport.centerResult?.verdict)
        assertTrue("Expected Center mentioned in headline: ${invReport.headline}", invReport.headline.contains("Center", ignoreCase = true))
    }
}
