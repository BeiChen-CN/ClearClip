package com.mediagrab.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.mediagrab.auth.BilibiliAuthClient
import com.mediagrab.auth.CookieStore
import com.mediagrab.auth.DouyinAuthClient
import com.mediagrab.auth.InMemoryCookieStore
import com.mediagrab.auth.KuaishouAuthClient
import com.mediagrab.auth.XiaohongshuAuthClient
import com.mediagrab.download.DownloadScheduler
import com.mediagrab.download.InMemoryDownloadScheduler
import com.mediagrab.model.PlatformType
import com.mediagrab.network.HttpClientFactory
import com.mediagrab.parser.InMemoryParseHistoryStore
import com.mediagrab.parser.MediaParserEngine
import com.mediagrab.parser.ParseHistoryStore
import com.mediagrab.ui.components.NavTabSpec
import com.mediagrab.ui.components.PlatformBackdropRoot
import com.mediagrab.ui.components.PlatformBottomNavigation
import com.mediagrab.ui.components.PlatformPredictiveBackHandler
import com.mediagrab.ui.components.PlatformStyleThemeHost
import com.mediagrab.ui.components.rememberPlatformGlassSourceModifier
import com.mediagrab.ui.components.rememberPlatformToast
import com.mediagrab.ui.components.rememberWebCookieCleaner
import kotlinx.coroutines.launch

