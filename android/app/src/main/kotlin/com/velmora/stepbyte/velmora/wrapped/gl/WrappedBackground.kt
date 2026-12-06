// SPDX-License-Identifier: GPL-3.0-or-later
// Hosts the Wrapped backgrounds in Compose (a GLSurfaceView on OpenGL ES 3.0)
// and renders them off screen for share cards.

package com.velmora.stepbyte.velmora.wrapped.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.velmora.stepbyte.velmora.wrapped.BgKind
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig as EGL10Config
import javax.microedition.khronos.opengles.GL10

/** True when the system "remove animations" setting is on (animator scale 0). */
private fun animationsOff(context: Context): Boolean = try {
  Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (e: Exception) {
  false
}

/**
 * An animated Wrapped background. Falls back to a plain gradient of the options'
 * colors when GLES 3.0 is missing or setup fails. With animate = false, or when the
 * system removes animations, it draws one still frame instead of running.
 */
@Composable
fun WrappedBackground(
  kind: BgKind,
  options: Map<String, Any>,
  modifier: Modifier = Modifier,
  animate: Boolean = true,
) {
  val context = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val supported = remember { supportsGles3(context) }
  var failed by remember(kind) { mutableStateOf(false) }

  if (!supported || failed) {
    Box(modifier.background(Brush.verticalGradient(fallbackColors(kind, options).map { Color(it) })))
    return
  }

  val view = remember(kind) { WrappedGlView(context, kind) { failed = true } }
  DisposableEffect(view, lifecycle) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) view.onResume()
      if (event == Lifecycle.Event.ON_PAUSE) view.onPause()
    }
    lifecycle.addObserver(observer)
    onDispose {
      lifecycle.removeObserver(observer)
      view.shutdown()
    }
  }
  AndroidView(
    factory = { view },
    modifier = modifier,
    update = {
      it.setBackgroundOptions(options)
      it.setAnimating(animate && !animationsOff(it.context))
    },
  )
}

/** GLSurfaceView on an ES 3.0 context, one background kind. */
private class WrappedGlView(
  context: Context,
  private val kind: BgKind,
  private val onFailure: () -> Unit,
) : GLSurfaceView(context) {

  @Volatile private var options: Map<String, Any> = emptyMap()
  @Volatile private var animating = true
  @Volatile private var closed = false
  private val startNanos = System.nanoTime()
  private var gl: WrappedGlRenderer? = null
  private var broken = false
  private val ratio = context.resources.displayMetrics.density

  private fun fail() {
    if (broken) return
    broken = true
    gl = null
    post { if (!closed) onFailure() }
  }

  private val glRenderer = object : GLSurfaceView.Renderer {
    override fun onSurfaceCreated(unused: GL10?, config: EGL10Config?) {
      // A new context: the old objects are gone with it, so drop them without deleting.
      gl = null
      broken = false
    }

    override fun onSurfaceChanged(unused: GL10?, w: Int, h: Int) {
      if (broken || closed) return
      try {
        val r = gl ?: createRenderer(kind).also {
          it.pixelRatio = ratio
          gl = it
        }
        r.setup(w, h)
        r.setOptions(options)
      } catch (e: Throwable) {
        fail()
      }
    }

    override fun onDrawFrame(unused: GL10?) {
      GLES20.glClearColor(0f, 0f, 0f, 0f)
      GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
      val r = gl ?: return
      if (broken || closed) return
      try {
        val t = if (animating) (System.nanoTime() - startNanos) / 1e9f else STILL_TIME
        r.draw(t)
      } catch (e: Throwable) {
        fail()
      }
    }
  }

  init {
    setEGLContextClientVersion(3)
    setEGLConfigChooser(8, 8, 8, 8, 0, 0)
    holder.setFormat(PixelFormat.TRANSLUCENT)
    setRenderer(glRenderer)
    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
  }

  fun setBackgroundOptions(next: Map<String, Any>) {
    if (next == options) return
    options = next
    queueEvent {
      try {
        gl?.setOptions(next)
      } catch (e: Throwable) {
        fail()
      }
    }
    requestRender()
  }

  fun setAnimating(on: Boolean) {
    if (on == animating && renderMode == (if (on) GLSurfaceView.RENDERMODE_CONTINUOUSLY else GLSurfaceView.RENDERMODE_WHEN_DIRTY)) return
    animating = on
    renderMode = if (on) GLSurfaceView.RENDERMODE_CONTINUOUSLY else GLSurfaceView.RENDERMODE_WHEN_DIRTY
    requestRender()
  }

  /** Frees GL objects on the GL thread. The view is gone after this. */
  fun shutdown() {
    closed = true
    val r = gl
    gl = null
    if (r != null) {
      queueEvent {
        try {
          r.release()
        } catch (e: Throwable) {
          // the context may already be gone; its objects went with it
        }
      }
    }
    onPause()
  }
}

