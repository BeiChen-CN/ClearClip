package com.mediagrab.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.HorizontalDivider as Md3Divider
import androidx.compose.material3.Icon as Md3Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mediagrab.model.PlatformType
import com.mediagrab.ui.LocalAppSettings
import com.mediagrab.ui.LocalUiStyle
import com.mediagrab.ui.MotionPromptSpecs
import com.mediagrab.ui.UiStyle
import com.mediagrab.ui.motionPressScale
import kotlinx.coroutines.delay
import io.github.suqi8.coui.kmp.basic.HorizontalDivider as CouiDivider
import io.github.suqi8.coui.kmp.basic.SmallTitle as CouiSmallTitle
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixDivider
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle

enum class WarningLevel {
    Notice,
    Error
}

private data class PlatformVisualTone(val accent: Color, val fg: Color)

private fun PlatformType.visualTone(): PlatformVisualTone = when (this) {
    PlatformType.BILIBILI -> PlatformVisualTone(Color(0xFFFB7299), Color(0xFFD84574))
    PlatformType.DOUYIN -> PlatformVisualTone(Color(0xFF00B8D4), Color(0xFF008394))
    PlatformType.KUAISHOU -> PlatformVisualTone(Color(0xFFFF4906), Color(0xFFE03E00))
    PlatformType.XIAOHONGSHU -> PlatformVisualTone(Color(0xFFFF2442), Color(0xFFE01E3A))
    PlatformType.IQIYI -> PlatformVisualTone(Color(0xFF00BE06), Color(0xFF009A05))
    PlatformType.YOUKU -> PlatformVisualTone(Color(0xFF0D9BFF), Color(0xFF007ACC))
    PlatformType.TENCENT_VIDEO -> PlatformVisualTone(Color(0xFFFF6428), Color(0xFFD94A14))
    PlatformType.HONGGUO -> PlatformVisualTone(Color(0xFFE63946), Color(0xFFC82333))
    PlatformType.WECHAT_MP -> PlatformVisualTone(Color(0xFF07C160), Color(0xFF05964A))
    PlatformType.ACFUN -> PlatformVisualTone(Color(0xFFFD4C5D), Color(0xFFD93545))
    PlatformType.X_TWITTER -> PlatformVisualTone(Color(0xFF1D9BF0), Color(0xFF0E7AC4))
    PlatformType.TIKTOK -> PlatformVisualTone(Color(0xFF25F4EE), Color(0xFF008B87))
    PlatformType.YOUTUBE -> PlatformVisualTone(Color(0xFFFF0033), Color(0xFFCC0029))
    PlatformType.REDDIT -> PlatformVisualTone(Color(0xFFFF4500), Color(0xFFD93A00))
    PlatformType.VIMEO -> PlatformVisualTone(Color(0xFF1AB7EA), Color(0xFF0D8FBB))
    PlatformType.DAILYMOTION -> PlatformVisualTone(Color(0xFF00AAFF), Color(0xFF0082C8))
    PlatformType.FACEBOOK -> PlatformVisualTone(Color(0xFF1877F2), Color(0xFF115BBF))
    PlatformType.THREADS -> PlatformVisualTone(Color(0xFF5A6577), Color(0xFF3E4756))
    PlatformType.PINTEREST -> PlatformVisualTone(Color(0xFFE60023), Color(0xFFB8001C))
    PlatformType.VK -> PlatformVisualTone(Color(0xFF0077FF), Color(0xFF0059C4))
    PlatformType.OK_RU -> PlatformVisualTone(Color(0xFFEE8208), Color(0xFFC26800))
}

fun PlatformType.accentColor(): Color = when (this) {
    PlatformType.DOUYIN -> Color(0xFF008394)
    else -> visualTone().accent
}

@Composable
fun PlatformBadge(
    platform: PlatformType,
    modifier: Modifier = Modifier
) {
    val tone = platform.visualTone()
    val bg = tone.accent.copy(alpha = 0.16f)
    val fg = tone.fg
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        DualText(
            text = platform.shortTag,
            fontSizeSp = 11,
            bold = true,
            customColor = fg
        )
    }
}

@Composable
fun DualSectionTitle(text: String, modifier: Modifier = Modifier) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> MiuixSmallTitle(text = text, modifier = modifier)
        UiStyle.COUI -> CouiSmallTitle(text = text, modifier = modifier)
        UiStyle.MD3 -> PlatformText(
            text = text,
            fontSizeSp = 13,
            bold = true,
            secondary = true,
            modifier = modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
        )
    }
}

