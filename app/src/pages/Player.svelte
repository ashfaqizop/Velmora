<script module lang="ts">
  /** Theatre mode: see the `theatre` prop. */
  export interface TheatreLive {
    startsAt: number;
    endsAt: number;
    /** Now, by the server's clock (ms). */
    now: () => number;
    hold: boolean;
    onstate?: (s: { phase: string; status: string; source: string | null; cachedSecs: number; time: number }) => void;
    /** Pixels on the right taken by the chat sidebar; video and controls shrink to fit. */
    insetRight?: number;
    onended?: () => void;
    onleave?: () => void;
  }
</script>

<script lang="ts">
  import { watchLog } from "../lib/wrapped/watchlog";
  import { ui } from "../lib/ui.svelte";
  import DotMatrix from "../reimagined/kit/DotMatrix.svelte";
  import AdSlot from "../components/AdSlot.svelte";
  import ProviderLogo from "../components/ProviderLogo.svelte";
  import { ads } from "../lib/ads.svelte";
  import { personalize } from "../lib/ani/personalize.svelte";
  import { onDestroy, onMount, tick, untrack } from "svelte";
  import { fade, fly } from "svelte/transition";
  import { cubicOut } from "svelte/easing";
  import { getCurrentWindow } from "@tauri-apps/api/window";
  import {
    command as mpvCommand,
    listenEvents,
    observeProperties,
    setProperty as mpvSetProperty,
    type MpvConfig,
    type MpvObservableProperty,
  } from "tauri-plugin-libmpv-api";
  import { webVideo } from "../lib/webvideo";
  import { finder, lookupTitle } from "../lib/finder.svelte";
  import { M3eSnackbar } from "@m3e/web/snackbar";
  import * as api from "../lib/api";
  import { MpvUnavailable, startMpv, stopMpv } from "../lib/mpv";
  import { playerEngine } from "../lib/engine.svelte";
  import { analytics } from "../lib/analytics.svelte";
  import { musicPlayer } from "../lib/music/player.svelte";
  import { sound, type SoundOption } from "../lib/audio.svelte";
  import { isTorrent, providerName, sourceChips, sourceTitle } from "../lib/sources";
  import { torrentConsent } from "../lib/overlays";
  import { slider } from "../lib/slider";
  import type { AudioMode, OpenedStream, Source, SourcesReport, Target, TitleDetail, TitleSummary, TvChannel } from "../lib/types";
  import { formatTime, library, nav, nextEpisode, targetLabel } from "../lib/state.svelte";
  import { activity } from "../lib/activity.svelte";

  let {
    title,
    target,
    mode,
    detail,
    file,
    channel,
    source: preferred,
    theatre,
  }: {
    title: TitleSummary;
    target: Target;
    mode: AudioMode;
    detail?: TitleDetail;
    file?: string;
    channel?: TvChannel;
    /** A source to try first (picked from the title page's "Where to watch"). */
    source?: string;
    /**
     * Theatre: the movie runs on a shared clock. While `hold` is on (the
     * lobby) the source loads paused at 0:00 and caches ahead; when it goes
     * off, playback starts at the live point, full screen. You can pause and
     * fall behind, never skip ahead of live.
     */
    theatre?: TheatreLive;
  } = $props();


  /** Where the screening is right now, in seconds into the movie. */
  const livePos = () => (theatre ? Math.max(0, (theatre.now() - theatre.startsAt) / 1000) : 0);

  /** A live TV channel: no seeking, no history, no "watched" sync. */
  const live = $derived(!!channel);

  const OBSERVED = [
    ["pause", "flag"],
    ["time-pos", "double", "none"],
    ["duration", "double", "none"],
    ["paused-for-cache", "flag"],
    ["cache-buffering-state", "int64", "none"],
    ["volume", "double"],
    ["mute", "flag"],
    ["track-list", "node"],
    ["eof-reached", "flag", "none"],
    ["demuxer-cache-duration", "double", "none"],
  ] as const satisfies MpvObservableProperty[];

  type Phase = "sources" | "opening" | "playing" | "error";
  type MpvTrack = {
    id: number;
    type: "video" | "audio" | "sub";
    title?: string;
    lang?: string;
    selected?: boolean;
    "demux-channels"?: string;
  };

  let phase = $state<Phase>("sources");
  /** mpv couldn't start in any graphics mode on this PC. */
  let mpvFailed = $state(false);
  /** Playing on the built-in player (webvideo.ts) instead of mpv. */
  let web = $state(false);
  let stage = $state<HTMLDivElement>();

  // The page talks mpv's language; on the built-in player the same names go there.
  const setProperty = (name: string, value: string | number | boolean) =>
    web ? webVideo.set(name, value) : mpvSetProperty(name, value);
  const command = (name: string, args: (string | number | boolean)[] = []) =>
    web ? webVideo.cmd(name, args) : mpvCommand(name, args);
  let status = $state("Finding sources");
  let report = $state<SourcesReport | null>(null);
  let current = $state(-1);
  let failed = $state<number[]>([]);
  let stream: OpenedStream | null = null;

  let paused = $state(false);
  let time = $state(0);
  let duration = $state(0);
  let buffering = $state(false);
  let bufferPct = $state<number | null>(null);
  let volume = $state(Math.min(sound.maxVolume, Number(localStorage.getItem("velmora.volume") ?? 100)));
  let muted = $state(false);
  let tracks = $state<MpvTrack[]>([]);
  let ended = $state(false);
  let torrentInfo = $state<string | null>(null);
  /** Seconds of video cached ahead (Theatre shows it as "ready"). */
  let cachedSecs = $state(0);
  /** Theatre: playing along with everyone (false after you pause or rewind). */
  let following = $state(true);

  let seeking = $state<number | null>(null);
  /** Subtitle files saved beside a download, added once it loads. */
  let localSubs: string[] = [];
  let controls = $state(true);
  let sheet = $state(false);
  let fullscreen = $state(false);
  let upNext = $state<number | null>(null);

  // A small card after a few seconds of pause; it goes the moment playback resumes.
  let pauseAd = $state(false);
  $effect(() => {
    if (phase !== "playing" || !paused || ended || theatre) return;
    const t = setTimeout(() => (pauseAd = true), ads.rules.pauseDelaySeconds * 1000);
    return () => {
      clearTimeout(t);
      pauseAd = false;
    };
  });

  const win = getCurrentWindow();
  const cleanups: (() => void)[] = [];
  let hideTimer: ReturnType<typeof setTimeout> | undefined;
  let saveTimer: ReturnType<typeof setInterval> | undefined;
  let upNextTimer: ReturnType<typeof setInterval> | undefined;
  let torrentTimer: ReturnType<typeof setInterval> | undefined;
  let alive = true;
  /** mpv is up and takes property changes. */
  let ready = $state(false);

  const episode = $derived<[number, number] | null>(target.type === "episode" ? [target.season, target.episode] : null);
  const next = $derived(nextEpisode(detail, target));
  const source = $derived(report && current >= 0 ? report.sources[current] : null);
  const audioTracks = $derived(tracks.filter((t) => t.type === "audio"));
  const subTracks = $derived(tracks.filter((t) => t.type === "sub"));
  const subsOff = $derived(!subTracks.some((t) => t.selected));
  /** Channel layout of the playing audio track, for dialogue boost. */
  const layout = $derived(audioTracks.find((t) => t.selected)?.["demux-channels"]);
  const episodeTitle = $derived.by(() => {
    if (target.type !== "episode") return "";
    const ep = detail?.seasons.find((s) => s.number === target.season)?.episodes.find((e) => e.number === target.episode);
    return [targetLabel(target), ep?.title].filter(Boolean).join(" · ");
  });

  // ── Lifecycle ──────────────────────────────────────────────────────

  onMount(() => {
    document.documentElement.classList.add("player-active");
    start();
    const onKey = (e: KeyboardEvent) => key(e);
    window.addEventListener("keydown", onKey);
    cleanups.push(() => window.removeEventListener("keydown", onKey));
  });

  onDestroy(() => {
    alive = false;
    saveProgress();
    clearTimeout(hideTimer);
    clearInterval(saveTimer);
    clearInterval(upNextTimer);
    clearInterval(torrentTimer);
    clearTimeout(seekGuard);
    clearTimeout(retryTimer);
    clearInterval(liveTimer);
    cleanups.forEach((f) => f());
    document.documentElement.classList.remove("player-active");
    if (stream) api.closeStream(stream.id).catch(() => {});
    if (web) webVideo.detach();
    else stopMpv();
    if (fullscreen) win.setFullscreen(false);
  });

  async function start() {
    const config: MpvConfig = {
      initialOptions: {
        vo: "gpu-next",
        hwdec: "auto-safe",
        "keep-open": "yes",
        "force-window": "yes",
        idle: "yes",
        "osd-level": 0,
        "input-default-bindings": "no",
        "input-vo-keyboard": "no",
        cache: "yes",
        // Theatre caches up to ~10 minutes ahead on disk (at most 2 GB);
        // mpv deletes the cache file when it closes.
        ...(theatre
          ? {
              "cache-on-disk": "yes",
              "cache-secs": 600,
              "demuxer-readahead-secs": 600,
              "demuxer-max-bytes": "2000MiB",
              "demuxer-max-back-bytes": "128MiB",
            }
          : { "demuxer-max-bytes": "200MiB", "demuxer-max-back-bytes": "64MiB" }),
        "network-timeout": 30,
        ytdl: "no",
        alang: mode === "dub" ? "en,eng" : "ja,jpn,en,eng",
        slang: "en,eng",
        "sub-auto": "fuzzy",
        volume,
        "volume-max": sound.maxVolume,
        af: sound.filters(),
      },
      observedProperties: OBSERVED,
    };
    const onEvent = (ev: { event: string; reason?: string }) => {
      if (ev.event === "file-loaded") onLoaded();
      else if (ev.event === "end-file" && ev.reason === "error") onSourceFailed();
    };
    try {
      // Music shares mpv; it stops here and can pick up where it was later.
      await musicPlayer.yieldToVideo();
      mpvFailed = false;
      let builtin = playerEngine.builtin;
      if (!builtin) {
        try {
          await startMpv(config, { video: true });
        } catch (e) {
          // mpv can't run on this PC: the built-in player takes over.
          if (e instanceof MpvUnavailable && playerEngine.choice === "auto") builtin = true;
          else throw e;
        }
      }
      if (builtin) {
        web = true;
        await tick();
        if (!stage) throw "The built-in player couldn't start.";
        webVideo.attach(stage, { alang: String(config.initialOptions?.alang ?? ""), slang: String(config.initialOptions?.slang ?? "en,eng"), volume, af: sound.filters() });
        ready = true;
        cleanups.push(webVideo.observe(onProperty));
        cleanups.push(webVideo.listen(onEvent));
      } else {
        ready = true;
        cleanups.push(await observeProperties(OBSERVED, onProperty));
        cleanups.push(await listenEvents(onEvent));
      }
    } catch (e) {
      if (e instanceof MpvUnavailable) {
        mpvFailed = true;
        fail("The video player couldn't start on this PC");
      } else fail(`The player couldn't start: ${e}`);
      return;
    }

    if (channel) {
      // Live TV: the channel's streams stand in for the source search, so the
      // usual "this one failed, try the next" fallback works as it does for films.
      status = "Finding the stream";
      try {
        report = { sources: await api.tvSources(channel.id), errors: [] };
      } catch (e) {
        fail(String(e));
        return;
      }
      if (!alive) return;
      if (!report.sources.length) {
        fail("This channel has no stream right now.");
        return;
      }
      await play(0, 0);
      return;
    }

    if (file) {
      // Offline: a finished download. Vault files come back as a loopback URL
      // that decrypts on the fly; older plain files play from their path.
      phase = "opening";
      status = "Opening download";
      try {
        const local = await api.openLocal(file);
        localSubs = local.subtitles;
        await setProperty("start", String(library.resumeAt(title, target) || "none"));
        await command("loadfile", [local.url]);
      } catch (e) {
        fail(typeof e === "string" ? e : "This file couldn't be opened.");
      }
      return;
    }

    try {
      // The title page usually started this search already (or finished it):
      // Play takes that result instead of asking every site again.
      report = await finder.get(lookupTitle(title, detail), target, mode);
    } catch (e) {
      fail(String(e));
      return;
    }
    if (!alive) return;
    if (!report.sources.length) {
      fail("No source has this one right now.");
      return;
    }
    const first = preferred ? report.sources.findIndex((s) => s.url === preferred) : -1;
    await play(Math.max(0, first), theatre ? (theatre.hold ? 0 : livePos()) : library.resumeAt(title, target));
  }

  function onProperty(ev: { name: string; data: unknown }) {
    switch (ev.name) {
      case "pause":
        paused = ev.data as boolean;
        break;
      case "time-pos":
        time = (ev.data as number | null) ?? 0;
        // mpv has reached the spot we asked for: hand the bar back to playback.
        if (seekTarget !== null && Math.abs(time - seekTarget) < 2) endSeek();
        break;
      case "duration":
        duration = (ev.data as number | null) ?? 0;
        break;
      case "paused-for-cache":
        buffering = ev.data as boolean;
        break;
      case "cache-buffering-state":
        bufferPct = ev.data as number | null;
        break;
      case "volume":
        volume = ev.data as number;
        break;
      case "mute":
        muted = ev.data as boolean;
        break;
      case "track-list":
        tracks = (ev.data as MpvTrack[]) ?? [];
        break;
      case "demuxer-cache-duration":
        cachedSecs = (ev.data as number | null) ?? 0;
        break;
      case "eof-reached":
        // A live stream that ends has dropped; try the next one.
        if (ev.data === true && !ended) {
          if (live) onSourceFailed();
          else onEnded();
        }
        break;
    }
  }

  // ── Sources ────────────────────────────────────────────────────────

  async function play(index: number, startAt = 0) {
    const src = report?.sources[index];
    if (!src) return;
    current = index;
    phase = "opening";
    ended = false;
    upNext = null;
    if (isTorrent(src) && !(await torrentConsent())) {
      onSourceFailed();
      return;
    }
    status = isTorrent(src) ? "Connecting to peers" : `Opening ${providerName(src)}`;

    const previous = stream;
    stream = null;
    if (previous) api.closeStream(previous.id).catch(() => {});

    try {
      const opened = await api.openStream(src, episode);
      if (!alive) {
        api.closeStream(opened.id).catch(() => {});
        return;
      }
      stream = opened;
      if (opened.torrent) watchTorrent(opened.id);
      // Theatre lobby: load paused so it buffers ahead of the start.
      if (theatre) await setProperty("pause", theatre.hold).catch(() => {});
      await setProperty("start", startAt > 0 ? String(startAt) : "none");
      await command("loadfile", [opened.url]);
    } catch (e) {
      console.warn("open failed", e);
      onSourceFailed();
    }
  }

  async function onLoaded() {
    if (!alive) return;
    phase = "playing";
    await setProperty("start", "none").catch(() => {});
    for (const sub of stream?.subtitles ?? []) {
      await command("sub-add", [sub.url, "auto", sub.label, sub.lang ?? ""]).catch(() => {});
    }
    // Subtitles saved beside a download ("Movie.en.srt"); mpv can't find them next to a URL.
    for (const path of localSubs) {
      await command("sub-add", [path, "auto"]).catch(() => {});
    }
    clearInterval(saveTimer);
    saveTimer = setInterval(saveProgress, 10_000);
    if (!streamed && !live) {
      streamed = true;
      const src = report?.sources[current];
      personalize.stream(title, target, file ? "download" : src ? providerName(src) : "unknown");
    }
    poke();
  }

  function onSourceFailed() {
    if (!alive) return;
    if (!report) {
      fail(file ? "This file couldn't be played." : "The source couldn't be played.");
      return;
    }
    if (!failed.includes(current)) failed = [...failed, current];
    // A remembered link that no longer plays: look afresh next time.
    if (!file && !live) finder.forget(lookupTitle(title, detail), target, mode);
    const nextIndex = report.sources.findIndex((_, i) => !failed.includes(i));
    if (nextIndex < 0) {
      fail("Every source failed to play. Try again later.");
      return;
    }
    M3eSnackbar.open(`${providerName(report.sources[current])} didn't play, trying the next source`);
    // Theatre picks up at the live point, not where the broken one stopped.
    play(nextIndex, Math.floor(theatre ? (theatre.hold ? 0 : livePos()) : time));
  }

  function watchTorrent(id: string) {
    clearInterval(torrentTimer);
    torrentInfo = null;
    torrentTimer = setInterval(async () => {
      const p = await api.torrentStatus(id).catch(() => null);
      if (!p || !alive) return;
      const mb = (n: number) => `${(n / 1_048_576).toFixed(0)} MB`;
      torrentInfo = p.finished ? "Fully downloaded" : `${mb(p.downloaded)} of ${mb(p.total)}`;
      if (p.finished) clearInterval(torrentTimer);
    }, 1000);
  }

  /** Everything needed to work out why mpv won't start, for sending on. */
  async function copyDetails() {
    try {
      await navigator.clipboard.writeText(playerEngine.details());
      M3eSnackbar.open("Copied. Paste it in a message to whoever helps you.");
    } catch {
      M3eSnackbar.open("Couldn't copy the details");
    }
  }

  let retryTimer: ReturnType<typeof setTimeout> | undefined;
  function fail(message: string) {
    phase = "error";
    status = message;
    // Theatre: keep looking in the background; join at the live point once found.
    if (theatre && !mpvFailed) {
      clearTimeout(retryTimer);
      retryTimer = setTimeout(() => alive && phase === "error" && retry(), 60_000);
    }
  }

  function pickSource(i: number) {
    sheet = false;
    if (i === current && phase === "playing") return;
    failed = failed.filter((x) => x !== i);
    play(i, Math.floor(theatre ? (theatre.hold ? 0 : following ? livePos() : time) : time));
  }

  function retry() {
    // Try again means ask the sites again, not reuse what failed.
    if (!file && !live) finder.forget(lookupTitle(title, detail), target, mode);
    failed = [];
    phase = "sources";
    status = "Finding sources";
    report = null;
    start();
  }

  // ── Playback ───────────────────────────────────────────────────────

  let synced = false;
  let streamed = false;
  let finished = false;

  /** Counted once per playback, after a minute of it. */
  let counted = false;

  function saveProgress() {
    if (live || phase !== "playing" || duration <= 0) return;
    library.saveProgress(title, target, time, duration);
    watchLog.tick(title, target, time, duration, detail, !!file, !!theatre);
    if (!counted && time >= 60 && source) {
      counted = true;
      analytics.watched(title, source, playerEngine.builtin || playerEngine.mpvDown ? "builtin" : "mpv");
      if (!file) activity.watching(title, target);
    }
    if (!finished && time / duration >= 0.95) {
      finished = true;
      personalize.finish(title, target);
      if (!file) activity.finished(title, target, duration);
    }
    // Mostly watched: tell AniList / Trakt once per playback.
    if (!synced && !file && time / duration >= 0.85) {
      synced = true;
      api
        .syncWatched(title, target)
        .then((done) => done.length && M3eSnackbar.open(`Marked as watched on ${done.join(" and ")}`))
        .catch((e) => console.warn("sync failed", e));
    }
  }

  function togglePause() {
    // Pausing a screening means falling behind; Back to live catches up.
    if (theatre && !paused) following = false;
    return setProperty("pause", !paused);
  }
  function seekBy(s: number) {
    if (!theatre) return command("seek", [s, "relative"]);
    commitSeek(time + s);
  }

  // ── Theatre: the shared clock ──

  /** How far behind live you are, in seconds (0 while following). */
  let behind = $state(0);
  let liveTimer: ReturnType<typeof setInterval> | undefined;
  let held = untrack(() => theatre?.hold ?? false);

  function backToLive() {
    following = true;
    commitSeek(livePos());
    setProperty("pause", false).catch(() => {});
  }

  // The lobby ends: start at the live point, full screen.
  $effect(() => {
    const hold = theatre?.hold ?? false;
    if (!theatre || hold || !held) return;
    held = false;
    following = true;
    untrack(() => {
      if (phase === "playing" || phase === "opening") {
        const at = livePos();
        if (Math.abs(time - at) > 1.5) command("seek", [at, "absolute+exact"]).catch(() => {});
        setProperty("pause", false).catch(() => {});
      }
      win.setFullscreen(true).then(() => (fullscreen = true)).catch(() => {});
    });
  });

  // Keep in step: while following, drift over a few seconds snaps back to live.
  $effect(() => {
    if (!theatre) return;
    liveTimer = setInterval(() => {
      if (!alive || theatre.hold || phase !== "playing") return;
      const at = livePos();
      if (following) {
        behind = 0;
        if (!paused && !buffering && seekTarget === null && Math.abs(at - time) > 6 && at < duration - 5) {
          command("seek", [at, "absolute+exact"]).catch(() => {});
        }
      } else {
        behind = Math.max(0, at - time);
        if (behind < 2 && !paused) following = true;
      }
    }, 2000);
    return () => clearInterval(liveTimer);
  });

  // Tell the Screening page how it's going (for "Ready" in the lobby).
  // The chat sidebar takes the right edge: mpv draws the video beside it.
  $effect(() => {
    const px = theatre?.insetRight ?? 0;
    if (!theatre || !ready || web) return;
    const ratio = Math.min(0.5, Math.max(0, px / Math.max(1, innerWidth)));
    setProperty("video-margin-ratio-right", ratio).catch(() => {});
  });

  // Depends on the player's own state only, not on the theatre object (which
  // the page recreates), so reporting can't loop.
  $effect(() => {
    const state = { phase, status, source: source ? providerName(source) : null, cachedSecs, time: Math.floor(time) };
    untrack(() => theatre?.onstate?.(state));
  });

  // Seek bar: dragging only moves the thumb and the time label; one exact
  // seek runs on release. The thumb then stays on the target until mpv
  // reports it (or 2 s pass), so it never snaps back to the old position.
  let dragging = false;
  let seekTarget: number | null = null;
  let seekGuard: ReturnType<typeof setTimeout> | undefined;

  const thumbValue = (e: Event) => Number((e.currentTarget as HTMLElement & { value: number }).value);

  function onSeekInput(e: Event) {
    seeking = thumbValue(e);
  }

  function onSeekChange(e: Event) {
    seeking = thumbValue(e);
    if (!dragging) commitSeek(seeking); // keyboard on the slider
  }

  // The slider action reports drags; the seek is sent once, on release.
  const seekDrag = {
    onstart: () => (dragging = true),
    onend: () => {
      dragging = false;
      if (seeking !== null) commitSeek(seeking);
    },
  };

  function commitSeek(to: number) {
    if (theatre) {
      // Never ahead of the screening; going back means falling behind.
      const at = livePos();
      to = Math.max(0, Math.min(to, at));
      following = at - to < 3;
    }
    seekTarget = to;
    seeking = to;
    command("seek", [to, "absolute+exact"]).catch((e) => console.warn("seek failed", e));
    clearTimeout(seekGuard);
    seekGuard = setTimeout(endSeek, 2000);
  }

  function endSeek() {
    clearTimeout(seekGuard);
    seekTarget = null;
    if (!dragging) seeking = null;
  }

  // Sound options apply live; mpv only gets a new filter chain when it changes.
  let appliedAf = sound.filters();
  $effect(() => {
    const af = sound.filters(layout);
    if (!ready || af === appliedAf) return;
    appliedAf = af;
    setProperty("af", af).catch((e) => {
      console.warn("audio filters failed", e);
      M3eSnackbar.open("Couldn't apply that sound setting to this video");
    });
  });

  $effect(() => {
    const max = sound.maxVolume;
    if (!ready) return;
    setProperty("volume-max", max).catch(() => {});
    if (untrack(() => volume) > max) setVolume(max);
  });

  function toggleSound(option: SoundOption) {
    sound.set(option, !sound[option]);
  }

  function setVolume(v: number) {
    volume = v;
    localStorage.setItem("velmora.volume", String(Math.round(v)));
    setProperty("volume", v);
    if (muted && v > 0) setProperty("mute", false);
  }

  // aid and sid are choice properties ("no", "auto" or a track id). mpv only takes
  // them reliably as strings; a bare JSON number fails with "error accessing property".
  async function setTrack(prop: "aid" | "sid", id: number | "no") {
    try {
      await setProperty(prop, String(id));
    } catch (e) {
      console.warn(`set ${prop} failed`, e);
      M3eSnackbar.open(prop === "sid" ? "Couldn't switch subtitles" : "Couldn't switch the audio track");
    }
  }
  const setAudio = (id: number) => setTrack("aid", id);
  const setSub = (id: number | "no") => setTrack("sid", id);

  async function toggleFullscreen() {
    fullscreen = !(await win.isFullscreen());
    await win.setFullscreen(fullscreen);
  }

  function onEnded() {
    ended = true;
    saveProgress();
    if (theatre) {
      theatre.onended?.();
      return;
    }
    if (!next) return;
    upNext = 8;
    clearInterval(upNextTimer);
    upNextTimer = setInterval(() => {
      if (upNext === null) return clearInterval(upNextTimer);
      upNext -= 1;
      if (upNext <= 0) {
        clearInterval(upNextTimer);
        playNext();
      }
    }, 1000);
  }

  function playNext() {
    if (!next) return;
    saveProgress();
    nav.replace({ name: "player", title, target: next, mode, detail });
  }

  function leave() {
    if (fullscreen) win.setFullscreen(false);
    if (theatre?.onleave) theatre.onleave();
    else nav.back();
  }

  // Controls fade out after a few idle seconds while video plays.
  function poke() {
    controls = true;
    clearTimeout(hideTimer);
    hideTimer = setTimeout(() => {
      if (phase === "playing" && !paused && !sheet && seeking === null) controls = false;
    }, 3000);
  }

  function key(e: KeyboardEvent) {
    if ((e.target as HTMLElement)?.tagName === "INPUT") return;
    // Theatre lobby: the movie waits under the lobby; its keys belong to the lobby.
    if (theatre?.hold) return;
    poke();
    switch (e.key) {
      case " ":
      case "k":
        e.preventDefault();
        togglePause();
        break;
      case "ArrowLeft":
        if (!live) seekBy(-10);
        break;
      case "ArrowRight":
        if (!live) seekBy(10);
        break;
      case "ArrowUp":
        setVolume(Math.min(sound.maxVolume, volume + 5));
        break;
      case "ArrowDown":
        setVolume(Math.max(0, volume - 5));
        break;
      case "f":
        toggleFullscreen();
        break;
      case "m":
        setProperty("mute", !muted);
        break;
      case "Escape":
        if (sheet) sheet = false;
        else if (fullscreen) toggleFullscreen();
        else leave();
        break;
    }
  }

  // ── Labels ─────────────────────────────────────────────────────────

  const trackName = (t: MpvTrack) => t.title || (t.lang ? t.lang.toUpperCase() : `Track ${t.id}`);
