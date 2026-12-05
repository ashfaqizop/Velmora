<script lang="ts">
  // Ripple (after Magic UI): rings breathing out from the centre, for empty
  // states and the area around something important.
  let { rings = 7, base = 140, step = 70, class: cls = "" }: { rings?: number; base?: number; step?: number; class?: string } = $props();
</script>

<div class="ripple {cls}" aria-hidden="true">
  {#each Array.from({ length: rings }) as _, i (i)}
    <span
      style:width="{base + i * step}px"
      style:height="{base + i * step}px"
      style:opacity={Math.max(0.03, 0.22 - i * 0.03)}
      style:animation-delay="{i * 0.06}s"
      style:border-style={i === rings - 1 ? "dashed" : "solid"}
    ></span>
  {/each}
</div>

<style>
  .ripple {
    position: absolute;
    inset: 0;
    pointer-events: none;
    overflow: hidden;
    mask-image: linear-gradient(to bottom, #fff, transparent);
  }
  span {
    position: absolute;
    left: 50%;
    top: 50%;
    translate: -50% -50%;
    border-radius: 50%;
    border: 1px solid rgb(255 255 255 / 40%);
    background: rgb(255 255 255 / 2%);
    box-shadow: 0 0 40px -10px var(--rx-accent-glow) inset;
    animation: pulse 3.4s ease-in-out infinite;
  }
  @keyframes pulse {
    0%,
    100% {
      scale: 1;
    }
    50% {
      scale: 0.92;
    }
  }
  :global(:root:not([data-motion="full"])) span {
    animation: none;
  }
</style>
