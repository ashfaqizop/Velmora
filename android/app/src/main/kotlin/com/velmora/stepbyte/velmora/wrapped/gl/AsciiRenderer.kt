// SPDX-License-Identifier: GPL-3.0-or-later
// Gradient ASCII (React Bits, by David Haz; MIT + Commons Clause): a soft
// gradient shape drawn over with glyphs. Ported from desktop's
// app/src/reimagined/kit/gl/ascii.ts, which ports the React original. The
// shaders are unchanged; the glyph atlas is drawn with android.graphics and
// pointer scrambling is left out (the uniforms stay at zero).

package com.velmora.stepbyte.velmora.wrapped.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

private const val MAX_COLORS = 8
private const val INTRO_SECONDS = 2.4f
private const val ATLAS_CELL_W = 60
private const val ATLAS_CELL_H = 100
private const val ATLAS_COLUMNS = 16
private const val FONT_SCALE = 0.78f

private val DEFAULT_COLORS = listOf("#1e3fd8", "#f6f8ff", "#a5d8ff", "#38bdf8")
private const val DEFAULT_CHARACTERS = " =+xX0S8#@"
private val SHAPES = mapOf("horizon" to 0, "pinch" to 1, "rise" to 2, "eclipse" to 3)
private val CLICK_EFFECTS = mapOf("none" to 0, "wave" to 1, "burst" to 2)

private const val COMMON = """
float hash12(vec2 p) {
  vec3 q = fract(vec3(p.xyx) * 0.1031);
  q += dot(q, q.yzx + 33.33);
  return fract((q.x + q.y) * q.z);
}
"""

