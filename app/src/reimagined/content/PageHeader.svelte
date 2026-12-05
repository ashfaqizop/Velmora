<script lang="ts">
  // A Reimagined page header: a big title over a blurred strip of the page's
  // own artwork, a subtitle, and a count that ticks up.
  import type { Snippet } from "svelte";
  import SplitText from "../kit/SplitText.svelte";
  import NumberTicker from "../kit/NumberTicker.svelte";
  import DotPattern from "../kit/DotPattern.svelte";

  let {
    title,
    subtitle,
    count,
    unit = "titles",
    art = [],
    children,
  }: { title: string; subtitle?: string; count?: number; unit?: string; art?: string[]; children?: Snippet } = $props();
</script>

<header class="ph">
  <div class="mosaic" aria-hidden="true">
    {#each art.slice(0, 7) as src, i (src + i)}
      <span style:background-image={`url("${src}")`} style:animation-delay="{i * -3}s"></span>
    {/each}
  </div>
  <div class="veil" aria-hidden="true"></div>
  <DotPattern gap={18} mask="linear-gradient(90deg, #000, transparent 60%)" />
  <div class="text">
    <h1><SplitText text={title} delay={20} /></h1>
    {#if subtitle}<p>{subtitle}</p>{/if}
  </div>
  <div class="side">
    {#if count !== undefined}
      <span class="count"><NumberTicker value={count} /><small>{unit}</small></span>
    {/if}
    {@render children?.()}
  </div>
</header>

<style>
  .ph {
    position: relative;
    display: flex;
    align-items: flex-end;
    justify-content: space-between;
    gap: 24px;
    min-height: 168px;
    padding: 32px 32px 28px;
    border-radius: 26px;
    overflow: hidden;
    isolation: isolate;
    background: rgb(255 255 255 / 2.5%);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .mosaic {
    position: absolute;
    inset: -20% -5% -20% 35%;
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: 1fr;
    gap: 10px;
    rotate: -8deg;
    opacity: 0.55;
    z-index: -2;
    mask-image: linear-gradient(90deg, transparent, #000 40%);
  }
  .mosaic span {
    border-radius: 12px;
    background: center / cover;
    animation: bob 9s ease-in-out infinite alternate;
  }
  .mosaic span:nth-child(even) {
    translate: 0 -24px;
  }
  @keyframes bob {
    to {
      transform: translateY(18px);
    }
  }
  .veil {
    position: absolute;
    inset: 0;
    z-index: -1;
    background:
      linear-gradient(90deg, rgb(6 6 9 / 96%) 25%, rgb(6 6 9 / 55%) 70%, rgb(6 6 9 / 35%)),
      radial-gradient(60% 120% at 0% 100%, color-mix(in oklab, var(--rx-accent) 22%, transparent), transparent 70%);
    backdrop-filter: blur(2px);
  }
  .text {
    min-width: 0;
  }
  h1 {
    margin: 0;
    font: 700 clamp(34px, 4vw, 52px)/1 var(--rx-font);
    letter-spacing: -0.045em;
    color: var(--rx-ink);
  }
  p {
    margin: 10px 0 0;
    font-size: 15px;
    color: var(--rx-muted);
  }
  .side {
    display: flex;
    align-items: center;
    gap: 14px;
    flex: none;
  }
  .count {
    display: flex;
    align-items: baseline;
    gap: 6px;
    padding: 10px 14px;
    border-radius: 14px;
    font: 650 26px/1 var(--rx-font);
    color: var(--rx-ink);
    background: rgb(10 10 14 / 55%);
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
    backdrop-filter: var(--rx-blur);
  }
  small {
    font: 500 11px/1 var(--rx-mono);
    text-transform: uppercase;
    letter-spacing: 0.08em;
    color: var(--rx-faint);
  }
  :global(:root:not([data-motion="full"])) .mosaic span {
    animation: none;
  }
</style>
