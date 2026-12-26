package com.phasecheck.app

import android.app.Application
import android.media.AudioTrack
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.phasecheck.app.audio.AudioHardware
import com.phasecheck.app.audio.ChannelConfirm
import com.phasecheck.app.audio.CloseMicPhase
import com.phasecheck.app.audio.CloseMicReport
import com.phasecheck.app.audio.FullTestReport
import com.phasecheck.app.audio.LiveMetrics
import com.phasecheck.app.audio.ManualSignalKind
import com.phasecheck.app.audio.OverallVerdict
import com.phasecheck.app.audio.PolarityVerdict
import com.phasecheck.app.audio.SignalAnalyzer
import com.phasecheck.app.audio.TestMode
import com.phasecheck.app.audio.TestRunner
import com.phasecheck.app.audio.TestSignals
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PhaseCheckUiState(
    val selectedMode: TestMode = TestMode.DIRECT,
    val hasMicPermission: Boolean = false,
    val supportsUnprocessedMic: Boolean = false,

    // Shared run status for Direct & TV Listen
    val isRunning: Boolean = false,
    val stage: com.phasecheck.app.audio.TestStage = com.phasecheck.app.audio.TestStage.IDLE,
    val statusMessage: String = "Ready when you are.",
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val liveMetrics: LiveMetrics = LiveMetrics(),

    // Reports
    val directReport: FullTestReport? = null,
    val tvReport: FullTestReport? = null,

    // Close-mic 2-step / 3-step (with Center) state
    val includeCenter: Boolean = false,
    val closeMicPhase: CloseMicPhase = CloseMicPhase.IDLE,
    val closeMicStatus: String = "Quick near-field passes automatically check L/R placement and wiring polarity.",
    val closeMicProgress: Float = 0f,
    val closeMicReport: CloseMicReport? = null,

    // Manual Tools
    val activeManualSignal: ManualSignalKind? = null,
    val manualVolume: Float = 0.35f
)

class PhaseCheckViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(
        PhaseCheckUiState(
            supportsUnprocessedMic = AudioHardware.supportsUnprocessedMic(application)
        )
    )
    val state: StateFlow<PhaseCheckUiState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var manualTrack: AudioTrack? = null
    private var leftSpeakerCapture: TestRunner.CloseMicCapture? = null
    private var rightSpeakerCapture: TestRunner.CloseMicCapture? = null

    fun setIncludeCenter(enabled: Boolean) {
        if (_state.value.closeMicPhase == CloseMicPhase.MEASURING_LEFT ||
            _state.value.closeMicPhase == CloseMicPhase.MEASURING_RIGHT ||
            _state.value.closeMicPhase == CloseMicPhase.MEASURING_CENTER
        ) return
        _state.update {
            it.copy(
                includeCenter = enabled,
                closeMicPhase = CloseMicPhase.IDLE,
                closeMicReport = null,
                closeMicProgress = 0f
            )
        }
    }

    fun setMicPermission(granted: Boolean) {
        _state.update { it.copy(hasMicPermission = granted) }
    }

    fun selectMode(mode: TestMode) {
        if (_state.value.isRunning || _state.value.closeMicPhase == CloseMicPhase.MEASURING_LEFT ||
            _state.value.closeMicPhase == CloseMicPhase.MEASURING_RIGHT ||
            _state.value.closeMicPhase == CloseMicPhase.MEASURING_CENTER
        ) {
            cancelActiveTest()
        }
        if (mode != TestMode.MANUAL) stopManualTone()
        _state.update { it.copy(selectedMode = mode, errorMessage = null) }
    }

    fun startDirectTest() {
        stopManualTone()
        cancelActiveTest()
        _state.update {
            it.copy(
                isRunning = true,
                stage = com.phasecheck.app.audio.TestStage.PLAYING_INTRO,
                statusMessage = "Starting direct test…",
                progress = 0.02f,
                errorMessage = null,
                directReport = null
            )
        }
        activeJob = viewModelScope.launch {
            try {
                val report = TestRunner.runDirectTest(
                    context = getApplication(),
                    onStage = { stage, msg, prog ->
                        _state.update { it.copy(stage = stage, statusMessage = msg, progress = prog) }
                    },
                    onLive = { metrics ->
                        _state.update { it.copy(liveMetrics = metrics) }
                    }
                )
                _state.update {
                    it.copy(
                        isRunning = false,
                        stage = com.phasecheck.app.audio.TestStage.DONE,
                        statusMessage = report.headline,
                        progress = 1f,
                        directReport = report
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        stage = com.phasecheck.app.audio.TestStage.ERROR,
                        statusMessage = "Test stopped",
                        errorMessage = e.message ?: "Unexpected audio error."
                    )
                }
            }
        }
    }

    fun startTvListenTest() {
        stopManualTone()
        cancelActiveTest()
        _state.update {
            it.copy(
                isRunning = true,
                stage = com.phasecheck.app.audio.TestStage.WAITING_FOR_LEFT_MARKER,
                statusMessage = "Press PLAY on your TV — listening for marker chirp…",
                progress = 0.05f,
                errorMessage = null,
                tvReport = null
            )
        }
        activeJob = viewModelScope.launch {
            try {
                val report = TestRunner.runTvListenTest(
                    context = getApplication(),
                    onStage = { stage, msg, prog ->
                        _state.update { it.copy(stage = stage, statusMessage = msg, progress = prog) }
                    },
                    onLive = { metrics ->
                        _state.update { it.copy(liveMetrics = metrics) }
                    }
                )
                _state.update {
                    it.copy(
                        isRunning = false,
                        stage = com.phasecheck.app.audio.TestStage.DONE,
                        statusMessage = report.headline,
                        progress = 1f,
                        tvReport = report
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        stage = com.phasecheck.app.audio.TestStage.ERROR,
                        statusMessage = "Listening stopped",
                        errorMessage = e.message ?: "Unexpected audio error."
                    )
                }
            }
        }
    }

    fun confirmChannelAssignment(mode: TestMode, confirm: ChannelConfirm) {
        val updateReport: (FullTestReport?) -> FullTestReport? = { current ->
            if (current == null) null else {
                val newVerdict = when {
                    confirm == ChannelConfirm.SWAPPED && current.leftPresent && current.rightPresent ->
                        OverallVerdict.CHANNELS_SWAPPED
                    current.overallVerdict == OverallVerdict.CHANNELS_SWAPPED && confirm == ChannelConfirm.MATCHED ->
                        if (current.phaseSumVerdict == PolarityVerdict.OUT_OF_PHASE) OverallVerdict.POLARITY_SWAPPED
                        else if (current.phaseSumVerdict == PolarityVerdict.IN_PHASE) OverallVerdict.PASS
                        else OverallVerdict.INCONCLUSIVE
                    else -> current.overallVerdict
                }
                val newHeadline = when (newVerdict) {
                    OverallVerdict.CHANNELS_SWAPPED -> "Left and Right cables are swapped"
                    OverallVerdict.PASS -> "Stereo wiring looks good!"
                    OverallVerdict.POLARITY_SWAPPED -> "Polarity inverted (+/− swapped)"
                    else -> current.headline
                }
                val newRecs = if (newVerdict == OverallVerdict.CHANNELS_SWAPPED) {
                    listOf(
                        "Power off your receiver.",
                        "Swap the Front L and Front R speaker cable pairs on the back of the receiver (keep + with + and − with −).",
                        "Re-run the test to confirm polarity."
                    )
                } else {
                    current.recommendations
                }
                current.copy(
                    channelConfirm = confirm,
                    overallVerdict = newVerdict,
                    headline = newHeadline,
                    recommendations = newRecs
                )
            }
        }

        _state.update {
            when (mode) {
                TestMode.DIRECT -> it.copy(directReport = updateReport(it.directReport))
                TestMode.TV_LISTEN -> it.copy(tvReport = updateReport(it.tvReport))
                else -> it
            }
        }
    }

    fun startCloseMicWorkflow() {
        stopManualTone()
        cancelActiveTest()
        leftSpeakerCapture = null
        rightSpeakerCapture = null
        _state.update {
            it.copy(
                closeMicPhase = CloseMicPhase.POSITION_LEFT_READY,
                closeMicStatus = "Hold phone ~20 cm straight in front of your LEFT woofer, then tap Measure Left.",
                closeMicProgress = 0f,
                closeMicReport = null,
                errorMessage = null
            )
        }
    }

    fun measureCloseMicLeft() {
        cancelActiveTest()
        _state.update {
            it.copy(
                closeMicPhase = CloseMicPhase.MEASURING_LEFT,
                closeMicStatus = "Hold steady ~20 cm in front of your LEFT speaker…",
                closeMicProgress = 0.02f,
                errorMessage = null
            )
        }
        activeJob = viewModelScope.launch {
            try {
                val cap = TestRunner.captureCloseMicPosition(
                    context = getApplication(),
                    positionLabel = "LEFT",
                    onProgress = { msg, prog ->
                        _state.update { it.copy(closeMicStatus = msg, closeMicProgress = prog * 0.5f) }
                    },
                    onLive = { metrics ->
                        _state.update { it.copy(liveMetrics = metrics) }
                    }
                )
                leftSpeakerCapture = cap
                _state.update {
                    it.copy(
                        closeMicPhase = CloseMicPhase.POSITION_RIGHT_READY,
                        closeMicStatus = "Left captured! Now move to ~20 cm in front of your RIGHT woofer and tap Measure Right.",
                        closeMicProgress = 0.5f
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        closeMicPhase = CloseMicPhase.ERROR,
                        closeMicStatus = "Capture failed",
                        errorMessage = e.message ?: "Unexpected audio error."
                    )
                }
            }
        }
    }

    fun measureCloseMicRight() {
        val leftCap = leftSpeakerCapture ?: return
        val withCenter = _state.value.includeCenter
        cancelActiveTest()
        _state.update {
            it.copy(
                closeMicPhase = CloseMicPhase.MEASURING_RIGHT,
                closeMicStatus = "Hold steady ~20 cm in front of your RIGHT speaker…",
                closeMicProgress = if (withCenter) 0.35f else 0.52f,
                errorMessage = null
            )
        }
        activeJob = viewModelScope.launch {
            try {
                val rightCap = TestRunner.captureCloseMicPosition(
                    context = getApplication(),
                    positionLabel = "RIGHT",
                    onProgress = { msg, prog ->
                        val base = if (withCenter) 0.33f else 0.50f
                        val span = if (withCenter) 0.33f else 0.50f
                        _state.update { it.copy(closeMicStatus = msg, closeMicProgress = base + prog * span) }
                    },
                    onLive = { metrics ->
                        _state.update { it.copy(liveMetrics = metrics) }
                    }
                )
                rightSpeakerCapture = rightCap

                if (withCenter) {
                    _state.update {
                        it.copy(
                            closeMicPhase = CloseMicPhase.POSITION_CENTER_READY,
                            closeMicStatus = "Right captured! Switch receiver to Dolby Surround (or Multi-Ch Stereo), hold phone ~15–20 cm in front of your CENTER woofer, and tap Go.",
                            closeMicProgress = 0.66f
                        )
                    }
                    return@launch
                }

                _state.update { it.copy(closeMicPhase = CloseMicPhase.ANALYZING, closeMicStatus = "Comparing near-field L & R pulses…") }

                val report = SignalAnalyzer.analyzeCloseMicTwoStep(
                    atLeftMic = leftCap.mono48k,
                    atLeftLeftMarker = leftCap.leftMarkerSample,
                    atLeftRightMarker = leftCap.rightMarkerSample,
                    atRightMic = rightCap.mono48k,
                    atRightLeftMarker = rightCap.leftMarkerSample,
                    atRightRightMarker = rightCap.rightMarkerSample,
                    usedUnprocessedMic = leftCap.usedUnprocessedMic && rightCap.usedUnprocessedMic,
                    leftMicSourceMarkers = leftCap.markerSummary,
                    rightMicSourceMarkers = rightCap.markerSummary
                )
                android.util.Log.i(
                    "PhaseCheck",
                    "CloseMicResult verdict=${report.overallVerdict} swapped=${report.channelsSwapped} " +
                        "sepL=${report.separationLeftDb} sepR=${report.separationRightDb} " +
                        "r=${report.pulsePolarity.correlation} detL=${report.pulsePolarity.leftPulse.detectedCount} detR=${report.pulsePolarity.rightPulse.detectedCount}"
                )
                _state.update {
                    it.copy(
                        closeMicPhase = CloseMicPhase.DONE,
                        closeMicStatus = report.headline,
                        closeMicProgress = 1f,
                        closeMicReport = report
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        closeMicPhase = CloseMicPhase.ERROR,
                        closeMicStatus = "Capture failed",
                        errorMessage = e.message ?: "Unexpected audio error."
                    )
                }
            }
        }
    }

    fun measureCloseMicCenter() {
        val leftCap = leftSpeakerCapture ?: return
        val rightCap = rightSpeakerCapture ?: return
        cancelActiveTest()
        _state.update {
            it.copy(
                closeMicPhase = CloseMicPhase.MEASURING_CENTER,
                closeMicStatus = "Hold steady ~15–20 cm in front of your CENTER woofer…",
                closeMicProgress = 0.68f,
                errorMessage = null
            )
        }
        activeJob = viewModelScope.launch {
            try {
                val centerCap = TestRunner.captureCenterPosition(
                    context = getApplication(),
                    onProgress = { msg, prog ->
                        _state.update { it.copy(closeMicStatus = msg, closeMicProgress = 0.66f + prog * 0.34f) }
                    },
                    onLive = { metrics ->
                        _state.update { it.copy(liveMetrics = metrics) }
                    }
                )
                _state.update { it.copy(closeMicPhase = CloseMicPhase.ANALYZING, closeMicStatus = "Comparing Left, Right & Center woofer pulses…") }

                val report = SignalAnalyzer.analyzeCloseMicThreeSpeaker(
                    atLeftMic = leftCap.mono48k,
                    atLeftLeftMarker = leftCap.leftMarkerSample,
                    atLeftRightMarker = leftCap.rightMarkerSample,
                    atRightMic = rightCap.mono48k,
                    atRightLeftMarker = rightCap.leftMarkerSample,
                    atRightRightMarker = rightCap.rightMarkerSample,
                    atCenterMic = centerCap.mono48k,
                    atCenterMarker = centerCap.centerMarkerSample,
                    usedUnprocessedMic = leftCap.usedUnprocessedMic && rightCap.usedUnprocessedMic && centerCap.usedUnprocessedMic,
                    leftMicSourceMarkers = leftCap.markerSummary,
                    rightMicSourceMarkers = rightCap.markerSummary,
                    centerMicSourceMarkers = centerCap.markerSummary
                )
                android.util.Log.i(
                    "PhaseCheck",
                    "CloseMic3Result verdict=${report.overallVerdict} swapped=${report.channelsSwapped} " +
                        "cVerdict=${report.centerResult?.verdict} cVsL=${report.centerResult?.corrVsLeft} cVsR=${report.centerResult?.corrVsRight} " +
                        "cDet=${report.centerResult?.detectedPulses} cDb=${report.centerResult?.peakRmsDb}"
                )
                _state.update {
                    it.copy(
                        closeMicPhase = CloseMicPhase.DONE,
                        closeMicStatus = report.headline,
                        closeMicProgress = 1f,
                        closeMicReport = report
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        closeMicPhase = CloseMicPhase.ERROR,
                        closeMicStatus = "Center capture failed",
                        errorMessage = e.message ?: "Unexpected audio error."
                    )
                }
            }
        }
    }

    fun toggleManualTone(kind: ManualSignalKind) {
        if (_state.value.activeManualSignal == kind) {
            stopManualTone()
            return
        }
        stopManualTone()
        try {
            val pcm = TestSignals.buildManualTone(kind, amplitude = _state.value.manualVolume)
            val track = AudioHardware.createStereoTrack(pcm, looping = true)
            manualTrack = track
            track.play()
            _state.update { it.copy(activeManualSignal = kind, errorMessage = null) }
        } catch (e: Exception) {
            _state.update { it.copy(errorMessage = e.message ?: "Could not play tone.") }
        }
    }

    fun setManualVolume(value: Float) {
        val clamped = value.coerceIn(0.05f, 0.85f)
        val active = _state.value.activeManualSignal
        _state.update { it.copy(manualVolume = clamped) }
        if (active != null) {
            toggleManualTone(active) // stop
            toggleManualTone(active) // restart at new level
        }
    }

    fun stopManualTone() {
        TestRunner.safeReleaseTrack(manualTrack)
        manualTrack = null
        _state.update { it.copy(activeManualSignal = null) }
    }

    fun cancelActiveTest() {
        activeJob?.cancel()
        activeJob = null
        _state.update {
            it.copy(
                isRunning = false,
                stage = com.phasecheck.app.audio.TestStage.IDLE,
                statusMessage = "Cancelled.",
                progress = 0f,
                closeMicPhase = if (it.closeMicPhase == CloseMicPhase.MEASURING_LEFT ||
                    it.closeMicPhase == CloseMicPhase.MEASURING_RIGHT ||
                    it.closeMicPhase == CloseMicPhase.MEASURING_CENTER
                ) CloseMicPhase.IDLE else it.closeMicPhase
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeJob?.cancel()
        TestRunner.safeReleaseTrack(manualTrack)
    }
}
