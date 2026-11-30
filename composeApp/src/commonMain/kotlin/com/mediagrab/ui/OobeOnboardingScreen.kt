package com.mediagrab.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.ui.components.ActionButtonVariant
import com.mediagrab.ui.components.DualArrowRow
import com.mediagrab.ui.components.DualDivider
import com.mediagrab.ui.components.DualText
import com.mediagrab.ui.components.PlatformActionButton
import com.mediagrab.ui.components.PlatformGroupedSection
import com.mediagrab.ui.components.PlatformIcon
import com.mediagrab.ui.components.PlatformPredictiveBackHandler
import com.mediagrab.ui.components.PlatformSegmentedTabs
import com.mediagrab.ui.components.PlatformSwitchRow
import com.mediagrab.ui.components.accentColor
import com.mediagrab.ui.components.platformAccentColor
import com.mediagrab.ui.components.platformSurfaceColor

private data class StylePreviewMeta(
    val style: UiStyle,
    val badge: String,
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
    val darkBg: Color,
    val lightBg: Color,
    val accent: Color
)

private val StylePreviews = listOf(
    StylePreviewMeta(
        style = UiStyle.MIUIX,
        badge = "HyperOS 2 · Miuix",
        title = "澎湃极简美学",
        subtitle = "留白大标题、实时材质模糊与顺滑物理弹簧",
        highlights = listOf("Miuix 实时模糊", "悬浮胶囊顶底栏", "Mochi 液态玻璃"),
        darkBg = Color(0xFF141820),
        lightBg = Color(0xFFF3F6FB),
        accent = Color(0xFF3482FF)
    ),
    StylePreviewMeta(
        style = UiStyle.COUI,
        badge = "ColorOS 17 · COUI",
        title = "水润立体轻奢风",
        subtitle = "居中浮岛导航、层次偏好卡片与高频流体光感",
        highlights = listOf("ColorOS 浮岛底栏", "双行偏好卡", "流体边缘高光"),
        darkBg = Color(0xFF11191E),
        lightBg = Color(0xFFF0F7FB),
        accent = Color(0xFF0088FF)
    ),
    StylePreviewMeta(
        style = UiStyle.MD3,
        badge = "Material 3 · Expressive",
        title = "莫奈动态表现力",
        subtitle = "自适应调色板、6 种色彩规范与药丸指示体系",
        highlights = listOf("Monet 动态壁纸", "6 档色彩规范", "Expressive 药丸"),
        darkBg = Color(0xFF181520),
        lightBg = Color(0xFFF7F4FC),
        accent = Color(0xFF7B61FF)
    )
)

/**
 * Two-stage onboarding inspired by NexioSchedule, OShin, InstallerX-Revived, HyperOS & ColorOS OOBE:
 * - Stage 0 (Pre-OOBE Style Selector): Immediately lets users preview and pick one of the 3 UI
 *   design systems (Miuix / ColorOS 17 / Material 3) with live mini-mockups before entering OOBE.
 * - Stage 1 (3-Style Adaptive OOBE): Renders distinct visual headers/layouts for the chosen
 *   UiStyle and guides through appearance tuning, 4-platform account login, and AI/sniffer setup.
 */
