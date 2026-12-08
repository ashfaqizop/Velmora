/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.velmora.stepbyte.ui.component

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.velmora.stepbyte.ui.component.backdrop.Backdrop
import com.velmora.stepbyte.ui.component.backdrop.drawBackdrop
import com.velmora.stepbyte.ui.component.backdrop.effects.blur
import com.velmora.stepbyte.ui.component.backdrop.effects.colorControls
import com.velmora.stepbyte.ui.component.backdrop.effects.lens
import com.velmora.stepbyte.ui.component.backdrop.highlight.Highlight
import com.velmora.stepbyte.ui.component.backdrop.highlight.HighlightStyle
import com.velmora.stepbyte.ui.component.backdrop.shadow.Shadow
import kotlin.random.Random

/**
 * The two glass looks. Liquid is clear glass that bends what's behind it (small pills and keys
 * refract, big panels just blur). Frost is milky glass: heavier blur, more tint, a fine grain, no
 * refraction. Material is the third look and doesn't use glass at all ([GlassEffectConfig.globalEnabled]
 * is false then).
 */
enum class GlassStyle {
  LIQUID,
  FROST,
}

/**
 * User-configurable parameters of the glass effect, sourced from DataStore preferences in
 * [com.velmora.stepbyte.MainActivity] and distributed through [LocalGlassEffectConfig].
 */
@Stable
data class GlassEffectConfig(
  val globalEnabled: Boolean = false,
  val style: GlassStyle = GlassStyle.LIQUID,
  val vibrancy: Float = DEFAULT_VIBRANCY,
  /** Blur in dp applied to glass pills. */
  val blurRadius: Float = DEFAULT_BLUR_DP,
  /** 0..1, mapped to 0..[LENS_MAX_DP] dp of lens refraction height. 0.5 = Apple's 24dp. */
  val lensHeight: Float = 0.5f,
  /** 0..1, mapped to 0..[LENS_MAX_DP] dp of lens refraction amount. 0.5 = Apple's 24dp. */
  val lensAmount: Float = 0.5f,
  val chromaticAberration: Boolean = true,
  val depthEffect: Boolean = true,
  /** [Color.Unspecified] means adaptive: tinted by what's on screen ([LocalGlassAmbient]). */
  val surfaceTintColor: Color = Color.Unspecified,
  val surfaceOpacity: Float = DEFAULT_SURFACE_OPACITY,
  val textColor: Color = Color.Unspecified,
  val playerEnabled: Boolean = true,
  val miniPlayerEnabled: Boolean = true,
  val navBarEnabled: Boolean = true,
) {
  /**
   * Whether the glass effect should be rendered for [component], taking the master switch and the
   * per-component switch into account.
   */
  fun isEnabledFor(component: GlassComponent): Boolean =
    globalEnabled &&
      when (component) {
        GlassComponent.PLAYER -> playerEnabled
        GlassComponent.MINI_PLAYER -> miniPlayerEnabled
        GlassComponent.NAV_BAR -> navBarEnabled
      }

  val frost: Boolean get() = style == GlassStyle.FROST
}

/** UI surfaces that can individually opt in or out of the glass effect. */
enum class GlassComponent {
  PLAYER,
  MINI_PLAYER,
  NAV_BAR,
}

/** Defaults for people who never touched the sliders (the 2026-12 re-tone). */
const val DEFAULT_VIBRANCY = 0.4f
const val DEFAULT_BLUR_DP = 16f
/** Liquid Glass is nearly clear: the colour comes from what's behind it, not from a tint. */
const val DEFAULT_SURFACE_OPACITY = 0.12f

/** Frost ignores the clear-glass sliders: it's always this blurred and at least this opaque. */
internal const val FROST_BLUR_DP = 28f
internal const val FROST_MIN_OPACITY = 0.55f

/** How far the glass leans toward the colour of what's on screen. */
internal const val LIQUID_AMBIENT_MIX = 0.28f
internal const val FROST_AMBIENT_MIX = 0.42f

/** Glass on Android 8 to 11 can't blur what's behind it, so it's this opaque instead. */
internal const val FALLBACK_OPACITY = 0.84f

/**
 * Maximum lens refraction in dp when the 0..1 preference sliders are at 1. The defaults (0.5) land
 * on the 24dp height/amount used by the library author's Apple-matched LiquidBottomTabs recipe.
 */
