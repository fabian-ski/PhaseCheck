package com.phasecheck.app.audio

import android.content.Context
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Orchestrates all acoustic test workflows:
 *  1) Direct Mode: plays full stereo sequence & records simultaneously, syncing via chirp markers
 *     (works across Bluetooth, HDMI, AUX, and Chromecast latency!).
 *  2) TV / External Listen Mode: passively monitors the mic, auto-locks onto each orthogonal
 *     marker chirp (left, right, phase) as the TV plays stereo_check_full.wav or stereo_check_tv.mp4.
 *  3) Close-Mic 2-Step Precision Mode: records L+R pulse pass at physical LEFT (~20 cm), then
 *     again at physical RIGHT (~20 cm), automatically detecting L/R swap + polarity.
 */
object TestRunner {
    private const val SR = TestSignals.SAMPLE_RATE
    private const val TAG = "PhaseCheck"

    private class GrowingFloatBuffer(initialCapacity: Int = SR * 28) {
        private var data = FloatArray(initialCapacity)
        var size: Int = 0
            private set

        fun appendShorts(shorts: ShortArray, count: Int) {
            ensureCapacity(size + count)
            for (i in 0 until count) {
                data[size + i] = shorts[i] / 32768f
            }
            size += count
        }

        private fun ensureCapacity(needed: Int) {
            if (needed <= data.size) return
            var next = data.size * 2
            while (next < needed) next *= 2
            data = data.copyOf(next)
        }

        fun tailWindow(maxSamples: Int): Pair<Int, FloatArray> {
            val start = (size - maxSamples).coerceAtLeast(0)
            return start to data.copyOfRange(start, size)
        }

        fun toFloatArray(): FloatArray = data.copyOf(size)
    }

    /**
     * Runs Direct Mode (plays from phone -> receiver while listening via mic).
     */
    suspend fun runDirectTest(
        context: Context,
        onStage: (TestStage, String, Float) -> Unit,
        onLive: (LiveMetrics) -> Unit
    ): FullTestReport = withContext(Dispatchers.IO) {
        val sequence = TestSignals.buildFullSequence()
        val track = AudioHardware.createStereoTrack(sequence.interleavedPcm, looping = false)
        val session = AudioHardware.openMic(context, bufferSeconds = 2)
        val usedUnprocessed = session.usedUnprocessed
        val capture = GrowingFloatBuffer(sequence.totalFrames + SR * 4)

        val totalSec = sequence.totalFrames.toFloat() / SR
        val maxRecordSamples = sequence.totalFrames + (SR * 3.0).roundToInt() // generous Bluetooth/HDMI tail

        val leftMarkerSec = sequence.leftMarkerSample.toFloat() / SR
        val rightMarkerSec = sequence.rightMarkerSample.toFloat() / SR
        val phaseMarkerSec = sequence.phaseMarkerSample.toFloat() / SR

        var lastStage = TestStage.IDLE
        fun emitStage(stage: TestStage, status: String, progress: Float) {
            if (stage != lastStage) lastStage = stage
            onStage(stage, status, progress.coerceIn(0f, 1f))
        }

        emitStage(TestStage.PLAYING_INTRO, "Waking up your receiver…", 0.02f)

        try {
            track.play()
            AudioHardware.streamMicChunks(session, chunkSamples = 2400) { shorts, count, metrics ->
                capture.appendShorts(shorts, count)
                onLive(metrics)

                val elapsed = capture.size.toFloat() / SR
                val progress = (elapsed / (totalSec + 1.2f)).coerceIn(0f, 0.96f)
                when {
                    elapsed < leftMarkerSec ->
                        emitStage(TestStage.PLAYING_INTRO, "Waking up your receiver…", progress)
                    elapsed < rightMarkerSec ->
                        emitStage(TestStage.CAPTURING_LEFT, "Testing LEFT speaker (5 pulses + burst)…", progress)
                    elapsed < phaseMarkerSec ->
                        emitStage(TestStage.CAPTURING_RIGHT, "Testing RIGHT speaker (5 pulses + burst)…", progress)
                    elapsed < totalSec ->
                        emitStage(TestStage.CAPTURING_PHASE, "Testing In-Phase vs Out-of-Phase bass…", progress)
                    else ->
                        emitStage(TestStage.ANALYZING, "Analyzing acoustic response…", 0.97f)
                }

                capture.size < maxRecordSamples
            }
        } finally {
            safeReleaseTrack(track)
        }

        onStage(TestStage.ANALYZING, "Locating sync markers & computing verdict…", 0.98f)
        val mono = capture.toFloatArray()

        // Find all 3 chirp markers acoustically (absorbs arbitrary Bluetooth/HDMI latency!)
        val leftMatch = SignalAnalyzer.findMarker(mono, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.20f)
        val rightMatch = SignalAnalyzer.findMarker(
            mono, SignalAnalyzer.MarkerKind.RIGHT,
            startSample = (leftMatch?.sampleIndex ?: 0) + (SR * 3).coerceAtMost(mono.size),
            minScore = 0.20f
        )
        val phaseMatch = SignalAnalyzer.findMarker(
            mono, SignalAnalyzer.MarkerKind.PHASE,
            startSample = (rightMatch?.sampleIndex ?: leftMatch?.sampleIndex ?: 0) + (SR * 3).coerceAtMost(mono.size),
            minScore = 0.20f
        )

        // If acoustic marker detection failed (e.g., severe room noise/low vol), estimate from first detected anchor
        val lIdx = leftMatch?.sampleIndex
            ?: rightMatch?.let { it.sampleIndex - (sequence.rightMarkerSample - sequence.leftMarkerSample) }
            ?: phaseMatch?.let { it.sampleIndex - (sequence.phaseMarkerSample - sequence.leftMarkerSample) }
            ?: sequence.leftMarkerSample
        val rIdx = rightMatch?.sampleIndex
            ?: (lIdx + (sequence.rightMarkerSample - sequence.leftMarkerSample))
        val pIdx = phaseMatch?.sampleIndex
            ?: (lIdx + (sequence.phaseMarkerSample - sequence.leftMarkerSample))

        SignalAnalyzer.analyzeFullRecording(
            mono48k = mono,
            mode = TestMode.DIRECT,
            leftMarkerSample = lIdx.coerceIn(0, mono.size - 1),
            rightMarkerSample = rIdx.coerceIn(0, mono.size - 1),
            phaseMarkerSample = pIdx.coerceIn(0, mono.size - 1),
            usedUnprocessedMic = usedUnprocessed
        )
    }

