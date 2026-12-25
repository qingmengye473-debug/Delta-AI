package com.example.deltaai

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DeltaLime = Color(0xFFB9D66A)
private val DeltaBg = Color(0xFF10130F)
private val DeltaCard = Color(0xFF1A2017)
private val DeltaMuted = Color(0xFF9EA995)


class MainActivity : ComponentActivity() {
    private val captureStatus = mutableStateOf("尚未开始屏幕捕获")
    private val audioStatus = mutableStateOf("声音识别尚未开始")
    private val audioEvents = mutableStateOf<List<AudioEvent>>(emptyList())
    private val latestOcrText = mutableStateOf("尚未收到OCR结果。请在交易行扫描会话运行、且开启交易行OCR时开始屏幕捕获。")
    private val ocrCandidates = mutableStateOf<List<OcrPriceCandidate>>(emptyList())
    private val ocrTextLines = mutableStateOf<List<String>>(emptyList())
    private val priceItems = mutableStateOf<List<PriceMemoryItem>>(emptyList())
    private val priceStatus = mutableStateOf("正在读取本地价格记忆…")
    private lateinit var priceMemoryRepository: PriceMemoryRepository
    private val priceDbExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val masterEnabled = mutableStateOf(false)
    private val moduleStates = mutableStateOf<Map<String, Boolean>>(emptyMap())
    private val performanceMode = mutableStateOf("balanced")
    private val tradeThreshold = mutableStateOf(35)
    private val tradingScan = mutableStateOf(TradingScanSessionSnapshot.IDLE)
    private lateinit var tradingScanPrefs: TradingScanSessionPreferences
    private var pendingCsvExport: String? = null
    private val csvExportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val csv = pendingCsvExport
        pendingCsvExport = null
        if (uri == null || csv == null) {
            priceStatus.value = "CSV 导出已取消，未写入文件。"
        } else {
            val result = runCatching {
                contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(csv) }
                    ?: error("无法打开所选文件")
            }
            priceStatus.value = result.fold(
                { "CSV 已保存 · ${(csv.lineSequence().count() - 1).coerceAtLeast(0)} 行数据" },
                { "CSV 保存失败：${it.localizedMessage ?: it.javaClass.simpleName}" }
            )
        }
    }

    private val captureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, CaptureService::class.java).apply {
                putExtra(CaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(CaptureService.EXTRA_PROJECTION_DATA, result.data)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            captureStatus.value = "屏幕捕获已启动 · 交易行OCR需满足扫描会话与独立开关条件"
        } else captureStatus.value = "屏幕捕获授权已取消"
    }

    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        launchProjectionConsent()
    }

    private val microphonePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else launchProjectionConsent()
        } else {
            captureStatus.value = "麦克风授权已拒绝；可继续使用内部音频或稍后在设置中授权。"
            if (moduleStates.value["audio_internal"] == true) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                else launchProjectionConsent()
            }
        }
    }

    private val ocrResultReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            latestOcrText.value = intent?.getStringExtra(CaptureService.EXTRA_OCR_PREVIEW) ?: "OCR结果为空。"
            val values = intent?.getLongArrayExtra(CaptureService.EXTRA_OCR_VALUES) ?: longArrayOf()
            val confidences = intent?.getFloatArrayExtra(CaptureService.EXTRA_OCR_CONFIDENCES) ?: floatArrayOf()
            ocrTextLines.value = intent?.getStringArrayListExtra(CaptureService.EXTRA_OCR_TEXT_LINES)?.toList().orEmpty()
            val sourceLines = intent?.getStringArrayListExtra(CaptureService.EXTRA_OCR_SOURCE_LINES).orEmpty()
            val left = intent?.getIntArrayExtra(CaptureService.EXTRA_OCR_LEFT) ?: intArrayOf()
            val top = intent?.getIntArrayExtra(CaptureService.EXTRA_OCR_TOP) ?: intArrayOf()
            val right = intent?.getIntArrayExtra(CaptureService.EXTRA_OCR_RIGHT) ?: intArrayOf()
            val bottom = intent?.getIntArrayExtra(CaptureService.EXTRA_OCR_BOTTOM) ?: intArrayOf()
            ocrCandidates.value = values.mapIndexed { index, value ->
                fun bound(array: IntArray): Int? = array.getOrNull(index)?.takeIf { it >= 0 }
                OcrPriceCandidate(
                    value = value,
                    confidence = confidences.getOrElse(index) { 0f }.coerceIn(0f, 1f),
                    sourceLine = sourceLines.getOrNull(index).orEmpty(),
                    left = bound(left),
                    top = bound(top),
                    right = bound(right),
                    bottom = bound(bottom)
                )
            }
            captureStatus.value = "屏幕采集已运行 · 收到交易行OCR预览"
        }
    }

    private val audioEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                CaptureService.ACTION_AUDIO_STATUS -> {
                    audioStatus.value = intent.getStringExtra(CaptureService.EXTRA_AUDIO_STATUS)
                        ?: "声音识别状态未知"
                }
                CaptureService.ACTION_AUDIO_EVENT -> {
                    val event = AudioEvent(
                        category = intent.getStringExtra(CaptureService.EXTRA_AUDIO_CATEGORY).orEmpty(),
                        label = intent.getStringExtra(CaptureService.EXTRA_AUDIO_LABEL).orEmpty(),
                        confidence = intent.getFloatExtra(CaptureService.EXTRA_AUDIO_CONFIDENCE, 0f).coerceIn(0f, 1f),
                        rmsDb = intent.getFloatExtra(CaptureService.EXTRA_AUDIO_RMS_DB, -96f),
                        source = intent.getStringExtra(CaptureService.EXTRA_AUDIO_SOURCE).orEmpty(),
                        timestampMs = intent.getLongExtra(CaptureService.EXTRA_AUDIO_TIMESTAMP, System.currentTimeMillis())
                    )
                    audioEvents.value = (listOf(event) + audioEvents.value).distinctBy { it.timestampMs }.take(20)
                }
            }
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(this, ocrResultReceiver, IntentFilter(CaptureService.ACTION_OCR_RESULT), ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, audioEventReceiver, IntentFilter().apply {
            addAction(CaptureService.ACTION_AUDIO_EVENT)
            addAction(CaptureService.ACTION_AUDIO_STATUS)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        masterEnabled.value = DeltaSettingsStore.masterEnabled(this)
        moduleStates.value = DeltaSettingsStore.allModuleStates(this)
        performanceMode.value = DeltaSettingsStore.performanceMode(this)
        tradeThreshold.value = DeltaSettingsStore.tradeThreshold(this)
        tradingScanPrefs = TradingScanSessionPreferences(this)
        priceMemoryRepository = PriceMemoryRepository(this)
        refreshPriceItems()
        val restoredScan = tradingScanPrefs.load()
        tradingScan.value = if (restoredScan.status == TradingScanSessionStatus.RUNNING) {
            restoredScan.copy(status = TradingScanSessionStatus.PAUSED, lastUpdatedAtMs = maxOf(System.currentTimeMillis(), restoredScan.lastUpdatedAtMs)).also(tradingScanPrefs::save)
        } else restoredScan
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = DeltaLime,
                secondary = Color(0xFF8FAE52),
                background = DeltaBg,
                surface = DeltaCard
            )) {
                Surface(modifier = Modifier.fillMaxSize(), color = DeltaBg) {
                    DeltaApp(
                        status = captureStatus.value,
                        audioStatus = audioStatus.value,
                        audioEvents = audioEvents.value,
                        latestOcrText = latestOcrText.value,
                        ocrCandidates = ocrCandidates.value,
                        ocrTextLines = ocrTextLines.value,
                        priceItems = priceItems.value,
                        priceStatus = priceStatus.value,
                        priceMemoryEnabled = isPriceMemoryOperational(),
                        alertsEnabled = isPriceMemoryOperational() && moduleStates.value["trade_alerts"] == true,
                        feeWarningEnabled = masterEnabled.value && moduleStates.value["screen_capture"] == true && moduleStates.value["trade_scan"] == true && moduleStates.value["trade_fee_warning"] == true,
                        master = masterEnabled.value,
                        modules = moduleStates.value,
                        performance = performanceMode.value,
                        threshold = tradeThreshold.value,
                        scanSession = tradingScan.value,
                        onStartCapture = ::requestCapture,
                        onStopCapture = ::stopCapture,
                        onMasterChange = ::setMaster,
                        onModuleChange = ::setModule,
                        onPerformanceChange = ::setPerformance,
                        onThresholdChange = ::setThreshold,
                        onStopAll = ::stopAllModules,
                        onResetSettings = ::resetSettings,
                        onStartScan = ::startTradingScan,
                        onPauseScan = ::pauseTradingScan,
                        onResumeScan = ::resumeTradingScan,
                        onFinishScan = ::finishTradingScan,
                        onRegisterPage = ::registerTradingPage,
                        onSaveConfirmed = ::saveConfirmedPrice,
                        onRefreshPrices = ::refreshPriceItems,
                        onCorrectReference = ::correctReferencePrice,
                        onCorrectMarket = ::correctMarketPrice,
                        onExportCsv = ::exportPriceMemoryCsv
                    )
                }
            }
        }
    }


    override fun onDestroy() {
        try { unregisterReceiver(ocrResultReceiver) } catch (_: IllegalArgumentException) { }
        try { unregisterReceiver(audioEventReceiver) } catch (_: IllegalArgumentException) { }
        priceDbExecutor.execute { runCatching { priceMemoryRepository.close() } }
        priceDbExecutor.shutdown()
        super.onDestroy()
    }


    private fun requestCapture() {
        if (!masterEnabled.value) {
            captureStatus.value = "全局运行开关已关闭，请先到设置启用。"
            return
        }
        if (!moduleStates.value.orFalse("screen_capture")) {
            captureStatus.value = "屏幕捕获模块未启用。请在设置中手动打开；不会自动启用依赖。"
            return
        }
        val needsMicrophone = moduleStates.value["audio_classification"] == true &&
            moduleStates.value["audio_microphone"] == true &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED
        if (needsMicrophone) {
            microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchProjectionConsent()
        }
    }


    private fun launchProjectionConsent() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun stopCapture() {
        stopService(Intent(this, CaptureService::class.java))
        captureStatus.value = "已发送停止指令 · 捕获资源正在释放"
    }

    private fun setMaster(value: Boolean) {
        DeltaSettingsStore.setMasterEnabled(this, value)
        masterEnabled.value = value
        if (!value) { stopCapture(); stopScanIfRunning() }
    }

    private fun setModule(key: String, value: Boolean) {
        DeltaSettingsStore.setModuleEnabled(this, key, value)
        moduleStates.value = moduleStates.value.toMutableMap().apply { put(key, value) }
        if (key == "screen_capture" && !value) stopCapture()
        if ((key == "screen_capture" || key == "trade_scan") && !value) stopScanIfRunning()
        if (key.startsWith("audio_")) stopCapture()
    }

    private fun setPerformance(value: String) {
        DeltaSettingsStore.setPerformanceMode(this, value)
        performanceMode.value = value
    }

    private fun setThreshold(value: Int) {
        DeltaSettingsStore.setTradeThreshold(this, value)
        tradeThreshold.value = value
    }

    private fun stopAllModules() {
        DeltaSettingsStore.stopAll(this)
        masterEnabled.value = false
        moduleStates.value = FeatureCatalog.all.associate { it.key to false }
        stopCapture()
        stopScanIfRunning()
        captureStatus.value = "全局停止已执行：所有模块已关闭，屏幕捕获已停止。"
    }

    private fun startTradingScan() {
        val now = System.currentTimeMillis()
        val id = "scan-$now"
        val machine = TradingScanSessionMachine(tradingScan.value)
        if (machine.start(id, now)) saveTradingScan(machine.snapshot)
    }

    private fun pauseTradingScan() {
        val machine = TradingScanSessionMachine(tradingScan.value)
        if (machine.pause(System.currentTimeMillis())) saveTradingScan(machine.snapshot)
    }

    private fun resumeTradingScan() {
        val machine = TradingScanSessionMachine(tradingScan.value)
        if (machine.resume(System.currentTimeMillis())) saveTradingScan(machine.snapshot)
    }

    private fun finishTradingScan() {
        val machine = TradingScanSessionMachine(tradingScan.value)
        if (machine.finish(System.currentTimeMillis())) saveTradingScan(machine.snapshot)
    }

    private fun registerTradingPage() {
        val machine = TradingScanSessionMachine(tradingScan.value)
        if (machine.addRecord(System.currentTimeMillis())) saveTradingScan(machine.snapshot)
    }

    private fun isPriceMemoryOperational(): Boolean {
        val modules = moduleStates.value
        return masterEnabled.value &&
            modules["screen_capture"] == true &&
            modules["trade_scan"] == true &&
            modules["trade_ocr"] == true &&
            modules["trade_memory"] == true
    }

    private fun refreshPriceItems() {
        priceDbExecutor.execute {
            val result = runCatching { priceMemoryRepository.listItems() }
            mainHandler.post {
                result.onSuccess {
                    priceItems.value = it
                    priceStatus.value = "本地价格记忆已加载 · ${it.size} 个物品"
                }.onFailure {
                    priceStatus.value = "读取本地价格记忆失败：${it.localizedMessage ?: it.javaClass.simpleName}"
                }
            }
        }
    }

    private fun saveConfirmedPrice(itemName: String, referencePrice: Long?, marketPrice: Long?, ocrConfidence: Float?) {
        if (!isPriceMemoryOperational()) {
            priceStatus.value = "保存被阻止：请确认全局、屏幕捕获、交易行扫描、交易行OCR和本地价格记忆开关均已手动开启。"
            return
        }
        if (itemName.isBlank() || (referencePrice == null && marketPrice == null)) {
            priceStatus.value = "保存被阻止：物品名称不能为空，且至少需要一个有效价格。"
            return
        }
        val now = System.currentTimeMillis()
        val sessionId = tradingScan.value.sessionId
        val confidenceNote = ocrConfidence?.let {
            "人工确认后保存；所选OCR候选最低置信度=${String.format(java.util.Locale.ROOT, "%.2f", it)}"
        } ?: "用户手动录入并确认价格，未使用OCR数字候选"
        priceDbExecutor.execute {
            val result = runCatching {
                val id = priceMemoryRepository.recordScan(
                    PriceScanObservation(
                        itemName = itemName,
                        referencePrice = referencePrice,
                        marketPrice = marketPrice,
                        source = "manual_confirmed_ocr",
                        confidence = 1.0f,
                        observedAtMs = now,
                        scanSessionId = sessionId,
                        note = confidenceNote
                    )
                )
                id to priceMemoryRepository.listItems()
            }
            mainHandler.post {
                result.onSuccess { (id, items) ->
                    priceItems.value = items
                    priceStatus.value = "已保存并保留历史 · 记录ID $id · 共 ${items.size} 个物品"
                }.onFailure {
                    priceStatus.value = "保存失败：${it.localizedMessage ?: it.javaClass.simpleName}"
                }
            }
        }
    }

    private fun correctReferencePrice(itemId: Long, price: Long?) {
        if (!isPriceMemoryOperational()) {
            priceStatus.value = "修改被阻止：请先手动开启价格记忆模块及其依赖。"
            return
        }
        priceDbExecutor.execute {
            val result = runCatching {
                priceMemoryRepository.setReferencePrice(itemId, price, "用户在价格记忆页面人工修正参考价")
                priceMemoryRepository.listItems()
            }
            mainHandler.post {
                result.onSuccess {
                    priceItems.value = it
                    priceStatus.value = "参考价已更新；人工参考价会受到后续OCR保护。"
                }.onFailure {
                    priceStatus.value = "参考价修改失败：${it.localizedMessage ?: it.javaClass.simpleName}"
                }
            }
        }
    }

    private fun exportPriceMemoryCsv() {
        if (!masterEnabled.value || moduleStates.value["trade_memory"] != true) {
            priceStatus.value = "导出被阻止：请手动开启全局运行和本地价格记忆模块。"
            return
        }
        priceDbExecutor.execute {
            val result = runCatching { priceMemoryRepository.exportCsv() }
            mainHandler.post {
                result.onSuccess { csv ->
                    pendingCsvExport = csv
                    csvExportLauncher.launch("DeltaAI_price_memory_${System.currentTimeMillis()}.csv")
                }.onFailure {
                    priceStatus.value = "生成 CSV 失败：${it.localizedMessage ?: it.javaClass.simpleName}"
                }
            }
        }
    }

    private fun correctMarketPrice(itemId: Long, price: Long) {
        if (!isPriceMemoryOperational()) {
            priceStatus.value = "修改被阻止：请先手动开启价格记忆模块及其依赖。"
            return
        }
        priceDbExecutor.execute {
            val result = runCatching {
                priceMemoryRepository.correctLatestMarketPrice(itemId, price, "用户在价格记忆页面人工修正交易行价")
                priceMemoryRepository.listItems()
            }
            mainHandler.post {
                result.onSuccess {
                    priceItems.value = it
                    priceStatus.value = "交易行价格已修正；原始扫描记录仍保留在历史中。"
                }.onFailure {
                    priceStatus.value = "交易行价格修改失败：${it.localizedMessage ?: it.javaClass.simpleName}"
                }
            }
        }
    }


    private fun saveTradingScan(snapshot: TradingScanSessionSnapshot) {
        tradingScanPrefs.save(snapshot)
        tradingScan.value = snapshot
    }

    private fun stopScanIfRunning() {
        if (tradingScan.value.status == TradingScanSessionStatus.RUNNING ||
            tradingScan.value.status == TradingScanSessionStatus.PAUSED) finishTradingScan()
    }

    private fun resetSettings() {
        DeltaSettingsStore.resetSettings(this)
        masterEnabled.value = false
        moduleStates.value = FeatureCatalog.all.associate { it.key to false }
        performanceMode.value = "balanced"
        tradeThreshold.value = 35
        stopCapture()
        stopScanIfRunning()
        tradingScanPrefs.clear()
        tradingScan.value = TradingScanSessionSnapshot.IDLE
        captureStatus.value = "本地设置已重置；价格记忆数据库不会被删除。"
    }
}


