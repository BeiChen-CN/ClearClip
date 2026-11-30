package com.mediagrab.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mediagrab.model.DownloadStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ported timing, easing, displacement, and spring parameters from motion-prompt-zh:
 * - #1-003 (Bottom sheet / 底部表单)
 * - #1-004 (Accordion / 折叠面板)
 * - #1-010 (Scale in / 缩放淡入)
 * - #1-013 (Interruptible animation / 可中断动画)
 * - #1-019 (Tabs / 标签页)
 * - #1-021 (Toggle switch / 开关)
 * - #1-022 (Segmented control / 分段控制器)
 * - #1-037 (Shake on error / 错误震动提示)
 * - #1-053 (Empty state / 空状态)
 * - #1-060 (Scroll fade-in / 滚动淡入)
 * - #1-105 (Press scale / 按压缩小)
 * - #1-158 (Copy feedback / 复制成功反馈)
 * - #1-165 (Task status icon / 任务状态图标)
 * - #1-199 (Loading button / 加载状态按钮)
 */
object MotionPromptSpecs {
    val EaseOutCubic = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)
    val EaseInOutCubic = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
    val CopyOvershootCurve = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)

    // #1-003 Bottom sheet
    const val SheetOpenDurationMs = 400
    const val SheetCloseDurationMs = 600
    const val SheetScrimAlpha = 0.36f
    val SheetCornerRadius = 18.dp
    val SheetHandleWidth = 52.dp
    val SheetHandleHeight = 6.dp

    // #1-004 Accordion
    const val AccordionDurationMs = 350

    // #1-010 Scale in
    const val ScaleOpenDurationMs = 250
    const val ScaleCloseDurationMs = 200
    const val ScaleInitial = 0.95f

    // #1-019 Tabs
    const val TabIndicatorDurationMs = 250
    const val TabContentFadeOutMs = 200
    const val TabContentFadeInDelayMs = 100
    const val TabContentFadeInMs = 200
    val TabContentSlideDp = 8.dp

    // #1-021 Toggle switch
    const val SwitchDurationMs = 200

    // #1-022 Segmented control
    const val SegmentedDurationMs = 250
    val SegmentedHeight = 40.dp
    val SegmentedContainerRadius = 10.dp
    val SegmentedThumbRadius = 8.dp

    // #1-037 Error shake (450ms sinusoidal envelope, 10dp peak amplitude)
    const val ErrorShakeDurationMs = 450
    val ErrorShakeAmplitudeDp = 10.dp

    // #1-053 Empty state
    const val EmptyStateDurationMs = 350
    val EmptyStateLiftDp = 8.dp

    // #1-060 Scroll/Card staggered fade-in (adapted 380ms for responsive UI, 28dp lift, easeOutCubic)
    const val CardRevealDurationMs = 380
    val CardRevealLiftDp = 28.dp

    // #1-105 Press feedback (100ms press to 0.97f, 250ms release to 1.0f)
    const val PressDownMs = 100
    const val PressUpMs = 250
    const val PressTargetScale = 0.97f

    // #1-158 Copy feedback
    const val CopyFeedbackDurationMs = 350
    const val CopyFeedbackHoldMs = 1500L

    // #1-165 Task status icon
    const val TaskMorphDurationMs = 350
    const val TaskSpinCycleMs = 800
    const val TaskFailShakeMs = 400
    val TaskFailShakeAmpDp = 2.6.dp

    // #1-199 Loading morph button
    const val LoadingMorphMs = 300

    fun scaleEnter(): EnterTransition =
        scaleIn(
            animationSpec = tween(durationMillis = ScaleOpenDurationMs, easing = EaseOutCubic),
            initialScale = ScaleInitial
        ) + fadeIn(
            animationSpec = tween(durationMillis = ScaleOpenDurationMs, easing = EaseOutCubic)
        )

    fun scaleExit(): ExitTransition =
        scaleOut(
            animationSpec = tween(durationMillis = ScaleCloseDurationMs, easing = EaseOutCubic),
            targetScale = ScaleInitial
        ) + fadeOut(
            animationSpec = tween(durationMillis = ScaleCloseDurationMs, easing = EaseOutCubic)
        )

    fun <T> interruptibleSpring(
        stiffness: Float = Spring.StiffnessMediumLow,
        visibilityThreshold: T? = null
    ): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = stiffness,
        visibilityThreshold = visibilityThreshold
    )

    fun tabContentTransform(density: Density): ContentTransform {
        val offsetPx = with(density) { TabContentSlideDp.roundToPx() }
        val enter = fadeIn(
            animationSpec = tween(
                durationMillis = TabContentFadeInMs,
                delayMillis = TabContentFadeInDelayMs,
                easing = EaseOutCubic
            )
        ) + slideInVertically(
            animationSpec = tween(
                durationMillis = TabContentFadeInMs,
                delayMillis = TabContentFadeInDelayMs,
                easing = EaseOutCubic
            ),
            initialOffsetY = { offsetPx }
        )
        val exit = fadeOut(
            animationSpec = tween(durationMillis = TabContentFadeOutMs)
        ) + slideOutVertically(
            animationSpec = tween(durationMillis = TabContentFadeOutMs),
            targetOffsetY = { -offsetPx / 2 }
        )
        return enter togetherWith exit
    }

    fun subpageTransform(forward: Boolean): ContentTransform {
        val enter = fadeIn(
            animationSpec = tween(durationMillis = ScaleOpenDurationMs, easing = EaseOutCubic)
        ) + scaleIn(
            animationSpec = interruptibleSpring<Float>(),
            initialScale = if (forward) 0.96f else 1.03f
        )
        val exit = fadeOut(
            animationSpec = tween(durationMillis = ScaleCloseDurationMs, easing = EaseOutCubic)
        ) + scaleOut(
            animationSpec = interruptibleSpring<Float>(),
            targetScale = if (forward) 1.02f else 0.96f
        )
        return enter togetherWith exit
    }

    // #1-084 Direction-aware transition
    const val DirectionTransitionDurationMs = 500

    // #1-170 Outer pulse breathing halo
    const val OuterPulseDurationMs = 2400

    fun directionAwareTransform(forward: Boolean): ContentTransform {
        val enter = slideInHorizontally(
            animationSpec = tween(durationMillis = DirectionTransitionDurationMs, easing = EaseInOutCubic),
            initialOffsetX = { fullWidth -> if (forward) fullWidth else -fullWidth }
        ) + fadeIn(tween(durationMillis = 280, easing = EaseOutCubic))
        val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = DirectionTransitionDurationMs, easing = EaseInOutCubic),
            targetOffsetX = { fullWidth -> if (forward) -fullWidth / 2 else fullWidth / 2 }
        ) + fadeOut(tween(durationMillis = 240, easing = EaseOutCubic))
        return enter togetherWith exit
    }

    fun <T> switchSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = SwitchDurationMs, easing = EaseOutCubic)

    fun <T> segmentedSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = SegmentedDurationMs, easing = EaseInOutCubic)

    fun intOffsetSpring(): FiniteAnimationSpec<IntOffset> =
        interruptibleSpring(visibilityThreshold = IntOffset(1, 1))
}

