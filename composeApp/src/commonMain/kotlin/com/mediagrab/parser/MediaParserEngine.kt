package com.mediagrab.parser

import com.mediagrab.auth.CookieStore
import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformType
import io.ktor.client.HttpClient

class MediaParserEngine(
    private val client: HttpClient,
    private val cookieStore: CookieStore,
    private val webSniffer: WebSniffer = createPlatformWebSniffer()
) {
    private fun extractorFor(platform: PlatformType, enableSniffer: Boolean): MediaExtractor {
        val sniffer = if (enableSniffer) webSniffer else NoOpWebSniffer
        return when (platform) {
            PlatformType.BILIBILI -> BilibiliExtractor(client)
            PlatformType.DOUYIN -> DouyinExtractor(client, sniffer)
            PlatformType.KUAISHOU -> KuaishouExtractor(client, sniffer)
            PlatformType.XIAOHONGSHU -> XiaohongshuExtractor(client, sniffer)
            PlatformType.IQIYI,
            PlatformType.YOUKU,
            PlatformType.TENCENT_VIDEO,
            PlatformType.HONGGUO -> LongVideoAndDramaExtractor(client, platform, sniffer)
            PlatformType.WECHAT_MP -> WeChatMpExtractor(client, sniffer)
            PlatformType.ACFUN -> AcFunExtractor(client, sniffer)
            PlatformType.X_TWITTER -> XTwitterExtractor(client, sniffer)
            PlatformType.TIKTOK -> TikTokExtractor(client, sniffer)
            PlatformType.YOUTUBE -> YouTubeExtractor(client, sniffer)
            PlatformType.REDDIT,
            PlatformType.VIMEO,
            PlatformType.DAILYMOTION,
            PlatformType.FACEBOOK,
            PlatformType.THREADS,
            PlatformType.PINTEREST,
            PlatformType.VK,
            PlatformType.OK_RU -> GlobalSocialExtractor(client, platform, sniffer)
        }
    }

    suspend fun parse(
        rawInput: String,
        enableSniffer: Boolean = true,
        onStage: (String) -> Unit = {}
    ): Result<ParsedMedia> {
        onStage("① 正在识别链接与来源平台…")
        val routed = LinkRouter.route(rawInput)
            ?: return Result.failure(IllegalArgumentException("未识别到受支持平台链接（已支持 B站 / 抖音 / 快手 / 小红书 / 微信公众号 / AcFun / YouTube / TikTok / X 等 21 个站点）"))
        val session = cookieStore.getSession(routed.platform)
        val authHint = if (session?.isValid == true) "已登录态" else "访客直连"
        onStage("② 正在请求 ${routed.platform.displayName}（$authHint" + if (enableSniffer) " · 含深度嗅探" else "" + "）…")
        val extractor = extractorFor(routed.platform, enableSniffer)
        val res = extractor.extract(routed.rawUrl, session)
        onStage(if (res.isSuccess) "③ 轨道与格式整理完成" else "✕ ${routed.platform.displayName} 解析未命中")
        return res
    }

    suspend fun parseAll(
        rawInput: String,
        enableSniffer: Boolean = true,
        onStage: (String) -> Unit = {}
    ): List<Result<ParsedMedia>> {
        onStage("① 正在批量提取文本中的分享链接…")
        val routes = LinkRouter.routeAll(rawInput)
        if (routes.isEmpty()) {
            return listOf(Result.failure(IllegalArgumentException("未识别到任何支持链接")))
        }
        return routes.mapIndexed { idx, routed ->
            onStage("② 正在解析 (${idx + 1}/${routes.size})：${routed.platform.displayName}…")
            val extractor = extractorFor(routed.platform, enableSniffer)
            val session = cookieStore.getSession(routed.platform)
            extractor.extract(routed.rawUrl, session)
        }
    }
}
