// Wrapped's designs. A preset is a whole look: one of the three React Bits
// backgrounds with its settings, how the background shifts from card to
// card, the typefaces, the palette and the layout's character. Each Wrapped
// gets one at random the first time it opens; you can change it, and the
// choice is remembered for that Wrapped.

import * as api from "../api";
import type { Side } from "./stats";

export type BgKind = "heatwave" | "ascii" | "silk";
/** bold: big grotesque type, left aligned. editorial: serif, centred, airy. terminal: mono, framed. */
export type Style = "bold" | "editorial" | "terminal";

export interface Preset {
  id: string;
  name: string;
  blurb: string;
  bg: BgKind;
  /** Engine options for the background (see reimagined/kit/gl). */
  props: Record<string, unknown>;
  /** Per-card changes to the background, so each card feels different. */
  vary: (i: number) => Record<string, unknown>;
  style: Style;
  font: { display: string; body: string; mono: string; weight: number; italic: boolean; upper: boolean; tracking: number };
  /** Text, quieter text, the highlight and the glass behind panels. */
  ink: string;
  sub: string;
  accent: string;
  panel: string;
  /** How hard to darken the background behind text (0–1). */
  scrim: number;
  /** For the picker's swatch. */
  swatch: string[];
}

const BRICO = '"Bricolage Grotesque Variable", "Geist Variable", sans-serif';
const SERIF = '"Instrument Serif", Georgia, serif';
const GEIST = '"Geist Variable", "Segoe UI Variable Text", sans-serif';
const MONO = '"Geist Mono Variable", "Cascadia Mono", monospace';

const SOURCES = ["bottom", "left", "top", "right", "center"] as const;

