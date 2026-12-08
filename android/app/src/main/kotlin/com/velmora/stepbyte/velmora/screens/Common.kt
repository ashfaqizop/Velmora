package com.velmora.stepbyte.velmora.screens

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ChipColors
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.velmora.stepbyte.engine.Title
import com.velmora.stepbyte.ui.component.glassContentColor
import com.velmora.stepbyte.ui.component.glassOn
import com.velmora.stepbyte.ui.component.glassPanel
import com.velmora.stepbyte.ui.component.glass.GlassScreen
import com.velmora.stepbyte.ui.component.shimmer.ShimmerHost
import com.velmora.stepbyte.ui.component.shimmer.TextPlaceholder
import com.velmora.stepbyte.velmora.library.Progress
import com.velmora.stepbyte.velmora.library.VelmoraLibrary
import com.velmora.stepbyte.velmora.shell.Brand

// ── Glass helpers ──────────────────────────────────────────────────────

/**
 * Wraps a Velmora screen. With a glass look on it draws the blurred art backdrop and makes plain
 * text read on glass; otherwise it is just the content, exactly as before.
 */
@Composable
fun VelmoraGlassScreen(art: Any?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  if (!glassOn()) {
    content()
    return
  }
  GlassScreen(art = art, modifier = modifier) {
    CompositionLocalProvider(LocalContentColor provides glassContentColor()) { content() }
  }
}

/** A card surface: glass when a glass look is on, else today's Material colour. */
@Composable
fun Modifier.velmoraCard(shape: CornerBasedShape = RoundedCornerShape(20.dp), color: Color = MaterialTheme.colorScheme.surfaceContainer): Modifier =
  if (glassOn()) this.glassPanel(shape) else this.clip(shape).background(color)

/** Glass behind the element when a glass look is on, nothing otherwise. */
@Composable
fun Modifier.glassIf(shape: CornerBasedShape = RoundedCornerShape(20.dp), lens: Boolean = false): Modifier =
  if (glassOn()) this.glassPanel(shape, lens = lens) else this

/** A fill that steps aside (transparent) when glass is drawing the surface instead. */
@Composable
fun glassFill(normal: Color): Color = if (glassOn()) Color.Transparent else normal

/** Text and icon ink: reads on glass when glass is on, else the given Material colour. */
@Composable
fun glassInk(normal: Color): Color = if (glassOn()) glassContentColor() else normal

/** The quiet ink used for secondary text (was onSurfaceVariant). */
@Composable
fun mutedInk(): Color = if (glassOn()) glassContentColor().copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

/** Assist chip colours: Material's own, or ink that reads on glass. */
@Composable
fun velmoraAssistChipColors(): ChipColors {
  if (!glassOn()) return AssistChipDefaults.assistChipColors()
  val ink = glassContentColor()
  return AssistChipDefaults.assistChipColors(labelColor = ink, leadingIconContentColor = ink, trailingIconContentColor = ink)
}

/** Filter chip colours: Material's own, or ink that reads on glass (selected keeps its container). */
@Composable
fun velmoraFilterChipColors(): SelectableChipColors {
  if (!glassOn()) return FilterChipDefaults.filterChipColors()
  val ink = glassContentColor()
  return FilterChipDefaults.filterChipColors(
    labelColor = ink,
    iconColor = ink,
    selectedContainerColor = com.velmora.stepbyte.ui.component.glassSelectedFill(),
    selectedLabelColor = com.velmora.stepbyte.ui.component.glassOnSelected(),
    selectedLeadingIconColor = com.velmora.stepbyte.ui.component.glassOnSelected(),
  )
}

/** Input chip colours, same idea. */
@Composable
fun velmoraInputChipColors(): SelectableChipColors {
  if (!glassOn()) return InputChipDefaults.inputChipColors()
  val ink = glassContentColor()
  return InputChipDefaults.inputChipColors(labelColor = ink, leadingIconColor = ink, trailingIconColor = ink)
}

/** Text field colours for a field sitting on a glass panel: clear container, glass ink. */
@Composable
fun glassFieldColors(): TextFieldColors {
  val ink = glassContentColor()
  val soft = ink.copy(alpha = 0.6f)
  return TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    focusedTextColor = ink,
    unfocusedTextColor = ink,
    focusedPlaceholderColor = soft,
    unfocusedPlaceholderColor = soft,
    focusedLeadingIconColor = ink,
    unfocusedLeadingIconColor = ink,
    focusedTrailingIconColor = ink,
    unfocusedTrailingIconColor = ink,
    cursorColor = ink,
  )
}

/** A search field's colours: [normal] today, glass ink on glass. */
@Composable
fun velmoraFieldColors(normal: TextFieldColors): TextFieldColors = if (glassOn()) glassFieldColors() else normal

