package com.example.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class BobiSound {
    TAP,
    LIKE,
    COMMENT,
    SEND,
    FOLLOW,
    CAMERA,
    SHARE,
    OPEN_CHAT
}

/**
 * Synthesizes warm, soft acoustic click & chime sounds via PCM AudioTrack
 * so every Bobi interaction has crisp audio feedback without external assets.
 */
object BobiSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    var enabled: Boolean = true
    private var ringtoneJob: Job? = null

    fun play(sound: BobiSound) {
        if (!enabled) return
        scope.launch {
            runCatching {
                when (sound) {
                    BobiSound.TAP -> playTone(freqStart = 520.0, freqEnd = 420.0, durationMs = 28, volume = 0.16)
                    BobiSound.LIKE -> playDualTone(523.25, 783.99, durationMs = 70, volume = 0.24)
                    BobiSound.COMMENT -> playTone(freqStart = 660.0, freqEnd = 740.0, durationMs = 45, volume = 0.18)
                    BobiSound.SEND -> playTone(freqStart = 587.33, freqEnd = 880.0, durationMs = 65, volume = 0.22)
                    BobiSound.FOLLOW -> playDualTone(440.0, 659.25, durationMs = 80, volume = 0.22)
                    BobiSound.CAMERA -> playShutter()
                    BobiSound.SHARE -> playTone(freqStart = 493.88, freqEnd = 739.99, durationMs = 55, volume = 0.19)
                    BobiSound.OPEN_CHAT -> playTone(freqStart = 460.0, freqEnd = 620.0, durationMs = 48, volume = 0.17)
                }
            }
        }
    }

    fun startRingtone() {
        if (!enabled) return
        stopRingtone()
        ringtoneJob = scope.launch {
            while (isActive) {
                runCatching {
                    playDualTone(587.33, 880.0, durationMs = 220, volume = 0.28)
                    delay(140)
                    playDualTone(659.25, 987.77, durationMs = 260, volume = 0.28)
                }
                delay(1400)
            }
        }
    }

    fun stopRingtone() {
        ringtoneJob?.cancel()
        ringtoneJob = null
    }

    private fun playTone(freqStart: Double, freqEnd: Double, durationMs: Int, volume: Double) {
        val sampleRate = 22050
        val numSamples = (sampleRate * durationMs) / 1000
        val buffer = ShortArray(numSamples)
        var phase = 0.0
        for (i in 0 until numSamples) {
            val t = i.toDouble() / numSamples
            val freq = freqStart + (freqEnd - freqStart) * t
            val envelope = sin(PI * t) * exp(-2.5 * t)
            phase += 2.0 * PI * freq / sampleRate
            buffer[i] = (sin(phase) * envelope * volume * Short.MAX_VALUE).toInt().toShort()
        }
        writePcm(buffer, sampleRate)
    }

    private fun playDualTone(freq1: Double, freq2: Double, durationMs: Int, volume: Double) {
        val sampleRate = 22050
        val numSamples = (sampleRate * durationMs) / 1000
        val buffer = ShortArray(numSamples)
        val half = numSamples / 2
        var phase = 0.0
        for (i in 0 until numSamples) {
            val freq = if (i < half) freq1 else freq2
            val localT = if (i < half) i.toDouble() / half else (i - half).toDouble() / (numSamples - half)
            val envelope = sin(PI * localT) * exp(-1.8 * localT)
            phase += 2.0 * PI * freq / sampleRate
            buffer[i] = (sin(phase) * envelope * volume * Short.MAX_VALUE).toInt().toShort()
        }
        writePcm(buffer, sampleRate)
    }

    private fun playShutter() {
        val sampleRate = 22050
        val numSamples = (sampleRate * 45) / 1000
        val buffer = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / numSamples
            val envelope = exp(-9.0 * t)
            val click = sin(2.0 * PI * (1200.0 - 700.0 * t) * i / sampleRate) * 0.6 +
                sin(2.0 * PI * 320.0 * i / sampleRate) * 0.4
            buffer[i] = (click * envelope * 0.25 * Short.MAX_VALUE).toInt().toShort()
        }
        writePcm(buffer, sampleRate)
    }

    private fun writePcm(samples: ShortArray, sampleRate: Int) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(samples.size * 2)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        Thread.sleep(((samples.size * 1000L) / sampleRate) + 25L)
        track.stop()
        track.release()
    }
}
