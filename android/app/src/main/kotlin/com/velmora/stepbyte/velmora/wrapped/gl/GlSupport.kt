// SPDX-License-Identifier: GPL-3.0-or-later
// Shared plumbing for the three Wrapped backgrounds on OpenGL ES 3.0. The
// shaders are ports of desktop's app/src/reimagined/kit/gl engines, which are
// themselves ports of React Bits (by David Haz; MIT + Commons Clause).

package com.velmora.stepbyte.velmora.wrapped.gl

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES20
import android.opengl.GLES30
import com.velmora.stepbyte.velmora.wrapped.BgKind

/**
 * One background. All calls except the constructor must happen on a thread
 * with a current GLES 3.0 context (the GLSurfaceView thread, or the thread that
 * owns the offscreen context). Any call may throw; callers fall back to a
 * plain gradient.
 */
interface WrappedGlRenderer {
  /** Device pixels per dp. Cell and sheen sizes scale with it. Set before [setup]. */
  var pixelRatio: Float

  /** Create GL objects for a surface of this size in pixels. Call again on resize. */
  fun setup(width: Int, height: Int)

  /** Same keys and defaults as desktop's engines. Numbers may be Int or Double. */
  fun setOptions(options: Map<String, Any>)

  /**
   * Draw one frame to the bound default framebuffer. timeSec is seconds since the
   * background appeared; intros play over the first 2 to 3.5 seconds, so pass
   * 8f or more for a finished still.
   */
  fun draw(timeSec: Float)

  /** Delete every GL object. The context must still be current. */
  fun release()
}

/** What a still frame uses (reduced motion, WHEN_DIRTY): past every intro. */
internal const val STILL_TIME = 8f

internal fun createRenderer(kind: BgKind): WrappedGlRenderer = when (kind) {
  BgKind.HEATWAVE -> HeatwaveRenderer()
  BgKind.ASCII -> AsciiRenderer()
  BgKind.SILK -> SilkRenderer()
}

/** True when the device reports OpenGL ES 3.0 or newer. */
internal fun supportsGles3(context: Context): Boolean = try {
  val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
  am.deviceConfigurationInfo.reqGlEsVersion >= 0x30000
} catch (e: Exception) {
  false
}

// ---- options ----

internal fun Map<String, Any>.num(key: String, def: Float): Float {
  val v = this[key]
  val f = when (v) {
    is Number -> v.toFloat()
    is String -> v.toFloatOrNull()
    else -> null
  }
  return if (f != null && f.isFinite()) f else def
}

internal fun Map<String, Any>.flag(key: String, def: Boolean): Boolean = when (val v = this[key]) {
  is Boolean -> v
  is Number -> v.toFloat() != 0f
  is String -> v.equals("true", ignoreCase = true)
  else -> def
}

internal fun Map<String, Any>.text(key: String, def: String): String = (this[key] as? String)?.takeIf { it.isNotEmpty() } ?: def

internal fun Map<String, Any>.textList(key: String, def: List<String>): List<String> {
  val v = this[key]
  val list = when (v) {
    is List<*> -> v.mapNotNull { it?.toString() }
    is Array<*> -> v.mapNotNull { it?.toString() }
    else -> emptyList()
  }
  return list.ifEmpty { def }
}

internal fun clampf(v: Float, lo: Float, hi: Float): Float = if (v < lo) lo else if (v > hi) hi else v

/** "#rgb", "#rrggbb", "#rrggbbaa" (CSS order) or "transparent" to an ARGB int. */
internal fun parseColor(value: String?, def: Int): Int {
  val s = value?.trim()?.lowercase() ?: return def
  if (s == "transparent") return 0
  if (s.isEmpty()) return def
  val hex = s.removePrefix("#")
  if (hex.all { it in '0'..'9' || it in 'a'..'f' }) {
    when (hex.length) {
      3 -> {
        val r = hex.substring(0, 1).repeat(2).toInt(16)
        val g = hex.substring(1, 2).repeat(2).toInt(16)
        val b = hex.substring(2, 3).repeat(2).toInt(16)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
      }
      6 -> {
        val r = hex.substring(0, 2).toInt(16)
        val g = hex.substring(2, 4).toInt(16)
        val b = hex.substring(4, 6).toInt(16)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
      }
      8 -> {
        val r = hex.substring(0, 2).toInt(16)
        val g = hex.substring(2, 4).toInt(16)
        val b = hex.substring(4, 6).toInt(16)
        val a = hex.substring(6, 8).toInt(16)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
      }
    }
  }
  return try {
    android.graphics.Color.parseColor(s)
  } catch (e: IllegalArgumentException) {
    def
  }
}

