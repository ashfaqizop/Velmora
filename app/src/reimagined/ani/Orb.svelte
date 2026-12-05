<script lang="ts">
  // Ani's mark in Reimagined: a small sphere of moving accent light. It
  // turns faster while Ani is working.
  let { size = 72, busy = false }: { size?: number; busy?: boolean } = $props();
</script>

<span class="orb" class:busy style:--s="{size}px" aria-hidden="true">
  <span class="swirl"></span>
  <span class="core"></span>
  <span class="spark rx-icon">wand_stars</span>
</span>

<style>
  .orb {
    position: relative;
    flex: none;
    display: grid;
    place-items: center;
    width: var(--s);
    height: var(--s);
    border-radius: 50%;
    isolation: isolate;
    box-shadow:
      0 0 calc(var(--s) * 0.5) calc(var(--s) * -0.1) var(--rx-accent-glow),
      0 0 0 1px rgb(255 255 255 / 18%) inset;
  }
  .swirl {
    position: absolute;
    inset: 0;
    z-index: -2;
    border-radius: 50%;
    background: conic-gradient(from var(--rx-orb, 0deg), var(--rx-accent), var(--rx-accent-2), var(--rx-accent-3), var(--rx-accent));
    filter: blur(calc(var(--s) * 0.06)) saturate(1.3);
    animation: rx-orb 7s linear infinite;
  }
  .busy .swirl {
    animation-duration: 1.6s;
  }
  @property --rx-orb {
    syntax: "<angle>";
    inherits: false;
    initial-value: 0deg;
  }
  @keyframes rx-orb {
    to {
      --rx-orb: 360deg;
    }
  }
  .core {
    position: absolute;
    inset: 0;
    z-index: -1;
    border-radius: 50%;
    background:
      radial-gradient(circle at 32% 28%, rgb(255 255 255 / 70%), transparent 32%),
      radial-gradient(circle at 50% 50%, transparent 40%, rgb(0 0 0 / 35%));
    mix-blend-mode: soft-light;
  }
  .spark {
    color: #fff;
    font-size: calc(var(--s) * 0.42);
    --rx-icon-fill: 1;
    --rx-icon-size: calc(var(--s) * 0.42);
    filter: drop-shadow(0 2px 6px rgb(0 0 0 / 40%));
  }
  .busy .spark {
    animation: rx-twinkle 1.2s ease-in-out infinite;
  }
  @keyframes rx-twinkle {
    50% {
      scale: 0.85;
      opacity: 0.7;
    }
  }
  :global(:root:not([data-motion="full"])) .swirl,
  :global(:root:not([data-motion="full"])) .spark {
    animation: none;
  }
</style>
