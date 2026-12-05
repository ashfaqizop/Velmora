<script lang="ts">
  // "Export as image": pick the card (this one or the summary) and the size
  // (portrait, landscape or square), then save it as a PNG. Each size shows
  // its frame to scale.
  import { fly, fade } from "svelte/transition";
  import Button from "../kit/Button.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import { spring } from "../../lib/motion.svelte";
  import { renderShare, revealPng, savePng, SIZES, type Me, type Size } from "../../lib/wrapped/share";
  import type { Preset } from "../../lib/wrapped/presets";
  import type { Card } from "../../lib/wrapped/story";

  let {
    cards,
    index,
    preset,
    me,
    brand,
    label,
    onclose,
  }: { cards: Card[]; index: number; preset: Preset; me: Me; brand: string; label: string; onclose: () => void } = $props();

  type Which = "this" | "summary";
  let which = $state<Which>("this");
  let size = $state<Size>("portrait");
  let busy = $state(false);
  let saved = $state<string | null>(null);
  let problem = $state<string | null>(null);

  const summaryAt = $derived(cards.findIndex((c) => c.layout === "summary"));
  const target = $derived(which === "summary" && summaryAt >= 0 ? summaryAt : index);
  const onSummary = $derived(cards[index]?.layout === "summary" || summaryAt < 0);

  async function go() {
    busy = true;
    problem = null;
    saved = null;
    try {
      const card = cards[target];
      const blob = await renderShare({ card, index: target, preset, size, me, brand, label });
      const name = `Velmora ${brand} - ${label} - ${card.kicker}${size === "portrait" ? "" : ` (${SIZES[size].name.toLowerCase()})`}`;
      saved = await savePng(blob, name);
    } catch (e) {
      problem = (e as Error)?.message || String(e) || "Couldn't make the image.";
    } finally {
      busy = false;
    }
  }
</script>

<svelte:window onkeydown={(e) => e.key === "Escape" && !busy && (e.stopPropagation(), onclose())} />

