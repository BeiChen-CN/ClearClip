package com.mediagrab.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Message
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon as Md3Icon
import androidx.compose.material3.IconButton as Md3IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar as Md3NavigationBar
import androidx.compose.material3.NavigationBarItem as Md3NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Slider as Md3Slider
import androidx.compose.material3.Text as Md3Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.mediagrab.auth.CookieUtils
import com.mediagrab.ui.AppColorSpec
import com.mediagrab.ui.AppPaletteStyle
import com.mediagrab.ui.AppSettings
import com.mediagrab.ui.LocalAppSettings
import com.mediagrab.ui.LocalUiStyle
import com.mediagrab.ui.MonetPresetColors
import com.mediagrab.ui.MotionPromptSpecs
import com.mediagrab.ui.ThemeMode
import com.mediagrab.ui.UiStyle
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.ColorPalette as MiuixColorPalette
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator as MiuixInfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as MiuixSmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference as MiuixSliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference as MiuixSwitchPreference
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController as MiuixThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.Text as MochiText
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.navigation.LocalMochiBottomBarInset
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.ColorSchemeMode as MochiColorSchemeMode
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle as MochiPaletteStyle
import ui.feice.mochi.theme.ThemeController as MochiThemeController
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.utils.mochiEnableEdgeToEdge
import kotlin.coroutines.cancellation.CancellationException

fun ComponentActivity.enableMediaGrabEdgeToEdge() {
    mochiEnableEdgeToEdge()
}

private data class MiuixToastMessage(val id: Long, val text: String)
private data class MiuixBarMochiConfig(val colors: MochiColorScheme, val materials: MochiMaterials)

private val LocalMochiToastStateHost = compositionLocalOf<MochiToastState?> { null }
private val LocalMiuixToastTrigger = compositionLocalOf<(String) -> Unit> { {} }
private val LocalMochiSheetBackdropHolder = compositionLocalOf<MutableState<MochiSheetState?>?> { null }
private val LocalMiuixBarMochiConfig = compositionLocalOf<MiuixBarMochiConfig?> { null }
private val LocalBottomLayerBackdrop = compositionLocalOf<LayerBackdrop?> { null }

private fun AppPaletteStyle.toMiuixPaletteStyle(): ThemePaletteStyle = when (this) {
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

private fun AppColorSpec.toMiuixColorSpec(): ThemeColorSpec =
    if (isSpec2025) ThemeColorSpec.Spec2025 else ThemeColorSpec.Spec2021

private fun AppPaletteStyle.toMochiPaletteStyle(): MochiPaletteStyle = when (this) {
    AppPaletteStyle.TONAL_SPOT -> MochiPaletteStyle.TonalSpot
    AppPaletteStyle.NEUTRAL, AppPaletteStyle.MONOCHROME -> MochiPaletteStyle.Neutral
    AppPaletteStyle.VIBRANT, AppPaletteStyle.RAINBOW -> MochiPaletteStyle.Vibrant
    AppPaletteStyle.EXPRESSIVE, AppPaletteStyle.FRUIT_SALAD -> MochiPaletteStyle.Expressive
    AppPaletteStyle.FIDELITY -> MochiPaletteStyle.Fidelity
    AppPaletteStyle.CONTENT -> MochiPaletteStyle.Content
}

internal fun resolveSystemMonetSeed(context: Context): Color {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            val argb = context.getColor(android.R.color.system_accent1_500)
            return Color(argb)
        }
    }
    return Color(0xFF2196F3)
}

internal fun adjustSeedForStyleAndSpec(
    seed: Color,
    style: AppPaletteStyle,
    spec: AppColorSpec
): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(seed.toArgb(), hsv)
    when (style) {
        AppPaletteStyle.MONOCHROME -> hsv[1] = 0f
        AppPaletteStyle.NEUTRAL -> hsv[1] = (hsv[1] * 0.25f).coerceIn(0f, 0.25f)
        AppPaletteStyle.VIBRANT -> hsv[1] = (hsv[1] * 1.25f).coerceIn(0.45f, 1f)
        AppPaletteStyle.EXPRESSIVE -> {
            hsv[0] = (hsv[0] + 18f) % 360f
            hsv[1] = (hsv[1] * 1.15f).coerceIn(0.35f, 1f)
        }
        AppPaletteStyle.RAINBOW -> {
            hsv[0] = (hsv[0] + 35f) % 360f
            hsv[1] = (hsv[1] * 1.30f).coerceIn(0.60f, 1f)
        }
        AppPaletteStyle.FRUIT_SALAD -> {
            hsv[0] = (hsv[0] + 310f) % 360f
            hsv[1] = (hsv[1] * 1.20f).coerceIn(0.50f, 1f)
        }
        AppPaletteStyle.FIDELITY, AppPaletteStyle.CONTENT, AppPaletteStyle.TONAL_SPOT -> Unit
    }
    when {
        spec.contrastLevel >= 0.65 -> hsv[1] = if (style == AppPaletteStyle.MONOCHROME) 0f else (hsv[1] * 1.18f).coerceAtMost(1f)
        spec.contrastLevel <= -0.20 -> hsv[1] = (hsv[1] * 0.72f).coerceIn(0f, 0.85f)
    }
    return Color(AndroidColor.HSVToColor(hsv))
}

internal fun computeStyledMochiScheme(
    seed: Color,
    style: AppPaletteStyle,
    spec: AppColorSpec,
    dark: Boolean
): MochiColorScheme {
    val base = if (dark) {
        ui.feice.mochi.theme.darkColorScheme(
            keyColor = seed,
            style = style.toMochiPaletteStyle(),
            contrastLevel = spec.contrastLevel
        )
    } else {
        ui.feice.mochi.theme.lightColorScheme(
            keyColor = seed,
            style = style.toMochiPaletteStyle(),
            contrastLevel = spec.contrastLevel
        )
    }
    return when (style) {
        AppPaletteStyle.MONOCHROME -> {
            fun desat(c: Color): Color {
                val hsv = FloatArray(3)
                AndroidColor.colorToHSV(c.toArgb(), hsv)
                hsv[1] = 0f
                return Color(AndroidColor.HSVToColor(c.alpha.let { (it * 255).toInt() }, hsv))
            }
            base.copy(
                primary = desat(base.primary),
                primaryContainer = desat(base.primaryContainer),
                secondary = desat(base.secondary),
                secondaryContainer = desat(base.secondaryContainer),
                tertiary = desat(base.tertiary),
                tertiaryContainer = desat(base.tertiaryContainer),
                background = desat(base.background),
                surface = desat(base.surface),
                surfaceContainerLowest = desat(base.surfaceContainerLowest),
                surfaceContainerLow = desat(base.surfaceContainerLow),
                surfaceContainer = desat(base.surfaceContainer),
                surfaceContainerHigh = desat(base.surfaceContainerHigh),
                surfaceContainerHighest = desat(base.surfaceContainerHighest)
            )
        }
        AppPaletteStyle.RAINBOW, AppPaletteStyle.FRUIT_SALAD -> {
            fun rotateHue(c: Color, deg: Float): Color {
                val hsv = FloatArray(3)
                AndroidColor.colorToHSV(c.toArgb(), hsv)
                hsv[0] = (hsv[0] + deg + 360f) % 360f
                hsv[1] = (hsv[1] * 1.12f).coerceIn(0f, 1f)
                return Color(AndroidColor.HSVToColor(hsv))
            }
            val secShift = if (style == AppPaletteStyle.RAINBOW) 75f else -65f
            val tertShift = if (style == AppPaletteStyle.RAINBOW) 150f else 110f
            base.copy(
                secondary = rotateHue(base.secondary, secShift),
                secondaryContainer = rotateHue(base.secondaryContainer, secShift),
                tertiary = rotateHue(base.tertiary, tertShift),
                tertiaryContainer = rotateHue(base.tertiaryContainer, tertShift)
            )
        }
        else -> base
    }
}

