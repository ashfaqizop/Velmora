<script lang="ts">
  // Reimagined's title bar: the logo, a command-style search in the middle
  // (a beam runs round it while you type), your profile and the window
  // buttons. Same behaviour as the Material top bar (components/TopBar.svelte).
  import { onMount } from "svelte";
  import { fly, scale } from "svelte/transition";
  import { getCurrentWindow } from "@tauri-apps/api/window";
  import Logo from "../../components/Logo.svelte";
  import Avatar from "../../components/Avatar.svelte";
  import PoweredBy from "../../components/PoweredBy.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import { account } from "../../lib/account.svelte";
  import { nav } from "../../lib/state.svelte";
  import { spring, travel } from "../../lib/motion.svelte";
  import * as api from "../../lib/api";

  let { onabout }: { onabout: () => void } = $props();

  let input: HTMLInputElement;
  const searching = () => (nav.route.name === "search" || nav.route.name === "music-search" ? nav.route.query : "");
  let query = $state(searching());
  let timer: ReturnType<typeof setTimeout> | undefined;
  let maximized = $state(false);
  let focused = $state(false);

  $effect(() => {
    if (nav.route.name !== "search" && nav.route.name !== "music-search" && document.activeElement !== input) query = "";
  });

  function submit(now = false) {
    clearTimeout(timer);
    const q = query.trim();
    if (q.length < 2) return;
    const go = () => nav.go(nav.musicMode ? { name: "music-search", query: q } : { name: "search", query: q });
    if (now) go();
    else timer = setTimeout(go, 380);
  }

  const win = getCurrentWindow();
  const toggleMax = async () => {
    await win.toggleMaximize();
    maximized = await win.isMaximized();
  };

  // Recent Music searches under the box while it's empty.
  let recent = $state<string[]>([]);
  let active = $state(-1);
  const showRecent = $derived(focused && nav.musicMode && !query.trim() && recent.length > 0);

  function onFocus() {
    focused = true;
    active = -1;
    if (nav.musicMode) api.musicSearches().then((r) => (recent = r)).catch(() => {});
  }
  function pick(q: string) {
    query = q;
    submit(true);
    input.blur();
  }
  async function forget(q: string) {
    recent = recent.filter((x) => x !== q);
    await api.musicSearchRemove(q).catch(() => {});
  }
  async function forgetAll() {
    recent = [];
    await api.musicSearchRemove(null).catch(() => {});
  }
  function keys(e: KeyboardEvent) {
    if (e.key === "Escape") return input.blur();
    if (!showRecent) {
      if (e.key === "Enter") submit(true);
      return;
    }
    if (e.key === "ArrowDown" || e.key === "ArrowUp") {
      e.preventDefault();
      const n = recent.length;
      active = e.key === "ArrowDown" ? (active + 1) % n : (active - 1 + n) % n;
    } else if (e.key === "Enter" && active >= 0) {
      e.preventDefault();
      pick(recent[active]);
    }
  }

  // The profile menu.
  let menuOpen = $state(false);
  let menuHost: HTMLElement;
  function choose(f: () => void) {
    menuOpen = false;
    f();
  }

  onMount(() => {
    const onKey = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
        e.preventDefault();
        input.focus();
        input.select();
      }
      if (e.key === "Escape") menuOpen = false;
    };
    const onDown = (e: PointerEvent) => {
      if (menuOpen && menuHost && !menuHost.contains(e.target as Node)) menuOpen = false;
    };
    window.addEventListener("keydown", onKey);
    window.addEventListener("pointerdown", onDown);
    win.isMaximized().then((m) => (maximized = m));
    return () => {
      window.removeEventListener("keydown", onKey);
      window.removeEventListener("pointerdown", onDown);
    };
  });
</script>

