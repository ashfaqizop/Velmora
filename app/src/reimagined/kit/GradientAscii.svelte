<script lang="ts">
  // Gradient ASCII background (React Bits), ported in ./gl/ascii.ts. Fills its
  // parent; every engine option is a prop. `engine` hands the running engine
  // to the caller (Wrapped's exporter draws a frame and reads the canvas).
  import { onMount } from "svelte";
  import type { Engine } from "./gl/common";
  import { mountAscii, asciiSettings, type AsciiOptions } from "./gl/ascii";

  let {
    class: cls = "",
    engine = $bindable(null),
    ...opts
  }: Partial<AsciiOptions> & { class?: string; engine?: Engine | null } = $props();

  let box: HTMLDivElement;
  let canvas: HTMLCanvasElement;
  const settings = $derived(asciiSettings(opts));

  onMount(() => {
    const e = mountAscii(box, canvas, () => settings);
    engine = e;
    return () => {
      e?.destroy();
      engine = null;
    };
  });

  $effect(() => {
    void settings;
    engine?.wake();
  });
</script>

<div bind:this={box} class="rx-gl {cls}" aria-hidden="true"><canvas bind:this={canvas}></canvas></div>

<style>
  .rx-gl {
    position: relative;
    width: 100%;
    height: 100%;
    overflow: hidden;
    pointer-events: none;
  }
  canvas {
    position: absolute;
    inset: 0;
    display: block;
    width: 100%;
    height: 100%;
  }
</style>