<div class="scrim" role="presentation" onclick={() => !busy && onclose()} transition:fade={{ duration: 220 }}></div>
<div class="menu" role="dialog" aria-modal="true" aria-labelledby="wx-title" transition:fly={{ y: 24, ...spring("default-spatial") }}>
  <header>
    <span class="icon rx-icon" style:color={preset.accent}>ios_share</span>
    <div>
      <h2 id="wx-title">Export as image</h2>
      <p>A PNG in the {preset.name} design, ready to share.</p>
    </div>
  </header>

  {#if !onSummary}
    <div class="which" role="radiogroup" aria-label="Which card">
      <button role="radio" aria-checked={which === "this"} class:on={which === "this"} onclick={() => (which = "this")}>
        <span class="rx-icon">crop_portrait</span>This card<small>{cards[index]?.kicker}</small>
      </button>
      <button role="radio" aria-checked={which === "summary"} class:on={which === "summary"} onclick={() => (which = "summary")}>
        <span class="rx-icon">dashboard</span>The summary<small>Everything on one card</small>
      </button>
    </div>
  {/if}

  <div class="sizes" role="radiogroup" aria-label="Size">
    {#each Object.entries(SIZES) as [k, s] (k)}
      <button role="radio" aria-checked={size === k} class:on={size === k} onclick={() => (size = k as Size)} style:--accent={preset.accent}>
        <span class="frame-box"><span class="frame" style:aspect-ratio="{s.w} / {s.h}"><span class="rx-icon">image</span></span></span>
        <b>{s.name}</b>
        <small>{s.hint}</small>
      </button>
    {/each}
  </div>

  {#if problem}<p class="note error" role="alert"><span class="rx-icon">error</span>{problem}</p>{/if}
  {#if saved}
    <p class="note ok" role="status" in:fade>
      <span class="rx-icon">check_circle</span>Saved.
      <button class="link" onclick={() => revealPng(saved!).catch(() => {})}>Show in folder</button>
    </p>
  {/if}

  <footer>
    <Button variant="ghost" onclick={onclose} disabled={busy}>{saved ? "Done" : "Cancel"}</Button>
    <Button variant="shimmer" icon={busy ? undefined : "download"} onclick={go} disabled={busy}>
      {#if busy}<DotMatrix pattern="orbit" size={16} />Making the image…{:else}{saved ? "Export another" : "Export"}{/if}
    </Button>
  </footer>
</div>

<style>
  .scrim {
    position: absolute;
    inset: 0;
    z-index: 20;
    background: rgb(4 3 8 / 55%);
    backdrop-filter: blur(6px);
  }
  .menu {
    position: absolute;
    z-index: 21;
    left: 50%;
    top: 50%;
    translate: -50% -50%;
    width: min(620px, calc(100% - 48px));
    box-sizing: border-box;
    padding: 26px;
    display: flex;
    flex-direction: column;
    gap: 18px;
    border-radius: 30px;
    color: #fff;
    background: rgb(14 12 22 / 90%);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 12%) inset,
      0 50px 120px -30px rgb(0 0 0 / 90%);
    backdrop-filter: blur(30px) saturate(1.4);
  }
  header {
    display: flex;
    gap: 14px;
    align-items: center;
  }
  .icon {
    display: grid;
    place-items: center;
    width: 46px;
    height: 46px;
    border-radius: 14px;
    background: rgb(255 255 255 / 8%);
    --rx-icon-size: 24px;
  }
  h2 {
    margin: 0;
    font: 700 22px/1.1 var(--rx-font);
    letter-spacing: -0.02em;
  }
  header p {
    margin: 5px 0 0;
    font-size: 13.5px;
    color: rgb(255 255 255 / 60%);
  }
  .which,
  .sizes {
    display: grid;
    gap: 10px;
  }
  .which {
    grid-template-columns: 1fr 1fr;
  }
  .sizes {
    grid-template-columns: repeat(3, 1fr);
  }
  .which button,
  .sizes button {
    all: unset;
    cursor: pointer;
    box-sizing: border-box;
    display: flex;
    flex-direction: column;
    gap: 4px;
    padding: 14px;
    border-radius: 18px;
    background: rgb(255 255 255 / 5%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
    transition:
      background 200ms ease,
      box-shadow 200ms ease;
  }
  .which button {
    font-weight: 600;
    --rx-icon-size: 20px;
  }
  .which small,
  .sizes small {
    font-weight: 400;
    font-size: 12px;
    color: rgb(255 255 255 / 55%);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .which button:hover,
  .sizes button:hover {
    background: rgb(255 255 255 / 9%);
  }
  .which button.on,
  .sizes button.on {
    background: rgb(255 255 255 / 12%);
    box-shadow: 0 0 0 2px var(--accent, #fff) inset;
  }
  .which button:focus-visible,
  .sizes button:focus-visible,
  .link:focus-visible {
    outline: 2px solid #fff;
    outline-offset: 2px;
  }
  .sizes button {
    align-items: center;
    text-align: center;
  }
  .frame-box {
    height: 92px;
    width: 100%;
    display: grid;
    place-items: center;
    margin-bottom: 6px;
  }
  .frame {
    max-width: 100%;
    max-height: 100%;
    height: 92px;
    display: grid;
    place-items: center;
    border-radius: 8px;
    color: rgb(255 255 255 / 45%);
    background: linear-gradient(160deg, rgb(255 255 255 / 14%), rgb(255 255 255 / 4%));
    box-shadow: 0 0 0 1.5px rgb(255 255 255 / 30%) inset;
    --rx-icon-size: 20px;
  }
  .sizes button.on .frame {
    color: var(--accent);
    box-shadow: 0 0 0 2px var(--accent) inset;
    background: linear-gradient(160deg, color-mix(in oklab, var(--accent) 30%, transparent), rgb(255 255 255 / 4%));
  }
  .sizes b {
    font-size: 15px;
  }
  .note {
    margin: 0;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 11px 14px;
    border-radius: 14px;
    font-size: 13.5px;
    --rx-icon-size: 19px;
  }
  .ok {
    background: rgb(40 200 120 / 14%);
    box-shadow: 0 0 0 1px rgb(40 200 120 / 40%) inset;
  }
  .error {
    background: color-mix(in oklab, var(--rx-danger) 18%, transparent);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-danger) 45%, transparent) inset;
  }
  .link {
    all: unset;
    cursor: pointer;
    margin-left: auto;
    font-weight: 600;
    text-decoration: underline;
    text-underline-offset: 3px;
  }
  footer {
    display: flex;
    justify-content: flex-end;
    gap: 10px;
  }
</style>
