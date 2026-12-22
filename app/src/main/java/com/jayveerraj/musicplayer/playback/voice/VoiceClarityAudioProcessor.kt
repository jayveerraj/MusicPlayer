/*
 * Copyright (c) 2026 Auxio Project
 * VoiceClarityAudioProcessor.kt is part of Music Player.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
 
package com.jayveerraj.musicplayer.playback.voice

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.jayveerraj.musicplayer.playback.PlaybackSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * An [AudioProcessor] that makes vocals easier to follow, see [VoiceClarity]. It works entirely on
 * the device and on any audio output, unlike the system equalizer.
 */
@OptIn(markerClass = [UnstableApi::class])
class VoiceClarityAudioProcessor
@Inject
constructor(private val playbackSettings: PlaybackSettings) :
    BaseAudioProcessor(), PlaybackSettings.Listener {
    // Written on the main thread, read on the playback thread.
    @Volatile private var requested = VoiceClarity.OFF
    private var applied: VoiceClarity? = null
    private var filters = emptyArray<Array<Biquad>>()
    private var outputGain = 1f

    fun attach() {
        requested = playbackSettings.voiceClarity
        playbackSettings.registerListener(this)
    }

    fun release() {
        playbackSettings.unregisterListener(this)
    }

    override fun onVoiceClarityChanged() {
        requested = playbackSettings.voiceClarity
    }

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat,
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            // Leave other encodings untouched rather than failing playback.
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        // The sample rate or channel count may have changed, rebuild on the next buffer.
        applied = null
    }

    override fun onReset() {
        applied = null
        filters = emptyArray()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) {
            // The pipeline polls with its shared empty buffer. Before any real input arrives,
            // replaceOutputBuffer would hand that same buffer back and it can't be copied onto
            // itself.
            return
        }

        val level = requested
        if (level != applied) {
            setUp(level)
        }

        val channels = inputAudioFormat.channelCount
        val input = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val output = replaceOutputBuffer(input.remaining()).order(ByteOrder.LITTLE_ENDIAN)
        if (level == VoiceClarity.OFF || channels <= 0) {
            output.put(input)
            output.flip()
            return
        }

        val frame = FloatArray(channels)
        while (input.remaining() >= channels * 2) {
            for (c in 0 until channels) {
                frame[c] = input.getShort().toFloat()
            }
            if (channels == 2) {
                val mid = (frame[0] + frame[1]) / 2
                val side = (frame[0] - frame[1]) / 2 * level.sideGain
                frame[0] = mid + side
                frame[1] = mid - side
            }
            for (c in 0 until channels) {
                var sample = frame[c]
                for (filter in filters[c]) {
                    sample = filter.process(sample)
                }
                output.putShort(
                    (sample * outputGain)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort(),
                )
            }
        }
        // Drop any incomplete frame rather than misaligning the channels.
        input.position(input.limit())
        output.flip()
    }

    private fun setUp(level: VoiceClarity) {
        applied = level
        val sampleRate = inputAudioFormat.sampleRate.toDouble()
        outputGain = 10.0.pow(level.outputDb / 20).toFloat()
        filters =
            Array(inputAudioFormat.channelCount.coerceAtLeast(0)) {
                if (level == VoiceClarity.OFF || sampleRate <= 0) {
                    emptyArray()
                } else {
                    listOfNotNull(
                            Biquad.highPass(level.highPassHz, sampleRate),
                            Biquad.peak(MUD_HZ, MUD_Q, level.mudDb, sampleRate),
                            Biquad.peak(PRESENCE_HZ, PRESENCE_Q, level.presenceDb, sampleRate),
                        )
                        .toTypedArray()
                }
            }
    }

    /** A second order filter from the Audio EQ Cookbook, in transposed direct form II. */
    private class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double,
    ) {
        // Double precision keeps the low-frequency filters stable.
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(sample: Float): Float {
            val x = sample.toDouble()
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y.toFloat()
        }

        companion object {
            fun highPass(hz: Double, sampleRate: Double): Biquad? {
                if (hz <= 0 || hz >= sampleRate / 2) return null
                val w0 = 2 * PI * hz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2 * BUTTERWORTH_Q)
                val a0 = 1 + alpha
                return Biquad(
                    (1 + cosW0) / 2 / a0,
                    -(1 + cosW0) / a0,
                    (1 + cosW0) / 2 / a0,
                    -2 * cosW0 / a0,
                    (1 - alpha) / a0,
                )
            }

            fun peak(hz: Double, q: Double, db: Double, sampleRate: Double): Biquad? {
                if (db == 0.0 || hz >= sampleRate / 2) return null
                val gain = 10.0.pow(db / 40)
                val w0 = 2 * PI * hz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2 * q)
                val a0 = 1 + alpha / gain
                return Biquad(
                    (1 + alpha * gain) / a0,
                    -2 * cosW0 / a0,
                    (1 - alpha * gain) / a0,
                    -2 * cosW0 / a0,
                    (1 - alpha / gain) / a0,
                )
            }
        }
    }

    private companion object {
        const val BUTTERWORTH_Q = 0.7071
        const val MUD_HZ = 250.0
        const val MUD_Q = 1.0
        const val PRESENCE_HZ = 2800.0
        const val PRESENCE_Q = 0.8
    }
}
