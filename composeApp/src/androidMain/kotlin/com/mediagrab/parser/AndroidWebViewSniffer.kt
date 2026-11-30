package com.mediagrab.parser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformSession
import com.mediagrab.model.PlatformType
import com.mediagrab.model.StreamDeliveryKind
import com.mediagrab.model.VideoStreamOption
import com.mediagrab.model.WatermarkStatus
import com.mediagrab.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.coroutines.resume

object AndroidAppContextHolder {
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun get(): Context? = appContext
}

actual fun createPlatformWebSniffer(): WebSniffer = AndroidWebViewSniffer()

class AndroidWebViewSniffer : WebSniffer {

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override suspend fun sniffVideo(
        platform: PlatformType,
        mediaId: String,
        targetUrl: String,
        userAgent: String,
        session: PlatformSession?
    ): ParsedMedia? {
        val context = AndroidAppContextHolder.get() ?: return null

        return withTimeoutOrNull(22_000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val webView = WebView(context)
                    var finished = false
                    var capturedUrl: String? = null
                    var capturedTitle = ""
                    var capturedAuthor = ""
                    var capturedPoster: String? = null

                    fun cleanup() {
                        runCatching {
                            webView.stopLoading()
                            webView.removeJavascriptInterface("MediaGrabBridge")
                            webView.destroy()
                        }
                    }

                    fun complete(result: ParsedMedia?) {
                        if (finished) return
                        finished = true
                        cleanup()
                        if (cont.isActive) cont.resume(result)
                    }

                    cont.invokeOnCancellation {
                        Handler(Looper.getMainLooper()).post { cleanup() }
                    }

                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(webView, true)
                    if (session != null && session.cookies.isNotEmpty()) {
                        val domain = cookieDomainFor(platform)
                        session.cookies.forEach { (k, v) ->
                            cookieManager.setCookie(domain, "$k=$v")
                        }
                        cookieManager.flush()
                    }

                    webView.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        this.userAgentString = userAgent
                    }
                    webView.webChromeClient = WebChromeClient()

                    fun isGenericSiteTitle(title: String): Boolean =
                        title.isBlank() ||
                            title in setOf("抖音", "快手", "小红书", "X", "TikTok", "YouTube", "AcFun") ||
                            "国民级短视频" in title ||
                            "记录美好生活" in title ||
                            "拥抱每一种生活" in title ||
                            "小红书 - 你的生活" in title

                    fun normalizeCdnCandidate(rawUrl: String): String {
                        var url = rawUrl
                        if (platform == PlatformType.DOUYIN) {
                            url = url.replace("playwm", "play")
                        }
                        // Strip byte-range slicing parameters added by MSE players when safe CDN base suffices
                        if (("douyinvod.com" in url || "kwimgs.com" in url || "xhscdn.com" in url) &&
                            ("bytestart=" in url || "byteend=" in url)
                        ) {
                            url = url
                                .replace(Regex("""([?&])(?:bytestart|byteend|range)=[^&]*&?"""), "$1")
                                .trimEnd('&', '?')
                        }
                        return url
                    }

                    fun maybeAcceptMediaUrl(rawUrl: String) {
                        if (capturedUrl != null) return
                        val lower = rawUrl.lowercase()
                        val supportsHls = platform in setOf(
                            PlatformType.IQIYI,
                            PlatformType.YOUKU,
                            PlatformType.TENCENT_VIDEO,
                            PlatformType.HONGGUO,
                            PlatformType.ACFUN,
                            PlatformType.WECHAT_MP,
                            PlatformType.X_TWITTER,
                            PlatformType.VIMEO,
                            PlatformType.DAILYMOTION,
                            PlatformType.REDDIT,
                            PlatformType.YOUTUBE
                        )
                        if ("mime_type=audio" in lower ||
                            "_audio" in lower ||
                            "splash" in lower ||
                            "preview_bg" in lower ||
                            ".jpg" in lower ||
                            ".png" in lower ||
                            ".webp" in lower ||
                            ".css" in lower ||
                            ".js?" in lower ||
                            (!supportsHls && ".m3u8" in lower) ||
                            ".ts" in lower
                        ) {
                            return
                        }
                        // For MSE byte-range requests, only allow Douyin/Kuaishou/XHS direct CDN base normalization; reject others.
                        if (("range=" in lower || "bytestart=" in lower || "byteend=" in lower) &&
                            platform !in setOf(PlatformType.DOUYIN, PlatformType.KUAISHOU, PlatformType.XIAOHONGSHU)
                        ) {
                            return
                        }
                        val isVideoCandidate = when (platform) {
                            PlatformType.DOUYIN -> (
                                "douyinvod.com" in lower ||
                                    "amemv.com" in lower ||
                                    "/aweme/v1/play" in lower ||
                                    "v26-web.douyinvod" in lower ||
                                    "v3-web.douyinvod" in lower ||
                                    (".mp4" in lower && "byte" in lower)
                                ) && "audio" !in lower
                            PlatformType.KUAISHOU -> (
                                "kwimgs.com" in lower ||
                                    "yximgs.com" in lower ||
                                    "upic/" in lower ||
                                    ".mp4" in lower
                                ) && "music" !in lower
                            PlatformType.BILIBILI -> ".m4s" in lower || ".mp4" in lower
                            PlatformType.XIAOHONGSHU -> "xhscdn.com" in lower || "sns-video" in lower || ".mp4" in lower
                            PlatformType.IQIYI -> ".m3u8" in lower || ".mp4" in lower || "qy.net" in lower
                            PlatformType.YOUKU -> ".m3u8" in lower || ".mp4" in lower || ("youku.com" in lower && "ups" !in lower)
                            PlatformType.TENCENT_VIDEO -> ".m3u8" in lower || ".mp4" in lower || "tc.qq.com" in lower
                            PlatformType.HONGGUO -> ".mp4" in lower || ".m3u8" in lower || "byte" in lower || "vod" in lower
                            PlatformType.WECHAT_MP -> "mpvideo" in lower || "qq.com" in lower && (".mp4" in lower || ".m3u8" in lower) || ".mp4" in lower
                            PlatformType.ACFUN -> "acfun.cn" in lower && (".m3u8" in lower || ".mp4" in lower) || ".m3u8" in lower
                            PlatformType.X_TWITTER -> "video.twimg.com" in lower && (".mp4" in lower || ".m3u8" in lower)
                            PlatformType.TIKTOK -> "tiktokcdn" in lower || "tiktokv" in lower || "byteoversea" in lower || ".mp4" in lower
                            PlatformType.YOUTUBE -> "googlevideo.com/videoplayback" in lower
                            PlatformType.REDDIT -> "v.redd.it" in lower && (".mp4" in lower || ".m3u8" in lower)
                            PlatformType.VIMEO -> "vimeocdn.com" in lower && (".mp4" in lower || ".m3u8" in lower)
                            PlatformType.DAILYMOTION -> ".m3u8" in lower || ".mp4" in lower
                            PlatformType.FACEBOOK, PlatformType.THREADS -> "fbcdn.net" in lower && ".mp4" in lower || ".mp4" in lower
                            PlatformType.PINTEREST -> "pinimg.com" in lower && (".mp4" in lower || ".m3u8" in lower)
                            PlatformType.VK, PlatformType.OK_RU -> ".mp4" in lower || ".m3u8" in lower
                        }
                        if (isVideoCandidate) {
                            capturedUrl = normalizeCdnCandidate(rawUrl)
                        }
                    }

                    fun buildMediaIfReady(): ParsedMedia? {
                        val videoUrl = capturedUrl ?: return null
                        val cookie = cookieManager.getCookie(targetUrl).orEmpty()
                        val headers = buildMap {
                            put("User-Agent", userAgent)
                            put("Referer", targetUrl)
                            if (cookie.isNotBlank()) put("Cookie", cookie)
                        }
                        val isHls = ".m3u8" in videoUrl.lowercase()
                        return ParsedMedia(
                            platform = platform,
                            mediaId = mediaId,
                            title = capturedTitle.ifBlank { "${platform.shortTag}_$mediaId" },
                            author = capturedAuthor,
                            coverUrl = capturedPoster,
                            streams = listOf(
                                VideoStreamOption(
                                    id = "${platform.name.lowercase()}_webview_$mediaId",
                                    label = if (isHls) "WebView 嗅探流 (HLS)" else "无水印视频 (WebView 嗅探)",
                                    videoUrl = videoUrl,
                                    headers = headers,
                                    deliveryKind = if (isHls) StreamDeliveryKind.HLS_STREAM else StreamDeliveryKind.DIRECT_MP4,
                                    codec = if (isHls) "HLS" else "H264",
                                    watermarkStatus = WatermarkStatus.NO_WATERMARK
                                )
                            )
                        )
                    }

                    val bridge = object {
                        @JavascriptInterface
                        fun onApiPayload(rawJson: String?) {
                            if (finished || rawJson.isNullOrBlank()) return
                            extractUrlFromApiText(rawJson, platform)?.let { candidate ->
                                maybeAcceptMediaUrl(candidate)
                                if (capturedUrl == null) {
                                    capturedUrl = normalizeCdnCandidate(candidate)
                                }
                                buildMediaIfReady()?.let { parsed ->
                                    Handler(Looper.getMainLooper()).post { complete(parsed) }
                                }
                            }
                        }
                    }
                    webView.addJavascriptInterface(bridge, "MediaGrabBridge")

                    val hookJs = """
                        (function() {
                          if (window.__mgHookInstalled) return;
                          window.__mgHookInstalled = true;
                          var origFetch = window.fetch;
                          if (origFetch) {
                            window.fetch = function() {
                              return origFetch.apply(this, arguments).then(function(resp) {
                                try {
                                  var clone = resp.clone();
                                  clone.text().then(function(txt) {
                                    if (txt && txt.length > 40 && txt.length < 600000 &&
                                      (txt.indexOf('play_addr') !== -1 || txt.indexOf('photoUrl') !== -1 ||
                                       txt.indexOf('masterUrl') !== -1 || txt.indexOf('m3u8') !== -1 ||
                                       txt.indexOf('mp4') !== -1 || txt.indexOf('video_url') !== -1)) {
                                      window.MediaGrabBridge && window.MediaGrabBridge.onApiPayload(txt);
                                    }
                                  }).catch(function(){});
                                } catch(e) {}
                                return resp;
                              });
                            };
                          }
                          var OrigOpen = XMLHttpRequest.prototype.open;
                          var OrigSend = XMLHttpRequest.prototype.send;
                          XMLHttpRequest.prototype.open = function(m, u) {
                            this.__mgUrl = u;
                            return OrigOpen.apply(this, arguments);
                          };
                          XMLHttpRequest.prototype.send = function() {
                            this.addEventListener('load', function() {
                              try {
                                var txt = this.responseText || '';
                                if (txt && txt.length > 40 && txt.length < 600000 &&
                                  (txt.indexOf('play_addr') !== -1 || txt.indexOf('photoUrl') !== -1 ||
                                   txt.indexOf('masterUrl') !== -1 || txt.indexOf('m3u8') !== -1 ||
                                   txt.indexOf('mp4') !== -1 || txt.indexOf('video_url') !== -1)) {
                                  window.MediaGrabBridge && window.MediaGrabBridge.onApiPayload(txt);
                                }
                              } catch(e) {}
                            });
                            return OrigSend.apply(this, arguments);
                          };
                        })();
                    """.trimIndent()

                    val handler = Handler(Looper.getMainLooper())
                    var probeCount = 0
                    val probeRunnable = object : Runnable {
                        override fun run() {
                            if (finished) return
                            buildMediaIfReady()?.let {
                                complete(it)
                                return
                            }
                            probeCount++
                            if (probeCount > 28) {
                                complete(null)
                                return
                            }

                            val js = """
                                (function() {
                                  function firstStr(obj, keys) {
                                    if (!obj || typeof obj !== 'object') return '';
                                    if (Array.isArray(obj)) {
                                      for (var i = 0; i < obj.length; i++) {
                                        var r = firstStr(obj[i], keys);
                                        if (r) return r;
                                      }
                                      return '';
                                    }
                                    for (var k = 0; k < keys.length; k++) {
                                      var v = obj[keys[k]];
                                      if (typeof v === 'string' && v.indexOf('http') === 0) return v;
                                      if (Array.isArray(v) && typeof v[0] === 'string' && v[0].indexOf('http') === 0) return v[0];
                                    }
                                    for (var prop in obj) {
                                      if (Object.prototype.hasOwnProperty.call(obj, prop)) {
                                        var res = firstStr(obj[prop], keys);
                                        if (res) return res;
                                      }
                                    }
                                    return '';
                                  }
                                  try {
                                    var closeBtn = document.querySelector('.dy-account-close, [class*="login-close"], [aria-label="关闭"]');
                                    if (closeBtn) closeBtn.click();
                                    var playBtn = document.querySelector('.xgplayer-start, .play-btn, [class*="play-icon"], button[aria-label*="Play"]');
                                    if (playBtn) playBtn.click();
                                  } catch(e) {}
                                  var v = document.querySelector('video');
                                  if (v && v.paused && v.play) { try { v.muted = true; v.play().catch(function(){}); } catch(e) {} }
                                  var src = v ? (v.currentSrc || v.src || '') : '';
                                  if (!src || src.indexOf('blob:') === 0) {
                                    var s = document.querySelector('video source');
                                    if (s && s.src && s.src.indexOf('http') === 0) src = s.src;
                                  }
                                  if (!src || src.indexOf('blob:') === 0) {
                                    src = firstStr(window._ROUTER_DATA || window.__APOLLO_STATE__ || window.__INITIAL_STATE__ || window.__UNIVERSAL_DATA_FOR_REHYDRATION__ || window.videoInfo || window.pageData || window.INIT_STATE,
                                      ['masterUrl', 'photoUrl', 'srcNoMark', 'mp4Url', 'playAddr', 'url_list']);
                                  }
                                  if (!src && window.__INITIAL_STATE__) {
                                    try {
                                      var txt = JSON.stringify(window.__INITIAL_STATE__);
                                      var m = txt.match(/"originVideoKey"\s*:\s*"([^"]+)"/);
                                      if (m && m[1]) src = 'https://sns-video-bd.xhscdn.com/' + m[1].replace(/^\/+/, '');
                                    } catch(e) {}
                                  }
                                  var poster = v ? (v.poster || '') : '';
                                  var desc = document.querySelector('meta[name="description"], meta[property="og:title"]');
                                  var title = (desc && desc.content) ? desc.content : (document.title || '');
                                  return JSON.stringify({src: src, poster: poster, title: title});
                                })();
                            """.trimIndent()

                            webView.evaluateJavascript(js) { raw ->
                                if (finished) return@evaluateJavascript
                                runCatching {
                                    val unquoted = raw.trim().removeSurrounding("\"")
                                        .replace("\\\"", "\"")
                                        .replace("\\\\", "\\")
                                    val obj = HttpClientFactory.sharedJson.parseToJsonElement(unquoted) as? JsonObject
                                    if (obj != null) {
                                        val src = obj["src"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                        val title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                        val poster = obj["poster"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                        if (!isGenericSiteTitle(title)) {
                                            capturedTitle = title
                                        }
                                        if (poster.startsWith("http")) {
                                            capturedPoster = poster
                                        }
                                        if (src.startsWith("http")) {
                                            maybeAcceptMediaUrl(src)
                                            if (capturedUrl == null) {
                                                capturedUrl = normalizeCdnCandidate(src)
                                            }
                                            buildMediaIfReady()?.let {
                                                complete(it)
                                                return@evaluateJavascript
                                            }
                                        }
                                    }
                                }
                                handler.postDelayed(this, 650L)
                            }
                        }
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            view?.evaluateJavascript(hookJs, null)
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString().orEmpty()
                            if (reqUrl.startsWith("http")) {
                                maybeAcceptMediaUrl(reqUrl)
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(hookJs, null)
                            handler.postDelayed(probeRunnable, 500L)
                        }
                    }

                    webView.loadUrl(targetUrl)
                    handler.postDelayed(probeRunnable, 1400L)
                }
            }
        }
    }

    private fun extractUrlFromApiText(rawText: String, platform: PlatformType): String? {
        val unescaped = rawText.replace("\\/", "/").replace("\\u002F", "/")
        val patterns = listOf(
            Regex(""""play_addr"\s*:\s*\{[^}]*"url_list"\s*:\s*\[\s*"(https?:[^"]+)""""),
            Regex(""""(?:photoUrl|srcNoMark|masterUrl|mp4Url|playUrl|video_url|hd_src|sd_src)"\s*:\s*"(https?:[^"]+)""""),
            Regex("""(https?://[^\s"'<>]*douyinvod\.com[^\s"'<>]+)"""),
            Regex("""(https?://[^\s"'<>]*kwimgs\.com[^\s"'<>]+\.mp4[^\s"'<>]*)"""),
            Regex("""(https?://[^\s"'<>]*xhscdn\.com[^\s"'<>]+\.mp4[^\s"'<>]*)"""),
            Regex("""(https?://[^\s"'<>]+\.(?:mp4|m3u8)(?:\?[^\s"'<>]*)?)""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val found = p.find(unescaped)?.groupValues?.getOrNull(1)
                ?.takeIf { it.startsWith("http") && ".jpg" !in it.lowercase() && ".png" !in it.lowercase() }
            if (found != null) {
                return if (platform == PlatformType.DOUYIN) found.replace("playwm", "play") else found
            }
        }
        return null
    }

    private fun cookieDomainFor(platform: PlatformType): String = when (platform) {
        PlatformType.DOUYIN -> "https://www.douyin.com"
        PlatformType.KUAISHOU -> "https://www.kuaishou.com"
        PlatformType.BILIBILI -> "https://www.bilibili.com"
        PlatformType.XIAOHONGSHU -> "https://www.xiaohongshu.com"
        PlatformType.IQIYI -> "https://www.iqiyi.com"
        PlatformType.YOUKU -> "https://www.youku.com"
        PlatformType.TENCENT_VIDEO -> "https://v.qq.com"
        PlatformType.HONGGUO -> "https://www.novelquickapp.com"
        PlatformType.WECHAT_MP -> "https://mp.weixin.qq.com"
        PlatformType.ACFUN -> "https://www.acfun.cn"
        PlatformType.X_TWITTER -> "https://x.com"
        PlatformType.TIKTOK -> "https://www.tiktok.com"
        PlatformType.YOUTUBE -> "https://www.youtube.com"
        PlatformType.REDDIT -> "https://www.reddit.com"
        PlatformType.VIMEO -> "https://vimeo.com"
        PlatformType.DAILYMOTION -> "https://www.dailymotion.com"
        PlatformType.FACEBOOK -> "https://www.facebook.com"
        PlatformType.THREADS -> "https://www.threads.net"
        PlatformType.PINTEREST -> "https://www.pinterest.com"
        PlatformType.VK -> "https://vk.com"
        PlatformType.OK_RU -> "https://ok.ru"
    }
}
