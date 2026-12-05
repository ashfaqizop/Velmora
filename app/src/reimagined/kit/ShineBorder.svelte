<script lang="ts">
  // Shine Border (after Magic UI): the whole edge shimmers with a moving
  // gradient. The parent needs position: relative and a radius.
  let { width = 1, duration = 12, colors = ["var(--rx-accent)", "var(--rx-accent-2)", "var(--rx-accent-3)"] }: { width?: number; duration?: number; colors?: string[] } = $props();
</script>

<div class="shine" style:--bw="{width}px" style:--dur="{duration}s" style:--grad="radial-gradient(transparent, transparent, {colors.join(', ')}, transparent, transparent)" aria-hidden="true"></div>

<style>
  .shine {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    padding: var(--bw);
    pointer-events: none;
    background-image: var(--grad);
    background-size: 300% 300%;
    animation: shine var(--dur) linear infinite;
    mask:
      linear-gradient(#000 0 0) content-box,
      linear-gradient(#000 0 0);
    mask-composite: exclude;
    -webkit-mask:
      linear-gradient(#000 0 0) content-box,
      linear-gradient(#000 0 0);
    -webkit-mask-composite: xor;
  }
  @keyframes shine {
    0% {
      background-position: 0% 0%;
    }
    50% {
      background-position: 100% 100%;
    }
    100% {
      background-position: 0% 0%;
    }
  }
  :global(:root:not([data-motion="full"])) .shine {
    animation: none;
  }
</style>
