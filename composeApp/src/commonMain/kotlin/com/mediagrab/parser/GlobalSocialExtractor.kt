package com.mediagrab.parser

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

/**
 * Unified extractor for ParseDock's remaining public platforms:
 * Dailymotion, Vimeo, Reddit, Facebook, Threads, Pinterest, VK Video, and OK.ru.
 * Uses direct public player configs / JSON endpoints where available, falling back to
 * OpenGraph + structured metadata extraction + Android WebView sniffer.
 */
class GlobalSocialExtractor(
    private val client: HttpClient,
    override val platform: PlatformType,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val mobileUa =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val ogTitleRegex = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ogImageRegex = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ogVideoRegex = Regex("""<meta[^>]+property=["']og:video(?::url|:secure_url)?["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val videoJsonRegex = Regex(""""(?:hd_src_no_ratelimit|hd_src|sd_src|playable_url_quality_hd|playable_url|video_url|contentUrl|mp4Url|m3u8Url|hlsUrl)"\s*:\s*"(https?:[^"]+)"""")

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val expanded = if (needsRedirectResolve(url)) {
            resolveFinalUrl(client, url, desktopUa, cookieHeader).replace("http://", "https://")
        } else {
            url.trim().replace("http://", "https://")
        }
        val mediaId = extractId(expanded)

        // Platform-specific direct API routes
        when (platform) {
            PlatformType.DAILYMOTION -> {
                val dm = runCatching { fetchDailymotion(mediaId, expanded, cookieHeader) }.getOrNull()
                if (dm != null) return@runCatching dm
            }
            PlatformType.VIMEO -> {
                val vm = runCatching { fetchVimeo(mediaId, expanded, cookieHeader) }.getOrNull()
                if (vm != null) return@runCatching vm
            }
            PlatformType.REDDIT -> {
                val rd = runCatching { fetchReddit(mediaId, expanded) }.getOrNull()
                if (rd != null) return@runCatching rd
            }
            else -> Unit
        }

        // OpenGraph / JSON metadata HTML pass
        val htmlResult = runCatching {
            val html = client.get(expanded) {
                header(HttpHeaders.UserAgent, desktopUa)
                header(HttpHeaders.AcceptLanguage, "en-US,en;q=0.9,zh-CN;q=0.8")
                if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
            }.bodyAsText()
            parseGenericSocialHtml(mediaId = mediaId, pageUrl = expanded, html = html, cookieHeader = cookieHeader)
        }
        htmlResult.getOrNull()?.takeIf { it.streams.isNotEmpty() || it.imageUrls.isNotEmpty() }?.let {
            return@runCatching it
        }

        // WebView sniffer pass
        val sniffed = webSniffer.sniffVideo(
            platform = platform,
            mediaId = mediaId,
            targetUrl = expanded,
            userAgent = if (platform == PlatformType.THREADS || platform == PlatformType.PINTEREST) mobileUa else desktopUa,
            session = session
        )
        if (sniffed != null && (sniffed.streams.isNotEmpty() || sniffed.imageUrls.isNotEmpty())) {
            return@runCatching sniffed
        }

        throw (htmlResult.exceptionOrNull() ?: IllegalStateException("未能从 ${platform.displayName} 页面获取可用媒体（可能受网络地区屏蔽、私密权限或需登录后查看）"))
    }

    private fun needsRedirectResolve(url: String): Boolean {
        val lower = url.lowercase()
        return "dai.ly/" in lower || "redd.it/" in lower || "fb.watch/" in lower || "pin.it/" in lower
    }

    private fun extractId(url: String): String {
        val id = when (platform) {
            PlatformType.DAILYMOTION -> Regex("""/(?:video|embed/video)/([A-Za-z0-9]+)""").find(url)?.groupValues?.get(1)
            PlatformType.VIMEO -> Regex("""vimeo\.com/(?:video/)?(\d+)""").find(url)?.groupValues?.get(1)
            PlatformType.REDDIT -> Regex("""/comments/([A-Za-z0-9]+)""").find(url)?.groupValues?.get(1)
            PlatformType.PINTEREST -> Regex("""/pin/(\d+)""").find(url)?.groupValues?.get(1)
            else -> Regex("""/(\d{6,})(?:[/?#]|$)""").find(url)?.groupValues?.get(1)
        }
        return id ?: "${platform.name.lowercase()}_${url.hashCode().toUInt()}"
    }

    private suspend fun fetchDailymotion(videoId: String, pageUrl: String, cookieHeader: String): ParsedMedia {
        val raw = client.get("https://www.dailymotion.com/player/metadata/video/$videoId") {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://www.dailymotion.com/")
            if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
        }.bodyAsText()
        return parseDailymotionMetadata(videoId, pageUrl, raw)
    }

    internal fun parseDailymotionMetadata(videoId: String, pageUrl: String, jsonText: String): ParsedMedia {
        val root = HttpClientFactory.sharedJson.parseToJsonElement(jsonText) as? JsonObject
            ?: error("Dailymotion 元数据无效")
        root["error"]?.let { err ->
            val msg = (err as? JsonObject)?.get("title")?.jsonPrimitive?.contentOrNull ?: "Dailymotion 视频不可用"
            error(msg)
        }
        val title = root["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "Dailymotion_$videoId" }
        val author = (root["owner"] as? JsonObject)?.get("screenname")?.jsonPrimitive?.contentOrNull.orEmpty()
        val cover = root["poster_url"]?.jsonPrimitive?.contentOrNull
            ?: (root["posters"] as? JsonObject)?.values?.lastOrNull()?.jsonPrimitive?.contentOrNull
        val headers = mapOf(HttpHeaders.UserAgent to desktopUa, HttpHeaders.Referrer to pageUrl)
        val streams = mutableListOf<VideoStreamOption>()
        val qualities = root["qualities"] as? JsonObject
        qualities?.entries?.sortedByDescending { it.key.toIntOrNull() ?: 0 }?.forEach { (qKey, qVal) ->
            val arr = qVal as? JsonArray ?: return@forEach
            arr.forEachIndexed { idx, el ->
                val obj = el as? JsonObject ?: return@forEachIndexed
                val u = obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") } ?: return@forEachIndexed
                val type = obj["type"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
                val isHls = "mpegurl" in type || ".m3u8" in u.lowercase()
                val h = qKey.toIntOrNull() ?: 0
                val label = if (qKey == "auto") "自适应流 (Auto)" else "${qKey}P ${if (isHls) "HLS" else "MP4"}"
                streams.add(
                    VideoStreamOption(
                        id = "dm_${videoId}_${qKey}_$idx",
                        label = label,
                        videoUrl = u,
                        headers = headers,
                        height = h,
                        deliveryKind = if (isHls) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                        codec = if (isHls) "HLS" else "H264",
                        watermarkStatus = WatermarkStatus.NO_WATERMARK
                    )
                )
            }
        }
        require(streams.isNotEmpty()) { "Dailymotion 未返回可播放线路" }
        return ParsedMedia(
            platform = PlatformType.DAILYMOTION,
            mediaId = videoId,
            title = title,
            author = author,
            coverUrl = cover,
            streams = streams
        )
    }

    private suspend fun fetchVimeo(videoId: String, pageUrl: String, cookieHeader: String): ParsedMedia {
        val raw = client.get("https://player.vimeo.com/video/$videoId/config") {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, pageUrl)
            if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
        }.bodyAsText()
        return parseVimeoConfig(videoId, pageUrl, raw)
    }

    internal fun parseVimeoConfig(videoId: String, pageUrl: String, jsonText: String): ParsedMedia {
        val root = HttpClientFactory.sharedJson.parseToJsonElement(jsonText) as? JsonObject
            ?: error("Vimeo 配置 JSON 无效")
        val videoObj = root["video"] as? JsonObject
        val title = videoObj?.get("title")?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "Vimeo_$videoId" }
        val author = (videoObj?.get("owner") as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
        val cover = (videoObj?.get("thumbs") as? JsonObject)?.values?.firstOrNull()?.jsonPrimitive?.contentOrNull
        val headers = mapOf(HttpHeaders.UserAgent to desktopUa, HttpHeaders.Referrer to pageUrl)
        val streams = mutableListOf<VideoStreamOption>()
        val files = (root["request"] as? JsonObject)?.get("files") as? JsonObject
        val progressive = (files?.get("progressive") as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .sortedByDescending { it["height"]?.jsonPrimitive?.intOrNull ?: 0 }
        progressive.forEachIndexed { idx, obj ->
            val u = obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") } ?: return@forEachIndexed
            val w = obj["width"]?.jsonPrimitive?.intOrNull ?: 0
            val h = obj["height"]?.jsonPrimitive?.intOrNull ?: 0
            val q = obj["quality"]?.jsonPrimitive?.contentOrNull ?: "${h}P"
            streams.add(
                VideoStreamOption(
                    id = "vm_mp4_$idx",
                    label = "$q MP4 直链",
                    videoUrl = u,
                    headers = headers,
                    width = w,
                    height = h,
                    deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                    codec = "H264",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        }
        val hlsCdns = (files?.get("hls") as? JsonObject)?.get("cdns") as? JsonObject
        hlsCdns?.values?.firstOrNull()?.let { it as? JsonObject }?.get("url")?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.startsWith("http") }
            ?.let { hlsUrl ->
                streams.add(
                    VideoStreamOption(
                        id = "vm_hls",
                        label = "HLS 自适应流",
                        videoUrl = hlsUrl,
                        headers = headers,
                        deliveryKind = StreamDeliveryKind.HLS_STREAM,
                        codec = "HLS",
                        watermarkStatus = WatermarkStatus.NO_WATERMARK
                    )
                )
            }
        require(streams.isNotEmpty()) { "Vimeo 未返回公开流（可能设置了嵌入限制或密码）" }
        return ParsedMedia(
            platform = PlatformType.VIMEO,
            mediaId = videoId,
            title = title,
            author = author,
            coverUrl = cover,
            streams = streams
        )
    }

    private suspend fun fetchReddit(postId: String, pageUrl: String): ParsedMedia {
        val cleanBase = pageUrl.substringBefore('?').trimEnd('/')
        val raw = client.get("$cleanBase.json") {
            header(HttpHeaders.UserAgent, "android:com.mediagrab.app:v1.0 (by /u/mediagrab)")
            header(HttpHeaders.Accept, "application/json")
        }.bodyAsText()
        val arr = HttpClientFactory.sharedJson.parseToJsonElement(raw) as? JsonArray
            ?: error("Reddit JSON 格式无效")
        val postData = (((arr.firstOrNull() as? JsonObject)?.get("data") as? JsonObject)
            ?.get("children") as? JsonArray)?.firstOrNull()?.let { it as? JsonObject }
            ?.get("data") as? JsonObject
            ?: error("未找到 Reddit 帖文内容")

        val title = postData["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "Reddit_$postId" }
        val author = postData["author"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val thumbnail = postData["thumbnail"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") }
        val headers = mapOf(HttpHeaders.UserAgent to desktopUa)
        val streams = mutableListOf<VideoStreamOption>()

        val redditVideo = ((postData["secure_media"] as? JsonObject) ?: (postData["media"] as? JsonObject))
            ?.get("reddit_video") as? JsonObject
        val fallbackMp4 = redditVideo?.get("fallback_url")?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") }
        val hlsUrl = redditVideo?.get("hls_url")?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") }
        val w = redditVideo?.get("width")?.jsonPrimitive?.intOrNull ?: 0
        val h = redditVideo?.get("height")?.jsonPrimitive?.intOrNull ?: 0
        if (hlsUrl != null) {
            streams.add(
                VideoStreamOption(
                    id = "rd_hls",
                    label = if (h > 0) "HLS 含音频 (${h}P)" else "HLS 含音频流",
                    videoUrl = hlsUrl,
                    headers = headers,
                    width = w,
                    height = h,
                    deliveryKind = StreamDeliveryKind.HLS_STREAM,
                    codec = "HLS",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        }
        if (fallbackMp4 != null) {
            val audioGuess = fallbackMp4.replace(Regex("""DASH_\d+\.mp4"""), "DASH_audio.mp4")
                .takeIf { it != fallbackMp4 }
            streams.add(
                VideoStreamOption(
                    id = "rd_mp4",
                    label = if (h > 0) "${h}P MP4" else "MP4 线路",
                    videoUrl = fallbackMp4,
                    audioUrl = audioGuess,
                    headers = headers,
                    width = w,
                    height = h,
                    deliveryKind = if (audioGuess != null) StreamDeliveryKind.DASH_MUX else StreamDeliveryKind.VIDEO_ONLY,
                    codec = "H264",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        }

        val images = mutableListOf<String>()
        val directUrl = postData["url_overridden_by_dest"]?.jsonPrimitive?.contentOrNull
        if (directUrl != null && (".jpg" in directUrl.lowercase() || ".png" in directUrl.lowercase() || ".webp" in directUrl.lowercase())) {
            images.add(directUrl)
        }
        (postData["media_metadata"] as? JsonObject)?.values?.forEach { child ->
            val obj = child as? JsonObject ?: return@forEach
            val u = (obj["s"] as? JsonObject)?.get("u")?.jsonPrimitive?.contentOrNull?.let(::unescapeHtmlEntities)
            if (u != null && u.startsWith("http")) images.add(u)
        }
        require(streams.isNotEmpty() || images.isNotEmpty()) { "该 Reddit 帖文未包含视频或图片" }
        return ParsedMedia(
            platform = PlatformType.REDDIT,
            mediaId = postId,
            title = title,
            author = author,
            coverUrl = thumbnail ?: images.firstOrNull(),
            streams = streams,
            imageUrls = images.distinct()
        )
    }

    internal fun parseGenericSocialHtml(
        mediaId: String,
        pageUrl: String,
        html: String,
        cookieHeader: String = ""
    ): ParsedMedia {
        val title = unescapeHtmlEntities(
            ogTitleRegex.find(html)?.groupValues?.get(1).orEmpty()
        ).trim().ifBlank { "${platform.displayName}_$mediaId" }
        val cover = ogImageRegex.find(html)?.groupValues?.get(1)?.let(::unescapeHtmlEntities)
            ?.replace("http://", "https://")?.takeIf { it.startsWith("http") }

        val headers = buildMap {
            put(HttpHeaders.UserAgent, desktopUa)
            put(HttpHeaders.Referrer, pageUrl)
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }

        val videoUrls = linkedSetOf<String>()
        ogVideoRegex.findAll(html).forEach { m ->
            val u = unescapeHtmlEntities(m.groupValues[1]).replace("http://", "https://")
            if (u.startsWith("http")) videoUrls.add(u)
        }
        videoJsonRegex.findAll(html).forEach { m ->
            val u = unescapeHtmlEntities(m.groupValues[1]).replace("http://", "https://")
            if (u.startsWith("http") && ".jpg" !in u.lowercase() && ".png" !in u.lowercase()) {
                videoUrls.add(u)
            }
        }

        val streams = videoUrls.take(5).mapIndexed { idx, u ->
            val isHls = ".m3u8" in u.lowercase()
            VideoStreamOption(
                id = "${platform.name.lowercase()}_meta_$idx",
                label = if (isHls) "HLS 清晰流 (${idx + 1})" else "MP4 公开流 (${idx + 1})",
                videoUrl = u,
                headers = headers,
                deliveryKind = if (isHls) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                codec = if (isHls) "HLS" else "H264",
                watermarkStatus = WatermarkStatus.NO_WATERMARK
            )
        }
        val images = if (cover != null && streams.isEmpty() && platform == PlatformType.PINTEREST) {
            listOf(cover)
        } else {
            emptyList()
        }

        return ParsedMedia(
            platform = platform,
            mediaId = mediaId,
            title = title,
            author = platform.displayName,
            coverUrl = cover,
            streams = streams,
            imageUrls = images
        )
    }
}
