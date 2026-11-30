package com.mediagrab.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private object CoverMemoryCache {
    val cache = LruCache<String, ImageBitmap>(32)
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}

actual suspend fun loadRemoteImageBitmap(
    url: String,
    headers: Map<String, String>
): ImageBitmap? {
    val normalizedUrl = if (url.startsWith("http://")) "https://${url.removePrefix("http://")}" else url
    CoverMemoryCache.cache.get(normalizedUrl)?.let { return it }

    return withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(normalizedUrl).apply {
                headers.forEach { (k, v) ->
                    if (!k.equals("Cookie", ignoreCase = true)) header(k, v)
                }
                if (headers.none { it.key.equals("User-Agent", ignoreCase = true) }) {
                    header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
                }
            }.build()
            CoverMemoryCache.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val bytes = resp.body.bytes()
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                if (decoded != null) {
                    CoverMemoryCache.cache.put(normalizedUrl, decoded)
                }
                decoded
            }
        }.getOrNull()
    }
}
