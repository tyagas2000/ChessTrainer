package com.chesstrainer.app.audio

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
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundEvent {
    MOVE,
    CAPTURE,
    CHECK,
    CASTLE,
    PROMOTE,
    GAME_END,
    LOW_TIME,
}

/**
 * Lightweight, zero-asset synthesized chess sound effects (`AudioTrack` PCM 16-bit mono)
 * and haptic feedback controlled independently by user preferences.
 */
class SoundAndHaptics(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    private val sampleRate = 22_050
    private val cachedWaveforms: Map<SoundEvent, ShortArray> by lazy {
        mapOf(
            SoundEvent.MOVE to synthClick(freq = 280.0, endFreq = 160.0, durationMs = 55, decay = 55.0, amp = 0.55),
            SoundEvent.CAPTURE to synthNoiseBurstClick(freq = 210.0, durationMs = 80, decay = 42.0, amp = 0.72),
            SoundEvent.CASTLE to synthDoubleClick(firstFreq = 260.0, secondFreq = 220.0, totalMs = 150),
            SoundEvent.CHECK to synthTone(freq = 580.0, endFreq = 720.0, durationMs = 120, decay = 18.0, amp = 0.45),
            SoundEvent.PROMOTE to synthChord(freqs = doubleArrayOf(523.25, 659.25, 783.99), durationMs = 190, amp = 0.40),
            SoundEvent.GAME_END to synthChord(freqs = doubleArrayOf(392.0, 493.88, 587.33), durationMs = 260, amp = 0.42),
            SoundEvent.LOW_TIME to synthTone(freq = 880.0, endFreq = 880.0, durationMs = 75, decay = 28.0, amp = 0.35),
        )
    }

    fun play(event: SoundEvent) {
        if (hapticsEnabled) {
            triggerHaptic(event)
        }
        if (soundEnabled) {
            scope.launch {
                playPcm(cachedWaveforms[event] ?: return@launch)
            }
        }
    }

    fun playForMove(
        isCapture: Boolean,
        isCastle: Boolean,
        isPromotion: Boolean,
        isCheck: Boolean,
        isGameOver: Boolean,
    ) {
        val event = when {
            isGameOver -> SoundEvent.GAME_END
            isCheck -> SoundEvent.CHECK
            isPromotion -> SoundEvent.PROMOTE
            isCastle -> SoundEvent.CASTLE
            isCapture -> SoundEvent.CAPTURE
            else -> SoundEvent.MOVE
        }
        play(event)
    }

    private fun playPcm(samples: ShortArray) {
        runCatching {
            val byteLen = samples.size * 2
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(byteLen)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.setNotificationMarkerPosition(samples.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack?) {
                    runCatching { t?.release() }
                }
                override fun onPeriodicNotification(t: AudioTrack?) = Unit
            })
            track.play()
        }
    }

    private fun triggerHaptic(event: SoundEvent) {
        runCatching {
            val durationMs = when (event) {
                SoundEvent.MOVE -> 16L
                SoundEvent.CAPTURE, SoundEvent.CASTLE -> 30L
                SoundEvent.CHECK, SoundEvent.PROMOTE -> 42L
                SoundEvent.GAME_END -> 65L
                SoundEvent.LOW_TIME -> 24L
            }
            val amplitude = when (event) {
                SoundEvent.MOVE -> 65
                SoundEvent.CAPTURE, SoundEvent.CASTLE -> 130
                SoundEvent.CHECK, SoundEvent.PROMOTE -> 170
                SoundEvent.GAME_END -> 200
                SoundEvent.LOW_TIME -> 110
            }
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            }
        }
    }

    private fun synthClick(
        freq: Double,
        endFreq: Double,
        durationMs: Int,
        decay: Double,
        amp: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val frac = i.toDouble() / count
            val f = freq + (endFreq - freq) * frac
            phase += 2.0 * PI * f / sampleRate
            val env = exp(-t * decay)
            val body = sin(phase) * 0.78 + sin(phase * 2.15) * 0.22
            out[i] = (body * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthNoiseBurstClick(
        freq: Double,
        durationMs: Int,
        decay: Double,
        amp: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        var lfsr = 0x5A3C_9E71
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            phase += 2.0 * PI * freq / sampleRate
            lfsr = lfsr xor (lfsr shl 13)
            lfsr = lfsr xor (lfsr ushr 17)
            lfsr = lfsr xor (lfsr shl 5)
            val noise = ((lfsr and 0xFFFF) / 32768.0) - 1.0
            val env = exp(-t * decay)
            val nEnv = exp(-t * decay * 2.2)
            val sample = sin(phase) * env * 0.72 + noise * nEnv * 0.35
            out[i] = (sample * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthDoubleClick(firstFreq: Double, secondFreq: Double, totalMs: Int): ShortArray {
        val total = (sampleRate * totalMs) / 1000
        val out = ShortArray(total)
        val a = synthClick(firstFreq, firstFreq * 0.6, 52, 55.0, 0.50)
        val b = synthClick(secondFreq, secondFreq * 0.58, 55, 52.0, 0.56)
        a.copyInto(out, destinationOffset = 0, endIndex = minOf(a.size, total))
        val secondStart = (sampleRate * 75) / 1000
        val maxCopy = minOf(b.size, (total - secondStart).coerceAtLeast(0))
        for (i in 0 until maxCopy) {
            val mixed = out[secondStart + i].toInt() + b[i].toInt()
            out[secondStart + i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthTone(
        freq: Double,
        endFreq: Double,
        durationMs: Int,
        decay: Double,
        amp: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val frac = i.toDouble() / count
            val f = freq + (endFreq - freq) * frac
            phase += 2.0 * PI * f / sampleRate
            val attack = minOf(1.0, i / 120.0)
            val env = exp(-t * decay) * attack
            out[i] = (sin(phase) * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthChord(freqs: DoubleArray, durationMs: Int, amp: Double): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        val phases = DoubleArray(freqs.size)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = minOf(1.0, i / 180.0)
            val env = exp(-t * 10.0) * attack
            var sum = 0.0
            for (k in freqs.indices) {
                phases[k] += 2.0 * PI * freqs[k] / sampleRate
                sum += sin(phases[k])
            }
            val normalized = sum / freqs.size
            out[i] = (normalized * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
