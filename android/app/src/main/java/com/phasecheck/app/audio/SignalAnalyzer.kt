package com.phasecheck.app.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin acoustic DSP engine (zero Android framework dependencies).
 *
 * Key properties:
 *  - Decimated normalized cross-correlation (NCC) matched filter for orthogonal
 *    chirp markers (left/right/phase) — immune to Bluetooth, HDMI, and TV latency.
 *  - Coherent averaging of 5 (full) or 7 (close-mic) asymmetric DC-balanced pulses
 *    for ~+7 to +8.5 dB SNR boost before cross-correlation polarity comparison.
 *  - Relative L-vs-R pulse polarity check (immune to phone mic / amp global inversion).
 *  - 3-band Butterworth-filtered RMS comparison of In-Phase (L+R) vs Out-of-Phase (L-R)
 *    energy across 100-360 Hz to defeat single-frequency room standing-wave nulls.
 */
object SignalAnalyzer {
    private const val SR = TestSignals.SAMPLE_RATE
    private const val CHIRP_DECIM = 4 // 48 kHz -> 12 kHz (Nyquist 6 kHz > 4.5 kHz)

    private val leftChirpDecim: FloatArray by lazy { normalizeZeroMean(decimate(TestSignals.leftMarker, CHIRP_DECIM)) }
    private val rightChirpDecim: FloatArray by lazy { normalizeZeroMean(decimate(TestSignals.rightMarker, CHIRP_DECIM)) }
    private val phaseChirpDecim: FloatArray by lazy { normalizeZeroMean(decimate(TestSignals.phaseMarker, CHIRP_DECIM)) }

    private val pulseTemplateNorm: FloatArray by lazy { normalizeZeroMean(TestSignals.pulseTemplate) }

    /** Iterative in-place radix-2 Cooley-Tukey FFT (zero deps, pure Kotlin). */
    private fun fft(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
        val n = re.size
        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        val sign = if (inverse) 1.0 else -1.0
        while (len <= n) {
            val ang = sign * 2.0 * PI / len
            val wLenRe = cos(ang)
            val wLenIm = sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                val half = len shr 1
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }
        if (inverse) {
            val invN = 1.0 / n
            for (i in 0 until n) {
                re[i] *= invN
                im[i] *= invN
            }
        }
    }

    /**
     * Exact sample-by-sample normalized cross-correlation (step = 1 at 12 kHz)
     * via overlap-save radix-2 FFT. Never skips sharp linear-FM chirp peaks,
     * and runs in ~15-25 ms for a 30-second recording.
     */
    private fun findMarkerFft(
        sigDecim: FloatArray,
        tpl: FloatArray,
        minScore: Float
    ): Pair<Int, Float>? {
        val m = tpl.size
        val n = sigDecim.size
        if (n < m) return null

        // Prefix sums for exact local mean removal & energy normalization
        val cumSum = DoubleArray(n + 1)
        val cumSq = DoubleArray(n + 1)
        for (i in 0 until n) {
            val v = sigDecim[i].toDouble()
            cumSum[i + 1] = cumSum[i] + v
            cumSq[i + 1] = cumSq[i] + v * v
        }

        // Choose FFT size comfortably larger than template length (constant low memory)
        var fftSize = 1024
        while (fftSize < m * 2) fftSize = fftSize shl 1
        fftSize = maxOf(fftSize, 8192)
        val validOut = fftSize - m + 1

        // Precompute FFT of time-reversed template (since tpl is already zero-mean & unit L2 norm)
        val tplRe = DoubleArray(fftSize)
        val tplIm = DoubleArray(fftSize)
        for (k in 0 until m) {
            tplRe[k] = tpl[m - 1 - k].toDouble()
        }
        fft(tplRe, tplIm, inverse = false)

        val bufRe = DoubleArray(fftSize)
        val bufIm = DoubleArray(fftSize)
        var bestScore = 0f
        var bestIdx = -1
        val limit = n - m
        var pos = 0

        while (pos <= limit) {
            val copyLen = minOf(fftSize, n - pos)
            bufRe.fill(0.0)
            bufIm.fill(0.0)
            for (i in 0 until copyLen) {
                bufRe[i] = sigDecim[pos + i].toDouble()
            }
            fft(bufRe, bufIm, inverse = false)
            for (i in 0 until fftSize) {
                val ar = bufRe[i]; val ai = bufIm[i]
                val br = tplRe[i]; val bi = tplIm[i]
                bufRe[i] = ar * br - ai * bi
                bufIm[i] = ar * bi + ai * br
            }
            fft(bufRe, bufIm, inverse = true)

            // Valid linear cross-correlation for start index idx = pos + localStart
            // sits at FFT index (m - 1 + localStart)
            val maxLocal = minOf(validOut - 1, limit - pos)
            for (local in 0..maxLocal) {
                val idx = pos + local
                val end = idx + m
                val winSum = cumSum[end] - cumSum[idx]
                val mean = winSum / m
                val winSq = (cumSq[end] - cumSq[idx]) - (winSum * mean)
                if (winSq < 1e-6) continue
                // Because tpl is zero-mean, dot(sig - mean, tpl) == dot(sig, tpl)
                val dot = bufRe[m - 1 + local]
                val score = (abs(dot) / sqrt(winSq)).toFloat()
                if (score > bestScore) {
                    bestScore = score
                    bestIdx = idx
                }
            }
            pos += validOut
        }

        return if (bestIdx >= 0 && bestScore >= minScore) bestIdx to bestScore else null
    }

    fun decimate(samples: FloatArray, factor: Int): FloatArray {
        if (factor <= 1) return samples.copyOf()
        val outLen = samples.size / factor
        val out = FloatArray(outLen)
        // Simple boxcar anti-alias average before subsampling (gentle lowpass above Nyquist/2)
        for (i in 0 until outLen) {
            var sum = 0f
            val base = i * factor
            for (k in 0 until factor) {
                sum += samples[base + k]
            }
            out[i] = sum / factor
        }
        return out
    }

    fun normalizeZeroMean(input: FloatArray): FloatArray {
        if (input.isEmpty()) return FloatArray(0)
        var mean = 0.0
        for (v in input) mean += v
        mean /= input.size
        var energy = 0.0
        val out = FloatArray(input.size)
        for (i in input.indices) {
            val d = input[i] - mean
            out[i] = d.toFloat()
            energy += d * d
        }
        val norm = sqrt(energy).toFloat()
        if (norm > 1e-8f) {
            for (i in out.indices) out[i] /= norm
        }
        return out
    }

