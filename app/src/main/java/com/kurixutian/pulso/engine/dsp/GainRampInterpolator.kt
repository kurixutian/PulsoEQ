package com.kurixutian.pulso.engine.dsp

import com.kurixutian.pulso.engine.math.SampledDspPlan
import kotlin.math.sqrt

/**
 * Pure Kotlin ramp interpolation and DynamicsProcessing band-cutoff math.
 * Zero Android imports so all logic is directly JVM unit-testable.
 */
object GainRampInterpolator {

    fun interpolatePlan(plan: SampledDspPlan, factor: Float): SampledDspPlan {
        val f = factor.coerceIn(0f, 1f)
        if (f == 1f) return plan
        if (f == 0f) {
            val zeros = List(plan.bandFrequenciesHz.size) { 0f }
            return plan.copy(
                preEqGainsDb = zeros,
                postEqGainsDb = zeros,
                rightPreEqGainsDb = zeros,
                rightPostEqGainsDb = zeros,
                leftInputGainDb = 0f,
                rightInputGainDb = 0f
            )
        }
        val pre = plan.preEqGainsDb.map { it * f }
        val post = plan.postEqGainsDb.map { it * f }
        val rightPre = if (plan.channelSplitEnabled) plan.rightPreEqGainsDb.map { it * f } else pre
        val rightPost = if (plan.channelSplitEnabled) plan.rightPostEqGainsDb.map { it * f } else post
        return plan.copy(
            preEqGainsDb = pre,
            postEqGainsDb = post,
            rightPreEqGainsDb = rightPre,
            rightPostEqGainsDb = rightPost,
            leftInputGainDb = plan.leftInputGainDb * f,
            rightInputGainDb = plan.rightInputGainDb * f
        )
    }

    /**
     * Converts center frequencies into strictly monotonic upper cutoff frequencies
     * for Android `DynamicsProcessing.EqBand` using geometric midpoints.
     */
    fun computeBandCutoffsHz(
        centerFrequenciesHz: List<Float>,
        maxCutoffHz: Float = 20_000f
    ): List<Float> {
        if (centerFrequenciesHz.isEmpty()) return emptyList()
        if (centerFrequenciesHz.size == 1) return listOf(maxCutoffHz.coerceAtLeast(centerFrequenciesHz[0]))

        val result = MutableList(centerFrequenciesHz.size) { 0f }
        for (i in 0 until centerFrequenciesHz.lastIndex) {
            val f0 = centerFrequenciesHz[i].toDouble().coerceAtLeast(1.0)
            val f1 = centerFrequenciesHz[i + 1].toDouble().coerceAtLeast(f0)
            val midpoint = sqrt(f0 * f1).toFloat()
            val prev = if (i > 0) result[i - 1] else 0f
            result[i] = maxOf(midpoint, prev + 0.01f).coerceAtMost(maxCutoffHz)
        }
        val lastPrev = result[centerFrequenciesHz.lastIndex - 1]
        result[centerFrequenciesHz.lastIndex] = maxOf(maxCutoffHz, lastPrev + 0.01f)
        return result
    }

    /** Smoothstep ease-in-out curve steps for ~100 ms click-free gain ramps. */
    fun buildRampSteps(from: Float, to: Float, steps: Int = 8): List<Float> {
        val count = steps.coerceAtLeast(1)
        val start = from.coerceIn(0f, 1f)
        val end = to.coerceIn(0f, 1f)
        return List(count) { idx ->
            val t = (idx + 1).toFloat() / count.toFloat()
            val eased = t * t * (3f - 2f * t)
            start + (end - start) * eased
        }
    }
}
