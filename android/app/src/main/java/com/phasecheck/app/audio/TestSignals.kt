package com.phasecheck.app.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sample-accurate Kotlin mirror of audio/generate_test_audio.py.
 * All audio runs at 48,000 Hz stereo PCM so direct phone playback,
 * close-mic checks, and TV/WAV/MP4 sync-listening share one protocol.
 */
object TestSignals {
    const val SAMPLE_RATE = 48_000

    // Asymmetric DC-balanced pulse parameters (4:1 peak asymmetry, ~80-650 Hz)
    const val PULSE_POS_MS = 2.0
    const val PULSE_NEG_MS = 8.0
    const val PULSE_PRE_PAD_MS = 2.0
    const val PULSE_POST_PAD_MS = 4.0
    const val PULSE_AMPLITUDE = 0.80f

    // Orthogonal chirp markers (seconds)
    const val MARKER_DURATION_S = 0.18
    const val MARKER_GAP_AFTER_S = 0.45
    const val MARKER_OFFSET_TO_PAYLOAD_S = MARKER_DURATION_S + MARKER_GAP_AFTER_S // 0.63 s

    const val LEFT_MARKER_F0 = 1500.0
    const val LEFT_MARKER_F1 = 2800.0
    const val RIGHT_MARKER_F0 = 2800.0
    const val RIGHT_MARKER_F1 = 1500.0
    const val PHASE_MARKER_F0 = 3000.0
    const val PHASE_MARKER_F1 = 4500.0

    // Full-check relative timings from start of each marker
    const val FULL_PULSE_COUNT = 5
    const val FULL_PULSE_PERIOD_S = 0.55
    const val FULL_PRESENCE_OFFSET_S = MARKER_OFFSET_TO_PAYLOAD_S + FULL_PULSE_COUNT * FULL_PULSE_PERIOD_S + 0.20 // 3.58 s
    const val FULL_PRESENCE_DURATION_S = 0.90
    const val FULL_STEP_TAIL_S = 0.75

    // Phase-band check timings from start of marker_phase
    const val PHASE_BURST_DURATION_S = 0.85
    const val PHASE_IN_OUT_GAP_S = 0.30
    const val PHASE_BETWEEN_BANDS_GAP_S = 0.45

    data class PhaseBandSpec(val name: String, val fLow: Double, val fHigh: Double, val seed: Int)

    val PHASE_BANDS = listOf(
        PhaseBandSpec("Low (100–155 Hz)", 100.0, 155.0, 201),
        PhaseBandSpec("Mid (160–240 Hz)", 160.0, 240.0, 202),
        PhaseBandSpec("Upper (250–360 Hz)", 250.0, 360.0, 203),
    )

    // Close-mic relative timings from start of each marker
    const val CLOSE_PULSE_COUNT = 7
    const val CLOSE_PULSE_PERIOD_S = 0.50

    /** Precomputed templates */
    val pulseTemplate: FloatArray by lazy { generateAsymmetricPulse() }
    val leftMarker: FloatArray by lazy { generateChirp(LEFT_MARKER_F0, LEFT_MARKER_F1, MARKER_DURATION_S, 0.45f) }
    val rightMarker: FloatArray by lazy { generateChirp(RIGHT_MARKER_F0, RIGHT_MARKER_F1, MARKER_DURATION_S, 0.45f) }
    val phaseMarker: FloatArray by lazy { generateChirp(PHASE_MARKER_F0, PHASE_MARKER_F1, MARKER_DURATION_S, 0.45f) }

    data class StereoSequence(
        val interleavedPcm: ShortArray,
        val leftMarkerSample: Int,
        val rightMarkerSample: Int,
        val phaseMarkerSample: Int,
        val totalFrames: Int
    )

    fun fadeEnvelope(n: Int, total: Int, fadeSamples: Int): Float {
        if (fadeSamples <= 0) return 1f
        if (n < fadeSamples) {
            return (0.5 * (1.0 - cos(PI * n / fadeSamples))).toFloat()
        }
        if (n >= total - fadeSamples) {
            val rem = total - 1 - n
            return (0.5 * (1.0 - cos(PI * rem / fadeSamples))).toFloat()
        }
        return 1f
    }

