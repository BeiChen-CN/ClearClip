package com.mediagrab.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mediagrab.auth.BilibiliAuthClient
import com.mediagrab.auth.BilibiliQrChallenge
import com.mediagrab.auth.CookieStore
import com.mediagrab.auth.CookieUtils
import com.mediagrab.auth.DouyinAuthClient
import com.mediagrab.auth.DouyinQrChallenge
import com.mediagrab.auth.HongguoQrChallenge
import com.mediagrab.auth.IqiyiQrChallenge
import com.mediagrab.auth.KuaishouAuthClient
import com.mediagrab.auth.KuaishouQrChallenge
import com.mediagrab.auth.LongVideoAuthClient
import com.mediagrab.auth.QrPollStatus
import com.mediagrab.auth.SmsSendOutcome
import com.mediagrab.auth.TencentQrChallenge
import com.mediagrab.auth.XiaohongshuAuthClient
import com.mediagrab.auth.XiaohongshuQrChallenge
import com.mediagrab.auth.YoukuQrChallenge
import com.mediagrab.download.DownloadScheduler
import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.network.GitHubUpdateChecker
import com.mediagrab.network.HttpClientFactory
import com.mediagrab.network.UpdateCheckResult
import com.mediagrab.ui.components.rememberExternalUrlOpener
import com.mediagrab.parser.ParseHistoryStore
import com.mediagrab.parser.SmartMediaAiAssistant
import com.mediagrab.ui.components.ActionButtonVariant
import com.mediagrab.ui.components.DualArrowRow
import com.mediagrab.ui.components.DualDivider
import com.mediagrab.ui.components.DualText
import com.mediagrab.ui.components.KsuWarningCard
import com.mediagrab.ui.components.PlatformActionButton
import com.mediagrab.ui.components.PlatformBadge
import com.mediagrab.ui.components.PlatformColorPalettePicker
import com.mediagrab.ui.components.platformAccentColor
import com.mediagrab.ui.components.platformSecondaryIconColor
import com.mediagrab.ui.components.PlatformGroupedRow
import com.mediagrab.ui.components.PlatformGroupedSection
import com.mediagrab.ui.components.PlatformIcon
import com.mediagrab.ui.components.PlatformInputField
import com.mediagrab.ui.components.PlatformLazyScaffold
import com.mediagrab.ui.components.PlatformModalSheet
import com.mediagrab.ui.components.PlatformPredictiveBackHandler
import com.mediagrab.ui.components.PlatformSegmentedTabs
import com.mediagrab.ui.components.PlatformSliderRow
import com.mediagrab.ui.components.PlatformSwitchRow
import com.mediagrab.ui.components.PlatformVerifyChallengeDialog
import com.mediagrab.ui.components.WarningLevel
import com.mediagrab.ui.components.accentColor
import com.mediagrab.ui.components.rememberClipboardReader
import com.mediagrab.ui.components.rememberClipboardWriter
import com.mediagrab.ui.components.rememberPlatformToast
import com.mediagrab.ui.components.rememberWebCookieCleaner
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SettingsCategory(val title: String) {
    APPEARANCE("外观与交互"),
    PARSER("解析策略"),
    STORAGE("下载与存储"),
    ACCOUNTS("平台账号"),
    ABOUT("网络与关于")
}

private val TileIndigo = Color(0xFF5856D6)
private val TileBlue = Color(0xFF007AFF)
private val TileGreen = Color(0xFF34C759)
private val TilePurple = Color(0xFFAF52DE)
private val TileCyan = Color(0xFF32ADE6)
private val TileOrange = Color(0xFFFF9500)
private val TileGray = Color(0xFF8E8E93)

private val HistoryCapOptions = listOf(10, 20, 50)
private val ConcurrencyOptions = listOf(1, 2, 4)
private val TimeoutOptions = listOf(10, 15, 30)
private val NotificationClearOptions = listOf(0, 1, 5, 15)

