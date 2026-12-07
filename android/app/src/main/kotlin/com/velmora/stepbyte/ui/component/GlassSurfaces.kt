package com.velmora.stepbyte.ui.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Small helpers screens use to step aside for glass: a screen's own opaque background becomes
 * clear (so the [com.velmora.stepbyte.ui.component.glass.GlassScreen] backdrop shows), and its top
 * bar turns into a glass strip. With glass off they hand back exactly what they were given.
 */

/** [normal] when glass is off, fully clear when it is on. */
@Composable
fun glassClear(normal: Color): Color = if (glassOn()) Color.Transparent else normal

/** Top bar colours: the given [normal] ones, or clear bar with glass-readable ink when glass is on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassTopBarColors(
  normal: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
): TopAppBarColors {
  if (!glassOn()) return normal
  val ink = glassContentColor()
  return TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = Color.Transparent,
    navigationIconContentColor = ink,
    titleContentColor = ink,
    actionIconContentColor = ink,
  )
}

/** A flat glass strip behind a top bar. No-op when glass is off. */
@Composable
fun Modifier.glassBar(): Modifier =
  if (glassOn()) glassPanel(RoundedCornerShape(0.dp), edges = false) else this
