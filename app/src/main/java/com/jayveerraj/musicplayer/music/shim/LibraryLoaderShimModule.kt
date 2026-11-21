/*
 * Copyright (c) 2025 Auxio Project
 * LibraryLoaderShimModule.kt is part of Music Player.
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
 
package com.jayveerraj.musicplayer.music.shim

import android.content.Context
import com.jayveerraj.musicplayer.metadata.cache.MutableCache
import com.jayveerraj.musicplayer.metadata.cache.db.MutableDBCache
import com.jayveerraj.musicplayer.metadata.playlist.db.StoredPlaylists
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class LibraryLoaderShimModule {
    @Singleton
    @Provides
    fun cache(@ApplicationContext context: Context): MutableCache = MutableDBCache.from(context)

    @Singleton
    @Provides
    fun storedPlaylists(@ApplicationContext context: Context) = StoredPlaylists.from(context)
}
