package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * VoiceManager provides an authentic, cheerful, sweet child voice for preschool learners.
 *
 * It tunes Android TextToSpeech parameters to an authentic young child vocal register:
 * - Fundamental frequency shifted up to child pitch (~1.32f, matching 300-380 Hz)
 * - Gentle, unhurried preschool speech rate (~0.85f) so toddlers can easily follow and repeat
 * - Automatic selection of high-quality child/youthful/female neural voices from installed TTS engines
 * - Zero fast-forward speedup artifacts, delivering crystal-clear, friendly, and expressive narration
 */
class VoiceManager private constructor(private val context: Context) : TextToSpeech.OnInitListener {

    private val scope = CoroutineScope(Dispatchers.Default)
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private val cacheDir = File(context.cacheDir, "voiced_audio_cache").apply { mkdirs() }
    private val pendingUtterances = ConcurrentHashMap<String, String>()

    // Warm child / friendly Indian teacher vocal register:
    // pitch 1.18f gives sweet, cheerful childlike brightness without chipmunk distortion
    // speechRate 0.90f keeps speech clear, lively, and natural (never sluggish or robotic)
    var childPitchFactor: Float = 1.18f
    var childSpeechRate: Float = 0.90f
    var voiceVolume: Float = 1.0f
    private var lastAppliedIsHindi: Boolean? = null

    fun setVolume(volume: Float) {
        voiceVolume = volume.coerceIn(0f, 1f)
        try {
            activeAudioTrack?.setVolume(voiceVolume)
        } catch (e: Exception) {
            Log.w(TAG, "Error setting volume: ${e.message}")
        }
    }

    // Active AudioTrack instance for real-time PCM playback
    private var activeAudioTrack: AudioTrack? = null
    private val trackLock = Any()

    // SoundPool for cached sound effects and voice clips
    private val soundPool: SoundPool by lazy {
        SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .build()
    }
    private val soundPoolCache = ConcurrentHashMap<String, Int>()

