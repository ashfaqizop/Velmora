// SPDX-License-Identifier: GPL-3.0-or-later
// Heatwave (React Bits, by David Haz; MIT + Commons Clause): bands of heat
// rising from one edge, through a colour ramp. Ported from desktop's
// app/src/reimagined/kit/gl/heatwave.ts, which ports the React original. The
// shader is unchanged; touch input is left out (the uniforms stay at zero).

package com.velmora.stepbyte.velmora.wrapped.gl

import android.opengl.GLES20
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max

private const val MAX_COLORS = 8
private const val MAX_WAVES = 3
private const val INTRO_SECONDS = 3.4f

private val DEFAULT_COLORS = listOf("#4a3a9c", "#8eb2ea", "#6e8c3c", "#d6f2ef", "#f2d48c")

private const val HEATWAVE_FRAGMENT = """#version 300 es
precision highp float;
precision highp int;

uniform vec2 uRes;
uniform float uTime;
uniform vec3 uColors[8];
uniform float uColorCount;
uniform vec4 uBackground;
uniform vec2 uOrigin;
uniform float uScale;
uniform float uAngle;
uniform float uSpacing;
uniform float uSpread;
uniform float uStretch;
uniform float uSharpness;
uniform float uHeat;
uniform float uFill;
uniform float uHaze;
uniform float uGrain;
uniform float uSeed;
uniform float uShimmer;
uniform float uFlow;
uniform vec4 uCursor;
uniform vec2 uDrag;
uniform vec2 uWaves[3];
uniform vec2 uIntro;
uniform float uFade;
uniform float uOpacity;
out vec4 outColor;

uint hashu(uint x) {
  x ^= x >> 16u; x *= 0x7feb352du;
  x ^= x >> 15u; x *= 0x846ca68bu;
  x ^= x >> 16u; return x;
}
float hash12(vec2 p) {
  ivec2 c = ivec2(floor(p));
  uint h = hashu(uint(c.x) * 0x9e3779b9u ^ hashu(uint(c.y) + 0x7f4a7c15u));
  return float(h) / 4294967295.0;
}
float speckle(vec2 p) {
  ivec2 c = ivec2(floor(p));
  uint h = hashu(uint(c.x) * 0x9e3779b9u ^ hashu(uint(c.y) + 0x7f4a7c15u + uint(uSeed) * 0x632be5abu));
  return float(h) / 4294967295.0;
}

float noise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  float a = hash12(i);
  float b = hash12(i + vec2(1.0, 0.0));
  float c = hash12(i + vec2(0.0, 1.0));
  float d = hash12(i + vec2(1.0, 1.0));
  return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

vec4 ramp(float v) {
  float x = clamp(v, 0.0, 1.0) * uColorCount;
  vec3 c = vec3(0.0);
  float keep = 1.0;
  for (int i = 0; i < 8; i++) {
    if (float(i) >= uColorCount) break;
    float w = smoothstep(float(i), float(i) + 1.0, x);
    c = mix(c, uColors[i], w);
    keep *= 1.0 - w;
  }
  return vec4(c, 1.0 - keep);
}

float feather(float x, float w) {
  if (w <= 0.0) return 1.0;
  float t = clamp(min(x, 1.0 - x) / w, 0.0, 1.0);
  return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
}

void main() {
  vec2 R  = max(uRes, vec2(1.0));
  vec2 uv = gl_FragCoord.xy / R;
  float t = uTime;

  vec2 P = (uv - uOrigin) * vec2(R.x / R.y, 1.0) * uScale;
  vec2 toCursor = P - uCursor.xy;
  float spot = dot(toCursor, toCursor);
  float near = exp(-spot / 0.035);
  P -= toCursor * uCursor.w * near + uDrag * exp(-spot / 0.07);
  if (uShimmer > 0.0) {
    vec2 drift = vec2(0.0, -uFlow);
    float n1 = noise(P * vec2(6.0, 4.0) + drift) + 0.5 * noise(P * vec2(13.0, 9.0) + drift * 1.7 + 17.0);
    float n2 = noise(P * vec2(5.0, 7.0) + drift * 1.3 + 31.0);
    P += uShimmer * vec2(0.02 * (n1 - 0.75), 0.01 * (n2 - 0.5));
  }
  float ca = cos(uAngle);
  float sa = sin(uAngle);
  P = vec2(ca * P.x - sa * P.y, sa * P.x + ca * P.y);
  vec2 Q = P * vec2(uStretch, 1.0);
  float r  = length(Q);
  float th = atan(Q.x, Q.y);

  float rise = pow(max(r, 1e-4), 0.65) * 6.5;
  float u = rise / uSpacing - t * 0.15;
  float f = fract(u);

  float sp = f < 0.6 ? 0.5 * f / 0.6 : 0.5 + 0.5 * (f - 0.6) / 0.4;

  float ang  = exp(-pow(abs(th) / (0.68 * uSpread), 2.4));
  float wave = pow(sin(3.14159265 * sp), (1.6 + 2.6 * (1.0 - ang)) * uSharpness);

  float amp = 0.55 + 0.10 * smoothstep(0.14, 0.28, r)
                   + 0.10 * smoothstep(0.28, 0.43, r)
                   + 0.13 * smoothstep(0.43, 0.63, r)
                   + 0.12 * smoothstep(0.63, 0.85, r);
  float core = smoothstep(0.02, 0.12, r);
  amp *= core;

  float floorv = uFill * smoothstep(0.45, 0.85, r);
  float v = amp * ang * mix(wave, 1.0, floorv);
  v += uHaze * exp(-pow(th / uSpread, 2.0)) * smoothstep(0.03, 0.3, r);
  v *= uHeat;

  for (int k = 0; k < 3; k++) {
    vec2 pulse = uWaves[k];
    if (pulse.y <= 0.0) continue;
    float band = rise - pulse.x;
    v += pulse.y * exp(-band * band / 0.2) * ang * core * mix(0.35, 1.0, wave);
  }
  v *= 1.0 + uCursor.z * near;
  v += uCursor.z * near * 0.05 * ang;
  v *= 1.0 - smoothstep(uIntro.x - 1.1, uIntro.x, rise);
  v += uIntro.y * exp(-pow((rise - uIntro.x + 0.45) / 0.4, 2.0)) * ang * core * mix(0.3, 1.0, wave) * 0.5;

  vec4 ink = ramp(v);
  ink *= feather(uv.x, uFade * 0.34) * feather(uv.y, uFade * 0.44);
  float speck = (speckle(gl_FragCoord.xy) - 0.5) * uGrain + (hash12(gl_FragCoord.xy) - 0.5) / 255.0;
  if (uBackground.a > 0.5) {
    vec3 col = ink.rgb + uBackground.rgb * (1.0 - ink.a) + speck;
    outColor = vec4(clamp(col, 0.0, 1.0), 1.0) * uOpacity;
    return;
  }
  vec3 col = ink.rgb + speck * ink.a;
  outColor = vec4(clamp(col, 0.0, ink.a), ink.a) * uOpacity;
}"""

