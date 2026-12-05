<script lang="ts">
  // Meteors (after Magic UI): thin streaks falling at an angle.
  let { count = 14, class: cls = "" }: { count?: number; class?: string } = $props();
  const list = $derived(Array.from({ length: count }, () => ({
    left: Math.round(Math.random() * 110 - 5),
    top: Math.round(Math.random() * 30 - 20),
    delay: (Math.random() * 8).toFixed(2),
    dur: (Math.random() * 6 + 4).toFixed(2),
  })));
</script>

<div class="meteors {cls}" aria-hidden="true">
  {#each list as m, i (i)}
    <span style:left="{m.left}%" style:top="{m.top}%" style:animation-delay="{m.delay}s" style:animation-duration="{m.dur}s"></span>
  {/each}
</div>

<style>
  .meteors {
    position: absolute;
    inset: 0;
    overflow: hidden;
    pointer-events: none;
  }
  span {
    position: absolute;
    width: 2px;
    height: 2px;
    border-radius: 99px;
    background: #fff;
    box-shadow: 0 0 0 1px rgb(255 255 255 / 8%), 0 0 10px 1px var(--rx-accent-glow);
    rotate: 215deg;
    opacity: 0;
    animation: fall linear infinite;
  }
  span::before {
    content: "";
    position: absolute;
    top: 50%;
    width: 70px;
    height: 1px;
    translate: 0 -50%;
    background: linear-gradient(90deg, #fff, transparent);
  }
  @keyframes fall {
    0% {
      transform: translateX(0);
      opacity: 0;
    }
    8% {
      opacity: 1;
    }
    70% {
      opacity: 1;
    }
    100% {
      transform: translateX(-700px);
      opacity: 0;
    }
  }
  :global(:root:not([data-motion="full"])) .meteors {
    display: none;
  }
</style>
