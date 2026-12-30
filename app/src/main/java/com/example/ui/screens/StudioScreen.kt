package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BackgroundMusicMood
import com.example.model.DefaultQuickTemplates
import com.example.model.QuickScriptTemplate
import com.example.model.StageEnvironment
import com.example.model.VoiceLanguage
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.EmotionCoral
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ObsidianStroke
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StudioCyan
import com.example.viewmodel.GenerationUiState
import com.example.viewmodel.StudioDraftState

@Composable
fun StudioScreen(
    draft: StudioDraftState,
    generationState: GenerationUiState,
    onTitleChange: (String) -> Unit,
    onScriptChange: (String) -> Unit,
    onStageSelect: (StageEnvironment) -> Unit,
    onMoodSelect: (BackgroundMusicMood?) -> Unit,
    onLanguageSelect: (VoiceLanguage) -> Unit,
    onApplyTemplate: (QuickScriptTemplate) -> Unit,
    onGenerateClick: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isGenerating = generationState is GenerationUiState.Generating
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(draft.defaultStage.backdropRes)
    } else null

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Cinematic Hero Header Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 8.5f)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, ObsidianStroke, RoundedCornerShape(24.dp))
                ) {
                    AsyncImage(
                        model = draft.defaultStage.backdropRes,
                        contentDescription = draft.defaultStage.displayName,
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to ObsidianNight.copy(alpha = 0.25f),
                                    0.45f to ObsidianNight.copy(alpha = 0.62f),
                                    1f to ObsidianNight.copy(alpha = 0.94f)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(CinemaAmber.copy(alpha = 0.18f))
                                .border(1.dp, CinemaAmber.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = CinemaAmber,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.studio_tagline),
                                style = MaterialTheme.typography.labelSmall,
                                color = CinemaAmber
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.studio_headline),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.studio_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateLight,
                            maxLines = 2
                        )
                    }
                }
            }

            // Quick Starters Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = null,
                            tint = StudioCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.quick_templates),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(DefaultQuickTemplates, key = { it.id }) { tpl ->
                            QuickTemplateCard(
                                template = tpl,
                                onClick = { onApplyTemplate(tpl) }
                            )
                        }
                    }
                }
            }

            // Script Input Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ObsidianCard,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianStroke, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.title,
                            onValueChange = onTitleChange,
                            label = { Text(stringResource(R.string.project_title_label)) },
                            placeholder = { Text(stringResource(R.string.project_title_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CinemaAmber,
                                unfocusedBorderColor = ObsidianStroke,
                                focusedLabelColor = CinemaAmber,
                                unfocusedContainerColor = ObsidianNight.copy(alpha = 0.5f),
                                focusedContainerColor = ObsidianNight.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("title_input")
                        )

                        OutlinedTextField(
                            value = draft.script,
                            onValueChange = onScriptChange,
                            label = { Text(stringResource(R.string.script_input_label)) },
                            placeholder = { Text(stringResource(R.string.script_input_hint)) },
                            minLines = 5,
                            maxLines = 10,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CinemaAmber,
                                unfocusedBorderColor = ObsidianStroke,
                                focusedLabelColor = CinemaAmber,
                                unfocusedContainerColor = ObsidianNight.copy(alpha = 0.5f),
                                focusedContainerColor = ObsidianNight.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("script_input")
                        )
                    }
                }
            }

            // 3D Stage Picker
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.stage_select_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(StageEnvironment.entries, key = { it.name }) { stage ->
                            StageOptionCard(
                                stage = stage,
                                selected = draft.defaultStage == stage,
                                onClick = { onStageSelect(stage) }
                            )
                        }
                    }
                }
            }

            // Voice Language & Music Mood
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = CinemaAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.voice_lang_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VoiceLanguage.entries, key = { it.name }) { lang ->
                            FilterChip(
                                selected = draft.voiceLanguage == lang,
                                onClick = { onLanguageSelect(lang) },
                                label = { Text(lang.label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CinemaAmber.copy(alpha = 0.2f),
                                    selectedLabelColor = CinemaAmber,
                                    containerColor = ObsidianCard,
                                    labelColor = SlateLight
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = draft.voiceLanguage == lang,
                                    selectedBorderColor = CinemaAmber,
                                    borderColor = ObsidianStroke
                                ),
                                modifier = Modifier.testTag("lang_chip_${lang.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = StudioCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.music_mood_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = draft.preferredMood == null,
                                onClick = { onMoodSelect(null) },
                                label = { Text("Auto Match", style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioCyan.copy(alpha = 0.18f),
                                    selectedLabelColor = StudioCyan,
                                    containerColor = ObsidianCard,
                                    labelColor = SlateLight
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = draft.preferredMood == null,
                                    selectedBorderColor = StudioCyan,
                                    borderColor = ObsidianStroke
                                )
                            )
                        }
                        items(BackgroundMusicMood.entries, key = { it.name }) { mood ->
                            FilterChip(
                                selected = draft.preferredMood == mood,
                                onClick = { onMoodSelect(mood) },
                                label = { Text(mood.label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioCyan.copy(alpha = 0.18f),
                                    selectedLabelColor = StudioCyan,
                                    containerColor = ObsidianCard,
                                    labelColor = SlateLight
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = draft.preferredMood == mood,
                                    selectedBorderColor = StudioCyan,
                                    borderColor = ObsidianStroke
                                )
                            )
                        }
                    }
                }
            }

            // Error Banner (transparent real error feedback)
            item {
                AnimatedVisibility(
                    visible = generationState is GenerationUiState.Error,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val msg = (generationState as? GenerationUiState.Error)?.message.orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(EmotionCoral.copy(alpha = 0.16f))
                            .border(1.dp, EmotionCoral.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmotionCoral,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = EmotionCoral
                            )
                        }
                    }
                }
            }

            // Primary Action CTA
            item {
                Button(
                    onClick = onGenerateClick,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaAmber,
                        contentColor = ObsidianNight,
                        disabledContainerColor = ObsidianElevated,
                        disabledContentColor = SlateLight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("generate_video_button")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = CinemaAmber
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = (generationState as GenerationUiState.Generating).statusMessage,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.btn_generate_video),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            // Free Engine Summary Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianCard.copy(alpha = 0.7f))
                        .border(1.dp, ObsidianStroke, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniFeatureBadge(Icons.Rounded.RecordVoiceOver, "Auto Voice", CinemaAmber)
                    MiniFeatureBadge(Icons.Rounded.GraphicEq, "Live BGM/SFX", StudioCyan)
                    MiniFeatureBadge(Icons.Rounded.MovieCreation, "3D Stage", Color(0xFF3AD29F))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun QuickTemplateCard(
    template: QuickScriptTemplate,
    onClick: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(template.stage.backdropRes) else null
    Column(
        modifier = Modifier
            .width(164.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianStroke, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("template_card_${template.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            AsyncImage(
                model = template.stage.backdropRes,
                contentDescription = template.title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, ObsidianCard)))
            )
        }
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
            Text(
                text = template.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = template.badge,
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber
            )
        }
    }
}

@Composable
private fun StageOptionCard(
    stage: StageEnvironment,
    selected: Boolean,
    onClick: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(stage.backdropRes) else null
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) ObsidianElevated else ObsidianCard)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) CinemaAmber else ObsidianStroke,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .testTag("stage_option_${stage.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
        ) {
            AsyncImage(
                model = stage.backdropRes,
                contentDescription = stage.displayName,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(CinemaAmber)
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = stage.displayName,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) CinemaAmber else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stage.hint,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniFeatureBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SlateLight)
    }
}
