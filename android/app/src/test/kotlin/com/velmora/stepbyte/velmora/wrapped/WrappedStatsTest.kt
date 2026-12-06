// SPDX-License-Identifier: GPL-3.0-or-later
package com.velmora.stepbyte.velmora.wrapped

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal val UTC: ZoneId = ZoneId.of("UTC")

/** ms for a UTC wall-clock time. */
internal fun utc(y: Int, mo: Int, d: Int, h: Int = 0, mi: Int = 0): Long =
  ZonedDateTime.of(y, mo, d, h, mi, 0, 0, UTC).toInstant().toEpochMilli()

internal fun songEvent(id: String, title: String, artists: List<Pair<String, String>>, at: Long, secs: Long): WrappedEvent =
  WrappedEvent(
    id = "m:$at:$id",
    kind = "music",
    at = at,
    end = at + secs * 1000,
    secs = secs,
    data = buildJsonObject {
      put("id", id)
      put("title", title)
      put(
        "artists",
        JsonArray(artists.map { (aid, name) -> buildJsonObject { put("id", aid); put("name", name) } }),
      )
      put("thumb", "https://img/$id.jpg")
    },
  )

internal fun sittingEvent(
  k: String,
  name: String,
  kind: String,
  at: Long,
  secs: Long,
  season: Int? = null,
  episode: Int? = null,
  done: Boolean = false,
  theatre: Boolean = false,
): WrappedEvent =
  WrappedEvent(
    id = "w:$at:$k",
    kind = "watch",
    at = at,
    end = at + secs * 1000,
    secs = secs,
    data = buildJsonObject {
      put("k", k)
      put("name", name)
      put("kind", kind)
      if (season != null) put("season", season)
      if (episode != null) put("episode", episode)
      if (done) put("done", true)
      if (theatre) put("theatre", true)
    },
  )

/** Six plays on Tuesday 2026-11-24 (inside the week of Nov 23). */
internal fun musicFixture(): List<WrappedEvent> = listOf(
  songEvent("s1", "Alpha", listOf("a1" to "Ada"), utc(2026, 11, 24, 10, 0), 200),
  songEvent("s1", "Alpha", listOf("a1" to "Ada"), utc(2026, 11, 24, 10, 10), 200),
  songEvent("s1", "Alpha", listOf("a1" to "Ada"), utc(2026, 11, 24, 10, 20), 200),
  songEvent("s2", "Beta", listOf("a2" to "Bo"), utc(2026, 11, 24, 10, 30), 180),
  songEvent("s3", "Gamma", listOf("a1" to "Ada", "a3" to "Cy"), utc(2026, 11, 24, 22, 0), 240),
  songEvent("s4", "Delta", listOf("a4" to "Di"), utc(2026, 11, 24, 23, 0), 100),
)

/** Two episodes of a show, then a film that night. */
internal fun watchFixture(): List<WrappedEvent> = listOf(
  sittingEvent("p:1", "Show", "series", utc(2026, 11, 24, 20, 0), 2400, season = 1, episode = 1, done = true),
  sittingEvent("p:1", "Show", "series", utc(2026, 11, 24, 20, 45), 2400, season = 1, episode = 2, done = true),
  sittingEvent("p:2", "Film", "movie", utc(2026, 11, 24, 23, 30), 7200, done = true, theatre = true),
)

class WrappedStatsTest {
  @Test
  fun latestWeekIsTheLastFinishedMondayToSunday() {
    // Sunday 6 December 2026: the week of Nov 30 is still running.
    val r = latest(Period.WEEK, utc(2026, 12, 6, 10), UTC)
    assertEquals("week:2026-11-23", r.id)
    assertEquals(utc(2026, 11, 23), r.start)
    assertEquals(utc(2026, 11, 30), r.end)
    // On the Monday itself the week that just ended shows up.
    assertEquals("week:2026-11-30", latest(Period.WEEK, utc(2026, 12, 7, 0, 1), UTC).id)
  }

  @Test
  fun latestMonthIsTheLastFinishedMonth() {
    val r = latest(Period.MONTH, utc(2026, 12, 6), UTC)
    assertEquals("month:2026-11", r.id)
    assertEquals(utc(2026, 11, 1), r.start)
    assertEquals(utc(2026, 12, 1), r.end)
    assertEquals("November 2026", r.label)
    // January looks back to December of last year.
    assertEquals("month:2026-12", latest(Period.MONTH, utc(2027, 1, 5), UTC).id)
  }

  @Test
  fun latestYearIsThisYearOnlyInDecember() {
    assertEquals("year:2026", latest(Period.YEAR, utc(2026, 12, 6), UTC).id)
    assertEquals("year:2025", latest(Period.YEAR, utc(2026, 11, 30, 23), UTC).id)
    assertEquals("year:2026", latest(Period.YEAR, utc(2027, 1, 5), UTC).id)
  }

  @Test
  fun previousStepsBackOnePeriod() {
    val week = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    assertEquals("week:2026-11-16", previous(week, UTC)?.id)
    val jan = monthRange(2026, 1, UTC)
    assertEquals("month:2025-12", previous(jan, UTC)?.id)
    assertEquals("year:2025", previous(yearRange(2026, UTC), UTC)?.id)
    assertNull(previous(allRange(null, 5L), UTC))
  }