    fun generateChirp(fStart: Double, fEnd: Double, durationS: Double, amplitude: Float): FloatArray {
        val nSamples = (durationS * SAMPLE_RATE).roundToInt()
        val fade = minOf((0.010 * SAMPLE_RATE).toInt(), nSamples / 4)
        val out = FloatArray(nSamples)
        for (n in 0 until nSamples) {
            val t = n.toDouble() / SAMPLE_RATE
            val phase = 2.0 * PI * (fStart * t + 0.5 * (fEnd - fStart) * (t * t) / durationS)
            out[n] = amplitude * fadeEnvelope(n, nSamples, fade) * sin(phase).toFloat()
        }
        return out
    }

    fun generateTone(freq: Double, durationS: Double, amplitude: Float, fadeMs: Double = 25.0): FloatArray {
        val nSamples = (durationS * SAMPLE_RATE).roundToInt()
        val fade = minOf((fadeMs * 0.001 * SAMPLE_RATE).toInt(), nSamples / 4)
        val out = FloatArray(nSamples)
        for (n in 0 until nSamples) {
            val t = n.toDouble() / SAMPLE_RATE
            out[n] = amplitude * fadeEnvelope(n, nSamples, fade) * sin(2.0 * PI * freq * t).toFloat()
        }
        return out
    }

    fun generateAsymmetricPulse(
        tPosMs: Double = PULSE_POS_MS,
        tNegMs: Double = PULSE_NEG_MS,
        amplitude: Float = PULSE_AMPLITUDE,
        prePadMs: Double = PULSE_PRE_PAD_MS,
        postPadMs: Double = PULSE_POST_PAD_MS
    ): FloatArray {
        val nPos = (tPosMs * 0.001 * SAMPLE_RATE).roundToInt()
        val nNeg = (tNegMs * 0.001 * SAMPLE_RATE).roundToInt()
        val nPre = (prePadMs * 0.001 * SAMPLE_RATE).toInt()
        val nPost = (postPadMs * 0.001 * SAMPLE_RATE).toInt()
        val out = FloatArray(nPre + nPos + nNeg + nPost)

        var posSum = 0.0
        for (i in 0 until nPos) {
            val v = amplitude * sin(PI * (i + 0.5) / nPos)
            out[nPre + i] = v.toFloat()
            posSum += v
        }

        val negShape = DoubleArray(nNeg) { i -> sin(PI * (i + 0.5) / nNeg) }
        val negSum = negShape.sum()
        val scale = posSum / negSum
        for (i in 0 until nNeg) {
            out[nPre + nPos + i] = (-scale * negShape[i]).toFloat()
        }
        return out
    }

    fun generateMultiSineBand(
        fLow: Double,
        fHigh: Double,
        durationS: Double,
        amplitude: Float,
        numComponents: Int = 9,
        seed: Int = 42,
        fadeMs: Double = 55.0
    ): FloatArray {
        val rng = Random(seed)
        val freqs = DoubleArray(numComponents) { i ->
            fLow + (fHigh - fLow) * i / maxOf(1, numComponents - 1)
        }
        val phases = DoubleArray(numComponents) { i ->
            -(PI * i * (i + 1)) / numComponents + (rng.nextDouble() * 0.30 - 0.15)
        }
        val nSamples = (durationS * SAMPLE_RATE).roundToInt()
        val raw = DoubleArray(nSamples)
        for (k in 0 until numComponents) {
            val w = 2.0 * PI * freqs[k] / SAMPLE_RATE
            val ph = phases[k]
            for (n in 0 until nSamples) {
                raw[n] += sin(w * n + ph)
            }
        }
        val peak = raw.maxOfOrNull { abs(it) }?.takeIf { it > 0.0 } ?: 1.0
        val fade = minOf((fadeMs * 0.001 * SAMPLE_RATE).toInt(), nSamples / 4)
        return FloatArray(nSamples) { n ->
            amplitude * (raw[n] / peak).toFloat() * fadeEnvelope(n, nSamples, fade)
        }
    }

