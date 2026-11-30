package com.mediagrab.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.mediagrab.model.PlatformType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

enum class UiStyle(val displayName: String, val shortLabel: String) {
    MIUIX("Miuix", "Miuix"),
    COUI("ColorOS 17", "COUI"),
    MD3("Material 3", "MD3")
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色")
}

enum class AppPaletteStyle(val displayName: String, val desc: String) {
    TONAL_SPOT("柔和色调", "TonalSpot · 标准动态色调"),
    VIBRANT("鲜艳活力", "Vibrant · 高饱和高对比"),
    EXPRESSIVE("表现力", "Expressive · 丰富互补色"),
    NEUTRAL("中性低饱和", "Neutral · 克制中性灰调"),
    MONOCHROME("纯白墨黑", "Monochrome · 极简黑白灰"),
    FIDELITY("忠实原色", "Fidelity · 贴近种子本色"),
    CONTENT("内容适配", "Content · 随主色柔和过渡"),
    RAINBOW("彩虹梯度", "Rainbow · 多彩辅助色"),
    FRUIT_SALAD("水果沙拉", "FruitSalad · 双色对比混搭")
}

enum class AppColorSpec(
    val displayName: String,
    val desc: String,
    val isSpec2025: Boolean,
    val contrastLevel: Double
) {
    SPEC_2021("2021 经典", "Material You 经典温柔色阶 · 标准对比度 0.0", isSpec2025 = false, contrastLevel = 0.0),
    SPEC_2025("2025 规范", "Material 3 Expressive / HyperOS 3 动态规范", isSpec2025 = true, contrastLevel = 0.0),
    SPEC_2025_MEDIUM("2025 增强", "2025 动态规范 · 中高对比度 (+0.35)", isSpec2025 = true, contrastLevel = 0.35),
    SPEC_2025_HIGH("2025 高对比", "WCAG AAA 级高可读对比度 (+0.75)", isSpec2025 = true, contrastLevel = 0.75),
    SPEC_2021_HIGH("2021 高对比", "Material You 经典色阶 · 高对比 (+0.60)", isSpec2025 = false, contrastLevel = 0.60),
    SOFT_PASTEL("柔光护眼", "低对比温润护眼色阶 (-0.30)", isSpec2025 = true, contrastLevel = -0.30)
}

data class MonetPresetColor(val name: String, val argb: Long)

val MonetPresetColors: List<MonetPresetColor> = listOf(
    MonetPresetColor("系统壁纸", 0L),
    MonetPresetColor("琥珀金", 0xFFFF9800L),
    MonetPresetColor("晴空蓝", 0xFF2196F3L),
    MonetPresetColor("翡翠绿", 0xFF10B981L),
    MonetPresetColor("蔷薇粉", 0xFFEC4899L),
    MonetPresetColor("紫罗兰", 0xFF8B5CF6L),
    MonetPresetColor("珊瑚红", 0xFFEF4444L),
    MonetPresetColor("青碧", 0xFF06B6D4L)
)

enum class PreferredQuality(val displayName: String, val targetHeight: Int) {
    HIGHEST("最高画质", Int.MAX_VALUE),
    HD_1080("1080P 优先", 1080),
    SD_720("720P 省流", 720)
}

enum class FilenameFormat(val displayName: String) {
    PLATFORM_TITLE("平台_标题"),
    AUTHOR_TITLE("作者_标题"),
    TITLE_ONLY("仅标题")
}

enum class NotificationStyleMode(val displayName: String, val desc: String) {
    FOCUS("焦点进度", "高可见实时进度与跳转动作"),
    STANDARD("标准通知", "常规系统进度通知"),
    SILENT("静默完成", "低打扰后台执行")
}

@Serializable
enum class ArchiveFolderMode(val displayName: String) {
    FLAT("统一目录"),
    BY_PLATFORM("按平台分目录"),
    BY_AUTHOR("按作者分目录")
}

@Serializable
enum class ProxyType(val displayName: String) {
    DIRECT("直连"),
    HTTP("HTTP 代理"),
    SOCKS("SOCKS5 代理")
}

fun formatFilenameFromTemplate(
    template: String,
    platform: PlatformType,
    author: String,
    title: String,
    quality: String,
    mediaId: String
): String {
    val cleanAuthor = author.ifBlank { platform.shortTag }
    val cleanQuality = quality.ifBlank { "default" }
    return template
        .replace("{platform}", platform.shortTag)
        .replace("{author}", cleanAuthor)
        .replace("{title}", title)
        .replace("{quality}", cleanQuality)
        .replace("{id}", mediaId.ifBlank { "media" })
        .trim()
        .ifBlank { "${platform.shortTag}_${title}" }
}

