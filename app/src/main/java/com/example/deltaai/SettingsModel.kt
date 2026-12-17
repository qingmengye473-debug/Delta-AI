package com.example.deltaai

import android.content.Context

/** Persisted user-controlled module preferences. Nothing is enabled by a dependency automatically. */
object DeltaSettingsStore {
    private const val PREFS = "delta_ai_settings_v02"
    private const val KEY_MASTER = "master_enabled"
    private const val KEY_PERFORMANCE = "performance_mode"
    private const val KEY_THRESHOLD = "trade_threshold_percent"

    fun masterEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_MASTER, false)
    fun setMasterEnabled(context: Context, value: Boolean) = prefs(context).edit().putBoolean(KEY_MASTER, value).apply()
    fun performanceMode(context: Context): String = prefs(context).getString(KEY_PERFORMANCE, "balanced") ?: "balanced"
    fun setPerformanceMode(context: Context, value: String) = prefs(context).edit().putString(KEY_PERFORMANCE, value).apply()
    fun tradeThreshold(context: Context): Int = prefs(context).getInt(KEY_THRESHOLD, 35)
    fun setTradeThreshold(context: Context, value: Int) = prefs(context).edit().putInt(KEY_THRESHOLD, value.coerceIn(1, 300)).apply()

    fun isEnabled(context: Context, key: String): Boolean = prefs(context).getBoolean("module_$key", false)
    fun allModuleStates(context: Context): Map<String, Boolean> = FeatureCatalog.all.associate { it.key to isEnabled(context, it.key) }
    fun setModuleEnabled(context: Context, key: String, value: Boolean) = prefs(context).edit().putBoolean("module_$key", value).apply()

    fun stopAll(context: Context) {
        prefs(context).edit().apply {
            putBoolean(KEY_MASTER, false)
            FeatureCatalog.all.forEach { putBoolean("module_${it.key}", false) }
            apply()
        }
    }

    fun resetSettings(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

enum class FeatureCategory(val title: String) {
    SYSTEM("系统与采集"), VISION("视觉分析"), AUDIO("声音分析"), ANALYSIS("AI分析与日志"), TRADING("交易行分析")
}

data class FeatureSetting(
    val key: String,
    val title: String,
    val description: String,
    val category: FeatureCategory,
    val dependencies: List<String> = emptyList(),
    val dependencyRule: DependencyRule = DependencyRule.ALL,
    val implemented: Boolean = false,
    val unavailableReason: String? = null
)
enum class DependencyRule { ALL, ANY }


object FeatureCatalog {
    val all = listOf(
        FeatureSetting("screen_capture", "屏幕捕获", "通过系统授权读取屏幕帧；停止后释放采集资源。", FeatureCategory.SYSTEM, implemented = true),
        FeatureSetting("floating_panel", "悬浮状态面板", "可选的游戏外状态窗口。当前尚未实现。", FeatureCategory.SYSTEM),

        FeatureSetting("visual_hud", "HUD识别", "识别可见的状态栏、弹药、任务提示等信息。", FeatureCategory.VISION, listOf("screen_capture")),
        FeatureSetting("visual_scene", "场景理解", "分析当前可见场景、环境与普通物体。", FeatureCategory.VISION, listOf("screen_capture")),
        FeatureSetting("visual_item_ocr", "物品文字OCR", "读取画面中可见的物品名称、文字和标价。", FeatureCategory.VISION, listOf("screen_capture")),
        FeatureSetting("visual_item_recognition", "物品识别", "对可见物品进行图像类别识别。", FeatureCategory.VISION, listOf("screen_capture")),
        FeatureSetting("offline_video_review", "录像/离线分析", "用于录像、训练或离线素材分析的视觉工具。", FeatureCategory.VISION),

        FeatureSetting("audio_internal", "内部游戏音频采集", "Android 10+ 可通过已授权的屏幕投影捕获游戏音频；系统策略不允许时自动回退麦克风。", FeatureCategory.AUDIO, implemented = true),
        FeatureSetting("audio_microphone", "麦克风采集（备选）", "使用麦克风听取外放声音；需RECORD_AUDIO授权，可能受环境噪声影响。", FeatureCategory.AUDIO, implemented = true),
        FeatureSetting("audio_classification", "音频事件识别", "使用本机PCM特征识别疑似脚步、枪声、爆炸、换弹或载具事件并标注置信度。", FeatureCategory.AUDIO, listOf("audio_internal", "audio_microphone"), DependencyRule.ANY, implemented = true),
        FeatureSetting("audio_footsteps", "脚步声分类", "检测疑似脚步事件；不保证方向或距离。", FeatureCategory.AUDIO, listOf("audio_classification"), implemented = true),
        FeatureSetting("audio_gunfire", "枪声分类", "检测枪声及可能的连续交火事件。", FeatureCategory.AUDIO, listOf("audio_classification"), implemented = true),
        FeatureSetting("audio_explosions", "爆炸分类", "检测爆炸或较强冲击声。", FeatureCategory.AUDIO, listOf("audio_classification"), implemented = true),
        FeatureSetting("audio_reload", "换弹声分类", "识别可能的换弹/机械操作声音。", FeatureCategory.AUDIO, listOf("audio_classification"), implemented = true),
        FeatureSetting("audio_vehicle", "载具声音分类", "识别可能的载具发动或移动声音。", FeatureCategory.AUDIO, listOf("audio_classification"), implemented = true),
        FeatureSetting("audio_voice", "语音/无线电识别", "可选语音转写；需可用输入及后续模型支持。", FeatureCategory.AUDIO, listOf("audio_classification")),

        FeatureSetting("analysis_fusion", "视听事件关联", "按时间关联视觉和音频事件；缺少任一来源时提示，不补造信息。", FeatureCategory.ANALYSIS, listOf("screen_capture", "visual_hud", "audio_classification")),
        FeatureSetting("analysis_summary", "战况总结", "生成简洁的阶段性战况描述。", FeatureCategory.ANALYSIS, listOf("analysis_fusion")),
        FeatureSetting("analysis_risk", "风险估计", "基于已识别证据给出风险等级和不确定性。", FeatureCategory.ANALYSIS, listOf("analysis_fusion")),
        FeatureSetting("analysis_advice", "战术建议", "提供观察、路线和决策建议，不控制游戏。", FeatureCategory.ANALYSIS, listOf("analysis_fusion")),
        FeatureSetting("event_log", "事件时间线", "保存可配置的事件摘要、时间与置信度。", FeatureCategory.ANALYSIS),

        FeatureSetting("trade_scan", "交易行预扫描", "手动开始/暂停/继续/结束扫描会话，保留会话计数。", FeatureCategory.TRADING, listOf("screen_capture"), implemented = true),
        FeatureSetting("trade_ocr", "物品名与价格OCR", "中文OCR预览并提取数字候选；当前不自动映射字段或保存价格。", FeatureCategory.TRADING, listOf("trade_scan"), implemented = true),
        FeatureSetting("trade_memory", "本地价格记忆", "人工确认后保存物品、参考价、最近价、历史、时间、来源、扫描次数和稳定性。", FeatureCategory.TRADING, listOf("trade_scan", "trade_ocr"), implemented = true),
        FeatureSetting("trade_external", "外部价格数据", "仅接入可靠且合法来源；当前未接入外部数据源。", FeatureCategory.TRADING, unavailableReason = "外部数据源尚未接入，价格保持未知，不会伪造。"),
        FeatureSetting("trade_alerts", "差价阈值标记", "默认35%；高于或低于参考价两侧都可标记。", FeatureCategory.TRADING, listOf("trade_memory"), implemented = true),
        FeatureSetting("trade_fee_warning", "费用/供需提醒", "提醒手续费、供需和成交真实性风险；差价不等于保证利润。", FeatureCategory.TRADING, listOf("trade_scan"), implemented = true)
    )

    fun byKey(key: String) = all.firstOrNull { it.key == key }


}
