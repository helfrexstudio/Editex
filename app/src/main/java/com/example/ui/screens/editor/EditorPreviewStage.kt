package com.example.ui.screens.editor

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.i18n.LocalAppStrings
import com.example.media.MediaUtils
import com.example.model.ClipAnimation
import com.example.model.MediaClipType
import com.example.model.TextOverlay
import com.example.model.TextStylePreset
import com.example.model.TransitionType
import com.example.model.VideoEffectType
import com.example.model.VideoProject
import com.example.ui.theme.CreatorCrimson
import com.example.ui.theme.StudioTeal
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(UnstableApi::class)
@Composable
fun EditorPreviewStage(
    project: VideoProject,
    playheadMs: Long,
    isPlaying: Boolean,
    selectedTextId: String?,
    onSelectText: (String) -> Unit,
    onMoveText: (String, Float, Float) -> Unit,
    onTapAddFirstClip: () -> Unit,
    onTapStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val activeMatch = remember(project.videoClips, playheadMs) { project.findClipAt(playheadMs) }
    val activeIndex = activeMatch?.first ?: -1
    val activeClip = activeMatch?.second
    val clipStartMs = if (activeIndex >= 0) project.clipStartOffsetMs(activeIndex) else 0L
    val localTimeMs = (playheadMs - clipStartMs).coerceAtLeast(0L)
    val clipDuration = activeClip?.timelineDurationMs?.coerceAtLeast(1L) ?: 1L
    val progress = (localTimeMs.toFloat() / clipDuration.toFloat()).coerceIn(0f, 1f)

    // Real ExoPlayer instance for VIDEO clips
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    var loadedVideoClipId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    // Keep ExoPlayer synced to active video clip
    LaunchedEffect(activeClip?.id, activeClip?.sourceUri, activeClip?.trimStartMs, activeClip?.trimEndMs) {
        if (activeClip != null && activeClip.mediaType == MediaClipType.VIDEO && activeClip.sourceUri.isNotBlank()) {
            if (loadedVideoClipId != activeClip.id) {
                loadedVideoClipId = activeClip.id
                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(activeClip.sourceUri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(activeClip.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(activeClip.trimEndMs.coerceAtLeast(activeClip.trimStartMs + 250L))
                            .build(),
                    )
                    .build()
                exoPlayer.setMediaItem(mediaItem)
                exoPlayer.prepare()
            }
        } else {
            exoPlayer.pause()
        }
    }

    LaunchedEffect(activeClip?.speed, activeClip?.volume, activeClip?.isMuted, isPlaying, activeClip?.mediaType) {
        if (activeClip != null && activeClip.mediaType == MediaClipType.VIDEO) {
            exoPlayer.setPlaybackSpeed(activeClip.speed.coerceIn(0.25f, 4f))
            exoPlayer.volume = if (activeClip.isMuted) 0f else activeClip.volume.coerceIn(0f, 1f)
            exoPlayer.playWhenReady = isPlaying
        } else {
            exoPlayer.playWhenReady = false
        }
    }

    LaunchedEffect(playheadMs, isPlaying, activeClip?.id) {
        if (activeClip != null && activeClip.mediaType == MediaClipType.VIDEO) {
            val targetMs = (localTimeMs * activeClip.speed).toLong().coerceAtLeast(0L)
            if (!isPlaying || abs(exoPlayer.currentPosition - targetMs) > 380L) {
                exoPlayer.seekTo(targetMs)
            }
        }
    }

    // Separate Audio Track player (first active unmuted audio clip)
    val audioPlayer = remember { ExoPlayer.Builder(context).build() }
    var loadedAudioUri by remember { mutableStateOf<String?>(null) }
    val activeAudio = remember(project.audioClips, playheadMs) {
        project.audioClips.firstOrNull { playheadMs in it.startMs..(it.startMs + it.durationMs) }
    }
    DisposableEffect(Unit) {
        onDispose { audioPlayer.release() }
    }
    LaunchedEffect(activeAudio?.id, activeAudio?.uri, activeAudio?.volume, activeAudio?.isMuted, isPlaying) {
        if (activeAudio != null && activeAudio.uri.isNotBlank()) {
            if (loadedAudioUri != activeAudio.uri) {
                loadedAudioUri = activeAudio.uri
                audioPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(activeAudio.uri)))
                audioPlayer.prepare()
            }
            audioPlayer.volume = if (activeAudio.isMuted) 0f else activeAudio.volume.coerceIn(0f, 1f)
            val targetMs = (playheadMs - activeAudio.startMs + activeAudio.trimStartMs).coerceAtLeast(0L)
            if (!isPlaying || abs(audioPlayer.currentPosition - targetMs) > 500L) {
                audioPlayer.seekTo(targetMs)
            }
            audioPlayer.playWhenReady = isPlaying
        } else {
            audioPlayer.playWhenReady = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060709))
            .clickable(onClick = onTapStage),
        contentAlignment = Alignment.Center,
    ) {
        if (project.videoClips.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onTapAddFirstClip)
                    .padding(24.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.size(62.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = strings.addMedia,
                            tint = CreatorCrimson,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = strings.noClipsHint,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.tapToAddFirstClip,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
            return@Box
        }

        // Aspect ratio locked preview canvas
        BoxWithConstraints(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .aspectRatio(project.aspectRatio.floatRatio, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black),
        ) {
            val canvasWidthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
            val canvasHeightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)

            if (activeClip != null) {
                // Compute transition progress (first 550ms of clip)
                val transProgress = (localTimeMs / 550f).coerceIn(0f, 1f)
                val easedTrans = 1f - (1f - transProgress).pow(3)
                val transitionAlpha = when (activeClip.transitionIn) {
                    TransitionType.CROSS_FADE, TransitionType.DIP_BLACK -> easedTrans
                    else -> 1f
                }
                val transitionScale = when (activeClip.transitionIn) {
                    TransitionType.ZOOM_IN -> 1.24f - (0.24f * easedTrans)
                    TransitionType.SPIN_ZOOM -> 0.55f + (0.45f * easedTrans)
                    else -> 1f
                }
                val transitionRotation = when (activeClip.transitionIn) {
                    TransitionType.SPIN_ZOOM -> (1f - easedTrans) * -32f
                    else -> 0f
                }
                val transitionOffsetX = when (activeClip.transitionIn) {
                    TransitionType.SLIDE_LEFT -> (1f - easedTrans) * canvasWidthPx * 0.55f
                    TransitionType.SLIDE_RIGHT -> -(1f - easedTrans) * canvasWidthPx * 0.55f
                    else -> 0f
                }
                val whiteFlashAlpha = when (activeClip.transitionIn) {
                    TransitionType.FLASH_WHITE -> if (localTimeMs < 320L) (1f - localTimeMs / 320f) * 0.88f else 0f
                    else -> 0f
                }

                // Compute clip Animation (IN + LOOP animations)
                val animDur = activeClip.animationDurationMs.coerceIn(250L, 3000L).toFloat()
                val animP = (localTimeMs / animDur).coerceIn(0f, 1f)
                val easeOut = 1f - (1f - animP).pow(3)
                val bounceP = if (animP < 1f) {
                    1f + sin(animP * PI * 2.5).toFloat() * (1f - animP) * 0.16f
                } else 1f

                val animAlpha = when (activeClip.animation) {
                    ClipAnimation.FADE_IN -> easeOut
                    else -> 1f
                }
                val animScale = when (activeClip.animation) {
                    ClipAnimation.ZOOM_POP -> 0.72f + 0.28f * easeOut
                    ClipAnimation.BOUNCE -> bounceP
                    ClipAnimation.PULSE_LOOP -> 1f + 0.055f * abs(sin(playheadMs / 420.0)).toFloat()
                    ClipAnimation.SPIN_IN -> 0.4f + 0.6f * easeOut
                    else -> 1f
                }
                val animOffsetY = when (activeClip.animation) {
                    ClipAnimation.SLIDE_UP -> (1f - easeOut) * canvasHeightPx * 0.35f
                    ClipAnimation.SLIDE_DOWN -> -(1f - easeOut) * canvasHeightPx * 0.35f
                    else -> 0f
                }
                val animRotation = when (activeClip.animation) {
                    ClipAnimation.SPIN_IN -> (1f - easeOut) * -28f
                    else -> 0f
                }
                val animShakeX = when (activeClip.animation) {
                    ClipAnimation.SHAKE_LOOP -> sin(playheadMs / 55.0).toFloat() * 10f
                    else -> 0f
                }

                // Compute active effect overlay or clip effect
                val activeOverlayEffect = project.effectOverlays
                    .firstOrNull { playheadMs in it.startMs..(it.startMs + it.durationMs) }?.effectType
                    ?: activeClip.effectType

                val effectScale = when (activeOverlayEffect) {
                    VideoEffectType.ZOOM_PULSE -> 1.0f + 0.06f * sin(progress * Math.PI * 2f).toFloat().coerceAtLeast(0f)
                    else -> 1f
                }
                val effectFadeAlpha = when (activeOverlayEffect) {
                    VideoEffectType.FADE_IN -> (localTimeMs / 800f).coerceIn(0.15f, 1f)
                    else -> 1f
                }
                val effectShakeX = when (activeOverlayEffect) {
                    VideoEffectType.SLOW_SHAKE -> sin(playheadMs / 75.0).toFloat() * 6f
                    else -> 0f
                }
                val effectFlashAlpha = maxOf(
                    whiteFlashAlpha,
                    when (activeOverlayEffect) {
                        VideoEffectType.FILM_FLASH -> if (localTimeMs < 240L) (1f - localTimeMs / 240f) * 0.6f else 0f
                        else -> 0f
                    },
                )
                val vignetteStrength = maxOf(
                    activeClip.adjustments.vignette,
                    if (activeOverlayEffect == VideoEffectType.VIGNETTE_GLOW) 0.55f else 0f,
                )

                val kenBurnsScale = if (activeClip.mediaType != MediaClipType.VIDEO) {
                    1.0f + (0.08f * progress)
                } else 1f

                val colorMatrix = remember(activeClip.filterPreset, activeClip.adjustments) {
                    MediaUtils.buildColorMatrix(activeClip.filterPreset, activeClip.adjustments)
                }

                val transformModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val combinedScale = kenBurnsScale * transitionScale * animScale * effectScale
                        scaleX = combinedScale * if (activeClip.isFlippedH) -1f else 1f
                        scaleY = combinedScale
                        rotationZ = activeClip.rotationDegrees.toFloat() + transitionRotation + animRotation
                        translationX = transitionOffsetX + animShakeX + effectShakeX
                        translationY = animOffsetY
                        alpha = (transitionAlpha * animAlpha * effectFadeAlpha).coerceIn(0f, 1f)
                    }

                if (activeClip.mediaType == MediaClipType.VIDEO && activeClip.sourceUri.isNotBlank()) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                player = exoPlayer
                            }
                        },
                        update = { view ->
                            if (view.player !== exoPlayer) view.player = exoPlayer
                        },
                        modifier = transformModifier,
                    )
                } else {
                    val isPreview = LocalInspectionMode.current
                    val model: Any = if (activeClip.sourceUri.isNotBlank()) {
                        activeClip.sourceUri
                    } else {
                        MediaUtils.resolveDemoDrawable(activeClip.demoResName)
                    }
                    val fallbackPainter = if (isPreview) {
                        painterResource(MediaUtils.resolveDemoDrawable(activeClip.demoResName))
                    } else null

                    AsyncImage(
                        model = model,
                        contentDescription = activeClip.label,
                        placeholder = fallbackPainter,
                        error = fallbackPainter,
                        colorFilter = ColorFilter.colorMatrix(colorMatrix),
                        contentScale = ContentScale.Crop,
                        modifier = transformModifier,
                    )
                }

                // Flash overlay effect
                if (effectFlashAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = effectFlashAlpha)),
                    )
                }

                // Subtle vignette grading overlay
                if (vignetteStrength > 0.02f) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = (vignetteStrength * 0.85f).coerceIn(0f, 0.9f)),
                                ),
                                radius = size.maxDimension * 0.72f,
                            ),
                        )
                    }
                }
            }

            // Active Text / Caption Overlays (draggable!)
            val visibleTexts = project.textOverlays.filter {
                playheadMs in it.startMs..(it.startMs + it.durationMs)
            }
            visibleTexts.forEach { overlay ->
                DraggableTextOverlayItem(
                    overlay = overlay,
                    isSelected = overlay.id == selectedTextId,
                    canvasWidthPx = canvasWidthPx,
                    canvasHeightPx = canvasHeightPx,
                    onClick = { onSelectText(overlay.id) },
                    onMoved = { nx, ny -> onMoveText(overlay.id, nx, ny) },
                )
            }
        }
    }
}

