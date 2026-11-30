@file:OptIn(ExperimentalScrollBarApi::class)

package com.mediagrab.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mediagrab.ui.AppColorSpec
import com.mediagrab.ui.AppPaletteStyle
import com.mediagrab.ui.AppSettings
import com.mediagrab.ui.LocalAppSettings
import com.mediagrab.ui.MotionPromptSpecs
import com.mediagrab.ui.ThemeMode
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CircularProgressIndicator
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.EmptyStateSizeType
import io.github.suqi8.coui.kmp.basic.FloatingNavigationBar
import io.github.suqi8.coui.kmp.basic.FloatingNavigationBarDefaults
import io.github.suqi8.coui.kmp.basic.FloatingNavigationBarItem
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.LinearProgressIndicator
import io.github.suqi8.coui.kmp.basic.NavigationBar
import io.github.suqi8.coui.kmp.basic.NavigationBarItem
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TopAppBar
import io.github.suqi8.coui.kmp.basic.VerticalScrollBar
import io.github.suqi8.coui.kmp.basic.glowScrollOffsetPx
import io.github.suqi8.coui.kmp.basic.rememberScrollBarAdapter
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.MaterialBlendMode
import io.github.suqi8.coui.kmp.blur.MaterialBlurDefaults
import io.github.suqi8.coui.kmp.blur.MaterialBlurStyle
import io.github.suqi8.coui.kmp.blur.TopAppBarGlow
import io.github.suqi8.coui.kmp.blur.ViewBlurStyle
import io.github.suqi8.coui.kmp.blur.couiMaterialBlur
import io.github.suqi8.coui.kmp.blur.couiViewBlur
import io.github.suqi8.coui.kmp.blur.isRuntimeShaderSupported
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.effect.LocalCOUIMaterialEffectEnabled
import io.github.suqi8.coui.kmp.effect.LocalMaterialBackdrop
import io.github.suqi8.coui.kmp.effect.LocalPopupMaterialBlur
import io.github.suqi8.coui.kmp.effect.MaterialBackdropProvider
import io.github.suqi8.coui.kmp.effect.MaterialBackdropSpec
import io.github.suqi8.coui.kmp.effect.MaterialBlurBlendMode
import io.github.suqi8.coui.kmp.effect.MaterialBlurProvider
import io.github.suqi8.coui.kmp.effect.MaterialBlurSpec
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.interfaces.ExperimentalScrollBarApi
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SliderPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeColorSpec
import io.github.suqi8.coui.kmp.theme.ThemeController
import io.github.suqi8.coui.kmp.theme.ThemePaletteStyle
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.rememberCOUIFlingBehavior
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.delay

private data class CouiToastMessage(val id: Long, val text: String)

internal val LocalCouiToastTrigger = compositionLocalOf<(String) -> Unit> { {} }
private val LocalCouiPageBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
private val LocalCouiShellBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
private val LocalCouiShellMaterialBackdrop = staticCompositionLocalOf<MaterialBackdropProvider?> { null }

private fun AppPaletteStyle.toCouiPaletteStyle(): ThemePaletteStyle = when (this) {
    AppPaletteStyle.TONAL_SPOT -> ThemePaletteStyle.TonalSpot
    AppPaletteStyle.NEUTRAL -> ThemePaletteStyle.Neutral
    AppPaletteStyle.VIBRANT -> ThemePaletteStyle.Vibrant
    AppPaletteStyle.EXPRESSIVE -> ThemePaletteStyle.Expressive
    AppPaletteStyle.RAINBOW -> ThemePaletteStyle.Rainbow
    AppPaletteStyle.FRUIT_SALAD -> ThemePaletteStyle.FruitSalad
    AppPaletteStyle.MONOCHROME -> ThemePaletteStyle.Monochrome
    AppPaletteStyle.FIDELITY -> ThemePaletteStyle.Fidelity
    AppPaletteStyle.CONTENT -> ThemePaletteStyle.Content
}

private fun AppColorSpec.toCouiColorSpec(): ThemeColorSpec =
    if (isSpec2025) ThemeColorSpec.Spec2025 else ThemeColorSpec.Spec2021

