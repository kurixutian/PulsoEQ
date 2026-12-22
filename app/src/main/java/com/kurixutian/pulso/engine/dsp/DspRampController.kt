package com.kurixutian.pulso.engine.dsp

import com.kurixutian.pulso.engine.math.SampledDspPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Manages cancelable smoothstep gain-ramp transitions for click-free bypass/enable.
 */
class DspRampController(
    private val scope: CoroutineScope,
    private val rampStepDelayMs: Long = 12L,
    private val rampSteps: Int = 8
) {
    private var rampJob: Job? = null

    @Volatile
    var currentFactor: Float = 1f
        private set

    fun setFactorImmediate(factor: Float) {
        currentFactor = factor.coerceIn(0f, 1f)
    }

    fun cancel() {
        rampJob?.cancel()
        rampJob = null
    }

    suspend fun startRampOut(
        basePlan: SampledDspPlan,
        onStep: suspend (SampledDspPlan, Float) -> Unit,
        onComplete: suspend () -> Unit
    ) {
        cancel()
        val startFactor = currentFactor
        val job = scope.launch {
            val steps = GainRampInterpolator.buildRampSteps(startFactor, 0f, rampSteps)
            for (factor in steps) {
                if (!isActive) return@launch
                currentFactor = factor
                onStep(GainRampInterpolator.interpolatePlan(basePlan, factor), factor)
                if (rampStepDelayMs > 0L) delay(rampStepDelayMs)
            }
            currentFactor = 0f
            onComplete()
        }
        rampJob = job
        if (rampStepDelayMs == 0L) job.join()
    }

    suspend fun startRampIn(
        targetPlan: SampledDspPlan,
        onStep: suspend (SampledDspPlan, Float) -> Unit,
        onComplete: suspend () -> Unit
    ) {
        cancel()
        currentFactor = 0f
        val job = scope.launch {
            val steps = GainRampInterpolator.buildRampSteps(0f, 1f, rampSteps)
            for (factor in steps) {
                if (!isActive) return@launch
                currentFactor = factor
                onStep(GainRampInterpolator.interpolatePlan(targetPlan, factor), factor)
                if (rampStepDelayMs > 0L) delay(rampStepDelayMs)
            }
            currentFactor = 1f
            onComplete()
        }
        rampJob = job
        if (rampStepDelayMs == 0L) job.join()
    }
}
