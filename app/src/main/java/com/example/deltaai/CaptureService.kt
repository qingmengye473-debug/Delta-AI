package com.example.deltaai

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class CaptureService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var projectionCallback: MediaProjection.Callback? = null
    @Volatile private var marketOcr: MarketOcrEngine? = null
    @Volatile private var ocrBusy = false
    @Volatile private var lastOcrAttemptAtMs = 0L
    @Volatile private var stopping = false
    @Volatile private var audioRecognition: AudioRecognitionEngine? = null
    private var frameThread: HandlerThread? = null
    private var frameHandler: Handler? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCaptureAndService()
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val notification = buildNotification()
        val foregroundType = if (
            DeltaSettingsStore.isEnabled(this, "audio_microphone") &&
            androidx.core.content.ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        ) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            foregroundType
        )


        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_PROJECTION_DATA)
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            Log.w(TAG, "Projection consent missing; stop")
            stopCaptureAndService()
            return START_NOT_STICKY
        }
        if (projection != null) return START_NOT_STICKY // prevent duplicate projection starts

        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            projectionCallback = object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.i(TAG, "MediaProjection stopped by system/user")
                    stopCaptureAndService()
                }
            }
            projection?.registerCallback(projectionCallback!!, Handler(Looper.getMainLooper()))
            startImageReaderCapture()
            startAudioRecognition()
        } catch (e: Exception) {
            Log.e(TAG, "Capture startup error", e)
            stopCaptureAndService()
        }
        return START_NOT_STICKY
    }

    private fun shouldRunAudioRecognition(): Boolean {
        if (!DeltaSettingsStore.masterEnabled(this)) return false
        if (!DeltaSettingsStore.isEnabled(this, "audio_classification")) return false
        return DeltaSettingsStore.isEnabled(this, "audio_internal") ||
            (DeltaSettingsStore.isEnabled(this, "audio_microphone") &&
                androidx.core.content.ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }

    private fun startAudioRecognition() {
        if (!shouldRunAudioRecognition()) {
            publishAudioStatus("声音识别未运行：需要全局开关、分类开关和至少一个已授权音频输入。")
            return
        }
        audioRecognition?.close()
        audioRecognition = AudioRecognitionEngine(
            this,
            projection,
            { event -> publishAudioEvent(event) },
            { status -> publishAudioStatus(status) }
        ).also { it.start() }
    }

    private fun publishAudioEvent(event: AudioEvent) {
        val intent = Intent(ACTION_AUDIO_EVENT).setPackage(packageName).apply {
            putExtra(EXTRA_AUDIO_CATEGORY, event.category)
            putExtra(EXTRA_AUDIO_LABEL, event.label)
            putExtra(EXTRA_AUDIO_CONFIDENCE, event.confidence)
            putExtra(EXTRA_AUDIO_RMS_DB, event.rmsDb)
            putExtra(EXTRA_AUDIO_SOURCE, event.source)
            putExtra(EXTRA_AUDIO_TIMESTAMP, event.timestampMs)
        }
        sendBroadcast(intent)
    }

    private fun publishAudioStatus(status: String) {
        sendBroadcast(Intent(ACTION_AUDIO_STATUS).setPackage(packageName).apply {
            putExtra(EXTRA_AUDIO_STATUS, status)
        })
    }


    private fun startImageReaderCapture() {
        val metrics = resources.displayMetrics
        val fullW = metrics.widthPixels
        val fullH = metrics.heightPixels
        val maxDimension = 1280
        val scale = minOf(1f, maxDimension.toFloat() / maxOf(fullW, fullH))
        val width = (fullW * scale).toInt().coerceAtLeast(2)
        val height = (fullH * scale).toInt().coerceAtLeast(2)

        frameThread = HandlerThread("DeltaAI-OCR-Frames").apply { start() }
        frameHandler = Handler(frameThread!!.looper)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader?.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val now = System.currentTimeMillis()
                val ocrAllowed = shouldRunTradingOcr()
                if (!ocrAllowed && !ocrBusy) {
                    try { marketOcr?.close() } catch (_: Exception) { }
                    marketOcr = null
                    lastOcrAttemptAtMs = 0L
                }
                if (ocrAllowed && !ocrBusy && now - lastOcrAttemptAtMs >= OCR_SAMPLE_INTERVAL_MS) {
                    val bitmap = imageToBitmap(image)
                    if (bitmap != null) {
                        try {
                            val engine = marketOcr ?: MarketOcrEngine().also { marketOcr = it }
                            ocrBusy = true
                            lastOcrAttemptAtMs = now
                            engine.recognize(bitmap, { preview, tokens, textLines ->
                                if (projection != null && shouldRunTradingOcr()) publishOcrPreview(preview, tokens, textLines, now)
                                bitmap.recycle()
                                ocrBusy = false
                            }, { error ->
                                if (projection != null && shouldRunTradingOcr()) publishOcrError(error)
                                bitmap.recycle()
                                ocrBusy = false
                            })
                        } catch (e: Exception) {
                            if (!bitmap.isRecycled) bitmap.recycle()
                            ocrBusy = false
                            publishOcrError(e)
                            Log.w(TAG, "OCR engine initialization/dispatch failed", e)
                        }
                    }
                }
            } catch (e: Exception) {
                ocrBusy = false
                Log.w(TAG, "Frame OCR processing skipped", e)
            } finally {
                image.close()
            }
        }, frameHandler)


        virtualDisplay = projection?.createVirtualDisplay(
            "DeltaAI-ScreenCapture",
            width,
            height,
            metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            Handler(Looper.getMainLooper())
        )
        Log.i(TAG, "Screen capture stream active at ${width}x${height}; OCR runs only when trade scan + OCR switches and scan session are active")
    }


    private fun shouldRunTradingOcr(): Boolean {
        return DeltaSettingsStore.masterEnabled(this) &&
            DeltaSettingsStore.isEnabled(this, "screen_capture") &&
            DeltaSettingsStore.isEnabled(this, "trade_scan") &&
            DeltaSettingsStore.isEnabled(this, "trade_ocr") &&
            TradingScanSessionPreferences(this).load().status == TradingScanSessionStatus.RUNNING
    }


    private fun imageToBitmap(image: android.media.Image): Bitmap? {
        val plane = image.planes.firstOrNull() ?: return null
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        if (pixelStride <= 0 || rowStride < image.width * pixelStride) return null
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        val buffer = plane.buffer.duplicate().apply { rewind() }
        padded.copyPixelsFromBuffer(buffer)
        if (paddedWidth == image.width) return padded
        val cropped = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
        padded.recycle()
        return cropped
    }


    private fun publishOcrPreview(preview: String, tokens: List<MarketPriceToken>, textLines: List<String>, timestampMs: Long) {
        val candidates = if (tokens.isEmpty()) "无" else tokens.joinToString(" / ") { "${it.value} (置信度 ${String.format(java.util.Locale.ROOT, "%.2f", it.lineConfidence)})" }
        val intent = Intent(ACTION_OCR_RESULT).setPackage(packageName).apply {
            putExtra(EXTRA_OCR_PREVIEW, "$preview\n\n数字候选：$candidates\n时间：${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))}")
            putExtra(EXTRA_OCR_VALUES, tokens.map { it.value }.toLongArray())
            putExtra(EXTRA_OCR_CONFIDENCES, tokens.map { it.lineConfidence }.toFloatArray())
            putStringArrayListExtra(EXTRA_OCR_SOURCE_LINES, ArrayList(tokens.map { it.sourceLine }))
            putExtra(EXTRA_OCR_LEFT, tokens.map { it.left ?: -1 }.toIntArray())
            putExtra(EXTRA_OCR_TOP, tokens.map { it.top ?: -1 }.toIntArray())
            putExtra(EXTRA_OCR_RIGHT, tokens.map { it.right ?: -1 }.toIntArray())
            putExtra(EXTRA_OCR_BOTTOM, tokens.map { it.bottom ?: -1 }.toIntArray())
            putStringArrayListExtra(EXTRA_OCR_TEXT_LINES, ArrayList(textLines))
        }
        sendBroadcast(intent)
        Log.i(TAG, "Trading OCR preview updated; numeric candidates=${tokens.size} (manual confirmation required before saving)")
    }

    private fun publishOcrError(error: Exception) {
        val intent = Intent(ACTION_OCR_RESULT).setPackage(packageName).apply {
            putExtra(EXTRA_OCR_PREVIEW, "OCR识别失败：${error.localizedMessage ?: error.javaClass.simpleName}")
        }
        sendBroadcast(intent)
    }


    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, CaptureService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Delta AI 屏幕捕获运行中")
            .setContentText("交易行OCR仅在扫描会话和独立开关满足时运行")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "停止", stopPending)
            .build()
    }


    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Delta AI 捕获状态", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }


    private fun stopCaptureAndService() {
        if (stopping) return
        stopping = true
        try { virtualDisplay?.release() } catch (_: Exception) { }
        virtualDisplay = null
        try { imageReader?.close() } catch (_: Exception) { }
        imageReader = null
        try { frameThread?.quitSafely() } catch (_: Exception) { }
        frameThread = null
        frameHandler = null
        try { projectionCallback?.let { projection?.unregisterCallback(it) } } catch (_: Exception) { }
        projectionCallback = null
        try { projection?.stop() } catch (_: Exception) { }
        projection = null
        try { marketOcr?.close() } catch (_: Exception) { }
        marketOcr = null
        try { audioRecognition?.close() } catch (_: Exception) { }
        audioRecognition = null
        ocrBusy = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }


    override fun onDestroy() {
        stopCaptureAndService()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_PROJECTION_DATA = "projection_data"
        const val ACTION_STOP = "com.example.deltaai.ACTION_STOP_CAPTURE"
        const val ACTION_OCR_RESULT = "com.example.deltaai.ACTION_TRADING_OCR_RESULT"
        const val EXTRA_OCR_PREVIEW = "ocr_preview_text"
        const val EXTRA_OCR_VALUES = "ocr_candidate_values"
        const val EXTRA_OCR_CONFIDENCES = "ocr_candidate_confidences"
        const val EXTRA_OCR_TEXT_LINES = "ocr_text_lines"
        const val EXTRA_OCR_SOURCE_LINES = "ocr_candidate_source_lines"
        const val EXTRA_OCR_LEFT = "ocr_candidate_left"
        const val EXTRA_OCR_TOP = "ocr_candidate_top"
        const val EXTRA_OCR_RIGHT = "ocr_candidate_right"
        const val EXTRA_OCR_BOTTOM = "ocr_candidate_bottom"
        const val ACTION_AUDIO_EVENT = "com.example.deltaai.ACTION_AUDIO_EVENT"
        const val ACTION_AUDIO_STATUS = "com.example.deltaai.ACTION_AUDIO_STATUS"
        const val EXTRA_AUDIO_CATEGORY = "audio_category"
        const val EXTRA_AUDIO_LABEL = "audio_label"
        const val EXTRA_AUDIO_CONFIDENCE = "audio_confidence"
        const val EXTRA_AUDIO_RMS_DB = "audio_rms_db"
        const val EXTRA_AUDIO_SOURCE = "audio_source"
        const val EXTRA_AUDIO_TIMESTAMP = "audio_timestamp"
        const val EXTRA_AUDIO_STATUS = "audio_status"
        private const val OCR_SAMPLE_INTERVAL_MS = 2500L
        private const val CHANNEL_ID = "delta_capture_channel"
        private const val NOTIFICATION_ID = 4101
        private const val TAG = "DeltaAI-Capture"
    }
}
