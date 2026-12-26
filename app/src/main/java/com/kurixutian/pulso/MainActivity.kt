package com.kurixutian.pulso

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kurixutian.pulso.engine.dsp.SpectrumVisualizerController
import com.kurixutian.pulso.session.PulsoDspService
import com.kurixutian.pulso.session.SystemPowerHelper
import com.kurixutian.pulso.ui.PulsoViewModel
import com.kurixutian.pulso.ui.components.GlassDropdownRequest
import com.kurixutian.pulso.ui.components.GlobalSignalPathSheet
import com.kurixutian.pulso.ui.components.LiquidGlassDropdownOverlay
import com.kurixutian.pulso.ui.components.LocalGlassDropdownController
import com.kurixutian.pulso.ui.components.LocalLiquidGlassBackdrop
import com.kurixutian.pulso.ui.components.LocalLiquidGlassEnabled
import com.kurixutian.pulso.ui.components.LocalLiquidGlassTuning
import com.kurixutian.pulso.ui.components.LocalSeamlessBorders
import com.kurixutian.pulso.ui.components.PulsoAmbientVisualizer
import com.kurixutian.pulso.ui.components.PulsoBottomNav
import com.kurixutian.pulso.ui.components.PulsoTab
import com.kurixutian.pulso.ui.components.PulsoTopHeader
import com.kurixutian.pulso.ui.screens.AppsScreen
import com.kurixutian.pulso.ui.screens.EqualizerScreen
import com.kurixutian.pulso.ui.screens.ProfilesScreen
import com.kurixutian.pulso.ui.screens.SettingsScreen
import com.kurixutian.pulso.ui.theme.PulsoBlack
import com.kurixutian.pulso.ui.theme.PulsoMotion
import com.kurixutian.pulso.ui.theme.PulsoTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

class MainActivity : ComponentActivity() {
    private val viewModel: PulsoViewModel by viewModels()
    private lateinit var visualizerController: SpectrumVisualizerController