/**
 * #1-105 Press feedback: scales down to 0.97f in 100ms easeOut, releases back to 1.0f in 250ms easeOut.
 */
fun Modifier.motionPressScale(enabled: Boolean = true): Modifier = composed {
    val rich = LocalAppSettings.current.enableRichAnimations
    if (!enabled || !rich) return@composed this
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) MotionPromptSpecs.PressTargetScale else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) MotionPromptSpecs.PressDownMs else MotionPromptSpecs.PressUpMs,
            easing = MotionPromptSpecs.EaseOutCubic
        ),
        label = "press-scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                }
            )
        }
}

/**
 * #1-037 Error shake: 10.dp * sin(8πp) * sin(πp) horizontal shake over 450ms when trigger increments.
 */
fun Modifier.motionErrorShake(triggerKey: Int): Modifier = composed {
    val rich = LocalAppSettings.current.enableRichAnimations
    val anim = remember { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        if (triggerKey > 0 && rich) {
            anim.snapTo(0f)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MotionPromptSpecs.ErrorShakeDurationMs,
                    easing = LinearEasing
                )
            )
            anim.snapTo(0f)
        }
    }
    this.graphicsLayer {
        val p = anim.value
        if (p > 0f && p < 1f) {
            val dxDp = MotionPromptSpecs.ErrorShakeAmplitudeDp.toPx()
            translationX = dxDp * sin(p * 8.0 * PI).toFloat() * sin(p * PI).toFloat()
        }
    }
}

