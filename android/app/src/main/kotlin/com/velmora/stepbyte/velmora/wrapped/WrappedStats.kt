// SPDX-License-Identifier: GPL-3.0-or-later
// The numbers behind Wrapped (music) and That's a Wrap (watching). A straight
// port of app/src/lib/wrapped/stats.ts: same ranges, same ranking rules, same
// personas. Everything here is pure Kotlin (no Android imports) so it can be
// unit tested on the JVM.
//
// Periods are local calendar ranges. Weekly shows last Monday-to-Sunday and
// appears on Monday; monthly shows last month and appears on the 1st; yearly
// appears in December and covers the whole year (it keeps filling in until
// New Year); all time is always there.

package com.velmora.stepbyte.velmora.wrapped

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/** Plays or sittings further apart than this belong to different sessions. */
private const val SESSION_GAP_MS = 30 * 60_000L

private val SHORT_DATE: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

private val MONTH_NAMES = listOf(
  "January", "February", "March", "April", "May", "June",
  "July", "August", "September", "October", "November", "December",
)

// ---- Ranges ----

private fun startOf(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

private fun mondayOf(day: LocalDate): LocalDate = day.minusDays((day.dayOfWeek.value - 1).toLong())

/** The week (Monday to Sunday) that contains [day]. id looks like "week:2026-11-23". */
fun weekRange(day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Range {
  val from = mondayOf(day)
  val to = from.plusDays(7)
  return Range(
    period = Period.WEEK,
    start = startOf(from, zone),
    end = startOf(to, zone),
    label = SHORT_DATE.format(from) + " – " + SHORT_DATE.format(to.minusDays(1)),
    id = "week:$from",
  )
}

/** [month] is 1 to 12 (desktop counts from 0). id looks like "month:2026-11". */
fun monthRange(year: Int, month: Int, zone: ZoneId = ZoneId.systemDefault()): Range {
  val from = LocalDate.of(year, month, 1)
  val to = from.plusMonths(1)
  return Range(
    period = Period.MONTH,
    start = startOf(from, zone),
    end = startOf(to, zone),
    label = MONTH_NAMES[month - 1] + " " + year,
    id = "month:" + year + "-" + month.toString().padStart(2, '0'),
  )
}

/** id looks like "year:2026". */
fun yearRange(year: Int, zone: ZoneId = ZoneId.systemDefault()): Range {
  return Range(
    period = Period.YEAR,
    start = startOf(LocalDate.of(year, 1, 1), zone),
    end = startOf(LocalDate.of(year + 1, 1, 1), zone),
    label = year.toString(),
    id = "year:$year",
  )
}

/** From the first thing in the log (or now) to now. */
fun allRange(first: Long?, now: Long = System.currentTimeMillis()): Range =
  Range(Period.ALL, first ?: now, now + 1, "All time", "all")

/**
 * The newest Wrapped of a period that has appeared by [now]: the last
 * finished week, the last finished month, and the year (the current one in
 * December, otherwise last year).
 */
fun latest(period: Period, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Range {
  val today = dateOf(now, zone)
  return when (period) {
    Period.WEEK -> weekRange(mondayOf(today).minusDays(7), zone)
    Period.MONTH -> {
      val last = today.withDayOfMonth(1).minusMonths(1)
      monthRange(last.year, last.monthValue, zone)
    }
    Period.YEAR -> yearRange(if (today.monthValue == 12) today.year else today.year - 1, zone)
    Period.ALL -> allRange(null, now)
  }
}

/** The Wrapped of the same period that came out just before [r]. */
fun previous(r: Range, zone: ZoneId = ZoneId.systemDefault()): Range? {
  val from = dateOf(r.start, zone)
  return when (r.period) {
    Period.WEEK -> weekRange(from.minusDays(7), zone)
    Period.MONTH -> {
      val last = from.withDayOfMonth(1).minusMonths(1)
      monthRange(last.year, last.monthValue, zone)
    }
    Period.YEAR -> yearRange(from.year - 1, zone)
    Period.ALL -> null
  }
}

/** The range for [period]; [first] is the log's first event (for all time). */
fun rangeOf(first: Long?, period: Period, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Range =
  if (period == Period.ALL) allRange(first, now) else latest(period, now, zone)

/** Still filling in: this year in December, and all time. */
fun isLive(range: Range, now: Long = System.currentTimeMillis()): Boolean = when (range.period) {
  Period.ALL -> true
  Period.YEAR -> now < range.end
  else -> false
}

// ---- Shared shapes ----

class Ranked<T>(val item: T, val secs: Long, val count: Int)

class Rhythm(
  /** Seconds per hour of the day (0 to 23). */
  val hours: List<Long>,
  /** Seconds per weekday, Monday first. */
  val weekdays: List<Long>,
  val busiestHour: Int?,
  val busiestDay: BusiestDay?,
  val daysActive: Int,
  /** Longest run of days in a row with something played. */
  val streak: Int,
)

/** date is "2026-11-24". */
class BusiestDay(val date: String, val secs: Long)

class Session(val at: Long, val end: Long, val secs: Long, val count: Int)

/** Same as desktop's Persona; WrappedModel's Persona (no id) is what cards carry. */
class StatsPersona(val id: String, val name: String, val line: String) {
  fun toPersona(): Persona = Persona(name, line)
}

// ---- Music ----

class SongArtist(val id: String?, val name: String)

class Song(
  val id: String,
  val title: String,
  val artists: List<SongArtist>,
  val album: String?,
  val albumId: String?,
  val duration: Double?,
  val explicit: Boolean,
  val thumb: String?,
)

class Artist(val id: String?, val name: String, var thumb: String?)

class Album(val id: String?, val name: String, val artist: String, val thumb: String?)

/** Most plays of one song in one day. */
class OnRepeat(val song: Song, val plays: Int, val date: String)

sealed interface Stats {
  val side: Side
  val range: Range
  val quiet: Boolean
  val secs: Long
  val rhythm: Rhythm
  val persona: StatsPersona
}

class MusicStats(
  override val range: Range,
  override val quiet: Boolean,
  override val secs: Long,
  val plays: Int,
  val songs: Int,
  val artists: Int,
  val topSongs: List<Ranked<Song>>,
  val topArtists: List<Ranked<Artist>>,
  val topAlbums: List<Ranked<Album>>,
  val onRepeat: OnRepeat?,
  val longestSession: Session?,
  /** Songs and artists heard for the first time in this period. */
  val newSongs: Int,
  val newArtists: List<Ranked<Artist>>,
  override val rhythm: Rhythm,
  override val persona: StatsPersona,
) : Stats {
  override val side: Side get() = Side.MUSIC
}

// ---- Watching ----

class Title(
  val k: String,
  val name: String,
  /** "movie", "series", "anime", "asian_drama" or something else. */
  val kind: String,
  val year: Int?,
  val poster: String?,
  val backdrop: String?,
  val genres: List<String>,
)

class Kinds(val movie: Long, val series: Long, val anime: Long, val other: Long)

/** The biggest stretch on one show without a long break. */
class Binge(val at: Long, val end: Long, val secs: Long, val count: Int, val title: Title, val episodes: Int)

class WatchStats(
  override val range: Range,
  override val quiet: Boolean,
  override val secs: Long,
  val sittings: Int,
  val titles: Int,
  val episodes: Int,
  val movies: Int,
  val finished: Int,
  val theatre: Int,
  val offline: Int,
  val kinds: Kinds,
  val topTitles: List<Ranked<Title>>,
  val topGenres: List<Ranked<String>>,
  val longestBinge: Binge?,
  override val rhythm: Rhythm,
  override val persona: StatsPersona,
) : Stats {
  override val side: Side get() = Side.WATCH
}

// ---- Helpers ----

private interface Timed {
  val at: Long
  val end: Long
  val secs: Long
}

private class Tally<T>(val item: T, var secs: Long, var count: Int)

private fun <K, T> tally(map: MutableMap<K, Tally<T>>, key: K, item: T, secs: Long) {
  val cur = map[key]
  if (cur != null) {
    cur.secs += secs
    cur.count += 1
  } else {
    map[key] = Tally(item, secs, 1)
  }
}

/** Most seconds first; ties keep the order they first turned up in. */
private fun <T> rank(rows: Collection<Tally<T>>, n: Int): List<Ranked<T>> =
  rows.sortedByDescending { it.secs }.take(n).map { Ranked(it.item, it.secs, it.count) }

private fun rhythmOf(events: List<Timed>, zone: ZoneId): Rhythm {
  val hours = LongArray(24)
  val weekdays = LongArray(7)
  val days = LinkedHashMap<String, Long>()
  for (e in events) {
    val d = Instant.ofEpochMilli(e.at).atZone(zone)
    hours[d.hour] += e.secs
    weekdays[d.dayOfWeek.value - 1] += e.secs
    val key = d.toLocalDate().toString()
    days[key] = (days[key] ?: 0L) + e.secs
  }
  var busiest: BusiestDay? = null
  for ((date, secs) in days) {
    val b = busiest
    if (b == null || secs > b.secs) busiest = BusiestDay(date, secs)
  }
  val top = hours.maxOrNull() ?: 0L
  // Longest run of consecutive days.
  var streak = 0
  var run = 0
  var prev: LocalDate? = null
  for (key in days.keys.sorted()) {
    val day = LocalDate.parse(key)
    val p = prev
    run = if (p != null && ChronoUnit.DAYS.between(p, day) == 1L) run + 1 else 1
    streak = maxOf(streak, run)
    prev = day
  }
  return Rhythm(
    hours = hours.toList(),
    weekdays = weekdays.toList(),
    busiestHour = if (top > 0) hours.indexOf(top) else null,
    busiestDay = busiest,
    daysActive = days.size,
    streak = streak,
  )
}

private class Sess<E>(val at: Long, var end: Long, var secs: Long, var count: Int, val first: E)

/** Group time-ordered events into sessions split by long gaps. */
private fun <E : Timed> sessionsOf(events: List<E>, same: (E, E) -> Boolean = { _, _ -> true }): List<Sess<E>> {
  val out = ArrayList<Sess<E>>()
  var cur: Sess<E>? = null
  var last: E? = null
  for (e in events) {
    val c = cur
    val l = last
    if (c != null && l != null && e.at - l.end <= SESSION_GAP_MS && same(l, e)) {
      c.end = maxOf(c.end, e.end)
      c.secs += e.secs
      c.count += 1
    } else {
      val n = Sess(e.at, e.end, e.secs, 1, e)
      out.add(n)
      cur = n
    }
    last = e
  }
  return out
}

private fun share(part: Double, whole: Double): Double = if (whole > 0) part / whole else 0.0

private fun hoursShare(r: Rhythm, which: List<Int>): Double =
  share(which.sumOf { r.hours[it] }.toDouble(), r.hours.sum().toDouble())

private fun nightShare(r: Rhythm) = hoursShare(r, listOf(22, 23, 0, 1, 2, 3, 4))
private fun morningShare(r: Rhythm) = hoursShare(r, listOf(5, 6, 7, 8, 9))
private fun weekendShare(r: Rhythm) = share((r.weekdays[5] + r.weekdays[6]).toDouble(), r.weekdays.sum().toDouble())

private fun pick(scores: List<Pair<StatsPersona, Double>>, fallback: StatsPersona): StatsPersona {
  val best = scores.sortedByDescending { it.second }.firstOrNull()
  return if (best != null && best.second > 0) best.first else fallback
}

// Read the log's JSON defensively: a missing or oddly typed field is just absent.
private fun JsonObject.str(key: String): String? {
  val p = this[key] as? JsonPrimitive ?: return null
  return if (p.isString) p.content else null
}

private fun JsonObject.num(key: String): Double? {
  val p = this[key] as? JsonPrimitive ?: return null
  return if (p.isString) null else p.doubleOrNull
}

private fun JsonObject.flag(key: String): Boolean {
  val p = this[key] as? JsonPrimitive ?: return false
  return !p.isString && p.booleanOrNull == true
}

// ---- Music stats ----

private class Play(override val at: Long, override val end: Long, override val secs: Long, val song: Song) : Timed

private class Daily(val song: Song, var plays: Int, val date: String)

private fun songOf(d: JsonObject): Song {
  val artists = (d["artists"] as? JsonArray).orEmpty().mapNotNull { a ->
    val o = a as? JsonObject
    val name = o?.str("name")
    if (o == null || name.isNullOrEmpty()) null else SongArtist(o.str("id"), name)
  }
  // Desktop stores the album as text plus an albumId; accept an {id, name} object too.
  val alb = d["album"]
  val albumName = when (alb) {
    is JsonObject -> alb.str("name")
    is JsonPrimitive -> if (alb.isString) alb.content else null
    else -> null
  }?.takeIf { it.isNotEmpty() }
  return Song(
    id = d.str("id") ?: "",
    title = d.str("title") ?: "Unknown",
    artists = artists,
    album = albumName,
    albumId = d.str("albumId") ?: (alb as? JsonObject)?.str("id"),
    duration = d.num("duration"),
    explicit = d.flag("explicit"),
    thumb = d.str("thumb"),
  )
}

private fun artistKey(a: SongArtist): String = a.id ?: a.name.lowercase()

/**
 * [before] is the events just before the range (desktop uses a year), used
 * to tell what is new. Leave it empty if you don't have them.
 */
fun musicStatsOf(
  range: Range,
  events: List<WrappedEvent>,
  before: List<WrappedEvent> = emptyList(),
  zone: ZoneId = ZoneId.systemDefault(),
): MusicStats {
  val plays = events.sortedBy { it.at }
    .map { Play(it.at, it.end, it.secs, songOf(it.data)) }
    .filter { it.song.id.isNotEmpty() }
  val songs = LinkedHashMap<String, Tally<Song>>()
  val artists = LinkedHashMap<String, Tally<Artist>>()
  val albums = LinkedHashMap<String, Tally<Album>>()
  val daily = LinkedHashMap<String, Daily>()
  for (p in plays) {
    tally(songs, p.song.id, p.song, p.secs)
    for (a in p.song.artists.take(2)) tally(artists, artistKey(a), Artist(a.id, a.name, null), p.secs)
    val albumName = p.song.album
    if (albumName != null) {
      val album = Album(p.song.albumId, albumName, p.song.artists.firstOrNull()?.name ?: "", p.song.thumb)
      tally(albums, p.song.albumId ?: albumName, album, p.secs)
    }
    val date = dateOf(p.at, zone).toString()
    val k = date + "|" + p.song.id
    val d = daily[k]
    if (d != null) d.plays += 1 else daily[k] = Daily(p.song, 1, date)
  }
  // Each artist's picture is the cover of their most played song.
  val topSongs = rank(songs.values, 50)
  for (a in artists.values) {
    val mine = a.item.id ?: a.item.name.lowercase()
    a.item.thumb = topSongs.firstOrNull { s -> s.item.artists.any { x -> artistKey(x) == mine } }?.item?.thumb
  }

  var onRepeat: OnRepeat? = null
  for (d in daily.values) {
    val cur = onRepeat
    if (d.plays >= 3 && (cur == null || d.plays > cur.plays)) onRepeat = OnRepeat(d.song, d.plays, d.date)
  }

  val heardBefore = before.map { it.data.str("id") ?: "" }.toSet()
  val artistsBefore = before.flatMap { e ->
    (e.data["artists"] as? JsonArray).orEmpty().mapNotNull { a ->
      val o = a as? JsonObject
      o?.str("id") ?: o?.str("name")?.lowercase()
    }
  }.toSet()
  val fresh = range.period != Period.ALL
  val newSongs = if (fresh) songs.keys.count { it !in heardBefore } else 0
  val newArtists = if (fresh) rank(artists.filterKeys { it !in artistsBefore }.values, 5) else emptyList()

  val secs = plays.sumOf { it.secs }
  val rhythm = rhythmOf(plays, zone)
  val longest = sessionsOf(plays).sortedByDescending { it.secs }.firstOrNull()
  val top = rank(artists.values, 10)
  val loyal = share((top.firstOrNull()?.secs ?: 0L).toDouble(), secs.toDouble())

  val repeated = onRepeat
  val persona = pick(
    listOf(
      StatsPersona("loyalist", "The Loyalist", (top.firstOrNull()?.item?.name ?: "One artist") + " had your ear more than anyone.") to
        (if (loyal > 0.3) loyal else 0.0),
      StatsPersona("explorer", "The Explorer", "New artists kept turning up in your queue.") to
        (if (fresh && artists.size >= 5) minOf(1.0, share(newArtists.size * 3.0, artists.size.toDouble())) else 0.0),
      StatsPersona("owl", "The Night Owl", "Your music came alive after dark.") to
        (if (nightShare(rhythm) > 0.35) nightShare(rhythm) else 0.0),
      StatsPersona("early", "The Early Riser", "You started your days with a soundtrack.") to
        (if (morningShare(rhythm) > 0.3) morningShare(rhythm) else 0.0),
      StatsPersona("repeat", "The Repeater", "When you love a song, you really love it.") to
        (if (repeated != null) minOf(1.0, repeated.plays / 10.0) else 0.0),
      StatsPersona("marathon", "The Marathoner", "You don't do short listening sessions.") to
        (if (longest != null && longest.secs > 3 * 3600) minOf(1.0, longest.secs / (6.0 * 3600)) else 0.0),
    ),
    StatsPersona("eclectic", "The Eclectic", "A bit of everything, all the time."),
  )

  return MusicStats(
    range = range,
    quiet = secs == 0L,
    secs = secs,
    plays = plays.size,
    songs = songs.size,
    artists = artists.size,
    topSongs = topSongs.take(10),
    topArtists = top,
    topAlbums = rank(albums.values, 5),
    onRepeat = onRepeat,
    longestSession = longest?.let { Session(it.at, it.end, it.secs, it.count) },
    newSongs = newSongs,
    newArtists = newArtists,
    rhythm = rhythm,
    persona = persona,
  )
}

// ---- Watch stats ----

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
  val done: Boolean,
  override val at: Long,
  override val end: Long,
  override val secs: Long,
) : Timed

private fun sittingOf(e: WrappedEvent): Sitting {
  val d = e.data
  val genres = (d["genres"] as? JsonArray).orEmpty().mapNotNull { g ->
    val p = g as? JsonPrimitive
    if (p != null && p.isString) p.content else null
  }
  return Sitting(
    k = d.str("k") ?: "",
    name = d.str("name") ?: "Unknown",
    kind = d.str("kind") ?: "other",
    year = d.num("year")?.toInt(),
    poster = d.str("poster")?.takeIf { it.isNotEmpty() },
    backdrop = d.str("backdrop")?.takeIf { it.isNotEmpty() },
    genres = genres,
    season = d.num("season")?.toInt(),
    episode = d.num("episode")?.toInt(),
    file = d.flag("file"),
    theatre = d.flag("theatre"),
    done = d.flag("done"),
    at = e.at,
    end = e.end,
    secs = e.secs,
  )
}

private fun titleOf(s: Sitting) = Title(s.k, s.name, s.kind, s.year, s.poster, s.backdrop, s.genres)

fun watchStatsOf(range: Range, events: List<WrappedEvent>, zone: ZoneId = ZoneId.systemDefault()): WatchStats {
  val sittings = events.sortedBy { it.at }.map { sittingOf(it) }
  val titles = LinkedHashMap<String, Tally<Title>>()
  val genres = LinkedHashMap<String, Tally<String>>()
  val episodes = HashSet<String>()
  var movie = 0L
  var series = 0L
  var anime = 0L
  var other = 0L
  var finished = 0
  var theatre = 0
  var offline = 0
  for (s in sittings) {
    tally(titles, s.k, titleOf(s), s.secs)
    for (g in s.genres) tally(genres, g, g, s.secs)
    if (s.episode != null) episodes.add(s.k + "|" + (s.season ?: 0) + "|" + s.episode)
    when (s.kind) {
      "movie" -> movie += s.secs
      "anime" -> anime += s.secs
      "series", "asian_drama" -> series += s.secs
      else -> other += s.secs
    }
    if (s.done) finished += 1
    if (s.theatre) theatre += 1
    if (s.file) offline += 1
  }
  val movies = titles.values.count { it.item.kind == "movie" }

  val secs = sittings.sumOf { it.secs }
  val rhythm = rhythmOf(sittings, zone)
  val binge = sessionsOf(sittings) { a, b -> a.k == b.k }.sortedByDescending { it.secs }.firstOrNull()
  val bingeEpisodes = if (binge == null) 0 else {
    sittings
      .filter { it.k == binge.first.k && it.at >= binge.at && it.end <= binge.end }
      .map { "" + it.season + "|" + it.episode }
      .toSet()
      .size
  }

  val shows = series + anime
  val total = secs.toDouble()
  val persona = pick(
    listOf(
      StatsPersona("binger", "The Binge-Watcher", "One more episode was never just one more.") to
        (if (binge != null && binge.secs > 3 * 3600) minOf(1.0, binge.secs / (6.0 * 3600)) else 0.0),
      StatsPersona("cinephile", "The Cinephile", "Films were your main event.") to
        (if (share(movie.toDouble(), total) > 0.6) share(movie.toDouble(), total) else 0.0),
      StatsPersona("otaku", "The Anime Devotee", "Your watchlist spoke Japanese.") to
        (if (share(anime.toDouble(), total) > 0.5) share(anime.toDouble(), total) else 0.0),
      StatsPersona("owl", "The Night Owl", "Your best viewing happened after midnight.") to
        (if (nightShare(rhythm) > 0.35) nightShare(rhythm) else 0.0),
      StatsPersona("finisher", "The Completionist", "You see things through to the credits.") to
        (if (sittings.size >= 5 && share(finished.toDouble(), sittings.size.toDouble()) > 0.6) share(finished.toDouble(), sittings.size.toDouble()) else 0.0),
      StatsPersona("weekender", "The Weekend Warrior", "Saturdays and Sundays were for the screen.") to
        (if (weekendShare(rhythm) > 0.55) weekendShare(rhythm) else 0.0),
      StatsPersona("regular", "The Regular", "A little every day keeps the backlog away.") to
        (if (rhythm.streak >= 5) minOf(1.0, rhythm.streak / 14.0) else 0.0),
    ),
    if (shows > movie) {
      StatsPersona("serial", "The Series Fan", "You like a story that keeps going.")
    } else {
      StatsPersona("allrounder", "The All-Rounder", "A bit of everything on your screen.")
    },
  )

  return WatchStats(
    range = range,
    quiet = secs == 0L,
    secs = secs,
    sittings = sittings.size,
    titles = titles.size,
    episodes = episodes.size,
    movies = movies,
    finished = finished,
    theatre = theatre,
    offline = offline,
    kinds = Kinds(movie, series, anime, other),
    topTitles = rank(titles.values, 10),
    topGenres = rank(genres.values, 5),
    longestBinge = binge?.let { Binge(it.at, it.end, it.secs, it.count, titleOf(it.first), bingeEpisodes) },
    rhythm = rhythm,
    persona = persona,
  )
}

/** Music or watch stats, depending on [side]. */
fun statsOf(
  side: Side,
  range: Range,
  events: List<WrappedEvent>,
  before: List<WrappedEvent> = emptyList(),
  zone: ZoneId = ZoneId.systemDefault(),
): Stats =
  if (side == Side.MUSIC) musicStatsOf(range, events, before, zone) else watchStatsOf(range, events, zone)