    fun rmsDb(samples: FloatArray, start: Int = 0, end: Int = samples.size): Float {
        val lo = start.coerceIn(0, samples.size)
        val hi = end.coerceIn(lo, samples.size)
        val count = hi - lo
        if (count <= 0) return -90f
        var sumSq = 0.0
        for (i in lo until hi) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        val rms = sqrt(sumSq / count)
        return if (rms <= 1e-5) -90f else (20.0 * log10(rms)).toFloat().coerceAtLeast(-90f)
    }

    /** 2nd-order Butterworth bandpass biquad (RBJ cookbook, constant 0 dB peak gain). */
    class BandpassFilter(fLow: Double, fHigh: Double, sampleRate: Int = SR) {
        private val b0: Double
        private val b1: Double
        private val b2: Double
        private val a1: Double
        private val a2: Double

        init {
            val f0 = sqrt(fLow * fHigh)
            val bw = (fHigh - fLow).coerceAtLeast(10.0)
            val q = (f0 / bw).coerceIn(0.4, 20.0)
            val w0 = 2.0 * PI * f0 / sampleRate
            val alpha = sin(w0) / (2.0 * q)
            val cosW0 = cos(w0)
            val a0 = 1.0 + alpha
            b0 = alpha / a0
            b1 = 0.0
            b2 = -alpha / a0
            a1 = (-2.0 * cosW0) / a0
            a2 = (1.0 - alpha) / a0
        }

        /** Forward-backward (zero-phase) filtering isn't needed for RMS energy, single pass is clean. */
        fun process(input: FloatArray): FloatArray {
            val out = FloatArray(input.size)
            var x1 = 0.0
            var x2 = 0.0
            var y1 = 0.0
            var y2 = 0.0
            for (i in input.indices) {
                val x0 = input[i].toDouble()
                val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                x2 = x1
                x1 = x0
                y2 = y1
                y1 = y0
                out[i] = y0.toFloat()
            }
            return out
        }
    }

    data class MarkerMatch(
        val sampleIndex: Int, // start index in 48 kHz input buffer
        val score: Float // absolute NCC score 0..1
    )

    private fun chirpTemplateFor(kind: MarkerKind): FloatArray = when (kind) {
        MarkerKind.LEFT -> leftChirpDecim
        MarkerKind.RIGHT -> rightChirpDecim
        MarkerKind.PHASE -> phaseChirpDecim
    }

    enum class MarkerKind { LEFT, RIGHT, PHASE }

    /**
     * Finds the strongest occurrence of a marker chirp inside [startSample, endSample).
     * Returns null if best absolute NCC score stays below [minScore].
     */
    fun findMarker(
        mono48k: FloatArray,
        kind: MarkerKind,
        startSample: Int = 0,
        endSample: Int = mono48k.size,
        minScore: Float = 0.24f
    ): MarkerMatch? {
        val lo = startSample.coerceIn(0, mono48k.size)
        val hi = endSample.coerceIn(lo, mono48k.size)
        val tpl = chirpTemplateFor(kind)
        if (hi - lo < tpl.size * CHIRP_DECIM + CHIRP_DECIM * 10) return null

        val sigDecim = decimate(mono48k.copyOfRange(lo, hi), CHIRP_DECIM)
        val (bestIdx, bestScore) = findMarkerFft(sigDecim, tpl, minScore) ?: return null
        return MarkerMatch(sampleIndex = lo + bestIdx * CHIRP_DECIM, score = bestScore)
    }

    /**
     * Checks the latest tail window (~0.48 s) for real-time passive TV sync marker detection.
     */
    fun detectMarkerInWindow(
        window48k: FloatArray,
        kind: MarkerKind,
        minScore: Float = 0.28f
    ): MarkerMatch? = findMarker(
        mono48k = window48k,
        kind = kind,
        startSample = 0,
        endSample = window48k.size,
        minScore = minScore
    )