internal const val LENS_MAX_DP = 48f

/**
 * The full screen player uses a much heavier blur than the glass pills, matching Apple Music where
 * the now playing background is a deep-blurred material while only the small controls are clear
 * liquid glass.
 */
internal const val PLAYER_BLUR_MULTIPLIER = 4f

/** Lowest resolution fraction glass surfaces are rendered at (heavy blur hides it). */
internal const val MIN_GLASS_RESOLUTION_SCALE = 0.33f

/** Blur radius (dp) at or above which the minimum resolution scale is safe to use. */
internal const val FULL_QUALITY_BLUR_DP = 8f

/**
 * Resolution fraction at which a glass surface records and processes its backdrop. Blur masks the
 * upscaling, so the more blur, the lower the resolution can go: at [FULL_QUALITY_BLUR_DP]+ dp of
 * blur the surface renders at [MIN_GLASS_RESOLUTION_SCALE]; with no blur it stays at full
 * resolution so the clear glass center remains crisp.
 */
fun glassResolutionScale(blurRadiusDp: Float): Float {
  val t = (blurRadiusDp / FULL_QUALITY_BLUR_DP).coerceIn(0f, 1f)
  return 1f - t * (1f - MIN_GLASS_RESOLUTION_SCALE)
}

/**
 * The backdrop blur pipeline requires [android.graphics.RenderEffect] on a
 * [android.graphics.RenderNode], which is available from Android 12 (API 31). Below that, glass
 * draws as a frosted tint instead (see [liquidGlass]).
 */
fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= Build.VERSION_CODES.S

/**
 * Maps the user-facing vibrancy preference (0..2) to a saturation multiplier: 0 leaves colours
 * untouched, the default 0.4 gives x1.2 (enough to keep art lively without going garish), 2
 * doubles it.
 */
fun glassSaturation(vibrancy: Float): Float = 1f + 0.5f * vibrancy.coerceIn(0f, 2f)

val LocalGlassEffectConfig = staticCompositionLocalOf { GlassEffectConfig() }

/** The backdrop content (app UI) that floating glass (bars, mini player) samples from. */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop> { error("No AppBackdrop provided") }

/**
 * The backdrop glass *inside* a screen samples from: the screen's own background (its blurred
 * poster or cover, see Frost's backdrop host), never the scrolling content, because a card that
 * samples a layer it is drawn into would show itself. Null when the screen has none; glass panels
 * then draw as tint only.
 */
val LocalScreenBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * The main colour of what's on screen right now (the title's poster, the playing cover), so glass
 * picks it up the way Apple's does over album art. Screens and the player set it; Unspecified
 * means none, and the glass stays neutral.
 */
val LocalGlassAmbient = compositionLocalOf { Color.Unspecified }

/** The colour glass is tinted with: the user's pick, else neutral leaning toward the ambient. */
@Composable
fun glassTint(config: GlassEffectConfig = LocalGlassEffectConfig.current): Color {
  if (config.surfaceTintColor.isSpecified) return config.surfaceTintColor
  val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
  val neutral = if (light) Color(0xFFF7F7F9) else Color(0xFF17171B)
  val ambient = LocalGlassAmbient.current
  if (!ambient.isSpecified) return neutral
  return lerp(neutral, ambient.copy(alpha = 1f), if (config.frost) FROST_AMBIENT_MIX else LIQUID_AMBIENT_MIX)
}

/** How opaque glass is, by look and by whether this phone can blur. */
fun glassOpacity(config: GlassEffectConfig): Float =
  when {
    !isGlassSupported() -> FALLBACK_OPACITY
    config.frost -> config.surfaceOpacity.coerceAtLeast(FROST_MIN_OPACITY)
    else -> config.surfaceOpacity
  }

/**
 * Text and icon colour on glass: the user's pick, else dark ink on light glass and white on dark,
 * judged from the tint at the opacity it is actually drawn at over the theme's background.
 */
@Composable
fun glassContentColor(config: GlassEffectConfig = LocalGlassEffectConfig.current): Color {
  if (config.textColor.isSpecified) return config.textColor
  val base = MaterialTheme.colorScheme.surface
  val seen = lerp(base, glassTint(config), glassOpacity(config).coerceIn(0f, 1f))
  return if (seen.luminance() > 0.42f) Color(0xFF111114) else Color.White
}

