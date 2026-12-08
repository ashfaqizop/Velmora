package com.velmora.stepbyte.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.velmora.stepbyte.ui.utils.scrollToOnHighlight

@Composable
fun Material3SettingsGroup(
  title: String? = null,
  compact: Boolean = false,
  scrollState: ScrollState? = null,
  items: List<Material3SettingsItem>,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    title?.let {
      Text(
        text = it.uppercase(),
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
          ),
        color =
          if (glassOn()) glassContentColor().copy(alpha = 0.7f)
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
          Modifier.padding(
            bottom = if (compact) 4.dp else 8.dp,
            top = if (compact) 4.dp else 8.dp,
            start = 8.dp,
          ),
      )
    }

    if (glassOn()) {
      // One glass panel for the whole group, rows inside separated by hairlines (iOS grouped list).
      val glassInk = glassContentColor()
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .animateContentSize()
            .glassPanel(shape = RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp)),
      ) {
        items.forEachIndexed { index, item ->
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .background(if (item.isHighlighted) glassInk.copy(alpha = 0.14f) else Color.Transparent),
          ) {
            Material3SettingsItemRow(item = item, compact = compact, scrollState = scrollState)
          }
          if (index < items.size - 1) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(start = if (compact) 14.dp else 20.dp)
                  .height(0.5.dp)
                  .background(glassInk.copy(alpha = 0.12f)),
            )
          }
        }
      }
      return@Column
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      items.forEachIndexed { index, item ->
        val shape =
          when {
            items.size == 1 -> RoundedCornerShape(24.dp)
            index == 0 ->
              RoundedCornerShape(
                topStart = 24.dp,
                topEnd = 24.dp,
                bottomStart = 4.dp,
                bottomEnd = 4.dp,
              )
            index == items.size - 1 ->
              RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 4.dp,
                bottomStart = 24.dp,
                bottomEnd = 24.dp,
              )
            else -> RoundedCornerShape(4.dp)
          }

        val glass = glassOn()
        val glassInk = glassContentColor()
        Card(
          modifier =
            Modifier.fillMaxWidth()
              .animateContentSize()
              .then(if (glass) Modifier.glassPanel(shape = shape, edges = false) else Modifier),
          shape = shape,
          colors =
            if (glass) {
              CardDefaults.cardColors(
                containerColor =
                  if (item.isHighlighted) glassInk.copy(alpha = 0.14f) else Color.Transparent,
                contentColor = glassInk,
              )
            } else {
              CardDefaults.cardColors(
                containerColor =
                  if (item.isHighlighted) MaterialTheme.colorScheme.surfaceVariant
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
              )
            },
          elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
          Material3SettingsItemRow(item = item, compact = compact, scrollState = scrollState)
        }
      }
    }
  }
}

@Composable
private fun Material3SettingsItemRow(
  item: Material3SettingsItem,
  compact: Boolean = false,
  scrollState: ScrollState? = null,
) {
  val ink = if (glassOn()) glassContentColor() else MaterialTheme.colorScheme.onSurface
  val inkVariant =
    if (glassOn()) glassContentColor().copy(alpha = 0.7f)
    else MaterialTheme.colorScheme.onSurfaceVariant
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(
          enabled = item.enabled && item.onClick != null,
          onClick = { item.onClick?.invoke() },
        )
        .then(
          if (scrollState != null) Modifier.scrollToOnHighlight(scrollState, item.isHighlighted)
          else Modifier,
        )
        .padding(
          horizontal = if (compact) 14.dp else 20.dp,
          vertical = if (compact) 10.dp else 16.dp,
        ),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (item.customIcon != null) {
      Box(
        modifier =
          Modifier.size(if (compact) 34.dp else 40.dp)
            .clip(item.iconShape ?: RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        item.customIcon.invoke()
      }
      Spacer(modifier = Modifier.width(if (compact) 14.dp else 20.dp))
    } else
      item.icon?.let { icon ->
        Box(
          modifier =
            Modifier.size(if (compact) 34.dp else 40.dp)
              .clip(item.iconShape ?: RoundedCornerShape(12.dp)),
          contentAlignment = Alignment.Center,
        ) {
          if (item.showBadge) {
            BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.error) }) {
              if (item.tintIcon) {
                Icon(
                  painter = icon,
                  contentDescription = null,
                  tint =
                    if (!item.enabled) ink.copy(alpha = 0.38f)
                    else if (item.isHighlighted) ink
                    else ink.copy(alpha = 0.8f),
                  modifier = Modifier.size(if (compact) 20.dp else 24.dp),
                )
              } else {
                Image(
                  painter = icon,
                  contentDescription = null,
                  modifier = Modifier.size(if (compact) 34.dp else 40.dp),
                  contentScale = ContentScale.Crop,
                )
              }
            }
          } else {
            if (item.tintIcon) {
              Icon(
                painter = icon,
                contentDescription = null,
                tint =
                  if (!item.enabled) ink.copy(alpha = 0.38f)
                  else if (item.isHighlighted) ink
                  else ink.copy(alpha = 0.8f),
                modifier = Modifier.size(if (compact) 20.dp else 24.dp),
              )
            } else {
              Image(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 34.dp else 40.dp),
                contentScale = ContentScale.Crop,
              )
            }
          }
        }

        Spacer(modifier = Modifier.width(if (compact) 12.dp else 16.dp))
      }

    Column(modifier = Modifier.weight(1f)) {
      ProvideTextStyle(
        MaterialTheme.typography.titleMedium.copy(
          color =
            if (!item.enabled) ink.copy(alpha = 0.38f)
            else ink,
        ),
      ) {
        item.title()
      }

      item.description?.let { desc ->
        Spacer(modifier = Modifier.height(2.dp))
        ProvideTextStyle(
          MaterialTheme.typography.bodyMedium.copy(
            color =
              if (!item.enabled) ink.copy(alpha = 0.38f)
              else inkVariant,
          ),
        ) {
          desc()
        }
      }
    }

    item.trailingContent?.let { trailing ->
      Spacer(modifier = Modifier.width(8.dp))
      trailing()
    }
  }
}

data class Material3SettingsItem(
  val icon: Painter? = null,
  val customIcon: (@Composable () -> Unit)? = null,
  val title: @Composable () -> Unit,
  val description: (@Composable () -> Unit)? = null,
  val trailingContent: (@Composable () -> Unit)? = null,
  val showBadge: Boolean = false,
  val isHighlighted: Boolean = false,
  val tintIcon: Boolean = true,
  val iconShape: Shape? = null,
  val enabled: Boolean = true,
  val onClick: (() -> Unit)? = null,
)
