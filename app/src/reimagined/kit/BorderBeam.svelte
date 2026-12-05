<script lang="ts">
  // Border Beam (after Magic UI): a short beam of light running around the
  // edge of its parent. The parent needs position: relative and a radius.
  let {
    size = 120,
    duration = 7,
    delay = 0,
    from = "var(--rx-accent)",
    to = "var(--rx-accent-2)",
    width = 1.5,
    reverse = false,
  }: { size?: number; duration?: number; delay?: number; from?: string; to?: string; width?: number; reverse?: boolean } = $props();
</script>

<div class="beam" style:--size="{size}px" style:--dur="{duration}s" style:--delay="-{delay}s" style:--from={from} style:--to={to} style:--bw="{width}px" class:reverse aria-hidden="true">
  <span></span>
</div>

<style>
  .beam {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    border: var(--bw) solid transparent;
    pointer-events: none;
    /* Only the border ring shows. */
    mask:
      linear-gradient(transparent, transparent) padding-box,
      linear-gradient(#000, #000) border-box;
    mask-composite: intersect;
    -webkit-mask:
      linear-gradient(transparent, transparent) padding-box,
      linear-gradient(#000, #000) border-box;
    -webkit-mask-composite: source-in;
  }
  span {
    position: absolute;
    width: var(--size);
    aspect-ratio: 1;
    background: linear-gradient(to left, var(--from), var(--to), transparent);
    offset-path: rect(0 auto auto 0 round var(--size));
    offset-anchor: 90% 50%;
    animation: run var(--dur) linear infinite;
    animation-delay: var(--delay);
  }
  .reverse span {
    animation-direction: reverse;
  }
  @keyframes run {
    from {
      offset-distance: 0%;
    }
    to {
      offset-distance: 100%;
    }
  }
  :global(:root[data-motion="off"]) .beam {
    display: none;
  }
</style>
