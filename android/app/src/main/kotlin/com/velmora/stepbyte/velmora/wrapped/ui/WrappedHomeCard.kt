// SPDX-License-Identifier: GPL-3.0-or-later
// The card on Velmora's Home when a new Wrapped is ready. It goes once opened
// or dismissed.

package com.velmora.stepbyte.velmora.wrapped.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.velmora.stepbyte.velmora.wrapped.WrappedLog
import kotlinx.coroutines.launch

@Composable
fun WrappedHomeCard(navController: NavController) {
  val tick by WrappedLog.changed.collectAsState()
  var item by remember { mutableStateOf<ReadyItem?>(null) }
  val scope = rememberCoroutineScope()
  LaunchedEffect(tick) { item = runCatching { WrappedLoader.ready() }.getOrNull() }
  val r = item ?: return
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.secondaryContainer,
    onClick = {
      scope.launch { WrappedLoader.markSeen(r.range) }
      WrappedHandoff.period = r.period
      item = null
      navController.navigate("velmora/wrapped/" + r.side.kind) { launchSingleTop = true }
    },
  ) {
    Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
      Column(Modifier.weight(1f)) {
        Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(r.range.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f))
      }
      IconButton(onClick = {
        scope.launch { WrappedLoader.markSeen(r.range) }
        item = null
      }) {
        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.onSecondaryContainer)
      }
    }
  }
}
