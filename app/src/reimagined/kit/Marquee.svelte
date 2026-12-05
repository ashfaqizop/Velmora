<script lang="ts">
  // Marquee (Magic UI): an endless strip that pauses on hover, with faded edges.
  import type { Snippet } from "svelte";
  let {
    children,
    duration = 40,
    reverse = false,
    vertical = false,
    gap = 16,
    repeat = 3,
    class: cls = "",
  }: { children: Snippet; duration?: number; reverse?: boolean; vertical?: boolean; gap?: number; repeat?: number; class?: string } = $props();
</script>

<div class="marquee {cls}" class:vertical class:reverse style:--dur="{duration}s" style:--gap="{gap}px">
  {#each Array.from({ length: repeat }) as _, i (i)}
    <div class="track" aria-hidden={i > 0}>{@render children()}</div>
  {/each}
</div>

<style>
  .marquee {
    display: flex;
    gap: var(--gap);
    overflow: hidden;
    mask-image: linear-gradient(90deg, transparent, #000 8%, #000 92%, transparent);
  }
  .marquee.vertical {
    flex-direction: column;
    mask-image: linear-gradient(180deg, transparent, #000 8%, #000 92%, transparent);
  }
  .track {
    display: flex;
    flex: none;
    gap: var(--gap);
    animation: slide var(--dur) linear infinite;
  }
  .vertical .track {
    flex-direction: column;
    animation-name: slide-y;
  }
  .reverse .track {
    animation-direction: reverse;
  }
  .marquee:hover .track {
    animation-play-state: paused;
  }
  @keyframes slide {
    to {
      transform: translateX(calc(-100% - var(--gap)));
    }
  }
  @keyframes slide-y {
    to {
      transform: translateY(calc(-100% - var(--gap)));
    }
  }
  :global(:root:not([data-motion="full"])) .track {
    animation: none;
  }
</style>
