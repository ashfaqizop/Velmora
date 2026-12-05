<script lang="ts">
  // A preset's background, shifted for card `index`. Changing preset
  // crossfades between the two; changing card lets the engine glide to the
  // new settings. A scrim keeps text readable at the edges.
  import { fade } from "svelte/transition";
  import Heatwave from "../kit/Heatwave.svelte";
  import Silk from "../kit/Silk.svelte";
  import GradientAscii from "../kit/GradientAscii.svelte";
  import { bgProps, type Preset } from "../../lib/wrapped/presets";

  let { preset, index = 0 }: { preset: Preset; index?: number } = $props();

  // The engines take loose options; each wrapper checks its own.
  const opts: Record<string, never> = $derived(bgProps(preset, index) as Record<string, never>);
</script>

<div class="backdrop" aria-hidden="true" style:--scrim={preset.scrim}>
  {#key preset.id}
    <div class="layer" transition:fade={{ duration: 900 }}>
      {#if preset.bg === "heatwave"}
        <Heatwave {...opts} />
      {:else if preset.bg === "silk"}
        <Silk {...opts} />
      {:else}
        <GradientAscii {...opts} />
      {/if}
    </div>
  {/key}
  <div class="scrim"></div>
</div>

<style>
  .backdrop,
  .layer,
  .scrim {
    position: absolute;
    inset: 0;
  }
  .backdrop {
    pointer-events: none;
    background: #050409;
  }
  .scrim {
    background:
      radial-gradient(130% 90% at 50% 45%, transparent 35%, rgb(4 3 8 / calc(var(--scrim) * 1.3))),
      linear-gradient(180deg, rgb(4 3 8 / calc(var(--scrim) * 0.9)), transparent 22%, transparent 72%, rgb(4 3 8 / calc(var(--scrim) * 1.1)));
  }
</style>
