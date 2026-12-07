package com.velmora.stepbyte.velmora.downloads

import androidx.compose.foundation.background
import com.velmora.stepbyte.velmora.screens.glassFill
import com.velmora.stepbyte.velmora.screens.glassInk
import com.velmora.stepbyte.velmora.screens.glassIf
import com.velmora.stepbyte.velmora.screens.mutedInk
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.velmora.stepbyte.velmora.library.VelmoraLibrary
import com.velmora.stepbyte.velmora.player.VideoSession
import com.velmora.stepbyte.velmora.shell.Brand

/** The saved page for a group of downloads (one title), if there is one. */
internal fun pageOf(group: List<DownloadItem>, saved: List<DownloadMeta.Saved>): DownloadMeta.Saved? {
  val first = group.first()
  val label = DownloadMeta.labelFor(first.titleValue, first.record.season != null)
  return saved.firstOrNull { it.label == label && !it.missing }
}

private fun groupSize(g: List<DownloadItem>) = g.sumOf { it.record.size }

private fun groupLine(g: List<DownloadItem>): String {
  val first = g.first()
  val n = if (first.record.season != null) (if (g.size == 1) "1 episode" else "${g.size} episodes") + " · " else ""
  return n + VelmoraDownloads.human(groupSize(g))
}

/** The latest title, big, with its saved backdrop. */
@Composable
internal fun TitleHero(group: List<DownloadItem>, page: DownloadMeta.Saved, onOpen: () -> Unit, modifier: Modifier = Modifier) {
  val d = group.first()
  Surface(shape = RoundedCornerShape(26.dp), color = glassFill(MaterialTheme.colorScheme.surfaceContainer), contentColor = glassInk(MaterialTheme.colorScheme.onSurface), modifier = (modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().clickable(onClick = onOpen)).glassIf(RoundedCornerShape(26.dp))) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
      AsyncImage(model = page.backdrop ?: page.poster ?: d.titleValue.backdrop ?: d.titleValue.poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))))
      Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
        Text("Latest", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
        Text(d.titleValue.name, fontFamily = Brand.Serif, fontSize = 30.sp, lineHeight = 32.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
          listOfNotNull(d.titleValue.year?.toString(), groupLine(group)).joinToString(" · "),
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.85f),
        )
      }
    }
  }
}

/** Posters in a grid: two across on a phone, more on a tablet. */
internal fun LazyListScope.posterGrid(groups: List<List<DownloadItem>>, saved: List<DownloadMeta.Saved>, columns: Int, onOpen: (List<DownloadItem>) -> Unit) {
  val rows = groups.chunked(columns)
  items(rows, key = { r -> "pg" + VelmoraLibrary.key(r.first().first().title) }) { row ->
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      row.forEach { g -> PosterCard(g, pageOf(g, saved), { onOpen(g) }, Modifier.weight(1f)) }
      repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
  }
}

@Composable
private fun PosterCard(group: List<DownloadItem>, page: DownloadMeta.Saved?, onClick: () -> Unit, modifier: Modifier) {
  val d = group.first()
  Column(modifier.clickable(onClick = onClick)) {
    Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
      AsyncImage(model = page?.poster ?: d.titleValue.poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      if (group.size > 1 || d.record.season != null) {
        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
          Text("${group.size} ep", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
        }
      }
    }
    Text(d.titleValue.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    Text(groupLine(group), style = MaterialTheme.typography.labelSmall, color = mutedInk())
  }
}

/** How many poster columns fit this window. */
@Composable
internal fun posterColumns(): Int {
  val w = LocalConfiguration.current.screenWidthDp
  return if (w < 600) 2 else (w / 180).coerceIn(3, 6)
}

/** One title's page from what's saved on the phone: it needs no internet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OfflineTitleSheet(group: List<DownloadItem>, page: DownloadMeta.Saved?, onDismiss: () -> Unit, onDelete: (List<DownloadItem>) -> Unit, onOpenPage: () -> Unit) {
  val context = LocalContext.current
  val d = group.first()
  val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val episodes = group.sortedWith(compareBy({ it.record.season ?: 0 }, { it.record.episode ?: 0 }))
  com.velmora.stepbyte.velmora.screens.VelmoraSheet(onDismissRequest = onDismiss, sheetState = state) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
      Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        AsyncImage(model = page?.backdrop ?: page?.poster ?: d.titleValue.backdrop ?: d.titleValue.poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.65f))))
      }
      Row(Modifier.padding(horizontal = 20.dp).padding(top = 14.dp)) {
        AsyncImage(
          model = page?.poster ?: d.titleValue.poster,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.width(86.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
          Text(d.titleValue.name, fontFamily = Brand.Serif, fontSize = 28.sp, lineHeight = 30.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
          val facts = listOfNotNull(d.titleValue.year?.toString(), d.titleValue.rating?.let { "%.1f".format(it) }, page?.detail?.runtimeMinutes?.let { "$it min" })
          if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = mutedInk(), modifier = Modifier.padding(top = 4.dp))
          val genres = page?.detail?.genres.orEmpty()
          if (genres.isNotEmpty()) Text(genres.take(4).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = mutedInk())
          Text(groupLine(group), style = MaterialTheme.typography.labelMedium, color = Brand.Blue, modifier = Modifier.padding(top = 4.dp))
        }
      }
      d.titleValue.overview?.takeIf { it.isNotBlank() }?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
      }
      Text("On this phone", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp))
      var lastSeason: Int? = -1
      episodes.forEach { e ->
        val s = e.record.season
        if (s != null && s != lastSeason) {
          Text("Season $s", style = MaterialTheme.typography.labelLarge, color = mutedInk(), modifier = Modifier.padding(start = 20.dp, top = 8.dp))
        }
        lastSeason = s
        Row(
          Modifier.fillMaxWidth().clickable { VideoSession.play(context, e.title, e.record.target) }.padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilledIconButton(
            onClick = { VideoSession.play(context, e.title, e.record.target) },
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
            modifier = Modifier.size(38.dp),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", modifier = Modifier.size(22.dp))
          }
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(episodeLine(e) ?: e.titleValue.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(VelmoraDownloads.human(e.record.size), style = MaterialTheme.typography.labelSmall, color = mutedInk())
            Progressed(e)
          }
          IconButton(onClick = { onDelete(listOf(e)) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(20.dp)) }
        }
      }
      Row(Modifier.padding(horizontal = 12.dp).padding(top = 8.dp)) {
        TextButton(onClick = onOpenPage) { Text("Open title page") }
        if (group.size > 1) TextButton(onClick = { onDelete(group) }) { Text("Delete all ${group.size}", color = MaterialTheme.colorScheme.error) }
      }
      Spacer(Modifier.height(4.dp))
    }
  }
}