    /**
     * Extracts and coherently averages [expectedCount] asymmetric pulses starting around
     * [firstPulseExpectedSample] spaced by [periodS].
     *
     * Uses phase-invariant periodic comb energy stacking FIRST (immune to speaker port,
     * Bluetooth codec, and phone mic high-pass phase rotation!), then refines each pulse
     * against the stacked real speaker waveform rather than demanding a high correlation
     * against the synthetic ideal pulse template.
     */
    fun analyzePulseSet(
        mono48k: FloatArray,
        firstPulseExpectedSample: Int,
        expectedCount: Int,
        periodS: Double,
        searchRadiusSamples: Int = (0.22 * SR).roundToInt(),
        noiseFloorDb: Float = -65f,
        bandLowHz: Double = 60.0,
        bandHighHz: Double = 2000.0
    ): PulseCapture {
        val periodSamples = (periodS * SR).roundToInt()
        val energyWin = (0.016 * SR).roundToInt() // 16 ms transient capture window
        val preWin = (0.008 * SR).roundToInt()    // 8 ms pre-padding before detected pulse peak
        val postWin = (0.032 * SR).roundToInt()   // 32 ms tail to hold full real woofer/port decay
        val avgLen = preWin + postWin             // 40 ms (1,920 samples)

        if (mono48k.size < periodSamples || expectedCount <= 0) {
            return PulseCapture(0, expectedCount, FloatArray(avgLen), 0f, -90f, 0f, 0f)
        }

        // Bandpass keeps woofer/midrange transient while rejecting hum & hiss
        // (Center comparisons narrow to 80-800 Hz to skip tweeter/crossover differences across lines)
        val bp = BandpassFilter(fLow = bandLowHz, fHigh = bandHighHz, sampleRate = SR)
        val spanStart = (firstPulseExpectedSample - searchRadiusSamples - avgLen).coerceIn(0, mono48k.size)
        val spanEnd = (firstPulseExpectedSample + expectedCount * periodSamples + searchRadiusSamples + avgLen)
            .coerceIn(spanStart, mono48k.size)
        val filtered = bp.process(mono48k.copyOfRange(spanStart, spanEnd))

        // Prefix sum of squared energy across filtered span for O(1) window energy queries
        val cumSq = DoubleArray(filtered.size + 1)
        for (i in filtered.indices) {
            val v = filtered[i].toDouble()
            cumSq[i + 1] = cumSq[i] + v * v
        }

        fun windowEnergy(start: Int, len: Int): Double {
            val lo = start.coerceIn(0, filtered.size)
            val hi = (start + len).coerceIn(lo, filtered.size)
            return cumSq[hi] - cumSq[lo]
        }

        // Step 1: Phase-invariant periodic comb stacking across all expected pulse slots
        val baseExpected = firstPulseExpectedSample - spanStart
        var bestOffset = 0
        var bestStackedEnergy = -1.0
        val step = 12 // 0.25 ms hop
        var off = -searchRadiusSamples
        while (off <= searchRadiusSamples) {
            var stacked = 0.0
            var validSlots = 0
            for (k in 0 until expectedCount) {
                val idx = baseExpected + k * periodSamples + off
                if (idx >= 0 && idx + energyWin <= filtered.size) {
                    stacked += windowEnergy(idx, energyWin)
                    validSlots++
                }
            }
            if (validSlots > 0) {
                val avgE = stacked / validSlots
                if (avgE > bestStackedEnergy) {
                    bestStackedEnergy = avgE
                    bestOffset = off
                }
            }
            off += step
        }

        // Also estimate local quiet inter-pulse noise floor (between +0.18 s and +0.34 s after pulse)
        val gapStartOff = (0.18 * SR).roundToInt()
        val gapLen = (0.14 * SR).roundToInt()
        var gapEnergySum = 0.0
        var gapSamples = 0
        for (k in 0 until expectedCount) {
            val gIdx = baseExpected + k * periodSamples + bestOffset + gapStartOff
            if (gIdx >= 0 && gIdx + gapLen <= filtered.size) {
                gapEnergySum += windowEnergy(gIdx, gapLen)
                gapSamples += gapLen
            }
        }
        val localNoiseRms = if (gapSamples > 200) sqrt(gapEnergySum / gapSamples) else 1e-5
        val localNoiseDb = if (localNoiseRms <= 1e-5) noiseFloorDb else (20.0 * log10(localNoiseRms)).toFloat()
        val effectiveNoiseDb = maxOf(noiseFloorDb, localNoiseDb)

        // Step 2: Check peak RMS at comb-aligned slots & build initial real-waveform prototype
        val slotIndices = ArrayList<Int>(expectedCount)
        val slotDb = ArrayList<Float>(expectedCount)
        val proto = DoubleArray(avgLen)
        var peakRmsMax = -90f

        for (k in 0 until expectedCount) {
            val idx = baseExpected + k * periodSamples + bestOffset
            if (idx < preWin || idx + postWin > filtered.size) continue
            val winE = windowEnergy(idx, energyWin)
            val rms = sqrt(winE / energyWin)
            val db = if (rms <= 1e-5) -90f else (20.0 * log10(rms)).toFloat()
            val snr = db - localNoiseDb
            if (db > peakRmsMax) peakRmsMax = db
            if (snr >= 3.5f && db > -64f) {
                slotIndices.add(idx)
                slotDb.add(db)
                val norm = sqrt(windowEnergy(idx - preWin, avgLen)).coerceAtLeast(1e-6)
                for (j in 0 until avgLen) {
                    proto[j] += filtered[idx - preWin + j] / norm
                }
            }
        }

        if (slotIndices.isEmpty()) {
            return PulseCapture(
                detectedCount = 0,
                expectedCount = expectedCount,
                averageWaveform = FloatArray(avgLen),
                templateCorrelation = 0f,
                peakRmsDb = peakRmsMax,
                snrDb = (peakRmsMax - effectiveNoiseDb).coerceAtLeast(0f),
                confidence = 0f
            )
        }

        // Step 3: Fine-align each detected pulse (+/- 6 ms) against the real prototype waveform
        // to eliminate minor Bluetooth jitter before final coherent averaging
        val protoNorm = normalizeZeroMean(FloatArray(avgLen) { proto[it].toFloat() })
        val refinedAccum = DoubleArray(avgLen)
        val refineRadius = (0.006 * SR).roundToInt() // +/- 6 ms
        var sumSelfCorr = 0.0

        for (baseIdx in slotIndices) {
            val idealStart = baseIdx - preWin
            var bestLag = 0
            var bestCorr = -1.0
            for (lag in -refineRadius..refineRadius step 2) {
                val s = idealStart + lag
                if (s < 0 || s + avgLen > filtered.size) continue
                var dot = 0.0
                var sq = 0.0
                for (j in 0 until avgLen step 2) {
                    val v = filtered[s + j].toDouble()
                    dot += v * protoNorm[j]
                    sq += v * v
                }
                if (sq < 1e-8) continue
                val c = dot / sqrt(sq)
                if (c > bestCorr) {
                    bestCorr = c
                    bestLag = lag
                }
            }
            val s = (idealStart + bestLag).coerceIn(0, filtered.size - avgLen)
            val norm = sqrt(windowEnergy(s, avgLen)).coerceAtLeast(1e-6)
            for (j in 0 until avgLen) {
                refinedAccum[j] += filtered[s + j] / norm
            }
            sumSelfCorr += bestCorr.coerceAtLeast(0.0)
        }

        val detected = slotIndices.size
        val avg = normalizeZeroMean(FloatArray(avgLen) { (refinedAccum[it] / detected).toFloat() })

        // Compute best signed correlation vs synthetic ideal pulse (informational only!)
        val tpl = pulseTemplateNorm
        var bestTplCorr = 0f
        var bestTplAbs = -1f
        for (lag in 0..(avg.size - tpl.size).coerceAtLeast(0) step 2) {
            var dot = 0.0
            for (j in tpl.indices) {
                dot += avg[lag + j] * tpl[j]
            }
            val c = dot.toFloat()
            if (abs(c) > bestTplAbs) {
                bestTplAbs = abs(c)
                bestTplCorr = c
            }
        }

        val meanSelfCorr = (sumSelfCorr / detected).toFloat()
        val snrDb = (peakRmsMax - localNoiseDb).coerceAtLeast(0f)
        val detectionRatio = detected.toFloat() / expectedCount.coerceAtLeast(1)
        val confidence = (0.45f * detectionRatio + 0.55f * meanSelfCorr.coerceIn(0f, 1f)).coerceIn(0f, 1f)

        return PulseCapture(
            detectedCount = detected,
            expectedCount = expectedCount,
            averageWaveform = avg,
            templateCorrelation = bestTplCorr,
            peakRmsDb = peakRmsMax,
            snrDb = snrDb,
            confidence = confidence
        )
    }

