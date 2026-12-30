package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.BackgroundMusicMood
import com.example.model.SoundEffectCue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private const val SAMPLE_RATE = 22_050

/**
 * Generates ambient cinematic background music loops and one-shot SFX cues on-device using AudioTrack.
 * Zero network cost, zero external audio assets, 100% free.
 */
class ProceduralSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var musicJob: Job? = null
    private var currentMood: BackgroundMusicMood = BackgroundMusicMood.SILENT

    @Volatile
    private var musicVolume: Float = 0.34f

    @Volatile
    private var sfxVolume: Float = 0.70f

    fun setMusicVolume(volume: Float) {
        musicVolume = volume.coerceIn(0f, 1f)
    }

    fun setSfxVolume(volume: Float) {
        sfxVolume = volume.coerceIn(0f, 1f)
    }

    fun startMusic(mood: BackgroundMusicMood) {
        if (mood == BackgroundMusicMood.SILENT) {
            stopMusic()
            return
        }
        if (musicJob?.isActive == true && currentMood == mood) return
        stopMusic()
        currentMood = mood

        musicJob = scope.launch {
            val bufferSize = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(SAMPLE_RATE / 4)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            try {
                track.play()
                val chunkSamples = 2048
                val pcm = ShortArray(chunkSamples)
                var sampleIndex = 0L
                val rng = Random(42)
                var rainLP = 0.0

                while (isActive) {
                    val vol = musicVolume * 0.42f
                    for (i in 0 until chunkSamples) {
                        val t = sampleIndex.toDouble() / SAMPLE_RATE.toDouble()
                        val raw = synthesizeMusicSample(mood, t, rng, rainLP).let { (s, lp) ->
                            rainLP = lp
                            s
                        }
                        val sample = (raw * vol * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = sample.toShort()
                        sampleIndex++
                    }
                    track.write(pcm, 0, chunkSamples)
                }
            } catch (_: Exception) {
                // Ignore AudioTrack interruptions cleanly when stopping.
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun synthesizeMusicSample(
        mood: BackgroundMusicMood,
        t: Double,
        rng: Random,
        prevLP: Double
    ): Pair<Double, Double> {
        return when (mood) {
            BackgroundMusicMood.CINEMATIC_EPIC -> {
                // Warm D-minor to C-major to Bb-major cinematic chord swell
                val chordIdx = ((t / 4.0).toInt()) % 4
                val roots = doubleArrayOf(146.83, 130.81, 116.54, 110.0)
                val thirds = doubleArrayOf(220.0, 196.0, 174.61, 164.81)
                val fifths = doubleArrayOf(293.66, 261.63, 233.08, 220.0)
                val root = roots[chordIdx]
                val barPos = (t % 4.0) / 4.0
                val env = 0.55 + 0.45 * sin(barPos * PI)
                val bass = sin(2.0 * PI * (root / 2.0) * t) * 0.35
                val pad = (sin(2.0 * PI * root * t) + 0.65 * sin(2.0 * PI * thirds[chordIdx] * t) +
                    0.5 * sin(2.0 * PI * fifths[chordIdx] * t)) * 0.16
                val pulse = exp(-((t % 1.0) * 6.5)) * sin(2.0 * PI * (root / 2.0) * t) * 0.28
                ((bass + pad) * env + pulse) to prevLP
            }

            BackgroundMusicMood.WARM_ACOUSTIC -> {
                // Gentle plucked acoustic progression (G - Em - C - D)
                val chords = arrayOf(
                    doubleArrayOf(196.0, 246.94, 293.66, 392.0),
                    doubleArrayOf(164.81, 196.0, 246.94, 329.63),
                    doubleArrayOf(130.81, 196.0, 261.63, 329.63),
                    doubleArrayOf(146.83, 220.0, 293.66, 369.99)
                )
                val chord = chords[((t / 2.4).toInt()) % chords.size]
                val noteIdx = ((t / 0.6).toInt()) % 4
                val noteTime = t % 0.6
                val freq = chord[noteIdx]
                val pluck = (sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)) *
                    exp(-noteTime * 4.8) * 0.42
                val warmPad = sin(2.0 * PI * (chord[0] / 2.0) * t) * 0.16
                (pluck + warmPad) to prevLP
            }

            BackgroundMusicMood.SUSPENSE_DRONE -> {
                // Deep pulsing minor-second suspense drone
                val sub = sin(2.0 * PI * 55.0 * t + sin(2.0 * PI * 0.25 * t) * 0.6) * 0.35
                val tension = sin(2.0 * PI * 58.27 * t) * 0.22
                val high = sin(2.0 * PI * 220.0 * t) * (0.04 + 0.04 * sin(2.0 * PI * 0.15 * t))
                val beat = exp(-((t % 1.2) * 8.0)) * sin(2.0 * PI * 48.0 * t) * 0.32
                (sub + tension + high + beat) to prevLP
            }

            BackgroundMusicMood.RAIN_NIGHT -> {
                // Filtered soft rain noise + delicate distant chimes
                val white = rng.nextDouble(-1.0, 1.0)
                val lp = prevLP * 0.88 + white * 0.12
                val chimeNotes = doubleArrayOf(523.25, 493.88, 392.0, 440.0, 329.63)
                val chimeTime = t % 2.8
                val chimeFreq = chimeNotes[((t / 2.8).toInt()) % chimeNotes.size]
                val chime = sin(2.0 * PI * chimeFreq * t) * exp(-chimeTime * 2.2) * 0.22
                (lp * 0.55 + chime) to lp
            }

            BackgroundMusicMood.HAPPY_UPBEAT -> {
                // Bright upbeat marimba-style arpeggio (C - G - Am - F)
                val arp = arrayOf(
                    doubleArrayOf(261.63, 329.63, 392.0, 523.25),
                    doubleArrayOf(196.0, 246.94, 293.66, 392.0),
                    doubleArrayOf(220.0, 261.63, 329.63, 440.0),
                    doubleArrayOf(174.61, 220.0, 261.63, 349.23)
                )
                val chord = arp[((t / 1.6).toInt()) % arp.size]
                val noteTime = t % 0.4
                val freq = chord[((t / 0.4).toInt()) % 4]
                val mallet = sin(2.0 * PI * freq * t) * exp(-noteTime * 7.5) * 0.36
                val bounce = sin(2.0 * PI * (chord[0] / 2.0) * t) * exp(-((t % 0.8) * 6.0)) * 0.24
                (mallet + bounce) to prevLP
            }

            BackgroundMusicMood.SOFT_PIANO -> {
                val melody = doubleArrayOf(261.63, 293.66, 329.63, 392.0, 329.63, 293.66, 246.94, 220.0)
                val step = ((t / 1.4).toInt()) % melody.size
                val noteT = t % 1.4
                val f = melody[step]
                val key = (sin(2.0 * PI * f * t) + 0.3 * sin(4.0 * PI * f * t) + 0.1 * sin(6.0 * PI * f * t)) *
                    exp(-noteT * 2.5) * 0.32
                val bass = sin(2.0 * PI * (f / 2.0) * t) * exp(-noteT * 1.4) * 0.18
                (key + bass) to prevLP
            }

            BackgroundMusicMood.SILENT -> 0.0 to prevLP
        }
    }

    fun playSfx(cue: SoundEffectCue) {
        if (cue == SoundEffectCue.NONE || sfxVolume <= 0.01f) return
        scope.launch {
            val durationSec = when (cue) {
                SoundEffectCue.THUNDER -> 1.6
                SoundEffectCue.HEARTBEAT -> 0.95
                SoundEffectCue.WHOOSH -> 0.65
                SoundEffectCue.CHIME -> 0.9
                SoundEffectCue.APPLAUSE -> 0.55
                SoundEffectCue.DRAMATIC_HIT -> 1.1
                SoundEffectCue.NONE -> 0.0
            }
            val totalSamples = (SAMPLE_RATE * durationSec).toInt()
            if (totalSamples <= 0) return@launch
            val pcm = ShortArray(totalSamples)
            val rng = Random(cue.ordinal + 99)
            var lp = 0.0
            val gain = sfxVolume * 0.72f

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE.toDouble()
                val p = i.toDouble() / totalSamples.toDouble()
                val sample = when (cue) {
                    SoundEffectCue.WHOOSH -> {
                        val white = rng.nextDouble(-1.0, 1.0)
                        val alpha = 0.04 + 0.38 * sin(p * PI)
                        lp = lp * (1.0 - alpha) + white * alpha
                        lp * sin(p * PI) * 1.3
                    }
                    SoundEffectCue.THUNDER -> {
                        val white = rng.nextDouble(-1.0, 1.0)
                        lp = lp * 0.96 + white * 0.04
                        val rumble = sin(2.0 * PI * 46.0 * t) * 0.35 + lp * 2.2
                        rumble * exp(-t * 1.9) * (1.0 - exp(-t * 25.0))
                    }
                    SoundEffectCue.HEARTBEAT -> {
                        val beat1 = exp(-((t - 0.08).let { it * it } / 0.003)) * sin(2.0 * PI * 58.0 * t)
                        val beat2 = exp(-((t - 0.38).let { it * it } / 0.0025)) * sin(2.0 * PI * 68.0 * t) * 0.85
                        (beat1 + beat2) * 0.95
                    }
                    SoundEffectCue.CHIME -> {
                        (sin(2.0 * PI * 880.0 * t) * 0.45 +
                            sin(2.0 * PI * 1318.5 * t) * 0.35 +
                            sin(2.0 * PI * 1760.0 * t) * 0.25) * exp(-t * 3.8)
                    }
                    SoundEffectCue.APPLAUSE -> {
                        val pop1 = exp(-t * 12.0) * sin(2.0 * PI * (380.0 + 420.0 * p) * t)
                        val pop2 = if (t > 0.14) exp(-(t - 0.14) * 10.0) * sin(2.0 * PI * 760.0 * t) else 0.0
                        (pop1 * 0.6 + pop2 * 0.5)
                    }
                    SoundEffectCue.DRAMATIC_HIT -> {
                        val dropFreq = 120.0 * exp(-t * 3.2) + 32.0
                        sin(2.0 * PI * dropFreq * t) * exp(-t * 2.6) * 0.95
                    }
                    SoundEffectCue.NONE -> 0.0
                }
                pcm[i] = (sample * gain * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = (durationSec * 1000).toLong() + 80L
                Thread.sleep(sleepMs)
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
        currentMood = BackgroundMusicMood.SILENT
    }

    fun release() {
        stopMusic()
        scope.cancel()
    }
}
