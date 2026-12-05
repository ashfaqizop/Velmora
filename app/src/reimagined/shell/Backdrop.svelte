<script lang="ts">
  // Behind everything in Reimagined: an aurora along the top in the accent
  // colours, a dot grid fading into it, drifting particles, a fine grain
  // and a vignette. It sits under the shell and never takes the pointer.
  import Aurora from "../kit/Aurora.svelte";
  import Particles from "../kit/Particles.svelte";
  import DotPattern from "../kit/DotPattern.svelte";
  import { nav } from "../../lib/state.svelte";

  // Music tints a little warmer and brighter.
  const music = $derived(nav.musicMode);
</script>

<div class="backdrop" class:music aria-hidden="true">
  <div class="aurora"><Aurora amplitude={music ? 1.25 : 1} blend={0.6} speed={0.6} scale={0.4} /></div>
  <div class="orb a"></div>
  <div class="orb b"></div>
  <DotPattern gap={24} radius={0.9} mask="radial-gradient(ellipse 80% 70% at 50% 0%, #000 0%, transparent 75%)" />
  <div class="particles"><Particles quantity={60} size={0.9} /></div>
  <div class="grain"></div>
  <div class="vignette"></div>
</div>

<style>
  .backdrop {
    position: fixed;
    inset: 0;
    z-index: 0;
    overflow: hidden;
    pointer-events: none;
    background:
      radial-gradient(120% 80% at 50% -10%, color-mix(in oklab, var(--rx-accent) 9%, transparent), transparent 60%),
      var(--rx-bg);
  }
  .aurora {
    position: absolute;
    inset: 0 0 45% 0;
    opacity: 0.5;
    mix-blend-mode: screen;
    mask-image: linear-gradient(180deg, #000 0%, rgb(0 0 0 / 60%) 45%, transparent 100%);
    transition: opacity 800ms ease;
  }
  .music .aurora {
    opacity: 0.66;
  }
  /* Two blurred light sources that drift slowly. */
  .orb {
    position: absolute;
    border-radius: 50%;
    filter: blur(90px);
    opacity: 0.22;
    animation: drift 26s ease-in-out infinite alternate;
  }
  .orb.a {
    width: 520px;
    height: 520px;
    left: -140px;
    bottom: -220px;
    background: var(--rx-accent);
  }
  .orb.b {
    width: 460px;
    height: 460px;
    right: -120px;
    top: 30%;
    background: var(--rx-accent-3);
    opacity: 0.12;
    animation-duration: 34s;
    animation-direction: alternate-reverse;
  }
  @keyframes drift {
    to {
      translate: 120px -80px;
      scale: 1.15;
    }
  }
  .particles {
    position: absolute;
    inset: 0;
    opacity: 0.55;
  }
  /* Film grain from an SVG noise filter: keeps the gradients from banding. */
  .grain {
    position: absolute;
    inset: -50%;
    opacity: 0.05;
    background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.9' numOctaves='2' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E");
  }
  .vignette {
    position: absolute;
    inset: 0;
    background: radial-gradient(140% 100% at 50% 40%, transparent 55%, rgb(0 0 0 / 65%));
  }
  :global(:root:not([data-motion="full"])) .orb {
    animation: none;
  }
  /* Hidden while video plays through the transparent window. */
  :global(html.player-active) .backdrop,
  :global(html.music-video) .backdrop {
    display: none;
  }
</style>
