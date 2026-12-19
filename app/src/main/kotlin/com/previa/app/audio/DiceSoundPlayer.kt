package com.previa.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sintetizador de audio ligero (sin MP3 ni recursos externos) inspirado en el demo HTML.
 */
object DiceSoundPlayer {
    private const val SAMPLE_RATE = 22050

    fun playTick() {
        val startFreq = 220.0 + Random.nextDouble(180.0)
        val endFreq = 90.0
        playToneBurst(
            durationMs = 45,
            volume = 0.16,
            waveform = { phase ->
                // Onda triangular suave
                val t = (phase / (2.0 * PI)) % 1.0
                if (t < 0.5) 4.0 * t - 1.0 else 3.0 - 4.0 * t
            },
            freqAt = { progress -> startFreq + (endFreq - startFreq) * progress }
        )
    }

    fun playResultChime(isCrit: Boolean, isFumble: Boolean) {
        when {
            isCrit -> {
                playToneBurst(durationMs = 90, volume = 0.18, freqAt = { 523.25 }) // C5
                playToneBurst(durationMs = 90, delayMs = 80, volume = 0.18, freqAt = { 659.25 }) // E5
                playToneBurst(durationMs = 150, delayMs = 160, volume = 0.18, freqAt = { 783.99 }) // G5
            }
            isFumble -> {
                playToneBurst(
                    durationMs = 240,
                    volume = 0.14,
                    waveform = { phase ->
                        // Diente de sierra suave
                        val t = (phase / (2.0 * PI)) % 1.0
                        2.0 * t - 1.0
                    },
                    freqAt = { progress -> 185.0 - 75.0 * progress }
                )
            }
            else -> {
                playToneBurst(
                    durationMs = 150,
                    volume = 0.16,
                    freqAt = { progress -> 440.0 + 147.0 * progress }
                )
            }
        }
    }

    fun playRevealCue() {
        playToneBurst(durationMs = 75, volume = 0.15, freqAt = { 587.33 })
        playToneBurst(durationMs = 110, delayMs = 70, volume = 0.17, freqAt = { 880.0 })
    }

    fun playTenPercentWarning() {
        playToneBurst(durationMs = 115, volume = 0.42, freqAt = { 784.0 })
        playToneBurst(durationMs = 140, delayMs = 105, volume = 0.44, freqAt = { 659.25 })
    }

    fun playTenSecondTick(secondsLeft: Int) {
        val pitchBoost = ((10 - secondsLeft).coerceIn(0, 9)) * 18.0
        playToneBurst(
            durationMs = 68,
            volume = 0.36,
            waveform = { phase ->
                val t = (phase / (2.0 * PI)) % 1.0
                if (t < 0.5) 4.0 * t - 1.0 else 3.0 - 4.0 * t
            },
            freqAt = { 1046.5 + pitchBoost }
        )
    }

    fun playCountdownBeat(step: Int) {
        val freq = when (step) {
            3 -> 1318.5
            2 -> 1567.98
            else -> 2093.0
        }
        playToneBurst(
            durationMs = 165,
            volume = 0.54,
            waveform = { phase ->
                val t = (phase / (2.0 * PI)) % 1.0
                if (t < 0.5) 4.0 * t - 1.0 else 3.0 - 4.0 * t
            },
            freqAt = { freq }
        )
    }

    fun playTimeUpHorn() {
        playToneBurst(
            durationMs = 620,
            volume = 0.56,
            waveform = { phase ->
                val t = (phase / (2.0 * PI)) % 1.0
                2.0 * t - 1.0
            },
            freqAt = { progress -> 340.0 - 165.0 * progress }
        )
    }

    private fun playToneBurst(
        durationMs: Int,
        delayMs: Long = 0L,
        volume: Double = 0.16,
        waveform: (Double) -> Double = { sin(it) },
        freqAt: (Double) -> Double
    ) {
        thread(isDaemon = true) {
            var track: AudioTrack? = null
            try {
                if (delayMs > 0L) Thread.sleep(delayMs)
                val numSamples = (SAMPLE_RATE * durationMs / 1000).coerceAtLeast(1)
                val buffer = ShortArray(numSamples)
                var phase = 0.0

                for (i in 0 until numSamples) {
                    val progress = i.toDouble() / numSamples
                    val envelope = (1.0 - progress) * (1.0 - progress)
                    val freq = freqAt(progress)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val sample = waveform(phase) * volume * envelope
                    buffer[i] = (sample * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 30L)
            } catch (_: Throwable) {
                // Ignorar en dispositivos sin salida de audio o si se libera temprano
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