<header class="bar" data-tauri-drag-region>
  <div class="brand" data-tauri-drag-region>
    <button class="home" onclick={() => nav.go({ name: "home" })} aria-label="Velmora home">
      <Logo size={28} />
    </button>
    <span class="credit"><PoweredBy height={9} /></span>
  </div>

  <div class="search-wrap" data-tauri-drag-region>
    <label class="search" class:open={focused || !!searching()}>
      <span class="rx-icon lead">search</span>
      <input
        bind:this={input}
        placeholder={nav.musicMode ? "Search songs, albums, artists" : "Search movies, series, anime"}
        aria-label="Search"
        bind:value={query}
        oninput={() => submit()}
        onkeydown={keys}
        onfocus={onFocus}
        onblur={() => (focused = false)}
        role="combobox"
        aria-expanded={showRecent}
        aria-controls="rx-recent"
        spellcheck="false"
      />
      {#if query}
        <button class="clear" aria-label="Clear" onmousedown={(e) => e.preventDefault()} onclick={() => (query = "")} transition:scale={{ start: 0.6, duration: 160 }}>
          <span class="rx-icon">close</span>
        </button>
      {:else}
        <span class="kbd"><kbd>Ctrl</kbd><kbd>K</kbd></span>
      {/if}
      {#if focused}<BorderBeam size={90} duration={4} />{/if}
    </label>

    {#if showRecent}
      <div
        class="recent"
        id="rx-recent"
        role="listbox"
        tabindex="-1"
        onmousedown={(e) => e.preventDefault()}
        transition:fly={{ y: travel(-6), opacity: 0, ...spring("fast-spatial") }}
      >
        <div class="recent-head">
          <span>Recent</span>
          <button class="link" onclick={forgetAll}>Clear all</button>
        </div>
        {#each recent as r, i (r)}
          <div class="row" class:active={i === active} role="option" aria-selected={i === active}>
            <button class="pick" onclick={() => pick(r)}><span class="rx-icon">history</span><span class="t">{r}</span></button>
            <button class="x" aria-label="Remove {r}" onclick={() => forget(r)}><span class="rx-icon">close</span></button>
          </div>
        {/each}
      </div>
    {/if}
  </div>

  <div class="actions">
    <IconButton icon="download" label="Downloads" onclick={() => nav.go({ name: "downloads" })} />
    <div class="profile-wrap" bind:this={menuHost}>
      <button class="profile" class:open={menuOpen} aria-haspopup="menu" aria-expanded={menuOpen} onclick={() => (menuOpen = !menuOpen)}>
        {#if account.signedIn && account.profile}
          <span class="av"><Avatar value={account.profile.avatar} size={28} /></span>
          <span class="name">{account.profile.display_name}</span>
        {:else}
          <span class="av guest"><span class="rx-icon">person</span></span>
          <span class="name">Guest</span>
        {/if}
        <span class="rx-icon chev">expand_more</span>
      </button>
      {#if menuOpen}
        <div class="menu" role="menu" transition:scale={{ start: travel(1) ? 0.94 : 1, opacity: 0, ...spring("fast-spatial") }}>
          {#if account.signedIn && account.profile}
            <div class="who">
              <Avatar value={account.profile.avatar} size={36} />
              <div><strong>{account.profile.display_name}</strong><span>@{account.profile.username}</span></div>
            </div>
            <button role="menuitem" onclick={() => choose(() => nav.go({ name: "settings", page: "account" }))}><span class="rx-icon">person</span>Account</button>
          {:else}
            <button role="menuitem" onclick={() => choose(() => account.signIn())}><span class="rx-icon">login</span>Sign in or sign up</button>
          {/if}
          <hr />
          <button role="menuitem" onclick={() => choose(() => nav.go({ name: "mylist" }))}><span class="rx-icon">bookmarks</span>My List</button>
          <button role="menuitem" onclick={() => choose(() => nav.go({ name: "downloads" }))}><span class="rx-icon">download</span>Downloads</button>
          <button role="menuitem" onclick={() => choose(() => nav.go({ name: "wrapped" }))}><span class="rx-icon">auto_awesome</span>Wrapped</button>
          <button role="menuitem" onclick={() => choose(() => nav.go({ name: "settings" }))}><span class="rx-icon">settings</span>Settings</button>
          <hr />
          <button role="menuitem" onclick={() => choose(onabout)}><span class="rx-icon">info</span>About Velmora</button>
          {#if account.signedIn}
            <button role="menuitem" class="danger" onclick={() => choose(() => account.signOut())}><span class="rx-icon">logout</span>Sign out</button>
          {/if}
        </div>
      {/if}
    </div>
  </div>

  <div class="window" role="group" aria-label="Window controls">
    <button aria-label="Minimize" onclick={() => win.minimize()}><span class="rx-icon">remove</span></button>
    <button aria-label={maximized ? "Restore" : "Maximize"} onclick={toggleMax}><span class="rx-icon">{maximized ? "filter_none" : "crop_square"}</span></button>
    <button class="close" aria-label="Close" onclick={() => win.close()}><span class="rx-icon">close</span></button>
  </div>
</header>

<style>
  .bar {
    height: var(--app-titlebar-height);
    display: grid;
    /* The brand column never gets narrower than the logo and credit, so the
       search shrinks instead of sliding over them. */
    grid-template-columns: minmax(max-content, 1fr) minmax(0, 640px) minmax(220px, 1fr) auto;
    align-items: center;
    gap: 16px;
    padding: 0 0 0 24px;
    font-family: var(--rx-font);
  }
  .brand {
    display: flex;
    align-items: center;
    gap: 14px;
    min-width: 0;
  }
  .home {
    all: unset;
    cursor: pointer;
    display: flex;
    border-radius: 8px;
    transition: opacity 200ms ease;
  }
  .home:hover {
    opacity: 0.85;
  }
  .home:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 4px;
  }
  .credit {
    padding-left: 14px;
    border-left: 1px solid var(--rx-line-2);
    opacity: 0.7;
    white-space: nowrap;
    --md-sys-color-on-surface-variant: var(--rx-faint);
  }

  .search-wrap {
    position: relative;
  }
  .search {
    position: relative;
    display: flex;
    align-items: center;
    gap: 10px;
    height: 42px;
    padding: 0 8px 0 14px;
    border-radius: 14px;
    cursor: text;
    background: rgb(255 255 255 / 4.5%);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 1px 0 rgb(255 255 255 / 5%) inset;
    transition:
      background 220ms ease,
      box-shadow 260ms ease;
  }
  .search:hover {
    background: rgb(255 255 255 / 6.5%);
  }
  .search.open {
    background: rgb(14 14 20 / 85%);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 18px 40px -18px rgb(0 0 0 / 90%),
      0 0 50px -20px var(--rx-accent-glow);
  }
  .lead {
    color: var(--rx-faint);
    --rx-icon-size: 20px;
  }
  .search.open .lead {
    color: var(--rx-ink);
  }
  input {
    all: unset;
    flex: 1;
    min-width: 0;
    font: 450 14.5px/1 var(--rx-font);
    color: var(--rx-ink);
    letter-spacing: -0.01em;
  }
  input::placeholder {
    color: var(--rx-faint);
  }
  .kbd {
    display: flex;
    gap: 3px;
  }
  kbd {
    padding: 3px 6px;
    border-radius: 6px;
    font: 500 11px/1 var(--rx-mono);
    color: var(--rx-faint);
    background: var(--rx-fill);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 -1px 0 rgb(0 0 0 / 40%) inset;
  }
  .clear {
    all: unset;
    display: grid;
    place-items: center;
    width: 28px;
    height: 28px;
    border-radius: 8px;
    cursor: pointer;
    color: var(--rx-muted);
    --rx-icon-size: 17px;
  }
  .clear:hover {
    background: var(--rx-fill-2);
    color: var(--rx-ink);
  }

  .recent,
  .menu {
    position: absolute;
    z-index: 900;
    padding: 6px;
    border-radius: 16px;
    background: rgb(14 14 20 / 88%);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 30px 60px -20px rgb(0 0 0 / 90%);
    backdrop-filter: var(--rx-blur);
  }
  .recent {
    top: calc(100% + 8px);
    left: 0;
    right: 0;
    transform-origin: top center;
  }
  .recent-head {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 6px 10px 8px;
    font: 600 11px/1 var(--rx-mono);
    text-transform: uppercase;
    letter-spacing: 0.08em;
    color: var(--rx-faint);
  }
  .link {
    all: unset;
    cursor: pointer;
    font: 500 12px/1 var(--rx-font);
    text-transform: none;
    letter-spacing: 0;
    color: var(--rx-accent-2);
  }
  .row {
    display: flex;
    align-items: center;
    border-radius: 10px;
  }
  .row:hover,
  .row.active {
    background: var(--rx-fill-2);
  }
  .pick {
    all: unset;
    flex: 1;
    min-width: 0;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 9px 10px;
    cursor: pointer;
    font-size: 14px;
    color: var(--rx-ink);
    --rx-icon-size: 18px;
  }
  .pick .rx-icon {
    color: var(--rx-faint);
  }
  .t {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .x {
    all: unset;
    display: grid;
    place-items: center;
    width: 30px;
    height: 30px;
    margin-right: 4px;
    border-radius: 8px;
    cursor: pointer;
    color: var(--rx-faint);
    opacity: 0;
    --rx-icon-size: 16px;
  }
  .row:hover .x,
  .row.active .x {
    opacity: 1;
  }
  .x:hover {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
  }

  .actions {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: 6px;
  }
  .profile-wrap {
    position: relative;
  }
  .profile {
    all: unset;
    display: flex;
    align-items: center;
    gap: 9px;
    height: 40px;
    padding: 0 8px 0 6px;
    border-radius: 99px;
    cursor: pointer;
    font: 540 13.5px/1 var(--rx-font);
    color: var(--rx-ink);
    transition: background 200ms ease;
  }
  .profile:hover,
  .profile.open {
    background: var(--rx-fill-2);
  }
  .profile:focus-visible {
    outline: 2px solid var(--rx-accent);
  }
  .av {
    display: grid;
    place-items: center;
    width: 28px;
    height: 28px;
    border-radius: 50%;
    overflow: hidden;
    box-shadow: 0 0 0 1.5px var(--rx-line-2);
  }
  .av.guest {
    background: var(--rx-fill-3);
    --rx-icon-size: 17px;
  }
  .name {
    max-width: 140px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .chev {
    color: var(--rx-faint);
    --rx-icon-size: 18px;
    transition: rotate 300ms var(--rx-ease);
  }
  .profile.open .chev {
    rotate: 180deg;
  }
  .menu {
    top: calc(100% + 8px);
    right: 0;
    width: 240px;
    transform-origin: top right;
    display: flex;
    flex-direction: column;
  }
  .who {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 8px 10px 10px;
  }
  .who div {
    display: flex;
    flex-direction: column;
    gap: 3px;
    min-width: 0;
  }
  .who strong {
    font-size: 14px;
    font-weight: 600;
  }
  .who span {
    font: 400 12px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
  .menu button {
    all: unset;
    display: flex;
    align-items: center;
    gap: 11px;
    padding: 9px 10px;
    border-radius: 10px;
    cursor: pointer;
    font-size: 13.5px;
    color: var(--rx-ink);
    --rx-icon-size: 18px;
  }
  .menu button .rx-icon {
    color: var(--rx-muted);
  }
  .menu button:hover,
  .menu button:focus-visible {
    background: var(--rx-fill-2);
  }
  .menu button.danger,
  .menu button.danger .rx-icon {
    color: var(--rx-danger);
  }
  hr {
    border: 0;
    height: 1px;
    margin: 5px 6px;
    background: var(--rx-line);
  }

  .window {
    display: flex;
    align-self: stretch;
  }
  .window button {
    all: unset;
    display: grid;
    place-items: center;
    width: 46px;
    cursor: pointer;
    color: var(--rx-muted);
    --rx-icon-size: 16px;
    transition:
      background 160ms ease,
      color 160ms ease;
  }
  .window button:hover {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
  }
  .window .close:hover {
    color: #fff;
    background: #e5484d;
  }
  @media (max-width: 1100px) {
    .credit {
      display: none;
    }
    .bar {
      grid-template-columns: auto minmax(0, 1fr) auto auto;
    }
  }
</style>