/**
 * A bottom sheet that is today's Material sheet, or a glass panel when a glass look is on.
 * Same call shape as ModalBottomSheet.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VelmoraSheet(
  onDismissRequest: () -> Unit,
  sheetState: androidx.compose.material3.SheetState = androidx.compose.material3.rememberModalBottomSheetState(),
  content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
  val glass = glassOn()
  val look = com.velmora.stepbyte.ui.component.rememberGlassSheetLook(sheetState)
  val closeScope = androidx.compose.runtime.rememberCoroutineScope()
  androidx.compose.material3.ModalBottomSheet(
    scrimColor = com.velmora.stepbyte.ui.component.glassScrim(androidx.compose.material3.BottomSheetDefaults.ScrimColor),
    onDismissRequest = onDismissRequest,
    sheetState = sheetState,
    modifier = look.modifier,
    shape = look.shape,
    dragHandle = if (glass) ({ com.velmora.stepbyte.ui.component.GlassSheetHandle() }) else ({ androidx.compose.material3.BottomSheetDefaults.DragHandle() }),
    containerColor = com.velmora.stepbyte.ui.component.glassSheetContainer(androidx.compose.material3.BottomSheetDefaults.ContainerColor),
    contentColor = glassInk(MaterialTheme.colorScheme.onSurface),
  ) {
    if (glass) {
      androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().glassPanel(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))) { content() }
        com.velmora.stepbyte.ui.component.GlassCloseButton(
          onClick = { closeScope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismissRequest() } },
          modifier = Modifier.align(Alignment.TopEnd).padding(end = 16.dp),
        )
      }
    } else {
      content()
    }
  }
}

// ── Routes ─────────────────────────────────────────────────────────────

/** Velmora mode's inner pages (the four tabs are in Screens). */
object VRoutes {
  /** A title page. The title travels in the route, so it survives the process being killed. */
  const val TITLE = "v/title?t={t}"
  const val COLLECTION = "v/collection/{id}"
  const val MY_LIST = "v/mylist"
  const val MATCH = "v/match?m={m}"

  fun match(m: com.velmora.stepbyte.engine.Match) =
    "v/match?m=" + Uri.encode(com.velmora.stepbyte.engine.Universe.json.encodeToString(com.velmora.stepbyte.engine.Match.serializer(), m))

  fun title(t: Title) = "v/title?t=" + Uri.encode(t.json.toString())

  fun collection(id: String) = "v/collection/" + Uri.encode(id)
}

fun NavController.openTitle(t: Title) = navigate(VRoutes.title(t))

fun titleKey(t: Title) = VelmoraLibrary.key(t)

fun kindLabel(kind: String): String? =
  when (kind) {
    "movie" -> "Movie"
    "series" -> "Series"
    "anime" -> "Anime"
    "asian_drama" -> "Drama"
    else -> null
  }

fun Throwable.plain(): String = message?.takeIf { it.isNotBlank() } ?: javaClass.simpleName

/** Until the player lands, say plainly where it is. */
fun playerSoon(context: Context) {
  Toast.makeText(context, "The player arrives in phase 6", Toast.LENGTH_SHORT).show()
}

/** Bottom insets only (mini player, bottom bar), for pages without the shell's top bar. */
@Composable
fun bottomInsets(): WindowInsets = com.velmora.stepbyte.LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

/** A press that gives a little, like Echo's cards. */
@Composable
fun Modifier.pressable(onClick: () -> Unit): Modifier {
  val source = remember { MutableInteractionSource() }
  val pressed by source.collectIsPressedAsState()
  val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow), label = "press")
  return this.graphicsLayer {
      scaleX = scale
      scaleY = scale
    }
    .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), onClick = onClick)
}

// ── Posters ────────────────────────────────────────────────────────────

@Composable
fun PosterCard(title: Title, onClick: () -> Unit, modifier: Modifier = Modifier.width(118.dp), showMeta: Boolean = true) {
  val v = title.value
  val list by VelmoraLibrary.myList.collectAsState()
  val saved = remember(list) { list.any { titleKey(it) == titleKey(title) } }
  Column(modifier = modifier.clip(RoundedCornerShape(18.dp)).pressable(onClick)) {
    Box(
      Modifier.fillMaxWidth()
        .aspectRatio(2f / 3f)
        .clip(RoundedCornerShape(18.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      if (v.poster == null) {
        Text(
          v.name,
          fontFamily = Brand.Serif,
          fontSize = 20.sp,
          lineHeight = 22.sp,
          textAlign = TextAlign.Center,
          color = mutedInk(),
          modifier = Modifier.align(Alignment.Center).padding(10.dp),
        )
      }
      AsyncImage(model = v.poster, contentDescription = v.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      v.rating?.takeIf { it > 0f }?.let { r -> RatingPill(r, Modifier.align(Alignment.TopEnd).padding(6.dp)) }
      if (saved) {
        Box(
          Modifier.align(Alignment.TopStart).padding(6.dp).size(24.dp).clip(CircleShape).background(Brand.Blue),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.Bookmark, contentDescription = "In My List", tint = Color.White, modifier = Modifier.size(14.dp))
        }
      }
    }
    if (showMeta) {
      Text(
        v.name,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
      )
      Text(
        listOfNotNull(v.year?.toString(), kindLabel(v.kind)).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = mutedInk(),
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 2.dp).padding(bottom = 4.dp),
      )
    }
  }
}

@Composable
fun RatingPill(rating: Float, modifier: Modifier = Modifier) {
  Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.62f), modifier = modifier) {
    Row(Modifier.padding(horizontal = 5.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Rounded.Star, contentDescription = null, tint = Brand.Amber, modifier = Modifier.size(11.dp))
      Spacer(Modifier.width(2.dp))
      Text("%.1f".format(rating), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
  }
}

/** A wide card with a progress bar, for Continue watching. */
@Composable
fun ContinueCard(p: Progress, onClick: () -> Unit) {
  val v = p.title.value
  Column(Modifier.width(240.dp).clip(RoundedCornerShape(18.dp)).pressable(onClick)) {
    Box(
      Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      AsyncImage(model = v.backdrop ?: v.poster, contentDescription = v.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
      Text(
        remaining(p),
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 12.dp),
      )
      LinearProgressIndicator(
        progress = { p.fraction },
        color = Brand.Blue,
        trackColor = Color.White.copy(alpha = 0.3f),
        drawStopIndicator = {},
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
      )
    }
    Text(
      v.name,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = 6.dp, start = 2.dp),
    )
    if (p.season != null && p.episode != null) {
      Text(
        "S${p.season} · E${p.episode}",
        style = MaterialTheme.typography.bodySmall,
        color = mutedInk(),
        modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
      )
    }
  }
}