@Composable
actual fun platformAccentColor(): Color = when (LocalUiStyle.current) {
    UiStyle.MIUIX -> MiuixTheme.colorScheme.primary
    UiStyle.COUI -> couiAccentColor()
    UiStyle.MD3 -> MochiTheme.colorScheme.primary
}

@Composable
actual fun platformErrorColor(): Color = when (LocalUiStyle.current) {
    UiStyle.MIUIX -> Color(0xFFD93F3C)
    UiStyle.COUI -> couiErrorColor()
    UiStyle.MD3 -> MochiTheme.colorScheme.error
}

@Composable
actual fun platformSurfaceColor(): Color = when (LocalUiStyle.current) {
    UiStyle.MIUIX -> MiuixTheme.colorScheme.surface
    UiStyle.COUI -> couiSurfaceColor()
    UiStyle.MD3 -> MaterialTheme.colorScheme.surface
}

@Composable
actual fun platformSecondaryIconColor(): Color = when (LocalUiStyle.current) {
    UiStyle.MIUIX -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    UiStyle.COUI -> io.github.suqi8.coui.kmp.theme.COUITheme.colorScheme.labelSecondary
    UiStyle.MD3 -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
actual fun PlatformIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier,
    tint: Color?
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> MiuixIcon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint ?: MiuixTheme.colorScheme.onBackground,
            modifier = modifier
        )

        UiStyle.COUI -> CouiIcon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )

        UiStyle.MD3 -> Md3Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint ?: MaterialTheme.colorScheme.onSurface,
            modifier = modifier
        )
    }
}

@Composable
actual fun PlatformIconButton(
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> MiuixIconButton(onClick = onClick, modifier = modifier, content = content)
        UiStyle.COUI -> CouiIconButton(onClick = onClick, modifier = modifier, content = content)
        UiStyle.MD3 -> Md3IconButton(onClick = onClick, modifier = modifier, content = content)
    }
}

@Composable
actual fun PlatformText(
    text: String,
    modifier: Modifier,
    fontSizeSp: Int,
    bold: Boolean,
    secondary: Boolean,
    accent: Boolean,
    customColor: Color?,
    maxLines: Int
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> MiuixText(
            text = text,
            modifier = modifier,
            fontSize = fontSizeSp.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            color = customColor ?: when {
                accent -> MiuixTheme.colorScheme.primary
                secondary -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                else -> MiuixTheme.colorScheme.onSurface
            }
        )

        UiStyle.COUI -> CouiText(
            text = text,
            modifier = modifier,
            fontSizeSp = fontSizeSp,
            bold = bold,
            secondary = secondary,
            accent = accent,
            customColor = customColor,
            maxLines = maxLines
        )

        UiStyle.MD3 -> {
            val cs = MochiTheme.colorScheme
            val baseStyle = MochiTheme.textStyles.body
            MochiText(
                text = text,
                modifier = modifier,
                style = baseStyle.copy(
                    fontSize = fontSizeSp.sp,
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
                ),
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                color = customColor ?: when {
                    accent -> cs.primary
                    secondary -> cs.onSurfaceVariant
                    else -> cs.onSurface
                }
            )
        }
    }
}

