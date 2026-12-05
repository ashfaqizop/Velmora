// The numbers behind Wrapped (music) and That's a Wrap (watching).
//
// Periods are local calendar ranges. Weekly shows last Monday-to-Sunday and
// appears on Monday; monthly shows last month and appears on the 1st; yearly
// appears in December and covers the whole year (it keeps filling in until
// New Year); all time is always there. Everything is worked out on this PC
// from the synced log (wrapped.rs), so it covers every PC on the account.

import * as api from "../api";
import { fromEvent, type Sitting, type SittingData } from "./watchlog";

export type Period = "week" | "month" | "year" | "all";
export type Side = "music" | "watch";

export interface Range {
  period: Period;
  /** ms, [from, to). */
  from: number;
  to: number;
  /** "week:2026-11-23", "month:2026-11", "year:2026", "all". */
  key: string;
  /** "Nov 23 – 29", "November 2026", "2026", "All time". */
  label: string;
  /** Still filling in (this year in December, all time). */
  live: boolean;
}

const DAY = 86_400_000;
/** Plays or sittings further apart than this belong to different sessions. */
const SESSION_GAP = 30 * 60_000;

const pad = (n: number) => String(n).padStart(2, "0");
const ymd = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const MONTHS = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];
const short = (d: Date) => d.toLocaleDateString(undefined, { month: "short", day: "numeric" });

function mondayOf(d: Date): Date {
  const m = new Date(d.getFullYear(), d.getMonth(), d.getDate());
  m.setDate(m.getDate() - ((m.getDay() + 6) % 7));
  return m;
}

/** The week starting on `monday`. */
export function weekRange(monday: Date): Range {
  const from = mondayOf(monday);
  const to = new Date(from);
  to.setDate(to.getDate() + 7);
  const last = new Date(to.getTime() - DAY);
  return { period: "week", from: from.getTime(), to: to.getTime(), key: `week:${ymd(from)}`, label: `${short(from)} – ${short(last)}`, live: false };
}

export function monthRange(year: number, month: number): Range {
  const from = new Date(year, month, 1);
  const to = new Date(year, month + 1, 1);
  return { period: "month", from: from.getTime(), to: to.getTime(), key: `month:${year}-${pad(month + 1)}`, label: `${MONTHS[month]} ${year}`, live: false };
}

export function yearRange(year: number, now = new Date()): Range {
  const from = new Date(year, 0, 1).getTime();
  const to = new Date(year + 1, 0, 1).getTime();
  return { period: "year", from, to, key: `year:${year}`, label: String(year), live: now.getTime() < to };
}

export function allRange(first: number | null, now = Date.now()): Range {
  return { period: "all", from: first ?? now, to: now + 1, key: "all", label: "All time", live: true };
}

/** The newest Wrapped of a period that has appeared by `now`. */
export function latest(period: Exclude<Period, "all">, now = new Date()): Range {
  if (period === "week") {
    const last = mondayOf(now);
    last.setDate(last.getDate() - 7);
    return weekRange(last);
  }
  if (period === "month") {
    const m = now.getMonth() === 0 ? 11 : now.getMonth() - 1;
    return monthRange(now.getMonth() === 0 ? now.getFullYear() - 1 : now.getFullYear(), m);
  }
  return yearRange(now.getMonth() === 11 ? now.getFullYear() : now.getFullYear() - 1, now);
}

/** The Wrapped of `period` that came out just before `r`. */
export function previous(r: Range): Range | null {
  const from = new Date(r.from);
  if (r.period === "week") return weekRange(new Date(from.getTime() - 7 * DAY));
  if (r.period === "month") return monthRange(from.getMonth() === 0 ? from.getFullYear() - 1 : from.getFullYear(), (from.getMonth() + 11) % 12);
  if (r.period === "year") return yearRange(from.getFullYear() - 1);
  return null;
}

// ── Shared shapes ──────────────────────────────────────────────────────────

export interface Ranked<T> {
  item: T;
  /** Seconds. */
  secs: number;
  count: number;
}

