// The story: the cards a Wrapped plays, card by card. Each card is plain
// data (a layout plus words, numbers, pictures), so the story on screen
// (reimagined/wrapped/Card.svelte) and the share image (share.ts) are drawn
// from the same thing and every card can be exported.
//
// Weekly plays 4 cards, monthly 6, yearly and all time everything that has
// something to say (about 12). A quiet period gets one card.

import type { MusicStats, Period, Stats, WatchStats } from "./stats";

export type Layout = "number" | "hero" | "list" | "bars" | "persona" | "summary" | "quiet";

export interface Art {
  url: string | null;
  /** square: covers. poster: 2:3. wide: 16:9 backdrops. round: artists. */
  shape: "square" | "poster" | "wide" | "round";
  icon: string;
}

export interface Row {
  name: string;
  sub?: string;
  art?: Art;
  value?: string;
}

export interface Chip {
  icon: string;
  label: string;
  value: string;
}

export interface Card {
  id: string;
  layout: Layout;
  kicker: string;
  title: string;
  sub?: string;
  big?: { value: number; unit: string };
  hero?: Art & { name: string; sub?: string };
  rows?: Row[];
  bars?: { values: number[]; labels: string[]; peak: number; caption: string };
  chips?: Chip[];
  persona?: { name: string; line: string };
}

const NOUN: Record<Period, string> = { week: "week", month: "month", year: "year", all: "story so far" };
const mins = (secs: number) => Math.round(secs / 60);
const plural = (n: number, one: string, many = `${one}s`) => `${n.toLocaleString()} ${n === 1 ? one : many}`;
const hourName = (h: number | null) => (h === null ? "–" : new Date(2000, 0, 1, h).toLocaleTimeString(undefined, { hour: "numeric" }));
const dayName = (d: string) => new Date(`${d}T12:00:00`).toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" });
const kindName = (k: string) => (k === "movie" ? "Film" : k === "anime" ? "Anime" : k === "asian_drama" ? "Drama" : "Series");

function amount(secs: number): { value: number; unit: string } {
  const m = mins(secs);
  return m >= 6000 ? { value: Math.round(secs / 3600), unit: "hours" } : { value: m, unit: m === 1 ? "minute" : "minutes" };
}

/** What a stretch of time is "worth", for the line under the big number. */
function equivalent(stats: Stats): string {
  const h = stats.secs / 3600;
  if (stats.side === "music") {
    const songs = Math.max(1, Math.round(stats.secs / 210));
    return h >= 24 ? `That's ${(h / 24).toFixed(1)} days of non-stop sound, about ${songs.toLocaleString()} songs back to back.` : `About ${plural(songs, "song")} back to back.`;
  }
  const films = h / 2;
  return h >= 24 ? `That's ${(h / 24).toFixed(1)} days in front of the screen.` : films >= 1 ? `Enough for ${films >= 2 ? `${Math.floor(films)} feature films` : "a feature film"}, end to end.` : "A quiet start, but every minute counts.";
}

function chipsOf(stats: Stats): Chip[] {
  const r = stats.rhythm;
  const base: Chip[] = [
    { icon: "local_fire_department", label: "Streak", value: plural(r.streak, "day") },
    { icon: "schedule", label: "Favourite hour", value: hourName(r.busiestHour) },
  ];
  return stats.side === "music"
    ? [{ icon: "music_note", label: "Songs", value: stats.songs.toLocaleString() }, { icon: "artist", label: "Artists", value: stats.artists.toLocaleString() }, ...base]
    : [{ icon: "movie", label: "Titles", value: stats.titles.toLocaleString() }, { icon: "check_circle", label: "Finished", value: stats.finished.toLocaleString() }, ...base];
}

function summary(stats: Stats, rows: Row[]): Card {
  return {
    id: "summary",
    layout: "summary",
    kicker: stats.range.label,
    title: stats.side === "music" ? "Your Wrapped" : "That's a Wrap",
    big: amount(stats.secs),
    persona: stats.persona,
    rows: rows.slice(0, 5),
    chips: chipsOf(stats),
  };
}

function rhythm(stats: Stats, verb: string): Card | null {
  const r = stats.rhythm;
  if (r.busiestHour === null) return null;
  const peak = Math.max(...r.hours);
  return {
    id: "rhythm",
    layout: "bars",
    kicker: "Your rhythm",
    title: `You ${verb} most around ${hourName(r.busiestHour)}`,
    sub: r.busiestDay ? `Your biggest day was ${dayName(r.busiestDay.date)}, with ${plural(mins(r.busiestDay.secs), "minute")}.` : undefined,
    bars: {
      values: r.hours.map((v) => (peak > 0 ? v / peak : 0)),
      labels: ["12a", "", "", "3a", "", "", "6a", "", "", "9a", "", "", "12p", "", "", "3p", "", "", "6p", "", "", "9p", "", ""],
      peak: r.busiestHour,
      caption: `${plural(r.daysActive, "day")} active · longest streak ${plural(r.streak, "day")}`,
    },
  };
}

