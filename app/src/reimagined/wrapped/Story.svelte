<script lang="ts">
  // The story player: a Wrapped card by card, full screen over its preset's
  // background. Click the right of the screen (or →, Space) for the next
  // card, the left (or ←) for the one before. The bar at the top shows where
  // you are and jumps to any card. Design changes the preset; Export saves
  // this card or the summary as an image.
  import { fade, fly } from "svelte/transition";
  import Backdrop from "./Backdrop.svelte";
  import Card from "./Card.svelte";
  import PresetPicker from "./PresetPicker.svelte";
  import ExportMenu from "./ExportMenu.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import { spring, motion } from "../../lib/motion.svelte";
  import type { Preset } from "../../lib/wrapped/presets";
  import type { Card as CardData } from "../../lib/wrapped/story";
  import type { Me } from "../../lib/wrapped/share";

  let {
    cards,
    preset,
    me,
    brand,
    label,
    onpreset,
    onclose,
  }: {
    cards: CardData[];
    preset: Preset;
    me: Me;
    brand: string;
    label: string;
    onpreset: (p: Preset) => void;
    onclose: () => void;
  } = $props();

  let index = $state(0);
  let dir = $state(1);
  let picking = $state(false);
  let exporting = $state(false);

  const card = $derived(cards[Math.min(index, cards.length - 1)]);
  const last = $derived(index >= cards.length - 1);
  const busy = $derived(picking || exporting);
  const travel = $derived(motion.level === "full" ? 60 : 0);

  function go(i: number) {
    const next = Math.max(0, Math.min(cards.length - 1, i));
    if (next === index) return;
    dir = next > index ? 1 : -1;
    index = next;
  }
  const next = () => (last ? onclose() : go(index + 1));
  const prev = () => go(index - 1);

  function key(e: KeyboardEvent) {
    if (busy) return;
    if (e.key === "ArrowRight" || e.key === " " || e.key === "PageDown") {
      e.preventDefault();
      next();
    } else if (e.key === "ArrowLeft" || e.key === "PageUp") {
      e.preventDefault();
      prev();
    } else if (e.key === "Home") go(0);
    else if (e.key === "End") go(cards.length - 1);
    else if (e.key === "Escape") {
      e.stopPropagation();
      onclose();
    }
  }

  /** Clicks on the stage (not on a button or link) move through the story. */
  function tap(e: MouseEvent) {
    if (busy || (e.target as Element).closest("button, a, input, [role='dialog']")) return;
    const r = (e.currentTarget as HTMLElement).getBoundingClientRect();
    if (e.clientX - r.left < r.width * 0.33) prev();
    else next();
  }
</script>

<svelte:window onkeydown={key} />

