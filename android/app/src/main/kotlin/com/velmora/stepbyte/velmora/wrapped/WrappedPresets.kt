// SPDX-License-Identifier: GPL-3.0-or-later
// Wrapped's designs, ported from app/src/lib/wrapped/presets.ts. A preset is a
// whole look: one of the three backgrounds with its settings, how the
// background shifts from card to card, the typefaces, the palette and the
// character of the layout. Each Wrapped gets one at random the first time it
// opens; you can change it, and the choice is remembered for that Wrapped
// (the caller stores it, nothing here touches storage). Pure Kotlin.
//
// Props use exactly the option names of desktop's engines
// (app/src/reimagined/kit/gl): colors are "#rrggbb" strings (or a List of
// them under "colors"), numbers are Double, flags are Boolean, the rest are
// strings.
//
// Colors on the preset itself (ink, sub, accent, panel) are Long ARGB, like
// 0xFFRRGGBB, so Compose can use them with Color(value).

package com.velmora.stepbyte.velmora.wrapped

import kotlin.math.roundToInt
import kotlin.random.Random

/** bold: big grotesque type, left aligned. editorial: serif, centred, airy. terminal: mono, framed. */
const val STYLE_BOLD = "bold"
const val STYLE_EDITORIAL = "editorial"
const val STYLE_TERMINAL = "terminal"

/**
 * Typeface keys: "brico" (Bricolage Grotesque), "serif" (Instrument Serif),
 * "geist" (Geist) and "mono" (Geist Mono). tracking is in em, like desktop.
 */
data class PresetFont(
  val display: String,
  val body: String,
  val mono: String,
  val weight: Int,
  val italic: Boolean,
  val upper: Boolean,
  val tracking: Float,
)

data class Preset(
  val id: String,
  val name: String,
  val blurb: String,
  val bg: BgKind,
  /** Engine options for the background. */
  val props: Map<String, Any>,
  /** Per-card changes to the background, so each card feels different. */
  val vary: (Int) -> Map<String, Any>,
  val style: String,
  val font: PresetFont,
  /** Text, quieter text, the highlight and the glass behind panels (Long ARGB). */
  val ink: Long,
  val sub: Long,
  val accent: Long,
  val panel: Long,
  /** How hard to darken the background behind text (0 to 1). */
  val scrim: Float,
  /** For the picker's swatch, "#rrggbb". */
  val swatch: List<String>,
)

/** "#rrggbb" as opaque ARGB. */
private fun hex(s: String): Long = 0xFF000000L or s.removePrefix("#").toLong(16)

