package com.mediagrab.model

import kotlinx.serialization.Serializable

@Serializable
enum class PlatformType(
    val displayName: String,
    val shortTag: String,
    val supportsPrimaryAuth: Boolean = false,
    val supportsAccountLogin: Boolean = false,
    val isOverseas: Boolean = false
) {
    BILIBILI("Bilibili", "B站", supportsPrimaryAuth = true, supportsAccountLogin = true),
    DOUYIN("抖音", "抖音", supportsPrimaryAuth = true, supportsAccountLogin = true),
    KUAISHOU("快手", "快手", supportsPrimaryAuth = true, supportsAccountLogin = true),
    XIAOHONGSHU("小红书", "小红书", supportsPrimaryAuth = true, supportsAccountLogin = true),
    IQIYI("爱奇艺", "爱奇艺", supportsAccountLogin = true),
    YOUKU("优酷", "优酷", supportsAccountLogin = true),
    TENCENT_VIDEO("腾讯视频", "腾讯", supportsAccountLogin = true),
    HONGGUO("红果短剧", "红果", supportsAccountLogin = true),
    WECHAT_MP("微信公众号", "公众号"),
    ACFUN("AcFun", "A站"),
    X_TWITTER("X (Twitter)", "X", isOverseas = true),
    TIKTOK("TikTok", "TikTok", isOverseas = true),
    YOUTUBE("YouTube", "YouTube", isOverseas = true),
    REDDIT("Reddit", "Reddit", isOverseas = true),
    VIMEO("Vimeo", "Vimeo", isOverseas = true),
    DAILYMOTION("Dailymotion", "DM", isOverseas = true),
    FACEBOOK("Facebook", "FB", isOverseas = true),
    THREADS("Threads", "Threads", isOverseas = true),
    PINTEREST("Pinterest", "Pin", isOverseas = true),
    VK("VK Video", "VK", isOverseas = true),
    OK_RU("OK.ru", "OK.ru", isOverseas = true)
}

@Serializable
enum class StreamDeliveryKind(val badgeLabel: String) {
    DIRECT_MP4("MP4 直链"),
    DASH_MUX("音画分离·自动混流"),
    HLS_STREAM("HLS 分片流"),
    VIDEO_ONLY("仅视频轨"),
    AUDIO_ONLY("仅音频轨")
}

@Serializable
enum class WatermarkStatus(val badgeLabel: String) {
    NO_WATERMARK("无水印"),
    SOURCE_WATERMARK("含来源水印"),
    UNKNOWN("来源原流")
}

@Serializable
data class PlatformSession(
    val platform: PlatformType,
    val cookies: Map<String, String>,
    val accountName: String? = null,
    val accountId: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val isValid: Boolean = true
) {
    val cookieHeader: String
        get() = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
}

@Serializable
data class VideoStreamOption(
    val id: String,
    val label: String,
    val videoUrl: String,
    val audioUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val width: Int = 0,
    val height: Int = 0,
    val deliveryKind: StreamDeliveryKind? = null,
    val codec: String = "",
    val watermarkStatus: WatermarkStatus = WatermarkStatus.NO_WATERMARK
) {
    val requiresMuxing: Boolean get() = !audioUrl.isNullOrBlank()

    val effectiveDeliveryKind: StreamDeliveryKind
        get() = deliveryKind ?: when {
            requiresMuxing -> StreamDeliveryKind.DASH_MUX
            ".m3u8" in videoUrl.lowercase() -> StreamDeliveryKind.HLS_STREAM
            else -> StreamDeliveryKind.DIRECT_MP4
        }

    val effectiveCodecTag: String
        get() {
            if (codec.isNotBlank()) return codec
            val raw = "$id $label".lowercase()
            return when {
                "hevc" in raw || "h265" in raw || "hev1" in raw -> "HEVC"
                "av1" in raw || "av01" in raw -> "AV1"
                "vp9" in raw -> "VP9"
                "avc" in raw || "h264" in raw -> "H264"
                effectiveDeliveryKind == StreamDeliveryKind.HLS_STREAM -> "HLS"
                else -> "MP4"
            }
        }
}

@Serializable
data class LivePhotoItem(
    val imageUrl: String,
    val videoUrl: String,
    val headers: Map<String, String> = emptyMap()
)

@Serializable
data class AudioTrackOption(
    val label: String,
    val audioUrl: String,
    val headers: Map<String, String> = emptyMap()
)

@Serializable
data class MediaEpisode(
    val index: Int,
    val title: String,
    val cid: Long = 0L,
    val url: String
)

@Serializable
enum class DownloadMediaKind {
    VIDEO,
    IMAGE_GALLERY,
    AUDIO_ONLY
}

@Serializable
data class ParsedMedia(
    val platform: PlatformType,
    val mediaId: String,
    val title: String,
    val author: String = "",
    val coverUrl: String? = null,
    val streams: List<VideoStreamOption> = emptyList(),
    val imageUrls: List<String> = emptyList(),
    val livePhotos: List<LivePhotoItem> = emptyList(),
    val audioTrack: AudioTrackOption? = null,
    val episodes: List<MediaEpisode> = emptyList(),
    val danmakuUrl: String? = null,
    val sourceNote: String? = null
) {
    val hasImages: Boolean get() = imageUrls.isNotEmpty()
    val hasLivePhotos: Boolean get() = livePhotos.isNotEmpty()
    val hasAudioOnly: Boolean get() = audioTrack != null && audioTrack.audioUrl.isNotBlank()
    val hasEpisodes: Boolean get() = episodes.size > 1
}

@Serializable
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    MUXING,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Serializable
data class DownloadTask(
    val id: String,
    val platform: PlatformType,
    val mediaId: String = "",
    val title: String,
    val author: String = "",
    val coverUrl: String? = null,
    val streamLabel: String = "",
    val videoUrl: String = "",
    val audioUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val progress: Float = 0f,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val outputUri: String? = null,
    val errorMessage: String? = null,
    val createdAtEpochMs: Long = 0L,
    val traceSteps: List<String> = emptyList(),
    val mediaKind: DownloadMediaKind = DownloadMediaKind.VIDEO,
    val imageUrls: List<String> = emptyList(),
    val danmakuUrl: String? = null
)