@Composable
actual fun PlatformStyleThemeHost(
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
    val miuixMode = when {
        monetEnabled && settings.themeMode == ThemeMode.LIGHT -> ColorSchemeMode.MonetLight
        monetEnabled && settings.themeMode == ThemeMode.DARK -> ColorSchemeMode.MonetDark
        monetEnabled -> ColorSchemeMode.MonetSystem
        settings.themeMode == ThemeMode.LIGHT -> ColorSchemeMode.Light
        settings.themeMode == ThemeMode.DARK -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.System
    }
    val miuixController = remember(miuixMode, monetEnabled, tunedSeed, settings.colorSpec, settings.paletteStyle) {
        MiuixThemeController(
            colorSchemeMode = miuixMode,
            keyColor = if (monetEnabled) tunedSeed else null,
            colorSpec = settings.colorSpec.toMiuixColorSpec(),
            paletteStyle = settings.paletteStyle.toMiuixPaletteStyle()
        )
    }

    val rawMochiColors = remember(monetEnabled, tunedSeed, settings.paletteStyle, settings.colorSpec, effectiveDark) {
        if (monetEnabled) {
            computeStyledMochiScheme(tunedSeed, settings.paletteStyle, settings.colorSpec, effectiveDark)
        } else {
            val neutralSeed = Color(0xFF0D84FF)
            if (effectiveDark) {
                ui.feice.mochi.theme.darkColorScheme(
                    keyColor = neutralSeed,
                    style = MochiPaletteStyle.Neutral,
                    contrastLevel = 0.0
                ).copy(
                    primary = Color(0xFF4D9EFF),
                    primaryContainer = Color(0xFF1A3A66),
                    onPrimaryContainer = Color(0xFFD6E6FF),
                    secondary = Color(0xFF8FB4E8),
                    secondaryContainer = Color(0xFF232C3B),
                    background = Color(0xFF0E0F12),
                    surface = Color(0xFF15171C),
                    surfaceContainerLowest = Color(0xFF101216),
                    surfaceContainerLow = Color(0xFF181B21),
                    surfaceContainer = Color(0xFF1E222A),
                    surfaceContainerHigh = Color(0xFF262B35),
                    surfaceContainerHighest = Color(0xFF2E3440)
                )
            } else {
                ui.feice.mochi.theme.lightColorScheme(
                    keyColor = neutralSeed,
                    style = MochiPaletteStyle.Neutral,
                    contrastLevel = 0.0
                ).copy(
                    primary = Color(0xFF0D84FF),
                    primaryContainer = Color(0xFFDCEBFF),
                    onPrimaryContainer = Color(0xFF062E5C),
                    secondary = Color(0xFF536B8A),
                    secondaryContainer = Color(0xFFE7ECF4),
                    background = Color(0xFFF6F7F9),
                    surface = Color(0xFFFFFFFF),
                    surfaceContainerLowest = Color(0xFFFFFFFF),
                    surfaceContainerLow = Color(0xFFF2F4F7),
                    surfaceContainer = Color(0xFFECEFF4),
                    surfaceContainerHigh = Color(0xFFE4E8EF),
                    surfaceContainerHighest = Color(0xFFDCE1EA)
                )
            }
        }
    }
    val mochiColors = rawMochiColors
    val mochiMaterials = remember(
        settings.enableTopBarBlur,
        settings.enableBottomBarBlur
    ) {
        val base = MochiMaterials()
        val scrollEdge = MochiScrollEdge(
            blur = 0.dp,
            fill = if (settings.enableTopBarBlur) 0.90f else 0.98f,
            fillDark = if (settings.enableTopBarBlur) 0.88f else 0.98f
        )
        base.copy(bar = null, scrollEdge = scrollEdge)
    }

    val md3ColorScheme = remember(
        context,
        effectiveDark,
        monetEnabled,
        mochiColors
    ) {
        val base = if (settings.enableMonet && customKeyColor == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (effectiveDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (effectiveDark) darkColorScheme() else lightColorScheme()
        }
        if (monetEnabled) {
            base.copy(
                primary = mochiColors.primary,
                onPrimary = mochiColors.onPrimary,
                primaryContainer = mochiColors.primaryContainer,
                onPrimaryContainer = mochiColors.onPrimaryContainer,
                inversePrimary = mochiColors.inversePrimary,
                secondary = mochiColors.secondary,
                onSecondary = mochiColors.onSecondary,
                secondaryContainer = mochiColors.secondaryContainer,
                onSecondaryContainer = mochiColors.onSecondaryContainer,
                tertiary = mochiColors.tertiary,
                onTertiary = mochiColors.onTertiary,
                tertiaryContainer = mochiColors.tertiaryContainer,
                onTertiaryContainer = mochiColors.onTertiaryContainer,
                background = mochiColors.background,
                onBackground = mochiColors.onBackground,
                surface = mochiColors.surface,
                onSurface = mochiColors.onSurface,
                surfaceVariant = mochiColors.surfaceVariant,
                onSurfaceVariant = mochiColors.onSurfaceVariant,
                surfaceContainerLowest = mochiColors.surfaceContainerLowest,
                surfaceContainerLow = mochiColors.surfaceContainerLow,
                surfaceContainer = mochiColors.surfaceContainer,
                surfaceContainerHigh = mochiColors.surfaceContainerHigh,
                surfaceContainerHighest = mochiColors.surfaceContainerHighest,
                outline = mochiColors.outline,
                outlineVariant = mochiColors.outlineVariant
            )
        } else {
            base
        }
    }

    when (settings.uiStyle) {
        UiStyle.MIUIX -> {
            var miuixToast by remember { mutableStateOf<MiuixToastMessage?>(null) }
            var nextId by remember { mutableLongStateOf(0L) }
            LaunchedEffect(miuixToast?.id) {
                if (miuixToast != null) {
                    delay(2000)
                    miuixToast = null
                }
            }
            MiuixTheme(controller = miuixController) {
                CompositionLocalProvider(
                    LocalMiuixToastTrigger provides { text ->
                        nextId++
                        miuixToast = MiuixToastMessage(nextId, text)
                    },
                    LocalMiuixBarMochiConfig provides MiuixBarMochiConfig(mochiColors, mochiMaterials)
                ) {
                    Box(modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)) {
                        content()
                        AnimatedVisibility(
                            visible = miuixToast != null,
                            enter = MotionPromptSpecs.scaleEnter(),
                            exit = MotionPromptSpecs.scaleExit(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 56.dp, start = 24.dp, end = 24.dp)
                                .zIndex(10f)
                        ) {
                            miuixToast?.let { toast ->
                                Box(
                                    modifier = Modifier
                                        .shadow(8.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(MiuixTheme.colorScheme.primaryContainer)
                                ) {
                                    MiuixText(
                                        text = toast.text,
                                        color = MiuixTheme.colorScheme.onPrimaryContainer,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        UiStyle.COUI -> CouiThemeHost(settings = settings, content = content)

        UiStyle.MD3 -> {
            MaterialTheme(colorScheme = md3ColorScheme) {
                MochiTheme(
                    colors = mochiColors,
                    materials = mochiMaterials
                ) {
                    val mochiToast = rememberMochiToastState()
                    val backdropHolder = remember { mutableStateOf<MochiSheetState?>(null) }
                    ProvideMochiOverscroll {
                        CompositionLocalProvider(
                            LocalMochiToastStateHost provides mochiToast,
                            LocalMochiSheetBackdropHolder provides backdropHolder
                        ) {
                            Box(modifier = Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
                                content()
                                MochiToastHost(mochiToast)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
actual fun PlatformBackdropRoot(
    bottomInset: Dp,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> {
            CompositionLocalProvider(
                LocalMochiBackdrop provides null,
                LocalBottomLayerBackdrop provides null
            ) {
                Box(modifier = modifier.fillMaxSize()) {
                    content()
                }
            }
        }

        UiStyle.COUI -> CouiBackdropRoot(modifier = modifier, content = content)

        UiStyle.MD3 -> {
            val activeSheetState = LocalMochiSheetBackdropHolder.current?.value
            CompositionLocalProvider(
                LocalMochiBottomBarInset provides bottomInset,
                LocalMochiBackdrop provides null,
                LocalBottomLayerBackdrop provides null
            ) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .let { base ->
                            if (activeSheetState != null) base.mochiSheetBackdrop(activeSheetState) else base
                        }
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
actual fun rememberPlatformGlassSourceModifier(): Modifier = Modifier

@Composable
actual fun rememberPlatformToast(): (String) -> Unit {
    val style = LocalUiStyle.current
    val mochiToast = LocalMochiToastStateHost.current
    val miuixTrigger = LocalMiuixToastTrigger.current
    val couiTrigger = LocalCouiToastTrigger.current
    return remember(style, mochiToast, miuixTrigger, couiTrigger) {
        { message ->
            when (style) {
                UiStyle.MD3 -> mochiToast?.show(message) ?: Unit
                UiStyle.MIUIX -> miuixTrigger(message)
                UiStyle.COUI -> couiTrigger(message)
            }
        }
    }
}

@Composable
actual fun PlatformLazyScaffold(
    title: String,
    modifier: Modifier,
    subtitle: String?,
    compactTitle: Boolean,
    onBack: (() -> Unit)?,
    bottomInnerPadding: Dp,
    listState: LazyListState,
    content: LazyListScope.() -> Unit
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> {
            val settings = LocalAppSettings.current
            val systemDark = isSystemInDarkTheme()
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val scrollBehavior = MiuixScrollBehavior()
            val topFrosted = settings.enableTopBarBlur
            val topBg = MiuixTheme.colorScheme.background
            val topBarSurface = MiuixTheme.colorScheme.surface

            if (settings.enableFloatingTopBar) {
                val statusTop = androidx.compose.foundation.layout.WindowInsets.statusBars
                    .asPaddingValues()
                    .calculateTopPadding()
                val pillShape = RoundedCornerShape(24.dp)
                val pillFill = if (topFrosted) topBarSurface.copy(alpha = if (dark) 0.86f else 0.90f) else topBarSurface
                val rimBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (dark) 0.18f else 0.72f),
                        MiuixTheme.colorScheme.outline.copy(alpha = 0.30f)
                    )
                )
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .background(topBg)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical()
                            .padding(horizontal = 14.dp),
                        contentPadding = PaddingValues(
                            top = statusTop + 76.dp,
                            bottom = bottomInnerPadding + 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        overscrollEffect = null,
                        content = content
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
                                            topBg.copy(alpha = 0.94f),
                                            topBg.copy(alpha = 0.62f),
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
                            .background(pillFill, pillShape)
                            .border(BorderStroke(0.75.dp, rimBrush), pillShape)
                            .padding(horizontal = if (onBack != null) 8.dp else 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onBack != null) {
                            MiuixIconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                                MiuixIcon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "返回",
                                    tint = MiuixTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            MiuixText(
                                text = title,
                                color = MiuixTheme.colorScheme.onBackground,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                MiuixText(
                                    text = subtitle,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                MiuixScaffold(
                    modifier = modifier,
                    contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Horizontal),
                    topBar = {
                        val navIcon: @Composable () -> Unit = {
                            if (onBack != null) {
                                MiuixIconButton(
                                    onClick = onBack,
                                    modifier = Modifier.padding(start = 8.dp)
                                ) {
                                    MiuixIcon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "返回",
                                        tint = MiuixTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                        val barColor = if (topFrosted) topBarSurface.copy(alpha = 0.92f) else topBg
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (compactTitle) {
                                MiuixSmallTopAppBar(
                                    title = title,
                                    color = barColor,
                                    scrollBehavior = scrollBehavior,
                                    navigationIcon = navIcon
                                )
                            } else {
                                MiuixTopAppBar(
                                    title = title,
                                    color = barColor,
                                    scrollBehavior = scrollBehavior,
                                    navigationIcon = navIcon
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .padding(horizontal = 14.dp),
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = bottomInnerPadding + 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        overscrollEffect = null,
                        content = content
                    )
                }
            }
        }

        UiStyle.COUI -> CouiLazyScaffold(
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            compactTitle = compactTitle,
            onBack = onBack,
            bottomInnerPadding = bottomInnerPadding,
            listState = listState,
            content = content
        )

        UiStyle.MD3 -> {
            val settings = LocalAppSettings.current
            val systemDark = isSystemInDarkTheme()
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val navIcon: (@Composable () -> Unit)? = onBack?.let { backAction ->
                { MochiBackButton(onClick = backAction) }
            }
            val mochiCs = MochiTheme.colorScheme
            val md3Bg = MochiDefaults.groupedBackground()
            val topFrosted = settings.enableTopBarBlur
            if (settings.enableFloatingTopBar) {
                val statusTop = androidx.compose.foundation.layout.WindowInsets.statusBars
                    .asPaddingValues()
                    .calculateTopPadding()
                val pillShape = RoundedCornerShape(24.dp)
                val pillFill = if (topFrosted) mochiCs.surfaceContainer.copy(alpha = if (dark) 0.86f else 0.90f) else mochiCs.surfaceContainer
                val rimBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (dark) 0.18f else 0.72f),
                        mochiCs.outlineVariant.copy(alpha = 0.35f)
                    )
                )
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .background(md3Bg)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        contentPadding = PaddingValues(
                            top = statusTop + 76.dp,
                            bottom = bottomInnerPadding + 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = content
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
                                            md3Bg.copy(alpha = 0.94f),
                                            md3Bg.copy(alpha = 0.62f),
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
                            .background(pillFill, pillShape)
                            .border(BorderStroke(0.75.dp, rimBrush), pillShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (onBack != null) {
                            MochiBackButton(onClick = onBack)
                        }
                        MochiText(
                            text = title,
                            color = mochiCs.onSurface,
                            style = MochiTheme.textStyles.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else if (compactTitle) {
                MochiLazyCompactTitleScaffold(
                    title = title,
                    subtitle = subtitle,
                    modifier = modifier,
                    listState = listState,
                    navigationIcon = navIcon,
                    content = content
                )
            } else {
                MochiLazyLargeTitleScaffold(
                    title = title,
                    subtitle = subtitle,
                    modifier = modifier,
                    listState = listState,
                    navigationIcon = navIcon,
                    content = content
                )
            }
        }
    }
}

@Composable
actual fun PlatformGroupedSection(
    header: String?,
    footer: String?,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> Column(modifier = modifier.fillMaxWidth()) {
            if (!header.isNullOrBlank()) {
                MiuixSmallTitle(text = header)
            }
            MiuixCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = MotionPromptSpecs.interruptibleSpring())
            ) {
                content()
            }
            if (!footer.isNullOrBlank()) {
                MiuixText(
                    text = footer,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        UiStyle.COUI -> CouiGroupedSection(
            header = header,
            footer = footer,
            modifier = modifier,
            content = content
        )

        UiStyle.MD3 -> MochiListSection(
            modifier = modifier.animateContentSize(animationSpec = MotionPromptSpecs.interruptibleSpring()),
            header = header,
            footer = footer,
            content = content
        )
    }
}

@Composable
actual fun PlatformGroupedRow(
    title: String,
    modifier: Modifier,
    subtitle: String?,
    value: String?,
    icon: ImageVector?,
    iconTileColor: Color?,
    statusBadge: String?,
    chevron: Boolean,
    onClick: (() -> Unit)?
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> MiuixArrowPreference(
            title = title,
            summary = subtitle,
            modifier = modifier,
            startAction = icon?.let {
                {
                    MiuixIcon(
                        imageVector = it,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp).size(22.dp),
                        tint = iconTileColor ?: MiuixTheme.colorScheme.onBackground
                    )
                }
            },
            endActions = {
                val displayBadge = statusBadge ?: value
                if (!displayBadge.isNullOrBlank()) {
                    MiuixText(
                        text = displayBadge,
                        fontSize = 12.sp,
                        color = if (statusBadge != null) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            },
            onClick = onClick
        )

        UiStyle.COUI -> CouiGroupedRow(
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            value = value,
            icon = icon,
            iconTileColor = iconTileColor,
            statusBadge = statusBadge,
            chevron = chevron,
            onClick = onClick
        )

        UiStyle.MD3 -> MochiListRow(
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            value = value,
            chevron = chevron,
            onClick = onClick,
            leading = icon?.let { vector ->
                { MochiLeadingIconTile(icon = vector, tileColor = iconTileColor) }
            },
            status = statusBadge?.let { badge ->
                { MochiListStatusChip(badge) }
            }
        )
    }
}

@Composable
private fun MochiLeadingIconTile(
    icon: ImageVector,
    tileColor: Color?
) {
    val bg = tileColor ?: MochiTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(MochiListDefaults.LeadingSize)
            .background(bg, MochiRoundedRectangle(MochiListDefaults.LeadingCorner)),
        contentAlignment = Alignment.Center
    ) {
        Md3Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
actual fun PlatformSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector?,
    iconTileColor: Color?,
    summary: String?
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> MiuixSwitchPreference(
            title = title,
            summary = summary,
            startAction = icon?.let {
                {
                    val tint by animateColorAsState(
                        targetValue = if (checked) (iconTileColor ?: MiuixTheme.colorScheme.primary) else MiuixTheme.colorScheme.onBackground,
                        animationSpec = MotionPromptSpecs.switchSpec()
                    )
                    MiuixIcon(
                        imageVector = it,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp).size(22.dp),
                        tint = tint
                    )
                }
            },
            checked = checked,
            onCheckedChange = onCheckedChange
        )

        UiStyle.COUI -> CouiSwitchRow(
            title = title,
            checked = checked,
            onCheckedChange = onCheckedChange,
            icon = icon,
            iconTileColor = iconTileColor,
            summary = summary
        )

        UiStyle.MD3 -> {
            val animatedBg by animateColorAsState(
                targetValue = if (checked) {
                    iconTileColor ?: MochiTheme.colorScheme.primary
                } else {
                    MochiTheme.colorScheme.outlineVariant
                },
                animationSpec = MotionPromptSpecs.switchSpec()
            )
            MochiListRow(
                title = title,
                subtitle = summary,
                leading = icon?.let { vector ->
                    { MochiLeadingIconTile(icon = vector, tileColor = animatedBg) }
                },
                trailing = {
                    MochiSwitch(
                        checked = checked,
                        onCheckedChange = onCheckedChange
                    )
                }
            )
        }
    }
}

@Composable
actual fun PlatformSliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    summary: String?,
    icon: ImageVector?,
    iconTileColor: Color?,
    enabled: Boolean
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> MiuixSliderPreference(
            title = title,
            summary = summary,
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            startAction = icon?.let {
                {
                    MiuixIcon(
                        imageVector = it,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp).size(22.dp),
                        tint = iconTileColor ?: MiuixTheme.colorScheme.onBackground
                    )
                }
            },
            endActions = {
                MiuixText(
                    text = valueLabel,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.primary
                )
            }
        )

        UiStyle.COUI -> CouiSliderRow(
            title = title,
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            valueLabel = valueLabel,
            summary = summary,
            icon = icon,
            iconTileColor = iconTileColor,
            enabled = enabled
        )

        UiStyle.MD3 -> Column(modifier = Modifier.fillMaxWidth()) {
            MochiListRow(
                title = title,
                subtitle = summary,
                value = valueLabel,
                chevron = false,
                leading = icon?.let { vector ->
                    { MochiLeadingIconTile(icon = vector, tileColor = iconTileColor) }
                }
            )
            Md3Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
actual fun PlatformColorPalettePicker(
    selectedColorArgb: Long,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier
) {
    val activeAccent = platformAccentColor()
    val effectiveColor = remember(selectedColorArgb, activeAccent) {
        if (selectedColorArgb != 0L) Color(selectedColorArgb) else activeAccent
    }
    var showFullPalette by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val richAnim = LocalAppSettings.current.enableRichAnimations
            val selectedIndex = MonetPresetColors.indexOfFirst { it.argb == selectedColorArgb }
            MonetPresetColors.forEachIndexed { idx, preset ->
                val isSelected = selectedColorArgb == preset.argb
                val circleColor = if (preset.argb == 0L) activeAccent else Color(preset.argb)
                val distance = if (selectedIndex >= 0) kotlin.math.abs(idx - selectedIndex) else 99
                // #1-243 Magnet select: active swatch scales 1.18x while adjacent items softly compress/nudge.
                val targetScale = when {
                    !richAnim -> 1f
                    isSelected -> 1.18f
                    distance == 1 -> 0.94f
                    else -> 1f
                }
                val magnetScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = spring(dampingRatio = 0.636f, stiffness = 480f),
                    label = "magnet-swatch-scale"
                )
                val targetShiftX = when {
                    !richAnim || selectedIndex < 0 || isSelected -> 0f
                    distance == 1 && idx < selectedIndex -> -3f
                    distance == 1 && idx > selectedIndex -> 3f
                    else -> 0f
                }
                val magnetShiftX by animateFloatAsState(
                    targetValue = targetShiftX,
                    animationSpec = spring(dampingRatio = 0.636f, stiffness = 460f),
                    label = "magnet-swatch-shift"
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = magnetScale
                            scaleY = magnetScale
                            translationX = magnetShiftX
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onColorSelected(preset.argb) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(circleColor.copy(alpha = if (preset.argb == 0L) 0.18f else 1f))
                            .then(
                                if (isSelected) {
                                    Modifier.border(2.5.dp, activeAccent, CircleShape)
                                } else {
                                    Modifier.border(1.dp, Color(0x33888888), CircleShape)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            preset.argb == 0L -> Md3Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = preset.name,
                                tint = activeAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            isSelected -> Md3Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = preset.name,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    PlatformText(
                        text = preset.name,
                        fontSizeSp = 10,
                        bold = isSelected,
                        accent = isSelected,
                        secondary = !isSelected,
                        maxLines = 1
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformText(
                text = if (selectedColorArgb == 0L) {
                    "当前来源：系统动态壁纸 / 主题默认"
                } else {
                    val hex = (selectedColorArgb and 0xFFFFFFL).toString(16).uppercase().padStart(6, '0')
                    "当前强调色：#$hex"
                },
                fontSizeSp = 12,
                secondary = true
            )
            PlatformText(
                text = if (showFullPalette) "收起色谱" else "自由取色板",
                fontSizeSp = 12,
                bold = true,
                accent = true,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showFullPalette = !showFullPalette }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        AnimatedVisibility(
            visible = showFullPalette,
            enter = MotionPromptSpecs.scaleEnter(),
            exit = MotionPromptSpecs.scaleExit()
        ) {
            MiuixColorPalette(
                color = effectiveColor,
                onColorChanged = { chosen ->
                    val argb = (chosen.toArgb().toLong() and 0xFFFFFFL) or 0xFF000000L
                    onColorSelected(argb)
                },
                rows = 6,
                hueColumns = 12,
                includeGrayColumn = true,
                showPreview = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
actual fun PlatformEmptyState(
    title: String,
    icon: ImageVector,
    modifier: Modifier,
    message: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    when (LocalUiStyle.current) {
        UiStyle.MD3 -> MochiEmptyState(
            title = title,
            message = message,
            modifier = modifier,
            icon = {
                Md3Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MochiTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
            },
            action = if (!actionLabel.isNullOrBlank() && onAction != null) {
                {
                    MochiButton(
                        onClick = onAction,
                        style = MochiButtonStyle.Tonal
                    ) {
                        MochiText(actionLabel)
                    }
                }
            } else null
        )

        UiStyle.COUI -> CouiEmptyState(
            title = title,
            icon = icon,
            modifier = modifier,
            message = message,
            actionLabel = actionLabel,
            onAction = onAction
        )

        UiStyle.MIUIX -> MiuixCard(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiuixIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(42.dp)
                )
                MiuixText(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                if (!message.isNullOrBlank()) {
                    MiuixText(
                        text = message,
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                if (!actionLabel.isNullOrBlank() && onAction != null) {
                    MiuixTextButton(
                        text = actionLabel,
                        onClick = onAction,
                        colors = MiuixButtonDefaults.textButtonColorsPrimary()
                    )
                }
            }
        }
    }
}

@Composable
actual fun PlatformSegmentedTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier
) {
    val immutable = remember(items) { items.toImmutableList() }
    val safeIndex = selectedIndex.coerceIn(0, (immutable.size - 1).coerceAtLeast(0))
    when (LocalUiStyle.current) {
        UiStyle.MD3 -> MochiSegmentedControl(
            selectedIndex = safeIndex,
            onSelect = onSelected,
            items = immutable,
            modifier = modifier
        )

        UiStyle.COUI -> CouiSegmentedTabs(
            items = items,
            selectedIndex = safeIndex,
            onSelected = onSelected,
            modifier = modifier
        )

        UiStyle.MIUIX -> {
            if (items.isEmpty()) return
            val cs = MiuixTheme.colorScheme
            BoxWithConstraints(
                modifier = modifier
                    .fillMaxWidth()
                    .height(MotionPromptSpecs.SegmentedHeight)
                    .clip(RoundedCornerShape(MotionPromptSpecs.SegmentedContainerRadius))
                    .background(cs.surfaceVariant.copy(alpha = 0.72f))
                    .semantics { selectableGroup() }
                    .padding(4.dp)
            ) {
                val segmentWidth = maxWidth / items.size
                val thumbOffset by animateDpAsState(
                    targetValue = segmentWidth * safeIndex,
                    animationSpec = MotionPromptSpecs.segmentedSpec()
                )
                Box(
                    modifier = Modifier
                        .offset(x = thumbOffset)
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .shadow(2.dp, RoundedCornerShape(MotionPromptSpecs.SegmentedThumbRadius))
                        .clip(RoundedCornerShape(MotionPromptSpecs.SegmentedThumbRadius))
                        .background(cs.primary)
                )
                Row(modifier = Modifier.fillMaxSize()) {
                    items.forEachIndexed { idx, label ->
                        val selected = idx == safeIndex
                        val textColor by animateColorAsState(
                            targetValue = if (selected) cs.onPrimary else cs.onSurfaceVariantSummary,
                            animationSpec = MotionPromptSpecs.segmentedSpec()
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelected(idx) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            MiuixText(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
actual fun PlatformActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    variant: ActionButtonVariant
) {
    when (LocalUiStyle.current) {
        UiStyle.MD3 -> {
            val behavior = MochiButtonDefaults.behavior()
            val style = when (variant) {
                ActionButtonVariant.Filled -> MochiButtonStyle.Filled
                ActionButtonVariant.Tonal -> MochiButtonStyle.Tonal
                ActionButtonVariant.Outlined -> MochiButtonStyle.Outlined
                ActionButtonVariant.Glass -> MochiButtonStyle.ProminentGlass
            }
            MochiButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                style = style,
                behavior = behavior
            ) {
                MochiText(text)
            }
        }

        UiStyle.COUI -> CouiActionButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            variant = variant
        )

        UiStyle.MIUIX -> {
            when (variant) {
                ActionButtonVariant.Filled, ActionButtonVariant.Glass -> MiuixButton(
                    onClick = onClick,
                    modifier = modifier,
                    enabled = enabled,
                    colors = MiuixButtonDefaults.buttonColorsPrimary()
                ) {
                    MiuixText(text = text, color = MiuixTheme.colorScheme.onPrimary)
                }

                ActionButtonVariant.Tonal, ActionButtonVariant.Outlined -> MiuixTextButton(
                    text = text,
                    onClick = onClick,
                    modifier = modifier,
                    enabled = enabled
                )
            }
        }
    }
}

@Composable
actual fun PlatformInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier,
    singleLine: Boolean,
    maxLines: Int
) {
    when (LocalUiStyle.current) {
        UiStyle.MD3 -> MochiTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            placeholder = placeholder,
            singleLine = singleLine,
            maxLines = maxLines
        )

        UiStyle.COUI -> CouiInputField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            modifier = modifier,
            singleLine = singleLine,
            maxLines = maxLines
        )

        UiStyle.MIUIX -> MiuixTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            label = placeholder,
            singleLine = singleLine,
            maxLines = maxLines,
            cornerRadius = 14.dp
        )
    }
}

@Composable
actual fun PlatformProgressBar(
    progress: Float,
    modifier: Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val smoothProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = MotionPromptSpecs.interruptibleSpring()
    )
    when (LocalUiStyle.current) {
        UiStyle.MD3 -> MochiProgressBar(
            progress = smoothProgress,
            modifier = modifier,
            height = 6.dp
        )
        UiStyle.COUI -> CouiProgressBar(progress = smoothProgress, modifier = modifier)
        UiStyle.MIUIX -> MiuixLinearProgressIndicator(
            progress = smoothProgress,
            modifier = modifier.fillMaxWidth()
        )
    }
}

@Composable
actual fun PlatformActivityIndicator(modifier: Modifier) {
    when (LocalUiStyle.current) {
        UiStyle.MD3 -> MochiActivityIndicator(size = 22.dp, modifier = modifier)
        UiStyle.COUI -> CouiActivityIndicator(modifier = modifier)
        UiStyle.MIUIX -> MiuixInfiniteProgressIndicator(modifier = modifier.size(22.dp))
    }
}

@Composable
actual fun PlatformModalSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> {
            WindowBottomSheet(
                show = visible,
                title = title,
                cornerRadius = MotionPromptSpecs.SheetCornerRadius,
                onDismissRequest = onDismiss,
                content = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp)
                            .navigationBarsPadding()
                    ) {
                        content()
                    }
                }
            )
        }

        UiStyle.COUI -> CouiModalSheet(
            visible = visible,
            title = title,
            onDismiss = onDismiss,
            content = content
        )

        UiStyle.MD3 -> {
            val sheetState = rememberMochiSheetState()
            val backdropHolder = LocalMochiSheetBackdropHolder.current

            LaunchedEffect(visible) {
                if (visible) {
                    backdropHolder?.value = sheetState
                    sheetState.show()
                } else {
                    sheetState.hide()
                }
            }

            DisposableEffect(Unit) {
                onDispose {
                    if (backdropHolder?.value === sheetState) {
                        backdropHolder.value = null
                    }
                }
            }

            MochiSheet(
                state = sheetState,
                onDismiss = {
                    if (backdropHolder?.value === sheetState) {
                        backdropHolder.value = null
                    }
                    onDismiss()
                }
            ) {
                MochiSheetHeader(
                    title = title,
                    navigationIcon = {
                        MochiBarIconButton(
                            onClick = { sheetState.hide() },
                            modifier = Modifier.semantics { contentDescription = "关闭" }
                        ) {
                            Md3Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                )
                MochiSheetContent(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
actual fun PlatformBottomNavigation(
    tabs: List<NavTabSpec>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    floating: Boolean,
    liquidGlass: Boolean,
    modifier: Modifier
) {
    val style = LocalUiStyle.current
    val settings = LocalAppSettings.current
    val density = LocalDensity.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    if (style == UiStyle.COUI) {
        CouiBottomNavigation(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            floating = floating,
            materialBlur = settings.enableBottomBarBlur || liquidGlass,
            modifier = modifier
        )
        return
    }

    val bottomBlurBackdrop = LocalBottomLayerBackdrop.current
    val bottomBlurPx = with(density) { settings.bottomBarBlurRadius.coerceIn(4, 16).dp.toPx() }
    val supportsShaderBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val bottomBlurEnabled = settings.enableBottomBarBlur && supportsShaderBlur && bottomBlurBackdrop != null

    if (floating) {
        val mochiItems = remember(tabs) {
            tabs.map { tab ->
                MochiTabItem(
                    label = tab.label,
                    selectedIcon = { tint ->
                        Md3Icon(tab.selectedIcon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp))
                    },
                    icon = { tint ->
                        Md3Icon(tab.unselectedIcon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp))
                    }
                )
            }.toImmutableList()
        }
        val safeSelected = selectedIndex.coerceIn(0, (mochiItems.size - 1).coerceAtLeast(0))
        // Keep floating pill tightly sized to its 3 items; do NOT apply outer border/blur modifiers
        // to MochiTabBar (its root Box spans wider/taller for windowInsetsPadding before clipping its pill).
        val barSurface = when (style) {
            UiStyle.MIUIX -> MiuixTheme.colorScheme.surface
            UiStyle.COUI -> couiSurfaceColor()
            UiStyle.MD3 -> MochiTheme.colorScheme.surfaceContainer
        }
        val barModifier = modifier.padding(bottom = 6.dp)

        when (style) {
            UiStyle.MD3 -> {
                val md3Colors = MochiTabBarDefaults.colors(
                    container = when {
                        liquidGlass -> barSurface.copy(alpha = if (dark) 0.72f else 0.78f)
                        settings.enableBottomBarBlur -> barSurface.copy(alpha = 0.92f)
                        else -> barSurface
                    },
                    indicator = if (liquidGlass) {
                        MochiTheme.colorScheme.primary.copy(alpha = if (dark) 0.26f else 0.16f)
                    } else {
                        MochiTheme.colorScheme.primaryContainer
                    },
                    selectedContent = MochiTheme.colorScheme.primary,
                    content = MochiTheme.colorScheme.onSurfaceVariant
                )
                MochiTabBar(
                    selectedIndex = safeSelected,
                    onSelect = onSelect,
                    items = mochiItems,
                    colors = md3Colors,
                    modifier = barModifier,
                    material = null,
                    backdrop = null
                )
            }

            UiStyle.MIUIX -> {
                val miuixCs = MiuixTheme.colorScheme
                val cfg = LocalMiuixBarMochiConfig.current
                val barWrapper: @Composable () -> Unit = {
                    val tabColors = MochiTabBarDefaults.colors(
                        container = when {
                            liquidGlass -> miuixCs.surface.copy(alpha = if (dark) 0.72f else 0.78f)
                            settings.enableBottomBarBlur -> miuixCs.surface.copy(alpha = 0.92f)
                            else -> miuixCs.surface
                        },
                        indicator = if (liquidGlass) {
                            miuixCs.primary.copy(alpha = if (dark) 0.26f else 0.16f)
                        } else {
                            miuixCs.primaryContainer
                        },
                        selectedContent = if (liquidGlass) miuixCs.primary else miuixCs.onPrimaryContainer,
                        content = if (liquidGlass) miuixCs.onSurface else miuixCs.onSurfaceVariantSummary
                    )
                    MochiTabBar(
                        selectedIndex = safeSelected,
                        onSelect = onSelect,
                        items = mochiItems,
                        colors = tabColors,
                        modifier = barModifier,
                        material = null,
                        backdrop = null
                    )
                }
                if (cfg != null) {
                    MochiTheme(colors = cfg.colors, materials = cfg.materials) {
                        barWrapper()
                    }
                } else {
                    barWrapper()
                }
            }

            UiStyle.COUI -> Unit
        }
        return
    }

    when (style) {
        UiStyle.MIUIX -> {
            val baseSurface = MiuixTheme.colorScheme.surface
            val barColor = when {
                liquidGlass -> baseSurface.copy(alpha = if (dark) 0.76f else 0.84f)
                settings.enableBottomBarBlur -> baseSurface.copy(alpha = 0.94f)
                else -> baseSurface
            }
            MiuixNavigationBar(
                modifier = modifier,
                color = barColor,
                showDivider = true
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = selectedIndex == index
                    MiuixNavigationBarItem(
                        modifier = Modifier.weight(1f),
                        icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        label = tab.label,
                        selected = selected,
                        onClick = { onSelect(index) }
                    )
                }
            }
        }

        UiStyle.MD3 -> {
            val mochiCs = MochiTheme.colorScheme
            val containerColor = when {
                liquidGlass -> mochiCs.surfaceContainer.copy(alpha = if (dark) 0.76f else 0.84f)
                settings.enableBottomBarBlur -> mochiCs.surfaceContainer.copy(alpha = 0.94f)
                else -> mochiCs.surfaceContainer
            }
            Md3NavigationBar(
                modifier = modifier,
                containerColor = containerColor,
                windowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = selectedIndex == index
                    Md3NavigationBarItem(
                        selected = selected,
                        onClick = { onSelect(index) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = mochiCs.primary,
                            selectedTextColor = mochiCs.primary,
                            indicatorColor = mochiCs.secondaryContainer,
                            unselectedIconColor = mochiCs.onSurfaceVariant,
                            unselectedTextColor = mochiCs.onSurfaceVariant
                        ),
                        icon = {
                            Md3Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Md3Text(
                                text = tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        UiStyle.COUI -> Unit
    }
}

@Composable
actual fun PlatformPredictiveBackHandler(
    enabled: Boolean,
    onProgress: (Float) -> Unit,
    onBack: () -> Unit
) {
    if (!enabled) {
        BackHandler(enabled = true, onBack = onBack)
    } else {
        PredictiveBackHandler(enabled = true) { progress ->
            try {
                progress.collect { event ->
                    onProgress(event.progress)
                }
                onProgress(0f)
                onBack()
            } catch (_: CancellationException) {
                onProgress(0f)
            }
        }
    }
}

@Composable
actual fun rememberClipboardReader(): () -> String? {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        }
    }
}

@Composable
actual fun rememberClipboardWriter(): (String) -> Unit {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        { text ->
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("MediaGrab", text))
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun PlatformAuthWebView(
    url: String,
    cookieDomain: String,
    requiredCookieKeys: Set<String>,
    onCookiesCaptured: (Map<String, String>) -> Unit,
    modifier: Modifier,
    mobileViewport: Boolean
) {
    var captured by remember(url, cookieDomain) { mutableStateOf(false) }
    var loadProgress by remember(url) { mutableStateOf(0) }
    var useMobileUa by remember(url, mobileViewport) { mutableStateOf(mobileViewport) }
    var loadError by remember(url) { mutableStateOf<String?>(null) }
    var webViewRef by remember(url) { mutableStateOf<WebView?>(null) }
    var currentLoadedUrl by remember(url) { mutableStateOf(url) }
    val initialDomainCookies = remember(url, cookieDomain) {
        val cm = CookieManager.getInstance()
        val combined = listOfNotNull(cm.getCookie(cookieDomain), cm.getCookie(url)).joinToString("; ")
        CookieUtils.parseCookieHeader(combined)
    }

    fun isVerifiedAuthCapture(parsed: Map<String, String>): Boolean {
        if (!parsed.keys.any { it in requiredCookieKeys }) return false
        val lowerDomain = cookieDomain.lowercase()
        // Reject anonymous guest/visitor cookies across platforms that issue pre-login tokens.
        return when {
            "xiaohongshu" in lowerDomain -> {
                val hasIdToken = !parsed["id_token"].isNullOrBlank()
                val sessionChanged = !parsed["web_session"].isNullOrBlank() &&
                    parsed["web_session"] != initialDomainCookies["web_session"]
                val leftLoginPage = "/login" !in currentLoadedUrl.lowercase() && currentLoadedUrl != url
                hasIdToken || (sessionChanged && leftLoginPage) || (leftLoginPage && !parsed["a1"].isNullOrBlank() && !parsed["web_session"].isNullOrBlank())
            }
            "novelquickapp" in lowerDomain -> {
                listOf("sessionid", "sessionid_ss", "sid_tt").any { key ->
                    val v = parsed[key]
                    !v.isNullOrBlank() && v != initialDomainCookies[key]
                }
            }
            "iqiyi" in lowerDomain -> {
                val p1 = parsed["P00001"]
                !p1.isNullOrBlank() && p1.length >= 12 && p1 != initialDomainCookies["P00001"]
            }
            "youku" in lowerDomain -> {
                listOf("P_pck_rm", "_nk_").any { key ->
                    val v = parsed[key]
                    !v.isNullOrBlank() && v != initialDomainCookies[key]
                }
            }
            "qq.com" in lowerDomain -> {
                listOf("vqq_vusession", "p_skey").any { key ->
                    val v = parsed[key]
                    !v.isNullOrBlank() && v != initialDomainCookies[key]
                }
            }
            else -> true
        }
    }

    fun tryCollectCookies(): Boolean {
        if (captured) return true
        val cm = CookieManager.getInstance()
        val combinedRaw = buildList {
            cm.getCookie(cookieDomain)?.let { add(it) }
            cm.getCookie(url)?.let { add(it) }
            if (currentLoadedUrl.startsWith("http")) {
                cm.getCookie(currentLoadedUrl)?.let { add(it) }
            }
        }.joinToString("; ")
        val parsed = CookieUtils.parseCookieHeader(combinedRaw)
        if (isVerifiedAuthCapture(parsed)) {
            captured = true
            cm.flush()
            onCookiesCaptured(parsed)
            return true
        }
        return false
    }

    LaunchedEffect(url, cookieDomain) {
        while (!captured) {
            delay(950)
            tryCollectCookies()
        }
    }

    val desktopUa = remember {
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
    val mobileUa = remember {
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformText(
                text = if (loadError != null) "加载异常：$loadError" else if (useMobileUa) "移动验证视图" else "桌面验证视图",
                fontSizeSp = 11,
                secondary = loadError == null,
                accent = loadError != null,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlatformIconButton(
                    onClick = {
                        useMobileUa = !useMobileUa
                        webViewRef?.apply {
                            settings.userAgentString = if (useMobileUa) mobileUa else desktopUa
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            loadError = null
                            loadUrl(url)
                        }
                    }
                ) {
                    PlatformIcon(
                        imageVector = if (useMobileUa) Icons.Rounded.DesktopWindows else Icons.Rounded.PhoneAndroid,
                        contentDescription = "切换视图",
                        modifier = Modifier.size(18.dp)
                    )
                }
                PlatformIconButton(
                    onClick = {
                        loadError = null
                        webViewRef?.reload()
                    }
                ) {
                    PlatformIcon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            @Suppress("DEPRECATION")
                            databaseEnabled = true
                            loadsImagesAutomatically = true
                            javaScriptCanOpenWindowsAutomatically = true
                            setSupportMultipleWindows(true)
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            builtInZoomControls = true
                            displayZoomControls = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            userAgentString = if (useMobileUa) mobileUa else desktopUa
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                val tempWebView = WebView(view?.context ?: ctx)
                                tempWebView.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        child: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val next = request?.url?.toString().orEmpty()
                                        if (next.startsWith("http://") || next.startsWith("https://")) {
                                            view?.loadUrl(next)
                                        }
                                        return true
                                    }
                                }
                                transport.webView = tempWebView
                                resultMsg.sendToTarget()
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val reqUrl = request?.url?.toString().orEmpty()
                                val lowerReq = reqUrl.lowercase()
                                // Block custom app deep links (snssdk1128://, kwai://, intent://, etc.)
                                // so Chromium never fails with ERR_UNKNOWN_URL_SCHEME inside verify dialog.
                                return !(lowerReq.startsWith("http://") || lowerReq.startsWith("https://"))
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    loadError = error?.description?.toString()?.take(40) ?: "网络连接异常"
                                }
                            }

                            override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                                super.onPageFinished(view, loadedUrl)
                                if (!loadedUrl.isNullOrBlank()) {
                                    currentLoadedUrl = loadedUrl
                                }
                                loadProgress = 100
                                loadError = null
                                // Do NOT mutate CSS documentElement.style.zoom here: scaling CSS zoom
                                // offsets slider captcha boundingClientRect/touchmove drag coordinates.
                                tryCollectCookies()
                            }
                        }
                        loadUrl(url)
                    }
                },
                onRelease = { webView ->
                    if (webViewRef === webView) webViewRef = null
                    runCatching {
                        webView.stopLoading()
                        webView.destroy()
                    }
                }
            )

            if (loadProgress in 1..95) {
                PlatformProgressBar(
                    progress = loadProgress / 100f,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
actual fun PlatformVerifyChallengeDialog(
    visible: Boolean,
    title: String,
    url: String,
    cookieDomain: String,
    requiredCookieKeys: Set<String>,
    onDismiss: () -> Unit,
    onCookiesCaptured: (Map<String, String>) -> Unit,
    mobileViewport: Boolean
) {
    if (!visible) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val bg = platformSurfaceColor()
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(22.dp))
                .background(bg)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PlatformText(
                    text = title,
                    fontSizeSp = 16,
                    bold = true,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                PlatformIconButton(onClick = onDismiss) {
                    PlatformIcon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭"
                    )
                }
            }

            PlatformText(
                text = "请在下方窗口完成滑块验证或账号登录，验证完成后将自动同步凭证并关闭",
                fontSizeSp = 12,
                secondary = true
            )

            PlatformAuthWebView(
                url = url,
                cookieDomain = cookieDomain,
                requiredCookieKeys = requiredCookieKeys,
                onCookiesCaptured = onCookiesCaptured,
                mobileViewport = mobileViewport,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
actual fun rememberWebCookieCleaner(): () -> Unit = remember {
    {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
    }
}

@Composable
actual fun rememberMediaFileOpener(): (uriString: String, mimeType: String) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        { uriString, mimeType ->
            runCatching {
                val uri = Uri.parse(uriString)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "打开媒体文件").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                true
            }.getOrDefault(false)
        }
    }
}

@Composable
actual fun rememberExternalUrlOpener(): (url: String) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        { url ->
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}