private const val FIELD = """#version 300 es
precision highp float;
precision highp int;
precision highp sampler2D;
uniform float uAspect;
uniform float uTime;
uniform int uShape;
uniform vec3 uRamp[8];
uniform int uCount;
uniform float uScale;
uniform float uSoftness;
uniform float uFlow;
uniform vec2 uSeed;
uniform vec4 uTrail[24];
uniform float uRadius;
uniform vec4 uClicks[4];
uniform int uClickEffect;
uniform float uIntro;
uniform float uFrame;
in vec2 vUv;
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outAux;
$COMMON
vec2 hash22(vec2 p) {
  vec3 q = fract(vec3(p.xyx) * vec3(0.1031, 0.103, 0.0973));
  q += dot(q, q.yzx + 33.33);
  return fract((q.xx + q.yz) * q.zy) * 2.0 - 1.0;
}

float noise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
  float a = dot(hash22(i), f);
  float b = dot(hash22(i + vec2(1.0, 0.0)), f - vec2(1.0, 0.0));
  float c = dot(hash22(i + vec2(0.0, 1.0)), f - vec2(0.0, 1.0));
  float d = dot(hash22(i + vec2(1.0, 1.0)), f - vec2(1.0, 1.0));
  return 0.5 + 0.5 * mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

vec3 labToRgb(vec3 lab) {
  float l = lab.x + 0.3963377774 * lab.y + 0.2158037573 * lab.z;
  float m = lab.x - 0.1055613458 * lab.y - 0.0638541728 * lab.z;
  float s = lab.x - 0.0894841775 * lab.y - 1.2914855480 * lab.z;
  l = l * l * l;
  m = m * m * m;
  s = s * s * s;
  return vec3(
    4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
    -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
    -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
  );
}

vec3 encode(vec3 c) {
  c = clamp(c, 0.0, 1.0);
  return mix(c * 12.92, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, step(0.0031308, c));
}

vec3 horizon(vec2 p, float time, out float order) {
  float span = 0.5 * max(uAspect, 1.0);
  float x = p.x / span;
  float arch = -0.17 - 0.2 * x * x + 0.02 * sin(time * 0.6);
  float soft = mix(0.05, 0.22, uSoftness);
  float edge = p.y - arch;
  float rim = 0.38 * smoothstep(-soft, 0.42, edge);
  vec2 sun = vec2(0.08 * sin(time * 0.31) * span, 0.58);
  float spread = length((p - sun) / vec2(0.95 * span, 0.75));
  float sky = mix(0.55, 1.0, smoothstep(0.2, 0.95, spread));
  order = clamp(edge * 1.3, 0.0, 1.0);
  return vec3(rim, sky, smoothstep(0.18, 0.62, edge));
}

vec3 pinch(vec2 p, float time, out float order) {
  float span = 0.5 * max(uAspect, 0.75);
  float x = p.x / span;
  float sway = 0.02 * sin(x * 1.7 + time * 0.55);
  float breathe = 1.0 + 0.06 * sin(time * 0.8);
  float width = (0.13 + 0.22 * x * x) * breathe * mix(0.85, 1.2, uSoftness);
  float y = abs(p.y - sway) / width;
  float t = exp(-pow(y, 2.2)) * (0.42 + 0.58 * exp(-x * x * 1.8));
  order = clamp(abs(p.y - sway) * 2.4 + abs(x) * 0.3, 0.0, 1.0);
  return vec3(t, t, 0.0);
}

vec3 rise(vec2 p, float time, out float order) {
  float wide = max(uAspect, 0.9);
  vec2 center = vec2(0.05 * sin(time * 0.45) * wide, -0.7);
  vec2 radius = vec2(0.82 * wide, 0.64 * (1.0 + 0.04 * sin(time * 0.8)));
  float d = length((p - center) / radius);
  float soft = mix(0.6, 1.15, uSoftness);
  float t = clamp(pow(clamp(1.0 - d, 0.0, 1.0), soft) * 1.35, 0.0, 1.0);
  order = clamp((d - 0.2) * 1.3, 0.0, 1.0);
  return vec3(t, t, 0.0);
}

vec3 eclipse(vec2 p, float time, out float order) {
  float fit = min(1.0, uAspect * 1.25);
  float r = 0.23 * fit * (1.0 + 0.015 * sin(time * 0.9));
  float angle = atan(p.y, p.x);
  float rays = noise(vec2(cos(angle), sin(angle)) * 2.2 + time * 0.08) * 0.8 + 0.6;
  float d = length(p) - r;
  float reach = mix(0.07, 0.15, uSoftness) * rays * fit;
  float t = smoothstep(-0.006, 0.006 + 0.02 * uSoftness, d) * exp(-max(d, 0.0) / reach);
  order = clamp(d * 2.0, 0.0, 1.0);
  return vec3(t, t, 0.0);
}

vec4 tone(float t) {
  float x = smoothstep(0.3, 1.0, t) * float(uCount - 1);
  int index = int(floor(x));
  return vec4(mix(uRamp[index], uRamp[min(index + 1, uCount - 1)], fract(x)), smoothstep(0.0, 0.38, t));
}

void main() {
  vec2 p = (vUv - 0.5) * vec2(uAspect, 1.0);
  float time = uTime;
  vec2 q = p / uScale;
  vec2 warp = vec2(
    noise(q * 1.6 + uSeed + vec2(0.0, time * 0.3)),
    noise(q * 1.6 + uSeed.yx + vec2(4.3, -time * 0.24))
  ) - 0.5;
  q += warp * uFlow * (uShape == 3 ? 0.04 : 0.18);
  float order = 0.0;
  vec3 shape;
  if (uShape == 0) shape = horizon(q, time, order);
  else if (uShape == 1) shape = pinch(q, time, order);
  else if (uShape == 2) shape = rise(q, time, order);
  else shape = eclipse(q, time, order);

  float reveal = clamp((uIntro * 1.45 - order) / 0.45, 0.0, 1.0);
  reveal = reveal * reveal * (3.0 - 2.0 * reveal);

  float scramble = 0.0;
  for (int i = 0; i < 24; i++) {
    vec4 point = uTrail[i];
    if (point.z <= 0.0) continue;
    vec2 d = p - point.xy;
    scramble = max(scramble, point.z * exp(-dot(d, d) / (uRadius * uRadius)));
  }
  for (int i = 0; i < 4; i++) {
    vec4 c = uClicks[i];
    if (c.w <= 0.0) continue;
    float d = length(p - c.xy);
    if (uClickEffect == 1) {
      scramble = max(scramble, exp(-pow((d - c.z * 0.75) / 0.06, 2.0)) * c.w);
    } else if (uClickEffect == 2) {
      float size = 0.08 + 0.22 * (1.0 - exp(-c.z * 5.0));
      scramble = max(scramble, (1.0 - smoothstep(size * 0.6, size, d)) * c.w);
    }
  }
  vec2 t = clamp(shape.xy * mix(0.7, 1.0, reveal), 0.0, 1.0);
  vec4 mixed = mix(tone(t.x), tone(t.y), shape.z);
  vec3 color = encode(labToRgb(mixed.rgb));
  float alpha = mixed.a * reveal;
  float dither = (hash12(gl_FragCoord.xy + uFrame * 13.7) - 0.5) / 255.0;
  outColor = clamp(vec4(color * alpha + dither, alpha + dither), 0.0, 1.0);
  outAux = vec4(reveal, scramble, 0.0, 1.0);
}"""

