<script lang="ts">
  // Aurora (after React Bits): slow bands of coloured light drawn by a
  // fragment shader. Plain WebGL, no library. It renders at reduced
  // resolution and at most 30 fps, stops while the window is hidden or the
  // video player is open, and draws one still frame when motion is reduced.
  import { onMount } from "svelte";
  import { resolveColor } from "./actions";
  import { motion } from "../../lib/motion.svelte";

  let {
    colors = ["var(--rx-accent)", "var(--rx-accent-2)", "var(--rx-accent-3)"],
    amplitude = 1,
    blend = 0.55,
    speed = 1,
    scale = 0.5,
    class: cls = "",
  }: { colors?: string[]; amplitude?: number; blend?: number; speed?: number; scale?: number; class?: string } = $props();

  let canvas: HTMLCanvasElement;

  const VERT = `attribute vec2 p; void main(){ gl_Position = vec4(p, 0.0, 1.0); }`;
  // Simplex noise (Ashima Arts / Stefan Gustavson, MIT) shaping three colour stops.
  const FRAG = `
precision highp float;
uniform float uTime; uniform float uAmp; uniform float uBlend;
uniform vec3 uC0; uniform vec3 uC1; uniform vec3 uC2; uniform vec2 uRes;
vec3 permute(vec3 x){ return mod(((x*34.0)+1.0)*x, 289.0); }
float snoise(vec2 v){
  const vec4 C = vec4(0.211324865405187, 0.366025403784439, -0.577350269189626, 0.024390243902439);
  vec2 i = floor(v + dot(v, C.yy)); vec2 x0 = v - i + dot(i, C.xx);
  vec2 i1 = (x0.x > x0.y) ? vec2(1.0, 0.0) : vec2(0.0, 1.0);
  vec4 x12 = x0.xyxy + C.xxzz; x12.xy -= i1; i = mod(i, 289.0);
  vec3 p = permute(permute(i.y + vec3(0.0, i1.y, 1.0)) + i.x + vec3(0.0, i1.x, 1.0));
  vec3 m = max(0.5 - vec3(dot(x0,x0), dot(x12.xy,x12.xy), dot(x12.zw,x12.zw)), 0.0);
  m = m*m; m = m*m;
  vec3 x = 2.0 * fract(p * C.www) - 1.0; vec3 h = abs(x) - 0.5; vec3 ox = floor(x + 0.5); vec3 a0 = x - ox;
  m *= 1.79284291400159 - 0.85373472095314 * (a0*a0 + h*h);
  vec3 g; g.x = a0.x * x0.x + h.x * x0.y; g.yz = a0.yz * x12.xz + h.yz * x12.yw;
  return 130.0 * dot(m, g);
}
vec3 ramp(float t){ return t < 0.5 ? mix(uC0, uC1, t * 2.0) : mix(uC1, uC2, (t - 0.5) * 2.0); }
void main(){
  vec2 uv = gl_FragCoord.xy / uRes;
  vec3 col = ramp(uv.x);
  float h = snoise(vec2(uv.x * 2.0 + uTime * 0.1, uTime * 0.25)) * 0.5 * uAmp;
  h = exp(h); h = (uv.y * 2.0 - h + 0.2);
  float intensity = 0.6 * h;
  float mid = 0.20;
  float a = smoothstep(mid - uBlend * 0.5, mid + uBlend * 0.5, intensity);
  gl_FragColor = vec4(col * a, a);
}`;

  function rgb(css: string): [number, number, number] {
    const c = resolveColor(css);
    const m = c.match(/[\d.]+/g)?.map(Number) ?? [255, 255, 255];
    if (c.startsWith("oklch") || c.startsWith("oklab") || c.startsWith("color(")) {
      // Let a canvas convert anything the browser understands to sRGB.
      const x = document.createElement("canvas").getContext("2d")!;
      x.fillStyle = c;
      x.fillRect(0, 0, 1, 1);
      const d = x.getImageData(0, 0, 1, 1).data;
      return [d[0] / 255, d[1] / 255, d[2] / 255];
    }
    return [m[0] / 255, m[1] / 255, m[2] / 255];
  }

  onMount(() => {
    const gl = canvas.getContext("webgl", { premultipliedAlpha: true, alpha: true, antialias: false });
    if (!gl) return;
    const sh = (type: number, src: string) => {
      const s = gl.createShader(type)!;
      gl.shaderSource(s, src);
      gl.compileShader(s);
      return s;
    };
    const prog = gl.createProgram()!;
    gl.attachShader(prog, sh(gl.VERTEX_SHADER, VERT));
    gl.attachShader(prog, sh(gl.FRAGMENT_SHADER, FRAG));
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) return;
    gl.useProgram(prog);
    const buf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, buf);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    const loc = gl.getAttribLocation(prog, "p");
    gl.enableVertexAttribArray(loc);
    gl.vertexAttribPointer(loc, 2, gl.FLOAT, false, 0, 0);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
    const u = (n: string) => gl.getUniformLocation(prog, n);
    const uTime = u("uTime"), uAmp = u("uAmp"), uBlend = u("uBlend"), uRes = u("uRes");
    const uC = [u("uC0"), u("uC1"), u("uC2")];

    let palette = "";
    const setColors = () => {
      const now = colors.map((c) => resolveColor(c)).join("|");
      if (now === palette) return;
      palette = now;
      colors.forEach((c, i) => gl.uniform3fv(uC[i], rgb(c)));
    };

    const size = () => {
      const r = canvas.getBoundingClientRect();
      const w = Math.max(1, Math.round(r.width * scale));
      const h = Math.max(1, Math.round(r.height * scale));
      if (canvas.width !== w || canvas.height !== h) {
        canvas.width = w;
        canvas.height = h;
        gl.viewport(0, 0, w, h);
      }
      gl.uniform2f(uRes, w, h);
    };
    const ro = new ResizeObserver(size);
    ro.observe(canvas);

    let raf = 0;
    let last = 0;
    let t = 7;
    const draw = () => {
      setColors();
      gl.uniform1f(uTime, t);
      gl.uniform1f(uAmp, amplitude);
      gl.uniform1f(uBlend, blend);
      gl.clearColor(0, 0, 0, 0);
      gl.clear(gl.COLOR_BUFFER_BIT);
      gl.drawArrays(gl.TRIANGLES, 0, 3);
    };
    const paused = () => document.hidden || document.documentElement.classList.contains("player-active") || motion.level !== "full";
    const loop = (now: number) => {
      raf = requestAnimationFrame(loop);
      if (now - last < 33) return;
      const dt = last ? Math.min(0.1, (now - last) / 1000) : 0;
      last = now;
      if (paused()) return;
      t += dt * speed;
      draw();
    };
    size();
    draw();
    raf = requestAnimationFrame(loop);
    // A still frame whenever the accent changes while paused.
    const mo = new MutationObserver(() => draw());
    mo.observe(document.documentElement, { attributes: true, attributeFilter: ["style"] });
    return () => {
      cancelAnimationFrame(raf);
      ro.disconnect();
      mo.disconnect();
      gl.getExtension("WEBGL_lose_context")?.loseContext();
    };
  });
</script>

<canvas bind:this={canvas} class="aurora {cls}" aria-hidden="true"></canvas>

<style>
  .aurora {
    display: block;
    width: 100%;
    height: 100%;
    pointer-events: none;
  }
</style>