/**
 * Options (desktop defaults): colors ["#4a3a9c","#8eb2ea","#6e8c3c","#d6f2ef","#f2d48c"] (max 8),
 * backgroundColor "transparent", source "bottom" (top, left, right, center), tilt 0 (-180..180),
 * spacing 1 (0.2..4), spread 1 (0.1..6), stretch 1 (0.25..4), sharpness 1 (0.1..6), heat 1 (0..4),
 * fill 0.3, haze 0.25, shimmer 0 (0..2), speed 1 (-10..10), grain 0.25, fade 0, opacity 1 (all 0..1
 * unless noted), intro true. Pointer options (mouseInteraction and so on) are ignored.
 */
class HeatwaveRenderer : WrappedGlRenderer {
  override var pixelRatio: Float = 1f

  private var program: GlProgram? = null
  private var vao = 0
  private var width = 1
  private var height = 1
  private var opts: Map<String, Any> = emptyMap()
  private val colorData = FloatArray(MAX_COLORS * 3)
  private val waveData = FloatArray(MAX_WAVES * 2)

  override fun setup(width: Int, height: Int) {
    this.width = max(1, width)
    this.height = max(1, height)
    if (program == null) {
      program = GlProgram(FULLSCREEN_VERT, HEATWAVE_FRAGMENT)
      vao = genVao()
    }
  }

  override fun setOptions(options: Map<String, Any>) {
    opts = options
  }

