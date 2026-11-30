package com.mediagrab.parser

import com.mediagrab.auth.CookieUtils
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
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
private data class KsGraphQlReq(
    val operationName: String = "visionVideoDetail",
    val variables: KsVisionVariables,
    val query: String = "query visionVideoDetail(\$photoId: String, \$type: String, \$page: String, \$webPageArea: String) { visionVideoDetail(photoId: \$photoId, type: \$type, page: \$page, webPageArea: \$webPageArea) { status type author { id name } photo { id caption coverUrl photoUrl } } }"
)

@Serializable
private data class KsVisionVariables(
    val photoId: String,
    val page: String = "detail"
)

@Serializable
private data class KsMobileInfoReq(
    val photoId: String,
    val isLongVideo: Boolean = false
)

class KuaishouExtractor(
    private val client: HttpClient,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.KUAISHOU

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val mobileUa =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.2 Mobile/15E148 Safari/604.1"
    private val pathIdRegex = Regex("""/(?:short-video|fw/photo|fw/long-video|photo|f)/([A-Za-z0-9_-]+)""")
    private val queryIdRegex = Regex("""[?&]photoId=([A-Za-z0-9_-]+)""")
    private val apolloPrefixRegex = Regex("""window\.__APOLLO_STATE__\s*=\s*""")
    private val initialPrefixRegex = Regex("""window\.(?:__INITIAL_STATE__|INIT_STATE|pageData)\s*=\s*""")
    private val photoUrlFieldRegex = Regex(""""(?:photoUrl|srcNoMark|mp4Url)"\s*:\s*"(https?:[^"]+)"""")

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieMap = linkedMapOf<String, String>()
        session?.cookies?.let { cookieMap.putAll(it) }

        val expandedUrl = resolveFinalUrl(client, url, mobileUa, session?.cookieHeader)
        val photoId = pathIdRegex.find(expandedUrl)?.groupValues?.get(1)
            ?: queryIdRegex.find(expandedUrl)?.groupValues?.get(1)
            ?: error("未能提取快手作品 ID：$expandedUrl")

        cookieMap.putIfAbsent("kpf", "PC_WEB")
        cookieMap.putIfAbsent("clientid", "3")
        cookieMap.putIfAbsent("kpn", "KUAISHOU_VISION")

        if (!cookieMap.containsKey("did")) {
            runCatching {
                val initResp = client.get("https://www.kuaishou.com/short-video/$photoId") {
                    header(HttpHeaders.UserAgent, desktopUa)
                }
                cookieMap.putAll(
                    CookieUtils.parseSetCookieHeaders(initResp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
                )
            }
        }

        val cookieHeader = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val desktopHeaders = buildMap {
            put(HttpHeaders.UserAgent, desktopUa)
            put(HttpHeaders.Origin, "https://www.kuaishou.com")
            put(HttpHeaders.Referrer, "https://www.kuaishou.com/short-video/$photoId")
            put(HttpHeaders.Cookie, cookieHeader)
        }
        val mobileHeaders = buildMap {
            put(HttpHeaders.UserAgent, mobileUa)
            put(HttpHeaders.Referrer, "https://m.kuaishou.com/")
            put(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            put(HttpHeaders.Cookie, cookieHeader)
        }

        // 1. Mobile photo/info API
        val mobileApiResult = runCatching {
            val respText = client.post("https://v.m.chenzhongtech.com/rest/wd/photo/info?kpn=KUAISHOU&photoId=$photoId") {
                mobileHeaders.forEach { (k, v) -> header(k, v) }
                contentType(ContentType.Application.Json)
                setBody(KsMobileInfoReq(photoId = photoId))
            }.bodyAsText()
            parseMobileInfoResponse(photoId, respText, mobileHeaders)
        }.getOrNull()
        if (mobileApiResult != null) return@runCatching mobileApiResult

        // 2. GraphQL visionVideoDetail
        val graphResult = runCatching {
            val respText = client.post("https://www.kuaishou.com/graphql") {
                desktopHeaders.forEach { (k, v) -> header(k, v) }
                contentType(ContentType.Application.Json)
                setBody(KsGraphQlReq(variables = KsVisionVariables(photoId = photoId)))
            }.bodyAsText()
            parseGraphQlResponse(photoId, respText, desktopHeaders)
        }.getOrNull()
        if (graphResult != null) return@runCatching graphResult

        // 3. Preserve full expandedUrl query params (shareToken/fid/kpn) first when fetching HTML
        val htmlResult = runCatching {
            val targetHtmlUrl = if (expandedUrl.startsWith("http")) expandedUrl else "https://m.kuaishou.com/fw/photo/$photoId"
            val html = client.get(targetHtmlUrl) {
                mobileHeaders.forEach { (k, v) -> header(k, v) }
            }.bodyAsText()
            parseFromHtmlState(photoId, html, mobileHeaders)
        }
        htmlResult.getOrNull()?.let { return@runCatching it }

        // 4. Mobile WebView sniffer with full expandedUrl (retains shareToken!) & XHR JSON hook
        val mobileSniff = webSniffer.sniffVideo(
            platform = PlatformType.KUAISHOU,
            mediaId = photoId,
            targetUrl = if (expandedUrl.startsWith("http")) expandedUrl else "https://m.kuaishou.com/fw/photo/$photoId",
            userAgent = mobileUa,
            session = session
        )
        if (mobileSniff != null) return@runCatching mobileSniff

        val desktopSniff = webSniffer.sniffVideo(
            platform = PlatformType.KUAISHOU,
            mediaId = photoId,
            targetUrl = "https://www.kuaishou.com/short-video/$photoId",
            userAgent = desktopUa,
            session = session
        )
        desktopSniff ?: throw (htmlResult.exceptionOrNull() ?: IllegalStateException("快手页面受滑块或接口风控拦截，请开启深度嗅探或登录快手后重试"))
    }

    private fun parseMobileInfoResponse(
        photoId: String,
        jsonText: String,
        headers: Map<String, String>
    ): ParsedMedia? {
        if (!jsonText.trimStart().startsWith("{")) return null
        val root = HttpClientFactory.sharedJson.parseToJsonElement(jsonText).jsonObject
        val photo = root["photo"] as? JsonObject ?: return null
        val mainUrls = photo["mainMvUrls"] as? JsonArray
        val firstUrl = mainUrls?.firstOrNull()?.let { it as? JsonObject }?.get("url")?.jsonPrimitive?.contentOrNull
            ?: findPhotoUrlRecursive(photo)
        val atlasImages = extractAtlasImages(photo)
        if (firstUrl == null && atlasImages.isEmpty()) return null
        val caption = photo["caption"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "快手作品_$photoId" }
        val author = photo["userName"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val coverUrl = (photo["coverUrls"] as? JsonArray)
            ?.firstOrNull()?.let { it as? JsonObject }?.get("url")?.jsonPrimitive?.contentOrNull
            ?: photo["headUrl"]?.jsonPrimitive?.contentOrNull
            ?: atlasImages.firstOrNull()
        val streams = if (!firstUrl.isNullOrBlank()) {
            listOf(
                VideoStreamOption(
                    id = "ks_info_$photoId",
                    label = "无水印 MP4",
                    videoUrl = firstUrl,
                    headers = headers,
                    deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                    codec = "H264",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        } else emptyList()
        return ParsedMedia(
            platform = PlatformType.KUAISHOU,
            mediaId = photoId,
            title = caption,
            author = author,
            coverUrl = coverUrl,
            streams = streams,
            imageUrls = atlasImages
        )
    }

    private fun extractAtlasImages(photo: JsonObject): List<String> {
        val atlas = ((photo["ext_params"] as? JsonObject)?.get("atlas") as? JsonObject)
            ?: (photo["atlas"] as? JsonObject)
            ?: return emptyList()
        val cdn = (atlas["cdn"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
            ?: "tx2.a.kwimgs.com"
        val items = atlas["list"] as? JsonArray ?: return emptyList()
        return items.mapNotNull { el ->
            val raw = el.jsonPrimitive.contentOrNull?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (raw.startsWith("http")) raw else "https://$cdn/${raw.trimStart('/')}"
        }.distinct()
    }

    internal fun parseGraphQlResponse(
        photoId: String,
        jsonText: String,
        headers: Map<String, String> = emptyMap()
    ): ParsedMedia? {
        if (!jsonText.trimStart().startsWith("{")) return null
        val root = HttpClientFactory.sharedJson.parseToJsonElement(jsonText).jsonObject
        val detail = root["data"]?.jsonObject?.get("visionVideoDetail") as? JsonObject ?: return null
        val photo = detail["photo"] as? JsonObject ?: return null
        val photoUrl = photo["photoUrl"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val caption = photo["caption"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "快手视频_$photoId" }
        val coverUrl = photo["coverUrl"]?.jsonPrimitive?.contentOrNull
        val author = (detail["author"] as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()

        return ParsedMedia(
            platform = PlatformType.KUAISHOU,
            mediaId = photoId,
            title = caption,
            author = author,
            coverUrl = coverUrl,
            streams = listOf(
                VideoStreamOption(
                    id = "ks_graphql_$photoId",
                    label = "无水印 MP4",
                    videoUrl = photoUrl,
                    headers = headers,
                    deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                    codec = "H264",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        )
    }

    internal fun parseFromHtmlState(
        photoId: String,
        html: String,
        headers: Map<String, String> = emptyMap()
    ): ParsedMedia {
        val rawJson = extractBalancedJsonAfter(html, apolloPrefixRegex)
            ?: extractBalancedJsonAfter(html, initialPrefixRegex)

        if (rawJson != null) {
            val root = runCatching { HttpClientFactory.sharedJson.parseToJsonElement(rawJson) }.getOrNull()
            if (root != null) {
                val photoUrl = findPhotoUrlRecursive(root)
                if (!photoUrl.isNullOrBlank()) {
                    val caption = findFieldRecursive(root, "caption").orEmpty().ifBlank { "快手视频_$photoId" }
                    val coverUrl = findFieldRecursive(root, "coverUrl")
                    return ParsedMedia(
                        platform = PlatformType.KUAISHOU,
                        mediaId = photoId,
                        title = caption,
                        coverUrl = coverUrl,
                        streams = listOf(
                            VideoStreamOption(
                                id = "ks_state_$photoId",
                                label = "无水印 MP4",
                                videoUrl = photoUrl,
                                headers = headers,
                                deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                                codec = "H264",
                                watermarkStatus = WatermarkStatus.NO_WATERMARK
                            )
                        )
                    )
                }
            }
        }

        val regexUrl = photoUrlFieldRegex.find(html)?.groupValues?.get(1)
            ?.replace("\\u002F", "/")
            ?.replace("\\/", "/")
            ?: error("未能从快手页面解析出视频数据")

        return ParsedMedia(
            platform = PlatformType.KUAISHOU,
            mediaId = photoId,
            title = "快手视频_$photoId",
            streams = listOf(
                VideoStreamOption(
                    id = "ks_html_$photoId",
                    label = "无水印 MP4",
                    videoUrl = regexUrl,
                    headers = headers,
                    deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                    codec = "H264",
                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                )
            )
        )
    }

    private fun findPhotoUrlRecursive(el: JsonElement): String? {
        for (key in listOf("photoUrl", "srcNoMark", "mp4Url")) {
            val found = findFieldRecursive(el, key)
            if (!found.isNullOrBlank() && found.startsWith("http")) return found
        }
        return null
    }

    private fun findFieldRecursive(el: JsonElement, key: String): String? {
        when (el) {
            is JsonObject -> {
                el[key]?.let { value ->
                    val str = runCatching { value.jsonPrimitive.contentOrNull }.getOrNull()
                    if (!str.isNullOrBlank()) return str
                }
                for (child in el.values) {
                    val found = findFieldRecursive(child, key)
                    if (found != null) return found
                }
            }
            is JsonArray -> {
                for (child in el) {
                    val found = findFieldRecursive(child, key)
                    if (found != null) return found
                }
            }
            else -> Unit
        }
        return null
    }
}
