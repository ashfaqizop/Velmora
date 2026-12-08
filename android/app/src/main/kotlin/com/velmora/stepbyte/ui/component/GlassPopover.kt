package com.velmora.stepbyte.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.velmora.stepbyte.ui.component.motion.glassAppear

/**
 * A small glass card that opens next to whatever it is composed beside (put it in the same Box as
 * the button), instead of a bottom sheet. Glass colour, 24dp corners, a thin rim and a soft shadow;
 * it scales up from 0.92 and fades in ([glassAppear]). Use only when [glassOn].
 */
@Composable
fun GlassPopover(
  expanded: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  width: Dp = 260.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  if (!expanded) return
  val ink = glassContentColor()
  val shape = RoundedCornerShape(24.dp)
  val margin = 16.dp
  val marginPx = with(LocalDensity.current) { margin.roundToPx() }
  val provider =
    androidx.compose.runtime.remember(marginPx) {
      object : PopupPositionProvider {
        override fun calculatePosition(
          anchorBounds: IntRect,
          windowSize: IntSize,
          layoutDirection: LayoutDirection,
          popupContentSize: IntSize,
        ): IntOffset {
          // Start-aligned under the anchor (the margin is the room the shadow needs), flipped above
          // when it would run off the bottom, and kept inside the window.
          val x = (anchorBounds.left - marginPx).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
          val below = anchorBounds.bottom - marginPx
          val above = anchorBounds.top - popupContentSize.height + marginPx
          val y = if (below + popupContentSize.height <= windowSize.height) below else above
          return IntOffset(x, y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)))
        }
      }
    }
  Popup(
    popupPositionProvider = provider,
    onDismissRequest = onDismiss,
    properties = PopupProperties(focusable = true),
  ) {
    Box(Modifier.padding(margin).glassAppear()) {
      Column(
        modifier
          .width(width)
          .shadow(16.dp, shape, clip = false)
          .clip(shape)
          .background(glassSheetContainer(androidx.compose.ui.graphics.Color.Transparent))
          .border(0.6.dp, ink.copy(alpha = 0.16f), shape)
          .padding(vertical = 8.dp),
      ) {
        CompositionLocalProvider(LocalContentColor provides ink) { content() }
      }
    }
  }
}

/** One row of a [GlassPopover]: label on the left, an optional icon on the right. */
@Composable
fun GlassPopoverItem(
  onClick: () -> Unit,
  trailing: (@Composable () -> Unit)? = null,
  text: @Composable () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.weight(1f)) { text() }
    if (trailing != null) trailing()
  }
}
