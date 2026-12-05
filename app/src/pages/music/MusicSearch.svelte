<script lang="ts">
  // Music search: the top result as a big card, then songs, artists, albums,
  // videos and playlists. Filter chips narrow it to one kind.
  import * as api from "../../lib/api";
  import Art from "../../components/music/Art.svelte";
  import ShelfView from "../../components/music/ShelfView.svelte";
  import TrackRow from "../../components/music/TrackRow.svelte";
  import MusicCard from "../../components/music/MusicCard.svelte";
  import { artists, openItem, playCollection, playable } from "../../lib/music/ui.svelte";
  import { musicPlayer } from "../../lib/music/player.svelte";
  import type { MusicSearchFilter, MusicSearchResults } from "../../lib/types";
  import { ui } from "../../lib/ui.svelte";
  import Btn from "../../components/Btn.svelte";
  import Segmented from "../../reimagined/kit/Segmented.svelte";
  import GradientText from "../../reimagined/kit/GradientText.svelte";
  import DotMatrix from "../../reimagined/kit/DotMatrix.svelte";
  import { art } from "../../lib/music/ui.svelte";
  import { pointer } from "../../reimagined/kit/actions";

  let { query }: { query: string } = $props();

  const FILTERS: [MusicSearchFilter, string][] = [
    ["all", "All"],
    ["songs", "Songs"],
    ["videos", "Videos"],
    ["albums", "Albums"],
    ["artists", "Artists"],
    ["playlists", "Playlists"],
  ];

  let filter = $state<MusicSearchFilter>("all");
  let results = $state<MusicSearchResults | null>(null);
  let loading = $state(false);
  let error = $state<string | null>(null);
  let seq = 0;

  /** Keep a search in the history once it has stood for a moment, so the
   *  half-typed queries on the way to it aren't saved. */
  let rememberTimer: ReturnType<typeof setTimeout> | undefined;
  function remember(q: string, mine: number) {
    clearTimeout(rememberTimer);
    rememberTimer = setTimeout(() => {
      if (mine === seq) api.musicSearchAdd(q).catch(() => {});
    }, 2000);
  }

  $effect(() => {
    const q = query.trim();
    const f = filter;
    if (!q) return;
    const mine = ++seq;
    loading = true;
    error = null;
    const timer = setTimeout(async () => {
      try {
        const r = await api.musicSearch(q, f);
        if (mine === seq) {
          results = r;
          remember(q, mine);
        }
      } catch (e) {
        if (mine === seq) error = typeof e === "string" ? e : "Search didn't work.";
      } finally {
        if (mine === seq) loading = false;
      }
    }, 250);
    return () => clearTimeout(timer);
  });

  const top = $derived(results?.top ?? null);
  const songShelf = $derived(results?.shelves.find((s) => s.display === "list" && s.items.some(playable)));
  const otherShelves = $derived(results?.shelves.filter((s) => s !== songShelf) ?? []);

  const listed = $derived(filter === "all" ? otherShelves : (results?.shelves ?? []));

  function playTopClick(e: MouseEvent) {
    e.stopPropagation();
    playTop();
  }

  function playTop() {
    if (!top) return;
    if (results?.topAction && !playable(top)) return musicPlayer.playTarget(results.topAction, top.title);
    if (playable(top)) return openItem(top);
    playCollection(top);
  }
</script>