    /**
     * Compares coherent-averaged LEFT and RIGHT real speaker pulses to determine
     * relative polarity (+ / + vs + / -). Immune to chain-wide absolute inversion,
     * speaker port phase shift, Bluetooth codec delay, and phone mic high-pass filtering.
     */
    fun comparePulsePolarity(left: PulseCapture, right: PulseCapture, maxLagSamples: Int = 960): PulsePolarityResult {
        if (left.detectedCount < 2 || right.detectedCount < 2) {
            return PulsePolarityResult(
                verdict = PolarityVerdict.INCONCLUSIVE,
                correlation = 0f,
                oppositePeak = 0f,
                confidence = 0f,
                leftPulse = left,
                rightPulse = right
            )
        }

        val a = normalizeZeroMean(left.averageWaveform)
        val b = normalizeZeroMean(right.averageWaveform)
        val n = minOf(a.size, b.size)

        var maxPos = -1f
        var minNeg = 1f

        for (lag in -maxLagSamples..maxLagSamples) {
            var dot = 0.0
            for (i in 0 until n) {
                val j = i + lag
                if (j in 0 until n) {
                    dot += a[i] * b[j]
                }
            }
            val c = dot.toFloat()
            if (c > maxPos) maxPos = c
            if (c < minNeg) minNeg = c
        }

        val absPos = maxPos.coerceAtLeast(0f)
        val absNeg = (-minNeg).coerceAtLeast(0f)
        val dominantMag = maxOf(absPos, absNeg)
        val oppositeMag = minOf(absPos, absNeg)
        val signedCorr = if (absPos >= absNeg) maxPos else minNeg
        val marginRatio = dominantMag / oppositeMag.coerceAtLeast(0.05f)

        val verdict = when {
            dominantMag >= 0.42f && marginRatio >= 1.20f && signedCorr > 0f -> PolarityVerdict.IN_PHASE
            dominantMag >= 0.42f && marginRatio >= 1.20f && signedCorr < 0f -> PolarityVerdict.OUT_OF_PHASE
            else -> PolarityVerdict.INCONCLUSIVE
        }

        val conf = (dominantMag.coerceIn(0f, 1f) * ((marginRatio - 1f) / 1.5f).coerceIn(0f, 1f))
            .coerceIn(0f, 1f)

        return PulsePolarityResult(
            verdict = verdict,
            correlation = signedCorr,
            oppositePeak = oppositeMag,
            confidence = conf,
            leftPulse = left,
            rightPulse = right
        )
    }

    /**
     * Evaluates a single low-mid phase band (in-phase L+R vs out-of-phase L-R),
     * measuring only the inner 70% of each burst after bandpass filtering.
     */
    fun analyzePhaseBand(
        mono48k: FloatArray,
        spec: TestSignals.PhaseBandSpec,
        inStartSample: Int,
        outStartSample: Int,
        burstDurationS: Double = TestSignals.PHASE_BURST_DURATION_S
    ): PhaseBandResult {
        val len = (burstDurationS * SR).roundToInt()
        val trim = (len * 0.15).roundToInt()
        val bp = BandpassFilter(fLow = spec.fLow * 0.90, fHigh = spec.fHigh * 1.10, sampleRate = SR)

        val inLo = inStartSample.coerceIn(0, mono48k.size)
        val inHi = (inStartSample + len).coerceIn(inLo, mono48k.size)
        val inFilt = bp.process(mono48k.copyOfRange(inLo, inHi))
        val inDb = rmsDb(inFilt, trim, (inFilt.size - trim).coerceAtLeast(trim))

        val outLo = outStartSample.coerceIn(0, mono48k.size)
        val outHi = (outStartSample + len).coerceIn(outLo, mono48k.size)
        val outFilt = bp.process(mono48k.copyOfRange(outLo, outHi))
        val outDb = rmsDb(outFilt, trim, (outFilt.size - trim).coerceAtLeast(trim))

        val deltaDb = inDb - outDb
        val verdict = when {
            deltaDb >= 2.0f -> PolarityVerdict.IN_PHASE
            deltaDb <= -2.0f -> PolarityVerdict.OUT_OF_PHASE
            else -> PolarityVerdict.INCONCLUSIVE
        }

        return PhaseBandResult(
            name = spec.name,
            fLow = spec.fLow,
            fHigh = spec.fHigh,
            inPhaseDb = inDb,
            outPhaseDb = outDb,
            deltaDb = deltaDb,
            verdict = verdict
        )
    }

