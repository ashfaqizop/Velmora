package com.velmora.stepbyte.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** The gap a floating glass sheet keeps from the left, right and bottom edges of the screen. */
private val FloatInset = 10.dp

/** Corner radius of a glass sheet. */
private val SheetCorner = 32.dp

/** The shape and modifier a [ModalBottomSheet][androidx.compose.material3.ModalBottomSheet] takes. */
@Stable
class GlassSheetLook(val shape: Shape, val modifier: Modifier)

/**
 * iOS 26 sheets float: while a sheet is not fully expanded it is inset 10dp from the left, right and
 * bottom with all four corners round, and when it is dragged to full height it attaches (edge to
 * edge, top corners only). Pass [GlassSheetLook.shape] to `shape` and [GlassSheetLook.modifier] to
 * `modifier` of the sheet. With glass off this returns [normalShape] and [base] untouched.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberGlassSheetLook(
  sheetState: SheetState,
  normalShape: Shape = BottomSheetDefaults.ExpandedShape,
  base: Modifier = Modifier,
): GlassSheetLook {
  val glass = glassOn()
  var heightPx by remember { mutableIntStateOf(0) }
  val screenPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
  if (!glass) return GlassSheetLook(normalShape, base)
  val attached = sheetState.targetValue == SheetValue.Expanded && heightPx >= screenPx * 0.86f
  val shape: Shape =
    if (attached) RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner)
    else RoundedCornerShape(SheetCorner)
  val modifier =
    base
      .then(
        if (attached) Modifier
        else Modifier.padding(start = FloatInset, end = FloatInset, bottom = FloatInset),
      )
      .onSizeChanged { heightPx = it.height }
  return GlassSheetLook(shape, modifier)
}

/** The shape alone, for sheets that have no [SheetState] to watch: floating, all corners round. */
fun glassSheetShape(): Shape = RoundedCornerShape(SheetCorner)

/** Drag handle for glass sheets: a short pill in the glass ink at about a third opacity. */
@Composable
fun GlassSheetHandle() {
  Box(
    Modifier.padding(vertical = 10.dp)
      .size(width = 36.dp, height = 5.dp)
      .clip(RoundedCornerShape(50))
      .background(glassContentColor().copy(alpha = 0.35f)),
  )
}

/** Round glass close button for the top right of a sheet: 36dp circle, thin rim, an X in the glass ink. */
@Composable
fun GlassCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
  val ink = glassContentColor()
  Box(
    modifier
      .size(36.dp)
      .clip(CircleShape)
      .background(glassSelectedFill())
      .border(0.6.dp, ink.copy(alpha = 0.16f), CircleShape)
      .clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ink, modifier = Modifier.size(18.dp))
  }
}
