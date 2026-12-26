package com.example.ui.screens.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalAppStrings
import com.example.media.MediaUtils
import com.example.model.AudioClip
import com.example.model.TextOverlay
import com.example.model.TransitionType
import com.example.model.VideoClip
import com.example.model.VideoProject
import com.example.ui.components.ClipThumbnailImage
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.CaptionAmberContainer
import com.example.ui.theme.CreatorCrimson
import com.example.ui.theme.EffectViolet
import com.example.ui.theme.EffectVioletContainer
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.StudioTealContainer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EditorTimeline(
    project: VideoProject,
    playheadMs: Long,
    isPlaying: Boolean,
    zoom: Float,
    selectedClipId: String?,
    selectedAudioId: String?,
    selectedTextId: String?,
    onSeek: (Long) -> Unit,
    onSelectClip: (String?) -> Unit,
    onSelectAudio: (String?) -> Unit,
    onSelectText: (String?) -> Unit,
    onTrimClip: (clipId: String, deltaStartMs: Long, deltaEndMs: Long) -> Unit,
    onTapAddClip: () -> Unit,
    onTapAddAudio: () -> Unit,
    onTapAddText: () -> Unit,
    onTapTransition: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val density = LocalDensity.current
    val pxPerSecond = remember(zoom, density) { with(density) { (68.dp * zoom).toPx() } }
    val dpPerSecond: Dp = 68.dp * zoom
    val totalDurationMs = project.totalDurationMs.coerceAtLeast(10_000L)
    val contentWidthDp = dpPerSecond * (totalDurationMs / 1000f)

    val scrollState: ScrollState = rememberScrollState()
    var programmaticScroll by remember { mutableStateOf(false) }

    // Sync timeline scroll position with playhead during playback or explicit seek
    LaunchedEffect(playheadMs, pxPerSecond, isPlaying) {
        val targetPx = ((playheadMs / 1000f) * pxPerSecond).roundToInt()
        if (abs(scrollState.value - targetPx) > (if (isPlaying) 2 else 6)) {
            programmaticScroll = true
            scrollState.scrollTo(targetPx.coerceIn(0, scrollState.maxValue.coerceAtLeast(0)))
            programmaticScroll = false
        }
    }

    // Scrubbing updates playheadMs when user drags timeline
    LaunchedEffect(scrollState, pxPerSecond, totalDurationMs) {
        snapshotFlow { scrollState.value to scrollState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { (scrollX, scrolling) ->
                if (scrolling && !programmaticScroll && pxPerSecond > 0f) {
                    val newMs = ((scrollX / pxPerSecond) * 1000f).toLong().coerceIn(0L, project.totalDurationMs)
                    onSeek(newMs)
                }
            }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0E1015)),
    ) {
        val halfViewport = maxWidth / 2

        Column(modifier = Modifier.fillMaxSize()) {
            // Scrollable multi-track container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .horizontalScroll(scrollState),
            ) {
                Row {
                    // Left padding so 00:00 aligns at center playhead
                    Spacer(Modifier.width(halfViewport))

                    Column(
                        modifier = Modifier
                            .width(contentWidthDp + 96.dp)
                            .fillMaxHeight()
                            .padding(bottom = 8.dp),
                    ) {
                        // 1. Time Ruler
                        TimeRuler(
                            totalDurationMs = totalDurationMs,
                            dpPerSecond = dpPerSecond,
                        )

                        Spacer(Modifier.height(6.dp))

                        // 2. Video Clip Track
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(62.dp),
                        ) {
                            project.videoClips.forEachIndexed { index, clip ->
                                val widthDp = (dpPerSecond * (clip.timelineDurationMs / 1000f))
                                    .coerceAtLeast(36.dp)
                                if (index > 0) {
                                    TransitionPillConnector(
                                        hasTransition = clip.transitionIn != TransitionType.NONE,
                                        onClick = { onTapTransition(clip.id) },
                                    )
                                }
                                VideoClipTimelineBlock(
                                    clip = clip,
                                    widthDp = widthDp,
                                    pxPerSecond = pxPerSecond,
                                    isSelected = clip.id == selectedClipId,
                                    onClick = {
                                        onSelectClip(if (clip.id == selectedClipId) null else clip.id)
                                    },
                                    onTrimStart = { deltaMs -> onTrimClip(clip.id, deltaMs, 0L) },
                                    onTrimEnd = { deltaMs -> onTrimClip(clip.id, 0L, deltaMs) },
                                )
                            }

                            Spacer(Modifier.width(10.dp))

                            // CapCut / YT Create signature "+" end-of-track clip button
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF1F2430),
                                border = BorderStroke(1.dp, Color(0xFF333B4C)),
                                modifier = Modifier
                                    .size(width = 48.dp, height = 52.dp)
                                    .clickable(onClick = onTapAddClip)
                                    .testTag("timeline_add_clip_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = strings.addMedia,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // 3. Text / Caption Track
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp),
                        ) {
                            if (project.textOverlays.isEmpty()) {
                                EmptyTrackBar(
                                    icon = Icons.Rounded.Title,
                                    label = strings.toolText,
                                    accent = CaptionAmber,
                                    onClick = onTapAddText,
                                )
                            } else {
                                project.textOverlays.forEach { overlay ->
                                    TextTrackBlock(
                                        overlay = overlay,
                                        dpPerSecond = dpPerSecond,
                                        isSelected = overlay.id == selectedTextId,
                                        onClick = { onSelectText(overlay.id) },
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // 4. Audio / Music Track
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                        ) {
                            if (project.audioClips.isEmpty()) {
                                EmptyTrackBar(
                                    icon = Icons.Rounded.MusicNote,
                                    label = strings.toolAudio,
                                    accent = StudioTeal,
                                    onClick = onTapAddAudio,
                                )
                            } else {
                                project.audioClips.forEach { audio ->
                                    AudioTrackBlock(
                                        audio = audio,
                                        dpPerSecond = dpPerSecond,
                                        isSelected = audio.id == selectedAudioId,
                                        onClick = { onSelectAudio(audio.id) },
                                    )
                                }
                            }
                        }

                        // 5. Effect Overlay Track (if any)
                        if (project.effectOverlays.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(24.dp),
                            ) {
                                project.effectOverlays.forEach { effect ->
                                    val startDp = dpPerSecond * (effect.startMs / 1000f)
                                    val widthDp = (dpPerSecond * (effect.durationMs / 1000f)).coerceAtLeast(48.dp)
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = EffectVioletContainer,
                                        border = BorderStroke(1.dp, EffectViolet.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .offset(x = startDp)
                                            .width(widthDp)
                                            .fillMaxHeight(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = EffectViolet,
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = effect.effectType.name.replace('_', ' '),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right padding so end of timeline can scroll to center playhead
                    Spacer(Modifier.width(halfViewport))
                }
            }
        }

        // Fixed Center Playhead Indicator Line
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .width(16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                // Top diamond knob
                val knob = Path().apply {
                    moveTo(cx, 0f)
                    lineTo(cx + 6.dp.toPx(), 6.dp.toPx())
                    lineTo(cx, 13.dp.toPx())
                    lineTo(cx - 6.dp.toPx(), 6.dp.toPx())
                    close()
                }
                drawPath(path = knob, color = CreatorCrimson)
                drawLine(
                    color = Color.White,
                    start = Offset(cx, 11.dp.toPx()),
                    end = Offset(cx, size.height),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
    }
}

@Composable
private fun TimeRuler(
    totalDurationMs: Long,
    dpPerSecond: Dp,
) {
    val totalSeconds = ((totalDurationMs / 1000L) + 1).toInt().coerceAtLeast(10)
    Row(
        modifier = Modifier
            .height(22.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (sec in 0..totalSeconds) {
            Box(modifier = Modifier.width(dpPerSecond)) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = MediaUtils.formatShortDuration(sec * 1000L),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = Color(0xFF7D8799),
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(6.dp)
                            .background(Color(0xFF475063)),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoClipTimelineBlock(
    clip: VideoClip,
    widthDp: Dp,
    pxPerSecond: Float,
    isSelected: Boolean,
    onClick: () -> Unit,
    onTrimStart: (Long) -> Unit,
    onTrimEnd: (Long) -> Unit,
) {
    Box(
        modifier = Modifier
            .width(widthDp)
            .height(58.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = if (isSelected) 2.2.dp else 1.dp,
                color = if (isSelected) Color.White else Color(0xFF333B4C),
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .testTag("timeline_clip_${clip.id}"),
    ) {
        // Filmstrip visual background
        ClipThumbnailImage(
            uri = clip.sourceUri.takeIf { it.isNotBlank() && clip.mediaType != com.example.model.MediaClipType.VIDEO },
            demoResName = clip.demoResName,
            contentDescription = clip.label,
        )

        // Subtle dark gradient scrim for readable badges
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x45000000)),
        )

        // Clip label & duration badge
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isSelected) 12.dp else 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (clip.isMuted) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                }
                Text(
                    text = clip.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xAA0A0B0E),
                ) {
                    Text(
                        text = MediaUtils.formatTimecode(clip.timelineDurationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                if (abs(clip.speed - 1f) > 0.05f) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = CreatorCrimson,
                    ) {
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.1f", clip.speed)}x",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }

        // Left & Right Trim Handles when clip is selected
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(Color.White)
                    .pointerInput(clip.id, pxPerSecond) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount / pxPerSecond.coerceAtLeast(1f)) * 1000f * clip.speed).toLong()
                            onTrimStart(deltaMs)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(Color.Black),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(Color.White)
                    .pointerInput(clip.id, pxPerSecond) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount / pxPerSecond.coerceAtLeast(1f)) * 1000f * clip.speed).toLong()
                            onTrimEnd(deltaMs)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(Color.Black),
                )
            }
        }
    }
}

