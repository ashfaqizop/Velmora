// The dot-matrix loader's patterns. Each is brightness (0..1) for the dot
// at row r, column c of an n×n grid, at time t (in cycles: 1 = one loop).
// Velmora's own; the look follows the dot-matrix loader family the
// Reimagined design uses.

export type DotPattern =
  | "spiral"
  | "ripple"
  | "radar"
  | "bars"
  | "orbit"
  | "helix"
  | "snake"
  | "heartbeat"
  | "scan"
  | "rain"
  | "bloom"
  | "blink";

type Fn = (r: number, c: number, t: number, n: number) => number;

const frac = (x: number) => x - Math.floor(x);
/** A tail: 1 at the head, fading over `len` steps behind it. */
const tail = (behind: number, len: number) => (behind < 0 || behind > len ? 0 : Math.pow(1 - behind / (len + 1), 1.6));

/** Cells of a square ring at distance `k` from the edge, clockwise from top-left. */
function ring(n: number, k: number): [number, number][] {
  const out: [number, number][] = [];
  const a = k;
  const b = n - 1 - k;
  if (a > b) return out;
  if (a === b) return [[a, a]];
  for (let c = a; c < b; c++) out.push([a, c]);
  for (let r = a; r < b; r++) out.push([r, b]);
  for (let c = b; c > a; c--) out.push([b, c]);
  for (let r = b; r > a; r--) out.push([r, a]);
  return out;
}

const cache = new Map<string, Map<string, number>>();
/** Position of each cell along a path, memoised per grid size. */
function order(name: string, n: number, build: () => [number, number][]) {
  const key = `${name}:${n}`;
  let m = cache.get(key);
  if (!m) {
    m = new Map();
    build().forEach(([r, c], i) => m!.set(`${r},${c}`, i));
    cache.set(key, m);
  }
  return m;
}

const spiralPath = (n: number) => () => {
  const out: [number, number][] = [];
  for (let k = 0; k <= (n - 1) / 2; k++) out.push(...ring(n, k));
  return out;
};
const snakePath = (n: number) => () => {
  const out: [number, number][] = [];
  for (let r = 0; r < n; r++) for (let i = 0; i < n; i++) out.push([r, r % 2 ? n - 1 - i : i]);
  return out;
};

