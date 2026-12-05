<script lang="ts">
  // Reimagined now playing bar: a floating glass capsule lit by the song's
  // own colours. The cover turns inside a ring of light while it plays, a
  // small spectrum moves next to the title, and the progress line has a
  // glowing head. It shrinks to a round cover while a page scrolls down, and
  // opens the full player on click.
  import { fly, scale } from "svelte/transition";
  import { M3eSnackbar } from "@m3e/web/snackbar";
  import { spring, travel } from "../../lib/motion.svelte";
  import { musicPlayer } from "../../lib/music/player.svelte";
  import { art, artists, clock, likes, musicUi } from "../../lib/music/ui.svelte";
  import { artColors } from "../../lib/music/color";
  import { nav } from "../../lib/state.svelte";
  import { pop } from "../../lib/reveal";
  import { spark } from "../kit/actions";
  import DotMatrix from "../kit/DotMatrix.svelte";

  const cur = $derived(musicPlayer.current);
  const cover = $derived(cur ? art(cur.thumbnails, 120) : null);
  const progress = $derived(musicPlayer.duration ? Math.min(1, musicPlayer.position / musicPlayer.duration) : 0);
  const shown = $derived(!!cur && nav.route.name !== "player" && !musicUi.full);
  const compact = $derived(musicUi.compact);
  const busy = $derived(musicPlayer.loading || musicPlayer.buffering);
  const liked = $derived(cur ? likes.liked(cur.id) : false);

  $effect(() => {
    const root = document.documentElement.style;
    if (shown) root.setProperty("--m3e-snackbar-margin", "112px");
    else root.removeProperty("--m3e-snackbar-margin");
    return () => root.removeProperty("--m3e-snackbar-margin");
  });

  // Artwork colours for the whole player (bar and full view).
  $effect(() => {
    const url = cur ? art(cur.thumbnails, 60) : null;
    artColors(url).then((c) => (musicUi.colors = c));
  });

  let hover = $state<number | null>(null);
  function seek(e: MouseEvent) {
    const r = (e.currentTarget as HTMLElement).getBoundingClientRect();
    musicPlayer.seek(((e.clientX - r.left) / r.width) * musicPlayer.duration);
  }
  function track(e: PointerEvent) {
    const r = (e.currentTarget as HTMLElement).getBoundingClientRect();
    hover = Math.max(0, Math.min(1, (e.clientX - r.left) / r.width));
  }
  const openFull = (tab: "lyrics" | "queue" = "lyrics") => {
    musicUi.fullTab = tab;
    musicUi.setFull(true);
  };
  async function dismiss() {
    const undo = await musicPlayer.dismiss();
    M3eSnackbar.open("Music stopped", "Undo", { actionCallback: undo });
  }
</script>