    /**
     * Evaluates a full couch/TV recording anchored at the 3 detected marker sample positions.
     */
    fun analyzeFullRecording(
        mono48k: FloatArray,
        mode: TestMode,
        leftMarkerSample: Int,
        rightMarkerSample: Int,
        phaseMarkerSample: Int,
        channelConfirm: ChannelConfirm = ChannelConfirm.UNANSWERED,
        usedUnprocessedMic: Boolean = false
    ): FullTestReport {
        // Estimate ambient noise floor from quiet gap right before left marker
        val noiseEnd = (leftMarkerSample - (0.10 * SR).roundToInt()).coerceIn(0, mono48k.size)
        val noiseStart = (noiseEnd - (0.45 * SR).roundToInt()).coerceIn(0, noiseEnd)
        val noiseFloorDb = if (noiseEnd - noiseStart > 480) {
            rmsDb(mono48k, noiseStart, noiseEnd)
        } else {
            -65f
        }

        val presenceBp = BandpassFilter(fLow = 180.0, fHigh = 4500.0, sampleRate = SR)
        val presOffset = (TestSignals.FULL_PRESENCE_OFFSET_S * SR).roundToInt()
        val presLen = (TestSignals.FULL_PRESENCE_DURATION_S * SR).roundToInt()
        val presTrim = (presLen * 0.12).roundToInt()

        fun measurePresence(markerSample: Int): Float {
            val lo = (markerSample + presOffset).coerceIn(0, mono48k.size)
            val hi = (lo + presLen).coerceIn(lo, mono48k.size)
            if (hi - lo < presTrim * 2 + 100) return -90f
            val filtered = presenceBp.process(mono48k.copyOfRange(lo, hi))
            return rmsDb(filtered, presTrim, filtered.size - presTrim)
        }

        val leftPresenceDb = measurePresence(leftMarkerSample)
        val rightPresenceDb = measurePresence(rightMarkerSample)
        val presenceNoiseFloor = run {
            if (noiseEnd - noiseStart > 480) {
                rmsDb(presenceBp.process(mono48k.copyOfRange(noiseStart, noiseEnd)))
            } else {
                -65f
            }
        }
        val leftPresent = (leftPresenceDb - presenceNoiseFloor) >= 8.0f && leftPresenceDb > -58f
        val rightPresent = (rightPresenceDb - presenceNoiseFloor) >= 8.0f && rightPresenceDb > -58f
        val balanceDb = leftPresenceDb - rightPresenceDb

        // Analyze pulses on L & R
        val firstPulseOffset = (TestSignals.MARKER_OFFSET_TO_PAYLOAD_S * SR).roundToInt()
        val leftPulse = analyzePulseSet(
            mono48k = mono48k,
            firstPulseExpectedSample = leftMarkerSample + firstPulseOffset,
            expectedCount = TestSignals.FULL_PULSE_COUNT,
            periodS = TestSignals.FULL_PULSE_PERIOD_S,
            noiseFloorDb = noiseFloorDb
        )
        val rightPulse = analyzePulseSet(
            mono48k = mono48k,
            firstPulseExpectedSample = rightMarkerSample + firstPulseOffset,
            expectedCount = TestSignals.FULL_PULSE_COUNT,
            periodS = TestSignals.FULL_PULSE_PERIOD_S,
            noiseFloorDb = noiseFloorDb
        )
        val pulsePolarity = comparePulsePolarity(leftPulse, rightPulse)

        // Analyze 3-band In-Phase vs Out-of-Phase sum check
        val phaseBands = ArrayList<PhaseBandResult>(TestSignals.PHASE_BANDS.size)
        var cursorOffsetS = TestSignals.MARKER_OFFSET_TO_PAYLOAD_S
        for (spec in TestSignals.PHASE_BANDS) {
            val inSample = phaseMarkerSample + (cursorOffsetS * SR).roundToInt()
            val outSample = inSample + ((TestSignals.PHASE_BURST_DURATION_S + TestSignals.PHASE_IN_OUT_GAP_S) * SR).roundToInt()
            phaseBands.add(analyzePhaseBand(mono48k, spec, inSample, outSample))
            cursorOffsetS += TestSignals.PHASE_BURST_DURATION_S +
                TestSignals.PHASE_IN_OUT_GAP_S +
                TestSignals.PHASE_BURST_DURATION_S +
                TestSignals.PHASE_BETWEEN_BANDS_GAP_S
        }

        // Combined delta = median + average blend for robustness against one room null
        val sortedDeltas = phaseBands.map { it.deltaDb }.sorted()
        val medianDelta = sortedDeltas[sortedDeltas.size / 2]
        val meanDelta = phaseBands.map { it.deltaDb }.average().toFloat()
        val combinedDelta = 0.5f * medianDelta + 0.5f * meanDelta
        val inVotes = phaseBands.count { it.verdict == PolarityVerdict.IN_PHASE }
        val outVotes = phaseBands.count { it.verdict == PolarityVerdict.OUT_OF_PHASE }

        val phaseSumVerdict = when {
            combinedDelta >= 2.0f && inVotes >= 2 && outVotes == 0 -> PolarityVerdict.IN_PHASE
            combinedDelta <= -2.0f && outVotes >= 2 && inVotes == 0 -> PolarityVerdict.OUT_OF_PHASE
            else -> PolarityVerdict.INCONCLUSIVE
        }

        // Build final verdict combining both tests cleanly
        val (verdict, headline, summary, recs) = synthesizeFullVerdict(
            leftPresent = leftPresent,
            rightPresent = rightPresent,
            balanceDb = balanceDb,
            phaseSumVerdict = phaseSumVerdict,
            combinedDelta = combinedDelta,
            pulsePolarity = pulsePolarity,
            channelConfirm = channelConfirm
        )

        return FullTestReport(
            mode = mode,
            leftPresent = leftPresent,
            rightPresent = rightPresent,
            leftPresenceDb = leftPresenceDb,
            rightPresenceDb = rightPresenceDb,
            noiseFloorDb = presenceNoiseFloor,
            balanceDb = balanceDb,
            phaseBands = phaseBands,
            combinedPhaseDeltaDb = combinedDelta,
            phaseSumVerdict = phaseSumVerdict,
            pulsePolarity = pulsePolarity,
            overallVerdict = verdict,
            headline = headline,
            summary = summary,
            recommendations = recs,
            channelConfirm = channelConfirm,
            usedUnprocessedMic = usedUnprocessedMic
        )
    }

    private data class VerdictText(
        val verdict: OverallVerdict,
        val headline: String,
        val summary: String,
        val recommendations: List<String>
    )

