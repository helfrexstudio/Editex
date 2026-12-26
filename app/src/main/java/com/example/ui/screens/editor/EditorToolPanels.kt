package com.example.ui.screens.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.media.MediaUtils
import com.example.model.AspectRatioOption
import com.example.model.AudioClip
import com.example.model.AudioTrackKind
import com.example.model.ClipAnimation
import com.example.model.ColorAdjustments
import com.example.model.FilterPreset
import com.example.model.TextOverlay
import com.example.model.TextStylePreset
import com.example.model.TransitionType
import com.example.model.VideoClip
import com.example.model.VideoEffectType
import com.example.ui.components.AspectRatioGlyph
import com.example.ui.components.StudioSliderRow
import com.example.ui.theme.CreatorCrimson
import com.example.ui.theme.EffectViolet
import com.example.ui.theme.StudioTeal
import com.example.viewmodel.EditorToolPanel
import java.util.Locale

@Composable
fun EditorToolPanelContainer(
    panel: EditorToolPanel,
    activeClip: VideoClip?,
    activeAudio: AudioClip?,
    editingText: TextOverlay?,
    currentRatio: AspectRatioOption,
    audioClips: List<AudioClip>,
    onSpeedChange: (Float) -> Unit,
    onVolumeChange: (Float, Boolean) -> Unit,
    onFilterChange: (FilterPreset) -> Unit,
    onApplyFilterAll: (FilterPreset) -> Unit,
    onAdjustChange: (ColorAdjustments) -> Unit,
    onRatioChange: (AspectRatioOption) -> Unit,
    onTransitionChange: (TransitionType) -> Unit,
    onAnimationChange: (ClipAnimation, Long) -> Unit,
    onEffectChange: (VideoEffectType) -> Unit,
    onPickAudioFile: (AudioTrackKind) -> Unit,
    onAudioUpdate: (String, (AudioClip) -> AudioClip) -> Unit,
    onDeleteAudio: (String) -> Unit,
    onSaveText: (TextOverlay) -> Unit,
    onDeleteText: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current

    Surface(
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = Color(0xFF15181F),
        border = BorderStroke(1.dp, Color(0xFF282E3A)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            when (panel) {
                EditorToolPanel.SPEED -> {
                    val speed = activeClip?.speed ?: 1f
                    PanelHeader(
                        title = strings.toolSpeed,
                        onClose = onClose,
                        trailingAction = {
                            TextButton(onClick = { onSpeedChange(1f) }) { Text(strings.reset) }
                        },
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)) { preset ->
                            val selected = kotlin.math.abs(speed - preset) < 0.05f
                            FilterChipPill(
                                text = "${String.format(Locale.US, if (preset % 1f == 0f) "%.0f" else "%.2g", preset)}x",
                                selected = selected,
                                onClick = { onSpeedChange(preset) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    StudioSliderRow(
                        label = strings.toolSpeed,
                        value = speed,
                        valueRange = 0.25f..4f,
                        valueText = "${String.format(Locale.US, "%.2f", speed)}x",
                        onValueChange = onSpeedChange,
                    )
                }

                EditorToolPanel.VOLUME -> {
                    val vol = activeClip?.volume ?: 1f
                    val muted = activeClip?.isMuted ?: false
                    PanelHeader(title = strings.toolVolume, onClose = onClose)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IconButton(onClick = { onVolumeChange(vol, !muted) }) {
                            Icon(
                                imageVector = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = if (muted) strings.unmute else strings.mute,
                                tint = if (muted) CreatorCrimson else StudioTeal,
                            )
                        }
                        StudioSliderRow(
                            label = if (muted) strings.mute else strings.audioVolumeLabel,
                            value = if (muted) 0f else vol,
                            valueRange = 0f..2f,
                            valueText = "${(if (muted) 0f else vol * 100f).toInt()}%",
                            onValueChange = { onVolumeChange(it, false) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                EditorToolPanel.FILTER -> {
                    val current = activeClip?.filterPreset ?: FilterPreset.NONE
                    PanelHeader(
                        title = strings.toolFilter,
                        onClose = onClose,
                        trailingAction = {
                            TextButton(onClick = { onApplyFilterAll(current) }) {
                                Text(strings.applyAll, color = StudioTeal)
                            }
                        },
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(FilterPreset.entries) { preset ->
                            val selected = preset == current
                            val previewPainter = if (LocalInspectionMode.current) {
                                painterResource(MediaUtils.resolveDemoDrawable(activeClip?.demoResName))
                            } else null
                            val model: Any = activeClip?.sourceUri?.takeIf { it.isNotBlank() && activeClip.mediaType == com.example.model.MediaClipType.IMAGE }
                                ?: MediaUtils.resolveDemoDrawable(activeClip?.demoResName)
                            val matrix = remember(preset) {
                                MediaUtils.buildColorMatrix(preset, ColorAdjustments())
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(64.dp)
                                    .clickable { onFilterChange(preset) },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) CreatorCrimson else Color(0xFF2D3340),
                                            shape = RoundedCornerShape(12.dp),
                                        ),
                                ) {
                                    AsyncImage(
                                        model = model,
                                        contentDescription = preset.localizedLabel(strings),
                                        placeholder = previewPainter,
                                        error = previewPainter,
                                        colorFilter = ColorFilter.colorMatrix(matrix),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = preset.localizedLabel(strings),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) CreatorCrimson else Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                EditorToolPanel.ADJUST -> {
                    val adj = activeClip?.adjustments ?: ColorAdjustments()
                    PanelHeader(
                        title = strings.toolAdjust,
                        onClose = onClose,
                        trailingAction = {
                            TextButton(onClick = { onAdjustChange(ColorAdjustments()) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.reset)
                            }
                        },
                    )
                    Column(
                        modifier = Modifier
                            .height(172.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        StudioSliderRow(
                            label = strings.adjBrightness,
                            value = adj.brightness,
                            valueRange = -0.8f..0.8f,
                            valueText = String.format(Locale.US, "%+.0f", adj.brightness * 100),
                            onValueChange = { onAdjustChange(adj.copy(brightness = it)) },
                        )
                        StudioSliderRow(
                            label = strings.adjContrast,
                            value = adj.contrast,
                            valueRange = 0.5f..1.8f,
                            valueText = String.format(Locale.US, "%.2f", adj.contrast),
                            onValueChange = { onAdjustChange(adj.copy(contrast = it)) },
                        )
                        StudioSliderRow(
                            label = strings.adjSaturation,
                            value = adj.saturation,
                            valueRange = 0f..2f,
                            valueText = "${(adj.saturation * 100).toInt()}%",
                            onValueChange = { onAdjustChange(adj.copy(saturation = it)) },
                        )
                        StudioSliderRow(
                            label = strings.adjExposure,
                            value = adj.exposure,
                            valueRange = -0.7f..0.7f,
                            valueText = String.format(Locale.US, "%+.0f", adj.exposure * 100),
                            onValueChange = { onAdjustChange(adj.copy(exposure = it)) },
                        )
                        StudioSliderRow(
                            label = strings.adjVignette,
                            value = adj.vignette,
                            valueRange = 0f..1f,
                            valueText = "${(adj.vignette * 100).toInt()}%",
                            onValueChange = { onAdjustChange(adj.copy(vignette = it)) },
                        )
                    }
                }

                EditorToolPanel.RATIO -> {
                    PanelHeader(title = strings.toolRatio, onClose = onClose)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AspectRatioOption.entries.forEach { ratio ->
                            val selected = ratio == currentRatio
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else Color(0xFF1F2430),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) CreatorCrimson else Color(0xFF303746),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onRatioChange(ratio) },
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                ) {
                                    AspectRatioGlyph(ratio.widthRatio, ratio.heightRatio, selected)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = ratio.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) CreatorCrimson else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }

                EditorToolPanel.TRANSITION -> {
                    val current = activeClip?.transitionIn ?: TransitionType.NONE
                    PanelHeader(title = strings.toolTransition, onClose = onClose)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(TransitionType.entries) { trans ->
                            val selected = trans == current
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else Color(0xFF1F2430),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) CreatorCrimson else Color(0xFF303746),
                                ),
                                modifier = Modifier.clickable { onTransitionChange(trans) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = null,
                                        tint = if (selected) CreatorCrimson else Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = trans.localizedLabel(strings),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) CreatorCrimson else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }

                EditorToolPanel.ANIMATION -> {
                    val current = activeClip?.animation ?: ClipAnimation.NONE
                    val animDurMs = activeClip?.animationDurationMs ?: 700L
                    PanelHeader(
                        title = strings.animTitle,
                        onClose = onClose,
                        trailingAction = {
                            TextButton(onClick = { onAnimationChange(ClipAnimation.NONE, 700L) }) {
                                Text(strings.reset)
                            }
                        },
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ClipAnimation.entries) { anim ->
                            val selected = anim == current
                            FilterChipPill(
                                text = anim.localizedLabel(strings),
                                selected = selected,
                                onClick = { onAnimationChange(anim, animDurMs) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    StudioSliderRow(
                        label = strings.animDuration,
                        value = (animDurMs / 1000f).coerceIn(0.25f, 2.5f),
                        valueRange = 0.25f..2.5f,
                        valueText = "${String.format(Locale.US, "%.2f", animDurMs / 1000f)}s",
                        onValueChange = { sec ->
                            onAnimationChange(current, (sec * 1000f).toLong().coerceIn(250L, 2500L))
                        },
                    )
                }

                EditorToolPanel.EFFECTS -> {
                    val current = activeClip?.effectType ?: VideoEffectType.NONE
                    PanelHeader(title = strings.toolEffects, onClose = onClose)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(VideoEffectType.entries) { effect ->
                            val selected = effect == current
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) EffectViolet.copy(alpha = 0.25f) else Color(0xFF1F2430),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) EffectViolet else Color(0xFF303746),
                                ),
                                modifier = Modifier.clickable { onEffectChange(effect) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (selected) EffectViolet else Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = effect.localizedLabel(strings),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) EffectViolet else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }

                EditorToolPanel.AUDIO -> {
                    PanelHeader(title = strings.audioImportTitle, onClose = onClose)
                    Text(
                        text = strings.audioImportDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onPickAudioFile(AudioTrackKind.MUSIC) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioTeal,
                                contentColor = Color(0xFF00201E),
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.audioPickMusic, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPickAudioFile(AudioTrackKind.SFX) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CreatorCrimson),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = CreatorCrimson,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(strings.audioPickSfx, color = CreatorCrimson, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val target = activeAudio ?: audioClips.firstOrNull()
                    if (target == null) {
                        Text(
                            text = strings.audioEmptyHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (target.kind == AudioTrackKind.SFX) CreatorCrimson else StudioTeal,
                                ) {
                                    Text(
                                        text = if (target.kind == AudioTrackKind.SFX) strings.audioKindSfx else strings.audioKindMusic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (target.kind == AudioTrackKind.SFX) Color.White else Color(0xFF00201E),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = target.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                )
                            }
                            IconButton(onClick = { onDeleteAudio(target.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = CreatorCrimson,
                                )
                            }
                        }
                        StudioSliderRow(
                            label = strings.audioVolumeLabel,
                            value = if (target.isMuted) 0f else target.volume,
                            valueRange = 0f..1.5f,
                            valueText = "${(if (target.isMuted) 0f else target.volume * 100).toInt()}%",
                            onValueChange = { v ->
                                onAudioUpdate(target.id) { it.copy(volume = v, isMuted = v < 0.02f) }
                            },
                        )
                    }
                }

                EditorToolPanel.TEXT_EDIT -> {
                    val base = editingText ?: TextOverlay(text = strings.defaultCaptionText)
                    var draftText by remember(base.id) { mutableStateOf(base.text) }
                    var draftStyle by remember(base.id) { mutableStateOf(base.stylePreset) }
                    var draftColor by remember(base.id) { mutableStateOf(base.textColorHex) }
                    var draftBgEnabled by remember(base.id) { mutableStateOf(base.bgEnabled) }
                    var draftSize by remember(base.id) { mutableFloatStateOf(base.fontSizeSp) }
                    var draftDurSec by remember(base.id) { mutableFloatStateOf(base.durationMs / 1000f) }

                    PanelHeader(
                        title = strings.textEditTitle,
                        onClose = onClose,
                        trailingAction = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onDeleteText(base.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = CreatorCrimson)
                                }
                                Button(
                                    onClick = {
                                        onSaveText(
                                            base.copy(
                                                text = draftText,
                                                stylePreset = draftStyle,
                                                textColorHex = draftColor,
                                                bgEnabled = draftBgEnabled,
                                                fontSizeSp = draftSize,
                                                durationMs = (draftDurSec * 1000f).toLong().coerceAtLeast(800L),
                                            ),
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.done)
                                }
                            }
                        },
                    )

                    Column(
                        modifier = Modifier
                            .height(210.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            placeholder = { Text(strings.textHint) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TextStylePreset.entries) { st ->
                                FilterChipPill(
                                    text = st.localizedLabel(strings),
                                    selected = draftStyle == st,
                                    onClick = { draftStyle = st },
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            listOf(
                                0xFFFFFFFFL,
                                0xFFFF3B5CL,
                                0xFF00D4C8L,
                                0xFFFFB84DL,
                                0xFF9B72FFL,
                                0xFF101318L,
                            ).forEach { hex ->
                                val selected = draftColor == hex
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex.toInt()))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) CreatorCrimson else Color.White.copy(alpha = 0.4f),
                                            shape = CircleShape,
                                        )
                                        .clickable { draftColor = hex },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(strings.textBackground, style = MaterialTheme.typography.labelMedium, color = Color.White)
                            Switch(checked = draftBgEnabled, onCheckedChange = { draftBgEnabled = it })
                        }

                        StudioSliderRow(
                            label = strings.textSize,
                            value = draftSize,
                            valueRange = 14f..42f,
                            valueText = "${draftSize.toInt()}sp",
                            onValueChange = { draftSize = it },
                        )

                        StudioSliderRow(
                            label = strings.textDuration,
                            value = draftDurSec,
                            valueRange = 1f..15f,
                            valueText = "${String.format(Locale.US, "%.1f", draftDurSec)}s",
                            onValueChange = { draftDurSec = it },
                        )
                    }
                }

                EditorToolPanel.NONE -> Unit
            }
        }
    }
}

@Composable
private fun PanelHeader(
    title: String,
    onClose: () -> Unit,
    trailingAction: @Composable (() -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trailingAction != null) trailingAction()
            OutlinedButton(
                onClick = onClose,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, Color(0xFF343C4D)),
            ) {
                Text(strings.done, style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) CreatorCrimson else Color(0xFF222733),
        border = BorderStroke(1.dp, if (selected) CreatorCrimson else Color(0xFF333B4C)),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}

private fun FilterPreset.localizedLabel(s: AppStrings) = when (this) {
    FilterPreset.NONE -> s.filterNone
    FilterPreset.CINEMA -> s.filterCinema
    FilterPreset.VIVID -> s.filterVivid
    FilterPreset.NOIR -> s.filterNoir
    FilterPreset.WARM -> s.filterWarm
    FilterPreset.COOL -> s.filterCool
    FilterPreset.VINTAGE -> s.filterVintage
    FilterPreset.CYBER -> s.filterCyber
}

private fun TransitionType.localizedLabel(s: AppStrings) = when (this) {
    TransitionType.NONE -> s.transNone
    TransitionType.CROSS_FADE -> s.transCrossFade
    TransitionType.DIP_BLACK -> s.transDipBlack
    TransitionType.FLASH_WHITE -> s.transFlashWhite
    TransitionType.SLIDE_LEFT -> s.transSlideLeft
    TransitionType.SLIDE_RIGHT -> s.transSlideRight
    TransitionType.ZOOM_IN -> s.transZoomIn
    TransitionType.SPIN_ZOOM -> s.transSpinZoom
}

private fun ClipAnimation.localizedLabel(s: AppStrings) = when (this) {
    ClipAnimation.NONE -> s.animNone
    ClipAnimation.FADE_IN -> s.animFadeIn
    ClipAnimation.ZOOM_POP -> s.animZoomPop
    ClipAnimation.SLIDE_UP -> s.animSlideUp
    ClipAnimation.SLIDE_DOWN -> s.animSlideDown
    ClipAnimation.SPIN_IN -> s.animSpinIn
    ClipAnimation.BOUNCE -> s.animBounce
    ClipAnimation.SHAKE_LOOP -> s.animShakeLoop
    ClipAnimation.PULSE_LOOP -> s.animPulseLoop
}

private fun VideoEffectType.localizedLabel(s: AppStrings) = when (this) {
    VideoEffectType.NONE -> s.effNone
    VideoEffectType.ZOOM_PULSE -> s.effZoomPulse
    VideoEffectType.FADE_IN -> s.effFadeIn
    VideoEffectType.VIGNETTE_GLOW -> s.effVignetteGlow
    VideoEffectType.FILM_FLASH -> s.effFilmFlash
    VideoEffectType.SLOW_SHAKE -> s.effSlowShake
}

private fun TextStylePreset.localizedLabel(s: AppStrings) = when (this) {
    TextStylePreset.BOLD_CREATOR -> s.textStyleBold
    TextStylePreset.SUBTITLE_PILL -> s.textStyleSubtitle
    TextStylePreset.CINEMA_SERIF -> s.textStyleSerif
    TextStylePreset.NEON_GLOW -> s.textStyleNeon
    TextStylePreset.MONO_TECH -> s.textStyleMono
}
