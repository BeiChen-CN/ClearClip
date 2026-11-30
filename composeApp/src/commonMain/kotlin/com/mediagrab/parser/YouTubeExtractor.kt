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
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

@Serializable
private data class YtPlayerReq(
    val videoId: String,
    val context: YtContext
)

@Serializable
private data class YtContext(
    val client: YtClientInfo
)

@Serializable
private data class YtClientInfo(
    val clientName: String,
    val clientVersion: String,
    val hl: String = "zh-CN",
    val gl: String = "US"
)

/**
 * Extractor for YouTube (youtube.com / youtu.be / youtube-nocookie.com / Shorts / Live):
 * Uses InnerTube ANDROID_VR player endpoint (direct unencrypted googlevideo URLs without login)
 * with watch HTML ytInitialPlayerResponse and WebView sniffer fallbacks.
 */
class YouTubeExtractor(
    private val client: HttpClient,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.YOUTUBE

    private val vrUa =
        "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    private val webUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val playerPrefixRegex = Regex("""ytInitialPlayerResponse\s*=\s*""")

    internal fun extractVideoId(url: String): String? {
        val patterns = listOf(
            Regex("""[?&]v=([A-Za-z0-9_-]{11})"""),
            Regex("""youtu\.be/([A-Za-z0-9_-]{11})"""),
            Regex("""/(?:shorts|live|embed|v)/([A-Za-z0-9_-]{11})""")
        )
        for (p in patterns) {
            val found = p.find(url)?.groupValues?.getOrNull(1)
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val videoId = extractVideoId(url)
            ?: extractVideoId(resolveFinalUrl(client, url, webUa, cookieHeader))
            ?: error("未能识别 YouTube 视频 ID：$url")

        // 1. Primary: InnerTube ANDROID_VR API (returns direct playable URLs without login or n-sig)
        val vrResult = runCatching {
            val raw = client.post("https://www.youtube.com/youtubei/v1/player?prettyPrint=false") {
                header(HttpHeaders.UserAgent, vrUa)
                header(HttpHeaders.Origin, "https://www.youtube.com")
                header(HttpHeaders.AcceptLanguage, "zh-CN,zh;q=0.9,en;q=0.8")
                if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
                contentType(ContentType.Application.Json)
                setBody(
                    YtPlayerReq(
                        videoId = videoId,
                        context = YtContext(
                            client = YtClientInfo(
                                clientName = "ANDROID_VR",
                                clientVersion = "1.56.21"
                            )
                        )
                    )
                )
            }.bodyAsText()
            parsePlayerResponse(videoId = videoId, jsonText = raw, downloadUa = vrUa)
        }
        vrResult.getOrNull()?.let { return@runCatching it }

        // 2. Watch HTML ytInitialPlayerResponse fallback
        val htmlResult = runCatching {
            val html = client.get("https://www.youtube.com/watch?v=$videoId&hl=zh-CN") {
                header(HttpHeaders.UserAgent, webUa)
                header(HttpHeaders.AcceptLanguage, "zh-CN,zh;q=0.9,en;q=0.8")
                if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
            }.bodyAsText()
            val playerJson = extractBalancedJsonAfter(html, playerPrefixRegex)
                ?: error("未能提取 YouTube ytInitialPlayerResponse")
            parsePlayerResponse(videoId = videoId, jsonText = playerJson, downloadUa = webUa)
        }
        htmlResult.getOrNull()?.let { return@runCatching it }

        // 3. WebView sniffer fallback
        val sniffed = webSniffer.sniffVideo(
            platform = PlatformType.YOUTUBE,
            mediaId = videoId,
            targetUrl = "https://www.youtube.com/watch?v=$videoId",
            userAgent = webUa,
            session = session
        )
        sniffed ?: throw (vrResult.exceptionOrNull() ?: htmlResult.exceptionOrNull() ?: IllegalStateException("未能解析 YouTube 视频流"))
    }

    internal fun parsePlayerResponse(
        videoId: String,
        jsonText: String,
        downloadUa: String = vrUa
    ): ParsedMedia {
        val root = HttpClientFactory.sharedJson.parseToJsonElement(jsonText) as? JsonObject
            ?: error("YouTube 播放器响应无效")

        val playability = root["playabilityStatus"] as? JsonObject
        val status = playability?.get("status")?.jsonPrimitive?.contentOrNull.orEmpty()
        val reason = playability?.get("reason")?.jsonPrimitive?.contentOrNull.orEmpty()
        if (status.isNotBlank() && status != "OK") {
            val mapped = when {
                "LOGIN_REQUIRED" in status || "Sign in" in reason -> "YouTube 触发年龄/人机或登录校验：$reason"
                "UNPLAYABLE" in status -> "YouTube 视频不可播放（可能已下架、私密或地区限制）：$reason"
                else -> "YouTube 播放受限 ($status)：$reason"
            }
            error(mapped)
        }

        val details = root["videoDetails"] as? JsonObject
        val title = details?.get("title")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "YouTube_$videoId" }
        val author = details?.get("author")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val thumbs = (details?.get("thumbnail") as? JsonObject)?.get("thumbnails") as? JsonArray
        val coverUrl = thumbs?.lastOrNull()?.let { it as? JsonObject }?.get("url")?.jsonPrimitive?.contentOrNull
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val streamingData = root["streamingData"] as? JsonObject
            ?: error("YouTube 响应未包含 streamingData")
        val downloadHeaders = mapOf(
            HttpHeaders.UserAgent to downloadUa,
            HttpHeaders.Accept to "*/*"
        )

        val streams = mutableListOf<VideoStreamOption>()
        val seenIds = hashSetOf<String>()

        // Adaptive audio track (prefer AAC/M4A for cleanest Media3 MP4 muxing)
        val adaptive = (streamingData["adaptiveFormats"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
        val audioCandidates = adaptive.filter { obj ->
            val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
            val url = obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            mime.startsWith("audio/") && url.startsWith("http")
        }.sortedWith(
            compareByDescending<JsonObject> {
                "audio/mp4" in it["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
            }.thenByDescending {
                it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
            }
        )
        val bestAudioObj = audioCandidates.firstOrNull()
        val bestAudioUrl = bestAudioObj?.get("url")?.jsonPrimitive?.contentOrNull
        val audioTrack = bestAudioUrl?.let {
            AudioTrackOption(
                label = "YouTube 原生音频轨 (M4A/Audio)",
                audioUrl = it,
                headers = downloadHeaders
            )
        }

        // High-res adaptive video streams paired with bestAudioUrl (Media3 mux)
        val videoCandidates = adaptive.filter { obj ->
            val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
            val url = obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            mime.startsWith("video/") && url.startsWith("http")
        }.sortedWith(
            compareByDescending<JsonObject> {
                it["height"]?.jsonPrimitive?.intOrNull ?: 0
            }.thenByDescending {
                "avc1" in it["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
            }.thenByDescending {
                it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
            }
        )

        val pickedHeights = hashSetOf<Int>()
        videoCandidates.forEach { obj ->
            val h = obj["height"]?.jsonPrimitive?.intOrNull ?: 0
            val w = obj["width"]?.jsonPrimitive?.intOrNull ?: 0
            val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@forEach
            val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
            if (h <= 0 || !pickedHeights.add(h)) return@forEach
            val codecTag = when {
                "avc1" in mime -> "H264"
                "av01" in mime -> "AV1"
                "vp9" in mime -> "VP9"
                else -> "MP4"
            }
            val qualityLabel = obj["qualityLabel"]?.jsonPrimitive?.contentOrNull ?: "${h}P"
            val id = "yt_dash_${h}_$codecTag"
            if (seenIds.add(id)) {
                streams.add(
                    VideoStreamOption(
                        id = id,
                        label = "$qualityLabel ($codecTag · 合轨)",
                        videoUrl = url,
                        audioUrl = bestAudioUrl,
                        headers = downloadHeaders,
                        width = w,
                        height = h,
                        deliveryKind = if (bestAudioUrl != null) StreamDeliveryKind.DASH_MUX else StreamDeliveryKind.VIDEO_ONLY,
                        codec = codecTag,
                        watermarkStatus = WatermarkStatus.NO_WATERMARK
                    )
                )
            }
        }

        // Direct progressive MP4 (combined audio + video, zero muxing needed)
        val progressive = (streamingData["formats"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .sortedByDescending { it["height"]?.jsonPrimitive?.intOrNull ?: 0 }
        progressive.forEachIndexed { idx, obj ->
            val u = obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") } ?: return@forEachIndexed
            val w = obj["width"]?.jsonPrimitive?.intOrNull ?: 0
            val h = obj["height"]?.jsonPrimitive?.intOrNull ?: 0
            val qualityLabel = obj["qualityLabel"]?.jsonPrimitive?.contentOrNull
                ?: if (h > 0) "${h}P" else "直出 MP4"
            streams.add(
                VideoStreamOption(
                    id = "yt_mp4_$idx",
                    label = "$qualityLabel · 兼容直链 (免混流)",
                    videoUrl = u,
                    audioUrl = null,
                    headers = downloadHeaders,
                    width = w,
                    height = h,
                    deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                    codec = "H264",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        }

        // HLS manifest fallback (e.g. live / VOD fallback)
        val hlsManifest = streamingData["hlsManifestUrl"]?.jsonPrimitive?.contentOrNull
        if (!hlsManifest.isNullOrBlank() && hlsManifest.startsWith("http")) {
            streams.add(
                VideoStreamOption(
                    id = "yt_hls",
                    label = "HLS 自适应流",
                    videoUrl = hlsManifest,
                    headers = downloadHeaders,
                    deliveryKind = StreamDeliveryKind.HLS_STREAM,
                    codec = "HLS",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        }

        require(streams.isNotEmpty()) { "YouTube 流需 JS 签名解密或受地区限制，未能获取免密直链" }
        return ParsedMedia(
            platform = PlatformType.YOUTUBE,
            mediaId = videoId,
            title = title,
            author = author,
            coverUrl = coverUrl,
            streams = streams,
            audioTrack = audioTrack
        )
    }
}