    /**
     * Passively listens for the embedded chirp markers when playing stereo_check_full.wav
     * or stereo_check_tv.mp4 on a TV, USB stick, Plex, Cast, or YouTube.
     */
    suspend fun runTvListenTest(
        context: Context,
        onStage: (TestStage, String, Float) -> Unit,
        onLive: (LiveMetrics) -> Unit
    ): FullTestReport = withContext(Dispatchers.IO) {
        val session = AudioHardware.openMic(context, bufferSeconds = 2)
        val usedUnprocessed = session.usedUnprocessed
        val capture = GrowingFloatBuffer(SR * 45)

        val windowSamples = (0.48 * SR).roundToInt()
        val leftSpanSamples = (4.75 * SR).roundToInt() // marker_left -> end of left_presence (4.48s) + 0.27s margin, before marker_right (5.23s)
        val rightSpanSamples = (4.75 * SR).roundToInt()
        val phaseSpanSamples = (7.95 * SR).roundToInt() // marker_phase -> end of phase_out_upper (7.53s) + margin

        var leftMarkerAt = -1
        var rightMarkerAt = -1
        var phaseMarkerAt = -1
        var stage = TestStage.WAITING_FOR_LEFT_MARKER
        var lastCheckSamples = 0
        val checkHop = (0.12 * SR).roundToInt()
        val timeoutSamples = SR * 75

        onStage(stage, "Press PLAY on your TV — listening for LEFT marker chirp…", 0.08f)

        AudioHardware.streamMicChunks(session, chunkSamples = 2400) { shorts, count, metrics ->
            capture.appendShorts(shorts, count)
            onLive(metrics)

            val shouldCheck = (capture.size - lastCheckSamples) >= checkHop
            if (shouldCheck) {
                lastCheckSamples = capture.size
                val (winOffset, win) = capture.tailWindow(windowSamples)

                when (stage) {
                    TestStage.WAITING_FOR_LEFT_MARKER -> {
                        val m = SignalAnalyzer.detectMarkerInWindow(win, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.28f)
                        if (m != null) {
                            leftMarkerAt = winOffset + m.sampleIndex
                            stage = TestStage.CAPTURING_LEFT
                            onStage(stage, "Synced! Recording LEFT speaker…", 0.22f)
                        }
                    }

                    TestStage.CAPTURING_LEFT -> {
                        val elapsed = capture.size - leftMarkerAt
                        val frac = (elapsed.toFloat() / leftSpanSamples).coerceIn(0f, 1f)
                        onStage(stage, "Recording LEFT speaker…", 0.22f + 0.16f * frac)
                        if (elapsed >= leftSpanSamples) {
                            stage = TestStage.WAITING_FOR_RIGHT_MARKER
                            onStage(stage, "Waiting for RIGHT marker chirp…", 0.40f)
                        }
                    }

                    TestStage.WAITING_FOR_RIGHT_MARKER -> {
                        val m = SignalAnalyzer.detectMarkerInWindow(win, SignalAnalyzer.MarkerKind.RIGHT, minScore = 0.28f)
                        if (m != null) {
                            rightMarkerAt = winOffset + m.sampleIndex
                            stage = TestStage.CAPTURING_RIGHT
                            onStage(stage, "Synced! Recording RIGHT speaker…", 0.44f)
                        } else if (leftMarkerAt >= 0 && (capture.size - leftMarkerAt) >= (7.5 * SR).roundToInt()) {
                            // Right marker missed (e.g. Right speaker silent/disconnected) — keep timeline moving!
                            rightMarkerAt = leftMarkerAt + (5.23 * SR).roundToInt()
                            stage = TestStage.WAITING_FOR_PHASE_MARKER
                            onStage(stage, "Right marker not heard — listening for PHASE marker…", 0.60f)
                        }
                    }

                    TestStage.CAPTURING_RIGHT -> {
                        val elapsed = capture.size - rightMarkerAt
                        val frac = (elapsed.toFloat() / rightSpanSamples).coerceIn(0f, 1f)
                        onStage(stage, "Recording RIGHT speaker…", 0.44f + 0.16f * frac)
                        if (elapsed >= rightSpanSamples) {
                            stage = TestStage.WAITING_FOR_PHASE_MARKER
                            onStage(stage, "Waiting for PHASE marker chirp…", 0.62f)
                        }
                    }

                    TestStage.WAITING_FOR_PHASE_MARKER -> {
                        val m = SignalAnalyzer.detectMarkerInWindow(win, SignalAnalyzer.MarkerKind.PHASE, minScore = 0.28f)
                        if (m != null) {
                            phaseMarkerAt = winOffset + m.sampleIndex
                            stage = TestStage.CAPTURING_PHASE
                            onStage(stage, "Synced! Recording 3-band phase check…", 0.66f)
                        }
                    }

                    TestStage.CAPTURING_PHASE -> {
                        val elapsed = capture.size - phaseMarkerAt
                        val frac = (elapsed.toFloat() / phaseSpanSamples).coerceIn(0f, 1f)
                        onStage(stage, "Recording In-Phase vs Out-of-Phase bass…", 0.66f + 0.30f * frac)
                        if (elapsed >= phaseSpanSamples) {
                            return@streamMicChunks false
                        }
                    }

                    else -> {}
                }
            }

            if (capture.size >= timeoutSamples) {
                throw IllegalStateException(
                    "Timed out waiting for the test chirps. Make sure your TV volume is audible and play stereo_check_full.wav or stereo_check_tv.mp4."
                )
            }
            true
        }

        onStage(TestStage.ANALYZING, "Computing wiring verdict…", 0.98f)
        val mono = capture.toFloatArray()
        SignalAnalyzer.analyzeFullRecording(
            mono48k = mono,
            mode = TestMode.TV_LISTEN,
            leftMarkerSample = leftMarkerAt.coerceAtLeast(0),
            rightMarkerSample = rightMarkerAt.coerceAtLeast(0),
            phaseMarkerSample = phaseMarkerAt.coerceAtLeast(0),
            usedUnprocessedMic = usedUnprocessed
        )
    }

