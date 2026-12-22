package com.kurixutian.pulso.engine.dsp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Opt-in lifecycle-bound Android [Visualizer] FFT controller.
 * Only attaches when user grants `RECORD_AUDIO` and the EQ screen is foregrounded;
 * immediately releases in [stop] to avoid any background CPU drain.
 */
class SpectrumVisualizerController(
    context: Context,
    private val binCount: Int = 32,
    private val minFrameIntervalMs: Long = 20L
) {
    private val appContext = context.applicationContext
    private var visualizer: Visualizer? = null
    private var lastUpdateAtMs: Long = 0L
    private var smoothBins = FloatArray(binCount)

    private val _bins = MutableStateFlow(FloatArray(binCount))
    val bins: StateFlow<FloatArray> = _bins.asStateFlow()

    @Volatile
    var lastError: String? = null
        private set

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun start(sessionId: Int = 0) {
        if (visualizer != null) return
        if (!hasRecordAudioPermission()) {
            lastError = "RECORD_AUDIO permission required for live spectrum."
            return
        }
        try {
            val viz = Visualizer(sessionId)
            val range = Visualizer.getCaptureSizeRange()
            viz.captureSize = CAPTURE_SIZE.coerceIn(range[0], range[1])
            // Normalize so visualizer reacts cleanly at low and medium media volume.
            runCatching { viz.scalingMode = Visualizer.SCALING_MODE_NORMALIZED }
            viz.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, wf: ByteArray?, sr: Int) {}
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, sr: Int) {
                        if (fft == null) return
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastUpdateAtMs < minFrameIntervalMs) return
                        lastUpdateAtMs = now
                        val hz = if (sr > 0) sr / 1000 else 48_000
                        smoothBins = FftSpectrumMapper.mapFftToLogBins(
                            fftBytes = fft,
                            sampleRateHz = hz,
                            binCount = binCount,
                            previous = smoothBins,
                            attack = 0.80f,
                            decay = 0.30f
                        )
                        _bins.value = smoothBins
                    }
                },
                Visualizer.getMaxCaptureRate(),
                false,
                true
            )
            viz.enabled = true
            visualizer = viz
            lastError = null
        } catch (t: Throwable) {
            lastError = "Visualizer unavailable: ${t.message ?: t::class.simpleName}"
            stop()
        }
    }

    fun stop() {
        visualizer?.let { viz ->
            runCatching { viz.enabled = false }
            runCatching { viz.setDataCaptureListener(null, 0, false, false) }
            runCatching { viz.release() }
        }
        visualizer = null
        smoothBins = FloatArray(binCount)
        _bins.value = smoothBins
    }

    companion object {
        // 1024-pt FFT gives ~47 Hz bin resolution at 48 kHz so kick/sub-bass separate cleanly.
        private const val CAPTURE_SIZE = 1024
    }
}
