package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class StageEnvironment(
    val displayName: String,
    val hint: String,
    @DrawableRes val backdropRes: Int,
    val rimColorHex: Long,
    val ambientColorHex: Long
) {
    STUDIO(
        displayName = "Cinema Studio",
        hint = "Warm spotlights & wood stage",
        backdropRes = R.drawable.img_stage_studio,
        rimColorHex = 0xFFFFAE33,
        ambientColorHex = 0xFF2DE2E6
    ),
    CITY_ROOFTOP(
        displayName = "Neon Rooftop",
        hint = "Night skyline & cyber bokeh",
        backdropRes = R.drawable.img_stage_city,
        rimColorHex = 0xFF2DE2E6,
        ambientColorHex = 0xFFFF6B9E
    ),
    MYSTIC_FOREST(
        displayName = "Golden Forest",
        hint = "Sunbeams & floating fireflies",
        backdropRes = R.drawable.img_stage_forest,
        rimColorHex = 0xFFFFC857,
        ambientColorHex = 0xFF3AD29F
    ),
    HERITAGE_PALACE(
        displayName = "Sunset Courtyard",
        hint = "Lanterns & marigold arches",
        backdropRes = R.drawable.img_stage_palace,
        rimColorHex = 0xFFFF9248,
        ambientColorHex = 0xFF9E8CFF
    );

    companion object {
        fun fromName(name: String): StageEnvironment =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: STUDIO
    }
}

enum class CharacterEmotion(
    val label: String,
    val pitchMultiplier: Float,
    val rateMultiplier: Float,
    val accentHex: Long,
    val particleKind: String
) {
    HAPPY("Happy", 1.12f, 1.05f, 0xFFFFC857, "SPARKS"),
    EXCITED("Excited", 1.24f, 1.18f, 0xFFFFAE33, "SPARKS"),
    SAD("Sad", 0.84f, 0.78f, 0xFF5FA8FF, "RAIN"),
    ANGRY("Angry", 0.88f, 1.16f, 0xFFFF595E, "EMBERS"),
    SCARED("Scared", 1.18f, 1.20f, 0xFF9E8CFF, "MIST"),
    CALM("Calm", 0.98f, 0.92f, 0xFF3AD29F, "MOTES"),
    MYSTERIOUS("Mysterious", 0.82f, 0.84f, 0xFF2DE2E6, "MIST"),
    LOVING("Loving", 1.08f, 0.86f, 0xFFFF7AA2, "HEARTS"),
    SARCASTIC("Sarcastic", 1.04f, 0.94f, 0xFFFFB703, "MOTES");

    val accentColor: Color get() = Color(accentHex)

    companion object {
        fun fromName(name: String): CharacterEmotion =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CALM
    }
}

enum class CameraMotion(val label: String) {
    SLOW_ZOOM_IN("Zoom In"),
    ORBIT_LEFT("Orbit Left"),
    ORBIT_RIGHT("Orbit Right"),
    DRAMATIC_PUSH("Push In"),
    CRANE_RISE("Crane Rise"),
    WIDE_PAN("Wide Pan");

    companion object {
        fun fromName(name: String): CameraMotion =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SLOW_ZOOM_IN
    }
}

enum class BackgroundMusicMood(val label: String, val description: String) {
    CINEMATIC_EPIC("Cinematic", "Warm heroic swells"),
    WARM_ACOUSTIC("Acoustic", "Friendly storytelling pad"),
    SUSPENSE_DRONE("Suspense", "Tense pulse & deep bass"),
    RAIN_NIGHT("Rain Mood", "Soft rain & gentle chimes"),
    HAPPY_UPBEAT("Upbeat", "Playful bright arpeggio"),
    SOFT_PIANO("Soft Piano", "Emotional delicate notes"),
    SILENT("No Music", "Voiceover & SFX only");

    companion object {
        fun fromName(name: String): BackgroundMusicMood =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: WARM_ACOUSTIC
    }
}

enum class SoundEffectCue(val label: String) {
    NONE("None"),
    WHOOSH("Whoosh"),
    THUNDER("Thunder"),
    HEARTBEAT("Heartbeat"),
    CHIME("Sparkle Chime"),
    APPLAUSE("Warm Pop"),
    DRAMATIC_HIT("Bass Boom");

    companion object {
        fun fromName(name: String): SoundEffectCue =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NONE
    }
}

enum class VoiceProfile(
    val label: String,
    val basePitch: Float,
    val baseRate: Float,
    val preferFemaleVoice: Boolean
) {
    HERO_MALE("Hero (Male)", 0.94f, 0.98f, false),
    HEROINE_FEMALE("Heroine (Female)", 1.18f, 1.0f, true),
    MENTOR_DEEP("Mentor (Deep)", 0.76f, 0.88f, false),
    KID_BRIGHT("Kid (Bright)", 1.38f, 1.08f, true),
    NARRATOR_WARM("Narrator", 0.98f, 0.94f, false),
    VILLAIN_LOW("Villain (Dark)", 0.70f, 0.86f, false);

    companion object {
        fun fromName(name: String): VoiceProfile =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NARRATOR_WARM
    }
}