private fun MaterialBackdropSpec.toViewBlurStyle(): ViewBlurStyle = ViewBlurStyle(
    blurRadiusPx = blurRadiusPx,
    layer1 = layer1,
    mode1 = mode1,
    layer2 = layer2,
    mode2 = mode2
)

private fun MaterialBlurSpec.toMaterialBlurStyle(): MaterialBlurStyle = MaterialBlurStyle(
    blurRadiusPx = blurRadiusPx,
    mixColor = mixColor,
    blendColor = blendColor,
    blendMode = when (blendMode) {
        MaterialBlurBlendMode.Overlay -> MaterialBlendMode.Overlay
        MaterialBlurBlendMode.ColorDodge -> MaterialBlendMode.ColorDodge
        MaterialBlurBlendMode.GlowOverlay -> MaterialBlendMode.GlowOverlay
        MaterialBlurBlendMode.GlowColorDodge -> MaterialBlendMode.GlowColorDodge
    }
)

@Composable
internal fun couiAccentColor(): Color = COUITheme.colorScheme.primary

@Composable
internal fun couiErrorColor(): Color = COUITheme.colorScheme.error

@Composable
internal fun couiSurfaceColor(): Color = COUITheme.colorScheme.surface

@Composable
internal fun CouiThemeHost(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val customKeyColor = remember(settings.monetKeyColorArgb) {
        settings.monetKeyColorArgb.takeIf { it != 0L }?.let { Color(it) }
    }
    val monetEnabled = settings.enableMonet || customKeyColor != null
    val effectiveSeed = remember(context, customKeyColor) {
        customKeyColor ?: resolveSystemMonetSeed(context)
    }
    val tunedSeed = remember(effectiveSeed, settings.paletteStyle, settings.colorSpec) {
        adjustSeedForStyleAndSpec(effectiveSeed, settings.paletteStyle, settings.colorSpec)
    }
    val couiMode = when {
        monetEnabled && settings.themeMode == ThemeMode.LIGHT -> ColorSchemeMode.MonetLight
        monetEnabled && settings.themeMode == ThemeMode.DARK -> ColorSchemeMode.MonetDark
        monetEnabled -> ColorSchemeMode.MonetSystem
        settings.themeMode == ThemeMode.LIGHT -> ColorSchemeMode.Light
        settings.themeMode == ThemeMode.DARK -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.System
    }
    val controller = remember(couiMode, monetEnabled, tunedSeed, settings.colorSpec, settings.paletteStyle) {
        ThemeController(
            colorSchemeMode = couiMode,
            keyColor = if (monetEnabled) tunedSeed else null,
            colorSpec = settings.colorSpec.toCouiColorSpec(),
            paletteStyle = settings.paletteStyle.toCouiPaletteStyle()
        )
    }

    var activeToast by remember { mutableStateOf<CouiToastMessage?>(null) }
    var nextId by remember { mutableLongStateOf(0L) }
    LaunchedEffect(activeToast?.id) {
        if (activeToast != null) {
            delay(2000)
            activeToast = null
        }
    }

    COUITheme(controller = controller) {
        val baseCs = COUITheme.colorScheme
        val finalCs = if (monetEnabled) {
            val tonal = remember(tunedSeed, settings.paletteStyle, settings.colorSpec, effectiveDark) {
                computeStyledMochiScheme(tunedSeed, settings.paletteStyle, settings.colorSpec, effectiveDark)
            }
            val halftone = tonal.primary.copy(alpha = if (effectiveDark) 0.25f else 0.15f)
            baseCs.copy(
                primary = tonal.primary,
                onPrimary = tonal.onPrimary,
                secondaryContainer = tonal.secondaryContainer,
                containerTheme = tonal.primary,
                containerThemeHalftone = halftone,
                labelTheme = tonal.primary,
                primaryText = tonal.primary,
                primaryTextOnPopup = tonal.primary,
                textColorHighlight = halftone,
                focusOutline = tonal.primary.copy(alpha = 0.40f),
                background = tonal.background,
                backgroundWithCard = if (effectiveDark) tonal.background else tonal.surfaceContainerLow,
                surface = tonal.surface,
                backgroundElevated = tonal.surface,
                backgroundElevatedWithCard = if (effectiveDark) tonal.background else tonal.surface,
                bar = tonal.surfaceContainer,
                bottomBar = tonal.surfaceContainer,
                card = tonal.surfaceContainer,
                cardBackground = tonal.surfaceContainer,
                cardPressed = tonal.surfaceContainerHigh,
                outline = tonal.outlineVariant,
                labelPrimary = tonal.onSurface,
                labelSecondary = tonal.onSurfaceVariant
            )
        } else {
            baseCs
        }

        COUITheme(colors = finalCs) {
        val materialEnabled = false
        CompositionLocalProvider(
            LocalCOUIMaterialEffectEnabled provides materialEnabled,
            LocalCouiToastTrigger provides { msg ->
                nextId++
                activeToast = CouiToastMessage(nextId, msg)
            }
        ) {
                // Root COUI Scaffold ensures OverlayBottomSheet / OverlayDialog always have a popup host.
                Scaffold(
                    containerColor = COUITheme.colorScheme.backgroundWithCard,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content()
                        AnimatedVisibility(
                            visible = activeToast != null,
                            enter = MotionPromptSpecs.scaleEnter(),
                            exit = MotionPromptSpecs.scaleExit(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 56.dp, start = 24.dp, end = 24.dp)
                                .zIndex(10f)
                        ) {
                            activeToast?.let { toast ->
                                Box(
                                    modifier = Modifier
                                        .shadow(8.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(COUITheme.colorScheme.backgroundTop)
                                ) {
                                    Text(
                                        text = toast.text,
                                        color = COUITheme.colorScheme.primaryTextOnPopup,
                                        style = COUITheme.textStyles.bodyM.copy(fontWeight = FontWeight.Medium),
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CouiBackdropRoot(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalCouiShellBackdrop provides null,
        LocalCouiPageBackdrop provides null,
        LocalCouiShellMaterialBackdrop provides null,
        LocalMaterialBackdrop provides null,
        LocalPopupMaterialBlur provides null
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
        }
    }
}

@Composable
internal fun rememberCouiGlassSourceModifier(): Modifier = Modifier

@Composable
internal fun CouiText(
    text: String,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 14,
    bold: Boolean = false,
    secondary: Boolean = false,
    accent: Boolean = false,
    customColor: Color? = null,
    maxLines: Int = Int.MAX_VALUE
) {
    val cs = COUITheme.colorScheme
    Text(
        text = text,
        modifier = modifier,
        style = COUITheme.textStyles.bodyM.copy(
            fontSize = fontSizeSp.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        color = customColor ?: when {
            accent -> cs.primary
            secondary -> cs.labelSecondary
            else -> cs.labelPrimary
        }
    )
}

@Composable
internal fun CouiIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint ?: COUITheme.colorScheme.labelPrimary,
        modifier = modifier
    )
}

@Composable
internal fun CouiIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    IconButton(onClick = onClick, modifier = modifier, content = content)
}

@Composable
internal fun CouiSmallTitle(text: String, modifier: Modifier = Modifier) {
    SmallTitle(text = text, modifier = modifier)
}

@Composable
internal fun CouiDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier)
}

@Composable
internal fun CouiLazyScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    compactTitle: Boolean = false,
    onBack: (() -> Unit)? = null,
    bottomInnerPadding: Dp = 0.dp,
    listState: LazyListState,
    content: LazyListScope.() -> Unit
) {
    val settings = LocalAppSettings.current
    val cs = COUITheme.colorScheme
    val bg = cs.backgroundWithCard
    val scrollBehavior = COUIScrollBehavior()

    if (settings.enableFloatingTopBar) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val pillShape = RoundedCornerShape(24.dp)
        val topFrosted = settings.enableTopBarBlur
        val pillBg = if (topFrosted) cs.bar.copy(alpha = if (cs.isDark) 0.86f else 0.90f) else cs.bar
        val rimBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (cs.isDark) 0.18f else 0.70f),
                cs.outline.copy(alpha = 0.30f)
            )
        )
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(bg)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(
                    top = statusTop + 76.dp,
                    bottom = bottomInnerPadding + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                flingBehavior = rememberCOUIFlingBehavior(),
                overscrollEffect = null,
                content = content
            )
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = PaddingValues(
                    top = statusTop + 76.dp,
                    bottom = bottomInnerPadding
                )
            )
            if (topFrosted) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(statusTop + 82.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                colors = listOf(
                                    bg.copy(alpha = 0.94f),
                                    bg.copy(alpha = 0.60f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .shadow(8.dp, pillShape)
                    .clip(pillShape)
                    .background(pillBg, pillShape)
                    .border(BorderStroke(0.75.dp, rimBrush), pillShape)
                    .padding(horizontal = if (onBack != null) 8.dp else 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = COUIIcons.Back,
                            contentDescription = "返回",
                            tint = cs.labelPrimary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = COUITheme.textStyles.bodyM.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                        color = cs.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = COUITheme.textStyles.bodyS.copy(fontSize = 11.sp),
                            color = cs.labelSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        Scaffold(
            modifier = modifier,
            containerColor = bg,
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal),
            topBar = {
                val barColor = if (settings.enableTopBarBlur) cs.bar.copy(alpha = 0.94f) else bg
                val navIcon: @Composable () -> Unit = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = COUIIcons.Back,
                                contentDescription = "返回",
                                tint = cs.labelPrimary
                            )
                        }
                    }
                }
                if (compactTitle) {
                    SmallTopAppBar(
                        title = title,
                        subtitle = subtitle.orEmpty(),
                        color = barColor,
                        scrollBehavior = scrollBehavior,
                        glow = null,
                        navigationIcon = navIcon
                    )
                } else {
                    TopAppBar(
                        title = title,
                        subtitle = subtitle.orEmpty(),
                        color = barColor,
                        scrollBehavior = scrollBehavior,
                        glow = null,
                        navigationIcon = navIcon
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + 12.dp,
                        bottom = bottomInnerPadding + 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    flingBehavior = rememberCOUIFlingBehavior(),
                    overscrollEffect = null,
                    content = content
                )
                VerticalScrollBar(
                    adapter = rememberScrollBarAdapter(listState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    trackPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding(),
                        bottom = bottomInnerPadding
                    )
                )
            }
        }
    }
}

