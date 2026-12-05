<script lang="ts">
  // Reimagined music shelf: a title with its icon in a glass tile, then a
  // carousel of cards, quick-pick rows laid out in columns, or mood tiles
  // that light up in their own colour.
  import { reveal } from "../../lib/reveal";
  import MusicCard from "./MusicCard.svelte";
  import Art from "../../components/music/Art.svelte";
  import { artists, musicUi, openItem } from "../../lib/music/ui.svelte";
  import { musicPlayer } from "../../lib/music/player.svelte";
  import { nav } from "../../lib/state.svelte";
  import { pointer } from "../kit/actions";
  import type { MusicShelf } from "../../lib/types";

  let { shelf, cardSize = 168 }: { shelf: MusicShelf; cardSize?: number } = $props();

  let track = $state<HTMLElement>();
  let atStart = $state(true);
  let atEnd = $state(false);

  function update() {
    if (!track) return;
    atStart = track.scrollLeft < 8;
    atEnd = track.scrollLeft + track.clientWidth >= track.scrollWidth - 8;
  }
  function page(dir: 1 | -1) {
    const smooth = document.documentElement.dataset.motion === "full";
    track?.scrollBy({ left: dir * track.clientWidth * 0.85, behavior: smooth ? "smooth" : "auto" });
  }
  function more() {
    const m = shelf.more;
    if (!m) return;
    if (m.pageType?.includes("PLAYLIST") && !m.browseId.startsWith("FE")) nav.go({ name: "music-playlist", id: m.browseId });
    else nav.go({ name: "music-feed", browseId: m.browseId, params: m.params, title: shelf.title });
  }
  $effect(() => {
    void shelf;
    if (!track) return;
    queueMicrotask(update);
    const ro = new ResizeObserver(update);
    ro.observe(track);
    return () => ro.disconnect();
  });

  const ICONS: Record<string, string> = {
    song: "music_note",
    video: "smart_display",
    album: "album",
    playlist: "queue_music",
    artist: "artist",
    category: "mood",
  };
  const icon = $derived(
    shelf.display === "list" ? "bolt" : shelf.display === "grid" ? "mood" : (ICONS[shelf.items[0]?.kind ?? "song"] ?? "music_note"),
  );
</script>

