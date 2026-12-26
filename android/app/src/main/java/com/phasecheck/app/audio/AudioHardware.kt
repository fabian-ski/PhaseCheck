package com.phasecheck.app.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Low-level 48 kHz Android AudioTrack + AudioRecord helpers.
 * Always tries MediaRecorder.AudioSource.UNPROCESSED first (even when the device
 * omits PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED), and explicitly disables
 * AGC / NoiseSuppressor / EchoCanceler effects when attached to the session.
 */
object AudioHardware {
    const val SAMPLE_RATE = TestSignals.SAMPLE_RATE
    private const val TAG = "PhaseCheck"

    data class MicSession(
        val recorder: AudioRecord,
        val usedUnprocessed: Boolean,
        val sourceName: String,
        private val effectsToRelease: List<android.media.audiofx.AudioEffect> = emptyList()
    ) {
        fun releaseEffects() {
            effectsToRelease.forEach {
                try {
                    it.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun supportsUnprocessedMic(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return am?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED)
            ?.equals("true", ignoreCase = true) == true
    }

    private fun disableAttachedEffects(audioSessionId: Int): List<android.media.audiofx.AudioEffect> {
        val created = mutableListOf<android.media.audiofx.AudioEffect>()
        try {
            if (AutomaticGainControl.isAvailable()) {
                AutomaticGainControl.create(audioSessionId)?.let {
                    it.enabled = false
                    created.add(it)
                }
            }
        } catch (_: Exception) {
        }
        try {
            if (NoiseSuppressor.isAvailable()) {
                NoiseSuppressor.create(audioSessionId)?.let {
                    it.enabled = false
                    created.add(it)
                }
            }
        } catch (_: Exception) {
        }
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                AcousticEchoCanceler.create(audioSessionId)?.let {
                    it.enabled = false
                    created.add(it)
                }
            }
        } catch (_: Exception) {
        }
        return created
    }

    @SuppressLint("MissingPermission")
    fun openMic(context: Context, bufferSeconds: Int = 2): MicSession {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        require(minBuf > 0) { "Microphone does not support 48 kHz mono PCM." }
        val bufBytes = maxOf(minBuf * 4, SAMPLE_RATE * 2 * bufferSeconds)

        // Try UNPROCESSED even if property isn't advertised; many Android devices still grant a cleaner path
        val candidates = listOf(
            Triple(MediaRecorder.AudioSource.UNPROCESSED, true, "UNPROCESSED"),
            Triple(MediaRecorder.AudioSource.MIC, false, "MIC"),
            Triple(MediaRecorder.AudioSource.VOICE_RECOGNITION, false, "VOICE_RECOGNITION")
        )

        for ((source, isUnprocessed, name) in candidates) {
            try {
                val rec = AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufBytes
                )
                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    val fx = disableAttachedEffects(rec.audioSessionId)
                    Log.i(TAG, "Opened AudioRecord source=$name, advertisedUnprocessed=${supportsUnprocessedMic(context)}, fxDisabled=${fx.size}")
                    return MicSession(rec, isUnprocessed, name, fx)
                }
                rec.release()
            } catch (_: SecurityException) {
                throw SecurityException("Microphone permission is required.")
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord source=$name failed: ${e.message}")
            }
        }
        throw IllegalStateException("Could not initialize microphone recorder.")
    }

    fun createStereoTrack(pcmInterleaved: ShortArray, looping: Boolean = false): AudioTrack {
        val byteLen = pcmInterleaved.size * 2
        val minBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(byteLen.coerceAtLeast(minBytes))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        val written = track.write(pcmInterleaved, 0, pcmInterleaved.size)
        Log.i(TAG, "Created static stereo AudioTrack frames=${pcmInterleaved.size / 2}, written=$written, looping=$looping")
        if (looping) {
            track.setLoopPoints(0, pcmInterleaved.size / 2, -1)
        }
        return track
    }

    fun computeLiveMetrics(samples: ShortArray, readCount: Int): LiveMetrics {
        if (readCount <= 0) return LiveMetrics()
        var sumSq = 0.0
        var peak = 0f
        for (i in 0 until readCount) {
            val f = samples[i] / 32768f
            sumSq += f * f
            val a = abs(f)
            if (a > peak) peak = a
        }
        val rms = sqrt(sumSq / readCount)
        val db = if (rms <= 1e-5) -90f else (20.0 * kotlin.math.log10(rms)).toFloat().coerceAtLeast(-90f)
        val waveLen = 128
        val wave = FloatArray(waveLen)
        val step = maxOf(1, readCount / waveLen)
        for (i in 0 until waveLen) {
            val idx = (i * step).coerceAtMost(readCount - 1)
            wave[i] = samples[idx] / 32768f
        }
        return LiveMetrics(rmsDb = db, peakLevel = peak.coerceIn(0f, 1f), waveform = wave)
    }

    suspend fun streamMicChunks(
        session: MicSession,
        chunkSamples: Int = 2400, // 50 ms at 48 kHz
        onChunk: (ShortArray, Int, LiveMetrics) -> Boolean
    ) = withContext(Dispatchers.IO) {
        val buf = ShortArray(chunkSamples)
        session.recorder.startRecording()
        try {
            while (coroutineContext.isActive) {
                val n = session.recorder.read(buf, 0, buf.size)
                if (n > 0) {
                    val metrics = computeLiveMetrics(buf, n)
                    if (!onChunk(buf, n, metrics)) break
                } else if (n < 0) {
                    throw IllegalStateException("AudioRecord read error: $n")
                }
            }
        } finally {
            try {
                session.recorder.stop()
            } catch (_: Exception) {
            }
            session.releaseEffects()
            session.recorder.release()
        }
    }
}
