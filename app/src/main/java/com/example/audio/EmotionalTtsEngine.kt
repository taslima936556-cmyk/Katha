package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.model.CharacterEmotion
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "EmotionalTtsEngine"

data class TtsPlaybackState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeUtteranceId: String? = null,
    val wordPulseTick: Int = 0,
    val lastSpokenCharIndex: Int = 0
)

class EmotionalTtsEngine(context: Context) {
    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var availableVoices: List<Voice> = emptyList()
    private var onUtteranceComplete: ((String) -> Unit)? = null
    private var currentVolume: Float = 1.0f

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                availableVoices = engine?.voices?.toList().orEmpty()
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            isSpeaking = true,
                            activeUtteranceId = utteranceId,
                            wordPulseTick = _state.value.wordPulseTick + 1,
                            lastSpokenCharIndex = 0
                        )
                    }

                    override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                        _state.value = _state.value.copy(
                            isSpeaking = true,
                            wordPulseTick = _state.value.wordPulseTick + 1,
                            lastSpokenCharIndex = start
                        )
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            isSpeaking = false,
                            activeUtteranceId = null
                        )
                        utteranceId?.let { onUtteranceComplete?.invoke(it) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            isSpeaking = false,
                            activeUtteranceId = null
                        )
                        utteranceId?.let { onUtteranceComplete?.invoke(it) }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        Log.w(TAG, "TTS error code=$errorCode for $utteranceId")
                        _state.value = _state.value.copy(
                            isSpeaking = false,
                            activeUtteranceId = null
                        )
                        utteranceId?.let { onUtteranceComplete?.invoke(it) }
                    }
                })
                _state.value = _state.value.copy(isReady = true)
            } else {
                Log.e(TAG, "TTS init failed with status $status")
                _state.value = _state.value.copy(isReady = false)
            }
        }
    }

    fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
    }

    fun speakDialogue(
        text: String,
        emotion: CharacterEmotion,
        voiceProfile: VoiceProfile,
        language: VoiceLanguage,
        onComplete: ((String) -> Unit)? = null
    ): String? {
        val engine = tts ?: return null
        if (!_state.value.isReady) {
            onComplete?.invoke("tts_not_ready")
            return null
        }

        onUtteranceComplete = onComplete
        val targetLocale = Locale.forLanguageTag(language.bcp47)
        val langResult = engine.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Gracefully fall back to Indian English or default locale so speech never goes silent.
            val fallback = if (engine.isLanguageAvailable(Locale.forLanguageTag("en-IN")) >= TextToSpeech.LANG_AVAILABLE) {
                Locale.forLanguageTag("en-IN")
            } else {
                Locale.US
            }
            engine.setLanguage(fallback)
        }

        pickBestVoice(targetLocale, voiceProfile.preferFemaleVoice)?.let { chosen ->
            try {
                engine.voice = chosen
            } catch (e: Exception) {
                Log.w(TAG, "Could not assign specific TTS voice", e)
            }
        }

        // Combine character base tone + emotion modulation for expressive speech.
        val pitch = (voiceProfile.basePitch * emotion.pitchMultiplier).coerceIn(0.55f, 1.75f)
        val rate = (voiceProfile.baseRate * emotion.rateMultiplier).coerceIn(0.62f, 1.55f)
        engine.setPitch(pitch)
        engine.setSpeechRate(rate)

        val utteranceId = "utt_${UUID.randomUUID().toString().take(8)}"
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume)
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        return utteranceId
    }

    private fun pickBestVoice(locale: Locale, preferFemale: Boolean): Voice? {
        if (availableVoices.isEmpty()) return null
        val matching = availableVoices.filter {
            it.locale.language.equals(locale.language, ignoreCase = true)
        }
        if (matching.isEmpty()) return null
        val gendered = matching.filter { v ->
            val name = v.name.lowercase(Locale.ROOT)
            if (preferFemale) {
                name.contains("female") || name.contains("f-") || name.contains("-f") ||
                    name.contains("hie") || name.contains("hia") || name.contains("hid")
            } else {
                name.contains("male") || name.contains("m-") || name.contains("-m") ||
                    name.contains("hib") || name.contains("hic") || name.contains("hie").not()
            }
        }
        return gendered.firstOrNull { !it.isNetworkConnectionRequired }
            ?: gendered.firstOrNull()
            ?: matching.firstOrNull { !it.isNetworkConnectionRequired }
            ?: matching.firstOrNull()
    }

    fun stop() {
        onUtteranceComplete = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isSpeaking = false, activeUtteranceId = null)
    }

    fun release() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
