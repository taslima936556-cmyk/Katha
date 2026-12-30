package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BackgroundMusicMood
import com.example.model.CharacterEmotion
import com.example.model.SoundEffectCue
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ObsidianStroke
import com.example.ui.theme.SlateLight
import com.example.ui.theme.StudioCyan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoicesLabScreen(
    onPreviewEmotion: (String, CharacterEmotion, VoiceProfile, VoiceLanguage) -> Unit,
    onPreviewMusic: (BackgroundMusicMood) -> Unit,
    onPreviewSfx: (SoundEffectCue) -> Unit,
    onStopAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedProfile by remember { mutableStateOf(VoiceProfile.HERO_MALE) }
    var selectedLanguage by remember { mutableStateOf(VoiceLanguage.HINDI) }
    var activeMusic by remember { mutableStateOf<BackgroundMusicMood?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.voices_headline),
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.voices_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateLight
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            activeMusic = null
                            onStopAll()
                        },
                        modifier = Modifier.testTag("voices_stop_all")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop")
                    }
                }
            }

            // Character Voice Profile Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Character Voice & Language", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VoiceLanguage.entries, key = { it.name }) { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = { selectedLanguage = lang },
                                label = { Text(lang.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = StudioCyan
                                )
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = selectedProfile == profile,
                                onClick = { selectedProfile = profile },
                                label = { Text(profile.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CinemaAmber.copy(alpha = 0.2f),
                                    selectedLabelColor = CinemaAmber
                                )
                            )
                        }
                    }
                }
            }

            // Emotion Dialogue Testers
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tap an Emotion to Hear Character Speak", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CharacterEmotion.entries.forEach { emotion ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianCard,
                                modifier = Modifier
                                    .border(1.dp, emotion.accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        val sample = if (selectedLanguage == VoiceLanguage.HINDI) {
                                            hindiSampleFor(emotion)
                                        } else {
                                            englishSampleFor(emotion)
                                        }
                                        onPreviewEmotion(sample, emotion, selectedProfile, selectedLanguage)
                                    }
                                    .testTag("emotion_test_${emotion.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(emotion.accentColor)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = emotion.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = "Preview ${emotion.label}",
                                        tint = emotion.accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Background Music Loops
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Free Background Soundscapes", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackgroundMusicMood.entries.filter { it != BackgroundMusicMood.SILENT }.forEach { mood ->
                            val isActive = activeMusic == mood
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isActive) ObsidianElevated else ObsidianCard)
                                    .border(
                                        width = 1.dp,
                                        color = if (isActive) StudioCyan else ObsidianStroke,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        if (isActive) {
                                            activeMusic = null
                                            onStopAll()
                                        } else {
                                            activeMusic = mood
                                            onPreviewMusic(mood)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("music_preview_${mood.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = if (isActive) StudioCyan else CinemaAmber,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mood.label, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(mood.description, style = MaterialTheme.typography.bodyMedium, color = SlateLight)
                                }
                                Text(
                                    text = if (isActive) "PLAYING" else "TRY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActive) StudioCyan else CinemaAmber
                                )
                            }
                        }
                    }
                }
            }

            // SFX Triggers
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Instant Sound Effects (SFX)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SoundEffectCue.entries.filter { it != SoundEffectCue.NONE }.forEach { cue ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ObsidianCard,
                                modifier = Modifier
                                    .border(1.dp, ObsidianStroke, RoundedCornerShape(50))
                                    .clickable { onPreviewSfx(cue) }
                                    .testTag("sfx_preview_${cue.name.lowercase()}")
                            ) {
                                Text(
                                    text = cue.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ObsidianNight.takeIf { false } ?: Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

private fun hindiSampleFor(emotion: CharacterEmotion): String = when (emotion) {
    CharacterEmotion.HAPPY -> "Wah! Aaj toh bahut hi shaandaar din hai!"
    CharacterEmotion.EXCITED -> "Jaldi dekho! Humne kar dikhaya, ye toh kamaal ho gaya!"
    CharacterEmotion.SAD -> "Mujhe laga tha sab theek ho jaayega, par aisa nahi hua."
    CharacterEmotion.ANGRY -> "Ruko! Maine tumhe pehle hi mana kiya tha!"
    CharacterEmotion.SCARED -> "Koi hai wahan? Mujhe bahut darr lag raha hai!"
    CharacterEmotion.CALM -> "Gehri saans lo, sab kuch aasaani se sambhal jaayega."
    CharacterEmotion.MYSTERIOUS -> "Is raaz ko aaj tak koi nahi jaan paaya."
    CharacterEmotion.LOVING -> "Tum mere liye sabse khaas ho, hamesha saath rehna."
    CharacterEmotion.SARCASTIC -> "Haan bilkul, jaise tumhe toh sab kuch pehle se pata tha!"
}

private fun englishSampleFor(emotion: CharacterEmotion): String = when (emotion) {
    CharacterEmotion.HAPPY -> "Oh, this is such an amazing day!"
    CharacterEmotion.EXCITED -> "Look at that! We finally did it!"
    CharacterEmotion.SAD -> "I really thought things would turn out differently."
    CharacterEmotion.ANGRY -> "Stop right there! I warned you about this!"
    CharacterEmotion.SCARED -> "Did you hear that sound behind us?"
    CharacterEmotion.CALM -> "Take a breath, everything will work out nicely."
    CharacterEmotion.MYSTERIOUS -> "Nobody has ever opened that door after midnight."
    CharacterEmotion.LOVING -> "You mean the world to me, always."
    CharacterEmotion.SARCASTIC -> "Oh sure, because that plan worked so brilliantly last time."
}