/** A tiny tile of noise, repeated over frosted glass so it reads as a material, not a gradient. */
private val grainBrush: ShaderBrush by lazy {
  val size = 96
  val rnd = Random(7)
  val px = IntArray(size * size) {
    val v = rnd.nextInt(256)
    (rnd.nextInt(18, 46) shl 24) or (v shl 16) or (v shl 8) or v
  }
  val bmp = Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
  ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/** The fine noise frosted glass carries. Draw over the surface tint. */
fun Modifier.glassGrain(alpha: Float = 0.06f): Modifier = drawWithContent {
  drawRect(grainBrush, alpha = alpha)
  drawContent()
}

/**
 * Renders this composable as a glass surface sampling [LocalAppBackdrop].
 *
 * Liquid: saturation, blur and (on small pills) lens refraction with a bright rim, then a thin tint
 * leaning toward [LocalGlassAmbient]. Frost: heavier blur, a milkier tint and grain, no lens.
 * On Android 8 to 11, where nothing behind can be blurred, both draw as an opaque frosted pill with
 * the same tint, rim and shadow, so the glass never disappears.
 *
 * [applyEdgeEffects] controls the edge treatment that makes small pills read as physical glass:
 * lens refraction, the specular highlight rim and the drop shadow. It should be false for large
 * surfaces such as the full screen player, where the rim renders as a stray band of light.
 *
 * [blurRadiusDp] overrides the configured blur; the full screen player passes a heavier value
 * ([PLAYER_BLUR_MULTIPLIER]x) than the clear glass pills.
 *
 * [shape] is restricted to [CornerBasedShape] because the backdrop lens effect throws
 * [UnsupportedOperationException] for any other shape type.
 */
@Composable
fun Modifier.liquidGlass(
  config: GlassEffectConfig,
  shape: CornerBasedShape = RoundedCornerShape(0.dp),
  applyEdgeEffects: Boolean = true,
  blurRadiusDp: Float = config.blurRadius,
): Modifier {
  val tint = glassTint(config)
  val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
  val opacity = glassOpacity(config)

  if (!isGlassSupported()) return frostedFallback(tint, opacity, shape, light, applyEdgeEffects, config.frost)

  val backdrop = LocalAppBackdrop.current
  val density = LocalDensity.current
  val blurDp = if (config.frost) maxOf(blurRadiusDp, FROST_BLUR_DP) else blurRadiusDp
  val resolutionScale = glassResolutionScale(blurDp)
  // Pixel-sized effect parameters operate on the downscaled backdrop layer, so
  // they are pre-multiplied by the resolution scale to keep the same visual size.
  val blurPx = with(density) { blurDp.dp.toPx() } * resolutionScale
  val saturation = glassSaturation(config.vibrancy)
  val lensHeightPx = with(density) { (config.lensHeight * LENS_MAX_DP).dp.toPx() } * resolutionScale
  val lensAmountPx = with(density) { (config.lensAmount * LENS_MAX_DP).dp.toPx() } * resolutionScale
  val useLens =
    !config.frost &&
      applyEdgeEffects &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      (lensHeightPx > 0f || lensAmountPx > 0f)

  val glass =
    drawBackdrop(
      backdrop = backdrop,
      shape = { shape },
      effects = {
        if (saturation != 1f) {
          colorControls(saturation = saturation)
        }
        if (blurPx > 0f) {
          blur(blurPx)
        }
        if (useLens) {
          lens(
            refractionHeight = lensHeightPx,
            refractionAmount = lensAmountPx,
            depthEffect = config.depthEffect,
            chromaticAberration = config.chromaticAberration,
          )
        }
      },
      highlight = if (applyEdgeEffects) ({ rimFor(light, config.frost) }) else null,
      shadow = if (applyEdgeEffects) ({ shadowFor(light) }) else null,
      onDrawSurface = {
        if (opacity > 0f) {
          drawRect(color = tint.copy(alpha = opacity), size = size)
        }
        if (config.frost) {
          drawRect(grainBrush, alpha = 0.05f)
        }
      },
      backdropScale = resolutionScale,
    )
  return glass
}

/**
 * The rim. Liquid: a specular edge, brightest at the top left and fading toward the bottom right,
 * the way light catches a curved piece of glass (the shader takes the angle). Frost: a soft, even
 * edge, since milky glass doesn't throw a sharp highlight.
 */
private fun rimFor(light: Boolean, frost: Boolean): Highlight =
  if (frost) {
    Highlight(width = 1.dp, alpha = if (light) 0.45f else 0.4f, style = HighlightStyle.Plain)
  } else {
    Highlight(
      width = 1.2.dp,
      alpha = 1f,
      style = HighlightStyle.Default(color = Color.White.copy(alpha = if (light) 0.7f else 0.6f), angle = 45f, falloff = 1f),
    )
  }

/** A soft drop shadow; darker on dark themes, where a faint one disappears. */
private fun shadowFor(light: Boolean): Shadow =
  // Light glass floats on a soft, faint shadow; a dark one reads as a grey outline.
  if (light) Shadow(radius = 18.dp, color = Color.Black.copy(alpha = 0.06f))
  else Shadow(radius = 22.dp, color = Color.Black.copy(alpha = 0.30f))

/** Glass for phones that can't blur: an opaque frosted pill with a lit top edge. */
private fun Modifier.frostedFallback(
  tint: Color,
  opacity: Float,
  shape: CornerBasedShape,
  light: Boolean,
  edges: Boolean,
  frost: Boolean,
): Modifier {
  val shadowed = if (edges) this.shadow(10.dp, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black.copy(alpha = if (light) 0.18f else 0.4f)) else this
  val sheen =
    Brush.verticalGradient(
      0f to Color.White.copy(alpha = if (light) 0.22f else 0.08f),
      0.5f to Color.Transparent,
    )
  val rim =
    Brush.verticalGradient(
      0f to Color.White.copy(alpha = if (light) 0.85f else 0.32f),
      1f to Color.White.copy(alpha = if (light) 0.25f else 0.06f),
    )
  val body = shadowed.clip(shape).background(tint.copy(alpha = opacity)).background(sheen)
  val grained = body.glassGrain(if (frost) 0.07f else 0.045f)
  return if (edges) grained.border(1.dp, rim, shape) else grained
}

/** True when a glass look (Liquid or Frosted) is on; screens keep their Material styling otherwise. */
@Composable
fun glassOn(): Boolean = LocalGlassEffectConfig.current.globalEnabled

/**
 * Glass for things *inside* a screen: cards, sheets, rows, dialogs. It samples the screen's own
 * background ([LocalScreenBackdrop], set by the screen's glass host) rather than the content, so
 * nothing samples itself. Big surfaces get no lens (it reads as a stray band of light on them);
 * small chips and buttons can ask for it with [lens]. Without a screen backdrop, or on Android 8 to
 * 11, it draws as frosted tint with the same rim.
 *
 * Use only when [glassOn]; keep the Material background otherwise.
 */
@Composable
fun Modifier.glassPanel(
  shape: CornerBasedShape = RoundedCornerShape(24.dp),
  lens: Boolean = false,
  edges: Boolean = true,
): Modifier {
  val config = LocalGlassEffectConfig.current
  val tint = glassTint(config)
  val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
  // Inside a sheet or dialog the window behind can't be sampled, and the
  // sheet itself is already frosted (glassSheetContainer), so panels in it
  // are grouped rows: a faint fill and hairline, no shadow, no tile stack.
  if (inOverlayWindow()) return groupedRow(shape, light)
  val backdrop = LocalScreenBackdrop.current
  if (backdrop == null || !isGlassSupported()) {
    return frostedFallback(tint, glassOpacity(config).coerceAtLeast(0.6f), shape, light, edges, config.frost)
  }
  val density = LocalDensity.current
  val blurDp = if (config.frost) FROST_BLUR_DP else config.blurRadius
  val scale = glassResolutionScale(blurDp)
  val blurPx = with(density) { blurDp.dp.toPx() } * scale
  val saturation = glassSaturation(config.vibrancy)
  val lensPx = with(density) { 16.dp.toPx() } * scale
  val useLens = lens && !config.frost && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
  val opacity = glassOpacity(config)
  return drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
      if (saturation != 1f) colorControls(saturation = saturation)
      if (blurPx > 0f) blur(blurPx)
      if (useLens) {
        lens(
          refractionHeight = lensPx,
          refractionAmount = lensPx,
          depthEffect = config.depthEffect,
          chromaticAberration = config.chromaticAberration,
        )
      }
    },
    highlight = if (edges) ({ rimFor(light, config.frost) }) else null,
    shadow = if (edges) ({ shadowFor(light) }) else null,
    onDrawSurface = {
      drawRect(color = tint.copy(alpha = opacity), size = size)
      if (config.frost) drawRect(grainBrush, alpha = 0.05f)
    },
    backdropScale = scale,
  )
}

