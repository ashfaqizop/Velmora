// SPDX-License-Identifier: GPL-3.0-or-later
// The Wrapped space on Android, ported from desktop's Wrapped.svelte: Wrapped
// (music) and That's a Wrap (watching), each for a week, a month, a year or all
// time, over the background of the design that Wrapped uses. Play your story,
// pick a design, export, and look back through the earlier ones.

package com.velmora.stepbyte.velmora.wrapped.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.velmora.stepbyte.velmora.wrapped.Layout
import com.velmora.stepbyte.velmora.wrapped.PRESETS
import com.velmora.stepbyte.velmora.wrapped.Period
import com.velmora.stepbyte.velmora.wrapped.Preset
import com.velmora.stepbyte.velmora.wrapped.Range
import com.velmora.stepbyte.velmora.wrapped.Side
import com.velmora.stepbyte.velmora.wrapped.Story
import com.velmora.stepbyte.velmora.wrapped.WrappedLog
import com.velmora.stepbyte.velmora.wrapped.isLive
import com.velmora.stepbyte.velmora.wrapped.presetById
import com.velmora.stepbyte.velmora.wrapped.rangeOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class Loaded(val side: Side, val range: Range, val story: Story, val preset: Preset, val earlier: List<Range>) {
  val key get() = side.kind + ":" + range.id
}

private val PERIODS = listOf(Period.WEEK to "Weekly", Period.MONTH to "Monthly", Period.YEAR to "Yearly", Period.ALL to "All time")
private val PanelColor = Color(0x850A0814)
private val PanelBorder = Color.White.copy(alpha = 0.12f)

