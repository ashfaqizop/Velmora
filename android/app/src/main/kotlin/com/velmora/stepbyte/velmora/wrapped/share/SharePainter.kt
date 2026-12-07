// SPDX-License-Identifier: GPL-3.0-or-later
// Draws one Wrapped card as an image with android.graphics.Canvas. A port of
// desktop's app/src/lib/wrapped/share.ts (renderShare): the background comes
// from the card's own GL engine, everything else is drawn here in the preset's
// type and colours. Every line is measured, and long titles shrink or end in an
// ellipsis, so nothing runs off the card or over the footer.

package com.velmora.stepbyte.velmora.wrapped.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.velmora.stepbyte.R
import com.velmora.stepbyte.velmora.wrapped.Art
import com.velmora.stepbyte.velmora.wrapped.Bars
import com.velmora.stepbyte.velmora.wrapped.Card
import com.velmora.stepbyte.velmora.wrapped.Chip
import com.velmora.stepbyte.velmora.wrapped.Layout
import com.velmora.stepbyte.velmora.wrapped.Preset
import com.velmora.stepbyte.velmora.wrapped.STYLE_EDITORIAL
import com.velmora.stepbyte.velmora.wrapped.STYLE_TERMINAL
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import com.velmora.stepbyte.velmora.wrapped.Row as WrappedRow

private enum class Kind { DISPLAY, BODY, MONO }

private class Block(val h: Float, val draw: (Float) -> Unit)

/** Typefaces for a preset, loaded from res/font by name so a missing file only means a fallback face. */
private class Faces(context: Context, preset: Preset) {
  private val f = preset.font

  private fun load(context: Context, key: String, italic: Boolean): Typeface {
    val name =
      when (key) {
        "brico" -> "bricolage_grotesque"
        "serif" -> if (italic) "instrument_serif_italic" else "instrument_serif"
        "geist" -> "geist"
        "mono" -> "geist_mono"
        else -> null
      }
    val fallback =
      when (key) {
        "serif" -> Typeface.SERIF
        "mono" -> Typeface.MONOSPACE
        else -> Typeface.SANS_SERIF
      }
    val id = if (name == null) 0 else context.resources.getIdentifier(name, "font", context.packageName)
    if (id == 0) return fallback
    return runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback
  }

  val display: Typeface = load(context, f.display, f.italic)
  val body: Typeface = load(context, f.body, false)
  val mono: Typeface = load(context, f.mono, false)
  val variable: Set<Kind> =
    buildSet {
      if (f.display != "serif") add(Kind.DISPLAY)
      if (f.body != "serif") add(Kind.BODY)
      if (f.mono != "serif") add(Kind.MONO)
    }
}

