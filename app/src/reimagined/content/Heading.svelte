<script lang="ts">
  // A Reimagined page heading: a small kicker chip, the title in big type
  // with its letters rising in, a line under it, and room on the right for
  // the page's own controls. A dot field glows behind it.
  import type { Snippet } from "svelte";
  import SplitText from "../kit/SplitText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import DotPattern from "../kit/DotPattern.svelte";

  let {
    title,
    kicker,
    icon,
    sub,
    live = false,
    aside,
  }: { title: string; kicker?: string; icon?: string; sub?: string; live?: boolean; aside?: Snippet } = $props();
</script>

<header class="rx-heading">
  <DotPattern gap={20} mask="radial-gradient(ellipse 50% 100% at 0% 0%, #000 10%, transparent 70%)" />
  <div class="text">
    {#if kicker}
      <BlurFade delay={20}>
        <span class="kicker" class:live>
          {#if live}<span class="dot"></span>{:else if icon}<span class="rx-icon">{icon}</span>{/if}{kicker}
        </span>
      </BlurFade>
    {/if}
    <h1><SplitText text={title} start={60} delay={30} /></h1>
    {#if sub}<BlurFade delay={320}><p>{sub}</p></BlurFade>{/if}
  </div>
  {#if aside}<BlurFade delay={200} class="aside">{@render aside()}</BlurFade>{/if}
</header>

<style>
  .rx-heading {
    position: relative;
    isolation: isolate;
    display: flex;
    align-items: flex-end;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 20px;
    padding: 18px 0 6px;
    font-family: var(--rx-font);
  }
  .rx-heading :global(.dots) {
    z-index: -1;
    inset: -20px -20px auto -20px;
    height: 220px;
    opacity: 0.4;
  }
  .text {
    min-width: 0;
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 6px 13px 6px 10px;
    border-radius: 99px;
    font: 500 11.5px/1 var(--rx-mono);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--rx-muted);
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 15px;
  }
  .kicker .rx-icon {
    color: var(--rx-accent-2);
  }
  .kicker.live {
    color: #ffb3bf;
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-live) 40%, transparent) inset;
  }
  .dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--rx-live);
    box-shadow: 0 0 10px 2px var(--rx-live);
    animation: rx-blink 1.4s ease-in-out infinite;
  }
  @keyframes rx-blink {
    50% {
      opacity: 0.3;
    }
  }
  h1 {
    margin: 14px 0 0;
    font-size: clamp(48px, 5.6vw, 84px);
    font-weight: 700;
    letter-spacing: -0.06em;
    line-height: 0.95;
    color: #fff;
    mask-image: linear-gradient(180deg, #000 50%, rgb(0 0 0 / 55%));
  }
  p {
    max-width: 62ch;
    margin: 14px 0 0;
    font-size: 14.5px;
    line-height: 1.6;
    color: var(--rx-muted);
  }
  .rx-heading :global(.aside) {
    display: flex;
    align-items: center;
    gap: 10px;
  }
  :global(:root:not([data-motion="full"])) .dot {
    animation: none;
  }
</style>