    private val notifPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { startPulsoService() }
    private val recordAudioLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setVisualizerEnabled(granted)
    }
    private val proPcmAudioPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchMediaProjectionConsent()
        else viewModel.postMessage("Microphone permission is required for Pro PCM capture.")
    }
    private val mediaProjectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode != RESULT_OK || data == null) {
            viewModel.postMessage("Screen capture cancelled — staying on Native DP.")
            return@registerForActivityResult
        }
        ContextCompat.startForegroundService(
            this,
            Intent(this, PulsoDspService::class.java).apply {
                action = PulsoDspService.ACTION_START_PRO_PCM
                putExtra(PulsoDspService.EXTRA_PROJECTION_RESULT_CODE, result.resultCode)
                putExtra(PulsoDspService.EXTRA_PROJECTION_DATA, data)
            }
        )
        viewModel.postMessage("Starting Pulso Pro PCM Engine…")
    }
    private val importAutoEqLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { readTextFromUri(it)?.let { txt -> viewModel.importAutoEqTxt(txt, queryDisplayName(it)) } }
    }
    private val importJsonLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { readTextFromUri(it)?.let(viewModel::importProfileJson) }
    }
    private val exportJsonLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { runCatching { contentResolver.openOutputStream(it)?.use { out -> out.write(viewModel.exportCurrentProfilesJson().toByteArray(Charsets.UTF_8)) } } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        visualizerController = SpectrumVisualizerController(this)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsState()
            PulsoTheme(appUiFont = state.appUiFont, colorThemeMode = state.colorThemeMode, amoledPureBlack = state.amoledPureBlack) {
                val lifecycleOwner = LocalLifecycleOwner.current
                val backdrop = rememberLayerBackdrop { drawRect(PulsoBlack); drawContent() }
                val navigationBackdrop = rememberLayerBackdrop { drawRect(PulsoBlack); drawContent() }
                var selectedTab by remember { mutableStateOf(PulsoTab.EQ) }
                var showSignalPath by remember { mutableStateOf(false) }
                var activeDropdown by remember { mutableStateOf<GlassDropdownRequest?>(null) }
                var headerHeightDp by remember { mutableStateOf(108.dp) }
                var bottomNavHeightDp by remember { mutableStateOf(96.dp) }
                val density = LocalDensity.current
                val eqScrollState = rememberScrollState()
                val profilesScrollState = rememberScrollState()
                val settingsScrollState = rememberScrollState()
                val appsListState = rememberLazyListState()
                val headerThresholdPx = with(density) { 56.dp.toPx() }
                val headerScrollProgress by remember(selectedTab, headerThresholdPx) {
                    derivedStateOf {
                        val px = when (selectedTab) {
                            PulsoTab.EQ -> eqScrollState.value.toFloat()
                            PulsoTab.PROFILES -> profilesScrollState.value.toFloat()
                            PulsoTab.SETTINGS -> settingsScrollState.value.toFloat()
                            PulsoTab.APPS -> if (appsListState.firstVisibleItemIndex > 0) headerThresholdPx else appsListState.firstVisibleItemScrollOffset.toFloat()
                        }
                        (px / headerThresholdPx).coerceIn(0f, 1f)
                    }
                }
                val snackbarHostState = remember { SnackbarHostState() }

                DisposableEffect(lifecycleOwner, state.visualizerEnabled, state.backdropViz.enabled, selectedTab) {
                    val wantViz = state.backdropViz.enabled || (state.visualizerEnabled && selectedTab == PulsoTab.EQ)
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_START && wantViz) {
                            visualizerController.start(0)
                        } else if (event == Lifecycle.Event.ON_STOP) {
                            visualizerController.stop()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    if (wantViz) visualizerController.start(0) else visualizerController.stop()
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        visualizerController.stop()
                    }
                }

                LaunchedEffect(state.snackbarMessage) {
                    state.snackbarMessage?.let { msg -> snackbarHostState.showSnackbar(msg); viewModel.clearSnackbar() }
                }

                val headerTitle = when (selectedTab) {
                    PulsoTab.EQ -> "Pulso EQ"
                    PulsoTab.PROFILES -> "Profiles"
                    PulsoTab.APPS -> "Apps & Guard"
                    PulsoTab.SETTINGS -> "Settings"
                }

                CompositionLocalProvider(
                    LocalLiquidGlassBackdrop provides backdrop,
                    LocalLiquidGlassEnabled provides state.liquidGlassEnabled,
                    LocalLiquidGlassTuning provides state.glassTuning,
                    LocalSeamlessBorders provides state.seamlessBorders,
                    LocalGlassDropdownController provides { activeDropdown = it }
                ) {
                    Box(modifier = Modifier.fillMaxSize().background(PulsoBlack)) {
                        Box(modifier = Modifier.fillMaxSize().layerBackdrop(navigationBackdrop)) {
                            Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                                PulsoAmbientVisualizer(
                                    spectrumBinsFlow = visualizerController.bins,
                                    tuning = state.backdropViz,
                                    isActiveAudio = state.runtime.isServiceRunning && state.config.masterEnabled && !state.runtime.himigBypassActive
                                )
                            }

                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = { fadeIn(PulsoMotion.standardTween(200)) togetherWith fadeOut(PulsoMotion.standardTween(160)) },
                                label = "pulsoTabSwitch",
                                modifier = Modifier.fillMaxSize()
                            ) { tab ->
                                if (tab == PulsoTab.APPS) {
                                    AppsScreen(
                                        state = state,
                                        onEngineModeChange = viewModel::setEngineMode,
                                        onDumpTrackingChange = viewModel::setDumpTrackingEnabled,
                                        onOpenNotificationAccess = ::openNotificationAccessSettings,
                                        onOpenBatterySettings = ::openBatterySettings,
                                        onToggleExcludedApp = viewModel::toggleExcludedApp,
                                        onAssignAppProfile = viewModel::saveCurrentForApp,
                                        topContentPadding = headerHeightDp,
                                        bottomContentPadding = bottomNavHeightDp + 16.dp,
                                        listState = appsListState
                                    )
                                } else {
                                    val tabScroll = when (tab) {
                                        PulsoTab.EQ -> eqScrollState
                                        PulsoTab.PROFILES -> profilesScrollState
                                        else -> settingsScrollState
                                    }
                                    Column(modifier = Modifier.fillMaxSize().verticalScroll(tabScroll).padding(start = 16.dp, end = 16.dp, top = headerHeightDp + 8.dp, bottom = bottomNavHeightDp + 16.dp)) {
                                        when (tab) {
                                            PulsoTab.EQ -> EqualizerScreen(
                                                state = state, spectrumBinsFlow = visualizerController.bins,
                                                onOpenSignalPath = { showSignalPath = true }, onStartService = ::requestStartService,
                                                onOpenNotificationAccess = ::openNotificationAccessSettings,
                                                onOpenAccessibilitySettings = ::openAccessibilitySettings, onRequestProPcm = ::requestProPcmCapture,
                                                onToggleAbSlot = viewModel::toggleAbSlot, onCopyAbSlot = viewModel::copyAbSlot,
                                                onUndo = viewModel::undo, onRedo = viewModel::redo,
                                                onEqEnabledChange = viewModel::setEqEnabled, onPeqModeChange = viewModel::setPeqMode,
                                                onBandCountChange = viewModel::setBandCount, onChannelSplitChange = viewModel::setChannelSplitEnabled,
                                                onEditingChannelChange = viewModel::setEditingRightChannel,
                                                onBandLevelPreview = viewModel::previewBandLevel, onBandLevelCommit = viewModel::setBandLevel,
                                                onPresetSelect = viewModel::applyBuiltInPreset, onApplyProfile = viewModel::applyProfile,
                                                onSaveCustomPreset = viewModel::saveCustomPreset, onDeleteCustomPreset = viewModel::deleteCustomPreset,
                                                onUpdatePeqBand = viewModel::updatePeqBand, onPreviewPeqBand = viewModel::previewPeqBand, onCommitPeqBand = viewModel::commitPeqBand, onAddPeqBand = viewModel::addPeqBand, onRemovePeqBand = viewModel::removePeqBand,
                                                onPreampChange = viewModel::setPreampDb, onToggleAutoHeadroom = viewModel::toggleAutoHeadroom, onBakeAutoHeadroom = viewModel::bakeAutoHeadroomToPreamp,
                                                onLimiterChange = viewModel::setLimiterEnabled, onLimiterThresholdChange = viewModel::setLimiterThresholdDb, onLimiterRatioChange = viewModel::setLimiterRatio,
                                                onBalanceChange = viewModel::setBalance, onPipelineModeChange = viewModel::setPipelineMode,
                                                onMbcUpdate = viewModel::updateMbc, onApplyMbcPreset = viewModel::applyMbcPreset,
                                                onIsoLoudnessEnabledChange = viewModel::setIsoLoudnessEnabled, onIsoLoudnessRefChange = viewModel::setIsoLoudnessRefPercent, onIsoLoudnessStrengthChange = viewModel::setIsoLoudnessStrengthPercent,
                                                onToneUpdate = viewModel::updateTone, onSpatialUpdate = viewModel::updateSpatial, onReverbPresetSelect = viewModel::applyReverbPreset
                                            )
                                            PulsoTab.PROFILES -> ProfilesScreen(
                                                state = state, onSaveToDevice = viewModel::saveCurrentToActiveDevice,
                                                onApplyProfile = viewModel::applyProfile, onPresetSelect = viewModel::applyBuiltInPreset,
                                                onApplyAutoEqEntry = viewModel::applyAutoEqEntry,
                                                onApplyOnlineAutoEqEntry = viewModel::applyOnlineAutoEqEntry,
                                                onDeleteDeviceProfile = viewModel::deleteDeviceProfile, onDeleteAppProfile = viewModel::deleteAppProfile,
                                                onImportAutoEq = { importAutoEqLauncher.launch(arrayOf("text/plain", "*/*")) },
                                                onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                                onExportJson = { exportJsonLauncher.launch("pulso_eq_backup_v2.json") }
                                            )
                                            PulsoTab.SETTINGS -> SettingsScreen(
                                                state = state,
                                                onToggleService = { on -> if (on) requestStartService() else stopPulsoService() },
                                                onSelectNativeEngine = ::switchToNativeEngine, onRequestProPcmEngine = ::requestProPcmCapture,
                                                onPeqResolutionChange = viewModel::setPeqResolutionBands,
                                                onPcmBufferSizeChange = viewModel::setPcmBufferSizeMs,
                                                onAutoSwitchDeviceChange = viewModel::setAutoSwitchDeviceProfile,
                                                onAutoSwitchAppChange = viewModel::setAutoSwitchAppProfile,
                                                onVisualizerEnabledChange = ::toggleVisualizerPermission,
                                                onAutoStartOnBootChange = viewModel::setAutoStartOnBoot,
                                                onLiquidGlassEnabledChange = viewModel::setLiquidGlassEnabled,
                                                onGlassTuningChange = viewModel::updateGlassTuning,
                                                onHeaderStyleChange = viewModel::setHeaderStyle,
                                                onSeamlessBordersChange = viewModel::setSeamlessBorders,
                                                onAmoledPureBlackChange = viewModel::setAmoledPureBlack,
                                                onAppUiFontChange = viewModel::setAppUiFont,
                                                onColorThemeChange = viewModel::setColorThemeMode,
                                                onBackdropVizChange = viewModel::updateBackdropViz,
                                                onOpenNotificationAccess = ::openNotificationAccessSettings,
                                                onOpenBatterySettings = ::openBatterySettings,
                                                onOpenAccessibilitySettings = ::openAccessibilitySettings
                                            )
                                            PulsoTab.APPS -> Unit
                                        }
                                    }
                                }
                            }
                        }

                        // Sibling Himig-matched top header supporting Progressive / Full-Width / Floating Glass.
                        PulsoTopHeader(
                            title = headerTitle,
                            headerStyle = state.headerStyle,
                            runtime = state.runtime,
                            masterEnabled = state.config.masterEnabled,
                            navigationBackdrop = navigationBackdrop,
                            scrollProgress = headerScrollProgress,
                            onOpenSignalPath = { showSignalPath = true },
                            onToggleMaster = { viewModel.toggleMasterEnabled() },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .onSizeChanged { size -> headerHeightDp = with(density) { size.height.toDp() } }
                        )

                        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomNavHeightDp + 10.dp, start = 20.dp, end = 20.dp))
                        PulsoBottomNav(
                            selectedTab = selectedTab,
                            backdrop = navigationBackdrop,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .onSizeChanged { size -> bottomNavHeightDp = with(density) { size.height.toDp() } }
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                                .fillMaxWidth()
                        ) { selectedTab = it }
                        if (showSignalPath) GlobalSignalPathSheet(state.runtime, state.config) { showSignalPath = false }
                        activeDropdown?.let { req -> LiquidGlassDropdownOverlay(req, navigationBackdrop) { activeDropdown = null } }
                    }
                }
            }
        }
    }

    override fun onResume() { super.onResume(); viewModel.refreshNotificationAccess() }

    private fun requestStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else startPulsoService()
    }

    private fun startPulsoService() = ContextCompat.startForegroundService(this, Intent(this, PulsoDspService::class.java).apply { action = PulsoDspService.ACTION_START })
    private fun stopPulsoService() { startService(Intent(this, PulsoDspService::class.java).apply { action = PulsoDspService.ACTION_STOP }) }
    private fun switchToNativeEngine() { startService(Intent(this, PulsoDspService::class.java).apply { action = PulsoDspService.ACTION_SWITCH_TO_NATIVE }) }
    private fun requestProPcmCapture() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) { viewModel.postMessage("Pro PCM requires Android 10 or higher."); return }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) proPcmAudioPermLauncher.launch(Manifest.permission.RECORD_AUDIO) else launchMediaProjectionConsent()
    }
    private fun launchMediaProjectionConsent() {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager ?: return
        mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
    }
    private fun toggleVisualizerPermission(enabled: Boolean) {
        if (enabled && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO) else viewModel.setVisualizerEnabled(enabled)
    }

    private fun openNotificationAccessSettings() = runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    private fun openAccessibilitySettings() = runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    private fun openBatterySettings() = runCatching { startActivity(SystemPowerHelper.buildBatterySettingsIntent(this)) }
    private fun readTextFromUri(uri: Uri): String? = runCatching { contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } }.getOrNull()
    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}
