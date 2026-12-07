// SPDX-License-Identifier: GPL-3.0-or-later
// The design picker and the export sheet.

package com.velmora.stepbyte.velmora.wrapped.ui

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velmora.stepbyte.velmora.wrapped.BgKind
import com.velmora.stepbyte.velmora.wrapped.PRESETS
import com.velmora.stepbyte.velmora.wrapped.Preset
import com.velmora.stepbyte.velmora.wrapped.share.ShareSize
import com.velmora.stepbyte.velmora.wrapped.share.WrappedShare
import com.velmora.stepbyte.velmora.wrapped.Card as StoryCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun swatchColor(hex: String): Color = Color(android.graphics.Color.parseColor(hex))

private fun lookBrush(p: Preset): Brush {
  val c = p.swatch.map { swatchColor(it) }
  return when (p.bg) {
    BgKind.HEATWAVE -> Brush.verticalGradient(c.reversed())
    BgKind.SILK -> Brush.linearGradient(listOf(c[0], c[1], c[2], c[1], c[0], c[2], c[3]))
    BgKind.ASCII -> Brush.radialGradient(listOf(c[2], c[1], c[0]))
  }
}

/** Picks one of the nine designs, grouped by background. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WrappedPresetSheet(current: Preset, onPick: (Preset) -> Unit, onDismiss: () -> Unit) {
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Text("Choose a design", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text("Each one changes the background, the type and the colours, and the share images follow.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      listOf(BgKind.HEATWAVE to "Heatwave", BgKind.ASCII to "Gradient ASCII", BgKind.SILK to "Silk").forEach { (kind, name) ->
        Text(name.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        PRESETS.filter { it.bg == kind }.chunked(2).forEach { pair ->
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pair.forEach { p -> PresetTile(p, p.id == current.id, Modifier.weight(1f)) { onPick(p) } }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun PresetTile(p: Preset, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val look = remember(p) { Look(p) }
  val shape = RoundedCornerShape(18.dp)
  Column(modifier.clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(
      Modifier.fillMaxWidth().height(96.dp).clip(shape).background(lookBrush(p))
        .border(if (on) 2.dp else 1.dp, if (on) look.accent else Color.White.copy(alpha = 0.15f), shape),
      contentAlignment = Alignment.Center,
    ) {
      Text(look.text(p.name), style = look.displayStyle(26.sp, 1f))
      if (on) {
        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = look.accent, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp))
      }
    }
    Text(p.blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

/** Saves or shares one card as an image, at three sizes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WrappedExportSheet(
  cards: List<StoryCard>,
  index: Int,
  preset: Preset,
  rangeLabel: String,
  brand: String,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var size by remember { mutableStateOf(ShareSize.PORTRAIT) }
  var which by remember { mutableStateOf(index.coerceIn(0, cards.lastIndex)) }
  var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
  var busy by remember { mutableStateOf(false) }

  LaunchedEffect(size, which, preset.id) {
    bitmap = null
    bitmap = runCatching {
      withContext(Dispatchers.Default) { WrappedShare.render(context, cards[which], preset, size, which, cards.size, rangeLabel) }
    }.getOrNull()
  }

  val fileName = "$brand $rangeLabel ${which + 1}"

  fun save() {
    val b = bitmap ?: return
    scope.launch {
      busy = true
      val uri = WrappedShare.saveToPictures(context, b, fileName)
      busy = false
      Toast.makeText(context, if (uri != null) "Saved to Pictures/Velmora" else "Couldn't save the image", Toast.LENGTH_SHORT).show()
    }
  }

  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
    if (ok) save() else Toast.makeText(context, "Allow storage access to save the image", Toast.LENGTH_SHORT).show()
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Text("Export", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      if (cards.size > 1 && index != cards.lastIndex) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(selected = which == index, onClick = { which = index }, label = { Text("This card") })
          FilterChip(selected = which == cards.lastIndex, onClick = { which = cards.lastIndex }, label = { Text("Summary") })
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ShareSize.entries.forEach { s ->
          FilterChip(
            selected = size == s,
            onClick = { size = s },
            label = { Text(when (s) { ShareSize.PORTRAIT -> "Story 9:16"; ShareSize.LANDSCAPE -> "Wide 16:9"; ShareSize.SQUARE -> "Square" }) },
          )
        }
      }
      Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b == null) CircularProgressIndicator()
        else Image(b.asImageBitmap(), contentDescription = "Preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(12.dp)))
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = {
            if (WrappedShare.needsLegacyStoragePermission(context)) permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else save()
          },
          enabled = bitmap != null && !busy,
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("  Save")
        }
        Button(
          onClick = {
            val b = bitmap ?: return@Button
            scope.launch(Dispatchers.IO) { WrappedShare.share(context, b, fileName) }
          },
          enabled = bitmap != null && !busy,
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("  Share")
        }
      }
    }
  }
}
