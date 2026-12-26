package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.data.ProjectRepository
import com.example.media.ExportState
import com.example.media.MediaUtils
import com.example.media.VideoExporter
import com.example.model.AspectRatioOption
import com.example.model.AudioClip
import com.example.model.AudioTrackKind
import com.example.model.ClipAnimation
import com.example.model.ColorAdjustments
import com.example.model.EffectOverlay
import com.example.model.ExportConfig
import com.example.model.FilterPreset
import com.example.model.MediaClipType
import com.example.model.TextOverlay
import com.example.model.TextStylePreset
import com.example.model.TransitionType
import com.example.model.VideoClip
import com.example.model.VideoEffectType
import com.example.model.VideoProject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class EditorToolPanel {
    NONE,
    SPEED,
    VOLUME,
    FILTER,
    ADJUST,
    RATIO,
    TRANSITION,
    ANIMATION,
    EFFECTS,
    AUDIO,
    TEXT_EDIT,
}

data class EditorUiState(
    val isLoading: Boolean = true,
    val project: VideoProject? = null,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val timelineZoom: Float = 1f,
    val selectedClipId: String? = null,
    val selectedAudioId: String? = null,
    val selectedTextId: String? = null,
    val activePanel: EditorToolPanel = EditorToolPanel.NONE,
    val editingTextOverlay: TextOverlay? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val showExportSheet: Boolean = false,
    val exportConfig: ExportConfig = ExportConfig(),
    val exportState: ExportState = ExportState.Idle,
    val toastMessage: String? = null,
)

