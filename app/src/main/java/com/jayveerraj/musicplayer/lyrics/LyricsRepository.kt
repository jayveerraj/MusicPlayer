/*
 * Copyright (c) 2026 Auxio Project
 * LyricsRepository.kt is part of Music Player.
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
 
package com.jayveerraj.musicplayer.lyrics

import android.content.Context
import android.net.Uri
import com.jayveerraj.musicplayer.BuildConfig
import com.jayveerraj.musicplayer.metadata.Song
import com.jayveerraj.musicplayer.metadata.metadata.LyricsReader
import com.jayveerraj.musicplayer.metadata.tag.Name
import com.jayveerraj.musicplayer.playback.PlaybackSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber as L

/**
 * Loads lyrics for a song, preferring embedded lyrics and falling back to LRCLIB (cached on device)
 * when enabled in settings.
 */
@Singleton
class LyricsRepository
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val playbackSettings: PlaybackSettings,
) {
    private val cacheDir = File(context.filesDir, "lyrics")

    suspend fun load(song: Song): Lyrics? {
        LyricsReader.read(context, song)?.let {
            return Lyrics.parse(it)
        }
        if (!playbackSettings.onlineLyrics) return null
        return withContext(Dispatchers.IO) { loadOnline(song) }?.let(Lyrics::parse)
    }

    private fun loadOnline(song: Song): String? {
        val key = song.uid.toString().replace(UNSAFE_CHARS, "_")
        val hit = File(cacheDir, "$key.lrc")
        val miss = File(cacheDir, "$key.none")
        if (hit.exists()) {
            return try {
                hit.readText().takeIf { it.isNotBlank() }
            } catch (e: IOException) {
                null
            }
        }
        if (miss.exists() && System.currentTimeMillis() - miss.lastModified() < MISS_TTL_MS) {
            return null
        }

        val result =
            try {
                fetch(song)
            } catch (e: Exception) {
                // Network failures aren't cached so that the lookup is retried later.
                L.w("LRCLIB lookup failed: $e")
                return null
            }

        try {
            cacheDir.mkdirs()
            if (result != null) {
                hit.writeText(result)
                miss.delete()
            } else {
                miss.writeText("")
                miss.setLastModified(System.currentTimeMillis())
            }
        } catch (e: IOException) {
            L.w("Unable to cache lyrics: $e")
        }
        return result
    }

    /** Returns LRC (or plain) lyrics, or null if LRCLIB has no match for the song. */
    private fun fetch(song: Song): String? {
        val title = song.name.raw
        val artist = (song.artists.firstOrNull()?.name as? Name.Known)?.raw ?: return null
        val album = (song.album.name as? Name.Known)?.raw
        val durationSec = song.durationMs / 1000.0

        if (album != null) {
            val exact =
                request(
                    "get",
                    "track_name" to title,
                    "artist_name" to artist,
                    "album_name" to album,
                    "duration" to Math.round(durationSec).toString(),
                )
            if (exact != null) {
                val best = JSONObject(exact).lyrics()
                if (best != null) return best
            }
        }

        val search =
            request("search", "track_name" to title, "artist_name" to artist) ?: return null
        val candidates = JSONArray(search)
        var best: String? = null
        var bestSynced = false
        var bestDelta = Double.MAX_VALUE
        for (i in 0 until candidates.length()) {
            val item = candidates.optJSONObject(i) ?: continue
            val delta = abs(item.optDouble("duration", Double.NaN) - durationSec)
            if (delta.isNaN() || delta > MAX_DURATION_DELTA_SEC) continue
            val lyrics = item.lyrics() ?: continue
            val synced = item.syncedLyrics() != null
            if ((synced && !bestSynced) || (synced == bestSynced && delta < bestDelta)) {
                best = lyrics
                bestSynced = synced
                bestDelta = delta
            }
        }
        return best
    }

    /** Returns the response body, or null if LRCLIB reported the track as not found. */
    private fun request(endpoint: String, vararg params: Pair<String, String>): String? {
        val builder = Uri.parse(API_URL).buildUpon().appendPath(endpoint)
        params.forEach { (k, v) -> builder.appendQueryParameter(k, v) }
        val connection = URL(builder.build().toString()).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/json")
            return when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    connection.inputStream.bufferedReader().use { it.readText() }
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> throw IOException("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.syncedLyrics() = stringOrNull("syncedLyrics")

    private fun JSONObject.lyrics() =
        if (optBoolean("instrumental")) null else syncedLyrics() ?: stringOrNull("plainLyrics")

    private fun JSONObject.stringOrNull(name: String) =
        if (isNull(name)) null else optString(name).takeIf { it.isNotBlank() }

    private companion object {
        const val API_URL = "https://lrclib.net/api"
        val USER_AGENT =
            "MusicPlayer/${BuildConfig.VERSION_NAME} (https://github.com/jayveerraj/MusicPlayer)"
        const val TIMEOUT_MS = 10_000
        const val MAX_DURATION_DELTA_SEC = 3.0
        const val MISS_TTL_MS = 7L * 24 * 60 * 60 * 1000
        val UNSAFE_CHARS = Regex("[^A-Za-z0-9._-]")
    }
}