{#if shown && cur}
  <div
    class="rx-np"
    class:compact
    class:playing={musicPlayer.playing}
    style:--np={musicUi.colors?.base ?? "var(--rx-accent)"}
    style:--np-deep={musicUi.colors?.deep ?? "#0b0b14"}
    transition:fly={{ y: travel(90), opacity: 0, ...spring("default-spatial") }}
    data-np-mini
  >
    <span class="aura" aria-hidden="true"></span>
    <button class="cover" data-np-cover aria-label="Open the player" onclick={() => openFull()}>
      <span class="ring" aria-hidden="true"></span>
      {#if cover}<img src={cover} alt="" />{:else}<span class="rx-icon">music_note</span>{/if}
      {#if compact}
        <span class="mini-play" transition:scale={{ duration: 180 }}>
          <span class="rx-icon">{musicPlayer.playing ? "pause" : "play_arrow"}</span>
        </span>
      {/if}
    </button>

    {#if compact}
      <button class="mini-hit" aria-label={musicPlayer.playing ? "Pause" : "Play"} onclick={() => musicPlayer.toggle()}></button>
    {:else}
      <button class="text" onclick={() => openFull()}>
        <strong>
          <span class="t">{cur.title}</span>
          {#if musicPlayer.playing && !busy}<span class="spec" aria-hidden="true"><i></i><i></i><i></i><i></i><i></i></span>{/if}
        </strong>
        <span class="by" class:err={!!musicPlayer.error}>{musicPlayer.error ?? (musicPlayer.loading ? "Loading…" : artists(cur))}</span>
      </button>

      <div class="controls">
        <button class="ctl" aria-label="Previous" onclick={() => musicPlayer.prev()}><span class="rx-icon">skip_previous</span></button>
        <button class="ctl play" aria-label={musicPlayer.playing ? "Pause" : "Play"} onclick={() => musicPlayer.toggle()} use:spark>
          {#if busy}
            <DotMatrix pattern="spiral" size={20} color="#fff" glow={false} />
          {:else}
            <span class="rx-icon">{musicPlayer.playing ? "pause" : "play_arrow"}</span>
          {/if}
        </button>
        <button class="ctl" aria-label="Next" onclick={() => musicPlayer.next()}><span class="rx-icon">skip_next</span></button>
      </div>

      <span class="time">{clock(musicPlayer.position)}<span>/</span>{clock(musicPlayer.duration)}</span>

      <div class="side">
        <button class="ctl small" class:liked aria-label={liked ? "Unlike" : "Like"} data-tip={liked ? "Unlike" : "Like"} onclick={() => likes.toggle(cur)}>
          <span class="rx-icon" use:pop={liked}>favorite</span>
        </button>
        <button class="ctl small" aria-label="Up next" data-tip="Up next" onclick={() => openFull("queue")}><span class="rx-icon">queue_music</span></button>
        <button class="ctl small" aria-label="Lyrics" data-tip="Lyrics" onclick={() => openFull("lyrics")}><span class="rx-icon">lyrics</span></button>
        <button class="ctl small close" aria-label="Stop and close" data-tip="Stop and close" onclick={dismiss}><span class="rx-icon">close</span></button>
      </div>

      <button
        class="bar"
        aria-label="Seek"
        onclick={seek}
        onpointermove={track}
        onpointerleave={() => (hover = null)}
        style:--p={progress}
      >
        <span class="track"><span class="fill"></span><span class="head"></span></span>
        {#if hover !== null}
          <span class="peek" style:left="{hover * 100}%">{clock(hover * musicPlayer.duration)}</span>
        {/if}
      </button>
    {/if}
  </div>
{/if}

<style>
  .rx-np {
    position: fixed;
    left: calc(var(--app-sidebar-width) + (100vw - var(--app-sidebar-width)) / 2);
    bottom: 20px;
    translate: -50% 0;
    z-index: 600;
    display: flex;
    align-items: center;
    gap: 14px;
    width: min(860px, calc(100vw - var(--app-sidebar-width) - 64px));
    height: 76px;
    padding: 0 12px 0 10px;
    box-sizing: border-box;
    border-radius: 24px;
    font-family: var(--rx-font);
    color: var(--rx-ink);
    isolation: isolate;
    background:
      radial-gradient(90% 160% at 0% 50%, color-mix(in oklab, var(--np) 30%, transparent), transparent 55%),
      linear-gradient(180deg, rgb(28 28 38 / 72%), rgb(12 12 18 / 82%));
    backdrop-filter: blur(28px) saturate(170%);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 10%) inset,
      0 1px 0 rgb(255 255 255 / 10%) inset,
      0 24px 60px -18px rgb(0 0 0 / 90%),
      0 0 60px -30px var(--np);
    transition:
      width var(--spring-default-spatial),
      height var(--spring-default-spatial),
      border-radius var(--spring-default-spatial),
      padding var(--spring-default-spatial),
      --np 900ms ease,
      --np-deep 900ms ease;
  }
  .rx-np.compact {
    width: 76px;
    height: 76px;
    padding: 0;
    border-radius: 38px;
    justify-content: center;
  }
  /* A soft glow of the song's colour spilling out under the capsule. */
  .aura {
    position: absolute;
    inset: 30% 20% -40%;
    z-index: -1;
    border-radius: 50%;
    background: var(--np);
    filter: blur(50px);
    opacity: 0.18;
    pointer-events: none;
    transition: opacity 600ms ease;
  }
  .playing .aura {
    opacity: 0.3;
  }
  button {
    all: unset;
    cursor: pointer;
  }
  .cover {
    position: relative;
    flex: none;
    width: 54px;
    height: 54px;
    display: grid;
    place-items: center;
    border-radius: 14px;
    background: rgb(255 255 255 / 6%);
  }
  .compact .cover {
    width: 58px;
    height: 58px;
    border-radius: 50%;
  }
  /* Pinned to the cover's box: a tall poster can't push it out of shape. */
  .cover img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    border-radius: inherit;
    box-shadow: 0 8px 20px -8px rgb(0 0 0 / 90%);
  }
  .ring {
    position: absolute;
    inset: -4px;
    border-radius: 17px;
    padding: 1.5px;
    background: conic-gradient(from var(--rx-np-spin, 0deg), var(--np), transparent 35%, var(--rx-accent-2) 55%, transparent 80%, var(--np));
    mask:
      linear-gradient(#000 0 0) content-box,
      linear-gradient(#000 0 0);
    mask-composite: exclude;
    opacity: 0;
    transition: opacity 400ms ease;
  }
  .compact .ring {
    border-radius: 50%;
  }
  .playing .ring {
    opacity: 1;
    animation: rx-np-spin 3.2s linear infinite;
  }
  @property --rx-np-spin {
    syntax: "<angle>";
    inherits: false;
    initial-value: 0deg;
  }
  @keyframes rx-np-spin {
    to {
      --rx-np-spin: 360deg;
    }
  }
  .mini-play {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    border-radius: 50%;
    color: #fff;
    background: rgb(0 0 0 / 40%);
    pointer-events: none;
    --rx-icon-size: 26px;
    --rx-icon-fill: 1;
  }
  .mini-hit {
    position: absolute;
    inset: 0;
    border-radius: 50%;
  }
  .text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 3px;
  }
  .text strong {
    display: flex;
    align-items: center;
    gap: 9px;
    min-width: 0;
    font-size: 14.5px;
    font-weight: 620;
    letter-spacing: -0.015em;
  }
  .t {
    min-width: 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .by {
    font-size: 12.5px;
    color: var(--rx-muted);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .by.err {
    color: var(--rx-danger);
  }
  .spec {
    flex: none;
    display: inline-flex;
    align-items: flex-end;
    gap: 2px;
    height: 12px;
  }
  .spec i {
    width: 2.5px;
    border-radius: 2px;
    background: var(--np);
    filter: brightness(1.5);
    animation: rx-spec 1s ease-in-out infinite;
  }
  .spec i:nth-child(2) {
    animation-delay: -0.2s;
    animation-duration: 0.8s;
  }
  .spec i:nth-child(3) {
    animation-delay: -0.5s;
    animation-duration: 1.2s;
  }
  .spec i:nth-child(4) {
    animation-delay: -0.3s;
    animation-duration: 0.9s;
  }
  .spec i:nth-child(5) {
    animation-delay: -0.7s;
  }
  @keyframes rx-spec {
    0%,
    100% {
      height: 25%;
    }
    50% {
      height: 100%;
    }
  }
  .controls,
  .side {
    display: flex;
    align-items: center;
    gap: 2px;
  }
  .ctl {
    position: relative;
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    border-radius: 50%;
    color: var(--rx-ink);
    transition:
      background 180ms ease,
      color 180ms ease,
      transform 260ms var(--rx-ease);
    --rx-icon-size: 24px;
    --rx-icon-fill: 1;
  }
  .ctl:hover {
    background: var(--rx-fill-3);
  }
  .ctl:active {
    transform: scale(0.9);
  }
  .ctl.play {
    width: 48px;
    height: 48px;
    margin: 0 4px;
    color: #fff;
    background: linear-gradient(180deg, color-mix(in oklab, var(--np) 85%, #fff), var(--np));
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 25%) inset,
      0 10px 26px -8px var(--np);
    --rx-icon-size: 28px;
  }
  .ctl.play:hover {
    filter: brightness(1.1);
  }
  .ctl.small {
    width: 36px;
    height: 36px;
    color: var(--rx-muted);
    --rx-icon-size: 20px;
    --rx-icon-fill: 0;
  }
  .ctl.small:hover {
    color: var(--rx-ink);
  }
  .ctl.liked {
    color: #ff5a8a;
    --rx-icon-fill: 1;
    filter: drop-shadow(0 0 6px rgb(255 90 138 / 60%));
  }
  .ctl.close:hover {
    color: var(--rx-danger);
  }
  /* Tooltips, like the kit's IconButton. */
  .ctl[data-tip]::after {
    content: attr(data-tip);
    position: absolute;
    bottom: calc(100% + 10px);
    left: 50%;
    translate: -50% 4px;
    padding: 5px 9px;
    border-radius: 8px;
    font: 500 11.5px/1 var(--rx-font);
    white-space: nowrap;
    color: var(--rx-ink);
    background: var(--rx-glass-strong);
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
    backdrop-filter: var(--rx-blur);
    opacity: 0;
    pointer-events: none;
    transition:
      opacity 160ms ease,
      translate 220ms var(--rx-ease);
  }
  .ctl[data-tip]:hover::after {
    opacity: 1;
    translate: -50% 0;
    transition-delay: 350ms;
  }
  .time {
    flex: none;
    display: inline-flex;
    gap: 5px;
    font: 500 11.5px/1 var(--rx-mono);
    font-variant-numeric: tabular-nums;
    color: var(--rx-muted);
  }
  .time span {
    color: var(--rx-faint);
  }
  .bar {
    position: absolute;
    left: 22px;
    right: 22px;
    bottom: 0;
    height: 12px;
    display: flex;
    align-items: flex-end;
  }
  .track {
    position: relative;
    display: block;
    width: 100%;
    height: 2px;
    margin-bottom: 3px;
    border-radius: 2px;
    background: rgb(255 255 255 / 10%);
    transition:
      height 200ms ease,
      margin 200ms ease;
  }
  .bar:hover .track {
    height: 4px;
    margin-bottom: 2px;
  }
  .fill {
    position: absolute;
    inset: 0 auto 0 0;
    width: calc(var(--p) * 100%);
    border-radius: inherit;
    background: linear-gradient(90deg, color-mix(in oklab, var(--np) 40%, transparent), var(--np) 70%, color-mix(in oklab, var(--np) 50%, #fff));
    transition: width 250ms linear;
  }
  .head {
    position: absolute;
    top: 50%;
    left: calc(var(--p) * 100%);
    width: 8px;
    height: 8px;
    translate: -50% -50%;
    border-radius: 50%;
    background: #fff;
    box-shadow:
      0 0 0 3px color-mix(in oklab, var(--np) 40%, transparent),
      0 0 14px 3px var(--np);
    transition: left 250ms linear;
  }
  .peek {
    position: absolute;
    bottom: 14px;
    translate: -50% 0;
    padding: 4px 7px;
    border-radius: 7px;
    font: 500 11px/1 var(--rx-mono);
    color: var(--rx-ink);
    background: var(--rx-glass-strong);
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
    pointer-events: none;
  }
  @media (max-width: 1200px) {
    .time {
      display: none;
    }
  }
  :global(:root:not([data-motion="full"])) .ring,
  :global(:root:not([data-motion="full"])) .spec i {
    animation: none;
  }
</style>