@Serializable
data class PlatformRuleProfile(
    val preferredQuality: PreferredQuality? = null,
    val saveCoverImage: Boolean = false,
    val autoMuxAudio: Boolean = true,
    val customFilenameFormat: FilenameFormat? = null
) {
    val isDefault: Boolean
        get() = preferredQuality == null && !saveCoverImage && autoMuxAudio && customFilenameFormat == null
}

@Serializable
data class AppSettings(
    // 外观与交互
    val uiStyle: UiStyle = UiStyle.MIUIX,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.ZH_CN,
    val enableMonet: Boolean = false,
    val monetKeyColorArgb: Long = 0L,
    val paletteStyle: AppPaletteStyle = AppPaletteStyle.TONAL_SPOT,
    val colorSpec: AppColorSpec = AppColorSpec.SPEC_2025,
    val enableLargeTitle: Boolean = true,
    val enableTopBarBlur: Boolean = true,
    val topBarBlurRadius: Int = 22,
    val enableFloatingTopBar: Boolean = false,
    val enableFloatingBottomBar: Boolean = false,
    val enableBottomBarBlur: Boolean = true,
    val bottomBarBlurRadius: Int = 24,
    val enableLiquidGlass: Boolean = false,
    val enableDynamicCardGlow: Boolean = true,
    val enablePageSwipeGesture: Boolean = true,
    val enableSwipeBackGesture: Boolean = true,
    val enablePredictiveBack: Boolean = true,
    val enableRichAnimations: Boolean = true,
    val hasCompletedOobe: Boolean = false,
    // AI 与解析策略
    val enableAiAssistant: Boolean = true,
    val aiApiBaseUrl: String = "https://api.openai.com/v1",
    val aiApiKey: String = "",
    val aiModelName: String = "gpt-4o-mini",
    val autoDetectClipboard: Boolean = false,
    val autoParseOnPaste: Boolean = true,
    val enableWebViewSniffer: Boolean = true,
    val saveParseHistory: Boolean = true,
    val maxHistoryCount: Int = 12,
    val directDownloadOnQuickMode: Boolean = false,
    val platformProfiles: Map<PlatformType, PlatformRuleProfile> = emptyMap(),
    // 下载与存储
    val preferredQuality: PreferredQuality = PreferredQuality.HIGHEST,
    val filenameFormat: FilenameFormat = FilenameFormat.PLATFORM_TITLE,
    val enableCustomFilenameTemplate: Boolean = false,
    val customFilenameTemplate: String = "{platform}_{author}_{title}_{quality}",
    val archiveFolderMode: ArchiveFolderMode = ArchiveFolderMode.FLAT,
    val skipDuplicateDownloads: Boolean = true,
    val downloadDanmakuByDefault: Boolean = false,
    val wifiOnlyDownload: Boolean = false,
    val autoRetryFailed: Boolean = true,
    val maxConcurrentDownloads: Int = 2,
    val speedLimitKbps: Int = 0,
    val notificationStyle: NotificationStyleMode = NotificationStyleMode.FOCUS,
    val autoClearNotificationMinutes: Int = 0,
    // 网络与代理
    val requestTimeoutSec: Int = 15,
    val proxyType: ProxyType = ProxyType.DIRECT,
    val proxyHost: String = "127.0.0.1",
    val proxyPort: Int = 7890
) {
    fun effectiveProfileFor(platform: PlatformType): PlatformRuleProfile =
        platformProfiles[platform] ?: PlatformRuleProfile()

    fun effectiveQualityFor(platform: PlatformType): PreferredQuality =
        platformProfiles[platform]?.preferredQuality ?: preferredQuality

    fun effectiveFilenameFormatFor(platform: PlatformType): FilenameFormat =
        platformProfiles[platform]?.customFilenameFormat ?: filenameFormat
}

val LocalUiStyle = staticCompositionLocalOf { UiStyle.MIUIX }
val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

interface AppSettingsStore {
    val settings: StateFlow<AppSettings>
    fun update(transform: (AppSettings) -> AppSettings)
}

class InMemoryAppSettingsStore(initial: AppSettings = AppSettings()) : AppSettingsStore {
    private val _settings = MutableStateFlow(initial)
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun update(transform: (AppSettings) -> AppSettings) {
        _settings.value = transform(_settings.value)
    }
}
