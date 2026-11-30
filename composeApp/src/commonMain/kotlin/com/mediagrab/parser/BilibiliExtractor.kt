package com.mediagrab.parser

import com.mediagrab.auth.CookieUtils
import com.mediagrab.model.AudioTrackOption
import com.mediagrab.model.MediaEpisode
import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.model.StreamDeliveryKind
import com.mediagrab.model.VideoStreamOption
import com.mediagrab.model.WatermarkStatus
import com.mediagrab.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

@Serializable
private data class BiliNavResp(
    val code: Int = -1,
    val data: BiliNavInfo? = null
)

@Serializable
private data class BiliNavInfo(
    @SerialName("wbi_img") val wbiImg: BiliWbiImg? = null
)

@Serializable
private data class BiliWbiImg(
    @SerialName("img_url") val imgUrl: String = "",
    @SerialName("sub_url") val subUrl: String = ""
)

@Serializable
private data class BiliSpiResp(
    val code: Int = -1,
    val data: BiliSpiData? = null
)

@Serializable
private data class BiliSpiData(
    @SerialName("b_3") val b3: String = "",
    @SerialName("b_4") val b4: String = ""
)

@Serializable
private data class BiliViewResp(
    val code: Int = -1,
    val message: String = "",
    val data: JsonObject? = null
)

@Serializable
private data class BiliPlayUrlResp(
    val code: Int = -1,
    val message: String = "",
    val data: BiliPlayUrlData? = null
)

@Serializable
private data class BiliPlayUrlData(
    val dash: BiliDash? = null,
    val durl: List<BiliDurl> = emptyList(),
    @SerialName("accept_description") val acceptDescriptions: List<String> = emptyList(),
    @SerialName("accept_quality") val acceptQualities: List<Int> = emptyList()
)

@Serializable
private data class BiliDash(
    val video: List<BiliDashStream> = emptyList(),
    val audio: List<BiliDashStream> = emptyList()
)

@Serializable
private data class BiliDashStream(
    val id: Int = 0,
    @SerialName("baseUrl") val baseUrl: String = "",
    @SerialName("base_url") val baseUrlSnake: String = "",
    @SerialName("backupUrl") val backupUrl: List<String> = emptyList(),
    val bandwidth: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val codecs: String = ""
) {
    val resolvedUrl: String
        get() = baseUrl.ifBlank { baseUrlSnake }.ifBlank { backupUrl.firstOrNull().orEmpty() }
}

@Serializable
private data class BiliDurl(
    val url: String = "",
    @SerialName("backup_url") val backupUrl: List<String> = emptyList()
)

internal data class BiliHtmlPageInfo(
    val bvid: String,
    val title: String,
    val author: String,
    val coverUrl: String?,
    val cid: Long,
    val episodes: List<MediaEpisode> = emptyList()
)

