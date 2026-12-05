<script lang="ts">
  // Dot Pattern (after Magic UI): a fine grid of dots, faded out by a mask,
  // with an optional glow that follows the pointer.
  let {
    gap = 22,
    radius = 1,
    glow = false,
    mask = "radial-gradient(ellipse 70% 60% at 50% 0%, #000 30%, transparent 80%)",
    class: cls = "",
  }: { gap?: number; radius?: number; glow?: boolean; mask?: string; class?: string } = $props();
  const id = `dp-${Math.random().toString(36).slice(2, 8)}`;
</script>

<svg class="dots {cls}" class:glow aria-hidden="true" style:mask-image={mask}>
  <defs>
    <pattern {id} width={gap} height={gap} patternUnits="userSpaceOnUse">
      <circle cx={gap / 2} cy={gap / 2} r={radius} />
    </pattern>
  </defs>
  <rect width="100%" height="100%" fill="url(#{id})" />
</svg>

<style>
  .dots {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    pointer-events: none;
    fill: rgb(255 255 255 / 16%);
  }
  .dots.glow {
    fill: rgb(255 255 255 / 22%);
    animation: breathe 6s ease-in-out infinite alternate;
  }
  @keyframes breathe {
    from {
      opacity: 0.55;
    }
    to {
      opacity: 1;
    }
  }
</style>
