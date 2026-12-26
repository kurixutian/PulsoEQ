package com.kurixutian.pulso.engine.dsp

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.PulsoAudioEngine
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.SampledDspPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Coordinates global Session 0 and per-app [DspEffectBackend] instances with hard Himig
 * exclusion, LRU-capped pool ([SessionPoolRegistry]), strict Session 0/Per-App mutual
 * exclusion, in-place updates, optional HAL aux fallback, and click-free ramps.
 */
class PulsoGlobalDspEngine(
    private val backendFactory: DspBackendFactory,
    scope: CoroutineScope,
    rampStepDelayMs: Long = 12L,
    rampSteps: Int = 8,
    maxPerAppBackends: Int = SessionPoolRegistry.MAX_PER_APP_BACKENDS,
    private val auxController: HalAuxEffectController? = null
) : PulsoAudioEngine {
    override val kind: AudioEngineKind = AudioEngineKind.NATIVE_DP

    private data class ManagedBackend(
        val sessionId: Int,
        val packageName: String,
        val backend: DspEffectBackend,
        val bandFrequenciesHz: List<Float>,
        var errorMessage: String? = null
    )

    private val mutex = Mutex()
    private val sessionPool = SessionPoolRegistry(maxPerAppBackends)
    private val rampController = DspRampController(scope, rampStepDelayMs, rampSteps)
    private val activeBackends = linkedMapOf<Int, ManagedBackend>()

    private var engineMode: EngineMode = EngineMode.PER_APP
    private var currentConfig: PulsoDspConfig = PulsoDspConfig()
    private var currentVolumeFraction: Float = 1f
    private var currentPlan: SampledDspPlan = PulsoCurveSampler.buildPlan(currentConfig)
    private var externalBypass: BypassReason = BypassReason.NONE
    private var lastError: String? = null

    private val _status = MutableStateFlow(DspEngineStatus())
    override val status: StateFlow<DspEngineStatus> = _status.asStateFlow()

    private fun resolveBypassReason(): BypassReason = when {
        externalBypass != BypassReason.NONE -> externalBypass
        !currentConfig.masterEnabled || currentPlan.isBypassed -> BypassReason.USER_DISABLED
        else -> BypassReason.NONE
    }

    override suspend fun updateConfig(config: PulsoDspConfig) {
        val wasBypassed: Boolean
        val nowBypassed: Boolean
        val prevActivePlan: SampledDspPlan
        val targetPlan: SampledDspPlan
        mutex.withLock {
            wasBypassed = resolveBypassReason() != BypassReason.NONE
            prevActivePlan = currentPlan
            currentConfig = config
            targetPlan = PulsoCurveSampler.buildPlan(config, currentVolumeFraction = currentVolumeFraction)
            currentPlan = targetPlan
            nowBypassed = resolveBypassReason() != BypassReason.NONE
            if (!nowBypassed) {
                reconcileActiveBackendsLocked(targetPlan.bandFrequenciesHz, startEnabled = !wasBypassed)
                if (!wasBypassed) {
                    applyPlanToAllLocked(targetPlan)
                    rampController.setFactorImmediate(1f)
                }
            }
            publishStatusLocked()
        }
        if (!wasBypassed && nowBypassed) triggerRampOut(prevActivePlan)
        else if (wasBypassed && !nowBypassed) triggerRampIn(targetPlan)
    }

    override suspend fun updateVolumeFraction(volumeFraction: Float) {
        val clamped = volumeFraction.coerceIn(0f, 1f)
        val shouldApply = mutex.withLock {
            if (kotlin.math.abs(clamped - currentVolumeFraction) < 0.005f) return@withLock false
            currentVolumeFraction = clamped
            currentConfig.isoLoudnessEnabled && resolveBypassReason() == BypassReason.NONE
        }
        if (shouldApply) {
            mutex.withLock {
                val targetPlan = PulsoCurveSampler.buildPlan(currentConfig, currentVolumeFraction = currentVolumeFraction)
                currentPlan = targetPlan
                reconcileActiveBackendsLocked(targetPlan.bandFrequenciesHz, startEnabled = true)
                applyPlanToAllLocked(targetPlan)
                publishStatusLocked()
            }
        }
    }

    override suspend fun setEngineMode(mode: EngineMode) {
        mutex.withLock {
            if (engineMode == mode) return
            rampController.cancel()
            releaseAllBackendsLocked()
            engineMode = mode
            if (resolveBypassReason() == BypassReason.NONE) {
                reconcileActiveBackendsLocked(currentPlan.bandFrequenciesHz, startEnabled = true)
                applyPlanToAllLocked(currentPlan)
                rampController.setFactorImmediate(1f)
            }
            publishStatusLocked()
        }
    }

    override suspend fun onSessionOpened(sessionId: Int, packageName: String) {
        mutex.withLock {
            val evicted = sessionPool.recordOpened(sessionId, packageName) ?: return
            evicted.forEach { oldId -> activeBackends.remove(oldId)?.backend?.releaseSafely() }
            if (engineMode == EngineMode.PER_APP && resolveBypassReason() == BypassReason.NONE) {
                getOrCreateBackendLocked(sessionId, packageName, currentPlan.bandFrequenciesHz)?.let {
                    applyPlanSafely(it, currentPlan)
                    setEnabledSafely(it, true)
                }
            }
            publishStatusLocked()
        }
    }

    override suspend fun onSessionClosed(sessionId: Int, packageName: String) {
        mutex.withLock {
            sessionPool.recordClosed(sessionId)
            activeBackends.remove(sessionId)?.backend?.releaseSafely()
            publishStatusLocked()
        }
    }

    override suspend fun updateUserExcludedPackages(packages: Set<String>) {
        mutex.withLock {
            sessionPool.updateUserExcludedPackages(packages).forEach { id ->
                activeBackends.remove(id)?.backend?.releaseSafely()
            }
            publishStatusLocked()
        }
    }

    override suspend fun setExternalBypass(reason: BypassReason) {
        val wasBypassed: Boolean
        val nowBypassed: Boolean
        val planSnapshot: SampledDspPlan
        mutex.withLock {
            wasBypassed = resolveBypassReason() != BypassReason.NONE
            externalBypass = reason
            nowBypassed = resolveBypassReason() != BypassReason.NONE
            planSnapshot = currentPlan
            publishStatusLocked()
        }
        if (!wasBypassed && nowBypassed) triggerRampOut(planSnapshot)
        else if (wasBypassed && !nowBypassed) triggerRampIn(planSnapshot)
    }

    suspend fun releaseAll() {
        mutex.withLock {
            rampController.cancel()
            releaseAllBackendsLocked()
            sessionPool.clear()
            rampController.setFactorImmediate(0f)
            publishStatusLocked()
        }
    }

    override fun releaseAllSync() {
        rampController.cancel()
        val snapshot = synchronized(this) {
            activeBackends.values.toList().also { activeBackends.clear(); sessionPool.clear() }
        }
        snapshot.forEach { it.backend.releaseSafely() }
        auxController?.releaseAllSync()
        rampController.setFactorImmediate(0f)
        publishStatusLocked()
    }

    private suspend fun triggerRampOut(basePlan: SampledDspPlan) {
        val hasBackends = mutex.withLock {
            rampController.cancel()
            if (activeBackends.isEmpty()) {
                rampController.setFactorImmediate(0f); publishStatusLocked(); false
            } else true
        }
        if (!hasBackends) return
        rampController.startRampOut(
            basePlan = basePlan,
            onStep = { scaled, _ -> mutex.withLock { applyPlanToAllLocked(scaled) } },
            onComplete = { mutex.withLock { activeBackends.values.forEach { setEnabledSafely(it, false) }; publishStatusLocked() } }
        )
    }

    private suspend fun triggerRampIn(targetPlan: SampledDspPlan) {
        val hasBackends = mutex.withLock {
            rampController.cancel()
            reconcileActiveBackendsLocked(targetPlan.bandFrequenciesHz, startEnabled = false)
            if (activeBackends.isEmpty()) {
                rampController.setFactorImmediate(1f); publishStatusLocked(); false
            } else {
                applyPlanToAllLocked(GainRampInterpolator.interpolatePlan(targetPlan, 0f))
                activeBackends.values.forEach { setEnabledSafely(it, true) }
                rampController.setFactorImmediate(0f)
                publishStatusLocked()
                true
            }
        }
        if (!hasBackends) return
        rampController.startRampIn(
            targetPlan = targetPlan,
            onStep = { scaled, _ -> mutex.withLock { applyPlanToAllLocked(scaled) } },
            onComplete = { mutex.withLock { publishStatusLocked() } }
        )
    }

    private fun reconcileActiveBackendsLocked(freqs: List<Float>, startEnabled: Boolean) {
        val desired = when (engineMode) {
            EngineMode.GLOBAL_SESSION_0 -> mapOf(GLOBAL_SESSION_ID to GLOBAL_PACKAGE_LABEL)
            EngineMode.PER_APP -> sessionPool.snapshot()
        }
        activeBackends.keys.filter { it !in desired.keys }.forEach { id ->
            activeBackends.remove(id)?.backend?.releaseSafely()
        }
        desired.forEach { (sessionId, pkg) ->
            val managed = getOrCreateBackendLocked(sessionId, pkg, freqs)
            if (managed != null && startEnabled && !managed.backend.isEnabled()) setEnabledSafely(managed, true)
        }
    }

    private fun getOrCreateBackendLocked(sessionId: Int, packageName: String, freqs: List<Float>): ManagedBackend? {
        val existing = activeBackends[sessionId]
        if (existing != null && existing.bandFrequenciesHz == freqs) return existing
        if (existing != null) { activeBackends.remove(sessionId); existing.backend.releaseSafely() }
        return try {
            val backend = backendFactory.create(sessionId, freqs)
            lastError = null
            ManagedBackend(sessionId, packageName, backend, freqs).also { activeBackends[sessionId] = it }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            lastError = t.message ?: t::class.simpleName ?: "AudioEffect init failed"
            null
        }
    }

    private fun applyPlanToAllLocked(plan: SampledDspPlan) {
        activeBackends.values.forEach { applyPlanSafely(it, plan) }
    }

    private fun applyPlanSafely(managed: ManagedBackend, plan: SampledDspPlan) {
        val ok = runBackendCallSafely({ msg -> managed.errorMessage = msg; lastError = msg }, "applyPlan") {
            managed.backend.applyPlan(plan)
        }
        if (ok) managed.errorMessage = null
    }

    private fun setEnabledSafely(managed: ManagedBackend, enabled: Boolean) {
        runBackendCallSafely({ msg -> managed.errorMessage = msg; lastError = msg }, "setEnabled") {
            managed.backend.setEnabled(enabled)
        }
    }

    private fun releaseAllBackendsLocked() {
        val toRelease = synchronized(this) { activeBackends.values.toList().also { activeBackends.clear() } }
        toRelease.forEach { it.backend.releaseSafely() }
        auxController?.releaseAllSync()
    }

    private fun publishStatusLocked() {
        val reason = resolveBypassReason()
        val sessions = activeBackends.values.map {
            AttachedSessionInfo(it.sessionId, it.packageName, it.backend.bandCount, it.backend.isEnabled(), it.errorMessage)
        }
        val active = reason == BypassReason.NONE && sessions.any { it.isEnabled }
        val spatial = currentConfig.spatial
        val wantAux = active && (spatial.reverb.enabled || spatial.stereoExpandPercent > 0)
        auxController?.sync(if (wantAux) activeBackends.keys else emptyList(), spatial, wantAux)
        _status.value = DspEngineStatus(
            engineMode = engineMode,
            isEffectivelyActive = active,
            bypassReason = reason,
            attachedSessions = sessions,
            activeBandCount = currentPlan.bandFrequenciesHz.size,
            limiterEnabled = currentPlan.limiterEnabled,
            lastError = lastError ?: auxController?.lastError
        )
    }

    companion object {
        const val GLOBAL_SESSION_ID = 0
        const val GLOBAL_PACKAGE_LABEL = "Global Output (Session 0)"
    }
}