</script>

<div
  class="player"
  class:rx={ui.reimagined}
  style:right="{theatre?.insetRight ?? 0}px"
  class:hide-cursor={!controls && phase === "playing"}
  role="application"
  aria-label="Video player"
  onmousemove={poke}
>
  {#if web}
    <!-- The built-in player puts its <video> and subtitles here (webvideo.ts). -->
    <div class="web-stage" bind:this={stage}></div>
  {/if}
  <!-- The video area itself: click toggles pause, double-click toggles full screen. -->
  <button
    class="surface"
    aria-label={paused ? "Play" : "Pause"}
    tabindex="-1"
    onclick={() => phase === "playing" && togglePause()}
    ondblclick={toggleFullscreen}
  ></button>

  {#if phase !== "playing"}
    <div
      class="backdrop"
      style:background-image={title.backdrop || title.poster ? `url("${title.backdrop ?? title.poster}")` : undefined}
      transition:fade={{ duration: 400 }}
    ></div>
  {/if}

  {#if controls || phase !== "playing"}
    <header class="top" data-tauri-drag-region transition:fade={{ duration: 200 }}>
      <m3e-icon-button variant="tonal" aria-label="Back" onclick={leave}>
        <m3e-icon name="arrow_back"></m3e-icon>
      </m3e-icon-button>
      <div class="heading" data-tauri-drag-region>
        <span class="name display">{title.name}</span>
        {#if episodeTitle}<span class="sub">{episodeTitle}</span>{/if}
      </div>
      {#if report?.sources.length}
        <m3e-button variant="tonal" onclick={() => (sheet = !sheet)}>
          <m3e-icon slot="icon" name="dns"></m3e-icon>
          {source ? [sourceChips(source)[0], providerName(source)].filter(Boolean).join(" · ") : "Sources"}
        </m3e-button>
      {/if}
    </header>
  {/if}

  {#if phase === "sources" || phase === "opening" || (phase === "playing" && buffering)}
    <div class="center" transition:fade={{ duration: 250 }}>
      {#if ui.reimagined}
        <span class="rx-loader"><DotMatrix pattern={phase === "playing" ? "ripple" : "radar"} shape="circle" n={7} size={64} /></span>
        {#if phase !== "playing"}<span class="rx-now">{title.name}</span>{/if}
      {:else}
        <m3e-loading-indicator variant="contained"></m3e-loading-indicator>
      {/if}
      <span class="status">
        {#if phase === "playing"}Buffering{bufferPct != null ? ` ${bufferPct}%` : ""}{:else}{status}{/if}
      </span>
      {#if torrentInfo}<span class="hint">{torrentInfo}</span>{/if}
      {#if phase === "sources"}<span class="hint">Checking every provider, this can take a few seconds</span>{/if}
    </div>
  {:else if phase === "error"}
    <div class="center" transition:fade={{ duration: 250 }}>
      <m3e-icon name="error" class="big"></m3e-icon>
      <span class="status">{status}</span>
      {#if mpvFailed}
        <span class="hint">
          Velmora tried every graphics mode, from the best to plain software, and none worked.
          {#if playerEngine.reason}mpv said: {playerEngine.reason}.{/if}
          Set Settings → Playback → Player to Automatic to use the built-in player instead.
        </span>
      {:else if report?.errors.length}
        <span class="hint">{report.errors.map((e) => `${e.provider}: ${e.message}`).join(" · ")}</span>
      {/if}
      <div class="row">
        <m3e-button variant="tonal" onclick={leave}>Go back</m3e-button>
        {#if mpvFailed}
          <m3e-button variant="tonal" onclick={copyDetails}>
            <m3e-icon slot="icon" name="content_copy"></m3e-icon>Copy details
          </m3e-button>
        {/if}
        <m3e-button variant="filled" onclick={retry}>
          <m3e-icon slot="icon" name="refresh"></m3e-icon>Try again
        </m3e-button>
      </div>
    </div>
  {/if}

  {#if upNext !== null && next && !theatre}
    <m3e-card variant="elevated" class="up-next" in:fly={{ x: 40, duration: 400, easing: cubicOut }}>
      <div slot="content" class="up-next-body">
        <span class="overline">Up next · {targetLabel(next)}</span>
        <span class="countdown">Playing in {upNext}s</span>
        <div class="row">
          <m3e-button variant="text" onclick={() => (upNext = null)}>Cancel</m3e-button>
          <m3e-button variant="filled" onclick={playNext}>
            <m3e-icon slot="icon" name="skip_next" filled></m3e-icon>Play now
          </m3e-button>
        </div>
      </div>
    </m3e-card>
  {/if}

  {#if pauseAd}
    <div class="player-ad pause" transition:fade={{ duration: 250 }}><AdSlot id="pause" /></div>
  {/if}
  {#if ended && !live && !theatre}
    <!-- Beside "Up next", never in its way, and it never delays autoplay. -->
    <div class="player-ad end" class:with-next={upNext !== null && !!next} transition:fade={{ duration: 250 }}>
      <AdSlot id="end" />
    </div>
  {/if}

  {#if phase === "playing" && (controls || paused)}
    <footer class="bottom" transition:fade={{ duration: 200 }}>
      {#if live}
        <div class="timeline">
          <span class="live-pill"><i></i>LIVE</span>
          {#if channel?.country}<span class="live-meta">{channel.country}</span>{/if}
        </div>
      {:else}
      {#if theatre}
        <div class="theatre-live">
          {#if following && behind < 3}
            <span class="live-pill"><i></i>LIVE</span>
          {:else}
            <span class="behind">{formatTime(behind, behind >= 3600)} behind</span>
            <m3e-button variant="filled" size="small" onclick={backToLive}>
              <m3e-icon slot="icon" name="fast_forward" filled></m3e-icon>Back to live
            </m3e-button>
          {/if}
        </div>
      {/if}
      <div class="timeline">
        <span class="time">{formatTime(seeking ?? time, duration >= 3600)}</span>
        <m3e-slider
          class="seek"
          min="0"
          max={Math.max(1, Math.floor(duration))}
          step="1"
          aria-label="Seek"
          use:slider={seekDrag}
        >
          <m3e-slider-thumb value={Math.floor(seeking ?? time)} oninput={onSeekInput} onchange={onSeekChange}></m3e-slider-thumb>
        </m3e-slider>
        <span class="time">{formatTime(duration, duration >= 3600)}</span>
      </div>
      {/if}

      <div class="buttons">
        <m3e-icon-button variant="filled" size="medium" aria-label={paused ? "Play" : "Pause"} onclick={togglePause}>
          <m3e-icon name={paused ? "play_arrow" : "pause"} filled></m3e-icon>
        </m3e-icon-button>
        {#if !live}
          <m3e-icon-button aria-label="Back 10 seconds" onclick={() => seekBy(-10)}>
            <m3e-icon name="replay_10"></m3e-icon>
          </m3e-icon-button>
          <m3e-icon-button aria-label="Forward 10 seconds" onclick={() => seekBy(10)}>
            <m3e-icon name="forward_10"></m3e-icon>
          </m3e-icon-button>
        {/if}
        {#if next && !theatre}
          <m3e-icon-button aria-label="Next episode" onclick={playNext}>
            <m3e-icon name="skip_next"></m3e-icon>
          </m3e-icon-button>
        {/if}

        <div class="volume">
          <m3e-icon-button aria-label={muted ? "Unmute" : "Mute"} onclick={() => setProperty("mute", !muted)}>
            <m3e-icon name={muted || volume === 0 ? "volume_off" : volume < 50 ? "volume_down" : "volume_up"}></m3e-icon>
          </m3e-icon-button>
          <m3e-slider min="0" max={sound.maxVolume} step="1" aria-label="Volume" class:loud={volume > 100 && !muted} use:slider>
            <m3e-slider-thumb
              value={Math.round(muted ? 0 : volume)}
              oninput={(e: Event) => setVolume((e.currentTarget as HTMLInputElement & { value: number }).value)}
            ></m3e-slider-thumb>
          </m3e-slider>
          {#if volume > 100 && !muted}<span class="boosted">{Math.round(volume)}%</span>{/if}
        </div>

        <span class="spacer"></span>

        <m3e-icon-button id="btn-sound" aria-label="Sound">
          <m3e-icon name="graphic_eq"></m3e-icon>
          <m3e-menu-trigger for="menu-sound"></m3e-menu-trigger>
        </m3e-icon-button>
        <m3e-menu id="menu-sound">
          <m3e-menu-item-checkbox checked={sound.dialogue} onclick={() => toggleSound("dialogue")}>
            <m3e-icon slot="icon" name="record_voice_over"></m3e-icon>Dialogue boost
          </m3e-menu-item-checkbox>
          <m3e-menu-item-checkbox checked={sound.night} onclick={() => toggleSound("night")}>
            <m3e-icon slot="icon" name="bedtime"></m3e-icon>Night mode
          </m3e-menu-item-checkbox>
          <m3e-menu-item-checkbox checked={sound.normalize} onclick={() => toggleSound("normalize")}>
            <m3e-icon slot="icon" name="equalizer"></m3e-icon>Even out volume
          </m3e-menu-item-checkbox>
          <m3e-menu-item-checkbox checked={sound.boost} onclick={() => toggleSound("boost")}>
            <m3e-icon slot="icon" name="volume_up"></m3e-icon>Volume up to 200%
          </m3e-menu-item-checkbox>
        </m3e-menu>

        {#if audioTracks.length > 1}
          <m3e-icon-button id="btn-audio" aria-label="Audio track">
            <m3e-icon name="music_note"></m3e-icon>
            <m3e-menu-trigger for="menu-audio"></m3e-menu-trigger>
          </m3e-icon-button>
          <m3e-menu id="menu-audio">
            {#each audioTracks as t (t.id)}
              <m3e-menu-item-radio checked={!!t.selected} onclick={() => setAudio(t.id)}>{trackName(t)}</m3e-menu-item-radio>
            {/each}
          </m3e-menu>
        {/if}

        <m3e-icon-button id="btn-subs" aria-label="Subtitles" disabled={!subTracks.length}>
          <m3e-icon name={subsOff ? "subtitles_off" : "subtitles"}></m3e-icon>
          <m3e-menu-trigger for="menu-subs"></m3e-menu-trigger>
        </m3e-icon-button>
        <m3e-menu id="menu-subs">
          <m3e-menu-item-radio checked={subsOff} onclick={() => setSub("no")}>Off</m3e-menu-item-radio>
          {#each subTracks as t (t.id)}
            <m3e-menu-item-radio checked={!!t.selected} onclick={() => setSub(t.id)}>{trackName(t)}</m3e-menu-item-radio>
          {/each}
        </m3e-menu>

        <m3e-icon-button aria-label={fullscreen ? "Exit full screen" : "Full screen"} onclick={toggleFullscreen}>
          <m3e-icon name={fullscreen ? "fullscreen_exit" : "fullscreen"}></m3e-icon>
        </m3e-icon-button>
      </div>
    </footer>
  {/if}

  {#if sheet && report}
    <aside class="sheet" transition:fly={{ x: 380, duration: 350, easing: cubicOut }}>
      <header>
        <m3e-heading variant="title" size="large" level={2}>Sources</m3e-heading>
        <m3e-icon-button aria-label="Close" onclick={() => (sheet = false)}>
          <m3e-icon name="close"></m3e-icon>
        </m3e-icon-button>
      </header>
      <m3e-list>
        {#each report.sources as s, i (i)}
          <m3e-list-action onclick={() => pickSource(i)}>
            <span slot="leading" class="res" class:active={i === current}>{sourceChips(s)[0] ?? "SD"}</span>
            <span class="src-name"><ProviderLogo id={s.provider} size={18} />{sourceTitle(s)}</span>
            <span slot="supporting-text">{sourceChips(s).slice(1).join(" · ") || s.label}</span>
            {#if i === current}
              <m3e-icon slot="trailing" name="check_circle" filled class="ok"></m3e-icon>
            {:else if failed.includes(i)}
              <m3e-icon slot="trailing" name="error" class="bad"></m3e-icon>
            {/if}
          </m3e-list-action>
        {/each}
      </m3e-list>
      {#if report.errors.length}
        <m3e-divider></m3e-divider>
        <p class="errors">
          Not available from {report.errors.map((e) => e.provider).join(", ")}.
        </p>
      {/if}
    </aside>
  {/if}
</div>

<style>
  .theatre-live {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 6px;
  }
  .behind {
    font-size: 14px;
    font-weight: 600;
    font-variant-numeric: tabular-nums;
    opacity: 0.85;
  }
  .src-name {
    display: inline-flex;
    align-items: center;
    gap: 8px;
  }
  .player {
    transition: right 360ms cubic-bezier(0.2, 0.8, 0.2, 1);
    position: fixed;
    inset: 0;
    z-index: 60;
    color: #fff;
    background: transparent;
  }
  .player.hide-cursor {
    cursor: none;
  }
  .web-stage {
    position: absolute;
    inset: 0;
    z-index: -2;
    background: #000;
    pointer-events: none;
  }
  .web-stage :global(.web-video) {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: contain;
  }
  .web-stage :global(.web-subs) {
    position: absolute;
    left: 50%;
    bottom: 7%;
    transform: translateX(-50%);
    max-width: min(90%, 1100px);
    padding: 4px 12px;
    border-radius: 6px;
    text-align: center;
    white-space: pre-line;
    font-size: clamp(18px, 2.6vw, 40px);
    font-weight: 600;
    line-height: 1.25;
    color: #fff;
    text-shadow:
      0 0 4px #000,
      0 0 2px #000,
      1px 1px 2px #000;
    background: rgb(0 0 0 / 0.25);
    opacity: 0;
    transition: opacity 80ms linear;
  }
  .web-stage :global(.web-subs.on) {
    opacity: 1;
  }
  .surface {
    all: unset;
    position: absolute;
    inset: 0;
    cursor: inherit;
  }
  .backdrop {
    position: absolute;
    inset: 0;
    z-index: -1;
    background: #0a0d16 center / cover no-repeat;
    pointer-events: none;
  }
  .backdrop::after {
    content: "";
    position: absolute;
    inset: 0;
    backdrop-filter: blur(24px) brightness(0.35);
  }

  .top {
    position: absolute;
    inset: 0 0 auto;
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 16px 24px 48px;
    background: linear-gradient(180deg, rgb(0 0 0 / 70%), transparent);
  }
  .heading {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }
  .name {
    font-size: 24px;
    font-weight: 400;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .sub {
    font-size: 13px;
    opacity: 0.8;
  }

  .center {
    position: absolute;
    left: 50%;
    top: 50%;
    transform: translate(-50%, -50%);
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 14px;
    text-align: center;
    max-width: 560px;
    pointer-events: none;
  }
  .center .row {
    pointer-events: auto;
  }
  .status {
    font-size: 18px;
    font-weight: 500;
  }
  .hint {
    font-size: 13px;
    opacity: 0.7;
  }
  .big {
    --m3e-icon-size: 56px;
    color: var(--md-sys-color-error);
  }
  .row {
    display: flex;
    gap: 10px;
    justify-content: flex-end;
  }

  .bottom {
    position: absolute;
    inset: auto 0 0;
    padding: 64px 24px 18px;
    background: linear-gradient(0deg, rgb(0 0 0 / 80%), transparent);
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .timeline {
    display: flex;
    align-items: center;
    gap: 14px;
  }
  .seek {
    flex: 1;
  }
  /* Fixed width: the slider measures itself when a drag starts, so the
     labels beside it must never resize it while the time text changes. */
  .time {
    flex: none;
    width: 64px;
    font-size: 13px;
    font-variant-numeric: tabular-nums;
    text-align: center;
  }
  .buttons {
    display: flex;
    align-items: center;
    gap: 6px;
    --m3e-icon-button-icon-color: #fff;
  }
  .live-pill {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 4px 12px 4px 10px;
    border-radius: 999px;
    font-size: 12px;
    font-weight: 700;
    letter-spacing: 0.08em;
    background: rgb(255 59 71 / 22%);
    color: #ff8a92;
  }
  .live-pill i {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #ff3b47;
    box-shadow: 0 0 0 0 rgb(255 59 71 / 60%);
    animation: live-pulse 1.6s infinite;
  }
  .live-meta {
    font-size: 13px;
    opacity: 0.7;
  }
  @keyframes live-pulse {
    to {
      box-shadow: 0 0 0 8px rgb(255 59 71 / 0%);
    }
  }
  .volume {
    display: flex;
    align-items: center;
    gap: 4px;
    margin-left: 8px;
  }
  /* m3e-slider has a 200px minimum width unless told otherwise. */
  .volume m3e-slider {
    --m3e-slider-min-width: 0;
    width: 120px;
  }
  /* Past 100% the slider turns amber: louder than the source, may distort. */
  .volume m3e-slider.loud {
    --m3e-slider-active-track-color: #ffb74d;
    --m3e-slider-thumb-color: #ffb74d;
  }
  .boosted {
    font-size: 12px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    color: #ffb74d;
  }
  .spacer {
    flex: 1;
  }

  .player-ad {
    position: absolute;
    right: 24px;
    width: 300px;
    z-index: 2;
  }
  .player-ad.pause {
    top: 88px;
  }
  .player-ad.end {
    bottom: 140px;
  }
  .player-ad.end.with-next {
    bottom: 320px;
  }
  .up-next {
    position: absolute;
    right: 24px;
    bottom: 140px;
    width: 300px;
  }
  .up-next-body {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .overline {
    font-size: 12px;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--md-sys-color-primary);
  }
  .countdown {
    font-size: 18px;
    font-weight: 600;
    color: var(--md-sys-color-on-surface);
  }

  .sheet {
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    width: 380px;
    padding: 16px;
    box-sizing: border-box;
    overflow-y: auto;
    overflow-x: hidden;
    background: var(--md-sys-color-surface-container-low);
    color: var(--md-sys-color-on-surface);
    border-radius: var(--md-sys-shape-corner-extra-large, 28px) 0 0 var(--md-sys-shape-corner-extra-large, 28px);
    box-shadow: -12px 0 40px rgb(0 0 0 / 40%);
  }
  .sheet header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 8px;
  }
  .res {
    display: grid;
    place-items: center;
    min-width: 48px;
    height: 32px;
    padding-inline: 6px;
    border-radius: 10px;
    font-size: 12px;
    font-weight: 700;
    background: var(--md-sys-color-surface-container-highest);
  }
  .res.active {
    background: var(--md-sys-color-primary);
    color: var(--md-sys-color-on-primary);
  }
  .ok {
    color: var(--md-sys-color-primary);
  }
  .bad {
    color: var(--md-sys-color-error);
  }
  .errors {
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  /* ── Reimagined: the same controls in glass ─────────────────────────── */
  .player.rx {
    font-family: var(--rx-font);
  }
  .rx .backdrop::after {
    background:
      radial-gradient(60% 60% at 50% 50%, rgb(4 4 6 / 55%), rgb(4 4 6 / 92%)),
      linear-gradient(0deg, rgb(4 4 6 / 80%), transparent);
    backdrop-filter: blur(18px) saturate(140%);
  }
  .rx .top {
    margin: 12px 12px 0;
    padding: 10px 14px;
    border-radius: 20px;
    background: rgb(10 10 14 / 50%);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 9%) inset,
      0 20px 40px -20px rgb(0 0 0 / 80%);
    backdrop-filter: blur(22px) saturate(160%);
  }
  .rx .name {
    font-family: var(--rx-font);
    font-weight: 650;
    letter-spacing: -0.025em;
  }
  .rx .sub {
    font-family: var(--rx-mono);
    font-size: 12px;
  }
  .rx .rx-loader {
    display: grid;
    place-items: center;
    width: 112px;
    height: 112px;
    border-radius: 32px;
    background: rgb(10 10 14 / 55%);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 10%) inset,
      0 0 80px -20px var(--rx-accent-glow);
    backdrop-filter: blur(20px);
  }
  .rx-now {
    margin-top: 4px;
    font: 700 clamp(28px, 3.4vw, 44px)/1.05 var(--rx-font);
    letter-spacing: -0.045em;
    color: #fff;
    text-shadow: 0 10px 40px rgb(0 0 0 / 70%);
  }
  .rx .status {
    font-family: var(--rx-font);
    color: rgb(255 255 255 / 80%);
  }
  .rx .hint {
    font-family: var(--rx-mono);
    font-size: 12px;
  }
  .rx .bottom {
    inset: auto 16px 16px;
    padding: 12px 16px 10px;
    border-radius: 24px;
    background: rgb(10 10 14 / 55%);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 9%) inset,
      0 1px 0 rgb(255 255 255 / 6%) inset,
      0 30px 60px -24px rgb(0 0 0 / 90%);
    backdrop-filter: blur(24px) saturate(170%);
  }
  .rx .time {
    font-family: var(--rx-mono);
    font-size: 12px;
  }
  .rx .seek {
    --m3e-slider-active-track-color: var(--rx-accent-2);
    filter: drop-shadow(0 0 6px var(--rx-accent-glow));
  }
  .rx .up-next {
    --m3e-elevated-card-container-color: rgb(14 14 20 / 80%);
    --m3e-card-container-color: rgb(14 14 20 / 80%);
    border-radius: 20px;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 10%) inset,
      0 30px 60px -20px rgb(0 0 0 / 90%);
    backdrop-filter: blur(22px);
  }
  .rx .sheet {
    top: 12px;
    right: 12px;
    bottom: 12px;
    border-radius: 24px;
    background: rgb(12 12 17 / 78%);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 10%) inset,
      -20px 0 60px -10px rgb(0 0 0 / 70%);
    backdrop-filter: blur(26px) saturate(160%);
  }
  .rx .res {
    font-family: var(--rx-mono);
  }
</style>
