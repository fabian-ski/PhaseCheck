package com.phasecheck.app.audio

enum class PolarityVerdict {
    IN_PHASE,
    OUT_OF_PHASE,
    INCONCLUSIVE
}

enum class OverallVerdict {
    PASS,
    POLARITY_SWAPPED,
    CHANNELS_SWAPPED,
    SPEAKER_MISSING,
    LEVEL_IMBALANCE,
    INCONCLUSIVE
}

enum class ChannelConfirm {
    UNANSWERED,
    MATCHED,
    SWAPPED
}

enum class TestMode {
    DIRECT,
    TV_LISTEN,
    CLOSE_MIC,
    MANUAL
}

enum class TestStage {
    IDLE,
    REQUESTING_PERMISSION,
    PLAYING_INTRO,
    WAITING_FOR_LEFT_MARKER,
    CAPTURING_LEFT,
    WAITING_FOR_RIGHT_MARKER,
    CAPTURING_RIGHT,
    WAITING_FOR_PHASE_MARKER,
    CAPTURING_PHASE,
    ANALYZING,
    DONE,
    ERROR
}

enum class CloseMicPhase {
    IDLE,
    POSITION_LEFT_READY,
    MEASURING_LEFT,
    POSITION_RIGHT_READY,
    MEASURING_RIGHT,
    POSITION_CENTER_READY,
    MEASURING_CENTER,
    ANALYZING,
    DONE,
    ERROR
}

data class PulseCapture(
    val detectedCount: Int,
    val expectedCount: Int,
    val averageWaveform: FloatArray,
    val templateCorrelation: Float,
    val peakRmsDb: Float,
    val snrDb: Float,
    val confidence: Float
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PulseCapture) return false
        return detectedCount == other.detectedCount &&
            expectedCount == other.expectedCount &&
            averageWaveform.contentEquals(other.averageWaveform) &&
            templateCorrelation == other.templateCorrelation &&
            peakRmsDb == other.peakRmsDb &&
            snrDb == other.snrDb &&
            confidence == other.confidence
    }

    override fun hashCode(): Int {
        var result = detectedCount
        result = 31 * result + expectedCount
        result = 31 * result + averageWaveform.contentHashCode()
        result = 31 * result + templateCorrelation.hashCode()
        result = 31 * result + peakRmsDb.hashCode()
        result = 31 * result + snrDb.hashCode()
        result = 31 * result + confidence.hashCode()
        return result
    }
}

data class PhaseBandResult(
    val name: String,
    val fLow: Double,
    val fHigh: Double,
    val inPhaseDb: Float,
    val outPhaseDb: Float,
    val deltaDb: Float, // positive => in-phase louder (wired correctly)
    val verdict: PolarityVerdict
)

data class PulsePolarityResult(
    val verdict: PolarityVerdict,
    val correlation: Float, // signed peak cross-correlation L vs R
    val oppositePeak: Float, // magnitude of opposite-sign peak
    val confidence: Float, // 0..1
    val leftPulse: PulseCapture,
    val rightPulse: PulseCapture
)

data class FullTestReport(
    val mode: TestMode,
    val leftPresent: Boolean,
    val rightPresent: Boolean,
    val leftPresenceDb: Float,
    val rightPresenceDb: Float,
    val noiseFloorDb: Float,
    val balanceDb: Float, // left - right
    val phaseBands: List<PhaseBandResult>,
    val combinedPhaseDeltaDb: Float,
    val phaseSumVerdict: PolarityVerdict,
    val pulsePolarity: PulsePolarityResult?,
    val overallVerdict: OverallVerdict,
    val headline: String,
    val summary: String,
    val recommendations: List<String>,
    val channelConfirm: ChannelConfirm = ChannelConfirm.UNANSWERED,
    val usedUnprocessedMic: Boolean = false
)

data class CenterCheckResult(
    val verdict: PolarityVerdict,
    val detectedPulses: Int,
    val expectedPulses: Int,
    val peakRmsDb: Float,
    val snrDb: Float,
    val corrVsLeft: Float,
    val corrVsRight: Float,
    val centerWaveform: FloatArray,
    val markerInfo: String = ""
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CenterCheckResult) return false
        return verdict == other.verdict &&
            detectedPulses == other.detectedPulses &&
            expectedPulses == other.expectedPulses &&
            peakRmsDb == other.peakRmsDb &&
            snrDb == other.snrDb &&
            corrVsLeft == other.corrVsLeft &&
            corrVsRight == other.corrVsRight &&
            centerWaveform.contentEquals(other.centerWaveform) &&
            markerInfo == other.markerInfo
    }

    override fun hashCode(): Int {
        var result = verdict.hashCode()
        result = 31 * result + detectedPulses
        result = 31 * result + expectedPulses
        result = 31 * result + peakRmsDb.hashCode()
        result = 31 * result + snrDb.hashCode()
        result = 31 * result + corrVsLeft.hashCode()
        result = 31 * result + corrVsRight.hashCode()
        result = 31 * result + centerWaveform.contentHashCode()
        result = 31 * result + markerInfo.hashCode()
        return result
    }
}

data class CloseMicReport(
    val leftAtLeftDb: Float,
    val rightAtLeftDb: Float,
    val leftAtRightDb: Float,
    val rightAtRightDb: Float,
    val channelsSwapped: Boolean?, // null if inconclusive separation
    val separationLeftDb: Float,
    val separationRightDb: Float,
    val pulsePolarity: PulsePolarityResult,
    val centerResult: CenterCheckResult? = null,
    val overallVerdict: OverallVerdict,
    val headline: String,
    val summary: String,
    val recommendations: List<String>,
    val usedUnprocessedMic: Boolean = false,
    val leftMicSourceMarkers: String = "",
    val rightMicSourceMarkers: String = ""
)

data class LiveMetrics(
    val rmsDb: Float = -90f,
    val peakLevel: Float = 0f,
    val waveform: FloatArray = FloatArray(128)
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiveMetrics) return false
        return rmsDb == other.rmsDb &&
            peakLevel == other.peakLevel &&
            waveform.contentEquals(other.waveform)
    }

    override fun hashCode(): Int {
        var result = rmsDb.hashCode()
        result = 31 * result + peakLevel.hashCode()
        result = 31 * result + waveform.contentHashCode()
        return result
    }
}