private val MainTabs = listOf(
    NavTabSpec("解析", Icons.Filled.Home, Icons.Outlined.Home),
    NavTabSpec("下载", Icons.Filled.Download, Icons.Outlined.Download),
    NavTabSpec("设置", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun MediaGrabApp(
    cookieStore: CookieStore = remember { InMemoryCookieStore() },
    settingsStore: AppSettingsStore = remember { InMemoryAppSettingsStore() },
    downloadScheduler: DownloadScheduler = remember { InMemoryDownloadScheduler() },
    historyStore: ParseHistoryStore = remember { InMemoryParseHistoryStore() },
    initialSharedText: String? = null,
    requestedTabIndex: Int? = null,
    onRequestedTabHandled: () -> Unit = {},
    clipboardTriggerKey: Int = 0
) {
    val httpClient = remember { HttpClientFactory.create() }
    val biliAuth = remember(httpClient) { BilibiliAuthClient(httpClient) }
    val ksAuth = remember(httpClient) { KuaishouAuthClient(httpClient) }
    val dyAuth = remember(httpClient) { DouyinAuthClient(httpClient) }
    val xhsAuth = remember(httpClient) { XiaohongshuAuthClient(httpClient) }
    val parserEngine = remember(httpClient, cookieStore) { MediaParserEngine(httpClient, cookieStore) }

    DisposableEffect(httpClient) {
        onDispose { httpClient.close() }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { MainTabs.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(requestedTabIndex) {
        val target = requestedTabIndex
        if (target != null && target in 0 until MainTabs.size) {
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = MotionPromptSpecs.interruptibleSpring()
            )
            onRequestedTabHandled()
        }
    }
    val settings by settingsStore.settings.collectAsState()
    val appStrings = remember(settings.appLanguage) { stringsForLanguage(settings.appLanguage) }
    val mainTabs = remember(appStrings) {
        listOf(
            NavTabSpec(appStrings.tabParse, Icons.Filled.Home, Icons.Outlined.Home),
            NavTabSpec(appStrings.tabDownloads, Icons.Filled.Download, Icons.Outlined.Download),
            NavTabSpec(appStrings.tabSettings, Icons.Filled.Settings, Icons.Outlined.Settings)
        )
    }
    val sessions by cookieStore.sessions.collectAsState()
    var requestedLoginPlatform by remember { mutableStateOf<PlatformType?>(null) }
    var lastLoginPlatform by remember { mutableStateOf<PlatformType?>(null) }
    var settingsCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    val smoothBack by animateFloatAsState(
        targetValue = backProgress,
        animationSpec = MotionPromptSpecs.interruptibleSpring()
    )

    if (pagerState.currentPage != 0 || requestedLoginPlatform != null) {
        PlatformPredictiveBackHandler(
            enabled = settings.enablePredictiveBack,
            onProgress = { progress ->
                if (requestedLoginPlatform == null) backProgress = progress
            }
        ) {
            if (requestedLoginPlatform != null) {
                requestedLoginPlatform = null
            } else {
                scope.launch {
                    pagerState.animateScrollToPage(
                        page = 0,
                        animationSpec = MotionPromptSpecs.interruptibleSpring()
                    )
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalUiStyle provides settings.uiStyle,
        LocalAppSettings provides settings,
        LocalAppStrings provides appStrings
    ) {
        PlatformStyleThemeHost(settings = settings) {
            val navPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val bottomPadding = (if (settings.enableFloatingBottomBar) 92.dp else 80.dp) + navPadding
            val toast = rememberPlatformToast()
            val cleanWebCookies = rememberWebCookieCleaner()

            PlatformBackdropRoot(bottomInset = bottomPadding) {
                val glassSourceModifier = rememberPlatformGlassSourceModifier()
                val density = LocalDensity.current
                val edgeThresholdPx = with(density) { 36.dp.toPx() }
                val swipeBackTriggerPx = with(density) { 88.dp.toPx() }
                var edgeSwipeDragPx by remember { mutableFloatStateOf(0f) }
                val animatedEdgeSwipe by animateFloatAsState(
                    targetValue = edgeSwipeDragPx,
                    animationSpec = MotionPromptSpecs.interruptibleSpring()
                )
                val edgeSwipeModifier = if (settings.enableSwipeBackGesture && pagerState.currentPage != 0 && requestedLoginPlatform == null) {
                    Modifier.pointerInput(pagerState.currentPage, settings.enableSwipeBackGesture) {
                        var startedAtEdge = false
                        var totalDx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                startedAtEdge = offset.x <= edgeThresholdPx
                                totalDx = 0f
                            },
                            onDragEnd = {
                                if (startedAtEdge && totalDx >= swipeBackTriggerPx) {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            page = 0,
                                            animationSpec = MotionPromptSpecs.interruptibleSpring()
                                        )
                                    }
                                }
                                startedAtEdge = false
                                edgeSwipeDragPx = 0f
                            },
                            onDragCancel = {
                                startedAtEdge = false
                                edgeSwipeDragPx = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                if (startedAtEdge) {
                                    totalDx = (totalDx + dragAmount).coerceAtLeast(0f)
                                    edgeSwipeDragPx = (totalDx * 0.35f).coerceAtMost(swipeBackTriggerPx)
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }

                Box(modifier = Modifier.fillMaxSize().then(edgeSwipeModifier)) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = settings.hasCompletedOobe,
                        transitionSpec = { MotionPromptSpecs.directionAwareTransform(forward = targetState) },
                        modifier = Modifier.fillMaxSize(),
                        label = "oobe-root-switch"
                    ) { completedOobe ->
                        if (!completedOobe) {
                            OobeOnboardingScreen(
                                settings = settings,
                                settingsStore = settingsStore,
                                sessions = sessions,
                                onOpenPlatformLogin = { platform ->
                                    lastLoginPlatform = platform
                                    requestedLoginPlatform = platform
                                },
                                onFinish = {
                                    settingsStore.update { it.copy(hasCompletedOobe = true) }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(glassSourceModifier)
                                        .graphicsLayer {
                                            val p = smoothBack.coerceIn(0f, 1f)
                                            val edgeShift = animatedEdgeSwipe
                                            if (p > 0.001f || edgeShift > 0.5f) {
                                                val s = 1f - 0.03f * p
                                                scaleX = s
                                                scaleY = s
                                                translationX = 16.dp.toPx() * p + edgeShift
                                            }
                                        },
                                    flingBehavior = PagerDefaults.flingBehavior(
                                        state = pagerState,
                                        snapAnimationSpec = MotionPromptSpecs.interruptibleSpring()
                                    ),
                                    userScrollEnabled = settings.enablePageSwipeGesture
                                ) { page ->
                                    when (page) {
                                        0 -> HomeParseScreen(
                                            initialSharedText = initialSharedText,
                                            clipboardTriggerKey = clipboardTriggerKey,
                                            parserEngine = parserEngine,
                                            downloadScheduler = downloadScheduler,
                                            cookieStore = cookieStore,
                                            historyStore = historyStore,
                                            onNavigateToDownloads = {
                                                scope.launch {
                                                    pagerState.animateScrollToPage(
                                                        page = 1,
                                                        animationSpec = MotionPromptSpecs.interruptibleSpring()
                                                    )
                                                }
                                            },
                                            onOpenPlatformLogin = { platform ->
                                                lastLoginPlatform = platform
                                                requestedLoginPlatform = platform
                                            },
                                            bottomInnerPadding = bottomPadding,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        1 -> DownloadsScreen(
                                            downloadScheduler = downloadScheduler,
                                            onNavigateToParse = {
                                                scope.launch {
                                                    pagerState.animateScrollToPage(
                                                        page = 0,
                                                        animationSpec = MotionPromptSpecs.interruptibleSpring()
                                                    )
                                                }
                                            },
                                            bottomInnerPadding = bottomPadding,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        else -> SettingsScreen(
                                            settingsStore = settingsStore,
                                            cookieStore = cookieStore,
                                            downloadScheduler = downloadScheduler,
                                            historyStore = historyStore,
                                            biliAuth = biliAuth,
                                            ksAuth = ksAuth,
                                            dyAuth = dyAuth,
                                            xhsAuth = xhsAuth,
                                            bottomInnerPadding = bottomPadding,
                                            modifier = Modifier.fillMaxSize(),
                                            activeCategory = settingsCategory,
                                            onActiveCategoryChange = { settingsCategory = it }
                                        )
                                    }
                                }

                                PlatformBottomNavigation(
                                    tabs = mainTabs,
                                    selectedIndex = pagerState.currentPage,
                                    onSelect = { idx ->
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                page = idx,
                                                animationSpec = MotionPromptSpecs.interruptibleSpring()
                                            )
                                        }
                                    },
                                    floating = settings.enableFloatingBottomBar,
                                    liquidGlass = settings.enableLiquidGlass,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }
            }

            val modalPlatform = requestedLoginPlatform ?: lastLoginPlatform
            if (modalPlatform != null) {
                PlatformLoginModalSheet(
                    visible = requestedLoginPlatform != null,
                    platform = modalPlatform,
                    sessions = sessions,
                    cookieStore = cookieStore,
                    biliAuth = biliAuth,
                    ksAuth = ksAuth,
                    dyAuth = dyAuth,
                    xhsAuth = xhsAuth,
                    onDismiss = { requestedLoginPlatform = null },
                    onLoggedIn = {
                        requestedLoginPlatform = null
                        toast("${modalPlatform.displayName} 已登录")
                    },
                    onLoggedOut = {
                        cleanWebCookies()
                        toast("已退出 ${modalPlatform.displayName}")
                    }
                )
            }
        }
    }
}
