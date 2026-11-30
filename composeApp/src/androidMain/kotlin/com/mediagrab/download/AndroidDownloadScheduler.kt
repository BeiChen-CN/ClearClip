package com.mediagrab.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mediagrab.model.DownloadMediaKind
import com.mediagrab.model.DownloadStatus
import com.mediagrab.model.DownloadTask
import com.mediagrab.model.ParsedMedia
import com.mediagrab.model.PlatformType
import com.mediagrab.model.VideoStreamOption
import com.mediagrab.network.HttpClientFactory
import com.mediagrab.ui.AppSettings
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.UUID

class AndroidDownloadScheduler(context: Context) : DownloadScheduler {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)

    override val tasks: StateFlow<List<DownloadTask>> = AndroidDownloadTaskStore.tasks(appContext)

    override fun enqueue(media: ParsedMedia, stream: VideoStreamOption, includeDanmaku: Boolean): DownloadTask {
        val taskId = "dl_${UUID.randomUUID().toString().take(8)}"
        val task = DownloadTask(
            id = taskId,
            platform = media.platform,
            mediaId = media.mediaId,
            title = media.title,
            author = media.author,
            coverUrl = media.coverUrl,
            streamLabel = stream.label,
            videoUrl = stream.videoUrl,
            audioUrl = stream.audioUrl,
            headers = stream.headers,
            progress = 0f,
            status = DownloadStatus.QUEUED,
            createdAtEpochMs = System.currentTimeMillis(),
            traceSteps = listOf("① 已加入队列 (${stream.label})"),
            mediaKind = DownloadMediaKind.VIDEO,
            danmakuUrl = if (includeDanmaku) media.danmakuUrl else null
        )
        AndroidDownloadTaskStore.upsert(appContext, task)
        dispatchNextQueuedIfSlotAvailable(appContext)
        return task
    }

    override fun enqueueImageGallery(media: ParsedMedia): DownloadTask {
        val taskId = "img_${UUID.randomUUID().toString().take(8)}"
        val headers = media.streams.firstOrNull()?.headers
            ?: media.livePhotos.firstOrNull()?.headers
            ?: media.audioTrack?.headers
            ?: emptyMap()
        val task = DownloadTask(
            id = taskId,
            platform = media.platform,
            mediaId = media.mediaId,
            title = media.title,
            author = media.author,
            coverUrl = media.coverUrl ?: media.imageUrls.firstOrNull(),
            streamLabel = "图集 ${media.imageUrls.size} 张",
            headers = headers,
            progress = 0f,
            status = DownloadStatus.QUEUED,
            createdAtEpochMs = System.currentTimeMillis(),
            traceSteps = listOf("① 已加入图集队列 (共 ${media.imageUrls.size} 张)"),
            mediaKind = DownloadMediaKind.IMAGE_GALLERY,
            imageUrls = media.imageUrls
        )
        AndroidDownloadTaskStore.upsert(appContext, task)
        dispatchNextQueuedIfSlotAvailable(appContext)
        return task
    }

    override fun enqueueAudioOnly(media: ParsedMedia): DownloadTask {
        val track = requireNotNull(media.audioTrack) { "当前作品不包含可提取音频" }
        val taskId = "aud_${UUID.randomUUID().toString().take(8)}"
        val task = DownloadTask(
            id = taskId,
            platform = media.platform,
            mediaId = media.mediaId,
            title = media.title,
            author = media.author,
            coverUrl = media.coverUrl,
            streamLabel = "纯音频 · ${track.label}",
            audioUrl = track.audioUrl,
            headers = track.headers,
            progress = 0f,
            status = DownloadStatus.QUEUED,
            createdAtEpochMs = System.currentTimeMillis(),
            traceSteps = listOf("① 已加入纯音频提取队列 (${track.label})"),
            mediaKind = DownloadMediaKind.AUDIO_ONLY
        )
        AndroidDownloadTaskStore.upsert(appContext, task)
        dispatchNextQueuedIfSlotAvailable(appContext)
        return task
    }

    override fun hasCompletedTask(platform: PlatformType, mediaId: String, kind: DownloadMediaKind): Boolean =
        tasks.value.any {
            it.platform == platform &&
                it.mediaId == mediaId &&
                it.mediaKind == kind &&
                it.status == DownloadStatus.COMPLETED
        }

    override fun retry(taskId: String) {
        synchronized(dispatchLock) {
            dispatchedTaskIds.remove(taskId)
        }
        AndroidDownloadTaskStore.update(appContext, taskId) {
            it.copy(
                status = DownloadStatus.QUEUED,
                progress = 0f,
                errorMessage = null,
                traceSteps = it.traceSteps + "↻ 手动重试，重新入队等待槽位"
            )
        }
        dispatchNextQueuedIfSlotAvailable(appContext)
    }

    override fun retryFailed() {
        val failedIds = tasks.value.filter { it.status == DownloadStatus.FAILED }.map { it.id }
        if (failedIds.isEmpty()) return
        synchronized(dispatchLock) {
            dispatchedTaskIds.removeAll(failedIds.toSet())
        }
        failedIds.forEach { taskId ->
            AndroidDownloadTaskStore.update(appContext, taskId) {
                it.copy(
                    status = DownloadStatus.QUEUED,
                    progress = 0f,
                    errorMessage = null,
                    traceSteps = it.traceSteps + "↻ 批量重试失败任务"
                )
            }
        }
        dispatchNextQueuedIfSlotAvailable(appContext)
    }

    override fun cancel(taskId: String) {
        workManager.cancelUniqueWork(uniqueWorkName(taskId))
        synchronized(dispatchLock) {
            dispatchedTaskIds.remove(taskId)
        }
        AndroidDownloadTaskStore.update(appContext, taskId) {
            it.copy(
                status = DownloadStatus.CANCELLED,
                traceSteps = it.traceSteps + "✕ 用户手动取消"
            )
        }
        File(appContext.cacheDir, "downloads/$taskId").deleteRecursively()
        dispatchNextQueuedIfSlotAvailable(appContext)
    }

    override fun cancelAllActive() {
        val activeIds = tasks.value.filter {
            it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.MUXING
        }.map { it.id }
        activeIds.forEach { taskId ->
            workManager.cancelUniqueWork(uniqueWorkName(taskId))
            synchronized(dispatchLock) {
                dispatchedTaskIds.remove(taskId)
            }
            AndroidDownloadTaskStore.update(appContext, taskId) {
                it.copy(
                    status = DownloadStatus.CANCELLED,
                    traceSteps = it.traceSteps + "✕ 批量取消进行中/排队任务"
                )
            }
            File(appContext.cacheDir, "downloads/$taskId").deleteRecursively()
        }
    }

    override fun clearFinished() {
        AndroidDownloadTaskStore.removeFinished(appContext)
    }

    companion object {
        private val dispatchLock = Any()
        private val dispatchedTaskIds = mutableSetOf<String>()

        private fun uniqueWorkName(taskId: String) = "mediagrab_$taskId"

        fun markTaskFinished(taskId: String) {
            synchronized(dispatchLock) {
                dispatchedTaskIds.remove(taskId)
            }
        }

        fun dispatchNextQueuedIfSlotAvailable(context: Context) {
            val appContext = context.applicationContext
            val settings = runCatching {
                val prefs = appContext.getSharedPreferences("mediagrab_prefs", Context.MODE_PRIVATE)
                val raw = prefs.getString("app_settings_json", null) ?: return@runCatching AppSettings()
                HttpClientFactory.sharedJson.decodeFromString(AppSettings.serializer(), raw)
            }.getOrDefault(AppSettings())

            val maxConcurrent = settings.maxConcurrentDownloads.coerceIn(1, 4)
            val wifiOnly = settings.wifiOnlyDownload
            val workManager = WorkManager.getInstance(appContext)

            synchronized(dispatchLock) {
                val currentTasks = AndroidDownloadTaskStore.tasks(appContext).value
                val liveTaskIds = currentTasks.associateBy { it.id }
                dispatchedTaskIds.retainAll { id ->
                    val st = liveTaskIds[id]?.status
                    st == DownloadStatus.QUEUED || st == DownloadStatus.DOWNLOADING || st == DownloadStatus.MUXING
                }

                val activeCount = currentTasks.count { task ->
                    task.status == DownloadStatus.DOWNLOADING ||
                        task.status == DownloadStatus.MUXING ||
                        (task.status == DownloadStatus.QUEUED && task.id in dispatchedTaskIds)
                }

                val availableSlots = (maxConcurrent - activeCount).coerceAtLeast(0)
                if (availableSlots <= 0) return

                val toStart = currentTasks
                    .filter { it.status == DownloadStatus.QUEUED && it.id !in dispatchedTaskIds }
                    .sortedBy { it.createdAtEpochMs }
                    .take(availableSlots)

                toStart.forEachIndexed { idx, task ->
                    dispatchedTaskIds.add(task.id)
                    val slotOrder = activeCount + idx + 1
                    AndroidDownloadTaskStore.update(appContext, task.id) {
                        it.copy(traceSteps = it.traceSteps + "② 获得并发槽位 ($slotOrder/$maxConcurrent)，准备调度下载")
                    }
                    val request = OneTimeWorkRequestBuilder<MediaDownloadWorker>()
                        .setInputData(workDataOf(MediaDownloadWorker.KEY_TASK_ID to task.id))
                        .setConstraints(
                            Constraints.Builder()
                                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                                .build()
                        )
                        .build()
                    workManager.enqueueUniqueWork(
                        uniqueWorkName(task.id),
                        ExistingWorkPolicy.REPLACE,
                        request
                    )
                }
            }
        }
    }
}
