// Thin typed wrappers over the Tauri commands in src-tauri/src/commands.rs.
import { Channel, invoke } from "@tauri-apps/api/core";
import type {
  AniKeyStatus,
  AniModel,
  AppInfo,
  AudioMode,
  ConfigStatus,
  DownloadStatus,
  LicenseStatus,
  MusicAccount,
  MusicAlbum,
  MusicArtist,
  MusicFeed,
  MusicItem,
  MusicLibraryKind,
  MusicLyrics,
  MusicPlaylist,
  MusicRating,
  MusicSearchFilter,
  MusicSearchResults,
  MusicStatus,
  MusicStream,
  MusicTrackPage,
  OfflineSong,
  YtDlpStatus,
  LocalFile,
  OpenedStream,
  Preferences,
  ProviderRef,
  Rail,
  Facet,
  Narrowed,
  SearchBatch,
  SportsDay,
  SportsMatch,
  StreamHealth,
  TvChannel,
  TvPage,
  TvQuery,
  WatchOption,
  ProviderId,
  Source,
  SourcesReport,
  Target,
  TitleDetail,
  TitleSummary,
  TorrentProgress,
  RuntimeProgress,
} from "./types";

export const appInfo = () => invoke<AppInfo>("app_info");

export const refreshConfig = () => invoke<ConfigStatus>("refresh_config");

export const home = () => invoke<Rail[]>("home");

/** The engine omits empty lists, so fill them in before the UI sees the detail. */
export async function detail(origin: ProviderRef): Promise<TitleDetail> {
  const d = await invoke<Partial<TitleDetail> & Pick<TitleDetail, "summary">>("detail", { origin });
  return {
    ...d,
    genres: d.genres ?? [],
    cast: d.cast ?? [],
    directors: d.directors ?? [],
    screenshots: d.screenshots ?? [],
    seasons: (d.seasons ?? []).map((s) => ({ ...s, episodes: s.episodes ?? [] })),
    extra: {
      ...d.extra,
      languages: d.extra?.languages ?? [],
      countries: d.extra?.countries ?? [],
      studios: d.extra?.studios ?? [],
      cast: d.extra?.cast ?? [],
      crew: d.extra?.crew ?? [],
      keywords: d.extra?.keywords ?? [],
      recommendations: d.extra?.recommendations ?? [],
    },
  };
}

/** Calls `onBatch` once per provider as results arrive; resolves when all are in. */
export function searchStream(query: string, onBatch: (b: SearchBatch) => void): Promise<void> {
  const channel = new Channel<SearchBatch>();
  channel.onmessage = onBatch;
  return invoke("search_stream", { query, onBatch: channel });
}

/** The exact matches for a query among its results, and the full list ranked. */
export const searchNarrow = (query: string, items: TitleSummary[]) => invoke<Narrowed>("search_narrow", { query, items });

// ── Sports and live TV ──

export const sportsDay = (date?: string) => invoke<SportsDay>("sports_day", { date: date ?? null });
export const sportsLive = () => invoke<SportsMatch[]>("sports_live");
export const sportsUpcoming = (days: number) => invoke<SportsMatch[]>("sports_upcoming", { days });
export const sportsResults = (days: number) => invoke<SportsMatch[]>("sports_results", { days });
export const sportsLookup = (id: string) => invoke<SportsMatch>("sports_lookup", { id });
export const sportsWatch = (item: SportsMatch, country: string) => invoke<WatchOption[]>("sports_watch", { item, country });

export const tvChannels = (query: TvQuery) => invoke<TvPage>("tv_channels", { query });
export const tvChannel = (id: string) => invoke<TvChannel | null>("tv_channel", { id });
export const tvCountries = () => invoke<Facet[]>("tv_countries");
export const tvCategories = () => invoke<Facet[]>("tv_categories");
export const tvCheck = (id: string) => invoke<StreamHealth[]>("tv_check", { id });
export const tvSources = (id: string) => invoke<Source[]>("tv_sources", { id });

export const sources = (title: TitleSummary, target: Target, mode: AudioMode) =>
  invoke<SourcesReport>("sources", { title, target, mode });

