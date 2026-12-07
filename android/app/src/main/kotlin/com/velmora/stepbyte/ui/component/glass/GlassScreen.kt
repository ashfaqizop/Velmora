/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.velmora.stepbyte.ui.component.glass

import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.velmora.stepbyte.ui.component.LocalGlassAmbient
import com.velmora.stepbyte.ui.component.LocalGlassEffectConfig
import com.velmora.stepbyte.ui.component.LocalScreenBackdrop
import com.velmora.stepbyte.ui.component.backdrop.backdrops.layerBackdrop
import com.velmora.stepbyte.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.velmora.stepbyte.ui.component.glassOn

private const val LIQUID_BACKDROP_BLUR_DP = 32
private const val FROST_BACKDROP_BLUR_DP = 60
private const val FADE_MS = 500

/**
 * The backdrop host every glass screen sits on. With glass off it is a plain Box. With glass on it
 * draws [art] (URL string, File, or null) blurred full-screen behind [content], records that layer
 * as [LocalScreenBackdrop] for glass panels, and sets [LocalGlassAmbient] to the art's main colour.
 */
@Composable
fun GlassScreen(art: Any?, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
  if (!glassOn()) {
    Box(modifier) { content() }
    return
  }
  val screenBackdrop = rememberLayerBackdrop()
  val frost = LocalGlassEffectConfig.current.frost
  val data by rememberGlassArt(art)
  val ambient = data?.ambient?.let { if (it == 0) Color.Unspecified else Color(it) } ?: Color.Unspecified
  Box(modifier) {
    // Screens used to be a Box, and their children still align in this one.
    val box = this
    Box(Modifier.matchParentSize().layerBackdrop(screenBackdrop)) {
      GlassBackdropLayer(artKey = art?.toString(), data = data, frost = frost)
    }
    CompositionLocalProvider(
      LocalScreenBackdrop provides screenBackdrop,
      LocalGlassAmbient provides ambient,
    ) {
      box.content()
    }
  }
}

@Composable
private fun GlassBackdropLayer(artKey: String?, data: GlassArt?, frost: Boolean) {
  val context = LocalContext.current
  val reduceMotion = remember {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
  }
  val scheme = MaterialTheme.colorScheme
  val bg = scheme.background
  val soft = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
  // On Android 8 to 11 the blurred copy is made once in software; elsewhere RenderEffect does it.
  val shown by
    produceState<Bitmap?>(initialValue = null, data, frost, soft) {
      value = when {
        data == null -> null
        soft && artKey != null -> softBlurred(data, artKey, frost)
        else -> data.bitmap
      }
    }
  val saturate = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.3f) }) }
  val fallback =
    remember(scheme.primary, scheme.tertiary, bg) {
      Brush.linearGradient(
        listOf(
          lerp(bg, scheme.primary, 0.32f),
          lerp(bg, scheme.tertiary, 0.22f),
          bg,
        ),
      )
    }
  Crossfade(
    targetState = shown,
    animationSpec = tween(if (reduceMotion) 0 else FADE_MS),
    modifier = Modifier.fillMaxSize().background(bg),
    label = "GlassBackdropArt",
  ) { bmp ->
    Box(Modifier.fillMaxSize()) {
      if (bmp == null) {
        Box(Modifier.matchParentSize().background(fallback))
      } else {
        val blurMod =
          if (soft) Modifier else Modifier.blur((if (frost) FROST_BACKDROP_BLUR_DP else LIQUID_BACKDROP_BLUR_DP).dp)
        Image(
          bitmap = remember(bmp) { bmp.asImageBitmap() },
          contentDescription = null,
          modifier = Modifier.matchParentSize().then(blurMod),
          contentScale = ContentScale.Crop,
          filterQuality = FilterQuality.Medium,
          colorFilter = saturate,
        )
        // Pull the art toward the theme so text stays readable; frost is milkier.
        Box(Modifier.matchParentSize().background(bg.copy(alpha = if (frost) 0.5f else 0.35f)))
      }
    }
  }
}