export const PRESETS: Preset[] = [
  {
    id: "ember",
    name: "Ember",
    blurb: "Heat rising off a summer road",
    bg: "heatwave",
    props: { colors: ["#1c0826", "#7a1f5c", "#ff5a3c", "#ffb347", "#fff1c1"], spread: 1.5, heat: 1.15, fill: 0.35, haze: 0.4, shimmer: 0.7, grain: 0.2, speed: 0.9, mouseInteraction: false, clickWave: false },
    vary: (i) => ({ source: SOURCES[i % 4], tilt: ((i * 23) % 50) - 25 }),
    style: "bold",
    font: { display: BRICO, body: GEIST, mono: MONO, weight: 800, italic: false, upper: false, tracking: -0.045 },
    ink: "#fff8ef",
    sub: "rgb(255 236 220 / 74%)",
    accent: "#ffb347",
    panel: "rgb(28 8 20 / 46%)",
    scrim: 0.45,
    swatch: ["#1c0826", "#7a1f5c", "#ff5a3c", "#ffb347"],
  },
  {
    id: "solstice",
    name: "Solstice",
    blurb: "Long light on the shortest night",
    bg: "heatwave",
    props: { colors: ["#07142b", "#2b47b8", "#8eb2ea", "#f2d48c", "#fff8e7"], spread: 2.2, stretch: 1.4, heat: 0.95, fill: 0.2, haze: 0.5, shimmer: 0.4, grain: 0.14, speed: 0.6, mouseInteraction: false, clickWave: false },
    vary: (i) => ({ source: i % 2 ? "top" : "bottom", spacing: 0.8 + (i % 3) * 0.25 }),
    style: "editorial",
    font: { display: SERIF, body: GEIST, mono: MONO, weight: 400, italic: true, upper: false, tracking: -0.02 },
    ink: "#fbf6ea",
    sub: "rgb(236 238 255 / 72%)",
    accent: "#f2d48c",
    panel: "rgb(6 14 40 / 46%)",
    scrim: 0.4,
    swatch: ["#07142b", "#2b47b8", "#8eb2ea", "#f2d48c"],
  },
  {
    id: "mirage",
    name: "Mirage",
    blurb: "A cool shimmer from the centre out",
    bg: "heatwave",
    props: { colors: ["#03131a", "#0e5e6f", "#3fd0c9", "#c6ffdd", "#fbffe2"], source: "center", spread: 3, sharpness: 0.8, heat: 1, fill: 0.25, haze: 0.3, shimmer: 1, grain: 0.22, speed: 0.7, mouseInteraction: false, clickWave: false },
    vary: (i) => ({ tilt: (i * 41) % 360 - 180, spacing: 0.9 + (i % 4) * 0.2 }),
    style: "bold",
    font: { display: GEIST, body: GEIST, mono: MONO, weight: 760, italic: false, upper: true, tracking: -0.03 },
    ink: "#effffb",
    sub: "rgb(210 255 245 / 70%)",
    accent: "#7cf2e6",
    panel: "rgb(2 20 26 / 48%)",
    scrim: 0.5,
    swatch: ["#03131a", "#0e5e6f", "#3fd0c9", "#c6ffdd"],
  },
  {
    id: "terminal",
    name: "Terminal",
    blurb: "Green glyphs on a dark horizon",
    bg: "ascii",
    props: { colors: ["#04140a", "#00c46a", "#9dffcf", "#e8fff3"], shape: "horizon", characters: " .:-=+*#%@", cellSize: 16, density: 0.85, glow: 0.5, flicker: 0.35, grain: 0.1, mouseInteraction: false, clickEffect: "none" },
    vary: (i) => ({ variation: i * 3, shape: i % 3 === 2 ? "rise" : "horizon" }),
    style: "terminal",
    font: { display: MONO, body: MONO, mono: MONO, weight: 700, italic: false, upper: true, tracking: -0.02 },
    ink: "#e8fff3",
    sub: "rgb(170 255 210 / 72%)",
    accent: "#3dff9a",
    panel: "rgb(2 14 6 / 62%)",
    scrim: 0.55,
    swatch: ["#04140a", "#00c46a", "#9dffcf", "#3dff9a"],
  },
  {
    id: "eclipse",
    name: "Eclipse",
    blurb: "A corona of type around the dark",
    bg: "ascii",
    props: { colors: ["#ff6a00", "#ffd0a1", "#fff3e0"], shape: "eclipse", characters: " ·•○◎●", cellSize: 20, density: 0.75, glow: 0.7, softness: 0.7, flicker: 0.2, grain: 0.08, mouseInteraction: false, clickEffect: "none" },
    vary: (i) => ({ variation: i * 5, scale: 0.85 + (i % 3) * 0.2 }),
    style: "editorial",
    font: { display: SERIF, body: GEIST, mono: MONO, weight: 400, italic: false, upper: false, tracking: -0.02 },
    ink: "#fff6ec",
    sub: "rgb(255 226 200 / 72%)",
    accent: "#ffb37a",
    panel: "rgb(20 8 0 / 50%)",
    scrim: 0.35,
    swatch: ["#0b0602", "#ff6a00", "#ffd0a1", "#fff3e0"],
  },
  {
    id: "blueprint",
    name: "Blueprint",
    blurb: "Plotted in blue, printed in light",
    bg: "ascii",
    props: { colors: ["#1e3fd8", "#f6f8ff", "#a5d8ff", "#38bdf8"], shape: "rise", cellSize: 18, density: 0.8, glow: 0.3, flicker: 0.15, grain: 0.08, mouseInteraction: false, clickEffect: "none" },
    vary: (i) => ({ variation: i * 2, shape: (["rise", "pinch", "horizon"] as const)[i % 3] }),
    style: "bold",
    font: { display: BRICO, body: GEIST, mono: MONO, weight: 780, italic: false, upper: true, tracking: -0.035 },
    ink: "#f6f8ff",
    sub: "rgb(205 225 255 / 74%)",
    accent: "#7cc8ff",
    panel: "rgb(4 10 40 / 50%)",
    scrim: 0.5,
    swatch: ["#060a24", "#1e3fd8", "#a5d8ff", "#38bdf8"],
  },
  {
    id: "velvet",
    name: "Velvet",
    blurb: "Folds of plum and rose",
    bg: "silk",
    props: { color: "#5b2a86", sheenColor: "#ffd1f0", speed: 3.5, scale: 1.1, depth: 0.7, glow: 0.5, sheen: 0.8, noiseIntensity: 1.1, mouseInteraction: false, clickRipple: false },
    vary: (i) => ({ rotation: (i * 0.55) % 3.14, variation: i }),
    style: "editorial",
    font: { display: SERIF, body: GEIST, mono: MONO, weight: 400, italic: true, upper: false, tracking: -0.025 },
    ink: "#fff4fb",
    sub: "rgb(255 220 244 / 72%)",
    accent: "#ffb8e6",
    panel: "rgb(30 8 40 / 44%)",
    scrim: 0.4,
    swatch: ["#24102f", "#5b2a86", "#c77dff", "#ffd1f0"],
  },
  {
    id: "chrome",
    name: "Chrome",
    blurb: "Liquid metal under studio light",
    bg: "silk",
    props: { color: "#7d838f", sheenColor: "#ffffff", speed: 4, scale: 0.9, depth: 0.85, glow: 0.35, sheen: 1, noiseIntensity: 0.8, mouseInteraction: false, clickRipple: false },
    vary: (i) => ({ rotation: 0.4 + (i * 0.37) % 2.4, variation: i * 2 }),
    style: "bold",
    font: { display: GEIST, body: GEIST, mono: MONO, weight: 720, italic: false, upper: false, tracking: -0.055 },
    ink: "#ffffff",
    sub: "rgb(235 240 250 / 76%)",
    accent: "#dfe8ff",
    panel: "rgb(10 12 18 / 50%)",
    scrim: 0.55,
    swatch: ["#15171c", "#4a4f59", "#a7adb8", "#ffffff"],
  },
  {
    id: "noir",
    name: "Noir",
    blurb: "Black silk with a thread of gold",
    bg: "silk",
    props: { color: "#22222a", sheenColor: "#d8b26e", speed: 2.5, scale: 1.3, depth: 0.9, glow: 0.6, sheen: 0.9, noiseIntensity: 1.6, mouseInteraction: false, clickRipple: false },
    vary: (i) => ({ rotation: 2.2 - (i * 0.41) % 2, variation: i * 3 }),
    style: "terminal",
    font: { display: BRICO, body: GEIST, mono: MONO, weight: 700, italic: false, upper: true, tracking: -0.02 },
    ink: "#f6efe2",
    sub: "rgb(230 218 196 / 70%)",
    accent: "#d8b26e",
    panel: "rgb(8 8 10 / 56%)",
    scrim: 0.3,
    swatch: ["#0a0a0d", "#22222a", "#8a7444", "#d8b26e"],
  },
];

export const presetById = (id: string | null | undefined) => PRESETS.find((p) => p.id === id) ?? null;

/** The preset this Wrapped uses: the one picked before, or a new random one. */
export async function presetFor(side: Side, key: string): Promise<Preset> {
  const k = `preset:${side}:${key}`;
  const saved = presetById(await api.wrappedMetaGet(k).catch(() => null));
  if (saved) return saved;
  const p = PRESETS[Math.floor(Math.random() * PRESETS.length)];
  api.wrappedMetaSet(k, p.id).catch(() => {});
  return p;
}

export function choosePreset(side: Side, key: string, p: Preset) {
  api.wrappedMetaSet(`preset:${side}:${key}`, p.id).catch(() => {});
}

/** The background's options for card `i`. */
export const bgProps = (p: Preset, i: number) => ({ ...p.props, ...p.vary(i) });