export type SourcesEvent =
  | { kind: "plan"; providers: ProviderId[] }
  | { kind: "batch"; provider: ProviderId; sources: Source[]; error?: string; cached: boolean };

/** Sources, with each provider reported as it finishes. Resolves to the ranked report. */
export function sourcesWatch(title: TitleSummary, target: Target, mode: AudioMode, onEvent: (e: SourcesEvent) => void) {
  const channel = new Channel<SourcesEvent>();
  channel.onmessage = onEvent;
  return invoke<SourcesReport>("sources_watch", { title, target, mode, onEvent: channel });
}

/** A cached source didn't play: the next lookup goes to the sites again. */
export const forgetSources = (title: TitleSummary, target: Target, mode: AudioMode) =>
  invoke<void>("forget_sources", { title, target, mode });

/** Hand a source to the loopback stream server; returns the URL for mpv. */
export const openStream = (source: Source, episode: [number, number] | null) =>
  invoke<OpenedStream>("open_stream", { source, episode });

export const closeStream = (id: string) => invoke<void>("close_stream", { id });

export const torrentStatus = (id: string) => invoke<TorrentProgress | null>("torrent_status", { id });

/** True once the mpv and ffmpeg components are on disk. */
export const runtimeReady = () => invoke<boolean>("runtime_ready");

export function installRuntime(onProgress: (p: RuntimeProgress) => void): Promise<void> {
  const channel = new Channel<RuntimeProgress>();
  channel.onmessage = onProgress;
  return invoke("install_runtime", { onProgress: channel });
}

export const getPreferences = () => invoke<Preferences>("get_preferences");

export const setPreferences = (preferences: Preferences) => invoke<void>("set_preferences", { preferences });

export const downloadStart = (source: Source, title: string, episode: [number, number] | null) =>
  invoke<number>("download_start", { source, title, episode });

export const downloadsList = () => invoke<DownloadStatus[]>("downloads_list");
export const downloadPause = (id: number) => invoke<void>("download_pause", { id });
export const downloadResume = (id: number) => invoke<void>("download_resume", { id });
export const downloadCancel = (id: number) => invoke<void>("download_cancel", { id });
export const downloadsClear = () => invoke<void>("downloads_clear");
export const revealFile = (path: string) => invoke<void>("reveal_file", { path });
export const downloadsLibrary = () => invoke<LocalFile[]>("downloads_library");
export const downloadExisting = (title: string) => invoke<string[]>("download_existing", { title });
export const downloadFolder = () => invoke<string>("download_folder");
export const openDownloadFolder = () => invoke<void>("open_download_folder");
export const setDownloadDir = (path: string | null) => invoke<string>("set_download_dir", { path });
export const defaultDownloadFolder = () => invoke<string>("default_download_folder");
/** What the player loads for a downloaded file, plus subtitle files beside it. */
export const openLocal = (path: string) => invoke<{ url: string; subtitles: string[] }>("open_local", { path });
/** The built-in player's way to a remote stream: a loopback URL that adds the headers. */
export const webMediaUrl = (url: string, headers: [string, string][]) => invoke<string>("web_media_url", { url, headers });
/** The built-in player's way to a media file on this PC. */
export const webFileUrl = (path: string) => invoke<string>("web_file_url", { path });
/** Where mpv logs one way of starting. */
export const playerLogPath = (profile: string) => invoke<string>("player_log_path", { profile });
/** The end of that log, with its error lines. */
export const playerLog = (profile: string) => invoke<string>("player_log", { profile });

export interface WebProbe {
  duration: number | null;
  video: { codec: string; width: number; height: number; pixFmt: string } | null;
  audio: { index: number; codec: string; channels: string; lang: string | null; title: string | null; default: boolean }[];
  subs: { index: number; codec: string; lang: string | null; title: string | null; default: boolean; text: boolean }[];
}
export interface WebPlan {
  start: number;
  audio: number | null;
  copyVideo: boolean;
  copyAudio: boolean;
  maxHeight: number;
  burnSub: number | null;
  textSubs: number[];
  live: boolean;
}
/** What's in a stream or file, for the built-in video player. */
export const webVideoProbe = (input: string) => invoke<WebProbe>("web_video_probe", { input });
/** Start a built-in player session at `plan.start`. */
export const webVideoOpen = (input: string, plan: WebPlan) =>
  invoke<{ token: string; url: string; offset: number }>("web_video_open", { input, plan });
