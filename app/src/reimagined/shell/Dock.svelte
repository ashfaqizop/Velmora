<script lang="ts">
  // Reimagined's navigation: a floating glass Dock (after Magic UI's Dock)
  // down the left edge. Icons swell as the pointer passes, a light marks
  // where you are, and labels slide out beside them. In Music it swaps to
  // the Music pages, with a way back to Velmora on top.
  import { fly } from "svelte/transition";
  import { ani, downloads, library, nav, type Route } from "../../lib/state.svelte";
  import { theatre } from "../../lib/theatre.svelte";
  import { musicSession } from "../../lib/music/session.svelte";
  import { art, musicUi } from "../../lib/music/ui.svelte";
  import { spring, travel } from "../../lib/motion.svelte";
  import { spark } from "../kit/actions";

  interface Item {
    label: string;
    icon: string;
    route: Route;
    badge?: () => string | number | null;
    live?: () => boolean;
  }

  const ANI: Item = { label: "Ani", icon: "wand_stars", route: { name: "ani" } };
  const MUSIC: Item = { label: "Music", icon: "library_music", route: { name: "music" } };
  const BROWSE: Item[] = [
    { label: "Home", icon: "home", route: { name: "home" } },
    { label: "Movies", icon: "movie", route: { name: "browse", kind: "movie" } },
    { label: "Series", icon: "tv", route: { name: "browse", kind: "series" } },
    { label: "Anime", icon: "animation", route: { name: "browse", kind: "anime" } },
  ];
  const REST: Item[] = [
    { label: "Live", icon: "live_tv", route: { name: "live" } },
    { label: "Theatre", icon: "theaters", route: { name: "theatre" }, live: () => !!theatre.live },
    { label: "My List", icon: "bookmarks", route: { name: "mylist" }, badge: () => library.watchlist.length || null },
    { label: "Downloads", icon: "download", route: { name: "downloads" }, badge: () => downloads.active || null },
  ];
  const SETTINGS: Item = { label: "Settings", icon: "settings", route: { name: "settings" } };

  const MUSIC_ITEMS: Item[] = [
    { label: "Music home", icon: "home", route: { name: "music" } },
    { label: "Explore", icon: "explore", route: { name: "music-explore" } },
    { label: "Library", icon: "library_music", route: { name: "music-library", tab: "playlists" } },
    { label: "Liked songs", icon: "favorite", route: { name: "music-playlist", id: "LM" } },
    { label: "Downloaded", icon: "download_done", route: { name: "music-library", tab: "downloaded" } },
  ];

  const mode = $derived(nav.musicMode ? "music" : "velmora");
  const items = $derived(mode === "music" ? MUSIC_ITEMS : [...BROWSE, ...(ani.enabled ? [ANI] : []), MUSIC, ...REST]);

  function isActive(r: Route) {
    const cur = nav.route;
    if (mode === "music") {
      if (r.name === "music-playlist" && cur.name === "music-playlist") return r.id === cur.id;
      if (r.name === "music-library" && cur.name === "music-library") return (r.tab === "downloaded") === (cur.tab === "downloaded");
      if (r.name === "music" && (cur.name === "music-feed" || cur.name === "music-search")) return false;
      return cur.name === r.name;
    }
    if (r.name === "live" && (cur.name === "sports" || cur.name === "match")) return true;
    if (cur.name !== r.name) return false;
    if (cur.name === "browse" && r.name === "browse") return cur.kind === r.kind;
    return true;
  }

  function go(r: Route) {
    if (r.name === "live") {
      let last = "live";
      try {
        last = localStorage.getItem("velmora.live.last") ?? "live";
      } catch {
        // Live, then.
      }
      return nav.go(last === "sports" ? { name: "sports" } : { name: "live" });
    }
    nav.go(r);
  }

  $effect(() => {
    if (mode === "music" && musicSession.signedIn && !musicUi.playlistsLoaded) musicUi.loadPlaylists();
  });

  // ── Magnification ──
  let list: HTMLElement;
  let pointerY = $state<number | null>(null);
  const RANGE = 110;
  const MAX = 0.42;

  function grow(el: HTMLElement | undefined, y: number | null) {
    if (!el || y === null || document.documentElement.dataset.motion !== "full") return 1;
    const r = el.getBoundingClientRect();
    const d = Math.abs(y - (r.top + r.height / 2));
    const k = Math.max(0, 1 - d / RANGE);
    return 1 + MAX * Math.sin((k * Math.PI) / 2) ** 2;
  }

  let buttons: HTMLElement[] = $state([]);
  let scales = $state<number[]>([]);
  let raf = 0;
  function onMove(e: PointerEvent) {
    const y = e.clientY;
    cancelAnimationFrame(raf);
    raf = requestAnimationFrame(() => {
      pointerY = y;
      scales = buttons.map((b) => grow(b, y));
    });
  }
  function onLeave() {
    cancelAnimationFrame(raf);
    pointerY = null;
    scales = [];
  }

  // ── The light marking the current page ──
  let mark = $state<{ y: number; h: number } | null>(null);
  $effect(() => {
    void nav.route;
    void items;
    void scales;
    requestAnimationFrame(() => {
      const el = list?.querySelector<HTMLElement>(".item.on");
      mark = el ? { y: el.offsetTop, h: el.offsetHeight } : null;
    });
  });