private fun Map<String, Boolean>.orFalse(key: String): Boolean = this[key] == true


@Composable
private fun DeltaApp(
    status: String,
    audioStatus: String,
    audioEvents: List<AudioEvent>,
    latestOcrText: String,
    ocrCandidates: List<OcrPriceCandidate>,
    ocrTextLines: List<String>,
    priceItems: List<PriceMemoryItem>,
    priceStatus: String,
    priceMemoryEnabled: Boolean,
    alertsEnabled: Boolean,
    feeWarningEnabled: Boolean,
    master: Boolean,
    modules: Map<String, Boolean>,
    performance: String,
    threshold: Int,
    scanSession: TradingScanSessionSnapshot,
    onStartCapture: () -> Unit,
    onStopCapture: () -> Unit,
    onMasterChange: (Boolean) -> Unit,
    onModuleChange: (String, Boolean) -> Unit,
    onPerformanceChange: (String) -> Unit,
    onThresholdChange: (Int) -> Unit,
    onStopAll: () -> Unit,
    onResetSettings: () -> Unit,
    onStartScan: () -> Unit,
    onPauseScan: () -> Unit,
    onResumeScan: () -> Unit,
    onFinishScan: () -> Unit,
    onRegisterPage: () -> Unit,
    onSaveConfirmed: (String, Long?, Long?, Float?) -> Unit,
    onRefreshPrices: () -> Unit,
    onCorrectReference: (Long, Long?) -> Unit,
    onCorrectMarket: (Long, Long) -> Unit,
    onExportCsv: () -> Unit
) {
    var currentPage by rememberSaveable { mutableStateOf("dashboard") }
    Column(Modifier.fillMaxSize().background(DeltaBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("DELTA AI", style = MaterialTheme.typography.headlineLarge, color = DeltaLime)
                Text("烽火 AI · V0.2.13", color = Color(0xFFD5DDCB), style = MaterialTheme.typography.titleMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { currentPage = "dashboard" }) { Text("概览", color = if (currentPage == "dashboard") DeltaLime else DeltaMuted) }
                TextButton(onClick = { currentPage = "trading" }) { Text("交易行", color = if (currentPage == "trading") DeltaLime else DeltaMuted) }
                TextButton(onClick = { currentPage = "settings" }) { Text("设置", color = if (currentPage == "settings") DeltaLime else DeltaMuted) }
            }
        }
        if (currentPage == "settings") {
            SettingsScreen(
                master = master,
                modules = modules,
                performance = performance,
                threshold = threshold,
                onMasterChange = onMasterChange,
                onModuleChange = onModuleChange,
                onPerformanceChange = onPerformanceChange,
                onThresholdChange = onThresholdChange,
                onStopAll = onStopAll,
                onResetSettings = onResetSettings,
                onExportCsv = onExportCsv
            )
        } else if (currentPage == "trading") {
            TradingScanScreen(
                session = scanSession,
                latestOcrText = latestOcrText,
                ocrCandidates = ocrCandidates,
                ocrTextLines = ocrTextLines,
                priceItems = priceItems,
                priceStatus = priceStatus,
                master = master,
                tradeScanEnabled = modules["trade_scan"] == true,
                screenCaptureEnabled = modules["screen_capture"] == true,
                priceMemoryEnabled = priceMemoryEnabled,
                alertsEnabled = alertsEnabled,
                feeWarningEnabled = feeWarningEnabled,
                threshold = threshold,
                onStart = onStartScan, onPause = onPauseScan, onResume = onResumeScan,
                onFinish = onFinishScan, onRegisterPage = onRegisterPage,
                onSaveConfirmed = onSaveConfirmed,
                onRefreshPrices = onRefreshPrices,
                onCorrectReference = onCorrectReference,
                onCorrectMarket = onCorrectMarket,
                onOpenSettings = { currentPage = "settings" }
            )
        } else {
            DashboardScreen(status, audioStatus, audioEvents, master, modules, performance, onStartCapture, onStopCapture, onStopAll, { currentPage = "settings" })
        }
    }
}


