package com.mediagrab.parser

import com.mediagrab.model.AudioTrackOption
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
 * Extractor for 微信公众号文章 (mp.weixin.qq.com):
 * extracts article cover, high-res gallery images (data-src), embedded voice audio (mpvoice),
 * and embedded WeChat video streams (__mpVideoTransInfo / mp/videoplayer?action=get_mp_video_play_url).
 */
class WeChatMpExtractor(
    private val client: HttpClient,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.WECHAT_MP

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val titleJsRegex = Regex("""var\s+msg_title\s*=\s*['"](.*?)['"]""")
    private val ogTitleRegex = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val authorJsRegex = Regex("""var\s+(?:nickname|author_name|profile_nickname)\s*=\s*['"](.*?)['"]""")
    private val coverJsRegex = Regex("""var\s+msg_cdn_url\s*=\s*['"](https?://[^'"]+)['"]""")
    private val voiceIdRegex = Regex("""voice_encode_fileid=["']([A-Za-z0-9_=+-]+)["']""")
    private val dataSrcImgRegex = Regex("""data-src=["'](https?://(?:mmbiz\.qpic\.cn|mmbiz\.qlogo\.cn)/[^"']+)["']""", RegexOption.IGNORE_CASE)
    private val wxVidRegex = Regex("""\b(wxv_[A-Za-z0-9_]+)\b""")
    private val mpVideoTransRegex = Regex("""__mpVideoTransInfo\s*=\s*(\[.*?\])""", RegexOption.DOT_MATCHES_ALL)
    private val mp4FieldRegex = Regex(""""(?:url|play_url|mp4_url)"\s*:\s*"(https?:[^"]+\.mp4[^"]*)"""")

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val cleanPageUrl = url.trim().replace("http://", "https://")
        val mediaId = wxVidRegex.find(cleanPageUrl)?.groupValues?.get(1)
            ?: Regex("""[?&]sn=([A-Za-z0-9]+)""").find(cleanPageUrl)?.groupValues?.get(1)
            ?: Regex("""/s/([A-Za-z0-9_-]+)""").find(cleanPageUrl)?.groupValues?.get(1)
            ?: "wx_${cleanPageUrl.hashCode().toUInt()}"

        val html = client.get(cleanPageUrl) {
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://mp.weixin.qq.com/")
            header(HttpHeaders.AcceptLanguage, "zh-CN,zh;q=0.9")
            if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
        }.bodyAsText()

        val direct = parseArticleHtml(mediaId = mediaId, html = html, pageUrl = cleanPageUrl, cookieHeader = cookieHeader)
        if (direct.streams.isNotEmpty() || direct.imageUrls.isNotEmpty() || direct.audioTrack != null) {
            return@runCatching direct
        }

        // Try fetching embedded wxv_ video play URL via public mp/videoplayer endpoint
        val vid = wxVidRegex.find(html)?.groupValues?.get(1)
        if (vid != null) {
            val apiStreams = fetchWxVideoStreams(vid, cookieHeader)
            if (apiStreams.isNotEmpty()) {
                return@runCatching direct.copy(streams = apiStreams)
            }
        }

        val sniffed = webSniffer.sniffVideo(
            platform = PlatformType.WECHAT_MP,
            mediaId = mediaId,
            targetUrl = cleanPageUrl,
            userAgent = desktopUa,
            session = session
        )
        if (sniffed != null && sniffed.streams.isNotEmpty()) {
            return@runCatching sniffed.copy(
                title = direct.title.ifBlank { sniffed.title },
                author = direct.author.ifBlank { sniffed.author },
                coverUrl = direct.coverUrl ?: sniffed.coverUrl,
                imageUrls = (direct.imageUrls + sniffed.imageUrls).distinct(),
                audioTrack = direct.audioTrack ?: sniffed.audioTrack
            )
        }

        error("未在微信公众号文章中找到可提取的公开视频、音频或高清图片（若文章已删除或仅限关注可见则无法读取）")
    }

    private suspend fun fetchWxVideoStreams(vid: String, cookieHeader: String): List<VideoStreamOption> = runCatching {
        val raw = client.get("https://mp.weixin.qq.com/mp/videoplayer") {
            parameter("action", "get_mp_video_play_url")
            parameter("vid", vid)
            parameter("f", "json")
            header(HttpHeaders.UserAgent, desktopUa)
            header(HttpHeaders.Referrer, "https://mp.weixin.qq.com/")
            if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
        }.bodyAsText()
        val root = HttpClientFactory.sharedJson.parseToJsonElement(raw) as? JsonObject ?: return@runCatching emptyList()
        val urlInfo = root["url_info"] as? JsonArray ?: return@runCatching emptyList()
        val headers = mapOf(HttpHeaders.UserAgent to desktopUa, HttpHeaders.Referrer to "https://mp.weixin.qq.com/")
        urlInfo.mapIndexedNotNull { idx, el ->
            val obj = el as? JsonObject ?: return@mapIndexedNotNull null
            val streamUrl = obj["url"]?.jsonPrimitive?.contentOrNull?.replace("http://", "https://")
                ?.takeIf { it.startsWith("http") } ?: return@mapIndexedNotNull null
            val desc = obj["format_desc"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { "公众号视频线路 ${idx + 1}" }
            val w = obj["video_width"]?.jsonPrimitive?.intOrNull ?: 0
            val h = obj["video_height"]?.jsonPrimitive?.intOrNull ?: 0
            VideoStreamOption(
                id = "wx_vp_${vid}_$idx",
                label = desc,
                videoUrl = streamUrl,
                headers = headers,
                width = w,
                height = h,
                deliveryKind = if (".m3u8" in streamUrl.lowercase()) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                codec = "H264",
                watermarkStatus = WatermarkStatus.NO_WATERMARK
            )
        }
    }.getOrDefault(emptyList())

    internal fun parseArticleHtml(
        mediaId: String,
        html: String,
        pageUrl: String = "https://mp.weixin.qq.com/",
        cookieHeader: String = ""
    ): ParsedMedia {
        val rawTitle = titleJsRegex.find(html)?.groupValues?.get(1)
            ?: ogTitleRegex.find(html)?.groupValues?.get(1)
            ?: "微信公众号_$mediaId"
        val title = unescapeHtmlEntities(rawTitle).trim().ifBlank { "微信公众号_$mediaId" }
        val author = unescapeHtmlEntities(
            authorJsRegex.find(html)?.groupValues?.get(1).orEmpty()
        ).trim().ifBlank { "微信公众号" }
        val cover = coverJsRegex.find(html)?.groupValues?.get(1)?.replace("http://", "https://")

        val headers = buildMap {
            put(HttpHeaders.UserAgent, desktopUa)
            put(HttpHeaders.Referrer, pageUrl)
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }

        val streams = mutableListOf<VideoStreamOption>()
        val seen = hashSetOf<String>()

        fun addVideo(u: String?, label: String, id: String, w: Int = 0, h: Int = 0) {
            val clean = u?.let(::unescapeHtmlEntities)?.trim()?.replace("http://", "https://")
                ?.takeIf { it.startsWith("http") } ?: return
            if (!seen.add(clean)) return
            val isHls = ".m3u8" in clean.lowercase()
            streams.add(
                VideoStreamOption(
                    id = id,
                    label = label,
                    videoUrl = clean,
                    headers = headers,
                    width = w,
                    height = h,
                    deliveryKind = if (isHls) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                    codec = if (isHls) "HLS" else "H264",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        }

        mpVideoTransRegex.find(html)?.groupValues?.get(1)?.let { arrRaw ->
            runCatching {
                val arr = HttpClientFactory.sharedJson.parseToJsonElement(arrRaw) as? JsonArray
                arr?.forEachIndexed { idx, el ->
                    val obj = el as? JsonObject ?: return@forEachIndexed
                    val u = obj["url"]?.jsonPrimitive?.contentOrNull
                    val w = obj["width"]?.jsonPrimitive?.intOrNull ?: 0
                    val h = obj["height"]?.jsonPrimitive?.intOrNull ?: 0
                    val formatName = obj["format_id"]?.jsonPrimitive?.contentOrNull ?: "${h}P"
                    addVideo(u, "公众号内嵌视频 ($formatName)", "wx_trans_$idx", w, h)
                }
            }
        }
        mp4FieldRegex.findAll(html).forEachIndexed { idx, m ->
            addVideo(m.groupValues[1], "公众号视频直链 ${idx + 1}", "wx_mp4_$idx")
        }

        val images = dataSrcImgRegex.findAll(html)
            .map { unescapeHtmlEntities(it.groupValues[1]).replace("http://", "https://") }
            .filter { "mmbiz" in it.lowercase() && "qrcode" !in it.lowercase() }
            .distinct()
            .take(30)
            .toList()

        val voiceId = voiceIdRegex.find(html)?.groupValues?.get(1)
        val audio = voiceId?.let {
            AudioTrackOption(
                label = "公众号嵌入语音 (MP3)",
                audioUrl = "https://res.wx.qq.com/voice/getvoice?mediaid=$it",
                headers = headers
            )
        }

        return ParsedMedia(
            platform = PlatformType.WECHAT_MP,
            mediaId = mediaId,
            title = title,
            author = author,
            coverUrl = cover ?: images.firstOrNull(),
            streams = streams,
            imageUrls = images,
            audioTrack = audio
        )
    }
}
