package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ColorMatrix
import com.example.R
import com.example.i18n.AppStrings
import com.example.model.ColorAdjustments
import com.example.model.FilterPreset
import com.example.model.MediaClipType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object MediaUtils {

    fun formatTimecode(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val tenths = (safe % 1000L) / 100L
        return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }

    fun formatShortDuration(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun formatRelativeTime(timestampMs: Long, strings: AppStrings): String {
        val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
        val mins = (diffMs / 60_000L).toInt()
        return when {
            mins < 1 -> strings.justNow
            mins < 60 -> strings.minutesAgo(mins)
            mins < 1440 -> strings.hoursAgo(mins / 60)
            else -> strings.daysAgo(mins / 1440)
        }
    }

    fun resolveDemoDrawable(resName: String?): Int = when (resName) {
        "img_sample_cinema" -> R.drawable.img_sample_cinema
        "img_sample_neon" -> R.drawable.img_sample_neon
        "img_sample_ocean" -> R.drawable.img_sample_ocean
        else -> R.drawable.img_sample_cinema
    }

    fun resolveDisplayName(context: Context, uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()?.substringBeforeLast('.')?.take(28) ?: fallback
    }

    fun detectMediaType(context: Context, uri: Uri): MediaClipType {
        val mime = context.contentResolver.getType(uri).orEmpty()
        return if (mime.startsWith("video/")) MediaClipType.VIDEO else MediaClipType.IMAGE
    }

    suspend fun getMediaDurationMs(context: Context, uri: Uri, defaultMs: Long = 5000L): Long =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                durationStr?.toLongOrNull()?.coerceAtLeast(500L) ?: defaultMs
            } catch (_: Exception) {
                defaultMs
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun loadVideoFrameThumbnail(context: Context, uriString: String, timeUs: Long = 0L): Bitmap? =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(uriString))
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                frame?.let {
                    val ratio = it.width.toFloat() / it.height.coerceAtLeast(1)
                    val targetH = 120
                    val targetW = (targetH * ratio).toInt().coerceIn(80, 220)
                    Bitmap.createScaledBitmap(it, targetW, targetH, true)
                }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    fun buildColorMatrix(filter: FilterPreset, adjustments: ColorAdjustments): ColorMatrix {
        val base = ColorMatrix()

        // Apply filter preset tone
        when (filter) {
            FilterPreset.NONE -> Unit
            FilterPreset.CINEMA -> {
                base.setToSaturation(0.92f)
                val m = floatArrayOf(
                    1.08f, 0f, 0f, 0f, 4f,
                    0f, 1.02f, 0f, 0f, 2f,
                    0f, 0f, 1.12f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f,
                )
                base.timesAssign(ColorMatrix(m))
            }
            FilterPreset.VIVID -> {
                base.setToSaturation(1.42f)
                val m = floatArrayOf(
                    1.12f, 0f, 0f, 0f, 2f,
                    0f, 1.12f, 0f, 0f, 2f,
                    0f, 0f, 1.12f, 0f, 2f,
                    0f, 0f, 0f, 1f, 0f,
                )
                base.timesAssign(ColorMatrix(m))
            }
            FilterPreset.NOIR -> {
                base.setToSaturation(0f)
                val m = floatArrayOf(
                    1.28f, 0f, 0f, 0f, -20f,
                    0f, 1.28f, 0f, 0f, -20f,
                    0f, 0f, 1.28f, 0f, -20f,
                    0f, 0f, 0f, 1f, 0f,
                )
                base.timesAssign(ColorMatrix(m))
            }
            FilterPreset.WARM -> {
                val m = floatArrayOf(
                    1.16f, 0f, 0f, 0f, 10f,
                    0f, 1.04f, 0f, 0f, 4f,
                    0f, 0f, 0.86f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f,
                )
                base.timesAssign(ColorMatrix(m))
            }
            FilterPreset.COOL -> {
                val m = floatArrayOf(
                    0.88f, 0f, 0f, 0f, -8f,
                    0f, 1.02f, 0f, 0f, 2f,
                    0f, 0f, 1.18f, 0f, 12f,
                    0f, 0f, 0f, 1f, 0f,
                )
                base.timesAssign(ColorMatrix(m))
            }
            FilterPreset.VINTAGE -> {
                base.setToSaturation(0.68f)
                val m = floatArrayOf(
                    1.10f, 0.08f, 0f, 0f, 14f,
                    0f, 1.02f, 0.04f, 0f, 8f,
                    0f, 0f, 0.82f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f,
                )
                base.timesAssign(ColorMatrix(m))
            }
            FilterPreset.CYBER -> {
                base.setToSaturation(1.38f)
                val m = floatArrayOf(
                    1.16f, 0f, 0.08f, 0f, 4f,
                    0f, 0.96f, 0.14f, 0f, 4f,
                    0.06f, 0.08f, 1.24f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f,
                )
                base.timesAssign(ColorMatrix(m))
            }
        }

        // User fine-tuning adjustments
        val satMatrix = ColorMatrix().apply { setToSaturation(adjustments.saturation.coerceIn(0f, 2f)) }
        base.timesAssign(satMatrix)

        val contrast = adjustments.contrast.coerceIn(0.5f, 2f)
        val translate = (-0.5f * contrast + 0.5f) * 255f +
            (adjustments.brightness * 90f) +
            (adjustments.exposure * 70f)
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        base.timesAssign(bcMatrix)
        return base
    }
}