@Composable
private fun TransitionPillConnector(
    hasTransition: Boolean,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(18.dp)
            .height(58.dp)
            .clickable(onClick = onClick),
    ) {
        Surface(
            shape = RoundedCornerShape(5.dp),
            color = if (hasTransition) CreatorCrimson else Color(0xFF282E3A),
            modifier = Modifier.size(16.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

@Composable
private fun TextTrackBlock(
    overlay: TextOverlay,
    dpPerSecond: Dp,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val startDp = dpPerSecond * (overlay.startMs / 1000f)
    val widthDp = (dpPerSecond * (overlay.durationMs / 1000f)).coerceAtLeast(52.dp)
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = CaptionAmberContainer,
        border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, if (isSelected) Color.White else CaptionAmber),
        modifier = Modifier
            .offset(x = startDp)
            .width(widthDp)
            .fillMaxHeight()
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Title,
                contentDescription = null,
                tint = CaptionAmber,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = overlay.text,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AudioTrackBlock(
    audio: AudioClip,
    dpPerSecond: Dp,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val startDp = dpPerSecond * (audio.startMs / 1000f)
    val widthDp = (dpPerSecond * (audio.durationMs / 1000f)).coerceAtLeast(72.dp)
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = StudioTealContainer,
        border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, if (isSelected) Color.White else StudioTeal),
        modifier = Modifier
            .offset(x = startDp)
            .width(widthDp)
            .fillMaxHeight()
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Crisp procedural audio waveform bars
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp)) {
                val barW = 2.5.dp.toPx()
                val gap = 2.5.dp.toPx()
                val count = (size.width / (barW + gap)).toInt().coerceAtLeast(1)
                for (i in 0 until count) {
                    val norm = abs(sin((i + audio.waveformSeed) * 0.45)).toFloat()
                    val h = (size.height * (0.2f + 0.72f * norm)).coerceAtLeast(4f)
                    val x = i * (barW + gap)
                    drawRoundRect(
                        color = if (audio.isMuted) Color.Gray.copy(alpha = 0.4f) else StudioTeal.copy(alpha = 0.55f),
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = audio.title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EmptyTrackBar(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = Color(0xFF171B23),
        border = BorderStroke(1.dp, Color(0xFF252B37)),
        modifier = Modifier
            .width(180.dp)
            .fillMaxHeight()
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "+ $label",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color(0xFF9AA3B2),
                maxLines = 1,
            )
        }
    }
}
