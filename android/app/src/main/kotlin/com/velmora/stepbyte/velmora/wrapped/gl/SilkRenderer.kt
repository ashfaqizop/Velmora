// SPDX-License-Identifier: GPL-3.0-or-later
// Silk (React Bits, by David Haz; MIT + Commons Clause): flowing folded fabric
// with a soft sheen and bloom. Ported from desktop's
// app/src/reimagined/kit/gl/silk.ts, which ports the React original. The
// shaders are unchanged; touch input is left out (the uniforms stay at zero).

package com.velmora.stepbyte.velmora.wrapped.gl

import android.opengl.GLES20
import android.opengl.GLES30
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private const val INTRO_SECONDS = 2.2f
private const val INTRO_RUSH = 1.6f
private const val LIGHT_X = -0.55f
private const val LIGHT_Y = 0.7f

private const val SILK = """
uniform vec2 uView;
uniform float uScale;
uniform float uRotation;
uniform float uTime;
uniform float uWave;
uniform float uRipple;
uniform float uFold;
uniform vec2 uShift;
uniform vec4 uPointer;
uniform vec2 uDrag;
uniform vec4 uWaves[4];

const float e = 2.71828182845904523536;

float noise(vec2 texCoord) {
  float G = e;
  vec2 r = (G * sin(G * texCoord));
  return fract(r.x * r.y * (1.0 + texCoord.x));
}

vec2 rotateUvs(vec2 uv, float angle) {
  float c = cos(angle);
  float s = sin(angle);
  mat2 rot = mat2(c, -s, s, c);
  return rot * uv;
}

vec2 bend(vec2 uv) {
  vec2 aspect = vec2(uView.x / uView.y, 1.0);
  vec2 offset = (uv - uPointer.xy) * aspect;
  float touch = uPointer.z * exp(-dot(offset, offset) / (uPointer.w * uPointer.w));
  uv -= uDrag * touch;
  for (int i = 0; i < 4; i++) {
    vec4 wave = uWaves[i];
    if (wave.w <= 0.0) continue;
    vec2 q = (uv - wave.xy) * aspect;
    float dist = length(q);
    float front = dist - wave.z;
    float ring = exp(-front * front * 60.0) * wave.w;
    uv += q / max(dist, 0.0001) / aspect * ring * 0.034 * sin(front * 34.0);
  }
  return uv;
}

float silk(vec2 vUv) {
  vec2 uv = rotateUvs(vUv * uScale, uRotation);
  vec2 tex = uv * uScale + uShift;
  float tOffset = uTime;
  tex.y += 0.03 * uWave * sin(8.0 * tex.x - tOffset);
  return 0.6 + 0.4 * uFold * sin(5.0 * (tex.x + tex.y + cos(3.0 * tex.x + 5.0 * tex.y) + 0.02 * tOffset) + uRipple * sin(20.0 * (tex.x + tex.y - 0.1 * tOffset)));
}
"""

private const val SILK_FIELD = """#version 300 es
precision highp float;
precision highp sampler2D;
$SILK
out vec4 outColor;

void main() {
  vec2 vUv = gl_FragCoord.xy / uView;
  float pattern = silk(bend(vUv));
  float n = clamp((pattern - 0.2) / 0.8, 0.0, 1.0);
  outColor = vec4(pow(n, 6.0), 0.0, 0.0, 1.0);
}"""