<div class="story" role="dialog" aria-modal="true" aria-roledescription="story" aria-label="{brand}, {label}" transition:fade={{ duration: 450 }}>
  <Backdrop {preset} {index} />

  <header class="top">
    <div class="progress" role="tablist" aria-label="Cards">
      {#each cards as c, i (c.id)}
        <button
          role="tab"
          aria-selected={i === index}
          aria-label="Card {i + 1}: {c.kicker}"
          class="seg"
          class:done={i < index}
          class:on={i === index}
          style:--accent={preset.accent}
          onclick={() => go(i)}><span></span></button
        >
      {/each}
    </div>
    <div class="row">
      <div class="where">
        <span class="brand" style:color={preset.accent}>{brand}</span>
        <span class="label">{label}</span>
      </div>
      <div class="tools">
        <button class="pill" onclick={() => (picking = true)} aria-haspopup="dialog">
          <span class="dot" style:background="linear-gradient(135deg, {preset.swatch.join(', ')})"></span>{preset.name}<span class="rx-icon">expand_more</span>
        </button>
        <button class="pill" onclick={() => (exporting = true)} aria-haspopup="dialog"><span class="rx-icon">ios_share</span>Export</button>
        <IconButton icon="close" label="Close the story" size={40} onclick={onclose} />
      </div>
    </div>
  </header>

  <!-- svelte-ignore a11y_click_events_have_key_events, a11y_no_static_element_interactions -->
  <div class="stage" onclick={tap}>
    {#key `${card.id}:${preset.id}`}
      <div class="slot" in:fly={{ x: dir * travel, ...spring("slow-spatial") }} out:fade={{ duration: 160 }}>
        <Card {card} {preset} {me} />
      </div>
    {/key}
  </div>

  <footer class="bottom">
    <button class="nav" onclick={prev} disabled={index === 0} aria-label="Previous card"><span class="rx-icon">arrow_back</span></button>
    <span class="count"><b>{index + 1}</b> / {cards.length}</span>
    <button class="nav next" onclick={next} aria-label={last ? "Finish" : "Next card"} style:--accent={preset.accent}>
      {#if last}<span class="txt">Done</span>{/if}<span class="rx-icon">{last ? "check" : "arrow_forward"}</span>
    </button>
  </footer>

  {#if picking}
    <PresetPicker
      current={preset}
      onpick={(p) => {
        onpreset(p);
        picking = false;
      }}
      onclose={() => (picking = false)}
    />
  {/if}
  {#if exporting}
    <ExportMenu {cards} {index} {preset} {me} {brand} {label} onclose={() => (exporting = false)} />
  {/if}
</div>

<style>
  .story {
    position: absolute;
    inset: 0;
    z-index: 10;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    color: #fff;
    background: #050409;
  }
  .top {
    position: relative;
    z-index: 2;
    padding: 14px 18px 0 26px;
  }
  .progress {
    display: flex;
    gap: 6px;
    margin-right: 8px;
  }
  .seg {
    all: unset;
    cursor: pointer;
    flex: 1;
    padding: 8px 0;
  }
  .seg span {
    display: block;
    height: 4px;
    border-radius: 99px;
    background: rgb(255 255 255 / 22%);
    overflow: hidden;
    position: relative;
  }
  .seg span::after {
    content: "";
    position: absolute;
    inset: 0;
    border-radius: inherit;
    background: #fff;
    transform: scaleX(0);
    transform-origin: left;
    transition: transform 500ms var(--rx-ease);
  }
  .seg.done span::after {
    transform: scaleX(1);
    background: rgb(255 255 255 / 80%);
  }
  .seg.on span::after {
    transform: scaleX(1);
    background: var(--accent);
    box-shadow: 0 0 14px var(--accent);
  }
  .seg:focus-visible span {
    outline: 2px solid #fff;
    outline-offset: 3px;
  }
  .row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    margin-top: 6px;
  }
  .where {
    display: flex;
    align-items: baseline;
    gap: 12px;
    font: 500 12px/1 var(--rx-mono);
    letter-spacing: 0.14em;
    text-transform: uppercase;
  }
  .label {
    color: rgb(255 255 255 / 60%);
  }
  .tools {
    display: flex;
    align-items: center;
    gap: 8px;
  }
  .pill {
    all: unset;
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    height: 38px;
    padding: 0 14px;
    border-radius: 99px;
    font: 600 13.5px/1 var(--rx-font);
    color: #fff;
    background: rgb(255 255 255 / 9%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 14%) inset;
    backdrop-filter: blur(16px);
    transition: background 180ms ease;
    --rx-icon-size: 18px;
  }
  .pill:hover {
    background: rgb(255 255 255 / 16%);
  }
  .pill:focus-visible,
  .nav:focus-visible {
    outline: 2px solid #fff;
    outline-offset: 2px;
  }
  .dot {
    width: 16px;
    height: 16px;
    border-radius: 50%;
    box-shadow: 0 0 0 1px rgb(255 255 255 / 30%) inset;
  }
  .stage {
    position: relative;
    z-index: 1;
    flex: 1;
    min-height: 0;
    display: grid;
    cursor: pointer;
  }
  .slot {
    grid-area: 1 / 1;
    min-height: 0;
    display: grid;
    place-items: center;
    padding: 10px 56px;
  }
  .bottom {
    position: relative;
    z-index: 2;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 18px;
    padding: 6px 0 22px;
  }
  .nav {
    all: unset;
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    min-width: 46px;
    height: 46px;
    padding: 0 4px;
    box-sizing: border-box;
    border-radius: 99px;
    color: #fff;
    background: rgb(255 255 255 / 10%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 16%) inset;
    backdrop-filter: blur(16px);
    transition:
      background 180ms ease,
      transform 180ms var(--rx-ease),
      opacity 180ms ease;
  }
  .nav:hover:not(:disabled) {
    background: rgb(255 255 255 / 18%);
    transform: scale(1.05);
  }
  .nav:disabled {
    opacity: 0.35;
    cursor: default;
  }
  .nav.next {
    color: #0b0910;
    background: #fff;
    box-shadow: 0 10px 30px -10px var(--accent);
  }
  .nav .txt {
    padding-left: 12px;
    font: 650 14px/1 var(--rx-font);
  }
  .count {
    min-width: 64px;
    text-align: center;
    font: 500 13px/1 var(--rx-mono);
    color: rgb(255 255 255 / 60%);
  }
  .count b {
    color: #fff;
  }
</style>
