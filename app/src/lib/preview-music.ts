// Sample music for the browser preview (see preview.ts). Dev builds only.
//
// The artwork is Theatre's real posters, so the pages have pictures; the
// names are made up. Nothing here plays: streams need the desktop app.

import type { MusicItem, MusicKind, MusicShelf } from "./types";

const ARTISTS = ["Nova Vale", "The Lanterns", "Mira Sol", "Echo Park Kids", "Hollow Pines", "Kaito", "Saffron Lane", "Juno Reyes"];
const SONGS = [
  "Midnight Signal", "Glass Rivers", "Paper Satellites", "Neon Tide", "Slow Orbit", "Golden Static", "Far From Home",
  "Velvet Hours", "Low Light", "Afterglow", "Northern Lines", "Weightless", "Silver Bloom", "Open Water", "Tidal",
  "Runaway Sky", "Small Fires", "Lucid", "Long Way Round", "Cinema Heart",
];
const TINTS = ["#ff6b6b", "#ffb347", "#ffd93d", "#6bcb77", "#4d96ff", "#9b5de5", "#f15bb5", "#00bbf9", "#00f5d4", "#fee440", "#ef476f", "#118ab2"];
const MOODS = ["Chill", "Focus", "Workout", "Party", "Romance", "Sleep", "Feel good", "Commute", "Energy", "Sad", "Pop", "Hip-hop"];

let art: string[] = [];

async function load() {
  if (art.length) return;
  const { theatre } = await import("./theatre.svelte");
  for (let i = 0; i < 40 && !theatre.current.length; i++) await new Promise((r) => setTimeout(r, 250));
  art = [...new Set(theatre.current.flatMap((s) => [s.backdrop, s.poster]).filter((x): x is string => !!x))];
  if (!art.length) throw new Error("Browser preview: no sample artwork yet");
}

function item(kind: MusicKind, n: number, extra: Partial<MusicItem> = {}): MusicItem {
  const a = ARTISTS[n % ARTISTS.length];
  const title = kind === "artist" ? a : kind === "playlist" ? `${SONGS[n % SONGS.length]} mix` : SONGS[n % SONGS.length];
  return {
    kind,
    id: `${kind}-${n}`,
    title,
    subtitle: kind === "artist" ? `${(n % 9) + 1}.${n % 10}M monthly listeners` : kind === "album" ? `Album · ${a}` : kind === "playlist" ? "Playlist · Velmora" : a,
    thumbnails: [{ url: art[n % art.length], width: 500, height: 500 }],
    artists: kind === "artist" ? [] : [{ name: a, id: `artist-${n % ARTISTS.length}` }],
    album: kind === "song" ? `${SONGS[(n + 7) % SONGS.length]}` : null,
    albumId: kind === "song" ? `album-${(n + 7) % SONGS.length}` : null,
    duration: kind === "song" || kind === "video" ? 150 + ((n * 37) % 120) : null,
    explicit: n % 5 === 2,
    playCount: kind === "song" ? `${(n % 7) + 1}${n % 3}M plays` : null,
    setVideoId: null,
    playVideoId: null,
    params: null,
    tint: null,
    ...extra,
  };
}

const range = (from: number, n: number) => Array.from({ length: n }, (_, i) => from + i);
const songs = (from: number, n: number) => range(from, n).map((i) => item("song", i));
const shelf = (id: string, title: string, items: MusicItem[], display: MusicShelf["display"] = "card"): MusicShelf => ({
  id,
  title,
  items,
  display,
  more: null,
});
const moods = () => MOODS.map((m, i) => item("category", i, { title: m, id: `mood-${i}`, tint: TINTS[i], thumbnails: [], artists: [], subtitle: null }));

export const sampleSong = (n = 3) => item("song", n);
export const sampleQueue = () => songs(3, 12);