@Composable
fun SettingsScreen(
    settingsStore: AppSettingsStore,
    cookieStore: CookieStore,
    downloadScheduler: DownloadScheduler,
    historyStore: ParseHistoryStore,
    biliAuth: BilibiliAuthClient,
    ksAuth: KuaishouAuthClient,
    dyAuth: DouyinAuthClient,
    xhsAuth: XiaohongshuAuthClient,
    bottomInnerPadding: Dp,
    modifier: Modifier = Modifier,
    activeCategory: SettingsCategory? = null,
    onActiveCategoryChange: ((SettingsCategory?) -> Unit)? = null
) {
    val settings by settingsStore.settings.collectAsState()
    val sessions by cookieStore.sessions.collectAsState()
    val history by historyStore.history.collectAsState()
    val toast = rememberPlatformToast()
    val cleanWebCookies = rememberWebCookieCleaner()
    val openExternalUrl = rememberExternalUrlOpener()
    val writeClipboard = rememberClipboardWriter()

    var localActiveCategory by remember { mutableStateOf<SettingsCategory?>(activeCategory) }
    val resolvedCategory = if (onActiveCategoryChange != null) activeCategory else localActiveCategory
    val updateActiveCategory: (SettingsCategory?) -> Unit = { target ->
        if (onActiveCategoryChange != null) {
            onActiveCategoryChange(target)
        } else {
            localActiveCategory = target
        }
    }
    var activeLoginPlatform by remember { mutableStateOf<PlatformType?>(null) }
    var lastSheetPlatform by remember { mutableStateOf<PlatformType?>(null) }
    var showPaletteStyleSheet by remember { mutableStateOf(false) }
    var showColorSpecSheet by remember { mutableStateOf(false) }
    var editingProfilePlatform by remember { mutableStateOf<PlatformType?>(null) }
    val aiClient = remember { HttpClientFactory.create() }
    DisposableEffect(aiClient) {
        onDispose { aiClient.close() }
    }
    var aiTestStatus by remember { mutableStateOf<String?>(null) }
    var isTestingAi by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateCheckResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var subpageBackProgress by remember { mutableFloatStateOf(0f) }
    var subpageSwipeDragPx by remember { mutableFloatStateOf(0f) }

    val smoothBack by animateFloatAsState(
        targetValue = subpageBackProgress,
        animationSpec = MotionPromptSpecs.interruptibleSpring()
    )
    val smoothSwipeDragPx by animateFloatAsState(
        targetValue = subpageSwipeDragPx,
        animationSpec = MotionPromptSpecs.interruptibleSpring()
    )

    if (resolvedCategory != null || activeLoginPlatform != null || showPaletteStyleSheet || showColorSpecSheet || editingProfilePlatform != null || showUpdateSheet) {
        PlatformPredictiveBackHandler(
            enabled = settings.enablePredictiveBack,
            onProgress = { progress ->
                if (activeLoginPlatform == null && !showPaletteStyleSheet && !showColorSpecSheet && editingProfilePlatform == null && !showUpdateSheet) {
                    subpageBackProgress = progress
                }
            }
        ) {
            when {
                activeLoginPlatform != null -> activeLoginPlatform = null
                showUpdateSheet -> showUpdateSheet = false
                showPaletteStyleSheet -> showPaletteStyleSheet = false
                showColorSpecSheet -> showColorSpecSheet = false
                editingProfilePlatform != null -> editingProfilePlatform = null
                else -> updateActiveCategory(null)
            }
        }
    }

    AnimatedContent(
        targetState = resolvedCategory,
        transitionSpec = { MotionPromptSpecs.subpageTransform(forward = targetState != null) },
        modifier = modifier,
        label = "settings-level"
    ) { category ->
        if (category == null) {
            val activeAccounts = PlatformType.entries.count { sessions[it]?.isValid == true }
            val strings = LocalAppStrings.current
            PlatformLazyScaffold(
                title = strings.settingsTitle,
                compactTitle = !settings.enableLargeTitle,
                bottomInnerPadding = bottomInnerPadding
            ) {
                item(key = "settings-categories") {
                    val appStrings = LocalAppStrings.current
                    PlatformGroupedSection {
                        DualArrowRow(
                            title = appStrings.categoryAppearance,
                            summary = buildString {
                                append(settings.uiStyle.displayName)
                                append(" · ")
                                append(settings.themeMode.displayName)
                                append(" · ")
                                append(settings.appLanguage.displayName)
                                if (settings.enableMonet || settings.monetKeyColorArgb != 0L) {
                                    append(" · ")
                                    append(settings.paletteStyle.displayName)
                                }
                                if (settings.enableTopBarBlur || settings.enableBottomBarBlur) {
                                    append(" · 模糊")
                                }
                            },
                            icon = Icons.Rounded.Palette,
                            iconTileColor = TileIndigo,
                            onClick = { updateActiveCategory(SettingsCategory.APPEARANCE) }
                        )
                        DualArrowRow(
                            title = appStrings.categoryParser,
                            summary = "嗅探${if (settings.enableWebViewSniffer) "开" else "关"} · 历史 ${history.size}/${settings.maxHistoryCount}",
                            icon = Icons.Rounded.Tune,
                            iconTileColor = TileOrange,
                            onClick = { updateActiveCategory(SettingsCategory.PARSER) }
                        )
                        DualArrowRow(
                            title = appStrings.categoryStorage,
                            summary = "${settings.preferredQuality.displayName} · ${settings.maxConcurrentDownloads}并发${if (settings.wifiOnlyDownload) " · 仅Wi-Fi" else ""}",
                            icon = Icons.Rounded.Folder,
                            iconTileColor = TileGreen,
                            onClick = { updateActiveCategory(SettingsCategory.STORAGE) }
                        )
                        DualArrowRow(
                            title = appStrings.categoryAccounts,
                            summary = if (activeAccounts > 0) "已登录 $activeAccounts/${PlatformType.entries.size} 个平台" else "未登录",
                            icon = Icons.Rounded.AccountCircle,
                            iconTileColor = TileBlue,
                            onClick = { updateActiveCategory(SettingsCategory.ACCOUNTS) }
                        )
                        DualArrowRow(
                            title = appStrings.categoryAbout,
                            summary = "超时 ${settings.requestTimeoutSec}s · ${AppBrand.HEADER_NAME} ${AppBrand.VERSION_TAG}",
                            icon = Icons.Rounded.Info,
                            iconTileColor = TileGray,
                            onClick = { updateActiveCategory(SettingsCategory.ABOUT) }
                        )
                    }
                }
            }
        } else {
            val density = LocalDensity.current
            val swipeBackThresholdPx = with(density) { 96.dp.toPx() }
            val subpageSwipeModifier = if (settings.enableSwipeBackGesture) {
                Modifier.pointerInput(settings.enableSwipeBackGesture, category) {
                    var totalDx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            totalDx = 0f
                            subpageSwipeDragPx = 0f
                        },
                        onDragEnd = {
                            if (totalDx >= swipeBackThresholdPx) {
                                subpageSwipeDragPx = 0f
                                updateActiveCategory(null)
                            } else {
                                subpageSwipeDragPx = 0f
                            }
                        },
                        onDragCancel = {
                            subpageSwipeDragPx = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            totalDx = (totalDx + dragAmount).coerceAtLeast(0f)
                            subpageSwipeDragPx = (totalDx * 0.55f).coerceAtMost(swipeBackThresholdPx * 1.4f)
                        }
                    )
                }
            } else {
                Modifier
            }
            val subpageModifier = subpageSwipeModifier.graphicsLayer {
                val p = smoothBack.coerceIn(0f, 1f)
                val swipeFraction = (smoothSwipeDragPx / swipeBackThresholdPx).coerceIn(0f, 1f)
                val combined = maxOf(p, swipeFraction * 0.5f)
                if (combined > 0.001f || smoothSwipeDragPx > 0.5f) {
                    val s = 1f - 0.04f * combined
                    scaleX = s
                    scaleY = s
                    translationX = 24.dp.toPx() * p + smoothSwipeDragPx
                }
            }
            val strings = LocalAppStrings.current
            val categoryTitle = when (category) {
                SettingsCategory.APPEARANCE -> strings.categoryAppearance
                SettingsCategory.PARSER -> strings.categoryParser
                SettingsCategory.STORAGE -> strings.categoryStorage
                SettingsCategory.ACCOUNTS -> strings.categoryAccounts
                SettingsCategory.ABOUT -> strings.categoryAbout
            }
            PlatformLazyScaffold(
                title = categoryTitle,
                compactTitle = true,
                onBack = { updateActiveCategory(null) },
                bottomInnerPadding = bottomInnerPadding,
                modifier = subpageModifier
            ) {
                when (category) {
                    SettingsCategory.APPEARANCE -> {
                        item(key = "appearance-style") {
                            PlatformGroupedSection(header = strings.uiStyleSettingTitle) {
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    PlatformSegmentedTabs(
                                        items = UiStyle.entries.map { it.displayName },
                                        selectedIndex = UiStyle.entries.indexOf(settings.uiStyle),
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(uiStyle = UiStyle.entries[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        item(key = "appearance-theme") {
                            PlatformGroupedSection(header = strings.themeModeSettingTitle) {
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    PlatformSegmentedTabs(
                                        items = ThemeMode.entries.map { it.displayName },
                                        selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(themeMode = ThemeMode.entries[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        item(key = "appearance-language") {
                            PlatformGroupedSection(header = strings.appLanguageSettingTitle) {
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    PlatformSegmentedTabs(
                                        items = AppLanguage.entries.map { it.displayName },
                                        selectedIndex = AppLanguage.entries.indexOf(settings.appLanguage),
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(appLanguage = AppLanguage.entries[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        item(key = "appearance-monet") {
                            PlatformGroupedSection(
                                header = "Monet 动态色彩（KernelSU 规范）",
                                footer = "启用自定义强调色或调色板风格后，Miuix 与 Material 3 将实时重生成色阶系统"
                            ) {
                                PlatformSwitchRow(
                                    title = "莫奈取色",
                                    summary = if (settings.monetKeyColorArgb == 0L) "跟随壁纸或使用下方自定义强调色" else "已应用自定义种子强调色",
                                    checked = settings.enableMonet || settings.monetKeyColorArgb != 0L,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update {
                                            it.copy(
                                                enableMonet = enabled,
                                                monetKeyColorArgb = if (enabled) it.monetKeyColorArgb else 0L
                                            )
                                        }
                                    },
                                    icon = Icons.Rounded.AutoAwesome,
                                    iconTileColor = TilePurple
                                )
                                DualDivider()
                                PlatformColorPalettePicker(
                                    selectedColorArgb = settings.monetKeyColorArgb,
                                    onColorSelected = { argb ->
                                        settingsStore.update {
                                            it.copy(
                                                enableMonet = true,
                                                monetKeyColorArgb = argb
                                            )
                                        }
                                    }
                                )
                                DualDivider()
                                DualArrowRow(
                                    title = "调色板风格",
                                    summary = settings.paletteStyle.desc,
                                    icon = Icons.Rounded.ColorLens,
                                    iconTileColor = TileIndigo,
                                    trailingBadge = settings.paletteStyle.displayName,
                                    onClick = { showPaletteStyleSheet = true }
                                )
                                DualDivider()
                                DualArrowRow(
                                    title = "色彩规范",
                                    summary = settings.colorSpec.desc,
                                    icon = Icons.Rounded.Palette,
                                    iconTileColor = TilePurple,
                                    trailingBadge = settings.colorSpec.displayName,
                                    onClick = { showColorSpecSheet = true }
                                )
                            }
                        }

                        item(key = "appearance-blur") {
                            PlatformGroupedSection(
                                header = "顶栏与底栏模糊",
                                footer = "使用 miuix-blur / Mochi ScrollEdge 实时采样内容层模糊强度"
                            ) {
                                PlatformSwitchRow(
                                    title = "顶栏大标题",
                                    checked = settings.enableLargeTitle,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableLargeTitle = enabled) }
                                    },
                                    icon = Icons.Rounded.Title,
                                    iconTileColor = TileIndigo
                                )
                                PlatformSwitchRow(
                                    title = "悬浮顶栏",
                                    summary = "将顶栏渲染为紧凑圆角胶囊悬停于内容上方",
                                    checked = settings.enableFloatingTopBar,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableFloatingTopBar = enabled) }
                                    },
                                    icon = Icons.Rounded.Dock,
                                    iconTileColor = TileBlue
                                )
                                PlatformSwitchRow(
                                    title = "顶栏实时模糊",
                                    summary = "页面滚动时柔化顶部标题栏背景",
                                    checked = settings.enableTopBarBlur,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableTopBarBlur = enabled) }
                                    },
                                    icon = Icons.Rounded.BlurCircular,
                                    iconTileColor = TileCyan
                                )
                                AnimatedVisibility(
                                    visible = settings.enableTopBarBlur,
                                    enter = expandVertically(tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)) + fadeIn(),
                                    exit = shrinkVertically(tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)) + fadeOut()
                                ) {
                                    PlatformSliderRow(
                                        title = "顶栏模糊强度",
                                        value = settings.topBarBlurRadius.toFloat(),
                                        onValueChange = { v ->
                                            settingsStore.update { it.copy(topBarBlurRadius = v.toInt().coerceIn(4, 40)) }
                                        },
                                        valueRange = 4f..40f,
                                        valueLabel = "${settings.topBarBlurRadius} dp",
                                        enabled = settings.enableTopBarBlur,
                                        icon = Icons.Rounded.FormatColorFill,
                                        iconTileColor = TileBlue
                                    )
                                }
                                DualDivider()
                                PlatformSwitchRow(
                                    title = "悬浮底栏",
                                    checked = settings.enableFloatingBottomBar,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableFloatingBottomBar = enabled) }
                                    },
                                    icon = Icons.Rounded.Dock,
                                    iconTileColor = TileBlue
                                )
                                PlatformSwitchRow(
                                    title = "底栏实时模糊",
                                    summary = "为底栏容器启用高斯模糊背板",
                                    checked = settings.enableBottomBarBlur,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableBottomBarBlur = enabled) }
                                    },
                                    icon = Icons.Rounded.BlurOn,
                                    iconTileColor = TileCyan
                                )
                                PlatformSwitchRow(
                                    title = "底栏液态玻璃",
                                    summary = "悬浮模式下叠加 Mochi 液态玻璃折射材质",
                                    checked = settings.enableLiquidGlass,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableLiquidGlass = enabled) }
                                    },
                                    icon = Icons.Rounded.AutoAwesome,
                                    iconTileColor = TilePurple
                                )
                                AnimatedVisibility(
                                    visible = settings.enableBottomBarBlur,
                                    enter = expandVertically(tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)) + fadeIn(),
                                    exit = shrinkVertically(tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)) + fadeOut()
                                ) {
                                    PlatformSliderRow(
                                        title = "底栏模糊强度",
                                        value = settings.bottomBarBlurRadius.toFloat(),
                                        onValueChange = { v ->
                                            settingsStore.update { it.copy(bottomBarBlurRadius = v.toInt().coerceIn(4, 40)) }
                                        },
                                        valueRange = 4f..40f,
                                        valueLabel = "${settings.bottomBarBlurRadius} dp",
                                        enabled = settings.enableBottomBarBlur,
                                        icon = Icons.Rounded.FormatColorFill,
                                        iconTileColor = TileCyan
                                    )
                                }
                                DualDivider()
                                PlatformSwitchRow(
                                    title = "工作台动态流体光晕",
                                    summary = "识别平台链接时为首页主卡渲染主题氛围光晕",
                                    checked = settings.enableDynamicCardGlow,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableDynamicCardGlow = enabled) }
                                    },
                                    icon = Icons.Rounded.AutoAwesome,
                                    iconTileColor = TileOrange
                                )
                            }
                        }

                        item(key = "appearance-gestures") {
                            PlatformGroupedSection(header = "手势交互与动效") {
                                PlatformSwitchRow(
                                    title = "页面切换手势",
                                    summary = "允许在主标签页间左右滑动切换页面",
                                    checked = settings.enablePageSwipeGesture,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enablePageSwipeGesture = enabled) }
                                    },
                                    icon = Icons.Rounded.Swipe,
                                    iconTileColor = TileGreen
                                )
                                PlatformSwitchRow(
                                    title = "横移返回手势",
                                    summary = "在设置子页右滑（或非首页左边缘右滑）返回上级",
                                    checked = settings.enableSwipeBackGesture,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableSwipeBackGesture = enabled) }
                                    },
                                    icon = Icons.Rounded.SwipeRight,
                                    iconTileColor = TileOrange
                                )
                                PlatformSwitchRow(
                                    title = "预测性返回手势",
                                    summary = "适配 Android 系统返回手势缩放预览",
                                    checked = settings.enablePredictiveBack,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enablePredictiveBack = enabled) }
                                    },
                                    icon = Icons.Rounded.Gesture,
                                    iconTileColor = TileBlue
                                )
                                PlatformSwitchRow(
                                    title = "丰富动效与物理微交互",
                                    summary = "关闭可切换为轻量瞬态响应",
                                    checked = settings.enableRichAnimations,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableRichAnimations = enabled) }
                                    },
                                    icon = Icons.Rounded.Animation,
                                    iconTileColor = TilePurple
                                )
                            }
                        }
                    }

                    SettingsCategory.PARSER -> {
                        item(key = "parser-behavior") {
                            PlatformGroupedSection(header = "链接识别与提取") {
                                PlatformSwitchRow(
                                    title = "启动时识别剪贴板",
                                    summary = "检测到支持链接自动填入输入框",
                                    checked = settings.autoDetectClipboard,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(autoDetectClipboard = enabled) }
                                    },
                                    icon = Icons.Rounded.ContentPasteGo,
                                    iconTileColor = TileGreen
                                )
                                PlatformSwitchRow(
                                    title = "填入剪贴板后立即解析",
                                    checked = settings.autoParseOnPaste,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(autoParseOnPaste = enabled) }
                                    },
                                    icon = Icons.Rounded.Speed,
                                    iconTileColor = TileBlue
                                )
                                PlatformSwitchRow(
                                    title = "WebView 深度嗅探兜底",
                                    summary = "直连接口受限时启用渲染页媒体抓取",
                                    checked = settings.enableWebViewSniffer,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableWebViewSniffer = enabled) }
                                    },
                                    icon = Icons.Rounded.Radar,
                                    iconTileColor = TileOrange
                                )
                                PlatformSwitchRow(
                                    title = "默认极速直下模式",
                                    summary = "按首选清晰度跳过选集弹窗直接入队",
                                    checked = settings.directDownloadOnQuickMode,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(directDownloadOnQuickMode = enabled) }
                                    },
                                    icon = Icons.Rounded.Download,
                                    iconTileColor = TilePurple
                                )
                            }
                        }

                        item(key = "parser-history") {
                            PlatformGroupedSection(header = "历史记录上限") {
                                val currentIdx = HistoryCapOptions.indexOf(settings.maxHistoryCount)
                                    .let { if (it >= 0) it else 1 }
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    PlatformSegmentedTabs(
                                        items = HistoryCapOptions.map { "${it} 条" },
                                        selectedIndex = currentIdx,
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(maxHistoryCount = HistoryCapOptions[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                PlatformSwitchRow(
                                    title = "保存最近解析历史",
                                    checked = settings.saveParseHistory,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(saveParseHistory = enabled) }
                                    },
                                    icon = Icons.Rounded.History,
                                    iconTileColor = TileIndigo
                                )
                                PlatformGroupedRow(
                                    title = "清空最近解析历史",
                                    value = "${history.size} 条",
                                    icon = Icons.Rounded.DeleteOutline,
                                    iconTileColor = Color(0xFFFF3B30),
                                    chevron = false,
                                    onClick = {
                                        historyStore.clear()
                                        toast("已清空解析历史")
                                    }
                                )
                            }
                        }

                        item(key = "parser-ai") {
                            PlatformGroupedSection(
                                header = "AI 智能整理与增强",
                                footer = "默认零延迟使用本地启发式引擎洗去分享垃圾文案与追踪参数；填入 OpenAI 兼容 Key 可解锁云端大模型洞察"
                            ) {
                                PlatformSwitchRow(
                                    title = "AI 文案提纯与画质建议",
                                    summary = "开启首页一键 AI 提纯与解析结果智能摘要卡片",
                                    checked = settings.enableAiAssistant,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableAiAssistant = enabled) }
                                    },
                                    icon = Icons.Rounded.AutoAwesome,
                                    iconTileColor = TileIndigo
                                )
                                AnimatedVisibility(
                                    visible = settings.enableAiAssistant,
                                    enter = expandVertically(tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)) + fadeIn(),
                                    exit = shrinkVertically(tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)) + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        PlatformInputField(
                                            value = settings.aiApiBaseUrl,
                                            onValueChange = { url ->
                                                settingsStore.update { it.copy(aiApiBaseUrl = url) }
                                            },
                                            placeholder = "API Base URL (例如 https://api.openai.com/v1)",
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            PlatformInputField(
                                                value = settings.aiModelName,
                                                onValueChange = { m ->
                                                    settingsStore.update { it.copy(aiModelName = m) }
                                                },
                                                placeholder = "模型名称 (gpt-4o-mini)",
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            PlatformInputField(
                                                value = settings.aiApiKey,
                                                onValueChange = { k ->
                                                    settingsStore.update { it.copy(aiApiKey = k) }
                                                },
                                                placeholder = "API Key (可留空走本地引擎)",
                                                singleLine = true,
                                                modifier = Modifier.weight(1.3f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            PlatformActionButton(
                                                text = if (isTestingAi) "测试中..." else "测试 AI 连通性",
                                                enabled = !isTestingAi && settings.aiApiKey.isNotBlank(),
                                                variant = ActionButtonVariant.Tonal,
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    scope.launch {
                                                        isTestingAi = true
                                                        aiTestStatus = "正在请求 ${settings.aiModelName.ifBlank { "LLM" }}..."
                                                        SmartMediaAiAssistant.testConnection(aiClient, settings)
                                                            .onSuccess { msg -> aiTestStatus = msg }
                                                            .onFailure { err -> aiTestStatus = "连接失败：${err.message}" }
                                                        isTestingAi = false
                                                    }
                                                }
                                            )
                                            DualText(
                                                text = if (settings.aiApiKey.isBlank()) "当前：本地离线引擎" else "当前：云端 LLM",
                                                fontSizeSp = 11,
                                                bold = true,
                                                accent = true
                                            )
                                        }
                                        aiTestStatus?.let {
                                            DualText(text = it, fontSizeSp = 11, secondary = true)
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "parser-profiles") {
                            PlatformGroupedSection(
                                header = "网络代理与规则 (Proxy & Profiles)",
                                footer = "支持 HTTP / SOCKS5 代理下载，并按平台单独覆盖画质、存封面与混流行为"
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DualText(
                                        text = "下载代理模式（${settings.proxyType.displayName}）",
                                        fontSizeSp = 12,
                                        secondary = true,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    PlatformSegmentedTabs(
                                        items = ProxyType.entries.map { it.displayName },
                                        selectedIndex = ProxyType.entries.indexOf(settings.proxyType),
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(proxyType = ProxyType.entries[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (settings.proxyType != ProxyType.DIRECT) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            PlatformInputField(
                                                value = settings.proxyHost,
                                                onValueChange = { h ->
                                                    settingsStore.update { it.copy(proxyHost = h) }
                                                },
                                                placeholder = "代理主机 (127.0.0.1)",
                                                singleLine = true,
                                                modifier = Modifier.weight(2f)
                                            )
                                            PlatformInputField(
                                                value = settings.proxyPort.toString(),
                                                onValueChange = { p ->
                                                    val parsed = p.filter { it.isDigit() }.toIntOrNull()
                                                    if (parsed != null && parsed in 1..65535) {
                                                        settingsStore.update { it.copy(proxyPort = parsed) }
                                                    }
                                                },
                                                placeholder = "端口",
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                DualDivider()
                                PlatformType.entries.forEach { platform ->
                                    val profile = settings.effectiveProfileFor(platform)
                                    val summary = if (profile.isDefault) {
                                        "跟随全局设置"
                                    } else {
                                        buildList {
                                            profile.preferredQuality?.let { add(it.displayName) }
                                            if (profile.saveCoverImage) add("保存封面")
                                            if (!profile.autoMuxAudio) add("仅视频轨")
                                            profile.customFilenameFormat?.let { add(it.displayName) }
                                        }.joinToString(" · ")
                                    }
                                    DualArrowRow(
                                        title = platform.displayName,
                                        summary = summary,
                                        icon = Icons.Rounded.Tune,
                                        iconTileColor = platform.accentColor(),
                                        trailingBadge = if (profile.isDefault) "默认" else "自定义",
                                        trailingPositive = !profile.isDefault,
                                        onClick = { editingProfilePlatform = platform }
                                    )
                                }
                            }
                        }
                    }

                    SettingsCategory.STORAGE -> {
                        item(key = "storage-quality") {
                            PlatformGroupedSection(header = "首选清晰度") {
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    PlatformSegmentedTabs(
                                        items = PreferredQuality.entries.map { it.displayName },
                                        selectedIndex = PreferredQuality.entries.indexOf(settings.preferredQuality),
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(preferredQuality = PreferredQuality.entries[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        item(key = "storage-naming") {
                            val presetTemplates = listOf(
                                "{platform}_{author}_{title}_{quality}",
                                "{author}_{title}",
                                "{id}_{title}"
                            )
                            PlatformGroupedSection(
                                header = "文件命名与目录归档",
                                footer = "支持目录自动按平台/作者分类，以及自定义占位符变量命名"
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    PlatformSegmentedTabs(
                                        items = FilenameFormat.entries.map { it.displayName },
                                        selectedIndex = FilenameFormat.entries.indexOf(settings.filenameFormat),
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(filenameFormat = FilenameFormat.entries[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                DualDivider()
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DualText(
                                        text = "相册归档目录策略",
                                        fontSizeSp = 12,
                                        secondary = true,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    PlatformSegmentedTabs(
                                        items = ArchiveFolderMode.entries.map { it.displayName },
                                        selectedIndex = ArchiveFolderMode.entries.indexOf(settings.archiveFolderMode),
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(archiveFolderMode = ArchiveFolderMode.entries[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                DualDivider()
                                PlatformSwitchRow(
                                    title = "启用变量模板命名",
                                    summary = settings.customFilenameTemplate,
                                    checked = settings.enableCustomFilenameTemplate,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(enableCustomFilenameTemplate = enabled) }
                                    },
                                    icon = Icons.Rounded.Title,
                                    iconTileColor = TilePurple
                                )
                                if (settings.enableCustomFilenameTemplate) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        PlatformInputField(
                                            value = settings.customFilenameTemplate,
                                            onValueChange = { tpl ->
                                                settingsStore.update { it.copy(customFilenameTemplate = tpl) }
                                            },
                                            placeholder = "{platform}_{author}_{title}_{quality}",
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        PlatformSegmentedTabs(
                                            items = listOf("全字段", "作者_标题", "ID_标题"),
                                            selectedIndex = presetTemplates.indexOf(settings.customFilenameTemplate).coerceAtLeast(0),
                                            onSelected = { idx ->
                                                settingsStore.update { it.copy(customFilenameTemplate = presetTemplates[idx]) }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "storage-concurrency") {
                            PlatformGroupedSection(header = "并发下载任务数") {
                                val currentIdx = ConcurrencyOptions.indexOf(settings.maxConcurrentDownloads)
                                    .let { if (it >= 0) it else 1 }
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    PlatformSegmentedTabs(
                                        items = ConcurrencyOptions.map { "${it} 路" },
                                        selectedIndex = currentIdx,
                                        onSelected = { idx ->
                                            settingsStore.update {
                                                it.copy(maxConcurrentDownloads = ConcurrencyOptions[idx])
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        item(key = "storage-toggles") {
                            PlatformGroupedSection(header = "下载控制与清理") {
                                PlatformSwitchRow(
                                    title = "仅 Wi-Fi 下载",
                                    checked = settings.wifiOnlyDownload,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(wifiOnlyDownload = enabled) }
                                    },
                                    icon = Icons.Rounded.Wifi,
                                    iconTileColor = TileBlue
                                )
                                PlatformSwitchRow(
                                    title = "失败自动重试",
                                    summary = "网络波动导致中断时自动重新调度",
                                    checked = settings.autoRetryFailed,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(autoRetryFailed = enabled) }
                                    },
                                    icon = Icons.Rounded.Replay,
                                    iconTileColor = TileGreen
                                )
                                PlatformSwitchRow(
                                    title = "已下载本地去重提醒",
                                    summary = "解析弹窗标记已完成的同 ID 作品，避免重复保存",
                                    checked = settings.skipDuplicateDownloads,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(skipDuplicateDownloads = enabled) }
                                    },
                                    icon = Icons.Rounded.CheckCircleOutline,
                                    iconTileColor = TileGreen
                                )
                                PlatformSwitchRow(
                                    title = "B站默认附带下载 XML 弹幕",
                                    summary = "下载 B站视频时同步保存弹幕至 Downloads/${AppBrand.STORAGE_FOLDER}",
                                    checked = settings.downloadDanmakuByDefault,
                                    onCheckedChange = { enabled ->
                                        settingsStore.update { it.copy(downloadDanmakuByDefault = enabled) }
                                    },
                                    icon = Icons.Rounded.Movie,
                                    iconTileColor = TileOrange
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val speedOptions = listOf(0, 4096, 16384, 40960)
                                    val speedLabels = listOf("不限速", "512 KB/s", "2 MB/s", "5 MB/s")
                                    DualText(
                                        text = "单任务下载限速",
                                        fontSizeSp = 12,
                                        secondary = true,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    PlatformSegmentedTabs(
                                        items = speedLabels,
                                        selectedIndex = speedOptions.indexOf(settings.speedLimitKbps).coerceAtLeast(0),
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(speedLimitKbps = speedOptions[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                DualDivider()
                                PlatformGroupedRow(
                                    title = "清理已完成下载记录",
                                    icon = Icons.Rounded.CleaningServices,
                                    iconTileColor = TileOrange,
                                    chevron = false,
                                    onClick = {
                                        downloadScheduler.clearFinished()
                                        toast("已清理完成记录")
                                    }
                                )
                            }
                        }

                        item(key = "storage-notifications") {
                            PlatformGroupedSection(
                                header = "下载通知与完成反馈",
                                footer = "点击系统通知可直接跳转下载队列；选择自动清理将在完成后自动收起"
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DualText(
                                        text = "通知样式（${settings.notificationStyle.desc}）",
                                        fontSizeSp = 12,
                                        secondary = true,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    PlatformSegmentedTabs(
                                        items = NotificationStyleMode.entries.map { it.displayName },
                                        selectedIndex = NotificationStyleMode.entries.indexOf(settings.notificationStyle),
                                        onSelected = { idx ->
                                            settingsStore.update {
                                                it.copy(notificationStyle = NotificationStyleMode.entries[idx])
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                DualDivider()
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DualText(
                                        text = "完成后自动清理通知",
                                        fontSizeSp = 12,
                                        secondary = true,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    val clearIdx = NotificationClearOptions.indexOf(settings.autoClearNotificationMinutes)
                                        .let { if (it >= 0) it else 0 }
                                    PlatformSegmentedTabs(
                                        items = NotificationClearOptions.map { if (it == 0) "不清理" else "${it}分钟" },
                                        selectedIndex = clearIdx,
                                        onSelected = { idx ->
                                            settingsStore.update {
                                                it.copy(autoClearNotificationMinutes = NotificationClearOptions[idx])
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    SettingsCategory.ACCOUNTS -> {
                        item(key = "accounts-list") {
                            PlatformGroupedSection(
                                header = "需要或支持登录授权的平台",
                                footer = "其余 13 个站点（微信公众号 / AcFun / YouTube / X / TikTok / Vimeo / Dailymotion / Reddit 等）默认支持免登录直连解析。"
                            ) {
                                PlatformType.entries.filter { it.supportsAccountLogin }.forEach { platform ->
                                    val session = sessions[platform]
                                    val valid = session?.isValid == true
                                    val summary = if (session != null && session.isValid) {
                                        session.accountName ?: session.accountId ?: "已保存"
                                    } else {
                                        "未配置"
                                    }
                                    DualArrowRow(
                                        title = platform.displayName,
                                        summary = summary,
                                        icon = if (valid) Icons.Rounded.CheckCircleOutline else Icons.Rounded.Key,
                                        iconTileColor = platform.accentColor(),
                                        trailingBadge = if (valid) "已登录" else "登录",
                                        trailingPositive = valid,
                                        onClick = {
                                            lastSheetPlatform = platform
                                            activeLoginPlatform = platform
                                        }
                                    )
                                }
                            }
                        }

                        if (sessions.isNotEmpty()) {
                            item(key = "accounts-clear-all") {
                                PlatformGroupedSection {
                                    PlatformGroupedRow(
                                        title = "清除全部登录态",
                                        icon = Icons.Rounded.DeleteOutline,
                                        iconTileColor = Color(0xFFFF3B30),
                                        chevron = false,
                                        onClick = {
                                            PlatformType.entries.forEach { cookieStore.clearSession(it) }
                                            cleanWebCookies()
                                            toast("已清除全部 Cookie")
                                        }
                                    )
                                }
                            }
                        }
                    }

                    SettingsCategory.ABOUT -> {
                        item(key = "about-hero") {
                            val accent = platformAccentColor()
                            PlatformGroupedSection {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        com.mediagrab.ui.components.BrandAppIcon(
                                            size = 52.dp,
                                            cornerRadius = 14.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                DualText(text = AppBrand.DISPLAY_NAME, fontSizeSp = 20, bold = true)
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(accent.copy(alpha = 0.14f))
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    DualText(
                                                        text = "${AppBrand.VERSION_TAG} · Build ${AppBrand.VERSION_CODE}",
                                                        fontSizeSp = 11,
                                                        bold = true,
                                                        accent = true
                                                    )
                                                }
                                            }
                                            DualText(
                                                text = "21 平台无水印媒体解析与智能工作台",
                                                fontSizeSp = 12,
                                                secondary = true
                                            )
                                        }
                                    }
                                    @OptIn(ExperimentalLayoutApi::class)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("${PlatformType.entries.size} 大内容平台", "HyperOS / ColorOS 17 / MD3", "HLS & Media3", "AI 提纯引擎", "Motion Prompt 动效").forEach { tag ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(accent.copy(alpha = 0.10f))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                DualText(text = tag, fontSizeSp = 11, bold = true, accent = true)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "about-repo-and-update") {
                            PlatformGroupedSection(header = "项目仓库与版本更新") {
                                DualArrowRow(
                                    title = "GitHub 开源仓库",
                                    summary = AppBrand.GITHUB_URL,
                                    icon = Icons.Rounded.Code,
                                    iconTileColor = TileIndigo,
                                    trailingBadge = "GitHub",
                                    onClick = {
                                        if (!openExternalUrl(AppBrand.GITHUB_URL)) {
                                            writeClipboard(AppBrand.GITHUB_URL)
                                            toast("已复制仓库地址：${AppBrand.GITHUB_URL}")
                                        }
                                    }
                                )
                                DualDivider()
                                val updateSummary = when (val r = updateCheckResult) {
                                    is UpdateCheckResult.UpdateAvailable -> "发现新版本 ${r.release.tagName}（当前 ${AppBrand.VERSION_TAG}）"
                                    is UpdateCheckResult.UpToDate -> "当前已为最新版本 ${AppBrand.VERSION_TAG}"
                                    is UpdateCheckResult.Failed -> "检查失败：${r.message}"
                                    null -> if (isCheckingUpdate) "正在连接 GitHub Releases…" else "当前 ${AppBrand.VERSION_TAG} · 点击从 GitHub 检查更新"
                                }
                                val updateBadge = when (val r = updateCheckResult) {
                                    is UpdateCheckResult.UpdateAvailable -> r.release.tagName
                                    is UpdateCheckResult.UpToDate -> "已是最新"
                                    is UpdateCheckResult.Failed -> "重试"
                                    null -> if (isCheckingUpdate) "检查中" else "检查"
                                }
                                DualArrowRow(
                                    title = "检查更新",
                                    summary = updateSummary,
                                    icon = Icons.Rounded.SystemUpdate,
                                    iconTileColor = TileGreen,
                                    trailingBadge = updateBadge,
                                    trailingPositive = updateCheckResult is UpdateCheckResult.UpdateAvailable || updateCheckResult is UpdateCheckResult.UpToDate,
                                    onClick = {
                                        if (isCheckingUpdate) return@DualArrowRow
                                        scope.launch {
                                            isCheckingUpdate = true
                                            val result = GitHubUpdateChecker.checkLatestRelease(aiClient)
                                            updateCheckResult = result
                                            isCheckingUpdate = false
                                            showUpdateSheet = true
                                        }
                                    }
                                )
                            }
                        }

                        item(key = "about-oobe") {
                            PlatformGroupedSection(header = "引导与快速配置") {
                                DualArrowRow(
                                    title = "重温 OOBE 新手引导",
                                    summary = "重新进入 3 步向导：界面风格、B站/抖音/快手/小红书账号一键配置",
                                    icon = Icons.Rounded.Replay,
                                    iconTileColor = TileBlue,
                                    trailingBadge = "向导",
                                    onClick = {
                                        settingsStore.update { it.copy(hasCompletedOobe = false) }
                                    }
                                )
                            }
                        }

                        item(key = "about-timeout") {
                            PlatformGroupedSection(header = "请求超时时长") {
                                val currentIdx = TimeoutOptions.indexOf(settings.requestTimeoutSec)
                                    .let { if (it >= 0) it else 1 }
                                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    PlatformSegmentedTabs(
                                        items = TimeoutOptions.map { "${it} 秒" },
                                        selectedIndex = currentIdx,
                                        onSelected = { idx ->
                                            settingsStore.update { it.copy(requestTimeoutSec = TimeoutOptions[idx]) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        item(key = "about-info") {
                            PlatformGroupedSection(header = "应用与诊断") {
                                PlatformGroupedRow(
                                    title = "清理内置 WebView 缓存",
                                    icon = Icons.Rounded.CleaningServices,
                                    iconTileColor = TileOrange,
                                    chevron = false,
                                    onClick = {
                                        cleanWebCookies()
                                        toast("已清理 WebView Cookie 缓存")
                                    }
                                )
                                PlatformGroupedRow(
                                    title = "当前版本",
                                    value = "${AppBrand.VERSION_TAG} (${AppBrand.VERSION_CODE})",
                                    icon = Icons.Rounded.Info,
                                    iconTileColor = TileBlue,
                                    chevron = false
                                )
                                PlatformGroupedRow(
                                    title = "支持平台 (${PlatformType.entries.size} 个)",
                                    value = "B站 · 抖音 · 公众号 · AcFun · X · YouTube 等",
                                    icon = Icons.Rounded.VideoLibrary,
                                    iconTileColor = TilePurple,
                                    chevron = false
                                )
                                PlatformGroupedRow(
                                    title = "保存目录",
                                    value = "Movies/${AppBrand.STORAGE_FOLDER}",
                                    icon = Icons.Rounded.Folder,
                                    iconTileColor = TileGreen,
                                    chevron = false
                                )
                                PlatformGroupedRow(
                                    title = "混流引擎",
                                    value = "Media3 + HLS 封装",
                                    icon = Icons.Rounded.Movie,
                                    iconTileColor = TileOrange,
                                    chevron = false
                                )
                            }
                        }

                        item(key = "about-opensource") {
                            PlatformGroupedSection(
                                header = "开源项目与设计致谢",
                                footer = "${AppBrand.DISPLAY_NAME} 基于 Kotlin Multiplatform & Compose 构建，感谢上述开源社区项目提供的组件、架构与视觉灵感"
                            ) {
                                val ossItems = listOf(
                                    Triple("Miuix", "0.9.4 · HyperOS 2 风格与实时材质模糊", "UI 框架"),
                                    Triple("COUI (ColorOS 17)", "2.1.0 · 悬浮胶囊底栏与偏好分组卡片", "UI 框架"),
                                    Triple("Mochi", "0.3.0 · 液态玻璃折射材质与跨平台样式桥", "材质与取色"),
                                    Triple("MaterialKolor & Material 3", "动态 Monet 种子色推导与 Tonal 调色板", "色彩系统"),
                                    Triple("Ktor & OkHttp", "跨平台异步 HTTP 客户端与分段流式下载", "网络引擎"),
                                    Triple("AndroidX Media3", "DASH 音画无损混流与 HLS TS 重封装", "媒体引擎"),
                                    Triple("QRose", "Multiplatform 矢量二维码绘制库", "登录辅助"),
                                    Triple("NexioSchedule / OShin / yt-dlp", "OOBE 向导动效、交互架构与提取模式参考", "设计参考")
                                )
                                ossItems.forEachIndexed { idx, (name, desc, tag) ->
                                    PlatformGroupedRow(
                                        title = name,
                                        subtitle = desc,
                                        statusBadge = tag,
                                        icon = Icons.Rounded.AutoAwesome,
                                        iconTileColor = when (idx % 4) {
                                            0 -> TileIndigo
                                            1 -> TileBlue
                                            2 -> TilePurple
                                            else -> TileGreen
                                        },
                                        chevron = false
                                    )
                                    if (idx < ossItems.lastIndex) {
                                        DualDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val sheetPlatform = activeLoginPlatform ?: lastSheetPlatform
    if (sheetPlatform != null) {
        PlatformLoginModalSheet(
            visible = activeLoginPlatform != null,
            platform = sheetPlatform,
            sessions = sessions,
            cookieStore = cookieStore,
            biliAuth = biliAuth,
            ksAuth = ksAuth,
            dyAuth = dyAuth,
            xhsAuth = xhsAuth,
            onDismiss = { activeLoginPlatform = null },
            onLoggedIn = {
                activeLoginPlatform = null
                toast("${sheetPlatform.displayName} 已登录")
            },
            onLoggedOut = {
                cleanWebCookies()
                toast("已退出 ${sheetPlatform.displayName}")
            }
        )
    }

    PlatformModalSheet(
        visible = showUpdateSheet && updateCheckResult != null,
        title = "版本更新检查",
        onDismiss = { showUpdateSheet = false }
    ) {
        val result = updateCheckResult
        val accent = platformAccentColor()
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    PlatformGroupedSection {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DualText(
                                text = "发现新版本 ${result.release.tagName}",
                                fontSizeSp = 16,
                                bold = true,
                                accent = true
                            )
                            DualText(
                                text = "${result.release.releaseTitle}" +
                                    if (result.release.publishedAt.isNotBlank()) " · ${result.release.publishedAt}" else "",
                                fontSizeSp = 12,
                                secondary = true
                            )
                            if (result.release.body.isNotBlank()) {
                                DualDivider()
                                DualText(
                                    text = result.release.body.take(400),
                                    fontSizeSp = 12,
                                    secondary = true
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val downloadUrl = result.release.apkDownloadUrl ?: result.release.htmlUrl
                        PlatformActionButton(
                            text = if (result.release.apkDownloadUrl != null) "下载新版 APK" else "前往 Release",
                            variant = ActionButtonVariant.Filled,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showUpdateSheet = false
                                if (!openExternalUrl(downloadUrl)) {
                                    writeClipboard(downloadUrl)
                                    toast("已复制更新链接")
                                }
                            }
                        )
                        PlatformActionButton(
                            text = "打开 GitHub",
                            variant = ActionButtonVariant.Outlined,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showUpdateSheet = false
                                openExternalUrl(result.release.htmlUrl)
                            }
                        )
                    }
                }

                is UpdateCheckResult.UpToDate -> {
                    PlatformGroupedSection {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DualText(
                                text = "当前已是最新版本 ${AppBrand.VERSION_TAG}",
                                fontSizeSp = 15,
                                bold = true,
                                accent = true
                            )
                            DualText(
                                text = result.release?.let {
                                    "GitHub 最新发行版：${it.tagName}" +
                                        if (it.publishedAt.isNotBlank()) " (${it.publishedAt})" else ""
                                } ?: "仓库地址：${AppBrand.GITHUB_URL}",
                                fontSizeSp = 12,
                                secondary = true
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlatformActionButton(
                            text = "访问 GitHub Releases",
                            variant = ActionButtonVariant.Tonal,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showUpdateSheet = false
                                if (!openExternalUrl(result.release?.htmlUrl ?: AppBrand.GITHUB_RELEASES_URL)) {
                                    writeClipboard(AppBrand.GITHUB_RELEASES_URL)
                                    toast("已复制 Releases 地址")
                                }
                            }
                        )
                        PlatformActionButton(
                            text = "关闭",
                            variant = ActionButtonVariant.Outlined,
                            modifier = Modifier.weight(1f),
                            onClick = { showUpdateSheet = false }
                        )
                    }
                }

                is UpdateCheckResult.Failed -> {
                    KsuWarningCard(
                        message = "无法获取 GitHub 更新信息：${result.message}",
                        level = WarningLevel.Error
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlatformActionButton(
                            text = "浏览器打开仓库",
                            variant = ActionButtonVariant.Filled,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showUpdateSheet = false
                                openExternalUrl(AppBrand.GITHUB_RELEASES_URL)
                            }
                        )
                        PlatformActionButton(
                            text = "关闭",
                            variant = ActionButtonVariant.Outlined,
                            modifier = Modifier.weight(1f),
                            onClick = { showUpdateSheet = false }
                        )
                    }
                }

                null -> Unit
            }
        }
    }

    PlatformModalSheet(
        visible = showPaletteStyleSheet,
        title = "选择 Monet 调色板风格",
        onDismiss = { showPaletteStyleSheet = false }
    ) {
        PlatformGroupedSection {
            AppPaletteStyle.entries.forEachIndexed { idx, style ->
                val selected = settings.paletteStyle == style
                PlatformGroupedRow(
                    title = style.displayName,
                    subtitle = style.desc,
                    statusBadge = if (selected) "当前" else null,
                    icon = if (selected) Icons.Rounded.Check else Icons.Rounded.ColorLens,
                    iconTileColor = if (selected) TileIndigo else TileGray,
                    chevron = false,
                    onClick = {
                        settingsStore.update {
                            it.copy(
                                enableMonet = true,
                                paletteStyle = style
                            )
                        }
                        showPaletteStyleSheet = false
                    }
                )
                if (idx < AppPaletteStyle.entries.lastIndex) {
                    DualDivider()
                }
            }
        }
    }

    PlatformModalSheet(
        visible = showColorSpecSheet,
        title = "选择 Monet 色彩规范",
        onDismiss = { showColorSpecSheet = false }
    ) {
        PlatformGroupedSection {
            AppColorSpec.entries.forEachIndexed { idx, spec ->
                val selected = settings.colorSpec == spec
                PlatformGroupedRow(
                    title = spec.displayName,
                    subtitle = spec.desc,
                    statusBadge = if (selected) "当前" else null,
                    icon = if (selected) Icons.Rounded.Check else Icons.Rounded.Palette,
                    iconTileColor = if (selected) TilePurple else TileGray,
                    chevron = false,
                    onClick = {
                        settingsStore.update {
                            it.copy(
                                enableMonet = true,
                                colorSpec = spec
                            )
                        }
                        showColorSpecSheet = false
                    }
                )
                if (idx < AppColorSpec.entries.lastIndex) {
                    DualDivider()
                }
            }
        }
    }

    val profilePlatform = editingProfilePlatform
    PlatformModalSheet(
        visible = profilePlatform != null,
        title = if (profilePlatform != null) "${profilePlatform.displayName} 预设规则" else "",
        onDismiss = { editingProfilePlatform = null }
    ) {
        if (profilePlatform != null) {
            val profile = settings.effectiveProfileFor(profilePlatform)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlatformGroupedSection(header = "首选清晰度覆盖") {
                    val qualityItems = listOf("跟随全局") + PreferredQuality.entries.map { it.displayName }
                    val qIdx = profile.preferredQuality?.let { PreferredQuality.entries.indexOf(it) + 1 } ?: 0
                    Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        PlatformSegmentedTabs(
                            items = qualityItems,
                            selectedIndex = qIdx,
                            onSelected = { idx ->
                                val nextQ = if (idx == 0) null else PreferredQuality.entries[idx - 1]
                                settingsStore.update { cur ->
                                    val updated = cur.effectiveProfileFor(profilePlatform).copy(preferredQuality = nextQ)
                                    cur.copy(platformProfiles = cur.platformProfiles + (profilePlatform to updated))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                PlatformGroupedSection(header = "命名格式覆盖") {
                    val nameItems = listOf("跟随全局") + FilenameFormat.entries.map { it.displayName }
                    val nIdx = profile.customFilenameFormat?.let { FilenameFormat.entries.indexOf(it) + 1 } ?: 0
                    Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        PlatformSegmentedTabs(
                            items = nameItems,
                            selectedIndex = nIdx,
                            onSelected = { idx ->
                                val nextF = if (idx == 0) null else FilenameFormat.entries[idx - 1]
                                settingsStore.update { cur ->
                                    val updated = cur.effectiveProfileFor(profilePlatform).copy(customFilenameFormat = nextF)
                                    cur.copy(platformProfiles = cur.platformProfiles + (profilePlatform to updated))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                PlatformGroupedSection(header = "扩展输出动作") {
                    PlatformSwitchRow(
                        title = "同时保存高清封面图",
                        summary = "下载完成时同步存入 Pictures/${AppBrand.STORAGE_FOLDER}",
                        checked = profile.saveCoverImage,
                        onCheckedChange = { enabled ->
                            settingsStore.update { cur ->
                                val updated = cur.effectiveProfileFor(profilePlatform).copy(saveCoverImage = enabled)
                                cur.copy(platformProfiles = cur.platformProfiles + (profilePlatform to updated))
                            }
                        },
                        icon = Icons.Rounded.AutoAwesome,
                        iconTileColor = TilePurple
                    )
                    PlatformSwitchRow(
                        title = "Media3 自动混流音视频",
                        summary = "关闭则仅保留纯视频轨（如 B站 DASH 分离流）",
                        checked = profile.autoMuxAudio,
                        onCheckedChange = { enabled ->
                            settingsStore.update { cur ->
                                val updated = cur.effectiveProfileFor(profilePlatform).copy(autoMuxAudio = enabled)
                                cur.copy(platformProfiles = cur.platformProfiles + (profilePlatform to updated))
                            }
                        },
                        icon = Icons.Rounded.Movie,
                        iconTileColor = TileBlue
                    )
                    PlatformGroupedRow(
                        title = "恢复为全局默认",
                        icon = Icons.Rounded.Restore,
                        iconTileColor = TileOrange,
                        chevron = false,
                        onClick = {
                            settingsStore.update { cur ->
                                cur.copy(platformProfiles = cur.platformProfiles - profilePlatform)
                            }
                            toast("已重置 ${profilePlatform.displayName} 规则")
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PlatformLoginModalSheet(
    visible: Boolean,
    platform: PlatformType,
    sessions: Map<PlatformType, PlatformSession>,
    cookieStore: CookieStore,
    biliAuth: BilibiliAuthClient,
    ksAuth: KuaishouAuthClient,
    dyAuth: DouyinAuthClient,
    xhsAuth: XiaohongshuAuthClient,
    onDismiss: () -> Unit,
    onLoggedIn: () -> Unit,
    onLoggedOut: () -> Unit
) {
    PlatformModalSheet(
        visible = visible,
        title = "${platform.displayName} 登录",
        onDismiss = onDismiss
    ) {
        sessions[platform]?.let { existing ->
            SessionClearRow(platform, existing) {
                cookieStore.clearSession(platform)
                onLoggedOut()
            }
        }
        UnifiedPlatformLoginPanel(
            platform = platform,
            biliAuth = biliAuth,
            ksAuth = ksAuth,
            dyAuth = dyAuth,
            xhsAuth = xhsAuth,
            onSessionObtained = { session ->
                cookieStore.saveSession(session)
                onLoggedIn()
            }
        )
    }
}

@Composable
private fun SessionClearRow(
    platform: PlatformType,
    session: PlatformSession,
    onClear: () -> Unit
) {
    PlatformGroupedSection(modifier = Modifier.padding(bottom = 6.dp)) {
        DualArrowRow(
            title = session.accountName ?: session.accountId ?: platform.displayName,
            summary = "退出并清除 Cookie",
            icon = Icons.Rounded.DeleteOutline,
            iconTileColor = Color(0xFFFF3B30),
            onClick = onClear
        )
    }
}

@Composable
private fun UnifiedPlatformLoginPanel(
    platform: PlatformType,
    biliAuth: BilibiliAuthClient,
    ksAuth: KuaishouAuthClient,
    dyAuth: DouyinAuthClient,
    xhsAuth: XiaohongshuAuthClient,
    onSessionObtained: (PlatformSession) -> Unit
) {
    var modeTab by remember(platform) { mutableIntStateOf(0) }
    val density = LocalDensity.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlatformSegmentedTabs(
            items = listOf("扫码登录", "短信验证", "导入 Cookie"),
            selectedIndex = modeTab,
            onSelected = { modeTab = it },
            modifier = Modifier.fillMaxWidth()
        )

        AnimatedContent(
            targetState = modeTab,
            transitionSpec = { MotionPromptSpecs.tabContentTransform(density) },
            label = "login-mode-tab"
        ) { tab ->
            when (tab) {
                0 -> UnifiedQrLoginSection(
                    platform = platform,
                    biliAuth = biliAuth,
                    ksAuth = ksAuth,
                    dyAuth = dyAuth,
                    xhsAuth = xhsAuth,
                    onSessionObtained = onSessionObtained
                )
                1 -> UnifiedSmsLoginSection(
                    platform = platform,
                    biliAuth = biliAuth,
                    ksAuth = ksAuth,
                    dyAuth = dyAuth,
                    xhsAuth = xhsAuth,
                    onSessionObtained = onSessionObtained
                )
                else -> UnifiedCookieImportSection(
                    platform = platform,
                    biliAuth = biliAuth,
                    ksAuth = ksAuth,
                    dyAuth = dyAuth,
                    xhsAuth = xhsAuth,
                    onSessionObtained = onSessionObtained
                )
            }
        }
    }
}

private data class PlatformAuthDialogMeta(
    val title: String,
    val url: String,
    val cookieDomain: String,
    val requiredKeys: Set<String>,
    val mobileViewport: Boolean
)

@Composable
private fun rememberAuthDialogMeta(
    platform: PlatformType,
    biliAuth: BilibiliAuthClient,
    ksAuth: KuaishouAuthClient,
    dyAuth: DouyinAuthClient,
    xhsAuth: XiaohongshuAuthClient
): PlatformAuthDialogMeta = remember(platform) {
    when (platform) {
        PlatformType.BILIBILI -> PlatformAuthDialogMeta(
            title = "Bilibili 安全验证 / 登录",
            url = biliAuth.officialLoginUrl,
            cookieDomain = "https://www.bilibili.com",
            requiredKeys = biliAuth.requiredLoginCookieKeys,
            mobileViewport = true
        )
        PlatformType.KUAISHOU -> PlatformAuthDialogMeta(
            title = "快手滑块 / 账号验证",
            url = ksAuth.officialLoginUrl,
            cookieDomain = "https://www.kuaishou.com",
            requiredKeys = ksAuth.requiredLoginCookieKeys,
            mobileViewport = false
        )
        PlatformType.DOUYIN -> PlatformAuthDialogMeta(
            title = "抖音滑块 / SSO 验证",
            url = dyAuth.officialLoginUrl,
            cookieDomain = "https://www.douyin.com",
            requiredKeys = dyAuth.requiredLoginCookieKeys,
            mobileViewport = false
        )
        PlatformType.XIAOHONGSHU -> PlatformAuthDialogMeta(
            title = "小红书安全验证 / 登录",
            url = xhsAuth.officialLoginUrl,
            cookieDomain = "https://www.xiaohongshu.com",
            requiredKeys = xhsAuth.requiredLoginCookieKeys,
            mobileViewport = false
        )
        PlatformType.IQIYI -> PlatformAuthDialogMeta(
            title = "爱奇艺安全验证 / 登录",
            url = "https://www.iqiyi.com/",
            cookieDomain = "https://www.iqiyi.com",
            requiredKeys = setOf("P00001"),
            mobileViewport = false
        )
        PlatformType.YOUKU -> PlatformAuthDialogMeta(
            title = "优酷安全验证 / 登录",
            url = "https://www.youku.com/",
            cookieDomain = "https://www.youku.com",
            requiredKeys = setOf("P_pck_rm", "_nk_"),
            mobileViewport = false
        )
        PlatformType.TENCENT_VIDEO -> PlatformAuthDialogMeta(
            title = "腾讯视频安全验证 / 登录",
            url = "https://v.qq.com/",
            cookieDomain = "https://v.qq.com",
            requiredKeys = setOf("vqq_vusession", "p_skey"),
            mobileViewport = false
        )
        PlatformType.HONGGUO -> PlatformAuthDialogMeta(
            title = "红果短剧安全验证 / 登录",
            url = "https://www.novelquickapp.com/",
            cookieDomain = "https://www.novelquickapp.com",
            requiredKeys = setOf("sessionid", "sessionid_ss", "sid_tt"),
            mobileViewport = false
        )
        else -> PlatformAuthDialogMeta(
            title = "${platform.displayName} 网页验证",
            url = "https://www.google.com/",
            cookieDomain = "https://www.google.com",
            requiredKeys = emptySet(),
            mobileViewport = false
        )
    }
}

@Composable
private fun UnifiedQrLoginSection(
    platform: PlatformType,
    biliAuth: BilibiliAuthClient,
    ksAuth: KuaishouAuthClient,
    dyAuth: DouyinAuthClient,
    xhsAuth: XiaohongshuAuthClient,
    onSessionObtained: (PlatformSession) -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings = LocalAppSettings.current
    val longClient = remember { HttpClientFactory.create() }
    val longAuth = remember(longClient) { LongVideoAuthClient(longClient) }
    DisposableEffect(longClient) {
        onDispose { longClient.close() }
    }
    var qrUrlData by remember(platform) { mutableStateOf<String?>(null) }
    var ksQrChallenge by remember(platform) { mutableStateOf<KuaishouQrChallenge?>(null) }
    var biliQrChallenge by remember(platform) { mutableStateOf<BilibiliQrChallenge?>(null) }
    var dyQrChallenge by remember(platform) { mutableStateOf<DouyinQrChallenge?>(null) }
    var xhsQrChallenge by remember(platform) { mutableStateOf<XiaohongshuQrChallenge?>(null) }
    var iqiyiQrChallenge by remember(platform) { mutableStateOf<IqiyiQrChallenge?>(null) }
    var youkuQrChallenge by remember(platform) { mutableStateOf<YoukuQrChallenge?>(null) }
    var tencentQrChallenge by remember(platform) { mutableStateOf<TencentQrChallenge?>(null) }
    var hongguoQrChallenge by remember(platform) { mutableStateOf<HongguoQrChallenge?>(null) }
    var qrBitmap by remember(platform) { mutableStateOf<ImageBitmap?>(null) }
    var statusText by remember(platform) { mutableStateOf("点击生成二维码，或打开安全验证窗口") }
    var isLoading by remember(platform) { mutableStateOf(false) }
    var isPolling by remember(platform) { mutableStateOf(false) }
    var showVerifyDialog by remember(platform) { mutableStateOf(false) }
    var pollNonce by remember(platform) { mutableIntStateOf(0) }

    val authMeta = rememberAuthDialogMeta(platform, biliAuth, ksAuth, dyAuth, xhsAuth)

    LaunchedEffect(platform, pollNonce) {
        if (pollNonce == 0) return@LaunchedEffect
        isPolling = true
        while (isPolling) {
            delay(2500)
            val status: QrPollStatus = when (platform) {
                PlatformType.BILIBILI -> biliQrChallenge?.let { biliAuth.pollQrStatus(it.qrcodeKey) } ?: QrPollStatus.Expired
                PlatformType.KUAISHOU -> ksQrChallenge?.let { ksAuth.pollQrStatus(it) } ?: QrPollStatus.Expired
                PlatformType.DOUYIN -> dyQrChallenge?.let { dyAuth.pollQrStatus(it) } ?: QrPollStatus.Expired
                PlatformType.XIAOHONGSHU -> xhsQrChallenge?.let { xhsAuth.pollQrStatus(it) } ?: QrPollStatus.Expired
                PlatformType.IQIYI -> iqiyiQrChallenge?.let { longAuth.pollIqiyiQrStatus(it) } ?: QrPollStatus.Expired
                PlatformType.YOUKU -> youkuQrChallenge?.let { longAuth.pollYoukuQrStatus(it) } ?: QrPollStatus.Expired
                PlatformType.TENCENT_VIDEO -> tencentQrChallenge?.let { longAuth.pollTencentQrStatus(it) } ?: QrPollStatus.Expired
                PlatformType.HONGGUO -> hongguoQrChallenge?.let { longAuth.pollHongguoQrStatus(it) } ?: QrPollStatus.Expired
                else -> QrPollStatus.Expired
            }
            when (status) {
                QrPollStatus.WaitingScan -> statusText = "等待手机扫码"
                QrPollStatus.ScannedWaitingConfirm -> statusText = "已扫码，请在手机端确认"
                QrPollStatus.Expired -> {
                    statusText = "二维码已过期"
                    isPolling = false
                }
                is QrPollStatus.Success -> {
                    isPolling = false
                    onSessionObtained(status.session)
                }
                is QrPollStatus.Error -> {
                    statusText = status.message
                    isPolling = false
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { isPolling = false }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = qrUrlData != null || qrBitmap != null,
            enter = MotionPromptSpecs.scaleEnter(),
            exit = MotionPromptSpecs.scaleExit()
        ) {
            Box(
                modifier = Modifier
                    .size(188.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                val url = qrUrlData
                val bmp = qrBitmap
                if (url != null) {
                    Image(
                        painter = rememberQrCodePainter(data = url),
                        contentDescription = "${platform.displayName} 二维码",
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "${platform.displayName} 二维码",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        DualText(text = statusText, fontSizeSp = 13, accent = true)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlatformActionButton(
                text = if (qrUrlData == null && qrBitmap == null) "生成二维码" else "刷新二维码",
                enabled = !isLoading,
                variant = ActionButtonVariant.Filled,
                modifier = Modifier
                    .weight(1f)
                    .motionPressScale(enabled = settings.enableRichAnimations),
                onClick = {
                    scope.launch {
                        isLoading = true
                        isPolling = false
                        qrUrlData = null
                        qrBitmap = null
                        when (platform) {
                            PlatformType.BILIBILI -> biliAuth.generateQrCode()
                                .onSuccess { ch ->
                                    biliQrChallenge = ch
                                    qrUrlData = ch.qrUrl
                                    statusText = "请使用 B站 App 扫码"
                                    pollNonce++
                                }
                                .onFailure { statusText = it.message ?: "获取失败" }

                            PlatformType.KUAISHOU -> ksAuth.generateQrCode()
                                .onSuccess { ch ->
                                    ksQrChallenge = ch
                                    qrBitmap = decodeBase64ImageBitmap(ch.imageDataBase64)
                                    statusText = "请使用快手 App 扫码"
                                    pollNonce++
                                }
                                .onFailure { statusText = it.message ?: "获取失败" }

                            PlatformType.DOUYIN -> dyAuth.generateQrCode()
                                .onSuccess { ch ->
                                    dyQrChallenge = ch
                                    qrUrlData = ch.qrcodeIndexUrl
                                    statusText = "请使用抖音 App 扫码"
                                    pollNonce++
                                }
                                .onFailure {
                                    statusText = "需要触发网页安全签名，已打开验证窗口"
                                    showVerifyDialog = true
                                }

                            PlatformType.XIAOHONGSHU -> xhsAuth.generateQrCode()
                                .onSuccess { ch ->
                                    xhsQrChallenge = ch
                                    qrUrlData = ch.url
                                    statusText = "请使用小红书 App 扫码"
                                    pollNonce++
                                }
                                .onFailure {
                                    statusText = "需要官方登录确认，已打开验证窗口"
                                    showVerifyDialog = true
                                }

                            PlatformType.IQIYI -> longAuth.generateIqiyiQrCode()
                                .onSuccess { ch ->
                                    iqiyiQrChallenge = ch
                                    qrUrlData = ch.qrUrl
                                    statusText = "请使用爱奇艺 App 扫码"
                                    pollNonce++
                                }
                                .onFailure { err ->
                                    statusText = err.message ?: "爱奇艺二维码获取失败，可切换安全登录窗"
                                }

                            PlatformType.YOUKU -> longAuth.generateYoukuQrCode()
                                .onSuccess { ch ->
                                    youkuQrChallenge = ch
                                    qrBitmap = decodeImageBytes(ch.imageBytes)
                                    statusText = "请使用优酷 / 淘宝 App 扫码"
                                    pollNonce++
                                }
                                .onFailure { err ->
                                    statusText = err.message ?: "优酷二维码获取失败，可切换安全登录窗"
                                }

                            PlatformType.TENCENT_VIDEO -> longAuth.generateTencentQrCode()
                                .onSuccess { ch ->
                                    tencentQrChallenge = ch
                                    qrBitmap = decodeImageBytes(ch.imageBytes)
                                    statusText = "请使用手机 QQ 扫码登录腾讯视频"
                                    pollNonce++
                                }
                                .onFailure { err ->
                                    statusText = err.message ?: "腾讯二维码获取失败，可切换安全登录窗"
                                }

                            PlatformType.HONGGUO -> longAuth.generateHongguoQrCode()
                                .onSuccess { ch ->
                                    hongguoQrChallenge = ch
                                    qrUrlData = ch.qrUrl
                                    statusText = "请使用抖音 / 红果扫码确认"
                                    pollNonce++
                                }
                                .onFailure { err ->
                                    statusText = err.message ?: "请通过安全登录窗登录红果账号"
                                }

                            else -> statusText = "${platform.displayName} 支持免登录直接解析，无需扫码"
                        }
                        isLoading = false
                    }
                }
            )

            PlatformActionButton(
                text = "安全登录窗",
                variant = ActionButtonVariant.Tonal,
                modifier = Modifier
                    .weight(1f)
                    .motionPressScale(enabled = settings.enableRichAnimations),
                onClick = { showVerifyDialog = true }
            )
        }
    }

    PlatformVerifyChallengeDialog(
        visible = showVerifyDialog,
        title = authMeta.title,
        url = authMeta.url,
        cookieDomain = authMeta.cookieDomain,
        requiredCookieKeys = authMeta.requiredKeys,
        onDismiss = { showVerifyDialog = false },
        mobileViewport = authMeta.mobileViewport,
        onCookiesCaptured = { cookies ->
            showVerifyDialog = false
            scope.launch {
                val res = when (platform) {
                    PlatformType.BILIBILI -> biliAuth.verifyCapturedCookies(cookies)
                    PlatformType.KUAISHOU -> ksAuth.buildSessionFromCookies(cookies)
                    PlatformType.DOUYIN -> dyAuth.buildSessionFromCookies(cookies)
                    PlatformType.XIAOHONGSHU -> xhsAuth.verifyCapturedSessionCookies(cookies)
                    PlatformType.IQIYI,
                    PlatformType.YOUKU,
                    PlatformType.TENCENT_VIDEO,
                    PlatformType.HONGGUO -> longAuth.verifyCapturedWebCookies(platform, cookies)
                    else -> buildGenericWebSession(platform, cookies)
                }
                res.onSuccess(onSessionObtained)
                    .onFailure { statusText = it.message ?: "登录态验证失败，请确认已完成账号登录" }
            }
        }
    )
}

@Composable
private fun UnifiedSmsLoginSection(
    platform: PlatformType,
    biliAuth: BilibiliAuthClient,
    ksAuth: KuaishouAuthClient,
    dyAuth: DouyinAuthClient,
    xhsAuth: XiaohongshuAuthClient,
    onSessionObtained: (PlatformSession) -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings = LocalAppSettings.current
    var phone by remember(platform) { mutableStateOf("") }
    var code by remember(platform) { mutableStateOf("") }
    var smsChallengeToken by remember(platform) { mutableStateOf("") }
    var cooldownSec by remember(platform) { mutableIntStateOf(0) }
    var statusText by remember(platform) { mutableStateOf<String?>(null) }
    var isSending by remember(platform) { mutableStateOf(false) }
    var isLoggingIn by remember(platform) { mutableStateOf(false) }
    var showVerifyDialog by remember(platform) { mutableStateOf(false) }
    var shakeKey by remember(platform) { mutableIntStateOf(0) }

    val authMeta = rememberAuthDialogMeta(platform, biliAuth, ksAuth, dyAuth, xhsAuth)

    LaunchedEffect(cooldownSec) {
        if (cooldownSec > 0) {
            delay(1000)
            cooldownSec--
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .motionErrorShake(triggerKey = shakeKey),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlatformInputField(
            value = phone,
            onValueChange = { phone = it.filter { ch -> ch.isDigit() }.take(15) },
            placeholder = "手机号 (+86)",
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformInputField(
                value = code,
                onValueChange = { code = it.filter { ch -> ch.isDigit() }.take(8) },
                placeholder = "短信验证码",
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            PlatformActionButton(
                text = if (cooldownSec > 0) "${cooldownSec}s" else "获取验证码",
                enabled = phone.length >= 6 && cooldownSec == 0 && !isSending,
                variant = ActionButtonVariant.Tonal,
                modifier = Modifier.motionPressScale(enabled = settings.enableRichAnimations),
                onClick = {
                    scope.launch {
                        isSending = true
                        statusText = null
                        val outcome = when (platform) {
                            PlatformType.BILIBILI -> biliAuth.sendSmsCode(phone)
                            PlatformType.KUAISHOU -> ksAuth.sendSmsCode(phone)
                            PlatformType.DOUYIN -> dyAuth.sendSmsCode(phone)
                            PlatformType.XIAOHONGSHU -> xhsAuth.sendSmsCode(phone)
                            PlatformType.IQIYI,
                            PlatformType.YOUKU,
                            PlatformType.TENCENT_VIDEO,
                            PlatformType.HONGGUO -> SmsSendOutcome.RequiresInteractiveVerify(
                                message = "请通过内置安全登录窗登录 ${platform.displayName}",
                                loginUrl = authMeta.url
                            )
                            else -> SmsSendOutcome.Failed("${platform.displayName} 支持免登录直连，无需短信登录")
                        }
                        when (outcome) {
                            is SmsSendOutcome.Sent -> {
                                smsChallengeToken = outcome.challengeToken
                                cooldownSec = 60
                                statusText = outcome.message
                            }
                            is SmsSendOutcome.RequiresInteractiveVerify -> {
                                statusText = outcome.message
                                showVerifyDialog = true
                            }
                            is SmsSendOutcome.Failed -> {
                                statusText = outcome.message
                                shakeKey++
                            }
                        }
                        isSending = false
                    }
                }
            )
        }

        statusText?.let { DualText(text = it, fontSizeSp = 12, accent = true) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlatformActionButton(
                text = "短信登录",
                enabled = phone.isNotBlank() && code.isNotBlank() && !isLoggingIn,
                variant = ActionButtonVariant.Filled,
                modifier = Modifier
                    .weight(1f)
                    .motionPressScale(enabled = settings.enableRichAnimations),
                onClick = {
                    scope.launch {
                        isLoggingIn = true
                        val result = when (platform) {
                            PlatformType.BILIBILI -> biliAuth.loginWithSms(phone, code, smsChallengeToken)
                            PlatformType.KUAISHOU -> ksAuth.loginWithSms(phone, code)
                            PlatformType.DOUYIN -> dyAuth.loginWithSms(phone, code)
                            PlatformType.XIAOHONGSHU -> xhsAuth.loginWithSms(phone, code)
                            PlatformType.IQIYI,
                            PlatformType.YOUKU,
                            PlatformType.TENCENT_VIDEO,
                            PlatformType.HONGGUO -> Result.failure(IllegalStateException("请使用安全登录窗完成登录"))
                            else -> Result.failure(IllegalStateException("${platform.displayName} 无需账号登录"))
                        }
                        result.onSuccess { session ->
                            onSessionObtained(session)
                        }.onFailure { err ->
                            statusText = err.message ?: "需要完成滑块安全验证"
                            shakeKey++
                            showVerifyDialog = true
                        }
                        isLoggingIn = false
                    }
                }
            )
            PlatformActionButton(
                text = "安全滑块验证",
                variant = ActionButtonVariant.Outlined,
                modifier = Modifier
                    .weight(1f)
                    .motionPressScale(enabled = settings.enableRichAnimations),
                onClick = { showVerifyDialog = true }
            )
        }
    }

    PlatformVerifyChallengeDialog(
        visible = showVerifyDialog,
        title = authMeta.title,
        url = authMeta.url,
        cookieDomain = authMeta.cookieDomain,
        requiredCookieKeys = authMeta.requiredKeys,
        onDismiss = { showVerifyDialog = false },
        mobileViewport = authMeta.mobileViewport,
        onCookiesCaptured = { cookies ->
            showVerifyDialog = false
            scope.launch {
                val res = when (platform) {
                    PlatformType.BILIBILI -> biliAuth.verifyCapturedCookies(cookies)
                    PlatformType.KUAISHOU -> ksAuth.buildSessionFromCookies(cookies)
                    PlatformType.DOUYIN -> dyAuth.buildSessionFromCookies(cookies)
                    PlatformType.XIAOHONGSHU -> xhsAuth.verifyCapturedSessionCookies(cookies)
                    PlatformType.IQIYI,
                    PlatformType.YOUKU,
                    PlatformType.TENCENT_VIDEO,
                    PlatformType.HONGGUO -> buildGenericWebSession(platform, cookies)
                    else -> buildGenericWebSession(platform, cookies)
                }
                res.onSuccess(onSessionObtained)
                    .onFailure {
                        statusText = it.message ?: "未检测到已登录账号态，请在网页确认登录成功"
                        shakeKey++
                    }
            }
        }
    )
}

@Composable
private fun UnifiedCookieImportSection(
    platform: PlatformType,
    biliAuth: BilibiliAuthClient,
    ksAuth: KuaishouAuthClient,
    dyAuth: DouyinAuthClient,
    xhsAuth: XiaohongshuAuthClient,
    onSessionObtained: (PlatformSession) -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings = LocalAppSettings.current
    val readClipboard = rememberClipboardReader()
    var rawCookie by remember(platform) { mutableStateOf("") }
    var statusText by remember(platform) { mutableStateOf<String?>(null) }
    var shakeKey by remember(platform) { mutableIntStateOf(0) }

    val hint = when (platform) {
        PlatformType.BILIBILI -> "Cookie (SESSDATA=...)"
        PlatformType.KUAISHOU -> "Cookie (passToken=...)"
        PlatformType.DOUYIN -> "Cookie (sessionid / ttwid)"
        PlatformType.XIAOHONGSHU -> "Cookie (web_session / a1)"
        PlatformType.IQIYI -> "Cookie (P00001 / P00003)"
        PlatformType.YOUKU -> "Cookie (P_pck_rm / cna)"
        PlatformType.TENCENT_VIDEO -> "Cookie (vqq_vusession / main_login)"
        PlatformType.HONGGUO -> "Cookie (sessionid / ttwid)"
        else -> "Cookie (可选导入 · 一般无需配置)"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .motionErrorShake(triggerKey = shakeKey),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlatformInputField(
            value = rawCookie,
            onValueChange = { rawCookie = it },
            placeholder = hint,
            singleLine = false,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlatformActionButton(
                text = "粘贴",
                variant = ActionButtonVariant.Outlined,
                modifier = Modifier
                    .weight(1f)
                    .motionPressScale(enabled = settings.enableRichAnimations),
                onClick = { readClipboard()?.let { rawCookie = it } }
            )
            PlatformActionButton(
                text = "验证保存",
                enabled = rawCookie.isNotBlank(),
                variant = ActionButtonVariant.Filled,
                modifier = Modifier
                    .weight(1f)
                    .motionPressScale(enabled = settings.enableRichAnimations),
                onClick = {
                    scope.launch {
                        statusText = "验证中..."
                        val result = when (platform) {
                            PlatformType.BILIBILI -> biliAuth.verifyCookie(rawCookie)
                            PlatformType.KUAISHOU -> ksAuth.importManualCookie(rawCookie)
                            PlatformType.DOUYIN -> dyAuth.importCookie(rawCookie)
                            PlatformType.XIAOHONGSHU -> xhsAuth.importCookie(rawCookie)
                            PlatformType.IQIYI,
                            PlatformType.YOUKU,
                            PlatformType.TENCENT_VIDEO,
                            PlatformType.HONGGUO -> buildGenericWebSession(
                                platform,
                                CookieUtils.parseCookieHeader(rawCookie)
                            )
                            else -> buildGenericWebSession(
                                platform,
                                CookieUtils.parseCookieHeader(rawCookie)
                            )
                        }
                        result.onSuccess(onSessionObtained)
                            .onFailure {
                                statusText = it.message ?: "导入失败"
                                shakeKey++
                            }
                    }
                }
            )
        }
        statusText?.let { DualText(text = it, fontSizeSp = 12, bold = true, accent = true) }
    }
}

private fun buildGenericWebSession(
    platform: PlatformType,
    cookies: Map<String, String>
): Result<PlatformSession> {
    val client = HttpClientFactory.create()
    return try {
        LongVideoAuthClient(client).verifyCapturedWebCookies(platform, cookies)
    } finally {
        client.close()
    }
}
