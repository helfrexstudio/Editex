package com.example.data

import com.example.model.AspectRatioOption
import com.example.model.EffectOverlay
import com.example.model.FilterPreset
import com.example.model.MediaClipType
import com.example.model.TextOverlay
import com.example.model.TextStylePreset
import com.example.model.TimelinePayload
import com.example.model.TransitionType
import com.example.model.VideoClip
import com.example.model.VideoEffectType
import com.example.model.VideoProject
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ProjectRepository(private val dao: ProjectDao) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val payloadAdapter = moshi.adapter(TimelinePayload::class.java)

    val projects: Flow<List<VideoProject>> = dao.observeAllProjects().map { list ->
        list.map { it.toModel() }
    }

    suspend fun getProject(id: String): VideoProject? =
        dao.getProjectById(id)?.toModel()

    suspend fun saveProject(project: VideoProject) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        dao.upsertProject(updated.toEntity())
    }

    suspend fun deleteProject(id: String) {
        dao.deleteProjectById(id)
    }

    suspend fun duplicateProject(project: VideoProject): VideoProject {
        val now = System.currentTimeMillis()
        val copy = project.copy(
            id = UUID.randomUUID().toString(),
            title = "${project.title} (2)",
            createdAtMs = now,
            updatedAtMs = now,
        )
        dao.upsertProject(copy.toEntity())
        return copy
    }

    suspend fun renameProject(id: String, newTitle: String) {
        val existing = getProject(id) ?: return
        saveProject(existing.copy(title = newTitle.trim().ifEmpty { existing.title }))
    }

    suspend fun createDemoStudioProject(
        title: String,
        ratio: AspectRatioOption = AspectRatioOption.RATIO_9_16,
    ): VideoProject {
        val now = System.currentTimeMillis()
        val project = VideoProject(
            id = UUID.randomUUID().toString(),
            title = title,
            aspectRatio = ratio,
            videoClips = listOf(
                VideoClip(
                    demoResName = "img_sample_cinema",
                    mediaType = MediaClipType.DEMO_ASSET,
                    label = "Alpine Sunset",
                    sourceDurationMs = 4500L,
                    trimStartMs = 0L,
                    trimEndMs = 4500L,
                    filterPreset = FilterPreset.CINEMA,
                    transitionIn = TransitionType.NONE,
                    effectType = VideoEffectType.ZOOM_PULSE,
                ),
                VideoClip(
                    demoResName = "img_sample_neon",
                    mediaType = MediaClipType.DEMO_ASSET,
                    label = "Tokyo Neon",
                    sourceDurationMs = 4000L,
                    trimStartMs = 0L,
                    trimEndMs = 4000L,
                    filterPreset = FilterPreset.CYBER,
                    transitionIn = TransitionType.CROSS_FADE,
                    effectType = VideoEffectType.VIGNETTE_GLOW,
                ),
                VideoClip(
                    demoResName = "img_sample_ocean",
                    mediaType = MediaClipType.DEMO_ASSET,
                    label = "Volcanic Coast",
                    sourceDurationMs = 4200L,
                    trimStartMs = 0L,
                    trimEndMs = 4200L,
                    filterPreset = FilterPreset.WARM,
                    transitionIn = TransitionType.DIP_BLACK,
                    effectType = VideoEffectType.FADE_IN,
                ),
            ),
            textOverlays = listOf(
                TextOverlay(
                    text = "EDITEX STUDIO",
                    startMs = 400L,
                    durationMs = 3400L,
                    stylePreset = TextStylePreset.BOLD_CREATOR,
                    textColorHex = 0xFFFFFFFFL,
                    bgEnabled = true,
                    bgColorHex = 0xCCFF3B5CL,
                    fontSizeSp = 22f,
                    positionX = 0.5f,
                    positionY = 0.78f,
                ),
            ),
            effectOverlays = listOf(
                EffectOverlay(
                    effectType = VideoEffectType.ZOOM_PULSE,
                    startMs = 0L,
                    durationMs = 4500L,
                ),
            ),
            createdAtMs = now,
            updatedAtMs = now,
        )
        dao.upsertProject(project.toEntity())
        return project
    }

    suspend fun seedDemoProjectsIfEmpty() {
        if (dao.countProjects() > 0) return
        val now = System.currentTimeMillis()
        val reel = VideoProject(
            id = "demo_tokyo_reel",
            title = "Tokyo Night Reel",
            aspectRatio = AspectRatioOption.RATIO_9_16,
            videoClips = listOf(
                VideoClip(
                    demoResName = "img_sample_neon",
                    mediaType = MediaClipType.DEMO_ASSET,
                    label = "Neon Alley",
                    sourceDurationMs = 4200L,
                    trimStartMs = 0L,
                    trimEndMs = 4200L,
                    filterPreset = FilterPreset.CYBER,
                    effectType = VideoEffectType.VIGNETTE_GLOW,
                ),
                VideoClip(
                    demoResName = "img_sample_cinema",
                    mediaType = MediaClipType.DEMO_ASSET,
                    label = "Golden Peaks",
                    sourceDurationMs = 3800L,
                    trimStartMs = 0L,
                    trimEndMs = 3800L,
                    filterPreset = FilterPreset.CINEMA,
                    transitionIn = TransitionType.CROSS_FADE,
                    effectType = VideoEffectType.ZOOM_PULSE,
                ),
                VideoClip(
                    demoResName = "img_sample_ocean",
                    mediaType = MediaClipType.DEMO_ASSET,
                    label = "Sapphire Shore",
                    sourceDurationMs = 4000L,
                    trimStartMs = 0L,
                    trimEndMs = 4000L,
                    filterPreset = FilterPreset.VIVID,
                    transitionIn = TransitionType.SLIDE_LEFT,
                ),
            ),
            textOverlays = listOf(
                TextOverlay(
                    text = "NIGHT CINEMA",
                    startMs = 300L,
                    durationMs = 3200L,
                    stylePreset = TextStylePreset.NEON_GLOW,
                    textColorHex = 0xFF00D4C8L,
                    bgEnabled = true,
                    bgColorHex = 0xCC0A0B0EL,
                    fontSizeSp = 24f,
                    positionX = 0.5f,
                    positionY = 0.76f,
                ),
            ),
            createdAtMs = now - 3_600_000L,
            updatedAtMs = now - 1_800_000L,
        )
        val vlog = VideoProject(
            id = "demo_alpine_vlog",
            title = "Alpine Sunset Vlog",
            aspectRatio = AspectRatioOption.RATIO_16_9,
            videoClips = listOf(
                VideoClip(
                    demoResName = "img_sample_cinema",
                    mediaType = MediaClipType.DEMO_ASSET,
                    label = "Mountain Dawn",
                    sourceDurationMs = 5000L,
                    trimStartMs = 0L,
                    trimEndMs = 5000L,
                    filterPreset = FilterPreset.WARM,
                    effectType = VideoEffectType.FADE_IN,
                ),
                VideoClip(
                    demoResName = "img_sample_ocean",
                    mediaType = MediaClipType.DEMO_ASSET,
                    label = "Coastline Outro",
                    sourceDurationMs = 4500L,
                    trimStartMs = 0L,
                    trimEndMs = 4500L,
                    filterPreset = FilterPreset.CINEMA,
                    transitionIn = TransitionType.DIP_BLACK,
                ),
            ),
            textOverlays = listOf(
                TextOverlay(
                    text = "4K HDR TRAVEL",
                    startMs = 600L,
                    durationMs = 3600L,
                    stylePreset = TextStylePreset.CINEMA_SERIF,
                    textColorHex = 0xFFFFFFFFL,
                    bgEnabled = false,
                    fontSizeSp = 24f,
                    positionX = 0.5f,
                    positionY = 0.80f,
                ),
            ),
            createdAtMs = now - 86_400_000L,
            updatedAtMs = now - 43_200_000L,
        )
        dao.upsertProject(reel.toEntity())
        dao.upsertProject(vlog.toEntity())
    }

    private fun VideoProject.toEntity(): ProjectEntity {
        val payload = TimelinePayload(
            videoClips = videoClips,
            audioClips = audioClips,
            textOverlays = textOverlays,
            effectOverlays = effectOverlays,
        )
        return ProjectEntity(
            id = id,
            title = title,
            aspectRatioName = aspectRatio.name,
            timelineJson = payloadAdapter.toJson(payload),
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
        )
    }

    private fun ProjectEntity.toModel(): VideoProject {
        val payload = runCatching { payloadAdapter.fromJson(timelineJson) }.getOrNull()
            ?: TimelinePayload()
        return VideoProject(
            id = id,
            title = title,
            aspectRatio = runCatching { AspectRatioOption.valueOf(aspectRatioName) }
                .getOrDefault(AspectRatioOption.RATIO_9_16),
            videoClips = payload.videoClips,
            audioClips = payload.audioClips,
            textOverlays = payload.textOverlays,
            effectOverlays = payload.effectOverlays,
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
        )
    }
}