@Composable
internal fun CouiGroupedSection(
    header: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!header.isNullOrBlank()) {
            SmallTitle(text = header)
        }
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = MotionPromptSpecs.interruptibleSpring())
        ) {
            content()
        }
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                style = COUITheme.textStyles.bodyXS,
                color = COUITheme.colorScheme.labelSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
internal fun CouiGroupedRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    icon: ImageVector? = null,
    iconTileColor: Color? = null,
    statusBadge: String? = null,
    chevron: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val cs = COUITheme.colorScheme
    val endBadge = statusBadge ?: value
    val startAction: (@Composable () -> Unit)? = icon?.let {
        {
            Icon(
                imageVector = it,
                contentDescription = null,
                tint = iconTileColor ?: cs.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
    if (chevron) {
        ArrowPreference(
            title = title,
            summary = subtitle,
            modifier = modifier,
            startAction = startAction,
            endActions = {
                if (!endBadge.isNullOrBlank()) {
                    Text(
                        text = endBadge,
                        style = COUITheme.textStyles.bodyM,
                        color = if (statusBadge != null) cs.primary else cs.labelTertiary
                    )
                }
            },
            onClick = onClick
        )
    } else {
        BasicComponent(
            title = title,
            summary = subtitle,
            modifier = modifier,
            startAction = startAction,
            endActions = {
                if (!endBadge.isNullOrBlank()) {
                    Text(
                        text = endBadge,
                        style = COUITheme.textStyles.bodyM,
                        color = if (statusBadge != null) cs.primary else cs.labelTertiary
                    )
                }
            },
            onClick = onClick
        )
    }
}

@Composable
internal fun CouiSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    iconTileColor: Color? = null,
    summary: String? = null
) {
    val cs = COUITheme.colorScheme
    SwitchPreference(
        checked = checked,
        onCheckedChange = onCheckedChange,
        title = title,
        summary = summary,
        startAction = icon?.let {
            {
                val tint by animateColorAsState(
                    targetValue = if (checked) (iconTileColor ?: cs.primary) else cs.labelSecondary,
                    animationSpec = MotionPromptSpecs.switchSpec()
                )
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    )
}

@Composable
internal fun CouiSliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    summary: String? = null,
    icon: ImageVector? = null,
    iconTileColor: Color? = null,
    enabled: Boolean = true
) {
    val cs = COUITheme.colorScheme
    SliderPreference(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        title = title,
        summary = summary,
        valueRange = valueRange,
        valueText = valueLabel,
        enabled = enabled,
        startAction = icon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = iconTileColor ?: cs.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    )
}

@Composable
internal fun CouiEmptyState(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    message: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(modifier = modifier.fillMaxWidth()) {
        EmptyState(
            title = title,
            subtitle = message,
            actionText = actionLabel,
            onActionClick = onAction,
            sizeType = EmptyStateSizeType.Medium,
            illustration = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = COUITheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp)
                .padding(vertical = 20.dp)
        )
    }
}

@Composable
internal fun CouiSegmentedTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    TabRowWithContour(
        tabs = items,
        selectedTabIndex = safeIndex,
        onTabSelected = onSelected,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
internal fun CouiActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: ActionButtonVariant = ActionButtonVariant.Filled
) {
    when (variant) {
        ActionButtonVariant.Filled, ActionButtonVariant.Glass -> Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            Text(text = text, color = COUITheme.colorScheme.onPrimary)
        }

        ActionButtonVariant.Tonal -> TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = ButtonDefaults.textButtonColors()
        )

        ActionButtonVariant.Outlined -> TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = ButtonDefaults.textButtonColorsPrimary()
        )
    }
}

