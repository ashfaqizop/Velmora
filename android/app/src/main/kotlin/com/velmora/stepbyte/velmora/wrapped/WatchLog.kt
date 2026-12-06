// SPDX-License-Identifier: GPL-3.0-or-later
// The watch log behind That's a Wrap: what was watched, when and for how long.
// A port of app/src/lib/wrapped/watchlog.ts, with the same rules, so a phone
// and a PC fill the same account the same way.
//
// The player calls tick() while a video plays. Live TV never gets here (the
// player doesn't call it for channels). Movies, shows, anime, Theatre
// screenings and downloaded files all count.

package com.velmora.stepbyte.velmora.wrapped

import com.velmora.stepbyte.engine.Title
import com.velmora.stepbyte.velmora.screens.DetailCache
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object WatchLog {
  /** A pause longer than this starts a new sitting. */
  private const val GAP_MS = 30 * 60_000L

  /** A bigger jump in position than this is a seek, not watching (seconds). */
  private const val MAX_STEP = 25.0

  /** A sitting is saved once it's this long, then again as it grows. */
  private const val MIN_SECS = 60.0
  private const val SAVE_EVERY_MS = 30_000L

  private class Sitting(
    val k: String,
    val name: String,
    val kind: String,
    val year: Int?,
    val poster: String?,
    val backdrop: String?,
    val genres: List<String>,
    val season: Int?,
    val episode: Int?,
    val file: Boolean,
    val theatre: Boolean,
    val at: Long,
  ) {
    var end: Long = at
    var secs: Double = 0.0
    var done: Boolean = false
  }

  private var open: Sitting? = null
  private var pos = 0.0
  private var lastTickAt = 0L
  private var savedAt = 0L

  /**
   * Called by the player about once a second while it plays. [pos] and
   * [duration] are in seconds; only steady forward progress counts.
   */
  @Synchronized
  fun tick(title: Title, season: Int?, episode: Int?, pos: Double, duration: Double, file: Boolean, theatre: Boolean) {
    val now = System.currentTimeMillis()
    val t = title.value
    val k = "${t.origin.provider}:${t.origin.id}"
    val cur = open
    val same = cur != null && cur.k == k && cur.season == season && cur.episode == episode && now - cur.end < GAP_MS

    if (cur == null || !same) {
      if (cur != null) save(cur)
      val genres = DetailCache.get(k)?.info?.genres.orEmpty().take(4)
      open =
        Sitting(k, t.name, t.kind, t.year, t.poster, t.backdrop, genres, season, episode, file, theatre, now)
      this.pos = pos
      lastTickAt = now
      savedAt = 0L
      return
    }

    val step = pos - this.pos
    // Ticks come every second; a step that outruns the clock is a seek.
    val wall = (now - lastTickAt) / 1000.0
    this.pos = pos
    lastTickAt = now
    cur.end = now
    if (step > 0 && step <= MAX_STEP && step <= wall + 2.0) cur.secs += step
    if (duration > 0 && pos / duration >= 0.95) cur.done = true
    if (cur.secs >= MIN_SECS && now - savedAt >= SAVE_EVERY_MS) {
      savedAt = now
      save(cur)
    }
  }

  /** Playback stopped or ended: write the open sitting now. [close] also forgets it. */
  @Synchronized
  fun flush(close: Boolean) {
    val cur = open ?: return
    cur.end = System.currentTimeMillis()
    save(cur)
    if (close) open = null
  }

  /** Write the sitting (once it's a minute long); later writes grow the same row. */
  private fun save(s: Sitting) {
    if (s.secs < MIN_SECS) return
    WrappedLog.log(toEvent(s))
  }

  private fun toEvent(s: Sitting): WrappedEvent {
    val data: JsonObject =
      buildJsonObject {
        put("k", s.k)
        put("name", s.name)
        put("kind", s.kind)
        s.year?.let { put("year", it) }
        s.poster?.let { put("poster", it) }
        s.backdrop?.let { put("backdrop", it) }
        if (s.genres.isNotEmpty()) put("genres", JsonArray(s.genres.map { JsonPrimitive(it) }))
        s.season?.let { put("season", it) }
        s.episode?.let { put("episode", it) }
        if (s.file) put("file", true)
        if (s.theatre) put("theatre", true)
        if (s.done) put("done", true)
      }
    val secs = Math.round(s.secs).coerceIn(0L, 86_400L)
    return WrappedEvent("w:${s.at}:${s.k}".take(200), "watch", s.at, s.end.coerceAtLeast(s.at), secs, data)
  }
}
