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
        runSafely("applyPlan") {
            val count = minOf(bandCount, plan.preEqGainsDb.size, plan.postEqGainsDb.size)
            if (plan.channelSplitEnabled) {
                for (i in 0 until count) {
                    val cutoff = cutoffsHz.getOrElse(i) { MAX_CUTOFF_HZ }
                    val lPre = plan.preEqGainsDb[i].coerceIn(MIN_EQ_GAIN_DB, MAX_EQ_GAIN_DB)
                    val lPost = plan.postEqGainsDb[i].coerceIn(MIN_EQ_GAIN_DB, MAX_EQ_GAIN_DB)
                    val rPre = plan.rightPreEqGainsDb.getOrElse(i) { lPre }.coerceIn(MIN_EQ_GAIN_DB, MAX_EQ_GAIN_DB)
                    val rPost = plan.rightPostEqGainsDb.getOrElse(i) { lPost }.coerceIn(MIN_EQ_GAIN_DB, MAX_EQ_GAIN_DB)
                    dp.setPreEqBandByChannelIndex(0, i, DynamicsProcessing.EqBand(true, cutoff, lPre))
                    dp.setPostEqBandByChannelIndex(0, i, DynamicsProcessing.EqBand(true, cutoff, lPost))
                    dp.setPreEqBandByChannelIndex(1, i, DynamicsProcessing.EqBand(true, cutoff, rPre))
                    dp.setPostEqBandByChannelIndex(1, i, DynamicsProcessing.EqBand(true, cutoff, rPost))
                }
            } else {
                for (i in 0 until count) {
                    val cutoff = cutoffsHz.getOrElse(i) { MAX_CUTOFF_HZ }
                    val preGain = plan.preEqGainsDb[i].coerceIn(MIN_EQ_GAIN_DB, MAX_EQ_GAIN_DB)
                    val postGain = plan.postEqGainsDb[i].coerceIn(MIN_EQ_GAIN_DB, MAX_EQ_GAIN_DB)
                    dp.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cutoff, preGain))
                    dp.setPostEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cutoff, postGain))
                }
            }

            // Android SDK spelling uses lowercase 'b' in setInputGainbyChannel.
            dp.setInputGainbyChannel(0, plan.leftInputGainDb.coerceIn(MIN_INPUT_GAIN_DB, MAX_INPUT_GAIN_DB))
            dp.setInputGainbyChannel(1, plan.rightInputGainDb.coerceIn(MIN_INPUT_GAIN_DB, MAX_INPUT_GAIN_DB))

            val normalizedMbc = plan.mbc.normalized()
            for (i in 0 until MBC_BAND_COUNT) {
                val band = normalizedMbc.bands[i]
                dp.setMbcBandAllChannelsTo(i, toMbcBand(enabled = normalizedMbc.enabled && band.enabled, band = band))
            }

            val limiter = DynamicsProcessing.Limiter(
                true,
                plan.limiterEnabled,
                LIMITER_LINK_GROUP,
                LIMITER_ATTACK_MS,
                LIMITER_RELEASE_MS,
                plan.limiterRatio.coerceIn(MIN_LIMITER_RATIO, MAX_LIMITER_RATIO),
                plan.limiterThresholdDb.coerceIn(MIN_LIMITER_THRESHOLD_DB, MAX_LIMITER_THRESHOLD_DB),
                LIMITER_POST_GAIN_DB
            )
            dp.setLimiterAllChannelsTo(limiter)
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
        runSafely("release") {
            dp.enabled = false
            enabledState = false
            dp.release()
        }
    }

    private inline fun runSafely(op: String, block: () -> Unit) {
        try {
            block()
        } catch (e: IllegalStateException) {
            lastError = "$op: ${e.message ?: "IllegalStateException"}"
        } catch (e: UnsupportedOperationException) {
            lastError = "$op: ${e.message ?: "UnsupportedOperationException"}"
        } catch (e: RuntimeException) {
            lastError = "$op: ${e.message ?: "RuntimeException"}"
        }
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