    data class CloseMicCapture(
        val mono48k: FloatArray,
        val leftMarkerSample: Int,
        val rightMarkerSample: Int,
        val usedUnprocessedMic: Boolean,
        val markerSummary: String
    )

    /**
     * Records a single close-mic pass (plays L pulses then R pulses from phone -> receiver).
     */
    suspend fun captureCloseMicPosition(
        context: Context,
        positionLabel: String,
        onProgress: (String, Float) -> Unit,
        onLive: (LiveMetrics) -> Unit
    ): CloseMicCapture = withContext(Dispatchers.IO) {
        val sequence = TestSignals.buildCloseMicSinglePassSequence()
        val track = AudioHardware.createStereoTrack(sequence.interleavedPcm, looping = false)
        val session = AudioHardware.openMic(context, bufferSeconds = 2)
        val usedUnprocessed = session.usedUnprocessed
        val capture = GrowingFloatBuffer(sequence.totalFrames + SR * 4)
        val maxSamples = sequence.totalFrames + (SR * 3.5).roundToInt() // generous Bluetooth A2DP tail

        try {
            track.play()
            AudioHardware.streamMicChunks(session, chunkSamples = 2400) { shorts, count, metrics ->
                capture.appendShorts(shorts, count)
                onLive(metrics)
                val elapsed = capture.size.toFloat() / SR
                val total = maxSamples.toFloat() / SR
                val status = when {
                    elapsed < sequence.leftMarkerSample.toFloat() / SR ->
                        "Hold steady at $positionLabel speaker…"
                    elapsed < sequence.rightMarkerSample.toFloat() / SR ->
                        "Measuring LEFT pulses at $positionLabel speaker…"
                    else ->
                        "Measuring RIGHT pulses at $positionLabel speaker…"
                }
                onProgress(status, (elapsed / total).coerceIn(0f, 0.98f))
                capture.size < maxSamples
            }
        } finally {
            safeReleaseTrack(track)
        }

        val mono = capture.toFloatArray()
        val lMatch = SignalAnalyzer.findMarker(mono, SignalAnalyzer.MarkerKind.LEFT, minScore = 0.18f)
        val rMatch = SignalAnalyzer.findMarker(
            mono,
            SignalAnalyzer.MarkerKind.RIGHT,
            startSample = (lMatch?.sampleIndex ?: 0) + (SR * 2).coerceAtMost(mono.size),
            minScore = 0.18f
        )
        val lIdx = lMatch?.sampleIndex
            ?: rMatch?.let { it.sampleIndex - (sequence.rightMarkerSample - sequence.leftMarkerSample) }
            ?: sequence.leftMarkerSample
        val rIdx = rMatch?.sampleIndex
            ?: (lIdx + (sequence.rightMarkerSample - sequence.leftMarkerSample))

        val markerInfo = "mic=${session.sourceName}, L=${lMatch?.let { String.format("%.2f@%.2fs", it.score, it.sampleIndex.toFloat() / SR) } ?: "est"}, R=${rMatch?.let { String.format("%.2f@%.2fs", it.score, it.sampleIndex.toFloat() / SR) } ?: "est"}"
        Log.i(TAG, "CloseMic[$positionLabel] captured ${String.format("%.2f", mono.size.toFloat() / SR)}s ($markerInfo)")

        return@withContext CloseMicCapture(
            mono48k = mono,
            leftMarkerSample = lIdx.coerceIn(0, mono.size - 1),
            rightMarkerSample = rIdx.coerceIn(0, mono.size - 1),
            usedUnprocessedMic = usedUnprocessed,
            markerSummary = markerInfo
        )
    }

