package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.LocalAppStrings
import com.example.media.MediaUtils
import com.example.model.AudioTrackKind
import com.example.ui.components.StudioToolButton
import com.example.ui.screens.editor.EditorPreviewStage
import com.example.ui.screens.editor.EditorTimeline
import com.example.ui.screens.editor.EditorToolPanelContainer
import com.example.ui.screens.editor.ExportSheet
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.CreatorCrimson
import com.example.ui.theme.EffectViolet
import com.example.ui.theme.StudioTeal
import com.example.viewmodel.EditorToolPanel
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.delay

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onNavigateBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var pendingAudioKind by remember { mutableStateOf(AudioTrackKind.MUSIC) }

    // Zero-permission Photo Picker for videos & images
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addMediaFromUris(uris)
    }

    // SAF Audio Picker for user's own real Music or SFX files (no synthetic built-in audio!)
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.addAudioFromUri(uri, pendingAudioKind)
    }

    BackHandler {
        if (state.activePanel != EditorToolPanel.NONE) {
            viewModel.setActivePanel(EditorToolPanel.NONE)
        } else {
            viewModel.saveNow()
            onNavigateBack()
        }
    }

    // Playback frame ticker driving playhead smoothly
    LaunchedEffect(state.isPlaying, state.project?.totalDurationMs) {
        if (state.isPlaying) {
            var lastTime = System.nanoTime()
            while (true) {
                delay(16L)
                val now = System.nanoTime()
                val deltaMs = ((now - lastTime) / 1_000_000L).coerceIn(1L, 80L)
                lastTime = now
                val maxDur = state.project?.totalDurationMs ?: 0L
                val next = state.playheadMs + deltaMs
                if (next >= maxDur) {
                    viewModel.setPlayheadMs(maxDur)
                    viewModel.setPlaying(false)
                    break
                } else {
                    viewModel.setPlayheadMs(next)
                }
            }
        }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissToast()
    }

    Scaffold(
        containerColor = Color(0xFF0A0B0E),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val project = state.project
        if (state.isLoading || project == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = CreatorCrimson)
            }
            return@Scaffold
        }

        val activeClip = state.selectedClipId?.let { id ->
            project.videoClips.firstOrNull { it.id == id }
        } ?: project.findClipAt(state.playheadMs)?.second

        val activeAudio = state.selectedAudioId?.let { id ->
            project.audioClips.firstOrNull { it.id == id }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0B0E))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // 1. TOP STUDIO HEADER BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(Color(0xFF0E1015))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        viewModel.saveNow()
                        onNavigateBack()
                    },
                    modifier = Modifier.testTag("editor_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = strings.navHome,
                        tint = Color.White,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            renameDraft = project.title
                            showRenameDialog = true
                        }
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${project.aspectRatio.label} • ${state.exportConfig.resolution.label} • ${state.exportConfig.fps}fps",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8C96A8),
                    )
                }

                IconButton(
                    onClick = viewModel::undo,
                    enabled = state.canUndo,
                    modifier = Modifier.testTag("editor_undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = strings.undo,
                        tint = if (state.canUndo) Color.White else Color.White.copy(alpha = 0.28f),
                    )
                }

                IconButton(
                    onClick = viewModel::redo,
                    enabled = state.canRedo,
                    modifier = Modifier.testTag("editor_redo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = strings.redo,
                        tint = if (state.canRedo) Color.White else Color.White.copy(alpha = 0.28f),
                    )
                }

                Spacer(Modifier.width(4.dp))

                Button(
                    onClick = { viewModel.setShowExportSheet(true) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CreatorCrimson,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("editor_export_button"),
                ) {
                    Text(
                        text = strings.export,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }

            // 2. LIVE PREVIEW STAGE
            EditorPreviewStage(
                project = project,
                playheadMs = state.playheadMs,
                isPlaying = state.isPlaying,
                selectedTextId = state.selectedTextId,
                onSelectText = { viewModel.selectText(it) },
                onMoveText = { id, x, y -> viewModel.updateTextPosition(id, x, y) },
                onTapAddFirstClip = {
                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
                onTapStage = {
                    if (state.selectedClipId != null || state.activePanel != EditorToolPanel.NONE) {
                        viewModel.selectClip(null)
                    } else {
                        viewModel.togglePlaying()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            // 3. PLAYBACK CONTROLS & TIMECODE STRIP
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Color(0xFF101319))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = MediaUtils.formatTimecode(state.playheadMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = " / ${MediaUtils.formatTimecode(project.totalDurationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7E8799),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.setPlayheadMs(0L) }) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = CreatorCrimson,
                        modifier = Modifier
                            .size(38.dp)
                            .clickable(onClick = viewModel::togglePlaying)
                            .testTag("editor_play_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) strings.pause else strings.play,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.setPlayheadMs(project.totalDurationMs) }) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val nextZoom = when {
                            state.timelineZoom < 1.2f -> 1.6f
                            state.timelineZoom < 2.0f -> 2.3f
                            else -> 0.85f
                        }
                        viewModel.setZoom(nextZoom)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "Zoom",
                        tint = StudioTeal,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            HorizontalDivider(color = Color(0xFF1E222C))

            // 4. MULTI-TRACK TIMELINE
            EditorTimeline(
                project = project,
                playheadMs = state.playheadMs,
                isPlaying = state.isPlaying,
                zoom = state.timelineZoom,
                selectedClipId = state.selectedClipId,
                selectedAudioId = state.selectedAudioId,
                selectedTextId = state.selectedTextId,
                onSeek = { ms ->
                    if (state.isPlaying) viewModel.setPlaying(false)
                    viewModel.setPlayheadMs(ms)
                },
                onSelectClip = viewModel::selectClip,
                onSelectAudio = viewModel::selectAudio,
                onSelectText = viewModel::selectText,
                onTrimClip = viewModel::trimClip,
                onTapAddClip = {
                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
                onTapAddAudio = {
                    viewModel.setActivePanel(EditorToolPanel.AUDIO)
                },
                onTapAddText = {
                    viewModel.openNewTextOverlay(strings.defaultCaptionText)
                },
                onTapTransition = { clipId ->
                    viewModel.selectClip(clipId)
                    viewModel.setActivePanel(EditorToolPanel.TRANSITION)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp),
            )

            // 5. ANIMATED CONTEXTUAL TOOL PANEL TRAY
            AnimatedVisibility(
                visible = state.activePanel != EditorToolPanel.NONE,
                enter = slideInVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    initialOffsetY = { it / 2 },
                ) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            ) {
                EditorToolPanelContainer(
                    panel = state.activePanel,
                    activeClip = activeClip,
                    activeAudio = activeAudio,
                    editingText = state.editingTextOverlay,
                    currentRatio = project.aspectRatio,
                    audioClips = project.audioClips,
                    onSpeedChange = { speed -> viewModel.updateSelectedClip(saveToUndo = false) { it.copy(speed = speed) } },
                    onVolumeChange = { vol, muted ->
                        viewModel.updateSelectedClip(saveToUndo = false) { it.copy(volume = vol, isMuted = muted) }
                    },
                    onFilterChange = { preset -> viewModel.updateSelectedClip { it.copy(filterPreset = preset) } },
                    onApplyFilterAll = viewModel::applyFilterToAll,
                    onAdjustChange = { adj -> viewModel.adjustSelectedClip(saveToUndo = false) { adj } },
                    onRatioChange = viewModel::setAspectRatio,
                    onTransitionChange = { trans -> viewModel.updateSelectedClip { it.copy(transitionIn = trans) } },
                    onAnimationChange = { anim, dur ->
                        viewModel.updateSelectedClip(saveToUndo = false) {
                            it.copy(animation = anim, animationDurationMs = dur)
                        }
                    },
                    onEffectChange = viewModel::setProjectEffectAtPlayhead,
                    onPickAudioFile = { kind ->
                        pendingAudioKind = kind
                        audioPicker.launch(arrayOf("audio/*"))
                    },
                    onAudioUpdate = viewModel::updateAudioClip,
                    onDeleteAudio = viewModel::deleteAudioClip,
                    onSaveText = viewModel::saveTextOverlay,
                    onDeleteText = viewModel::deleteTextOverlay,
                    onClose = { viewModel.setActivePanel(EditorToolPanel.NONE) },
                )
            }

            HorizontalDivider(color = Color(0xFF1F2430))

            // 6. BOTTOM CONTEXTUAL HORIZONTAL TOOLBAR (YT Create / CapCut Pro signature strip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF11141B))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val clipSelected = state.selectedClipId != null

                if (clipSelected) {
                    StudioToolButton(
                        icon = Icons.Rounded.ContentCut,
                        label = strings.toolSplit,
                        onClick = { viewModel.splitAtPlayhead(strings.splitTooShort) },
                        testTag = "tool_split",
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.Animation,
                        label = strings.toolAnimation,
                        isActive = state.activePanel == EditorToolPanel.ANIMATION,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.ANIMATION) },
                        testTag = "tool_animation",
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.SwapHoriz,
                        label = strings.toolTransition,
                        isActive = state.activePanel == EditorToolPanel.TRANSITION,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.TRANSITION) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.Speed,
                        label = strings.toolSpeed,
                        isActive = state.activePanel == EditorToolPanel.SPEED,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.SPEED) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.VolumeUp,
                        label = strings.toolVolume,
                        isActive = state.activePanel == EditorToolPanel.VOLUME,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.VOLUME) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.PhotoFilter,
                        label = strings.toolFilter,
                        isActive = state.activePanel == EditorToolPanel.FILTER,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.FILTER) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.Tune,
                        label = strings.toolAdjust,
                        isActive = state.activePanel == EditorToolPanel.ADJUST,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.ADJUST) },
                    )
                    StudioToolButton(
                        icon = Icons.AutoMirrored.Rounded.RotateRight,
                        label = strings.toolRotate,
                        onClick = {
                            viewModel.updateSelectedClip { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
                        },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.Flip,
                        label = strings.toolFlip,
                        onClick = {
                            viewModel.updateSelectedClip { it.copy(isFlippedH = !it.isFlippedH) }
                        },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.ContentCopy,
                        label = strings.toolDuplicate,
                        onClick = viewModel::duplicateSelectedClip,
                    )
                    StudioToolButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        label = strings.toolMoveLeft,
                        onClick = { viewModel.moveSelectedClip(-1) },
                    )
                    StudioToolButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        label = strings.toolMoveRight,
                        onClick = { viewModel.moveSelectedClip(1) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.DeleteOutline,
                        label = strings.toolDelete,
                        tint = CreatorCrimson,
                        onClick = viewModel::deleteSelectedClip,
                    )
                } else {
                    StudioToolButton(
                        icon = Icons.Rounded.ContentCut,
                        label = strings.toolSplit,
                        onClick = { viewModel.splitAtPlayhead(strings.splitTooShort) },
                        testTag = "tool_split_global",
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.AddPhotoAlternate,
                        label = strings.toolOverlay,
                        onClick = {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.Animation,
                        label = strings.toolAnimation,
                        isActive = state.activePanel == EditorToolPanel.ANIMATION,
                        tint = if (state.activePanel == EditorToolPanel.ANIMATION) CreatorCrimson else EffectViolet,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.ANIMATION) },
                        testTag = "tool_animation_global",
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.SwapHoriz,
                        label = strings.toolTransition,
                        isActive = state.activePanel == EditorToolPanel.TRANSITION,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.TRANSITION) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.MusicNote,
                        label = strings.toolAudio,
                        tint = if (state.activePanel == EditorToolPanel.AUDIO) CreatorCrimson else StudioTeal,
                        isActive = state.activePanel == EditorToolPanel.AUDIO,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.AUDIO) },
                        testTag = "tool_audio",
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.Title,
                        label = strings.toolText,
                        tint = if (state.activePanel == EditorToolPanel.TEXT_EDIT) CreatorCrimson else CaptionAmber,
                        isActive = state.activePanel == EditorToolPanel.TEXT_EDIT,
                        onClick = { viewModel.openNewTextOverlay(strings.defaultCaptionText) },
                        testTag = "tool_text",
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.AutoAwesome,
                        label = strings.toolEffects,
                        isActive = state.activePanel == EditorToolPanel.EFFECTS,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.EFFECTS) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.PhotoFilter,
                        label = strings.toolFilter,
                        isActive = state.activePanel == EditorToolPanel.FILTER,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.FILTER) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.Tune,
                        label = strings.toolAdjust,
                        isActive = state.activePanel == EditorToolPanel.ADJUST,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.ADJUST) },
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.AspectRatio,
                        label = strings.toolRatio,
                        isActive = state.activePanel == EditorToolPanel.RATIO,
                        onClick = { viewModel.setActivePanel(EditorToolPanel.RATIO) },
                    )
                }
            }
        }
    }

    if (state.showExportSheet && state.project != null) {
        ExportSheet(
            totalDurationMs = state.project!!.totalDurationMs,
            config = state.exportConfig,
            exportState = state.exportState,
            onConfigChange = viewModel::updateExportConfig,
            onStartExport = viewModel::startExport,
            onCancelExport = viewModel::cancelExport,
            onDismiss = { viewModel.setShowExportSheet(false) },
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(strings.renameProjectTitle) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameProject(renameDraft)
                        showRenameDialog = false
                    },
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text(strings.cancel) }
            },
        )
    }
}
