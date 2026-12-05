<script lang="ts">
  // The dot-matrix loader: a small grid of dots running a pattern. The
  // Reimagined interface uses it everywhere something is loading. Under
  // Motion: Off it holds one still frame. An optional label is set in Doto.
  import { onMount } from "svelte";
  import { PATTERNS, inShape, onFrame, type DotPattern, type DotShape } from "./dotmatrix";

  let {
    pattern = "spiral",
    shape = "square",
    n = 5,
    size = 36,
    color = "var(--rx-accent-2)",
    speed = 1,
    glow = true,
    label = "",
    text = "",
    class: cls = "",
  }: {
    pattern?: DotPattern;
    shape?: DotShape;
    n?: number;
    size?: number;
    color?: string;
    speed?: number;
    glow?: boolean;
    label?: string;
    text?: string;
    class?: string;
  } = $props();

  const cells = $derived(
    Array.from({ length: n * n }, (_, i) => ({ r: Math.floor(i / n), c: i % n })).map((x) => ({ ...x, on: inShape(shape, x.r, x.c, n) })),
  );
  let dots: HTMLElement[] = $state([]);
  const BASE = 0.12;

  onMount(() => {
    const t0 = performance.now();
    const draw = (now: number) => {
      const still = document.documentElement.dataset.motion === "off";
      const t = still ? 0.3 : ((now - t0) / 1500) * speed;
      const fn = PATTERNS[pattern] ?? PATTERNS.spiral;
      for (let i = 0; i < cells.length; i++) {
        const d = dots[i];
        if (!d || !cells[i].on) continue;
        const v = Math.min(1, Math.max(0, fn(cells[i].r, cells[i].c, t, n)));
        d.style.opacity = String(BASE + v * (1 - BASE));
        d.style.setProperty("--b", v > 0.6 ? String((v - 0.6) / 0.4) : "0");
      }
    };
    return onFrame(draw);
  });
</script>

<span class="dmx {cls}" class:glow style:--size="{size}px" style:--dot-color={color} role="status" aria-label={label || text || "Loading"}>
  <span class="grid" style:--n={n} aria-hidden="true">
    {#each cells as cell, i (i)}
      <i class:off={!cell.on} bind:this={dots[i]}></i>
    {/each}
  </span>
  {#if text}<span class="text">{text}</span>{/if}
</span>

<style>
  .dmx {
    display: inline-flex;
    align-items: center;
    gap: 12px;
    vertical-align: middle;
  }
  .grid {
    display: grid;
    grid-template-columns: repeat(var(--n), 1fr);
    gap: calc(var(--size) / var(--n) * 0.28);
    width: var(--size);
    height: var(--size);
  }
  i {
    display: block;
    border-radius: 50%;
    background: var(--dot-color);
    opacity: 0.12;
    --b: 0;
    will-change: opacity;
  }
  .glow i {
    box-shadow: 0 0 calc(var(--b) * 8px) calc(var(--b) * 1px) var(--dot-color);
  }
  i.off {
    visibility: hidden;
  }
  .text {
    font-family: var(--rx-dot);
    font-weight: 700;
    font-size: calc(var(--size, 36px) * 0.5 + 6px);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--rx-muted);
  }
</style>