<section class="rx-shelf" use:reveal>
  <header>
    <span class="tile"><span class="rx-icon">{icon}</span></span>
    <h2>{shelf.title}</h2>
    {#if shelf.more}
      <button class="all" onclick={more}>More<span class="rx-icon">arrow_forward</span></button>
    {/if}
  </header>

  {#if shelf.display === "grid"}
    <div class="tiles">
      {#each shelf.items as t, i (t.id + (t.params ?? ""))}
        <button class="mood" style:--tint={t.tint ?? "var(--rx-accent)"} style:--i={i} onclick={() => openItem(t)} use:pointer>
          <span class="mood-glow" aria-hidden="true"></span>
          <span class="mood-dot" aria-hidden="true"></span>
          <span class="mood-name">{t.title}</span>
          <span class="rx-icon mood-go" aria-hidden="true">arrow_outward</span>
        </button>
      {/each}
    </div>
  {:else}
    <div class="wrap" class:start={atStart} class:end={atEnd}>
      {#if shelf.display === "list"}
        <div class="columns" bind:this={track} onscroll={update}>
          {#each shelf.items as s, i (s.id + i)}
            {@const cur = musicPlayer.current?.id === s.id}
            <div
              class="quick"
              class:current={cur}
              role="button"
              tabindex="0"
              onclick={() => openItem(s, shelf.items, shelf.title)}
              onkeydown={(e) => e.key === "Enter" && openItem(s, shelf.items, shelf.title)}
              oncontextmenu={(e) => musicUi.openMenu(s, e)}
            >
              <span class="q-art">
                <Art thumbs={s.thumbnails} size={52} round={s.kind === "artist"} alt="" />
                <span class="q-play" aria-hidden="true">
                  {#if cur && musicPlayer.playing}
                    <span class="eq"><i></i><i></i><i></i></span>
                  {:else}<span class="rx-icon">play_arrow</span>{/if}
                </span>
              </span>
              <span class="text">
                <strong>{s.title}</strong>
                <span>{artists(s)}</span>
              </span>
            </div>
          {/each}
        </div>
      {:else}
        <div class="carousel" bind:this={track} onscroll={update}>
          {#each shelf.items as item, i (item.id + i)}
            <MusicCard {item} list={shelf.items} source={shelf.title} size={cardSize} />
          {/each}
        </div>
      {/if}
      <button class="arrow prev" aria-label="Scroll back" onclick={() => page(-1)}><span class="rx-icon">chevron_left</span></button>
      <button class="arrow next" aria-label="Scroll on" onclick={() => page(1)}><span class="rx-icon">chevron_right</span></button>
    </div>
  {/if}
</section>

<style>
  .rx-shelf {
    display: flex;
    flex-direction: column;
    gap: 16px;
    min-width: 0;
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
  .carousel,
  .columns {
    overflow-x: auto;
    scrollbar-width: none;
    scroll-snap-type: x proximity;
    mask-image: linear-gradient(90deg, transparent 0, #000 var(--l, 0px), #000 calc(100% - var(--r, 48px)), transparent 100%);
  }
  .wrap:not(.start) :is(.carousel, .columns) {
    --l: 48px;
  }
  .wrap.end :is(.carousel, .columns) {
    --r: 0px;
  }
  .carousel {
    display: flex;
    gap: 20px;
    padding: 8px 2px 14px;
    margin: -8px -2px -14px;
  }
  .carousel > :global(*) {
    scroll-snap-align: start;
  }
  .arrow {
    all: unset;
    position: absolute;
    top: calc(50% - 34px);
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

  /* Quick picks: glass rows in columns of four. */
  .columns {
    display: grid;
    grid-auto-flow: column;
    grid-template-rows: repeat(4, auto);
    grid-auto-columns: minmax(300px, 32%);
    gap: 4px 14px;
  }
  .quick {
    position: relative;
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 6px 10px 6px 6px;
    border-radius: 14px;
    cursor: pointer;
    scroll-snap-align: start;
    min-width: 0;
    outline: none;
    transition:
      background 200ms ease,
      box-shadow 200ms ease;
  }
  .quick:hover,
  .quick:focus-visible {
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .quick.current {
    background: linear-gradient(90deg, var(--rx-accent-soft), transparent 80%);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 30%, transparent) inset;
  }
  .q-art {
    position: relative;
    flex: none;
    border-radius: 12px;
    overflow: hidden;
    box-shadow: 0 0 0 1px rgb(255 255 255 / 8%);
  }
  .q-art :global(.art) {
    border-radius: 12px;
  }
  .q-play {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    color: #fff;
    background: rgb(0 0 0 / 45%);
    opacity: 0;
    transition: opacity 180ms ease;
    --rx-icon-size: 24px;
    --rx-icon-fill: 1;
  }
  .quick:hover .q-play,
  .quick.current .q-play {
    opacity: 1;
  }
  .text {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
  }
  .text strong,
  .text span {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .text strong {
    font-size: 14px;
    font-weight: 600;
    color: var(--rx-ink);
  }
  .quick.current strong {
    color: var(--rx-accent-2);
  }
  .text span {
    font-size: 12.5px;
    color: var(--rx-muted);
  }
  .eq {
    display: flex;
    align-items: flex-end;
    gap: 2px;
    height: 14px;
  }
  .eq i {
    width: 3px;
    border-radius: 2px;
    background: #fff;
    animation: rx-eq 900ms ease-in-out infinite;
  }
  .eq i:nth-child(2) {
    animation-delay: -300ms;
  }
  .eq i:nth-child(3) {
    animation-delay: -600ms;
  }
  @keyframes rx-eq {
    0%,
    100% {
      height: 30%;
    }
    50% {
      height: 100%;
    }
  }

  /* Mood tiles: glass, lit in their own colour where the pointer is. */
  .tiles {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
    gap: 12px;
  }
  .mood {
    all: unset;
    position: relative;
    isolation: isolate;
    overflow: hidden;
    display: flex;
    align-items: center;
    gap: 12px;
    min-height: 58px;
    padding: 0 16px;
    border-radius: 16px;
    cursor: pointer;
    font: 600 14.5px/1.2 var(--rx-font);
    color: var(--rx-ink);
    background: linear-gradient(120deg, color-mix(in oklab, var(--tint) 16%, transparent), rgb(255 255 255 / 3%) 60%);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--tint) 22%, var(--rx-line)) inset;
    animation: rx-in 600ms var(--rx-ease) both;
    animation-delay: calc(var(--i) * 35ms);
    transition:
      translate 320ms var(--rx-ease),
      box-shadow 260ms ease;
    --hover: 0;
  }
  .mood:hover,
  .mood:focus-visible {
    translate: 0 -2px;
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--tint) 55%, transparent) inset,
      0 14px 30px -14px color-mix(in oklab, var(--tint) 60%, transparent);
  }
  .mood-glow {
    position: absolute;
    inset: 0;
    z-index: -1;
    background: radial-gradient(200px circle at var(--mx, 50%) var(--my, 50%), color-mix(in oklab, var(--tint) 40%, transparent), transparent 70%);
    opacity: var(--hover);
    transition: opacity 300ms ease;
  }
  .mood-dot {
    width: 9px;
    height: 9px;
    flex: none;
    border-radius: 50%;
    background: var(--tint);
    box-shadow: 0 0 12px 2px color-mix(in oklab, var(--tint) 70%, transparent);
  }
  .mood-name {
    flex: 1;
    min-width: 0;
  }
  .mood-go {
    color: var(--rx-muted);
    opacity: 0;
    translate: -4px 4px;
    transition:
      opacity 220ms ease,
      translate 320ms var(--rx-ease);
    --rx-icon-size: 18px;
  }
  .mood:hover .mood-go {
    opacity: 1;
    translate: 0 0;
  }
  @keyframes rx-in {
    from {
      opacity: 0;
      translate: 0 10px;
    }
  }
  :global(:root:not([data-motion="full"])) .mood,
  :global(:root:not([data-motion="full"])) .eq i {
    animation: none;
  }
</style>