    fun generateBandNoise(
        fLow: Double,
        fHigh: Double,
        durationS: Double,
        amplitude: Float,
        seed: Int = 101,
        fadeMs: Double = 40.0
    ): FloatArray {
        val rng = Random(seed)
        val numComponents = 48
        val logLo = ln(fLow)
        val logHi = ln(fHigh)
        val freqs = DoubleArray(numComponents) { i ->
            exp(logLo + (logHi - logLo) * i / (numComponents - 1))
        }
        val phases = DoubleArray(numComponents) { rng.nextDouble() * 2.0 * PI }
        val nSamples = (durationS * SAMPLE_RATE).roundToInt()
        val raw = DoubleArray(nSamples)
        for (k in 0 until numComponents) {
            val w = 2.0 * PI * freqs[k] / SAMPLE_RATE
            val ph = phases[k]
            for (n in 0 until nSamples) {
                raw[n] += sin(w * n + ph)
            }
        }
        val peak = raw.maxOfOrNull { abs(it) }?.takeIf { it > 0.0 } ?: 1.0
        val fade = minOf((fadeMs * 0.001 * SAMPLE_RATE).toInt(), nSamples / 4)
        return FloatArray(nSamples) { n ->
            amplitude * (raw[n] / peak).toFloat() * fadeEnvelope(n, nSamples, fade)
        }
    }

