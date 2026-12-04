/*
 * Copyright (c) 2026 Auxio Project
 * VoiceClarity.kt is part of Music Player.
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

import com.jayveerraj.musicplayer.IntegerTable

/**
 * How strongly vocals are brought forward over the music.
 *
 * @param sideGain How much of the stereo side signal is kept. Vocals are usually mixed in the
 *   center, so lowering the sides lowers the instruments around them.
 * @param highPassHz Rumble and bass below this frequency are removed.
 * @param mudDb Adjustment around 250 Hz, where the low end masks the voice.
 * @param presenceDb Adjustment around 2.8 kHz, where consonants and words are understood.
 * @param outputDb Overall level change that keeps the boosted presence from clipping.
 */
enum class VoiceClarity(
    val intCode: Int,
    val sideGain: Float,
    val highPassHz: Double,
    val mudDb: Double,
    val presenceDb: Double,
    val outputDb: Double,
) {
    OFF(IntegerTable.VOICE_CLARITY_OFF, 1f, 0.0, 0.0, 0.0, 0.0),
    LIGHT(IntegerTable.VOICE_CLARITY_LIGHT, 0.7f, 90.0, -2.0, 4.0, -2.0),
    STRONG(IntegerTable.VOICE_CLARITY_STRONG, 0.45f, 140.0, -4.0, 7.0, -4.0);

    /** The level that follows this one when cycling through them in the lyrics view. */
    val next: VoiceClarity
        get() = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromIntCode(intCode: Int) = entries.find { it.intCode == intCode }
    }
}
