package com.mediagrab.ui.components

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mediagrab.ui.AppSettings

enum class ActionButtonVariant {
    Filled,
    Tonal,
    Outlined,
    Glass
}

@Composable
expect fun platformAccentColor(): Color

@Composable
expect fun platformErrorColor(): Color

@Composable
expect fun platformSurfaceColor(): Color

@Composable
expect fun platformSecondaryIconColor(): Color

@Composable
expect fun PlatformIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null
)

@Composable
expect fun PlatformIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
)

@Composable
expect fun PlatformText(
    text: String,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 14,
    bold: Boolean = false,
    secondary: Boolean = false,
    accent: Boolean = false,
    customColor: Color? = null,
    maxLines: Int = Int.MAX_VALUE
)

@Composable
expect fun PlatformStyleThemeHost(
    settings: AppSettings,
    content: @Composable () -> Unit
)

@Composable
expect fun PlatformBackdropRoot(
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
)

@Composable
expect fun rememberPlatformGlassSourceModifier(): Modifier

@Composable
expect fun rememberPlatformToast(): (String) -> Unit

@Composable
expect fun PlatformLazyScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    compactTitle: Boolean = false,
    onBack: (() -> Unit)? = null,
    bottomInnerPadding: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
)

@Composable
expect fun PlatformGroupedSection(
    header: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
)

@Composable
expect fun PlatformGroupedRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    icon: ImageVector? = null,
    iconTileColor: Color? = null,
    statusBadge: String? = null,
    chevron: Boolean = true,
    onClick: (() -> Unit)? = null
)

@Composable
expect fun PlatformSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    iconTileColor: Color? = null,
    summary: String? = null
)

@Composable
expect fun PlatformSliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    summary: String? = null,
    icon: ImageVector? = null,
    iconTileColor: Color? = null,
    enabled: Boolean = true
)

@Composable
expect fun PlatformColorPalettePicker(
    selectedColorArgb: Long,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformEmptyState(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    message: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
)

@Composable
expect fun PlatformSegmentedTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: ActionButtonVariant = ActionButtonVariant.Filled
)

@Composable
expect fun PlatformInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 5
)

@Composable
expect fun PlatformProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformActivityIndicator(
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformModalSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
)

@Composable
expect fun PlatformBottomNavigation(
    tabs: List<NavTabSpec>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    floating: Boolean,
    liquidGlass: Boolean,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformPredictiveBackHandler(
    enabled: Boolean,
    onProgress: (Float) -> Unit = {},
    onBack: () -> Unit
)

@Composable
expect fun rememberClipboardReader(): () -> String?

@Composable
expect fun rememberClipboardWriter(): (String) -> Unit

@Composable
expect fun PlatformAuthWebView(
    url: String,
    cookieDomain: String,
    requiredCookieKeys: Set<String>,
    onCookiesCaptured: (Map<String, String>) -> Unit,
    modifier: Modifier = Modifier,
    mobileViewport: Boolean = true
)

@Composable
expect fun PlatformVerifyChallengeDialog(
    visible: Boolean,
    title: String,
    url: String,
    cookieDomain: String,
    requiredCookieKeys: Set<String>,
    onDismiss: () -> Unit,
    onCookiesCaptured: (Map<String, String>) -> Unit,
    mobileViewport: Boolean = true
)

@Composable
expect fun rememberWebCookieCleaner(): () -> Unit

@Composable
expect fun rememberMediaFileOpener(): (uriString: String, mimeType: String) -> Boolean

@Composable
expect fun rememberExternalUrlOpener(): (url: String) -> Boolean

