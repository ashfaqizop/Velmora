// SPDX-License-Identifier: GPL-3.0-or-later
package com.velmora.stepbyte.velmora.wrapped

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WrappedStoryTest {
  private val week = latest(Period.WEEK, utc(2026, 12, 6), UTC)
  private val month = monthRange(2026, 11, UTC)
  private val year = yearRange(2026, UTC)

  private fun ids(s: Story) = s.cards.map { it.id }

  @Test
  fun weeklyMusicIsThreeCardsAndASummary() {
    val s = buildStory(Side.MUSIC, week, musicFixture(), null, emptyList(), UTC)
    assertEquals(listOf("minutes", "artist", "song", "summary"), ids(s))
    assertEquals(Layout.SUMMARY, s.cards.last().layout)
    val minutes = s.cards[0]
    assertEquals(19.0, minutes.big!!.value, 0.0)
    assertEquals("minutes", minutes.big!!.unit)
    assertEquals("Ada", s.cards[1].hero!!.name)
  }

  @Test
  fun monthlyMusicIsFiveCardsAndASummary() {
    val s = buildStory(Side.MUSIC, month, musicFixture(), null, emptyList(), UTC)
    assertEquals(listOf("minutes", "artist", "songs", "rhythm", "persona", "summary"), ids(s))
    val bars = s.cards[3].bars!!
    assertEquals(24, bars.values.size)
    assertEquals(24, bars.labels.size)
    assertEquals(10, bars.peak)
    assertEquals("You listen most around 10 AM", s.cards[3].title)
  }

  @Test
  fun yearlyMusicTellsEverythingItHas() {
    val s = buildStory(Side.MUSIC, year, musicFixture(), null, emptyList(), UTC)
    // No repeat card (the repeated song is the top song), no session card (under 30 minutes).
    assertEquals(
      listOf("minutes", "artist", "artists", "song", "songs", "rhythm", "finds", "persona", "summary"),
      ids(s),
    )
    assertTrue(s.cards.size <= 11)
    assertEquals(4, s.cards.last().rows!!.size)
  }

  @Test
  fun allTimeSkipsNewFinds() {
    val s = buildStory(Side.MUSIC, allRange(utc(2026, 1, 1), utc(2026, 12, 6)), musicFixture(), null, emptyList(), UTC)
    assertFalse("finds" in ids(s))
    assertEquals("summary", ids(s).last())
  }

  @Test
  fun weeklyWatchIsMinutesTitleAndSummary() {
    // Only two titles, so the top titles list (needs three) is left out.
    val s = buildStory(Side.WATCH, week, watchFixture(), null, emptyList(), UTC)
    assertEquals(listOf("minutes", "title", "summary"), ids(s))
    assertEquals("Film", s.cards[1].hero!!.name)
    assertEquals("poster", s.cards[1].hero!!.art.shape)
  }

  @Test
  fun monthlyWatchAddsThePersona() {
    val s = buildStory(Side.WATCH, month, watchFixture(), null, emptyList(), UTC)
    assertEquals(listOf("minutes", "title", "persona", "summary"), ids(s))
    assertEquals("The Night Owl", s.cards[2].persona!!.name)
  }

  @Test
  fun yearlyWatchHasTheMixAndRhythm() {
    val s = buildStory(Side.WATCH, year, watchFixture(), null, emptyList(), UTC)
    val got = ids(s)
    assertTrue("mix" in got)
    assertTrue("rhythm" in got)
    assertTrue("binge" in got)
    val mix = s.cards[got.indexOf("mix")]
    assertEquals("Mostly films", mix.title)
    assertEquals(listOf("Films", "Series"), mix.rows!!.map { it.name })
    assertEquals("60%", mix.rows!![0].value)
    assertNotNull(mix.chips)
  }

  @Test
  fun aQuietPeriodIsOneCard() {
    val m = buildStory(Side.MUSIC, week, emptyList(), null, emptyList(), UTC)
    assertEquals(1, m.cards.size)
    assertEquals(Layout.QUIET, m.cards[0].layout)
    assertEquals("This week was quiet", m.cards[0].title)
    assertEquals("No music played. Your next Wrapped fills in as you listen.", m.cards[0].sub)
    val w = buildStory(Side.WATCH, month, emptyList(), null, emptyList(), UTC)
    assertEquals("This month was quiet", w.cards[0].title)
    val all = buildStory(Side.WATCH, allRange(null, utc(2026, 12, 6)), emptyList(), null, emptyList(), UTC)
    assertEquals("Nothing yet", all.cards[0].title)
  }

  @Test
  fun readyCheckStaysQuietOnTheFirstRun() {
    val now = utc(2026, 12, 7, 9)
    val first = readyCheck(Period.WEEK, null, now, UTC)
    assertTrue(first.changed)
    assertFalse(first.notify)
    val again = readyCheck(Period.WEEK, first.range.id, now, UTC)
    assertFalse(again.changed)
    val next = readyCheck(Period.WEEK, "week:2026-11-16", now, UTC)
    assertTrue(next.changed)
    assertTrue(next.notify)
    assertEquals("week:2026-11-30", next.range.id)
  }

  @Test
  fun readyWording() {
    assertNull(readyTitle(Period.WEEK, false, false))
    assertEquals("Your weekly Wrapped is ready", readyTitle(Period.WEEK, true, false))
    assertEquals("Your monthly That's a Wrap is ready", readyTitle(Period.MONTH, false, true))
    assertEquals("Your yearly Wrapped and That's a Wrap are ready", readyTitle(Period.YEAR, true, true))
  }

  @Test
  fun aStorySettlesTwoDaysAfterItEnds() {
    val r = latest(Period.WEEK, utc(2026, 12, 6), UTC)
    assertFalse(isSettled(r, r.end + 86_400_000L))
    assertTrue(isSettled(r, r.end + 2 * 86_400_000L + 1))
    // This year stays open until New Year, all time never settles.
    assertFalse(isSettled(yearRange(2026, UTC), utc(2026, 12, 20)))
    assertFalse(isSettled(allRange(null, utc(2026, 12, 20)), utc(2027, 3, 1)))
    assertTrue(isSettled(yearRange(2026, UTC), utc(2027, 1, 5)))
  }
}