/** The WebVTT written so far for one of a session's subtitle tracks. */
export const webVideoSubs = (token: string, index: number) => invoke<string>("web_video_subs", { token, index });
/** A subtitle file (or one track of it) as WebVTT. */
export const webSubtitle = (input: string, index?: number) => invoke<string>("web_subtitle", { input, index: index ?? null });

export interface SyncStatus {
  anilistAvailable: boolean;
  anilistUser: string | null;
  traktAvailable: boolean;
  traktUser: string | null;
}

export const syncStatus = () => invoke<SyncStatus>("sync_status");
export const syncDisconnect = (service: "anilist" | "trakt") => invoke<void>("sync_disconnect", { service });
export const anilistLogin = () => invoke<void>("anilist_login");
export const traktLogin = () => invoke<void>("trakt_login");
export const syncWatched = (title: TitleSummary, target: Target) => invoke<string[]>("sync_watched", { title, target });

/** Open an https link (IMDb, TMDB, a title's homepage...) in the default browser. */
export const openExternal = (url: string) => invoke<void>("open_external", { url });

// ── Ani ──

export const aniKeyStatus = () => invoke<AniKeyStatus>("ani_key_status");
/** Checks the key with Gemini before saving it; `null` removes the saved key. */
export const aniSetKey = (key: string | null) => invoke<AniKeyStatus>("ani_set_key", { key });
export const aniModels = () => invoke<AniModel[]>("ani_models");

/** Stream one Gemini call; `onEvent` gets each raw response chunk. */
export function aniGenerate(id: string, model: string, body: unknown, onEvent: (chunk: unknown) => void): Promise<void> {
  const channel = new Channel<unknown>();
  channel.onmessage = onEvent;
  return invoke("ani_generate", { id, model, body, onEvent: channel });
}
export const aniStop = (id: string) => invoke<void>("ani_stop", { id });

export const tmdbRaw = (path: string, query: Record<string, string> = {}) => invoke<unknown>("tmdb_raw", { path, query });
export const tmdbList = (path: string, query: Record<string, string> = {}, field?: string, kind?: "movie" | "tv") =>
  invoke<TitleSummary[]>("tmdb_list", { path, query, field, kind });
/** Summaries for TMDB ids like "movie/603" or "tv/1396". */
export const tmdbTitles = (ids: string[]) => invoke<TitleSummary[]>("tmdb_titles", { ids });
// ── Anonymous usage statistics (src-tauri/src/analytics.rs) ──
/** Send one finished day of counts. True once it is dealt with and can be forgotten. */
export const analyticsReport = (batch: unknown) => invoke<boolean>("analytics_report", { batch });
export const theatreProbes = () => invoke<{ titles: { k: string; name: string; year: number | null }[] }>("theatre_probes");
export const theatreProbe = (k: string, found: boolean) => invoke<boolean>("theatre_probe", { k, found });
export const analyticsTrending = () => invoke<{ people: number; titles: { k: string; people: number }[] }>("analytics_trending");
export const anilistFind = (filters: Record<string, unknown>) => invoke<TitleSummary[]>("anilist_find", { filters });
export const anilistRaw = (query: string, variables: Record<string, unknown> = {}) =>
  invoke<unknown>("anilist_raw", { query, variables });