function musicCards(s: MusicStats): Card[] {
  const songRows: Row[] = s.topSongs.slice(0, 5).map((t) => ({
    name: t.item.title,
    sub: t.item.artists.map((a) => a.name).join(", "),
    art: { url: t.item.thumb, shape: "square", icon: "music_note" },
    value: plural(t.count, "play"),
  }));
  const artistRows: Row[] = s.topArtists.slice(0, 5).map((a) => ({
    name: a.item.name,
    sub: plural(mins(a.secs), "minute"),
    art: { url: a.item.thumb, shape: "round", icon: "artist" },
    value: plural(a.count, "play"),
  }));
  const a1 = s.topArtists[0];
  const t1 = s.topSongs[0];
  const cards: Record<string, Card | null> = {
    minutes: {
      id: "minutes",
      layout: "number",
      kicker: `Your ${NOUN[s.range.period]} in music`,
      title: "You pressed play, a lot",
      big: amount(s.secs),
      sub: equivalent(s),
    },
    artist: a1
      ? {
          id: "artist",
          layout: "hero",
          kicker: "Top artist",
          title: "Nobody had your ear like",
          hero: { url: a1.item.thumb, shape: "round", icon: "artist", name: a1.item.name, sub: `${plural(mins(a1.secs), "minute")} · ${plural(a1.count, "play")}` },
        }
      : null,
    artists: artistRows.length >= 3 ? { id: "artists", layout: "list", kicker: "Top artists", title: "The voices in your head", rows: artistRows } : null,
    song: t1
      ? {
          id: "song",
          layout: "hero",
          kicker: "Top song",
          title: "The one you couldn't skip",
          hero: { url: t1.item.thumb, shape: "square", icon: "music_note", name: t1.item.title, sub: `${t1.item.artists.map((a) => a.name).join(", ")} · ${plural(t1.count, "play")}` },
        }
      : null,
    songs: songRows.length >= 3 ? { id: "songs", layout: "list", kicker: "Top songs", title: "On heavy rotation", rows: songRows } : null,
    repeat:
      s.onRepeat && s.onRepeat.song.id !== t1?.item.id
        ? {
            id: "repeat",
            layout: "hero",
            kicker: "On repeat",
            title: `${plural(s.onRepeat.plays, "play")} in one day`,
            hero: { url: s.onRepeat.song.thumb, shape: "square", icon: "repeat", name: s.onRepeat.song.title, sub: `${s.onRepeat.song.artists[0]?.name ?? ""} · ${dayName(s.onRepeat.date)}` },
          }
        : null,
    rhythm: rhythm(s, "listen"),
    session:
      s.longestSession && s.longestSession.secs >= 30 * 60
        ? {
            id: "session",
            layout: "number",
            kicker: "Longest session",
            title: "One sitting, no breaks",
            big: amount(s.longestSession.secs),
            sub: `${plural(s.longestSession.count, "song")} in a row on ${dayName(new Date(s.longestSession.at).toISOString().slice(0, 10))}.`,
          }
        : null,
    finds:
      s.newArtists.length >= 2
        ? {
            id: "finds",
            layout: "list",
            kicker: "New finds",
            title: `${plural(s.newSongs, "song")} you'd never heard before`,
            rows: s.newArtists.slice(0, 5).map((a) => ({ name: a.item.name, sub: "New to you", art: { url: a.item.thumb, shape: "round", icon: "artist" }, value: plural(a.count, "play") })),
          }
        : null,
    persona: { id: "persona", layout: "persona", kicker: "Your listener type", title: "This was you", persona: s.persona },
  };
  const order: Record<Period, string[]> = {
    week: ["minutes", "artist", "song"],
    month: ["minutes", "artist", "songs", "rhythm", "persona"],
    year: ["minutes", "artist", "artists", "song", "songs", "repeat", "rhythm", "session", "finds", "persona"],
    all: ["minutes", "artist", "artists", "song", "songs", "repeat", "rhythm", "session", "persona"],
  };
  return [...order[s.range.period].map((k) => cards[k]).filter((c): c is Card => !!c), summary(s, songRows)];
}

