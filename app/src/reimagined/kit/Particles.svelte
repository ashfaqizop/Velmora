<script lang="ts">
  // Particles (after Magic UI): soft points drifting upward, easing away
  // from the pointer. Canvas 2D, capped at 30 fps; still under reduced motion.
  import { onMount } from "svelte";
  import { resolveColor } from "./actions";
  import { motion } from "../../lib/motion.svelte";

  let {
    quantity = 70,
    color = "var(--rx-ink)",
    size = 1.1,
    ease = 60,
    staticity = 40,
    class: cls = "",
  }: { quantity?: number; color?: string; size?: number; ease?: number; staticity?: number; class?: string } = $props();

  let canvas: HTMLCanvasElement;

  interface P {
    x: number;
    y: number;
    tx: number;
    ty: number;
    s: number;
    a: number;
    ta: number;
    dx: number;
    dy: number;
    m: number;
  }

  onMount(() => {
    const ctx = canvas.getContext("2d")!;
    const dpr = Math.min(2, devicePixelRatio || 1);
    let w = 0;
    let h = 0;
    let ps: P[] = [];
    const mouse = { x: -9999, y: -9999 };
    let fill = resolveColor(color);

    const make = (): P => ({
      x: Math.random() * w,
      y: Math.random() * h,
      tx: 0,
      ty: 0,
      s: Math.random() * 1.6 + size * 0.4,
      a: 0,
      ta: Math.random() * 0.55 + 0.08,
      dx: (Math.random() - 0.5) * 0.12,
      dy: -Math.random() * 0.18 - 0.03,
      m: 0.1 + Math.random() * 4,
    });

    const resize = () => {
      const r = canvas.getBoundingClientRect();
      w = r.width;
      h = r.height;
      canvas.width = Math.round(w * dpr);
      canvas.height = Math.round(h * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ps = Array.from({ length: quantity }, make);
    };
    const ro = new ResizeObserver(resize);
    ro.observe(canvas);

    const onMove = (e: PointerEvent) => {
      const r = canvas.getBoundingClientRect();
      mouse.x = e.clientX - r.left;
      mouse.y = e.clientY - r.top;
    };
    addEventListener("pointermove", onMove, { passive: true });

    const draw = (move: boolean) => {
      ctx.clearRect(0, 0, w, h);
      ctx.fillStyle = fill;
      for (let i = 0; i < ps.length; i++) {
        const p = ps[i];
        if (move) {
          const edge = Math.min(p.x, w - p.x, p.y, h - p.y);
          const fade = Math.min(1, Math.max(0, edge / 40));
          p.a += (p.ta * fade - p.a) * 0.06;
          p.x += p.dx;
          p.y += p.dy;
          p.tx += ((mouse.x / (staticity / p.m) - p.tx) / ease) * 0.4;
          p.ty += ((mouse.y / (staticity / p.m) - p.ty) / ease) * 0.4;
          if (p.y < -10 || p.x < -10 || p.x > w + 10) ps[i] = { ...make(), y: h + 5 };
        } else p.a = p.ta;
        ctx.globalAlpha = p.a;
        ctx.beginPath();
        ctx.arc(p.x + p.tx * 0.12, p.y + p.ty * 0.12, p.s, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.globalAlpha = 1;
    };

    let raf = 0;
    let last = 0;
    const loop = (now: number) => {
      raf = requestAnimationFrame(loop);
      if (now - last < 33) return;
      last = now;
      if (document.hidden || document.documentElement.classList.contains("player-active")) return;
      const still = motion.level !== "full";
      draw(!still);
    };
    resize();
    raf = requestAnimationFrame(loop);
    const mo = new MutationObserver(() => (fill = resolveColor(color)));
    mo.observe(document.documentElement, { attributes: true, attributeFilter: ["style"] });
    return () => {
      cancelAnimationFrame(raf);
      ro.disconnect();
      mo.disconnect();
      removeEventListener("pointermove", onMove);
    };
  });
</script>

<canvas bind:this={canvas} class="particles {cls}" aria-hidden="true"></canvas>

<style>
  .particles {
    display: block;
    width: 100%;
    height: 100%;
    pointer-events: none;
  }
</style>