/**
 * #1-170 Outer pulse: layered breathing rings expanding outward around AI / input surfaces.
 */
fun Modifier.motionOuterPulseGlow(
    color: Color,
    enabled: Boolean = true,
    cornerRadius: Dp = 18.dp
): Modifier = composed {
    val rich = LocalAppSettings.current.enableRichAnimations
    if (!enabled || !rich) return@composed this
    val infinite = rememberInfiniteTransition(label = "outer-pulse")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MotionPromptSpecs.OuterPulseDurationMs, easing = MotionPromptSpecs.EaseInOutCubic),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "pulse-phase"
    )
    this.drawBehind {
        val r = cornerRadius.toPx()
        for (layer in 0..3) {
            val expand = (4f + 12f * phase + layer * 3.5f).dp.toPx()
            val alpha = ((0.22f - layer * 0.045f) * (0.45f + 0.55f * phase)).coerceIn(0f, 0.45f)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        color.copy(alpha = alpha),
                        Color(0xFF7B61FF).copy(alpha = alpha * 0.85f),
                        color.copy(alpha = alpha * 0.65f)
                    )
                ),
                topLeft = Offset(-expand, -expand),
                size = Size(size.width + expand * 2f, size.height + expand * 2f),
                cornerRadius = CornerRadius(r + expand * 0.5f, r + expand * 0.5f),
                style = Stroke(width = 2.6.dp.toPx())
            )
        }
    }
}

/**
 * #1-060 Staggered fade & lift reveal: 28.dp upward offset + alpha 0->1 with EaseOutCubic.
 */
fun Modifier.motionStaggerReveal(index: Int = 0): Modifier = composed {
    val rich = LocalAppSettings.current.enableRichAnimations
    val progress = remember { Animatable(if (rich) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (rich) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MotionPromptSpecs.CardRevealDurationMs,
                    delayMillis = (index.coerceIn(0, 6) * 45),
                    easing = MotionPromptSpecs.EaseOutCubic
                )
            )
        }
    }
    this.graphicsLayer {
        val q = progress.value
        alpha = q
        translationY = MotionPromptSpecs.CardRevealLiftDp.toPx() * (1f - q)
    }
}

/**
 * #1-165 Task status animated disc icon:
 * - QUEUED: 12-segment dashed idle circle
 * - DOWNLOADING / MUXING: spinning arc (800ms per rev)
 * - COMPLETED: green disc with 1.07x bounce + animated checkmark stroke
 * - FAILED / CANCELLED: red disc + X stroke + 3-cycle horizontal shake
 */
