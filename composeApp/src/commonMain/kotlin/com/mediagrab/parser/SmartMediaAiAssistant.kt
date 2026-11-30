package com.mediagrab.parser

import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformType
import com.mediagrab.network.HttpClientFactory
import com.mediagrab.ui.AppSettings
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class AiCleanResult(
    val cleanedInput: String,
    val extractedTitleHint: String,
    val detectedUrls: List<String>,
    val engineLabel: String,
    val summaryNote: String
)

data class AiMediaInsight(
    val polishedTitle: String,
    val summary: String,
    val tags: List<String>,
    val qualityAdvice: String,
    val engineLabel: String
)

@Serializable
private data class OpenAiChatRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    val temperature: Double = 0.25,
    @SerialName("max_tokens") val maxTokens: Int = 260
)

@Serializable
private data class OpenAiMessage(
    val role: String,
    val content: String
)

/**
 * Dual-mode MediaGrab AI assistant:
 * 1) Zero-latency local heuristic engine for noisy share-copy cleanup, URL healing, title polishing & tag extraction.
 * 2) Optional OpenAI-compatible Chat Completions enhancement when an API Key + Base URL is configured.
 */
object SmartMediaAiAssistant {
    private val trackingParams = setOf(
        "vd_source", "utm_source", "utm_medium", "utm_campaign", "utm_content",
        "share_from", "share_source", "share_medium", "timestamp", "spmid", "spm_id_from"
    )
    private val boilerplates = listOf(
        "复制此链接，打开", "复制打开抖音，看看", "长按复制此条消息", "打开小红书App",
        "点击链接直接观看", "快来和我一起看", "分享自", "看看Ta的作品"
    )

