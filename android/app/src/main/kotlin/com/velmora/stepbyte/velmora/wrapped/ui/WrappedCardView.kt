// SPDX-License-Identifier: GPL-3.0-or-later
// One story card, drawn in its preset's style, ported from desktop's Card.svelte.
// Bold sets heavy grotesque type to the left; editorial centres a serif with thin
// rules; terminal frames mono type with bracket corners. Numbers count up, lists
// stagger in, bars grow from the floor, art rises in with a glow.

package com.velmora.stepbyte.velmora.wrapped.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.velmora.stepbyte.velmora.wrapped.Art
import com.velmora.stepbyte.velmora.wrapped.Layout
import com.velmora.stepbyte.velmora.wrapped.Preset
import com.velmora.stepbyte.velmora.wrapped.STYLE_EDITORIAL
import com.velmora.stepbyte.velmora.wrapped.STYLE_TERMINAL
import com.velmora.stepbyte.velmora.wrapped.Card as StoryCard
import com.velmora.stepbyte.velmora.wrapped.Chip as StoryChip
import com.velmora.stepbyte.velmora.wrapped.Row as StoryRow
import java.text.NumberFormat
import kotlinx.coroutines.delay

private val Hairline = Color.White.copy(alpha = 0.09f)

/**
 * Draws [card] to fill its parent. Pass animate = false for a still (or when
 * the person has animations off).
 */
@Composable
fun WrappedCardView(card: StoryCard, preset: Preset, me: WrappedMe, animate: Boolean, modifier: Modifier = Modifier) {
  val look = remember(preset) { Look(preset) }
  val terminal = preset.style == STYLE_TERMINAL
  val center = preset.style == STYLE_EDITORIAL
  BoxWithConstraints(
    modifier
      .fillMaxSize()
      .then(if (terminal) Modifier.drawBehind { corners(look.accent.copy(alpha = 0.8f)) } else Modifier),
  ) {
    val compact = maxHeight < 680.dp
    val textWidth = maxWidth - 56.dp
    Column(
      Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp, Alignment.CenterVertically),
      horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
    ) {
      val ctx = Ctx(look, center, terminal, compact, animate, textWidth)
      when {
        card.layout == Layout.NUMBER && card.big != null -> NumberLayout(card, ctx)
        card.layout == Layout.HERO && card.hero != null -> HeroLayout(card, ctx)
        card.layout == Layout.LIST && card.rows != null -> ListLayout(card, ctx)
        card.layout == Layout.BARS && card.bars != null -> BarsLayout(card, ctx)
        card.layout == Layout.PERSONA && card.persona != null -> PersonaLayout(card, ctx)
        card.layout == Layout.SUMMARY -> SummaryLayout(card, me, ctx)
        else -> QuietLayout(card, ctx)
      }
    }
  }
}

