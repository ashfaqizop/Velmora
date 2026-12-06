// SPDX-License-Identifier: GPL-3.0-or-later
// The story: the cards a Wrapped plays, card by card. A port of
// app/src/lib/wrapped/story.ts (cards) and ready.ts (which periods are newly
// ready). Each card is plain data (a layout plus words, numbers, pictures), so
// the screen and the share image draw from the same thing.
//
// Weekly plays 3 cards plus the summary, monthly 5 plus the summary, yearly
// and all time everything that has something to say (up to about 11). A quiet
// period gets one card. Pure Kotlin, no Android imports.

package com.velmora.stepbyte.velmora.wrapped

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun noun(p: Period): String = when (p) {
  Period.WEEK -> "week"
  Period.MONTH -> "month"
  Period.YEAR -> "year"
  Period.ALL -> "story so far"
}

private fun mins(secs: Long): Long = Math.round(secs / 60.0)

private fun count(n: Long): String = String.format(Locale.US, "%,d", n)

private fun count(n: Int): String = count(n.toLong())

private fun plural(n: Long, one: String, many: String = one + "s"): String = count(n) + " " + (if (n == 1L) one else many)

private fun plural(n: Int, one: String, many: String = one + "s"): String = plural(n.toLong(), one, many)

private fun hourName(h: Int?): String =
  if (h == null) "–" else LocalTime.of(h, 0).format(DateTimeFormatter.ofPattern("h a", Locale.US))

private fun dayName(date: String): String =
  LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US))

private fun kindName(k: String): String = when (k) {
  "movie" -> "Film"
  "anime" -> "Anime"
  "asian_drama" -> "Drama"
  else -> "Series"
}

private fun amount(secs: Long): Big {
  val m = mins(secs)
  return if (m >= 6000) {
    Big(Math.round(secs / 3600.0).toDouble(), "hours")
  } else {
    Big(m.toDouble(), if (m == 1L) "minute" else "minutes")
  }
}

/** What a stretch of time is "worth", for the line under the big number. */
private fun equivalent(stats: Stats): String {
  val h = stats.secs / 3600.0
  if (stats.side == Side.MUSIC) {
    val songs = maxOf(1L, Math.round(stats.secs / 210.0))
    return if (h >= 24) {
      "That's " + String.format(Locale.US, "%.1f", h / 24) + " days of non-stop sound, about " + count(songs) + " songs back to back."
    } else {
      "About " + plural(songs, "song") + " back to back."
    }
  }
  val films = h / 2
  return when {
    h >= 24 -> "That's " + String.format(Locale.US, "%.1f", h / 24) + " days in front of the screen."
    films >= 1 -> "Enough for " + (if (films >= 2) Math.floor(films).toLong().toString() + " feature films" else "a feature film") + ", end to end."
    else -> "A quiet start, but every minute counts."
  }
}

private fun chipsOf(stats: Stats): List<Chip> {
  val r = stats.rhythm
  val base = listOf(
    Chip("local_fire_department", "Streak", plural(r.streak, "day")),
    Chip("schedule", "Favourite hour", hourName(r.busiestHour)),
  )
  return when (stats) {
    is MusicStats -> listOf(Chip("music_note", "Songs", count(stats.songs)), Chip("artist", "Artists", count(stats.artists))) + base
    is WatchStats -> listOf(Chip("movie", "Titles", count(stats.titles)), Chip("check_circle", "Finished", count(stats.finished))) + base
  }
}

private fun summary(stats: Stats, rows: List<Row>): Card = Card(
  id = "summary",
  layout = Layout.SUMMARY,
  kicker = stats.range.label,
  title = if (stats.side == Side.MUSIC) "Your Wrapped" else "That's a Wrap",
  big = amount(stats.secs),
  persona = stats.persona.toPersona(),
  rows = rows.take(5),
  chips = chipsOf(stats),
)

