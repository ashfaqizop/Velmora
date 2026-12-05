<script lang="ts">
  // Blur Fade (Magic UI): content fades up out of a blur as it scrolls in.
  import type { Snippet } from "svelte";
  import { inview } from "./actions";
  let { children, delay = 0, y = 10, class: cls = "" }: { children: Snippet; delay?: number; y?: number; class?: string } = $props();
  let shown = $state(false);
</script>

<div class="bf {cls}" class:shown style:--d="{delay}ms" style:--y="{y}px" use:inview={() => (shown = true)}>{@render children()}</div>

<style>
  .bf {
    opacity: 0;
    filter: blur(8px);
    translate: 0 var(--y);
    transition:
      opacity 640ms var(--rx-ease) var(--d),
      filter 640ms var(--rx-ease) var(--d),
      translate 720ms var(--rx-ease) var(--d);
  }
  .bf.shown {
    opacity: 1;
    filter: none;
    translate: 0 0;
  }
  :global(:root:not([data-motion="full"])) .bf {
    filter: none;
    translate: none;
  }
</style>
