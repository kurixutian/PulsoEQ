package com.kurixutian.pulso.engine.dsp

import android.media.audiofx.DynamicsProcessing
import com.kurixutian.pulso.engine.math.MBC_BAND_COUNT
import com.kurixutian.pulso.engine.math.MbcBandConfig
import com.kurixutian.pulso.engine.math.SampledDspPlan
import com.kurixutian.pulso.engine.math.defaultMbcBands

/**
 * Android API 28+ hardware-backed [DspEffectBackend] wrapping [DynamicsProcessing].
 * Supports in-place linked/split L-R PreEQ/PostEQ, 4-band MBC, input gain, and Limiter updates.
 */
class AndroidDynamicsProcessingBackend(
    override val sessionId: Int,
    bandFrequenciesHz: List<Float>
) : DspEffectBackend {

    override val bandCount: Int = bandFrequenciesHz.size.coerceAtLeast(1)

    private val cutoffsHz: List<Float> = GainRampInterpolator.computeBandCutoffsHz(bandFrequenciesHz)
    private val diffTracker = DspBackendDiffTracker(bandCount)
    private val dp: DynamicsProcessing
    private var enabledState: Boolean = false

    @Volatile
    var lastError: String? = null
        private set

    init {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            CHANNEL_COUNT,
            true,
            bandCount,
            true,
            MBC_BAND_COUNT,
            true,
            bandCount,
            true
        )
            .setPreferredFrameDuration(PREFERRED_FRAME_DURATION_MS)
            .build()

        dp = DynamicsProcessing(PRIORITY, sessionId, config)

        // Seed monotonic EQ cutoff frequencies and initial 4-band MBC cutoffs once.
        for (i in 0 until bandCount) {
            val cutoff = cutoffsHz.getOrElse(i) { MAX_CUTOFF_HZ }
            dp.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cutoff, 0f))
            dp.setPostEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cutoff, 0f))
        }
        val defaultMbc = defaultMbcBands()
        for (i in 0 until MBC_BAND_COUNT) {
            dp.setMbcBandAllChannelsTo(i, toMbcBand(enabled = false, band = defaultMbc[i]))
        }
        dp.enabled = false
    }

    override fun applyPlan(plan: SampledDspPlan) {
        val clampEq: (Float) -> Float = { it.coerceIn(MIN_EQ_GAIN_DB, MAX_EQ_GAIN_DB) }
        val clampIn: (Float) -> Float = { it.coerceIn(MIN_INPUT_GAIN_DB, MAX_INPUT_GAIN_DB) }
        val clampThresh: (Float) -> Float = { it.coerceIn(MIN_LIMITER_THRESHOLD_DB, MAX_LIMITER_THRESHOLD_DB) }
        val clampRatio: (Float) -> Float = { it.coerceIn(MIN_LIMITER_RATIO, MAX_LIMITER_RATIO) }

        val diff = diffTracker.computeDiff(plan, clampEq, clampIn, clampThresh, clampRatio)
        val ok = runSafely("applyPlan") {
            if (plan.channelSplitEnabled) {
                for (i in diff.changedLeftIndices) {
                    val cutoff = cutoffsHz.getOrElse(i) { MAX_CUTOFF_HZ }
                    dp.setPreEqBandByChannelIndex(0, i, DynamicsProcessing.EqBand(true, cutoff, clampEq(plan.preEqGainsDb[i])))
                    dp.setPostEqBandByChannelIndex(0, i, DynamicsProcessing.EqBand(true, cutoff, clampEq(plan.postEqGainsDb[i])))
                }
                for (i in diff.changedRightIndices) {
                    val cutoff = cutoffsHz.getOrElse(i) { MAX_CUTOFF_HZ }
                    val lPre = clampEq(plan.preEqGainsDb[i])
                    val lPost = clampEq(plan.postEqGainsDb[i])
                    val rPre = clampEq(plan.rightPreEqGainsDb.getOrElse(i) { lPre })
                    val rPost = clampEq(plan.rightPostEqGainsDb.getOrElse(i) { lPost })
                    dp.setPreEqBandByChannelIndex(1, i, DynamicsProcessing.EqBand(true, cutoff, rPre))
                    dp.setPostEqBandByChannelIndex(1, i, DynamicsProcessing.EqBand(true, cutoff, rPost))
                }
            } else {
                for (i in diff.changedLinkedIndices) {
                    val cutoff = cutoffsHz.getOrElse(i) { MAX_CUTOFF_HZ }
                    dp.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cutoff, clampEq(plan.preEqGainsDb[i])))
                    dp.setPostEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cutoff, clampEq(plan.postEqGainsDb[i])))
                }
            }

            if (diff.updateInputGain) {
                // Android SDK spelling uses lowercase 'b' in setInputGainbyChannel.
                dp.setInputGainbyChannel(0, clampIn(plan.leftInputGainDb))
                dp.setInputGainbyChannel(1, clampIn(plan.rightInputGainDb))
            }

            if (diff.updateMbc) {
                val normalizedMbc = plan.mbc.normalized()
                for (i in 0 until MBC_BAND_COUNT) {
                    val band = normalizedMbc.bands[i]
                    dp.setMbcBandAllChannelsTo(i, toMbcBand(enabled = normalizedMbc.enabled && band.enabled, band = band))
                }
            }

            if (diff.updateLimiter) {
                val limiter = DynamicsProcessing.Limiter(
                    true,
                    plan.limiterEnabled,
                    LIMITER_LINK_GROUP,
                    LIMITER_ATTACK_MS,
                    LIMITER_RELEASE_MS,
                    clampRatio(plan.limiterRatio),
                    clampThresh(plan.limiterThresholdDb),
                    LIMITER_POST_GAIN_DB
                )
                dp.setLimiterAllChannelsTo(limiter)
            }
        }
        if (ok) {
            diffTracker.commit(plan, clampEq, clampIn, clampThresh, clampRatio)
        } else {
            diffTracker.reset()
        }
    }

    private fun toMbcBand(enabled: Boolean, band: MbcBandConfig): DynamicsProcessing.MbcBand =
        DynamicsProcessing.MbcBand(
            enabled,
            band.cutoffFrequencyHz,
            band.attackTimeMs,
            band.releaseTimeMs,
            band.ratio,
            band.thresholdDb,
            band.kneeWidthDb,
            band.noiseGateThresholdDb,
            band.expanderRatio,
            band.preGainDb,
            band.postGainDb
        )

    override fun setEnabled(enabled: Boolean) {
        runSafely("setEnabled") {
            dp.enabled = enabled
            enabledState = enabled
        }
    }

    override fun isEnabled(): Boolean = enabledState

    override fun release() {
        diffTracker.reset()
        runSafely("release") {
            dp.enabled = false
            enabledState = false
            dp.release()
        }
    }

    private inline fun runSafely(op: String, block: () -> Unit): Boolean =
        try {
            block()
            true
        } catch (e: IllegalStateException) {
            lastError = "$op: ${e.message ?: "IllegalStateException"}"
            false
        } catch (e: UnsupportedOperationException) {
            lastError = "$op: ${e.message ?: "UnsupportedOperationException"}"
            false
        } catch (e: RuntimeException) {
            lastError = "$op: ${e.message ?: "RuntimeException"}"
            false
        }

    companion object {
        private const val PRIORITY = 0
        private const val CHANNEL_COUNT = 2
        private const val PREFERRED_FRAME_DURATION_MS = 10f
        private const val MAX_CUTOFF_HZ = 20_000f
        private const val MIN_EQ_GAIN_DB = -24f
        private const val MAX_EQ_GAIN_DB = 24f
        private const val MIN_INPUT_GAIN_DB = -60f
        private const val MAX_INPUT_GAIN_DB = 24f

        private const val LIMITER_LINK_GROUP = 0
        private const val LIMITER_ATTACK_MS = 1.0f
        private const val LIMITER_RELEASE_MS = 60.0f
        private const val MIN_LIMITER_RATIO = 1.0f
        private const val MAX_LIMITER_RATIO = 20.0f
        private const val MIN_LIMITER_THRESHOLD_DB = -24.0f
        private const val MAX_LIMITER_THRESHOLD_DB = 0.0f
        private const val LIMITER_POST_GAIN_DB = 0.0f

        val FACTORY: DspBackendFactory = DspBackendFactory { sessionId, bandFrequenciesHz ->
            AndroidDynamicsProcessingBackend(sessionId, bandFrequenciesHz)
        }
    }
}