private fun remaining(p: Progress): String {
  val left = ((p.duration - p.position) / 60).toInt().coerceAtLeast(1)
  return if (left >= 60) "${left / 60} h ${left % 60} min left" else "$left min left"
}

// ── Rows ───────────────────────────────────────────────────────────────

/** A section heading in Echo's style, with an optional "see all" arrow. */
@Composable
fun SectionHeader(title: String, icon: ImageVector? = null, label: String? = null, onSeeAll: (() -> Unit)? = null) {
  Row(
    Modifier.fillMaxWidth()
      .clickable(enabled = onSeeAll != null) { onSeeAll?.invoke() }
      .padding(start = 16.dp, end = 12.dp, top = 18.dp, bottom = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
      }
      Spacer(Modifier.width(12.dp))
    }
    Column(Modifier.weight(1f)) {
      label?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = mutedInk()) }
      Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (onSeeAll != null) {
      Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "See all", tint = mutedInk())
    }
  }
}

@Composable
fun PosterRow(items: List<Title>, onOpen: (Title) -> Unit, width: Dp = 118.dp) {
  LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    items(items.distinctBy(::titleKey), key = ::titleKey) { t -> PosterCard(t, onClick = { onOpen(t) }, modifier = Modifier.width(width).animateItem()) }
  }
}

@Composable
fun PosterRowShimmer(count: Int = 4) {
  ShimmerHost {
    TextPlaceholder(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp).width(160.dp), height = 20.dp, shape = RoundedCornerShape(8.dp))
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      repeat(count) {
        Box(Modifier.width(118.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface))
      }
    }
  }
}

/** A grid placeholder of poster shapes. */
@Composable
fun PosterGhost() {
  ShimmerHost {
    Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onSurface))
  }
}

// ── States ─────────────────────────────────────────────────────────────

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
  Column(
    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      Modifier.size(88.dp)
        .clip(androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape())
        .background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(40.dp))
    }
    Text(title, fontFamily = Brand.Serif, fontSize = 30.sp, textAlign = TextAlign.Center)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = mutedInk(), textAlign = TextAlign.Center)
    if (action != null) {
      Spacer(Modifier.height(4.dp))
      FilledTonalButton(
        onClick = onAction,
        shape = if (glassOn()) CircleShape else ButtonDefaults.shape,
        colors = if (glassOn()) ButtonDefaults.filledTonalButtonColors(containerColor = Color.Transparent, contentColor = glassContentColor()) else ButtonDefaults.filledTonalButtonColors(),
        modifier = Modifier.glassIf(CircleShape, lens = true),
      ) { Text(action) }
    }
  }
}

/** "You're offline", with the age of what's showing. */
@Composable
fun OfflineBanner(text: String, onRetry: (() -> Unit)? = null) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = glassFill(MaterialTheme.colorScheme.surfaceContainerHigh),
    contentColor = glassInk(MaterialTheme.colorScheme.onSurface),
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().glassIf(RoundedCornerShape(20.dp)),
  ) {
    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = mutedInk(), modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(10.dp))
      Text(text, style = MaterialTheme.typography.bodySmall, color = mutedInk(), modifier = Modifier.weight(1f))
      if (onRetry != null) {
        androidx.compose.material3.TextButton(onClick = onRetry) { Text("Retry") }
      }
    }
  }
}

/** A thin vertical divider for meta lines. */
@Composable
fun Dot() {
  Box(Modifier.padding(horizontal = 6.dp).size(3.dp).clip(CircleShape).background(mutedInk()))
}

