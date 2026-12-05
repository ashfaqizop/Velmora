<script lang="ts">
  // Reimagined version of Music Home's own rows (PersonalRows.svelte): your
  // mixes as tall cards washed in the accent colours, then Recently played,
  // On repeat and Forgotten favorites. All from this PC's play history.
  import { onMount } from "svelte";
  import * as api from "../../lib/api";
  import Shelf from "./Shelf.svelte";
  import { art } from "../../lib/music/ui.svelte";
  import { musicPlayer } from "../../lib/music/player.svelte";
  import { pointer, spark, tilt } from "../kit/actions";
  import type { MusicItem, MusicShelf } from "../../lib/types";

  let data = $state<api.MusicPersonal | null>(null);

  onMount(() => {
    api
      .musicPersonal()
      .then((d) => (data = d))
      .catch(() => {});
  });

  const clean = (list: MusicItem[]) => list.map(({ localPath: _, ...i }) => i as MusicItem);

  const shelves = $derived.by((): MusicShelf[] => {
    if (!data) return [];
    const rows: [string, string, MusicItem[]][] = [
      ["mine-recent", "Recently played", data.recent],
      ["mine-repeat", "On repeat", data.onRepeat],
      ["mine-forgotten", "Forgotten favorites", data.forgotten],
    ];
    return rows.filter(([, , items]) => items.length >= 3).map(([id, title, items]) => ({ id, title, items: clean(items), display: "card", more: null }));
  });

  function play(m: api.MusicPersonal["mixes"][number]) {
    musicPlayer.playTarget({ videoId: m.seed.id, playlistId: `RDAMVM${m.seed.id}`, params: null }, m.title);
  }
  // Each mix gets its own pair of accent shades.
  const HUES = [0, 55, -50, 110, -100, 160];
</script>

{#if data?.mixes.length}
  <section class="mixes">
    <header>
      <span class="tile"><span class="rx-icon">all_inclusive</span></span>
      <h2>Mixes for you</h2>
      <span class="note">Made on this PC from what you play</span>
    </header>
    <div class="row">
      {#each data.mixes as m, i (m.title)}
        {@const src = art(m.seed.thumbnails, 240)}
        <button class="mix" style:--h="{HUES[i % HUES.length]}deg" onclick={() => play(m)} aria-label="Play {m.title}" use:pointer use:tilt={6}>
          {#if src}<img src={src} alt="" loading="lazy" decoding="async" />{/if}
          <span class="wash" aria-hidden="true"></span>
          <span class="glare" aria-hidden="true"></span>
          <span class="tag"><span class="rx-icon">all_inclusive</span>Mix</span>
          <span class="txt">
            <strong>{m.title}</strong>
            <span>{m.subtitle}</span>
          </span>
          <span class="go" use:spark><span class="rx-icon">play_arrow</span></span>
        </button>
      {/each}
    </div>
  </section>
{/if}

{#each shelves as s (s.id)}
  <Shelf shelf={s} />
{/each}

<style>
  .mixes {
    display: flex;
    flex-direction: column;
    gap: 16px;
    font-family: var(--rx-font);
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
  }
  .note {
    margin-left: auto;
    font: 500 11.5px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
  .row {
    display: flex;
    gap: 18px;
    overflow-x: auto;
    scrollbar-width: none;
    padding: 8px 2px 14px;
    margin: -8px -2px -14px;
  }
  .mix {
    all: unset;
    position: relative;
    flex: none;
    width: 210px;
    aspect-ratio: 4 / 5;
    border-radius: 20px;
    overflow: hidden;
    isolation: isolate;
    cursor: pointer;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 9%) inset,
      0 18px 36px -20px rgb(0 0 0 / 95%);
    transition:
      transform 420ms var(--rx-ease),
      box-shadow 300ms ease;
    --hover: 0;
    --a: oklch(from var(--rx-accent) l c calc(h + var(--h)));
    --b: oklch(from var(--rx-accent-2) l c calc(h + var(--h)));
  }
  .mix:hover,
  .mix:focus-visible {
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 18%) inset,
      0 26px 50px -20px rgb(0 0 0 / 95%),
      0 0 50px -16px var(--a);
  }
  .mix:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  img {
    position: absolute;
    inset: 0;
    z-index: -2;
    width: 100%;
    height: 100%;
    object-fit: cover;
    filter: saturate(0.6) contrast(1.1);
    transition: scale 800ms var(--rx-ease);
  }
  .mix:hover img {
    scale: 1.08;
  }
  .wash {
    position: absolute;
    inset: 0;
    z-index: -1;
    background:
      linear-gradient(180deg, transparent 30%, rgb(4 4 8 / 92%) 100%),
      linear-gradient(150deg, color-mix(in oklab, var(--a) 75%, transparent), color-mix(in oklab, var(--b) 45%, transparent) 70%);
    mix-blend-mode: normal;
  }
  .glare {
    position: absolute;
    inset: 0;
    background: radial-gradient(220px circle at var(--mx, 50%) var(--my, 0%), rgb(255 255 255 / 22%), transparent 55%);
    mix-blend-mode: overlay;
    opacity: var(--hover);
    transition: opacity 300ms ease;
    pointer-events: none;
  }
  .tag {
    position: absolute;
    top: 12px;
    left: 12px;
    display: inline-flex;
    align-items: center;
    gap: 5px;
    padding: 5px 10px 5px 8px;
    border-radius: 99px;
    font: 600 10.5px/1 var(--rx-mono);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: #fff;
    background: rgb(0 0 0 / 30%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 18%) inset;
    backdrop-filter: blur(10px);
    --rx-icon-size: 14px;
  }
  .txt {
    position: absolute;
    left: 16px;
    right: 16px;
    bottom: 16px;
    display: flex;
    flex-direction: column;
    gap: 4px;
    transition: translate 400ms var(--rx-ease);
  }
  .mix:hover .txt {
    translate: 0 -48px;
  }
  .txt strong {
    font-size: 24px;
    font-weight: 700;
    letter-spacing: -0.04em;
    line-height: 1.05;
    color: #fff;
  }
  .txt span {
    font-size: 12.5px;
    line-height: 1.35;
    color: rgb(255 255 255 / 72%);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  .go {
    position: absolute;
    left: 16px;
    bottom: 14px;
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    border-radius: 50%;
    color: #0a0a0f;
    background: #fff;
    box-shadow: 0 10px 24px -8px rgb(0 0 0 / 80%);
    opacity: 0;
    translate: 0 12px;
    transition:
      opacity 240ms ease,
      translate 400ms var(--rx-ease);
    --rx-icon-size: 24px;
    --rx-icon-fill: 1;
  }
  .mix:hover .go,
  .mix:focus-visible .go {
    opacity: 1;
    translate: 0 0;
  }
</style>