export const PATTERNS: Record<DotPattern, Fn> = {
  // A four-dot tail spiralling in from the edge to the centre.
  spiral(r, c, t, n) {
    const o = order("spiral", n, spiralPath(n));
    const len = n * n;
    const head = frac(t) * (len + 4);
    return tail(head - (o.get(`${r},${c}`) ?? 0), 4);
  },
  // Rings spreading out of the centre.
  ripple(r, c, t, n) {
    const m = (n - 1) / 2;
    const d = Math.hypot(r - m, c - m) / (m * Math.SQRT2);
    const w = Math.cos((d - frac(t)) * Math.PI * 2);
    return Math.pow(Math.max(0, w), 3);
  },
  // A radar arm sweeping round, with a wake behind it.
  radar(r, c, t, n) {
    const m = (n - 1) / 2;
    if (r === m && c === m) return 0.9;
    const a = frac(Math.atan2(c - m, m - r) / (Math.PI * 2));
    const behind = frac(frac(t) - a);
    return Math.pow(1 - behind, 5);
  },
  // An equaliser: each column jumps to its own level.
  bars(r, c, t, n) {
    const k = t * 2.2;
    const h = 0.5 + 0.5 * Math.sin(k * Math.PI * 2 * (1 + c * 0.37) + c * 1.7) * Math.cos(k * Math.PI * (0.6 + c * 0.21));
    const lit = Math.round(1 + h * (n - 1));
    const fromBottom = n - r;
    return fromBottom <= lit ? (fromBottom === lit ? 1 : 0.55) : 0;
  },
  // Outer ring clockwise, inner ring the other way, centre breathing.
  orbit(r, c, t, n) {
    const outer = ring(n, 0);
    const inner = ring(n, 1);
    const oi = outer.findIndex(([a, b]) => a === r && b === c);
    if (oi >= 0) {
      const head = frac(t) * outer.length;
      return tail(frac((head - oi) / outer.length) * outer.length, 3);
    }
    const ii = inner.findIndex(([a, b]) => a === r && b === c);
    if (ii >= 0) {
      const head = frac(-t * 1.3) * inner.length;
      return tail(frac((ii - head) / inner.length) * inner.length, 2) * 0.85;
    }
    return 0.35 + 0.65 * Math.pow(Math.sin(t * Math.PI * 2) * 0.5 + 0.5, 2);
  },
  // Two strands of a helix with rungs between them.
  helix(r, c, t, n) {
    const ph = (c / n) * Math.PI * 2 - t * Math.PI * 2;
    const m = (n - 1) / 2;
    const a = m + Math.sin(ph) * m;
    const b = m - Math.sin(ph) * m;
    const near = Math.max(1 - Math.abs(r - a), 1 - Math.abs(r - b), 0);
    const rung = Math.abs(Math.cos(ph)) < 0.25 ? 0.4 : 0;
    return Math.max(Math.pow(near, 1.5), rung);
  },
  // A snake running the rows back and forth.
  snake(r, c, t, n) {
    const o = order("snake", n, snakePath(n));
    const len = n * n;
    const head = frac(t) * len;
    return tail(frac((head - (o.get(`${r},${c}`) ?? 0)) / len) * len, 5);
  },
  // Two quick beats from the centre, then a rest.
  heartbeat(r, c, t, n) {
    const m = (n - 1) / 2;
    const d = (Math.abs(r - m) + Math.abs(c - m)) / (m * 2);
    const p = frac(t);
    const beat = (s: number) => {
      const x = (p - s) * 6 - d;
      return x > 0 && x < 1 ? Math.sin(x * Math.PI) : 0;
    };
    return Math.max(beat(0), beat(0.22) * 0.75);
  },
  // A CRT scanline moving down, leaving phosphor glow.
  scan(r, c, t, n) {
    const head = frac(t) * (n + 2);
    const behind = head - r;
    return behind < 0 ? 0 : Math.pow(Math.max(0, 1 - behind / 3), 2) * (0.85 + 0.15 * Math.sin(c * 3 + t * 20));
  },
  // Drops falling down each column at their own pace.
  rain(r, c, t, n) {
    const speed = 1 + ((c * 7) % 5) * 0.18;
    const head = frac(t * speed + c * 0.37) * (n + 3);
    return tail(head - r, 2);
  },
  // A soft diagonal bloom sweeping across.
  bloom(r, c, t, n) {
    const d = (r + c) / (2 * (n - 1));
    return Math.pow(Math.max(0, Math.cos((d - frac(t) * 1.4 + 0.2) * Math.PI * 2.2)), 4);
  },
  // Random dots blinking, like a busy matrix.
  blink(r, c, t) {
    const seed = Math.sin(r * 12.9898 + c * 78.233) * 43758.5453;
    const off = frac(seed);
    return Math.pow(Math.max(0, Math.sin((t * 1.3 + off) * Math.PI * 2)), 6);
  },
};

export type DotShape = "square" | "circle" | "diamond";

/** Whether the dot at r, c is part of the shape. */
export function inShape(shape: DotShape, r: number, c: number, n: number) {
  const m = (n - 1) / 2;
  if (shape === "circle") return Math.hypot(r - m, c - m) <= m + 0.35;
  if (shape === "diamond") return Math.abs(r - m) + Math.abs(c - m) <= m;
  return true;
}

// One animation frame loop for every loader on screen.
const subs = new Set<(now: number) => void>();
let raf = 0;
function frame(now: number) {
  if (!document.hidden) for (const f of subs) f(now);
  raf = subs.size ? requestAnimationFrame(frame) : 0;
}
export function onFrame(f: (now: number) => void) {
  subs.add(f);
  if (!raf) raf = requestAnimationFrame(frame);
  return () => subs.delete(f);
}