  @Test
  fun weekRangeSnapsToMonday() {
    val r = weekRange(LocalDate.of(2026, 11, 26), UTC) // a Thursday
    assertEquals("week:2026-11-23", r.id)
    assertEquals(7 * 86_400_000L, r.end - r.start)
  }

  @Test
  fun liveMeansThisYearInDecemberAndAllTime() {
    val now = utc(2026, 12, 6)
    assertTrue(isLive(yearRange(2026, UTC), now))
    assertFalse(isLive(yearRange(2025, UTC), now))
    assertTrue(isLive(allRange(null, now), now))
    assertFalse(isLive(latest(Period.WEEK, now, UTC), now))
  }

  @Test
  fun musicStatsRankAndSessions() {
    val r = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    val s = musicStatsOf(r, musicFixture(), emptyList(), UTC)
    assertFalse(s.quiet)
    assertEquals(1120L, s.secs)
    assertEquals(6, s.plays)
    assertEquals(4, s.songs)
    assertEquals(4, s.artists)
    assertEquals("Alpha", s.topSongs[0].item.title)
    assertEquals(3, s.topSongs[0].count)
    assertEquals("Ada", s.topArtists[0].item.name)
    assertEquals(840L, s.topArtists[0].secs)
    // Ada's picture is the cover of her most played song.
    assertEquals("https://img/s1.jpg", s.topArtists[0].item.thumb)
    val rep = s.onRepeat
    assertNotNull(rep)
    assertEquals(3, rep!!.plays)
    assertEquals("2026-11-24", rep.date)
    // Four plays within half an hour of each other make one session.
    assertEquals(4, s.longestSession!!.count)
    assertEquals(780L, s.longestSession!!.secs)
    assertEquals(4, s.newSongs)
    assertEquals(4, s.newArtists.size)
  }

  @Test
  fun musicRhythm() {
    val r = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    val rh = musicStatsOf(r, musicFixture(), emptyList(), UTC).rhythm
    assertEquals(10, rh.busiestHour)
    assertEquals(780L, rh.hours[10])
    assertEquals(1L, rh.daysActive.toLong())
    assertEquals(1, rh.streak)
    assertEquals("2026-11-24", rh.busiestDay!!.date)
    // Tuesday is the second day, Monday first.
    assertEquals(1120L, rh.weekdays[1])
  }

  @Test
  fun musicPersonaAndWhatIsNew() {
    val r = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    val before = listOf(songEvent("s2", "Beta", listOf("a2" to "Bo"), utc(2026, 11, 10), 100))
    val s = musicStatsOf(r, musicFixture(), before, UTC)
    assertEquals("loyalist", s.persona.id)
    assertEquals(3, s.newSongs)
    assertEquals(3, s.newArtists.size)
    assertTrue(s.newArtists.none { it.item.name == "Bo" })
  }

  @Test
  fun streakCountsDaysInARow() {
    val r = yearRange(2026, UTC)
    val events = (1..3).map { d -> songEvent("s$d", "T$d", listOf("a" to "A"), utc(2026, 5, d, 9), 100) } +
      songEvent("s9", "T9", listOf("a" to "A"), utc(2026, 5, 10, 9), 100)
    assertEquals(3, musicStatsOf(r, events, emptyList(), UTC).rhythm.streak)
  }

  @Test
  fun watchStatsCountTitlesEpisodesAndFinishes() {
    val r = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    val s = watchStatsOf(r, watchFixture(), UTC)
    assertEquals(12000L, s.secs)
    assertEquals(3, s.sittings)
    assertEquals(2, s.titles)
    assertEquals(2, s.episodes)
    assertEquals(1, s.movies)
    assertEquals(3, s.finished)
    assertEquals(1, s.theatre)
    assertEquals(0, s.offline)
    assertEquals(4800L, s.kinds.series)
    assertEquals(7200L, s.kinds.movie)
    assertEquals("Film", s.topTitles[0].item.name)
    assertEquals("Film", s.longestBinge!!.title.name)
    assertEquals("owl", s.persona.id)
  }

  @Test
  fun bingeKeepsOneShowTogether() {
    val r = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    val events = listOf(
      sittingEvent("p:1", "Show", "series", utc(2026, 11, 24, 14, 0), 3000, season = 1, episode = 1),
      sittingEvent("p:1", "Show", "series", utc(2026, 11, 24, 15, 0), 3000, season = 1, episode = 2),
    )
    val b = watchStatsOf(r, events, UTC).longestBinge!!
    assertEquals(6000L, b.secs)
    assertEquals(2, b.count)
    assertEquals(2, b.episodes)
  }

  @Test
  fun noEventsIsQuiet() {
    val r = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    assertTrue(musicStatsOf(r, emptyList(), emptyList(), UTC).quiet)
    assertTrue(watchStatsOf(r, emptyList(), UTC).quiet)
    assertNull(watchStatsOf(r, emptyList(), UTC).longestBinge)
  }

  @Test
  fun oddDataDoesNotCrash() {
    val r = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    val junk = WrappedEvent("m:1:x", "music", utc(2026, 11, 24), utc(2026, 11, 24), 60, JsonObject(mapOf("id" to JsonPrimitive(5), "artists" to JsonPrimitive("no"))))
    val s = musicStatsOf(r, listOf(junk), emptyList(), UTC)
    // A number is not a string id, so the play is skipped.
    assertTrue(s.quiet)
  }
}
