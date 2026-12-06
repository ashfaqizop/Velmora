// SPDX-License-Identifier: GPL-3.0-or-later
// The shapes Wrapped and That's a Wrap share on Android. They mirror desktop's
// app/src-tauri/src/wrapped.rs (Event), app/src/lib/wrapped/watchlog.ts
// (Sitting) and app/src/lib/wrapped/story.ts (Card), so events written on a
// phone and on a PC tell the same story from the same account.

package com.velmora.stepbyte.velmora.wrapped

import kotlinx.serialization.json.JsonObject

/** "watch" (That's a Wrap) or "music" (Wrapped). */
enum class Side(val kind: String) {
  WATCH("watch"),
  MUSIC("music");

  companion object {
    fun of(kind: String): Side? = entries.firstOrNull { it.kind == kind }
  }
}

enum class Period { WEEK, MONTH, YEAR, ALL }

/**
 * The three backgrounds, ported from desktop's app/src/reimagined/kit/gl.
 * Presets give each one its options as a map with the same keys desktop's
 * engines take (colors as "#rrggbb" strings, numbers as Double, flags as
 * Boolean), so a preset reads the same on both.
 */
enum class BgKind { HEATWAVE, ASCII, SILK }

/**
 * One row of the log: a watch sitting or a song play. Times are ms since the
 * epoch. Ids: "w:{at}:{provider:id}" for sittings (cut to 200 chars),
 * "m:{at}:{videoId}" for songs, the same as desktop.
 *
 * data for "watch": k, name, kind, year?, poster?, backdrop?, genres?,
 * season?, episode?, file?, theatre?, done? (watchlog.ts SittingData).
 * data for "music": id, title, artists [{id, name}], album {id, name}?,
 * thumb?, duration? (wrapped.rs slim_song).
 */
data class WrappedEvent(
  val id: String,
  val kind: String,
  val at: Long,
  val end: Long,
  val secs: Long,
  val data: JsonObject,
)

/** A time range, local calendar, [start, end) in ms. label is for the UI. */
data class Range(val period: Period, val start: Long, val end: Long, val label: String, val id: String)

// ---- Story cards (story.ts) ----

enum class Layout { NUMBER, HERO, LIST, BARS, PERSONA, SUMMARY, QUIET }

/** shape: "square" covers, "poster" 2:3, "wide" 16:9, "round" artists. icon: a Material icon name. */
data class Art(val url: String?, val shape: String, val icon: String)

data class Row(val name: String, val sub: String? = null, val art: Art? = null, val value: String? = null)

data class Chip(val icon: String, val label: String, val value: String)

data class Big(val value: Double, val unit: String)

data class Hero(val art: Art, val name: String, val sub: String? = null)

data class Bars(val values: List<Double>, val labels: List<String>, val peak: Int, val caption: String)

data class Persona(val name: String, val line: String)

data class Card(
  val id: String,
  val layout: Layout,
  val kicker: String,
  val title: String,
  val sub: String? = null,
  val big: Big? = null,
  val hero: Hero? = null,
  val rows: List<Row>? = null,
  val bars: Bars? = null,
  val chips: List<Chip>? = null,
  val persona: Persona? = null,
)

data class Story(val side: Side, val range: Range, val cards: List<Card>)