export const licenseStatus = () => invoke<LicenseStatus>("license_status");
/** Checks the key locally, then activates it on this PC. Rejects with a readable message. */
export const licenseActivate = (key: string) => invoke<LicenseStatus>("license_activate", { key });
/** Renews the activation if it's due; quiet when offline. */
export const licenseRefresh = () => invoke<LicenseStatus>("license_refresh");
export const licenseRemove = () => invoke<LicenseStatus>("license_remove");
export interface LicenseAccountResult {
  status: LicenseStatus;
  /** linked, already, restored, none or unlinked. */
  result: "linked" | "already" | "restored" | "none" | "unlinked";
}
/** Keep Max with the signed-in account. Rejects with a readable message. */
export const licenseAccount = (action: "link" | "restore" | "unlink", accessToken: string) =>
  invoke<LicenseAccountResult>("license_account", { action, accessToken });

// ── Velmora account (src-tauri/src/account.rs) ──

export interface AuthSession {
  access_token: string;
  refresh_token: string;
}
/** Opens the browser to sign in and waits. Resolves to the session, or null if cancelled. */
export const accountBegin = () => invoke<AuthSession | null>("account_begin");
/** Finishes the waiting sign-in with the short code the website shows. */
export const accountRedeem = (code: string) => invoke<AuthSession>("account_redeem", { code });
export const accountCancel = () => invoke<void>("account_cancel");
export const accountVaultRead = () => invoke<string | null>("account_vault_read");
export const accountVaultWrite = (text: string) => invoke<void>("account_vault_write", { text });
export const accountVaultClear = () => invoke<void>("account_vault_clear");

/** The ad rules from the site, or null when it can't be reached. */
export const adsConfig = () => invoke<unknown>("ads_config");
export const adsReport = (counts: Record<string, number>) => invoke<void>("ads_report", { counts });

// ── Music ──────────────────────────────────────────────────────────────

export const musicStatus = () => invoke<MusicStatus>("music_status");
export const musicAccount = () => invoke<MusicAccount>("music_account");
/** Opens Google's sign-in window; the outcome arrives as a `music-status` event. */
export const musicSignIn = () => invoke<void>("music_sign_in");
export const musicSignOut = () => invoke<void>("music_sign_out");
export const musicHome = (next?: string | null) => invoke<MusicFeed>("music_home", { next: next ?? null });
export const musicFeed = (browseId: string, params?: string | null, next?: string | null) =>
  invoke<MusicFeed>("music_feed", { browseId, params: params ?? null, next: next ?? null });
export const musicSearch = (query: string, filter: MusicSearchFilter = "all") =>
  invoke<MusicSearchResults>("music_search", { query, filter });
export const musicAlbum = (id: string) => invoke<MusicAlbum>("music_album", { id });
export const musicArtist = (id: string) => invoke<MusicArtist>("music_artist", { id });
export const musicPlaylist = (id: string) => invoke<MusicPlaylist>("music_playlist", { id });
export const musicPlaylistMore = (token: string) => invoke<MusicTrackPage>("music_playlist_more", { token });
export const musicQueue = (videoId?: string | null, playlistId?: string | null, params?: string | null) =>
  invoke<MusicTrackPage>("music_queue", { videoId: videoId ?? null, playlistId: playlistId ?? null, params: params ?? null });
export const musicRadio = (videoId: string) => invoke<MusicTrackPage>("music_radio", { videoId });
export const musicQueueMore = (token: string) => invoke<MusicTrackPage>("music_queue_more", { token });
export const musicLyrics = (videoId: string, title: string, artist: string, duration?: number | null) =>
  invoke<MusicLyrics | null>("music_lyrics", { videoId, title, artist, duration: duration ?? null });
