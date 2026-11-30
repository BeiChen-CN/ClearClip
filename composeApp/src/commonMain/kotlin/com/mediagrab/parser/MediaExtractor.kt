package com.mediagrab.parser

import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders

interface MediaExtractor {
    val platform: PlatformType
    suspend fun extract(url: String, session: PlatformSession?): Result<ParsedMedia>
}

enum class ParseFailureCategory(val label: String, val suggestion: String) {
    AUTH_REQUIRED("需账号/验证授权", "该页面触发登录墙或滑块校验，可登录平台账号后重试"),
    VIP_OR_DRM("VIP 权益或加密流", "当前内容可能属于会员专享、付费剧集或受 DRM/加密分片保护"),
    ANTI_BOT("来源风控限流", "目标站点临时限制匿名高频访问，建议稍后重试或开启 WebView 深度嗅探"),
    DELETED_OR_PRIVATE("作品不存在或私密", "请确认原分享链接仍可在浏览器公开打开，未被作者删除或设为仅自己可见"),
    NETWORK_OR_REGION("网络或地区受限", "连接目标站点超时或被地区策略屏蔽，海外站点可在 设置→解析策略 检查代理配置"),
    NO_PLAYABLE_MEDIA("未返回可用媒体流", "来源页面未包含可直接提取的公开视频、音频或图片地址")
}

data class ClassifiedParseError(
    val category: ParseFailureCategory,
    val title: String,
    val detail: String,
    val canTryAuth: Boolean,
    val canTrySniffer: Boolean
)

fun classifyParseFailure(platform: PlatformType, rawMessage: String?): ClassifiedParseError {
    val msg = rawMessage?.trim().orEmpty().ifBlank { "未知解析错误" }
    val lower = msg.lowercase()
    return when {
        "drm" in lower || "vip" in lower || "付费" in lower || "加密" in lower || "会员" in lower ->
            ClassifiedParseError(
                category = ParseFailureCategory.VIP_OR_DRM,
                title = "${platform.displayName} · ${ParseFailureCategory.VIP_OR_DRM.label}",
                detail = msg,
                canTryAuth = platform.supportsAccountLogin,
                canTrySniffer = true
            )
        "登录" in lower || "login" in lower || "401" in lower || "验证" in lower || "cookie" in lower ->
            ClassifiedParseError(
                category = ParseFailureCategory.AUTH_REQUIRED,
                title = "${platform.displayName} · ${ParseFailureCategory.AUTH_REQUIRED.label}",
                detail = msg,
                canTryAuth = platform.supportsAccountLogin,
                canTrySniffer = true
            )
        "412" in lower || "403" in lower || "-352" in lower || "风控" in lower || "滑块" in lower || "forbidden" in lower || "限流" in lower ->
            ClassifiedParseError(
                category = ParseFailureCategory.ANTI_BOT,
                title = "${platform.displayName} · ${ParseFailureCategory.ANTI_BOT.label}",
                detail = msg,
                canTryAuth = platform.supportsAccountLogin,
                canTrySniffer = true
            )
        "404" in lower || "不存在" in lower || "删除" in lower || "私密" in lower || "已下架" in lower ->
            ClassifiedParseError(
                category = ParseFailureCategory.DELETED_OR_PRIVATE,
                title = "${platform.displayName} · ${ParseFailureCategory.DELETED_OR_PRIVATE.label}",
                detail = msg,
                canTryAuth = false,
                canTrySniffer = false
            )
        "timeout" in lower || "timed out" in lower || "connect" in lower || "unknownhost" in lower || "地区" in lower || "network" in lower || "ssl" in lower ->
            ClassifiedParseError(
                category = ParseFailureCategory.NETWORK_OR_REGION,
                title = "${platform.displayName} · ${ParseFailureCategory.NETWORK_OR_REGION.label}",
                detail = msg,
                canTryAuth = false,
                canTrySniffer = false
            )
        else ->
            ClassifiedParseError(
                category = ParseFailureCategory.NO_PLAYABLE_MEDIA,
                title = "${platform.displayName} · ${ParseFailureCategory.NO_PLAYABLE_MEDIA.label}",
                detail = msg,
                canTryAuth = platform.supportsAccountLogin,
                canTrySniffer = true
            )
    }
}

private val metaRefreshRegex = Regex("""url\s*=\s*['"]?(https?://[^'">\s]+)""", RegexOption.IGNORE_CASE)
private val jsLocationRegex = Regex("""(?:window\.)?location(?:\.href)?\s*=\s*['"](https?://[^'"]+)['"]""")

internal suspend fun resolveFinalUrl(
    client: HttpClient,
    url: String,
    userAgent: String,
    cookieHeader: String? = null
): String {
    val resp = client.get(url) {
        header(HttpHeaders.UserAgent, userAgent)
        if (!cookieHeader.isNullOrBlank()) {
            header(HttpHeaders.Cookie, cookieHeader)
        }
    }
    val finalUrl = resp.request.url.toString()
    if (finalUrl != url) return finalUrl

    val html = runCatching { resp.bodyAsText() }.getOrNull().orEmpty()
    if (html.isNotBlank()) {
        metaRefreshRegex.find(html)?.groupValues?.get(1)?.let { return it }
        jsLocationRegex.find(html)?.groupValues?.get(1)?.let { return it }
    }
    return finalUrl
}

internal fun unescapeHtmlEntities(text: String): String = text
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&nbsp;", " ")
    .replace("\\u002F", "/")
    .replace("\\/", "/")

internal fun extractBalancedJsonAfter(text: String, prefixRegex: Regex): String? {
    val match = prefixRegex.find(text) ?: return null
    val startIdx = text.indexOf('{', match.range.last + 1)
    if (startIdx < 0) return null
    var depth = 0
    var inString = false
    var escaped = false
    for (i in startIdx until text.length) {
        val ch = text[i]
        if (escaped) {
            escaped = false
            continue
        }
        if (ch == '\\' && inString) {
            escaped = true
            continue
        }
        if (ch == '"') {
            inString = !inString
            continue
        }
        if (!inString) {
            if (ch == '{') depth++
            else if (ch == '}') {
                depth--
                if (depth == 0) {
                    return text.substring(startIdx, i + 1)
                }
            }
        }
    }
    return null
}

internal fun decodePercentEncoded(encoded: String): String {
    val sb = StringBuilder(encoded.length)
    var i = 0
    while (i < encoded.length) {
        val c = encoded[i]
        if (c == '%' && i + 2 < encoded.length) {
            val hex = encoded.substring(i + 1, i + 3).toIntOrNull(16)
            if (hex != null) {
                if (hex < 0x80) {
                    sb.append(hex.toChar())
                    i += 3
                    continue
                } else {
                    val bytes = mutableListOf(hex.toByte())
                    var j = i + 3
                    while (j + 2 < encoded.length && encoded[j] == '%') {
                        val next = encoded.substring(j + 1, j + 3).toIntOrNull(16) ?: break
                        if ((next and 0xC0) != 0x80) break
                        bytes.add(next.toByte())
                        j += 3
                    }
                    sb.append(bytes.toByteArray().decodeToString())
                    i = j
                    continue
                }
            }
        }
        sb.append(c)
        i++
    }
    return sb.toString()
}
