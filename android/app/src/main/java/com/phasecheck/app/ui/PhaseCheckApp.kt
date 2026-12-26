package com.phasecheck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phasecheck.app.PhaseCheckUiState
import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.FileExporter
import com.phasecheck.app.audio.ManualSignalKind
import com.phasecheck.app.audio.TestMode
import com.phasecheck.app.ui.components.BindingPostPair
import com.phasecheck.app.ui.screens.CheckHomeScreen
import com.phasecheck.app.ui.screens.ManualToolsScreen
import com.phasecheck.app.ui.screens.TvListenScreen
import com.phasecheck.app.ui.theme.AppColors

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
        containerColor = AppColors.Paper,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Paper)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BindingPostPair()
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "PhaseCheck",
                            fontFamily = FontFamily.Serif,
                            fontSize = 19.sp,
                            color = AppColors.Ink
                        )
                    }
                    Text(
                        text = if (state.selectedMode == TestMode.CLOSE_MIC && state.includeCenter) "3.0" else "2.0",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = AppColors.InkMuted
                    )
                }
                HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
            }
        },
        bottomBar = {
            // Custom hairline bottom bar — avoids the stock Material 3 pill indicator
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Paper)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = AppColors.Hairline, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                ) {
                    BottomTabItem(
                        label = "Check",
                        icon = Icons.Rounded.Speaker,
                        selected = isCheckTab,
                        onClick = { if (!isCheckTab) onSelectMode(TestMode.DIRECT) },
                        modifier = Modifier.weight(1f)
                    )
                    BottomTabItem(
                        label = "TV sync",
                        icon = Icons.Rounded.Tv,
                        selected = state.selectedMode == TestMode.TV_LISTEN,
                        onClick = { onSelectMode(TestMode.TV_LISTEN) },
                        modifier = Modifier.weight(1f)
                    )
                    BottomTabItem(
                        label = "Tones",
                        icon = Icons.Rounded.GraphicEq,
                        selected = state.selectedMode == TestMode.MANUAL,
                        onClick = { onSelectMode(TestMode.MANUAL) },
                        modifier = Modifier.weight(1f)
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
                    onOpenTvSync = { onSelectMode(TestMode.TV_LISTEN) },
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

@Composable
private fun BottomTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Thin editorial rule marks the active tab (no pill blob)
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(2.dp)
                .background(if (selected) AppColors.TerminalRed else AppColors.Paper)
        )
        Spacer(Modifier.height(8.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) AppColors.Ink else AppColors.InkMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) AppColors.Ink else AppColors.InkMuted
        )
    }
}