</script>

<nav class="dock" aria-label="Main" onpointermove={onMove} onpointerleave={onLeave}>
  <div class="glass">
    {#if mode === "music"}
      <button class="back" onclick={() => nav.leaveMusic()} use:spark in:fly={{ x: travel(-16), opacity: 0, ...spring("default-spatial") }}>
        <span class="rx-icon">arrow_back</span>
        <span class="tip">Back to Velmora</span>
      </button>
      <div class="music-mark" aria-hidden="true"><span class="rx-icon">music_note</span></div>
    {/if}

    <div class="list" bind:this={list}>
      {#if mark}<span class="mark" style:translate="0 {mark.y}px" style:height="{mark.h}px" aria-hidden="true"></span>{/if}
      {#key mode}
        {#each items as item, i (item.label)}
          {@const on = isActive(item.route)}
          {@const badge = item.badge?.()}
          <button
            class="item"
            class:on
            bind:this={buttons[i]}
            style:--g={scales[i] ?? 1}
            aria-label={item.label}
            aria-current={on ? "page" : undefined}
            onclick={() => go(item.route)}
            use:spark
            in:fly={{ x: travel(mode === "music" ? 24 : -24), opacity: 0, ...spring("default-spatial", { delay: i * 22 }) }}
          >
            <span class="icon"><span class="rx-icon" style:--rx-icon-fill={on ? 1 : 0}>{item.icon}</span></span>
            {#if badge}<span class="badge">{badge}</span>{/if}
            {#if item.live?.()}<span class="live" aria-label="Live now"></span>{/if}
            <span class="tip">{item.label}</span>
          </button>
          {#if mode === "velmora" && item.route.name === "music"}<span class="sep" aria-hidden="true"></span>{/if}
        {/each}
      {/key}
    </div>

    {#if mode === "velmora"}
      <span class="sep" aria-hidden="true"></span>
      <button class="item" class:on={isActive(SETTINGS.route)} aria-label="Settings" onclick={() => go(SETTINGS.route)} use:spark>
        <span class="icon"><span class="rx-icon gear" style:--rx-icon-fill={isActive(SETTINGS.route) ? 1 : 0}>settings</span></span>
        <span class="tip">Settings</span>
      </button>
    {:else if musicSession.signedIn && musicUi.playlists.length}
      <span class="sep" aria-hidden="true"></span>
      <div class="playlists">
        {#each musicUi.playlists.slice(0, 6) as p (p.id)}
          {@const thumb = art(p.thumbnails, 80)}
          <button class="pl" class:on={nav.route.name === "music-playlist" && nav.route.id === p.id} aria-label={p.title} onclick={() => nav.go({ name: "music-playlist", id: p.id })}>
            {#if thumb}<img src={thumb} alt="" />{:else}<span class="rx-icon">queue_music</span>{/if}
            <span class="tip">{p.title}</span>
          </button>
        {/each}
      </div>
    {/if}
  </div>
</nav>

<style>
  .dock {
    height: 100%;
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 6px 0 18px 14px;
    box-sizing: border-box;
  }
  .glass {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
    width: 64px;
    max-height: 100%;
    padding: 10px 0;
    box-sizing: border-box;
    border-radius: 24px;
    background: linear-gradient(180deg, rgb(255 255 255 / 6%), rgb(255 255 255 / 2.5%));
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 1px 0 rgb(255 255 255 / 8%) inset,
      0 30px 60px -30px rgb(0 0 0 / 90%);
    backdrop-filter: var(--rx-blur);
  }
  .list {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
    min-height: 0;
    overflow-y: auto;
    overflow-x: visible;
    scrollbar-width: none;
  }
  /* The light behind the current item, sliding between them. */
  .mark {
    position: absolute;
    top: 0;
    left: 50%;
    width: 48px;
    margin-left: -24px;
    border-radius: 16px;
    background: radial-gradient(80% 90% at 50% 50%, color-mix(in oklab, var(--rx-accent) 38%, transparent), color-mix(in oklab, var(--rx-accent) 12%, transparent));
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 45%, transparent) inset,
      0 0 26px -4px var(--rx-accent-glow);
    transition:
      translate 520ms cubic-bezier(0.34, 1.25, 0.64, 1),
      height 300ms var(--rx-ease);
    pointer-events: none;
  }
  .mark::before {
    content: "";
    position: absolute;
    left: -9px;
    top: 50%;
    width: 3px;
    height: 18px;
    translate: 0 -50%;
    border-radius: 3px;
    background: var(--rx-accent-2);
    box-shadow: 0 0 12px 2px var(--rx-accent-glow);
  }
  .item,
  .back,
  .pl {
    all: unset;
    position: relative;
    flex: none;
    display: grid;
    place-items: center;
    width: calc(48px * var(--g, 1));
    height: calc(44px * var(--g, 1));
    border-radius: 16px;
    cursor: pointer;
    color: var(--rx-muted);
    transition:
      width 180ms var(--rx-ease),
      height 180ms var(--rx-ease),
      color 200ms ease;
  }
  .icon {
    display: grid;
    place-items: center;
    --rx-icon-size: calc(22px * var(--g, 1));
    transition: translate 300ms var(--rx-ease);
  }
  .item:hover,
  .back:hover,
  .pl:hover {
    color: var(--rx-ink);
  }
  .item:hover .icon {
    translate: 0 -1px;
  }
  .item.on {
    color: #fff;
  }
  .item:active .icon {
    scale: 0.88;
  }
  .item:focus-visible,
  .back:focus-visible,
  .pl:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: -2px;
  }
  .item:hover .gear {
    rotate: 60deg;
    transition: rotate 600ms var(--rx-ease);
  }
  .badge {
    position: absolute;
    top: 3px;
    right: 3px;
    min-width: 16px;
    height: 16px;
    padding: 0 4px;
    box-sizing: border-box;
    border-radius: 99px;
    display: grid;
    place-items: center;
    font: 650 10px/1 var(--rx-mono);
    color: #fff;
    background: var(--rx-accent);
    box-shadow: 0 0 0 2px #0b0b10;
  }
  .live {
    position: absolute;
    top: 8px;
    right: 9px;
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--rx-live);
    box-shadow: 0 0 0 2px #0b0b10;
    animation: ping 1.6s ease-out infinite;
  }
  @keyframes ping {
    0% {
      box-shadow:
        0 0 0 2px #0b0b10,
        0 0 0 2px rgb(255 59 92 / 60%);
    }
    100% {
      box-shadow:
        0 0 0 2px #0b0b10,
        0 0 0 10px rgb(255 59 92 / 0%);
    }
  }
  .sep {
    flex: none;
    width: 26px;
    height: 1px;
    margin: 6px 0;
    background: linear-gradient(90deg, transparent, var(--rx-line-2), transparent);
  }
  /* Labels slide out to the right. */
  .tip {
    position: absolute;
    left: calc(100% + 14px);
    top: 50%;
    translate: -6px -50%;
    padding: 6px 10px;
    border-radius: 9px;
    font: 540 12.5px/1 var(--rx-font);
    white-space: nowrap;
    color: var(--rx-ink);
    background: var(--rx-glass-strong);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 12px 28px -10px rgb(0 0 0 / 80%);
    backdrop-filter: var(--rx-blur);
    opacity: 0;
    pointer-events: none;
    transition:
      opacity 140ms ease,
      translate 240ms var(--rx-ease);
    z-index: 40;
  }
  :is(.item, .back, .pl):hover .tip,
  :is(.item, .back, .pl):focus-visible .tip {
    opacity: 1;
    translate: 0 -50%;
  }
  .list {
    overflow: visible;
  }
  .back {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
    --rx-icon-size: 20px;
  }
  .music-mark {
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    margin: 4px 0 8px;
    border-radius: 14px;
    color: #fff;
    background: conic-gradient(from 200deg, var(--rx-accent), var(--rx-accent-2), var(--rx-accent-3), var(--rx-accent));
    box-shadow: 0 10px 30px -8px var(--rx-accent-glow);
    --rx-icon-size: 20px;
    --rx-icon-fill: 1;
    animation: hue 10s linear infinite;
  }
  @keyframes hue {
    to {
      filter: hue-rotate(360deg);
    }
  }
  .playlists {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .pl {
    width: 40px;
    height: 40px;
    border-radius: 11px;
  }
  .pl img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    border-radius: inherit;
  }
  .pl.on {
    box-shadow:
      0 0 0 2px var(--rx-accent),
      0 0 18px -2px var(--rx-accent-glow);
  }
  :global(:root:not([data-motion="full"])) .music-mark,
  :global(:root:not([data-motion="full"])) .live {
    animation: none;
  }
</style>
