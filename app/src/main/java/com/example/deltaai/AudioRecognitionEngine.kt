package com.example.deltaai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class AudioEvent(
    val category: String,
    val label: String,
    val confidence: Float,
    val rmsDb: Float,
    val source: String,
    val timestampMs: Long
)

/** Lightweight on-device PCM event detector. It labels uncertain audio; it does not claim ML-grade classification. */
class AudioRecognitionEngine(
    private val context: Context,
    private val projection: MediaProjection?,
    private val onEvent: (AudioEvent) -> Unit,
    private val onStatus: (String) -> Unit
) {
    @Volatile private var stopping = false
    private var audioRecord: AudioRecord? = null
    private var thread: HandlerThread? = null
    private var lastEventAtMs = 0L

    fun start() {
        if (stopping) return
        try {
            val record = if (Build.VERSION.SDK_INT >= 29) {
                createInternalRecord(projection) ?: createMicrophoneRecord()
            } else {
                createMicrophoneRecord()
            }
            if (record == null) {
                onStatus("声音识别未启动：没有可用且已授权的音频输入。")
                return
            }
            audioRecord = record
            thread = HandlerThread("DeltaAI-Audio").apply { start() }
            val handler = Handler(thread!!.looper)
            handler.post {
                readLoop(record)
            }
            onStatus("声音识别已启动 · 正在监听${if (record === microphoneRecord) "麦克风" else "内部音频"}")
        } catch (error: Exception) {
            Log.w(TAG, "Audio capture startup failed", error)
            onStatus("声音识别启动失败：${error.localizedMessage ?: error.javaClass.simpleName}")
        }
    }

    @Volatile private var microphoneRecord: AudioRecord? = null

    private fun createInternalRecord(projection: MediaProjection?): AudioRecord? {
        if (Build.VERSION.SDK_INT < 29 || projection == null ||
            !DeltaSettingsStore.isEnabled(context, "audio_internal")) return null
        val config = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .build()
        val format = buildFormat()
        return runCatching {
            AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING) * 4)
                .setAudioPlaybackCaptureConfig(config)
                .build()
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
    }

    private fun createMicrophoneRecord(): AudioRecord? {
        if (!DeltaSettingsStore.isEnabled(context, "audio_microphone") ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) return null
        val format = buildFormat()
        val min = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        if (min <= 0) return null
        val record = runCatching {
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(format)
                .setBufferSizeInBytes(min * 4)
                .build()
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED } ?: return null
        microphoneRecord = record
        return record
    }

    private fun buildFormat(): AudioFormat = AudioFormat.Builder()
        .setEncoding(ENCODING)
        .setSampleRate(SAMPLE_RATE)
        .setChannelMask(CHANNEL)
        .build()

    private fun readLoop(record: AudioRecord) {
        val buffer = ShortArray(2048)
        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                onStatus("声音识别无法开始录制，请检查系统音频策略或麦克风权限。")
                return
            }
            while (!stopping) {
                val read = record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (read <= 0) continue
                val event = classify(buffer, read)
                if (event != null) {
                    val now = System.currentTimeMillis()
                    if (now - lastEventAtMs >= EVENT_COOLDOWN_MS) {
                        lastEventAtMs = now
                        onEvent(event)
                    }
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Audio capture loop stopped", error)
            onStatus("声音采集已停止：${error.localizedMessage ?: error.javaClass.simpleName}")
        } finally {
            runCatching { record.stop() }
        }
    }

    private fun classify(samples: ShortArray, count: Int): AudioEvent? {
        var sumSquares = 0.0
        var peak = 0
        var crossings = 0
        var previous = samples[0].toInt()
        for (i in 0 until count) {
            val sample = samples[i].toInt()
            sumSquares += sample.toDouble() * sample.toDouble()
            peak = maxOf(peak, abs(sample))
            if (i > 0 && ((previous >= 0) != (sample >= 0))) crossings++
            previous = sample
        }
        val rms = sqrt(sumSquares / count).toFloat()
        val rmsDb = if (rms <= 0f) -96f else (20f * log10(rms / 32767f)).coerceAtLeast(-96f)
        val zcr = crossings.toFloat() / count.coerceAtLeast(1)

        if (rmsDb < -42f || peak < 700) return null

        val candidates = mutableListOf<Triple<String, String, Float>>()
        if (DeltaSettingsStore.isEnabled(context, "audio_gunfire") && peak > 3500 && zcr > 0.035f)
            candidates.add(Triple("gunfire", "疑似枪声/连续交火", (0.55f + (peak / 32767f) * 0.25f).coerceIn(0f, 0.86f)))
        if (DeltaSettingsStore.isEnabled(context, "audio_explosions") && peak > 6000 && zcr < 0.025f)
            candidates.add(Triple("explosion", "疑似爆炸或强冲击", (0.58f + (peak / 32767f) * 0.22f).coerceIn(0f, 0.88f)))
        if (DeltaSettingsStore.isEnabled(context, "audio_vehicle") && rmsDb > -28f && zcr < 0.018f)
            candidates.add(Triple("vehicle", "疑似载具发动或移动", 0.52f))
        if (DeltaSettingsStore.isEnabled(context, "audio_reload") && zcr in 0.025f..0.09f && peak in 1800..5500)
            candidates.add(Triple("reload", "疑似换弹或机械操作", 0.48f))
        if (DeltaSettingsStore.isEnabled(context, "audio_footsteps") && zcr in 0.018f..0.055f && rmsDb in -38f..-18f)
            candidates.add(Triple("footsteps", "疑似脚步声", 0.46f))
        val selected = candidates.maxByOrNull { it.third } ?: return null
        val source = if (microphoneRecord != null && audioRecord === microphoneRecord) "microphone" else "internal"
        return AudioEvent(selected.first, selected.second, selected.third, rmsDb, source, System.currentTimeMillis())
    }

    fun close() {
        if (stopping) return
        stopping = true
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        microphoneRecord = null
        thread?.quitSafely()
        thread = null
    }

    companion object {
        private const val TAG = "DeltaAI-Audio"
        private const val SAMPLE_RATE = 16000
        private const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val EVENT_COOLDOWN_MS = 900L
    }
}
