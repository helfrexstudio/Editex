package com.example.model

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class AspectRatioOption(
    val label: String,
    val widthRatio: Float,
    val heightRatio: Float,
) {
    RATIO_9_16("9:16", 9f, 16f),
    RATIO_16_9("16:9", 16f, 9f),
    RATIO_1_1("1:1", 1f, 1f),
    RATIO_4_5("4:5", 4f, 5f);

    val floatRatio: Float get() = widthRatio / heightRatio
}

enum class FilterPreset {
    NONE,
    CINEMA,
    VIVID,
    NOIR,
    WARM,
    COOL,
    VINTAGE,
    CYBER,
}

enum class TransitionType {
    NONE,
    CROSS_FADE,
    DIP_BLACK,
    FLASH_WHITE,
    SLIDE_LEFT,
    SLIDE_RIGHT,
    ZOOM_IN,
    SPIN_ZOOM,
}

enum class ClipAnimation {
    NONE,
    FADE_IN,
    ZOOM_POP,
    SLIDE_UP,
    SLIDE_DOWN,
    SPIN_IN,
    BOUNCE,
    SHAKE_LOOP,
    PULSE_LOOP,
}

enum class AudioTrackKind {
    MUSIC,
    SFX,
}

enum class VideoEffectType {
    NONE,
    ZOOM_PULSE,
    FADE_IN,
    VIGNETTE_GLOW,
    FILM_FLASH,
    SLOW_SHAKE,
}

enum class TextStylePreset {
    BOLD_CREATOR,
    SUBTITLE_PILL,
    CINEMA_SERIF,
    NEON_GLOW,
    MONO_TECH,
}

enum class MediaClipType {
    VIDEO,
    IMAGE,
    DEMO_ASSET,
}

enum class ExportResolution(val label: String, val shortSidePx: Int, val bitrateMbps: Float) {
    RES_720P("720p", 720, 6f),
    RES_1080P("1080p", 1080, 12f),
    RES_4K("4K", 2160, 28f),
}

@JsonClass(generateAdapter = true)
data class ColorAdjustments(
    val brightness: Float = 0f,    // -1f..1f
    val contrast: Float = 1f,      // 0.5f..2f
    val saturation: Float = 1f,    // 0f..2f
    val exposure: Float = 0f,      // -1f..1f
    val vignette: Float = 0f,      // 0f..1f
)

@JsonClass(generateAdapter = true)
data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val sourceUri: String = "",
    val demoResName: String? = null,
    val mediaType: MediaClipType = MediaClipType.VIDEO,
    val label: String = "Clip",
    val sourceDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val rotationDegrees: Int = 0,
    val isFlippedH: Boolean = false,
    val filterPreset: FilterPreset = FilterPreset.NONE,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val transitionIn: TransitionType = TransitionType.NONE,
    val animation: ClipAnimation = ClipAnimation.NONE,
    val animationDurationMs: Long = 700L,
    val effectType: VideoEffectType = VideoEffectType.NONE,
) {
    val trimmedSourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(300L)

    val timelineDurationMs: Long
        get() = (trimmedSourceDurationMs / speed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(250L)
}

@JsonClass(generateAdapter = true)
data class AudioClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String = "",
    val title: String = "Audio",
    val kind: AudioTrackKind = AudioTrackKind.MUSIC,
    val startMs: Long = 0L,
    val durationMs: Long = 8000L,
    val sourceDurationMs: Long = 8000L,
    val trimStartMs: Long = 0L,
    val volume: Float = 0.85f,
    val isMuted: Boolean = false,
    val fadeInMs: Long = 500L,
    val fadeOutMs: Long = 500L,
    val waveformSeed: Int = 42,
)

@JsonClass(generateAdapter = true)
data class TextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val durationMs: Long = 3500L,
    val stylePreset: TextStylePreset = TextStylePreset.BOLD_CREATOR,
    val textColorHex: Long = 0xFFFFFFFFL,
    val bgEnabled: Boolean = true,
    val bgColorHex: Long = 0xCC0A0B0EL,
    val fontSizeSp: Float = 22f,
    val positionX: Float = 0.5f, // 0f..1f
    val positionY: Float = 0.78f, // 0f..1f
)

@JsonClass(generateAdapter = true)
data class EffectOverlay(
    val id: String = UUID.randomUUID().toString(),
    val effectType: VideoEffectType,
    val startMs: Long = 0L,
    val durationMs: Long = 2500L,
)

@JsonClass(generateAdapter = true)
data class TimelinePayload(
    val videoClips: List<VideoClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val textOverlays: List<TextOverlay> = emptyList(),
    val effectOverlays: List<EffectOverlay> = emptyList(),
)

data class VideoProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_9_16,
    val videoClips: List<VideoClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val textOverlays: List<TextOverlay> = emptyList(),
    val effectOverlays: List<EffectOverlay> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val totalDurationMs: Long
        get() {
            val videoEnd = videoClips.sumOf { it.timelineDurationMs }
            val audioEnd = audioClips.maxOfOrNull { it.startMs + it.durationMs } ?: 0L
            val textEnd = textOverlays.maxOfOrNull { it.startMs + it.durationMs } ?: 0L
            return maxOf(videoEnd, audioEnd, textEnd, 0L)
        }

    val thumbnailUri: String?
        get() = videoClips.firstOrNull()?.sourceUri?.takeIf { it.isNotBlank() }

    val thumbnailDemoResName: String?
        get() = videoClips.firstOrNull()?.demoResName

    fun clipStartOffsetMs(clipIndex: Int): Long {
        if (clipIndex <= 0) return 0L
        return videoClips.take(clipIndex).sumOf { it.timelineDurationMs }
    }

    fun findClipAt(timeMs: Long): Pair<Int, VideoClip>? {
        var cursor = 0L
        videoClips.forEachIndexed { index, clip ->
            val end = cursor + clip.timelineDurationMs
            if (timeMs in cursor until end || (index == videoClips.lastIndex && timeMs >= cursor)) {
                return index to clip
            }
            cursor = end
        }
        return null
    }
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.RES_1080P,
    val fps: Int = 30,
    val highQuality: Boolean = true,
) {
    fun estimatedSizeMb(durationMs: Long): Float {
        val seconds = (durationMs / 1000f).coerceAtLeast(1f)
        val qualityFactor = if (highQuality) 1.25f else 0.78f
        val fpsFactor = when (fps) {
            60 -> 1.35f
            24 -> 0.9f
            else -> 1f
        }
        val mbps = resolution.bitrateMbps * qualityFactor * fpsFactor
        return ((mbps * seconds) / 8f).coerceAtLeast(0.4f)
    }
}
