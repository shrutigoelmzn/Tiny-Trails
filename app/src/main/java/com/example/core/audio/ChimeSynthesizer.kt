package com.example.core.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Warm acoustic chime & wooden marimba / Indian santoor-inspired synthesizer.
 *
 * Uses Raga Bhupali pentatonic intervals (Sa-Re-Ga-Pa-Dha-Sa: C5, D5, E5, G5, A5, C6)
 * with smooth raised-cosine attacks and fast-decaying musical integer harmonics so every
 * sound feels joyful, gentle, and pleasant on mobile speakers without shrill metallic ringing.
 */
object ChimeSynthesizer {

    const val DEFAULT_SAMPLE_RATE = 44100

    // Warm Indian pentatonic (Raga Bhupali) completion cascade: C5, D5, E5, G5, C6
    val COMPLETION_NOTES = listOf(
        ChimeNote(freq = 523.25f, offsetMs = 0, decayTau = 0.24f, amplitude = 0.65f),    // Sa (C5)
        ChimeNote(freq = 587.33f, offsetMs = 75, decayTau = 0.24f, amplitude = 0.70f),   // Re (D5)
        ChimeNote(freq = 659.25f, offsetMs = 150, decayTau = 0.28f, amplitude = 0.78f),  // Ga (E5)
        ChimeNote(freq = 783.99f, offsetMs = 230, decayTau = 0.32f, amplitude = 0.85f),  // Pa (G5)
        ChimeNote(freq = 1046.50f, offsetMs = 320, decayTau = 0.42f, amplitude = 0.92f)  // Sa' (C6)
    )

    // Joyful 3-star Raga Bhupali fanfare: Sa, Re, Ga, Pa, Dha, Sa'
    val THREE_STAR_FANFARE_NOTES = listOf(
        ChimeNote(freq = 523.25f, offsetMs = 0, decayTau = 0.26f, amplitude = 0.65f),    // Sa (C5)
        ChimeNote(freq = 587.33f, offsetMs = 65, decayTau = 0.26f, amplitude = 0.70f),   // Re (D5)
        ChimeNote(freq = 659.25f, offsetMs = 130, decayTau = 0.28f, amplitude = 0.76f),  // Ga (E5)
        ChimeNote(freq = 783.99f, offsetMs = 200, decayTau = 0.32f, amplitude = 0.84f),  // Pa (G5)
        ChimeNote(freq = 880.00f, offsetMs = 270, decayTau = 0.36f, amplitude = 0.88f),  // Dha (A5)
        ChimeNote(freq = 1046.50f, offsetMs = 345, decayTau = 0.48f, amplitude = 0.95f)  // Sa' (C6)
    )

    private val SPARKLE_NOTES = listOf(
        ChimeNote(freq = 659.25f, offsetMs = 0, decayTau = 0.14f, amplitude = 0.75f),    // Ga (E5)
        ChimeNote(freq = 783.99f, offsetMs = 60, decayTau = 0.16f, amplitude = 0.85f),   // Pa (G5)
        ChimeNote(freq = 1046.50f, offsetMs = 120, decayTau = 0.22f, amplitude = 0.90f)  // Sa' (C6)
    )

    private val CHIRP_NOTES = listOf(
        ChimeNote(freq = 523.25f, offsetMs = 0, decayTau = 0.13f, amplitude = 0.75f),    // Sa (C5)
        ChimeNote(freq = 659.25f, offsetMs = 65, decayTau = 0.15f, amplitude = 0.85f),   // Ga (E5)
        ChimeNote(freq = 783.99f, offsetMs = 130, decayTau = 0.22f, amplitude = 0.92f)   // Pa (G5)
    )

    private val NUDGE_NOTES = listOf(
        ChimeNote(freq = 392.00f, offsetMs = 0, decayTau = 0.08f, amplitude = 0.65f),    // G4
        ChimeNote(freq = 329.63f, offsetMs = 55, decayTau = 0.10f, amplitude = 0.55f)    // E4
    )

    data class ChimeNote(
        val freq: Float,
        val offsetMs: Int,
        val decayTau: Float,
        val amplitude: Float
    )

    fun synthesizeCelebrationFanfare(
        stars: Int = 3,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        totalDurationMs: Int = 860,
        volume: Float = 0.85f
    ): ShortArray {
        val notes = if (stars >= 3) THREE_STAR_FANFARE_NOTES else COMPLETION_NOTES
        return renderNotes(notes, sampleRate, totalDurationMs, volume, peakGain = 0.78f)
    }

