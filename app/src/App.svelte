<script lang="ts">
  import { onMount } from "svelte";
  import { PREVIEW } from "./lib/preview";
  import Splash from "./components/Splash.svelte";
  import Shell from "./components/Shell.svelte";
  import Onboarding from "./components/Onboarding.svelte";
  import SignInGate from "./components/SignInGate.svelte";
  import RxOnboarding from "./reimagined/shell/Onboarding.svelte";
  import RxSignInGate from "./reimagined/shell/SignInGate.svelte";
  import TorrentNotice from "./components/TorrentNotice.svelte";
  import DownloadDialog from "./components/DownloadDialog.svelte";
  import Player from "./pages/Player.svelte";
  import Screening from "./pages/Screening.svelte";
  import Wrapped from "./reimagined/wrapped/Wrapped.svelte";
  import { startWrappedReady } from "./lib/wrapped/ready";
  import { registerOverlays } from "./lib/overlays";
  import { downloads, feed, library, nav } from "./lib/state.svelte";
  import { license } from "./lib/license.svelte";
  import { account } from "./lib/account.svelte";
  import { sync } from "./lib/sync.svelte";
  import { analytics } from "./lib/analytics.svelte";
  import { startDeepLinks } from "./lib/deeplink";
  import { ads } from "./lib/ads.svelte";
  import { musicSession } from "./lib/music/session.svelte";
  import { musicPlayer } from "./lib/music/player.svelte";
  import { likes, musicUi } from "./lib/music/ui.svelte";
  import { sound } from "./lib/audio.svelte";
  import { startMediaControls } from "./lib/music/media.svelte";
  import { musicExports } from "./lib/music/exports.svelte";
  import NowPlaying from "./components/music/NowPlaying.svelte";
  import RxNowPlaying from "./reimagined/music/NowPlaying.svelte";
  import { ui } from "./lib/ui.svelte";
  import FullPlayer from "./components/music/FullPlayer.svelte";
  import SongMenu from "./components/music/SongMenu.svelte";
  import AddToPlaylist from "./components/music/AddToPlaylist.svelte";
  import { activity } from "./lib/activity.svelte";
  import { theatre } from "./lib/theatre.svelte";

  let splash = $state(true);
  /** Browser preview: ?show=onboarding or ?show=gate opens that screen. */
  const previewShow = PREVIEW ? new URLSearchParams(location.search).get("show") : null;
  let onboarding = $state(false);
  let notice: ReturnType<typeof TorrentNotice>;
  let downloadDialog: ReturnType<typeof DownloadDialog>;

  // The shell renders under the splash so it is laid out when revealed;
  // the feed waits for the config refresh before calling the engine.
  feed.load();
  // Max or Public decides whether ads run at all; the rules wait for that answer.
  license.load().then(() => ads.init());
  account.onSignedIn = () => {
    license.syncAccount();
    sync.schedule(1500);
  };
  sync.start();
  analytics.start();
  activity.start();
  theatre.start();
  startWrappedReady();
  library.onAdd = (t) => activity.listed(t);
  account.init().catch((e) => console.warn("account", e));
  // YouTube Music sign-in state (only the Music pages need it).
  musicSession.init();

  // The sound options (night mode, even volume...) apply to music too.
  $effect(() => {
    void sound.filters();
    musicPlayer.applyFilters();
  });

  // Music shortcuts, in Music mode and the full player, when not typing.
  function musicKeys(e: KeyboardEvent) {
    if (!musicPlayer.active || !(nav.musicMode || musicUi.full)) return;
    const t = e.target as HTMLElement | null;
    if (t && (t.tagName === "INPUT" || t.tagName === "TEXTAREA" || t.isContentEditable)) return;
    const cur = musicPlayer.current;
    if (e.key === " " && !e.ctrlKey) {
      e.preventDefault();
      musicPlayer.toggle();
    } else if (e.ctrlKey && e.key === "ArrowRight") {
      e.preventDefault();
      musicPlayer.next();
    } else if (e.ctrlKey && e.key === "ArrowLeft") {
      e.preventDefault();
      musicPlayer.prev();
    } else if (e.key.toLowerCase() === "l" && !e.ctrlKey && cur) {
      likes.toggle(cur);
    } else if (e.key.toLowerCase() === "s" && !e.ctrlKey) {
      musicPlayer.toggleShuffle();
    } else if (e.key.toLowerCase() === "r" && !e.ctrlKey) {
      musicPlayer.cycleRepeat();
    } else if (e.key.toLowerCase() === "f" && !e.ctrlKey) {
      musicUi.setFull(!musicUi.full);
    }
  }

  onMount(() => {
    // The last queue comes back paused, where it stopped.
    musicPlayer.restore();
    startMediaControls();
    musicExports.init();
    // velmora:// links from the website ("Open in Velmora").
    startDeepLinks();
    registerOverlays({
      torrentNotice: () => notice.ask(),
      download: (title, target) => downloadDialog.open(title, target),
    });
  });

  /** Browser preview: ?go=movies|downloads|settings|title opens that page. */
  /** ?go=music, music-explore, -library, -search, -album, -artist, -playlist,
   *  -player (the full player) or -bar (the now playing bar). */
  async function previewMusicGo(go: string) {
    const { sampleQueue } = await import("./lib/preview-music");
    nav.go({ name: "music" });
    if (go === "music-explore") nav.go({ name: "music-explore", tab: "charts" });
    else if (go === "music-library") nav.go({ name: "music-library", tab: "playlists" });
    else if (go === "music-search") nav.go({ name: "music-search", query: "nova vale" });
    else if (go === "music-album") nav.go({ name: "music-album", id: "album-2" });
    else if (go === "music-artist") nav.go({ name: "music-artist", id: "artist-2" });
    else if (go === "music-playlist") nav.go({ name: "music-playlist", id: "playlist-4" });
    if (go === "music-player" || go === "music-bar") {
      // Something "playing" without a stream: the queue and a position.
      musicPlayer.queue = sampleQueue();
      musicPlayer.index = 0;
      musicPlayer.duration = 214;
      musicPlayer.position = 63;
      musicPlayer.playing = true;
      if (go === "music-player") musicUi.setFull(true);
    }
  }

  async function previewGo() {
    const go = new URLSearchParams(location.search).get("go");
    if (go === "movies") nav.go({ name: "browse", kind: "movie" });
    else if (go === "downloads") nav.go({ name: "downloads" });
    else if (go === "settings") nav.go({ name: "settings", page: "appearance" });
    else if (go?.startsWith("music")) previewMusicGo(go);
    else if (go === "theatre" || go === "live" || go === "sports" || go === "ani") nav.go({ name: go });
    else if (go === "match") {
      const { previewLive } = await import("./lib/preview-live");
      nav.go({ name: "match", match: (previewLive("sports_live") as import("./lib/types").SportsMatch[])[0] });
    }
    else if (go === "title" || go === "search") {
      for (let i = 0; i < 40 && feed.loading; i++) await new Promise((r) => setTimeout(r, 250));
      const t = feed.rails[0]?.items[0];
      if (go === "search") nav.go({ name: "search", query: t?.name ?? "dune" });
      else if (t) nav.go({ name: "title", title: t });
    }
  }

  // Back and forward like a browser: the mouse's side buttons, Alt+← and Alt+→.
  // The video player has its own keys, and Escape there already goes back.
  function navKeys(e: KeyboardEvent) {
    if (!e.altKey || e.ctrlKey || e.metaKey || nav.route.name === "player" || splash) return;
    if (e.key === "ArrowLeft" && nav.canGoBack) {
      e.preventDefault();
      nav.back();
    } else if (e.key === "ArrowRight" && nav.canGoForward) {
      e.preventDefault();
      nav.forward();
    }
  }

  function navMouse(e: MouseEvent) {
    if (nav.route.name === "player" || splash) return;
    if (e.button === 3 && (musicUi.full || nav.canGoBack)) {
      e.preventDefault();
      // Back closes the full music player first, like Escape does.
      if (musicUi.full) musicUi.setFull(false);
      else nav.back();
    } else if (e.button === 4 && nav.canGoForward) {
      e.preventDefault();
      nav.forward();
    }
  }

  function splashDone() {
    splash = false;
    if (PREVIEW) previewGo();
    onboarding = localStorage.getItem("velmora.onboarded") !== "1" || previewShow === "onboarding";
    downloads.refresh();
  }