/** Desktop's rgb(r g b / pct%) as ARGB. */
private fun rgba(r: Int, g: Int, b: Int, pct: Int): Long {
  val a = (pct * 255 / 100.0).roundToInt().toLong()
  return (a shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
}

private val SOURCES = listOf("bottom", "left", "top", "right", "center")

/** Item i of a list, wrapping round, like desktop's i % 3 picks. */
private fun <T> cycle(items: List<T>, i: Int): T = items[i % items.size]

val PRESETS: List<Preset> = listOf(
  Preset(
    id = "ember",
    name = "Ember",
    blurb = "Heat rising off a summer road",
    bg = BgKind.HEATWAVE,
    props = mapOf(
      "colors" to listOf("#1c0826", "#7a1f5c", "#ff5a3c", "#ffb347", "#fff1c1"),
      "spread" to 1.5, "heat" to 1.15, "fill" to 0.35, "haze" to 0.4, "shimmer" to 0.7,
      "grain" to 0.2, "speed" to 0.9, "mouseInteraction" to false, "clickWave" to false,
    ),
    vary = { i -> mapOf("source" to SOURCES[i % 4], "tilt" to (((i * 23) % 50) - 25).toDouble()) },
    style = STYLE_BOLD,
    font = PresetFont("brico", "geist", "mono", 800, false, false, -0.045f),
    ink = hex("#fff8ef"),
    sub = rgba(255, 236, 220, 74),
    accent = hex("#ffb347"),
    panel = rgba(28, 8, 20, 46),
    scrim = 0.45f,
    swatch = listOf("#1c0826", "#7a1f5c", "#ff5a3c", "#ffb347"),
  ),
  Preset(
    id = "solstice",
    name = "Solstice",
    blurb = "Long light on the shortest night",
    bg = BgKind.HEATWAVE,
    props = mapOf(
      "colors" to listOf("#07142b", "#2b47b8", "#8eb2ea", "#f2d48c", "#fff8e7"),
      "spread" to 2.2, "stretch" to 1.4, "heat" to 0.95, "fill" to 0.2, "haze" to 0.5, "shimmer" to 0.4,
      "grain" to 0.14, "speed" to 0.6, "mouseInteraction" to false, "clickWave" to false,
    ),
    vary = { i -> mapOf("source" to (if (i % 2 == 1) "top" else "bottom"), "spacing" to 0.8 + (i % 3) * 0.25) },
    style = STYLE_EDITORIAL,
    font = PresetFont("serif", "geist", "mono", 400, true, false, -0.02f),
    ink = hex("#fbf6ea"),
    sub = rgba(236, 238, 255, 72),
    accent = hex("#f2d48c"),
    panel = rgba(6, 14, 40, 46),
    scrim = 0.4f,
    swatch = listOf("#07142b", "#2b47b8", "#8eb2ea", "#f2d48c"),
  ),
  Preset(
    id = "mirage",
    name = "Mirage",
    blurb = "A cool shimmer from the centre out",
    bg = BgKind.HEATWAVE,
    props = mapOf(
      "colors" to listOf("#03131a", "#0e5e6f", "#3fd0c9", "#c6ffdd", "#fbffe2"),
      "source" to "center", "spread" to 3.0, "sharpness" to 0.8, "heat" to 1.0, "fill" to 0.25, "haze" to 0.3,
      "shimmer" to 1.0, "grain" to 0.22, "speed" to 0.7, "mouseInteraction" to false, "clickWave" to false,
    ),
    vary = { i -> mapOf("tilt" to (((i * 41) % 360) - 180).toDouble(), "spacing" to 0.9 + (i % 4) * 0.2) },
    style = STYLE_BOLD,
    font = PresetFont("geist", "geist", "mono", 760, false, true, -0.03f),
    ink = hex("#effffb"),
    sub = rgba(210, 255, 245, 70),
    accent = hex("#7cf2e6"),
    panel = rgba(2, 20, 26, 48),
    scrim = 0.5f,
    swatch = listOf("#03131a", "#0e5e6f", "#3fd0c9", "#c6ffdd"),
  ),
  Preset(
    id = "terminal",
    name = "Terminal",
    blurb = "Green glyphs on a dark horizon",
    bg = BgKind.ASCII,
    props = mapOf(
      "colors" to listOf("#04140a", "#00c46a", "#9dffcf", "#e8fff3"),
      "shape" to "horizon", "characters" to " .:-=+*#%@", "cellSize" to 16.0, "density" to 0.85, "glow" to 0.5,
      "flicker" to 0.35, "grain" to 0.1, "mouseInteraction" to false, "clickEffect" to "none",
    ),
    vary = { i -> mapOf("variation" to (i * 3).toDouble(), "shape" to (if (i % 3 == 2) "rise" else "horizon")) },
    style = STYLE_TERMINAL,
    font = PresetFont("mono", "mono", "mono", 700, false, true, -0.02f),
    ink = hex("#e8fff3"),
    sub = rgba(170, 255, 210, 72),
    accent = hex("#3dff9a"),
    panel = rgba(2, 14, 6, 62),
    scrim = 0.55f,
    swatch = listOf("#04140a", "#00c46a", "#9dffcf", "#3dff9a"),
  ),
  Preset(
    id = "eclipse",
    name = "Eclipse",
    blurb = "A corona of type around the dark",
    bg = BgKind.ASCII,
    props = mapOf(
      "colors" to listOf("#ff6a00", "#ffd0a1", "#fff3e0"),
      "shape" to "eclipse", "characters" to " ·•○◎●", "cellSize" to 20.0, "density" to 0.75,
      "glow" to 0.7, "softness" to 0.7, "flicker" to 0.2, "grain" to 0.08,
      "mouseInteraction" to false, "clickEffect" to "none",
    ),
    vary = { i -> mapOf("variation" to (i * 5).toDouble(), "scale" to 0.85 + (i % 3) * 0.2) },
    style = STYLE_EDITORIAL,
    font = PresetFont("serif", "geist", "mono", 400, false, false, -0.02f),
    ink = hex("#fff6ec"),
    sub = rgba(255, 226, 200, 72),
    accent = hex("#ffb37a"),
    panel = rgba(20, 8, 0, 50),
    scrim = 0.35f,
    swatch = listOf("#0b0602", "#ff6a00", "#ffd0a1", "#fff3e0"),
  ),
  Preset(
    id = "blueprint",
    name = "Blueprint",
    blurb = "Plotted in blue, printed in light",
    bg = BgKind.ASCII,
    props = mapOf(
      "colors" to listOf("#1e3fd8", "#f6f8ff", "#a5d8ff", "#38bdf8"),
      "shape" to "rise", "cellSize" to 18.0, "density" to 0.8, "glow" to 0.3, "flicker" to 0.15, "grain" to 0.08,
      "mouseInteraction" to false, "clickEffect" to "none",
    ),
    vary = { i -> mapOf("variation" to (i * 2).toDouble(), "shape" to cycle(listOf("rise", "pinch", "horizon"), i)) },
    style = STYLE_BOLD,
    font = PresetFont("brico", "geist", "mono", 780, false, true, -0.035f),
    ink = hex("#f6f8ff"),
    sub = rgba(205, 225, 255, 74),
    accent = hex("#7cc8ff"),
    panel = rgba(4, 10, 40, 50),
    scrim = 0.5f,
    swatch = listOf("#060a24", "#1e3fd8", "#a5d8ff", "#38bdf8"),
  ),
  Preset(
    id = "velvet",
    name = "Velvet",
    blurb = "Folds of plum and rose",
    bg = BgKind.SILK,
    props = mapOf(
      "color" to "#5b2a86", "sheenColor" to "#ffd1f0", "speed" to 3.5, "scale" to 1.1, "depth" to 0.7, "glow" to 0.5,
      "sheen" to 0.8, "noiseIntensity" to 1.1, "mouseInteraction" to false, "clickRipple" to false,
    ),
    vary = { i -> mapOf("rotation" to (i * 0.55) % 3.14, "variation" to i.toDouble()) },
    style = STYLE_EDITORIAL,
    font = PresetFont("serif", "geist", "mono", 400, true, false, -0.025f),
    ink = hex("#fff4fb"),
    sub = rgba(255, 220, 244, 72),
    accent = hex("#ffb8e6"),
    panel = rgba(30, 8, 40, 44),
    scrim = 0.4f,
    swatch = listOf("#24102f", "#5b2a86", "#c77dff", "#ffd1f0"),
  ),
  Preset(
    id = "chrome",
    name = "Chrome",
    blurb = "Liquid metal under studio light",
    bg = BgKind.SILK,
    props = mapOf(
      "color" to "#7d838f", "sheenColor" to "#ffffff", "speed" to 4.0, "scale" to 0.9, "depth" to 0.85, "glow" to 0.35,
      "sheen" to 1.0, "noiseIntensity" to 0.8, "mouseInteraction" to false, "clickRipple" to false,
    ),
    vary = { i -> mapOf("rotation" to 0.4 + (i * 0.37) % 2.4, "variation" to (i * 2).toDouble()) },
    style = STYLE_BOLD,
    font = PresetFont("geist", "geist", "mono", 720, false, false, -0.055f),
    ink = hex("#ffffff"),
    sub = rgba(235, 240, 250, 76),
    accent = hex("#dfe8ff"),
    panel = rgba(10, 12, 18, 50),
    scrim = 0.55f,
    swatch = listOf("#15171c", "#4a4f59", "#a7adb8", "#ffffff"),
  ),
  Preset(
    id = "noir",
    name = "Noir",
    blurb = "Black silk with a thread of gold",
    bg = BgKind.SILK,
    props = mapOf(
      "color" to "#22222a", "sheenColor" to "#d8b26e", "speed" to 2.5, "scale" to 1.3, "depth" to 0.9, "glow" to 0.6,
      "sheen" to 0.9, "noiseIntensity" to 1.6, "mouseInteraction" to false, "clickRipple" to false,
    ),
    vary = { i -> mapOf("rotation" to 2.2 - (i * 0.41) % 2, "variation" to (i * 3).toDouble()) },
    style = STYLE_TERMINAL,
    font = PresetFont("brico", "geist", "mono", 700, false, true, -0.02f),
    ink = hex("#f6efe2"),
    sub = rgba(230, 218, 196, 70),
    accent = hex("#d8b26e"),
    panel = rgba(8, 8, 10, 56),
    scrim = 0.3f,
    swatch = listOf("#0a0a0d", "#22222a", "#8a7444", "#d8b26e"),
  ),
)

/** The preset with this id, or null. */
fun presetById(id: String?): Preset? = PRESETS.firstOrNull { it.id == id }

/** Where the UI stores the chosen preset id for one Wrapped, like desktop's meta key. */
fun presetMetaKey(side: Side, rangeId: String): String = "preset:" + side.kind + ":" + rangeId

/**
 * The preset this Wrapped uses: [savedId] if it names a preset, otherwise a
 * new random one. A random pick is passed to [save] so the caller can keep it;
 * the same Wrapped then opens with the same look every time.
 */
fun presetFor(savedId: String?, random: Random = Random.Default, save: (String) -> Unit = {}): Preset {
  presetById(savedId)?.let { return it }
  val p = PRESETS[random.nextInt(PRESETS.size)]
  save(p.id)
  return p
}

/** The user picked [p] for this Wrapped: tell the caller what to store. */
fun choosePreset(p: Preset, save: (String) -> Unit) = save(p.id)

/** The background's options for card [i]: the preset's props with this card's changes on top. */
fun bgProps(p: Preset, i: Int): Map<String, Any> = p.props + p.vary(i)
