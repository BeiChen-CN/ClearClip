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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Extractor for X (Twitter) public posts: queries api.fxtwitter.com / api.vxtwitter.com / syndication,
 * returning MP4 bitrate variants, HLS fallback, and multi-photo tweet galleries without login.
 */
class XTwitterExtractor(
    private val client: HttpClient,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.X_TWITTER

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val statusRegex = Regex("""/(?:([A-Za-z0-9_]+)/)?status/(\d+)""")

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val expanded = if ("t.co/" in url.lowercase()) {
            resolveFinalUrl(client, url, desktopUa, cookieHeader)
        } else {
            url
        }
        val match = statusRegex.find(expanded)
            ?: error("未能提取 X (Twitter) 帖文 ID：$expanded")
        val handle = match.groupValues[1].ifBlank { "i" }
        val statusId = match.groupValues[2]

        val fxResult = runCatching {
            val raw = client.get("https://api.fxtwitter.com/$handle/status/$statusId") {
                header(HttpHeaders.UserAgent, desktopUa)
                header(HttpHeaders.Accept, "application/json")
            }.bodyAsText()
            parseFxTwitterJson(statusId, raw)
        }
        fxResult.getOrNull()?.let { return@runCatching it }

        val vxResult = runCatching {
            val raw = client.get("https://api.vxtwitter.com/$handle/status/$statusId") {
                header(HttpHeaders.UserAgent, desktopUa)
                header(HttpHeaders.Accept, "application/json")
            }.bodyAsText()
            parseVxTwitterJson(statusId, raw)
        }
        vxResult.getOrNull()?.let { return@runCatching it }

        val canonicalUrl = "https://x.com/$handle/status/$statusId"
        val sniffed = webSniffer.sniffVideo(
            platform = PlatformType.X_TWITTER,
            mediaId = statusId,
            targetUrl = canonicalUrl,
            userAgent = desktopUa,
            session = session
        )
        sniffed ?: throw (fxResult.exceptionOrNull() ?: vxResult.exceptionOrNull() ?: IllegalStateException("未能提取 X (Twitter) 公开媒体（可能为私密账号、敏感内容限制或网络地区受限）"))
    }

    internal fun parseFxTwitterJson(statusId: String, jsonText: String): ParsedMedia {
        val root = HttpClientFactory.sharedJson.parseToJsonElement(jsonText) as? JsonObject
            ?: error("FxTwitter 响应格式无效")
        val code = root["code"]?.jsonPrimitive?.intOrNull ?: 200
        if (code != 200) {
            error(root["message"]?.jsonPrimitive?.contentOrNull ?: "X 帖文不可访问 ($code)")
        }
        val tweet = root["tweet"] as? JsonObject ?: error("FxTwitter 缺少 tweet 字段")
        val authorObj = tweet["author"] as? JsonObject
        val authorName = authorObj?.get("name")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val screenName = authorObj?.get("screen_name")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val authorDisplay = if (screenName.isNotBlank() && authorName.isNotBlank()) {
            "$authorName (@$screenName)"
        } else {
            authorName.ifBlank { screenName }
        }
        val textTitle = tweet["text"]?.jsonPrimitive?.contentOrNull
            ?.replace(Regex("""https?://t\.co/\S+"""), "")
            ?.trim()
            ?.take(80)
            ?.ifBlank { "X 帖文_$statusId" }
            ?: "X 帖文_$statusId"

        val mediaObj = tweet["media"] as? JsonObject
            ?: error("该 X 帖文未包含视频或图片媒体")

        val headers = mapOf(
            HttpHeaders.UserAgent to desktopUa,
            HttpHeaders.Referrer to "https://x.com/"
        )
        val streams = mutableListOf<VideoStreamOption>()
        val seenUrls = hashSetOf<String>()
        var coverUrl: String? = null

        val videos = mediaObj["videos"] as? JsonArray
        videos?.forEachIndexed { vIdx, vEl ->
            val vObj = vEl as? JsonObject ?: return@forEachIndexed
            if (coverUrl == null) {
                coverUrl = vObj["thumbnail_url"]?.jsonPrimitive?.contentOrNull
            }
            val vw = vObj["width"]?.jsonPrimitive?.intOrNull ?: 0
            val vh = vObj["height"]?.jsonPrimitive?.intOrNull ?: 0
            val variants = (vObj["variants"] as? JsonArray) ?: (vObj["formats"] as? JsonArray)
            val sortedMp4 = variants.orEmpty()
                .mapNotNull { it as? JsonObject }
                .filter { obj ->
                    val u = obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val ct = obj["content_type"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val container = obj["container"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    u.startsWith("http") && ("mp4" in ct || container == "mp4" || ".mp4" in u.lowercase())
                }
                .sortedByDescending { it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0 }

            sortedMp4.forEachIndexed { idx, obj ->
                val videoUrl = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@forEachIndexed
                if (seenUrls.add(videoUrl)) {
                    val bitrateKbps = (obj["bitrate"]?.jsonPrimitive?.intOrNull ?: 0) / 1000
                    val dimsMatch = Regex("""/(\d+)x(\d+)/""").find(videoUrl)
                    val w = dimsMatch?.groupValues?.get(1)?.toIntOrNull() ?: vw
                    val h = dimsMatch?.groupValues?.get(2)?.toIntOrNull() ?: vh
                    val qualityTag = if (h > 0) "${h}P" else "线路 ${idx + 1}"
                    val brTag = if (bitrateKbps > 0) " · ${bitrateKbps}kbps" else ""
                    val multiPrefix = if (videos.size > 1) "P${vIdx + 1} · " else ""
                    streams.add(
                        VideoStreamOption(
                            id = "x_mp4_${vIdx}_$idx",
                            label = "${multiPrefix}$qualityTag$brTag",
                            videoUrl = videoUrl,
                            headers = headers,
                            width = w,
                            height = h,
                            deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                            codec = "H264",
                            watermarkStatus = WatermarkStatus.NO_WATERMARK
                        )
                    )
                }
            }

            // Also include HLS fallback if present
            variants.orEmpty().mapNotNull { it as? JsonObject }.forEach { obj ->
                val u = obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (u.startsWith("http") && ".m3u8" in u.lowercase() && seenUrls.add(u)) {
                    streams.add(
                        VideoStreamOption(
                            id = "x_hls_$vIdx",
                            label = "HLS 自适应流",
                            videoUrl = u,
                            headers = headers,
                            width = vw,
                            height = vh,
                            deliveryKind = StreamDeliveryKind.HLS_STREAM,
                            codec = "HLS",
                            watermarkStatus = WatermarkStatus.NO_WATERMARK
                        )
                    )
                }
            }
        }

        val photos = (mediaObj["photos"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull }
            .filter { it.startsWith("http") }
            .distinct()

        require(streams.isNotEmpty() || photos.isNotEmpty()) { "未找到 X 帖文视频或图片直链" }
        return ParsedMedia(
            platform = PlatformType.X_TWITTER,
            mediaId = statusId,
            title = textTitle,
            author = authorDisplay,
            coverUrl = coverUrl ?: photos.firstOrNull(),
            streams = streams,
            imageUrls = photos
        )
    }

    internal fun parseVxTwitterJson(statusId: String, jsonText: String): ParsedMedia {
        val root = HttpClientFactory.sharedJson.parseToJsonElement(jsonText) as? JsonObject
            ?: error("VxTwitter 响应无效")
        val title = root["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().take(80)
            .ifBlank { "X 帖文_$statusId" }
        val author = root["user_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val headers = mapOf(HttpHeaders.UserAgent to desktopUa, HttpHeaders.Referrer to "https://x.com/")
        val urls = (root["mediaURLs"] as? JsonArray).orEmpty()
            .mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf { u -> u.startsWith("http") } }
        val videos = urls.filter { ".mp4" in it.lowercase() || "video.twimg.com" in it.lowercase() }
        val images = urls.filter { it !in videos }
        require(videos.isNotEmpty() || images.isNotEmpty()) { "VxTwitter 未返回可用媒体" }
        return ParsedMedia(
            platform = PlatformType.X_TWITTER,
            mediaId = statusId,
            title = title,
            author = author,
            coverUrl = images.firstOrNull(),
            streams = videos.mapIndexed { idx, u ->
                VideoStreamOption(
                    id = "x_vx_$idx",
                    label = "MP4 直链 ${idx + 1}",
                    videoUrl = u,
                    headers = headers,
                    deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                    codec = "H264",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            },
            imageUrls = images
        )
    }
}