    init {
        // Clear any old distorted cached audio files
        try {
            cacheDir.listFiles()?.forEach { it.delete() }
            File(context.cacheDir, "kid_audio_cache").listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            Log.w(TAG, "Could not purge old voice caches: ${e.message}")
        }

        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            // Prefer Indian English (en-IN) for warm Indian child/teacher tone,
            // with graceful fallback to en-GB then en-US if en-IN voice data is unavailable.
            val indianEnglish = Locale.forLanguageTag("en-IN")
            val indianResult = tts?.setLanguage(indianEnglish)
            val ready = if (indianResult != TextToSpeech.LANG_MISSING_DATA &&
                indianResult != TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                true
            } else {
                val usResult = tts?.setLanguage(Locale.US)
                usResult != TextToSpeech.LANG_MISSING_DATA && usResult != TextToSpeech.LANG_NOT_SUPPORTED
            }

            if (ready) {
                isTtsReady = true
                lastAppliedIsHindi = null
                applyChildVoiceTuning(isHindi = false)
                setupUtteranceListener()
            }
        }
    }

    /**
     * Applies vocal acoustic parameters tuned to a sweet, joyful Indian child / warm teacher tone.
     */
    fun applyChildVoiceTuning(isHindi: Boolean = false) {
        val engine = tts ?: return
        val preferredLocale = if (isHindi) {
            Locale.forLanguageTag("hi-IN")
        } else {
            Locale.forLanguageTag("en-IN")
        }

        val langRes = engine.setLanguage(preferredLocale)
        val effectiveLocale = if (langRes == TextToSpeech.LANG_MISSING_DATA ||
            langRes == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            val fallback = if (isHindi) Locale.forLanguageTag("en-IN") else Locale.US
            val fallbackRes = engine.setLanguage(fallback)
            if (fallbackRes == TextToSpeech.LANG_MISSING_DATA ||
                fallbackRes == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                engine.setLanguage(Locale.US)
                Locale.US
            } else {
                fallback
            }
        } else {
            preferredLocale
        }

        try {
            val voices = engine.voices
            if (!voices.isNullOrEmpty()) {
                val bestVoice = selectBestIndianChildVoice(voices, effectiveLocale, isHindi)
                if (bestVoice != null) {
                    engine.voice = bestVoice
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Voice selection exception: ${e.message}")
        }

        // Sweet, lively childlike vocal register with natural clear cadence
        engine.setPitch(childPitchFactor)
        engine.setSpeechRate(childSpeechRate)
        lastAppliedIsHindi = isHindi
    }

    private fun selectBestIndianChildVoice(
        voices: Set<Voice>,
        targetLocale: Locale,
        isHindi: Boolean
    ): Voice? {
        val sameLanguageVoices = voices.filter { voice ->
            voice.locale.language.equals(targetLocale.language, ignoreCase = true)
        }
        if (sameLanguageVoices.isEmpty()) return null

        return sameLanguageVoices.maxByOrNull { voice ->
            var score = 0
            val nameLower = voice.name.lowercase(Locale.ROOT)
            val country = voice.locale.country

            // Strongly prefer Indian voices (IN) for authentic Indian accent & tone
            if (country.equals("IN", ignoreCase = true)) score += 60
            else if (country.equals(targetLocale.country, ignoreCase = true)) score += 20

            // Prefer offline voices for instant zero-lag response
            if (!voice.isNetworkConnectionRequired) score += 30

            // Prefer higher acoustic quality neural voices
            when {
                voice.quality >= Voice.QUALITY_HIGH -> score += 20
                voice.quality >= Voice.QUALITY_NORMAL -> score += 10
            }

            // Favor known warm female / child-friendly Indian & English TTS voices
            val preferredHints = if (isHindi) {
                listOf("hia", "hic", "female", "child", "young", "girl", "kid", "local")
            } else {
                listOf("ene", "ena", "enc", "sfg", "tpc", "female", "child", "young", "girl", "kid", "local")
            }
            if (preferredHints.any { nameLower.contains(it) }) {
                score += 25
            }

            // De-prioritize deep male voices when selecting a warm childlike tone
            val deepMaleHints = listOf("end", "hid", "hie", "male", "man")
            if (deepMaleHints.any { nameLower.contains(it) } && !nameLower.contains("female")) {
                score -= 25
            }

            score
        }
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                if (utteranceId != null) {
                    val filePath = pendingUtterances.remove(utteranceId)
                    if (filePath != null) {
                        val file = File(filePath)
                        if (file.exists() && file.length() > 44) {
                            playWavWithAudioTrackPitchShift(file, childPitchFactor)
                        }
                    }
                }
            }

            override fun onError(utteranceId: String?) {
                if (utteranceId != null) {
                    pendingUtterances.remove(utteranceId)
                }
                Log.e(TAG, "TTS synthesis error on: $utteranceId")
            }
        })
    }

    /**
     * Speaks text using the warm Indian child-friendly voice.
     * High clarity, expressive inflection, and cheerful preschool cadence.
     */
    fun speakChildVoice(text: String, pitchFactor: Float = childPitchFactor, isHindi: Boolean = false) {
        if (text.isBlank()) return

        val params = android.os.Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume)
        }

        if (isTtsReady && tts != null) {
            if (lastAppliedIsHindi != isHindi) {
                applyChildVoiceTuning(isHindi)
            }
            tts?.setPitch(pitchFactor.coerceIn(0.95f, 1.30f))
            tts?.setSpeechRate(childSpeechRate)
            val utteranceId = "utter_${System.currentTimeMillis()}_${(100..999).random()}"
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        } else {
            // Re-attempt init if not ready
            if (tts == null) {
                try {
                    tts = TextToSpeech(context.applicationContext) { status ->
                        if (status == TextToSpeech.SUCCESS) {
                            isTtsReady = true
                            lastAppliedIsHindi = null
                            applyChildVoiceTuning(isHindi)
                            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "retry_${System.currentTimeMillis()}")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Fallback initialization failed", e)
                }
            }
        }
    }

    /**
     * Plays decoded audio file through AudioTrack resampler if raw file manipulation is required.
     */
    fun playWavWithAudioTrackPitchShift(wavFile: File, pitchFactor: Float = childPitchFactor) {
        scope.launch(Dispatchers.IO) {
            try {
                val wavData = readWavFile(wavFile) ?: return@launch
                val pitchShiftedPcm = shiftPitch(wavData.pcmSamples, pitchFactor)
                playPcmStream(pitchShiftedPcm, wavData.sampleRate)
            } catch (e: Exception) {
                Log.e(TAG, "Error playing pitch-shifted WAV", e)
            }
        }
    }

    /**
     * Resamples raw audio using fractional linear interpolation.
     */
    fun shiftPitch(input: ShortArray, pitchFactor: Float): ShortArray {
        if (input.isEmpty() || pitchFactor <= 0f) return input
        if (pitchFactor == 1.0f) return input

        val outputLength = (input.size / pitchFactor).roundToInt().coerceAtLeast(1)
        val output = ShortArray(outputLength)

        for (i in 0 until outputLength) {
            val sourcePos = i * pitchFactor
            val indexFloor = floor(sourcePos).toInt()
            val fraction = sourcePos - indexFloor

            if (indexFloor >= input.size - 1) {
                output[i] = input.last()
            } else {
                val s0 = input[indexFloor].toFloat()
                val s1 = input[indexFloor + 1].toFloat()
                val interpolated = s0 + fraction * (s1 - s0)
                output[i] = interpolated.coerceIn(-32768f, 32767f).toInt().toShort()
            }
        }
        return output
    }

    /**
     * Streams 16-bit PCM audio directly to an Android AudioTrack instance.
     */
    fun playPcmStream(pcmSamples: ShortArray, sampleRate: Int) {
        synchronized(trackLock) {
            stopAudioTrack()

            val channelConfig = AudioFormat.CHANNEL_OUT_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBufferSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            val bufferSize = (pcmSamples.size * 2).coerceAtLeast(minBufferSize)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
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
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcmSamples, 0, pcmSamples.size)
            track.setVolume(voiceVolume)
            track.play()
            activeAudioTrack = track
        }
    }

    /**
     * Plays sound from SoundPool.
     */
    fun playWithSoundPool(wavFile: File, pitchFactor: Float = childPitchFactor) {
        val path = wavFile.absolutePath
        val soundId = soundPoolCache[path] ?: run {
            val id = soundPool.load(path, 1)
            soundPoolCache[path] = id
            id
        }

        soundPool.play(soundId, voiceVolume, voiceVolume, 1, 0, pitchFactor.coerceIn(0.5f, 2.0f))
    }

    private fun stopAudioTrack() {
        try {
            activeAudioTrack?.stop()
            activeAudioTrack?.release()
            activeAudioTrack = null
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping AudioTrack: ${e.message}")
        }
    }

    /**
     * Parses standard 16-bit PCM WAV file into raw short samples and sample rate.
     */
    private fun readWavFile(file: File): WavData? {
        if (!file.exists() || file.length() < 44) return null
        val bytes = file.readBytes()
        if (bytes.size < 44) return null

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

        val riff = String(bytes, 0, 4)
        val wave = String(bytes, 8, 4)
        if (riff != "RIFF" || wave != "WAVE") return null

        val channels = buffer.getShort(22).toInt()
        val sampleRate = buffer.getInt(24)

        var dataOffset = 36
        while (dataOffset < bytes.size - 8) {
            val tag = String(bytes, dataOffset, 4)
            val subchunkSize = buffer.getInt(dataOffset + 4)
            if (tag == "data") {
                dataOffset += 8
                val numSamples = subchunkSize / 2
                val samples = ShortArray(numSamples)
                buffer.position(dataOffset)
                for (i in 0 until numSamples) {
                    samples[i] = buffer.short
                }

                val monoSamples = if (channels == 2) {
                    val mono = ShortArray(numSamples / 2)
                    for (i in mono.indices) {
                        mono[i] = samples[i * 2]
                    }
                    mono
                } else {
                    samples
                }

                return WavData(sampleRate, monoSamples)
            }
            dataOffset += 8 + subchunkSize
        }
        return null
    }

    fun shutdown() {
        stopAudioTrack()
        try {
            soundPool.release()
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.e(TAG, "Error shutting down VoiceManager", e)
        }
    }

    private data class WavData(
        val sampleRate: Int,
        val pcmSamples: ShortArray
    )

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
