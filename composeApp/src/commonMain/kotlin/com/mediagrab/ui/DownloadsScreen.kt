package com.mediagrab.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material3.Icon as Md3Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mediagrab.download.DownloadScheduler
import com.mediagrab.model.DownloadMediaKind
import com.mediagrab.model.DownloadStatus
import com.mediagrab.model.DownloadTask
import com.mediagrab.ui.components.ActionButtonVariant
import com.mediagrab.ui.components.DualDivider
import com.mediagrab.ui.components.DualText
import com.mediagrab.ui.components.MotionCopyFeedbackButton
import com.mediagrab.ui.components.PlatformActionButton
import com.mediagrab.ui.components.PlatformBadge
import com.mediagrab.ui.components.PlatformEmptyState
import com.mediagrab.ui.components.PlatformGroupedSection
import com.mediagrab.ui.components.PlatformIcon
import com.mediagrab.ui.components.PlatformLazyScaffold
import com.mediagrab.ui.components.PlatformModalSheet
import com.mediagrab.ui.components.PlatformPredictiveBackHandler
import com.mediagrab.ui.components.PlatformProgressBar
import com.mediagrab.ui.components.PlatformSegmentedTabs
import com.mediagrab.ui.components.accentColor
import com.mediagrab.ui.components.platformAccentColor
import com.mediagrab.ui.components.platformSecondaryIconColor
import com.mediagrab.ui.components.rememberMediaFileOpener
import com.mediagrab.ui.components.rememberPlatformToast
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Composable
fun DownloadsScreen(
    downloadScheduler: DownloadScheduler,
    onNavigateToParse: () -> Unit,
    bottomInnerPadding: Dp,
    modifier: Modifier = Modifier
) {
    val tasks by downloadScheduler.tasks.collectAsState()
    var filterIdx by remember { mutableIntStateOf(0) }
    var inspectedTaskId by remember { mutableStateOf<String?>(null) }
    val density = LocalDensity.current
    val toast = rememberPlatformToast()
    val openMediaFile = rememberMediaFileOpener()
    val settings = LocalAppSettings.current
    val strings = LocalAppStrings.current

    val activeTasks = remember(tasks) {
        tasks.filter {
            it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.MUXING
        }
    }
    val finishedTasks = remember(tasks) {
        tasks.filter {
            it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED
        }
    }
    val hasFailedTasks = remember(tasks) { tasks.any { it.status == DownloadStatus.FAILED } }
    val hasClearableTasks = remember(tasks) {
        tasks.any { it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.CANCELLED }
    }

    val visibleTasks = when (filterIdx) {
        1 -> activeTasks
        2 -> finishedTasks
        else -> tasks
    }
    val inspectedTask = remember(tasks, inspectedTaskId) {
        tasks.firstOrNull { it.id == inspectedTaskId }
    }

    if (inspectedTask != null) {
        PlatformPredictiveBackHandler(enabled = settings.enablePredictiveBack) {
            inspectedTaskId = null
        }
    }

    PlatformLazyScaffold(
        title = strings.downloadsTitle,
        compactTitle = !settings.enableLargeTitle,
        bottomInnerPadding = bottomInnerPadding,
        modifier = modifier
    ) {
        item(key = "filter-bar") {
            PlatformSegmentedTabs(
                items = listOf(
                    "${strings.downloadsAllTab} (${tasks.size})",
                    "${strings.downloadsActiveTab} (${activeTasks.size})",
                    "${strings.downloadsDoneTab} (${finishedTasks.size})"
                ),
                selectedIndex = filterIdx,
                onSelected = { filterIdx = it },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (activeTasks.isNotEmpty() || hasFailedTasks || hasClearableTasks) {
            item(key = "batch-actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasFailedTasks) {
                        PlatformActionButton(
                            text = strings.retryFailedAction,
                            variant = ActionButtonVariant.Tonal,
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations),
                            onClick = {
                                downloadScheduler.retryFailed()
                                toast(strings.retryFailedAction)
                            }
                        )
                    }
                    if (activeTasks.isNotEmpty()) {
                        PlatformActionButton(
                            text = strings.cancelAllAction,
                            variant = ActionButtonVariant.Outlined,
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations),
                            onClick = {
                                downloadScheduler.cancelAllActive()
                                toast(strings.cancelAllAction)
                            }
                        )
                    }
                    if (hasClearableTasks) {
                        PlatformActionButton(
                            text = strings.clearFinishedAction,
                            variant = ActionButtonVariant.Outlined,
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations),
                            onClick = {
                                downloadScheduler.clearFinished()
                                toast(strings.clearFinishedAction)
                            }
                        )
                    }
                }
            }
        }

        if (visibleTasks.isEmpty()) {
            item(key = "empty-state") {
                AnimatedContent(
                    targetState = filterIdx,
                    transitionSpec = { MotionPromptSpecs.tabContentTransform(density) },
                    label = "downloads-empty-tab"
                ) { currentTab ->
                    val emptyTitle = when (currentTab) {
                        1 -> strings.downloadsActiveTab
                        2 -> strings.downloadsDoneTab
                        else -> strings.emptyDownloadsTitle
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .motionStaggerReveal(index = 0)
                    ) {
                        PlatformEmptyState(
                            title = if (currentTab == 0) emptyTitle else "${strings.emptyDownloadsTitle} · $emptyTitle",
                            message = strings.emptyDownloadsSubtitle,
                            icon = Icons.Rounded.DownloadDone,
                            actionLabel = strings.tabParse,
                            onAction = onNavigateToParse,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            itemsIndexed(visibleTasks, key = { _, t -> t.id }) { idx, task ->
                DownloadTaskCard(
                    task = task,
                    onClick = { inspectedTaskId = task.id },
                    onOpen = {
                        val uri = task.outputUri
                        if (!uri.isNullOrBlank()) {
                            val mime = when (task.mediaKind) {
                                DownloadMediaKind.IMAGE_GALLERY -> "image/*"
                                DownloadMediaKind.AUDIO_ONLY -> "audio/*"
                                DownloadMediaKind.VIDEO -> "video/*"
                            }
                            if (!openMediaFile(uri, mime)) {
                                toast("未找到可打开该文件的系统播放器")
                            }
                        }
                    },
                    onRetry = { downloadScheduler.retry(task.id) },
                    onCancel = { downloadScheduler.cancel(task.id) },
                    onCopiedUrl = { toast(strings.copyDirectUrl) },
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = tween(
                                durationMillis = MotionPromptSpecs.TabContentFadeInMs,
                                delayMillis = MotionPromptSpecs.TabContentFadeInDelayMs,
                                easing = MotionPromptSpecs.EaseOutCubic
                            ),
                            placementSpec = MotionPromptSpecs.intOffsetSpring(),
                            fadeOutSpec = tween(durationMillis = MotionPromptSpecs.TabContentFadeOutMs)
                        )
                )
            }
        }
    }

    PlatformModalSheet(
        visible = inspectedTask != null,
        title = strings.traceSheetTitle,
        onDismiss = { inspectedTaskId = null }
    ) {
        if (inspectedTask != null) {
            TaskPipelineDetailSheetContent(
                task = inspectedTask,
                onOpen = {
                    val uri = inspectedTask.outputUri
                    if (!uri.isNullOrBlank()) {
                        val mime = when (inspectedTask.mediaKind) {
                            DownloadMediaKind.IMAGE_GALLERY -> "image/*"
                            DownloadMediaKind.AUDIO_ONLY -> "audio/*"
                            DownloadMediaKind.VIDEO -> "video/*"
                        }
                        if (!openMediaFile(uri, mime)) {
                            toast("未找到可打开该文件的系统播放器")
                        }
                    }
                },
                onCopyUrl = { toast(strings.copyDirectUrl) },
                onRetry = { downloadScheduler.retry(inspectedTask.id) },
                onCancel = { downloadScheduler.cancel(inspectedTask.id) },
                onClose = { inspectedTaskId = null }
            )
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onCopiedUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = LocalAppSettings.current
    val strings = LocalAppStrings.current
    val percent = (task.progress * 100f).roundToInt().coerceIn(0, 100)
    val statusText = when (task.status) {
        DownloadStatus.QUEUED -> strings.statusQueued
        DownloadStatus.DOWNLOADING -> "${strings.statusDownloading} $percent%"
        DownloadStatus.MUXING -> strings.statusMuxing
        DownloadStatus.COMPLETED -> "${strings.statusCompleted} · Movies/${AppBrand.STORAGE_FOLDER}"
        DownloadStatus.FAILED -> task.errorMessage ?: strings.statusFailed
        DownloadStatus.CANCELLED -> strings.statusCanceled
    }

    PlatformGroupedSection(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    MotionTaskStatusIcon(
                        status = task.status,
                        primaryColor = task.platform.accentColor(),
                        size = 24.dp
                    )
                    PlatformBadge(platform = task.platform)
                    if (task.streamLabel.isNotBlank()) {
                        DualText(text = task.streamLabel, fontSizeSp = 12, secondary = true, maxLines = 1)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (task.videoUrl.isNotBlank()) {
                        MotionCopyFeedbackButton(
                            textToCopy = task.videoUrl,
                            label = strings.copyDirectUrl,
                            onCopied = onCopiedUrl
                        )
                    }
                    PlatformIcon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = platformSecondaryIconColor(),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            DualText(
                text = task.title,
                fontSizeSp = 15,
                bold = true,
                maxLines = 2
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DualText(
                    text = statusText,
                    fontSizeSp = 13,
                    accent = task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.MUXING || task.status == DownloadStatus.COMPLETED,
                    secondary = task.status == DownloadStatus.QUEUED || task.status == DownloadStatus.CANCELLED,
                    modifier = Modifier.weight(1f)
                )
                if (task.traceSteps.isNotEmpty()) {
                    DualText(
                        text = task.traceSteps.last(),
                        fontSizeSp = 11,
                        secondary = true,
                        maxLines = 1
                    )
                }
            }

            if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.MUXING) {
                PlatformProgressBar(
                    progress = task.progress,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if ((task.status == DownloadStatus.COMPLETED && !task.outputUri.isNullOrBlank()) ||
                task.status == DownloadStatus.FAILED ||
                task.status == DownloadStatus.CANCELLED ||
                task.status == DownloadStatus.QUEUED ||
                task.status == DownloadStatus.DOWNLOADING
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (task.status == DownloadStatus.COMPLETED && !task.outputUri.isNullOrBlank()) {
                        PlatformActionButton(
                            text = "打开播放",
                            variant = ActionButtonVariant.Tonal,
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations),
                            onClick = onOpen
                        )
                    }
                    if (task.status == DownloadStatus.COMPLETED && !task.outputUri.isNullOrBlank()) {
                PlatformActionButton(
                    text = "打开文件",
                    variant = ActionButtonVariant.Tonal,
                    modifier = Modifier.weight(1f),
                    onClick = onOpen
                )
            } else if (task.status == DownloadStatus.FAILED || task.status == DownloadStatus.CANCELLED) {
                        PlatformActionButton(
                            text = strings.retryTask,
                            variant = ActionButtonVariant.Filled,
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations),
                            onClick = onRetry
                        )
                    }
                    if (task.status == DownloadStatus.QUEUED || task.status == DownloadStatus.DOWNLOADING) {
                        PlatformActionButton(
                            text = strings.cancelTask,
                            variant = ActionButtonVariant.Outlined,
                            modifier = Modifier
                                .weight(1f)
                                .motionPressScale(enabled = settings.enableRichAnimations),
                            onClick = onCancel
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskPipelineDetailSheetContent(
    task: DownloadTask,
    onOpen: () -> Unit,
    onCopyUrl: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = task.platform.accentColor()
    val fallbackAccent = platformAccentColor()
    val dotColor = if (task.status == DownloadStatus.FAILED) androidx.compose.ui.graphics.Color(0xFFD93025) else accent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlatformGroupedSection {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlatformBadge(platform = task.platform)
                    if (task.streamLabel.isNotBlank()) {
                        DualText(text = task.streamLabel, fontSizeSp = 12, bold = true, accent = true)
                    }
                }
                DualText(text = task.title, fontSizeSp = 15, bold = true, maxLines = 3)
                if (task.author.isNotBlank()) {
                    DualText(text = "@${task.author}", fontSizeSp = 12, secondary = true)
                }
            }
        }

        PlatformGroupedSection(header = strings.traceTimelineTitle) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                if (task.traceSteps.isEmpty()) {
                    DualText(text = strings.traceEmptyLabel, fontSizeSp = 13, secondary = true)
                } else {
                    task.traceSteps.forEachIndexed { idx, step ->
                        val isLast = idx == task.traceSteps.lastIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(18.dp).fillMaxHeight()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isLast) dotColor else fallbackAccent.copy(alpha = 0.72f))
                                )
                                if (!isLast) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .weight(1f)
                                            .background(fallbackAccent.copy(alpha = 0.25f))
                                    )
                                }
                            }
                            DualText(
                                text = step,
                                fontSizeSp = 13,
                                bold = isLast,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(bottom = if (isLast) 2.dp else 12.dp)
                            )
                        }
                    }
                }
            }
        }

        PlatformGroupedSection(header = strings.traceStreamInfoTitle) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!task.outputUri.isNullOrBlank()) {
                    DualText(text = strings.traceOutputUriTitle, fontSizeSp = 11, secondary = true)
                    DualText(text = task.outputUri, fontSizeSp = 12, accent = true, maxLines = 2)
                    DualDivider()
                }
                if (task.videoUrl.isNotBlank()) {
                    DualText(text = task.videoUrl, fontSizeSp = 11, secondary = true, maxLines = 3)
                }
                if (!task.errorMessage.isNullOrBlank()) {
                    DualText(
                        text = task.errorMessage,
                        fontSizeSp = 12,
                        bold = true
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (task.videoUrl.isNotBlank()) {
                MotionCopyFeedbackButton(
                    textToCopy = task.videoUrl,
                    label = strings.copyDirectUrl,
                    onCopied = onCopyUrl
                )
                Spacer(Modifier.width(2.dp))
            }
            if (task.status == DownloadStatus.COMPLETED && !task.outputUri.isNullOrBlank()) {
                PlatformActionButton(
                    text = "打开文件",
                    variant = ActionButtonVariant.Tonal,
                    modifier = Modifier.weight(1f),
                    onClick = onOpen
                )
            } else if (task.status == DownloadStatus.FAILED || task.status == DownloadStatus.CANCELLED) {
                PlatformActionButton(
                    text = strings.retryTask,
                    variant = ActionButtonVariant.Tonal,
                    modifier = Modifier.weight(1f),
                    onClick = onRetry
                )
            } else if (task.status == DownloadStatus.QUEUED || task.status == DownloadStatus.DOWNLOADING) {
                PlatformActionButton(
                    text = strings.cancelTask,
                    variant = ActionButtonVariant.Outlined,
                    modifier = Modifier.weight(1f),
                    onClick = onCancel
                )
            }
            PlatformActionButton(
                text = strings.closeAction,
                variant = ActionButtonVariant.Filled,
                modifier = Modifier.weight(1f),
                onClick = onClose
            )
        }
    }
}
