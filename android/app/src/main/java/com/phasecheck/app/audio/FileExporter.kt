package com.phasecheck.app.audio

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.phasecheck.app.R
import java.io.File
import java.io.FileOutputStream

/**
 * Exports bundled 48 kHz stereo PCM WAV test tracks via Android Share sheet
 * so users can drop them onto a USB stick, Plex, Google Drive, or send to a TV.
 */
object FileExporter {
    enum class ExportTrack(val rawResId: Int, val fileName: String, val label: String) {
        FULL(R.raw.stereo_check_full, "phasecheck_stereo_check_full.wav", "Full Stereo Check (23 s)"),
        CLOSE_MIC(R.raw.stereo_check_close_mic, "phasecheck_close_mic_pulses.wav", "Close-Mic Pulses (13 s)")
    }

    fun shareWav(context: Context, track: ExportTrack) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, track.fileName)
        context.resources.openRawResource(track.rawResId).use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "PhaseCheck — ${track.label}")
            putExtra(
                Intent.EXTRA_TEXT,
                "Play this stereo WAV on your TV or AV receiver in Stereo/Direct mode while PhaseCheck is on the TV Sync tab."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Share ${track.fileName}").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    fun shareText(context: Context, subject: String, body: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(sendIntent, "Share test results").apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }
}