@Composable
internal fun CouiInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 5
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        backgroundMode = TextFieldMode.Rectangle,
        label = placeholder,
        singleLine = singleLine,
        maxLines = maxLines,
        cornerRadius = 16.dp
    )
}

@Composable
internal fun CouiProgressBar(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = progress,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
internal fun CouiActivityIndicator(modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        progress = null,
        size = 22.dp,
        modifier = modifier
    )
}

@Composable
internal fun CouiModalSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val cs = COUITheme.colorScheme
    OverlayBottomSheet(
        show = visible,
        title = title,
        showDragHandle = true,
        backgroundModifier = Modifier,
        backgroundColor = cs.surface,
        materialStroke = false,
        renderInRootScaffold = true,
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
                .navigationBarsPadding()
        ) {
            content()
        }
    }
}

@Composable
internal fun CouiBottomNavigation(
    tabs: List<NavTabSpec>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    floating: Boolean,
    materialBlur: Boolean,
    modifier: Modifier = Modifier
) {
    val cs = COUITheme.colorScheme
    val settings = LocalAppSettings.current
    val safeSelected = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val glassOn = settings.enableLiquidGlass
    if (floating) {
        val itemColors = FloatingNavigationBarDefaults.itemColors(
            selectedColor = cs.primary,
            unselectedColor = cs.labelSecondary
        )
        val barBg = when {
            glassOn -> cs.bottomBar.copy(alpha = if (cs.isDark) 0.72f else 0.80f)
            materialBlur -> cs.bottomBar.copy(alpha = 0.93f)
            else -> cs.bottomBar
        }
        // FloatingNavigationBar lays out its FloatingNavigationBarItem children directly.
        FloatingNavigationBar(
            modifier = modifier,
            materialEffect = false,
            color = barBg
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == safeSelected
                FloatingNavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(index) },
                    icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    label = tab.label,
                    colors = itemColors
                )
            }
        }
    } else {
        NavigationBar(
            modifier = modifier,
            color = if (materialBlur) cs.bottomBar.copy(alpha = 0.94f) else cs.bottomBar,
            showDivider = true
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == safeSelected
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(index) },
                    icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    label = tab.label
                )
            }
        }
    }
}
