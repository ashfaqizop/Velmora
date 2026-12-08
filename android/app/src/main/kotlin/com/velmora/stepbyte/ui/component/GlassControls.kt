/** Velmora: iOS 26 style glass controls (buttons, switches, sliders, segmented controls). */
package com.velmora.stepbyte.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.velmora.stepbyte.ui.component.motion.glassPress

/** The four button looks on glass. */
enum class GlassButtonStyle {
  /** Clear glass pill, neutral label. */
  GLASS,
  /** Solid accent pill: the primary action. */
  FILLED,
  /** Clear glass pill, accent label. */
  TINTED,
  /** Clear glass pill, error label. */
  DESTRUCTIVE,
}

/** Button colours for [style]. With glass off these are the Material defaults. */
@Composable
fun glassButtonColors(style: GlassButtonStyle = GlassButtonStyle.GLASS): ButtonColors {
  if (!glassOn()) {
    return when (style) {
      GlassButtonStyle.FILLED -> ButtonDefaults.buttonColors()
      GlassButtonStyle.GLASS -> ButtonDefaults.filledTonalButtonColors()
      GlassButtonStyle.TINTED -> ButtonDefaults.filledTonalButtonColors(contentColor = MaterialTheme.colorScheme.primary)
      GlassButtonStyle.DESTRUCTIVE -> ButtonDefaults.filledTonalButtonColors(contentColor = MaterialTheme.colorScheme.error)
    }
  }
  val ink = glassContentColor()
  return when (style) {
    GlassButtonStyle.FILLED ->
      ButtonDefaults.buttonColors(
        containerColor = glassPrimaryFill(),
        contentColor = MaterialTheme.colorScheme.onPrimary,
        disabledContainerColor = glassPrimaryFill().copy(alpha = 0.35f),
        disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
      )
    else -> {
      val text =
        when (style) {
          GlassButtonStyle.TINTED -> MaterialTheme.colorScheme.primary
          GlassButtonStyle.DESTRUCTIVE -> MaterialTheme.colorScheme.error
          else -> ink
        }
      ButtonDefaults.buttonColors(
        containerColor = Color.Transparent,
        contentColor = text,
        disabledContainerColor = Color.Transparent,
        disabledContentColor = text.copy(alpha = 0.4f),
      )
    }
  }
}

/** The glass behind and the press response on top of a button; no-op with glass off. */
@Composable
fun Modifier.glassButton(style: GlassButtonStyle, interactionSource: MutableInteractionSource): Modifier {
  if (!glassOn()) return this
  val base = if (style == GlassButtonStyle.FILLED) this else this.glassPanel(CircleShape, lens = true)
  return base.glassPress(interactionSource, shape = CircleShape)
}

/**
 * A button that is a Material [Button] with glass off and a pill (glass, or solid accent for
 * [GlassButtonStyle.FILLED]) with glass on. [colors] and [shape] only apply with glass off.
 */
@Composable
fun GlassButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  style: GlassButtonStyle = GlassButtonStyle.FILLED,
  enabled: Boolean = true,
  shape: Shape? = null,
  colors: ButtonColors? = null,
  content: @Composable RowScope.() -> Unit,
) {
  val source = remember { MutableInteractionSource() }
  val glass = glassOn()
  Button(
    onClick = onClick,
    modifier = modifier.glassButton(style, source),
    enabled = enabled,
    shape = if (glass) CircleShape else (shape ?: ButtonDefaults.shape),
    colors = if (glass) glassButtonColors(style) else (colors ?: glassButtonColors(style)),
    elevation = if (glass) null else ButtonDefaults.buttonElevation(),
    interactionSource = source,
    content = content,
  )
}

private val GlassTrackAlpha = 0.18f

/** Switch colours on glass: solid accent when on, a translucent track when off, white thumb. */
@Composable
fun glassSwitchColors(): SwitchColors {
  val off = glassContentColor().copy(alpha = GlassTrackAlpha)
  val accent = MaterialTheme.colorScheme.primary
  return SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = accent,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Color.White,
    uncheckedTrackColor = off,
    uncheckedBorderColor = Color.Transparent,
  )
}

/** Slider colours on glass: white active track in dark themes, accent in light; white thumb. */
@Composable
fun glassSliderColors(): SliderColors {
  val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  return SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = if (dark) Color.White else MaterialTheme.colorScheme.primary,
    inactiveTrackColor = glassContentColor().copy(alpha = GlassTrackAlpha),
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
  )
}

/** Material [Switch] that uses [glassSwitchColors] whenever glass is on (even over given colours). */
@Composable
fun VSwitch(
  checked: Boolean,
  onCheckedChange: ((Boolean) -> Unit)?,
  modifier: Modifier = Modifier,
  thumbContent: (@Composable () -> Unit)? = null,
  enabled: Boolean = true,
  colors: SwitchColors? = null,
  interactionSource: MutableInteractionSource? = null,
) {
  Switch(
    checked = checked,
    onCheckedChange = onCheckedChange,
    modifier = modifier,
    thumbContent = thumbContent,
    enabled = enabled,
    colors = if (glassOn()) glassSwitchColors() else (colors ?: SwitchDefaults.colors()),
    interactionSource = interactionSource,
  )
}

/** Material [Slider] that picks up [glassSliderColors] when glass is on and no colours are given. */
@Composable
fun VSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  onValueChangeFinished: (() -> Unit)? = null,
  colors: SliderColors? = null,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
  steps: Int = 0,
) {
  Slider(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    enabled = enabled,
    valueRange = valueRange,
    steps = steps,
    onValueChangeFinished = onValueChangeFinished,
    colors = colors ?: if (glassOn()) glassSliderColors() else SliderDefaults.colors(),
    interactionSource = interactionSource,
  )
}

/** Segmented control colours on glass: no fill or border except the selected neutral capsule. */
@Composable
fun glassSegmentedColors(): SegmentedButtonColors =
  SegmentedButtonDefaults.colors(
    activeContainerColor = glassSelectedFill(),
    activeContentColor = glassOnSelected(),
    activeBorderColor = Color.Transparent,
    inactiveContainerColor = Color.Transparent,
    inactiveContentColor = glassContentColor(),
    inactiveBorderColor = Color.Transparent,
  )

/** No border between segments. */
fun glassSegmentBorder(): BorderStroke = BorderStroke(0.dp, Color.Transparent)

/** The glass pill the whole segmented row sits on (with glass off, no change). */
@Composable
fun Modifier.glassSegmentTrack(): Modifier = if (glassOn()) this.glassPanel(CircleShape) else this
