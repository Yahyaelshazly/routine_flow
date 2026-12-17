package com.example.util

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

class FeedbackManager(private val context: Context) {
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun playStepCompleteChime(soundEnabled: Boolean) {
        vibrateGentle(longArrayOf(0, 160, 80, 160))
        if (soundEnabled) {
            playSynthesizedChime(doubleArrayOf(587.33, 880.0)) // D5 -> A5
        }
    }

    fun playRoutineFinishChime(soundEnabled: Boolean) {
        vibrateGentle(longArrayOf(0, 120, 70, 140, 70, 220))
        if (soundEnabled) {
            playSynthesizedChime(doubleArrayOf(523.25, 659.25, 783.99, 1046.5)) // C5 E5 G5 C6
        }
    }

    private fun vibrateGentle(pattern: LongArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (_: Exception) {
            // Safely ignore on devices without vibration hardware
        }
    }

    private fun playSynthesizedChime(frequencies: DoubleArray) {
        audioScope.launch {
            try {
                val sampleRate = 44100
                val noteGapSec = 0.14
                val noteDurationSec = 0.36
                val totalSec = (frequencies.size - 1) * noteGapSec + noteDurationSec + 0.05
                val totalSamples = (totalSec * sampleRate).toInt()
                val mixBuffer = DoubleArray(totalSamples)

                frequencies.forEachIndexed { idx, freq ->
                    val startSample = (idx * noteGapSec * sampleRate).toInt()
                    val noteSamples = (noteDurationSec * sampleRate).toInt()
                    for (i in 0 until noteSamples) {
                        val pos = startSample + i
                        if (pos >= totalSamples) break
                        val t = i.toDouble() / sampleRate
                        // Gentle attack + exponential decay envelope
                        val attack = (t / 0.025).coerceAtMost(1.0)
                        val decay = exp(-6.5 * t)
                        val sample = sin(2.0 * PI * freq * t) * attack * decay * 0.28
                        mixBuffer[pos] += sample
                    }
                }

                val pcm = ShortArray(totalSamples) { i ->
                    (mixBuffer[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }

                val byteSize = pcm.size * 2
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
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()

                kotlinx.coroutines.delay((totalSec * 1000).toLong() + 120L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Safely ignore audio initialization issues in headless/muted environments
            }
        }
    }
}
