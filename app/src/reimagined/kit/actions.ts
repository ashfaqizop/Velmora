// Small behaviours shared by the Reimagined kit, as Svelte actions.
// Each one checks the Motion setting (<html data-motion>) when it runs.

const level = () => document.documentElement.dataset.motion ?? "full";
const full = () => level() === "full";

/**
 * Pointer position as --mx / --my (px, relative to the element) and
 * --mx-p / --my-p (0..1), plus --hover 0/1. Drives Magic Card, Spotlight
 * and the glare. One listener, written once per frame.
 */
export function pointer(node: HTMLElement) {
  let frame = 0;
  let x = 0;
  let y = 0;
  const write = () => {
    frame = 0;
    const r = node.getBoundingClientRect();
    node.style.setProperty("--mx", `${x - r.left}px`);
    node.style.setProperty("--my", `${y - r.top}px`);
    node.style.setProperty("--mx-p", `${(x - r.left) / Math.max(1, r.width)}`);
    node.style.setProperty("--my-p", `${(y - r.top) / Math.max(1, r.height)}`);
  };
  const move = (e: PointerEvent) => {
    x = e.clientX;
    y = e.clientY;
    if (!frame) frame = requestAnimationFrame(write);
  };
  const enter = (e: PointerEvent) => {
    move(e);
    node.style.setProperty("--hover", "1");
  };
  const leave = () => node.style.setProperty("--hover", "0");
  node.addEventListener("pointermove", move);
  node.addEventListener("pointerenter", enter);
  node.addEventListener("pointerleave", leave);
  return {
    destroy() {
      cancelAnimationFrame(frame);
      node.removeEventListener("pointermove", move);
      node.removeEventListener("pointerenter", enter);
      node.removeEventListener("pointerleave", leave);
    },
  };
}

/**
 * Click Spark: short lines burst out of the click point. Drawn on one
 * shared canvas over the window, so it works on any element.
 */
let sparkCanvas: HTMLCanvasElement | null = null;
let sparks: { x: number; y: number; a: number; t0: number; color: string }[] = [];
let sparkFrame = 0;

function drawSparks(now: number) {
  const c = sparkCanvas!;
  const ctx = c.getContext("2d")!;
  const dpr = devicePixelRatio || 1;
  if (c.width !== innerWidth * dpr || c.height !== innerHeight * dpr) {
    c.width = innerWidth * dpr;
    c.height = innerHeight * dpr;
  }
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, innerWidth, innerHeight);
  const LIFE = 420;
  sparks = sparks.filter((s) => now - s.t0 < LIFE);
  for (const s of sparks) {
    const p = (now - s.t0) / LIFE;
    const e = 1 - Math.pow(1 - p, 3);
    const d0 = 6 + e * 20;
    const len = 9 * (1 - e);
    ctx.strokeStyle = s.color;
    ctx.globalAlpha = 1 - p;
    ctx.lineWidth = 1.6;
    ctx.lineCap = "round";
    ctx.beginPath();
    ctx.moveTo(s.x + Math.cos(s.a) * d0, s.y + Math.sin(s.a) * d0);
    ctx.lineTo(s.x + Math.cos(s.a) * (d0 + len), s.y + Math.sin(s.a) * (d0 + len));
    ctx.stroke();
  }
  ctx.globalAlpha = 1;
  sparkFrame = sparks.length ? requestAnimationFrame(drawSparks) : 0;
}

/** A CSS colour (variables, relative colours) as the browser computes it, for canvas. */
let probe: HTMLElement | null = null;
export function resolveColor(css: string): string {
  if (!probe) {
    probe = document.createElement("i");
    probe.style.display = "none";
    document.body.appendChild(probe);
  }
  probe.style.color = "";
  probe.style.color = css;
  return getComputedStyle(probe).color || "#fff";
}

export function spark(node: HTMLElement, color?: string) {
  let tint = color;
  const click = (e: MouseEvent) => {
    if (!full() || (e.clientX === 0 && e.clientY === 0)) return;
    if (!sparkCanvas) {
      sparkCanvas = document.createElement("canvas");
      Object.assign(sparkCanvas.style, { position: "fixed", inset: "0", width: "100vw", height: "100vh", pointerEvents: "none", zIndex: "2147483000" });
      document.body.appendChild(sparkCanvas);
    }
    const c = tint ?? resolveColor("var(--rx-accent-2)");
    const now = performance.now();
    for (let i = 0; i < 8; i++) sparks.push({ x: e.clientX, y: e.clientY, a: (i / 8) * Math.PI * 2, t0: now, color: c || "#fff" });
    if (!sparkFrame) sparkFrame = requestAnimationFrame(drawSparks);
  };
  node.addEventListener("click", click);
  return {
    update(c?: string) {
      tint = c;
    },
    destroy() {
      node.removeEventListener("click", click);
    },
  };
}

/**
 * Tilt: the element leans toward the pointer in 3D (Magic UI / React Bits
 * "tilted card"). Needs `pointer` on the same element or its own listener.
 */
export function tilt(node: HTMLElement, amount = 8) {
  let frame = 0;
  let max = amount;
  const move = (e: PointerEvent) => {
    if (!full() || !max) return;
    cancelAnimationFrame(frame);
    frame = requestAnimationFrame(() => {
      const r = node.getBoundingClientRect();
      const px = (e.clientX - r.left) / r.width - 0.5;
      const py = (e.clientY - r.top) / r.height - 0.5;
      node.style.transform = `perspective(900px) rotateX(${(-py * max).toFixed(2)}deg) rotateY(${(px * max).toFixed(2)}deg) scale(1.02)`;
    });
  };
  const leave = () => {
    cancelAnimationFrame(frame);
    node.style.transform = "";
  };
  node.addEventListener("pointermove", move);
  node.addEventListener("pointerleave", leave);
  return {
    update(v: number) {
      max = v;
      if (!v) leave();
    },
    destroy() {
      cancelAnimationFrame(frame);
      node.removeEventListener("pointermove", move);
      node.removeEventListener("pointerleave", leave);
    },
  };
}

/**
 * Magnetic: the element is pulled a few pixels toward the pointer while
 * it hovers, and springs back.
 */
export function magnetic(node: HTMLElement, strength = 0.25) {
  const move = (e: PointerEvent) => {
    if (!full()) return;
    const r = node.getBoundingClientRect();
    const dx = e.clientX - (r.left + r.width / 2);
    const dy = e.clientY - (r.top + r.height / 2);
    node.style.translate = `${(dx * strength).toFixed(1)}px ${(dy * strength).toFixed(1)}px`;
  };
  const leave = () => (node.style.translate = "");
  node.style.transition = "translate 380ms cubic-bezier(0.22, 1, 0.36, 1)";
  node.addEventListener("pointermove", move);
  node.addEventListener("pointerleave", leave);
  return {
    destroy() {
      node.removeEventListener("pointermove", move);
      node.removeEventListener("pointerleave", leave);
    },
  };
}

/** Calls back once when the element first scrolls into view. */
export function inview(node: HTMLElement, cb: () => void) {
  const io = new IntersectionObserver(
    (entries) => {
      if (entries.some((e) => e.isIntersecting)) {
        io.disconnect();
        cb();
      }
    },
    { rootMargin: "0px 0px -8% 0px" },
  );
  io.observe(node);
  return { destroy: () => io.disconnect() };
}

export const motionLevel = level;
export const motionFull = full;
