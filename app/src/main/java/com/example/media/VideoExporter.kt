package com.example.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.ExportConfig
import com.example.model.FilterPreset
import com.example.model.MediaClipType
import com.example.model.VideoClip
import com.example.model.VideoProject
import java.io.File
import java.io.FileInputStream

sealed class ExportState {
    data object Idle : ExportState()
    data class Running(val progressPercent: Int, val savingToGallery: Boolean = false) : ExportState()
    data class Success(val outputUri: Uri, val displayPath: String, val fileSizeBytes: Long) : ExportState()
    data class Error(val message: String) : ExportState()
    data object Cancelled : ExportState()
}

@UnstableApi
class VideoExporter(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null
    private var tempOutputFile: File? = null

    fun startExport(
        project: VideoProject,
        config: ExportConfig,
        onStateChanged: (ExportState) -> Unit,
    ) {
        cancel()

        if (project.videoClips.isEmpty()) {
            onStateChanged(ExportState.Error("Timeline is empty"))
            return
        }

        mainHandler.post {
            try {
                val safeTitle = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
                    .ifBlank { "Editex" }
                val outFile = File(context.cacheDir, "${safeTitle}_${System.currentTimeMillis()}.mp4")
                tempOutputFile = outFile

                val editedItems = project.videoClips.map { clip -> buildEditedMediaItem(clip, config) }
                val videoSequence = EditedMediaItemSequence.Builder(editedItems).build()
                val compositionBuilder = Composition.Builder(listOf(videoSequence))

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, result: ExportResult) {
                            stopProgressPolling()
                            onStateChanged(ExportState.Running(progressPercent = 98, savingToGallery = true))
                            val saved = saveToMediaStore(outFile, "${safeTitle}.mp4")
                            if (saved != null) {
                                val size = outFile.length()
                                outFile.delete()
                                onStateChanged(
                                    ExportState.Success(
                                        outputUri = saved.first,
                                        displayPath = saved.second,
                                        fileSizeBytes = size,
                                    ),
                                )
                            } else {
                                onStateChanged(
                                    ExportState.Success(
                                        outputUri = Uri.fromFile(outFile),
                                        displayPath = outFile.absolutePath,
                                        fileSizeBytes = outFile.length(),
                                    ),
                                )
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            result: ExportResult,
                            exception: ExportException,
                        ) {
                            stopProgressPolling()
                            outFile.delete()
                            onStateChanged(
                                ExportState.Error(exception.localizedMessage ?: exception.errorCodeName),
                            )
                        }
                    })
                    .build()

                activeTransformer = transformer
                onStateChanged(ExportState.Running(progressPercent = 2))
                transformer.start(compositionBuilder.build(), outFile.absolutePath)
                startProgressPolling(transformer, onStateChanged)
            } catch (e: Exception) {
                stopProgressPolling()
                onStateChanged(ExportState.Error(e.localizedMessage ?: "Export error"))
            }
        }
    }

    private fun buildEditedMediaItem(clip: VideoClip, config: ExportConfig): EditedMediaItem {
        val uri = when (clip.mediaType) {
            MediaClipType.DEMO_ASSET -> {
                val resId = MediaUtils.resolveDemoDrawable(clip.demoResName)
                Uri.parse("android.resource://${context.packageName}/$resId")
            }
            MediaClipType.VIDEO, MediaClipType.IMAGE -> Uri.parse(clip.sourceUri)
        }

        val mediaItemBuilder = MediaItem.Builder().setUri(uri)
        if (clip.mediaType == MediaClipType.VIDEO) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L))
                    .build(),
            )
        } else {
            mediaItemBuilder.setImageDurationMs(clip.timelineDurationMs.coerceAtLeast(500L))
        }

        val videoEffects = mutableListOf<Effect>()

        // Rotation & Flip
        val rot = ((clip.rotationDegrees % 360) + 360) % 360
        if (rot != 0 || clip.isFlippedH) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(rot.toFloat())
                    .setScale(if (clip.isFlippedH) -1f else 1f, 1f)
                    .build(),
            )
        }

        // Filter preset effects
        when (clip.filterPreset) {
            FilterPreset.NOIR -> videoEffects.add(RgbFilter.createGrayscaleFilter())
            FilterPreset.VIVID -> {
                videoEffects.add(HslAdjustment.Builder().adjustSaturation(28f).build())
                videoEffects.add(Contrast(0.12f))
            }
            FilterPreset.CINEMA -> {
                videoEffects.add(Contrast(0.14f))
                videoEffects.add(HslAdjustment.Builder().adjustSaturation(-10f).build())
            }
            FilterPreset.WARM -> {
                videoEffects.add(HslAdjustment.Builder().adjustHue(-8f).adjustSaturation(12f).build())
            }
            FilterPreset.COOL -> {
                videoEffects.add(HslAdjustment.Builder().adjustHue(12f).adjustSaturation(8f).build())
            }
            FilterPreset.VINTAGE -> {
                videoEffects.add(HslAdjustment.Builder().adjustSaturation(-32f).build())
                videoEffects.add(Contrast(-0.08f))
            }
            FilterPreset.CYBER -> {
                videoEffects.add(HslAdjustment.Builder().adjustSaturation(38f).adjustHue(10f).build())
                videoEffects.add(Contrast(0.18f))
            }
            FilterPreset.NONE -> Unit
        }

        // Fine contrast / saturation adjustments
        val contrastAdj = (clip.adjustments.contrast - 1f).coerceIn(-0.6f, 0.8f)
        if (kotlin.math.abs(contrastAdj) > 0.03f) {
            videoEffects.add(Contrast(contrastAdj))
        }
        val satAdj = ((clip.adjustments.saturation - 1f) * 80f).coerceIn(-100f, 100f)
        if (kotlin.math.abs(satAdj) > 3f) {
            videoEffects.add(HslAdjustment.Builder().adjustSaturation(satAdj).build())
        }

        return EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(clip.isMuted || clip.mediaType != MediaClipType.VIDEO)
            .setFrameRate(config.fps)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()
    }

    private fun startProgressPolling(
        transformer: Transformer,
        onStateChanged: (ExportState) -> Unit,
    ) {
        val progressHolder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onStateChanged(ExportState.Running(progressPercent = progressHolder.progress.coerceIn(1, 97)))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 220L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.postDelayed(runnable, 220L)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun saveToMediaStore(sourceFile: File, fileName: String): Pair<Uri, String>? {
        return try {
            val relativePath = "${Environment.DIRECTORY_MOVIES}/Editex"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { outStream ->
                FileInputStream(sourceFile).use { inStream ->
                    inStream.copyTo(outStream)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, complete, null, null)
            }
            uri to "$relativePath/$fileName"
        } catch (_: Exception) {
            null
        }
    }

    fun cancel() {
        stopProgressPolling()
        mainHandler.post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
            tempOutputFile?.delete()
            tempOutputFile = null
        }
    }
}