export interface Rhythm {
  /** Seconds per hour of the day (0–23). */
  hours: number[];
  /** Seconds per weekday, Monday first. */
  weekdays: number[];
  busiestHour: number | null;
  busiestDay: { date: string; secs: number } | null;
  daysActive: number;
  /** Longest run of days in a row with something played. */
  streak: number;
}

export interface Session {
  at: number;
  end: number;
  secs: number;
  count: number;
}

export interface Persona {
  id: string;
  name: string;
  line: string;
}

// ── Music ──────────────────────────────────────────────────────────────────

export interface Song {
  id: string;
  title: string;
  artists: { id: string | null; name: string }[];
  album: string | null;
  albumId: string | null;
  duration: number | null;
  explicit: boolean;
  thumb: string | null;
}

export interface Artist {
  id: string | null;
  name: string;
  /** Cover of their most played song in the period. */
  thumb: string | null;
}

export interface Album {
  id: string | null;
  name: string;
  artist: string;
  thumb: string | null;
}

export interface MusicStats {
  side: "music";
  range: Range;
  quiet: boolean;
  secs: number;
  plays: number;
  songs: number;
  artists: number;
  topSongs: Ranked<Song>[];
  topArtists: Ranked<Artist>[];
  topAlbums: Ranked<Album>[];
  /** Most plays of one song in one day. */
  onRepeat: { song: Song; plays: number; date: string } | null;
  longestSession: Session | null;
  /** Songs and artists heard for the first time in this period. */
  newSongs: number;
  newArtists: Ranked<Artist>[];
  rhythm: Rhythm;
  persona: Persona;
}

// ── Watching ───────────────────────────────────────────────────────────────

export interface Title {
  k: string;
  name: string;
  kind: Sitting["kind"];
  year?: number;
  poster?: string;
  backdrop?: string;
  genres?: string[];
}

export interface WatchStats {
  side: "watch";
  range: Range;
  quiet: boolean;
  secs: number;
  sittings: number;
  titles: number;
  episodes: number;
  movies: number;
  finished: number;
  theatre: number;
  offline: number;
  /** Seconds by kind. */
  kinds: { movie: number; series: number; anime: number; other: number };
  topTitles: Ranked<Title>[];
  topGenres: Ranked<string>[];
  /** The biggest stretch on one show without a long break. */
  longestBinge: (Session & { title: Title; episodes: number }) | null;
  rhythm: Rhythm;
  persona: Persona;
}

export type Stats = MusicStats | WatchStats;

// ── Helpers ────────────────────────────────────────────────────────────────

function rank<K, T>(rows: Iterable<[K, { item: T; secs: number; count: number }]>, n: number, by: "secs" | "count" = "secs"): Ranked<T>[] {
  return [...rows]
    .map(([, v]) => v)
    .sort((a, b) => b[by] - a[by] || b.secs - a.secs)
    .slice(0, n);
}

function tally<K, T>(map: Map<K, { item: T; secs: number; count: number }>, key: K, item: T, secs: number) {
  const cur = map.get(key);
  if (cur) {
    cur.secs += secs;
    cur.count += 1;
  } else map.set(key, { item, secs, count: 1 });
}

function rhythmOf(events: { at: number; secs: number }[]): Rhythm {
  const hours = new Array(24).fill(0);
  const weekdays = new Array(7).fill(0);
  const days = new Map<string, number>();
  for (const e of events) {
    const d = new Date(e.at);
    hours[d.getHours()] += e.secs;
    weekdays[(d.getDay() + 6) % 7] += e.secs;
    const k = ymd(d);
    days.set(k, (days.get(k) ?? 0) + e.secs);
  }
  let busiestDay: Rhythm["busiestDay"] = null;
  for (const [date, secs] of days) if (!busiestDay || secs > busiestDay.secs) busiestDay = { date, secs };
  const top = Math.max(...hours);
  // Longest run of consecutive days.
  const sorted = [...days.keys()].sort();
  let streak = 0;
  let run = 0;
  let prev = 0;
  for (const k of sorted) {
    const t = new Date(`${k}T12:00:00`).getTime();
    run = prev && Math.round((t - prev) / DAY) === 1 ? run + 1 : 1;
    streak = Math.max(streak, run);
    prev = t;
  }
  return { hours, weekdays, busiestHour: top > 0 ? hours.indexOf(top) : null, busiestDay, daysActive: days.size, streak };
}

