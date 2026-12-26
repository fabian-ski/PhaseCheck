package com.phasecheck.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.phasecheck.app.audio.FileExporter
import com.phasecheck.app.ui.PhaseCheckApp
import com.phasecheck.app.ui.theme.PhaseCheckTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PhaseCheckViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        viewModel.setMicPermission(granted)

        setContent {
            val darkTheme = isSystemInDarkTheme()
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                }
            }
            PhaseCheckTheme(darkTheme = darkTheme) {
                val state by viewModel.state.collectAsState()
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    viewModel.setMicPermission(isGranted)
                    pendingPermissionAction?.invoke(isGranted)
                    pendingPermissionAction = null
                }

                fun ensureMicPermission(action: () -> Unit) {
                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        viewModel.setMicPermission(true)
                        action()
                    } else {
                        pendingPermissionAction = { ok ->
                            if (ok) action()
                        }
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                PhaseCheckApp(
                    state = state,
                    onSelectMode = viewModel::selectMode,
                    onSetIncludeCenter = viewModel::setIncludeCenter,
                    onRunDirect = { ensureMicPermission(viewModel::startDirectTest) },
                    onRunTvListen = { ensureMicPermission(viewModel::startTvListenTest) },
                    onStartCloseMic = { ensureMicPermission(viewModel::startCloseMicWorkflow) },
                    onMeasureCloseLeft = { ensureMicPermission(viewModel::measureCloseMicLeft) },
                    onMeasureCloseRight = { ensureMicPermission(viewModel::measureCloseMicRight) },
                    onMeasureCloseCenter = { ensureMicPermission(viewModel::measureCloseMicCenter) },
                    onStop = viewModel::cancelActiveTest,
                    onConfirmChannels = viewModel::confirmChannelAssignment,
                    onToggleManualTone = viewModel::toggleManualTone,
                    onManualVolumeChange = viewModel::setManualVolume,
                    onShareWav = { track ->
                        try {
                            // Use Activity context directly so Android opens the Share sheet cleanly
                            FileExporter.shareWav(this@MainActivity, track)
                        } catch (e: Exception) {
                            Toast.makeText(
                                this@MainActivity,
                                e.message ?: "Could not share WAV file.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onShareSummary = { summary ->
                        try {
                            FileExporter.shareText(
                                this@MainActivity,
                                "PhaseCheck Diagnostic Report",
                                summary
                            )
                        } catch (e: Exception) {
                            Toast.makeText(
                                this@MainActivity,
                                e.message ?: "Could not share report.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.stopManualTone()
    }

    private var pendingPermissionAction: ((Boolean) -> Unit)? = null
}
