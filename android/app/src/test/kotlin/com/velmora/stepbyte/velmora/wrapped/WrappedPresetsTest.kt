// SPDX-License-Identifier: GPL-3.0-or-later
package com.velmora.stepbyte.velmora.wrapped

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class WrappedPresetsTest {
  @Test
  fun nineDesignsThreeToEachBackground() {
    assertEquals(9, PRESETS.size)
    assertEquals(9, PRESETS.map { it.id }.toSet().size)
    assertEquals(
      listOf("ember", "solstice", "mirage"),
      PRESETS.filter { it.bg == BgKind.HEATWAVE }.map { it.id },
    )
    assertEquals(
      listOf("terminal", "eclipse", "blueprint"),
      PRESETS.filter { it.bg == BgKind.ASCII }.map { it.id },
    )
    assertEquals(
      listOf("velvet", "chrome", "noir"),
      PRESETS.filter { it.bg == BgKind.SILK }.map { it.id },
    )
  }

  @Test
  fun colorsMatchDesktop() {
    val ember = presetById("ember")!!
    assertEquals(0xFFFFF8EFL, ember.ink)
    assertEquals(0xFFFFB347L, ember.accent)
    // rgb(255 236 220 / 74%) and rgb(28 8 20 / 46%)
    assertEquals(0xBDFFECDCL, ember.sub)
    assertEquals(0x751C0814L, ember.panel)
    assertEquals(4, ember.swatch.size)
  }

  @Test
  fun everyPresetHasPropsAndVariesPerCard() {
    for (p in PRESETS) {
      assertTrue(p.id, p.props.isNotEmpty())
      assertTrue(p.id, p.scrim in 0f..1f)
      for (i in 0..11) {
        val props = bgProps(p, i)
        // Whatever a card changes, the preset's own options are still there.
        assertTrue(p.id, props.keys.containsAll(p.props.keys))
      }
    }
  }

  @Test
  fun engineOptionNames() {
    assertNotNull(presetById("ember")!!.props["colors"])
    assertEquals("center", presetById("mirage")!!.props["source"])
    assertEquals(16.0, presetById("terminal")!!.props["cellSize"])
    assertEquals("#5b2a86", presetById("velvet")!!.props["color"])
    assertEquals(false, presetById("noir")!!.props["mouseInteraction"])
  }

  @Test
  fun backgroundShiftsFromCardToCard() {
    val ember = presetById("ember")!!
    assertEquals("bottom", bgProps(ember, 0)["source"])
    assertEquals("left", bgProps(ember, 1)["source"])
    assertEquals(-25.0, bgProps(ember, 0)["tilt"])
    assertEquals(-2.0, bgProps(ember, 1)["tilt"])
    val blueprint = presetById("blueprint")!!
    assertEquals("pinch", bgProps(blueprint, 1)["shape"])
    assertEquals("horizon", bgProps(presetById("terminal")!!, 0)["shape"])
    assertEquals("rise", bgProps(presetById("terminal")!!, 2)["shape"])
  }

  @Test
  fun aSavedChoiceWinsAndARandomOneIsHandedBack() {
    var saved: String? = null
    val chosen = presetFor("noir") { saved = it }
    assertSame(presetById("noir"), chosen)
    assertEquals(null, saved)

    val random = presetFor(null, Random(7)) { saved = it }
    assertEquals(random.id, saved)
    // The same id opens the same look next time.
    assertSame(random, presetFor(saved))
    // An id nobody knows is treated as no choice.
    assertNotNull(presetFor("gone"))
  }

  @Test
  fun choosingStoresTheId() {
    var saved: String? = null
    choosePreset(presetById("chrome")!!) { saved = it }
    assertEquals("chrome", saved)
    assertEquals("preset:music:month:2026-11", presetMetaKey(Side.MUSIC, "month:2026-11"))
  }
}