private class Ctx(
  val look: Look,
  val center: Boolean,
  val terminal: Boolean,
  val compact: Boolean,
  val animate: Boolean,
  val width: Dp,
) {
  val align get() = if (center) TextAlign.Center else TextAlign.Start
  val horizontal get() = if (center) Alignment.CenterHorizontally else Alignment.Start
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.corners(color: Color) {
  val inset = 14.dp.toPx()
  val len = 22.dp.toPx()
  val w = 2.dp.toPx()
  val r = size.width - inset
  val b = size.height - inset
  drawLine(color, Offset(inset, inset), Offset(inset + len, inset), w)
  drawLine(color, Offset(inset, inset), Offset(inset, inset + len), w)
  drawLine(color, Offset(r, inset), Offset(r - len, inset), w)
  drawLine(color, Offset(r, inset), Offset(r, inset + len), w)
  drawLine(color, Offset(inset, b), Offset(inset + len, b), w)
  drawLine(color, Offset(inset, b), Offset(inset, b - len), w)
  drawLine(color, Offset(r, b), Offset(r - len, b), w)
  drawLine(color, Offset(r, b), Offset(r, b - len), w)
}

// ---- Pieces ----

@Composable
private fun Rule(color: Color) {
  Box(Modifier.padding(horizontal = 10.dp).width(24.dp).height(1.dp).background(color.copy(alpha = 0.6f)))
}

@Composable
private fun Kicker(text: String, c: Ctx, rules: Boolean = c.center) {
  val t = if (c.terminal) "> $text" else text
  Row(verticalAlignment = Alignment.CenterVertically) {
    if (rules) Rule(c.look.accent)
    Text(
      t.uppercase(),
      style = c.look.monoStyle(12.sp, c.look.accent, 0.2f),
      textAlign = c.align,
      modifier = Modifier.weight(1f, fill = false),
    )
    if (rules) Rule(c.look.accent)
  }
}

@Composable
private fun Title(text: String, c: Ctx, size: Float? = null, color: Color = c.look.ink, shadow: Boolean = true) {
  val base = size ?: when {
    c.center -> 52f
    c.terminal -> 32f
    else -> 44f
  }
  val s = if (c.compact) base * 0.88f else base
  Reveal(120, c.animate, y = 18.dp) {
    Text(c.look.text(text), style = c.look.displayStyle(s.sp, if (c.center) 0.95f else 0.98f, color, shadow), textAlign = c.align)
  }
}

@Composable
private fun Head(card: StoryCard, c: Ctx) {
  Kicker(card.kicker, c)
  Title(card.title, c)
}

@Composable
private fun Sub(text: String, c: Ctx, delayMs: Int) {
  Reveal(delayMs, c.animate) {
    Text(text, style = c.look.bodyStyle(if (c.compact) 15.sp else 17.sp), textAlign = c.align)
  }
}

private fun artShape(shape: String, terminal: Boolean, radius: Dp) =
  if (shape == "round") CircleShape else RoundedCornerShape(if (terminal) 3.dp else radius)

private fun listSize(shape: String, compact: Boolean): Pair<Dp, Dp> {
  val k = if (compact) 0.85f else 1f
  return when (shape) {
    "poster" -> (40.dp * k) to (60.dp * k)
    "wide" -> (88.dp * k) to (50.dp * k)
    else -> (52.dp * k) to (52.dp * k)
  }
}

@Composable
private fun ArtBox(art: Art, w: Dp, h: Dp, look: Look, shape: androidx.compose.ui.graphics.Shape, modifier: Modifier = Modifier) {
  Box(
    modifier.size(w, h).clip(shape).background(Color.White.copy(alpha = 0.08f)),
    contentAlignment = Alignment.Center,
  ) {
    if (art.url != null) {
      AsyncImage(art.url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    } else {
      Icon(wrappedIcon(art.icon), contentDescription = null, tint = look.sub, modifier = Modifier.size(minOf(w, h) * 0.5f))
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(chips: List<StoryChip>, c: Ctx) {
  val shape = if (c.terminal) RoundedCornerShape(2.dp) else CircleShape
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp, if (c.center) Alignment.CenterHorizontally else Alignment.Start),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    chips.forEach { ch ->
      Row(
        Modifier.clip(shape).background(c.look.panel).border(1.dp, Color.White.copy(alpha = 0.10f), shape).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(wrappedIcon(ch.icon), contentDescription = null, tint = c.look.accent, modifier = Modifier.size(15.dp))
        Text(ch.value, style = c.look.bodyStyle(12.5.sp, c.look.ink, FontWeight.Bold))
        Text(ch.label, style = c.look.bodyStyle(12.5.sp))
      }
    }
  }
}

@Composable
private fun RowItem(r: StoryRow, i: Int, c: Ctx, small: Boolean) {
  val look = c.look
  val shape = if (c.terminal) RoundedCornerShape(2.dp) else RoundedCornerShape(18.dp)
  val dashes = look.accent.copy(alpha = 0.45f)
  val box =
    if (c.terminal) {
      Modifier.drawBehind {
        drawLine(dashes, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
      }
    } else {
      Modifier.clip(shape).background(look.panel).border(1.dp, Hairline, shape)
    }
  Reveal(260 + i * 110, c.animate, y = 14.dp) {
    Row(
      Modifier.fillMaxWidth().then(box).padding(start = 6.dp, end = 12.dp, top = if (small) 5.dp else 8.dp, bottom = if (small) 5.dp else 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      val rank = if (c.terminal) (i + 1).toString().padStart(2, '0') else (i + 1).toString()
      Text(
        rank,
        modifier = Modifier.width(if (small) 28.dp else 38.dp),
        textAlign = TextAlign.Center,
        maxLines = 1,
        style =
          if (c.terminal) look.monoStyle(16.sp, look.accent, 0f, FontWeight.Bold)
          else look.displayStyle(if (small) 21.sp else 27.sp, 1f, if (i == 0) look.accent else look.ink, false),
      )
      r.art?.let {
        val (w, h) = listSize(it.shape, c.compact || small)
        ArtBox(it, w, h, look, artShape(it.shape, c.terminal, 10.dp))
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(r.name, style = look.bodyStyle(if (small) 15.sp else 16.sp, look.ink, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        r.sub?.let { Text(it, style = look.bodyStyle(12.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
      }
      r.value?.let { Text(it, style = look.monoStyle(11.sp), maxLines = 1) }
    }
  }
}

// ---- Layouts ----

@Composable
private fun NumberLayout(card: StoryCard, c: Ctx) {
  val big = card.big!!
  Head(card, c)
  val chars = NumberFormat.getIntegerInstance().format(Math.round(big.value)).length.coerceAtLeast(3)
  val size = minOf(if (c.compact) 120f else 150f, c.width.value / (chars * 0.56f)).coerceAtLeast(64f)
  Column(horizontalAlignment = c.horizontal) {
    CountUp(
      big.value, 1800, c.animate,
      c.look.displayStyle(size.sp, 0.9f, shadow = false).copy(
        brush = Brush.verticalGradient(listOf(c.look.ink, c.look.accent)),
        letterSpacing = (-0.06f).em,
        fontFeatureSettings = "tnum",
      ),
    )
    Text(big.unit.uppercase(), style = c.look.monoStyle(18.sp, c.look.sub, 0.08f, FontWeight.SemiBold))
  }
  card.sub?.let { Sub(it, c, 900) }
}

@Composable
private fun HeroLayout(card: StoryCard, c: Ctx) {
  val hero = card.hero!!
  val k = if (c.compact) 0.8f else 1f
  val e = if (c.center) 0.85f else 1f
  val (w, h) = when (hero.art.shape) {
    "poster" -> (170.dp * k) to (255.dp * k)
    "wide" -> (min(c.width, 300.dp * e) * k) to (min(c.width, 300.dp * e) * k * 9f / 16f)
    else -> (240.dp * k * e) to (240.dp * k * e)
  }
  val shape = if (hero.art.shape == "round") CircleShape else RoundedCornerShape(if (c.terminal) 4.dp else 24.dp)
  Reveal(0, c.animate, y = 24.dp, scaleFrom = 0.86f, durationMs = 1100) {
    Box(if (c.terminal) Modifier.border(1.dp, c.look.accent).padding(8.dp) else Modifier) {
      ArtBox(hero.art, w, h, c.look, shape, Modifier.shadow(28.dp, shape, ambientColor = c.look.accent, spotColor = c.look.accent))
    }
  }
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = c.horizontal) {
    Kicker(card.kicker, c)
    Title(card.title, c, size = if (c.center) 24f else 20f, color = c.look.sub, shadow = false)
    Reveal(520, c.animate, y = 16.dp) {
      Text(
        c.look.text(hero.name),
        style = c.look.displayStyle((if (c.center) 46f else 42f).let { if (c.compact) it * 0.88f else it }.sp, 0.97f, c.look.accent, false),
        textAlign = c.align,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )
    }
    hero.sub?.let { Sub(it, c, 700) }
  }
}

private fun min(a: Dp, b: Dp): Dp = if (a < b) a else b

@Composable
private fun ListLayout(card: StoryCard, c: Ctx) {
  Head(card, c)
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (c.compact) 5.dp else 8.dp)) {
    card.rows!!.take(if (c.compact) 5 else 6).forEachIndexed { i, r -> RowItem(r, i, c, small = false) }
  }
  card.chips?.let { chips -> Reveal(900, c.animate) { Chips(chips, c) } }
}

@Composable
private fun BarCol(v: Double, label: String, peak: Boolean, index: Int, height: Dp, c: Ctx, modifier: Modifier) {
  val p = remember { Animatable(if (c.animate) 0f else 1f) }
  LaunchedEffect(Unit) {
    if (c.animate) {
      delay((200 + index * 28).toLong())
      p.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
  }
  Column(modifier.height(height + 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
    Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.BottomCenter) {
      val brush =
        if (peak) Brush.verticalGradient(listOf(c.look.accent, c.look.accent.copy(alpha = 0.3f)))
        else Brush.verticalGradient(listOf(c.look.ink.copy(alpha = 0.75f), c.look.ink.copy(alpha = 0.18f)))
      Box(
        Modifier.fillMaxWidth().fillMaxHeight(v.toFloat().coerceIn(0.03f, 1f))
          .graphicsLayer { scaleY = p.value; alpha = p.value; transformOrigin = TransformOrigin(0.5f, 1f) }
          .clip(if (c.terminal) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
          .background(brush),
      )
    }
    Box(Modifier.height(16.dp).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
      if (label.isNotEmpty()) {
        Text(label, style = c.look.monoStyle(9.sp), maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true).padding(top = 4.dp))
      }
    }
  }
}

@Composable
private fun BarsLayout(card: StoryCard, c: Ctx) {
  val bars = card.bars!!
  Head(card, c)
  val h = if (c.compact) 170.dp else 230.dp
  Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
    bars.values.forEachIndexed { i, v ->
      BarCol(v, bars.labels.getOrElse(i) { "" }, i == bars.peak, i, h, c, Modifier.weight(1f))
    }
  }
  Reveal(1000, c.animate) { Text(bars.caption.uppercase(), style = c.look.monoStyle(12.sp, c.look.sub, 0.06f), textAlign = c.align) }
  card.sub?.let { Sub(it, c, 1150) }
}

@Composable
private fun PersonaLayout(card: StoryCard, c: Ctx) {
  val persona = card.persona!!
  Kicker(card.kicker, c)
  Reveal(80, c.animate) { Text(c.look.text(card.title), style = c.look.bodyStyle(20.sp), textAlign = c.align) }
  val shift = if (c.animate) {
    val t = rememberInfiniteTransition(label = "persona")
    val s by t.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "shift")
    s
  } else 0f
  val look = c.look
  val x = shift * 800f
  val brush = Brush.linearGradient(
    colors = listOf(look.ink, look.accent, look.ink, look.accent, look.ink),
    start = Offset(x, 0f),
    end = Offset(x + 800f, 0f),
    tileMode = TileMode.Repeated,
  )
  val size = (if (c.center) 60f else 56f).let { if (c.terminal) 44f else it }.let { if (c.compact) it * 0.88f else it }
  Reveal(250, c.animate, y = 24.dp, scaleFrom = 0.86f, durationMs = 1200) {
    Text(
      look.text(persona.name),
      style = look.displayStyle(size.sp, 0.9f, shadow = false).copy(brush = brush),
      textAlign = c.align,
    )
  }
  Sub(persona.line, c, 700)
}

@Composable
private fun SummaryLayout(card: StoryCard, me: WrappedMe, c: Ctx) {
  val look = c.look
  val shape = if (c.terminal) RoundedCornerShape(4.dp) else RoundedCornerShape(28.dp)
  Reveal(0, c.animate, y = 20.dp, scaleFrom = 0.94f, durationMs = 900, modifier = Modifier.fillMaxWidth()) {
    Column(
      Modifier.fillMaxWidth().clip(shape).background(look.panel).border(1.dp, Color.White.copy(alpha = 0.12f), shape).padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(if (c.compact) 6.dp else 10.dp),
      horizontalAlignment = Alignment.Start,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MeAvatar(me, if (c.compact) 40.dp else 48.dp, look.ink)
        Column {
          Text(me.name, style = look.bodyStyle(16.sp, look.ink, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
          me.username?.let { Text("@$it", style = look.monoStyle(12.sp, look.sub, 0f, FontWeight.Normal)) }
        }
      }
      Kicker(card.kicker, c, rules = false)
      Text(look.text(card.title), style = look.displayStyle(if (c.compact) 30.sp else 36.sp, 0.98f))
      card.persona?.let { Text(look.text(it.name), style = look.displayStyle(22.sp, 1f, look.accent, false)) }
      card.big?.let { b ->
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          CountUp(
            b.value, 1500, c.animate,
            look.displayStyle(if (c.compact) 52.sp else 64.sp, 0.95f, shadow = false).copy(
              brush = Brush.verticalGradient(listOf(look.ink, look.accent)),
              fontFeatureSettings = "tnum",
            ),
          )
          Text(b.unit.uppercase(), style = look.monoStyle(13.sp, look.sub, 0.08f, FontWeight.SemiBold), modifier = Modifier.padding(bottom = 8.dp))
        }
      }
      val rows = card.rows.orEmpty().take(if (c.compact) 3 else 5)
      if (rows.isNotEmpty()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          rows.forEachIndexed { i, r -> RowItem(r.copy(value = null), i, c, small = true) }
        }
      }
      card.chips?.let { Chips(it, c) }
    }
  }
}

@Composable
private fun QuietLayout(card: StoryCard, c: Ctx) {
  Icon(wrappedIcon("bedtime"), contentDescription = null, tint = c.look.accent, modifier = Modifier.size(56.dp))
  Head(card, c)
  card.sub?.let { Sub(it, c, 600) }
}
