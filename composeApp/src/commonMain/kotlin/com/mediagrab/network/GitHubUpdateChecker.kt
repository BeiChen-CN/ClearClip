package com.mediagrab.network

import com.mediagrab.ui.AppBrand
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseTitle: String,
    val body: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val publishedAt: String
)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String, val release: GitHubReleaseInfo?) : UpdateCheckResult
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

object GitHubUpdateChecker {

    suspend fun checkLatestRelease(
        client: HttpClient,
        currentVersion: String = AppBrand.VERSION_NAME
    ): UpdateCheckResult = runCatching {
        val resp = client.get(AppBrand.GITHUB_RELEASES_API) {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "${AppBrand.NAME_EN}/${AppBrand.VERSION_NAME}")
        }
        if (resp.status == HttpStatusCode.NotFound) {
            return UpdateCheckResult.UpToDate(
                currentVersion = currentVersion,
                release = null
            )
        }
        if (resp.status.value !in 200..299) {
            return UpdateCheckResult.Failed("GitHub 接口返回 HTTP ${resp.status.value}")
        }
        val info = parseReleaseJson(resp.bodyAsText())
            ?: return UpdateCheckResult.Failed("未能解析 GitHub Release 响应数据")

        if (isNewerVersion(remoteVersion = info.tagName, localVersion = currentVersion)) {
            UpdateCheckResult.UpdateAvailable(info)
        } else {
            UpdateCheckResult.UpToDate(currentVersion = currentVersion, release = info)
        }
    }.getOrElse { err ->
        UpdateCheckResult.Failed(err.message ?: "无法连接 GitHub，请检查网络或代理设置")
    }

    internal fun parseReleaseJson(rawJson: String): GitHubReleaseInfo? {
        val root = HttpClientFactory.sharedJson.parseToJsonElement(rawJson) as? JsonObject ?: return null
        val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (tag.isBlank()) return null
        val name = root["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { tag }
        val body = root["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { AppBrand.GITHUB_RELEASES_URL }
        val publishedAt = root["published_at"]?.jsonPrimitive?.contentOrNull?.take(10).orEmpty()
        val assets = root["assets"] as? JsonArray
        val apkUrl = assets.orEmpty()
            .mapNotNull { it as? JsonObject }
            .firstOrNull { obj ->
                val fileName = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
                fileName.endsWith(".apk")
            }
            ?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
        return GitHubReleaseInfo(
            tagName = tag,
            releaseTitle = name,
            body = body,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            publishedAt = publishedAt
        )
    }

    internal fun isNewerVersion(remoteVersion: String, localVersion: String): Boolean {
        val rParts = normalizeNumericVersion(remoteVersion)
        val lParts = normalizeNumericVersion(localVersion)
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun normalizeNumericVersion(raw: String): List<Int> =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
}
