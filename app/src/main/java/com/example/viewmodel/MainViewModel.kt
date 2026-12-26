package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.ProjectRepository
import com.example.data.StudioPreferences
import com.example.i18n.AppLanguage
import com.example.media.MediaUtils
import com.example.model.AspectRatioOption
import com.example.model.ExportResolution
import com.example.model.MediaClipType
import com.example.model.VideoClip
import com.example.model.VideoProject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(
    private val repository: ProjectRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    val studioPreferences: StateFlow<StudioPreferences> = preferences.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = StudioPreferences(),
        )

    val projects: StateFlow<List<VideoProject>> = repository.projects
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    init {
        viewModelScope.launch {
            repository.seedDemoProjectsIfEmpty()
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setLanguage(language) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { preferences.setDarkTheme(enabled) }
    }

    fun setDefaultRatio(ratio: AspectRatioOption) {
        viewModelScope.launch { preferences.setDefaultRatio(ratio) }
    }

    fun setDefaultResolution(resolution: ExportResolution) {
        viewModelScope.launch { preferences.setDefaultResolution(resolution) }
    }

    fun setDefaultFps(fps: Int) {
        viewModelScope.launch { preferences.setDefaultFps(fps) }
    }

    fun setAutoSave(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSave(enabled) }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch { repository.deleteProject(id) }
    }

    fun duplicateProject(project: VideoProject) {
        viewModelScope.launch { repository.duplicateProject(project) }
    }

    fun renameProject(id: String, newTitle: String) {
        viewModelScope.launch { repository.renameProject(id, newTitle) }
    }

    fun createDemoProject(
        title: String,
        ratio: AspectRatioOption,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val created = repository.createDemoStudioProject(title = title, ratio = ratio)
            onCreated(created.id)
        }
    }

    fun createProjectFromUris(
        context: Context,
        uris: List<Uri>,
        titlePrefix: String,
        ratio: AspectRatioOption,
        onCreated: (String) -> Unit,
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val clips = uris.mapIndexed { idx, uri ->
                val type = MediaUtils.detectMediaType(context, uri)
                val durationMs = if (type == MediaClipType.VIDEO) {
                    MediaUtils.getMediaDurationMs(context, uri, defaultMs = 6000L)
                } else {
                    3500L
                }
                val label = MediaUtils.resolveDisplayName(context, uri, "Clip ${idx + 1}")
                VideoClip(
                    sourceUri = uri.toString(),
                    mediaType = type,
                    label = label,
                    sourceDurationMs = durationMs,
                    trimStartMs = 0L,
                    trimEndMs = durationMs,
                )
            }
            val now = System.currentTimeMillis()
            val project = VideoProject(
                id = UUID.randomUUID().toString(),
                title = "$titlePrefix ${projects.value.size + 1}",
                aspectRatio = ratio,
                videoClips = clips,
                createdAtMs = now,
                updatedAtMs = now,
            )
            repository.saveProject(project)
            onCreated(project.id)
        }
    }

    class Factory(
        private val repository: ProjectRepository,
        private val preferences: AppPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(repository, preferences) as T
    }
}
