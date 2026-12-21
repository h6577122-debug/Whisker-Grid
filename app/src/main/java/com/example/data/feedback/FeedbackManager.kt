package com.example.data.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Semaphore

/**
 * Provides gentle haptics, synthesized cat sound effects, and calm looping ambient audio.
 * Zero external audio assets required; respects sound, music, and haptics toggles.
 */
class FeedbackManager(
    context: Context,
    private val isSoundEnabled: () -> Boolean,
    private val isMusicEnabled: () -> Boolean = { false },
    private val isHapticsEnabled: () -> Boolean
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioPermits = Semaphore(4)
    private val musicLock = Any()
    private var musicTrack: AudioTrack? = null
    private var hostForeground: Boolean = true

    // Pre-cache short frequent waveforms off the main thread for ultra-responsive taps
    private val revealPurrPcm by lazy { CatSynth.purrSamples(durationMs = 155, volume = 0.25, withTapClick = true) }
    private val sweepPurrPcm by lazy { CatSynth.purrSamples(durationMs = 340, volume = 0.27, withShimmer = true) }
    private val flagChirpUpPcm by lazy { CatSynth.chirpSamples(ascending = true, volume = 0.23) }
    private val flagChirpDownPcm by lazy { CatSynth.chirpSamples(ascending = false, volume = 0.19) }
    private val undoPcm by lazy { CatSynth.undoSamples(volume = 0.16) }
    private val spookedMeowPcm by lazy { CatSynth.meowSamples(durationMs = 350, startHz = 430.0, peakHz = 685.0, endHz = 315.0, volume = 0.25) }
    private val hintChirpPcm by lazy { CatSynth.hintChirpSamples(volume = 0.21) }
    private val softRejectPcm by lazy { CatSynth.softRejectionSamples(volume = 0.15) }
    private val winFanfarePcm by lazy { CatSynth.winMeowAndPurrSamples(volume = 0.25) }
    private val reviveMeowPcm by lazy { CatSynth.meowSamples(durationMs = 240, startHz = 440.0, peakHz = 610.0, endHz = 510.0, volume = 0.22) }
    private val ambientPadPcm by lazy { CatSynth.ambientPadLoopSamples(loopSeconds = 8, volume = 0.065) }

    init {
        scope.launch {
            // Pre-warm primary SFX waveforms off the UI thread
            revealPurrPcm
            flagChirpUpPcm
            undoPcm
        }
    }

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun syncMusicPlayback(inForeground: Boolean = hostForeground) {
        hostForeground = inForeground
        val shouldPlay = inForeground && isMusicEnabled()
        scope.launch {
            synchronized(musicLock) {
                if (shouldPlay) {
                    if (musicTrack != null) return@synchronized
                    var createdTrack: AudioTrack? = null
                    runCatching {
                        val pcm = ambientPadPcm
                        val track = AudioTrack.Builder()
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            .setAudioFormat(
                                AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(CatSynth.SAMPLE_RATE)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build()
                            )
                            .setBufferSizeInBytes(pcm.size * 2)
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .build()
                        createdTrack = track
                        if (track.state != AudioTrack.STATE_INITIALIZED) {
                            track.release()
                            return@runCatching
                        }
                        track.write(pcm, 0, pcm.size)
                        track.setLoopPoints(0, pcm.size, -1)
                        track.play()
                        musicTrack = track
                    }.onFailure {
                        runCatching { createdTrack?.release() }
                    }
                } else {
                    stopMusicLocked()
                }
            }
        }
    }

    private fun stopMusicLocked() {
        val existing = musicTrack ?: return
        musicTrack = null
        runCatching { existing.stop() }
        runCatching { existing.release() }
    }

    fun onReveal(floodFill: Boolean) {
        vibrate(if (floodFill) 26L else 12L, amplitude = if (floodFill) 95 else 68)
        playPcm(if (floodFill) sweepPurrPcm else revealPurrPcm)
    }

    fun onFlag(flagged: Boolean) {
        vibrate(14L, amplitude = 85)
        playPcm(if (flagged) flagChirpUpPcm else flagChirpDownPcm)
    }

    fun onUndo() {
        vibrate(12L, amplitude = 60)
        playPcm(undoPcm)
    }

    fun onChordRejected() {
        vibrate(10L, amplitude = 55)
        playPcm(softRejectPcm)
    }

    fun onMistake() {
        vibrate(75L, amplitude = 175)
        playPcm(spookedMeowPcm)
    }

    fun onHint() {
        vibrate(16L, amplitude = 80)
        playPcm(hintChirpPcm)
    }

    fun onRevive() {
        vibrate(20L, amplitude = 90)
        playPcm(reviveMeowPcm)
    }

    fun onWin() {
        if (isHapticsEnabled()) {
            val v = vibrator
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0, 35, 55, 55, 55, 85),
                            intArrayOf(0, 90, 0, 120, 0, 160),
                            -1
                        )
                    )
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(120L)
                }
            }
        }
        playPcm(winFanfarePcm)
    }

    private fun vibrate(ms: Long, amplitude: Int) {
        if (!isHapticsEnabled()) return
        try {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        } catch (_: Exception) {
            // Safe ignore on devices without vibrator service
        }
    }

    private fun playPcm(pcm: ShortArray) {
        if (!isSoundEnabled() || pcm.isEmpty()) return
        if (!audioPermits.tryAcquire()) return
        scope.launch {
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(CatSynth.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    return@launch
                }
                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (pcm.size * 1000L) / CatSynth.SAMPLE_RATE + 80L
                delay(durationMs)
            } catch (_: Exception) {
                // Gracefully degrade on audio-less emulators
            } finally {
                try {
                    track?.stop()
                } catch (_: Exception) {
                    // Ignore stop failure if uninitialized
                }
                try {
                    track?.release()
                } catch (_: Exception) {
                    // Ignore release failure
                }
                audioPermits.release()
            }
        }
    }
}
