package com.mediagrab.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mediagrab.auth.CookieStore
import com.mediagrab.download.DownloadScheduler
import com.mediagrab.model.DownloadMediaKind
import com.mediagrab.model.ParsedMedia
import com.mediagrab.network.HttpClientFactory
import com.mediagrab.parser.ClassifiedParseError
import com.mediagrab.parser.LinkRouter
import com.mediagrab.parser.MediaParserEngine
import com.mediagrab.parser.ParseHistoryStore
import com.mediagrab.parser.classifyParseFailure
import com.mediagrab.ui.components.ActionButtonVariant
import com.mediagrab.ui.components.DualText
import com.mediagrab.ui.components.PlatformActionButton
import com.mediagrab.ui.components.PlatformActivityIndicator
import com.mediagrab.ui.components.PlatformStyleThemeHost
import com.mediagrab.ui.components.platformSurfaceColor
import com.mediagrab.ui.components.rememberPlatformToast
import kotlinx.coroutines.launch

@Composable
fun QuickShareSheetHost(
    sharedText: String,
    cookieStore: CookieStore,
    settingsStore: AppSettingsStore,
    downloadScheduler: DownloadScheduler,
    historyStore: ParseHistoryStore,
    onOpenMain: () -> Unit,
    onClose: () -> Unit
) {
    val settings by settingsStore.settings.collectAsState()
    val appStrings = remember(settings.appLanguage) { stringsForLanguage(settings.appLanguage) }
    val httpClient = remember { HttpClientFactory.create() }
    val parserEngine = remember(httpClient, cookieStore) { MediaParserEngine(httpClient, cookieStore) }
    DisposableEffect(httpClient) { onDispose { httpClient.close() } }

    CompositionLocalProvider(
        LocalUiStyle provides settings.uiStyle,
        LocalAppSettings provides settings,
        LocalAppStrings provides appStrings
    ) {
        PlatformStyleThemeHost(settings = settings) {
            QuickShareOverlayContent(
                sharedText = sharedText,
                parserEngine = parserEngine,
                scheduler = downloadScheduler,
                historyStore = historyStore,
                onOpenMain = onOpenMain,
                onClose = onClose
            )
        }
    }
}

@Composable
private fun QuickShareOverlayContent(
    sharedText: String,
    parserEngine: MediaParserEngine,
    scheduler: DownloadScheduler,
    historyStore: ParseHistoryStore,
    onOpenMain: () -> Unit,
    onClose: () -> Unit
) {
    val settings = LocalAppSettings.current
    val toast = rememberPlatformToast()
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var parseStage by remember { mutableStateOf("① 正在识别链接与来源平台…") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var classifiedErr by remember { mutableStateOf<ClassifiedParseError?>(null) }
    var parsedMedia by remember { mutableStateOf<ParsedMedia?>(null) }

    LaunchedEffect(sharedText) {
        loading = true
        errorMsg = null
        classifiedErr = null
        val routedPlatform = LinkRouter.route(sharedText)?.platform
        parserEngine.parse(
            rawInput = sharedText,
            enableSniffer = settings.enableWebViewSniffer,
            onStage = { parseStage = it }
        ).onSuccess { media ->
            if (settings.saveParseHistory) {
                historyStore.record(media, settings.maxHistoryCount)
            }
            parsedMedia = media
            loading = false
        }.onFailure { err ->
            val msg = err.message ?: "解析失败"
            errorMsg = msg
            classifiedErr = routedPlatform?.let { classifyParseFailure(it, msg) }
            loading = false
        }
    }

    val surfaceColor = platformSurfaceColor()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(surfaceColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DualText(text = "${AppBrand.HEADER_NAME} · 快速解析下载", fontSizeSp = 15, bold = true)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DualText(
                        text = "打开主界面",
                        fontSizeSp = 12,
                        bold = true,
                        accent = true,
                        modifier = Modifier.clickable(onClick = onOpenMain)
                    )
                    DualText(
                        text = "关闭",
                        fontSizeSp = 12,
                        secondary = true,
                        modifier = Modifier.clickable(onClick = onClose)
                    )
                }
            }

            when {
                loading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformActivityIndicator(modifier = Modifier.size(22.dp))
                    Column(
                        modifier = Modifier.padding(start = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        DualText(text = "正在快速解析直链…", fontSizeSp = 13, bold = true)
                        DualText(text = parseStage, fontSizeSp = 11, secondary = true)
                    }
                }

                errorMsg != null -> Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DualText(
                        text = classifiedErr?.title ?: "解析失败",
                        fontSizeSp = 14,
                        bold = true
                    )
                    DualText(text = errorMsg ?: "解析失败", fontSizeSp = 13, secondary = true)
                    classifiedErr?.let { c ->
                        DualText(text = "建议：${c.category.suggestion}", fontSizeSp = 12, accent = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlatformActionButton(
                            text = "去主界面处理",
                            variant = ActionButtonVariant.Filled,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenMain
                        )
                        PlatformActionButton(
                            text = "关闭",
                            variant = ActionButtonVariant.Outlined,
                            modifier = Modifier.weight(1f),
                            onClick = onClose
                        )
                    }
                }

                parsedMedia != null -> {
                    val media = parsedMedia!!
                    val isDup = scheduler.hasCompletedTask(media.platform, media.mediaId, DownloadMediaKind.VIDEO)
                    ParsedMediaSheetContent(
                        media = media,
                        preferredQuality = settings.effectiveQualityFor(media.platform),
                        isDuplicateDownloaded = isDup,
                        onCopiedText = { msg -> toast(msg) },
                        onDownload = { stream, includeDanmaku ->
                            scheduler.enqueue(media, stream, includeDanmaku)
                            toast("已加入后台下载队列")
                            onClose()
                        },
                        onDownloadImages = {
                            scheduler.enqueueImageGallery(media)
                            toast("已加入图集队列 (${media.imageUrls.size} 张)")
                            onClose()
                        },
                        onDownloadAudioOnly = {
                            scheduler.enqueueAudioOnly(media)
                            toast("已加入纯音频提取队列")
                            onClose()
                        },
                        onDownloadEpisodes = { eps ->
                            scope.launch {
                                var count = 0
                                eps.forEach { ep ->
                                    parserEngine.parse(ep.url, enableSniffer = settings.enableWebViewSniffer)
                                        .onSuccess { epMedia ->
                                            val idx = pickPreferredStreamIndex(
                                                epMedia.streams,
                                                settings.effectiveQualityFor(epMedia.platform)
                                            )
                                            epMedia.streams.getOrNull(idx)?.let { s ->
                                                scheduler.enqueue(epMedia, s, settings.downloadDanmakuByDefault)
                                                count++
                                            }
                                        }
                                }
                                toast("已批量加入 $count 集到下载队列")
                                onClose()
                            }
                        }
                    )
                }
            }
        }
    }
}