private const val GLYPHS = """
uniform sampler2D uField;
uniform sampler2D uAux;
uniform sampler2D uAtlas;
uniform vec2 uResolution;
uniform vec2 uCell;
uniform vec2 uOffset;
uniform vec2 uAtlasGrid;
uniform float uCount;
uniform float uDensity;
uniform float uOpacity;
uniform float uFlicker;
uniform float uDepth;
uniform float uGlyphTime;
uniform float uSeedValue;
uniform float uLight;
$COMMON
float sampleGlyph(float index, vec2 local, vec2 coord, float soft) {
  float column = mod(index, uAtlasGrid.x);
  float row = floor(index / uAtlasGrid.x);
  vec2 atlasUv = vec2((column + local.x) / uAtlasGrid.x, (row + 1.0 - local.y) / uAtlasGrid.y);
  vec2 continuous = coord / uAtlasGrid;
  float scale = exp2(soft);
  return textureGrad(uAtlas, atlasUv, dFdx(continuous) * scale, dFdy(continuous) * scale).a;
}

vec4 glyphAt(vec2 px) {
  vec2 coord = (px - uOffset) / uCell;
  vec2 cell = floor(coord);
  vec2 local = coord - cell;
  vec2 uv = clamp(((cell + 0.5) * uCell + uOffset) / uResolution, vec2(0.0), vec2(1.0));
  vec4 field = texture(uField, uv);
  vec4 aux = texture(uAux, uv);
  vec3 visible = uLight > 0.5 ? field.rgb + (1.0 - field.a) : field.rgb;
  float luma = dot(visible, vec3(0.2126, 0.7152, 0.0722));
  float value = uLight > 0.5 ? clamp((1.0 - luma) * 1.5, 0.0, 1.0) : luma;
  float pick = hash12(cell + uSeedValue * 7.31);
  float level = hash12(cell * 1.73 + 4.1 + uSeedValue);
  float tick = floor(uGlyphTime * 9.0 + level * 9.0);
  float wobble = (hash12(cell * 2.31 + tick * 17.7) - 0.5) * uFlicker * 0.4 + (level - 0.5) * 0.1;
  float tone = clamp(pow(value, 0.75) + wobble, 0.0, 1.0);
  float index = floor(tone * (uCount - 1.0) + 0.5);
  float decode = max(aux.g, 1.0 - aux.r);
  if (decode > 0.02) {
    float frame = floor(uGlyphTime * 20.0);
    if (hash12(cell * 3.7 + frame * 5.3) < decode * 1.25) index = 1.0 + floor(hash12(cell + frame * 1.37) * (uCount - 1.0));
  }
  float present = step(pick, uDensity * mix(1.0, 0.3 + tone * 1.1, 0.55));
  float cutoff = smoothstep(0.03, 0.1, value);
  float focus = step(hash12(cell * 0.71 + 9.2 + uSeedValue), uDepth);
  float coverage = sampleGlyph(index, local, coord, focus * 1.2);
  float alpha = uOpacity * present * cutoff * coverage * mix(1.0, 0.35 + 0.65 * level, 0.55) * (1.0 - focus * 0.5);
  if (uLight < 0.5) {
    vec3 light = field.rgb * 0.55 + vec3(0.03) * field.a;
    return vec4(light * alpha, 0.6 * field.a * alpha);
  }
  vec3 ink = visible * 0.8;
  return vec4(ink * alpha, alpha);
}
"""

