/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.velmora.stepbyte.ui.component.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

/** The capsule may grow to this share of its resting width in mid-flight, no more. */
private const val JELLY_MAX_STRETCH = 0.35f

/** How much it flattens at full stretch. */
private const val JELLY_MAX_SQUASH = 0.10f

private class JellyState(width: Float) {
  var refWidth = width
  var prevTargetWidth = width
  var movingRight = true
}

/**
 * The selected tab capsule of a glass tab bar. It slides to the target with two springs, one per
 * edge: the edge in front of the move is quick, the one behind is lazy, so the capsule stretches
 * along its path (capped at +35% width) and flattens a touch, then snaps back as the trailing edge
 * catches up. Reduced motion jumps straight to the target.
 *
 * [modifier] should give it the area to paint in (matchParentSize / fillMaxSize); the capsule is
 * drawn at [targetLeft] and [targetWidth] (px) inside that area, centred vertically, [height] tall
 * (the area's full height when unspecified). When [fingerCenterX] is not null the capsule follows
 * the finger instead, centred on that x.
 */
@Composable
fun JellyCapsule(
  targetLeft: Float,
  targetWidth: Float,
  color: Color,
  modifier: Modifier = Modifier,
  height: Dp = Dp.Unspecified,
  cornerRadius: Dp = Dp.Unspecified,
  fingerCenterX: Float? = null,
) {
  val reduced = rememberReducedMotion()
  val left = remember { Animatable(targetLeft) }
  val right = remember { Animatable(targetLeft + targetWidth) }
  val state = remember { JellyState(targetWidth) }

  val dragging = fingerCenterX != null
  val tl = if (fingerCenterX != null) fingerCenterX - targetWidth / 2f else targetLeft
  val tr = tl + targetWidth

  LaunchedEffect(tl, tr, reduced, dragging) {
    val currentCenter = (left.value + right.value) / 2f
    state.movingRight = (tl + tr) / 2f >= currentCenter
    state.refWidth = max(tr - tl, state.prevTargetWidth)
    state.prevTargetWidth = tr - tl

    if (reduced) {
      left.snapTo(tl)
      right.snapTo(tr)
    } else {
      // Leading edge quick, trailing edge lazy. While dragging both stay tight on the finger.
      val fast = if (dragging) 1800f else 900f
      val slow = if (dragging) 1500f else 330f
      val lead = spring<Float>(dampingRatio = 0.72f, stiffness = fast)
      val trail = spring<Float>(dampingRatio = 0.82f, stiffness = slow)
      val rightLeads = state.movingRight
      launch { right.animateTo(tr, if (rightLeads) lead else trail) }
      launch { left.animateTo(tl, if (rightLeads) trail else lead) }
    }
  }

  Spacer(
    modifier.drawBehind {
      var l = left.value
      var r = right.value
      val ref = if (state.refWidth > 0f) state.refWidth else (r - l)
      val maxWidth = ref * (1f + JELLY_MAX_STRETCH)
      if (r - l > maxWidth) {
        if (state.movingRight) l = r - maxWidth else r = l + maxWidth
      }
      val w = r - l
      if (w <= 0f || ref <= 0f) return@drawBehind

      val stretch = ((w / ref - 1f) / JELLY_MAX_STRETCH).coerceIn(0f, 1f)
      val fullHeight = if (height.isSpecified) height.toPx() else size.height
      val h = fullHeight * (1f - JELLY_MAX_SQUASH * stretch)
      val top = (size.height - h) / 2f
      val radius = if (cornerRadius.isSpecified) cornerRadius.toPx() else h / 2f
      drawRoundRect(
        color = color,
        topLeft = Offset(l, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(min(radius, h / 2f)),
      )
    },
  )
}