private const val SILK_COMPOSITE = """#version 300 es
precision highp float;
precision highp sampler2D;
$SILK
uniform sampler2D uBloom;
uniform vec3 uColor;
uniform vec3 uSheenColor;
uniform float uNoiseIntensity;
uniform float uDepth;
uniform float uSheen;
uniform float uGlow;
uniform float uLightMode;
uniform vec3 uLight;
uniform vec2 uStep;
uniform float uPresence;
uniform float uFade;
out vec4 outColor;

float smootherstep01(float t) {
  t = clamp(t, 0.0, 1.0);
  return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
}

vec3 softClip(vec3 c) {
  vec3 over = max(c - 0.75, 0.0);
  return min(c, 0.75) + 0.25 * (1.0 - exp(-over * 4.0));
}

void main() {
  vec2 vUv = gl_FragCoord.xy / uView;
  vec2 coord = bend(vUv);
  float pattern = silk(coord);
  float rnd = noise(gl_FragCoord.xy);
  float n = clamp((pattern - 0.2) / 0.8, 0.0, 1.0);

  float gx = silk(coord + vec2(uStep.x, 0.0)) - pattern;
  float gy = silk(coord + vec2(0.0, uStep.y)) - pattern;
  vec3 normal = normalize(vec3(-gx * 26.0, -gy * 26.0, 1.0));
  vec3 toLight = normalize(vec3(uLight.xy, 0.85));
  float relief = 1.0 + (dot(normal, toLight) - toLight.z) * 1.8 * uDepth;
  vec3 halfway = normalize(toLight + vec3(0.0, 0.0, 1.0));
  float gloss = pow(max(dot(normal, halfway), 0.0), 48.0) * smoothstep(0.25, 0.85, n);
  float crest = pow(n, 5.0);
  float shine = (gloss * 0.85 + crest * 0.4) * uSheen * (1.0 + uLight.z * 0.6);

  float bloom = 0.0;
  if (uGlow > 0.0) {
    bloom += textureLod(uBloom, vUv, 1.0).r * 0.35;
    bloom += textureLod(uBloom, vUv, 2.0).r * 0.3;
    bloom += textureLod(uBloom, vUv, 3.0).r * 0.2;
    bloom += textureLod(uBloom, vUv, 4.0).r * 0.15;
  }

  vec3 result;
  if (uLightMode > 0.5) {
    float fold = smoothstep(0.28, 0.9, pattern);
    float specular = smoothstep(0.72, 0.98, pattern);
    vec3 shadowColor = uColor * (0.72 - 0.12 * uDepth);
    vec3 bodyColor = min(uColor * 1.18, vec3(1.0));
    vec3 lightBase = mix(shadowColor, bodyColor, fold) * mix(1.0, relief, 0.6);
    lightBase = mix(lightBase, vec3(1.0), clamp(specular * 0.92 + shine * 0.22 + bloom * uGlow * 0.2, 0.0, 1.0));
    float fineNoise = noise(gl_FragCoord.xy * 0.63 + vec2(17.0, 41.0));
    float grainSignal = (rnd + fineNoise - 1.0);
    float grainStrength = clamp(uNoiseIntensity * 0.038, 0.0, 0.16);
    result = clamp(lightBase + grainSignal * grainStrength, 0.0, 1.0);
  } else {
    float grain = rnd / 15.0 * uNoiseIntensity;
    float floorValue = mix(0.2, 0.03, uDepth);
    float curve = uDepth > 0.0 ? pow(n, 1.0 + 1.4 * uDepth) : n;
    float shade = uDepth > 0.0 ? floorValue + (1.0 - floorValue) * curve : pattern;
    vec3 tone = mix(uColor, pow(uColor, vec3(1.45)), (1.0 - n) * uDepth);
    vec3 lit = tone * shade * relief - vec3(grain);
    vec3 tint = mix(uColor, uSheenColor, 0.8);
    vec3 extra = tint * (shine + bloom * uGlow * 0.55);
    float blend = clamp((uSheen + uGlow) * 4.0, 0.0, 1.0);
    result = mix(clamp(lit, 0.0, 1.0), clamp(softClip(lit + extra), 0.0, 1.0), blend);
  }

  float edge = uFade * 0.5;
  float mask = 1.0;
  if (edge > 0.0) {
    mask = smootherstep01(vUv.x / edge) * smootherstep01((1.0 - vUv.x) / edge);
    mask *= smootherstep01(vUv.y / edge) * smootherstep01((1.0 - vUv.y) / edge);
  }
  float alpha = uPresence * mask;
  outColor = vec4(result * alpha, alpha);
}"""

private fun ease(t: Float): Float = t * t * t * (t * (t * 6f - 15f) + 10f)

private fun variationShift(variation: Float): FloatArray {
  if (variation == 0f) return floatArrayOf(0f, 0f)
  fun wave(k: Float): Float {
    val v = sin((variation * 12.9898f + k * 78.233f).toDouble()) * 43758.5453
    return (v - floor(v) - 0.5).toFloat()
  }
  return floatArrayOf(wave(1f) * 6f, wave(2f) * 6f)
}

/**
 * Options (desktop defaults): speed 5 (0 and up), scale 1, color "#7B7481", sheenColor "#ffffff",
 * noiseIntensity 1.5, rotation 0 (radians), sheen 0.5, depth 0.5 (0..1), glow 0.3, ripple 1, wave 1,
 * variation 0, intro true, fade 0 (0..1), lightMode false. Pointer options are ignored.
 */
class SilkRenderer : WrappedGlRenderer {
  override var pixelRatio: Float = 1f

  private var fieldProgram: GlProgram? = null
  private var compositeProgram: GlProgram? = null
  private var vao = 0
  private var texture = 0
  private var framebuffer = 0
  private var targetW = 0
  private var targetH = 0
  private var width = 1
  private var height = 1
  private var opts: Map<String, Any> = emptyMap()
  private val zeroWaves = FloatArray(16)

  override fun setup(width: Int, height: Int) {
    this.width = max(1, width)
    this.height = max(1, height)
    if (fieldProgram == null) {
      fieldProgram = GlProgram(FULLSCREEN_VERT, SILK_FIELD)
      compositeProgram = GlProgram(FULLSCREEN_VERT, SILK_COMPOSITE)
      vao = genVao()
      texture = genTexture()
      framebuffer = genFramebuffer()
    }
    sizeTarget(max(1, (this.width / 4f).roundToInt()), max(1, (this.height / 4f).roundToInt()))
  }