private const val HALO = """#version 300 es
precision highp float;
precision highp sampler2D;
uniform float uDownscale;
in vec2 vUv;
out vec4 outColor;
$GLYPHS
void main() {
  outColor = glyphAt(gl_FragCoord.xy * uDownscale);
}"""

private const val BLUR = """#version 300 es
precision highp float;
precision highp sampler2D;
uniform sampler2D uSource;
uniform vec2 uStep;
in vec2 vUv;
out vec4 outColor;
void main() {
  vec4 sum = texture(uSource, vUv) * 0.2270270270;
  sum += texture(uSource, vUv + uStep * 1.3846153846) * 0.3162162162;
  sum += texture(uSource, vUv - uStep * 1.3846153846) * 0.3162162162;
  sum += texture(uSource, vUv + uStep * 3.2307692308) * 0.0702702703;
  sum += texture(uSource, vUv - uStep * 3.2307692308) * 0.0702702703;
  outColor = sum;
}"""

private const val COMPOSITE = """#version 300 es
precision highp float;
precision highp sampler2D;
uniform sampler2D uHalo;
uniform float uGlow;
uniform float uGradient;
uniform float uGrain;
uniform float uFrame;
in vec2 vUv;
out vec4 outColor;
$GLYPHS
void main() {
  vec4 base = texture(uField, vUv) * uGradient;
  vec4 glyph = glyphAt(gl_FragCoord.xy);
  vec4 halo = texture(uHalo, vUv) * uGlow;
  vec4 color;
  if (uLight < 0.5) {
    color = base + glyph + halo;
  } else {
    color = glyph + base * (1.0 - glyph.a);
    color += halo * 0.6 * (1.0 - color.a);
  }
  float grain = (hash12(gl_FragCoord.xy + uFrame * vec2(17.0, 59.0)) + hash12(gl_FragCoord.xy * 1.31 + uFrame * 7.0) - 1.0) * uGrain;
  float body = clamp(color.a, 0.0, 1.0);
  color.rgb += grain * (0.25 + body) * 0.5;
  color.a = clamp(color.a, 0.0, 1.0);
  color.rgb = clamp(color.rgb, 0.0, color.a);
  outColor = color;
}"""

private fun toLinear(v: Float): Float = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

private fun toLab(argb: Int): FloatArray {
  val lr = toLinear(redOf(argb))
  val lg = toLinear(greenOf(argb))
  val lb = toLinear(blueOf(argb))
  val l = cbrt(0.4122214708f * lr + 0.5363325363f * lg + 0.0514459929f * lb)
  val m = cbrt(0.2119034982f * lr + 0.6806995451f * lg + 0.1073969566f * lb)
  val s = cbrt(0.0883024619f * lr + 0.2817188376f * lg + 0.6299787005f * lb)
  return floatArrayOf(
    0.2104542553f * l + 0.793617785f * m - 0.0040720468f * s,
    1.9779984951f * l - 2.428592205f * m + 0.4505937099f * s,
    0.0259040371f * l + 0.7827717662f * m - 0.808675766f * s,
  )
}

private class Target(count: Int) {
  val textures = IntArray(count) { genTexture() }
  val framebuffer = genFramebuffer()
  var width = 0
  var height = 0

  fun size(w: Int, h: Int) {
    if (width == w && height == h) return
    width = w
    height = h
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
    textures.forEachIndexed { i, tex ->
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
      texDefaults()
      allocRgba8(w, h)
      GLES20.glFramebufferTexture2D(
        GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0 + i, GLES20.GL_TEXTURE_2D, tex, 0,
      )
    }
    if (textures.size > 1) GLES30.glDrawBuffers(textures.size, IntArray(textures.size) { GLES20.GL_COLOR_ATTACHMENT0 + it }, 0)
    checkFramebuffer()
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
  }

