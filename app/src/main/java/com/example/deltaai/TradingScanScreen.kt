package com.example.deltaai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ScanAccent = Color(0xFFB9D66A)
private val ScanSurface = Color(0xFF1A2017)
private val ScanMuted = Color(0xFF9EA995)
private val ScanDanger = Color(0xFF7A3E36)

@Composable
fun TradingScanScreen(
    session: TradingScanSessionSnapshot,
    latestOcrText: String,
    ocrCandidates: List<OcrPriceCandidate>,
    ocrTextLines: List<String>,
    priceItems: List<PriceMemoryItem>,
    priceStatus: String,
    master: Boolean,
    tradeScanEnabled: Boolean,
    screenCaptureEnabled: Boolean,
    priceMemoryEnabled: Boolean,
    alertsEnabled: Boolean,
    feeWarningEnabled: Boolean,
    threshold: Int,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onRegisterPage: () -> Unit,
    onSaveConfirmed: (String, Long?, Long?, Float?) -> Unit,
    onRefreshPrices: () -> Unit,
    onCorrectReference: (Long, Long?) -> Unit,
    onCorrectMarket: (Long, Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val dependenciesReady = master && tradeScanEnabled && screenCaptureEnabled
    val status = when (session.status) {
        TradingScanSessionStatus.IDLE -> "待开始"
        TradingScanSessionStatus.RUNNING -> "扫描会话运行中"
        TradingScanSessionStatus.PAUSED -> "已暂停"
        TradingScanSessionStatus.FINISHED -> "已结束"
    }
    val canStart = dependenciesReady && (session.status == TradingScanSessionStatus.IDLE || session.status == TradingScanSessionStatus.FINISHED)
    val isRunning = session.status == TradingScanSessionStatus.RUNNING
    val isPaused = session.status == TradingScanSessionStatus.PAUSED

    var itemName by rememberSaveable { mutableStateOf("") }
    var referenceInput by rememberSaveable { mutableStateOf("") }
    var marketInput by rememberSaveable { mutableStateOf("") }
    var selectedConfidence by rememberSaveable { mutableStateOf(1f) }
    var hasSelectedCandidate by rememberSaveable { mutableStateOf(false) }
    var priceSearch by rememberSaveable { mutableStateOf("") }
    var editingItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingKind by rememberSaveable { mutableStateOf("reference") }
    var editingValue by rememberSaveable { mutableStateOf("") }

    if (editingItemId != null) {
        val editId = editingItemId!!
        AlertDialog(
            onDismissRequest = { editingItemId = null },
            title = { Text(if (editingKind == "reference") "修改参考价" else "修正交易行价") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (editingKind == "reference") "留空可清除人工参考价；后续可靠扫描才可重新更新。" else "请输入核对后的交易行价格。")
                    TextField(value = editingValue, onValueChange = { editingValue = it.filter(Char::isDigit) }, label = { Text("价格") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = editingValue.toLongOrNull()
                    if (editingKind == "reference") {
                        if (editingValue.isBlank() || parsed != null) {
                            onCorrectReference(editId, parsed)
                            editingItemId = null
                        }
                    } else if (parsed != null) {
                        onCorrectMarket(editId, parsed)
                        editingItemId = null
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editingItemId = null }) { Text("取消") } }
        )
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("交易行预扫描", color = ScanAccent, style = MaterialTheme.typography.titleLarge)
                    Text("会话状态：$status", color = Color.White)
                    Text("已登记页面：${session.recordCount}", color = ScanAccent, style = MaterialTheme.typography.headlineSmall)
                    if (session.sessionId != null) Text("会话 ID：${session.sessionId}", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                    if (session.startedAtMs != null) Text("开始时间：${formatScanTime(session.startedAtMs)}", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                    if (session.endedAtMs != null) Text("结束时间：${formatScanTime(session.endedAtMs)}", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("启动前依赖检查", color = ScanAccent, style = MaterialTheme.typography.titleMedium)
                    Text("全局运行：${if (master) "已开启" else "未开启"}", color = if (master) ScanAccent else ScanMuted)
                    Text("交易行预扫描模块：${if (tradeScanEnabled) "已开启" else "未开启"}", color = if (tradeScanEnabled) ScanAccent else ScanMuted)
                    Text("屏幕捕获模块：${if (screenCaptureEnabled) "已开启" else "未开启"}", color = if (screenCaptureEnabled) ScanAccent else ScanMuted)
                    if (!dependenciesReady) {
                        Text("启动被阻止：请在设置中手动启用缺失项。不会自动开启依赖。", color = Color(0xFFFFC36B))
                        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF394334))) { Text("前往设置") }
                    } else {
                        Text("依赖开关已满足。OCR预览还需独立开启交易行OCR，并在概览页授权启动屏幕捕获。", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStart, enabled = canStart, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = ScanAccent, contentColor = Color(0xFF10130F))) { Text("开始") }
                Button(onClick = onPause, enabled = isRunning, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF394334))) { Text("暂停") }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onResume, enabled = isPaused && dependenciesReady, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF394334))) { Text("继续") }
                Button(onClick = onFinish, enabled = isRunning || isPaused, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = ScanDanger)) { Text("结束") }
            }
        }
        item {
            Button(onClick = onRegisterPage, enabled = isRunning, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF394334))) { Text("手动登记已查看页面（测试计数）") }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("交易行OCR预览", color = ScanAccent, style = MaterialTheme.typography.titleMedium)
                    Text("仅在全局、屏幕捕获、交易行扫描、OCR四项开关均开启且扫描会话运行时，才会每约2.5秒处理一帧。", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                    Text(latestOcrText, color = Color.White, style = MaterialTheme.typography.bodySmall)
                    if (ocrTextLines.isNotEmpty()) {
                        Text("识别到的文字行（点选可填入物品名称，需人工核对）", color = ScanAccent)
                        ocrTextLines.take(24).forEach { line ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(line, color = Color.White, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { itemName = line }) { Text("用作物品名") }
                            }
                        }
                    }
                    if (ocrCandidates.isNotEmpty()) {
                        Text("可选数字候选（尚未自动归类）", color = ScanAccent)
                        ocrCandidates.forEachIndexed { index, candidate ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${candidate.value} · OCR ${String.format(Locale.ROOT, "%.2f", candidate.confidence)}", color = Color.White, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    referenceInput = candidate.value.toString()
                                    selectedConfidence = if (hasSelectedCandidate) minOf(selectedConfidence, candidate.confidence) else candidate.confidence
                                    hasSelectedCandidate = true
                                }) { Text("参考价") }
                                TextButton(onClick = {
                                    marketInput = candidate.value.toString()
                                    selectedConfidence = if (hasSelectedCandidate) minOf(selectedConfidence, candidate.confidence) else candidate.confidence
                                    hasSelectedCandidate = true
                                }) { Text("交易行价") }
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("人工确认并保存价格", color = ScanAccent, style = MaterialTheme.typography.titleMedium)
                    Text("OCR只提供候选数字。请人工核对物品名、参考价和交易行价，再保存；未确认的数据不会写入价格记忆。", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                    TextField(value = itemName, onValueChange = { itemName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("物品名称") }, singleLine = true)
                    TextField(value = referenceInput, onValueChange = { referenceInput = it.filter(Char::isDigit) }, modifier = Modifier.fillMaxWidth(), label = { Text("游戏参考价（可留空）") }, singleLine = true)
                    TextField(value = marketInput, onValueChange = { marketInput = it.filter(Char::isDigit) }, modifier = Modifier.fillMaxWidth(), label = { Text("交易行价格（可留空）") }, singleLine = true)
                    Text(if (hasSelectedCandidate) "已选择候选的最低OCR置信度：${String.format(Locale.ROOT, "%.2f", selectedConfidence)}；人工确认后保存。" else "当前没有选择OCR候选；手动填写的价格会标记为人工录入。", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                    if (!priceMemoryEnabled) {
                        Text("价格记忆模块未开启或依赖未满足。请手动检查设置中的全局、交易行扫描、OCR和本地价格记忆开关。", color = Color(0xFFFFC36B))
                        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF394334))) { Text("检查价格记忆设置") }
                    }
                    Button(
                        onClick = {
                            onSaveConfirmed(itemName.trim(), referenceInput.toLongOrNull(), marketInput.toLongOrNull(), selectedConfidence.takeIf { hasSelectedCandidate })
                            itemName = ""
                            referenceInput = ""
                            marketInput = ""
                            selectedConfidence = 1f
                            hasSelectedCandidate = false
                        },
                        enabled = priceMemoryEnabled && itemName.isNotBlank() && (referenceInput.toLongOrNull() != null || marketInput.toLongOrNull() != null),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ScanAccent, contentColor = Color(0xFF10130F))
                    ) { Text("确认并写入本地价格记忆") }
                    Text(priceStatus, color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("本地价格记忆（${priceItems.size}）", color = ScanAccent, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onRefreshPrices) { Text("刷新", color = ScanAccent) }
            }
            Text("数据只保存在本机SQLite。外部行情尚未接入；缺失价格保持未知。", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
        }
        val filteredItems = priceItems.filter { priceSearch.isBlank() || it.itemName.contains(priceSearch, true) || it.matchKey.contains(priceSearch, true) }
        item {
            TextField(value = priceSearch, onValueChange = { priceSearch = it }, modifier = Modifier.fillMaxWidth(), label = { Text("搜索已记忆物品") }, singleLine = true)
        }
        if (filteredItems.isEmpty()) {
            item { Text("暂无已确认的价格记录。", color = ScanMuted) }
        } else {
            items(filteredItems, key = { it.id }) { item ->
                val comparison = PriceComparison.compare(item.referencePrice, item.latestMarketPrice, threshold, item.lastConfidence)
                Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(item.itemName, color = ScanAccent, style = MaterialTheme.typography.titleMedium)
                        Text("参考价：${item.referencePrice?.toString() ?: "未知"}${if (item.referenceIsManual) "（人工锁定）" else ""}", color = Color.White)
                        Text("最近交易行价：${item.latestMarketPrice?.toString() ?: "未知"}", color = Color.White)
                        Text("扫描次数：${item.scanCount} · 历史记录：${item.historyCount} · 稳定性：${item.stabilityPercent?.let { "$it% / ${item.stabilitySamples}次" } ?: "样本不足"}", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                        Text("来源：${item.source} · 最近更新：${formatScanTime(item.updatedAtMs)}", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                        if (alertsEnabled) {
                            Text("差价状态：${gapLabel(comparison.status)}", color = if (comparison.status == PriceGapStatus.ABOVE || comparison.status == PriceGapStatus.BELOW) ScanAccent else ScanMuted)
                            Text("差额：${comparison.absoluteGap?.toString() ?: "未知"} · 百分比：${comparison.signedPercent?.let { String.format(Locale.ROOT, "%+.1f%%", it) } ?: "未知"} · 阈值：${threshold}%", color = Color.White, style = MaterialTheme.typography.bodySmall)
                            Text(comparison.explanation, color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("差价标记模块已关闭；当前不显示阈值提醒。", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                editingItemId = item.id
                                editingKind = "reference"
                                editingValue = item.referencePrice?.toString().orEmpty()
                            }, enabled = priceMemoryEnabled) { Text("修改参考价") }
                            TextButton(onClick = {
                                editingItemId = item.id
                                editingKind = "market"
                                editingValue = item.latestMarketPrice?.toString().orEmpty()
                            }, enabled = priceMemoryEnabled) { Text("修正交易行价") }
                        }
                    }
                }
            }
        }
        if (feeWarningEnabled) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("费用、供需与成交真实性提醒", color = ScanAccent)
                        Text("差价不等于利润。请另行核对手续费、上架/交易限制、成交量、供需变化、价格操纵和实际成交记录。当前没有可靠外部成交数据，不能确认成交真实性。", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ScanSurface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("当前阶段边界", color = ScanAccent)
                    Text("• OCR数字仍需人工选择对应字段；本轮不自动猜测物品名或价格类型。\n• 手动确认后才会写入SQLite，并保留每次观察历史。\n• 外部价格数据源尚未接入，未知值不会被补造。\n• 页面登记按钮仍仅用于测试计数。", color = ScanMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun gapLabel(status: PriceGapStatus): String = when (status) {
    PriceGapStatus.ABOVE -> "高于参考价并达到阈值"
    PriceGapStatus.BELOW -> "低于参考价并达到阈值"
    PriceGapStatus.WITHIN -> "未达到阈值"
    PriceGapStatus.UNKNOWN -> "未知 / 缺少价格"
    PriceGapStatus.LOW_CONFIDENCE -> "置信度不足，需核对"
}

private fun formatScanTime(timeMs: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timeMs))