@Composable
fun OobeOnboardingScreen(
    settings: AppSettings,
    settingsStore: AppSettingsStore,
    sessions: Map<PlatformType, PlatformSession>,
    onOpenPlatformLogin: (PlatformType) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Stage 0: initial design-style picker -> Stage 1: 3-step OOBE in chosen style
    var inOobeStage by remember { mutableIntStateOf(0) }
    var stageForward by remember { mutableIntStateOf(1) }
    var oobeStep by remember { mutableIntStateOf(0) }
    var stepForward by remember { mutableIntStateOf(1) }

    val accent = platformAccentColor()
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val topGlowColor = when (settings.uiStyle) {
        UiStyle.MIUIX -> Color(0xFF3482FF)
        UiStyle.COUI -> Color(0xFF0099FF)
        UiStyle.MD3 -> accent
    }

    if (inOobeStage > 0) {
        PlatformPredictiveBackHandler(enabled = settings.enablePredictiveBack) {
            if (oobeStep > 0) {
                stepForward = -1
                oobeStep -= 1
            } else {
                stageForward = -1
                inOobeStage = 0
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(platformSurfaceColor())
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        topGlowColor.copy(alpha = if (isDark) 0.14f else 0.10f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AnimatedContent(
            targetState = inOobeStage,
            transitionSpec = { MotionPromptSpecs.directionAwareTransform(forward = stageForward >= 0) },
            modifier = Modifier.fillMaxSize(),
            label = "oobe-stage-switch"
        ) { stage ->
            if (stage == 0) {
                StyleWelcomeGate(
                    settings = settings,
                    isDark = isDark,
                    onSelectStyle = { chosen ->
                        settingsStore.update { it.copy(uiStyle = chosen) }
                    },
                    onSelectThemeMode = { mode ->
                        settingsStore.update { it.copy(themeMode = mode) }
                    },
                    onSkipAll = onFinish,
                    onEnterOobe = {
                        stageForward = 1
                        oobeStep = 0
                        inOobeStage = 1
                    }
                )
            } else {
                StyledOobeFlow(
                    settings = settings,
                    settingsStore = settingsStore,
                    sessions = sessions,
                    step = oobeStep,
                    forward = stepForward,
                    isDark = isDark,
                    accent = accent,
                    onSkipAll = onFinish,
                    onBackToStyleGate = {
                        stageForward = -1
                        inOobeStage = 0
                    },
                    onStepChange = { next, dir ->
                        stepForward = dir
                        oobeStep = next
                    },
                    onOpenPlatformLogin = onOpenPlatformLogin,
                    onFinish = onFinish
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleWelcomeGate(
    settings: AppSettings,
    isDark: Boolean,
    onSelectStyle: (UiStyle) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSkipAll: () -> Unit,
    onEnterOobe: () -> Unit
) {
    val accent = platformAccentColor()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        DualText(text = "${AppBrand.HEADER_NAME} ${AppBrand.VERSION_TAG}", fontSizeSp = 11, bold = true, accent = true)
                    }
                    DualText(text = "三套系统设计语言", fontSizeSp = 11, secondary = true)
                }
                DualText(text = "选择你的界面设计风格", fontSizeSp = 23, bold = true)
                DualText(
                    text = "选定后将以该风格渲染完整的 OOBE 引导与工作台体验",
                    fontSizeSp = 12,
                    secondary = true
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .clickable(onClick = onSkipAll)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                DualText(text = "跳过", fontSizeSp = 12, bold = true, accent = true)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StylePreviews.forEachIndexed { idx, meta ->
                val selected = settings.uiStyle == meta.style
                val cardBg = if (isDark) meta.darkBg else meta.lightBg
                val borderColor by animateColorAsState(
                    targetValue = if (selected) meta.accent else Color(0x28888888),
                    label = "style-gate-border"
                )
                val shape = when (meta.style) {
                    UiStyle.MIUIX -> RoundedCornerShape(22.dp)
                    UiStyle.COUI -> RoundedCornerShape(20.dp)
                    UiStyle.MD3 -> RoundedCornerShape(26.dp)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .motionStaggerReveal(index = idx)
                        .motionOuterPulseGlow(
                            color = meta.accent,
                            enabled = selected && settings.enableRichAnimations,
                            cornerRadius = 22.dp
                        )
                        .motionPressScale(enabled = settings.enableRichAnimations)
                        .clip(shape)
                        .background(cardBg)
                        .border(if (selected) 1.8.dp else 1.dp, borderColor, shape)
                        .clickable { onSelectStyle(meta.style) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            DualText(
                                text = meta.badge,
                                fontSizeSp = 11,
                                bold = true,
                                customColor = meta.accent
                            )
                            DualText(text = meta.title, fontSizeSp = 16, bold = true)
                            DualText(text = meta.subtitle, fontSizeSp = 12, secondary = true, maxLines = 2)
                        }
                        if (selected) {
                            PlatformIcon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "已选",
                                tint = meta.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, Color(0x44888888), CircleShape)
                            )
                        }
                    }

                    // Live miniature UI anatomy preview unique to each design system
                    StyleMiniPreviewStrip(meta = meta, isDark = isDark)

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        meta.highlights.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(meta.accent.copy(alpha = 0.13f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                DualText(
                                    text = tag,
                                    fontSizeSp = 10,
                                    bold = true,
                                    customColor = meta.accent
                                )
                            }
                        }
                    }
                }
            }

            PlatformGroupedSection(header = "明暗外观预览") {
                Box(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                    PlatformSegmentedTabs(
                        items = ThemeMode.entries.map { it.displayName },
                        selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                        onSelected = { idx -> onSelectThemeMode(ThemeMode.entries[idx]) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        PlatformActionButton(
            text = "使用「${settings.uiStyle.displayName}」进入 OOBE 引导",
            variant = ActionButtonVariant.Filled,
            modifier = Modifier
                .fillMaxWidth()
                .motionPressScale(enabled = settings.enableRichAnimations),
            onClick = onEnterOobe
        )
    }
}

@Composable
private fun StyleMiniPreviewStrip(meta: StylePreviewMeta, isDark: Boolean) {
    val barBg = if (isDark) Color(0x22FFFFFF) else Color(0x14000000)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(barBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        when (meta.style) {
            UiStyle.MIUIX -> {
                // HyperOS pill topBar + compact docked/floating pill preview
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(meta.accent)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        DualText(text = AppBrand.NAME_EN, fontSizeSp = 10, bold = true, customColor = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(meta.accent.copy(alpha = 0.25f))
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) Color(0x33FFFFFF) else Color(0xFFE6ECF5))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    DualText(text = "解析 · 下载 · 设置", fontSizeSp = 10, secondary = true)
                }
            }

            UiStyle.COUI -> {
                // ColorOS 17 centered capsule FloatingNavigationBar preview
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(meta.accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(meta.accent))
                    }
                    DualText(text = "ColorOS 浮岛", fontSizeSp = 10, bold = true)
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) Color(0x30FFFFFF) else Color.White)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DualText(text = "解析", fontSizeSp = 10, bold = true, customColor = meta.accent)
                    DualText(text = "下载", fontSizeSp = 10, secondary = true)
                    DualText(text = "设置", fontSizeSp = 10, secondary = true)
                }
            }

            UiStyle.MD3 -> {
                // Material 3 Expressive pill indicator + Monet swatch dot cluster
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(meta.accent, Color(0xFF10B981), Color(0xFFF59E0B)).forEach { dot ->
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dot))
                    }
                    Spacer(Modifier.width(4.dp))
                    DualText(text = "Monet 6 规范", fontSizeSp = 10, bold = true)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(meta.accent.copy(alpha = 0.24f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    DualText(text = "● 解析", fontSizeSp = 10, bold = true, customColor = meta.accent)
                }
            }
        }
    }
}

