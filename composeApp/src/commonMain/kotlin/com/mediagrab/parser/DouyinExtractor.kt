package com.mediagrab.parser

import com.mediagrab.model.AudioTrackOption
import com.mediagrab.model.LivePhotoItem
import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.model.StreamDeliveryKind
import com.mediagrab.model.VideoStreamOption
import com.mediagrab.model.WatermarkStatus
import com.mediagrab.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class DouyinExtractor(
    private val client: HttpClient,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.DOUYIN

    private val mobileUa =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.2 Mobile/15E148 Safari/604.1"
    private val androidMobileUa =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val idRegex = Regex("""/(?:video|note|slides|share/video|share/note|share/slides)/(\d+)""")
    private val modalIdRegex = Regex("""[?&]modal_id=(\d+)""")
    private val routerPrefixRegex = Regex("""window\._ROUTER_DATA\s*=\s*""")
    private val routerScriptRegex = Regex("""<script[^>]+id="_ROUTER_DATA"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
    private val renderDataRegex = Regex("""<script[^>]+id="RENDER_DATA"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val expandedUrl = resolveFinalUrl(client, url, androidMobileUa, cookieHeader)
        val awemeId = idRegex.find(expandedUrl)?.groupValues?.get(1)
            ?: modalIdRegex.find(expandedUrl)?.groupValues?.get(1)
            ?: error("未能提取抖音作品 ID（$expandedUrl）")

        val isSlides = "/slides/" in expandedUrl || "/note/" in expandedUrl
        val sharePageUrl = if (isSlides) {
            "https://www.iesdouyin.com/share/slides/$awemeId/"
        } else {
            "https://www.iesdouyin.com/share/video/$awemeId/"
        }

        val htmlResult = runCatching {
            val html = client.get(sharePageUrl) {
                header(HttpHeaders.UserAgent, mobileUa)
                header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                header(HttpHeaders.AcceptLanguage, "zh-CN,zh;q=0.9")
                header(HttpHeaders.Referrer, "https://www.iesdouyin.com/")
                if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
            }.bodyAsText()
            parseFromShareHtml(awemeId, html, cookieHeader)
        }

        htmlResult.getOrNull()?.let { return@runCatching it }

        // WebView fallback with injected JS XHR/fetch hook: captures aweme detail JSON even when SSR shell lacks videoInfoRes
        // or when video player uses blob: / MSE range chunks.
        val sniffedShare = webSniffer.sniffVideo(
            platform = PlatformType.DOUYIN,
            mediaId = awemeId,
            targetUrl = sharePageUrl,
            userAgent = androidMobileUa,
            session = session
        )
        if (sniffedShare != null) return@runCatching sniffedShare

        val sniffedDesktop = webSniffer.sniffVideo(
            platform = PlatformType.DOUYIN,
            mediaId = awemeId,
            targetUrl = "https://www.douyin.com/video/$awemeId",
            userAgent = desktopUa,
            session = session
        )
        if (sniffedDesktop != null) return@runCatching sniffedDesktop

        val err = htmlResult.exceptionOrNull()?.message.orEmpty()
        error(
            if (cookieHeader.isBlank()) {
                "抖音访客分享页未返回作品数据（可能受端内渲染或风控拦截：$err），建议开启深度嗅探或登录抖音后重试"
            } else {
                err.ifBlank { "未能解析抖音无水印视频" }
            }
        )
    }

    internal fun parseFromShareHtml(
        awemeId: String,
        html: String,
        cookieHeader: String = ""
    ): ParsedMedia {
        val rawJson = routerScriptRegex.find(html)?.groupValues?.get(1)
            ?: extractBalancedJsonAfter(html, routerPrefixRegex)
            ?: renderDataRegex.find(html)?.groupValues?.get(1)?.let(::decodeUrlEncodedJson)
            ?: error("未能提取抖音页面数据")

        val root = HttpClientFactory.sharedJson.parseToJsonElement(rawJson)
        val item = findFirstMediaItemObject(root)
            ?: error("页面数据为空或需端内渲染")

        val desc = item["desc"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "抖音作品_$awemeId" }
        val author = item["author"]?.jsonObject?.get("nickname")?.jsonPrimitive?.contentOrNull.orEmpty()

        val headers = buildMap {
            put(HttpHeaders.UserAgent, androidMobileUa)
            put(HttpHeaders.Referrer, "https://www.douyin.com/")
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }

        // Extract images & optional per-slide live photos for图文笔记
        val imageUrls = mutableListOf<String>()
        val livePhotos = mutableListOf<LivePhotoItem>()
        val imagesArray = item["images"] as? JsonArray
        imagesArray?.forEach { el ->
            val imgObj = el as? JsonObject ?: return@forEach
            val imgUrl = (imgObj["url_list"] as? JsonArray)
                ?.firstOrNull()?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.startsWith("http") }
            if (imgUrl != null) {
                imageUrls.add(imgUrl)
                val slideVideoUrl = (imgObj["video"] as? JsonObject)
                    ?.get("play_addr")?.let { it as? JsonObject }
                    ?.get("url_list")?.let { it as? JsonArray }
                    ?.firstOrNull()?.jsonPrimitive?.contentOrNull
                    ?.replace("playwm", "play")
                    ?.takeIf { it.startsWith("http") }
                if (slideVideoUrl != null) {
                    livePhotos.add(LivePhotoItem(imageUrl = imgUrl, videoUrl = slideVideoUrl, headers = headers))
                }
            }
        }

        // Extract optional music/soundtrack audio track
        val musicObj = item["music"] as? JsonObject
        val musicTitle = musicObj?.get("title")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "抖音原声音乐" }
        val musicUrl = (musicObj?.get("play_url") as? JsonObject)
            ?.get("url_list")?.let { it as? JsonArray }
            ?.firstOrNull()?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.startsWith("http") }
        val audioTrack = musicUrl?.let {
            AudioTrackOption(label = musicTitle, audioUrl = it, headers = headers)
        }

        val videoObj = item["video"] as? JsonObject
        val coverUrl = videoObj?.get("cover")?.let { it as? JsonObject }
            ?.get("url_list")?.let { it as? JsonArray }
            ?.firstOrNull()?.jsonPrimitive?.contentOrNull
            ?: imageUrls.firstOrNull()

        val streams = mutableListOf<VideoStreamOption>()
        if (videoObj != null) {
            val playAddr = videoObj["play_addr"] as? JsonObject
            val width = playAddr?.get("width")?.jsonPrimitive?.intOrNull ?: 0
            val height = playAddr?.get("height")?.jsonPrimitive?.intOrNull ?: 0
            val rawUrls = (playAddr?.get("url_list") as? JsonArray)
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                .orEmpty()

            rawUrls.map { it.replace("playwm", "play") }
                .distinct()
                .forEachIndexed { idx, streamUrl ->
                    val qualitySuffix = if (height > 0) " (${height}P)" else ""
                    streams.add(
                        VideoStreamOption(
                            id = "dy_default_$idx",
                            label = if (idx == 0) "无水印高清$qualitySuffix" else "备用线路 ${idx + 1}$qualitySuffix",
                            videoUrl = streamUrl,
                            headers = headers,
                            width = width,
                            height = height,
                            deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                            codec = "H264",
                            watermarkStatus = WatermarkStatus.NO_WATERMARK
                        )
                    )
                }
        }

        require(streams.isNotEmpty() || imageUrls.isNotEmpty()) { "未找到有效无水印视频或图集资源" }

        return ParsedMedia(
            platform = PlatformType.DOUYIN,
            mediaId = awemeId,
            title = desc,
            author = author,
            coverUrl = coverUrl,
            streams = streams,
            imageUrls = imageUrls.distinct(),
            livePhotos = livePhotos,
            audioTrack = audioTrack
        )
    }

    private fun findFirstMediaItemObject(element: JsonElement): JsonObject? {
        when (element) {
            is JsonObject -> {
                val itemList = element["item_list"] as? JsonArray
                if (itemList != null && itemList.isNotEmpty()) {
                    val first = itemList.firstOrNull() as? JsonObject
                    if (first != null && isDouyinMediaItem(first)) return first
                }
                for (key in listOf("aweme_detail", "awemeDetail", "awemeInfo", "detail")) {
                    val candidate = element[key] as? JsonObject
                    if (candidate != null && isDouyinMediaItem(candidate)) return candidate
                }
                if (isDouyinMediaItem(element) && (element["aweme_id"] != null || element["desc"] != null)) {
                    return element
                }
                for (value in element.values) {
                    val found = findFirstMediaItemObject(value)
                    if (found != null) return found
                }
            }
            is JsonArray -> {
                for (item in element) {
                    val found = findFirstMediaItemObject(item)
                    if (found != null) return found
                }
            }
            else -> Unit
        }
        return null
    }

    private fun isDouyinMediaItem(obj: JsonObject): Boolean {
        val hasVideo = obj["video"] is JsonObject
        val hasImages = (obj["images"] as? JsonArray)?.isNotEmpty() == true
        return hasVideo || hasImages
    }

    private fun decodeUrlEncodedJson(encoded: String): String = decodePercentEncoded(encoded)
}
