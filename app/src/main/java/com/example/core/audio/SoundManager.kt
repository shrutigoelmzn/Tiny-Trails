package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.data.model.CharacterContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AudioPromptKey {
    WATCH_DEMO,
    NOW_YOUR_TURN,
    START_TRACING,
    GREAT_JOB,
    SUPERSTAR,
    TRY_AGAIN,
    ACTIVITY_COMPLETE,
    COUNT_OBJECTS,
    POP_BALLOONS,
    FIND_OBJECT,
    MATCH_CARDS,
    FEED_ANIMAL,
    TAP_CORRECT,
    GARDEN_WELCOME,
    STICKER_COLLECTION
}

/**
 * SoundManager handles sound effects, musical celebration chimes, and connects
 * to VoiceManager and ChildVoiceExplainer for authentic, joyful child-voiced narration.
 */
class SoundManager private constructor(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.Default)
    private var sfxEnabled = true
    private var masterVolume = 0.85f
    private var voiceVolume = 0.90f
    private var voiceSpeed = 0.95f
    @Volatile
    private var preferredLanguage: String = "en"

    private val voiceManager by lazy { VoiceManager.getInstance(context) }

    val voiceState: kotlinx.coroutines.flow.StateFlow<NeuralVoiceState>
        get() = voiceManager.neuralVoiceState

    fun setPreferredLanguage(languageCode: String) {
        preferredLanguage = if (languageCode == "hi") "hi" else "en"
        voiceManager.preferredLanguage = preferredLanguage
    }

    fun isHindiPreferred(): Boolean = preferredLanguage == "hi"

    fun setSfxEnabled(enabled: Boolean) {
        sfxEnabled = enabled
        if (!enabled) {
            voiceManager.stopSpeaking()
        }
    }

    fun isSfxEnabled(): Boolean = sfxEnabled

    fun setVolume(volume: Float) {
        masterVolume = volume.coerceIn(0f, 1f)
        cachedCompletionChimes = null
        cachedSparklePcm = null
        cachedTapPcm = null
        cachedNudgePcm = null
        cachedChirpPcm = null
    }

    fun setVoiceVolume(volume: Float) {
        voiceVolume = volume.coerceIn(0.10f, 1f)
        voiceManager.setVolume(voiceVolume)
    }

    fun getVoiceVolume(): Float = voiceVolume

    fun setVoiceSpeed(speed: Float) {
        voiceSpeed = speed.coerceIn(0.70f, 1.30f)
        voiceManager.setVoiceSpeed(voiceSpeed)
    }

    fun getVoiceSpeed(): Float = voiceSpeed

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun getVolume(): Float = masterVolume

    /**
     * Speaks text using Tiny Trails' consistent neural Indian child voice ("Chutki").
     * Automatically honors Hindi or Indian English based on explicit flag, Devanagari text, or app language.
     */
    fun speak(text: String, isHindi: Boolean = isHindiPreferred()) {
        if (!sfxEnabled) return
        voiceManager.speakChildVoice(text, isHindi = isHindi)
    }

    /**
     * Explains a character (letter, number, or shape/stroke) in an enthusiastic,
     * cute Indian child voice accompanied by a gentle musical sparkle chime.
     */
    fun explainCharacter(character: CharacterContent, isHindi: Boolean = isHindiPreferred()) {
        if (!sfxEnabled) return
        scope.launch {
            playToneSparkle()
            delay(120)
            val explanation = ChildVoiceExplainer.explainCharacter(character, isHindi = isHindi)
            speak(explanation, isHindi = isHindi)
        }
    }

    /**
     * Explains a milestone achievement badge in friendly Indian child terms.
     */
    fun explainMilestoneBadge(title: String, isUnlocked: Boolean, isHindi: Boolean = isHindiPreferred()) {
        if (!sfxEnabled) return
        val text = ChildVoiceExplainer.getBadgeExplanation(title, isUnlocked, isHindi = isHindi)
        if (isUnlocked) {
            playToneSparkle()
        } else {
            playTonePop()
        }
        speak(text, isHindi = isHindi)
    }

    /**
     * Explains the user's progress stars count in a cheering Indian child voice.
     */
    fun explainProgress(totalStars: Int, isHindi: Boolean = isHindiPreferred()) {
        if (!sfxEnabled) return
        val text = ChildVoiceExplainer.getProgressSummaryAudio(totalStars, isHindi = isHindi)
        speak(text, isHindi = isHindi)
    }

    /**
     * Welcoming explanation for the learning garden.
     */
    fun explainGarden(isHindi: Boolean = isHindiPreferred()) {
        if (!sfxEnabled) return
        playBabyChirp()
        speak(ChildVoiceExplainer.getGardenWelcomeAudio(isHindi = isHindi), isHindi = isHindi)
    }

    /**
     * Explains the diploma certificate in an excited Indian child voice.
     */
    fun explainCertificate(childName: String = "champ", isHindi: Boolean = isHindiPreferred()) {
        if (!sfxEnabled) return
        playToneSparkle()
        speak(ChildVoiceExplainer.getCertificateAudio(childName, isHindi = isHindi), isHindi = isHindi)
    }

    /**
     * Explains the creative coloring studio.
     */
    fun explainColoringStudio(isHindi: Boolean = isHindiPreferred()) {
        if (!sfxEnabled) return
        playToneSparkle()
        speak(ChildVoiceExplainer.getColoringStudioAudio(isHindi = isHindi), isHindi = isHindi)
    }

    /**
     * Speaks Pip the pet's reaction aloud in a cute Indian child friend voice.
     */
    fun speakPetReaction(action: String, isHindi: Boolean = isHindiPreferred()) {
        if (!sfxEnabled) return
        val text = ChildVoiceExplainer.getPetReaction(action, isHindi = isHindi)
        speak(text, isHindi = isHindi)
    }

    /**
     * Speaks interactive prompts using cute Indian child dialogue.
     */
    fun playPrompt(key: AudioPromptKey, isHindi: Boolean = isHindiPreferred()) {
        val text = ChildVoiceExplainer.getPromptText(key, isHindi)

        if (key == AudioPromptKey.GREAT_JOB || key == AudioPromptKey.SUPERSTAR || key == AudioPromptKey.ACTIVITY_COMPLETE) {
            playBabyChirp()
        } else if (key == AudioPromptKey.WATCH_DEMO || key == AudioPromptKey.NOW_YOUR_TURN) {
            playToneSparkle()
        }

        speak(text, isHindi)
    }

    fun playCharacter(displayValue: String, exampleWord: String? = null, isHindi: Boolean = isHindiPreferred()) {
        val speech = if (isHindi) {
            if (exampleWord != null) "वाह! $displayValue! $displayValue से $exampleWord!" else "$displayValue!"
        } else {
            if (exampleWord != null) "Look! $displayValue! $displayValue is for $exampleWord!" else "$displayValue!"
        }
        speak(speech, isHindi = isHindi)
    }

    fun playSticker(displayName: String, isHindi: Boolean = isHindiPreferred()) {
        val speech = if (isHindi) {
            "वाह! कितना प्यारा $displayName है!"
        } else {
            "Wow! What a cute $displayName!"
        }
        speak(speech, isHindi = isHindi)
    }

    @Volatile
    private var cachedCompletionChimes: ShortArray? = null
    @Volatile
    private var cachedSparklePcm: ShortArray? = null
    @Volatile
    private var cachedTapPcm: ShortArray? = null
    @Volatile
    private var cachedNudgePcm: ShortArray? = null
    @Volatile
    private var cachedChirpPcm: ShortArray? = null

    /**
     * Triggers friendly, joyful, rewarding audio feedback when a child completes
     * a character trace.
     */
    fun playCharacterTraceCompletion(
        displayValue: String,
        stars: Int = 3,
        exampleWord: String? = null,
        isHindi: Boolean = isHindiPreferred()
    ) {
        if (!sfxEnabled) return
        scope.launch {
            // Step 1: Warm Raga Bhupali pentatonic celebration cascade
            val pcm = ChimeSynthesizer.synthesizeCelebrationFanfare(
                stars = stars,
                volume = masterVolume
            )
            playPcmAudio(pcm, sampleRate = ChimeSynthesizer.DEFAULT_SAMPLE_RATE)

            // Step 2: Brief musical breathing room before spoken praise
            delay(180)

            // Step 3: Cute Indian child spoken praise tailored to the character & stars
            val praise = getCelebratoryPraise(
                displayValue = displayValue,
                stars = stars,
                exampleWord = exampleWord,
                isHindi = isHindi
            )
            speak(praise, isHindi = isHindi)
        }
    }

    fun getCelebratoryPraise(
        displayValue: String,
        stars: Int = 3,
        exampleWord: String? = null,
        isHindi: Boolean = isHindiPreferred()
    ): String {
        return ChildVoiceExplainer.getCelebratoryPraise(displayValue, stars, exampleWord, isHindi)
    }

    /**
     * Plays a warm musical star chime (Ga -> Pa -> Sa') when a star badge is earned.
     */
    fun playStarEarnedSound(starIndex: Int) {
        if (!sfxEnabled) return
        val freq = when (starIndex) {
            0 -> 659.25f   // Ga (E5)
            1 -> 783.99f   // Pa (G5)
            else -> 1046.50f // Sa' (C6)
        }
        playChimeSparkle(frequency = freq)
    }

    /**
     * Plays warm pentatonic celebration chimes when a tracing session completes.
     */
    fun playCompletionChimes() {
        if (!sfxEnabled) return
        scope.launch {
            val pcm = cachedCompletionChimes ?: ChimeSynthesizer.synthesizeCompletionChimes(
                volume = masterVolume
            ).also { cachedCompletionChimes = it }
            playPcmAudio(pcm, sampleRate = ChimeSynthesizer.DEFAULT_SAMPLE_RATE)
        }
    }

    /**
     * Plays a single warm acoustic chime note.
     */
    fun playChimeSparkle(frequency: Float = 783.99f) {
        if (!sfxEnabled) return
        scope.launch {
            val pcm = ChimeSynthesizer.synthesizeSingleChime(
                frequency = frequency,
                volume = masterVolume
            )
            playPcmAudio(pcm, sampleRate = ChimeSynthesizer.DEFAULT_SAMPLE_RATE)
        }
    }

    fun playToneSuccess() {
        if (!sfxEnabled) return
        playCompletionChimes()
    }

    fun playToneSparkle() {
        if (!sfxEnabled) return
        scope.launch {
            val pcm = cachedSparklePcm ?: ChimeSynthesizer.synthesizeSparkleArpeggio(
                volume = masterVolume
            ).also { cachedSparklePcm = it }
            playPcmAudio(pcm, sampleRate = ChimeSynthesizer.DEFAULT_SAMPLE_RATE)
        }
    }

    fun playTonePop() {
        if (!sfxEnabled) return
        scope.launch {
            val pcm = cachedTapPcm ?: ChimeSynthesizer.synthesizeSoftTap(
                volume = masterVolume
            ).also { cachedTapPcm = it }
            playPcmAudio(pcm, sampleRate = ChimeSynthesizer.DEFAULT_SAMPLE_RATE)
        }
    }

    fun playToneGentlePulse() {
        if (!sfxEnabled) return
        scope.launch {
            val pcm = cachedNudgePcm ?: ChimeSynthesizer.synthesizeGentleNudge(
                volume = masterVolume
            ).also { cachedNudgePcm = it }
            playPcmAudio(pcm, sampleRate = ChimeSynthesizer.DEFAULT_SAMPLE_RATE)
        }
    }

    fun playButtonTap() {
        playTonePop()
    }

    fun playTouchFeedback() {
        playToneGentlePulse()
    }

    fun playStarEarned() {
        playStarEarnedSound(2)
    }

    fun playCorrectChime() {
        playToneSparkle()
    }

    fun playChime() {
        playToneSparkle()
    }

    fun playBabyChirp() {
        if (!sfxEnabled) return
        scope.launch {
            val pcm = cachedChirpPcm ?: ChimeSynthesizer.synthesizeJoyfulChirp(
                volume = masterVolume
            ).also { cachedChirpPcm = it }
            playPcmAudio(pcm, sampleRate = ChimeSynthesizer.DEFAULT_SAMPLE_RATE)
        }
    }

    private fun playPcmAudio(pcm: ShortArray, sampleRate: Int = 44100) {
        try {
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.write(pcm, 0, pcm.size)
            audioTrack.play()
            val durationMs = (pcm.size * 1000L) / sampleRate
            Thread.sleep(durationMs + 20)
            audioTrack.release()
        } catch (e: Exception) {
            Log.e("SoundManager", "Error playing PCM audio", e)
        }
    }

    fun shutdown() {
        voiceManager.shutdown()
    }

    companion object {
        @Volatile
        private var INSTANCE: SoundManager? = null

        fun getInstance(context: Context): SoundManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SoundManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
