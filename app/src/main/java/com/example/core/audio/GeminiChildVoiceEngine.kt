package com.example.core.audio

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Real-time status of the Gemini Neural Child Voice Engine so UI can display
 * synthesis/playback state and surface authentic errors transparently.
 */
sealed interface NeuralVoiceState {
    data object Idle : NeuralVoiceState
    data class Synthesizing(val text: String, val isHindi: Boolean) : NeuralVoiceState
    data class Speaking(val text: String, val isHindi: Boolean, val fromCache: Boolean) : NeuralVoiceState
    data class Error(val message: String) : NeuralVoiceState
}

enum class VoicePaceTier(val cacheTag: String, val nominalSpeed: Float) {
    GENTLE("slow", 0.80f),
    NORMAL("normal", 1.00f),
    LIVELY("lively", 1.15f);

    companion object {
        fun fromSpeed(speed: Float): VoicePaceTier = when {
            speed < 0.88f -> GENTLE
            speed > 1.08f -> LIVELY
            else -> NORMAL
        }
    }
}

data class SynthesizedAudioClip(
    val pcmBytes: ByteArray,
    val sampleRate: Int,
    val fromCache: Boolean,
    val paceTier: VoicePaceTier = VoicePaceTier.NORMAL
)

/**
 * High-fidelity neural Text-to-Speech engine powered by Firebase AI Logic
 * (`gemini-3.1-flash-tts-preview`).
 *
 * Uses a single consistent youthful voice profile ("Leda") with expressive Indian
 * child director prompts across both Indian English (en-IN) and Hindi (hi-IN)
 * so the app sounds like a warm, playful 4–7 year old Indian cartoon friend.
 *
 * Synthesized PCM clips are cached on disk (SHA-256 keyed) for instant zero-latency replay.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiChildVoiceEngine(context: Context) {

    private val cacheDir = File(context.cacheDir, CACHE_FOLDER_NAME).apply { mkdirs() }

    private val _state = MutableStateFlow<NeuralVoiceState>(NeuralVoiceState.Idle)
    val state: StateFlow<NeuralVoiceState> = _state.asStateFlow()

    // Lazy initialization ensures Firebase.ai is only evaluated after App Check is configured.
    private val indianEnglishModel: GenerativeModel by lazy {
        createTtsModel(languageCode = LOCALE_INDIAN_ENGLISH)
    }

    private val hindiModel: GenerativeModel by lazy {
        createTtsModel(languageCode = LOCALE_HINDI_INDIA)
    }

    private fun createTtsModel(languageCode: String): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(VOICE_NAME),
                    languageCode = languageCode
                )
            }
        )
    }

    /**
     * Synthesizes (or retrieves from disk cache) natural 16-bit PCM speech for [text]
     * in either Hindi (hi-IN) or Indian English (en-IN), shaped to [voiceSpeed].
     */
    suspend fun synthesizeSpeech(
        text: String,
        isHindi: Boolean,
        voiceSpeed: Float = 0.95f
    ): Result<SynthesizedAudioClip> {
        val cleanText = sanitizeForSpeech(text)
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Spoken text is empty"))
        }

        val paceTier = VoicePaceTier.fromSpeed(voiceSpeed)
        val langTag = if (isHindi) LOCALE_HINDI_INDIA else LOCALE_INDIAN_ENGLISH
        val cacheKey = sha256("$CACHE_SCHEMA_VERSION|$VOICE_NAME|$langTag|${paceTier.cacheTag}|$cleanText")
        val cachedFile = File(cacheDir, "$cacheKey.pcm")

        // 1. Instant zero-latency playback from on-disk neural audio cache
        readCachedClip(cachedFile, paceTier)?.let { cached ->
            _state.value = NeuralVoiceState.Speaking(cleanText, isHindi, fromCache = true)
            return Result.success(cached)
        }

        // 2. Synthesize fresh expressive audio via Firebase AI Logic (gemini-3.1-flash-tts-preview)
        _state.value = NeuralVoiceState.Synthesizing(cleanText, isHindi)
        return try {
            val model = if (isHindi) hindiModel else indianEnglishModel
            val directedPrompt = buildChildStylePrompt(cleanText, isHindi, paceTier)

            val response = withTimeout(SYNTHESIS_TIMEOUT_MS) {
                model.generateContent(directedPrompt)
            }

            val audioPart = response.candidates
                .asSequence()
                .flatMap { it.content.parts.asSequence() }
                .filterIsInstance<InlineDataPart>()
                .firstOrNull { it.inlineData.isNotEmpty() }

            if (audioPart == null) {
                val msg = "Neural voice model returned no audio data."
                Log.e(TAG, msg)
                _state.value = NeuralVoiceState.Error(msg)
                return Result.failure(IllegalStateException(msg))
            }

            val parsed = extractPcmAndSampleRate(audioPart.inlineData, audioPart.mimeType, paceTier)
            if (parsed.pcmBytes.isEmpty()) {
                val msg = "Neural voice audio payload was empty."
                Log.e(TAG, msg)
                _state.value = NeuralVoiceState.Error(msg)
                return Result.failure(IllegalStateException(msg))
            }

            writeCachedClip(cachedFile, parsed.sampleRate, parsed.pcmBytes)
            trimCacheIfNeeded()

            _state.value = NeuralVoiceState.Speaking(cleanText, isHindi, fromCache = false)
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            val msg = "Neural voice synthesis timed out. Check network connection."
            Log.e(TAG, msg, e)
            _state.value = NeuralVoiceState.Error(msg)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Neural voice synthesis failed."
            Log.e(TAG, "Gemini TTS synthesis failed: $msg", e)
            _state.value = NeuralVoiceState.Error(msg)
            Result.failure(e)
        }
    }

    fun markIdle() {
        if (_state.value is NeuralVoiceState.Speaking || _state.value is NeuralVoiceState.Synthesizing) {
            _state.value = NeuralVoiceState.Idle
        }
    }

    /**
     * Crafts a consistent director's prompt that produces a cute, innocent, playful
     * 4–7 year old Indian girl child voice in Indian English or Hindi without pitch hacks.
     */
    private fun buildChildStylePrompt(text: String, isHindi: Boolean, paceTier: VoicePaceTier): String {
        val paceCue = when (paceTier) {
            VoicePaceTier.GENTLE -> "very slowly, gently, and extra clearly with soft pauses so a young toddler can easily repeat every word"
            VoicePaceTier.NORMAL -> "slowly, clearly, softly, and with playful cartoon-friend excitement and gentle natural pauses"
            VoicePaceTier.LIVELY -> "at an upbeat, lively, cheerful cartoon-friend pace while staying crystal clear and easy for kids to follow"
        }
        return if (isHindi) {
            "Speak the following Hindi line aloud in a cute, sweet, innocent, cheerful 5-year-old Indian girl child's voice " +
                "with a completely natural native Indian Hindi accent. Speak $paceCue, like an adorable Indian kids show friend teaching a young child. " +
                "Speak ONLY the line inside the quotes:\n\"$text\""
        } else {
            "Speak the following English line aloud in a cute, sweet, innocent, cheerful 5-year-old Indian girl child's voice " +
                "with a warm, completely natural Indian English accent (never American or British). Speak $paceCue, celebrating and encouraging a young learner. " +
                "Speak ONLY the line inside the quotes:\n\"$text\""
        }
    }

    /**
     * Strips emoji symbols that shouldn't be verbalized while preserving English,
     * Hindi Devanagari script, numbers, and expressive punctuation.
     */
    private fun sanitizeForSpeech(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val cp = raw.codePointAt(i)
            val charCount = Character.charCount(cp)
            val isEmojiOrSymbol = cp in 0x1F000..0x1FAFF ||
                cp in 0x2600..0x27BF ||
                cp == 0xFE0F ||
                cp == 0x200D
            if (!isEmojiOrSymbol) {
                sb.appendCodePoint(cp)
            }
            i += charCount
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun extractPcmAndSampleRate(
        rawBytes: ByteArray,
        mimeType: String,
        paceTier: VoicePaceTier
    ): SynthesizedAudioClip {
        // Check if payload has a RIFF/WAVE header and extract PCM body + sample rate
        if (rawBytes.size > 44 &&
            rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte()
        ) {
            val headerBuf = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN)
            val sampleRate = headerBuf.getInt(24).coerceIn(8000, 48000)
            var offset = 12
            while (offset + 8 <= rawBytes.size) {
                val chunkId = String(rawBytes, offset, 4)
                val chunkSize = headerBuf.getInt(offset + 4)
                if (chunkId == "data") {
                    val dataStart = offset + 8
                    val dataEnd = (dataStart + chunkSize).coerceAtMost(rawBytes.size)
                    return SynthesizedAudioClip(
                        pcmBytes = rawBytes.copyOfRange(dataStart, dataEnd),
                        sampleRate = sampleRate,
                        fromCache = false,
                        paceTier = paceTier
                    )
                }
                offset += 8 + chunkSize.coerceAtLeast(0)
            }
        }

        // Raw linear 16-bit PCM (audio/L16;codec=pcm;rate=24000 or audio/pcm;rate=24000)
        val parsedRate = RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: DEFAULT_TTS_SAMPLE_RATE
        return SynthesizedAudioClip(
            pcmBytes = rawBytes,
            sampleRate = parsedRate.coerceIn(8000, 48000),
            fromCache = false,
            paceTier = paceTier
        )
    }

    private fun readCachedClip(file: File, paceTier: VoicePaceTier): SynthesizedAudioClip? {
        if (!file.exists() || file.length() <= 8) return null
        return try {
            val allBytes = file.readBytes()
            val sampleRate = ByteBuffer.wrap(allBytes, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (sampleRate !in 8000..48000) return null
            file.setLastModified(System.currentTimeMillis())
            SynthesizedAudioClip(
                pcmBytes = allBytes.copyOfRange(4, allBytes.size),
                sampleRate = sampleRate,
                fromCache = true,
                paceTier = paceTier
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read cached neural audio clip: ${e.message}")
            null
        }
    }

    private fun writeCachedClip(file: File, sampleRate: Int, pcmBytes: ByteArray) {
        try {
            val out = ByteArray(4 + pcmBytes.size)
            ByteBuffer.wrap(out, 0, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(sampleRate)
            System.arraycopy(pcmBytes, 0, out, 4, pcmBytes.size)
            file.writeBytes(out)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cache neural audio clip: ${e.message}")
        }
    }

    private fun trimCacheIfNeeded() {
        try {
            val files = cacheDir.listFiles() ?: return
            if (files.size > MAX_CACHED_CLIPS) {
                files.sortedBy { it.lastModified() }
                    .take(files.size - MAX_CACHED_CLIPS)
                    .forEach { it.delete() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cache trim skipped: ${e.message}")
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    companion object {
        private const val TAG = "GeminiChildVoice"
        const val MODEL_NAME = "gemini-3.1-flash-tts-preview"
        const val VOICE_NAME = "Leda" // Youthful, sweet, bright expressive female voice
        const val LOCALE_INDIAN_ENGLISH = "en-IN"
        const val LOCALE_HINDI_INDIA = "hi-IN"

        private const val CACHE_FOLDER_NAME = "gemini_indian_child_voice_v1"
        private const val CACHE_SCHEMA_VERSION = "v1_chutki_indian_kid"
        private const val DEFAULT_TTS_SAMPLE_RATE = 24000
        private const val SYNTHESIS_TIMEOUT_MS = 18_000L
        private const val MAX_CACHED_CLIPS = 150
        private val RATE_REGEX = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE)
    }
}