    private fun synthesizeFullVerdict(
        leftPresent: Boolean,
        rightPresent: Boolean,
        balanceDb: Float,
        phaseSumVerdict: PolarityVerdict,
        combinedDelta: Float,
        pulsePolarity: PulsePolarityResult,
        channelConfirm: ChannelConfirm
    ): VerdictText {
        if (!leftPresent || !rightPresent) {
            val missing = when {
                !leftPresent && !rightPresent -> "Neither speaker"
                !leftPresent -> "Left speaker"
                else -> "Right speaker"
            }
            return VerdictText(
                OverallVerdict.SPEAKER_MISSING,
                "$missing not detected",
                "Could not clearly hear both channels above room noise.",
                listOf(
                    "Turn up your receiver volume moderately and make sure it is not muted.",
                    "Check speaker wire terminals on the back of the receiver and speaker.",
                    "Verify your receiver sound mode is set to Stereo or Direct."
                )
            )
        }

        if (channelConfirm == ChannelConfirm.SWAPPED) {
            return VerdictText(
                OverallVerdict.CHANNELS_SWAPPED,
                "Left and Right cables are swapped",
                "Both speakers are playing, but the test tone came from the opposite side.",
                listOf(
                    "Power off your receiver.",
                    "Swap the Front L and Front R speaker cable pairs on the back of the receiver (keep + red with + red and − black with − black).",
                    "Run the test again to confirm polarity."
                )
            )
        }

        // Polarity verdict prefers 3-band phase sum at couch, corroborated by pulse correlation
        val isSwapped = phaseSumVerdict == PolarityVerdict.OUT_OF_PHASE ||
            (phaseSumVerdict == PolarityVerdict.INCONCLUSIVE && pulsePolarity.verdict == PolarityVerdict.OUT_OF_PHASE)
        val isInPhase = phaseSumVerdict == PolarityVerdict.IN_PHASE ||
            (phaseSumVerdict == PolarityVerdict.INCONCLUSIVE && pulsePolarity.verdict == PolarityVerdict.IN_PHASE)

        if (isSwapped) {
            val deltaStr = String.format("%+.1f dB", combinedDelta)
            return VerdictText(
                OverallVerdict.POLARITY_SWAPPED,
                "Polarity inverted (+/− swapped)",
                "Out-of-phase bass played stronger than in-phase ($deltaStr across low-mid bands), meaning one speaker's wires are reversed.",
                listOf(
                    "Power off your receiver.",
                    "Swap the + (red) and − (black) wires on ONLY ONE speaker (either Left or Right — not both).",
                    "Re-run this test to confirm the green in-phase verdict.",
                    "Double-check no stray copper strands touch the opposite binding post."
                )
            )
        }

        if (abs(balanceDb) >= 5.0f) {
            val louder = if (balanceDb > 0) "Left" else "Right"
            val diff = String.format("%.1f dB", abs(balanceDb))
            return VerdictText(
                OverallVerdict.LEVEL_IMBALANCE,
                "$louder speaker is $diff louder",
                "Both speakers responded, but there is a large level difference between them.",
                listOf(
                    "Make sure you held the phone centered between Left and Right speakers.",
                    "Check receiver channel trim levels (Setup → Speakers → Manual Setup → Levels).",
                    "Inspect wire connections and ensure any bi-wire jumper plates on the speakers are tight."
                )
            )
        }

        if (isInPhase) {
            val deltaStr = String.format("%+.1f dB", combinedDelta)
            val pulseNote = when (pulsePolarity.verdict) {
                PolarityVerdict.IN_PHASE -> " Also confirmed by matching asymmetric pulse waveforms."
                PolarityVerdict.OUT_OF_PHASE -> " Note: pulse check disagreed — run Close-Mic Check to be 100% certain."
                PolarityVerdict.INCONCLUSIVE -> ""
            }
            val recs = buildList {
                if (channelConfirm == ChannelConfirm.UNANSWERED) {
                    add("Confirm L/R side below or run Close-Mic Check for automatic L/R swap verification.")
                }
                add("If your receiver's room calibration (e.g. Audyssey) still warns about phase, it can be a false positive from wall reflections — safe to press 'Ignore' once visually verified.")
            }
            return VerdictText(
                OverallVerdict.PASS,
                "Stereo wiring looks good!",
                "Both speakers responded cleanly and summed in-phase ($deltaStr stronger in-phase).$pulseNote",
                recs
            )
        }

        return VerdictText(
            OverallVerdict.INCONCLUSIVE,
            "Result inconclusive",
            "Room reflections or volume kept the phase difference inside the ±2 dB confidence zone (${String.format("%+.1f dB", combinedDelta)}).",
            listOf(
                "Run the Close-Mic Precision Check (20 cm in front of each woofer) — it eliminates room reflections.",
                "Set your receiver to Stereo or Direct (disable Dolby Surround, Virtual, or Multi-Ch Stereo).",
                "Sit centered between the speakers and raise volume slightly in a quiet room."
            )
        )
    }

    private fun estimatePreMarkerNoiseFloor(buf: FloatArray, marker: Int): Float {
        val end = (marker - (0.08 * SR).roundToInt()).coerceIn(0, buf.size)
        val start = (end - (0.35 * SR).roundToInt()).coerceIn(0, end)
        return if (end - start > 400) rmsDb(buf, start, end) else -65f
    }

