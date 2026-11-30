package com.mediagrab.download

import com.mediagrab.model.DownloadMediaKind
import com.mediagrab.model.DownloadStatus
import com.mediagrab.model.DownloadTask
import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformType
import com.mediagrab.model.VideoStreamOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

interface DownloadScheduler {
    val tasks: StateFlow<List<DownloadTask>>
    fun enqueue(media: ParsedMedia, stream: VideoStreamOption, includeDanmaku: Boolean = false): DownloadTask
    fun enqueueImageGallery(media: ParsedMedia): DownloadTask
    fun enqueueAudioOnly(media: ParsedMedia): DownloadTask
    fun hasCompletedTask(platform: PlatformType, mediaId: String, kind: DownloadMediaKind = DownloadMediaKind.VIDEO): Boolean
    fun retry(taskId: String)
    fun retryFailed()
    fun cancel(taskId: String)
    fun cancelAllActive()
    fun clearFinished()
}

class InMemoryDownloadScheduler : DownloadScheduler {
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    override val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    override fun enqueue(media: ParsedMedia, stream: VideoStreamOption, includeDanmaku: Boolean): DownloadTask {
        val id = "task_${media.platform.name}_${media.mediaId}_${Random.nextInt(1000, 9999)}"
        val task = DownloadTask(
            id = id,
            platform = media.platform,
            mediaId = media.mediaId,
            title = media.title,
            author = media.author,
            coverUrl = media.coverUrl,
            streamLabel = stream.label,
            videoUrl = stream.videoUrl,
            audioUrl = stream.audioUrl,
            headers = stream.headers,
            status = DownloadStatus.QUEUED,
            traceSteps = listOf("① 已加入队列 (${stream.label})"),
            mediaKind = DownloadMediaKind.VIDEO,
            danmakuUrl = if (includeDanmaku) media.danmakuUrl else null
        )
        _tasks.value = listOf(task) + _tasks.value
        return task
    }

    override fun enqueueImageGallery(media: ParsedMedia): DownloadTask {
        val id = "img_${media.platform.name}_${media.mediaId}_${Random.nextInt(1000, 9999)}"
        val headers = media.streams.firstOrNull()?.headers
            ?: media.livePhotos.firstOrNull()?.headers
            ?: media.audioTrack?.headers
            ?: emptyMap()
        val task = DownloadTask(
            id = id,
            platform = media.platform,
            mediaId = media.mediaId,
            title = media.title,
            author = media.author,
            coverUrl = media.coverUrl ?: media.imageUrls.firstOrNull(),
            streamLabel = "图集 ${media.imageUrls.size} 张",
            headers = headers,
            status = DownloadStatus.QUEUED,
            traceSteps = listOf("① 已加入图集队列 (共 ${media.imageUrls.size} 张)"),
            mediaKind = DownloadMediaKind.IMAGE_GALLERY,
            imageUrls = media.imageUrls
        )
        _tasks.value = listOf(task) + _tasks.value
        return task
    }

    override fun enqueueAudioOnly(media: ParsedMedia): DownloadTask {
        val track = requireNotNull(media.audioTrack) { "当前作品不包含可提取音频" }
        val id = "aud_${media.platform.name}_${media.mediaId}_${Random.nextInt(1000, 9999)}"
        val task = DownloadTask(
            id = id,
            platform = media.platform,
            mediaId = media.mediaId,
            title = media.title,
            author = media.author,
            coverUrl = media.coverUrl,
            streamLabel = "纯音频 · ${track.label}",
            audioUrl = track.audioUrl,
            headers = track.headers,
            status = DownloadStatus.QUEUED,
            traceSteps = listOf("① 已加入纯音频提取队列 (${track.label})"),
            mediaKind = DownloadMediaKind.AUDIO_ONLY
        )
        _tasks.value = listOf(task) + _tasks.value
        return task
    }

    override fun hasCompletedTask(platform: PlatformType, mediaId: String, kind: DownloadMediaKind): Boolean =
        _tasks.value.any {
            it.platform == platform &&
                it.mediaId == mediaId &&
                it.mediaKind == kind &&
                it.status == DownloadStatus.COMPLETED
        }

    override fun retry(taskId: String) {
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) {
                it.copy(
                    status = DownloadStatus.QUEUED,
                    progress = 0f,
                    errorMessage = null,
                    traceSteps = it.traceSteps + "↻ 手动重试，重新入队"
                )
            } else it
        }
    }

    override fun retryFailed() {
        _tasks.value = _tasks.value.map {
            if (it.status == DownloadStatus.FAILED) {
                it.copy(
                    status = DownloadStatus.QUEUED,
                    progress = 0f,
                    errorMessage = null,
                    traceSteps = it.traceSteps + "↻ 批量重试失败任务"
                )
            } else it
        }
    }

    override fun cancel(taskId: String) {
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) {
                it.copy(
                    status = DownloadStatus.CANCELLED,
                    traceSteps = it.traceSteps + "✕ 用户取消任务"
                )
            } else it
        }
    }

    override fun cancelAllActive() {
        _tasks.value = _tasks.value.map {
            if (it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.MUXING)) {
                it.copy(
                    status = DownloadStatus.CANCELLED,
                    traceSteps = it.traceSteps + "✕ 批量取消进行中/排队任务"
                )
            } else it
        }
    }

    override fun clearFinished() {
        _tasks.value = _tasks.value.filterNot {
            it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.CANCELLED
        }
    }
}
