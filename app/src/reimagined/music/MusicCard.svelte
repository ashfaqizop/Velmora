<script lang="ts">
  // Reimagined music card. The cover sits in a glass frame that tilts toward
  // the pointer and catches the light, with its own colours glowing beneath
  // it. Artists are round, with a ring of light on hover. A song that's
  // playing shows moving bars on its button.
  import Art from "../../components/music/Art.svelte";
  import { art, musicUi, openItem, playCollection, playable } from "../../lib/music/ui.svelte";
  import { musicPlayer } from "../../lib/music/player.svelte";
  import { pointer, spark, tilt } from "../kit/actions";
  import type { MusicItem } from "../../lib/types";

  let {
    item,
    list,
    source,
    size = 168,
  }: { item: MusicItem; list?: MusicItem[]; source?: string; size?: number } = $props();

  const round = $derived(item.kind === "artist");
  const wide = $derived(item.kind === "video");
  const w = $derived(wide ? Math.round(size * 1.6) : size);
  const current = $derived(musicPlayer.current?.id === item.id);
  const live = $derived(current && musicPlayer.playing);
  const halo = $derived(art(item.thumbnails, 60));
  let cover = $state<HTMLElement>();

  function play(e: MouseEvent) {
    e.stopPropagation();
    if (current) return musicPlayer.toggle();
    if (playable(item)) openItem(item, list, source);
    else playCollection(item);
  }
  const open = () => openItem(item, list, source, cover);
  const kind = $derived(
    { song: "Song", video: "Video", album: "Album", playlist: "Playlist", artist: "Artist", category: "" }[item.kind],
  );
</script>

<div
  class="rx-mcard"
  class:round
  class:wide
  class:current
  role="button"
  tabindex="0"
  style:--w="{w}px"
  onclick={open}
  onkeydown={(e) => e.key === "Enter" && open()}
  oncontextmenu={(e) => playable(item) && musicUi.openMenu(item, e)}
