// Browser preview: `npm run dev` opened in a normal browser, without Tauri.
//
// Dev builds only. It stands in for Tauri's internals so the interface can
// be looked at: window calls do nothing, events never fire, and every
// engine command fails as if offline. The sign-in gate and onboarding are
// skipped. Release builds never include it (import.meta.env.DEV is false).

type W = typeof window & {
  __TAURI_INTERNALS__?: unknown;
  __TAURI_EVENT_PLUGIN_INTERNALS__?: unknown;
};

const w = window as W;

export const PREVIEW = import.meta.env.DEV && !w.__TAURI_INTERNALS__;

if (PREVIEW) {
  let next = 1;
  const quiet: Record<string, unknown> = {
    "plugin:window|is_maximized": false,
    "plugin:window|is_fullscreen": false,
    "plugin:window|is_visible": true,
    "plugin:event|listen": 0,
    "plugin:event|unlisten": null,
    "plugin:event|emit": null,
    "plugin:updater|check": null,
    "plugin:deep-link|get_current": null,
    "plugin:notification|is_permission_granted": false,
    // Defaults, so Settings has something to show.
    get_preferences: {
      preferred_resolution: 1080,
      max_auto_resolution: 2160,
      preferred_codec: "h264",
      audio_languages: ["en"],
      subtitle_languages: ["en"],
      show_adult: false,
      include_torrents: true,
      include_french: false,
      provider_order: {},
      disabled_providers: [],
      verify_sources: true,
      max_concurrent_downloads: 2,
      seed_after_download: false,
      region: null,
      download_dir: null,
    },
    set_preferences: null,
  };
  w.__TAURI_INTERNALS__ = {
    metadata: { currentWindow: { label: "main" }, currentWebview: { windowLabel: "main", label: "main" } },
    plugins: {},
    transformCallback(cb: (v: unknown) => void, once = false) {
      const id = next++;
      const key = `_${id}`;
      Object.defineProperty(window, key, {
        value: (v: unknown) => {
          if (once) delete (window as unknown as Record<string, unknown>)[key];
          cb?.(v);
        },
        configurable: true,
        writable: false,
      });
      return id;
    },
    unregisterCallback(id: number) {
      delete (window as unknown as Record<string, unknown>)[`_${id}`];
    },
    convertFileSrc: (p: string) => p,
    async invoke(cmd: string, args?: Record<string, unknown>) {
      if (cmd in quiet) return quiet[cmd];
      if (cmd === "home") return previewHome();
      if (cmd.startsWith("music_")) return (await import("./preview-music")).previewMusic(cmd, args);
      if (/^(tv_|sports_|ani_key_status)/.test(cmd)) return (await import("./preview-live")).previewLive(cmd, args);
      if (cmd.startsWith("plugin:window|") || cmd.startsWith("plugin:webview|")) return null;
      throw new Error(`Browser preview: "${cmd}" needs the desktop app`);
    },
  };
  w.__TAURI_EVENT_PLUGIN_INTERNALS__ = { unregisterListener() {} };
  try {
    localStorage.setItem("velmora.onboarded", "1");
    // ?ui=reimagined or ?ui=material picks the interface for this browser.
    const pick = new URLSearchParams(location.search).get("ui");
    if (pick === "reimagined" || pick === "material") localStorage.setItem("velmora.ui", pick);
  } catch {
    // Fine.
  }
  console.info("Velmora browser preview: desktop features are switched off.");
}

/**
 * Home's rails for the preview, made from Theatre's real screenings (they
 * come from the Velmora server, which the browser can reach), so the pages
 * show real artwork. Ratings and overviews aren't in that data.
 */
async function previewHome() {
  const { theatre } = await import("./theatre.svelte");
  for (let i = 0; i < 40 && !theatre.current.length; i++) await new Promise((r) => setTimeout(r, 250));
  const seen = new Set<string>();
  const titles = theatre.current
    .filter((s) => (s.poster || s.backdrop) && !seen.has(s.k) && seen.add(s.k))
    .map((s) => ({
      origin: { provider: "tmdb", id: s.k.split(":").pop() ?? s.k },
      name: s.name,
      kind: "movie" as const,
      year: s.year ?? undefined,
      poster: s.poster ?? undefined,
      backdrop: s.backdrop ?? undefined,
      ids: {},
    }));
  if (!titles.length) throw new Error("Browser preview: no sample titles yet");
  const spin = (n: number) => [...titles.slice(n % titles.length), ...titles.slice(0, n % titles.length)];
  return [
    { id: "trending_movies", title: "Trending movies", items: spin(0) },
    { id: "trending_series", title: "Trending series", items: spin(3).map((t) => ({ ...t, kind: "series" as const })) },
    { id: "trending_anime", title: "Trending anime", items: spin(6).map((t) => ({ ...t, kind: "anime" as const })) },
    { id: "hdhub_latest", title: "Latest releases", items: spin(2) },
    { id: "kdrama", title: "K-drama", items: spin(5).map((t) => ({ ...t, kind: "asian_drama" as const })) },
  ];
}