class BilibiliExtractor(
    private val client: HttpClient,
    private val epochSecondsProvider: () -> Long = { System.currentTimeMillis() / 1000L }
) : MediaExtractor {
    override val platform: PlatformType = PlatformType.BILIBILI

    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val bvidRegex = Regex("""(BV[0-9A-Za-z]{10})""")
    private val aidRegex = Regex("""(?:^|/)av(\d+)""")
    private val pageRegex = Regex("""[?&]p=(\d+)""")
    private val initialStateRegex = Regex(
        """window\.__INITIAL_STATE__\s*=\s*(\{.*?\});\s*\(function\(\)""",
        RegexOption.DOT_MATCHES_ALL
    )
    private val playInfoRegex = Regex(
        """window\.__playinfo__\s*=\s*(\{.*?\})\s*;?\s*</script>""",
        RegexOption.DOT_MATCHES_ALL
    )

    override suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia> = runCatching {
        val resolvedUrl = if ("b23.tv" in url.lowercase()) {
            resolveFinalUrl(client, url, userAgent, session?.cookieHeader)
        } else {
            url
        }

        val bvid = bvidRegex.find(resolvedUrl)?.groupValues?.get(1)
        val aid = if (bvid == null) aidRegex.find(resolvedUrl)?.groupValues?.get(1) else null
        require(bvid != null || aid != null) { "未能识别 B站 BV/AV 号" }

        val pageIndex = pageRegex.find(resolvedUrl)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val videoPageUrl = if (bvid != null) {
            "https://www.bilibili.com/video/$bvid/${if (pageIndex > 1) "?p=$pageIndex" else ""}"
        } else {
            "https://www.bilibili.com/video/av$aid/${if (pageIndex > 1) "?p=$pageIndex" else ""}"
        }

        val cookieMap = linkedMapOf<String, String>()
        session?.cookies?.let { cookieMap.putAll(it) }

        // Guest mode requires valid buvid3/buvid4 fingerprint from spi to avoid -352 / 412 blocks.
        if (!cookieMap.containsKey("buvid3")) {
            runCatching {
                val spi = client.get("https://api.bilibili.com/x/frontend/finger/spi") {
                    header(HttpHeaders.UserAgent, userAgent)
                    header(HttpHeaders.Referrer, "https://www.bilibili.com/")
                }.body<BiliSpiResp>()
                spi.data?.let { d ->
                    if (d.b3.isNotBlank()) cookieMap["buvid3"] = d.b3
                    if (d.b4.isNotBlank()) cookieMap["buvid4"] = d.b4
                }
            }
        }

        // Fetch Bilibili web page first; collect buvid3/b_nut cookies when returned.
        var html = ""
        val pageResp = runCatching {
            client.get(videoPageUrl) {
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                header(HttpHeaders.AcceptLanguage, "zh-CN,zh;q=0.9")
                if (cookieMap.isNotEmpty()) {
                    header(HttpHeaders.Cookie, cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" })
                }
            }
        }.getOrNull()

        if (pageResp != null) {
            cookieMap.putAll(
                CookieUtils.parseSetCookieHeaders(pageResp.headers.getAll(HttpHeaders.SetCookie).orEmpty())
            )
            html = runCatching { pageResp.bodyAsText() }.getOrDefault("")
        }

        val pageInfo = parseInitialStateFromHtml(html, pageIndex, bvid ?: "av$aid")
            ?: fetchViewApiInfo(bvid, aid, pageIndex, cookieMap)
            ?: error("未能从 B站公开页面或 View 接口解析出视频元数据")

        val cookieHeader = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val apiHeaders = buildMap {
            put(HttpHeaders.UserAgent, userAgent)
            put(HttpHeaders.Referrer, "https://www.bilibili.com/video/${pageInfo.bvid}/")
            put(HttpHeaders.Origin, "https://www.bilibili.com")
            if (cookieHeader.isNotBlank()) put(HttpHeaders.Cookie, cookieHeader)
        }

        // First check if __playinfo__ is embedded in HTML (and only for page 1)
        val embeddedPlayData = if (pageIndex == 1 && html.isNotBlank()) {
            playInfoRegex.find(html)?.groupValues?.get(1)?.let { rawPlay ->
                runCatching {
                    HttpClientFactory.sharedJson.decodeFromString(BiliPlayUrlResp.serializer(), rawPlay).data
                }.getOrNull()
            }
        } else {
            null
        }

        val playData = embeddedPlayData ?: fetchPlayUrl(pageInfo.bvid, pageInfo.cid, apiHeaders)
        val html5DurlFallback = if (playData.durl.isEmpty()) {
            fetchHtml5Mp4Fallback(pageInfo.bvid, pageInfo.cid, apiHeaders)
        } else {
            null
        }

        val streams = buildStreams(playData, html5DurlFallback, apiHeaders)
        require(streams.isNotEmpty()) { "未解析到可用 B站视频流（可能为大会员专享、付费课程或地区限制）" }
        val audioOnly = playData.dash?.audio
            ?.filter { it.resolvedUrl.isNotBlank() }
            ?.maxByOrNull { it.bandwidth }
            ?.let { AudioTrackOption(label = "B站原始音频轨 (DASH M4A)", audioUrl = it.resolvedUrl, headers = apiHeaders) }

        ParsedMedia(
            platform = PlatformType.BILIBILI,
            mediaId = "${pageInfo.bvid}_${pageInfo.cid}",
            title = pageInfo.title,
            author = pageInfo.author,
            coverUrl = pageInfo.coverUrl?.replace("http://", "https://"),
            streams = streams,
            audioTrack = audioOnly,
            episodes = pageInfo.episodes,
            danmakuUrl = "https://comment.bilibili.com/${pageInfo.cid}.xml",
            sourceNote = if (session == null) "当前以访客身份直连解析（登录后可解锁 1080P+ / 4K 画质）" else null
        )
    }

    private suspend fun fetchViewApiInfo(
        bvid: String?,
        aid: String?,
        pageIndex: Int,
        cookieMap: Map<String, String>
    ): BiliHtmlPageInfo? = runCatching {
        val cookieHeader = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val viewResp = client.get("https://api.bilibili.com/x/web-interface/view") {
            if (bvid != null) parameter("bvid", bvid) else if (aid != null) parameter("aid", aid)
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, "https://www.bilibili.com/")
            if (cookieHeader.isNotBlank()) header(HttpHeaders.Cookie, cookieHeader)
        }.body<BiliViewResp>()
        if (viewResp.code != 0 || viewResp.data == null) return@runCatching null
        parseVideoDataObject(viewResp.data, pageIndex, bvid ?: "av$aid")
    }.getOrNull()

    internal fun parseInitialStateFromHtml(
        html: String,
        pageIndex: Int,
        fallbackId: String
    ): BiliHtmlPageInfo? {
        if (html.isBlank()) return null
        val rawInit = initialStateRegex.find(html)?.groupValues?.get(1) ?: return null
        val root = runCatching { HttpClientFactory.sharedJson.parseToJsonElement(rawInit).jsonObject }
            .getOrNull() ?: return null
        val videoData = root["videoData"]?.jsonObject ?: return null
        return parseVideoDataObject(videoData, pageIndex, fallbackId)
    }

    private fun parseVideoDataObject(
        videoData: JsonObject,
        pageIndex: Int,
        fallbackId: String
    ): BiliHtmlPageInfo? {
        val bvid = videoData["bvid"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: fallbackId
        val baseTitle = videoData["title"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { bvid }
        val author = videoData["owner"]?.jsonObject?.get("name")?.jsonPrimitive?.content.orEmpty()
        val pic = videoData["pic"]?.jsonPrimitive?.content
        val defaultCid = videoData["cid"]?.jsonPrimitive?.longOrNull ?: 0L

        val pages = videoData["pages"]?.jsonArray.orEmpty()
        val episodes = pages.mapIndexedNotNull { idx, element ->
            val obj = element as? JsonObject ?: return@mapIndexedNotNull null
            val pIndex = obj["page"]?.jsonPrimitive?.intOrNull ?: (idx + 1)
            val pCid = obj["cid"]?.jsonPrimitive?.longOrNull ?: 0L
            val pTitle = obj["part"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "P$pIndex" }
            MediaEpisode(
                index = pIndex,
                title = "P$pIndex $pTitle",
                cid = pCid,
                url = "https://www.bilibili.com/video/$bvid/?p=$pIndex"
            )
        }
        val matchedPage = pages.firstOrNull {
            it.jsonObject["page"]?.jsonPrimitive?.intOrNull == pageIndex
        }?.jsonObject ?: pages.firstOrNull()?.jsonObject

        val cid = matchedPage?.get("cid")?.jsonPrimitive?.longOrNull?.takeIf { it > 0 } ?: defaultCid
        if (cid <= 0L) return null

        val partTitle = matchedPage?.get("part")?.jsonPrimitive?.content?.trim().orEmpty()
        val fullTitle = if (pages.size > 1 && partTitle.isNotBlank()) {
            "$baseTitle - P$pageIndex $partTitle"
        } else {
            baseTitle
        }

        return BiliHtmlPageInfo(
            bvid = bvid,
            title = fullTitle,
            author = author,
            coverUrl = pic,
            cid = cid,
            episodes = episodes
        )
    }

    private suspend fun fetchPlayUrl(
        bvid: String,
        cid: Long,
        headers: Map<String, String>
    ): BiliPlayUrlData {
        // 1. Standard playurl with DASH
        val directResp = runCatching {
            client.get("https://api.bilibili.com/x/player/playurl") {
                parameter("bvid", bvid)
                parameter("cid", cid.toString())
                parameter("qn", "120")
                parameter("fnval", "4048")
                parameter("fnver", "0")
                parameter("fourk", "1")
                headers.forEach { (k, v) -> header(k, v) }
            }.body<BiliPlayUrlResp>()
        }.getOrNull()

        if (directResp?.code == 0 && directResp.data != null) {
            return directResp.data
        }

        // 2. WBI-signed endpoint
        val (imgKey, subKey) = fetchWbiKeys(headers)
        val rawParams = linkedMapOf(
            "bvid" to bvid,
            "cid" to cid.toString(),
            "qn" to "120",
            "fnval" to "4048",
            "fnver" to "0",
            "fourk" to "1"
        )
        val signedParams = if (imgKey.isNotBlank() && subKey.isNotBlank()) {
            WbiSigner.signParams(rawParams, imgKey, subKey, epochSecondsProvider())
        } else {
            rawParams
        }
        val wbiResp = runCatching {
            client.get("https://api.bilibili.com/x/player/wbi/playurl") {
                signedParams.forEach { (k, v) -> parameter(k, v) }
                headers.forEach { (k, v) -> header(k, v) }
            }.body<BiliPlayUrlResp>()
        }.getOrNull()
        if (wbiResp?.code == 0 && wbiResp.data != null) {
            return wbiResp.data
        }

        // 3. Guest HTML5 direct MP4 fallback (no WBI/DASH required)
        val html5Data = fetchHtml5Mp4Fallback(bvid, cid, headers)
        if (html5Data != null && html5Data.durl.isNotEmpty()) {
            return html5Data
        }

        val errMsg = wbiResp?.message?.ifBlank { null }
            ?: directResp?.message?.ifBlank { null }
            ?: "获取 B站播放地址失败"
        error("$errMsg (code=${wbiResp?.code ?: directResp?.code ?: -1})")
    }

    private suspend fun fetchHtml5Mp4Fallback(
        bvid: String,
        cid: Long,
        headers: Map<String, String>
    ): BiliPlayUrlData? = runCatching {
        val resp = client.get("https://api.bilibili.com/x/player/playurl") {
            parameter("bvid", bvid)
            parameter("cid", cid.toString())
            parameter("qn", "80")
            parameter("fnval", "1")
            parameter("platform", "html5")
            parameter("high_quality", "1")
            headers.forEach { (k, v) -> header(k, v) }
        }.body<BiliPlayUrlResp>()
        if (resp.code == 0) resp.data else null
    }.getOrNull()

    private suspend fun fetchWbiKeys(headers: Map<String, String>): Pair<String, String> = runCatching {
        val nav: BiliNavResp = client.get("https://api.bilibili.com/x/web-interface/nav") {
            headers.forEach { (k, v) -> header(k, v) }
        }.body()
        val wbi = nav.data?.wbiImg ?: return@runCatching "" to ""
        WbiSigner.extractKeyFromUrl(wbi.imgUrl) to WbiSigner.extractKeyFromUrl(wbi.subUrl)
    }.getOrElse { "" to "" }

    private fun buildStreams(
        data: BiliPlayUrlData,
        durlFallback: BiliPlayUrlData?,
        downloadHeaders: Map<String, String>
    ): List<VideoStreamOption> {
        val result = mutableListOf<VideoStreamOption>()
        val qualityLabelMap = data.acceptQualities.zip(data.acceptDescriptions).toMap()

        val dash = data.dash
        if (dash != null && dash.video.isNotEmpty()) {
            val bestAudio = dash.audio
                .filter { it.resolvedUrl.isNotBlank() }
                .maxByOrNull { it.bandwidth }

            val groupedVideos = dash.video
                .filter { it.resolvedUrl.isNotBlank() }
                .groupBy { it.id }
                .entries
                .sortedByDescending { it.key }

            for ((qn, candidates) in groupedVideos) {
                val chosen = candidates
                    .sortedWith(
                        compareByDescending<BiliDashStream> {
                            it.codecs.startsWith("avc") || it.codecs.startsWith("hev") || it.codecs.startsWith("hvc")
                        }.thenByDescending { it.bandwidth }
                    )
                    .first()
                val label = qualityLabelMap[qn] ?: if (chosen.height > 0) "${chosen.height}P" else "DASH $qn"
                val codecTag = when {
                    chosen.codecs.startsWith("avc") -> "H264"
                    chosen.codecs.startsWith("hev") || chosen.codecs.startsWith("hvc") -> "HEVC"
                    chosen.codecs.startsWith("av01") -> "AV1"
                    else -> ""
                }
                val displayLabel = if (codecTag.isNotEmpty()) "$label ($codecTag · 合轨)" else "$label (合轨)"
                result.add(
                    VideoStreamOption(
                        id = "dash_${qn}_${chosen.codecs}",
                        label = displayLabel,
                        videoUrl = chosen.resolvedUrl,
                        audioUrl = bestAudio?.resolvedUrl,
                        headers = downloadHeaders,
                        width = chosen.width,
                        height = chosen.height,
                        deliveryKind = if (bestAudio != null) StreamDeliveryKind.DASH_MUX else StreamDeliveryKind.VIDEO_ONLY,
                        codec = codecTag,
                        watermarkStatus = WatermarkStatus.NO_WATERMARK
                    )
                )
            }
        }

        val directDurls = if (data.durl.isNotEmpty()) data.durl else durlFallback?.durl.orEmpty()
        directDurls.forEachIndexed { idx, durl ->
            val targetUrl = durl.url.ifBlank { durl.backupUrl.firstOrNull().orEmpty() }
            if (targetUrl.isNotBlank()) {
                result.add(
                    VideoStreamOption(
                        id = "durl_$idx",
                        label = if (idx == 0) "兼容 MP4 直链 (免混流)" else "备用 MP4 直链 ${idx + 1}",
                        videoUrl = targetUrl,
                        audioUrl = null,
                        headers = downloadHeaders,
                        deliveryKind = StreamDeliveryKind.DIRECT_MP4,
                        codec = "H264",
                        watermarkStatus = WatermarkStatus.NO_WATERMARK
                    )
                )
            }
        }
        return result
    }
}
