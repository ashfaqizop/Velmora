<script lang="ts">
  // Reimagined rail: a title with its icon in a small glass tile, and a row
  // that scrolls sideways with faded edges and arrows that appear on hover.
  // While loading it shows shimmering placeholders and a dot-matrix loader.
  import type { Snippet } from "svelte";
  import { reveal } from "../../lib/reveal";
  import DotMatrix from "../kit/DotMatrix.svelte";

  let {
    title,
    icon,
    onseeall,
    loading = false,
    children,
  }: { title: string; icon: string; onseeall?: () => void; loading?: boolean; children?: Snippet } = $props();

  let row = $state<HTMLElement>();
  let atStart = $state(true);
  let atEnd = $state(false);

  function check() {
    if (!row) return;
    atStart = row.scrollLeft < 8;
    atEnd = row.scrollLeft + row.clientWidth > row.scrollWidth - 8;
  }
  function page(dir: number) {
    if (!row) return;
    const smooth = document.documentElement.dataset.motion === "full";
    row.scrollBy({ left: dir * row.clientWidth * 0.85, behavior: smooth ? "smooth" : "auto" });
  }
  $effect(() => {
    if (!row) return;
    check();
    const ro = new ResizeObserver(check);
    ro.observe(row);
    return () => ro.disconnect();
  });
</script>

<section class="rx-rail" use:reveal>
  <header>
    <span class="tile"><span class="rx-icon">{icon}</span></span>
    <h2>{title}</h2>
    {#if loading}<DotMatrix pattern="snake" size={16} glow={false} />{/if}
    {#if onseeall}
      <button class="all" onclick={onseeall}>See all<span class="rx-icon">arrow_forward</span></button>
    {/if}
  </header>

  <div class="wrap" class:start={atStart} class:end={atEnd}>
    {#if loading}
      <div class="row">
        {#each Array(8) as _, i (i)}<span class="ghost" style:animation-delay="{i * 90}ms"></span>{/each}
      </div>
    {:else}
      <div class="row" bind:this={row} onscroll={check}>{@render children?.()}</div>
      <button class="arrow prev" aria-label="Scroll back" onclick={() => page(-1)}><span class="rx-icon">chevron_left</span></button>
      <button class="arrow next" aria-label="Scroll on" onclick={() => page(1)}><span class="rx-icon">chevron_right</span></button>
    {/if}
  </div>
</section>

<style>
  .rx-rail {
    display: flex;
    flex-direction: column;
    gap: 14px;
    min-width: 0;
  }
  header {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  .tile {
    display: grid;
    place-items: center;
    width: 32px;
    height: 32px;
    border-radius: 10px;
    color: var(--rx-accent-2);
    background: linear-gradient(180deg, rgb(255 255 255 / 9%), rgb(255 255 255 / 3%));
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 0 18px -6px var(--rx-accent-glow);
    --rx-icon-size: 18px;
  }
  h2 {
    margin: 0;
    font: 640 21px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
    color: var(--rx-ink);
  }
  .all {
    all: unset;
    margin-left: auto;
    display: inline-flex;
    align-items: center;
    gap: 4px;
    padding: 6px 8px 6px 12px;
    border-radius: 99px;
    cursor: pointer;
    font: 520 13px/1 var(--rx-font);
    color: var(--rx-muted);
    --rx-icon-size: 16px;
    transition:
      color 200ms ease,
      background 200ms ease;
  }
  .all .rx-icon {
    transition: translate 260ms var(--rx-ease);
  }
  .all:hover {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
  }
  .all:hover .rx-icon {
    translate: 3px 0;
  }
  .wrap {
    position: relative;
    min-width: 0;
  }
  .row {
    display: flex;
    gap: 18px;
    overflow-x: auto;
    overflow-y: visible;
    padding: 6px 2px 10px;
    margin: -6px -2px -10px;
    scrollbar-width: none;
    scroll-snap-type: x proximity;
    mask-image: linear-gradient(90deg, transparent 0, #000 var(--l, 0px), #000 calc(100% - var(--r, 48px)), transparent 100%);
    transition: --l 300ms ease;
  }
  .row > :global(*) {
    scroll-snap-align: start;
  }
  .wrap:not(.start) .row {
    --l: 48px;
  }
  .wrap.end .row {
    --r: 0px;
  }
  .arrow {
    all: unset;
    position: absolute;
    top: calc(50% - 40px);
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    border-radius: 50%;
    cursor: pointer;
    color: var(--rx-ink);
    background: rgb(14 14 20 / 70%);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 10px 24px -8px rgb(0 0 0 / 90%);
    backdrop-filter: var(--rx-blur);
    opacity: 0;
    scale: 0.85;
    transition:
      opacity 200ms ease,
      scale 300ms var(--rx-ease),
      background 200ms ease;
    z-index: 3;
    --rx-icon-size: 22px;
  }
  .prev {
    left: -6px;
  }
  .next {
    right: -6px;
  }
  .wrap:hover .arrow {
    opacity: 1;
    scale: 1;
  }
  .wrap.start .prev,
  .wrap.end .next {
    opacity: 0 !important;
    pointer-events: none;
  }
  .arrow:hover {
    background: rgb(30 30 40 / 85%);
  }
  .ghost {
    flex: none;
    width: 160px;
    aspect-ratio: 2 / 3;
    border-radius: 16px;
    background:
      linear-gradient(100deg, transparent 30%, rgb(255 255 255 / 6%) 50%, transparent 70%) 0 0 / 250% 100%,
      rgb(255 255 255 / 3.5%);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    animation: shimmer 1.6s ease-in-out infinite;
  }
  @keyframes shimmer {
    from {
      background-position: 120% 0, 0 0;
    }
    to {
      background-position: -120% 0, 0 0;
    }
  }
  :global(:root:not([data-motion="full"])) .ghost {
    animation: none;
  }
</style>