internal class SharePainter(
  private val context: Context,
  private val card: Card,
  private val p: Preset,
  private val size: ShareSize,
  private val index: Int,
  private val total: Int,
  private val rangeLabel: String,
  private val bg: Bitmap,
  private val heroImg: Bitmap?,
  private val rowImgs: List<Bitmap?>,
) {
  private val W = size.width
  private val H = size.height
  private val land = size == ShareSize.LANDSCAPE
  private val unit = min(W, H) / 1080f
  private val M = (84 * unit).roundToInt().toFloat()
  private val center = p.style == STYLE_EDITORIAL
  private val terminal = p.style == STYLE_TERMINAL
  private val faces = Faces(context, p)

  private val ink = p.ink.toInt()
  private val sub = p.sub.toInt()
  private val accent = p.accent.toInt()
  private val panel = p.panel.toInt()

  private val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
  private val canvas = Canvas(out)
  private val tp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val sp = Paint(Paint.ANTI_ALIAS_FLAG)
  private val bmp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

  // ---- Text helpers (desktop's Pen) ----

  private fun font(px: Float, kind: Kind, weight: Int? = null) {
    val f = p.font
    tp.shader = null
    tp.textSize = px
    tp.typeface =
      when (kind) {
        Kind.DISPLAY -> faces.display
        Kind.BODY -> faces.body
        Kind.MONO -> faces.mono
      }
    val w = weight ?: if (kind == Kind.DISPLAY) f.weight else if (kind == Kind.MONO) 500 else 450
    tp.setFontVariationSettings(if (kind in faces.variable) "'wght' $w" else null)
    tp.letterSpacing =
      when (kind) {
        Kind.DISPLAY -> f.tracking
        Kind.MONO -> 0.12f
        Kind.BODY -> 0f
      }
  }

  private fun text(t: String, kind: Kind): String =
    if (kind == Kind.DISPLAY && p.font.upper) t.uppercase() else if (kind == Kind.MONO) t.uppercase() else t

  private fun width(t: String) = tp.measureText(t)

  private fun clip(t: String, w: Float): String {
    if (width(t) <= w) return t
    var s = t
    while (s.length > 1 && width("$s…") > w) s = s.dropLast(1)
    return s.trimEnd() + "…"
  }

  /** Lines of [t] that fit [w] at the current font, at most [max] (the last one ellipsised). */
  private fun wrap(t: String, w: Float, max: Int): List<String> {
    val words = t.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val lines = ArrayList<String>()
    var cur = ""
    for (word in words) {
      val next = if (cur.isNotEmpty()) "$cur $word" else word
      if (width(next) <= w || cur.isEmpty()) cur = next
      else {
        lines.add(cur)
        cur = word
      }
    }
    if (cur.isNotEmpty()) lines.add(cur)
    if (max >= 99) return lines
    if (lines.size > max) {
      val kept = lines.take(max).toMutableList()
      kept[max - 1] = clip(kept[max - 1] + " " + lines.drop(max).joinToString(" "), w)
      return kept
    }
    return lines.map { clip(it, w) }
  }

  /** The biggest size from [maxPx] down to [minPx] at which [t] fits [w] in [lines] lines. */
  private fun fit(t: String, kind: Kind, w: Float, maxPx: Float, minPx: Float, lines: Int): Float {
    var px = maxPx
    while (px > minPx) {
      font(px, kind)
      val ls = wrap(t, w, 99)
      if (ls.size <= lines && ls.all { !it.endsWith("…") && width(it) <= w }) return px
      px -= 2f
    }
    return minPx
  }

  private fun align(): Paint.Align = if (center) Paint.Align.CENTER else Paint.Align.LEFT

  private fun shadow(blur: Float, color: Int) = tp.setShadowLayer(max(1f, blur / 2f), 0f, 0f, color)

  private fun drawText(t: String, x: Float, y: Float) {
    canvas.drawText(t, x, y, tp)
  }

  // ---- Shape helpers ----

  private fun roundedPath(x: Float, y: Float, w: Float, h: Float, r: Float): Path {
    val rr = min(r, min(w, h) / 2f)
    return Path().apply { addRoundRect(RectF(x, y, x + w, y + h), rr, rr, Path.Direction.CW) }
  }

  private fun fillRounded(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
    sp.reset()
    sp.isAntiAlias = true
    sp.style = Paint.Style.FILL
    sp.color = color
    canvas.drawPath(roundedPath(x, y, w, h, r), sp)
  }

  private fun strokeRounded(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int, width: Float) {
    sp.reset()
    sp.isAntiAlias = true
    sp.style = Paint.Style.STROKE
    sp.strokeWidth = width
    sp.color = color
    canvas.drawPath(roundedPath(x, y, w, h, r), sp)
  }

  private fun cover(img: Bitmap, x: Float, y: Float, w: Float, h: Float, r: Float) {
    canvas.save()
    canvas.clipPath(roundedPath(x, y, w, h, r))
    val s = max(w / img.width, h / img.height)
    val sw = w / s
    val sh = h / s
    val sx = (img.width - sw) / 2f
    val sy = (img.height - sh) / 2f
    canvas.drawBitmap(img, Rect(sx.roundToInt(), sy.roundToInt(), (sx + sw).roundToInt(), (sy + sh).roundToInt()), RectF(x, y, x + w, y + h), bmp)
    canvas.restore()
  }

  private fun artBox(img: Bitmap?, shape: String, x: Float, y: Float, w: Float, h: Float) {
    val r = if (terminal) 4f else if (shape == "round") w / 2f else min(w, h) * 0.12f
    if (img != null) cover(img, x, y, w, h, r)
    else {
      canvas.save()
      canvas.clipPath(roundedPath(x, y, w, h, r))
      sp.reset()
      sp.isAntiAlias = true
      sp.shader = LinearGradient(x, y, x + w, y + h, accent, panel, Shader.TileMode.CLAMP)
      sp.alpha = 140
      canvas.drawRect(x, y, x + w, y + h, sp)
      canvas.restore()
      // The Velmora mark in the middle, so an empty tile still looks intended.
      val g = min(w, h) * 0.5f
      mark(x + (w - g) / 2f, y + (h - g) / 2f, g, ink, 90)
    }
    strokeRounded(x, y, w, h, r, Color.argb(41, 255, 255, 255), 2f)
  }

  /** Velmora's fox, tinted and placed in a [s] square. */
  private fun mark(x: Float, y: Float, s: Float, color: Int, alpha: Int = 255) {
    val d = ContextCompat.getDrawable(context, R.drawable.ic_velmora_glyph)?.mutate() ?: return
    d.setTint(color)
    d.alpha = alpha
    d.setBounds(x.roundToInt(), y.roundToInt(), (x + s).roundToInt(), (y + s).roundToInt())
    d.draw(canvas)
  }

  /** Art size for a shape that fits in [w] by [h]. */
  private fun shapeSize(shape: String, w: Float, h: Float): Pair<Float, Float> {
    val ratio = if (shape == "poster") 2f / 3f else if (shape == "wide") 16f / 9f else 1f
    return if (w / h > ratio) Pair(h * ratio, h) else Pair(w, w / ratio)
  }

  private fun scrimColor(a: Float) = Color.argb((a.coerceIn(0f, 1f) * 255).roundToInt(), 4, 3, 8)

  // ---- Blocks ----

  private fun kickerBlock(t: String, x: Float, w: Float): Block {
    val px = (26 * unit).roundToInt().toFloat()
    return Block(px * 1.3f) { y ->
      font(px, Kind.MONO)
      tp.color = accent
      tp.textAlign = align()
      shadow(18 * unit, Color.argb(153, 0, 0, 0))
      drawText(clip(text(if (terminal) "> $t" else t, Kind.MONO), w), if (center) x + w / 2f else x, y + px)
      tp.clearShadowLayer()
    }
  }

  private fun displayBlock(t: String, x: Float, w: Float, maxPx: Float, minPx: Float, lines: Int, color: Int = ink): Block {
    val shown = text(t, Kind.DISPLAY)
    val px = fit(shown, Kind.DISPLAY, w, maxPx, minPx, lines)
    font(px, Kind.DISPLAY)
    val ls = wrap(shown, w, lines)
    val lh = px * (if (p.font.display == "serif") 0.98f else 0.95f)
    return Block(lh * ls.size + px * 0.12f) { y ->
      font(px, Kind.DISPLAY)
      tp.color = color
      tp.textAlign = align()
      shadow(48 * unit, Color.argb(140, 0, 0, 0))
      ls.forEachIndexed { i, l -> drawText(l, if (center) x + w / 2f else x, y + lh * (i + 1) - px * 0.12f) }
      tp.clearShadowLayer()
    }
  }

  private fun bodyBlock(t: String, x: Float, w: Float, px: Float, lines: Int, color: Int = sub): Block {
    font(px, Kind.BODY)
    val ls = wrap(t, w, lines)
    return Block(px * 1.45f * ls.size) { y ->
      font(px, Kind.BODY)
      tp.color = color
      tp.textAlign = align()
      shadow(22 * unit, Color.argb(166, 0, 0, 0))
      ls.forEachIndexed { i, l -> drawText(l, if (center) x + w / 2f else x, y + px * 1.45f * (i + 1) - px * 0.4f) }
      tp.clearShadowLayer()
    }
  }

  private fun number(v: Double): String =
    if (v % 1.0 == 0.0) String.format(Locale.getDefault(), "%,d", v.toLong()) else String.format(Locale.getDefault(), "%,.1f", v)

  private fun bigBlock(value: Double, unitLabel: String, x: Float, w: Float, maxPx: Float): Block {
    val v = number(value)
    val px = fit(v, Kind.DISPLAY, w * 0.95f, maxPx, 80 * unit, 1)
    val upx = max(26f, px * 0.14f).roundToInt().toFloat()
    return Block(px * 0.86f + upx * 1.9f) { y ->
      font(px, Kind.DISPLAY)
      tp.textAlign = align()
      tp.shader = LinearGradient(0f, y, 0f, y + px * 0.86f, intArrayOf(ink, ink, accent), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
      drawText(v, if (center) x + w / 2f else x, y + px * 0.8f)
      tp.shader = null
      font(upx, Kind.MONO)
      tp.color = sub
      tp.textAlign = align()
      drawText(clip(text(unitLabel, Kind.MONO), w), if (center) x + w / 2f else x, y + px * 0.86f + upx * 1.4f)
    }
  }

  private fun artBlock(a: Art, img: Bitmap?, x: Float, w: Float, maxW: Float, maxH: Float): Block {
    val (aw, ah) = shapeSize(a.shape, maxW, maxH)
    return Block(ah) { y ->
      val ax = if (center || land) x + (w - aw) / 2f else x
      sp.reset()
      sp.isAntiAlias = true
      sp.color = Color.argb(128, 0, 0, 0)
      sp.setShadowLayer(60 * unit, 0f, 0f, accent)
      canvas.drawPath(roundedPath(ax, y, aw, ah, if (a.shape == "round") aw / 2f else 24 * unit), sp)
      sp.clearShadowLayer()
      artBox(img, a.shape, ax, y, aw, ah)
    }
  }

  private fun rowsBlock(rows: List<WrappedRow>, imgs: List<Bitmap?>, x: Float, w: Float, rowH: Float): Block {
    if (rows.isEmpty()) return Block(0f) {}
    val gap = rowH * 0.18f
    return Block(rows.size * rowH + (rows.size - 1) * gap) { y ->
      rows.forEachIndexed { i, r ->
        val ry = y + i * (rowH + gap)
        if (terminal) {
          sp.reset()
          sp.isAntiAlias = true
          sp.style = Paint.Style.STROKE
          sp.strokeWidth = 2f
          sp.color = accent
          sp.alpha = 115
          sp.pathEffect = android.graphics.DashPathEffect(floatArrayOf(8 * unit, 8 * unit), 0f)
          canvas.drawLine(x, ry + rowH, x + w, ry + rowH, sp)
          sp.pathEffect = null
        } else {
          fillRounded(x, ry, w, rowH, rowH * 0.28f, panel)
          strokeRounded(x, ry, w, rowH, rowH * 0.28f, Color.argb(26, 255, 255, 255), 2f)
        }
        val pad = rowH * 0.16f
        var cx = x + pad
        // Rank.
        val rpx = (rowH * 0.46f).roundToInt().toFloat()
        font(rpx, Kind.DISPLAY)
        tp.textAlign = Paint.Align.CENTER
        tp.color = if (i == 0) accent else ink
        drawText(if (terminal) (i + 1).toString().padStart(2, '0') else (i + 1).toString(), cx + rowH * 0.32f, ry + rowH / 2f + rpx * 0.35f)
        cx += rowH * 0.7f
        val art = r.art
        if (art != null) {
          val box = rowH - pad * 2
          val (aw, ah) = shapeSize(art.shape, box * (if (art.shape == "wide") 1.8f else 1f), box)
          artBox(imgs.getOrNull(i), art.shape, cx, ry + (rowH - ah) / 2f, aw, ah)
          cx += aw + pad
        }
        var right = x + w - pad
        val value = r.value
        if (value != null) {
          font((rowH * 0.22f).roundToInt().toFloat(), Kind.MONO)
          tp.textAlign = Paint.Align.RIGHT
          tp.color = sub
          val shown = clip(text(value, Kind.MONO), w * 0.3f)
          drawText(shown, right, ry + rowH / 2f + rowH * 0.08f)
          right -= width(shown) + pad
        }
        val tw = max(20f, right - cx)
        tp.textAlign = Paint.Align.LEFT
        font((rowH * 0.3f).roundToInt().toFloat(), Kind.BODY, 650)
        tp.color = ink
        drawText(clip(r.name, tw), cx, ry + rowH / 2f + (if (r.sub != null) -rowH * 0.02f else rowH * 0.1f))
        val rs = r.sub
        if (rs != null) {
          font((rowH * 0.22f).roundToInt().toFloat(), Kind.BODY)
          tp.color = sub
          drawText(clip(rs, tw), cx, ry + rowH / 2f + rowH * 0.28f)
        }
      }
    }
  }

  private class ChipItem(val c: Chip, val vw: Float, val lw: Float, val cw: Float)

  private fun chipsBlock(chips: List<Chip>, x: Float, w: Float): Block {
    val px = (24 * unit).roundToInt().toFloat()
    val ch = px * 2.3f
    val items =
      chips.map { c ->
        font(px, Kind.BODY, 650)
        val vw = width(c.value)
        font(px, Kind.BODY)
        val lw = width(c.label)
        ChipItem(c, vw, lw, vw + lw + px * 1.9f)
      }
    val lines = ArrayList<MutableList<ChipItem>>()
    lines.add(ArrayList())
    var lineW = 0f
    for (it in items) {
      if (lineW + it.cw > w && lines.last().isNotEmpty()) {
        lines.add(ArrayList())
        lineW = 0f
      }
      lines.last().add(it)
      lineW += it.cw + px * 0.6f
    }
    return Block(lines.size * ch + (lines.size - 1) * px * 0.6f) { y ->
      lines.forEachIndexed { li, line ->
        val total = line.sumOf { it.cw.toDouble() }.toFloat() + (line.size - 1) * px * 0.6f
        var cx = if (center) x + (w - total) / 2f else x
        val cy = y + li * (ch + px * 0.6f)
        for (it in line) {
          val r = if (terminal) 4f else ch / 2f
          fillRounded(cx, cy, it.cw, ch, r, panel)
          strokeRounded(cx, cy, it.cw, ch, r, Color.argb(31, 255, 255, 255), 2f)
          tp.textAlign = Paint.Align.LEFT
          font(px, Kind.BODY, 650)
          tp.color = ink
          drawText(it.c.value, cx + px * 0.95f, cy + ch / 2f + px * 0.36f)
          font(px, Kind.BODY)
          tp.color = sub
          drawText(it.c.label, cx + px * 1.3f + it.vw, cy + ch / 2f + px * 0.36f)
          cx += it.cw + px * 0.6f
        }
      }
    }
  }

  private fun barsBlock(bars: Bars, x: Float, w: Float, h: Float): Block =
    Block(h + 40 * unit) { y ->
      val n = max(1, bars.values.size)
      val gap = w * 0.008f
      val bw = (w - gap * (n - 1)) / n
      bars.values.forEachIndexed { i, v ->
        val bh = max(h * 0.03f, v.toFloat().coerceIn(0f, 1f) * h)
        val bx = x + i * (bw + gap)
        val peak = i == bars.peak
        sp.reset()
        sp.isAntiAlias = true
        val top = if (peak) accent else ink
        sp.shader = LinearGradient(0f, y + h - bh, 0f, y + h, top, Color.argb(20, 255, 255, 255), Shader.TileMode.CLAMP)
        sp.alpha = if (peak) 255 else 191
        if (peak) sp.setShadowLayer(20 * unit, 0f, 0f, accent)
        canvas.drawPath(roundedPath(bx, y + h - bh, bw, bh, if (terminal) 0f else min(10 * unit, bw / 2f)), sp)
        sp.clearShadowLayer()
        val label = bars.labels.getOrNull(i)
        if (!label.isNullOrEmpty()) {
          font((18 * unit).roundToInt().toFloat(), Kind.MONO)
          tp.textAlign = Paint.Align.CENTER
          tp.color = sub
          drawText(clip(label.uppercase(), bw + gap), bx + bw / 2f, y + h + 30 * unit)
        }
      }
    }

  /** Stack blocks centred in [y0, y1]. What doesn't fit is left off from the end, never drawn over the footer. */
  private fun stack(blocks: List<Block?>, y0: Float, y1: Float, gap: Float) {
    val list = blocks.filterNotNull().toMutableList()
    fun height() = list.sumOf { it.h.toDouble() }.toFloat() + gap * (list.size - 1)
    while (list.size > 1 && height() > y1 - y0) list.removeAt(list.size - 1)
    var y = y0 + max(0f, (y1 - y0 - height()) / 2f)
    for (b in list) {
      b.draw(y)
      y += b.h + gap
    }
  }

  // ---- The card ----

  fun draw(): Bitmap {
    val s = p.scrim
    canvas.drawColor(Color.rgb(5, 4, 9))
    canvas.drawBitmap(bg, null, RectF(0f, 0f, W.toFloat(), H.toFloat()), bmp)

    // Vignette, then a top and bottom fade.
    val big = max(W, H) * 0.75f
    sp.reset()
    sp.shader =
      RadialGradient(
        W / 2f, H * 0.45f, big,
        intArrayOf(scrimColor(0f), scrimColor(0f), scrimColor(min(0.85f, s * 1.3f))),
        floatArrayOf(0f, (min(W, H) * 0.25f / big).coerceIn(0f, 0.99f), 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), sp)
    sp.reset()
    sp.shader =
      LinearGradient(
        0f, 0f, 0f, H.toFloat(),
        intArrayOf(scrimColor(s * 0.9f), scrimColor(0f), scrimColor(0f), scrimColor(min(0.9f, s * 1.2f))),
        floatArrayOf(0f, 0.2f, 0.72f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), sp)

    // Hero cards put their words low, over the brightest part: a soft dark band behind them.
    if (card.layout == Layout.HERO && !land) {
      val vy = H * 0.3f
      sp.reset()
      sp.shader =
        LinearGradient(
          0f, vy, 0f, H.toFloat(),
          intArrayOf(scrimColor(0f), scrimColor(0.5f + s * 0.5f), scrimColor(0.45f + s * 0.4f)),
          floatArrayOf(0f, 0.28f, 1f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawRect(0f, vy, W.toFloat(), H.toFloat(), sp)
    }

    // Header: brand and page left, range right.
    val hy = M + 22 * unit
    font((26 * unit).roundToInt().toFloat(), Kind.MONO)
    tp.color = accent
    tp.textAlign = Paint.Align.LEFT
    val page = if (total > 0) " · " + (index + 1).toString().padStart(2, '0') + "/" + total.toString().padStart(2, '0') else ""
    val rangeText = clip(text(rangeLabel, Kind.MONO), (W - M * 2) * 0.5f)
    val rangeW = width(rangeText)
    drawText(clip(text("Velmora$page", Kind.MONO), W - M * 2 - rangeW - 24 * unit), M, hy)
    tp.color = sub
    tp.textAlign = Paint.Align.RIGHT
    drawText(rangeText, W - M, hy)

    // Footer: the Velmora mark and where it came from.
    val fy = H - M
    val av = (76 * unit).roundToInt().toFloat()
    mark(M - av * 0.1f, fy - av * 1.05f, av * 1.2f, accent)
    tp.textAlign = Paint.Align.LEFT
    font((30 * unit).roundToInt().toFloat(), Kind.BODY, 650)
    tp.color = ink
    drawText("Velmora", M + av + 20 * unit, fy - av / 2f - 2 * unit)
    font((22 * unit).roundToInt().toFloat(), Kind.MONO)
    tp.color = sub
    drawText("GETVELMORA.DPDNS.ORG", M + av + 20 * unit, fy - av / 2f + 32 * unit)
    tp.textAlign = Paint.Align.RIGHT
    drawText(clip("MADE WITH VELMORA", W * 0.3f), W - M, fy - av / 2f + 8 * unit)

    if (terminal) {
      sp.reset()
      sp.isAntiAlias = true
      sp.style = Paint.Style.STROKE
      sp.strokeWidth = 3f
      sp.color = accent
      sp.alpha = 204
      val k = 40 * unit
      val i = M * 0.55f
      val corners = listOf(listOf(i, i, 1f, 1f), listOf(W - i, i, -1f, 1f), listOf(i, H - i, 1f, -1f), listOf(W - i, H - i, -1f, -1f))
      for ((x, y, dx, dy) in corners) {
        val path = Path()
        path.moveTo(x, y + dy * k)
        path.lineTo(x, y)
        path.lineTo(x + dx * k, y)
        canvas.drawPath(path, sp)
      }
    }

    // Body area.
    val top = M + 90 * unit
    val bottom = fy - av - 60 * unit
    val x = M
    val w = W - M * 2
    val g = 30 * unit
    val bh = bottom - top
    val square = size == ShareSize.SQUARE
    val rowH = ((if (land) 104 else if (square) 92 else 120) * unit).roundToInt().toFloat()
    val rows = (card.rows ?: emptyList()).take(if (square) 4 else 5)

    when (card.layout) {
      Layout.NUMBER -> {
        val b = card.big
        stack(
          listOf(
            kickerBlock(card.kicker, x, w),
            displayBlock(card.title, x, w, 92 * unit, 48 * unit, 2),
            if (b != null) bigBlock(b.value, b.unit, x, w, (if (land) 300 else 340) * unit) else null,
            card.sub?.let { bodyBlock(it, x, w * 0.9f, 34 * unit, 3) },
          ),
          top, bottom, g,
        )
      }
      Layout.HERO -> {
        val hero = card.hero
        if (hero == null) {
          stack(listOf(kickerBlock(card.kicker, x, w), displayBlock(card.title, x, w, 120 * unit, 52 * unit, 3)), top, bottom, g)
        } else if (land) {
          val half = w * 0.44f
          stack(listOf(artBlock(hero.art, heroImg, x, half, half, bh)), top, bottom, 0f)
          val tx = x + half + 80 * unit
          val tw = w - half - 80 * unit
          stack(
            listOf(
              kickerBlock(card.kicker, tx, tw),
              bodyBlock(card.title, tx, tw, 40 * unit, 2, sub),
              displayBlock(hero.name, tx, tw, 130 * unit, 56 * unit, 3, accent),
              hero.sub?.let { bodyBlock(it, tx, tw, 32 * unit, 2) },
            ),
            top, bottom, g,
          )
        } else {
          val artH = if (square) bh * 0.48f else bh * 0.5f
          stack(
            listOf(
              artBlock(hero.art, heroImg, x, w, w * 0.85f, artH),
              kickerBlock(card.kicker, x, w),
              bodyBlock(card.title, x, w, 38 * unit, 2, sub),
              displayBlock(hero.name, x, w, 120 * unit, 52 * unit, 2, accent),
              hero.sub?.let { bodyBlock(it, x, w, 30 * unit, 2) },
            ),
            top, bottom, g * 0.8f,
          )
        }
      }
      Layout.LIST ->
        if (land) {
          val lw = w * 0.4f
          stack(
            listOf(kickerBlock(card.kicker, x, lw), displayBlock(card.title, x, lw, 110 * unit, 52 * unit, 4), card.chips?.let { chipsBlock(it, x, lw) }),
            top, bottom, g,
          )
          stack(listOf(rowsBlock(rows, rowImgs, x + lw + 70 * unit, w - lw - 70 * unit, rowH)), top, bottom, 0f)
        } else {
          stack(
            listOf(kickerBlock(card.kicker, x, w), displayBlock(card.title, x, w, 96 * unit, 50 * unit, 2), rowsBlock(rows, rowImgs, x, w, rowH), card.chips?.let { chipsBlock(it, x, w) }),
            top, bottom, g,
          )
        }
      Layout.BARS -> {
        val bars = card.bars
        stack(
          listOf(
            kickerBlock(card.kicker, x, w),
            displayBlock(card.title, x, w, 92 * unit, 48 * unit, 2),
            if (bars != null) barsBlock(bars, x, w, (if (land) 340 else if (square) 300 else 520) * unit) else null,
            if (bars != null) bodyBlock(bars.caption.uppercase(), x, w, 24 * unit, 2) else null,
            card.sub?.let { bodyBlock(it, x, w * 0.9f, 30 * unit, 3) },
          ),
          top, bottom, g,
        )
      }
      Layout.PERSONA -> {
        val persona = card.persona
        stack(
          listOf(
            kickerBlock(card.kicker, x, w),
            bodyBlock(card.title, x, w, 40 * unit, 1),
            persona?.let { displayBlock(it.name, x, w, (if (land) 220 else 200) * unit, 80 * unit, if (land) 2 else 3, accent) },
            persona?.let { bodyBlock(it.line, x, w * 0.85f, 36 * unit, 3) },
          ),
          top, bottom, g,
        )
      }
      Layout.SUMMARY -> {
        val persona = card.persona?.let { displayBlock(it.name, x, if (land) w * 0.42f else w, 104 * unit, 48 * unit, 2, accent) }
        val b = card.big
        if (land) {
          val lw = w * 0.42f
          stack(listOf(kickerBlock(card.title, x, lw), persona, if (b != null) bigBlock(b.value, b.unit, x, lw, 220 * unit) else null), top, bottom - 110 * unit, g)
          stack(listOf(rowsBlock(rows, rowImgs, x + lw + 70 * unit, w - lw - 70 * unit, (92 * unit).roundToInt().toFloat())), top, bottom - 110 * unit, 0f)
          card.chips?.let { stack(listOf(chipsBlock(it, x, w)), bottom - 80 * unit, bottom, 0f) }
        } else {
          stack(
            listOf(
              kickerBlock(card.title, x, w),
              persona,
              if (b != null) bigBlock(b.value, b.unit, x, w, (if (square) 150 else 230) * unit) else null,
              rowsBlock(rows.take(if (square) 3 else 5), rowImgs, x, w, ((if (square) 76 else 104) * unit).roundToInt().toFloat()),
              if (!square) card.chips?.let { chipsBlock(it, x, w) } else null,
            ),
            top, bottom, g * 0.9f,
          )
        }
      }
      Layout.QUIET ->
        stack(
          listOf(kickerBlock(card.kicker, x, w), displayBlock(card.title, x, w, 140 * unit, 60 * unit, 3), card.sub?.let { bodyBlock(it, x, w * 0.85f, 34 * unit, 3) }),
          top, bottom, g,
        )
    }
    return out
  }
}