@Composable
private fun DashboardScreen(
    status: String,
    audioStatus: String,
    audioEvents: List<AudioEvent>,
    master: Boolean,
    modules: Map<String, Boolean>,
    performance: String,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onStopAll: () -> Unit,
    openSettings: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("运行状态", color = DeltaLime, style = MaterialTheme.typography.titleMedium)
                    Text(if (master) "全局运行：已开启" else "全局运行：已关闭", color = if (master) DeltaLime else Color.White)
                    Text(status, color = Color.White)
                    Text("屏幕捕获目前只验证采集流，未保存画面、未接入视觉AI。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onStart, enabled = master && modules["screen_capture"] == true, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = DeltaLime, contentColor = DeltaBg)) { Text("开始屏幕捕获") }
                Button(onClick = onStop, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF394334))) { Text("停止捕获", color = Color.White) }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("性能模式：${performanceLabel(performance)}", color = DeltaLime)
                    Text("性能模式配置已保存；目前尚未影响采集帧率或分析模型。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("声音识别", color = DeltaLime, style = MaterialTheme.typography.titleMedium)
                    Text(audioStatus, color = Color.White, style = MaterialTheme.typography.bodySmall)
                    if (audioEvents.isEmpty()) {
                        Text("尚未识别到可置信的声音事件。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                    } else {
                        audioEvents.take(5).forEach { event ->
                            val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(event.timestampMs))
                            Text("$time · ${event.label} · 置信度 ${String.format(Locale.ROOT, "%.2f", event.confidence)} · ${if (event.source == "microphone") "麦克风" else "内部音频"}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text("事件由本机PCM特征启发式分类；无法确认方向、距离或具体音源，置信度仅表示特征匹配程度。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text("模块状态", color = DeltaLime, style = MaterialTheme.typography.titleMedium) }
        items(FeatureCatalog.all.filter { it.category == FeatureCategory.SYSTEM || it.category == FeatureCategory.VISION || it.category == FeatureCategory.AUDIO || it.category == FeatureCategory.ANALYSIS }.take(8)) { feature ->
            val state = modules[feature.key] == true
            Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${if (state) "●" else "○"} ${feature.title}", color = if (state) DeltaLime else Color(0xFFD8E6C2))
                    Text(if (state) "已开启配置 · ${if (feature.implemented) "可测试基础功能" else "功能尚未接入"}" else "关闭", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Text("安全范围：不提供正式对局实时敌人定位辅助、透视、自动瞄准、自动射击或模拟输入。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = openSettings, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF394334))) { Text("打开设置") }
                Button(onClick = onStopAll, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7A3E36))) { Text("一键全部停止") }
            }
        }
    }
}