  fun release() {
    textures.forEach { deleteTexture(it) }
    deleteFramebuffer(framebuffer)
  }
}

/**
 * Options (desktop defaults): colors ["#1e3fd8","#f6f8ff","#a5d8ff","#38bdf8"] (max 8), shape "horizon"
 * (pinch, rise, eclipse), characters " =+xX0S8#@", cellSize 18 (6..64, dp), density 0.8, glyphOpacity 0.85,
 * glow 0.2 (0..2), depthOfField 0, flicker 0.2, softness 0.5, scale 1 (0.4..2.5), flow 0.5 (0..2), speed 1,
 * gradientOpacity 0.9, grain 0.08 (0..0.4), variation 0, scrambleRadius 0.1, clickEffect "wave",
 * intro true, lightMode false. fontFamily is read but the atlas always uses the system monospace.
 * Pointer options are ignored. Unlisted ranges are 0..1.
 */
class AsciiRenderer : WrappedGlRenderer {
  override var pixelRatio: Float = 1f

  private var field: GlProgram? = null
  private var halo: GlProgram? = null
  private var blur: GlProgram? = null
  private var composite: GlProgram? = null
  private var vao = 0
  private var fieldTarget: Target? = null
  private var haloA: Target? = null
  private var haloB: Target? = null
  private var atlasTexture = 0
  private var atlasCount = 1
  private var atlasCols = 1
  private var atlasRows = 1
  private var atlasKey = ""
  private var width = 1
  private var height = 1
  private var opts: Map<String, Any> = emptyMap()
  private val ramp = FloatArray(MAX_COLORS * 3)
  private val zeroTrail = FloatArray(24 * 4)
  private val zeroClicks = FloatArray(4 * 4)

  override fun setup(width: Int, height: Int) {
    this.width = max(1, width)
    this.height = max(1, height)
    if (field == null) {
      field = GlProgram(FULLSCREEN_VERT, FIELD)
      halo = GlProgram(FULLSCREEN_VERT, HALO)
      blur = GlProgram(FULLSCREEN_VERT, BLUR)
      composite = GlProgram(FULLSCREEN_VERT, COMPOSITE)
      vao = genVao()
      fieldTarget = Target(2)
      haloA = Target(1)
      haloB = Target(1)
    }
    fieldTarget!!.size(max(1, (this.width / 2f).roundToInt()), max(1, (this.height / 2f).roundToInt()))
    val hw = max(1, (this.width / 4f).roundToInt())
    val hh = max(1, (this.height / 4f).roundToInt())
    haloA!!.size(hw, hh)
    haloB!!.size(hw, hh)
  }

  override fun setOptions(options: Map<String, Any>) {
    opts = options
  }

