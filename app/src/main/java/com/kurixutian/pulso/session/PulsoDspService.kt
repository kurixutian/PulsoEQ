package com.kurixutian.pulso.session

import android.app.Activity
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.data.EqDeviceProfile
import com.kurixutian.pulso.data.ProfileResolutionPolicy
import com.kurixutian.pulso.data.PulsoPreferences
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.EngineSwitcherCoordinator
import com.kurixutian.pulso.engine.PulsoAudioEngine
import com.kurixutian.pulso.engine.dsp.AndroidDynamicsProcessingBackend
import com.kurixutian.pulso.engine.dsp.BypassReason
import com.kurixutian.pulso.engine.dsp.DspEngineStatus
import com.kurixutian.pulso.engine.dsp.HalAuxEffectController
import com.kurixutian.pulso.engine.dsp.HalCapabilities
import com.kurixutian.pulso.engine.dsp.HalEffectProbe
import com.kurixutian.pulso.engine.dsp.PulsoGlobalDspEngine
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.pcm.AudioPlaybackCaptureTransport
import com.kurixutian.pulso.engine.pcm.HalBufferInfo
import com.kurixutian.pulso.engine.pcm.PcmCaptureConfigPolicy
import com.kurixutian.pulso.engine.pcm.PulsoPcmEngineAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

