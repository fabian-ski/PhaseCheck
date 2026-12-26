package com.phasecheck.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.phasecheck.app.PhaseCheckUiState
import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.FileExporter
import com.phasecheck.app.audio.ManualSignalKind
import com.phasecheck.app.audio.TestMode
import com.phasecheck.app.ui.screens.CheckHomeScreen
import com.phasecheck.app.ui.screens.ManualToolsScreen
import com.phasecheck.app.ui.screens.TvListenScreen
import com.phasecheck.app.ui.theme.AppColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhaseCheckApp(
    state: PhaseCheckUiState,
    onSelectMode: (TestMode) -> Unit,
    onSetIncludeCenter: (Boolean) -> Unit,
    onRunDirect: () -> Unit,
    onRunTvListen: () -> Unit,
    onStartCloseMic: () -> Unit,
    onMeasureCloseLeft: () -> Unit,
    onMeasureCloseRight: () -> Unit,
    onMeasureCloseCenter: () -> Unit,
    onStop: () -> Unit,
    onConfirmChannels: (TestMode, ChannelConfirm) -> Unit,
    onToggleManualTone: (ManualSignalKind) -> Unit,
    onManualVolumeChange: (Float) -> Unit,
    onShareWav: (FileExporter.ExportTrack) -> Unit,
    onShareSummary: (String) -> Unit
) {
    val isCheckTab = state.selectedMode == TestMode.DIRECT || state.selectedMode == TestMode.CLOSE_MIC

    Scaffold(
        containerColor = AppColors.Background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Flat single-color speaker/phase mark echoing the launcher icon
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, AppColors.Accent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AppColors.TextPrimary)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "PhaseCheck",
                                style = MaterialTheme.typography.titleMedium,
                                color = AppColors.TextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.Background)
                )
                HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
                NavigationBar(
                    containerColor = AppColors.Deepest,
                    tonalElevation = 0.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AppColors.Accent,
                        selectedTextColor = AppColors.TextPrimary,
                        indicatorColor = AppColors.SurfaceRaised,
                        unselectedIconColor = AppColors.TextMuted,
                        unselectedTextColor = AppColors.TextMuted
                    )
                    NavigationBarItem(
                        selected = isCheckTab,
                        onClick = { if (!isCheckTab) onSelectMode(TestMode.DIRECT) },
                        icon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Check", style = MaterialTheme.typography.bodySmall) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = state.selectedMode == TestMode.TV_LISTEN,
                        onClick = { onSelectMode(TestMode.TV_LISTEN) },
                        icon = { Icon(Icons.Rounded.Tv, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("TV sync", style = MaterialTheme.typography.bodySmall) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = state.selectedMode == TestMode.MANUAL,
                        onClick = { onSelectMode(TestMode.MANUAL) },
                        icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Manual", style = MaterialTheme.typography.bodySmall) },
                        colors = navColors
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (state.selectedMode) {
                TestMode.DIRECT, TestMode.CLOSE_MIC -> CheckHomeScreen(
                    state = state,
                    onSelectCheckStyle = onSelectMode,
                    onSetIncludeCenter = onSetIncludeCenter,
                    onStartDirect = onRunDirect,
                    onStartCloseMic = onStartCloseMic,
                    onMeasureCloseLeft = onMeasureCloseLeft,
                    onMeasureCloseRight = onMeasureCloseRight,
                    onMeasureCloseCenter = onMeasureCloseCenter,
                    onStop = onStop,
                    onConfirmChannels = { onConfirmChannels(TestMode.DIRECT, it) },
                    onShareSummary = onShareSummary
                )
                TestMode.TV_LISTEN -> TvListenScreen(
                    state = state,
                    onStartListening = onRunTvListen,
                    onStop = onStop,
                    onShareWav = onShareWav,
                    onConfirmChannels = { onConfirmChannels(TestMode.TV_LISTEN, it) },
                    onShareSummary = onShareSummary
                )
                TestMode.MANUAL -> ManualToolsScreen(
                    state = state,
                    onToggleTone = onToggleManualTone,
                    onVolumeChange = onManualVolumeChange
                )
            }
        }
    }
}
