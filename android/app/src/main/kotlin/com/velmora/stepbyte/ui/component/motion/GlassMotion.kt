/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.velmora.stepbyte.ui.component.motion

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import com.velmora.stepbyte.ui.component.LocalGlassEffectConfig
import kotlin.math.abs
import kotlinx.coroutines.launch

/** How far a glass element swells while a finger is on it. */
private const val GLASS_PRESS_SCALE = 1.06f

/** The soft light that follows the finger: peak alpha and radius as a share of the short side. */
private const val GLASS_HIGHLIGHT_ALPHA = 0.18f
private const val GLASS_HIGHLIGHT_RADIUS = 0.6f

/**
 * True when the user turned system animations off (Settings.Global.ANIMATOR_DURATION_SCALE == 0).
 * Every glass motion in this package falls back to fades or instant changes then.
 */
@Composable
fun rememberReducedMotion(): Boolean {
  val context = LocalContext.current
  return remember(context) {
    try {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      ) == 0f
    } catch (e: Exception) {
      false
    }
  }
}

/**
 * iOS 26 style press response for glass: the element swells to about 1.06 with a bouncy spring, and
 * a soft white radial highlight follows the finger inside [shape], fading out on release. It
 * settles back with a springier spring than it went out with.
 *
 * It listens to [interactionSource] (pass the one your clickable uses) and watches pointer events
 * on the initial pass without consuming them, so it never steals a click or a drag. Does nothing
 * unless a glass look is on ([LocalGlassEffectConfig]'s globalEnabled) and [enabled] is true.
 *
 * [shape] only matters for the highlight: pass the element's own shape so the light stays inside
 * it. Place this modifier outside the element's clip and background so the whole thing scales.
 */
fun Modifier.glassPress(
  interactionSource: InteractionSource,
  enabled: Boolean = true,
  shape: Shape = RectangleShape,
): Modifier = composed {
  val active = enabled && LocalGlassEffectConfig.current.globalEnabled
  val reduced = rememberReducedMotion()
  val pressed by interactionSource.collectIsPressedAsState()
  val scale = remember { Animatable(1f) }
  val glow = remember { Animatable(0f) }
  var touch by remember { mutableStateOf(Offset.Unspecified) }
  val isDown = pressed && active

  LaunchedEffect(isDown, reduced) {
    if (isDown) {
      launch { glow.animateTo(1f, tween(if (reduced) 0 else 110)) }
      if (!reduced) {
        scale.animateTo(
          GLASS_PRESS_SCALE,
          spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        )
      }
    } else {
      launch { glow.animateTo(0f, tween(if (reduced) 0 else 320)) }
      scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessLow))
    }
  }

  if (!active) {
    Modifier
  } else {
    Modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
      }
      .pointerInput(Unit) {
        // Look only, never consume: the real click handler still gets every event.
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val down = event.changes.firstOrNull { it.pressed }
            if (down != null) touch = down.position
          }
        }
      }
      .drawWithContent {
        drawContent()
        val g = glow.value
        if (g > 0.01f && touch.isSpecified) {
          val radius = size.minDimension * GLASS_HIGHLIGHT_RADIUS
          if (radius > 0f) {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(
              outline = outline,
              brush =
                Brush.radialGradient(
                  colors =
                    listOf(
                      Color.White.copy(alpha = GLASS_HIGHLIGHT_ALPHA * g),
                      Color.Transparent,
                    ),
                  center = touch,
                  radius = radius,
                ),
            )
          }
        }
      }
  }
}

/**
 * Feeds [interactionSource] with press and release events by watching the pointer on the initial
 * pass, without consuming anything. Use it when the thing you want to animate has no clickable of
 * its own to share a source with (the mini player pill, whose click lives in the bottom sheet).
 */
fun Modifier.passivePress(interactionSource: MutableInteractionSource): Modifier =
  pointerInput(interactionSource) {
    awaitPointerEventScope {
      var press: PressInteraction.Press? = null
      while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val first = event.changes.firstOrNull()
        val down = event.changes.any { it.pressed }
        val current = press
        if (down && current == null && first != null) {
          val p = PressInteraction.Press(first.position)
          press = p
          interactionSource.tryEmit(p)
        } else if (!down && current != null) {
          interactionSource.tryEmit(PressInteraction.Release(current))
          press = null
        }
      }
    }
  }

/**
 * [glassPress] for elements that don't expose an interaction source: it listens to the pointer
 * itself ([passivePress]) and never consumes, so clicks and swipes on the element still work.
 */
fun Modifier.glassTouch(enabled: Boolean = true, shape: Shape = RectangleShape): Modifier =
  composed {
    val source = remember { MutableInteractionSource() }
    Modifier.passivePress(source).glassPress(source, enabled, shape)
  }

/**
 * Reports the finger's x (in this node's own coordinates) while it is held down and has moved
 * more than a couple of touch slops sideways, and null when it lifts. It never consumes events, so
 * taps and clicks underneath behave exactly as before. Used to let the tab capsule follow a drag.
 */
fun Modifier.trackFingerX(enabled: Boolean = true, onX: (Float?) -> Unit): Modifier = composed {
  val slop = LocalViewConfiguration.current.touchSlop
  val latest = rememberUpdatedState(onX)
  if (!enabled) {
    Modifier
  } else {
    Modifier.pointerInput(slop) {
      awaitPointerEventScope {
        var startX = Float.NaN
        var dragging = false
        while (true) {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          val c = event.changes.firstOrNull { it.pressed }
          if (c == null) {
            if (dragging) latest.value(null)
            startX = Float.NaN
            dragging = false
          } else {
            if (startX.isNaN()) startX = c.position.x
            if (!dragging && abs(c.position.x - startX) > slop * 2f) dragging = true
            if (dragging) latest.value(c.position.x)
          }
        }
      }
    }
  }
}

/**
 * Entrance for glass sheets, dialogs and menus: scales up from 0.92 and fades in with a spring,
 * growing out of the top centre like a menu dropping from its anchor. Does nothing unless a glass
 * look is on. With reduced motion it is a short fade and no scale.
 */
fun Modifier.glassAppear(enabled: Boolean = true): Modifier = composed {
  val active = enabled && LocalGlassEffectConfig.current.globalEnabled
  val reduced = rememberReducedMotion()
  val progress = remember { Animatable(if (active) 0f else 1f) }

  LaunchedEffect(active, reduced) {
    if (!active) {
      progress.snapTo(1f)
    } else if (reduced) {
      progress.animateTo(1f, tween(150))
    } else {
      progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
    }
  }

  if (!active) {
    Modifier
  } else {
    Modifier.graphicsLayer {
      val p = progress.value
      val s = if (reduced) 1f else 0.92f + 0.08f * p
      scaleX = s
      scaleY = s
      alpha = p.coerceIn(0f, 1f)
      transformOrigin = TransformOrigin(0.5f, 0f)
    }
  }
}