  private fun sizeTarget(w: Int, h: Int) {
    if (targetW == w && targetH == h) return
    targetW = w
    targetH = h
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    allocRgba8(w, h)
    texDefaults(GLES20.GL_LINEAR_MIPMAP_LINEAR)
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
    GLES20.glFramebufferTexture2D(
      GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture, 0,
    )
    checkFramebuffer()
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    // fill the mip chain once so the bloom lookups are complete even before the first field pass
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    GLES30.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
  }

  override fun setOptions(options: Map<String, Any>) {
    opts = options
  }

  private fun setShared(p: GlProgram, w: Int, h: Int, o: Map<String, Any>, flow: Float, unfold: Float) {
    val shift = variationShift(o.num("variation", 0f))
    GLES20.glUniform2f(p.u("uView"), w.toFloat(), h.toFloat())
    GLES20.glUniform1f(p.u("uScale"), o.num("scale", 1f))
    GLES20.glUniform1f(p.u("uRotation"), o.num("rotation", 0f))
    GLES20.glUniform1f(p.u("uTime"), flow - INTRO_RUSH * (1f - unfold))
    GLES20.glUniform1f(p.u("uWave"), max(0f, o.num("wave", 1f)))
    GLES20.glUniform1f(p.u("uRipple"), max(0f, o.num("ripple", 1f)))
    GLES20.glUniform1f(p.u("uFold"), 0.25f + 0.75f * unfold)
    GLES20.glUniform2f(p.u("uShift"), shift[0], shift[1])
    GLES20.glUniform4f(p.u("uPointer"), 0f, 1f, 0f, 0.32f)
    GLES20.glUniform2f(p.u("uDrag"), 0f, 0f)
    GLES20.glUniform4fv(p.u("uWaves"), 4, zeroWaves, 0)
  }

  override fun draw(timeSec: Float) {
    val fp = fieldProgram ?: return
    val cp = compositeProgram!!
    val o = opts
    val t = max(0f, timeSec)
    val speed = o.num("speed", 5f)
    val flow = t * 0.1f * speed
    val intro = if (o.flag("intro", true)) minOf(1f, t / INTRO_SECONDS) else 1f
    val unfold = ease(intro)
    val inv = 1f - intro
    val presence = 1f - inv * inv * inv
    val glow = max(0f, o.num("glow", 0.3f))

    GLES30.glBindVertexArray(vao)
    GLES20.glDisable(GLES20.GL_BLEND)

    if (glow > 0f) {
      sizeTarget(max(1, (width / 4f).roundToInt()), max(1, (height / 4f).roundToInt()))
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
      GLES20.glViewport(0, 0, targetW, targetH)
      fp.use()
      setShared(fp, targetW, targetH, o, flow, unfold)
      GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
      GLES30.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    }

    val color = parseColor(o.text("color", "#7B7481"), 0xFF7B7481.toInt())
    val sheen = parseColor(o.text("sheenColor", "#ffffff"), 0xFFFFFFFF.toInt())
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    GLES20.glViewport(0, 0, width, height)
    cp.use()
    setShared(cp, width, height, o, flow, unfold)
    GLES20.glUniform3f(cp.u("uColor"), redOf(color), greenOf(color), blueOf(color))
    GLES20.glUniform3f(cp.u("uSheenColor"), redOf(sheen), greenOf(sheen), blueOf(sheen))
    GLES20.glUniform1f(cp.u("uNoiseIntensity"), max(0f, o.num("noiseIntensity", 1.5f)))
    GLES20.glUniform1f(cp.u("uDepth"), clampf(o.num("depth", 0.5f), 0f, 1f))
    GLES20.glUniform1f(cp.u("uSheen"), max(0f, o.num("sheen", 0.5f)))
    GLES20.glUniform1f(cp.u("uGlow"), glow)
    GLES20.glUniform1f(cp.u("uLightMode"), if (o.flag("lightMode", false)) 1f else 0f)
    GLES20.glUniform3f(cp.u("uLight"), LIGHT_X, LIGHT_Y, 0f)
    GLES20.glUniform2f(cp.u("uStep"), pixelRatio / width, pixelRatio / height)
    GLES20.glUniform1f(cp.u("uPresence"), presence)
    GLES20.glUniform1f(cp.u("uFade"), clampf(o.num("fade", 0f), 0f, 1f))
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    GLES20.glUniform1i(cp.u("uBloom"), 0)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
    GLES30.glBindVertexArray(0)
  }

  override fun release() {
    fieldProgram?.release()
    compositeProgram?.release()
    fieldProgram = null
    compositeProgram = null
    if (texture != 0) deleteTexture(texture)
    if (framebuffer != 0) deleteFramebuffer(framebuffer)
    if (vao != 0) deleteVao(vao)
    texture = 0
    framebuffer = 0
    vao = 0
    targetW = 0
    targetH = 0
  }
}