    /**
     * Analyzes two close-mic recordings:
     *  - [atLeftMic]: phone held ~20 cm in front of physical LEFT speaker
     *  - [atRightMic]: phone held ~20 cm in front of physical RIGHT speaker
     * Automatically detects L/R cable swap AND measures clean near-field relative polarity.
     */
    fun analyzeCloseMicTwoStep(
        atLeftMic: FloatArray,
        atLeftLeftMarker: Int,
        atLeftRightMarker: Int,
        atRightMic: FloatArray,
        atRightLeftMarker: Int,
        atRightRightMarker: Int,
        usedUnprocessedMic: Boolean = false,
        leftMicSourceMarkers: String = "",
        rightMicSourceMarkers: String = ""
    ): CloseMicReport {
        val offset = (TestSignals.MARKER_OFFSET_TO_PAYLOAD_S * SR).roundToInt()
        val nfL = estimatePreMarkerNoiseFloor(atLeftMic, atLeftLeftMarker)
        val nfR = estimatePreMarkerNoiseFloor(atRightMic, atRightLeftMarker)

        val lAtL = analyzePulseSet(atLeftMic, atLeftLeftMarker + offset, TestSignals.CLOSE_PULSE_COUNT, TestSignals.CLOSE_PULSE_PERIOD_S, noiseFloorDb = nfL)
        val rAtL = analyzePulseSet(atLeftMic, atLeftRightMarker + offset, TestSignals.CLOSE_PULSE_COUNT, TestSignals.CLOSE_PULSE_PERIOD_S, noiseFloorDb = nfL)
        val lAtR = analyzePulseSet(atRightMic, atRightLeftMarker + offset, TestSignals.CLOSE_PULSE_COUNT, TestSignals.CLOSE_PULSE_PERIOD_S, noiseFloorDb = nfR)
        val rAtR = analyzePulseSet(atRightMic, atRightRightMarker + offset, TestSignals.CLOSE_PULSE_COUNT, TestSignals.CLOSE_PULSE_PERIOD_S, noiseFloorDb = nfR)

        // Compare loudness of L vs R at each speaker cabinet to detect L/R swap
        val sepLeft = lAtL.peakRmsDb - rAtL.peakRmsDb   // positive if physical LEFT got LEFT signal
        val sepRight = rAtR.peakRmsDb - lAtR.peakRmsDb  // positive if physical RIGHT got RIGHT signal
        val heardClearlyAtLeft = maxOf(lAtL.detectedCount, rAtL.detectedCount) >= 2 && maxOf(lAtL.snrDb, rAtL.snrDb) >= 4f
        val heardClearlyAtRight = maxOf(lAtR.detectedCount, rAtR.detectedCount) >= 2 && maxOf(lAtR.snrDb, rAtR.snrDb) >= 4f

        val swapped: Boolean? = when {
            heardClearlyAtLeft && heardClearlyAtRight && sepLeft >= 3.0f && sepRight >= 3.0f -> false
            heardClearlyAtLeft && heardClearlyAtRight && sepLeft <= -3.0f && sepRight <= -3.0f -> true
            else -> null
        }

        // Pair the strongest capture from physical Left and physical Right for polarity comparison
        val physLeftCapture = if (lAtL.peakRmsDb >= rAtL.peakRmsDb) lAtL else rAtL
        val physRightCapture = if (rAtR.peakRmsDb >= lAtR.peakRmsDb) rAtR else lAtR
        val polarity = comparePulsePolarity(physLeftCapture, physRightCapture, maxLagSamples = 960)

        val (verdict, headline, summary, recs) = when {
            !heardClearlyAtLeft || !heardClearlyAtRight -> VerdictText(
                OverallVerdict.INCONCLUSIVE,
                "Couldn't hear speaker pulses",
                "Heard ${physLeftCapture.detectedCount}/${physLeftCapture.expectedCount} pulses at Left (${String.format("%.0f dB", physLeftCapture.peakRmsDb)}) and ${physRightCapture.detectedCount}/${physRightCapture.expectedCount} at Right (${String.format("%.0f dB", physRightCapture.peakRmsDb)}).",
                listOf(
                    "Turn up your receiver / Bluetooth media volume and make sure it isn't muted.",
                    "Confirm you actually hear the pop sounds coming from your speakers (not the phone speaker).",
                    "Hold the bottom microphone edge ~15–20 cm straight in front of the woofer."
                )
            )
            swapped == true && polarity.verdict == PolarityVerdict.OUT_OF_PHASE -> VerdictText(
                OverallVerdict.CHANNELS_SWAPPED,
                "L/R swapped AND polarity inverted",
                "Both channel assignment and polarity are mismatched between your speakers.",
                listOf(
                    "Power off the receiver.",
                    "Move the Front L speaker cables to Front R and vice versa.",
                    "Swap + (red) and − (black) on ONE speaker only, then re-run this test."
                )
            )
            swapped == true -> VerdictText(
                OverallVerdict.CHANNELS_SWAPPED,
                "Left and Right cables are swapped",
                "The phone heard the Right test signal louder at your Left speaker (and vice versa).",
                listOf(
                    "Power off the receiver.",
                    "Swap the Front L and Front R cable pairs on the back of the receiver.",
                    "Re-run to confirm both L/R position and polarity pass."
                )
            )
            polarity.verdict == PolarityVerdict.OUT_OF_PHASE -> VerdictText(
                OverallVerdict.POLARITY_SWAPPED,
                "Polarity inverted (+/− swapped)",
                "Close-mic pulses from Left and Right are mirror images (r = ${String.format("%.2f", polarity.correlation)}).",
                listOf(
                    "Power off the receiver.",
                    "Swap the + (red) and − (black) wires on ONLY ONE speaker.",
                    "Re-run this Close-Mic Check to confirm matching polarity."
                )
            )
            polarity.verdict == PolarityVerdict.IN_PHASE && swapped == false -> VerdictText(
                OverallVerdict.PASS,
                "Perfectly connected!",
                "Left and Right match their physical positions and share matching woofer polarity (r = ${String.format("%+.2f", polarity.correlation)}).",
                listOf(
                    "You're all set. If room calibration (e.g. Audyssey) still shows a phase warning, it's safe to press 'Ignore' once visually verified."
                )
            )
            polarity.verdict == PolarityVerdict.IN_PHASE -> VerdictText(
                OverallVerdict.PASS,
                "Polarity matches (L/R separation weak)",
                "Woofer pulses match in polarity (r = ${String.format("%+.2f", polarity.correlation)}), though the phone didn't sit close enough for conclusive L/R isolation.",
                listOf(
                    "For automatic L/R verification, hold the phone closer (~15–20 cm from each woofer) at slightly higher volume."
                )
            )
            else -> VerdictText(
                OverallVerdict.INCONCLUSIVE,
                "Pulses heard, shape unclear",
                "Heard both speakers (L: ${String.format("%.0f dB", physLeftCapture.peakRmsDb)}, R: ${String.format("%.0f dB", physRightCapture.peakRmsDb)}), but waveform match was weak (r = ${String.format("%+.2f", polarity.correlation)}).",
                listOf(
                    "Try holding the phone closer (~10–15 cm straight in front of the main woofer, not the tweeter).",
                    "Or run 'From your seat' — its 3-band bass test works even when Bluetooth or room echo distorts pulse shapes."
                )
            )
        }

        return CloseMicReport(
            leftAtLeftDb = lAtL.peakRmsDb,
            rightAtLeftDb = rAtL.peakRmsDb,
            leftAtRightDb = lAtR.peakRmsDb,
            rightAtRightDb = rAtR.peakRmsDb,
            channelsSwapped = swapped,
            separationLeftDb = sepLeft,
            separationRightDb = sepRight,
            pulsePolarity = polarity,
            overallVerdict = verdict,
            headline = headline,
            summary = summary,
            recommendations = recs,
            usedUnprocessedMic = usedUnprocessedMic,
            leftMicSourceMarkers = leftMicSourceMarkers,
            rightMicSourceMarkers = rightMicSourceMarkers
        )
    }

