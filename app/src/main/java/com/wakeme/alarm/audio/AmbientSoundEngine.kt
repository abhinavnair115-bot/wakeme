package com.wakeme.alarm.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.wakeme.alarm.model.AlarmTonePreset
import com.wakeme.alarm.model.AmbientSound
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline procedural audio engine:
 *  - Sleep Sound Generator (Brown/Pink/White Noise, Rain, Ocean Waves)
 *  - Fallback Alarm Tone Synthesizer (guarantees alarms never ring silently)
 */
class AmbientSoundEngine {
    @Volatile
    private var playing = false
    @Volatile
    private var volume = 0.6f
    private var worker: Thread? = null

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
    }

    fun isPlaying(): Boolean = playing

    fun start(sound: AmbientSound) {
        stop()
        playing = true
        worker = Thread {
            val sampleRate = 22_050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val buf = ShortArray(1024)
            var brown = 0f
            var b0 = 0f; var b1 = 0f; var b2 = 0f
            var lp = 0f
            var phase = 0.0
            try {
                track.play()
                while (playing) {
                    val v = volume
                    for (i in buf.indices) {
                        val white = Random.nextFloat() * 2f - 1f
                        val sample = when (sound) {
                            AmbientSound.WHITE_NOISE -> white * 0.35f
                            AmbientSound.BROWN_NOISE -> {
                                brown = (brown + 0.025f * white).coerceIn(-1f, 1f)
                                brown *= 0.996f
                                brown * 1.4f
                            }
                            AmbientSound.PINK_NOISE -> {
                                b0 = 0.997f * b0 + white * 0.029f
                                b1 = 0.985f * b1 + white * 0.032f
                                b2 = 0.950f * b2 + white * 0.048f
                                (b0 + b1 + b2 + white * 0.05f) * 0.9f
                            }
                            AmbientSound.RAIN -> {
                                lp = lp * 0.72f + white * 0.28f
                                val drop = if (Random.nextFloat() > 0.9985f) (Random.nextFloat() - 0.5f) * 0.6f else 0f
                                lp * 0.55f + drop
                            }
                            AmbientSound.OCEAN -> {
                                phase += 1.0 / sampleRate
                                val wave = (0.35 + 0.65 * (0.5 + 0.5 * sin(2.0 * PI * 0.11 * phase))).toFloat()
                                brown = (brown + 0.03f * white).coerceIn(-1f, 1f)
                                brown *= 0.994f
                                brown * wave * 1.3f
                            }
                        }
                        buf[i] = (sample * v * 28_000f).toInt().coerceIn(-32_767, 32_767).toShort()
                    }
                    track.write(buf, 0, buf.size)
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }.apply {
            isDaemon = true
            name = "WakeMeAmbient"
            start()
        }
    }

    fun stop() {
        playing = false
        worker?.interrupt()
        worker = null
    }
}

class AlarmToneSynth {
    @Volatile
    private var playing = false
    @Volatile
    private var gain = 0.2f
    private var worker: Thread? = null

    fun setGain(v: Float) {
        gain = v.coerceIn(0f, 1f)
    }

    fun start(preset: AlarmTonePreset) {
        stop()
        playing = true
        worker = Thread {
            val sampleRate = 22_050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val buf = ShortArray(1024)
            var t = 0.0
            try {
                track.play()
                while (playing) {
                    val g = gain
                    for (i in buf.indices) {
                        val cycle = t % 1.2
                        val env = when {
                            cycle < 0.02 -> cycle / 0.02
                            cycle < 0.52 -> 1.0 - (cycle - 0.02) * 0.6
                            else -> 0.0
                        }
                        val wave = when (preset) {
                            AlarmTonePreset.SUNRISE_CHIME -> {
                                val f = if ((t % 2.4) < 1.2) 523.25 else 659.25
                                (sin(2 * PI * f * t) + 0.35 * sin(2 * PI * (f * 1.5) * t)) * 0.55
                            }
                            AlarmTonePreset.CLASSIC_BELL -> {
                                val fast = if ((t % 0.16) < 0.08) 1.0 else 0.1
                                sin(2 * PI * 980.0 * t) * fast * 0.85
                            }
                            AlarmTonePreset.HIGH_ENERGY -> {
                                val step = ((t * 4).toInt() % 4)
                                val freqs = doubleArrayOf(587.3, 783.9, 880.0, 1046.5)
                                sin(2 * PI * freqs[step] * t) * 0.85
                            }
                            else -> {
                                val pulse = 0.5 + 0.5 * sin(2 * PI * 2.0 * t)
                                sin(2 * PI * 440.0 * t) * pulse * 0.65
                            }
                        }
                        val s = (wave * env * g * 29_000.0).toInt().coerceIn(-32_767, 32_767).toShort()
                        buf[i] = s
                        t += 1.0 / sampleRate
                    }
                    track.write(buf, 0, buf.size)
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }.apply {
            isDaemon = true
            name = "WakeMeAlarmSynth"
            start()
        }
    }

    fun stop() {
        playing = false
        worker?.interrupt()
        worker = null
    }
}