enum class VoiceLanguage(val label: String, val bcp47: String) {
    HINDI("Hindi / Hinglish", "hi-IN"),
    ENGLISH_IN("English (India)", "en-IN"),
    ENGLISH_US("English (Global)", "en-US");

    companion object {
        fun fromName(name: String): VoiceLanguage =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: HINDI
    }
}

data class VideoCharacter(
    val id: String,
    val name: String,
    val role: String,
    val voiceProfile: VoiceProfile,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val skinToneHex: Long,
    val hairStyle: String = "CLASSIC" // CLASSIC, PONYTAIL, SPIKY, CAP, GLASSES
)

data class DialogueScene(
    val id: String,
    val index: Int,
    val title: String,
    val speakerId: String,
    val speakerName: String,
    val dialogue: String,
    val emotion: CharacterEmotion,
    val cameraMotion: CameraMotion,
    val stage: StageEnvironment,
    val sfxCue: SoundEffectCue,
    val stageAction: String,
    val durationSec: Float
)

data class VideoProject(
    val id: String,
    val title: String,
    val rawScript: String,
    val musicMood: BackgroundMusicMood,
    val voiceLanguage: VoiceLanguage,
    val defaultStage: StageEnvironment,
    val characters: List<VideoCharacter>,
    val scenes: List<DialogueScene>,
    val createdAtMillis: Long
) {
    val totalDurationSec: Float
        get() = scenes.sumOf { it.durationSec.toDouble() }.toFloat().coerceAtLeast(3f)
}

data class QuickScriptTemplate(
    val id: String,
    val title: String,
    val badge: String,
    val stage: StageEnvironment,
    val mood: BackgroundMusicMood,
    val language: VoiceLanguage,
    val script: String
)

val DefaultQuickTemplates: List<QuickScriptTemplate> = listOf(
    QuickScriptTemplate(
        id = "mystery_rooftop",
        title = "City Mystery",
        badge = "Hindi • Drama",
        stage = StageEnvironment.CITY_ROOFTOP,
        mood = BackgroundMusicMood.SUSPENSE_DRONE,
        language = VoiceLanguage.HINDI,
        script = """Aarav (mysterious): Raat ke 2 baje is chhat par sirf hum dono nahi hain.
Maya (scared): Kya matlab hai? Maine abhi piche kisi ki parchhai dekhi!
Aarav (excited): Dekho, aasmaan mein wo neeli roshni wapas chamak rahi hai!
Maya (happy): Oh! Ye toh hamara hi drone signal hai, main toh dar gayi thi."""
    ),
    QuickScriptTemplate(
        id = "palace_story",
        title = "Royal Secret",
        badge = "Hindi • Cinema",
        stage = StageEnvironment.HERITAGE_PALACE,
        mood = BackgroundMusicMood.CINEMATIC_EPIC,
        language = VoiceLanguage.HINDI,
        script = """Raja (calm): Is mehal ke har darwaze ke piche ek kahani chhupi hai.
Ananya (excited): Maharaj, mujhe wo purana sone ka naksha mil gaya!
Raja (angry): Savdhaan! Wo naksha galat haathon mein kabhi nahi jaana chahiye.
Ananya (loving): Bharosa rakhiye, main apne raajya ki hifazat karungi."""
    ),
    QuickScriptTemplate(
        id = "forest_magic",
        title = "Forest Magic",
        badge = "Hindi • Fantasy",
        stage = StageEnvironment.MYSTIC_FOREST,
        mood = BackgroundMusicMood.RAIN_NIGHT,
        language = VoiceLanguage.HINDI,
        script = """Kabir (calm): Suno, in pedon ke beech jugnu kuch keh rahe hain.
Tara (happy): Wah! Itni khoobsurat roshni maine pehle kabhi nahi dekhi.
Kabir (mysterious): Kehate hain jo sachhe dil se maango, ye jangal poora karta hai.
Tara (excited): Chalo aage chalte hain, asli jaadu toh abhi shuru hua hai!"""
    ),
    QuickScriptTemplate(
        id = "creator_motivation",
        title = "Creator Spark",
        badge = "English • Studio",
        stage = StageEnvironment.STUDIO,
        mood = BackgroundMusicMood.HAPPY_UPBEAT,
        language = VoiceLanguage.ENGLISH_IN,
        script = """Host (excited): Stop waiting for expensive cameras to start your channel!
Guest (happy): True! All you need is a great script and real emotion.
Host (sarcastic): Remember when everyone said 3D animation needed a huge team?
Guest (calm): Now your imagination becomes a talking movie right on your phone."""
    )
)
