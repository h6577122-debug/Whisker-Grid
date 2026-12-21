package com.example.data.feedback

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin acoustic synthesizer producing warm, cozy cat purrs, chirps, and meows.
 * Zero external audio files required; zero Android dependencies so it is JVM unit-testable.
 */
object CatSynth {
    const val SAMPLE_RATE = 22050

    /**
     * Gentle cozy cat purr rumble (~26 Hz amplitude-modulated warm low harmonics + soft breath).
     */
    fun purrSamples(
        durationMs: Int = 180,
        volume: Double = 0.24,
        withTapClick: Boolean = false,
        withShimmer: Boolean = false
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        val rng = Random(7)
        var phaseLow = 0.0
        var phaseBreath = 0.0
        var lpState = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / count.coerceAtLeast(1)

            // Smooth bell envelope so purr breathes gently in and out
            val attack = (progress / 0.14).coerceAtMost(1.0)
            val release = ((1.0 - progress) / 0.25).coerceAtMost(1.0)
            val env = attack * release

            // Classic ~26 Hz feline purr modulation
            val purrFreq = 25.5 + 1.8 * sin(2.0 * PI * 1.6 * t)
            val purrMod = 0.58 + 0.42 * sin(2.0 * PI * purrFreq * t)

            // Warm low fundamental harmonics (no harsh high buzz)
            phaseLow += 2.0 * PI * 54.0 / SAMPLE_RATE
            val rumble = sin(phaseLow) * 0.50 +
                sin(phaseLow * 2.0) * 0.30 +
                sin(phaseLow * 3.0) * 0.14

            // Soft low-pass filtered breathy air noise
            val rawNoise = rng.nextDouble() * 2.0 - 1.0
            lpState += 0.09 * (rawNoise - lpState)
            phaseBreath += 2.0 * PI * 140.0 / SAMPLE_RATE
            val breath = lpState * 0.35 + sin(phaseBreath) * 0.05

            var sample = (rumble + breath) * purrMod * env * volume

            if (withTapClick && t < 0.055) {
                val clickFreq = 320.0 - 180.0 * (t / 0.055)
                val clickEnv = exp(-t * 68.0)
                sample += sin(2.0 * PI * clickFreq * t) * clickEnv * (volume * 0.55)
            }

            if (withShimmer) {
                val noteIdx = (progress * 3.0).toInt().coerceIn(0, 2)
                val noteFreq = when (noteIdx) {
                    0 -> 523.25 // C5
                    1 -> 659.25 // E5
                    else -> 783.99 // G5
                }
                val localT = (progress * 3.0) - noteIdx
                val chimeEnv = exp(-localT * 5.2) * (localT / 0.06).coerceAtMost(1.0)
                sample += sin(2.0 * PI * noteFreq * t) * chimeEnv * (volume * 0.38)
            }

            out[i] = toPcm16(sample)
        }
        return out
    }

    /**
     * Cute ascending cat trill/chirp ("mrrp?") for flagging, or soft descending ("mrp") for unflagging.
     */
    fun chirpSamples(ascending: Boolean = true, volume: Double = 0.22): ShortArray {
        val durationMs = if (ascending) 170 else 115
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        val rng = Random(13)
        var phase = 0.0
        var lpNoise = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / count.coerceAtLeast(1)

            val baseFreq = if (ascending) {
                // Gentle rising curve 390 -> 720 Hz
                390.0 + 330.0 * (p * p * (3.0 - 2.0 * p))
            } else {
                // Soft downward murmur 590 -> 350 Hz
                590.0 - 240.0 * p
            }

            // Signature playful cat trill vibrato (~19 Hz)
            val trill = if (ascending) sin(2.0 * PI * 19.0 * t) * 26.0 * (1.0 - p * 0.5) else 0.0
            phase += 2.0 * PI * (baseFreq + trill) / SAMPLE_RATE

            // Warm vowel-like harmonic blend
            val tone = sin(phase) * 0.62 +
                sin(phase * 2.0) * 0.26 +
                sin(phase * 3.0) * 0.09

            val rawNoise = rng.nextDouble() * 2.0 - 1.0
            lpNoise += 0.14 * (rawNoise - lpNoise)
            val breathOnset = if (p < 0.25) lpNoise * 0.16 * (1.0 - p / 0.25) else 0.0

            val attack = (p / 0.12).coerceAtMost(1.0)
            val release = ((1.0 - p) / 0.28).coerceAtMost(1.0)
            val env = attack * release

            out[i] = toPcm16((tone + breathOnset) * env * volume)
        }
        return out
    }

    /**
     * Expressive formant-shaped cat meow ("mreow!") for spooked cat mistakes or gentle victory meows.
     */
    fun meowSamples(
        durationMs: Int = 340,
        startHz: Double = 420.0,
        peakHz: Double = 670.0,
        endHz: Double = 320.0,
        volume: Double = 0.24
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        val rng = Random(29)
        var phase = 0.0
        var lpNoise = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / count.coerceAtLeast(1)

            // Smooth pitch arch: rise quickly to peak, bend down smoothly
            val pitch = if (p < 0.30) {
                val u = p / 0.30
                startHz + (peakHz - startHz) * sin(u * PI / 2.0)
            } else {
                val u = (p - 0.30) / 0.70
                peakHz + (endHz - peakHz) * (u * u * (3.0 - 2.0 * u))
            }
            val vibrato = sin(2.0 * PI * 6.5 * t) * 7.5 * sin(p * PI)
            phase += 2.0 * PI * (pitch + vibrato) / SAMPLE_RATE

            // Vowel formant morphing: "m" (warm h1) -> "ea" (bright h2/h3) -> "ow" (round h1/h2)
            val h1 = 0.56 + 0.16 * (1.0 - sin(p * PI))
            val h2 = 0.24 + 0.22 * sin(p * PI)
            val h3 = 0.08 + 0.18 * sin(p * PI) * (1.0 - p * 0.4)
            val h4 = 0.04 * sin(p * PI)

            val vocal = sin(phase) * h1 +
                sin(phase * 2.0) * h2 +
                sin(phase * 3.0) * h3 +
                sin(phase * 4.0) * h4

            // Breathy consonant whisper at start
            val rawNoise = rng.nextDouble() * 2.0 - 1.0
            lpNoise += 0.18 * (rawNoise - lpNoise)
            val breath = lpNoise * (if (p < 0.16) 0.20 * (1.0 - p / 0.16) else 0.03)

            val attack = (p / 0.10).coerceAtMost(1.0)
            val release = ((1.0 - p) / 0.24).coerceAtMost(1.0)
            val env = attack * release

            out[i] = toPcm16((vocal + breath) * env * volume)
        }
        return out
    }

    /**
     * Playful double-chirp + sparkle bell for hints ("prrt!").
     */
    fun hintChirpSamples(volume: Double = 0.20): ShortArray {
        val c1 = chirpSamples(ascending = true, volume = volume * 0.85)
        val gap = ShortArray((SAMPLE_RATE * 45) / 1000)
        val bellDur = 180
        val bellCount = (SAMPLE_RATE * bellDur) / 1000
        val bell = ShortArray(bellCount)
        for (i in 0 until bellCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / bellCount
            val env = exp(-p * 5.0) * (p / 0.04).coerceAtMost(1.0)
            val s = (sin(2.0 * PI * 880.0 * t) * 0.65 + sin(2.0 * PI * 1318.5 * t) * 0.35) * env * volume
            bell[i] = toPcm16(s)
        }
        return concat(c1, gap, bell)
    }

    /**
     * Soft muted double knock when chord count doesn't match yet.
     */
    fun softRejectionSamples(volume: Double = 0.14): ShortArray {
        val count = (SAMPLE_RATE * 95) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / count
            val env = exp(-p * 6.5) * (p / 0.05).coerceAtMost(1.0)
            val freq = 220.0 - 45.0 * p
            out[i] = toPcm16(sin(2.0 * PI * freq * t) * env * volume)
        }
        return out
    }

    /**
     * Soft downward murmur for undo step feedback.
     */
    fun undoSamples(volume: Double = 0.16): ShortArray {
        val count = (SAMPLE_RATE * 95) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val p = i.toDouble() / count.coerceAtLeast(1)
            val freq = 480.0 - 170.0 * p
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val attack = (p / 0.12).coerceAtMost(1.0)
            val release = ((1.0 - p) / 0.30).coerceAtMost(1.0)
            val tone = sin(phase) * 0.72 + sin(phase * 2.0) * 0.22
            out[i] = toPcm16(tone * attack * release * volume)
        }
        return out
    }

    /**
     * Seamless integer-cycle warm lo-fi Cmaj9/Fmaj7 harmonic ambient pad loop.
     * Every frequency completes an exact integer number of cycles across [loopSeconds]
     * so `AudioTrack.setLoopPoints` wraps with zero click or discontinuity.
     */
    fun ambientPadLoopSamples(loopSeconds: Int = 8, volume: Double = 0.07): ShortArray {
        val sec = loopSeconds.coerceIn(4, 12)
        val count = SAMPLE_RATE * sec
        val out = ShortArray(count)

        fun quantizedHz(targetHz: Double): Double {
            val cycles = kotlin.math.round(targetHz * sec).coerceAtLeast(1.0)
            return cycles / sec.toDouble()
        }

        val c3 = quantizedHz(130.81)
        val g3 = quantizedHz(196.00)
        val e4 = quantizedHz(329.63)
        val b4 = quantizedHz(493.88)
        val d4 = quantizedHz(293.66)
        val lfoA = 1.0 / sec.toDouble()
        val lfoB = 2.0 / sec.toDouble()

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val swellA = 0.65 + 0.35 * sin(2.0 * PI * lfoA * t)
            val swellB = 0.55 + 0.45 * sin(2.0 * PI * lfoB * t + PI / 2.0)

            val warmBase = sin(2.0 * PI * c3 * t) * 0.42 + sin(2.0 * PI * g3 * t) * 0.26
            val chime = (sin(2.0 * PI * e4 * t) * 0.20 + sin(2.0 * PI * d4 * t) * 0.14) * swellA
            val shimmer = sin(2.0 * PI * b4 * t) * 0.08 * swellB
            out[i] = toPcm16((warmBase + chime + shimmer) * volume)
        }
        return out
    }

    /**
     * Celebratory happy victory meow blended into a lush cozy purr + music-box chord arpeggio.
     */
    fun winMeowAndPurrSamples(volume: Double = 0.24): ShortArray {
        val meow = meowSamples(
            durationMs = 310,
            startHz = 470.0,
            peakHz = 755.0,
            endHz = 530.0,
            volume = volume
        )
        val purrAndChime = purrSamples(
            durationMs = 620,
            volume = volume * 0.92,
            withTapClick = false,
            withShimmer = true
        )
        val bridge = ShortArray((SAMPLE_RATE * 35) / 1000)
        return concat(meow, bridge, purrAndChime)
    }

    private fun concat(vararg arrays: ShortArray): ShortArray {
        val total = arrays.sumOf { it.size }
        val result = ShortArray(total)
        var pos = 0
        for (a in arrays) {
            System.arraycopy(a, 0, result, pos, a.size)
            pos += a.size
        }
        return result
    }

    private fun toPcm16(sample: Double): Short {
        return (sample.coerceIn(-0.98, 0.98) * Short.MAX_VALUE).toInt().toShort()
    }
}
