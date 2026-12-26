package com.kurixutian.pulso.engine.pcm

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Process
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pluggable PCM audio capture transport so future Shizuku `AudioPolicy`
 * (`ROUTE_FLAG_LOOP_BACK`) can replace `AudioPlaybackCapture` without touching core DSP.
 */
interface PcmCaptureTransport {
    val isRunning: Boolean
    fun start(processor: PulsoPcmProcessor, userExcludedPackages: Set<String>, includeGames: Boolean = false)
    fun setPaused(paused: Boolean)
    fun setNonHimigMediaPlaying(playing: Boolean)
    fun setBufferSizeMs(ms: Int) {}
    fun stopSync()
}

/**
 * Non-root `AudioPlaybackCapture` transport (API 29+).
 * - Enforces `RECORD_AUDIO` permission cleanly.
 * - Tries `ENCODING_PCM_FLOAT`, falling back automatically to universal `ENCODING_PCM_16BIT`.
 * - Prevents feedback howl via BOTH `excludeUid(Process.myUid())` and `ALLOW_CAPTURE_BY_NONE`.
 * - Hard-excludes all Himig UIDs.
 */
class AudioPlaybackCaptureTransport(
    context: Context,
    private val mediaProjection: MediaProjection?,
    private val sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ,
    private val policy: PcmCaptureConfigPolicy = PcmCaptureConfigPolicy(),
    initialBufferSizeMs: Int = 0,
    private val onWarningChanged: (String?) -> Unit = {},
    private val onError: (String?) -> Unit = {}
) : PcmCaptureTransport {

    private val appContext = context.applicationContext
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val nonHimigMediaPlaying = AtomicBoolean(false)
    @Volatile private var targetBufferSizeMs: Int = PcmBufferSizing.normalizeMs(initialBufferSizeMs)

    @Volatile private var workerThread: Thread? = null
    @Volatile private var activeRecord: AudioRecord? = null
    @Volatile private var activeTrack: AudioTrack? = null

    override val isRunning: Boolean get() = running.get()

    @SuppressLint("MissingPermission")
    override fun start(processor: PulsoPcmProcessor, userExcludedPackages: Set<String>, includeGames: Boolean) {
        if (running.get()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            onError("Pro PCM requires Android 10 (API 29) or higher.")
            return
        }
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onError("Microphone permission is required by Android for AudioPlaybackCapture.")
            return
        }
        val projection = mediaProjection ?: run {
            onError("MediaProjection consent is required to start Pro PCM capture.")
            return
        }

        val excludedUids = policy.computeExcludedUids(
            myUid = Process.myUid(),
            himigUids = resolveUids(HIMIG_EXCLUDED_PACKAGES),
            userExcludedUids = resolveUids(userExcludedPackages)
        )
        val captureCfg = AudioPlaybackCaptureConfiguration.Builder(projection).apply {
            addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            if (includeGames) addMatchingUsage(AudioAttributes.USAGE_GAME)
            excludedUids.forEach(::excludeUid)
        }.build()

        // Try float PCM first, fall back to universal 16-bit PCM for OEM HAL compatibility.
        val pair = tryCreatePair(captureCfg, AudioFormat.ENCODING_PCM_FLOAT)
            ?: tryCreatePair(captureCfg, AudioFormat.ENCODING_PCM_16BIT)

        if (pair == null) {
            onError("Device Audio HAL rejected AudioPlaybackCapture (float & 16-bit).")
            return
        }
        val (record, track, encoding) = pair
        processor.configure(sampleRateHz)
        activeRecord = record
        activeTrack = track
        running.set(true)
        policy.resetSilenceTimer()
        onError(null)
        onWarningChanged(PcmCaptureConfigPolicy.EXPERIMENTAL_CAPTURE_NOTE)

        val thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                runFloatLoop(record, track, processor)
            } else {
                runPcm16Loop(record, track, processor)
            }
        }, "PulsoProPcmLoop")
        workerThread = thread
        thread.start()
    }

    @SuppressLint("MissingPermission")
    private fun tryCreatePair(
        captureCfg: AudioPlaybackCaptureConfiguration,
        encoding: Int
    ): Triple<AudioRecord, AudioTrack, Int>? {
        val bytesPerFrame = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
            PcmBufferSizing.STEREO_FLOAT_BYTES_PER_FRAME
        } else {
            PcmBufferSizing.STEREO_PCM16_BYTES_PER_FRAME
        }
        val minRec = AudioRecord.getMinBufferSize(sampleRateHz, AudioFormat.CHANNEL_IN_STEREO, encoding)
        val minTrk = AudioTrack.getMinBufferSize(sampleRateHz, AudioFormat.CHANNEL_OUT_STEREO, encoding)
        val recBytes = PcmBufferSizing.computeBufferBytes(sampleRateHz, bytesPerFrame, minRec, targetBufferSizeMs, FRAMES_PER_BUFFER)
        val trkBytes = PcmBufferSizing.computeBufferBytes(sampleRateHz, bytesPerFrame, minTrk, targetBufferSizeMs, FRAMES_PER_BUFFER)
        val perfMode = if (PcmBufferSizing.useLowLatencyMode(targetBufferSizeMs)) {
            AudioTrack.PERFORMANCE_MODE_LOW_LATENCY
        } else {
            AudioTrack.PERFORMANCE_MODE_NONE
        }

        val rec = runCatching {
            AudioRecord.Builder()
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(encoding)
                        .setSampleRate(sampleRateHz)
                        .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(recBytes)
                .setAudioPlaybackCaptureConfig(captureCfg)
                .build()
        }.getOrNull() ?: return null

        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { rec.release() }
            return null
        }

        val trk = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(encoding)
                        .setSampleRate(sampleRateHz)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(trkBytes)
                .setPerformanceMode(perfMode)
                .build()
        }.getOrNull()

        if (trk == null || trk.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { rec.release() }
            runCatching { trk?.release() }
            return null
        }
        return Triple(rec, trk, encoding)
    }

    override fun setPaused(paused: Boolean) {
        this.paused.set(paused)
        if (paused) policy.resetSilenceTimer()
    }

    override fun setNonHimigMediaPlaying(playing: Boolean) {
        nonHimigMediaPlaying.set(playing)
    }

    override fun setBufferSizeMs(ms: Int) {
        targetBufferSizeMs = PcmBufferSizing.normalizeMs(ms)
    }

    override fun stopSync() {
        running.set(false)
        val rec = activeRecord; val trk = activeTrack
        activeRecord = null; activeTrack = null
        runCatching { rec?.stop() }
        runCatching { trk?.pause() }
        runCatching { trk?.flush() }
        workerThread?.let { t -> if (t !== Thread.currentThread()) runCatching { t.join(400L) } }
        workerThread = null
        runCatching { rec?.release() }
        runCatching { trk?.release() }
        policy.resetSilenceTimer()
        onWarningChanged(null)
    }

    private fun runFloatLoop(record: AudioRecord, track: AudioTrack, processor: PulsoPcmProcessor) {
        val buffer = FloatArray(FRAMES_PER_BUFFER * 2)
        var lastAudioAtMs = SystemClock.elapsedRealtime()
        var lastWarning: String? = PcmCaptureConfigPolicy.EXPERIMENTAL_CAPTURE_NOTE
        try {
            record.startRecording(); track.play()
            while (running.get()) {
                val read = record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (read <= 0) { if (read < 0) break; continue }
                val now = SystemClock.elapsedRealtime()
                val isPaused = paused.get()
                val rms = policy.computeRms(buffer, read)
                if (rms >= PcmCaptureConfigPolicy.SILENCE_RMS_THRESHOLD) lastAudioAtMs = now
                lastWarning = updateWarning(lastWarning, rms, isPaused, now)
                if (!nonHimigMediaPlaying.get() && now - lastAudioAtMs >= PcmCaptureConfigPolicy.IDLE_STOP_DURATION_MS) {
                    Thread.sleep(60L); continue
                }
                if (isPaused) buffer.fill(0f, 0, read) else processor.processStereoInterleaved(buffer, read / 2)
                track.write(buffer, 0, read, AudioTrack.WRITE_BLOCKING)
            }
        } catch (t: Throwable) {
            if (running.get()) onError("Pro PCM loop stopped: ${t.message ?: t::class.simpleName}")
        } finally { cleanupInLoop(record, track) }
    }

    private fun runPcm16Loop(record: AudioRecord, track: AudioTrack, processor: PulsoPcmProcessor) {
        val buffer = ShortArray(FRAMES_PER_BUFFER * 2)
        val probe = FloatArray(FRAMES_PER_BUFFER * 2)
        var lastAudioAtMs = SystemClock.elapsedRealtime()
        var lastWarning: String? = PcmCaptureConfigPolicy.EXPERIMENTAL_CAPTURE_NOTE
        try {
            record.startRecording(); track.play()
            while (running.get()) {
                val read = record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (read <= 0) { if (read < 0) break; continue }
                val now = SystemClock.elapsedRealtime()
                val isPaused = paused.get()
                for (i in 0 until read) probe[i] = buffer[i] / 32768f
                val rms = policy.computeRms(probe, read)
                if (rms >= PcmCaptureConfigPolicy.SILENCE_RMS_THRESHOLD) lastAudioAtMs = now
                lastWarning = updateWarning(lastWarning, rms, isPaused, now)
                if (!nonHimigMediaPlaying.get() && now - lastAudioAtMs >= PcmCaptureConfigPolicy.IDLE_STOP_DURATION_MS) {
                    Thread.sleep(60L); continue
                }
                if (isPaused) buffer.fill(0, 0, read) else processor.processStereoInterleaved(buffer, read / 2)
                track.write(buffer, 0, read, AudioTrack.WRITE_BLOCKING)
            }
        } catch (t: Throwable) {
            if (running.get()) onError("Pro PCM loop stopped: ${t.message ?: t::class.simpleName}")
        } finally { cleanupInLoop(record, track) }
    }

    private fun updateWarning(last: String?, rms: Double, isPaused: Boolean, nowMs: Long): String? {
        val drm = policy.evaluateSilenceWarning(rms, nonHimigMediaPlaying.get(), isPaused, nowMs)
        val next = drm ?: PcmCaptureConfigPolicy.EXPERIMENTAL_CAPTURE_NOTE
        if (next != last) onWarningChanged(next)
        return next
    }

    private fun cleanupInLoop(record: AudioRecord, track: AudioTrack) {
        running.set(false)
        runCatching { record.stop() }
        runCatching { track.pause() }
        runCatching { track.flush() }
        runCatching { record.release() }
        runCatching { track.release() }
    }

    private fun resolveUids(packages: Set<String>): List<Int> {
        val pm = appContext.packageManager
        return packages.mapNotNull { pkg ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0)).uid
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0).uid
                }
            }.getOrNull()
        }
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE_HZ = 48_000
        private const val FRAMES_PER_BUFFER = 512
    }
}