    /**
     * Extends [analyzeCloseMicTwoStep] with a 3rd close-mic pass held ~15-20 cm in front
     * of the Center speaker (played as mono L=R in Dolby Surround / Multi-Ch Stereo).
     *
     * Compares all 3 speakers strictly inside the woofer band (80-800 Hz) so a Center
     * from a different speaker series stays comparable without tweeter/crossover
     * phase differences dominating the correlation.
     */
    fun analyzeCloseMicThreeSpeaker(
        atLeftMic: FloatArray,
        atLeftLeftMarker: Int,
        atLeftRightMarker: Int,
        atRightMic: FloatArray,
        atRightLeftMarker: Int,
        atRightRightMarker: Int,
        atCenterMic: FloatArray,
        atCenterMarker: Int,
        usedUnprocessedMic: Boolean = false,
        leftMicSourceMarkers: String = "",
        rightMicSourceMarkers: String = "",
        centerMicSourceMarkers: String = ""
    ): CloseMicReport {
        val lrBase = analyzeCloseMicTwoStep(
            atLeftMic = atLeftMic,
            atLeftLeftMarker = atLeftLeftMarker,
            atLeftRightMarker = atLeftRightMarker,
            atRightMic = atRightMic,
            atRightLeftMarker = atRightLeftMarker,
            atRightRightMarker = atRightRightMarker,
            usedUnprocessedMic = usedUnprocessedMic,
            leftMicSourceMarkers = leftMicSourceMarkers,
            rightMicSourceMarkers = rightMicSourceMarkers
        )

        val offset = (TestSignals.MARKER_OFFSET_TO_PAYLOAD_S * SR).roundToInt()

        // Extract woofer-band (80-800 Hz) waveforms from L, R, and Center
        val cLow = analyzePulseSet(
            atCenterMic, atCenterMarker + offset, TestSignals.CLOSE_PULSE_COUNT, TestSignals.CLOSE_PULSE_PERIOD_S,
            noiseFloorDb = estimatePreMarkerNoiseFloor(atCenterMic, atCenterMarker),
            bandLowHz = 80.0, bandHighHz = 800.0
        )
        val lAtLStart = if (lrBase.leftAtLeftDb >= lrBase.rightAtLeftDb) atLeftLeftMarker else atLeftRightMarker
        val rAtRStart = if (lrBase.rightAtRightDb >= lrBase.leftAtRightDb) atRightRightMarker else atRightLeftMarker
        val lLow = analyzePulseSet(
            atLeftMic, lAtLStart + offset, TestSignals.CLOSE_PULSE_COUNT, TestSignals.CLOSE_PULSE_PERIOD_S,
            noiseFloorDb = estimatePreMarkerNoiseFloor(atLeftMic, atLeftLeftMarker),
            bandLowHz = 80.0, bandHighHz = 800.0
        )
        val rLow = analyzePulseSet(
            atRightMic, rAtRStart + offset, TestSignals.CLOSE_PULSE_COUNT, TestSignals.CLOSE_PULSE_PERIOD_S,
            noiseFloorDb = estimatePreMarkerNoiseFloor(atRightMic, atRightLeftMarker),
            bandLowHz = 80.0, bandHighHz = 800.0
        )

        val cVsL = comparePulsePolarity(lLow, cLow, maxLagSamples = 960)
        val cVsR = comparePulsePolarity(rLow, cLow, maxLagSamples = 960)

        val centerHeard = cLow.detectedCount >= 2 && cLow.snrDb >= 4f
        val centerVerdict = when {
            !centerHeard -> PolarityVerdict.INCONCLUSIVE
            lrBase.pulsePolarity.verdict == PolarityVerdict.IN_PHASE -> when {
                cVsL.verdict == PolarityVerdict.IN_PHASE && cVsR.verdict == PolarityVerdict.IN_PHASE -> PolarityVerdict.IN_PHASE
                cVsL.verdict == PolarityVerdict.OUT_OF_PHASE && cVsR.verdict == PolarityVerdict.OUT_OF_PHASE -> PolarityVerdict.OUT_OF_PHASE
                cVsL.verdict == PolarityVerdict.IN_PHASE && cVsR.verdict == PolarityVerdict.INCONCLUSIVE -> PolarityVerdict.IN_PHASE
                cVsR.verdict == PolarityVerdict.IN_PHASE && cVsL.verdict == PolarityVerdict.INCONCLUSIVE -> PolarityVerdict.IN_PHASE
                cVsL.verdict == PolarityVerdict.OUT_OF_PHASE && cVsR.verdict == PolarityVerdict.INCONCLUSIVE -> PolarityVerdict.OUT_OF_PHASE
                cVsR.verdict == PolarityVerdict.OUT_OF_PHASE && cVsL.verdict == PolarityVerdict.INCONCLUSIVE -> PolarityVerdict.OUT_OF_PHASE
                else -> PolarityVerdict.INCONCLUSIVE
            }
            else -> PolarityVerdict.INCONCLUSIVE
        }

        val centerResult = CenterCheckResult(
            verdict = centerVerdict,
            detectedPulses = cLow.detectedCount,
            expectedPulses = cLow.expectedCount,
            peakRmsDb = cLow.peakRmsDb,
            snrDb = cLow.snrDb,
            corrVsLeft = cVsL.correlation,
            corrVsRight = cVsR.correlation,
            centerWaveform = cLow.averageWaveform,
            markerInfo = centerMicSourceMarkers
        )

        val (finalVerdict, headline, summary, recs) = when {
            lrBase.overallVerdict != OverallVerdict.PASS -> VerdictText(
                lrBase.overallVerdict,
                lrBase.headline,
                lrBase.summary + " (Fix Left/Right first, then re-check Center.)",
                lrBase.recommendations
            )
            !centerHeard -> VerdictText(
                OverallVerdict.INCONCLUSIVE,
                "Couldn't hear Center speaker clearly",
                "Left & Right look good, but Center only picked up ${cLow.detectedCount}/${cLow.expectedCount} pulses (${String.format("%.0f dB", cLow.peakRmsDb)}).",
                listOf(
                    "Make sure your receiver is switched to Dolby Surround or Multi-Ch Stereo for the Center step.",
                    "Hold the bottom microphone edge ~15–20 cm straight in front of the Center woofer.",
                    "Raise volume slightly and try again."
                )
            )
            centerVerdict == PolarityVerdict.OUT_OF_PHASE -> VerdictText(
                OverallVerdict.POLARITY_SWAPPED,
                "Center speaker wires appear flipped",
                "Left & Right match each other, while Center's woofer pulse is inverted vs both (vs L: ${String.format("%+.2f", cVsL.correlation)}, vs R: ${String.format("%+.2f", cVsR.correlation)}).",
                listOf(
                    "Turn off your receiver.",
                    "Swap the red (+) and black (−) wires on the CENTER speaker only.",
                    "If your Center is from a different speaker series than L/R, double-check with the grille off using Manual → Center Polarity Pop (woofer should jump OUTWARD first).",
                    "Re-run this check to confirm all 3 speakers turn green."
                )
            )
            centerVerdict == PolarityVerdict.IN_PHASE -> VerdictText(
                OverallVerdict.PASS,
                "All 3 speakers wired correctly!",
                "Left, Right, and Center match in the woofer band (Center vs L: ${String.format("%+.2f", cVsL.correlation)}, vs R: ${String.format("%+.2f", cVsR.correlation)}).",
                listOf(
                    "Remember to switch your receiver Sound Mode back to your normal movie/music preset.",
                    "If room calibration (e.g. Audyssey) still warns about phase, it's safe to press 'Ignore' once visually verified."
                )
            )
            else -> VerdictText(
                OverallVerdict.INCONCLUSIVE,
                "Center shape differed from L/R",
                "Left & Right are good, and Center was heard (${String.format("%.0f dB", cLow.peakRmsDb)}), but its woofer pulse didn't match cleanly (vs L: ${String.format("%+.2f", cVsL.correlation)}, vs R: ${String.format("%+.2f", cVsR.correlation)}).",
                listOf(
                    "If your Center is from a different speaker series, its cabinet or crossover can alter the pulse slightly even when wired right.",
                    "Try holding closer (~10–15 cm) directly in front of one Center woofer cone, OR pop the grille off and tap Manual → Center Polarity Pop (cone should move OUTWARD first)."
                )
            )
        }

        return lrBase.copy(
            centerResult = centerResult,
            overallVerdict = finalVerdict,
            headline = headline,
            summary = summary,
            recommendations = recs
        )
    }
}