@Composable
private fun StyledOobeFlow(
    settings: AppSettings,
    settingsStore: AppSettingsStore,
    sessions: Map<PlatformType, PlatformSession>,
    step: Int,
    forward: Int,
    isDark: Boolean,
    accent: Color,
    onSkipAll: () -> Unit,
    onBackToStyleGate: () -> Unit,
    onStepChange: (nextStep: Int, dir: Int) -> Unit,
    onOpenPlatformLogin: (PlatformType) -> Unit,
    onFinish: () -> Unit
) {
    val primaryPlatforms = remember { PlatformType.entries.filter { it.supportsPrimaryAuth } }
    val signedInCount = primaryPlatforms.count { sessions[it]?.isValid == true }
    val style = settings.uiStyle

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Style-specific OOBE Header
        OobeStyledHeader(
            style = style,
            step = step,
            accent = accent,
            isDark = isDark,
            onSwitchStyle = onBackToStyleGate,
            onSkipAll = onSkipAll
        )

        // Style-specific Step Indicator
        OobeStyledStepIndicator(style = style, step = step, accent = accent)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = step,
                transitionSpec = { MotionPromptSpecs.directionAwareTransform(forward = forward >= 0) },
                label = "oobe-step-content"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        0 -> OobeStyleCustomizeStep(
                            settings = settings,
                            settingsStore = settingsStore,
                            style = style,
                            accent = accent,
                            onReopenStylePicker = onBackToStyleGate
                        )

                        1 -> OobeFourPlatformLoginStep(
                            settings = settings,
                            sessions = sessions,
                            primaryPlatforms = primaryPlatforms,
                            signedInCount = signedInCount,
                            onOpenPlatformLogin = onOpenPlatformLogin
                        )

                        else -> OobeSmartCapabilitiesStep(
                            settings = settings,
                            settingsStore = settingsStore
                        )
                    }
                }
            }
        }

        // Style-specific Bottom Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlatformActionButton(
                text = if (step == 0) "重选风格" else "上一步",
                variant = ActionButtonVariant.Outlined,
                modifier = Modifier
                    .weight(1f)
                    .motionPressScale(enabled = settings.enableRichAnimations),
                onClick = {
                    if (step == 0) {
                        onBackToStyleGate()
                    } else {
                        onStepChange(step - 1, -1)
                    }
                }
            )
            PlatformActionButton(
                text = when (step) {
                    0 -> "下一步：绑定账号"
                    1 -> if (signedInCount > 0) "继续 (${signedInCount}/4 已登录)" else "稍后登录，继续"
                    else -> "立即开启使用"
                },
                variant = ActionButtonVariant.Filled,
                modifier = Modifier
                    .weight(1.5f)
                    .motionPressScale(enabled = settings.enableRichAnimations),
                onClick = {
                    if (step < 2) {
                        onStepChange(step + 1, 1)
                    } else {
                        onFinish()
                    }
                }
            )
        }
    }
}