function watchCards(s: WatchStats): Card[] {
  const titleRows: Row[] = s.topTitles.slice(0, 5).map((t) => ({
    name: t.item.name,
    sub: [t.item.year, kindName(t.item.kind)].filter(Boolean).join(" · "),
    art: { url: t.item.poster ?? null, shape: "poster", icon: "movie" },
    value: plural(Math.max(1, mins(t.secs)), "min"),
  }));
  const t1 = s.topTitles[0];
  const b = s.longestBinge;
  const total = s.kinds.movie + s.kinds.series + s.kinds.anime + s.kinds.other || 1;
  const extras: Chip[] = [
    { icon: "check_circle", label: "Finished", value: s.finished.toLocaleString() },
    { icon: "live_tv", label: "Episodes", value: s.episodes.toLocaleString() },
    ...(s.theatre ? [{ icon: "theaters", label: "In Theatre", value: s.theatre.toLocaleString() }] : []),
    ...(s.offline ? [{ icon: "download_done", label: "Offline", value: s.offline.toLocaleString() }] : []),
  ];
  const cards: Record<string, Card | null> = {
    minutes: {
      id: "minutes",
      layout: "number",
      kicker: `Your ${NOUN[s.range.period]} on screen`,
      title: "Lights down, screen on",
      big: amount(s.secs),
      sub: equivalent(s),
    },
    title: t1
      ? {
          id: "title",
          layout: "hero",
          kicker: "Most watched",
          title: "Your main event",
          hero: { url: t1.item.backdrop ?? t1.item.poster ?? null, shape: t1.item.backdrop ? "wide" : "poster", icon: "movie", name: t1.item.name, sub: `${kindName(t1.item.kind)} · ${plural(Math.max(1, mins(t1.secs)), "minute")}` },
        }
      : null,
    titles: titleRows.length >= 3 ? { id: "titles", layout: "list", kicker: "Top titles", title: "What kept you watching", rows: titleRows } : null,
    genres:
      s.topGenres.length >= 2
        ? {
            id: "genres",
            layout: "list",
            kicker: "Top genres",
            title: `${s.topGenres[0].item} was your mood`,
            rows: s.topGenres.map((g) => ({ name: g.item, value: `${Math.round((g.secs / Math.max(1, s.secs)) * 100)}%` })),
          }
        : null,
    binge:
      b && b.secs >= 60 * 60
        ? {
            id: "binge",
            layout: "hero",
            kicker: "Longest binge",
            title: `${amount(b.secs).value} ${amount(b.secs).unit} of ${b.title.name}`,
            hero: { url: b.title.backdrop ?? b.title.poster ?? null, shape: b.title.backdrop ? "wide" : "poster", icon: "movie", name: b.title.name, sub: b.episodes > 1 ? `${plural(b.episodes, "episode")} in one go` : "In one sitting" },
          }
        : null,
    mix: {
      id: "mix",
      layout: "list",
      kicker: "Your mix",
      title: s.kinds.movie >= s.kinds.series + s.kinds.anime ? "Mostly films" : s.kinds.anime > s.kinds.series ? "Anime led the way" : "Series all the way",
      rows: (
        [
          ["Films", s.kinds.movie],
          ["Series", s.kinds.series],
          ["Anime", s.kinds.anime],
        ] as [string, number][]
      )
        .filter(([, v]) => v > 0)
        .sort((a, z) => z[1] - a[1])
        .map(([name, v]) => ({ name, value: `${Math.round((v / total) * 100)}%`, sub: plural(mins(v), "minute") })),
      chips: extras,
    },
    rhythm: rhythm(s, "watch"),
    persona: { id: "persona", layout: "persona", kicker: "Your watcher type", title: "This was you", persona: s.persona },
  };
  const order: Record<Period, string[]> = {
    week: ["minutes", "title", "titles"],
    month: ["minutes", "title", "titles", "genres", "persona"],
    year: ["minutes", "title", "titles", "genres", "binge", "mix", "rhythm", "persona"],
    all: ["minutes", "title", "titles", "genres", "binge", "mix", "rhythm", "persona"],
  };
  return [...order[s.range.period].map((k) => cards[k]).filter((c): c is Card => !!c), summary(s, titleRows)];
}

export function buildStory(stats: Stats): Card[] {
  if (stats.quiet) {
    const what = stats.range.period === "all" ? "Nothing yet" : `This ${NOUN[stats.range.period]} was quiet`;
    return [
      {
        id: "quiet",
        layout: "quiet",
        kicker: stats.range.label,
        title: what,
        sub: stats.side === "music" ? "No music played. Your next Wrapped fills in as you listen." : "Nothing watched. Your next Wrap fills in as you watch.",
      },
    ];
  }
  return stats.side === "music" ? musicCards(stats) : watchCards(stats);
}
