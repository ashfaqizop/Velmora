// SPDX-License-Identifier: GPL-3.0-or-later
// The story player, ported from desktop's Story.svelte: a Wrapped card by card
// over its design's background. Tap the right of the screen for the next card,
// the left third for the one before. It moves on by itself after a few seconds
// (segmented bars show where you are), a press and hold pauses, a swipe down or
// Back closes.

package com.velmora.stepbyte.velmora.wrapped.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velmora.stepbyte.velmora.wrapped.Preset
import com.velmora.stepbyte.velmora.wrapped.Story
import com.velmora.stepbyte.velmora.wrapped.bgProps
import com.velmora.stepbyte.velmora.wrapped.gl.WrappedBackground

private const val CARD_MS = 6000

/** A preset's background for card [index], dimmed at the edges so text stays readable. */
@Composable
fun WrappedBackdrop(preset: Preset, index: Int, animate: Boolean, modifier: Modifier = Modifier) {
  Box(modifier.background(Color(0xFF050409))) {
    Crossfade(targetState = preset, animationSpec = tween(700), label = "backdrop") { p ->
      WrappedBackground(p.bg, bgProps(p, index), Modifier.fillMaxSize(), animate)
    }
    val s = preset.scrim
    Box(
      Modifier.fillMaxSize().background(
        Brush.verticalGradient(
          0f to Color(4, 3, 8).copy(alpha = (s * 0.9f).coerceIn(0f, 1f)),
          0.22f to Color.Transparent,
          0.72f to Color.Transparent,
          1f to Color(4, 3, 8).copy(alpha = (s * 1.1f).coerceIn(0f, 1f)),
        ),
      ),
    )
  }
}

@Composable
fun WrappedStoryPlayer(
  story: Story,
  preset: Preset,
  me: WrappedMe,
  brand: String,
  onPickDesign: () -> Unit,
  onExport: (index: Int) -> Unit,
  onClose: () -> Unit,
  sheetOpen: Boolean,
  startIndex: Int = 0,
) {
  val cards = story.cards
  val last = cards.lastIndex
  var index by rememberSaveable { mutableStateOf(startIndex.coerceIn(0, last)) }
  var holding by remember { mutableStateOf(false) }
  val reduced = rememberReducedMotion()
  val animate = !reduced
  val look = remember(preset) { Look(preset) }

  BackHandler(onBack = onClose)

  val progress = remember(index) { Animatable(0f) }
  val running = !holding && !sheetOpen && !reduced && index < last
  LaunchedEffect(index, running) {
    if (!running) return@LaunchedEffect
    val remaining = ((1f - progress.value) * CARD_MS).toInt().coerceAtLeast(1)
    progress.animateTo(1f, tween(remaining, easing = LinearEasing))
    if (index < last) index += 1
  }

  fun next() { if (index >= last) onClose() else index += 1 }
  fun prev() { if (index > 0) index -= 1 }

  val slop = LocalViewConfiguration.current.touchSlop

  Box(Modifier.fillMaxSize().background(Color(0xFF050409))) {
    WrappedBackdrop(preset, index, animate, Modifier.fillMaxSize())

    // The stage: taps move through the story, holding pauses, a swipe down closes.
    Box(
      Modifier.fillMaxSize().pointerInput(last, sheetOpen) {
        if (sheetOpen) return@pointerInput
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          holding = true
          var dy = 0f
          var dx = 0f
          var upAt = down.uptimeMillis
          while (true) {
            val ev = awaitPointerEvent()
            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
            dy = c.position.y - down.position.y
            dx = c.position.x - down.position.x
            upAt = c.uptimeMillis
            if (!c.pressed) break
          }
          holding = false
          val moved = kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop
          if (dy > 120.dp.toPx() && dy > kotlin.math.abs(dx)) {
            onClose()
          } else if (!moved && upAt - down.uptimeMillis < 400) {
            if (down.position.x < size.width * 0.33f) prev() else next()
          }
        }
      },
    ) {
      AnimatedContent(
        targetState = index,
        transitionSpec = {
          if (reduced) {
            fadeIn(tween(120)) togetherWith fadeOut(tween(120))
          } else {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(500)) { it / 6 * dir } + fadeIn(tween(400))) togetherWith
              (slideOutHorizontally(tween(300)) { -it / 10 * dir } + fadeOut(tween(160)))
          }
        },
        label = "card",
        modifier = Modifier.fillMaxSize(),
      ) { i ->
        WrappedCardView(cards[i.coerceIn(0, last)], preset, me, animate)
      }
    }

    // The top: progress bars, where you are, design, export, close.
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        cards.forEachIndexed { i, _ ->
          val frac = when {
            i < index -> 1f
            i == index -> if (index == last && !reduced) 1f else progress.value
            else -> 0f
          }
          Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f))) {
            Box(
              Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0f, 1f))
                .background(if (i == index) look.accent else Color.White.copy(alpha = 0.85f)),
            )
          }
        }
      }
      Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(brand.uppercase(), style = look.monoStyle(12.sp, look.accent, 0.14f), maxLines = 1)
          Text(story.range.label.uppercase(), style = look.monoStyle(11.sp, Color.White.copy(alpha = 0.6f), 0.14f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Pill(onClick = onPickDesign) {
          Text(preset.name, style = look.bodyStyle(13.sp, Color.White, androidx.compose.ui.text.font.FontWeight.SemiBold))
          Icon(Icons.Rounded.ExpandMore, contentDescription = "Change design", tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Box(Modifier.size(6.dp))
        Pill(onClick = { onExport(index) }) {
          Icon(Icons.Rounded.IosShare, contentDescription = "Export", tint = Color.White, modifier = Modifier.size(18.dp))
          Text("Export", style = look.bodyStyle(13.sp, Color.White, androidx.compose.ui.text.font.FontWeight.SemiBold))
        }
        Box(Modifier.size(2.dp))
        Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
          Icon(Icons.Rounded.Close, contentDescription = "Close the story", tint = Color.White)
        }
      }
    }
  }
}

@Composable
private fun Pill(onClick: () -> Unit, content: @Composable () -> Unit) {
  Row(
    Modifier.height(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onClick).padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    content()
  }
}