    fun cleanShareTextLocal(rawText: String): AiCleanResult {
        val compactLines = rawText
            .replace("\u200B", "")
            .replace("\u00A0", " ")
            .replace(Regex("""(https?://)\s+"""), "$1")
            .trim()

        val rawUrls = Regex("""https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+;=%]+""")
            .findAll(compactLines)
            .map { cleanUrlParams(it.value.trimEnd(')', ']', '.', ',', ';', '!')) }
            .distinct()
            .toList()

        var titleHint = compactLines
        rawUrls.forEach { u -> titleHint = titleHint.replace(u, " ") }
        boilerplates.forEach { b -> titleHint = titleHint.replace(b, " ") }
        titleHint = titleHint
            .replace(Regex("""#[A-Za-z0-9\u4e00-\u9fa5_]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(48)

        val cleanedText = if (rawUrls.isNotEmpty()) rawUrls.joinToString("\n") else compactLines
        val platforms = rawUrls.mapNotNull { LinkRouter.route(it)?.platform?.shortTag }.distinct()
        val note = when {
            rawUrls.isEmpty() -> "未发现有效 HTTP 链接，已清理零宽字符与冗余换行"
            platforms.isEmpty() -> "已提取 ${rawUrls.size} 条链接并剥离追踪参数"
            else -> "已提纯 ${rawUrls.size} 条链接（${platforms.joinToString(" / ")}），去除营销文案干扰"
        }

        return AiCleanResult(
            cleanedInput = cleanedText,
            extractedTitleHint = titleHint,
            detectedUrls = rawUrls,
            engineLabel = "本地 AI 引擎",
            summaryNote = note
        )
    }

    fun analyzeMediaLocal(media: ParsedMedia): AiMediaInsight {
        val cleanTitle = media.title
            .replace(Regex("""[#@].*?(?=\s|$)"""), " ")
            .replace(Regex("""【.*?】|\[.*?]"""), " ")
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { "${media.platform.shortTag}_${media.mediaId}" }

        val combined = "${media.title} ${media.author}".lowercase()
        val inferredTags = buildList {
            add(media.platform.shortTag)
            if (media.hasImages) add("高清图文")
            if (media.hasLivePhotos) add("Live实况")
            if (media.hasAudioOnly) add("独立音轨")
            if (media.hasEpisodes) add("多P合集")
            if ("短剧" in combined || media.platform == PlatformType.HONGGUO) add("精品短剧")
            if ("4k" in combined || "1080" in combined || media.streams.any { it.height >= 1080 }) add("超清画质")
            if ("教程" in combined || "评测" in combined || "vlog" in combined) add("精选内容")
        }.distinct().take(5)

        val topStream = media.streams.firstOrNull()
        val advice = when {
            topStream == null && media.hasImages -> "图文笔记共 ${media.imageUrls.size} 张原图，建议直接批量保存至相册"
            topStream != null && topStream.requiresMuxing -> "推荐「${topStream.label}」，将由 Media3 自动无损封装音视频"
            topStream != null && media.streams.any { "h264" in it.label.lowercase() } -> "优先推荐 H264 MP4 直链，兼顾高画质与全设备播放兼容性"
            topStream != null -> "推荐首选流「${topStream.label}」，已附带反防盗链请求头"
            else -> "暂无可用直链，可尝试开启 WebView 深度嗅探或登录账号后重解析"
        }

        val authorSeg = if (media.author.isNotBlank()) "创作者「${media.author}」的" else ""
        val summary = "来自 ${media.platform.displayName} 的${authorSeg}作品《$cleanTitle》，共识别 ${media.streams.size} 条视频流" +
            if (media.hasImages) " 与 ${media.imageUrls.size} 张图片。" else "。"

        return AiMediaInsight(
            polishedTitle = cleanTitle,
            summary = summary,
            tags = inferredTags,
            qualityAdvice = advice,
            engineLabel = "本地智能引擎"
        )
    }

    suspend fun enhanceMedia(
        client: HttpClient,
        media: ParsedMedia,
        settings: AppSettings
    ): AiMediaInsight {
        val local = analyzeMediaLocal(media)
        if (!settings.enableAiAssistant || settings.aiApiKey.isBlank() || settings.aiApiBaseUrl.isBlank()) {
            return local
        }

        val endpoint = settings.aiApiBaseUrl.trimEnd('/') + "/chat/completions"
        val prompt = buildString {
            appendLine("请用简洁中文整理以下媒体解析结果，严格按4行返回，不要Markdown代码块：")
            appendLine("TITLE: <清理营销词与非法文件字符后的简洁标题，不超过28字>")
            appendLine("SUMMARY: <35字以内的内容概览>")
            appendLine("TAGS: <3到4个中文短标签，用逗号分隔>")
            appendLine("ADVICE: <针对流选项的一句清晰画质建议>")
            appendLine("---")
            appendLine("平台: ${media.platform.displayName}")
            appendLine("原标题: ${media.title}")
            appendLine("作者: ${media.author}")
            appendLine("视频流: ${media.streams.take(4).joinToString(" | ") { it.label }}")
        }

        return runCatching {
            val raw = client.post(endpoint) {
                header(HttpHeaders.Authorization, "Bearer ${settings.aiApiKey.trim()}")
                contentType(ContentType.Application.Json)
                setBody(
                    OpenAiChatRequest(
                        model = settings.aiModelName.trim().ifBlank { "gpt-4o-mini" },
                        messages = listOf(OpenAiMessage(role = "user", content = prompt))
                    )
                )
            }.bodyAsText()
            val root = HttpClientFactory.sharedJson.parseToJsonElement(raw).jsonObject
            val content = ((root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject)
                ?.get("message")?.jsonObject
                ?.get("content")?.jsonPrimitive?.contentOrNull
                .orEmpty()
            if (content.isBlank()) return local

            val map = hashMapOf<String, String>()
            content.lines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val key = line.substring(0, idx).trim().uppercase()
                    val value = line.substring(idx + 1).trim()
                    if (value.isNotBlank()) map[key] = value
                }
            }
            AiMediaInsight(
                polishedTitle = map["TITLE"]?.takeIf { it.isNotBlank() } ?: local.polishedTitle,
                summary = map["SUMMARY"]?.takeIf { it.isNotBlank() } ?: local.summary,
                tags = map["TAGS"]?.split(",", "，", "、")?.map { it.trim() }?.filter { it.isNotBlank() }?.take(5)
                    ?.takeIf { it.isNotEmpty() } ?: local.tags,
                qualityAdvice = map["ADVICE"]?.takeIf { it.isNotBlank() } ?: local.qualityAdvice,
                engineLabel = "云端 AI (${settings.aiModelName.ifBlank { "LLM" }})"
            )
        }.getOrElse { local }
    }

    suspend fun testConnection(client: HttpClient, settings: AppSettings): Result<String> = runCatching {
        require(settings.aiApiBaseUrl.isNotBlank()) { "请填写 API Base URL" }
        require(settings.aiApiKey.isNotBlank()) { "请填写 API Key" }
        val endpoint = settings.aiApiBaseUrl.trimEnd('/') + "/chat/completions"
        val raw = client.post(endpoint) {
            header(HttpHeaders.Authorization, "Bearer ${settings.aiApiKey.trim()}")
            contentType(ContentType.Application.Json)
            setBody(
                OpenAiChatRequest(
                    model = settings.aiModelName.trim().ifBlank { "gpt-4o-mini" },
                    messages = listOf(OpenAiMessage(role = "user", content = "Reply OK")),
                    maxTokens = 16
                )
            )
        }.bodyAsText()
        val obj = HttpClientFactory.sharedJson.parseToJsonElement(raw).jsonObject
        val choices = obj["choices"] as? JsonArray
        require(!choices.isNullOrEmpty()) {
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: "接口未返回有效响应"
        }
        "连接成功 · 模型 ${settings.aiModelName.ifBlank { "gpt-4o-mini" }} 响应正常"
    }

    private fun cleanUrlParams(url: String): String {
        val qIdx = url.indexOf('?')
        if (qIdx < 0) return url
        val base = url.substring(0, qIdx)
        val query = url.substring(qIdx + 1)
        val kept = query.split('&').filter { pair ->
            val key = pair.substringBefore('=').lowercase()
            key.isNotBlank() && key !in trackingParams
        }
        return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
    }
}
