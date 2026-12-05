<script lang="ts">
  // Gradient Text (React Bits) / Animated Gradient Text (Magic UI): text
  // filled with the accent colours, drifting slowly.
  import type { Snippet } from "svelte";
  let {
    children,
    colors = ["var(--rx-accent-3)", "var(--rx-accent)", "var(--rx-accent-2)", "var(--rx-accent-3)"],
    speed = 8,
    class: cls = "",
  }: { children: Snippet; colors?: string[]; speed?: number; class?: string } = $props();
</script>

<span class="grad {cls}" style:--g="linear-gradient(90deg, {colors.join(', ')})" style:--dur="{speed}s">{@render children()}</span>

<style>
  .grad {
    color: transparent;
    background-image: var(--g);
    background-size: 300% 100%;
    background-clip: text;
    -webkit-background-clip: text;
    animation: drift var(--dur) ease-in-out infinite alternate;
  }
  @keyframes drift {
    from {
      background-position: 0% 50%;
    }
    to {
      background-position: 100% 50%;
    }
  }
  :global(:root:not([data-motion="full"])) .grad {
    animation: none;
  }
</style>
