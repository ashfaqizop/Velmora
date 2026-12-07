// SPDX-License-Identifier: GPL-3.0-or-later
// Small pieces the Wrapped screens share: motion helpers, the signed-in person,
// and the look a preset gives text.

package com.velmora.stepbyte.velmora.wrapped.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.velmora.stepbyte.velmora.account.AccountAvatar
import com.velmora.stepbyte.velmora.account.AccountState
import com.velmora.stepbyte.velmora.account.Profile
import com.velmora.stepbyte.velmora.account.VelmoraAccount
import com.velmora.stepbyte.velmora.wrapped.Period
import com.velmora.stepbyte.velmora.wrapped.Preset
import kotlinx.coroutines.delay
import java.text.NumberFormat

/** True when the system "remove animations" setting is on. */
@Composable
fun rememberReducedMotion(): Boolean {
  val context = LocalContext.current
  return remember {
    try {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    } catch (e: Exception) {
      false
    }
  }
}

/** Where a notice or a Home card says which period to open (the route only carries the side). */
object WrappedHandoff {
  @Volatile var period: Period? = null
}

/** The person on the cards: their name, and their avatar when signed in. */
class WrappedMe(val name: String, val username: String?, val profile: Profile?)

@Composable
fun rememberWrappedMe(): WrappedMe {
  val state by VelmoraAccount.state.collectAsState()
  val signed = state as? AccountState.SignedIn
  return remember(signed?.profile) {
    val p = signed?.profile
    WrappedMe(p?.displayName?.ifBlank { null } ?: "You", p?.username?.ifBlank { null }, p)
  }
}

@Composable
fun MeAvatar(me: WrappedMe, size: Dp, tint: Color = Color.White) {
  val p = me.profile
  if (p != null) {
    AccountAvatar(p, size = size)
  } else {
    Box(Modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
      Icon(Icons.Rounded.Person, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.6f))
    }
  }
}

/** Fades and slides its content in after [delayMs]; shows it at once when [animate] is false. */
@Composable
fun Reveal(
  delayMs: Int,
  animate: Boolean,
  modifier: Modifier = Modifier,
  y: Dp = 14.dp,
  scaleFrom: Float = 1f,
  durationMs: Int = 650,
  content: @Composable () -> Unit,
) {
  val p = remember { Animatable(if (animate) 0f else 1f) }
  LaunchedEffect(Unit) {
    if (animate) {
      delay(delayMs.toLong())
      p.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
    }
  }
  val yPx = with(LocalDensity.current) { y.toPx() }
  Box(
    modifier.graphicsLayer {
      val v = p.value
      alpha = v
      translationY = (1f - v) * yPx
      val s = scaleFrom + (1f - scaleFrom) * v
      scaleX = s
      scaleY = s
    },
  ) {
    content()
  }
}

/** A number that counts up from zero. */
@Composable
fun CountUp(value: Double, durationMs: Int, animate: Boolean, style: TextStyle, modifier: Modifier = Modifier) {
  val p = remember(value, animate) { Animatable(if (animate) 0f else 1f) }
  LaunchedEffect(value, animate) {
    if (animate) p.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
  }
  val fmt = remember { NumberFormat.getIntegerInstance() }
  Text(fmt.format(Math.round(value * p.value)), style = style, modifier = modifier, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
}

/** What a preset does to text: its typefaces, case, tracking and colours. */
class Look(val p: Preset) {
  val ink = Color(p.ink)
  val sub = Color(p.sub)
  val accent = Color(p.accent)
  val panel = Color(p.panel)
  val display: FontFamily = WrappedFonts.family(p.font.display, p.font.weight)
  val body: FontFamily = WrappedFonts.family(p.font.body, 400)
  val mono: FontFamily = WrappedFonts.family(p.font.mono, 500)
  val weight = FontWeight(p.font.weight)
  val italic = if (p.font.italic) FontStyle.Italic else FontStyle.Normal

  fun text(s: String): String = if (p.font.upper) s.uppercase() else s

  fun displayStyle(size: TextUnit, lineHeight: Float = 0.98f, color: Color = ink, shadow: Boolean = true): TextStyle =
    TextStyle(
      fontFamily = display,
      fontWeight = weight,
      fontStyle = italic,
      fontSize = size,
      lineHeight = size * lineHeight,
      letterSpacing = p.font.tracking.em,
      color = color,
      shadow = if (shadow) Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 8f), 28f) else null,
    )

  fun monoStyle(size: TextUnit, color: Color = sub, spacingEm: Float = 0.08f, weight: FontWeight = FontWeight.Medium): TextStyle =
    TextStyle(fontFamily = mono, fontWeight = weight, fontSize = size, letterSpacing = spacingEm.em, color = color)

  fun bodyStyle(size: TextUnit, color: Color = sub, weight: FontWeight = FontWeight.Normal): TextStyle =
    TextStyle(fontFamily = body, fontWeight = weight, fontSize = size, lineHeight = size * 1.45f, color = color)
}
