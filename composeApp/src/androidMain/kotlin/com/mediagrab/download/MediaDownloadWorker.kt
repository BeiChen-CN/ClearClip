package com.mediagrab.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaExtractor
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.mediagrab.media.AndroidMedia3Muxer
import com.mediagrab.model.DownloadMediaKind
import com.mediagrab.model.DownloadStatus
import com.mediagrab.model.DownloadTask
import com.mediagrab.model.PlatformType
import com.mediagrab.network.HttpClientFactory
import com.mediagrab.storage.AndroidMediaStoreWriter
import com.mediagrab.ui.AppSettings
import com.mediagrab.ui.ArchiveFolderMode
import com.mediagrab.ui.FilenameFormat
import com.mediagrab.ui.NotificationStyleMode
import com.mediagrab.ui.ProxyType
import com.mediagrab.ui.formatFilenameFromTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours

class MediaDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_TASK_ID = "task_id"
        const val EXTRA_OPEN_TAB = "open_tab"
        private const val CHANNEL_ID_PROGRESS = "mediagrab_downloads"
        private const val CHANNEL_ID_FOCUS = "mediagrab_downloads_focus"
        private const val DEFAULT_DOWNLOAD_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        private val sharedHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }
    }

    private fun Request.Builder.applyHeadersWithDefaultUa(headers: Map<String, String>): Request.Builder {
        var hasUa = false
        headers.forEach { (k, v) ->
            if (k.equals("User-Agent", ignoreCase = true) && v.isNotBlank()) hasUa = true
            if (v.isNotBlank()) header(k, v)
        }
        if (!hasUa) {
            header("User-Agent", DEFAULT_DOWNLOAD_UA)
        }
        return this
    }

    private fun loadSettings(): AppSettings {
        val prefs = applicationContext.getSharedPreferences("mediagrab_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("app_settings_json", null) ?: return AppSettings()
        return runCatching {
            HttpClientFactory.sharedJson.decodeFromString(AppSettings.serializer(), raw)
        }.getOrElse { AppSettings() }
    }

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return Result.failure()
        val task = AndroidDownloadTaskStore.getTask(applicationContext, taskId) ?: return Result.failure()
        val settings = loadSettings()

        ensureNotificationChannels()
        val notificationId = taskId.hashCode() and 0x7FFFFFFF
        runCatching {
            setForeground(
                createForegroundInfo(
                    notificationId = notificationId,
                    content = task.title,
                    percent = 0,
                    indeterminate = true,
                    styleMode = settings.notificationStyle
                )
            )
        }

        val outcome = withTimeoutOrNull(2.hours) {
            executeDownload(taskId, notificationId, settings)
        }

        return outcome ?: run {
            AndroidDownloadTaskStore.update(applicationContext, taskId) {
                it.copy(status = DownloadStatus.FAILED, errorMessage = "下载任务超时（超过 2 小时限制）")
            }
            Result.failure()
        }
    }

    private fun buildHttpClient(settings: AppSettings): OkHttpClient {
        val timeout = settings.requestTimeoutSec.coerceIn(5, 60).toLong()
        val builder = sharedHttpClient.newBuilder()
            .connectTimeout(timeout, TimeUnit.SECONDS)
            .readTimeout((timeout * 3).coerceAtLeast(30), TimeUnit.SECONDS)
        if (settings.proxyType != ProxyType.DIRECT && settings.proxyHost.isNotBlank() && settings.proxyPort in 1..65535) {
            val type = if (settings.proxyType == ProxyType.SOCKS) Proxy.Type.SOCKS else Proxy.Type.HTTP
            builder.proxy(Proxy(type, InetSocketAddress(settings.proxyHost.trim(), settings.proxyPort)))
        }
        return builder.build()
    }

    private fun resolveSubFolder(settings: AppSettings, task: DownloadTask): String = when (settings.archiveFolderMode) {
        ArchiveFolderMode.FLAT -> com.mediagrab.ui.AppBrand.STORAGE_FOLDER
        ArchiveFolderMode.BY_PLATFORM -> "${com.mediagrab.ui.AppBrand.STORAGE_FOLDER}/${task.platform.shortTag}"
        ArchiveFolderMode.BY_AUTHOR -> {
            val cleanAuthor = task.author.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().take(24)
            if (cleanAuthor.isBlank()) "${com.mediagrab.ui.AppBrand.STORAGE_FOLDER}/${task.platform.shortTag}" else "${com.mediagrab.ui.AppBrand.STORAGE_FOLDER}/$cleanAuthor"
        }
    }

    private fun resolveDisplayName(
        settings: AppSettings,
        task: DownloadTask
    ): String {
        if (settings.enableCustomFilenameTemplate && settings.customFilenameTemplate.isNotBlank()) {
            return formatFilenameFromTemplate(
                template = settings.customFilenameTemplate,
                platform = task.platform,
                author = task.author,
                title = task.title,
                quality = task.streamLabel,
                mediaId = task.mediaId
            )
        }
        val format = settings.effectiveFilenameFormatFor(task.platform)
        return when (format) {
            FilenameFormat.PLATFORM_TITLE -> "${task.platform.shortTag}_${task.title}"
            FilenameFormat.AUTHOR_TITLE -> "${task.author.ifBlank { task.platform.shortTag }}_${task.title}"
            FilenameFormat.TITLE_ONLY -> task.title
        }
    }

    private suspend fun executeDownload(
        taskId: String,
        notificationId: Int,
        settings: AppSettings
    ): Result {
        val task = AndroidDownloadTaskStore.getTask(applicationContext, taskId) ?: return Result.failure()
        val profile = settings.effectiveProfileFor(task.platform)
        val workDir = File(applicationContext.cacheDir, "downloads/$taskId").apply { mkdirs() }
        val httpClient = buildHttpClient(settings)
        val subFolder = resolveSubFolder(settings, task)
        val displayName = resolveDisplayName(settings, task)
        val writer = AndroidMediaStoreWriter(applicationContext)

        return try {
            when (task.mediaKind) {
                DownloadMediaKind.IMAGE_GALLERY -> {
                    require(task.imageUrls.isNotEmpty()) { "图集列表为空" }
                    AndroidDownloadTaskStore.update(applicationContext, taskId) {
                        it.copy(
                            status = DownloadStatus.DOWNLOADING,
                            errorMessage = null,
                            traceSteps = appendTrace(it.traceSteps, "③ 开始批量下载图集 (${task.imageUrls.size} 张)")
                        )
                    }
                    var firstUri: String? = null
                    val total = task.imageUrls.size
                    task.imageUrls.forEachIndexed { idx, imgUrl ->
                        val imgFile = File(workDir, "img_$idx.bin")
                        val mime = downloadBinaryAsset(httpClient, imgUrl, task.headers, imgFile)
                        val saved = withContext(Dispatchers.IO) {
                            writer.saveImageToGallery(
                                sourceFile = imgFile,
                                displayName = "${displayName}_${idx + 1}",
                                mimeType = mime,
                                subFolder = subFolder,
                                suffix = ""
                            )
                        }
                        if (firstUri == null) firstUri = saved?.toString()
                        val fraction = (idx + 1).toFloat() / total.toFloat()
                        updateProgress(taskId, notificationId, task.title, fraction, settings.notificationStyle)
                    }
                    AndroidDownloadTaskStore.update(applicationContext, taskId) {
                        it.copy(
                            status = DownloadStatus.COMPLETED,
                            progress = 1f,
                            outputUri = firstUri ?: "Pictures/$subFolder",
                            errorMessage = null,
                            traceSteps = appendTrace(it.traceSteps, "✓ 图集保存完成 ($total 张 -> Pictures/$subFolder)")
                        )
                    }
                    postCompletionNotification(notificationId + 1, "${task.title} ($total 张图)", settings)
                    return Result.success()
                }

                DownloadMediaKind.AUDIO_ONLY -> {
                    val audioUrl = task.audioUrl ?: error("缺少音频直链")
                    val audioOut = File(workDir, "audio_only.m4a")
                    AndroidDownloadTaskStore.update(applicationContext, taskId) {
                        it.copy(
                            status = DownloadStatus.DOWNLOADING,
                            errorMessage = null,
                            traceSteps = appendTrace(it.traceSteps, "③ 开始提取独立音频流")
                        )
                    }
                    downloadWithResume(
                        client = httpClient,
                        url = audioUrl,
                        headers = task.headers,
                        destFile = audioOut,
                        speedLimitKbps = settings.speedLimitKbps
                    ) { fraction ->
                        updateProgress(taskId, notificationId, task.title, fraction, settings.notificationStyle)
                    }
                    val savedUri = withContext(Dispatchers.IO) {
                        writer.saveAudioToMusic(audioOut, displayName, subFolder = subFolder)
                    } ?: error("写入系统音乐目录失败")
                    AndroidDownloadTaskStore.update(applicationContext, taskId) {
                        it.copy(
                            status = DownloadStatus.COMPLETED,
                            progress = 1f,
                            outputUri = savedUri.toString(),
                            errorMessage = null,
                            traceSteps = appendTrace(it.traceSteps, "✓ 音频提取完成 -> Music/$subFolder")
                        )
                    }
                    postCompletionNotification(notificationId + 1, "音频 · ${task.title}", settings)
                    return Result.success()
                }

                DownloadMediaKind.VIDEO -> Unit
            }

            val hasAudio = !task.audioUrl.isNullOrBlank() && profile.autoMuxAudio
            val isHlsStream = ".m3u8" in task.videoUrl.lowercase() && !hasAudio
            val videoFile = File(workDir, if (hasAudio) "video.m4s" else "video.mp4")
            val audioFile = File(workDir, "audio.m4s")
            val muxedOutputFile = File(workDir, "output.mp4")

            AndroidDownloadTaskStore.update(applicationContext, taskId) {
                it.copy(
                    status = DownloadStatus.DOWNLOADING,
                    errorMessage = null,
                    traceSteps = appendTrace(
                        it.traceSteps,
                        if (isHlsStream) "③ 检测到 HLS 分片流，正在拉取并合并" else "③ 开始下载视频流 (${task.streamLabel})"
                    )
                )
            }

            val videoWeight = if (hasAudio) 0.72f else 0.95f

            val downloadedIsHls = if (isHlsStream) {
                downloadHlsStreamToFile(
                    client = httpClient,
                    playlistUrl = task.videoUrl,
                    headers = task.headers,
                    workDir = workDir,
                    destFile = videoFile
                ) { fraction ->
                    updateProgress(taskId, notificationId, task.title, (fraction * 0.90f).coerceIn(0f, 0.95f), settings.notificationStyle)
                }
                true
            } else {
                downloadWithResume(
                    client = httpClient,
                    url = task.videoUrl,
                    headers = task.headers,
                    destFile = videoFile,
                    speedLimitKbps = settings.speedLimitKbps
                ) { fraction ->
                    val overall = (fraction * videoWeight).coerceIn(0f, 0.98f)
                    updateProgress(taskId, notificationId, task.title, overall, settings.notificationStyle)
                }
                if (looksLikeM3u8Playlist(videoFile)) {
                    val m3u8Text = videoFile.readText()
                    val tsMerged = File(workDir, "hls_merged.bin")
                    downloadHlsTextToFile(
                        client = httpClient,
                        baseUrl = task.videoUrl,
                        playlistText = m3u8Text,
                        headers = task.headers,
                        workDir = workDir,
                        destFile = tsMerged
                    ) { fraction ->
                        updateProgress(taskId, notificationId, task.title, (0.2f + fraction * 0.72f).coerceIn(0f, 0.95f), settings.notificationStyle)
                    }
                    tsMerged.copyTo(videoFile, overwrite = true)
                    true
                } else {
                    false
                }
            }

            val audioUrl = task.audioUrl
            val finalFile = when {
                hasAudio && !audioUrl.isNullOrBlank() -> {
                    AndroidDownloadTaskStore.update(applicationContext, taskId) {
                        it.copy(traceSteps = appendTrace(it.traceSteps, "④ 开始下载独立音频流"))
                    }
                    downloadWithResume(
                        client = httpClient,
                        url = audioUrl,
                        headers = task.headers,
                        destFile = audioFile,
                        speedLimitKbps = settings.speedLimitKbps
                    ) { fraction ->
                        val overall = (videoWeight + fraction * 0.16f).coerceIn(0f, 0.98f)
                        updateProgress(taskId, notificationId, task.title, overall, settings.notificationStyle)
                    }

                    AndroidDownloadTaskStore.update(applicationContext, taskId) {
                        it.copy(
                            status = DownloadStatus.MUXING,
                            progress = 0.90f,
                            traceSteps = appendTrace(it.traceSteps, "⑤ Media3 音视频混流封装中")
                        )
                    }
                    updateForegroundNotification(
                        notificationId = notificationId,
                        content = "正在混流封装：${task.title}",
                        percent = 92,
                        indeterminate = false,
                        styleMode = settings.notificationStyle,
                        isMuxing = true
                    )

                    AndroidMedia3Muxer(applicationContext).mergeVideoAndAudio(
                        videoFile = videoFile,
                        audioFile = audioFile,
                        outputFile = muxedOutputFile
                    )
                }

                downloadedIsHls || !isStandardMp4Header(videoFile) -> {
                    val remuxed = runCatching {
                        AndroidDownloadTaskStore.update(applicationContext, taskId) {
                            it.copy(
                                status = DownloadStatus.MUXING,
                                progress = 0.92f,
                                traceSteps = appendTrace(it.traceSteps, "⑤ Media3 规范化封装为标准 MP4")
                            )
                        }
                        AndroidMedia3Muxer(applicationContext).remuxSingleStream(
                            inputFile = videoFile,
                            outputFile = muxedOutputFile
                        )
                    }.getOrNull()
                    remuxed ?: videoFile
                }

                else -> videoFile
            }

            validateDownloadedVideoFile(finalFile)

            AndroidDownloadTaskStore.update(applicationContext, taskId) {
                it.copy(traceSteps = appendTrace(it.traceSteps, "⑥ 校验流完成，写入 Movies/$subFolder"))
            }
            val savedUri = withContext(Dispatchers.IO) {
                writer.saveVideoToGallery(
                    sourceFile = finalFile,
                    displayName = displayName,
                    subFolder = subFolder
                )
            } ?: error("写入系统相册失败")

            if (!task.danmakuUrl.isNullOrBlank()) {
                runCatching {
                    val dmFile = File(workDir, "danmaku.xml")
                    downloadBinaryAsset(httpClient, task.danmakuUrl, task.headers, dmFile)
                    withContext(Dispatchers.IO) {
                        writer.saveDanmakuToDownloads(dmFile, displayName, subFolder = subFolder)
                    }
                    AndroidDownloadTaskStore.update(applicationContext, taskId) {
                        it.copy(traceSteps = appendTrace(it.traceSteps, "⑦ 附带保存 B站 XML 弹幕至 Downloads/$subFolder"))
                    }
                }
            }

            if (profile.saveCoverImage && !task.coverUrl.isNullOrBlank()) {
                runCatching {
                    val coverFile = File(workDir, "cover.jpg")
                    val mime = downloadBinaryAsset(httpClient, task.coverUrl, task.headers, coverFile)
                    withContext(Dispatchers.IO) {
                        writer.saveImageToGallery(coverFile, displayName, mime, subFolder = subFolder)
                    }
                    AndroidDownloadTaskStore.update(applicationContext, taskId) {
                        it.copy(traceSteps = appendTrace(it.traceSteps, "⑦ 同步保存封面图片至 Pictures/$subFolder"))
                    }
                }
            }

            AndroidDownloadTaskStore.update(applicationContext, taskId) {
                it.copy(
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    outputUri = savedUri.toString(),
                    errorMessage = null,
                    traceSteps = appendTrace(it.traceSteps, "✓ 下载完成 · Movies/$subFolder")
                )
            }
            postCompletionNotification(notificationId + 1, task.title, settings)
            Result.success()
        } catch (t: Throwable) {
            if (isStopped) {
                AndroidDownloadTaskStore.update(applicationContext, taskId) {
                    it.copy(
                        status = DownloadStatus.CANCELLED,
                        traceSteps = appendTrace(it.traceSteps, "✕ 任务已停止取消")
                    )
                }
                return Result.failure()
            }
            val msg = t.message ?: "下载失败"
            AndroidDownloadTaskStore.update(applicationContext, taskId) {
                it.copy(
                    status = DownloadStatus.FAILED,
                    errorMessage = msg,
                    traceSteps = appendTrace(it.traceSteps, "✕ 执行失败：$msg")
                )
            }
            if (settings.autoRetryFailed && runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.failure()
            }
        } finally {
            AndroidDownloadScheduler.markTaskFinished(taskId)
            val latest = AndroidDownloadTaskStore.getTask(applicationContext, taskId)
            if (latest?.status == DownloadStatus.COMPLETED || latest?.status == DownloadStatus.CANCELLED) {
                workDir.deleteRecursively()
            }
            AndroidDownloadScheduler.dispatchNextQueuedIfSlotAvailable(applicationContext)
        }
    }

    private suspend fun downloadBinaryAsset(
        client: OkHttpClient,
        assetUrl: String,
        headers: Map<String, String>,
        destFile: File
    ): String = withContext(Dispatchers.IO) {
        val reqBuilder = Request.Builder().url(assetUrl).applyHeadersWithDefaultUa(headers)
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) error("资源下载失败 (HTTP ${resp.code})")
            val mime = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                .ifBlank { "image/jpeg" }
            FileOutputStream(destFile).use { out ->
                resp.body.byteStream().copyTo(out)
            }
            mime
        }
    }

    private suspend fun downloadWithResume(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String>,
        destFile: File,
        speedLimitKbps: Int = 0,
        onProgress: suspend (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val existingBytes = if (destFile.exists()) destFile.length() else 0L
        val reqBuilder = Request.Builder().url(url).applyHeadersWithDefaultUa(headers)
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                if (response.code == 416 && existingBytes > 0L) {
                    onProgress(1f)
                    return@withContext
                }
                if (response.code == 403 || response.code == 410) {
                    error("直链已过期或受 CDN 防盗链拦截 (HTTP ${response.code})，请重新解析获取最新直链")
                }
                error("HTTP 下载失败 (${response.code})")
            }

            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if ("text/html" in contentType || "application/json" in contentType || "text/plain" in contentType) {
                error("视频直链返回非视频内容 ($contentType)，请重新解析或登录后重试")
            }

            val body = response.body
            val isPartial = response.code == 206
            val contentLen = body.contentLength()
            val totalBytes = when {
                isPartial && contentLen > 0 -> existingBytes + contentLen
                contentLen > 0 -> contentLen
                else -> -1L
            }

            if (!isPartial && existingBytes > 0L) {
                destFile.delete()
            }

            var downloaded = if (isPartial) existingBytes else 0L
            var lastEmitTime = 0L
            val maxBytesPerSec = if (speedLimitKbps > 0) speedLimitKbps * 1024L / 8L else 0L
            var windowStartMs = System.currentTimeMillis()
            var windowBytes = 0L

            FileOutputStream(destFile, isPartial).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (isStopped) error("任务已取消")
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        if (maxBytesPerSec > 0L) {
                            windowBytes += read
                            val elapsedMs = (System.currentTimeMillis() - windowStartMs).coerceAtLeast(1L)
                            val expectedMs = (windowBytes * 1000L) / maxBytesPerSec
                            if (expectedMs > elapsedMs) {
                                kotlinx.coroutines.delay((expectedMs - elapsedMs).coerceAtMost(250L))
                            }
                            if (elapsedMs >= 1000L) {
                                windowStartMs = System.currentTimeMillis()
                                windowBytes = 0L
                            }
                        }

                        val now = System.currentTimeMillis()
                        if (totalBytes > 0 && now - lastEmitTime >= 250L) {
                            lastEmitTime = now
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }
            onProgress(1f)
        }
    }

    private fun looksLikeM3u8Playlist(file: File): Boolean {
        if (!file.exists() || file.length() == 0L || file.length() > 4 * 1024 * 1024L) return false
        val head = ByteArray(64)
        val n = file.inputStream().use { it.read(head) }
        if (n <= 0) return false
        val prefix = head.take(n).toByteArray().decodeToString().trimStart()
        return prefix.startsWith("#EXTM3U")
    }

    private fun isStandardMp4Header(file: File): Boolean {
        if (!file.exists() || file.length() < 12L) return false
        val head = ByteArray(12)
        val n = file.inputStream().use { it.read(head) }
        if (n < 8) return false
        val box = head.copyOfRange(4, 8).decodeToString()
        return box == "ftyp" || box == "moov" || box == "mdat" || box == "free" || box == "wide"
    }

    private suspend fun downloadHlsStreamToFile(
        client: OkHttpClient,
        playlistUrl: String,
        headers: Map<String, String>,
        workDir: File,
        destFile: File,
        onProgress: suspend (Float) -> Unit
    ) {
        val text = withContext(Dispatchers.IO) {
            val req = Request.Builder().url(playlistUrl).applyHeadersWithDefaultUa(headers).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HLS 索引拉取失败 (HTTP ${resp.code})")
                resp.body.string()
            }
        }
        downloadHlsTextToFile(client, playlistUrl, text, headers, workDir, destFile, onProgress)
    }

    private suspend fun downloadHlsTextToFile(
        client: OkHttpClient,
        baseUrl: String,
        playlistText: String,
        headers: Map<String, String>,
        workDir: File,
        destFile: File,
        onProgress: suspend (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val lines = playlistText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.any { it.startsWith("#EXT-X-KEY") }) {
            val encrypted = lines.any { "#EXT-X-KEY" in it && "METHOD=NONE" !in it }
            if (encrypted) {
                error("该视频启用了加密分片或 DRM 保护，暂不支持直接合并导出")
            }
        }

        // If master playlist lists variant sub-playlists, pick the first variant stream
        val variantPath = lines.dropWhile { !it.startsWith("#EXT-X-STREAM-INF") }
            .drop(1)
            .firstOrNull { !it.startsWith("#") }
        if (variantPath != null) {
            val variantUrl = java.net.URI(baseUrl).resolve(variantPath).toString()
            downloadHlsStreamToFile(client, variantUrl, headers, workDir, destFile, onProgress)
            return@withContext
        }

        val initMapUrl = lines.firstOrNull { it.startsWith("#EXT-X-MAP:") }
            ?.let { Regex("""URI="([^"]+)"""").find(it)?.groupValues?.get(1) }
            ?.let { java.net.URI(baseUrl).resolve(it).toString() }
        val segmentUrls = lines.filter { !it.startsWith("#") }
            .map { java.net.URI(baseUrl).resolve(it).toString() }
        require(segmentUrls.isNotEmpty()) { "HLS 播放列表未包含可下载分片" }

        val allParts = buildList {
            if (initMapUrl != null) add(initMapUrl)
            addAll(segmentUrls)
        }
        if (destFile.exists()) destFile.delete()
        FileOutputStream(destFile, false).use { out ->
            allParts.forEachIndexed { idx, segUrl ->
                if (isStopped) error("任务已取消")
                val req = Request.Builder().url(segUrl).applyHeadersWithDefaultUa(headers).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HLS 分片下载失败 (${resp.code})")
                    resp.body.byteStream().copyTo(out)
                }
                onProgress(((idx + 1).toFloat() / allParts.size.toFloat()).coerceIn(0f, 1f))
            }
            out.flush()
        }
    }

    private fun validateDownloadedVideoFile(file: File) {
        if (!file.exists() || file.length() < 8 * 1024L) {
            error("视频文件过小 (${file.length()} B)，直链可能已过期或受防盗链拦截")
        }
        val head = ByteArray(32)
        val readCount = file.inputStream().use { it.read(head) }
        if (readCount <= 0) error("视频文件为空")
        val asciiPrefix = head.take(readCount).toByteArray().decodeToString().trimStart().lowercase()
        if (asciiPrefix.startsWith("<html") || asciiPrefix.startsWith("<!doc") ||
            asciiPrefix.startsWith("{") || asciiPrefix.startsWith("#extm3u")
        ) {
            error("下载内容为网页、接口报错或未合并索引，而非有效视频流")
        }
        val box = if (readCount >= 8) head.copyOfRange(4, 8).decodeToString() else ""
        val validMagic = box in setOf("ftyp", "moov", "mdat", "free", "wide") ||
            asciiPrefix.startsWith("flv") ||
            (head[0] == 0x1A.toByte() && head[1] == 0x45.toByte()) ||
            head[0] == 0x47.toByte()
        if (!validMagic) {
            error("视频文件头损坏或非兼容容器格式")
        }
        val extractor = MediaExtractor()
        val hasPlayableTrack = try {
            extractor.setDataSource(file.absolutePath)
            extractor.trackCount > 0
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { extractor.release() }
        }
        if (!hasPlayableTrack) {
            error("系统解码器无法识别视频轨道，请重新解析清晰度或更换线路后重试")
        }
    }

    private fun appendTrace(existing: List<String>, step: String): List<String> =
        if (existing.lastOrNull() == step || (step in existing && !step.startsWith("✕") && !step.startsWith("↻"))) {
            existing
        } else {
            existing + step
        }

    private suspend fun updateProgress(
        taskId: String,
        notificationId: Int,
        title: String,
        progress: Float,
        styleMode: NotificationStyleMode
    ) {
        AndroidDownloadTaskStore.update(applicationContext, taskId) {
            it.copy(status = DownloadStatus.DOWNLOADING, progress = progress)
        }
        val percent = (progress * 100f).roundToInt().coerceIn(0, 100)
        updateForegroundNotification(notificationId, "正在下载：$title", percent, indeterminate = false, styleMode = styleMode)
    }

    private suspend fun updateForegroundNotification(
        notificationId: Int,
        content: String,
        percent: Int,
        indeterminate: Boolean,
        styleMode: NotificationStyleMode,
        isMuxing: Boolean = false
    ) {
        runCatching {
            setForeground(
                createForegroundInfo(
                    notificationId = notificationId,
                    content = content,
                    percent = percent,
                    indeterminate = indeterminate,
                    styleMode = styleMode,
                    isMuxing = isMuxing
                )
            )
        }
    }

    private fun buildOpenDownloadsIntent(requestCode: Int): PendingIntent? {
        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
            ?.apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TAB, 1)
            } ?: return null

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(applicationContext, requestCode, launchIntent, flags)
    }

    private fun createForegroundInfo(
        notificationId: Int,
        content: String,
        percent: Int,
        indeterminate: Boolean,
        styleMode: NotificationStyleMode,
        isMuxing: Boolean = false
    ): ForegroundInfo {
        val channelId = if (styleMode == NotificationStyleMode.FOCUS) CHANNEL_ID_FOCUS else CHANNEL_ID_PROGRESS
        val openDownloads = buildOpenDownloadsIntent(notificationId)

        val notification = if (Build.VERSION.SDK_INT >= 36 && styleMode == NotificationStyleMode.FOCUS) {
            buildAndroid16LiveUpdateNotification(
                channelId = channelId,
                content = content,
                percent = percent,
                indeterminate = indeterminate,
                isMuxing = isMuxing,
                openDownloads = openDownloads
            ) ?: buildCompatNotification(channelId, content, percent, indeterminate, styleMode, openDownloads)
        } else {
            buildCompatNotification(channelId, content, percent, indeterminate, styleMode, openDownloads)
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun buildAndroid16LiveUpdateNotification(
        channelId: String,
        content: String,
        percent: Int,
        indeterminate: Boolean,
        isMuxing: Boolean,
        openDownloads: PendingIntent?
    ): Notification? = runCatching {
        if (Build.VERSION.SDK_INT < 36) return null
        val progressStyle = Notification.ProgressStyle()
            .addProgressSegment(Notification.ProgressStyle.Segment(85).setColor(0xFF2B6CB0.toInt()))
            .addProgressSegment(Notification.ProgressStyle.Segment(15).setColor(0xFF2F855A.toInt()))
            .addProgressPoint(Notification.ProgressStyle.Point(85).setColor(0xFF2F855A.toInt()))
            .setStyledByProgress(true)
            .setProgressIndeterminate(indeterminate)
            .setProgress(percent.coerceIn(0, 100))

        val statusBadge = when {
            indeterminate -> "准备中"
            isMuxing -> "混流 $percent%"
            else -> "$percent%"
        }

        val builder = Notification.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("MediaGrab · 实时任务")
            .setContentText(content)
            .setSubText(statusBadge)
            .setOngoing(percent < 100)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setRequestPromotedOngoing(true)
            .setShortCriticalText(statusBadge)
            .setStyle(progressStyle)

        if (openDownloads != null) {
            builder.setContentIntent(openDownloads)
            builder.addAction(
                Notification.Action.Builder(null, "查看下载", openDownloads).build()
            )
        }
        builder.build()
    }.getOrNull()

    private fun buildCompatNotification(
        channelId: String,
        content: String,
        percent: Int,
        indeterminate: Boolean,
        styleMode: NotificationStyleMode,
        openDownloads: PendingIntent?
    ): Notification {
        val builder = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(if (styleMode == NotificationStyleMode.FOCUS) "MediaGrab · 实时下载" else "MediaGrab 下载任务")
            .setContentText(content)
            .setOngoing(percent < 100)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, indeterminate)
            .setSilent(styleMode == NotificationStyleMode.SILENT)

        if (styleMode == NotificationStyleMode.FOCUS) {
            builder.setSubText(if (indeterminate) "准备中" else "$percent%")
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
            if (openDownloads != null) {
                builder.addAction(0, "查看下载", openDownloads)
            }
        }
        if (openDownloads != null) {
            builder.setContentIntent(openDownloads)
        }
        return builder.build()
    }

    private fun postCompletionNotification(
        notificationId: Int,
        title: String,
        settings: AppSettings
    ) {
        val styleMode = settings.notificationStyle
        val channelId = if (styleMode == NotificationStyleMode.FOCUS) CHANNEL_ID_FOCUS else CHANNEL_ID_PROGRESS
        val openDownloads = buildOpenDownloadsIntent(notificationId)

        val builder = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("下载完成 · 已存入系统相册")
            .setContentText(title)
            .setAutoCancel(true)
            .setSilent(styleMode == NotificationStyleMode.SILENT)

        if (styleMode == NotificationStyleMode.FOCUS) {
            builder.setSubText("Movies/MediaGrab")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
            if (openDownloads != null) {
                builder.addAction(0, "查看队列", openDownloads)
            }
        }
        if (openDownloads != null) {
            builder.setContentIntent(openDownloads)
        }
        if (settings.autoClearNotificationMinutes > 0) {
            builder.setTimeoutAfter(settings.autoClearNotificationMinutes * 60_000L)
        }

        runCatching {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(notificationId, builder.build())
        }
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID_PROGRESS) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID_PROGRESS,
                        "视频下载进度",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
            if (manager.getNotificationChannel(CHANNEL_ID_FOCUS) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID_FOCUS,
                        "焦点下载与完成提示",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        setSound(null, null)
                        enableVibration(false)
                    }
                )
            }
        }
    }
}
