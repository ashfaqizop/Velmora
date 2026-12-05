<script lang="ts">
  // Downloads > Cached: songs kept from listening (musiccache.rs), each with
  // its cover, details and lyrics, so they play with no internet. "Keep"
  // copies one into the Music downloads, where the size cap never clears it.
  import { onMount } from "svelte";
  import { flip } from "svelte/animate";
  import { fade } from "svelte/transition";
  import { M3eSnackbar } from "@m3e/web/snackbar";
  import * as api from "../../lib/api";
  import { formatBytes } from "../../lib/sources";
  import { musicPlayer } from "../../lib/music/player.svelte";
  import { spring } from "../../lib/motion.svelte";
  import type { MusicItem } from "../../lib/types";
  import Button from "../kit/Button.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";

  let songs = $state<api.CachedSong[]>([]);
  let loaded = $state(false);
  let query = $state("");
  let busy = $state<string | null>(null);

  const load = () =>
    api
      .musicCacheList()
      .then((l) => (songs = l))
      .catch((e) => console.warn("cached songs", e))
      .finally(() => (loaded = true));
  onMount(load);

  const by = (i: MusicItem) => i.artists.map((a) => a.name).join(", ");
  const shown = $derived(
    query.trim()
      ? songs.filter((s) => `${s.item.title} ${by(s.item)} ${s.item.album ?? ""}`.toLowerCase().includes(query.trim().toLowerCase()))
      : songs,
  );
  const bytes = $derived(songs.reduce((n, s) => n + s.size, 0));
  const playing = $derived(musicPlayer.current?.id);

  /** Play from the cached files only, so it works offline. */
  function play(from: number) {
    const items = shown.map((s) => ({ ...s.item, thumbnails: s.cover ? [{ url: s.cover, width: 226, height: 226 }] : s.item.thumbnails }));
    musicPlayer.playList(items, from, "Cached").catch((e) => console.warn(e));
  }

  async function keep(s: api.CachedSong) {
    busy = s.item.id;
    try {
      await api.musicCacheKeep(s.item.id);
      M3eSnackbar.open(`“${s.item.title}” is in your downloads now, under Music > Library > Downloaded.`);
    } catch (e) {
      M3eSnackbar.open(String(e));
    } finally {
      busy = null;
    }
  }

  async function remove(s: api.CachedSong) {
    busy = s.item.id;
    try {
      await api.musicCacheRemove(s.item.id);
      songs = songs.filter((x) => x.item.id !== s.item.id);
    } catch (e) {
      M3eSnackbar.open(`Couldn't remove it: ${e}`);
    } finally {
      busy = null;
    }
  }
</script>

