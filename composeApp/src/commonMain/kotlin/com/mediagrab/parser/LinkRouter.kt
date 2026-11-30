package com.mediagrab.parser

import com.mediagrab.model.PlatformType

data class RoutedLink(
    val platform: PlatformType,
    val rawUrl: String
)

object LinkRouter {
    // Only match valid ASCII URL characters so Chinese punctuation/copy ("，复制本条信息") is never swallowed.
    private val urlRegex = Regex("""https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+;=%]+""")

    fun extractFirstUrl(rawText: String): String? =
        urlRegex.find(rawText.trim())?.value?.trimEnd(')', ']', '.', ',', ';', '!')

    fun route(rawText: String): RoutedLink? {
        val url = extractFirstUrl(rawText) ?: return null
        return routeSingleUrl(url)
    }

    fun routeAll(rawText: String): List<RoutedLink> =
        urlRegex.findAll(rawText)
            .map { it.value.trimEnd(')', ']', '.', ',', ';', '!') }
            .distinct()
            .mapNotNull(::routeSingleUrl)
            .toList()

    private fun routeSingleUrl(url: String): RoutedLink? {
        val lower = url.lowercase()
        val platform = when {
            "bilibili.com" in lower || "b23.tv" in lower || "bilibili.tv" in lower -> PlatformType.BILIBILI
            "douyin.com" in lower || "iesdouyin.com" in lower -> PlatformType.DOUYIN
            "kuaishou.com" in lower || "chenzhongtech.com" in lower || "gifshow.com" in lower -> PlatformType.KUAISHOU
            "xiaohongshu.com" in lower || "xhslink.com" in lower || "xhslink.cn" in lower -> PlatformType.XIAOHONGSHU
            "iqiyi.com" in lower || "iq.com" in lower -> PlatformType.IQIYI
            "youku.com" in lower || "soku.com" in lower -> PlatformType.YOUKU
            "v.qq.com" in lower || "qq.com/x/" in lower || "wetv.vip" in lower -> PlatformType.TENCENT_VIDEO
            "novelquickapp.com" in lower || "hongguo" in lower || "fqnovel.com" in lower -> PlatformType.HONGGUO
            "mp.weixin.qq.com" in lower -> PlatformType.WECHAT_MP
            "acfun.cn" in lower -> PlatformType.ACFUN
            "x.com" in lower || "twitter.com" in lower || "fxtwitter.com" in lower || "vxtwitter.com" in lower || "fixupx.com" in lower -> PlatformType.X_TWITTER
            "tiktok.com" in lower -> PlatformType.TIKTOK
            "youtube.com" in lower || "youtu.be" in lower || "youtube-nocookie.com" in lower -> PlatformType.YOUTUBE
            "reddit.com" in lower || "redd.it" in lower -> PlatformType.REDDIT
            "vimeo.com" in lower -> PlatformType.VIMEO
            "dailymotion.com" in lower || "dai.ly" in lower -> PlatformType.DAILYMOTION
            "facebook.com" in lower || "fb.watch" in lower || "fb.com" in lower -> PlatformType.FACEBOOK
            "threads.net" in lower || "threads.com" in lower -> PlatformType.THREADS
            "pinterest." in lower || "pin.it" in lower -> PlatformType.PINTEREST
            "vk.com" in lower || "vkvideo.ru" in lower -> PlatformType.VK
            "ok.ru" in lower -> PlatformType.OK_RU
            else -> return null
        }
        return RoutedLink(platform = platform, rawUrl = url)
    }
}