@OptIn(UnstableApi::class)
class EditorViewModel(
    private val projectId: String,
    private val repository: ProjectRepository,
    private val appContext: Context,
    defaultExportConfig: ExportConfig,
    private val autoSaveEnabled: Boolean,
) : ViewModel() {

    private val exporter = VideoExporter(appContext)
    private val undoStack = ArrayDeque<VideoProject>()
    private val redoStack = ArrayDeque<VideoProject>()

    private val _uiState = MutableStateFlow(EditorUiState(exportConfig = defaultExportConfig))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = repository.getProject(projectId)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    project = loaded,
                    playheadMs = 0L,
                )
            }
        }
    }

    private fun commitProjectEdit(saveToUndo: Boolean = true, transform: (VideoProject) -> VideoProject) {
        val current = _uiState.value.project ?: return
        val next = transform(current).copy(updatedAtMs = System.currentTimeMillis())
        if (saveToUndo) {
            undoStack.addLast(current)
            if (undoStack.size > 30) undoStack.removeFirst()
            redoStack.clear()
        }
        val maxDur = next.totalDurationMs.coerceAtLeast(0L)
        _uiState.update { state ->
            state.copy(
                project = next,
                playheadMs = state.playheadMs.coerceIn(0L, maxDur),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        if (autoSaveEnabled) {
            viewModelScope.launch { repository.saveProject(next) }
        }
    }

    fun saveNow() {
        val current = _uiState.value.project ?: return
        viewModelScope.launch { repository.saveProject(current) }
    }

    fun undo() {
        val current = _uiState.value.project ?: return
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(current)
        _uiState.update {
            it.copy(
                project = prev,
                playheadMs = it.playheadMs.coerceIn(0L, prev.totalDurationMs.coerceAtLeast(0L)),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        if (autoSaveEnabled) viewModelScope.launch { repository.saveProject(prev) }
    }

    fun redo() {
        val current = _uiState.value.project ?: return
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(current)
        _uiState.update {
            it.copy(
                project = next,
                playheadMs = it.playheadMs.coerceIn(0L, next.totalDurationMs.coerceAtLeast(0L)),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        if (autoSaveEnabled) viewModelScope.launch { repository.saveProject(next) }
    }

    fun setPlayheadMs(timeMs: Long) {
        val maxDur = _uiState.value.project?.totalDurationMs ?: 0L
        _uiState.update { it.copy(playheadMs = timeMs.coerceIn(0L, maxDur.coerceAtLeast(0L))) }
    }

    fun togglePlaying() {
        val state = _uiState.value
        val maxDur = state.project?.totalDurationMs ?: 0L
        if (maxDur <= 0L) return
        val nextPlaying = !state.isPlaying
        val resetPos = if (nextPlaying && state.playheadMs >= maxDur - 80L) 0L else state.playheadMs
        _uiState.update { it.copy(isPlaying = nextPlaying, playheadMs = resetPos) }
    }

    fun setPlaying(playing: Boolean) {
        _uiState.update { it.copy(isPlaying = playing) }
    }

    fun setZoom(zoom: Float) {
        _uiState.update { it.copy(timelineZoom = zoom.coerceIn(0.6f, 2.8f)) }
    }

    fun selectClip(clipId: String?) {
        _uiState.update {
            it.copy(
                selectedClipId = clipId,
                selectedAudioId = null,
                selectedTextId = null,
                activePanel = if (clipId == null) EditorToolPanel.NONE else it.activePanel,
            )
        }
    }

    fun selectAudio(audioId: String?) {
        _uiState.update {
            it.copy(
                selectedAudioId = audioId,
                selectedClipId = null,
                selectedTextId = null,
                activePanel = if (audioId != null) EditorToolPanel.AUDIO else EditorToolPanel.NONE,
            )
        }
    }

    fun selectText(textId: String?) {
        val overlay = _uiState.value.project?.textOverlays?.firstOrNull { it.id == textId }
        _uiState.update {
            it.copy(
                selectedTextId = textId,
                selectedClipId = null,
                selectedAudioId = null,
                editingTextOverlay = overlay,
                activePanel = if (overlay != null) EditorToolPanel.TEXT_EDIT else EditorToolPanel.NONE,
            )
        }
    }

    fun setActivePanel(panel: EditorToolPanel) {
        _uiState.update { state ->
            state.copy(
                activePanel = if (state.activePanel == panel && panel != EditorToolPanel.TEXT_EDIT) {
                    EditorToolPanel.NONE
                } else {
                    panel
                },
            )
        }
    }

    fun dismissToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun renameProject(newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        commitProjectEdit(saveToUndo = false) { it.copy(title = clean) }
    }

    fun setAspectRatio(ratio: AspectRatioOption) {
        commitProjectEdit { it.copy(aspectRatio = ratio) }
    }

    fun addMediaFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newClips = uris.mapIndexed { idx, uri ->
                val type = MediaUtils.detectMediaType(appContext, uri)
                val duration = if (type == MediaClipType.VIDEO) {
                    MediaUtils.getMediaDurationMs(appContext, uri, 6000L)
                } else {
                    3500L
                }
                val label = MediaUtils.resolveDisplayName(appContext, uri, "Clip ${idx + 1}")
                VideoClip(
                    sourceUri = uri.toString(),
                    mediaType = type,
                    label = label,
                    sourceDurationMs = duration,
                    trimStartMs = 0L,
                    trimEndMs = duration,
                )
            }
            commitProjectEdit { proj ->
                proj.copy(videoClips = proj.videoClips + newClips)
            }
        }
    }

    fun addSampleClip(resName: String, label: String) {
        val clip = VideoClip(
            demoResName = resName,
            mediaType = MediaClipType.DEMO_ASSET,
            label = label,
            sourceDurationMs = 4000L,
            trimStartMs = 0L,
            trimEndMs = 4000L,
            filterPreset = FilterPreset.CINEMA,
        )
        commitProjectEdit { it.copy(videoClips = it.videoClips + clip) }
    }

    fun addAudioFromUri(uri: Uri, kind: AudioTrackKind = AudioTrackKind.MUSIC) {
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val duration = MediaUtils.getMediaDurationMs(appContext, uri, 6_000L)
            val fallback = if (kind == AudioTrackKind.SFX) "SFX" else "Music"
            val title = MediaUtils.resolveDisplayName(appContext, uri, fallback)
            val start = _uiState.value.playheadMs
            val clip = AudioClip(
                uri = uri.toString(),
                title = title,
                kind = kind,
                startMs = start,
                durationMs = duration.coerceAtMost(60_000L),
                sourceDurationMs = duration,
                waveformSeed = (title.hashCode() and 0x7FFF).coerceAtLeast(7),
            )
            commitProjectEdit { it.copy(audioClips = it.audioClips + clip) }
            _uiState.update { it.copy(selectedAudioId = clip.id, activePanel = EditorToolPanel.AUDIO) }
        }
    }

    fun updateAudioClip(audioId: String, transform: (AudioClip) -> AudioClip) {
        commitProjectEdit(saveToUndo = false) { proj ->
            proj.copy(audioClips = proj.audioClips.map { if (it.id == audioId) transform(it) else it })
        }
    }

    fun deleteAudioClip(audioId: String) {
        commitProjectEdit { proj ->
            proj.copy(audioClips = proj.audioClips.filterNot { it.id == audioId })
        }
        _uiState.update { it.copy(selectedAudioId = null, activePanel = EditorToolPanel.NONE) }
    }

    fun splitAtPlayhead(errorMessage: String) {
        val proj = _uiState.value.project ?: return
        val playhead = _uiState.value.playheadMs
        val match = proj.findClipAt(playhead) ?: return
        val (index, clip) = match
        val clipStart = proj.clipStartOffsetMs(index)
        val localOffsetTimeline = playhead - clipStart
        if (localOffsetTimeline < 350L || clip.timelineDurationMs - localOffsetTimeline < 350L) {
            _uiState.update { it.copy(toastMessage = errorMessage) }
            return
        }
        val sourceSplitPoint = clip.trimStartMs + (localOffsetTimeline * clip.speed).toLong()
        if (sourceSplitPoint <= clip.trimStartMs + 250L || sourceSplitPoint >= clip.trimEndMs - 250L) {
            _uiState.update { it.copy(toastMessage = errorMessage) }
            return
        }

        val firstPart = clip.copy(trimEndMs = sourceSplitPoint)
        val secondPart = clip.copy(
            id = UUID.randomUUID().toString(),
            trimStartMs = sourceSplitPoint,
            transitionIn = TransitionType.NONE,
        )
        val updatedList = proj.videoClips.toMutableList().apply {
            removeAt(index)
            add(index, firstPart)
            add(index + 1, secondPart)
        }
        commitProjectEdit { it.copy(videoClips = updatedList) }
        _uiState.update { it.copy(selectedClipId = secondPart.id) }
    }

    fun updateSelectedClip(saveToUndo: Boolean = true, transform: (VideoClip) -> VideoClip) {
        val selectedId = _uiState.value.selectedClipId
        val proj = _uiState.value.project ?: return
        val targetId = selectedId ?: proj.findClipAt(_uiState.value.playheadMs)?.second?.id ?: return
        commitProjectEdit(saveToUndo = saveToUndo) { p ->
            p.copy(videoClips = p.videoClips.map { if (it.id == targetId) transform(it) else it })
        }
    }

    fun applyFilterToAll(preset: FilterPreset) {
        commitProjectEdit { p ->
            p.copy(videoClips = p.videoClips.map { it.copy(filterPreset = preset) })
        }
    }

    fun adjustSelectedClip(saveToUndo: Boolean = false, transform: (ColorAdjustments) -> ColorAdjustments) {
        updateSelectedClip(saveToUndo = saveToUndo) { clip ->
            clip.copy(adjustments = transform(clip.adjustments))
        }
    }

    fun trimClip(clipId: String, deltaStartMs: Long, deltaEndMs: Long) {
        commitProjectEdit(saveToUndo = false) { proj ->
            proj.copy(
                videoClips = proj.videoClips.map { clip ->
                    if (clip.id != clipId) clip
                    else {
                        val minLen = 500L
                        val maxSource = if (clip.mediaType == MediaClipType.VIDEO) clip.sourceDurationMs else 15_000L
                        val newStart = (clip.trimStartMs + deltaStartMs)
                            .coerceIn(0L, (clip.trimEndMs - minLen).coerceAtLeast(0L))
                        val newEnd = (clip.trimEndMs + deltaEndMs)
                            .coerceIn(newStart + minLen, maxSource.coerceAtLeast(newStart + minLen))
                        clip.copy(trimStartMs = newStart, trimEndMs = newEnd)
                    }
                },
            )
        }
    }

    fun duplicateSelectedClip() {
        val proj = _uiState.value.project ?: return
        val targetId = _uiState.value.selectedClipId ?: return
        val idx = proj.videoClips.indexOfFirst { it.id == targetId }
        if (idx < 0) return
        val copy = proj.videoClips[idx].copy(id = UUID.randomUUID().toString())
        val updated = proj.videoClips.toMutableList().apply { add(idx + 1, copy) }
        commitProjectEdit { it.copy(videoClips = updated) }
        _uiState.update { it.copy(selectedClipId = copy.id) }
    }

    fun moveSelectedClip(direction: Int) {
        val proj = _uiState.value.project ?: return
        val targetId = _uiState.value.selectedClipId ?: return
        val idx = proj.videoClips.indexOfFirst { it.id == targetId }
        val newIdx = idx + direction
        if (idx < 0 || newIdx !in proj.videoClips.indices) return
        val list = proj.videoClips.toMutableList()
        val item = list.removeAt(idx)
        list.add(newIdx, item)
        commitProjectEdit { it.copy(videoClips = list) }
    }

    fun deleteSelectedClip() {
        val targetId = _uiState.value.selectedClipId ?: return
        commitProjectEdit { proj ->
            proj.copy(videoClips = proj.videoClips.filterNot { it.id == targetId })
        }
        _uiState.update { it.copy(selectedClipId = null, activePanel = EditorToolPanel.NONE) }
    }

    fun openNewTextOverlay(defaultText: String) {
        val start = _uiState.value.playheadMs
        val newOverlay = TextOverlay(
            text = defaultText,
            startMs = start,
            durationMs = 3000L,
            stylePreset = TextStylePreset.BOLD_CREATOR,
            textColorHex = 0xFFFFFFFFL,
            bgEnabled = true,
            bgColorHex = 0xCC0A0B0EL,
            fontSizeSp = 22f,
            positionX = 0.5f,
            positionY = 0.78f,
        )
        _uiState.update {
            it.copy(
                editingTextOverlay = newOverlay,
                activePanel = EditorToolPanel.TEXT_EDIT,
                selectedClipId = null,
            )
        }
    }

    fun saveTextOverlay(overlay: TextOverlay) {
        val cleanText = overlay.text.trim()
        if (cleanText.isEmpty()) return
        val finalOverlay = overlay.copy(text = cleanText)
        commitProjectEdit { proj ->
            val exists = proj.textOverlays.any { it.id == finalOverlay.id }
            val updated = if (exists) {
                proj.textOverlays.map { if (it.id == finalOverlay.id) finalOverlay else it }
            } else {
                proj.textOverlays + finalOverlay
            }
            proj.copy(textOverlays = updated)
        }
        _uiState.update {
            it.copy(
                selectedTextId = finalOverlay.id,
                editingTextOverlay = finalOverlay,
                activePanel = EditorToolPanel.NONE,
            )
        }
    }

    fun updateTextPosition(textId: String, posX: Float, posY: Float) {
        commitProjectEdit(saveToUndo = false) { proj ->
            proj.copy(
                textOverlays = proj.textOverlays.map {
                    if (it.id == textId) {
                        it.copy(
                            positionX = posX.coerceIn(0.12f, 0.88f),
                            positionY = posY.coerceIn(0.12f, 0.88f),
                        )
                    } else it
                },
            )
        }
    }

    fun deleteTextOverlay(textId: String) {
        commitProjectEdit { proj ->
            proj.copy(textOverlays = proj.textOverlays.filterNot { it.id == textId })
        }
        _uiState.update {
            it.copy(selectedTextId = null, editingTextOverlay = null, activePanel = EditorToolPanel.NONE)
        }
    }

    fun setProjectEffectAtPlayhead(effectType: VideoEffectType) {
        val selectedId = _uiState.value.selectedClipId
        if (selectedId != null) {
            updateSelectedClip { it.copy(effectType = effectType) }
        } else {
            val start = _uiState.value.playheadMs
            commitProjectEdit { proj ->
                if (effectType == VideoEffectType.NONE) {
                    proj.copy(effectOverlays = emptyList())
                } else {
                    proj.copy(
                        effectOverlays = proj.effectOverlays + EffectOverlay(
                            effectType = effectType,
                            startMs = start,
                            durationMs = 3000L,
                        ),
                    )
                }
            }
        }
    }

    fun setShowExportSheet(show: Boolean) {
        _uiState.update {
            it.copy(
                showExportSheet = show,
                isPlaying = if (show) false else it.isPlaying,
                exportState = if (!show && it.exportState !is ExportState.Running) ExportState.Idle else it.exportState,
            )
        }
    }

    fun updateExportConfig(config: ExportConfig) {
        _uiState.update { it.copy(exportConfig = config) }
    }

    fun startExport() {
        val proj = _uiState.value.project ?: return
        val cfg = _uiState.value.exportConfig
        _uiState.update { it.copy(exportState = ExportState.Running(0)) }
        exporter.startExport(proj, cfg) { state ->
            _uiState.update { it.copy(exportState = state) }
        }
    }

    fun cancelExport() {
        exporter.cancel()
        _uiState.update { it.copy(exportState = ExportState.Cancelled) }
    }

    override fun onCleared() {
        exporter.cancel()
        super.onCleared()
    }

    class Factory(
        private val projectId: String,
        private val repository: ProjectRepository,
        private val context: Context,
        private val defaultExportConfig: ExportConfig,
        private val autoSaveEnabled: Boolean,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EditorViewModel(projectId, repository, context.applicationContext, defaultExportConfig, autoSaveEnabled) as T
    }
}