    fun toStereoShort(left: FloatArray, right: FloatArray): ShortArray {
        val n = minOf(left.size, right.size)
        val out = ShortArray(n * 2)
        for (i in 0 until n) {
            val li = (left[i].coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
            val ri = (right[i].coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
            out[i * 2] = li
            out[i * 2 + 1] = ri
        }
        return out
    }

    /** Builds the complete ~22.9 s stereo test sequence identical to stereo_check_full.wav. */
    fun buildFullSequence(): StereoSequence {
        val left = ArrayList<Float>(SAMPLE_RATE * 24)
        val right = ArrayList<Float>(SAMPLE_RATE * 24)

        fun addSilence(sec: Double) {
            val n = (sec * SAMPLE_RATE).roundToInt()
            repeat(n) {
                left.add(0f)
                right.add(0f)
            }
        }

        fun addBoth(samples: FloatArray, polarityR: Float = 1f) {
            for (s in samples) {
                left.add(s)
                right.add(s * polarityR)
            }
        }

        fun addLeft(samples: FloatArray) {
            for (s in samples) {
                left.add(s)
                right.add(0f)
            }
        }

        fun addRight(samples: FloatArray) {
            for (s in samples) {
                left.add(0f)
                right.add(s)
            }
        }

        val pulse = pulseTemplate
        val pulseGap = FULL_PULSE_PERIOD_S - pulse.size.toDouble() / SAMPLE_RATE
        val fullNoise = generateBandNoise(200.0, 4200.0, FULL_PRESENCE_DURATION_S, 0.45f, seed = 101)

        // Intro + wake-up tone (gives Bluetooth / HDMI / AV receiver time to open cleanly)
        addSilence(1.50)
        addBoth(generateTone(440.0, 0.35, 0.16f, fadeMs = 40.0))
        addSilence(0.85)

        // Step 1: Left (marker on LEFT only so dead-center inverted polarity never cancels it!)
        val leftMarkerStart = left.size
        addLeft(leftMarker)
        addSilence(MARKER_GAP_AFTER_S)
        repeat(FULL_PULSE_COUNT) {
            addLeft(pulse)
            addSilence(pulseGap)
        }
        addSilence(0.20)
        addLeft(fullNoise)
        addSilence(FULL_STEP_TAIL_S)

        // Step 2: Right (marker on RIGHT only)
        val rightMarkerStart = left.size
        addRight(rightMarker)
        addSilence(MARKER_GAP_AFTER_S)
        repeat(FULL_PULSE_COUNT) {
            addRight(pulse)
            addSilence(pulseGap)
        }
        addSilence(0.20)
        addRight(fullNoise)
        addSilence(FULL_STEP_TAIL_S)

        // Step 3: 3-band In-Phase vs Out-of-Phase check (marker on LEFT only)
        val phaseMarkerStart = left.size
        addLeft(phaseMarker)
        addSilence(MARKER_GAP_AFTER_S)
        for (band in PHASE_BANDS) {
            val sig = generateMultiSineBand(
                band.fLow, band.fHigh, PHASE_BURST_DURATION_S, amplitude = 0.42f, numComponents = 9, seed = band.seed
            )
            addBoth(sig, polarityR = 1f)
            addSilence(PHASE_IN_OUT_GAP_S)
            addBoth(sig, polarityR = -1f)
            addSilence(PHASE_BETWEEN_BANDS_GAP_S)
        }

        // Gentle completion chime
        addBoth(generateTone(523.25, 0.16, 0.18f, fadeMs = 20.0))
        addSilence(0.05)
        addBoth(generateTone(659.25, 0.16, 0.18f, fadeMs = 20.0))
        addSilence(0.05)
        addBoth(generateTone(783.99, 0.30, 0.18f, fadeMs = 25.0))
        addSilence(0.60)

        val lArr = left.toFloatArray()
        val rArr = right.toFloatArray()
        return StereoSequence(
            interleavedPcm = toStereoShort(lArr, rArr),
            leftMarkerSample = leftMarkerStart,
            rightMarkerSample = rightMarkerStart,
            phaseMarkerSample = phaseMarkerStart,
            totalFrames = lArr.size
        )
    }

    /** Builds a short single-position burst sequence for close-mic check (plays L then R). */
    fun buildCloseMicSinglePassSequence(): StereoSequence {
        val left = ArrayList<Float>(SAMPLE_RATE * 11)
        val right = ArrayList<Float>(SAMPLE_RATE * 11)

        fun addSilence(sec: Double) {
            val n = (sec * SAMPLE_RATE).roundToInt()
            repeat(n) {
                left.add(0f)
                right.add(0f)
            }
        }

        fun addBoth(samples: FloatArray) {
            for (s in samples) {
                left.add(s)
                right.add(s)
            }
        }

        fun addLeft(samples: FloatArray) {
            for (s in samples) {
                left.add(s)
                right.add(0f)
            }
        }

        fun addRight(samples: FloatArray) {
            for (s in samples) {
                left.add(0f)
                right.add(s)
            }
        }

        val pulse = pulseTemplate
        val gap = CLOSE_PULSE_PERIOD_S - pulse.size.toDouble() / SAMPLE_RATE

        addSilence(0.75)
        addBoth(generateTone(440.0, 0.22, 0.12f, fadeMs = 25.0))
        addSilence(0.45)

        val leftMarkerStart = left.size
        addLeft(leftMarker)
        addSilence(MARKER_GAP_AFTER_S)
        repeat(CLOSE_PULSE_COUNT) {
            addLeft(pulse)
            addSilence(gap)
        }
        addSilence(0.60)

        val rightMarkerStart = left.size
        addRight(rightMarker)
        addSilence(MARKER_GAP_AFTER_S)
        repeat(CLOSE_PULSE_COUNT) {
            addRight(pulse)
            addSilence(gap)
        }
        addSilence(0.50)

        val lArr = left.toFloatArray()
        val rArr = right.toFloatArray()
        return StereoSequence(
            interleavedPcm = toStereoShort(lArr, rArr),
            leftMarkerSample = leftMarkerStart,
            rightMarkerSample = rightMarkerStart,
            phaseMarkerSample = -1,
            totalFrames = lArr.size
        )
    }

    /**
     * Builds a short mono in-phase pulse sequence for the Center speaker close-mic step.
     * Sent as L = R = +signal so Dolby Surround / Multi-Ch Stereo routes it to Center.
     */
    fun buildCenterSinglePassSequence(): StereoSequence {
        val mono = ArrayList<Float>(SAMPLE_RATE * 7)

        fun addSilence(sec: Double) {
            val n = (sec * SAMPLE_RATE).roundToInt()
            repeat(n) { mono.add(0f) }
        }

        fun addSamples(samples: FloatArray) {
            for (s in samples) mono.add(s)
        }

        val pulse = pulseTemplate
        val gap = CLOSE_PULSE_PERIOD_S - pulse.size.toDouble() / SAMPLE_RATE

        addSilence(0.75)
        addSamples(generateTone(440.0, 0.22, 0.12f, fadeMs = 25.0))
        addSilence(0.45)

        val centerMarkerStart = mono.size
        addSamples(phaseMarker)
        addSilence(MARKER_GAP_AFTER_S)
        repeat(CLOSE_PULSE_COUNT) {
            addSamples(pulse)
            addSilence(gap)
        }
        addSilence(0.50)

        val arr = mono.toFloatArray()
        return StereoSequence(
            interleavedPcm = toStereoShort(arr, arr),
            leftMarkerSample = -1,
            rightMarkerSample = -1,
            phaseMarkerSample = centerMarkerStart,
            totalFrames = arr.size
        )
    }

    /** Generates a looping stereo snippet for the Manual Tools screen. */
    fun buildManualTone(
        kind: ManualSignalKind,
        durationS: Double = 2.0,
        amplitude: Float = 0.35f
    ): ShortArray {
        val left: FloatArray
        val right: FloatArray
        when (kind) {
            ManualSignalKind.LEFT_TONE -> {
                val t = generateTone(440.0, durationS, amplitude, fadeMs = 20.0)
                left = t
                right = FloatArray(t.size)
            }
            ManualSignalKind.RIGHT_TONE -> {
                val t = generateTone(440.0, durationS, amplitude, fadeMs = 20.0)
                left = FloatArray(t.size)
                right = t
            }
            ManualSignalKind.BOTH_IN_PHASE -> {
                val t = generateMultiSineBand(100.0, 320.0, durationS, amplitude, numComponents = 10, seed = 77, fadeMs = 25.0)
                left = t
                right = t
            }
            ManualSignalKind.BOTH_OUT_OF_PHASE -> {
                val t = generateMultiSineBand(100.0, 320.0, durationS, amplitude, numComponents = 10, seed = 77, fadeMs = 25.0)
                left = t
                right = FloatArray(t.size) { -t[it] }
            }
            ManualSignalKind.LEFT_PINK -> {
                val n = generateBandNoise(120.0, 8000.0, durationS, amplitude, seed = 301, fadeMs = 25.0)
                left = n
                right = FloatArray(n.size)
            }
            ManualSignalKind.RIGHT_PINK -> {
                val n = generateBandNoise(120.0, 8000.0, durationS, amplitude, seed = 301, fadeMs = 25.0)
                left = FloatArray(n.size)
                right = n
            }
            ManualSignalKind.LEFT_PULSE -> {
                val p = pulseTemplate
                val period = (0.50 * SAMPLE_RATE).roundToInt()
                left = FloatArray(period)
                p.copyInto(left, destinationOffset = 0, startIndex = 0, endIndex = minOf(p.size, period))
                right = FloatArray(period)
            }
            ManualSignalKind.RIGHT_PULSE -> {
                val p = pulseTemplate
                val period = (0.50 * SAMPLE_RATE).roundToInt()
                left = FloatArray(period)
                right = FloatArray(period)
                p.copyInto(right, destinationOffset = 0, startIndex = 0, endIndex = minOf(p.size, period))
            }
            ManualSignalKind.CENTER_TONE -> {
                val t = generateTone(440.0, durationS, amplitude, fadeMs = 20.0)
                left = t
                right = t
            }
            ManualSignalKind.CENTER_PULSE -> {
                val p = pulseTemplate
                val period = (0.50 * SAMPLE_RATE).roundToInt()
                val mono = FloatArray(period)
                p.copyInto(mono, destinationOffset = 0, startIndex = 0, endIndex = minOf(p.size, period))
                left = mono
                right = mono
            }
        }
        return toStereoShort(left, right)
    }
}

enum class ManualSignalKind(val label: String, val subtitle: String) {
    LEFT_TONE("Left 440 Hz", "Confirm only left plays"),
    RIGHT_TONE("Right 440 Hz", "Confirm only right plays"),
    BOTH_IN_PHASE("In-phase bass", "Should sound full and centered"),
    BOTH_OUT_OF_PHASE("Out-of-phase bass", "Should sound thin and hollow"),
    LEFT_PINK("Left pink noise", "Check left woofer and tweeter"),
    RIGHT_PINK("Right pink noise", "Check right woofer and tweeter"),
    LEFT_PULSE("Left polarity pop", "Cone moves outward first if correct"),
    RIGHT_PULSE("Right polarity pop", "Cone moves outward first if correct"),
    CENTER_TONE("Center 440 Hz", "Set receiver to Dolby Surround"),
    CENTER_PULSE("Center polarity pop", "Dolby Surround — cone moves outward first"),
}
