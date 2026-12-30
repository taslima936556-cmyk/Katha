package com.example.ai

import android.util.Log
import com.example.model.BackgroundMusicMood
import com.example.model.CameraMotion
import com.example.model.CharacterEmotion
import com.example.model.DialogueScene
import com.example.model.SoundEffectCue
import com.example.model.StageEnvironment
import com.example.model.VideoCharacter
import com.example.model.VideoProject
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "ScriptDirectorRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val CHARACTER_PALETTES = listOf(
    0xFFFFAE33L to 0xFF2DE2E6L,
    0xFF2DE2E6L to 0xFFFF7AA2L,
    0xFFFF6B6BL to 0xFFFFD166L,
    0xFF9E8CFFL to 0xFF3AD29FL,
    0xFF3AD29FL to 0xFFFFAE33L
)

private val SKIN_TONES = listOf(
    0xFFE8B994L,
    0xFFD9A077L,
    0xFFF0C9A8L,
    0xFFC68B5CL
)

private val HAIR_STYLES = listOf("CLASSIC", "PONYTAIL", "SPIKY", "GLASSES", "CAP")

class ScriptDirectorRepository {

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy short video title (2-5 words)"),
            "musicMood" to Schema.enumeration(
                values = BackgroundMusicMood.entries.map { it.name },
                description = "Overall background music mood fitting the script"
            ),
            "characters" to Schema.array(
                description = "Distinct characters appearing in the script (1 to 4 max)",
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(description = "Short slug id like char_1"),
                        "name" to Schema.string(description = "Character name"),
                        "role" to Schema.string(description = "Short role like Hero, Friend, Narrator"),
                        "voiceProfile" to Schema.enumeration(
                            values = VoiceProfile.entries.map { it.name },
                            description = "Best matching voice profile"
                        ),
                        "hairStyle" to Schema.enumeration(
                            values = HAIR_STYLES,
                            description = "Visual hair/accessory style"
                        )
                    )
                )
            ),
            "scenes" to Schema.array(
                description = "Ordered list of emotional dialogue scenes (3 to 8 scenes)",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short scene beat title (2-4 words)"),
                        "speakerId" to Schema.string(description = "Must match one character id"),
                        "speakerName" to Schema.string(description = "Speaking character display name"),
                        "dialogue" to Schema.string(description = "Exact emotional spoken line in the script's language"),
                        "emotion" to Schema.enumeration(
                            values = CharacterEmotion.entries.map { it.name },
                            description = "Emotion for voice pitch/rate and facial animation"
                        ),
                        "cameraMotion" to Schema.enumeration(
                            values = CameraMotion.entries.map { it.name },
                            description = "3D camera movement for this shot"
                        ),
                        "stage" to Schema.enumeration(
                            values = StageEnvironment.entries.map { it.name },
                            description = "3D backdrop environment"
                        ),
                        "sfxCue" to Schema.enumeration(
                            values = SoundEffectCue.entries.map { it.name },
                            description = "Sound effect triggered as this scene begins"
                        ),
                        "stageAction" to Schema.string(description = "Short 3D acting direction (3-6 words)"),
                        "durationSec" to Schema.double(description = "Estimated spoken duration in seconds (3.0 to 10.0)")
                    )
                )
            )
        )
    )

    private val systemPrompt = content("system") {
        text(
            "You are an expert 3D animation director and voiceover producer. " +
                "Given any raw video script OR short story idea (in Hindi, Hinglish, or English), " +
                "break it into vivid, punchy animated 3D dialogue scenes. " +
                "Rules: " +
                "1. Preserve the user's language (if Hinglish/Hindi, keep dialogue natural and expressive in Hinglish Roman script so Android TTS pronounces it smoothly, or Devanagari if the user wrote Devanagari). " +
                "2. Assign expressive emotions (HAPPY, EXCITED, SAD, ANGRY, SCARED, CALM, MYSTERIOUS, LOVING, SARCASTIC) to every single line so characters emote naturally. " +
                "3. Vary cameraMotion across consecutive scenes so playback feels like a real directed 3D movie. " +
                "4. Pick fitting sfxCue cues at dramatic moments (avoid spamming the same SFX on every line). " +
                "5. If the user only gave a 1-sentence topic/idea, expand it into a compelling 4-5 scene dialogue story with 2 characters."
        )
    }

    private fun directorConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storyboardSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDirectorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = directorConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackDirectorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = directorConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryDirectorModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary director model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary director model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackDirectorModel) }
    }

    suspend fun directScript(
        rawScript: String,
        preferredTitle: String,
        defaultStage: StageEnvironment,
        preferredMood: BackgroundMusicMood?,
        voiceLanguage: VoiceLanguage,
        onStreamProgress: (String) -> Unit
    ): VideoProject {
        val promptText = buildString {
            appendLine("Create a complete 3D animated dialogue storyboard from this script:")
            appendLine("Preferred default stage: ${defaultStage.name}")
            if (preferredMood != null) {
                appendLine("Preferred music mood: ${preferredMood.name}")
            }
            appendLine("Voice language setting: ${voiceLanguage.label}")
            if (preferredTitle.isNotBlank()) {
                appendLine("Suggested title: $preferredTitle")
            }
            appendLine()
            appendLine("SCRIPT:")
            appendLine(rawScript.trim())
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamProgress("Directing scenes (${buffer.length} chars)…")
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI director returned an empty storyboard.")
        }

        return parseStoryboardJson(
            jsonString = jsonString,
            rawScript = rawScript,
            preferredTitle = preferredTitle,
            defaultStage = defaultStage,
            preferredMood = preferredMood,
            voiceLanguage = voiceLanguage
        )
    }

    private fun parseStoryboardJson(
        jsonString: String,
        rawScript: String,
        preferredTitle: String,
        defaultStage: StageEnvironment,
        preferredMood: BackgroundMusicMood?,
        voiceLanguage: VoiceLanguage
    ): VideoProject {
        val root = JSONObject(jsonString)
        val projectTitle = preferredTitle.ifBlank {
            root.optString("title", "My 3D Story").ifBlank { "My 3D Story" }
        }
        val musicMood = preferredMood ?: BackgroundMusicMood.fromName(
            root.optString("musicMood", "WARM_ACOUSTIC")
        )

        val charsArray = root.optJSONArray("characters") ?: JSONArray()
        val characters = mutableListOf<VideoCharacter>()
        for (i in 0 until charsArray.length()) {
            val o = charsArray.getJSONObject(i)
            val palette = CHARACTER_PALETTES[i % CHARACTER_PALETTES.size]
            val skin = SKIN_TONES[i % SKIN_TONES.size]
            characters.add(
                VideoCharacter(
                    id = o.optString("id", "char_${i + 1}"),
                    name = o.optString("name", "Character ${i + 1}"),
                    role = o.optString("role", "Lead"),
                    voiceProfile = VoiceProfile.fromName(
                        o.optString("voiceProfile", if (i % 2 == 0) "HERO_MALE" else "HEROINE_FEMALE")
                    ),
                    primaryColorHex = palette.first,
                    secondaryColorHex = palette.second,
                    skinToneHex = skin,
                    hairStyle = o.optString("hairStyle", HAIR_STYLES[i % HAIR_STYLES.size])
                )
            )
        }
        if (characters.isEmpty()) {
            characters.add(
                VideoCharacter(
                    id = "char_1",
                    name = "Narrator",
                    role = "Storyteller",
                    voiceProfile = VoiceProfile.NARRATOR_WARM,
                    primaryColorHex = CHARACTER_PALETTES[0].first,
                    secondaryColorHex = CHARACTER_PALETTES[0].second,
                    skinToneHex = SKIN_TONES[0]
                )
            )
        }

        val scenesArray = root.optJSONArray("scenes") ?: JSONArray()
        val scenes = mutableListOf<DialogueScene>()
        for (i in 0 until scenesArray.length()) {
            val o = scenesArray.getJSONObject(i)
            val rawSpeakerId = o.optString("speakerId", characters.first().id)
            val matchedChar = characters.firstOrNull { it.id == rawSpeakerId }
                ?: characters.firstOrNull { it.name.equals(o.optString("speakerName"), ignoreCase = true) }
                ?: characters[i % characters.size]

            val dialogue = o.optString("dialogue", "").trim()
            if (dialogue.isEmpty()) continue

            val estDuration = o.optDouble("durationSec", 4.5).toFloat().coerceIn(2.8f, 12.0f)
            scenes.add(
                DialogueScene(
                    id = "scene_${UUID.randomUUID().toString().take(8)}",
                    index = scenes.size,
                    title = o.optString("title", "Scene ${scenes.size + 1}"),
                    speakerId = matchedChar.id,
                    speakerName = o.optString("speakerName", matchedChar.name).ifBlank { matchedChar.name },
                    dialogue = dialogue,
                    emotion = CharacterEmotion.fromName(o.optString("emotion", "CALM")),
                    cameraMotion = CameraMotion.fromName(o.optString("cameraMotion", "SLOW_ZOOM_IN")),
                    stage = StageEnvironment.fromName(o.optString("stage", defaultStage.name)),
                    sfxCue = SoundEffectCue.fromName(o.optString("sfxCue", "NONE")),
                    stageAction = o.optString("stageAction", "Expressive dialogue"),
                    durationSec = estDuration
                )
            )
        }

        if (scenes.isEmpty()) {
            throw IllegalStateException("No scenes could be directed from this script. Please try adding more detail.")
        }

        return VideoProject(
            id = "proj_${UUID.randomUUID().toString().take(10)}",
            title = projectTitle,
            rawScript = rawScript.trim(),
            musicMood = musicMood,
            voiceLanguage = voiceLanguage,
            defaultStage = defaultStage,
            characters = characters,
            scenes = scenes,
            createdAtMillis = System.currentTimeMillis()
        )
    }
}