    fun synthesizeCompletionChimes(
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        totalDurationMs: Int = 780,
        volume: Float = 0.85f
    ): ShortArray {
        return renderNotes(COMPLETION_NOTES, sampleRate, totalDurationMs, volume, peakGain = 0.76f)
    }

    fun synthesizeSparkleArpeggio(
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        volume: Float = 0.85f
    ): ShortArray {
        return renderNotes(SPARKLE_NOTES, sampleRate, totalDurationMs = 340, volume = volume, peakGain = 0.62f)
    }

    fun synthesizeJoyfulChirp(
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        volume: Float = 0.85f
    ): ShortArray {
        return renderNotes(CHIRP_NOTES, sampleRate, totalDurationMs = 350, volume = volume, peakGain = 0.65f)
    }

    fun synthesizeSoftTap(
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        volume: Float = 0.85f
    ): ShortArray {
        val note = listOf(
            ChimeNote(freq = 587.33f, offsetMs = 0, decayTau = 0.045f, amplitude = 0.80f) // Warm wooden marimba D5
        )
        return renderNotes(note, sampleRate, totalDurationMs = 85, volume = volume, peakGain = 0.45f)
    }

    fun synthesizeGentleNudge(
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        volume: Float = 0.85f
    ): ShortArray {
        return renderNotes(NUDGE_NOTES, sampleRate, totalDurationMs = 170, volume = volume, peakGain = 0.42f)
    }

    /**
     * Synthesizes a single warm wooden bell / santoor chime note (clamped to pleasant musical range).
     */
    fun synthesizeSingleChime(
        frequency: Float = 783.99f,
        durationMs: Int = 220,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        volume: Float = 0.85f
    ): ShortArray {
        val warmFreq = frequency.coerceIn(440f, 1175f)
        val notes = listOf(
            ChimeNote(freq = warmFreq, offsetMs = 0, decayTau = (durationMs / 1000f) * 0.55f, amplitude = 0.85f)
        )
        return renderNotes(notes, sampleRate, durationMs, volume, peakGain = 0.60f)
    }

    private fun renderNotes(
        notes: List<ChimeNote>,
        sampleRate: Int,
        totalDurationMs: Int,
        volume: Float,
        peakGain: Float
    ): ShortArray {
        val totalSamples = ((totalDurationMs * sampleRate) / 1000).coerceAtLeast(1)
        val buffer = FloatArray(totalSamples)
        val attackSec = 0.008 // Smooth 8ms raised-cosine attack eliminates click transients

        for (note in notes) {
            val startSample = (note.offsetMs * sampleRate) / 1000
            val noteDurationMs = totalDurationMs - note.offsetMs
            if (noteDurationMs <= 0) continue
            val noteSamples = (noteDurationMs * sampleRate) / 1000

            for (i in 0 until noteSamples) {
                val bufferIdx = startSample + i
                if (bufferIdx >= totalSamples) break

                val t = i.toDouble() / sampleRate
                val attack = if (t < attackSec) {
                    0.5 * (1.0 - cos(PI * t / attackSec))
                } else {
                    1.0
                }
                val mainDecay = exp(-t / note.decayTau)
                val overtoneDecay = exp(-t / (note.decayTau * 0.45))

                // Soft tail fade in last 10ms of clip so AudioTrack never pops at end
                val samplesLeft = totalSamples - 1 - bufferIdx
                val tailFade = if (samplesLeft < sampleRate / 100) {
                    samplesLeft.toDouble() / (sampleRate / 100.0)
                } else {
                    1.0
                }

                // Pure musical harmonics (warm marimba + Indian santoor shimmer)
                val f1 = sin(2.0 * PI * note.freq * t)
                val f2 = 0.24 * sin(2.0 * PI * (note.freq * 2.0) * t) * overtoneDecay
                val f3 = 0.07 * sin(2.0 * PI * (note.freq * 3.0) * t) * overtoneDecay

                val wave = (f1 * mainDecay + f2 + f3) * attack * tailFade * note.amplitude
                buffer[bufferIdx] += wave.toFloat()
            }
        }

        var maxPeak = 0f
        for (sample in buffer) {
            val absVal = abs(sample)
            if (absVal > maxPeak) maxPeak = absVal
        }

        val normFactor = if (maxPeak > 0f) {
            (Short.MAX_VALUE * volume.coerceIn(0.05f, 1.0f) * peakGain) / maxPeak
        } else {
            0f
        }

        val pcm = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val scaled = (buffer[i] * normFactor).toInt()
            pcm[i] = scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm
    }
}