@Composable
private fun OobeStyledHeader(
    style: UiStyle,
    step: Int,
    accent: Color,
    isDark: Boolean,
    onSwitchStyle: () -> Unit,
    onSkipAll: () -> Unit
) {
    val stepSub = when (step) {
        0 -> "步骤 1/3 · 个性化「${style.displayName}」细节与材质"
        1 -> "步骤 2/3 · 登录 B站 / 抖音 / 快手 / 小红书 账号"
        else -> "步骤 3/3 · 启用 AI 提纯与 8 大平台全能嗅探"
    }

    when (style) {
        UiStyle.MIUIX -> {
            // HyperOS 2 generous asymmetric large-title header
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f))
                            .clickable(onClick = onSwitchStyle)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        PlatformIcon(Icons.Rounded.Style, null, tint = accent, modifier = Modifier.size(13.dp))
                        DualText(text = "HyperOS · Miuix 风格", fontSizeSp = 11, bold = true, accent = true)
                    }
                    DualText(
                        text = "跳过",
                        fontSizeSp = 12,
                        bold = true,
                        secondary = true,
                        modifier = Modifier.clickable(onClick = onSkipAll).padding(4.dp)
                    )
                }
                DualText(text = "欢迎使用 ${AppBrand.DISPLAY_NAME}", fontSizeSp = 26, bold = true)
                DualText(text = stepSub, fontSizeSp = 12, secondary = true)
            }
        }

        UiStyle.COUI -> {
            // ColorOS 17 Aqua/Cobalt glossy hero strip header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = if (isDark) 0.26f else 0.16f),
                                Color(0xFF00C2FF).copy(alpha = if (isDark) 0.12f else 0.08f)
                            )
                        )
                    )
                    .border(BorderStroke(0.8.dp, accent.copy(alpha = 0.32f)), RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f))
                            .clickable(onClick = onSwitchStyle)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PlatformIcon(Icons.Rounded.Layers, null, tint = accent, modifier = Modifier.size(13.dp))
                        DualText(text = "ColorOS 17 风格 · 切换", fontSizeSp = 11, bold = true, accent = true)
                    }
                    DualText(
                        text = "跳过",
                        fontSizeSp = 12,
                        bold = true,
                        accent = true,
                        modifier = Modifier.clickable(onClick = onSkipAll).padding(4.dp)
                    )
                }
                DualText(text = "ColorOS · ${AppBrand.HEADER_NAME} 向导", fontSizeSp = 21, bold = true)
                DualText(text = stepSub, fontSizeSp = 12, secondary = true)
            }
        }

        UiStyle.MD3 -> {
            // Material 3 Expressive tonal header with circular hero badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.mediagrab.ui.components.BrandAppIcon(
                    size = 46.dp,
                    cornerRadius = 23.dp,
                    modifier = Modifier.clickable(onClick = onSwitchStyle)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DualText(text = "Material 3 Expressive", fontSizeSp = 11, bold = true, accent = true)
                    DualText(text = "欢迎使用 ${AppBrand.DISPLAY_NAME}", fontSizeSp = 21, bold = true)
                    DualText(text = stepSub, fontSizeSp = 12, secondary = true)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .clickable(onClick = onSkipAll)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    DualText(text = "跳过", fontSizeSp = 12, bold = true, accent = true)
                }
            }
        }
    }
}