@Composable
private fun DraggableTextOverlayItem(
    overlay: TextOverlay,
    isSelected: Boolean,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    onClick: () -> Unit,
    onMoved: (Float, Float) -> Unit,
) {
    var dragX by remember(overlay.id, overlay.positionX) { mutableFloatStateOf(overlay.positionX) }
    var dragY by remember(overlay.id, overlay.positionY) { mutableFloatStateOf(overlay.positionY) }

    val textColor = Color(overlay.textColorHex.toInt())
    val bgColor = if (overlay.bgEnabled) Color(overlay.bgColorHex.toInt()) else Color.Transparent

    val style = when (overlay.stylePreset) {
        TextStylePreset.BOLD_CREATOR -> TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.ExtraBold,
            fontSize = overlay.fontSizeSp.sp,
            color = textColor,
            shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), blurRadius = 8f),
        )
        TextStylePreset.SUBTITLE_PILL -> TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.SemiBold,
            fontSize = (overlay.fontSizeSp * 0.9f).sp,
            color = textColor,
        )
        TextStylePreset.CINEMA_SERIF -> TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            fontStyle = FontStyle.Italic,
            fontSize = overlay.fontSizeSp.sp,
            letterSpacing = 1.4.sp,
            color = textColor,
            shadow = Shadow(color = Color.Black.copy(alpha = 0.85f), blurRadius = 10f),
        )
        TextStylePreset.NEON_GLOW -> TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = overlay.fontSizeSp.sp,
            letterSpacing = 0.8.sp,
            color = textColor,
            shadow = Shadow(color = StudioTeal.copy(alpha = 0.9f), blurRadius = 18f),
        )
        TextStylePreset.MONO_TECH -> TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = (overlay.fontSizeSp * 0.88f).sp,
            letterSpacing = 0.5.sp,
            color = textColor,
        )
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = ((dragX - 0.5f) * canvasWidthPx).roundToInt(),
                    y = ((dragY - 0.5f) * canvasHeightPx).roundToInt(),
                )
            }
            .fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .then(
                    if (isSelected) Modifier.border(1.5.dp, CreatorCrimson, RoundedCornerShape(8.dp))
                    else Modifier,
                )
                .background(bgColor)
                .pointerInput(overlay.id, canvasWidthPx, canvasHeightPx) {
                    detectDragGestures(
                        onDragEnd = { onMoved(dragX, dragY) },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragX = (dragX + dragAmount.x / canvasWidthPx).coerceIn(0.12f, 0.88f)
                            dragY = (dragY + dragAmount.y / canvasHeightPx).coerceIn(0.12f, 0.88f)
                        },
                    )
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = overlay.text,
                style = style,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(1f),
            )
        }
    }
}