>
  <div class="frame" use:pointer use:tilt={round ? 0 : 7}>
    {#if halo}<span class="halo" style:background-image="url(&quot;{halo}&quot;)" aria-hidden="true"></span>{/if}
    <div class="cover" bind:this={cover} data-vt-key={`music:${item.id}`}>
      <Art thumbs={item.thumbnails} size={w} {round} {wide} alt={item.title} />
    </div>
    <span class="glare" aria-hidden="true"></span>
    <span class="edge" aria-hidden="true"></span>
    {#if round}<span class="ring" aria-hidden="true"></span>{/if}
    {#if kind && !round}<span class="kind">{kind}</span>{/if}
    {#if item.kind !== "category"}
      <button class="play" class:on={live} aria-label={live ? "Pause" : `Play ${item.title}`} onclick={play} use:spark>
        {#if live}
          <span class="eq" aria-hidden="true"><i></i><i></i><i></i><i></i></span>
        {:else}
          <span class="rx-icon">play_arrow</span>
        {/if}
      </button>
    {/if}
  </div>
  <strong class="title" title={item.title}>
    {item.title}{#if item.explicit}<span class="e" title="Explicit">E</span>{/if}
  </strong>
  {#if item.subtitle}<span class="sub">{item.subtitle}</span>{/if}
</div>

<style>
  .rx-mcard {
    width: var(--w);
    flex: none;
    display: flex;
    flex-direction: column;
    gap: 5px;
    cursor: pointer;
    outline: none;
    font-family: var(--rx-font);
  }
  .round {
    align-items: center;
    text-align: center;
  }
  .frame {
    position: relative;
    margin-bottom: 7px;
    border-radius: 16px;
    isolation: isolate;
    transform-style: preserve-3d;
    transition: transform 420ms var(--rx-ease);
    --hover: 0;
  }
  .round .frame {
    border-radius: 50%;
  }
  /* The cover's own colours, blurred, glowing up from under it. */
  .halo {
    position: absolute;
    inset: 14% 8% -6%;
    z-index: -1;
    border-radius: inherit;
    background-size: cover;
    background-position: center;
    filter: blur(26px) saturate(1.8);
    opacity: calc(0.18 + var(--hover) * 0.5);
    transition: opacity 400ms ease;
  }
  .current .halo {
    opacity: 0.7;
  }
  .cover {
    position: relative;
    border-radius: inherit;
    overflow: hidden;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 8%),
      0 16px 30px -18px rgb(0 0 0 / 95%);
    transition: box-shadow 360ms ease;
  }
  .cover :global(.art) {
    width: var(--w);
    border-radius: inherit;
    background: linear-gradient(160deg, #15151d, #0b0b10);
  }
  .cover :global(img) {
    transition: scale 700ms var(--rx-ease);
  }
  .rx-mcard:hover .cover :global(img),
  .rx-mcard:focus-visible .cover :global(img) {
    scale: 1.07;
  }
  .rx-mcard:hover .cover,
  .current .cover {
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 16%),
      0 26px 46px -22px rgb(0 0 0 / 95%);
  }
  .rx-mcard:focus-visible .cover {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  .glare {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    background: radial-gradient(220px circle at var(--mx, 50%) var(--my, 0%), rgb(255 255 255 / 24%), transparent 55%);
    mix-blend-mode: overlay;
    opacity: var(--hover);
    transition: opacity 300ms ease;
    pointer-events: none;
  }
  .edge {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    padding: 1px;
    background: radial-gradient(160px circle at var(--mx, -99px) var(--my, -99px), var(--rx-accent-2), transparent 70%);
    mask:
      linear-gradient(#000 0 0) content-box,
      linear-gradient(#000 0 0);
    mask-composite: exclude;
    opacity: var(--hover);
    transition: opacity 300ms ease;
    pointer-events: none;
  }
  /* Artists: a turning ring of accent light. */
  .ring {
    position: absolute;
    inset: -5px;
    border-radius: 50%;
    padding: 2px;
    background: conic-gradient(from var(--rx-spin, 0deg), var(--rx-accent), var(--rx-accent-2), transparent 40%, var(--rx-accent-3), var(--rx-accent));
    mask:
      linear-gradient(#000 0 0) content-box,
      linear-gradient(#000 0 0);
    mask-composite: exclude;
    opacity: var(--hover);
    transition: opacity 400ms ease;
    animation: rx-ring 4s linear infinite;
    pointer-events: none;
  }
  @property --rx-spin {
    syntax: "<angle>";
    inherits: false;
    initial-value: 0deg;
  }
  @keyframes rx-ring {
    to {
      --rx-spin: 360deg;
    }
  }
  .kind {
    position: absolute;
    top: 8px;
    left: 8px;
    padding: 4px 8px;
    border-radius: 8px;
    font: 600 10.5px/1 var(--rx-mono);
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: #fff;
    background: rgb(10 10 14 / 55%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
    backdrop-filter: blur(10px);
    opacity: 0;
    translate: 0 -4px;
    transition:
      opacity 260ms ease,
      translate 360ms var(--rx-ease);
  }
  .rx-mcard:hover .kind {
    opacity: 1;
    translate: 0 0;
  }
  .play {
    all: unset;
    position: absolute;
    right: 10px;
    bottom: 10px;
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    border-radius: 50%;
    cursor: pointer;
    color: #fff;
    background: var(--rx-accent);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 22%) inset,
      0 10px 24px -6px var(--rx-accent-glow);
    opacity: 0;
    scale: 0.8;
    translate: 0 8px;
    transition:
      opacity 220ms ease,
      scale 380ms var(--rx-ease),
      translate 380ms var(--rx-ease),
      background 200ms ease;
    --rx-icon-size: 26px;
    --rx-icon-fill: 1;
  }
  .round .play {
    right: calc(50% - 22px);
    bottom: -8px;
  }
  .rx-mcard:hover .play,
  .rx-mcard:focus-visible .play,
  .play.on {
    opacity: 1;
    scale: 1;
    translate: 0 0;
  }
  .play:hover {
    background: color-mix(in oklab, var(--rx-accent) 80%, #fff);
  }
  .play:active {
    scale: 0.9;
  }
  .eq {
    display: flex;
    align-items: flex-end;
    gap: 2.5px;
    height: 16px;
  }
  .eq i {
    width: 3px;
    border-radius: 2px;
    background: #fff;
    animation: rx-eq 900ms ease-in-out infinite;
  }
  .eq i:nth-child(2) {
    animation-delay: -250ms;
  }
  .eq i:nth-child(3) {
    animation-delay: -500ms;
  }
  .eq i:nth-child(4) {
    animation-delay: -700ms;
  }
  @keyframes rx-eq {
    0%,
    100% {
      height: 25%;
    }
    50% {
      height: 100%;
    }
  }
  .title {
    font-size: 14px;
    font-weight: 600;
    line-height: 1.3;
    letter-spacing: -0.01em;
    color: var(--rx-ink);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  .current .title {
    color: var(--rx-accent-2);
  }
  .round .title {
    margin-top: 6px;
  }
  .sub {
    font-size: 12.5px;
    color: var(--rx-muted);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  .e {
    display: inline-grid;
    place-items: center;
    margin-left: 6px;
    width: 15px;
    height: 15px;
    border-radius: 4px;
    font: 700 9.5px/1 var(--rx-mono);
    vertical-align: 1px;
    color: var(--rx-bg);
    background: var(--rx-muted);
  }
  :global(:root:not([data-motion="full"])) .ring,
  :global(:root:not([data-motion="full"])) .eq i {
    animation: none;
  }
</style>