    data class CenterCapture(
        val mono48k: FloatArray,
        val centerMarkerSample: Int,
        val usedUnprocessedMic: Boolean,
        val markerSummary: String
    )

    /**
     * Records a close-mic mono pass in front of the Center speaker (~15-20 cm).
     * Requires receiver Sound Mode set to Dolby Surround or Multi-Ch Stereo so L=R routes to Center.
     */
    suspend fun captureCenterPosition(
        context: Context,
        onProgress: (String, Float) -> Unit,
        onLive: (LiveMetrics) -> Unit
    ): CenterCapture = withContext(Dispatchers.IO) {
        val sequence = TestSignals.buildCenterSinglePassSequence()
        val track = AudioHardware.createStereoTrack(sequence.interleavedPcm, looping = false)
        val session = AudioHardware.openMic(context, bufferSeconds = 2)
        val usedUnprocessed = session.usedUnprocessed
        val capture = GrowingFloatBuffer(sequence.totalFrames + SR * 4)
        val maxSamples = sequence.totalFrames + (SR * 3.5).roundToInt()

        try {
            track.play()
            AudioHardware.streamMicChunks(session, chunkSamples = 2400) { shorts, count, metrics ->
                capture.appendShorts(shorts, count)
                onLive(metrics)
                val elapsed = capture.size.toFloat() / SR
                val total = maxSamples.toFloat() / SR
                val status = if (elapsed < sequence.phaseMarkerSample.toFloat() / SR) {
                    "Hold steady at CENTER speaker…"
                } else {
                    "Measuring CENTER woofer pulses…"
                }
                onProgress(status, (elapsed / total).coerceIn(0f, 0.98f))
                capture.size < maxSamples
            }
        } finally {
            safeReleaseTrack(track)
        }

        val mono = capture.toFloatArray()
        val match = SignalAnalyzer.findMarker(mono, SignalAnalyzer.MarkerKind.PHASE, minScore = 0.16f)
        val cIdx = match?.sampleIndex ?: sequence.phaseMarkerSample
        val markerInfo = "mic=${session.sourceName}, C=${match?.let { String.format("%.2f@%.2fs", it.score, it.sampleIndex.toFloat() / SR) } ?: "est"}"
        Log.i(TAG, "CloseMic[CENTER] captured ${String.format("%.2f", mono.size.toFloat() / SR)}s ($markerInfo)")

        CenterCapture(
            mono48k = mono,
            centerMarkerSample = cIdx.coerceIn(0, mono.size - 1),
            usedUnprocessedMic = usedUnprocessed,
            markerSummary = markerInfo
        )
    }

    fun safeReleaseTrack(track: AudioTrack?) {
        if (track == null) return
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
        } catch (_: Exception) {
        }
        try {
            track.release()
        } catch (_: Exception) {
        }
    }
}
