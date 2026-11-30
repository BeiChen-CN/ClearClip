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
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Extractor for 爱奇艺 (iQIYI), 优酷 (Youku), 腾讯视频 (Tencent Video), and 红果短剧 (Hongguo).
 * Combines HTML metadata / direct JSON script extraction / public guest player endpoints
 * with Android WebView playback & XHR sniffing, while clearly reporting VIP/DRM protection.
 */
class LongVideoAndDramaExtractor(
    private val client: HttpClient,
    override val platform: PlatformType,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val mobileUa =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val ogTitleRegex = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val titleTagRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val ogImageRegex = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val directMediaRegex = Regex("""(https?:\\/\\/|https?://)[^"'\s<>]+\.(?:mp4|m3u8)(?:\?[^"'\s<>]*)?""", RegexOption.IGNORE_CASE)
    private val jsonVideoFieldRegex = Regex(""""(?:playUrl|videoUrl|mp4Url|m3u8Url|mainUrl|backupUrl)"\s*:\s*"(https?:[^"]+)"""")

    private fun refererFor(platform: PlatformType): String = when (platform) {
        PlatformType.IQIYI -> "https://www.iqiyi.com/"
        PlatformType.YOUKU -> "https://www.youku.com/"
        PlatformType.TENCENT_VIDEO -> "https://v.qq.com/"
        PlatformType.HONGGUO -> "https://www.novelquickapp.com/"
        else -> "https://www.baidu.com/"
    }

    private fun extractMediaId(url: String): String {
        val patterns = listOf(
            Regex("""/(?:v_|id_|x/cover/[^/]+/|play/)([A-Za-z0-9_=+-]+)"""),
            Regex("""[?&](?:vid|cid|book_id|item_id|series_id)=([A-Za-z0-9_-]+)"""),
            Regex("""/([A-Za-z0-9_-]{6,})(?:\.html|[/?#]|$)""")
        )
        for (p in patterns) {
            val found = p.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            if (found != null) return found
        }
        return "${platform.name.lowercase()}_${url.hashCode().toUInt()}"
    }

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val ua = if (platform == PlatformType.HONGGUO) mobileUa else desktopUa
        val resolvedUrl = resolveFinalUrl(client, url, ua, cookieHeader).replace("http://", "https://")
        val mediaId = extractMediaId(resolvedUrl)

        var htmlText = ""
        val htmlParsed = runCatching {
            htmlText = client.get(resolvedUrl) {
                header(HttpHeaders.UserAgent, ua)
                header(HttpHeaders.Referrer, refererFor(platform))
                header(HttpHeaders.AcceptLanguage, "zh-CN,zh;q=0.9")
                if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
            }.bodyAsText()
            parseHtmlCandidates(mediaId = mediaId, pageUrl = resolvedUrl, html = htmlText, userAgent = ua, cookieHeader = cookieHeader)
        }

        htmlParsed.getOrNull()?.takeIf { it.streams.isNotEmpty() }?.let { return@runCatching it }

        // Public guest video info fallback for Tencent Video (free clips / trailers via h5vv getinfo)
        if (platform == PlatformType.TENCENT_VIDEO) {
            val tencentVid = extractTencentVid(resolvedUrl, htmlText)
            if (tencentVid != null) {
                val guestQq = fetchTencentGuestInfo(
                    vid = tencentVid,
                    title = htmlParsed.getOrNull()?.title ?: "腾讯视频_$tencentVid",
                    cover = htmlParsed.getOrNull()?.coverUrl,
                    cookieHeader = cookieHeader
                )
                if (guestQq != null && guestQq.streams.isNotEmpty()) {
                    return@runCatching guestQq
                }
            }
        }

        val sniffed = webSniffer.sniffVideo(
            platform = platform,
            mediaId = mediaId,
            targetUrl = resolvedUrl,
            userAgent = ua,
            session = session
        )
        if (sniffed != null && sniffed.streams.isNotEmpty()) {
            return@runCatching sniffed
        }

        val partialMeta = htmlParsed.getOrNull()
        val titleHint = partialMeta?.title?.takeIf { it.isNotBlank() }?.let { "《$it》" } ?: platform.displayName
        error("$titleHint 暂未嗅探到未加密 MP4/HLS 直链（可能为 VIP 会员专享、DRM 加密保护或需登录授权后播放）")
    }

    private fun extractTencentVid(url: String, html: String): String? {
        Regex("""[?&]vid=([a-z0-9]{11})""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1)?.let { return it }
        Regex("""/([a-z0-9]{11})\.html""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1)?.let { return it }
        Regex(""""vid"\s*:\s*"([a-z0-9]{11})"""").find(html)?.groupValues?.get(1)?.let { return it }
        return null
    }

    private suspend fun fetchTencentGuestInfo(
        vid: String,
        title: String,
        cover: String?,
        cookieHeader: String
    ): ParsedMedia? = runCatching {
        val raw = client.get("https://h5vv.video.qq.com/getinfo") {
            parameter("vids", vid)
            parameter("platform", "101001")
            parameter("charge", "0")
            parameter("otype", "json")
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://v.qq.com/")
            if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
        }.bodyAsText()
        val jsonStr = raw.removePrefix("QZOutputJson=").trimEnd().removeSuffix(";")
        val root = HttpClientFactory.sharedJson.parseToJsonElement(jsonStr) as? JsonObject ?: return@runCatching null
        val vl = (root["vl"] as? JsonObject)?.get("vi") as? JsonArray ?: return@runCatching null
        val vi = vl.firstOrNull() as? JsonObject ?: return@runCatching null
        val fn = vi["fn"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val fvkey = vi["fvkey"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val ui = ((vi["ul"] as? JsonObject)?.get("ui") as? JsonArray)?.firstOrNull() as? JsonObject
        val baseUrl = ui?.get("url")?.jsonPrimitive?.contentOrNull.orEmpty()
        val vw = vi["vw"]?.jsonPrimitive?.intOrNull ?: 0
        val vh = vi["vh"]?.jsonPrimitive?.intOrNull ?: 0
        if (fn.isBlank() || baseUrl.isBlank()) return@runCatching null
        val fullUrl = buildString {
            append(baseUrl)
            append(fn)
            if (fvkey.isNotBlank()) {
                append(if ('?' in fn) "&" else "?")
                append("vkey=").append(fvkey)
            }
        }
        val headers = buildMap {
            put(HttpHeaders.UserAgent, desktopUa)
            put(HttpHeaders.Referrer, "https://v.qq.com/")
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }
        ParsedMedia(
            platform = PlatformType.TENCENT_VIDEO,
            mediaId = vid,
            title = title,
            author = "腾讯视频",
            coverUrl = cover,
            streams = listOf(
                VideoStreamOption(
                    id = "qq_h5vv_$vid",
                    label = if (vh > 0) "免费公开流 (${vh}P)" else "免费公开流 MP4",
                    videoUrl = fullUrl,
                    headers = headers,
                    width = vw,
                    height = vh,
                    deliveryKind = if (".m3u8" in fullUrl.lowercase()) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                    codec = "H264",
                    watermarkStatus = WatermarkStatus.UNKNOWN
                )
            )
        )
    }.getOrNull()

    internal fun parseHtmlCandidates(
        mediaId: String,
        pageUrl: String,
        html: String,
        userAgent: String = desktopUa,
        cookieHeader: String = ""
    ): ParsedMedia {
        val rawTitle = ogTitleRegex.find(html)?.groupValues?.getOrNull(1)
            ?: titleTagRegex.find(html)?.groupValues?.getOrNull(1)
            ?: "${platform.displayName}_$mediaId"
        val cleanTitle = unescapeHtmlEntities(rawTitle)
            .replace(Regex("""[-_|]\s*(爱奇艺|优酷|腾讯视频|红果短剧).*$"""), "")
            .trim()
            .ifBlank { "${platform.displayName}_$mediaId" }
        val cover = ogImageRegex.find(html)?.groupValues?.getOrNull(1)
            ?.trim()?.replace("http://", "https://")?.takeIf { it.startsWith("http") }

        val headers = buildMap {
            put(HttpHeaders.UserAgent, userAgent)
            put(HttpHeaders.Referrer, refererFor(platform))
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }

        val candidates = linkedSetOf<String>()
        jsonVideoFieldRegex.findAll(html).forEach { m ->
            val u = unescapeHtmlEntities(m.groupValues[1])
            if (u.startsWith("http")) candidates.add(u)
        }
        directMediaRegex.findAll(html).forEach { m ->
            val u = unescapeHtmlEntities(m.value)
            if (u.startsWith("http") && "preview_bg" !in u.lowercase()) candidates.add(u)
        }

        val streams = candidates.take(4).mapIndexed { idx, streamUrl ->
            val clean = streamUrl.replace("http://", "https://")
            val isHls = ".m3u8" in clean.lowercase()
            VideoStreamOption(
                id = "${platform.name.lowercase()}_${if (isHls) "hls" else "mp4"}_$idx",
                label = if (isHls) "HLS 清晰流 (${idx + 1})" else "MP4 直链 (${idx + 1})",
                videoUrl = clean,
                headers = headers,
                deliveryKind = if (isHls) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                codec = if (isHls) "HLS" else "H264",
                watermarkStatus = WatermarkStatus.UNKNOWN
            )
        }

        return ParsedMedia(
            platform = platform,
            mediaId = mediaId,
            title = cleanTitle,
            author = platform.displayName,
            coverUrl = cover,
            streams = streams
        )
    }
}
