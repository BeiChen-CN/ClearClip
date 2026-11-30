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
 * Extractor for AcFun (acfun.cn): parses window.videoInfo + ksPlayJson adaptationSet HLS streams.
 */
class AcFunExtractor(
    private val client: HttpClient,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.ACFUN

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val acIdRegex = Regex("""(?:/v/ac|[?&]ac=)(\d+)""", RegexOption.IGNORE_CASE)
    private val videoInfoPrefixRegex = Regex("""window\.videoInfo\s*=\s*""")

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val acDigits = acIdRegex.find(url)?.groupValues?.get(1)
        val canonicalUrl = if (acDigits != null) {
            "https://www.acfun.cn/v/ac$acDigits"
        } else {
            resolveFinalUrl(client, url, desktopUa, cookieHeader).replace("http://", "https://")
        }
        val mediaId = acIdRegex.find(canonicalUrl)?.groupValues?.get(1)?.let { "ac$it" }
            ?: "ac_${canonicalUrl.hashCode().toUInt()}"

        val htmlResult = runCatching {
            val html = client.get(canonicalUrl) {
                header(HttpHeaders.UserAgent, desktopUa)
                header(HttpHeaders.Referrer, "https://www.acfun.cn/")
                header(HttpHeaders.AcceptLanguage, "zh-CN,zh;q=0.9")
                if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
            }.bodyAsText()
            parseFromHtml(mediaId = mediaId, html = html, cookieHeader = cookieHeader)
        }
        htmlResult.getOrNull()?.let { return@runCatching it }

        val sniffed = webSniffer.sniffVideo(
            platform = PlatformType.ACFUN,
            mediaId = mediaId,
            targetUrl = canonicalUrl,
            userAgent = desktopUa,
            session = session
        )
        sniffed ?: throw (htmlResult.exceptionOrNull() ?: IllegalStateException("未能从 AcFun 页面解析出视频流"))
    }

    internal fun parseFromHtml(
        mediaId: String,
        html: String,
        cookieHeader: String = ""
    ): ParsedMedia {
        val rawVideoInfo = extractBalancedJsonAfter(html, videoInfoPrefixRegex)
            ?: error("未能提取 AcFun videoInfo 数据（稿件可能已下架或需登录）")
        val root = HttpClientFactory.sharedJson.parseToJsonElement(rawVideoInfo) as? JsonObject
            ?: error("AcFun 视频信息 JSON 无效")

        val title = root["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "AcFun_$mediaId" }
        val author = (root["user"] as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
        val coverUrl = root["coverUrl"]?.jsonPrimitive?.contentOrNull?.replace("http://", "https://")
        val ksPlayRaw = (root["currentVideoInfo"] as? JsonObject)
            ?.get("ksPlayJson")?.jsonPrimitive?.contentOrNull
            ?: error("AcFun 稿件未包含 ksPlayJson 播放地址")

        val ksJson = HttpClientFactory.sharedJson.parseToJsonElement(ksPlayRaw) as? JsonObject
            ?: error("AcFun ksPlayJson 解析失败")
        val adaptationSet = (ksJson["adaptationSet"] as? JsonArray)?.firstOrNull() as? JsonObject
        val representations = adaptationSet?.get("representation") as? JsonArray
            ?: error("AcFun 清晰度列表为空")

        val headers = buildMap {
            put(HttpHeaders.UserAgent, desktopUa)
            put(HttpHeaders.Referrer, "https://www.acfun.cn/")
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }

        val streams = representations.mapIndexedNotNull { idx, el ->
            val rep = el as? JsonObject ?: return@mapIndexedNotNull null
            val streamUrl = rep["url"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.startsWith("http") }
                ?: (rep["backupUrl"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.startsWith("http") }
                ?: return@mapIndexedNotNull null
            val w = rep["width"]?.jsonPrimitive?.intOrNull ?: 0
            val h = rep["height"]?.jsonPrimitive?.intOrNull ?: 0
            val qualityLabel = rep["qualityLabel"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { if (h > 0) "${h}P" else "清晰度 ${idx + 1}" }
            val codecs = rep["codecs"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
            val codecTag = when {
                "hev" in codecs || "hvc" in codecs -> "HEVC"
                "av01" in codecs -> "AV1"
                else -> "H264"
            }
            val isHls = ".m3u8" in streamUrl.lowercase()
            VideoStreamOption(
                id = "acfun_${mediaId}_$idx",
                label = "$qualityLabel ($codecTag)",
                videoUrl = streamUrl,
                headers = headers,
                width = w,
                height = h,
                deliveryKind = if (isHls) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                codec = codecTag,
                watermarkStatus = WatermarkStatus.NO_WATERMARK
            )
        }

        require(streams.isNotEmpty()) { "未解析到可用 AcFun 视频流" }
        return ParsedMedia(
            platform = PlatformType.ACFUN,
            mediaId = mediaId,
            title = title,
            author = author,
            coverUrl = coverUrl,
            streams = streams
        )
    }
}
