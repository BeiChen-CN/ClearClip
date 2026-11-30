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
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Extractor for TikTok (tiktok.com / vm.tiktok.com / vt.tiktok.com):
 * parses __UNIVERSAL_DATA_FOR_REHYDRATION__ / SIGI_STATE from share pages for videos,
 * image-post galleries, and music tracks, with Android WebView sniffer fallback.
 */
class TikTokExtractor(
    private val client: HttpClient,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.TIKTOK

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val mobileUa =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private val rehydrationRegex = Regex(
        """<script[^>]+id="__UNIVERSAL_DATA_FOR_REHYDRATION__"[^>]*>(.*?)</script>""",
        RegexOption.DOT_MATCHES_ALL
    )
    private val sigiRegex = Regex(
        """<script[^>]+id="SIGI_STATE"[^>]*>(.*?)</script>""",
        RegexOption.DOT_MATCHES_ALL
    )
    private val itemIdRegex = Regex("""/(?:video|photo|v)/(\d+)""")

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val expandedUrl = resolveFinalUrl(client, url, desktopUa, cookieHeader)
        val itemId = itemIdRegex.find(expandedUrl)?.groupValues?.get(1)
            ?: "tk_${expandedUrl.hashCode().toUInt()}"

        val htmlResult = runCatching {
            val html = client.get(expandedUrl) {
                header(HttpHeaders.UserAgent, desktopUa)
                header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                header(HttpHeaders.AcceptLanguage, "en-US,en;q=0.9")
                if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
            }.bodyAsText()
            parseFromHtml(itemId = itemId, html = html, cookieHeader = cookieHeader)
        }
        htmlResult.getOrNull()?.let { return@runCatching it }

        val sniffed = webSniffer.sniffVideo(
            platform = PlatformType.TIKTOK,
            mediaId = itemId,
            targetUrl = expandedUrl,
            userAgent = mobileUa,
            session = session
        )
        sniffed ?: throw (htmlResult.exceptionOrNull() ?: IllegalStateException("未能解析 TikTok 公开作品（海外网络请检查代理，或启用 WebView 深度嗅探）"))
    }

    internal fun parseFromHtml(
        itemId: String,
        html: String,
        cookieHeader: String = ""
    ): ParsedMedia {
        val rawJson = rehydrationRegex.find(html)?.groupValues?.get(1)
            ?: sigiRegex.find(html)?.groupValues?.get(1)
            ?: error("未能提取 TikTok 页面状态数据（可能受地区网络或人机挑战拦截）")
        val root = HttpClientFactory.sharedJson.parseToJsonElement(rawJson)
        val itemStruct = findItemStruct(root)
            ?: error("TikTok 页面未包含作品详情（可能已删除或设为私密）")

        val desc = itemStruct["desc"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "TikTok_$itemId" }
        val authorObj = itemStruct["author"] as? JsonObject
        val author = authorObj?.get("nickname")?.jsonPrimitive?.contentOrNull
            ?: authorObj?.get("uniqueId")?.jsonPrimitive?.contentOrNull.orEmpty()

        val headers = buildMap {
            put(HttpHeaders.UserAgent, desktopUa)
            put(HttpHeaders.Referrer, "https://www.tiktok.com/")
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }

        val images = mutableListOf<String>()
        ((itemStruct["imagePost"] as? JsonObject)?.get("images") as? JsonArray)?.forEach { el ->
            val imgObj = el as? JsonObject ?: return@forEach
            val u = ((imgObj["imageURL"] as? JsonObject)?.get("urlList") as? JsonArray)
                ?.firstOrNull()?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.startsWith("http") }
            if (u != null) images.add(u)
        }

        val videoObj = itemStruct["video"] as? JsonObject
        val cover = videoObj?.get("cover")?.jsonPrimitive?.contentOrNull
            ?: videoObj?.get("originCover")?.jsonPrimitive?.contentOrNull
            ?: images.firstOrNull()
        val width = videoObj?.get("width")?.jsonPrimitive?.intOrNull ?: 0
        val height = videoObj?.get("height")?.jsonPrimitive?.intOrNull ?: 0
        val streams = mutableListOf<VideoStreamOption>()
        val seen = hashSetOf<String>()

        listOf(
            videoObj?.get("playAddr")?.jsonPrimitive?.contentOrNull to "无水印高清 MP4",
            videoObj?.get("downloadAddr")?.jsonPrimitive?.contentOrNull to "备用线路 MP4"
        ).forEachIndexed { idx, (rawUrl, label) ->
            val u = rawUrl?.takeIf { it.startsWith("http") }
            if (u != null && seen.add(u)) {
                streams.add(
                    VideoStreamOption(
                        id = "tk_${itemId}_$idx",
                        label = if (height > 0) "$label (${height}P)" else label,
                        videoUrl = u,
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

        val musicObj = itemStruct["music"] as? JsonObject
        val musicUrl = musicObj?.get("playUrl")?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") }
        val musicTitle = musicObj?.get("title")?.jsonPrimitive?.contentOrNull?.ifBlank { "TikTok 原声" }
        val audioTrack = musicUrl?.let {
            AudioTrackOption(label = musicTitle ?: "TikTok 原声", audioUrl = it, headers = headers)
        }

        require(streams.isNotEmpty() || images.isNotEmpty()) { "未找到 TikTok 可下载视频或图集" }
        return ParsedMedia(
            platform = PlatformType.TIKTOK,
            mediaId = itemId,
            title = desc,
            author = author,
            coverUrl = cover,
            streams = streams,
            imageUrls = images.distinct(),
            audioTrack = audioTrack
        )
    }

    private fun findItemStruct(el: JsonElement): JsonObject? {
        when (el) {
            is JsonObject -> {
                (el["itemStruct"] as? JsonObject)?.let { return it }
                if ((el["video"] is JsonObject || el["imagePost"] is JsonObject) && el["id"] != null) {
                    return el
                }
                for (child in el.values) {
                    val found = findItemStruct(child)
                    if (found != null) return found
                }
            }
            is JsonArray -> {
                for (child in el) {
                    val found = findItemStruct(child)
                    if (found != null) return found
                }
            }
            else -> Unit
        }
        return null
    }
}
