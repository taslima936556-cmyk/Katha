package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BackgroundMusicMood
import com.example.model.CameraMotion
import com.example.model.CharacterEmotion
import com.example.model.DialogueScene
import com.example.model.SoundEffectCue
import com.example.model.StageEnvironment
import com.example.ui.stage.Cinema3DStage
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.EmotionCoral
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ObsidianStroke
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StageEmerald
import com.example.ui.theme.StudioCyan
import com.example.viewmodel.ExportUiState
import com.example.viewmodel.PlayerState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CinemaPlayerScreen(
    playerState: PlayerState,
    exportState: ExportUiState,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrevScene: () -> Unit,
    onNextScene: () -> Unit,
    onJumpToScene: (Int) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onVoiceVolumeChange: (Float) -> Unit,
    onMoodChange: (BackgroundMusicMood) -> Unit,
    onUpdateScene: (DialogueScene) -> Unit,
    onExportMp4: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val project = playerState.project ?: return
    val currentScene = project.scenes.getOrNull(playerState.currentSceneIndex) ?: project.scenes.first()
    var editingScene by remember { mutableStateOf<DialogueScene?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.player_back),
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Scene ${playerState.currentSceneIndex + 1} of ${project.scenes.size} • Drag stage to tilt 3D",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateLight
                        )
                    }
                    IconButton(
                        onClick = { editingScene = currentScene },
                        modifier = Modifier.testTag("player_edit_scene_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.player_edit),
                            tint = CinemaAmber
                        )
                    }
                }
            }

            // Interactive 3D Animated Stage
            item {
                Cinema3DStage(
                    scene = currentScene,
                    characters = project.characters,
                    isPlaying = playerState.isPlaying,
                    isSpeaking = playerState.isSpeaking,
                    wordPulseTick = playerState.wordPulseTick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 11f)
                        .testTag("cinema_3d_stage")
                )
            }

            // Transport Controls
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ObsidianCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianStroke, RoundedCornerShape(22.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPrevScene,
                            modifier = Modifier.testTag("player_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.player_prev),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = CinemaAmber,
                            modifier = Modifier
                                .size(62.dp)
                                .clickable(onClick = onTogglePlay)
                                .testTag("player_play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playerState.isPlaying) stringResource(R.string.player_pause) else stringResource(R.string.player_play),
                                    tint = ObsidianNight,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onNextScene,
                            modifier = Modifier.testTag("player_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.player_next),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }

            // Scene Timeline Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Scene Timeline",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(project.scenes, key = { _, s -> s.id }) { idx, scene ->
                            val isActive = idx == playerState.currentSceneIndex
                            Column(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isActive) ObsidianElevated else ObsidianCard)
                                    .border(
                                        width = if (isActive) 2.dp else 1.dp,
                                        color = if (isActive) scene.emotion.accentColor else ObsidianStroke,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { onJumpToScene(idx) }
                                    .padding(12.dp)
                                    .testTag("timeline_scene_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "SC ${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActive) scene.emotion.accentColor else SlateMuted
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(scene.emotion.accentColor)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = scene.speakerName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = scene.dialogue,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateLight,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Live Audio Mixer + Music Mood
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianStroke, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Live Audio Mixer",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        MixerSliderRow(
                            icon = Icons.Rounded.RecordVoiceOver,
                            label = stringResource(R.string.mixer_voice_volume),
                            value = playerState.voiceVolume,
                            tint = CinemaAmber,
                            onValueChange = onVoiceVolumeChange
                        )
                        MixerSliderRow(
                            icon = Icons.Rounded.MusicNote,
                            label = stringResource(R.string.mixer_bgm_volume),
                            value = playerState.musicVolume,
                            tint = StudioCyan,
                            onValueChange = onMusicVolumeChange
                        )
                        MixerSliderRow(
                            icon = Icons.Rounded.GraphicEq,
                            label = stringResource(R.string.mixer_sfx_volume),
                            value = playerState.sfxVolume,
                            tint = StageEmerald,
                            onValueChange = onSfxVolumeChange
                        )
                        Spacer(Modifier.height(2.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(BackgroundMusicMood.entries) { _, mood ->
                                FilterChip(
                                    selected = project.musicMood == mood,
                                    onClick = { onMoodChange(mood) },
                                    label = { Text(mood.label) }
                                )
                            }
                        }
                    }
                }
            }

            // Export MP4 Button + Live Progress
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onExportMp4,
                        enabled = exportState !is ExportUiState.Exporting,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioCyan,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("export_mp4_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (exportState) {
                                is ExportUiState.Exporting -> "Rendering ${(exportState.progress * 100).toInt()}%…"
                                else -> stringResource(R.string.player_export)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    AnimatedVisibility(visible = exportState is ExportUiState.Exporting) {
                        val p = (exportState as? ExportUiState.Exporting)?.progress ?: 0f
                        LinearProgressIndicator(
                            progress = { p },
                            color = StudioCyan,
                            trackColor = ObsidianElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }

                    AnimatedVisibility(visible = exportState is ExportUiState.Done) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(StageEmerald.copy(alpha = 0.16f))
                                .border(1.dp, StageEmerald.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StageEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.export_success),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StageEmerald
                            )
                        }
                    }

                    AnimatedVisibility(visible = exportState is ExportUiState.Error) {
                        val msg = (exportState as? ExportUiState.Error)?.message.orEmpty()
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmotionCoral
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Scene Editor Bottom Sheet
    editingScene?.let { scene ->
        var dialogueDraft by remember(scene.id) { mutableStateOf(scene.dialogue) }
        var emotionDraft by remember(scene.id) { mutableStateOf(scene.emotion) }
        var stageDraft by remember(scene.id) { mutableStateOf(scene.stage) }
        var motionDraft by remember(scene.id) { mutableStateOf(scene.cameraMotion) }
        var sfxDraft by remember(scene.id) { mutableStateOf(scene.sfxCue) }

        ModalBottomSheet(
            onDismissRequest = { editingScene = null },
            containerColor = ObsidianCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Edit Scene ${scene.index + 1} (${scene.speakerName})",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = dialogueDraft,
                    onValueChange = { dialogueDraft = it },
                    label = { Text("Dialogue") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Emotion", style = MaterialTheme.typography.labelLarge, color = SlateLight)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(CharacterEmotion.entries) { _, e ->
                        FilterChip(
                            selected = emotionDraft == e,
                            onClick = { emotionDraft = e },
                            label = { Text(e.label) }
                        )
                    }
                }
                Text("3D Stage & Camera", style = MaterialTheme.typography.labelLarge, color = SlateLight)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(StageEnvironment.entries) { _, st ->
                        FilterChip(
                            selected = stageDraft == st,
                            onClick = { stageDraft = st },
                            label = { Text(st.displayName) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(CameraMotion.entries) { _, m ->
                        FilterChip(
                            selected = motionDraft == m,
                            onClick = { motionDraft = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                Text("SFX Cue", style = MaterialTheme.typography.labelLarge, color = SlateLight)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SoundEffectCue.entries.forEach { sfx ->
                        FilterChip(
                            selected = sfxDraft == sfx,
                            onClick = { sfxDraft = sfx },
                            label = { Text(sfx.label) }
                        )
                    }
                }
                Button(
                    onClick = {
                        onUpdateScene(
                            scene.copy(
                                dialogue = dialogueDraft.ifBlank { scene.dialogue },
                                emotion = emotionDraft,
                                stage = stageDraft,
                                cameraMotion = motionDraft,
                                sfxCue = sfxDraft
                            )
                        )
                        editingScene = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = ObsidianNight),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Save Scene Changes", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MixerSliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: Float,
    tint: Color,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = SlateLight,
            modifier = Modifier.width(52.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint,
                inactiveTrackColor = ObsidianElevated
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${(value * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = SlateMuted,
            modifier = Modifier.width(34.dp)
        )
    }
}
