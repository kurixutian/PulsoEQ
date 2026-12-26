package com.kurixutian.pulso.engine.dsp

import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.SampledDspPlan
import kotlin.math.abs

data class BackendApplyDiff(
    val changedLinkedIndices: IntArray,
    val changedLeftIndices: IntArray,
    val changedRightIndices: IntArray,
    val updateInputGain: Boolean,
    val updateMbc: Boolean,
    val updateLimiter: Boolean
)

/**
 * Pure-Kotlin cache computing minimal changed parameters between consecutive
 * [SampledDspPlan] writes so `DynamicsProcessing` skips redundant binder IPC calls.
 */
class DspBackendDiffTracker(private val bandCount: Int) {
    private var initialized = false
    private var lastSplitMode = false
    private val lastPreLeft = FloatArray(bandCount)
    private val lastPostLeft = FloatArray(bandCount)
    private val lastPreRight = FloatArray(bandCount)
    private val lastPostRight = FloatArray(bandCount)
    private var lastLeftInputDb = Float.NaN
    private var lastRightInputDb = Float.NaN
    private var lastMbc: MbcConfig? = null
    private var lastLimiterEnabled = false
    private var lastLimiterThresholdDb = Float.NaN
    private var lastLimiterRatio = Float.NaN

    fun computeDiff(
        plan: SampledDspPlan,
        clampEq: (Float) -> Float,
        clampInput: (Float) -> Float,
        clampLimiterThresh: (Float) -> Float,
        clampLimiterRatio: (Float) -> Float
    ): BackendApplyDiff {
        val count = minOf(bandCount, plan.preEqGainsDb.size, plan.postEqGainsDb.size)
        val forceAllEq = !initialized || lastSplitMode != plan.channelSplitEnabled
        val linkedChanged = if (!plan.channelSplitEnabled) ArrayList<Int>(count) else null
        val leftChanged = if (plan.channelSplitEnabled) ArrayList<Int>(count) else null
        val rightChanged = if (plan.channelSplitEnabled) ArrayList<Int>(count) else null

        for (i in 0 until count) {
            val lPre = clampEq(plan.preEqGainsDb[i])
            val lPost = clampEq(plan.postEqGainsDb[i])
            val lDiff = forceAllEq || differs(lPre, lastPreLeft[i]) || differs(lPost, lastPostLeft[i])
            if (plan.channelSplitEnabled) {
                val rPre = clampEq(plan.rightPreEqGainsDb.getOrElse(i) { lPre })
                val rPost = clampEq(plan.rightPostEqGainsDb.getOrElse(i) { lPost })
                val rDiff = forceAllEq || differs(rPre, lastPreRight[i]) || differs(rPost, lastPostRight[i])
                if (lDiff) leftChanged!!.add(i)
                if (rDiff) rightChanged!!.add(i)
            } else if (lDiff) {
                linkedChanged!!.add(i)
            }
        }

        val lIn = clampInput(plan.leftInputGainDb)
        val rIn = clampInput(plan.rightInputGainDb)
        val updateInput = !initialized || differs(lIn, lastLeftInputDb) || differs(rIn, lastRightInputDb)

        val normMbc = plan.mbc.normalized()
        val updateMbc = !initialized || normMbc != lastMbc

        val safeThresh = clampLimiterThresh(plan.limiterThresholdDb)
        val safeRatio = clampLimiterRatio(plan.limiterRatio)
        val updateLimiter = !initialized ||
            plan.limiterEnabled != lastLimiterEnabled ||
            differs(safeThresh, lastLimiterThresholdDb) ||
            differs(safeRatio, lastLimiterRatio)

        return BackendApplyDiff(
            changedLinkedIndices = linkedChanged?.toIntArray() ?: EMPTY_INT_ARRAY,
            changedLeftIndices = leftChanged?.toIntArray() ?: EMPTY_INT_ARRAY,
            changedRightIndices = rightChanged?.toIntArray() ?: EMPTY_INT_ARRAY,
            updateInputGain = updateInput,
            updateMbc = updateMbc,
            updateLimiter = updateLimiter
        )
    }

    /** Records [plan] as successfully written to hardware binder. */
    fun commit(
        plan: SampledDspPlan,
        clampEq: (Float) -> Float,
        clampInput: (Float) -> Float,
        clampLimiterThresh: (Float) -> Float,
        clampLimiterRatio: (Float) -> Float
    ) {
        val count = minOf(bandCount, plan.preEqGainsDb.size, plan.postEqGainsDb.size)
        for (i in 0 until count) {
            val lPre = clampEq(plan.preEqGainsDb[i])
            val lPost = clampEq(plan.postEqGainsDb[i])
            lastPreLeft[i] = lPre
            lastPostLeft[i] = lPost
            if (plan.channelSplitEnabled) {
                lastPreRight[i] = clampEq(plan.rightPreEqGainsDb.getOrElse(i) { lPre })
                lastPostRight[i] = clampEq(plan.rightPostEqGainsDb.getOrElse(i) { lPost })
            } else {
                lastPreRight[i] = lPre
                lastPostRight[i] = lPost
            }
        }
        lastSplitMode = plan.channelSplitEnabled
        lastLeftInputDb = clampInput(plan.leftInputGainDb)
        lastRightInputDb = clampInput(plan.rightInputGainDb)
        lastMbc = plan.mbc.normalized()
        lastLimiterEnabled = plan.limiterEnabled
        lastLimiterThresholdDb = clampLimiterThresh(plan.limiterThresholdDb)
        lastLimiterRatio = clampLimiterRatio(plan.limiterRatio)
        initialized = true
    }

    fun reset() {
        initialized = false
        lastSplitMode = false
        lastPreLeft.fill(0f)
        lastPostLeft.fill(0f)
        lastPreRight.fill(0f)
        lastPostRight.fill(0f)
        lastLeftInputDb = Float.NaN
        lastRightInputDb = Float.NaN
        lastMbc = null
        lastLimiterEnabled = false
        lastLimiterThresholdDb = Float.NaN
        lastLimiterRatio = Float.NaN
    }

    private fun differs(a: Float, b: Float): Boolean =
        b.isNaN() || abs(a - b) > GAIN_EPSILON_DB

    companion object {
        private const val GAIN_EPSILON_DB = 0.005f
        private val EMPTY_INT_ARRAY = IntArray(0)
    }
}