/** Group time-ordered events into sessions split by long gaps. */
function sessions<E extends { at: number; end: number; secs: number }>(events: E[], same: (a: E, b: E) => boolean = () => true): (Session & { first: E })[] {
  const out: (Session & { first: E })[] = [];
  let cur: (Session & { first: E }) | null = null;
  let last: E | null = null;
  for (const e of events) {
    if (cur && last && e.at - last.end <= SESSION_GAP && same(last, e)) {
      cur.end = Math.max(cur.end, e.end);
      cur.secs += e.secs;
      cur.count += 1;
    } else {
      cur = { at: e.at, end: e.end, secs: e.secs, count: 1, first: e };
      out.push(cur);
    }
    last = e;
  }
  return out;
}

const share = (part: number, whole: number) => (whole > 0 ? part / whole : 0);
const nightShare = (r: Rhythm) => share([22, 23, 0, 1, 2, 3, 4].reduce((s, h) => s + r.hours[h], 0), r.hours.reduce((a, b) => a + b, 0));
const morningShare = (r: Rhythm) => share([5, 6, 7, 8, 9].reduce((s, h) => s + r.hours[h], 0), r.hours.reduce((a, b) => a + b, 0));
const weekendShare = (r: Rhythm) => share(r.weekdays[5] + r.weekdays[6], r.weekdays.reduce((a, b) => a + b, 0));

function pick(scores: [Persona, number][], fallback: Persona): Persona {
  const best = scores.sort((a, b) => b[1] - a[1])[0];
  return best && best[1] > 0 ? best[0] : fallback;
}

// ── Music stats ────────────────────────────────────────────────────────────

const asSong = (d: Record<string, unknown>): Song => ({
  id: String(d.id ?? ""),
  title: String(d.title ?? "Unknown"),
  artists: Array.isArray(d.artists) ? (d.artists as Song["artists"]).filter((a) => a && a.name) : [],
  album: (d.album as string) ?? null,
  albumId: (d.albumId as string) ?? null,
  duration: typeof d.duration === "number" ? d.duration : null,
  explicit: !!d.explicit,
  thumb: (d.thumb as string) ?? null,
});

export async function musicStats(range: Range): Promise<MusicStats> {
  const events = await api.wrappedEvents("music", range.from, range.to);
  // A year back is enough to tell what's new.
  const before = range.period === "all" ? [] : await api.wrappedEvents("music", range.from - 365 * DAY, range.from);
  return musicStatsOf(range, events, before);
}