private fun rhythmCard(stats: Stats, verb: String): Card? {
  val r = stats.rhythm
  val busiest = r.busiestHour ?: return null
  val peak = r.hours.maxOrNull() ?: 0L
  val day = r.busiestDay
  return Card(
    id = "rhythm",
    layout = Layout.BARS,
    kicker = "Your rhythm",
    title = "You $verb most around " + hourName(busiest),
    sub = if (day != null) "Your biggest day was " + dayName(day.date) + ", with " + plural(mins(day.secs), "minute") + "." else null,
    bars = Bars(
      values = r.hours.map { if (peak > 0) it.toDouble() / peak else 0.0 },
      labels = listOf(
        "12a", "", "", "3a", "", "", "6a", "", "", "9a", "", "",
        "12p", "", "", "3p", "", "", "6p", "", "", "9p", "", "",
      ),
      peak = busiest,
      caption = plural(r.daysActive, "day") + " active · longest streak " + plural(r.streak, "day"),
    ),
  )
}

private fun musicCards(s: MusicStats, zone: ZoneId): List<Card> {
  val songRows = s.topSongs.take(5).map { t ->
    Row(
      name = t.item.title,
      sub = t.item.artists.joinToString(", ") { it.name },
      art = Art(t.item.thumb, "square", "music_note"),
      value = plural(t.count, "play"),
    )
  }
  val artistRows = s.topArtists.take(5).map { a ->
    Row(
      name = a.item.name,
      sub = plural(mins(a.secs), "minute"),
      art = Art(a.item.thumb, "round", "artist"),
      value = plural(a.count, "play"),
    )
  }
  val a1 = s.topArtists.firstOrNull()
  val t1 = s.topSongs.firstOrNull()
  val rep = s.onRepeat
  val longest = s.longestSession
  val cards = HashMap<String, Card?>()
  cards["minutes"] = Card(
    id = "minutes",
    layout = Layout.NUMBER,
    kicker = "Your " + noun(s.range.period) + " in music",
    title = "You pressed play, a lot",
    big = amount(s.secs),
    sub = equivalent(s),
  )
  cards["artist"] = if (a1 == null) null else Card(
    id = "artist",
    layout = Layout.HERO,
    kicker = "Top artist",
    title = "Nobody had your ear like",
    hero = Hero(Art(a1.item.thumb, "round", "artist"), a1.item.name, plural(mins(a1.secs), "minute") + " · " + plural(a1.count, "play")),
  )
  cards["artists"] = if (artistRows.size >= 3) Card(id = "artists", layout = Layout.LIST, kicker = "Top artists", title = "The voices in your head", rows = artistRows) else null
  cards["song"] = if (t1 == null) null else Card(
    id = "song",
    layout = Layout.HERO,
    kicker = "Top song",
    title = "The one you couldn't skip",
    hero = Hero(
      Art(t1.item.thumb, "square", "music_note"),
      t1.item.title,
      t1.item.artists.joinToString(", ") { it.name } + " · " + plural(t1.count, "play"),
    ),
  )
  cards["songs"] = if (songRows.size >= 3) Card(id = "songs", layout = Layout.LIST, kicker = "Top songs", title = "On heavy rotation", rows = songRows) else null
  cards["repeat"] = if (rep != null && rep.song.id != t1?.item?.id) {
    Card(
      id = "repeat",
      layout = Layout.HERO,
      kicker = "On repeat",
      title = plural(rep.plays, "play") + " in one day",
      hero = Hero(
        Art(rep.song.thumb, "square", "repeat"),
        rep.song.title,
        (rep.song.artists.firstOrNull()?.name ?: "") + " · " + dayName(rep.date),
      ),
    )
  } else {
    null
  }
  cards["rhythm"] = rhythmCard(s, "listen")
  cards["session"] = if (longest != null && longest.secs >= 30 * 60) {
    Card(
      id = "session",
      layout = Layout.NUMBER,
      kicker = "Longest session",
      title = "One sitting, no breaks",
      big = amount(longest.secs),
      sub = plural(longest.count, "song") + " in a row on " +
        dayName(java.time.Instant.ofEpochMilli(longest.at).atZone(zone).toLocalDate().toString()) + ".",
    )
  } else {
    null
  }
  cards["finds"] = if (s.newArtists.size >= 2) {
    Card(
      id = "finds",
      layout = Layout.LIST,
      kicker = "New finds",
      title = plural(s.newSongs, "song") + " you'd never heard before",
      rows = s.newArtists.take(5).map { a ->
        Row(a.item.name, "New to you", Art(a.item.thumb, "round", "artist"), plural(a.count, "play"))
      },
    )
  } else {
    null
  }
  cards["persona"] = Card(id = "persona", layout = Layout.PERSONA, kicker = "Your listener type", title = "This was you", persona = s.persona.toPersona())

  val order = when (s.range.period) {
    Period.WEEK -> listOf("minutes", "artist", "song")
    Period.MONTH -> listOf("minutes", "artist", "songs", "rhythm", "persona")
    Period.YEAR -> listOf("minutes", "artist", "artists", "song", "songs", "repeat", "rhythm", "session", "finds", "persona")
    Period.ALL -> listOf("minutes", "artist", "artists", "song", "songs", "repeat", "rhythm", "session", "persona")
  }
  return order.mapNotNull { cards[it] } + summary(s, songRows)
}