/**
 * True inside a sheet, dialog or popup: those open in their own window, which can't blur the
 * app window behind it.
 */
@Composable
fun inOverlayWindow(): Boolean {
  val view = androidx.compose.ui.platform.LocalView.current
  val activity = androidx.compose.ui.platform.LocalContext.current.findActivity()
  val decor = activity?.window?.decorView ?: return false
  return view.rootView !== decor
}

private fun android.content.Context.findActivity(): android.app.Activity? {
  var c: android.content.Context? = this
  while (c is android.content.ContextWrapper) {
    if (c is android.app.Activity) return c
    c = c.baseContext
  }
  return null
}

/** A row group inside a frosted sheet: a faint fill and a hairline, like iOS grouped lists. */
private fun Modifier.groupedRow(shape: CornerBasedShape, light: Boolean): Modifier =
  clip(shape)
    .background(if (light) Color.Black.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.07f))
    .border(0.6.dp, if (light) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.10f), shape)

/**
 * The colour of a sheet or dialog with a glass look on: thick frosted glass, tinted by what's on
 * screen, nearly opaque so the page behind never fights the text. [normal] with glass off.
 */
@Composable
fun glassSheetContainer(normal: Color): Color {
  val config = LocalGlassEffectConfig.current
  if (!config.globalEnabled) return normal
  val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
  val base = if (light) Color(0xFFF4F4F7) else Color(0xFF16161B)
  val ambient = LocalGlassAmbient.current
  val tinted = if (ambient.isSpecified) lerp(base, ambient.copy(alpha = 1f), if (light) 0.10f else 0.16f) else base
  return tinted.copy(alpha = if (config.frost) 0.97f else 0.95f)
}