export function musicStatsOf(range: Range, events: api.WrappedEvent[], before: api.WrappedEvent[]): MusicStats {
  const plays = events.map((e) => ({ at: e.at, end: e.end, secs: e.secs, song: asSong(e.data) })).filter((p) => p.song.id);
  const songs = new Map<string, { item: Song; secs: number; count: number }>();
  const artists = new Map<string, { item: Artist; secs: number; count: number }>();
  const albums = new Map<string, { item: Album; secs: number; count: number }>();
  const daily = new Map<string, { song: Song; plays: number; date: string }>();
  for (const p of plays) {
    tally(songs, p.song.id, p.song, p.secs);
    for (const a of p.song.artists.slice(0, 2)) tally(artists, a.id ?? a.name.toLowerCase(), { id: a.id, name: a.name, thumb: null }, p.secs);
    if (p.song.album) tally(albums, p.song.albumId ?? p.song.album, { id: p.song.albumId, name: p.song.album, artist: p.song.artists[0]?.name ?? "", thumb: p.song.thumb }, p.secs);
    const date = ymd(new Date(p.at));
    const k = `${date}|${p.song.id}`;
    const d = daily.get(k);
    if (d) d.plays += 1;
    else daily.set(k, { song: p.song, plays: 1, date });
  }
  // Each artist's picture is the cover of their most played song.
  const topSongs = rank(songs, 50);
  for (const [, a] of artists) a.item.thumb = topSongs.find((s) => s.item.artists.some((x) => (x.id ?? x.name.toLowerCase()) === (a.item.id ?? a.item.name.toLowerCase())))?.item.thumb ?? null;

  let onRepeat: MusicStats["onRepeat"] = null;
  for (const d of daily.values()) if (d.plays >= 3 && (!onRepeat || d.plays > onRepeat.plays)) onRepeat = d;

  const heardBefore = new Set(before.map((e) => String(e.data.id ?? "")));
  const artistsBefore = new Set(before.flatMap((e) => (Array.isArray(e.data.artists) ? (e.data.artists as Song["artists"]).map((a) => a.id ?? a.name?.toLowerCase()) : [])));
  const fresh = range.period !== "all";
  const newSongs = fresh ? [...songs.keys()].filter((id) => !heardBefore.has(id)).length : 0;
  const newArtists = fresh ? rank([...artists].filter(([k]) => !artistsBefore.has(k)), 5) : [];

  const secs = plays.reduce((s, p) => s + p.secs, 0);
  const rhythm = rhythmOf(plays);
  const longest = sessions(plays).sort((a, b) => b.secs - a.secs)[0];
  const top = rank(artists, 10);
  const loyal = share(top[0]?.secs ?? 0, secs);

  const persona = pick(
    [
      [{ id: "loyalist", name: "The Loyalist", line: `${top[0]?.item.name ?? "One artist"} had your ear more than anyone.` }, loyal > 0.3 ? loyal : 0],
      [{ id: "explorer", name: "The Explorer", line: "New artists kept turning up in your queue." }, fresh && artists.size >= 5 ? Math.min(1, share(newArtists.length * 3, artists.size)) : 0],
      [{ id: "owl", name: "The Night Owl", line: "Your music came alive after dark." }, nightShare(rhythm) > 0.35 ? nightShare(rhythm) : 0],
      [{ id: "early", name: "The Early Riser", line: "You started your days with a soundtrack." }, morningShare(rhythm) > 0.3 ? morningShare(rhythm) : 0],
      [{ id: "repeat", name: "The Repeater", line: "When you love a song, you really love it." }, onRepeat ? Math.min(1, onRepeat.plays / 10) : 0],
      [{ id: "marathon", name: "The Marathoner", line: "You don't do short listening sessions." }, longest && longest.secs > 3 * 3600 ? Math.min(1, longest.secs / (6 * 3600)) : 0],
    ],
    { id: "eclectic", name: "The Eclectic", line: "A bit of everything, all the time." },
  );

  return {
    side: "music",
    range,
    quiet: secs === 0,
    secs,
    plays: plays.length,
    songs: songs.size,
    artists: artists.size,
    topSongs: topSongs.slice(0, 10),
    topArtists: top,
    topAlbums: rank(albums, 5),
    onRepeat,
    longestSession: longest ? { at: longest.at, end: longest.end, secs: longest.secs, count: longest.count } : null,
    newSongs,
    newArtists,
    rhythm,
    persona,
  };
}

// ── Watch stats ────────────────────────────────────────────────────────────

const titleOf = (s: Sitting): Title => ({ k: s.k, name: s.name, kind: s.kind, year: s.year, poster: s.poster, backdrop: s.backdrop, genres: s.genres });

export async function watchStats(range: Range): Promise<WatchStats> {
  const events = await api.wrappedEvents<SittingData>("watch", range.from, range.to);
  return watchStatsOf(range, events.map(fromEvent));
}