class PulsoDspService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val dspScope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private lateinit var prefs: PulsoPreferences
    private lateinit var halCapabilities: HalCapabilities
    private var halBufferInfo: HalBufferInfo = HalBufferInfo()
    private lateinit var projectionHelper: MediaProjectionHelper
    private lateinit var switcher: EngineSwitcherCoordinator
    private lateinit var outputRouter: AudioOutputRouter
    private lateinit var sessionReceiver: AudioSessionBroadcastReceiver
    private lateinit var dumpTracker: DumpAudioSessionTracker
    private lateinit var volumeObserver: MusicVolumeObserver
    private lateinit var himigGuard: HimigGuardPolicy
    private var engineStatusJob: Job? = null
    @Volatile private var currentConfig: PulsoDspConfig = PulsoDspConfig()
    @Volatile private var currentVolumeFraction: Float = 1f
    private var currentDeviceKey: String? = null
    private var lastAppliedMediaPkg: String? = null
    @Volatile private var lastNotificationMetaKey: NotificationMetaKey? = null
    private var started = false
    private val activeEngine: PulsoAudioEngine? get() = switcher.activeEngine

    override fun onCreate() {
        super.onCreate()
        prefs = PulsoPreferences(this)
        currentConfig = prefs.getActiveConfig()
        halCapabilities = HalEffectProbe.probe()
        halBufferInfo = HalEffectProbe.probeBufferInfo(this)
        projectionHelper = MediaProjectionHelper(this) {
            if (switcher.activeKind == AudioEngineKind.PRO_PCM && started) {
                switchEngine(AudioEngineKind.NATIVE_DP, withProjection = false)
                publishSnapshot(
                    updateCaptureWarning = true,
                    captureWarning = "Screen capture stopped — switched back to Native DP."
                )
            }
        }
        switcher = EngineSwitcherCoordinator(::buildEngine, prefs::setAudioEngineKind)
        outputRouter = AudioOutputRouter(this)
        volumeObserver = MusicVolumeObserver(this) { vol ->
            currentVolumeFraction = vol
            dspScope.launch { activeEngine?.updateVolumeFraction(vol) }
            publishSnapshot(currentVolumeFraction = vol, allowNotificationSync = false)
        }
        currentVolumeFraction = volumeObserver.currentFraction()
        himigGuard = HimigGuardPolicy(serviceScope)
        sessionReceiver = AudioSessionBroadcastReceiver(
            onSessionOpened = { id, pkg -> dspScope.launch { activeEngine?.onSessionOpened(id, pkg) } },
            onSessionClosed = { id, pkg -> dspScope.launch { activeEngine?.onSessionClosed(id, pkg) } }
        )
        dumpTracker = DumpAudioSessionTracker(
            context = this,
            scope = serviceScope,
            onSessionOpened = { id, pkg -> dspScope.launch { activeEngine?.onSessionOpened(id, pkg) } },
            onSessionClosed = { id, pkg -> dspScope.launch { activeEngine?.onSessionClosed(id, pkg) } }
        )
        PulsoNotificationHelper.ensureChannel(this)
    }

    private fun buildEngine(kind: AudioEngineKind): PulsoAudioEngine = when (kind) {
        AudioEngineKind.NATIVE_DP -> PulsoGlobalDspEngine(AndroidDynamicsProcessingBackend.FACTORY, dspScope, auxController = HalAuxEffectController(halCapabilities))
        AudioEngineKind.PRO_PCM -> {
            lateinit var adapter: PulsoPcmEngineAdapter
            val transport = AudioPlaybackCaptureTransport(
                this, projectionHelper.projection, initialBufferSizeMs = prefs.getPcmBufferSizeMs(),
                onWarningChanged = { w -> publishSnapshot(updateCaptureWarning = true, captureWarning = w) },
                onError = { err -> adapter.reportError(err) }
            )
            adapter = PulsoPcmEngineAdapter(transport = transport, onReleaseProjection = projectionHelper::release)
            adapter.updateBufferSizeMs(prefs.getPcmBufferSizeMs())
            adapter
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopEngineAndSelf(); return START_NOT_STICKY }
            ACTION_TOGGLE_MASTER -> {
                ensureStarted(AudioEngineKind.NATIVE_DP)
                val next = currentConfig.copy(masterEnabled = !currentConfig.masterEnabled)
                currentConfig = next; prefs.saveActiveConfig(next)
                dspScope.launch { activeEngine?.updateConfig(next); publishSnapshot(activeConfig = next) }
            }
            ACTION_START_PRO_PCM -> {
                val res = intent.getIntExtra(EXTRA_PROJECTION_RESULT_CODE, Activity.RESULT_CANCELED)
                val data = MediaProjectionHelper.extractIntentData(intent, EXTRA_PROJECTION_DATA)
                if (res != Activity.RESULT_OK || data == null) {
                    ensureStarted(AudioEngineKind.NATIVE_DP, false)
                    publishSnapshot(updateCaptureWarning = true, captureWarning = "Screen capture cancelled — staying on Native DP.")
                } else {
                    // Android 14+ REQUIRES startForeground(MEDIA_PROJECTION) BEFORE getMediaProjection()!
                    ensureStarted(AudioEngineKind.NATIVE_DP, withProjection = false)
                    promoteForeground(PulsoRuntimeBus.snapshot.value, forceProjectionType = true)
                    if (projectionHelper.acquire(res, data)) {
                        switchEngine(AudioEngineKind.PRO_PCM, withProjection = true)
                    } else {
                        promoteForeground(PulsoRuntimeBus.snapshot.value, forceProjectionType = false)
                        publishSnapshot(
                            updateCaptureWarning = true,
                            captureWarning = projectionHelper.lastError ?: "Pro PCM failed — staying on Native DP."
                        )
                    }
                }
            }
            ACTION_SWITCH_TO_NATIVE -> {
                ensureStarted(AudioEngineKind.NATIVE_DP, false)
                switchEngine(AudioEngineKind.NATIVE_DP, false)
            }
            ACTION_RELOAD_CONFIG -> {
                ensureStarted(AudioEngineKind.NATIVE_DP)
                dspScope.launch { reloadFromPreferences() }
            }
            else -> ensureStarted(AudioEngineKind.NATIVE_DP)
        }
        return START_STICKY
    }

    private fun ensureStarted(initialKind: AudioEngineKind, withProjection: Boolean = false) {
        if (started) return
        started = true
        currentConfig = prefs.getActiveConfig()
        val engine = switcher.ensureActive(initialKind)
        observeActiveEngine(engine)

        val initSnap = PulsoRuntimeSnapshot(
            isServiceRunning = true, engineStatus = engine.status.value,
            activeOutput = PulsoRuntimeBus.snapshot.value.activeOutput,
            notificationAccessGranted = HimigMediaSessionMonitor.isNotificationListenerEnabled(this),
            activeConfig = currentConfig, activeEngineKind = initialKind, halCapabilities = halCapabilities,
            halBufferInfo = halBufferInfo, pcmBufferSizeMs = prefs.getPcmBufferSizeMs(),
            currentVolumeFraction = currentVolumeFraction,
            activeAutoHeadroomDb = PulsoCurveSampler.buildPlan(currentConfig, currentVolumeFraction = currentVolumeFraction).autoHeadroomOffsetDb,
            proPcmReady = projectionHelper.isActive,
            captureWarning = if (initialKind == AudioEngineKind.PRO_PCM) PcmCaptureConfigPolicy.EXPERIMENTAL_CAPTURE_NOTE else null,
            dumpPermissionGranted = dumpTracker.hasDumpPermission(), dumpTrackingEnabled = prefs.isDumpTrackingEnabled()
        )
        PulsoRuntimeBus.updateSnapshot { initSnap }
        lastNotificationMetaKey = NotificationMetaKey.from(initSnap)
        promoteForeground(initSnap, forceProjectionType = withProjection)

        dspScope.launch { reloadFromPreferences() }
        sessionReceiver.register(this)
        dumpTracker.start(prefs::isDumpTrackingEnabled, { prefs.getEngineMode() == EngineMode.PER_APP }, prefs::getEffectiveExcludedPackages)
        outputRouter.start(::handleOutputChanged)
        volumeObserver.start()
        startBusCollectors()
    }

    private fun startBusCollectors() {
        dspScope.launch {
            PulsoRuntimeBus.liveConfigUpdates.conflate().collect { nextConfig ->
                currentConfig = nextConfig
                activeEngine?.updateConfig(nextConfig)
                publishSnapshot(activeConfig = nextConfig, allowNotificationSync = false)
                delay(LIVE_CONFIG_MIN_INTERVAL_MS)
            }
        }
        serviceScope.launch { PulsoRuntimeBus.mediaSessions.collect(himigGuard::onSessionsUpdated) }
        dspScope.launch {
            himigGuard.state.collect { guardState ->
                val eng = activeEngine
                if (eng is PulsoPcmEngineAdapter) eng.setNonHimigMediaPlaying(guardState.activeMediaPackage != null)
                eng?.setExternalBypass(if (guardState.himigBypassActive) BypassReason.HIMIG_PLAYING else BypassReason.NONE)
                val activePkg = guardState.activeMediaPackage
                if (!guardState.himigBypassActive && activePkg != lastAppliedMediaPkg) {
                    lastAppliedMediaPkg = activePkg
                    maybeApplyAppProfile(activePkg)
                }
                publishSnapshot(himigBypassActive = guardState.himigBypassActive, updateActiveMediaPackage = true, activeMediaPackage = activePkg)
            }
        }
    }

    private fun switchEngine(targetKind: AudioEngineKind, withProjection: Boolean) {
        val nextEngine = switcher.ensureActive(targetKind); observeActiveEngine(nextEngine)
        if (!withProjection) projectionHelper.release()
        promoteForeground(PulsoRuntimeBus.snapshot.value, forceProjectionType = withProjection)
        val guardState = himigGuard.state.value
        if (nextEngine is PulsoPcmEngineAdapter) nextEngine.setNonHimigMediaPlaying(guardState.activeMediaPackage != null)
        dspScope.launch {
            nextEngine.setExternalBypass(if (guardState.himigBypassActive) BypassReason.HIMIG_PLAYING else BypassReason.NONE)
            reloadFromPreferences()
            publishSnapshot(activeEngineKind = targetKind, proPcmReady = projectionHelper.isActive, updateCaptureWarning = true, captureWarning = if (targetKind == AudioEngineKind.PRO_PCM) PcmCaptureConfigPolicy.EXPERIMENTAL_CAPTURE_NOTE else null)
        }
    }

    private fun observeActiveEngine(engine: PulsoAudioEngine) {
        engineStatusJob?.cancel()
        engineStatusJob = serviceScope.launch { engine.status.collect { publishSnapshot(engineStatus = it) } }
    }

    private fun promoteForeground(snapshot: PulsoRuntimeSnapshot, forceProjectionType: Boolean) {
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or (if (forceProjectionType || projectionHelper.isActive) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0)
        } else 0
        ServiceCompat.startForeground(this, PulsoNotificationHelper.NOTIFICATION_ID, PulsoNotificationHelper.buildNotification(this, snapshot), fgType)
    }

    private suspend fun reloadFromPreferences() {
        val config = prefs.getActiveConfig(); currentConfig = config
        activeEngine?.let { eng ->
            if (eng is PulsoPcmEngineAdapter) eng.updateBufferSizeMs(prefs.getPcmBufferSizeMs())
            eng.updateVolumeFraction(currentVolumeFraction); eng.updateUserExcludedPackages(prefs.getUserExcludedPackages())
            eng.setEngineMode(prefs.getEngineMode()); eng.updateConfig(config)
        }
        publishSnapshot(activeConfig = config, notificationAccessGranted = HimigMediaSessionMonitor.isNotificationListenerEnabled(this), dumpPermissionGranted = dumpTracker.hasDumpPermission(), dumpTrackingEnabled = prefs.isDumpTrackingEnabled())
    }

    private suspend fun maybeApplyAppProfile(activeMediaPackage: String?) {
        if (!prefs.isAutoSwitchAppProfileEnabled()) return
        val deviceKey = currentDeviceKey ?: PulsoRuntimeBus.snapshot.value.activeOutput.deviceKey
        val resolved = ProfileResolutionPolicy.resolve(
            activeMediaPackage, deviceKey, prefs.getAppProfiles(), prefs.getDeviceProfiles(), prefs.getEffectiveExcludedPackages()
        ) ?: return
        val nextCfg = resolved.toDspConfig(masterEnabled = currentConfig.masterEnabled)
        currentConfig = nextCfg
        activeEngine?.updateConfig(nextCfg)
        publishSnapshot(activeConfig = nextCfg)
    }

    private fun handleOutputChanged(nextOutput: ActiveAudioOutput) {
        val prevKey = currentDeviceKey
        val prevLabel = PulsoRuntimeBus.snapshot.value.activeOutput.displayName
        currentDeviceKey = nextOutput.deviceKey
        var updatedConfig = currentConfig
        val routeChanged = prefs.isAutoSwitchDeviceProfileEnabled() && prevKey != null && prevKey != nextOutput.deviceKey
        if (routeChanged) {
            prefs.saveDeviceProfile(prevKey, EqDeviceProfile.fromDspConfig(updatedConfig, prevLabel))
            prefs.getDeviceProfiles()[nextOutput.deviceKey]?.let {
                updatedConfig = it.toDspConfig(masterEnabled = updatedConfig.masterEnabled)
                currentConfig = updatedConfig
                prefs.saveActiveConfig(updatedConfig)
            }
        }
        dspScope.launch {
            if (routeChanged) activeEngine?.updateConfig(updatedConfig)
            publishSnapshot(activeOutput = nextOutput, activeConfig = updatedConfig)
        }
    }

    private fun publishSnapshot(
        engineStatus: DspEngineStatus? = null, activeOutput: ActiveAudioOutput? = null,
        himigBypassActive: Boolean? = null, updateActiveMediaPackage: Boolean = false,
        activeMediaPackage: String? = null, notificationAccessGranted: Boolean? = null,
        activeConfig: PulsoDspConfig? = null, activeEngineKind: AudioEngineKind? = null,
        proPcmReady: Boolean? = null, updateCaptureWarning: Boolean = false,
        captureWarning: String? = null, dumpPermissionGranted: Boolean? = null,
        dumpTrackingEnabled: Boolean? = null, currentVolumeFraction: Float? = null, allowNotificationSync: Boolean = true
    ) {
        var latest = PulsoRuntimeBus.snapshot.value
        PulsoRuntimeBus.updateSnapshot { prev ->
            val nextCfg = activeConfig ?: prev.activeConfig
            val nextVol = currentVolumeFraction ?: prev.currentVolumeFraction
            val nextHeadroom = if (activeConfig != null || currentVolumeFraction != null) {
                PulsoCurveSampler.buildPlan(nextCfg, currentVolumeFraction = nextVol).autoHeadroomOffsetDb
            } else prev.activeAutoHeadroomDb
            prev.copy(
                isServiceRunning = started, engineStatus = engineStatus ?: prev.engineStatus,
                activeOutput = activeOutput ?: prev.activeOutput, himigBypassActive = himigBypassActive ?: prev.himigBypassActive,
                activeMediaPackage = if (updateActiveMediaPackage) activeMediaPackage else prev.activeMediaPackage,
                notificationAccessGranted = notificationAccessGranted ?: prev.notificationAccessGranted,
                activeConfig = nextCfg, activeEngineKind = activeEngineKind ?: prev.activeEngineKind,
                halCapabilities = halCapabilities, halBufferInfo = halBufferInfo, pcmBufferSizeMs = prefs.getPcmBufferSizeMs(),
                currentVolumeFraction = nextVol, activeAutoHeadroomDb = nextHeadroom,
                proPcmReady = proPcmReady ?: prev.proPcmReady,
                captureWarning = if (updateCaptureWarning) captureWarning else prev.captureWarning,
                dumpPermissionGranted = dumpPermissionGranted ?: prev.dumpPermissionGranted,
                dumpTrackingEnabled = dumpTrackingEnabled ?: prev.dumpTrackingEnabled
            ).also { latest = it }
        }
        val metaKey = NotificationMetaKey.from(latest)
        if (allowNotificationSync && metaKey != lastNotificationMetaKey) {
            lastNotificationMetaKey = metaKey
            if (started) PulsoNotificationHelper.updateNotification(this, latest)
            PulsoQsTileService.requestRefresh(this); com.kurixutian.pulso.widget.PulsoWidgetUpdater.requestUpdate(this)
        }
    }

    private fun teardownCommon() {
        started = false; himigGuard.cancel(); volumeObserver.stop(); outputRouter.stop(); dumpTracker.stop(); sessionReceiver.unregister(this); engineStatusJob?.cancel()
    }

    private fun stopEngineAndSelf() {
        teardownCommon(); switcher.releaseActiveSync(); projectionHelper.release()
        PulsoRuntimeBus.updateSnapshot { it.copy(isServiceRunning = false, himigBypassActive = false, proPcmReady = false, captureWarning = null) }
        stopForeground(STOP_FOREGROUND_REMOVE); PulsoQsTileService.requestRefresh(this); com.kurixutian.pulso.widget.PulsoWidgetUpdater.requestUpdate(this); stopSelf()
    }

    override fun onDestroy() {
        teardownCommon(); serviceScope.cancel(); dspScope.cancel(); switcher.releaseActiveSync(); projectionHelper.release()
        PulsoRuntimeBus.updateSnapshot { it.copy(isServiceRunning = false, himigBypassActive = false, proPcmReady = false) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val LIVE_CONFIG_MIN_INTERVAL_MS = 32L
        const val ACTION_START = "com.kurixutian.pulso.action.START"
        const val ACTION_STOP = "com.kurixutian.pulso.action.STOP"
        const val ACTION_TOGGLE_MASTER = "com.kurixutian.pulso.action.TOGGLE_MASTER"
        const val ACTION_RELOAD_CONFIG = "com.kurixutian.pulso.action.RELOAD_CONFIG"
        const val ACTION_START_PRO_PCM = "com.kurixutian.pulso.action.START_PRO_PCM"
        const val ACTION_SWITCH_TO_NATIVE = "com.kurixutian.pulso.action.SWITCH_TO_NATIVE"
        const val EXTRA_PROJECTION_RESULT_CODE = "extra_projection_result_code"
        const val EXTRA_PROJECTION_DATA = "extra_projection_data"
    }
}