@Composable
private fun SettingsScreen(
    master: Boolean,
    modules: Map<String, Boolean>,
    performance: String,
    threshold: Int,
    onMasterChange: (Boolean) -> Unit,
    onModuleChange: (String, Boolean) -> Unit,
    onPerformanceChange: (String) -> Unit,
    onThresholdChange: (Int) -> Unit,
    onStopAll: () -> Unit,
    onResetSettings: () -> Unit,
    onExportCsv: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }
    val expanded = remember { mutableStateOf(FeatureCategory.entries.associateWith { true }) }
    val filtered = FeatureCatalog.all.filter { query.isBlank() || it.title.contains(query, true) || it.description.contains(query, true) || it.category.title.contains(query, true) }
    val visibleCategories = FeatureCategory.entries.filter { category -> filtered.any { it.category == category } }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("重置本地设置？") },
            text = { Text("将关闭所有模块、关闭全局运行开关，并恢复性能模式与阈值默认值。已保存的本地价格记忆不会被删除。") },
            confirmButton = { TextButton(onClick = { confirmReset = false; onResetSettings() }) { Text("重置") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("取消") } }
        )
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("全局运行开关", color = DeltaLime, style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (master) "运行已允许（各模块仍需单独开启）" else "全局已关闭", color = Color.White, modifier = Modifier.weight(1f))
                        Switch(checked = master, onCheckedChange = onMasterChange)
                    }
                    Text("启用全局开关不会自动开启任何模块或依赖。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onStopAll, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7A3E36))) { Text("一键全部停止 / 关闭所有模块") }
                }
            }
        }
        item {
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索设置…") },
                singleLine = true,
                colors = TextFieldDefaults.colors(focusedContainerColor = DeltaCard, unfocusedContainerColor = DeltaCard)
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("性能模式", color = DeltaLime, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("power" to "省电", "balanced" to "均衡", "quality" to "质量").forEach { (key, label) ->
                            Button(onClick = { onPerformanceChange(key) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (performance == key) DeltaLime else Color(0xFF394334), contentColor = if (performance == key) DeltaBg else Color.White)) { Text(label) }
                        }
                    }
                    Text("仅保存选择；实际帧率、模型大小和采集频率优化将在后续接入。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (visibleCategories.isEmpty()) item { Text("没有匹配的设置", color = DeltaMuted) }
        visibleCategories.forEach { category ->
            val itemsInCategory = filtered.filter { it.category == category }
            item(key = "category_${category.name}") {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF20271C)), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${category.title} (${itemsInCategory.size})", color = DeltaLime, style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = { expanded.value = expanded.value.toMutableMap().apply { put(category, !(expanded.value[category] ?: true)) } }) { Text(if (expanded.value[category] != false || query.isNotBlank()) "收起" else "展开", color = DeltaMuted) }
                        }
                    }
                }
            }
            if (expanded.value[category] != false || query.isNotBlank()) {
                items(itemsInCategory, key = { it.key }) { feature ->
                    FeatureToggleRow(feature, modules, master, onModuleChange)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("交易行差价阈值", color = DeltaLime, style = MaterialTheme.typography.titleMedium)
                    Text("${threshold}% · 默认 35%", color = Color.White)
                    Slider(value = threshold.toFloat(), onValueChange = { onThresholdChange(it.toInt()) }, valueRange = 1f..100f)
                    Text("未来扫描模块会对参考价上下两侧的差价进行标记。手续费、供需与成交真实性仍需独立核查，差价不代表利润。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("数据管理", color = DeltaLime, style = MaterialTheme.typography.titleMedium)
                    Text("已确认的物品与价格保存在本机SQLite，支持查看历史次数、手动修正参考价和交易行价。外部价格数据尚未接入。重置设置不会删除价格记忆数据库。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onExportCsv, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF52683A))) { Text("导出价格记忆 CSV") }
                    Text("导出前会生成本地数据快照，再由系统文件选择器让你自行选择保存位置；取消不会写入文件。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF394334))) { Text("重置本地设置") }
                }
            }
        }
        item { Text("设备适配目标：Redmi Note 13 Pro；4G/5G、RAM、HyperOS版本待确认，暂不按未知规格做性能假设。", color = DeltaMuted, style = MaterialTheme.typography.bodySmall) }
    }
}


