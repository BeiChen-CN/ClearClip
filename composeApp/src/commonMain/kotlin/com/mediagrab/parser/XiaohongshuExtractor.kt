package com.mediagrab.parser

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

class XiaohongshuExtractor(
    private val client: HttpClient,
    private val webSniffer: WebSniffer = NoOpWebSniffer
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.XIAOHONGSHU

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val mobileUa =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.2 Mobile/15E148 Safari/604.1"
    private val noteIdRegex = Regex("""/(?:explore|discovery/item|item)/([A-Za-z0-9]+)""")
    private val hexIdFallbackRegex = Regex("""/([a-f0-9]{24})(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
    private val noteQueryRegex = Regex("""[?&]noteId=([A-Za-z0-9]+)""")
    private val initialStatePrefixRegex = Regex("""window\.__INITIAL_STATE__\s*=\s*""")
    private val undefinedValueRegex = Regex("""(:|,|\[)\s*undefined\b""")

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val cookieHeader = session?.cookieHeader.orEmpty()
        val rawResolved = if ("xhslink." in url.lowercase()) {
            resolveFinalUrl(client, url, mobileUa, cookieHeader)
        } else {
            url
        }

        // Unwrap "/login?redirectPath=http%3A%2F%2F..." so noteId and xsec_token are preserved cleanly
        val redirectMatch = Regex("""[?&]redirectPath=([^&]+)""").find(rawResolved)
        val unwrappedUrl = redirectMatch?.groupValues?.get(1)?.let(::decodePercentEncoded) ?: rawResolved
        val notePageUrl = unwrappedUrl.replace("http://", "https://")

        val noteId = noteIdRegex.find(notePageUrl)?.groupValues?.get(1)
            ?: noteQueryRegex.find(notePageUrl)?.groupValues?.get(1)
            ?: hexIdFallbackRegex.find(notePageUrl)?.groupValues?.get(1)
            ?: error("未能提取小红书笔记 ID：$notePageUrl")

        // Try desktop explore/item URL first, then mobile discovery/item URL (mobile share page often permits guest view)
        val candidateUrls = buildList {
            add(notePageUrl to mobileUa)
            if (notePageUrl != "https://www.xiaohongshu.com/discovery/item/$noteId") {
                add("https://www.xiaohongshu.com/discovery/item/$noteId" to mobileUa)
            }
            add(notePageUrl to desktopUa)
        }

        var lastError: Throwable? = null
        for ((target, ua) in candidateUrls) {
            val res = runCatching {
                val html = client.get(target) {
                    header(HttpHeaders.UserAgent, ua)
                    header(HttpHeaders.Referrer, "https://www.xiaohongshu.com/")
                    header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    header(HttpHeaders.AcceptLanguage, "zh-CN,zh;q=0.9")
                    if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
                }.bodyAsText()
                parseFromInitialStateHtml(noteId, html, cookieHeader)
            }
            val parsed = res.getOrNull()
            if (parsed != null) return@runCatching parsed
            lastError = res.exceptionOrNull()
        }

        val sniffedMobile = webSniffer.sniffVideo(
            platform = PlatformType.XIAOHONGSHU,
            mediaId = noteId,
            targetUrl = notePageUrl,
            userAgent = mobileUa,
            session = session
        )
        if (sniffedMobile != null) return@runCatching sniffedMobile

        val sniffedDesktop = webSniffer.sniffVideo(
            platform = PlatformType.XIAOHONGSHU,
            mediaId = noteId,
            targetUrl = notePageUrl,
            userAgent = desktopUa,
            session = session
        )
        if (sniffedDesktop != null) return@runCatching sniffedDesktop

        if ("/login" in rawResolved && cookieHeader.isBlank()) {
            error("小红书笔记触发了登录墙验证（游客态未能通过 WebView 绕过），建议在 设置→平台账号 登录小红书")
        }
        throw (lastError ?: IllegalStateException("未能从小红书页面解析出视频或图文数据"))
    }

    internal fun parseFromInitialStateHtml(
        noteId: String,
        html: String,
        cookieHeader: String = ""
    ): ParsedMedia {
        val rawState = extractBalancedJsonAfter(html, initialStatePrefixRegex)
            ?: error("未能提取小红书页面状态数据")
        val normalizedJson = undefinedValueRegex.replace(rawState) { "${it.groupValues[1]}null" }
        val root = HttpClientFactory.sharedJson.parseToJsonElement(normalizedJson).jsonObject

        val noteDetailMap = root["note"]?.jsonObject?.get("noteDetailMap") as? JsonObject
        val detailEntry = (noteDetailMap?.get(noteId) as? JsonObject)
            ?: noteDetailMap?.values?.firstOrNull() as? JsonObject
        val noteObj = (detailEntry?.get("note") as? JsonObject)
            ?: findNoteObject(root)
            ?: error("当前小红书笔记未包含可用媒体数据")

        val rawTitle = noteObj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val rawDesc = noteObj["desc"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val title = when {
            rawTitle.isNotBlank() -> rawTitle
            rawDesc.isNotBlank() -> rawDesc.lineSequence().firstOrNull()?.take(60).orEmpty()
            else -> "小红书笔记_$noteId"
        }
        val author = (noteObj["user"] as? JsonObject)?.get("nickname")?.jsonPrimitive?.contentOrNull.orEmpty()
        val pageHeaders = buildMap {
            put(HttpHeaders.UserAgent, desktopUa)
            put(HttpHeaders.Referrer, "https://www.xiaohongshu.com/")
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }
        val cdnHeaders = mapOf(
            HttpHeaders.UserAgent to desktopUa,
            HttpHeaders.Referrer to "https://www.xiaohongshu.com/",
            "Origin" to "https://www.xiaohongshu.com"
        )

        val imageUrls = mutableListOf<String>()
        val livePhotos = mutableListOf<LivePhotoItem>()
        (noteObj["imageList"] as? JsonArray)?.forEach { el ->
            val img = el as? JsonObject ?: return@forEach
            val rawUrl = img["urlDefault"]?.jsonPrimitive?.contentOrNull
                ?: img["urlPre"]?.jsonPrimitive?.contentOrNull
                ?: img["url"]?.jsonPrimitive?.contentOrNull
            val cleanImg = rawUrl?.trim()?.replace("http://", "https://")?.takeIf { it.startsWith("http") }
            if (cleanImg != null) {
                imageUrls.add(cleanImg)
                val liveVideoUrl = (img["stream"] as? JsonObject)
                    ?.get("h264")?.let { it as? JsonArray }
                    ?.firstOrNull()?.let { it as? JsonObject }
                    ?.get("masterUrl")?.jsonPrimitive?.contentOrNull
                    ?.trim()?.replace("http://", "https://")
                    ?.takeIf { it.startsWith("http") }
                if (liveVideoUrl != null) {
                    livePhotos.add(LivePhotoItem(imageUrl = cleanImg, videoUrl = liveVideoUrl, headers = cdnHeaders))
                }
            }
        }
        val coverUrl = imageUrls.firstOrNull()

        val videoObj = noteObj["video"] as? JsonObject
        val streams = mutableListOf<VideoStreamOption>()
        val seenUrls = hashSetOf<String>()

        fun addStream(
            url: String?,
            label: String,
            id: String,
            width: Int = 0,
            height: Int = 0,
            codec: String = "H264"
        ) {
            val clean = url?.trim()
                ?.replace("http://", "https://")
                ?.takeIf { it.startsWith("http") }
                ?: return
            if (".m3u8" in clean.lowercase() && "origin" in id) return
            val streamHeaders = if ("xhscdn.com" in clean.lowercase()) cdnHeaders else pageHeaders
            if (seenUrls.add(clean)) {
                streams.add(
                    VideoStreamOption(
                        id = id,
                        label = label,
                        videoUrl = clean,
                        headers = streamHeaders,
                        width = width,
                        height = height,
                        deliveryKind = if (".m3u8" in clean.lowercase()) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                        codec = codec,
                        watermarkStatus = WatermarkStatus.NO_WATERMARK
                    )
                )
            }
        }

        if (videoObj != null) {
            val streamObj = (videoObj["media"] as? JsonObject)?.get("stream") as? JsonObject
            listOf("h264" to "H264", "h265" to "HEVC").forEach { (codecKey, codecLabel) ->
                val items = streamObj?.get(codecKey) as? JsonArray ?: return@forEach
                items.forEachIndexed { idx, el ->
                    val obj = el as? JsonObject ?: return@forEachIndexed
                    val w = obj["width"]?.jsonPrimitive?.intOrNull ?: 0
                    val h = obj["height"]?.jsonPrimitive?.intOrNull ?: 0
                    val quality = obj["streamDesc"]?.jsonPrimitive?.contentOrNull
                        ?: obj["qualityType"]?.jsonPrimitive?.contentOrNull
                        ?: if (h > 0) "${h}P" else "线路 ${idx + 1}"
                    val master = obj["masterUrl"]?.jsonPrimitive?.contentOrNull
                    addStream(
                        url = master,
                        label = "$codecLabel · $quality",
                        id = "xhs_${codecKey}_$idx",
                        width = w,
                        height = h,
                        codec = codecLabel
                    )
                    val backups = obj["backupUrls"] as? JsonArray
                    backups?.forEachIndexed { bIdx, bEl ->
                        addStream(
                            url = bEl.jsonPrimitive.contentOrNull,
                            label = "$codecLabel · $quality 备用${bIdx + 1}",
                            id = "xhs_${codecKey}_${idx}_b$bIdx",
                            width = w,
                            height = h,
                            codec = codecLabel
                        )
                    }
                }
            }

            val originKey = (videoObj["consumer"] as? JsonObject)?.get("originVideoKey")?.jsonPrimitive?.contentOrNull
                ?: videoObj["originVideoKey"]?.jsonPrimitive?.contentOrNull
            if (!originKey.isNullOrBlank()) {
                val resolvedOrigin = if (originKey.startsWith("http")) {
                    originKey
                } else {
                    "https://sns-video-bd.xhscdn.com/${originKey.trimStart('/')}"
                }
                addStream(
                    url = resolvedOrigin,
                    label = "原画直链 (Origin)",
                    id = "xhs_origin",
                    codec = "H264"
                )
            }
        }

        require(streams.isNotEmpty() || imageUrls.isNotEmpty()) { "未找到小红书无水印视频流或图文数据" }

        return ParsedMedia(
            platform = PlatformType.XIAOHONGSHU,
            mediaId = noteId,
            title = title,
            author = author,
            coverUrl = coverUrl,
            streams = streams,
            imageUrls = imageUrls.distinct(),
            livePhotos = livePhotos
        )
    }

    private fun findNoteObject(element: JsonElement): JsonObject? {
        when (element) {
            is JsonObject -> {
                val hasVideo = element["video"] is JsonObject
                val hasImages = (element["imageList"] as? JsonArray)?.isNotEmpty() == true
                if (hasVideo || hasImages) return element
                for (value in element.values) {
                    val found = findNoteObject(value)
                    if (found != null) return found
                }
            }
            is JsonArray -> {
                for (item in element) {
                    val found = findNoteObject(item)
                    if (found != null) return found
                }
            }
            else -> Unit
        }
        return null
    }
}