@Composable
fun DualDivider(modifier: Modifier = Modifier) {
    when (LocalUiStyle.current) {
        UiStyle.MIUIX -> MiuixDivider(modifier = modifier)
        UiStyle.COUI -> CouiDivider(modifier = modifier)
        UiStyle.MD3 -> Md3Divider(modifier = modifier, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }
}

@Composable
fun DualArrowRow(
    title: String,
    summary: String,
    icon: ImageVector? = null,
    iconTileColor: Color? = null,
    trailingBadge: String? = null,
    trailingPositive: Boolean = false,
    onClick: () -> Unit
) {
    PlatformGroupedRow(
        title = title,
        subtitle = summary.takeIf { it.isNotBlank() && it != title },
        value = if (!trailingPositive) trailingBadge else null,
        statusBadge = if (trailingPositive) trailingBadge else null,
        icon = icon,
        iconTileColor = iconTileColor,
        chevron = true,
        onClick = onClick
    )
}

@Composable
fun DualText(
    text: String,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 14,
    bold: Boolean = false,
    secondary: Boolean = false,
    accent: Boolean = false,
    customColor: Color? = null,
    maxLines: Int = Int.MAX_VALUE
) {
    PlatformText(
        text = text,
        modifier = modifier,
        fontSizeSp = fontSizeSp,
        bold = bold,
        secondary = secondary,
        accent = accent,
        customColor = customColor,
        maxLines = maxLines
    )
}

@Composable
fun KsuWarningCard(
    message: String,
    level: WarningLevel = WarningLevel.Notice,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = when (level) {
        WarningLevel.Notice -> platformAccentColor()
        WarningLevel.Error -> platformErrorColor()
    }

    PlatformGroupedSection(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent)
            )
            Spacer(Modifier.width(12.dp))
            PlatformIcon(
                imageVector = if (level == WarningLevel.Error) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircleOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            DualText(
                text = message,
                fontSizeSp = 13,
                bold = true,
                customColor = accent,
                modifier = Modifier.weight(1f)
            )
            if (action != null) {
                Spacer(Modifier.width(10.dp))
                action()
            }
        }
    }
}

/**
 * #1-158 Copy Icon to Checkmark Microinteraction:
 * 90° elastic overshoot morph (350ms CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)) + "已复制" badge for 1500ms.
 */
@Composable
fun MotionCopyFeedbackButton(
    textToCopy: String,
    label: String = "复制直链",
    copiedLabel: String = "已复制",
    onCopied: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val writeClipboard = rememberClipboardWriter()
    val richAnim = LocalAppSettings.current.enableRichAnimations
    var copied by remember(textToCopy) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(MotionPromptSpecs.CopyFeedbackHoldMs)
            copied = false
        }
    }

    val accent = platformAccentColor()
    val successColor = Color(0xFF1FA971)
    val iconRotation by animateFloatAsState(
        targetValue = if (copied && richAnim) 360f else 0f,
        animationSpec = tween(
            durationMillis = if (richAnim) MotionPromptSpecs.CopyFeedbackDurationMs else 1,
            easing = MotionPromptSpecs.CopyOvershootCurve
        ),
        label = "copy-check-rotate"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (copied && richAnim) 1.12f else 1f,
        animationSpec = tween(
            durationMillis = if (richAnim) MotionPromptSpecs.CopyFeedbackDurationMs else 1,
            easing = MotionPromptSpecs.CopyOvershootCurve
        ),
        label = "copy-check-scale"
    )

    Row(
        modifier = modifier
            .motionPressScale(enabled = richAnim)
            .clip(RoundedCornerShape(12.dp))
            .background((if (copied) successColor else accent).copy(alpha = 0.12f))
            .clickable {
                writeClipboard(textToCopy)
                copied = true
                onCopied?.invoke()
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy
        val tint = if (copied) successColor else accent
        val iconModifier = Modifier
            .size(16.dp)
            .graphicsLayer {
                rotationZ = iconRotation
                scaleX = iconScale
                scaleY = iconScale
            }
        PlatformIcon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = iconModifier
        )
        DualText(
            text = if (copied) copiedLabel else label,
            fontSizeSp = 12,
            bold = true,
            customColor = tint,
            maxLines = 1
        )
        AnimatedVisibility(
            visible = copied && richAnim,
            enter = fadeIn(tween(150)) + slideInVertically { 6 },
            exit = fadeOut(tween(150)) + slideOutVertically { -6 }
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(successColor.copy(alpha = 0.2f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                DualText(
                    text = "OK",
                    fontSizeSp = 10,
                    bold = true,
                    customColor = successColor
                )
            }
        }
    }
}