@Composable
fun MotionTaskStatusIcon(
    status: DownloadStatus,
    primaryColor: Color,
    successColor: Color = Color(0xFF1FA971),
    errorColor: Color = Color(0xFFD93A55),
    idleColor: Color = Color(0xFF9E9BA8),
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val rich = LocalAppSettings.current.enableRichAnimations
    val infinite = rememberInfiniteTransition(label = "task-spin")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MotionPromptSpecs.TaskSpinCycleMs, easing = LinearEasing)
        ),
        label = "spin"
    )

    val checkProgress = remember { Animatable(0f) }
    val failShake = remember { Animatable(0f) }
    val popScale = remember { Animatable(1f) }

    LaunchedEffect(status) {
        when (status) {
            DownloadStatus.COMPLETED -> {
                if (rich) {
                    checkProgress.snapTo(0f)
                    popScale.snapTo(1.07f)
                    popScale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium))
                    checkProgress.animateTo(1f, tween(280, easing = MotionPromptSpecs.EaseOutCubic))
                } else {
                    checkProgress.snapTo(1f)
                }
            }
            DownloadStatus.FAILED -> {
                if (rich) {
                    failShake.snapTo(0f)
                    failShake.animateTo(1f, tween(MotionPromptSpecs.TaskFailShakeMs, easing = LinearEasing))
                    failShake.snapTo(0f)
                }
            }
            else -> {
                checkProgress.snapTo(0f)
            }
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
                val p = failShake.value
                if (p > 0f && p < 1f) {
                    val amp = MotionPromptSpecs.TaskFailShakeAmpDp.toPx() * (1f - p)
                    translationX = amp * sin(p * 6.0 * PI).toFloat()
                }
            }
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f
        val ringR = r * 0.66f
        val strokeW = r * 0.19f

        when (status) {
            DownloadStatus.QUEUED -> {
                drawCircle(color = idleColor.copy(alpha = 0.14f), radius = r)
                val segs = 12
                for (i in 0 until segs) {
                    val angle = (i * (360f / segs)) * (PI / 180.0)
                    val inner = Offset(
                        cx + (ringR - strokeW * 0.55f) * cos(angle).toFloat(),
                        cy + (ringR - strokeW * 0.55f) * sin(angle).toFloat()
                    )
                    val outer = Offset(
                        cx + (ringR + strokeW * 0.55f) * cos(angle).toFloat(),
                        cy + (ringR + strokeW * 0.55f) * sin(angle).toFloat()
                    )
                    drawLine(color = idleColor, start = inner, end = outer, strokeWidth = strokeW * 0.7f, cap = StrokeCap.Round)
                }
            }

            DownloadStatus.DOWNLOADING, DownloadStatus.MUXING -> {
                drawCircle(color = primaryColor.copy(alpha = 0.14f), radius = r)
                drawCircle(
                    color = primaryColor.copy(alpha = 0.25f),
                    radius = ringR,
                    style = Stroke(width = strokeW)
                )
                drawArc(
                    color = primaryColor,
                    startAngle = if (rich) spinDeg else -90f,
                    sweepAngle = 82f,
                    useCenter = false,
                    topLeft = Offset(cx - ringR, cy - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }

            DownloadStatus.COMPLETED -> {
                drawCircle(color = successColor, radius = r)
                val cp = checkProgress.value.coerceIn(0f, 1f)
                if (cp > 0f) {
                    val p0 = Offset(cx - r * 0.36f, cy + r * 0.02f)
                    val p1 = Offset(cx - r * 0.10f, cy + r * 0.28f)
                    val p2 = Offset(cx + r * 0.38f, cy - r * 0.24f)
                    val path = Path().apply {
                        moveTo(p0.x, p0.y)
                        if (cp <= 0.45f) {
                            val k = cp / 0.45f
                            lineTo(p0.x + (p1.x - p0.x) * k, p0.y + (p1.y - p0.y) * k)
                        } else {
                            lineTo(p1.x, p1.y)
                            val k = (cp - 0.45f) / 0.55f
                            lineTo(p1.x + (p2.x - p1.x) * k, p1.y + (p2.y - p1.y) * k)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(width = strokeW * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                val col = if (status == DownloadStatus.FAILED) errorColor else idleColor
                drawCircle(color = col, radius = r)
                val d = r * 0.28f
                drawLine(
                    color = Color.White,
                    start = Offset(cx - d, cy - d),
                    end = Offset(cx + d, cy + d),
                    strokeWidth = strokeW * 1.05f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White,
                    start = Offset(cx + d, cy - d),
                    end = Offset(cx - d, cy + d),
                    strokeWidth = strokeW * 1.05f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