  private fun syncAtlas(characters: String) {
    if (characters == atlasKey && atlasTexture != 0) return
    atlasKey = characters
    val chars = LinkedHashSet<String>()
    characters.codePoints().forEach { cp ->
      if (cp != '\n'.code && cp != '\r'.code) chars.add(String(Character.toChars(cp)))
    }
    if (chars.isEmpty()) chars.add(" ")
    val list = chars.toList()
    val columns = min(ATLAS_COLUMNS, list.size)
    val rows = ceil(list.size / columns.toFloat()).toInt()
    val bitmap = Bitmap.createBitmap(ATLAS_CELL_W * columns, ATLAS_CELL_H * rows, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = Typeface.MONOSPACE
      textSize = ATLAS_CELL_H * FONT_SCALE
      textAlign = Paint.Align.CENTER
      color = 0xFFFFFFFF.toInt()
    }
    val fm = paint.fontMetrics
    val shift = -(fm.ascent + fm.descent) / 2f + 3f
    list.forEachIndexed { i, ch ->
      val column = i % columns
      val row = i / columns
      canvas.drawText(
        ch,
        column * ATLAS_CELL_W + ATLAS_CELL_W / 2f,
        row * ATLAS_CELL_H + ATLAS_CELL_H / 2f + shift,
        paint,
      )
    }
    if (atlasTexture != 0) deleteTexture(atlasTexture)
    atlasTexture = genTexture()
    GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTexture)
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
    GLES30.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    texDefaults(GLES20.GL_LINEAR_MIPMAP_LINEAR)
    bitmap.recycle()
    atlasCount = list.size
    atlasCols = columns
    atlasRows = rows
  }

  private fun bindGlyphs(p: GlProgram, o: Map<String, Any>, glyphTime: Float) {
    val cellH = clampf(o.num("cellSize", 18f), 6f, 64f) * pixelRatio
    val cellW = cellH * (ATLAS_CELL_W.toFloat() / ATLAS_CELL_H)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fieldTarget!!.textures[0])
    GLES20.glUniform1i(p.u("uField"), 0)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fieldTarget!!.textures[1])
    GLES20.glUniform1i(p.u("uAux"), 1)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTexture)
    GLES20.glUniform1i(p.u("uAtlas"), 2)
    GLES20.glUniform2f(p.u("uResolution"), width.toFloat(), height.toFloat())
    GLES20.glUniform2f(p.u("uCell"), cellW, cellH)
    GLES20.glUniform2f(
      p.u("uOffset"),
      (width - ceil(width / cellW) * cellW) / 2f,
      (height - ceil(height / cellH) * cellH) / 2f,
    )
    GLES20.glUniform2f(p.u("uAtlasGrid"), atlasCols.toFloat(), atlasRows.toFloat())
    GLES20.glUniform1f(p.u("uCount"), atlasCount.toFloat())
    GLES20.glUniform1f(p.u("uDensity"), clampf(o.num("density", 0.8f), 0f, 1f))
    GLES20.glUniform1f(p.u("uOpacity"), clampf(o.num("glyphOpacity", 0.85f), 0f, 1f))
    GLES20.glUniform1f(p.u("uFlicker"), clampf(o.num("flicker", 0.2f), 0f, 1f))
    GLES20.glUniform1f(p.u("uDepth"), clampf(o.num("depthOfField", 0f), 0f, 1f))
    GLES20.glUniform1f(p.u("uGlyphTime"), glyphTime)
    GLES20.glUniform1f(p.u("uSeedValue"), max(0f, o.num("variation", 0f)))
    GLES20.glUniform1f(p.u("uLight"), if (o.flag("lightMode", false)) 1f else 0f)
  }

  override fun draw(timeSec: Float) {
    val fp = field ?: return
    val hp = halo!!
    val bp = blur!!
    val cp = composite!!
    val o = opts
    val t = max(0f, timeSec)

    syncAtlas(o.text("characters", DEFAULT_CHARACTERS))
    var colors = o.textList("colors", DEFAULT_COLORS).take(MAX_COLORS).map { parseColor(it, 0xFF000000.toInt()) }
    if (colors.size < 2) colors = listOf(colors[0], colors[0])
    ramp.fill(0f)
    colors.forEachIndexed { i, c -> toLab(c).copyInto(ramp, i * 3) }

    val speed = max(0f, o.num("speed", 1f))
    val variation = max(0f, o.num("variation", 0f))
    val time = t * speed * 0.5f
    val glyphTime = t * max(speed, 0.15f)
    val intro = if (o.flag("intro", true)) min(1f, t / INTRO_SECONDS) else 1f
    val frameSeed = (floor(t * 24f).toInt() % 97).toFloat()
    val glow = clampf(o.num("glow", 0.2f), 0f, 2f)
    val aspect = width.toFloat() / height

    GLES30.glBindVertexArray(vao)
    GLES20.glDisable(GLES20.GL_BLEND)

    // 1. the gradient field and its aux channel
    val ft = fieldTarget!!
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, ft.framebuffer)
    GLES30.glDrawBuffers(2, intArrayOf(GLES20.GL_COLOR_ATTACHMENT0, GLES30.GL_COLOR_ATTACHMENT1), 0)
    GLES20.glViewport(0, 0, ft.width, ft.height)
    fp.use()
    GLES20.glUniform1f(fp.u("uAspect"), aspect)
    GLES20.glUniform1f(fp.u("uTime"), time)
    GLES20.glUniform1i(fp.u("uShape"), SHAPES[o.text("shape", "horizon")] ?: 0)
    GLES20.glUniform3fv(fp.u("uRamp"), MAX_COLORS, ramp, 0)
    GLES20.glUniform1i(fp.u("uCount"), colors.size)
    GLES20.glUniform1f(fp.u("uScale"), clampf(o.num("scale", 1f), 0.4f, 2.5f))
    GLES20.glUniform1f(fp.u("uSoftness"), clampf(o.num("softness", 0.5f), 0f, 1f))
    GLES20.glUniform1f(fp.u("uFlow"), clampf(o.num("flow", 0.5f), 0f, 2f))
    GLES20.glUniform2f(fp.u("uSeed"), variation * 3.17f, variation * 1.91f)
    GLES20.glUniform4fv(fp.u("uTrail"), 24, zeroTrail, 0)
    GLES20.glUniform1f(fp.u("uRadius"), clampf(o.num("scrambleRadius", 0.1f), 0.02f, 0.4f))
    GLES20.glUniform4fv(fp.u("uClicks"), 4, zeroClicks, 0)
    GLES20.glUniform1i(fp.u("uClickEffect"), CLICK_EFFECTS[o.text("clickEffect", "wave")] ?: 1)
    GLES20.glUniform1f(fp.u("uIntro"), intro)
    GLES20.glUniform1f(fp.u("uFrame"), frameSeed)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)

    // 2. glyph halo, blurred both ways, when glow is on
    val glowing = glow > 0.001f
    val ha = haloA!!
    val hb = haloB!!
    if (glowing) {
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, ha.framebuffer)
      GLES30.glDrawBuffers(1, intArrayOf(GLES20.GL_COLOR_ATTACHMENT0), 0)
      GLES20.glViewport(0, 0, ha.width, ha.height)
      hp.use()
      bindGlyphs(hp, o, glyphTime)
      GLES20.glUniform1f(hp.u("uDownscale"), width.toFloat() / ha.width)
      GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)

      bp.use()
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
      GLES20.glUniform1i(bp.u("uSource"), 0)
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, hb.framebuffer)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ha.textures[0])
      GLES20.glUniform2f(bp.u("uStep"), 1f / ha.width, 0f)
      GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, ha.framebuffer)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hb.textures[0])
      GLES20.glUniform2f(bp.u("uStep"), 0f, 1f / ha.height)
      GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
    }

    // 3. composite to the screen
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    GLES20.glViewport(0, 0, width, height)
    cp.use()
    bindGlyphs(cp, o, glyphTime)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ha.textures[0])
    GLES20.glUniform1i(cp.u("uHalo"), 3)
    GLES20.glUniform1f(cp.u("uGlow"), if (glowing) glow else 0f)
    GLES20.glUniform1f(cp.u("uGradient"), clampf(o.num("gradientOpacity", 0.9f), 0f, 1f))
    GLES20.glUniform1f(cp.u("uGrain"), clampf(o.num("grain", 0.08f), 0f, 0.4f))
    GLES20.glUniform1f(cp.u("uFrame"), frameSeed)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
    GLES30.glBindVertexArray(0)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
  }

  override fun release() {
    field?.release()
    halo?.release()
    blur?.release()
    composite?.release()
    field = null
    halo = null
    blur = null
    composite = null
    fieldTarget?.release()
    haloA?.release()
    haloB?.release()
    fieldTarget = null
    haloA = null
    haloB = null
    if (atlasTexture != 0) deleteTexture(atlasTexture)
    atlasTexture = 0
    atlasKey = ""
    if (vao != 0) deleteVao(vao)
    vao = 0
  }
}