  override fun draw(timeSec: Float) {
    val p = program ?: return
    val o = opts
    val colors = o.textList("colors", DEFAULT_COLORS).take(MAX_COLORS)
    colorData.fill(0f)
    colors.forEachIndexed { i, c ->
      val argb = parseColor(c, 0xFFFFFFFF.toInt())
      colorData[i * 3] = redOf(argb)
      colorData[i * 3 + 1] = greenOf(argb)
      colorData[i * 3 + 2] = blueOf(argb)
    }
    val bg = parseColor(o.text("backgroundColor", "transparent"), 0)
    val source = o.text("source", "bottom")
    val aspect = width.toFloat() / height
    // origin x, origin y, angle, scale
    val place = when (source) {
      "top" -> floatArrayOf(0.5f, 0.92f, PI.toFloat(), 1f)
      "left" -> floatArrayOf(0.08f, 0.5f, (PI / 2).toFloat(), 1f / aspect)
      "right" -> floatArrayOf(0.92f, 0.5f, (-PI / 2).toFloat(), 1f / aspect)
      "center" -> floatArrayOf(0.5f, 0.5f, 0f, 1.84f)
      else -> floatArrayOf(0.5f, 0.08f, 0f, 1f)
    }
    val tilt = clampf(o.num("tilt", 0f), -180f, 180f)
    val speed = clampf(o.num("speed", 1f), -10f, 10f)
    val t = max(0f, timeSec)
    val introOn = o.flag("intro", true)
    val ramp = if (introOn) clampf(t / INTRO_SECONDS, 0f, 1f) else 1f
    val eased = 1f - (1f - ramp) * (1f - ramp)

    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    GLES20.glViewport(0, 0, width, height)
    GLES20.glDisable(GLES20.GL_BLEND)
    p.use()
    android.opengl.GLES30.glBindVertexArray(vao)
    GLES20.glUniform2f(p.u("uRes"), width.toFloat(), height.toFloat())
    GLES20.glUniform1f(p.u("uTime"), t * speed)
    GLES20.glUniform3fv(p.u("uColors"), MAX_COLORS, colorData, 0)
    GLES20.glUniform1f(p.u("uColorCount"), colors.size.toFloat())
    GLES20.glUniform4f(
      p.u("uBackground"), redOf(bg), greenOf(bg), blueOf(bg),
      if (alphaOf(bg) > 0.5f) 1f else 0f,
    )
    GLES20.glUniform2f(p.u("uOrigin"), place[0], place[1])
    GLES20.glUniform1f(p.u("uScale"), place[3])
    GLES20.glUniform1f(p.u("uAngle"), place[2] + tilt * PI.toFloat() / 180f)
    GLES20.glUniform1f(p.u("uSpacing"), clampf(o.num("spacing", 1f), 0.2f, 4f))
    GLES20.glUniform1f(p.u("uSpread"), clampf(o.num("spread", 1f), 0.1f, 6f))
    GLES20.glUniform1f(p.u("uStretch"), 0.68f / clampf(o.num("stretch", 1f), 0.25f, 4f))
    GLES20.glUniform1f(p.u("uSharpness"), clampf(o.num("sharpness", 1f), 0.1f, 6f))
    GLES20.glUniform1f(p.u("uHeat"), clampf(o.num("heat", 1f), 0f, 4f))
    GLES20.glUniform1f(p.u("uFill"), clampf(o.num("fill", 0.3f), 0f, 1f))
    GLES20.glUniform1f(p.u("uHaze"), clampf(o.num("haze", 0.25f), 0f, 1f) * 0.1f)
    GLES20.glUniform1f(p.u("uGrain"), clampf(o.num("grain", 0.25f), 0f, 1f))
    GLES20.glUniform1f(p.u("uSeed"), ((t * 60f).toInt() % 4096).toFloat())
    GLES20.glUniform1f(p.u("uShimmer"), clampf(o.num("shimmer", 0f), 0f, 2f))
    GLES20.glUniform1f(p.u("uFlow"), t * (0.7f + abs(speed) * 0.3f))
    GLES20.glUniform4f(p.u("uCursor"), 0f, 0f, 0f, 0f)
    GLES20.glUniform2f(p.u("uDrag"), 0f, 0f)
    GLES20.glUniform2fv(p.u("uWaves"), MAX_WAVES, waveData, 0)
    GLES20.glUniform2f(
      p.u("uIntro"),
      if (ramp >= 1f) 1000f else -0.6f + eased * 10.6f,
      if (ramp >= 1f) 0f else 1f - eased,
    )
    GLES20.glUniform1f(p.u("uFade"), clampf(o.num("fade", 0f), 0f, 1f))
    GLES20.glUniform1f(p.u("uOpacity"), clampf(o.num("opacity", 1f), 0f, 1f))
    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
    android.opengl.GLES30.glBindVertexArray(0)
  }

  override fun release() {
    program?.release()
    program = null
    if (vao != 0) deleteVao(vao)
    vao = 0
  }
}
