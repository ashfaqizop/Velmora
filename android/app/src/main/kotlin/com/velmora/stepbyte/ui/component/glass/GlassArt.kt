/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.velmora.stepbyte.ui.component.glass

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A small decoded copy of some art, plus its main colour. [ambient] 0 means none found. */
internal class GlassArt(val bitmap: Bitmap, val ambient: Int)

/** Decode size for the backdrop copy; the blur hides anything finer. */
private const val ART_PX = 128

/** Software-blur working size, used on Android 8 to 11 only. */
private const val SOFT_BLUR_PX = 96

private val artCache = LruCache<String, GlassArt>(8)
private val softCache = LruCache<String, Bitmap>(8)

/** Never recycle what the caches hold: Compose may still be drawing it. */
private fun keyOf(art: Any?): String? = art?.toString()?.takeIf { it.isNotBlank() }

private suspend fun loadArt(context: Context, art: Any, key: String): GlassArt? {
  synchronized(artCache) { artCache.get(key) }?.let { return it }
  return withContext(Dispatchers.IO) {
    try {
      val request =
        ImageRequest.Builder(context).data(art).size(ART_PX, ART_PX).allowHardware(false).build()
      val result = context.imageLoader.execute(request)
      val raw = result.image?.toBitmap() ?: return@withContext null
      val bmp = if (raw.config == Bitmap.Config.ARGB_8888) raw else raw.copy(Bitmap.Config.ARGB_8888, false)
      val palette = Palette.from(bmp).maximumColorCount(8).resizeBitmapArea(100 * 100).generate()
      val swatch = palette.vibrantSwatch ?: palette.dominantSwatch ?: palette.mutedSwatch
      val made = GlassArt(bmp, swatch?.rgb ?: 0)
      synchronized(artCache) { artCache.put(key, made) }
      made
    } catch (e: Exception) {
      null
    }
  }
}

/** The art's colour and decoded copy, null while loading or with no art. */
@Composable
internal fun rememberGlassArt(art: Any?): State<GlassArt?> {
  val context = LocalContext.current.applicationContext
  val key = keyOf(art)
  return produceState<GlassArt?>(initialValue = key?.let { synchronized(artCache) { artCache.get(it) } }, key) {
    value = if (art == null || key == null) null else loadArt(context, art, key)
  }
}

/** Main colour of [art] (vibrant, else dominant), Unspecified with none. Cached per art. */
@Composable
fun rememberGlassAmbient(art: Any?): Color {
  val data by rememberGlassArt(art)
  val argb = data?.ambient ?: 0
  return if (argb == 0) Color.Unspecified else Color(argb)
}

/** Software-blurred copy for Android 8 to 11, made once off the main thread and cached. */
internal suspend fun softBlurred(art: GlassArt, key: String, frost: Boolean): Bitmap =
  withContext(Dispatchers.Default) {
    val ck = key + if (frost) "|f" else "|l"
    synchronized(softCache) { softCache.get(ck) }?.let { return@withContext it }
    val src = Bitmap.createScaledBitmap(art.bitmap, SOFT_BLUR_PX, SOFT_BLUR_PX, true)
    val w = src.width
    val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)
    val radius = if (frost) 9 else 5
    repeat(2) {
      boxBlur(px, w, h, radius, horizontal = true)
      boxBlur(px, w, h, radius, horizontal = false)
    }
    val out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    synchronized(softCache) { softCache.put(ck, out) }
    out
  }

private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
  val lines = if (horizontal) h else w
  val len = if (horizontal) w else h
  val line = IntArray(len)
  val outLine = IntArray(len)
  for (l in 0 until lines) {
    for (i in 0 until len) line[i] = if (horizontal) px[l * w + i] else px[i * w + l]
    var sr = 0
    var sg = 0
    var sb = 0
    for (i in -r..r) {
      val c = line[i.coerceIn(0, len - 1)]
      sr += (c shr 16) and 0xFF
      sg += (c shr 8) and 0xFF
      sb += c and 0xFF
    }
    val n = 2 * r + 1
    for (i in 0 until len) {
      outLine[i] = (0xFF shl 24) or ((sr / n) shl 16) or ((sg / n) shl 8) or (sb / n)
      val add = line[(i + r + 1).coerceIn(0, len - 1)]
      val rem = line[(i - r).coerceIn(0, len - 1)]
      sr += ((add shr 16) and 0xFF) - ((rem shr 16) and 0xFF)
      sg += ((add shr 8) and 0xFF) - ((rem shr 8) and 0xFF)
      sb += (add and 0xFF) - (rem and 0xFF)
    }
    for (i in 0 until len) if (horizontal) px[l * w + i] = outLine[i] else px[i * w + l] = outLine[i]
  }
}