/** [sideKey] is "music" or "watch". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WrappedScreen(navController: NavController, sideKey: String) {
  val scope = rememberCoroutineScope()
  val reduced = rememberReducedMotion()
  val me = rememberWrappedMe()
  val tick by WrappedLog.changed.collectAsState()

  var sideName by rememberSaveable { mutableStateOf(Side.of(sideKey)?.kind ?: "music") }
  val side = Side.of(sideName) ?: Side.MUSIC
  var periodName by rememberSaveable {
    mutableStateOf((WrappedHandoff.period ?: Period.WEEK).also { WrappedHandoff.period = null }.name)
  }
  val period = Period.valueOf(periodName)
  var picked by remember { mutableStateOf<Range?>(null) }
  var loaded by remember { mutableStateOf<Loaded?>(null) }
  var problem by remember { mutableStateOf<String?>(null) }
  var loading by remember { mutableStateOf(true) }
  var playing by remember { mutableStateOf(false) }
  var designOpen by remember { mutableStateOf(false) }
  var exportIndex by remember { mutableStateOf<Int?>(null) }

  LaunchedEffect(side, period, picked, tick) {
    loading = true
    problem = null
    try {
      val first = WrappedLog.first(side.kind)
      val base = rangeOf(first, period)
      val r = picked ?: base
      val story = WrappedLoader.story(side, r)
      val cur = loaded
      val preset = if (cur != null && cur.key == side.kind + ":" + r.id) cur.preset else WrappedLoader.preset(side, r)
      val earlier = WrappedLoader.earlier(side, base)
      loaded = Loaded(side, r, story, preset, earlier)
      loading = false
    } catch (e: CancellationException) {
      throw e
    } catch (t: Throwable) {
      problem = t.message ?: "Couldn't put this together."
      loading = false
    }
  }

  val fallback = remember(side) { presetById(if (side == Side.MUSIC) "ember" else "velvet") ?: PRESETS.first() }
  val cur = loaded
  val preset = cur?.preset ?: fallback
  val look = remember(preset) { Look(preset) }
  val brand = if (side == Side.MUSIC) "Wrapped" else "That's a Wrap"

  fun pick(p: Preset) {
    val c = loaded ?: return
    loaded = c.copy(preset = p)
    designOpen = false
    scope.launch { WrappedLoader.savePreset(c.side, c.range, p) }
  }

  Box(Modifier.fillMaxSize().background(Color(0xFF06050B))) {
    if (!playing) WrappedBackdrop(preset, 0, !reduced, Modifier.fillMaxSize())
    Box(
      Modifier.fillMaxSize().background(
        Brush.verticalGradient(0f to Color(6, 5, 11).copy(alpha = 0.55f), 0.3f to Color.Transparent, 0.7f to Color.Transparent, 1f to Color(6, 5, 11).copy(alpha = 0.65f)),
      ),
    )

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
      // Top bar: back and the two sides.
      Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).clickable { navController.popBackStack() }, contentAlignment = Alignment.Center) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close Wrapped", tint = Color.White)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
          Row(
            Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            SideTab("Wrapped", Icons.Rounded.GraphicEq, side == Side.MUSIC) { if (side != Side.MUSIC) { sideName = Side.MUSIC.kind; picked = null } }
            SideTab("That's a Wrap", Icons.Rounded.Movie, side == Side.WATCH) { if (side != Side.WATCH) { sideName = Side.WATCH.kind; picked = null } }
          }
        }
        Box(Modifier.size(44.dp))
      }
      // Periods.
      Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PERIODS.forEach { (p, name) ->
          TabPill(name, period == p && picked == null, look) { periodName = p.name; picked = null }
        }
      }

      Box(Modifier.weight(1f).fillMaxWidth()) {
        val c = loaded
        if (c == null) {
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (problem != null) Text(problem ?: "", color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp))
            else CircularProgressIndicator(color = Color.White)
          }
        } else {
          val story = c.story
          val quiet = story.cards.firstOrNull()?.layout == Layout.QUIET
          val summary = story.cards.firstOrNull { it.layout == Layout.SUMMARY }
          val l = remember(c.preset) { Look(c.preset) }
          Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Reveal(0, !reduced, Modifier.fillMaxWidth(), y = 18.dp) {
              Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val live = isLive(c.range) && c.range.period != Period.ALL
                Text((c.range.label + (if (live) " · still filling in" else "")).uppercase(), style = l.monoStyle(12.sp, Color.White.copy(alpha = 0.7f), 0.16f), textAlign = TextAlign.Center)
                val heading = when {
                  c.range.period == Period.ALL -> if (c.side == Side.MUSIC) "All your music" else "Everything you've watched"
                  else -> "Your " + when (c.range.period) {
                    Period.WEEK -> "week"
                    Period.MONTH -> "month"
                    else -> "year"
                  } + " in " + (if (c.side == Side.MUSIC) "music" else "watching")
                }
                Text(l.text(heading), style = l.displayStyle(34.sp, 1f, Color.White), textAlign = TextAlign.Center)
              }
            }

            if (quiet || summary == null) {
              val q = story.cards.firstOrNull()
              Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(wrappedIcon("bedtime"), contentDescription = null, tint = l.accent, modifier = Modifier.size(40.dp))
                  Text(q?.title ?: "Nothing here yet", style = l.bodyStyle(24.sp, Color.White, FontWeight.Bold), textAlign = TextAlign.Center)
                  Text(q?.sub ?: "", style = l.bodyStyle(15.sp, Color.White.copy(alpha = 0.72f)), textAlign = TextAlign.Center)
                }
              }
            } else {
              // The window: who you were, the big number, play and export.
              Reveal(80, !reduced, Modifier.fillMaxWidth(), y = 24.dp) {
                Panel(Modifier.fillMaxWidth()) {
                  Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                      MeAvatar(me, 60.dp)
                      Column {
                        Text(me.name, style = l.bodyStyle(20.sp, Color.White, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        me.username?.let { Text("@$it", style = l.monoStyle(13.sp, Color.White.copy(alpha = 0.6f), 0f)) }
                      }
                    }
                    Text("YOU WERE", style = l.monoStyle(11.sp, Color.White.copy(alpha = 0.55f), 0.16f), modifier = Modifier.padding(top = 18.dp))
                    summary.persona?.let { p ->
                      Text(l.text(p.name), style = l.displayStyle(38.sp, 1f, c.preset.let { Color(it.accent) }, false))
                      Text(p.line, style = l.bodyStyle(15.sp, Color.White.copy(alpha = 0.75f)))
                    }
                    summary.big?.let { b ->
                      Column(Modifier.padding(top = 18.dp)) {
                        CountUp(b.value, 1500, !reduced, l.displayStyle(64.sp, 0.95f, Color.White, false).copy(fontFeatureSettings = "tnum"))
                        Text(
                          (b.unit + (if (c.side == Side.MUSIC) " of music" else " watched")).uppercase(),
                          style = l.monoStyle(13.sp, Color.White.copy(alpha = 0.65f), 0.1f),
                        )
                      }
                    }
                    Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                      Row(
                        Modifier.clip(CircleShape).background(l.accent).clickable { playing = true }.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF120D22), modifier = Modifier.size(20.dp))
                        Text("Play your story", style = l.bodyStyle(15.sp, Color(0xFF120D22), FontWeight.Bold))
                      }
                      Row(
                        Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable { exportIndex = story.cards.lastIndex }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Icon(Icons.Rounded.IosShare, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Export", style = l.bodyStyle(15.sp, Color.White, FontWeight.SemiBold))
                      }
                    }
                    Row(
                      Modifier.padding(top = 6.dp).clip(CircleShape).clickable { designOpen = true }.padding(horizontal = 6.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      val sw = c.preset.swatch.map { Color(android.graphics.Color.parseColor(it)) }
                      Box(Modifier.size(18.dp).clip(CircleShape).background(Brush.linearGradient(sw)).border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape))
                      Text("Design: " + c.preset.name, style = l.bodyStyle(13.sp, Color.White.copy(alpha = 0.8f)))
                      Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }

              // The top five.
              val rows = summary.rows.orEmpty()
              if (rows.isNotEmpty()) {
                Reveal(160, !reduced, Modifier.fillMaxWidth(), y = 24.dp) {
                  Panel(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      Text((if (c.side == Side.MUSIC) "Top songs" else "Top titles").uppercase(), style = l.monoStyle(12.sp, Color.White.copy(alpha = 0.6f), 0.16f))
                      rows.forEachIndexed { i, r ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                          Text((i + 1).toString(), modifier = Modifier.width(26.dp), textAlign = TextAlign.Center, style = l.bodyStyle(26.sp, if (i == 0) l.accent else Color.White.copy(alpha = 0.85f), FontWeight.ExtraBold))
                          val poster = r.art?.shape == "poster"
                          Box(
                            Modifier.size(if (poster) 40.dp else 52.dp, if (poster) 60.dp else 52.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center,
                          ) {
                            val a = r.art
                            if (a?.url != null) AsyncImage(a.url, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            else Icon(wrappedIcon(a?.icon ?: "music_note"), contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(24.dp))
                          }
                          Column(Modifier.weight(1f)) {
                            Text(r.name, style = l.bodyStyle(15.sp, Color.White, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            r.sub?.let { Text(it, style = l.bodyStyle(12.5.sp, Color.White.copy(alpha = 0.6f)), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                          }
                          r.value?.let { Text(it, style = l.monoStyle(11.sp, Color.White.copy(alpha = 0.65f), 0f), maxLines = 1) }
                        }
                      }
                    }
                  }
                }
              }

              // The tiles.
              val chips = summary.chips.orEmpty()
              if (chips.isNotEmpty()) {
                Reveal(240, !reduced, Modifier.fillMaxWidth(), y = 24.dp) {
                  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    chips.chunked(2).forEach { pair ->
                      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { ch ->
                          Panel(Modifier.weight(1f)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                              Icon(wrappedIcon(ch.icon), contentDescription = null, tint = l.accent, modifier = Modifier.size(22.dp))
                              Text(ch.label.uppercase(), style = l.monoStyle(10.5.sp, Color.White.copy(alpha = 0.55f), 0.12f), maxLines = 1)
                              Text(ch.value, style = l.bodyStyle(22.sp, Color.White, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                          }
                        }
                        if (pair.size == 1) Box(Modifier.weight(1f))
                      }
                    }
                  }
                }
              }
            }

            // Earlier Wrappeds of the same period.
            if (c.earlier.isNotEmpty()) {
              Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("EARLIER", style = l.monoStyle(11.sp, Color.White.copy(alpha = 0.5f), 0.16f))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  if (picked != null) TabPill("Newest", false, l) { picked = null }
                  c.earlier.forEach { r -> TabPill(r.label, picked?.id == r.id, l) { picked = r } }
                }
              }
            }
          }
        }
        if (loading && loaded != null) {
          CircularProgressIndicator(Modifier.align(Alignment.TopEnd).padding(16.dp).size(18.dp), color = Color.White, strokeWidth = 2.dp)
        }
      }
    }

    val c = loaded
    if (playing && c != null && c.story.cards.isNotEmpty()) {
      WrappedStoryPlayer(
        story = c.story,
        preset = c.preset,
        me = me,
        brand = brand,
        onPickDesign = { designOpen = true },
        onExport = { exportIndex = it },
        onClose = { playing = false },
        sheetOpen = designOpen || exportIndex != null,
      )
    }
    if (designOpen && c != null) {
      WrappedPresetSheet(current = c.preset, onPick = { pick(it) }, onDismiss = { designOpen = false })
    }
    val ei = exportIndex
    if (ei != null && c != null && c.story.cards.isNotEmpty()) {
      WrappedExportSheet(c.story.cards, ei, c.preset, c.range.label, brand, onDismiss = { exportIndex = null })
    }
  }
}

@Composable
private fun Panel(modifier: Modifier, content: @Composable () -> Unit) {
  val shape = RoundedCornerShape(26.dp)
  Box(modifier.clip(shape).background(PanelColor).border(1.dp, PanelBorder, shape)) { content() }
}

@Composable
private fun SideTab(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, onClick: () -> Unit) {
  val fg = if (on) Color(0xFF120D22) else Color.White.copy(alpha = 0.7f)
  Row(
    Modifier.clip(CircleShape).background(if (on) Color.White else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(17.dp))
    Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
  }
}

@Composable
private fun TabPill(text: String, on: Boolean, look: Look, onClick: () -> Unit) {
  Text(
    text.uppercase(),
    style = look.monoStyle(12.sp, if (on) Color.White else Color.White.copy(alpha = 0.65f), 0.08f),
    maxLines = 1,
    modifier = Modifier.clip(CircleShape)
      .background(if (on) Color.White.copy(alpha = 0.16f) else Color.Transparent)
      .border(1.dp, Color.White.copy(alpha = if (on) 0.4f else 0.14f), CircleShape)
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 8.dp),
  )
}