export function watchStatsOf(range: Range, sittings: Sitting[]): WatchStats {
  const titles = new Map<string, { item: Title; secs: number; count: number }>();
  const genres = new Map<string, { item: string; secs: number; count: number }>();
  const episodes = new Set<string>();
  const kinds = { movie: 0, series: 0, anime: 0, other: 0 };
  let movies = 0;
  let finished = 0;
  let theatre = 0;
  let offline = 0;
  for (const s of sittings) {
    const prev = titles.get(s.k);
    tally(titles, s.k, prev?.item.poster || !s.poster ? (prev?.item ?? titleOf(s)) : titleOf(s), s.secs);
    for (const g of s.genres ?? []) tally(genres, g, g, s.secs);
    if (s.episode !== undefined) episodes.add(`${s.k}|${s.season ?? 0}|${s.episode}`);
    const bucket = s.kind === "movie" ? "movie" : s.kind === "anime" ? "anime" : s.kind === "series" || s.kind === "asian_drama" ? "series" : "other";
    kinds[bucket] += s.secs;
    if (s.done) finished += 1;
    if (s.theatre) theatre += 1;
    if (s.file) offline += 1;
  }
  for (const [, t] of titles) if (t.item.kind === "movie") movies += 1;

  const secs = sittings.reduce((n, s) => n + s.secs, 0);
  const rhythm = rhythmOf(sittings);
  const binges = sessions(sittings, (a, b) => a.k === b.k).sort((a, b) => b.secs - a.secs);
  const binge = binges[0];
  const bingeEpisodes = binge
    ? new Set(sittings.filter((s) => s.k === binge.first.k && s.at >= binge.at && s.end <= binge.end).map((s) => `${s.season}|${s.episode}`)).size
    : 0;

  const shows = kinds.series + kinds.anime;
  const persona = pick(
    [
      [{ id: "binger", name: "The Binge-Watcher", line: "One more episode was never just one more." }, binge && binge.secs > 3 * 3600 ? Math.min(1, binge.secs / (6 * 3600)) : 0],
      [{ id: "cinephile", name: "The Cinephile", line: "Films were your main event." }, share(kinds.movie, secs) > 0.6 ? share(kinds.movie, secs) : 0],
      [{ id: "otaku", name: "The Anime Devotee", line: "Your watchlist spoke Japanese." }, share(kinds.anime, secs) > 0.5 ? share(kinds.anime, secs) : 0],
      [{ id: "owl", name: "The Night Owl", line: "Your best viewing happened after midnight." }, nightShare(rhythm) > 0.35 ? nightShare(rhythm) : 0],
      [{ id: "finisher", name: "The Completionist", line: "You see things through to the credits." }, sittings.length >= 5 && share(finished, sittings.length) > 0.6 ? share(finished, sittings.length) : 0],
      [{ id: "weekender", name: "The Weekend Warrior", line: "Saturdays and Sundays were for the screen." }, weekendShare(rhythm) > 0.55 ? weekendShare(rhythm) : 0],
      [{ id: "regular", name: "The Regular", line: "A little every day keeps the backlog away." }, rhythm.streak >= 5 ? Math.min(1, rhythm.streak / 14) : 0],
    ],
    shows > kinds.movie
      ? { id: "serial", name: "The Series Fan", line: "You like a story that keeps going." }
      : { id: "allrounder", name: "The All-Rounder", line: "A bit of everything on your screen." },
  );

  return {
    side: "watch",
    range,
    quiet: secs === 0,
    secs,
    sittings: sittings.length,
    titles: titles.size,
    episodes: episodes.size,
    movies,
    finished,
    theatre,
    offline,
    kinds,
    topTitles: rank(titles, 10),
    topGenres: rank(genres, 5),
    longestBinge: binge ? { at: binge.at, end: binge.end, secs: binge.secs, count: binge.count, title: titleOf(binge.first), episodes: bingeEpisodes } : null,
    rhythm,
    persona,
  };
}

export async function statsFor(side: Side, range: Range): Promise<Stats> {
  return side === "music" ? musicStats(range) : watchStats(range);
}

/** The range for `period`, using the log's start for all time. */
export async function rangeOf(side: Side, period: Period): Promise<Range> {
  if (period === "all") return allRange(await api.wrappedFirst(side));
  return latest(period);
}