</script>

<Shell revealed={!splash} />

{#if nav.route.name === "screening"}
  {#key nav.route.id}
    <Screening id={nav.route.id} />
  {/key}
{/if}

{#if nav.route.name === "wrapped"}
  <Wrapped side={nav.route.side} />
{/if}

{#if nav.route.name === "player"}
  {@const r = nav.route}
  {#key r}
    <Player title={r.title} target={r.target} mode={r.mode} detail={r.detail} file={r.file} channel={r.channel} source={r.source} />
  {/key}
{/if}

<!-- Velmora needs an account; only a PC with no saved sign-in sees this. -->
{#if !splash && ((account.needsSignIn && !PREVIEW) || previewShow === "gate")}
  {#if ui.reimagined}<RxSignInGate />{:else}<SignInGate />{/if}
{/if}

{#if onboarding && ((!account.needsSignIn && !PREVIEW) || previewShow === "onboarding")}
  {#if ui.reimagined}
    <RxOnboarding ondone={() => (onboarding = false)} />
  {:else}
    <Onboarding ondone={() => (onboarding = false)} />
  {/if}
{/if}

{#if splash}
  <Splash ondone={splashDone} />
{/if}

<svelte:window
  onkeydown={(e) => {
    navKeys(e);
    musicKeys(e);
  }}
  onmouseup={navMouse}
/>

{#if !splash}
  {#if ui.reimagined}<RxNowPlaying />{:else}<NowPlaying />{/if}
  {#if musicUi.full}<FullPlayer />{/if}
{/if}
<SongMenu />
<AddToPlaylist />

<TorrentNotice bind:this={notice} />
<DownloadDialog bind:this={downloadDialog} />