// The offline cache's index (musiccache.rs): Downloads > Cached.
export interface CachedSong {
  item: MusicItem;
  path: string;
  size: number;
  /** A small cover as a data URL; it shows offline. */
  cover: string | null;
  lyrics: boolean;
  /** Seconds since the epoch. */
  added: number;
}
export const musicCacheIndex = (item: MusicItem, lyrics: MusicLyrics | null) => invoke<void>("music_cache_index", { item, lyrics });
export const musicCacheList = () => invoke<CachedSong[]>("music_cache_list");
export const musicCacheLyrics = (videoId: string) => invoke<MusicLyrics | null>("music_cache_lyrics", { videoId });
export const musicCacheRemove = (videoId: string) => invoke<void>("music_cache_remove", { videoId });
/** Copy a cached song into the Music downloads for good; returns its path. */
export const musicCacheKeep = (videoId: string) => invoke<string>("music_cache_keep", { videoId });
export const musicLiked = (limit?: number) => invoke<MusicPlaylist>("music_liked", { limit: limit ?? null });
export const musicLibrary = (kind: MusicLibraryKind) => invoke<MusicItem[]>("music_library", { kind });
export const musicOwnPlaylists = () => invoke<MusicItem[]>("music_own_playlists");
export const musicRate = (videoId: string, rating: MusicRating) => invoke<void>("music_rate", { videoId, rating });
export const musicPlaylistAdd = (playlistId: string, videoIds: string[]) =>
  invoke<void>("music_playlist_add", { playlistId, videoIds });
export const musicPlaylistRemove = (playlistId: string, videoId: string, setVideoId: string) =>
  invoke<void>("music_playlist_remove", { playlistId, videoId, setVideoId });
export const musicPlaylistCreate = (title: string, videoIds: string[]) =>
  invoke<string>("music_playlist_create", { title, videoIds });
export const musicSubscribe = (channelId: string, on: boolean) => invoke<void>("music_subscribe", { channelId, on });
/** Stream URLs, resolved by yt-dlp without the user's cookies. */
export const musicStream = (videoId: string, video = false, maxHeight?: number, quality?: "low" | "normal" | "high") =>
  invoke<MusicStream>("music_stream", { videoId, video, maxHeight: maxHeight ?? null, quality: quality ?? null });
/** YouTube's loudness for a song (dB against its playback level), or null. */
export const musicLoudness = (videoId: string) => invoke<number | null>("music_loudness", { videoId });
export const musicYtdlpStatus = () => invoke<YtDlpStatus>("music_ytdlp_status");
export const musicYtdlpUpdate = () => invoke<YtDlpStatus>("music_ytdlp_update");
/** Download a song as a Velmora-only file in the Music folder. */
export const musicDownload = (item: MusicItem) => invoke<number>("music_download", { item });
export const musicDownloads = () => invoke<OfflineSong[]>("music_downloads");
export const musicDownloadDelete = (path: string) => invoke<void>("music_download_delete", { path });

// Music's local database (musicdb.rs): saved pages, searches, plays, the queue.
export const musicCacheGet = <T>(key: string) => invoke<T | null>("music_cache_get", { key });
export const musicCachePut = (key: string, value: unknown) => invoke<void>("music_cache_put", { key, value });
export const musicSearches = () => invoke<string[]>("music_searches");
export const musicSearchAdd = (query: string) => invoke<void>("music_search_add", { query });
/** Remove one search, or every search with `null`. */
export const musicSearchRemove = (query: string | null) => invoke<void>("music_search_remove", { query });
export const musicPlayLog = (item: MusicItem, seconds: number) => invoke<void>("music_play_log", { item, seconds });
export const musicQueueSave = (value: unknown) => invoke<void>("music_queue_save", { value });
export const musicQueueLoad = <T>() => invoke<T | null>("music_queue_load");
export interface MusicStorage {
  fileBytes: number;
  cachePages: number;
  cacheBytes: number;
  searches: number;
  plays: number;
}
export const musicStorage = () => invoke<MusicStorage>("music_storage");
export const musicStorageClear = (what: "cache" | "history") => invoke<void>("music_storage_clear", { what });
// Music downloads as MP3, M4A or Opus files (musicdl.rs).
export type ExportFormat = "mp3" | "m4a" | "opus";
export interface ExportJob {
  videoId: string;
  title: string;
  artist: string;
  format: ExportFormat;
  stage: "waiting" | "downloading" | "converting" | "done" | "failed";
  progress: number;
  error: string | null;
}
export const musicExport = (items: MusicItem[], format: ExportFormat, album?: string | null, tracks?: number[] | null) =>
  invoke<number>("music_export", { items, format, album: album ?? null, tracks: tracks ?? null });