private fun watchCards(s: WatchStats): List<Card> {
  val titleRows = s.topTitles.take(5).map { t ->
    Row(
      name = t.item.name,
      sub = listOfNotNull(t.item.year?.toString(), kindName(t.item.kind)).joinToString(" · "),
      art = Art(t.item.poster, "poster", "movie"),
      value = plural(maxOf(1L, mins(t.secs)), "min"),
    )
  }
  val t1 = s.topTitles.firstOrNull()
  val b = s.longestBinge
  val k = s.kinds
  val total = (k.movie + k.series + k.anime + k.other).let { if (it == 0L) 1L else it }
  val extras = listOf(
    Chip("check_circle", "Finished", count(s.finished)),
    Chip("live_tv", "Episodes", count(s.episodes)),
  ) +
    (if (s.theatre > 0) listOf(Chip("theaters", "In Theatre", count(s.theatre))) else emptyList()) +
    (if (s.offline > 0) listOf(Chip("download_done", "Offline", count(s.offline))) else emptyList())

  val cards = HashMap<String, Card?>()
  cards["minutes"] = Card(
    id = "minutes",
    layout = Layout.NUMBER,
    kicker = "Your " + noun(s.range.period) + " on screen",
    title = "Lights down, screen on",
    big = amount(s.secs),
    sub = equivalent(s),
  )
  cards["title"] = if (t1 == null) null else Card(
    id = "title",
    layout = Layout.HERO,
    kicker = "Most watched",
    title = "Your main event",
    hero = Hero(
      Art(t1.item.backdrop ?: t1.item.poster, if (t1.item.backdrop != null) "wide" else "poster", "movie"),
      t1.item.name,
      kindName(t1.item.kind) + " · " + plural(maxOf(1L, mins(t1.secs)), "minute"),
    ),
  )
  cards["titles"] = if (titleRows.size >= 3) Card(id = "titles", layout = Layout.LIST, kicker = "Top titles", title = "What kept you watching", rows = titleRows) else null
  cards["genres"] = if (s.topGenres.size >= 2) {
    Card(
      id = "genres",
      layout = Layout.LIST,
      kicker = "Top genres",
      title = s.topGenres[0].item + " was your mood",
      rows = s.topGenres.map { g ->
        Row(name = g.item, value = Math.round(g.secs.toDouble() / maxOf(1L, s.secs) * 100).toString() + "%")
      },
    )
  } else {
    null
  }
  cards["binge"] = if (b != null && b.secs >= 60 * 60) {
    val amt = amount(b.secs)
    Card(
      id = "binge",
      layout = Layout.HERO,
      kicker = "Longest binge",
      title = amt.value.toLong().toString() + " " + amt.unit + " of " + b.title.name,
      hero = Hero(
        Art(b.title.backdrop ?: b.title.poster, if (b.title.backdrop != null) "wide" else "poster", "movie"),
        b.title.name,
        if (b.episodes > 1) plural(b.episodes, "episode") + " in one go" else "In one sitting",
      ),
    )
  } else {
    null
  }
  val mix = listOf("Films" to k.movie, "Series" to k.series, "Anime" to k.anime)
    .filter { it.second > 0 }
    .sortedByDescending { it.second }
    .map { Row(name = it.first, sub = plural(mins(it.second), "minute"), value = Math.round(it.second.toDouble() / total * 100).toString() + "%") }
  cards["mix"] = Card(
    id = "mix",
    layout = Layout.LIST,
    kicker = "Your mix",
    title = if (k.movie >= k.series + k.anime) "Mostly films" else if (k.anime > k.series) "Anime led the way" else "Series all the way",
    rows = mix,
    chips = extras,
  )
  cards["rhythm"] = rhythmCard(s, "watch")
  cards["persona"] = Card(id = "persona", layout = Layout.PERSONA, kicker = "Your watcher type", title = "This was you", persona = s.persona.toPersona())

  val order = when (s.range.period) {
    Period.WEEK -> listOf("minutes", "title", "titles")
    Period.MONTH -> listOf("minutes", "title", "titles", "genres", "persona")
    Period.YEAR, Period.ALL -> listOf("minutes", "title", "titles", "genres", "binge", "mix", "rhythm", "persona")
  }
  return order.mapNotNull { cards[it] } + summary(s, titleRows)
}

