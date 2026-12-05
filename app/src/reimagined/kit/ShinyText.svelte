<script lang="ts">
  // Shiny Text (React Bits) / Animated Shiny Text (Magic UI): a band of
  // light passing over muted text.
  import type { Snippet } from "svelte";
  let { children, speed = 4, class: cls = "" }: { children: Snippet; speed?: number; class?: string } = $props();
</script>

<span class="shiny {cls}" style:--dur="{speed}s">{@render children()}</span>

<style>
  .shiny {
    color: transparent;
    background:
      linear-gradient(110deg, transparent 35%, rgb(255 255 255 / 95%) 50%, transparent 65%) 0 0 / 250% 100% no-repeat,
      linear-gradient(var(--rx-muted), var(--rx-muted));
    background-clip: text;
    -webkit-background-clip: text;
    animation: shine var(--dur) linear infinite;
  }
  @keyframes shine {
    from {
      background-position: 150% 0, 0 0;
    }
    to {
      background-position: -150% 0, 0 0;
    }
  }
  :global(:root:not([data-motion="full"])) .shiny {
    animation: none;
    color: var(--rx-ink);
    background: none;
  }
</style>
