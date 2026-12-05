// Shared plumbing for the WebGL2 backgrounds ported from React Bits
// (Silk, Heatwave, Gradient ASCII). Each engine is a plain module that takes
// a container, a canvas and a settings getter, so the Svelte wrapper stays
// thin and Wrapped's exporter can drive the same engine off screen.
import { motion } from "../../../lib/motion.svelte";
import { resolveColor } from "../actions";

export interface Engine {
  /** Redraw now if idle and start the loop if it should run. */
  wake(): void;
  /** Draw one frame synchronously (the exporter reads the canvas right after). */
  draw(): void;
  destroy(): void;
}

/** Anything short of full motion freezes the backgrounds on one frame. */
export const still = () => motion.level !== "full";

/** The window is hidden or the video player covers the app. */
export const covered = () => document.hidden || document.documentElement.classList.contains("player-active");

/** Calls `fn` when the video player opens or closes. */
export function watchCover(fn: () => void): () => void {
  const mo = new MutationObserver(fn);
  mo.observe(document.documentElement, { attributes: true, attributeFilter: ["class"] });
  return () => mo.disconnect();
}

/** CSS colour (including `var(--rx-…)`) → a colour the 2D canvas understands. */
export function cssColor(value: string): string {
  const v = String(value || "").trim();
  return v.includes("var(") ? resolveColor(v) : v;
}

export const clamp = (value: number, min: number, max: number) => Math.min(max, Math.max(min, value));