export const musicExports = () => invoke<ExportJob[]>("music_exports");
export const musicExportsClear = () => invoke<void>("music_exports_clear");

// Rows from this PC's play history (musicdb.rs).
export interface MusicPersonal {
  recent: MusicItem[];
  onRepeat: MusicItem[];
  forgotten: MusicItem[];
  mixes: { title: string; subtitle: string; seed: MusicItem }[];
}
export const musicPersonal = () => invoke<MusicPersonal>("music_personal");

// Windows media controls (media.rs).
export interface NowPlayingInfo {
  title: string;
  artist: string;
  album: string;
  cover: string;
  duration: number;
  position: number;
  paused: boolean;
}
export const mediaUpdate = (now: NowPlayingInfo) => invoke<void>("media_update", { now });
export const mediaClear = () => invoke<void>("media_clear");

// Songs saved ahead of time (musiccache.rs).
export const musicCached = (videoId: string) => invoke<string | null>("music_cached", { videoId });
export const musicPrecache = (videoId: string, quality: "low" | "normal" | "high", capMb: number) =>
  invoke<string | null>("music_precache", { videoId, quality, capMb });
export const musicPrecacheSize = () => invoke<{ songs: number; bytes: number }>("music_precache_size");
export const musicPrecacheClear = () => invoke<void>("music_precache_clear");

// Wrapped's log (wrapped.rs): watch sittings and song plays, synced to the account.
export type WrappedKind = "watch" | "music";
export interface WrappedEvent<D = Record<string, unknown>> {
  id: string;
  kind: WrappedKind;
  /** Start and end, ms since the epoch. */
  at: number;
  end: number;
  /** Seconds actually watched or heard. */
  secs: number;
  data: D;
}
export const wrappedLog = (events: WrappedEvent[]) => invoke<void>("wrapped_log", { events });
export const wrappedMerge = (events: WrappedEvent[]) => invoke<void>("wrapped_merge", { events });
/** Every event of `kind` that ended in [from, to). */
export const wrappedEvents = <D = Record<string, unknown>>(kind: WrappedKind, from: number, to: number) =>
  invoke<WrappedEvent<D>[]>("wrapped_events", { kind, from, to });
export const wrappedFirst = (kind: WrappedKind) => invoke<number | null>("wrapped_first", { kind });
export const wrappedDirty = (limit: number) => invoke<(WrappedEvent & { rev: number })[]>("wrapped_dirty", { limit });
export const wrappedSettle = (sent: [string, number][]) => invoke<void>("wrapped_settle", { sent });
/** Drop events of `kind` (or both) that ended before `before` (or all of them). */
export const wrappedClear = (kind: WrappedKind | null, before: number | null) => invoke<void>("wrapped_clear", { kind, before });
export const wrappedMetaGet = (key: string) => invoke<string | null>("wrapped_meta_get", { key });
export const wrappedMetaSet = (key: string, value: string) => invoke<void>("wrapped_meta_set", { key, value });
export const wrappedStoryPut = (id: string, data: unknown) => invoke<void>("wrapped_story_put", { id, data });
export const wrappedStoryGet = <T>(id: string) => invoke<T | null>("wrapped_story_get", { id });
export const wrappedStoryList = () => invoke<{ id: string; created: number }[]>("wrapped_story_list");

// Saved title pages for downloads (downloadmeta.rs), keyed by the download's label.
export interface SavedTitle {
  label: string;
  title: TitleSummary | null;
  detail: TitleDetail | null;
  target: Target | null;
  /** Data URLs, so they show offline. */
  poster: string | null;
  backdrop: string | null;
  missing: boolean;
}
export const downloadMetaSave = (label: string, title: TitleSummary, detail: TitleDetail | null, target: Target | null) =>
  invoke<void>("download_meta_save", { label, title, detail, target });
export const downloadMetaMissing = (label: string) => invoke<void>("download_meta_missing", { label });
export const downloadMetaAll = () => invoke<SavedTitle[]>("download_meta_all");
export const downloadMetaForget = (label: string) => invoke<void>("download_meta_forget", { label });
