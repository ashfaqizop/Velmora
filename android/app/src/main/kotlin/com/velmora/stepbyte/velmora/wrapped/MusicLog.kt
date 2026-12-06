// SPDX-License-Identifier: GPL-3.0-or-later
// Song plays for Wrapped. Echo's player already decides what counts as a play
// (MusicService.onPlaybackStatsReady: at least the "history duration" setting,
// 30 seconds by default, same as desktop's PLAY_COUNTS_AT), and everything
// goes through that service: background, screen off, Bluetooth, Android Auto.
// This turns each counted play into a "music" event, shaped like desktop's
// slim_song (app/src-tauri/src/wrapped.rs) so both sides read the same rows.

package com.velmora.stepbyte.velmora.wrapped

import android.util.Log
import com.velmora.stepbyte.db.MusicDatabase
import com.velmora.stepbyte.models.MediaMetadata
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object MusicLog {
  private const val TAG = "MusicLog"
  private const val IMPORTED = "imported_music"

  private fun slim(
    id: String,
    title: String,
    artists: List<Pair<String?, String>>,
    albumId: String?,
    albumName: String?,
    thumb: String?,
    durationSec: Int?,
  ): JsonObject =
    buildJsonObject {
      put("id", id)
      put("title", title)
      put(
        "artists",
        JsonArray(
          artists.take(4).map { (aid, name) ->
            buildJsonObject {
              put("id", aid)
              put("name", name)
            }
          },
        ),
      )
      if (albumId != null || albumName != null) {
        put(
          "album",
          buildJsonObject {
            put("id", albumId)
            put("name", albumName)
          },
        )
      }
      put("thumb", thumb)
      if (durationSec != null && durationSec > 0) put("duration", durationSec)
    }

  /** A song that was listened to for [listenedMs], ending now. Call once per counted play. */
  fun played(
    videoId: String,
    title: String,
    artists: List<MediaMetadata.Artist>,
    album: MediaMetadata.Album?,
    thumb: String?,
    durationSec: Int?,
    listenedMs: Long,
  ) {
    if (videoId.isEmpty() || listenedMs <= 0) return
    val end = System.currentTimeMillis()
    val secs = (listenedMs / 1000).coerceIn(1L, 86_400L)
    val start = end - secs * 1000
    val data = slim(videoId, title, artists.map { it.id to it.name }, album?.id, album?.title, thumb, durationSec)
    WrappedLog.log(WrappedEvent("m:$start:$videoId".take(200), "music", start, end, secs, data))
  }

  /**
   * Once, copy the play history Echo kept before Wrapped had a log. Each old
   * play becomes a row ending when it was logged and lasting as long as it
   * was listened to, like desktop's music.db import.
   */
  suspend fun importHistory(database: MusicDatabase) {
    try {
      if (WrappedLog.metaGet(IMPORTED) != null) return
      val zone = ZoneId.systemDefault()
      val rows =
        database.events().first().mapNotNull { row ->
          val song = row.song
          val end = row.event.timestamp.atZone(zone).toInstant().toEpochMilli()
          val secs = (row.event.playTime / 1000).coerceIn(0L, 86_400L)
          if (secs <= 0L || end <= 0L) return@mapNotNull null
          val start = end - secs * 1000
          val data =
            slim(
              song.id,
              song.title,
              song.artists.map { it.id to it.name },
              song.album?.id ?: song.song.albumId,
              song.album?.title ?: song.song.albumName,
              song.song.thumbnailUrl,
              song.song.duration,
            )
          WrappedEvent("m:$start:${song.id}".take(200), "music", start, end, secs, data)
        }
      rows.chunked(500).forEach { WrappedLog.importNew(it) }
      WrappedLog.metaSet(IMPORTED, "1")
      Log.i(TAG, "imported ${rows.size} earlier plays into the log")
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "couldn't import the play history", e)
    }
  }
}