<section class="cached">
  <header>
    <div class="head">
      <h2><span class="rx-icon">offline_bolt</span>Cached</h2>
      <p>Songs you've played, kept with their covers and lyrics. They play without internet; the oldest go when the space set in Settings fills.</p>
    </div>
    {#if songs.length}
      <div class="meta">
        <span class="stat"><b>{songs.length}</b> songs · {formatBytes(bytes)}</span>
        <label class="find">
          <span class="rx-icon">search</span>
          <input placeholder="Find a cached song" bind:value={query} aria-label="Find a cached song" />
        </label>
        <Button variant="shimmer" icon="play_arrow" onclick={() => play(0)} disabled={!shown.length}>Play all</Button>
      </div>
    {/if}
  </header>

  {#if !loaded}
    <div class="wait"><DotMatrix pattern="rain" size={32} /></div>
  {:else if !songs.length}
    <div class="empty">
      <span class="rx-icon">library_music</span>
      <p>Nothing cached yet. Songs you listen to in Music land here, ready for offline.</p>
    </div>
  {:else}
    <div class="grid">
      {#each shown as s, i (s.item.id)}
        <div class="song" class:on={playing === s.item.id} animate:flip={spring("default-spatial")} out:fade={{ duration: 160 }}>
          <BlurFade delay={Math.min(i, 12) * 30}>
            <button class="art" onclick={() => play(i)} aria-label="Play {s.item.title}">
              {#if s.cover}<img src={s.cover} alt="" draggable="false" />{:else}<span class="rx-icon">music_note</span>{/if}
              <span class="go"><span class="rx-icon">{playing === s.item.id ? "graphic_eq" : "play_arrow"}</span></span>
              {#if s.lyrics}<span class="lyr" title="Lyrics saved"><span class="rx-icon">lyrics</span></span>{/if}
            </button>
            <div class="txt">
              <b title={s.item.title}>{s.item.title}</b>
              <small title={by(s.item)}>{by(s.item)}</small>
              <em>{formatBytes(s.size)}</em>
            </div>
            <div class="acts">
              <IconButton icon="download_for_offline" label="Keep as download" size={32} disabled={busy === s.item.id} onclick={() => keep(s)} />
              <IconButton icon="delete" label="Remove from cache" size={32} variant="danger" disabled={busy === s.item.id} onclick={() => remove(s)} />
            </div>
          </BlurFade>
        </div>
      {/each}
    </div>
    {#if !shown.length}<p class="none">No cached song matches “{query}”.</p>{/if}
  {/if}
</section>

<style>
  .cached {
    display: flex;
    flex-direction: column;
    gap: 18px;
  }
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: flex-end;
    justify-content: space-between;
    gap: 16px;
  }
  .head {
    max-width: 560px;
  }
  h2 {
    margin: 0;
    display: flex;
    align-items: center;
    gap: 10px;
    font: 650 24px/1.1 var(--rx-font);
    letter-spacing: -0.02em;
    --rx-icon-size: 24px;
  }
  h2 .rx-icon {
    color: var(--rx-accent-2);
  }
  .head p {
    margin: 6px 0 0;
    font-size: 13.5px;
    line-height: 1.5;
    color: var(--rx-muted);
  }
  .meta {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
  }
  .stat {
    font: 500 12.5px/1 var(--rx-mono);
    color: var(--rx-muted);
  }
  .stat b {
    color: var(--rx-ink);
  }
  .find {
    display: flex;
    align-items: center;
    gap: 8px;
    height: 38px;
    padding: 0 12px;
    border-radius: 12px;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 18px;
    color: var(--rx-faint);
  }
  .find:focus-within {
    box-shadow: 0 0 0 1px var(--rx-accent) inset;
  }
  .find input {
    all: unset;
    width: 180px;
    font-size: 13.5px;
    color: var(--rx-ink);
  }
  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(168px, 1fr));
    gap: 18px 16px;
  }
  .song {
    position: relative;
    min-width: 0;
  }
  .art {
    all: unset;
    cursor: pointer;
    position: relative;
    display: grid;
    place-items: center;
    width: 100%;
    aspect-ratio: 1;
    border-radius: 16px;
    overflow: hidden;
    background: var(--rx-fill-2);
    color: var(--rx-faint);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      transform 260ms var(--rx-ease),
      box-shadow 260ms ease;
    --rx-icon-size: 38px;
  }
  .art img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .art:hover,
  .art:focus-visible {
    transform: translateY(-3px);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 20px 40px -20px var(--rx-accent-glow);
  }
  .art:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  .go {
    position: absolute;
    right: 10px;
    bottom: 10px;
    display: grid;
    place-items: center;
    width: 42px;
    height: 42px;
    border-radius: 50%;
    color: #0b0910;
    background: #fff;
    box-shadow: 0 10px 24px -8px rgb(0 0 0 / 70%);
    opacity: 0;
    transform: translateY(6px) scale(0.9);
    transition:
      opacity 200ms ease,
      transform 260ms var(--rx-ease);
    --rx-icon-size: 24px;
  }
  .art:hover .go,
  .art:focus-visible .go,
  .on .go {
    opacity: 1;
    transform: none;
  }
  .on .art {
    box-shadow:
      0 0 0 2px var(--rx-accent) inset,
      0 20px 40px -18px var(--rx-accent-glow);
  }
  .lyr {
    position: absolute;
    top: 8px;
    left: 8px;
    display: grid;
    place-items: center;
    width: 26px;
    height: 26px;
    border-radius: 8px;
    color: #fff;
    background: rgb(0 0 0 / 55%);
    backdrop-filter: blur(8px);
    --rx-icon-size: 15px;
  }
  .txt {
    display: flex;
    flex-direction: column;
    gap: 2px;
    margin-top: 10px;
    padding-right: 70px;
  }
  .txt b,
  .txt small {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .txt b {
    font-size: 14.5px;
    font-weight: 620;
  }
  .txt small {
    font-size: 12.5px;
    color: var(--rx-muted);
  }
  .txt em {
    font: normal 500 11px/1.4 var(--rx-mono);
    color: var(--rx-faint);
  }
  .acts {
    position: absolute;
    right: -4px;
    bottom: 0;
    display: flex;
  }
  .wait,
  .empty {
    display: grid;
    place-items: center;
    gap: 10px;
    padding: 30px 0;
    color: var(--rx-muted);
    text-align: center;
    --rx-icon-size: 36px;
  }
  .empty p,
  .none {
    margin: 0;
    font-size: 14px;
    color: var(--rx-muted);
  }
</style>
