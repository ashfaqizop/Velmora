// SPDX-License-Identifier: GPL-3.0-or-later
// Loads what the Wrapped screens show: the story of a range (kept as JSON once
// a finished period has settled), the design a Wrapped uses, the earlier
// Wrappeds, and the "ready" card on Home.

package com.velmora.stepbyte.velmora.wrapped.ui

import com.velmora.stepbyte.velmora.wrapped.Period
import com.velmora.stepbyte.velmora.wrapped.Preset
import com.velmora.stepbyte.velmora.wrapped.READY_PERIODS
import com.velmora.stepbyte.velmora.wrapped.Range
import com.velmora.stepbyte.velmora.wrapped.Side
import com.velmora.stepbyte.velmora.wrapped.Story
import com.velmora.stepbyte.velmora.wrapped.WrappedLog
import com.velmora.stepbyte.velmora.wrapped.buildStory
import com.velmora.stepbyte.velmora.wrapped.isSettled
import com.velmora.stepbyte.velmora.wrapped.latest
import com.velmora.stepbyte.velmora.wrapped.presetFor
import com.velmora.stepbyte.velmora.wrapped.presetMetaKey
import com.velmora.stepbyte.velmora.wrapped.previous
import com.velmora.stepbyte.velmora.wrapped.readyTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A new Wrapped the Home card offers. */
class ReadyItem(val period: Period, val range: Range, val title: String, val side: Side)

object WrappedLoader {
  /** The story of [range]. A settled, finished one is saved the first time and reused after. */
  suspend fun story(side: Side, range: Range): Story =
    withContext(Dispatchers.Default) {
      val id = "story:" + side.kind + ":" + range.id
      val final = isSettled(range)
      if (final) {
        val saved = WrappedLog.storyGet(id)?.let { WrappedStoryJson.decode(it) }
        if (saved != null && saved.side == side && saved.range.id == range.id) return@withContext saved
      }
      val events = WrappedLog.events(side.kind, range.start, range.end)
      val before = if (side == Side.MUSIC) WrappedLog.events(side.kind, 0L, range.start) else emptyList()
      val built = buildStory(side, range, events, null, before)
      if (final && events.isNotEmpty()) WrappedLog.storyPut(id, WrappedStoryJson.encode(built))
      built
    }

  /** Up to six Wrappeds of the same period before [newest] that have something in them. */
  suspend fun earlier(side: Side, newest: Range): List<Range> {
    if (newest.period == Period.ALL) return emptyList()
    val out = ArrayList<Range>()
    var next = previous(newest)
    var tries = 0
    while (tries < 12 && out.size < 6) {
      val r = next ?: break
      if (WrappedLog.events(side.kind, r.start, r.end).isNotEmpty()) out.add(r)
      next = previous(r)
      tries++
    }
    return out
  }

  /** The design this Wrapped uses: the saved one, or a random one that is saved now. */
  suspend fun preset(side: Side, range: Range): Preset {
    val key = presetMetaKey(side, range.id)
    var fresh: String? = null
    val p = presetFor(WrappedLog.metaGet(key)) { fresh = it }
    fresh?.let { WrappedLog.metaSet(key, it) }
    return p
  }

  suspend fun savePreset(side: Side, range: Range, p: Preset) = WrappedLog.metaSet(presetMetaKey(side, range.id), p.id)

  private fun seenKey(r: Range) = "seen:" + r.id

  suspend fun markSeen(r: Range) = WrappedLog.metaSet(seenKey(r), "1")

  /** How long after a period ends its Home card is still worth showing. */
  private fun freshMs(p: Period): Long = when (p) {
    Period.WEEK -> 7 * 86_400_000L
    Period.MONTH -> 14 * 86_400_000L
    else -> 31 * 86_400_000L
  }

  /** The newest ready Wrapped that has events and hasn't been opened yet. */
  suspend fun ready(): ReadyItem? {
    val now = System.currentTimeMillis()
    for (period in READY_PERIODS.reversed()) {
      val r = latest(period, now)
      if (now - r.end > freshMs(period)) continue
      if (WrappedLog.metaGet(seenKey(r)) != null) continue
      val music = WrappedLog.events(Side.MUSIC.kind, r.start, r.end).isNotEmpty()
      val watch = WrappedLog.events(Side.WATCH.kind, r.start, r.end).isNotEmpty()
      val title = readyTitle(period, music, watch) ?: continue
      return ReadyItem(period, r, title, if (watch) Side.WATCH else Side.MUSIC)
    }
    return null
  }
}