<div class="search">
  {#if ui.reimagined}
    <div class="rx-head">
      <span class="rx-kicker">Music search{#if loading}<DotMatrix pattern="radar" size={14} glow={false} />{/if}</span>
      <h1><GradientText>“{query}”</GradientText></h1>
      <Segmented options={FILTERS} value={filter} label="Show" onchange={(v) => (filter = v)} size="lg" />
    </div>
  {:else}
    <h1 class="display">“{query}”</h1>
    <m3e-chip-set>
      {#each FILTERS as [id, label] (id)}
        <m3e-filter-chip selected={filter === id} onclick={() => (filter = id)}>{label}</m3e-filter-chip>
      {/each}
    </m3e-chip-set>
  {/if}

  {#if loading && !results}
    {#if ui.reimagined}<div class="spin"><DotMatrix pattern="radar" size={40} label="Searching" /></div>
    {:else}<m3e-loading-indicator class="spin"></m3e-loading-indicator>{/if}
  {:else if error}
    <p class="note">{error}</p>
  {:else if results && !results.shelves.length && !top}
    <p class="note">Nothing found for “{query}”.</p>
  {:else if results}
    <div class="results" class:dim={loading}>
      {#if filter === "all" && (top || songShelf)}
        <div class="top-row">
          {#if top}
            {@const halo = art(top.thumbnails, 60)}
            <div
              class="top"
              style:--halo={halo ? `url("${halo}")` : "none"}
              use:pointer
              role="button"
              tabindex="0"
              onclick={() => openItem(top)}
              onkeydown={(e) => e.key === "Enter" && openItem(top)}
            >
              <Art thumbs={top.thumbnails} size={140} round={top.kind === "artist"} alt={top.title} />
              <span class="kind">{top.kind === "artist" ? "Artist" : top.kind === "album" ? "Album" : top.kind === "playlist" ? "Playlist" : top.kind === "video" ? "Video" : "Song"}</span>
              <strong class="display">{top.title}</strong>
              <span class="by">{artists(top)}</span>
              <Btn variant="filled" icon="play_arrow" filled onclick={playTopClick}>Play</Btn>
            </div>
          {/if}
          {#if songShelf}
            <div class="songs">
              <h2 class="display">Songs</h2>
              {#each songShelf.items.slice(0, 5) as s, i (s.id)}
                <TrackRow item={s} index={i} list={songShelf.items} source={`Search: ${query}`} showAlbum={false} />
              {/each}
            </div>
          {/if}
        </div>
      {/if}

      {#each listed as shelf (shelf.id)}
        {#if filter !== "all" && shelf.display === "list" && shelf.items.some(playable)}
          <section class="list">
            {#each shelf.items as s, i (s.id + i)}
              <TrackRow item={s} index={i} list={shelf.items} source={`Search: ${query}`} />
            {/each}
          </section>
        {:else if filter !== "all"}
          <section class="grid">
            {#each shelf.items as item, i (item.id + i)}
              <MusicCard {item} list={shelf.items} size={176} />
            {/each}
          </section>
        {:else}
          <ShelfView {shelf} />
        {/if}
      {/each}
    </div>
  {/if}
</div>

<style>
  .search {
    display: flex;
    flex-direction: column;
    gap: 20px;
    padding-bottom: 120px;
  }
  h1 {
    margin: 8px 0 0;
    font-size: clamp(32px, 3.6vw, 52px);
    font-weight: 400;
  }
  h2 {
    margin: 0 0 8px;
    font-size: 26px;
    font-weight: 400;
  }
  .spin {
    align-self: center;
    margin: 60px 0;
  }
  .note {
    color: var(--md-sys-color-on-surface-variant);
  }
  .results {
    display: flex;
    flex-direction: column;
    gap: 34px;
    transition: opacity 200ms ease;
  }
  .results.dim {
    opacity: 0.55;
  }
  .top-row {
    display: grid;
    grid-template-columns: minmax(260px, 340px) minmax(0, 1fr);
    gap: 24px;
  }
  .top {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
    padding: 24px;
    border-radius: 28px;
    background: var(--md-sys-color-surface-container);
    cursor: pointer;
    transition: background 200ms ease;
  }
  .top:hover {
    background: var(--md-sys-color-surface-container-high);
  }
  .kind {
    font-size: 12px;
    font-weight: 700;
    letter-spacing: 0.1em;
    text-transform: uppercase;
    color: var(--md-sys-color-primary);
    margin-top: 6px;
  }
  .top strong {
    font-size: 30px;
    font-weight: 400;
    line-height: 1.1;
  }
  .by {
    color: var(--md-sys-color-on-surface-variant);
    font-size: 14px;
    margin-bottom: 6px;
  }
  .songs {
    min-width: 0;
  }
  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(176px, 1fr));
    gap: 24px 18px;
  }
  @media (max-width: 1100px) {
    .top-row {
      grid-template-columns: 1fr;
    }
  }

  /* Reimagined */
  .rx-head {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 14px;
    padding-top: 10px;
  }
  .rx-kicker {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    font: 500 12px/1 var(--rx-mono);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--rx-faint);
  }
  .rx-head h1 {
    margin: 0;
    font-size: clamp(40px, 4.8vw, 72px);
    font-weight: 700;
    letter-spacing: -0.05em;
    line-height: 1.02;
  }
  :global(html[data-ui="reimagined"]) .top {
    position: relative;
    isolation: isolate;
    overflow: hidden;
    border-radius: var(--rx-r-xl);
    background: var(--rx-glass);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      var(--rx-shadow);
    font-family: var(--rx-font);
    --hover: 0;
  }
  :global(html[data-ui="reimagined"]) .top::before {
    content: "";
    position: absolute;
    inset: -40px;
    z-index: -1;
    background: var(--halo) center / cover;
    filter: blur(50px) saturate(1.8);
    opacity: 0.35;
  }
  :global(html[data-ui="reimagined"]) .top::after {
    content: "";
    position: absolute;
    inset: 0;
    z-index: -1;
    background: radial-gradient(300px circle at var(--mx, 50%) var(--my, 50%), rgb(255 255 255 / 8%), transparent 70%);
    opacity: var(--hover);
    transition: opacity 300ms ease;
  }
  :global(html[data-ui="reimagined"]) .top:hover {
    background: var(--rx-glass-strong);
  }
  :global(html[data-ui="reimagined"]) .top :global(.art) {
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 12%),
      0 20px 40px -16px rgb(0 0 0 / 90%);
  }
  :global(html[data-ui="reimagined"]) .kind {
    font-family: var(--rx-mono);
    font-weight: 500;
    color: var(--rx-accent-2);
  }
  :global(html[data-ui="reimagined"]) .top strong {
    font-family: var(--rx-font);
    font-size: 34px;
    font-weight: 700;
    letter-spacing: -0.045em;
  }
  :global(html[data-ui="reimagined"]) .by,
  :global(html[data-ui="reimagined"]) .note {
    color: var(--rx-muted);
  }
  :global(html[data-ui="reimagined"]) h2 {
    font-family: var(--rx-font);
    font-size: 21px;
    font-weight: 640;
    letter-spacing: -0.03em;
  }
</style>
