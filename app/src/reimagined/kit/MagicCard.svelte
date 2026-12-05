<script lang="ts">
  // Magic Card (after Magic UI) with React Bits' Spotlight Card: a glass
  // card whose border and surface light up around the pointer.
  import type { Snippet } from "svelte";
  import { pointer, tilt as tiltAction } from "./actions";

  let {
    children,
    as = "div",
    spot = "var(--rx-accent)",
    size = 260,
    tilt = false,
    interactive = false,
    selected = false,
    class: cls = "",
    onclick,
    ...rest
  }: {
    children?: Snippet;
    as?: "div" | "button" | "article" | "section";
    spot?: string;
    size?: number;
    tilt?: boolean;
    interactive?: boolean;
    selected?: boolean;
    class?: string;
    onclick?: (e: MouseEvent) => void;
    [k: string]: unknown;
  } = $props();
</script>

<svelte:element
  this={as}
  class="magic {cls}"
  class:interactive={interactive || !!onclick}
  class:selected
  style:--spot={spot}
  style:--spot-size="{size}px"
  use:pointer
  use:tiltAction={tilt ? 7 : 0}
  {onclick}
  role={as === "button" ? undefined : onclick ? "button" : undefined}
  {...rest}
>
  <span class="edge" aria-hidden="true"></span>
  <span class="glow" aria-hidden="true"></span>
  <div class="body">{@render children?.()}</div>
</svelte:element>

<style>
  .magic {
    all: unset;
    box-sizing: border-box;
    position: relative;
    display: block;
    isolation: isolate;
    border-radius: var(--rx-r-lg);
    background: linear-gradient(180deg, rgb(255 255 255 / 4.5%), rgb(255 255 255 / 1.5%));
    box-shadow: var(--rx-shadow);
    color: var(--rx-ink);
    --hover: 0;
    transition:
      transform 420ms var(--rx-ease),
      background 300ms ease;
  }
  /* The border: a hairline everywhere, bright where the pointer is. */
  .edge {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    padding: 1px;
    background:
      radial-gradient(var(--spot-size) circle at var(--mx, -999px) var(--my, -999px), var(--spot), transparent 70%),
      linear-gradient(var(--rx-line), var(--rx-line));
    mask:
      linear-gradient(#000 0 0) content-box,
      linear-gradient(#000 0 0);
    mask-composite: exclude;
    pointer-events: none;
    z-index: 2;
  }
  .glow {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    background: radial-gradient(calc(var(--spot-size) * 1.4) circle at var(--mx, -999px) var(--my, -999px), color-mix(in oklab, var(--spot) 13%, transparent), transparent 70%);
    opacity: var(--hover);
    transition: opacity 300ms ease;
    pointer-events: none;
    z-index: 0;
  }
  .body {
    position: relative;
    z-index: 1;
    height: 100%;
  }
  .interactive {
    cursor: pointer;
  }
  .interactive:active {
    transform: scale(0.985);
  }
  .magic:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  .selected {
    background: linear-gradient(180deg, color-mix(in oklab, var(--rx-accent) 14%, transparent), rgb(255 255 255 / 2%));
  }
  .selected .edge {
    background:
      radial-gradient(var(--spot-size) circle at var(--mx, -999px) var(--my, -999px), var(--spot), transparent 70%),
      linear-gradient(color-mix(in oklab, var(--rx-accent) 60%, transparent), color-mix(in oklab, var(--rx-accent) 60%, transparent));
  }
</style>
