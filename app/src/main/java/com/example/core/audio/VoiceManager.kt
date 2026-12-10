package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * VoiceManager delivers Tiny Trails' unified, adorable Indian child voice ("Chutki")
 * across the entire application in both Hindi (hi-IN) and Indian English (en-IN).
 *
 * Architecture:
 * 1. Primary Engine: Firebase AI Logic neural TTS (`gemini-3.1-flash-tts-preview`)
 *    with a single consistent youthful voice profile ("Leda"), Indian accent style
 *    direction, and persistent disk PCM cache for instant zero-latency replay.
 *    No artificial pitch-shifting distortion is used.
 * 2. Offline Backup: On-device Android TextToSpeech strictly configured for `hi-IN`
 *    and `en-IN` with natural pitch (no robotic pitch hacks) when offline or if cloud
 *    synthesis encounters an error.
 */
class VoiceManager private constructor(private val context: Context) : TextToSpeech.OnInitListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val neuralEngine = GeminiChildVoiceEngine(context.applicationContext)

    val neuralVoiceState: StateFlow<NeuralVoiceState> = neuralEngine.state

    private var tts: TextToSpeech? = null
    private var isLocalTtsReady = false
    private var lastAppliedIsHindi: Boolean? = null

    @Volatile
    var preferredLanguage: String = "en"

    @Volatile
    var voiceVolume: Float = 0.90f
        private set

    @Volatile
    var voiceSpeed: Float = 0.95f
        private set

    // Natural on-device Indian fallback pitch (gentle warmth, never pitch-shifted baby robot)
    var localFallbackPitch: Float = 1.08f

    private var activeSpeechJob: Job? = null
    private var activeAudioTrack: AudioTrack? = null
    private var activePaceTier: VoicePaceTier = VoicePaceTier.NORMAL
    private val trackLock = Any()
    private val speechGeneration = AtomicLong(0L)

    init {
        // Purge any legacy distorted pitch-shifted WAV caches from older app versions
        try {
            File(context.cacheDir, "voiced_audio_cache").listFiles()?.forEach { it.delete() }
            File(context.cacheDir, "kid_audio_cache").listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            Log.w(TAG, "Could not clean legacy voice caches: ${e.message}")
        }

        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize fallback TextToSpeech", e)
        }
    }

    fun setVolume(volume: Float) {
        voiceVolume = volume.coerceIn(0f, 1f)
        synchronized(trackLock) {
            try {
                activeAudioTrack?.setVolume(voiceVolume)
            } catch (e: Exception) {
                Log.w(TAG, "Error setting volume: ${e.message}")
            }
        }
    }

    fun setVoiceSpeed(speed: Float) {
        voiceSpeed = speed.coerceIn(0.70f, 1.30f)
        try {
            tts?.setSpeechRate(voiceSpeed)
        } catch (e: Exception) {
            Log.w(TAG, "Error updating fallback TTS speed: ${e.message}")
        }
        synchronized(trackLock) {
            val track = activeAudioTrack ?: return
            applyPitchPreservingSpeed(track, activePaceTier)
        }
    }

    private fun applyPitchPreservingSpeed(track: AudioTrack, paceTier: VoicePaceTier) {
        try {
            // Fine speed ratio relative to the synthesized pace tier, preserving exact vocal pitch (1.0f)
            val ratio = (voiceSpeed / paceTier.nominalSpeed).coerceIn(0.84f, 1.20f)
            val params = PlaybackParams()
                .setSpeed(ratio)
                .setPitch(1.0f)
            track.playbackParams = params
        } catch (e: Exception) {
            Log.w(TAG, "PlaybackParams speed adjustment skipped: ${e.message}")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val indianEnglish = Locale.forLanguageTag("en-IN")
            val res = tts?.setLanguage(indianEnglish)
            val ready = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            isLocalTtsReady = ready || run {
                val fallback = tts?.setLanguage(Locale.forLanguageTag("hi-IN"))
                fallback != TextToSpeech.LANG_MISSING_DATA && fallback != TextToSpeech.LANG_NOT_SUPPORTED
            }
            if (isLocalTtsReady) {
                lastAppliedIsHindi = null
                applyLocalIndianVoiceTuning(isHindi = preferredLanguage == "hi")
            }
        }
    }

    /**
     * Speaks [text] using the consistent cute Indian child neural voice ("Chutki").
     * Automatically detects Devanagari Hindi script or uses [isHindi] / [preferredLanguage].
     */
    fun speakChildVoice(
        text: String,
        isHindi: Boolean = (preferredLanguage == "hi")
    ) {
        if (text.isBlank()) return

        val resolvedHindi = isHindi || containsDevanagari(text)
        val token = speechGeneration.incrementAndGet()

        // Cancel any previous speech synthesis & stop currently playing clip immediately
        activeSpeechJob?.cancel()
        stopActivePlayback()

        activeSpeechJob = scope.launch {
            try {
                val neuralResult = neuralEngine.synthesizeSpeech(
                    text = text,
                    isHindi = resolvedHindi,
                    voiceSpeed = voiceSpeed
                )

                // Drop stale speech if a newer utterance was triggered while synthesizing
                if (!isActive || speechGeneration.get() != token) return@launch

                neuralResult.onSuccess { clip ->
                    playRawPcmBytes(clip.pcmBytes, clip.sampleRate, clip.paceTier, token)
                    if (speechGeneration.get() == token) {
                        neuralEngine.markIdle()
                    }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Neural TTS unavailable (${error.message}); using local Indian TTS backup")
                    if (isActive && speechGeneration.get() == token) {
                        speakWithLocalIndianTts(text, resolvedHindi)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected voice playback error", e)
                if (isActive && speechGeneration.get() == token) {
                    speakWithLocalIndianTts(text, resolvedHindi)
                }
            }
        }
    }

    fun stopSpeaking() {
        speechGeneration.incrementAndGet()
        activeSpeechJob?.cancel()
        stopActivePlayback()
        neuralEngine.markIdle()
    }

    private fun stopActivePlayback() {
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping local TTS: ${e.message}")
        }
        synchronized(trackLock) {
            try {
                activeAudioTrack?.pause()
                activeAudioTrack?.flush()
                activeAudioTrack?.stop()
                activeAudioTrack?.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping AudioTrack: ${e.message}")
            } finally {
                activeAudioTrack = null
            }
        }
    }

    /**
     * Streams synthesized 16-bit mono PCM bytes directly through AudioTrack at the exact
     * neural sample rate (typically 24 kHz) with pitch-preserving fine speed tuning.
     */
    private fun playRawPcmBytes(
        pcmBytes: ByteArray,
        sampleRate: Int,
        paceTier: VoicePaceTier,
        token: Long
    ) {
        if (pcmBytes.size < 2) return
        val alignedLength = pcmBytes.size - (pcmBytes.size % 2)

        val channelConfig = AudioFormat.CHANNEL_OUT_MONO
        val audioFormat = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            .coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(audioFormat)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelConfig)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        synchronized(trackLock) {
            if (speechGeneration.get() != token) {
                track.release()
                return
            }
            activeAudioTrack?.let { old ->
                try {
                    old.pause()
                    old.flush()
                    old.stop()
                    old.release()
                } catch (_: Exception) {
                }
            }
            activeAudioTrack = track
            activePaceTier = paceTier
        }

        try {
            track.setVolume(voiceVolume)
            track.play()
            applyPitchPreservingSpeed(track, paceTier)

            val chunkSize = minBuf.coerceAtLeast(4096)
            var offset = 0
            while (offset < alignedLength && speechGeneration.get() == token) {
                val toWrite = minOf(chunkSize, alignedLength - offset)
                val written = track.write(pcmBytes, offset, toWrite)
                if (written <= 0) break
                offset += written
            }

            // Allow hardware audio buffer to finish draining cleanly if still active
            if (speechGeneration.get() == token) {
                val tailMs = ((minBuf.toLong() * 1000L) / (sampleRate * 2L)).coerceIn(80L, 260L)
                Thread.sleep(tailMs)
            }
        } catch (_: InterruptedException) {
            // Cancelled cleanly by a newer utterance
        } catch (e: Exception) {
            Log.e(TAG, "Error streaming neural PCM audio", e)
        } finally {
            synchronized(trackLock) {
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
            }
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Local on-device Indian TTS backup strictly targeting hi-IN and en-IN
     * with natural voice settings (avoiding robotic pitch shifting).
     */
    private fun applyLocalIndianVoiceTuning(isHindi: Boolean) {
        val engine = tts ?: return
        val preferredLocale = if (isHindi) {
            Locale.forLanguageTag("hi-IN")
        } else {
            Locale.forLanguageTag("en-IN")
        }

        val res = engine.setLanguage(preferredLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Stay within Indian locales first before any fallback
            val altIndian = if (isHindi) Locale.forLanguageTag("en-IN") else Locale.forLanguageTag("hi-IN")
            engine.setLanguage(altIndian)
        }

        try {
            val voices = engine.voices
            if (!voices.isNullOrEmpty()) {
                val best = selectConsistentIndianVoice(voices, preferredLocale, isHindi)
                if (best != null) {
                    engine.voice = best
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Local Indian voice selection warning: ${e.message}")
        }

        engine.setPitch(localFallbackPitch)
        engine.setSpeechRate(voiceSpeed)
        lastAppliedIsHindi = isHindi
    }

    private fun selectConsistentIndianVoice(
        voices: Set<Voice>,
        targetLocale: Locale,
        isHindi: Boolean
    ): Voice? {
        val candidates = voices.filter { voice ->
            voice.locale.language.equals(targetLocale.language, ignoreCase = true)
        }
        if (candidates.isEmpty()) return null

        return candidates.maxByOrNull { voice ->
            var score = 0
            val nameLower = voice.name.lowercase(Locale.ROOT)

            // Strongly prefer Indian locale (IN); actively avoid US/GB accents
            when {
                voice.locale.country.equals("IN", ignoreCase = true) -> score += 100
                voice.locale.country.equals("US", ignoreCase = true) ||
                    voice.locale.country.equals("GB", ignoreCase = true) -> score -= 50
            }

            if (!voice.isNetworkConnectionRequired) score += 30
            if (voice.quality >= Voice.QUALITY_HIGH) score += 20
            else if (voice.quality >= Voice.QUALITY_NORMAL) score += 10

            val preferredFemaleIndian = if (isHindi) {
                listOf("hia", "hic", "female", "local")
            } else {
                listOf("ene", "ena", "enc", "female", "local")
            }
            if (preferredFemaleIndian.any { nameLower.contains(it) }) score += 25

            val maleHints = listOf("end", "hid", "hie", "male")
            if (maleHints.any { nameLower.contains(it) } && !nameLower.contains("female")) {
                score -= 25
            }

            score
        }
    }

    private fun speakWithLocalIndianTts(text: String, isHindi: Boolean) {
        val engine = tts ?: return
        if (!isLocalTtsReady) return
        if (lastAppliedIsHindi != isHindi) {
            applyLocalIndianVoiceTuning(isHindi)
        }
        engine.setSpeechRate(voiceSpeed)
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume)
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "local_${System.currentTimeMillis()}")
    }

    private fun containsDevanagari(text: String): Boolean {
        return text.any { ch -> ch in '\u0900'..'\u097F' }
    }

    fun shutdown() {
        stopSpeaking()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.e(TAG, "Error shutting down VoiceManager", e)
        }
    }

    companion object {
        private const val TAG = "VoiceManager"

        @Volatile
        private var INSTANCE: VoiceManager? = null

        fun getInstance(context: Context): VoiceManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: VoiceManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
