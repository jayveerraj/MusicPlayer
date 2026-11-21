/*
 * Copyright (c) 2024 Auxio Project
 * SettingCovers.kt is part of Music Player.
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
 
package com.jayveerraj.musicplayer.image.covers

import android.content.Context
import android.graphics.Bitmap
import com.jayveerraj.musicplayer.image.CoverMode
import com.jayveerraj.musicplayer.image.ImageSettings
import com.jayveerraj.musicplayer.metadata.covers.Cover
import com.jayveerraj.musicplayer.metadata.covers.Covers
import com.jayveerraj.musicplayer.metadata.covers.FDCover
import com.jayveerraj.musicplayer.metadata.covers.MutableCovers
import com.jayveerraj.musicplayer.metadata.covers.chained.ChainedCovers
import com.jayveerraj.musicplayer.metadata.covers.chained.MutableChainedCovers
import com.jayveerraj.musicplayer.metadata.covers.embedded.CoverIdentifier
import com.jayveerraj.musicplayer.metadata.covers.embedded.EmbeddedCovers
import com.jayveerraj.musicplayer.metadata.covers.fs.FSCovers
import com.jayveerraj.musicplayer.metadata.covers.fs.MutableFSCovers
import com.jayveerraj.musicplayer.metadata.covers.stored.Compress
import com.jayveerraj.musicplayer.metadata.covers.stored.CoverStorage
import com.jayveerraj.musicplayer.metadata.covers.stored.MutableStoredCovers
import com.jayveerraj.musicplayer.metadata.covers.stored.NoTranscoding
import com.jayveerraj.musicplayer.metadata.covers.stored.StoredCovers
import java.util.UUID
import javax.inject.Inject

interface SettingCovers {
    suspend fun mutate(context: Context, revision: UUID): MutableCovers<out Cover>

    companion object {
        suspend fun immutable(context: Context): Covers<FDCover> =
            ChainedCovers(StoredCovers(CoverStorage.at(context.coversDir())), FSCovers(context))
    }
}

class SettingCoversImpl @Inject constructor(private val imageSettings: ImageSettings) :
    SettingCovers {
    override suspend fun mutate(context: Context, revision: UUID): MutableCovers<out Cover> {
        val coverStorage = CoverStorage.at(context.coversDir())
        val transcoding =
            when (imageSettings.coverMode) {
                CoverMode.OFF -> return NullCovers(coverStorage)
                CoverMode.SAVE_SPACE -> Compress(Bitmap.CompressFormat.JPEG, 500, 70)
                CoverMode.BALANCED -> Compress(Bitmap.CompressFormat.JPEG, 750, 85)
                CoverMode.HIGH_QUALITY -> Compress(Bitmap.CompressFormat.JPEG, 1000, 100)
                CoverMode.AS_IS -> NoTranscoding
            }
        val revisionedTranscoding = RevisionedTranscoding(revision, transcoding)
        val storedCovers =
            MutableStoredCovers(
                EmbeddedCovers(CoverIdentifier.md5()),
                coverStorage,
                revisionedTranscoding,
            )
        val fsCovers = MutableFSCovers(context)
        return MutableChainedCovers(storedCovers, fsCovers)
    }
}

private fun Context.coversDir() = filesDir.resolve("covers").apply { mkdirs() }