/** The dimming behind a sheet with a glass look on, so it lifts off the page. */
@Composable
fun glassScrim(normal: Color): Color =
  if (LocalGlassEffectConfig.current.globalEnabled) Color.Black.copy(alpha = 0.45f) else normal

/**
 * The fill of a selected chip, segment or tab on glass: a neutral glass capsule, darker on light
 * glass and lighter on dark, as iOS does it. The accent goes on the label ([glassOnSelected]);
 * solid accent fills are for primary actions only ([glassPrimaryFill]).
 */
@Composable
fun glassSelectedFill(): Color {
  val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
  return if (light) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.16f)
}

/** Text and icons of the selected item: the accent. */
@Composable
fun glassOnSelected(): Color = MaterialTheme.colorScheme.primary

/** The capsule behind the selected tab: the same neutral glass as a selected chip. */
@Composable
fun glassTabCapsule(): Color = glassSelectedFill()

/** Primary actions on glass (Done, Play, Continue): a solid accent pill. */
@Composable
fun glassPrimaryFill(): Color = MaterialTheme.colorScheme.primary

/**
 * A soft glow of the accent (or the playing song's colour) behind floating glass, so dark glass
 * has light to catch, like a bar lit from below. Draws outside the element's bounds; no-op on
 * light themes and with glass off.
 */
@Composable
fun Modifier.glassGlow(): Modifier {
  val config = LocalGlassEffectConfig.current
  if (!config.globalEnabled) return this
  if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) return this
  val ambient = LocalGlassAmbient.current
  val c = (if (ambient.isSpecified) ambient else MaterialTheme.colorScheme.primary).copy(alpha = 0.32f)
  return drawBehind {
    val r = size.width * 0.55f
    drawCircle(
      Brush.radialGradient(listOf(c, Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.9f), radius = r),
      radius = r,
      center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.9f),
    )
  }
}