internal fun redOf(argb: Int): Float = ((argb shr 16) and 0xFF) / 255f
internal fun greenOf(argb: Int): Float = ((argb shr 8) and 0xFF) / 255f
internal fun blueOf(argb: Int): Float = (argb and 0xFF) / 255f
internal fun alphaOf(argb: Int): Float = ((argb ushr 24) and 0xFF) / 255f

// ---- GL helpers ----

/** Draws one big triangle from gl_VertexID. */
internal const val FULLSCREEN_VERT = """#version 300 es
out vec2 vUv;
void main() {
  vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
  vUv = p;
  gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
}"""

internal class GlProgram(vertex: String, fragment: String) {
  val id: Int
  private val cache = HashMap<String, Int>()

  init {
    val vs = compile(GLES30.GL_VERTEX_SHADER, vertex)
    val fs: Int
    try {
      fs = compile(GLES30.GL_FRAGMENT_SHADER, fragment)
    } catch (e: RuntimeException) {
      GLES20.glDeleteShader(vs)
      throw e
    }
    val program = GLES20.glCreateProgram()
    GLES20.glAttachShader(program, vs)
    GLES20.glAttachShader(program, fs)
    GLES20.glLinkProgram(program)
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    val status = IntArray(1)
    GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
    if (status[0] == 0) {
      val log = GLES20.glGetProgramInfoLog(program)
      GLES20.glDeleteProgram(program)
      throw RuntimeException("Program link failed: $log")
    }
    id = program
  }

  fun use() = GLES20.glUseProgram(id)

  fun u(name: String): Int = cache.getOrPut(name) { GLES20.glGetUniformLocation(id, name) }

  fun release() = GLES20.glDeleteProgram(id)

  private fun compile(type: Int, source: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, source)
    GLES20.glCompileShader(shader)
    val status = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
      val log = GLES20.glGetShaderInfoLog(shader)
      GLES20.glDeleteShader(shader)
      throw RuntimeException("Shader compile failed: $log")
    }
    return shader
  }
}

internal fun genVao(): Int {
  val a = IntArray(1)
  GLES30.glGenVertexArrays(1, a, 0)
  return a[0]
}

internal fun deleteVao(id: Int) = GLES30.glDeleteVertexArrays(1, intArrayOf(id), 0)

internal fun genTexture(): Int {
  val a = IntArray(1)
  GLES20.glGenTextures(1, a, 0)
  return a[0]
}

internal fun deleteTexture(id: Int) = GLES20.glDeleteTextures(1, intArrayOf(id), 0)

internal fun genFramebuffer(): Int {
  val a = IntArray(1)
  GLES20.glGenFramebuffers(1, a, 0)
  return a[0]
}

internal fun deleteFramebuffer(id: Int) = GLES20.glDeleteFramebuffers(1, intArrayOf(id), 0)

/** Sets linear filtering and clamped edges on the bound texture. */
internal fun texDefaults(minFilter: Int = GLES20.GL_LINEAR) {
  GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, minFilter)
  GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
  GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
  GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
}

/** Allocates an empty RGBA8 texture storage on the bound texture. */
internal fun allocRgba8(width: Int, height: Int) {
  GLES20.glTexImage2D(
    GLES20.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, width, height, 0,
    GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
  )
}

internal fun checkFramebuffer() {
  val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
  if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) throw RuntimeException("Framebuffer incomplete: $status")
}

// ---- fallback colours ----

private val DARK = 0xFF050409.toInt()

/**
 * The colours a flat gradient uses when GL is not available, top to bottom.
 * Always at least two.
 */
fun fallbackColors(kind: BgKind, options: Map<String, Any>): List<Int> {
  val list = when (kind) {
    BgKind.HEATWAVE -> {
      val bg = parseColor(options.text("backgroundColor", "transparent"), 0)
      val ramp = options.textList("colors", listOf("#4a3a9c", "#8eb2ea", "#6e8c3c", "#d6f2ef", "#f2d48c"))
        .map { parseColor(it, DARK) or (0xFF shl 24) }
      if (alphaOf(bg) > 0.5f) listOf(bg or (0xFF shl 24)) + ramp else ramp
    }
    BgKind.ASCII -> options.textList("colors", listOf("#1e3fd8", "#f6f8ff", "#a5d8ff", "#38bdf8"))
      .map { parseColor(it, DARK) or (0xFF shl 24) }
    BgKind.SILK -> listOf(
      parseColor(options.text("color", "#7B7481"), DARK) or (0xFF shl 24),
      parseColor(options.text("sheenColor", "#ffffff"), DARK) or (0xFF shl 24),
    )
  }
  return when {
    list.isEmpty() -> listOf(DARK, DARK)
    list.size == 1 -> listOf(list[0], list[0])
    else -> list
  }
}