export async function previewMusic(cmd: string, args: Record<string, unknown> = {}): Promise<unknown> {
  if (cmd === "music_status") return { signedIn: new URLSearchParams(location.search).get("music") !== "out", expired: false, signingIn: false, account: { name: "Preview Listener", handle: null, photo: null } };
  if (cmd === "music_account") return { name: "Preview Listener", handle: null, photo: null };
  await load();
  switch (cmd) {
    case "music_home":
      if (args.next) return { title: null, shelves: [], next: null };
      return {
        title: null,
        next: null,
        shelves: [
          shelf("quick", "Quick picks", songs(0, 16), "list"),
          shelf("albums", "Albums for you", range(2, 10).map((i) => item("album", i))),
          shelf("artists", "Artists you might like", range(0, 8).map((i) => item("artist", i))),
          shelf("mixed", "Mixed for you", range(4, 8).map((i) => item("playlist", i))),
          shelf("videos", "Music videos", range(6, 8).map((i) => item("video", i))),
        ],
      };
    case "music_feed":
      if (args.next) return { title: null, shelves: [], next: null };
      if (args.browseId === "FEmusic_moods_and_genres") return { title: "Moods and genres", next: null, shelves: [shelf("moods", "Moods", moods(), "grid")] };
      return {
        title: null,
        next: null,
        shelves: [
          shelf("top", "Top songs", songs(1, 12), "list"),
          shelf("new", "New albums", range(3, 10).map((i) => item("album", i))),
          shelf("trending", "Trending", range(5, 8).map((i) => item("video", i))),
        ],
      };
    case "music_personal":
      return {
        recent: songs(5, 8),
        onRepeat: songs(9, 8),
        forgotten: [],
        mixes: range(0, 5).map((i) => ({ title: `Mix ${i + 1}`, subtitle: `${ARTISTS[i]}, ${ARTISTS[i + 2]} and more`, seed: item("song", i + 2) })),
      };
    case "music_search":
      return {
        query: String(args.query ?? ""),
        top: item("artist", 2),
        topAction: null,
        shelves: [shelf("songs", "Songs", songs(2, 8), "list"), shelf("albums", "Albums", range(1, 8).map((i) => item("album", i))), shelf("artists", "Artists", range(3, 6).map((i) => item("artist", i)))],
      };
    case "music_album": {
      const n = Number(String(args.id).split("-")[1]) || 2;
      const a = item("album", n);
      return { id: a.id, title: a.title, artists: a.artists, year: "2026", trackCount: 11, length: "41 minutes", description: "A late-night record about city lights and long drives home.", thumbnails: a.thumbnails, tracks: songs(n, 11).map((s) => ({ ...s, thumbnails: a.thumbnails })), playlistId: null };
    }
    case "music_artist": {
      const n = Number(String(args.id).split("-")[1]) || 2;
      const a = item("artist", n);
      return {
        id: a.id, name: a.title, description: "Making records in a small room with too many synths since 2014.", monthlyAudience: a.subtitle, subscribers: "2.4M", channelId: "c", subscribed: false, thumbnails: a.thumbnails, shuffle: null, radio: null,
        shelves: [shelf("top", "Top songs", songs(n, 10), "list"), shelf("albums", "Albums", range(n, 6).map((i) => item("album", i))), shelf("fans", "Fans might also like", range(n + 1, 6).map((i) => item("artist", i)))],
      };
    }
    case "music_playlist":
    case "music_liked": {
      const p = item("playlist", 4);
      return { id: cmd === "music_liked" ? "LM" : p.id, title: cmd === "music_liked" ? "Liked songs" : p.title, description: "Songs for the drive home.", subtitle: "Velmora · 2026", thumbnails: p.thumbnails, trackCount: 18, tracks: songs(0, 18), next: null, shuffle: null, editable: cmd === "music_liked" };
    }
    case "music_library":
      return args.kind === "artists" ? range(0, 8).map((i) => item("artist", i)) : args.kind === "albums" ? range(0, 10).map((i) => item("album", i)) : range(0, 8).map((i) => item("playlist", i));
    case "music_own_playlists":
      return range(0, 4).map((i) => item("playlist", i));
    case "music_searches":
      return ["nova vale", "midnight signal"];
    case "music_downloads":
      return [];
    case "music_lyrics":
      return {
        source: "Preview",
        synced: true,
        lines: [
          "City lights are blinking out one by one", "I keep the radio low so I can hear you", "Every road we took was leading here",
          "Midnight signal, calling me home", "Glass rivers running under the bridge", "We were paper satellites, burning slow",
          "Hold on, hold on", "The night is long but we are longer", "Midnight signal, calling me home", "",
          "Far from home and further still", "Your voice is the only map I need",
        ].map((text, i) => ({ time: i * 9 + 4, text })),
      };
  }
  throw new Error(`Browser preview: "${cmd}" needs the desktop app`);
}
