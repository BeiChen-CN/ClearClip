package com.mediagrab.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Lossless DASH video + audio transmuxing via Jetpack Media3 Transformer (no FFmpeg binary required).
 */
class AndroidMedia3Muxer(private val context: Context) {

    @OptIn(UnstableApi::class)
    suspend fun mergeVideoAndAudio(
        videoFile: File,
        audioFile: File,
        outputFile: File
    ): File = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val videoItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(videoFile)))
                .setRemoveAudio(true)
                .build()
            val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(audioFile)))
                .setRemoveVideo(true)
                .build()

            val composition = Composition.Builder(
                listOf(
                    EditedMediaItemSequence.Builder(listOf(videoItem)).build(),
                    EditedMediaItemSequence.Builder(listOf(audioItem)).build()
                )
            ).build()

            val transformer = Transformer.Builder(context.applicationContext)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (cont.isActive) cont.resume(outputFile)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exception: ExportException
                    ) {
                        if (cont.isActive) cont.resumeWithException(exception)
                    }
                })
                .build()

            cont.invokeOnCancellation {
                transformer.cancel()
            }
            transformer.start(composition, outputFile.absolutePath)
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun remuxSingleStream(
        inputFile: File,
        outputFile: File
    ): File = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val mediaItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(inputFile))).build()
            val transformer = Transformer.Builder(context.applicationContext)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (cont.isActive) cont.resume(outputFile)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exception: ExportException
                    ) {
                        if (cont.isActive) cont.resumeWithException(exception)
                    }
                })
                .build()

            cont.invokeOnCancellation { transformer.cancel() }
            transformer.start(mediaItem, outputFile.absolutePath)
        }
    }
}