@Composable
private fun OobeStyledStepIndicator(style: UiStyle, step: Int, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (style) {
            UiStyle.MIUIX -> {
                // Continuous thin progress segments
                repeat(3) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (idx <= step) accent else accent.copy(alpha = 0.20f))
                    )
                }
            }

            UiStyle.COUI -> {
                // COUI animated capsule dot + step badge
                repeat(3) { idx ->
                    val active = idx == step
                    val w by animateDpAsState(
                        targetValue = if (active) 36.dp else 10.dp,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                        label = "coui-oobe-dot"
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(w)
                            .clip(CircleShape)
                            .background(if (idx <= step) accent else accent.copy(alpha = 0.22f))
                    )
                }
                Spacer(Modifier.weight(1f))
                DualText(text = "${step + 1} / 3", fontSizeSp = 11, bold = true, accent = true)
            }

            UiStyle.MD3 -> {
                // Expressive labeled step pills
                val labels = listOf("风格", "账号", "能力")
                labels.forEachIndexed { idx, label ->
                    val active = idx == step
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (active) accent.copy(alpha = 0.18f) else accent.copy(alpha = 0.06f))
                            .border(1.dp, if (active) accent else Color.Transparent, CircleShape)
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        DualText(
                            text = "${idx + 1}. $label",
                            fontSizeSp = 11,
                            bold = active,
                            accent = idx <= step,
                            secondary = idx > step
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OobeStyleCustomizeStep(
    settings: AppSettings,
    settingsStore: AppSettingsStore,
    style: UiStyle,
    accent: Color,
    onReopenStylePicker: () -> Unit
) {
    PlatformGroupedSection(header = "当前风格（${style.displayName}）实时微调") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlatformSegmentedTabs(
                items = UiStyle.entries.map { it.displayName },
                selectedIndex = UiStyle.entries.indexOf(settings.uiStyle),
                onSelected = { idx ->
                    settingsStore.update { it.copy(uiStyle = UiStyle.entries[idx]) }
                },
                modifier = Modifier.fillMaxWidth()
            )
            PlatformSegmentedTabs(
                items = ThemeMode.entries.map { it.displayName },
                selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                onSelected = { idx ->
                    settingsStore.update { it.copy(themeMode = ThemeMode.entries[idx]) }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        DualDivider()
        PlatformSwitchRow(
            title = "启用莫奈动态取色 (${settings.colorSpec.displayName})",
            summary = "跟随壁纸调色板与 6 种色彩规范实时生成主题色阶",
            checked = settings.enableMonet,
            onCheckedChange = { enabled ->
                settingsStore.update { it.copy(enableMonet = enabled) }
            },
            icon = Icons.Rounded.ColorLens,
            iconTileColor = Color(0xFF5856D6)
        )
        DualDivider()
        PlatformSwitchRow(
            title = "悬浮胶囊顶栏与底栏",
            summary = if (style == UiStyle.COUI) "体验 ColorOS 17 浮岛胶囊与高斯实时模糊" else "开启通透悬浮胶囊顶底栏布局",
            checked = settings.enableFloatingBottomBar && settings.enableFloatingTopBar,
            onCheckedChange = { enabled ->
                settingsStore.update {
                    it.copy(
                        enableFloatingBottomBar = enabled,
                        enableFloatingTopBar = enabled
                    )
                }
            },
            icon = Icons.Rounded.Tune,
            iconTileColor = accent
        )
    }

    PlatformGroupedSection(header = "全新扩展与能力一览") {
        DualArrowRow(
            title = "支持 8 大主流视频与短剧平台",
            summary = "B站 · 抖音 · 快手 · 小红书 + 爱奇艺 · 优酷 · 腾讯视频 · 红果短剧",
            icon = Icons.Rounded.PlayCircle,
            iconTileColor = Color(0xFF00BE06),
            onClick = {}
        )
        DualDivider()
        DualArrowRow(
            title = "返回首屏对比 3 种风格卡片",
            summary = "可随时切换 HyperOS / ColorOS 17 / Material 3",
            icon = Icons.Rounded.Style,
            iconTileColor = Color(0xFF007AFF),
            onClick = onReopenStylePicker
        )
    }
}

@Composable
private fun OobeFourPlatformLoginStep(
    settings: AppSettings,
    sessions: Map<PlatformType, PlatformSession>,
    primaryPlatforms: List<PlatformType>,
    signedInCount: Int,
    onOpenPlatformLogin: (PlatformType) -> Unit
) {
    PlatformGroupedSection(
        header = "登录四大核心平台账号（已登录 $signedInCount/4）",
        footer = "点击任意卡片可直接使用扫码、短信验证码或内嵌安全滑块页登录；未绑定也支持以游客模式体验"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (rowIdx in 0..1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (colIdx in 0..1) {
                        val idx = rowIdx * 2 + colIdx
                        val platform = primaryPlatforms[idx]
                        val session = sessions[platform]
                        val loggedIn = session?.isValid == true
                        val pAccent = platform.accentColor()
                        val borderColor by animateColorAsState(
                            targetValue = if (loggedIn) Color(0xFF1FA971) else pAccent.copy(alpha = 0.25f),
                            label = "oobe-plat-border"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (loggedIn) Color(0xFF1FA971).copy(alpha = 0.12f)
                                    else pAccent.copy(alpha = 0.08f)
                                )
                                .border(1.4.dp, borderColor, RoundedCornerShape(16.dp))
                                .clickable { onOpenPlatformLogin(platform) }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(pAccent)
                                )
                                PlatformIcon(
                                    imageVector = if (loggedIn) Icons.Rounded.CheckCircle else Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = if (loggedIn) Color(0xFF1FA971) else pAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DualText(
                                text = platform.displayName,
                                fontSizeSp = 15,
                                bold = true
                            )
                            DualText(
                                text = if (loggedIn) (session.accountName ?: "已授权登录") else "点击立即登录",
                                fontSizeSp = 12,
                                accent = loggedIn,
                                secondary = !loggedIn,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OobeSmartCapabilitiesStep(
    settings: AppSettings,
    settingsStore: AppSettingsStore
) {
    PlatformGroupedSection(
        header = "智能解析与 AI 辅助推荐",
        footer = "AI 引擎默认使用本地零延迟语义提纯；也可在 设置→解析策略 接入 OpenAI / DeepSeek 接口"
    ) {
        PlatformSwitchRow(
            title = "AI 智能链接净化与内容摘要",
            summary = "自动剥离追踪参数与冗余文案，生成整洁文件名与标签",
            checked = settings.enableAiAssistant,
            onCheckedChange = { enabled ->
                settingsStore.update { it.copy(enableAiAssistant = enabled) }
            },
            icon = Icons.Rounded.AutoAwesome,
            iconTileColor = Color(0xFFAF52DE)
        )
        DualDivider()
        PlatformSwitchRow(
            title = "WebView 深度播放流嗅探",
            summary = "面对签名加密或长视频/短剧页面时自动嗅探无水印与 HLS 流",
            checked = settings.enableWebViewSniffer,
            onCheckedChange = { enabled ->
                settingsStore.update { it.copy(enableWebViewSniffer = enabled) }
            },
            icon = Icons.Rounded.RocketLaunch,
            iconTileColor = Color(0xFF32ADE6)
        )
        DualDivider()
        PlatformSwitchRow(
            title = "Media3 无损混流 + HLS 合并",
            summary = "自动封装音视频轨道与苹果实况图/视频直链，确保打开即可播放",
            checked = true,
            onCheckedChange = {},
            icon = Icons.Rounded.DownloadDone,
            iconTileColor = Color(0xFF34C759)
        )
    }
}
