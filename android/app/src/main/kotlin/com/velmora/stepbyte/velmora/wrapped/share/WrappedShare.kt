// SPDX-License-Identifier: GPL-3.0-or-later
// Wrapped's share cards on Android: draw a card as a PNG, save it to
// Pictures/Velmora, or hand it to the share sheet. The drawing is in
// SharePainter.kt (a port of desktop's share.ts).

package com.velmora.stepbyte.velmora.wrapped.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.velmora.stepbyte.velmora.wrapped.Card
import com.velmora.stepbyte.velmora.wrapped.Preset
import com.velmora.stepbyte.velmora.wrapped.bgProps
import com.velmora.stepbyte.velmora.wrapped.gl.renderBackgroundBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class ShareSize(val width: Int, val height: Int) {
  PORTRAIT(1080, 1920),
  LANDSCAPE(1920, 1080),
  SQUARE(1080, 1080),
}

object WrappedShare {
  private const val TAG = "WrappedShare"
  private const val FOLDER = "Velmora"

  /** A picture that takes longer than this is left out rather than holding the export up. */
  private const val PICTURE_TIMEOUT_MS = 8_000L

  private suspend fun picture(context: Context, url: String?, px: Int): Bitmap? {
    if (url.isNullOrBlank()) return null
    return withTimeoutOrNull(PICTURE_TIMEOUT_MS) {
      runCatching {
        val request = ImageRequest.Builder(context).data(url).size(px, px).allowHardware(false).build()
        context.imageLoader.execute(request).image?.toBitmap()
      }.getOrNull()
    }
  }

  /**
   * The card as a [size] image: the preset's background for card [index], then
   * the words, art and footer on top. Runs off the main thread. [total] and
   * [rangeLabel] go in the header ("Velmora · 03/12", "November 2026").
   */
  suspend fun render(context: Context, card: Card, preset: Preset, size: ShareSize, index: Int, total: Int, rangeLabel: String): Bitmap =
    withContext(Dispatchers.Default) {
      val app = context.applicationContext
      val (bg, pics) =
        coroutineScope {
          val back = async { renderBackgroundBitmap(app, preset.bg, bgProps(preset, index), size.width, size.height, 8f) }
          val rowPics = (card.rows ?: emptyList()).map { r -> async(Dispatchers.IO) { picture(app, r.art?.url, 400) } }
          val heroPic = async(Dispatchers.IO) { picture(app, card.hero?.art?.url, 1000) }
          back.await() to (listOf(heroPic) + rowPics).awaitAll()
        }
      SharePainter(app, card, preset, size, index, total, rangeLabel, bg, pics.firstOrNull(), pics.drop(1)).draw()
    }

  private fun safeName(name: String): String = name.replace(Regex("[<>:\"/\\|?*]+"), "").replace(Regex("\\s+"), " ").trim().ifEmpty { "Velmora Wrapped" }

  /** True on Android 8 to 9, where saving to Pictures needs the storage permission the caller has to ask for. */
  fun needsLegacyStoragePermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
      ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

  /** Save the PNG to Pictures/Velmora. Returns where it went, or null if it couldn't be saved. */
  suspend fun saveToPictures(context: Context, bitmap: Bitmap, name: String): Uri? =
    withContext(Dispatchers.IO) {
      val safe = safeName(name)
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveQ(context, bitmap, safe) else saveLegacy(context, bitmap, safe)
      } catch (t: Exception) {
        Log.w(TAG, "couldn't save the image", t)
        null
      }
    }

  private fun saveQ(context: Context, bitmap: Bitmap, safe: String): Uri? {
    val resolver = context.contentResolver
    val values =
      ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$safe.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + FOLDER)
        put(MediaStore.Images.Media.IS_PENDING, 1)
      }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    try {
      val ok = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
      if (!ok) {
        resolver.delete(uri, null, null)
        return null
      }
      val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
      resolver.update(uri, done, null, null)
      return uri
    } catch (t: Exception) {
      runCatching { resolver.delete(uri, null, null) }
      throw t
    }
  }

  @Suppress("DEPRECATION")
  private fun saveLegacy(context: Context, bitmap: Bitmap, safe: String): Uri? {
    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), FOLDER)
    if (!dir.isDirectory && !dir.mkdirs()) return null
    var file = File(dir, "$safe.png")
    var n = 2
    while (file.exists()) {
      file = File(dir, "$safe ($n).png")
      n += 1
    }
    file.outputStream().use { if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) return null }
    MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
    return Uri.fromFile(file)
  }

  /**
   * Open the share sheet with the image. Writes the PNG to cache/share first
   * (a second or less), so call it from a button, not a hot path.
   */
  fun share(context: Context, bitmap: Bitmap, name: String) {
    try {
      val dir = File(context.cacheDir, "share").apply { mkdirs() }
      dir.listFiles()?.forEach { if (it.isFile && it.name.endsWith(".png")) it.delete() }
      val file = File(dir, safeName(name) + ".png")
      file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
      val uri = FileProvider.getUriForFile(context, context.packageName + ".FileProvider", file)
      val send =
        Intent(Intent.ACTION_SEND).apply {
          type = "image/png"
          putExtra(Intent.EXTRA_STREAM, uri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      val chooser = Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(chooser)
    } catch (t: Exception) {
      Log.w(TAG, "couldn't share the image", t)
    }
  }
}