@Composable
private fun FeatureToggleRow(feature: FeatureSetting, modules: Map<String, Boolean>, master: Boolean, onToggle: (String, Boolean) -> Unit) {
    val enabled = modules[feature.key] == true
    val unmet = unmetDependencies(feature, modules)
    val dependencyMessage = when {
        feature.unavailableReason != null -> feature.unavailableReason
        feature.dependencies.isEmpty() -> null
        feature.dependencyRule == DependencyRule.ANY && unmet.size == feature.dependencies.size -> "依赖未启用：${feature.dependencies.joinToString(" / ") { FeatureCatalog.byKey(it)?.title ?: it }}"
        feature.dependencyRule == DependencyRule.ALL && unmet.isNotEmpty() -> "依赖未启用：${unmet.joinToString("、") { FeatureCatalog.byKey(it)?.title ?: it }}"
        else -> null
    }
    val effectiveDependencyMessage = when {
        dependencyMessage != null -> dependencyMessage
        feature.key == "analysis_fusion" && modules["audio_classification"] == true &&
            modules["audio_internal"] != true && modules["audio_microphone"] != true -> "音频输入未启用"
        else -> null
    }
    val stateMessage = when {
        !enabled -> "关闭"
        !master -> "已开启配置，但全局运行开关关闭"
        effectiveDependencyMessage != null -> "已开启配置，但当前不可运行"
        !feature.implemented -> "已开启配置 · 功能尚未接入"
        feature.key == "screen_capture" -> "已开启 · 需手动授权启动"
        else -> "已开启"
    }
    Card(colors = CardDefaults.cardColors(containerColor = DeltaCard), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(feature.title, color = Color(0xFFD8E6C2), style = MaterialTheme.typography.titleSmall)
                    Text(feature.description, color = DeltaMuted, style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = enabled, onCheckedChange = { onToggle(feature.key, it) })
            }
            Text(stateMessage, color = if (enabled && master && dependencyMessage == null && feature.implemented) DeltaLime else DeltaMuted, style = MaterialTheme.typography.bodySmall)
            if (enabled && effectiveDependencyMessage != null) Text("提示：$effectiveDependencyMessage。不会自动开启依赖。", color = Color(0xFFFFC36B), style = MaterialTheme.typography.bodySmall)
        }
    }
}


private fun unmetDependencies(feature: FeatureSetting, modules: Map<String, Boolean>): List<String> {
    fun unmetFor(key: String, visiting: Set<String>): List<String> {
        if (key in visiting) return emptyList() // defensive cycle guard for future catalog edits
        if (modules[key] != true) return listOf(key)
        val dependency = FeatureCatalog.byKey(key) ?: return emptyList()
        return dependency.dependencies.flatMap { unmetFor(it, visiting + key) }.distinct()
    }

    return when (feature.dependencyRule) {
        DependencyRule.ALL -> feature.dependencies.flatMap { unmetFor(it, setOf(feature.key)) }.distinct()
        DependencyRule.ANY -> {
            val enabledCandidates = feature.dependencies.filter { modules[it] == true }
            if (enabledCandidates.isEmpty()) feature.dependencies
            else {
                val usable = enabledCandidates.any { unmetFor(it, setOf(feature.key)).isEmpty() }
                if (usable) emptyList() else enabledCandidates.flatMap { unmetFor(it, setOf(feature.key)) }.distinct()
            }
        }
    }
}


private fun performanceLabel(mode: String) = when (mode) {
    "power" -> "省电"
    "quality" -> "质量"
    else -> "均衡"
}
