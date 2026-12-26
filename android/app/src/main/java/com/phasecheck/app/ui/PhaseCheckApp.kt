package com.phasecheck.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
    val activeAccent = when (state.selectedMode) {
        TestMode.TV_LISTEN -> AppColors.AccentPurple
        TestMode.CLOSE_MIC -> AppColors.AccentGreen
        else -> AppColors.AccentBlue
    }

    Scaffold(
        containerColor = AppColors.Background,
        topBar = {
            TopAppBar(
                title = {
                    Text("PhaseCheck", fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.Background)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = AppColors.Surface) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = activeAccent,
                    selectedTextColor = activeAccent,
                    indicatorColor = activeAccent.copy(alpha = 0.14f),
                    unselectedIconColor = AppColors.TextSecondary,
                    unselectedTextColor = AppColors.TextSecondary
                )
                NavigationBarItem(
                    selected = isCheckTab,
                    onClick = { if (!isCheckTab) onSelectMode(TestMode.DIRECT) },
                    icon = { Icon(Icons.Rounded.PlayCircle, contentDescription = null) },
                    label = { Text("Check") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = state.selectedMode == TestMode.TV_LISTEN,
                    onClick = { onSelectMode(TestMode.TV_LISTEN) },
                    icon = { Icon(Icons.Rounded.Tv, contentDescription = null) },
                    label = { Text("TV Sync") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = state.selectedMode == TestMode.MANUAL,
                    onClick = { onSelectMode(TestMode.MANUAL) },
                    icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
                    label = { Text("Manual") },
                    colors = navColors
                )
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