/** The cards for stats already worked out. */
fun buildStoryOf(stats: Stats, zone: ZoneId = ZoneId.systemDefault()): Story {
  val cards = if (stats.quiet) {
    val what = if (stats.range.period == Period.ALL) "Nothing yet" else "This " + noun(stats.range.period) + " was quiet"
    listOf(
      Card(
        id = "quiet",
        layout = Layout.QUIET,
        kicker = stats.range.label,
        title = what,
        sub = if (stats.side == Side.MUSIC) {
          "No music played. Your next Wrapped fills in as you listen."
        } else {
          "Nothing watched. Your next Wrap fills in as you watch."
        },
      ),
    )
  } else {
    when (stats) {
      is MusicStats -> musicCards(stats, zone)
      is WatchStats -> watchCards(stats)
    }
  }
  return Story(stats.side, stats.range, cards)
}

/**
 * Works the stats out of [events] (the events inside [range]) and builds the
 * story. [before] is the events just before the range, only used on the music
 * side to tell what is new. [displayName] is for the UI to put on the cards it
 * draws; desktop's cards don't carry a name, so it isn't used here.
 */
@Suppress("UNUSED_PARAMETER")
fun buildStory(
  side: Side,
  range: Range,
  events: List<WrappedEvent>,
  displayName: String? = null,
  before: List<WrappedEvent> = emptyList(),
  zone: ZoneId = ZoneId.systemDefault(),
): Story = buildStoryOf(statsOf(side, range, events, before, zone), zone)

// ---- Readiness (ready.ts) ----

/** The periods that get a "ready" notice; all time never does. */
val READY_PERIODS: List<Period> = listOf(Period.WEEK, Period.MONTH, Period.YEAR)

/** How often the UI should check, in ms. */
const val READY_CHECK_EVERY_MS: Long = 3 * 60 * 60_000L

/** A Wrapped of a finished period settles this long after it ends, then it is kept as it was. */
const val STORY_SETTLE_MS: Long = 2 * 86_400_000L

/** "weekly", "monthly" or "yearly". */
fun readyName(period: Period): String = when (period) {
  Period.WEEK -> "weekly"
  Period.MONTH -> "monthly"
  Period.YEAR -> "yearly"
  Period.ALL -> "all-time"
}

/** The key the UI stores the last notified range under, per period. */
fun readyMetaKey(period: Period): String = "notified:" + period.name.lowercase()

/**
 * What a check found for one period. [range] is the newest one out. [changed]
 * means it differs from [seenKey], so the UI should store range.id. [notify]
 * means to also look for events and send a notice: false on the very first
 * run (seenKey null), so a new install isn't greeted with a pile of notices.
 */
class ReadyCheck(val period: Period, val range: Range, val changed: Boolean, val notify: Boolean)

fun readyCheck(period: Period, seenKey: String?, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): ReadyCheck {
  val r = latest(period, now, zone)
  val changed = seenKey != r.id
  return ReadyCheck(period, r, changed, changed && seenKey != null)
}

/** The notice title, once the UI knows which sides have events in the range. Null when neither does. */
fun readyTitle(period: Period, hasMusic: Boolean, hasWatch: Boolean): String? {
  if (!hasMusic && !hasWatch) return null
  val what = if (hasMusic && hasWatch) "Wrapped and That's a Wrap are" else if (hasMusic) "Wrapped is" else "That's a Wrap is"
  return "Your " + readyName(period) + " " + what + " ready"
}

fun readyBody(range: Range): String = range.label + ". Open Velmora to see it."

/** True once the story of a finished range can be saved and reused as it was. */
fun isSettled(range: Range, now: Long = System.currentTimeMillis()): Boolean =
  !isLive(range, now) && range.end + STORY_SETTLE_MS < now
