package com.mediagrab.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon as Md3Icon
import androidx.compose.material3.IconButton as Md3IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mediagrab.auth.CookieStore
import com.mediagrab.download.DownloadScheduler
import com.mediagrab.model.DownloadMediaKind
import com.mediagrab.model.DownloadStatus
import com.mediagrab.model.MediaEpisode
import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformType
import com.mediagrab.model.VideoStreamOption
import com.mediagrab.parser.ClassifiedParseError
import com.mediagrab.parser.LinkRouter
import com.mediagrab.parser.MediaParserEngine
import com.mediagrab.parser.ParseHistoryStore
import com.mediagrab.parser.classifyParseFailure
import com.mediagrab.ui.components.ActionButtonVariant
import com.mediagrab.ui.components.DualDivider
import com.mediagrab.ui.components.DualText
import com.mediagrab.ui.components.KsuWarningCard
import com.mediagrab.ui.components.MotionCopyFeedbackButton
import com.mediagrab.ui.components.NetworkCoverImage
import com.mediagrab.ui.components.PlatformActionButton
import com.mediagrab.ui.components.PlatformActivityIndicator
import com.mediagrab.ui.components.PlatformBadge
import com.mediagrab.ui.components.PlatformEmptyState
import com.mediagrab.ui.components.PlatformGroupedSection
import com.mediagrab.ui.components.PlatformIcon
import com.mediagrab.ui.components.PlatformIconButton
import com.mediagrab.ui.components.PlatformInputField
import com.mediagrab.ui.components.PlatformLazyScaffold
import com.mediagrab.ui.components.PlatformModalSheet
import com.mediagrab.ui.components.PlatformPredictiveBackHandler
import com.mediagrab.ui.components.PlatformSegmentedTabs
import com.mediagrab.ui.components.WarningLevel
import com.mediagrab.ui.components.accentColor
import com.mediagrab.ui.components.platformAccentColor
import com.mediagrab.ui.components.platformErrorColor
import com.mediagrab.ui.components.platformSecondaryIconColor
import com.mediagrab.ui.components.rememberClipboardReader
import com.mediagrab.ui.components.rememberPlatformToast
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeParseScreen(
    initialSharedText: String?,
    clipboardTriggerKey: Int = 0,
    parserEngine: MediaParserEngine,
    downloadScheduler: DownloadScheduler,
    cookieStore: CookieStore,
    historyStore: ParseHistoryStore,
    onNavigateToDownloads: () -> Unit,
    onOpenPlatformLogin: (PlatformType) -> Unit,
    bottomInnerPadding: Dp,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val readClipboard = rememberClipboardReader()
    val toast = rememberPlatformToast()
    val settings = LocalAppSettings.current
    val strings = LocalAppStrings.current
    val sessions by cookieStore.sessions.collectAsState()
    val historyMedia by historyStore.history.collectAsState()
    val tasks by downloadScheduler.tasks.collectAsState()

    var inputText by remember { mutableStateOf(initialSharedText.orEmpty()) }
    var clipboardCandidateRaw by remember { mutableStateOf<String?>(null) }
    var dismissedClipboardRaw by remember { mutableStateOf<String?>(null) }
    var isParsing by remember { mutableStateOf(false) }
    var parseStage by remember { mutableStateOf<String?>(null) }
    var activeMedia by remember { mutableStateOf<ParsedMedia?>(null) }
    var lastSheetMedia by remember { mutableStateOf<ParsedMedia?>(null) }
    var showResultSheet by remember { mutableStateOf(false) }
    val batchResults = remember { mutableStateListOf<ParsedMedia>() }
    var showBatchSheet by remember { mutableStateOf(false) }
    var errorNotice by remember { mutableStateOf<String?>(null) }
    var classifiedError by remember { mutableStateOf<ClassifiedParseError?>(null) }
    var errorShakeKey by remember { mutableIntStateOf(0) }
    var guideExpanded by remember { mutableStateOf(false) }
    var showAllPlatforms by remember { mutableStateOf(false) }
    var quickDirectMode by remember(settings.directDownloadOnQuickMode) {
        mutableStateOf(settings.directDownloadOnQuickMode)
    }

    val detectedRoutes = remember(inputText) { LinkRouter.routeAll(inputText) }
    val detectedRoute = detectedRoutes.firstOrNull()
    val activeTaskCount = remember(tasks) {
        tasks.count {
            it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.MUXING
        }
    }
    val completedTaskCount = remember(tasks) {
        tasks.count { it.status == DownloadStatus.COMPLETED }
    }

    fun recordAndDispatch(media: ParsedMedia, autoDownloadOnly: Boolean) {
        if (settings.saveParseHistory) {
            historyStore.record(media, settings.maxHistoryCount)
        }
        val preferredQuality = settings.effectiveQualityFor(media.platform)
        val preferredIdx = pickPreferredStreamIndex(media.streams, preferredQuality)
        val chosen = media.streams.getOrNull(preferredIdx)
        if (autoDownloadOnly) {
            when {
                chosen != null -> {
                    downloadScheduler.enqueue(media, chosen, settings.downloadDanmakuByDefault)
                    toast("已直下：${media.title.take(18)}")
                    return
                }
                media.hasImages -> {
                    downloadScheduler.enqueueImageGallery(media)
                    toast("已入队图集：${media.imageUrls.size} 张")
                    return
                }
            }
        }
        activeMedia = media
        lastSheetMedia = media
        showResultSheet = true
    }

    fun triggerParse(text: String) {
        if (text.isBlank() || isParsing) return
        val routes = LinkRouter.routeAll(text)
        if (routes.isEmpty()) {
            val msg = "未识别到受支持平台链接（已支持 B站 / 抖音 / 快手 / 小红书 / 公众号 / AcFun / X / TikTok / YouTube 等 21 个站点）"
            errorNotice = msg
            classifiedError = null
            errorShakeKey++
            return
        }
        scope.launch {
            isParsing = true
            parseStage = "① 正在识别链接与来源平台…"
            errorNotice = null
            classifiedError = null
            try {
                if (routes.size == 1) {
                    val routed = routes.first()
                    parserEngine.parse(
                        rawInput = text,
                        enableSniffer = settings.enableWebViewSniffer,
                        onStage = { parseStage = it }
                    ).onSuccess { media ->
                        recordAndDispatch(media, autoDownloadOnly = quickDirectMode)
                    }.onFailure { err ->
                        val msg = err.message ?: "解析失败"
                        errorNotice = msg
                        classifiedError = classifyParseFailure(routed.platform, msg)
                        errorShakeKey++
                    }
                } else {
                    val results = parserEngine.parseAll(
                        rawInput = text,
                        enableSniffer = settings.enableWebViewSniffer,
                        onStage = { parseStage = it }
                    )
                    val successes = results.mapNotNull { it.getOrNull() }
                    if (successes.isEmpty()) {
                        val msg = results.firstOrNull()?.exceptionOrNull()?.message ?: "批量解析失败"
                        errorNotice = msg
                        classifiedError = classifyParseFailure(routes.first().platform, msg)
                        errorShakeKey++
                    } else {
                        if (settings.saveParseHistory) {
                            successes.reversed().forEach { historyStore.record(it, settings.maxHistoryCount) }
                        }
                        if (quickDirectMode) {
                            var enqueued = 0
                            successes.forEach { m ->
                                val idx = pickPreferredStreamIndex(m.streams, settings.effectiveQualityFor(m.platform))
                                m.streams.getOrNull(idx)?.let { stream ->
                                    downloadScheduler.enqueue(m, stream)
                                    enqueued++
                                }
                            }
                            toast("批量解析 ${successes.size}/${routes.size}，已入队 $enqueued 个")
                        } else if (successes.size == 1) {
                            val single = successes.first()
                            activeMedia = single
                            lastSheetMedia = single
                            showResultSheet = true
                        } else {
                            batchResults.clear()
                            batchResults.addAll(successes)
                            showBatchSheet = true
                        }
                    }
                }
            } finally {
                isParsing = false
                parseStage = null
            }
        }
    }

    LaunchedEffect(initialSharedText) {
        if (!initialSharedText.isNullOrBlank()) {
            inputText = initialSharedText
            clipboardCandidateRaw = null
            triggerParse(initialSharedText)
        }
    }

    LaunchedEffect(clipboardTriggerKey) {
        if (clipboardTriggerKey > 0) {
            val clip = readClipboard()
            if (!clip.isNullOrBlank() && LinkRouter.route(clip) != null) {
                inputText = clip
                clipboardCandidateRaw = null
                triggerParse(clip)
            } else {
                toast("剪贴板中暂无支持链接")
            }
        }
    }

    LaunchedEffect(settings.autoDetectClipboard, inputText) {
        val clip = readClipboard()
        if (!clip.isNullOrBlank() && LinkRouter.route(clip) != null) {
            if (settings.autoDetectClipboard && inputText.isBlank()) {
                inputText = clip
                clipboardCandidateRaw = null
                if (settings.autoParseOnPaste) {
                    triggerParse(clip)
                } else {
                    toast("已自动填充剪贴板链接")
                }
            } else if (clip != inputText && clip != dismissedClipboardRaw) {
                clipboardCandidateRaw = clip
            } else if (clip == inputText) {
                clipboardCandidateRaw = null
            }
        } else {
            clipboardCandidateRaw = null
        }
    }

    if (showResultSheet || showBatchSheet) {
        PlatformPredictiveBackHandler(enabled = settings.enablePredictiveBack) {
            showResultSheet = false
            showBatchSheet = false
        }
    }

    val accent = platformAccentColor()
    val errorTint = platformErrorColor()
    val targetGlowColor = detectedRoute?.platform?.accentColor() ?: accent
    val animatedGlowColor by animateColorAsState(
        targetValue = targetGlowColor,
        animationSpec = tween(360, easing = MotionPromptSpecs.EaseInOutCubic),
        label = "hero-platform-glow"
    )

    PlatformLazyScaffold(
        title = AppBrand.HEADER_NAME,
        compactTitle = !settings.enableLargeTitle,
        bottomInnerPadding = bottomInnerPadding,
        modifier = modifier
    ) {
        // 1. Hero Workspace Parse Card with Fluid Ambient Glow
        item(key = "parse-card") {
            val borderTint by animateColorAsState(
                targetValue = if (errorNotice != null) errorTint else Color.Transparent,
                animationSpec = tween(150),
                label = "parse-error-border"
            )
            // Static focal radial glow (animated only on color/route transitions) avoids continuous
            // 60/120fps idle redraws that force full-screen Backdrop blur shaders every frame.
            val heroGlowModifier = if (settings.enableDynamicCardGlow) {
                Modifier.drawBehind {
                    val cx = size.width * 0.82f
                    val cy = size.height * 0.22f
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedGlowColor.copy(alpha = if (detectedRoute != null) 0.16f else 0.09f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = size.maxDimension * 0.85f
                        )
                    )
                }
            } else {
                Modifier
            }

            PlatformGroupedSection(
                modifier = Modifier
                    .motionOuterPulseGlow(
                        color = animatedGlowColor,
                        enabled = settings.enableDynamicCardGlow && (isParsing || detectedRoute != null),
                        cornerRadius = 20.dp
                    )
                    .motionErrorShake(triggerKey = errorShakeKey)
                    .then(
                        if (errorNotice != null) {
                            Modifier.border(1.5.dp, borderTint, RoundedCornerShape(20.dp))
                        } else {
                            Modifier
                        }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(heroGlowModifier)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (detectedRoute != null) {
                                PlatformBadge(platform = detectedRoute.platform)
                                if (detectedRoutes.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(accent.copy(alpha = 0.14f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        DualText(
                                            text = "批量 ${detectedRoutes.size} 条",
                                            fontSizeSp = 11,
                                            bold = true,
                                            accent = true
                                        )
                                    }
                                }
                            } else {
                                DualText(
                                    text = "无水印提取工作台",
                                    fontSizeSp = 13,
                                    bold = true,
                                    secondary = true
                                )
                            }
                        }

                        if (inputText.isNotEmpty() && !isParsing) {
                            PlatformIconButton(
                                onClick = {
                                    inputText = ""
                                    errorNotice = null
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                PlatformIcon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "清空",
                                    modifier = Modifier.size(18.dp),
                                    tint = platformSecondaryIconColor()
                                )
                            }
                        }
                    }

                    val candidateRoute = remember(clipboardCandidateRaw, inputText, dismissedClipboardRaw) {
                        val raw = clipboardCandidateRaw
                        if (raw != null && raw != inputText && raw != dismissedClipboardRaw) {
                            LinkRouter.route(raw)
                        } else null
                    }
                    AnimatedVisibility(
                        visible = candidateRoute != null && clipboardCandidateRaw != null && !isParsing,
                        enter = fadeIn(tween(180)) + expandVertically(),
                        exit = fadeOut(tween(140)) + shrinkVertically()
                    ) {
                        val route = candidateRoute
                        val raw = clipboardCandidateRaw
                        if (route != null && raw != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .motionPressScale(enabled = settings.enableRichAnimations)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(route.platform.accentColor().copy(alpha = 0.12f))
                                    .border(
                                        1.dp,
                                        route.platform.accentColor().copy(alpha = 0.28f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        inputText = raw
                                        clipboardCandidateRaw = null
                                        errorNotice = null
                                        triggerParse(raw)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PlatformBadge(platform = route.platform)
                                    DualText(
                                        text = "${strings.clipboardDetectedPrefix} ${route.platform.displayName} · ${strings.clipboardFillAndParse}",
                                        fontSizeSp = 12,
                                        bold = true,
                                        accent = true,
                                        maxLines = 1
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            dismissedClipboardRaw = raw
                                            clipboardCandidateRaw = null
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    DualText(text = "×", fontSizeSp = 15, secondary = true, bold = true)
                                }
                            }
                        }
                    }

                    PlatformInputField(
                        value = inputText,
                        onValueChange = {
                            inputText = it
                            if (errorNotice != null) errorNotice = null
                        },
                        placeholder = strings.inputPlaceholder,
                        singleLine = false,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val aiCleanPreview = remember(inputText, settings.enableAiAssistant) {
                        if (settings.enableAiAssistant && inputText.isNotBlank()) {
                            com.mediagrab.parser.SmartMediaAiAssistant.cleanShareTextLocal(inputText)
                        } else {
                            null
                        }
                    }
                    AnimatedVisibility(
                        visible = aiCleanPreview != null && aiCleanPreview.cleanedInput != inputText.trim(),
                        enter = fadeIn(tween(180)) + expandVertically(),
                        exit = fadeOut(tween(140)) + shrinkVertically()
                    ) {
                        val cleaned = aiCleanPreview
                        if (cleaned != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .motionPressScale(enabled = settings.enableRichAnimations)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.09f))
                                    .border(1.dp, accent.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        inputText = cleaned.cleanedInput
                                        errorNotice = null
                                        toast(cleaned.summaryNote)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PlatformIcon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "AI 提纯",
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    DualText(
                                        text = "${cleaned.engineLabel} · ${cleaned.summaryNote}",
                                        fontSizeSp = 11,
                                        maxLines = 1,
                                        secondary = true
                                    )
                                }
                                DualText(
                                    text = "一键提纯",
                                    fontSizeSp = 11,
                                    bold = true,
                                    accent = true
                                )
                            }
                        }
                    }

                    val activeQualityLabel = if (detectedRoute != null) {
                        settings.effectiveQualityFor(detectedRoute.platform).displayName
                    } else {
                        settings.preferredQuality.displayName
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .motionPressScale(enabled = settings.enableRichAnimations)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (quickDirectMode) accent.copy(alpha = 0.14f)
                                    else Color(0x16888888)
                                )
                                .clickable { quickDirectMode = !quickDirectMode }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val modeIcon = if (quickDirectMode) Icons.Rounded.AutoAwesome else Icons.Rounded.Download
                            PlatformIcon(
                                imageVector = modeIcon,
                                contentDescription = null,
                                tint = if (quickDirectMode) accent else platformSecondaryIconColor(),
                                modifier = Modifier.size(14.dp)
                            )
                            DualText(
                                text = if (quickDirectMode) "极速直下：$activeQualityLabel" else "解析后选画质",
                                fontSizeSp = 11,
                                bold = quickDirectMode,
                                accent = quickDirectMode,
                                secondary = !quickDirectMode
                            )
                        }

                        DualText(
                            text = if (settings.enableWebViewSniffer) "深度嗅探已开启" else "仅直链接口",
                            fontSizeSp = 11,
                            secondary = true
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlatformActionButton(
                            text = strings.pasteAndParse,
                            enabled = !isParsing,
                            variant = ActionButtonVariant.Tonal,
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations),
                            onClick = {
                                val clip = readClipboard()
                                if (!clip.isNullOrBlank()) {
                                    inputText = clip
                                    clipboardCandidateRaw = null
                                    errorNotice = null
                                    if (settings.autoParseOnPaste || LinkRouter.route(clip) != null) {
                                        triggerParse(clip)
                                    }
                                } else {
                                    toast("剪贴板为空")
                                }
                            }
                        )

                        // #1-199 Morphing Primary Button
                        Box(
                            modifier = Modifier
                                .weight(if (isParsing) 0.52f else 1.25f)
                                .animateContentSize(
                                    animationSpec = tween(
                                        durationMillis = if (settings.enableRichAnimations) MotionPromptSpecs.LoadingMorphMs else 1,
                                        easing = MotionPromptSpecs.EaseInOutCubic
                                    )
                                )
                                .motionPressScale(enabled = settings.enableRichAnimations && !isParsing)
                        ) {
                            if (isParsing) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(accent.copy(alpha = 0.16f))
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    PlatformActivityIndicator(modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    DualText(text = "解析中", fontSizeSp = 13, bold = true, accent = true)
                                }
                            } else {
                                val actionTitle = if (detectedRoutes.size > 1) {
                                    "${strings.batchParse} (${detectedRoutes.size})"
                                } else {
                                    strings.parseNow
                                }
                                PlatformActionButton(
                                    text = actionTitle,
                                    enabled = inputText.isNotBlank(),
                                    variant = ActionButtonVariant.Filled,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { triggerParse(inputText) }
                                )
                            }
                        }
                    }

                    if (isParsing && !parseStage.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlatformActivityIndicator(modifier = Modifier.size(14.dp))
                            DualText(
                                text = parseStage.orEmpty(),
                                fontSizeSp = 12,
                                accent = true,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }

        if (errorNotice != null) {
            item(key = "error-card") {
                AnimatedVisibility(
                    visible = errorNotice != null,
                    enter = MotionPromptSpecs.scaleEnter(),
                    exit = MotionPromptSpecs.scaleExit()
                ) {
                    errorNotice?.let { msg ->
                        val classified = classifiedError
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            KsuWarningCard(
                                message = if (classified != null) {
                                    "${classified.title}\n$msg\n建议：${classified.category.suggestion}"
                                } else {
                                    msg
                                },
                                level = WarningLevel.Error
                            )
                            val targetPlatform = detectedRoute?.platform
                            if (classified != null && classified.canTryAuth && targetPlatform != null) {
                                PlatformActionButton(
                                    text = "前往登录 ${targetPlatform.displayName} 账号",
                                    variant = ActionButtonVariant.Tonal,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onOpenPlatformLogin(targetPlatform) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Supported Platforms 2x2 Bento Grid (featured 8 + expandable all 21 platforms)
        item(key = "platform-bento") {
            val featuredOrder = remember {
                listOf(
                    PlatformType.BILIBILI,
                    PlatformType.DOUYIN,
                    PlatformType.KUAISHOU,
                    PlatformType.XIAOHONGSHU,
                    PlatformType.WECHAT_MP,
                    PlatformType.ACFUN,
                    PlatformType.X_TWITTER,
                    PlatformType.YOUTUBE
                )
            }
            val platforms = remember(showAllPlatforms) {
                if (showAllPlatforms) {
                    featuredOrder + PlatformType.entries.filter { it !in featuredOrder }
                } else {
                    featuredOrder
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DualText(
                        text = "${strings.supportedPlatformsTitle} (${PlatformType.entries.size})",
                        fontSizeSp = 13,
                        bold = true,
                        secondary = true
                    )
                    val loggedCount = PlatformType.entries.count { sessions[it]?.isValid == true }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (loggedCount > 0) {
                            DualText(
                                text = "已登录 $loggedCount",
                                fontSizeSp = 12,
                                accent = true
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.12f))
                                .clickable { showAllPlatforms = !showAllPlatforms }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            DualText(
                                text = if (showAllPlatforms) "收起部分 ▴" else "全部 ${PlatformType.entries.size} 站点 ▾",
                                fontSizeSp = 11,
                                bold = true,
                                accent = true
                            )
                        }
                    }
                }

                val rowCount = (platforms.size + 1) / 2
                for (rowIdx in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (colIdx in 0..1) {
                            val idx = rowIdx * 2 + colIdx
                            if (idx < platforms.size) {
                                val platform = platforms[idx]
                                val session = sessions[platform]
                                val loggedIn = session?.isValid == true
                                val pAccent = platform.accentColor()
                                val profile = settings.effectiveProfileFor(platform)

                                PlatformGroupedSection(
                                    modifier = Modifier
                                        .weight(1f)
                                        .motionPressScale(enabled = settings.enableRichAnimations)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (platform.supportsAccountLogin) {
                                                    onOpenPlatformLogin(platform)
                                                } else {
                                                    toast("${platform.displayName} 支持免登录直连，直接粘贴分享链接即可解析")
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(pAccent)
                                                )
                                                DualText(
                                                    text = platform.displayName,
                                                    fontSizeSp = 14,
                                                    bold = true,
                                                    maxLines = 1
                                                )
                                            }
                                            DualText(
                                                text = when {
                                                    loggedIn -> session.accountName ?: "Cookie 有效"
                                                    !platform.supportsAccountLogin -> if (platform.isOverseas) "免登录直连 · 海外" else "免登录直连"
                                                    !profile.isDefault -> "已设规则 · 点击登录"
                                                    !platform.supportsPrimaryAuth -> "支持直连/嗅探 · 可登录"
                                                    else -> "访客直连 · 可点击登录"
                                                },
                                                fontSizeSp = 11,
                                                secondary = !loggedIn && platform.supportsAccountLogin,
                                                accent = loggedIn || !platform.supportsAccountLogin,
                                                maxLines = 2
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        loggedIn -> Color(0xFF1FA971)
                                                        !platform.supportsAccountLogin -> pAccent.copy(alpha = 0.72f)
                                                        else -> Color(0x44888888)
                                                    }
                                                )
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 3. Live Queue Summary (with optional fluid accent tint) & #1-004 Usage Accordion
        item(key = "queue-and-tips") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val queueGlowMod = if (settings.enableDynamicCardGlow && activeTaskCount > 0) {
                    Modifier.drawBehind {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.10f),
                                    Color.Transparent
                                )
                            )
                        )
                    }
                } else {
                    Modifier
                }

                PlatformGroupedSection {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(queueGlowMod)
                            .motionPressScale(enabled = settings.enableRichAnimations)
                            .clickable(onClick = onNavigateToDownloads)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            DualText(text = "下载任务概览", fontSizeSp = 14, bold = true)
                            DualText(
                                text = "进行中 $activeTaskCount · 已完成 $completedTaskCount · 首选 ${settings.preferredQuality.displayName}",
                                fontSizeSp = 12,
                                secondary = true,
                                maxLines = 2
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            DualText(text = "查看队列", fontSizeSp = 12, bold = true, accent = true)
                        }
                    }
                }

                val chevronRotation by animateFloatAsState(
                    targetValue = if (guideExpanded) 180f else 0f,
                    animationSpec = tween(
                        durationMillis = if (settings.enableRichAnimations) MotionPromptSpecs.AccordionDurationMs else 1,
                        easing = MotionPromptSpecs.EaseInOutCubic
                    ),
                    label = "guide-chevron"
                )
                PlatformGroupedSection {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { guideExpanded = !guideExpanded }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DualText(text = "提取技巧与兼容说明", fontSizeSp = 14, bold = true)
                            PlatformIcon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "展开说明",
                                tint = platformSecondaryIconColor(),
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = chevronRotation }
                            )
                        }

                        AnimatedVisibility(
                            visible = guideExpanded,
                            enter = expandVertically(
                                animationSpec = tween(
                                    durationMillis = MotionPromptSpecs.AccordionDurationMs,
                                    easing = MotionPromptSpecs.EaseInOutCubic
                                )
                            ) + fadeIn(tween(240)),
                            exit = shrinkVertically(
                                animationSpec = tween(
                                    durationMillis = MotionPromptSpecs.AccordionDurationMs,
                                    easing = MotionPromptSpecs.EaseInOutCubic
                                )
                            ) + fadeOut(tween(180))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DualDivider()
                                Spacer(Modifier.height(2.dp))
                                DualText(
                                    text = "• 直接粘贴包含汉字的完整分享文案即可，无需手动删减文字。",
                                    fontSizeSp = 12,
                                    secondary = true
                                )
                                DualText(
                                    text = "• 多条链接用换行或空格隔开即可批量解析，支持弹窗多选勾选或「极速直下」。",
                                    fontSizeSp = 12,
                                    secondary = true
                                )
                                DualText(
                                    text = "• 设置 → 解析策略内可为每个平台单独配置预设规则（默认清晰度 / 自动存封面图 / 命名）。",
                                    fontSizeSp = 12,
                                    secondary = true
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Persisted Recent Parses OR #1-053 Empty State Lift
        if (historyMedia.isNotEmpty()) {
            item(key = "recent-header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DualText(
                        text = "最近解析 (${historyMedia.size})",
                        fontSizeSp = 13,
                        bold = true,
                        secondary = true
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                historyStore.clear()
                                toast("已清空最近解析")
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PlatformIcon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "清空",
                            tint = platformSecondaryIconColor(),
                            modifier = Modifier.size(15.dp)
                        )
                        DualText(text = "清空", fontSizeSp = 12, secondary = true)
                    }
                }
            }

            item(key = "recent-section") {
                PlatformGroupedSection {
                    historyMedia.forEachIndexed { idx, media ->
                        val preferredQuality = settings.effectiveQualityFor(media.platform)
                        val preferredStream = media.streams.getOrNull(
                            pickPreferredStreamIndex(media.streams, preferredQuality)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .motionStaggerReveal(index = idx)
                                .clickable {
                                    activeMedia = media
                                    lastSheetMedia = media
                                    showResultSheet = true
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NetworkCoverImage(
                                url = media.coverUrl,
                                headers = media.streams.firstOrNull()?.headers.orEmpty(),
                                cornerRadius = 10.dp,
                                modifier = Modifier.width(84.dp).aspectRatio(16f / 10f)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PlatformBadge(platform = media.platform)
                                    if (media.author.isNotBlank()) {
                                        DualText(
                                            text = media.author,
                                            fontSizeSp = 11,
                                            secondary = true,
                                            maxLines = 1
                                        )
                                    }
                                }
                                DualText(
                                    text = media.title,
                                    fontSizeSp = 14,
                                    bold = true,
                                    maxLines = 2
                                )
                                if (preferredStream != null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .motionPressScale(enabled = settings.enableRichAnimations)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(accent.copy(alpha = 0.14f))
                                                .clickable {
                                                    downloadScheduler.enqueue(media, preferredStream)
                                                    toast("已入队：${preferredStream.label}")
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            DualText(
                                                text = "直下",
                                                fontSizeSp = 11,
                                                bold = true,
                                                accent = true
                                            )
                                        }
                                        MotionCopyFeedbackButton(
                                            textToCopy = preferredStream.videoUrl,
                                            label = "复制",
                                            onCopied = { toast("直链已复制") }
                                        )
                                    }
                                }
                            }
                        }
                        if (idx < historyMedia.lastIndex) {
                            DualDivider(modifier = Modifier.padding(start = 112.dp))
                        }
                    }
                }
            }
        } else {
            item(key = "recent-empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .motionStaggerReveal(index = 0)
                ) {
                    PlatformEmptyState(
                        title = "暂无解析历史",
                        message = "复制任意平台分享口令并点击「粘贴」，或使用系统分享直接发送到 ${AppBrand.HEADER_NAME}",
                        icon = Icons.Rounded.Link,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    val mediaToDisplay = activeMedia ?: lastSheetMedia
    PlatformModalSheet(
        visible = showResultSheet && mediaToDisplay != null,
        title = when {
            mediaToDisplay?.streams?.isEmpty() == true && mediaToDisplay.hasImages -> "图集与媒体提取"
            else -> "选择清晰度与提取方式"
        },
        onDismiss = {
            showResultSheet = false
            activeMedia = null
        }
    ) {
        if (mediaToDisplay != null) {
            val isDuplicate = downloadScheduler.hasCompletedTask(
                mediaToDisplay.platform,
                mediaToDisplay.mediaId,
                DownloadMediaKind.VIDEO
            )
            ParsedMediaSheetContent(
                media = mediaToDisplay,
                preferredQuality = settings.effectiveQualityFor(mediaToDisplay.platform),
                isDuplicateDownloaded = isDuplicate,
                onCopiedText = { msg -> toast(msg) },
                onDownload = { stream, includeDanmaku ->
                    downloadScheduler.enqueue(mediaToDisplay, stream, includeDanmaku)
                    showResultSheet = false
                    toast("已加入下载队列")
                },
                onDownloadImages = {
                    downloadScheduler.enqueueImageGallery(mediaToDisplay)
                    showResultSheet = false
                    toast("已加入图集队列 (${mediaToDisplay.imageUrls.size} 张)")
                },
                onDownloadAudioOnly = {
                    downloadScheduler.enqueueAudioOnly(mediaToDisplay)
                    showResultSheet = false
                    toast("已加入纯音频提取队列")
                },
                onDownloadEpisodes = { episodes ->
                    showResultSheet = false
                    toast("正在批量调度 ${episodes.size} 个分P…")
                    scope.launch {
                        var enqueued = 0
                        episodes.forEach { ep ->
                            parserEngine.parse(ep.url, enableSniffer = settings.enableWebViewSniffer)
                                .onSuccess { epMedia ->
                                    val idx = pickPreferredStreamIndex(
                                        epMedia.streams,
                                        settings.effectiveQualityFor(epMedia.platform)
                                    )
                                    epMedia.streams.getOrNull(idx)?.let { stream ->
                                        downloadScheduler.enqueue(epMedia, stream, settings.downloadDanmakuByDefault)
                                        enqueued++
                                    }
                                }
                        }
                        toast("已入队 $enqueued/${episodes.size} 个 B站分P")
                    }
                }
            )
        }
    }

    PlatformModalSheet(
        visible = showBatchSheet && batchResults.isNotEmpty(),
        title = "批量解析结果 (${batchResults.size} 项)",
        onDismiss = { showBatchSheet = false }
    ) {
        BatchParseSelectionSheetContent(
            items = batchResults.toList(),
            settings = settings,
            onDownloadSelected = { pairs ->
                pairs.forEach { (media, stream) ->
                    downloadScheduler.enqueue(media, stream)
                }
                showBatchSheet = false
                toast("已批量加入 ${pairs.size} 个下载任务")
            }
        )
    }
}

fun pickPreferredStreamIndex(
    streams: List<VideoStreamOption>,
    quality: PreferredQuality
): Int {
    if (streams.isEmpty()) return 0
    if (quality == PreferredQuality.HIGHEST) return 0
    val target = quality.targetHeight
    val bestFit = streams.withIndex()
        .filter { it.value.height > 0 }
        .minByOrNull { kotlin.math.abs(it.value.height - target) }
    return bestFit?.index ?: 0
}

private fun extractStreamCodecTag(stream: VideoStreamOption): String = stream.effectiveCodecTag

private enum class SheetExtractMode(val label: String) {
    VIDEO("视频流"),
    IMAGES("图集"),
    AUDIO("纯音频"),
    EPISODES("多P选集")
}

@Composable
fun ParsedMediaSheetContent(
    media: ParsedMedia,
    preferredQuality: PreferredQuality,
    isDuplicateDownloaded: Boolean = false,
    onCopiedText: (String) -> Unit,
    onDownload: (VideoStreamOption, Boolean) -> Unit,
    onDownloadImages: () -> Unit = {},
    onDownloadAudioOnly: () -> Unit = {},
    onDownloadEpisodes: (List<MediaEpisode>) -> Unit = {}
) {
    val streams = media.streams
    val settings = LocalAppSettings.current
    val availableModes = remember(media.mediaId) {
        buildList {
            if (streams.isNotEmpty()) add(SheetExtractMode.VIDEO)
            if (media.hasImages) add(SheetExtractMode.IMAGES)
            if (media.hasAudioOnly) add(SheetExtractMode.AUDIO)
            if (media.hasEpisodes) add(SheetExtractMode.EPISODES)
        }
    }
    var activeMode by remember(media.mediaId) {
        mutableStateOf(availableModes.firstOrNull() ?: SheetExtractMode.VIDEO)
    }
    val recommendedIdx = remember(media.mediaId, preferredQuality) {
        pickPreferredStreamIndex(streams, preferredQuality)
    }
    var selectedIdx by remember(media.mediaId, preferredQuality) {
        mutableIntStateOf(recommendedIdx)
    }
    var includeDanmaku by remember(media.mediaId, settings.downloadDanmakuByDefault) {
        mutableStateOf(settings.downloadDanmakuByDefault && !media.danmakuUrl.isNullOrBlank())
    }
    val selectedEpisodeIndices = remember(media.mediaId) {
        mutableStateListOf<Int>().apply {
            addAll(media.episodes.map { it.index })
        }
    }
    var compactInfo by remember { mutableStateOf(false) }
    var metaExpanded by remember { mutableStateOf(false) }
    val aiClient = remember { com.mediagrab.network.HttpClientFactory.create() }
    androidx.compose.runtime.DisposableEffect(aiClient) {
        onDispose { aiClient.close() }
    }
    var aiInsight by remember(media.mediaId) {
        mutableStateOf(com.mediagrab.parser.SmartMediaAiAssistant.analyzeMediaLocal(media))
    }
    androidx.compose.runtime.LaunchedEffect(media.mediaId, settings.enableAiAssistant, settings.aiApiKey, settings.aiApiBaseUrl) {
        if (settings.enableAiAssistant) {
            aiInsight = com.mediagrab.parser.SmartMediaAiAssistant.enhanceMedia(aiClient, media, settings)
        }
    }

    val chosen = streams.getOrNull(selectedIdx.coerceIn(0, (streams.size - 1).coerceAtLeast(0)))
    val accent = platformAccentColor()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Preview Header + Deduplication badge + Single/Multi-line density toggle
        PlatformGroupedSection {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NetworkCoverImage(
                        url = media.coverUrl ?: media.imageUrls.firstOrNull(),
                        headers = streams.firstOrNull()?.headers.orEmpty(),
                        cornerRadius = 10.dp,
                        modifier = Modifier.width(104.dp).aspectRatio(16f / 10f)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                PlatformBadge(platform = media.platform)
                                if (media.author.isNotBlank()) {
                                    DualText(text = media.author, fontSizeSp = 12, secondary = true, maxLines = 1)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accent.copy(alpha = 0.12f))
                                    .clickable { compactInfo = !compactInfo }
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                PlatformIcon(
                                    imageVector = Icons.Rounded.ViewAgenda,
                                    contentDescription = "切换信息密度",
                                    tint = accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                DualText(
                                    text = if (compactInfo) "单行" else "详细",
                                    fontSizeSp = 10,
                                    bold = true,
                                    accent = true
                                )
                            }
                        }
                        DualText(
                            text = media.title,
                            fontSizeSp = 14,
                            bold = true,
                            maxLines = if (compactInfo) 1 else 3
                        )
                        if (isDuplicateDownloaded && settings.skipDuplicateDownloads) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x221FA971))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                DualText(
                                    text = "✓ 本地已有下载记录（防重提示）",
                                    fontSizeSp = 10,
                                    bold = true,
                                    accent = true
                                )
                            }
                        }
                    }
                }

                // Expandable technical metadata bar
                val chevronAngle by animateFloatAsState(
                    targetValue = if (metaExpanded) 180f else 0f,
                    animationSpec = tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)
                )
                DualDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { metaExpanded = !metaExpanded }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val chosenInfo = when {
                        activeMode == SheetExtractMode.IMAGES -> "无水印图集 (${media.imageUrls.size} 张)" +
                            if (media.hasLivePhotos) " · 含 ${media.livePhotos.size} 个实况图" else ""
                        activeMode == SheetExtractMode.AUDIO -> media.audioTrack?.label ?: "独立音频流"
                        activeMode == SheetExtractMode.EPISODES -> "B站多P列表 (${media.episodes.size} 集)"
                        chosen != null -> "${chosen.effectiveCodecTag} · ${chosen.effectiveDeliveryKind.badgeLabel} · ${chosen.watermarkStatus.badgeLabel}"
                        else -> "媒体元数据"
                    }
                    DualText(text = chosenInfo, fontSizeSp = 12, secondary = true)
                    PlatformIcon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = "展开元数据",
                        tint = platformSecondaryIconColor(),
                        modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevronAngle }
                    )
                }

                AnimatedVisibility(
                    visible = metaExpanded,
                    enter = expandVertically(tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)) + fadeIn(),
                    exit = shrinkVertically(tween(MotionPromptSpecs.AccordionDurationMs, easing = MotionPromptSpecs.EaseInOutCubic)) + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DualText(text = "媒体 ID：${media.mediaId}", fontSizeSp = 11, secondary = true)
                        media.sourceNote?.takeIf { it.isNotBlank() }?.let { note ->
                            DualText(text = "来源说明：$note", fontSizeSp = 11, accent = true)
                        }
                        chosen?.let {
                            DualText(text = "轨道标识：${it.id}", fontSizeSp = 11, secondary = true)
                            DualText(
                                text = if (it.requiresMuxing) "封装策略：独立视频轨 + 音频轨（Media3 无损混流）" else "封装策略：单文件 MP4 直接写入相册",
                                fontSizeSp = 11,
                                secondary = true
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MotionCopyFeedbackButton(
                                textToCopy = media.title,
                                label = "复制文案",
                                onCopied = { onCopiedText("视频文案已复制") }
                            )
                            if (!media.coverUrl.isNullOrBlank()) {
                                MotionCopyFeedbackButton(
                                    textToCopy = media.coverUrl,
                                    label = "复制封面链接",
                                    onCopied = { onCopiedText("封面链接已复制") }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (settings.enableAiAssistant) {
            PlatformGroupedSection {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            PlatformIcon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "AI 洞察",
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                            DualText(
                                text = "${aiInsight.engineLabel} · 清洗命名「${aiInsight.polishedTitle}」",
                                fontSizeSp = 12,
                                bold = true,
                                accent = true,
                                maxLines = 1,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        }
                        MotionCopyFeedbackButton(
                            textToCopy = aiInsight.polishedTitle,
                            label = "复制标题",
                            onCopied = { onCopiedText("AI 清洗标题已复制") }
                        )
                    }
                    DualText(text = aiInsight.summary, fontSizeSp = 11, secondary = true, maxLines = 2)
                    DualText(text = "建议：${aiInsight.qualityAdvice}", fontSizeSp = 11, accent = true, maxLines = 2)
                    if (aiInsight.tags.isNotEmpty()) {
                        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            aiInsight.tags.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(accent.copy(alpha = 0.11f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    DualText(text = "#$tag", fontSizeSp = 10, bold = true, accent = true)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (availableModes.size > 1) {
            PlatformSegmentedTabs(
                items = availableModes.map { mode ->
                    when (mode) {
                        SheetExtractMode.VIDEO -> "视频 (${streams.size})"
                        SheetExtractMode.IMAGES -> "图集 (${media.imageUrls.size})"
                        SheetExtractMode.AUDIO -> "纯音频"
                        SheetExtractMode.EPISODES -> "多P (${media.episodes.size})"
                    }
                },
                selectedIndex = availableModes.indexOf(activeMode).coerceAtLeast(0),
                onSelected = { idx -> activeMode = availableModes[idx] },
                modifier = Modifier.fillMaxWidth()
            )
        }

        when (activeMode) {
            SheetExtractMode.IMAGES -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        media.imageUrls.take(4).forEach { imgUrl ->
                            NetworkCoverImage(
                                url = imgUrl,
                                headers = media.streams.firstOrNull()?.headers.orEmpty(),
                                cornerRadius = 8.dp,
                                modifier = Modifier.weight(1f).aspectRatio(1f)
                            )
                        }
                    }
                    if (media.hasLivePhotos) {
                        DualText(
                            text = "检测到 ${media.livePhotos.size} 张实况图 (LivePhoto)，保存图片时可另于主视频模式下载动态片段",
                            fontSizeSp = 11,
                            secondary = true
                        )
                    }
                    PlatformActionButton(
                        text = "保存全部图片 (${media.imageUrls.size} 张 -> Pictures)",
                        variant = ActionButtonVariant.Filled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .motionPressScale(enabled = settings.enableRichAnimations),
                        onClick = onDownloadImages
                    )
                }
            }

            SheetExtractMode.AUDIO -> {
                val track = media.audioTrack
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlatformGroupedSection {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DualText(text = track?.label ?: "独立音频流", fontSizeSp = 14, bold = true)
                            DualText(text = "将直接提取音频流并写入系统音乐目录 (Music/)", fontSizeSp = 12, secondary = true)
                        }
                    }
                    if (track != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MotionCopyFeedbackButton(
                                textToCopy = track.audioUrl,
                                label = "复制音频直链",
                                onCopied = { onCopiedText("音频直链已复制") }
                            )
                            PlatformActionButton(
                                text = "提取纯音频",
                                variant = ActionButtonVariant.Filled,
                                modifier = Modifier
                                    .weight(1f)
                                    .motionPressScale(enabled = settings.enableRichAnimations),
                                onClick = onDownloadAudioOnly
                            )
                        }
                    }
                }
            }

            SheetExtractMode.EPISODES -> {
                val selectedEps = media.episodes.filter { it.index in selectedEpisodeIndices }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DualText(
                            text = "已选 ${selectedEps.size}/${media.episodes.size} 集",
                            fontSizeSp = 12,
                            bold = true,
                            accent = true
                        )
                        DualText(
                            text = if (selectedEps.size == media.episodes.size) "取消全选" else "全选分P",
                            fontSizeSp = 12,
                            bold = true,
                            accent = true,
                            modifier = Modifier.clickable {
                                if (selectedEps.size == media.episodes.size) {
                                    selectedEpisodeIndices.clear()
                                } else {
                                    selectedEpisodeIndices.clear()
                                    selectedEpisodeIndices.addAll(media.episodes.map { it.index })
                                }
                            }
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        media.episodes.forEach { ep ->
                            val checked = ep.index in selectedEpisodeIndices
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (checked) accent.copy(alpha = 0.09f) else Color.Transparent)
                                    .border(1.dp, if (checked) accent else Color(0x28888888), RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (checked) selectedEpisodeIndices.remove(ep.index)
                                        else selectedEpisodeIndices.add(ep.index)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PlatformIcon(
                                    imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (checked) accent else Color(0x77888888),
                                    modifier = Modifier.size(18.dp)
                                )
                                DualText(
                                    text = ep.title,
                                    fontSizeSp = 13,
                                    bold = checked,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    PlatformActionButton(
                        text = "批量解析并下载所选 (${selectedEps.size} P)",
                        enabled = selectedEps.isNotEmpty(),
                        variant = ActionButtonVariant.Filled,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onDownloadEpisodes(selectedEps) }
                    )
                }
            }

            SheetExtractMode.VIDEO -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    streams.forEachIndexed { idx, stream ->
                        val isSelected = idx == selectedIdx
                        val isRecommended = idx == recommendedIdx
                        val borderColor = if (isSelected) accent else Color(0x28888888)
                        val bgColor = if (isSelected) accent.copy(alpha = 0.09f) else Color.Transparent

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .motionPressScale(enabled = settings.enableRichAnimations)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bgColor)
                                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                                .clickable { selectedIdx = idx }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DualText(
                                        text = stream.label,
                                        fontSizeSp = 14,
                                        bold = isSelected,
                                        accent = isSelected,
                                        maxLines = 1
                                    )
                                    if (isRecommended) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(accent.copy(alpha = 0.16f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            DualText(text = "推荐", fontSizeSp = 10, bold = true, accent = true)
                                        }
                                    }
                                }
                                if (!compactInfo) {
                                    val dims = if (stream.width > 0 && stream.height > 0) "${stream.width}×${stream.height}" else "自适应分辨率"
                                    val delivery = stream.effectiveDeliveryKind.badgeLabel
                                    val wm = stream.watermarkStatus.badgeLabel
                                    DualText(
                                        text = "$dims · ${stream.effectiveCodecTag} · $delivery · $wm",
                                        fontSizeSp = 11,
                                        secondary = true,
                                        maxLines = 1
                                    )
                                }
                            }
                            PlatformIcon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isSelected) accent else Color(0x66888888),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (!media.danmakuUrl.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { includeDanmaku = !includeDanmaku }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlatformIcon(
                                imageVector = if (includeDanmaku) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (includeDanmaku) accent else Color(0x77888888),
                                modifier = Modifier.size(18.dp)
                            )
                            DualText(text = "附带下载 B站 XML 弹幕 (Downloads/${AppBrand.STORAGE_FOLDER})", fontSizeSp = 12, secondary = !includeDanmaku, accent = includeDanmaku)
                        }
                    }
                }

                if (chosen != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MotionCopyFeedbackButton(
                            textToCopy = chosen.videoUrl,
                            label = "复制直链",
                            onCopied = { onCopiedText("直链已复制") }
                        )
                        PlatformActionButton(
                            text = "下载",
                            variant = ActionButtonVariant.Filled,
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations),
                            onClick = { onDownload(chosen, includeDanmaku) }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun BatchParseSelectionSheetContent(
    items: List<ParsedMedia>,
    settings: AppSettings,
    onDownloadSelected: (List<Pair<ParsedMedia, VideoStreamOption>>) -> Unit
) {
    val selectedFlags = remember(items) {
        mutableStateListOf<Boolean>().apply {
            items.forEach { add(it.streams.isNotEmpty()) }
        }
    }
    val accent = platformAccentColor()
    val selectedCount = selectedFlags.count { it }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DualText(
                text = "已选中 $selectedCount / ${items.size} 条",
                fontSizeSp = 13,
                bold = true,
                accent = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .clickable {
                            val target = selectedCount < items.size
                            for (i in selectedFlags.indices) {
                                selectedFlags[i] = target && items[i].streams.isNotEmpty()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    DualText(
                        text = if (selectedCount < items.size) "全选" else "全不选",
                        fontSizeSp = 12,
                        bold = true,
                        accent = true
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x16888888))
                        .clickable {
                            for (i in selectedFlags.indices) {
                                selectedFlags[i] = !selectedFlags[i] && items[i].streams.isNotEmpty()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    DualText(text = "反选", fontSizeSp = 12, secondary = true)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEachIndexed { idx, media ->
                val checked = selectedFlags.getOrElse(idx) { false }
                val streamIdx = pickPreferredStreamIndex(
                    media.streams,
                    settings.effectiveQualityFor(media.platform)
                )
                val stream = media.streams.getOrNull(streamIdx)
                val borderColor = if (checked) accent else Color(0x28888888)
                val bgColor = if (checked) accent.copy(alpha = 0.08f) else Color.Transparent

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                        .clickable(enabled = stream != null) {
                            if (idx in selectedFlags.indices) {
                                selectedFlags[idx] = !checked
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val icon = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank
                    val tint = if (checked) accent else Color(0x88888888)
                    PlatformIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                    NetworkCoverImage(
                        url = media.coverUrl,
                        headers = stream?.headers.orEmpty(),
                        cornerRadius = 8.dp,
                        modifier = Modifier.width(64.dp).aspectRatio(16f / 10f)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PlatformBadge(platform = media.platform)
                            if (stream != null) {
                                DualText(text = stream.label, fontSizeSp = 11, accent = true, maxLines = 1)
                            }
                        }
                        DualText(text = media.title, fontSizeSp = 13, bold = true, maxLines = 2)
                    }
                }
            }
        }

        PlatformActionButton(
            text = "批量加入下载队列 ($selectedCount)",
            enabled = selectedCount > 0,
            variant = ActionButtonVariant.Filled,
            modifier = Modifier
                .fillMaxWidth()
                .motionPressScale(enabled = settings.enableRichAnimations),
            onClick = {
                val chosenPairs = items.mapIndexedNotNull { idx, media ->
                    if (!selectedFlags.getOrElse(idx) { false }) return@mapIndexedNotNull null
                    val streamIdx = pickPreferredStreamIndex(
                        media.streams,
                        settings.effectiveQualityFor(media.platform)
                    )
                    media.streams.getOrNull(streamIdx)?.let { media to it }
                }
                if (chosenPairs.isNotEmpty()) {
                    onDownloadSelected(chosenPairs)
                }
            }
        )
        Spacer(Modifier.height(4.dp))
    }
}