// ---- off screen ----

private fun fallbackBitmap(kind: BgKind, options: Map<String, Any>, width: Int, height: Int): Bitmap {
  val bitmap = Bitmap.createBitmap(maxOf(1, width), maxOf(1, height), Bitmap.Config.ARGB_8888)
  val colors = fallbackColors(kind, options)
  val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  paint.shader = LinearGradient(
    0f, 0f, 0f, bitmap.height.toFloat(), colors.toIntArray(), null, Shader.TileMode.CLAMP,
  )
  Canvas(bitmap).drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
  return bitmap
}

/**
 * Renders one frame of a background to a Bitmap, for share cards (1080x1920,
 * 1920x1080, 1080x1080). Uses its own EGL pbuffer context.
 *
 * MUST be called off the main thread (use Dispatchers.Default or IO): it creates
 * a GL context and blocks until the frame is read back. Never throws; if GLES 3.0
 * or the context is unavailable it returns the same flat gradient the composable
 * falls back to. timeSec picks the moment (8f or more is past every intro).
 */
fun renderBackgroundBitmap(
  context: Context,
  kind: BgKind,
  options: Map<String, Any>,
  width: Int,
  height: Int,
  timeSec: Float,
): Bitmap {
  val w = maxOf(1, width)
  val h = maxOf(1, height)
  if (!supportsGles3(context)) return fallbackBitmap(kind, options, w, h)

  var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
  var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
  var surface: EGLSurface = EGL14.EGL_NO_SURFACE
  var renderer: WrappedGlRenderer? = null
  val previousDisplay = EGL14.eglGetCurrentDisplay()
  val previousContext = EGL14.eglGetCurrentContext()
  val previousDraw = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
  val previousRead = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
  try {
    display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    if (display == EGL14.EGL_NO_DISPLAY) return fallbackBitmap(kind, options, w, h)
    val version = IntArray(2)
    if (!EGL14.eglInitialize(display, version, 0, version, 1)) return fallbackBitmap(kind, options, w, h)

    val configAttribs = intArrayOf(
      EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
      EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
      EGL14.EGL_RED_SIZE, 8,
      EGL14.EGL_GREEN_SIZE, 8,
      EGL14.EGL_BLUE_SIZE, 8,
      EGL14.EGL_ALPHA_SIZE, 8,
      EGL14.EGL_NONE,
    )
    val configs = arrayOfNulls<EGLConfig>(1)
    val count = IntArray(1)
    if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, count, 0) || count[0] < 1) {
      return fallbackBitmap(kind, options, w, h)
    }
    val config = configs[0] ?: return fallbackBitmap(kind, options, w, h)
    eglContext = EGL14.eglCreateContext(
      display, config, EGL14.EGL_NO_CONTEXT,
      intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0,
    )
    if (eglContext == EGL14.EGL_NO_CONTEXT) return fallbackBitmap(kind, options, w, h)
    surface = EGL14.eglCreatePbufferSurface(
      display, config, intArrayOf(EGL14.EGL_WIDTH, w, EGL14.EGL_HEIGHT, h, EGL14.EGL_NONE), 0,
    )
    if (surface == EGL14.EGL_NO_SURFACE) return fallbackBitmap(kind, options, w, h)
    if (!EGL14.eglMakeCurrent(display, surface, surface, eglContext)) return fallbackBitmap(kind, options, w, h)

    val r = createRenderer(kind)
    renderer = r
    r.pixelRatio = w / 360f
    r.setup(w, h)
    r.setOptions(options)
    GLES20.glClearColor(0f, 0f, 0f, 0f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
    r.draw(timeSec)
    GLES20.glFinish()

    val raw = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
    GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, raw)
    if (GLES20.glGetError() != GLES20.GL_NO_ERROR) return fallbackBitmap(kind, options, w, h)
    // GL rows run bottom to top; flip so the bitmap reads top to bottom.
    val flipped = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
    val row = ByteArray(w * 4)
    for (y in h - 1 downTo 0) {
      raw.position(y * w * 4)
      raw.get(row)
      flipped.put(row)
    }
    flipped.rewind()
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    bitmap.copyPixelsFromBuffer(flipped)
    return bitmap
  } catch (e: Throwable) {
    return fallbackBitmap(kind, options, w, h)
  } finally {
    try {
      renderer?.release()
    } catch (e: Throwable) {
    }
    if (display != EGL14.EGL_NO_DISPLAY) {
      EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
      if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
      if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
      // Not eglTerminate: GLSurfaceView shares the default display.
    }
    if (previousContext != EGL14.EGL_NO_CONTEXT) {
      EGL14.eglMakeCurrent(previousDisplay, previousDraw, previousRead, previousContext)
    }
  }
}
