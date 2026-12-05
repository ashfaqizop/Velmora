// Dev only: draws sample Wrapped share cards (every preset) from made-up
// listening and watching, through the real stats, story and export code.
// Open /dev/wrapped-samples.html on the Vite dev server; the cards appear on
// the page and in `window.samples` (name + JPEG data URL), which
// docs/wrapped-samples is made from. Cover art is generated, not real.

import "@fontsource-variable/bricolage-grotesque/wght.css";
import "@fontsource/instrument-serif/400.css";
import "@fontsource/instrument-serif/400-italic.css";
import "@fontsource-variable/geist/wght.css";
import "@fontsource-variable/geist-mono/wght.css";
import "../src/reimagined/tokens.css";
import { musicStatsOf, watchStatsOf, yearRange, type Stats } from "../src/lib/wrapped/stats";
import { buildStory } from "../src/lib/wrapped/story";
import { PRESETS } from "../src/lib/wrapped/presets";
import { renderShare, type Size } from "../src/lib/wrapped/share";
import type { WrappedEvent } from "../src/lib/api";
import type { Sitting } from "../src/lib/wrapped/watchlog";

// ── Made-up art ────────────────────────────────────────────────────────────

let seed = 7;
const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);

function art(label: string, hue: number, w = 600, h = 600): string {
  const c = document.createElement("canvas");
  c.width = w;
  c.height = h;
  const x = c.getContext("2d")!;
  const g = x.createLinearGradient(0, 0, w, h);
  g.addColorStop(0, `hsl(${hue} 70% 22%)`);
  g.addColorStop(1, `hsl(${(hue + 60) % 360} 80% 58%)`);
  x.fillStyle = g;
  x.fillRect(0, 0, w, h);
  for (let i = 0; i < 6; i++) {
    x.beginPath();
    x.arc(rnd() * w, rnd() * h, (0.1 + rnd() * 0.35) * Math.min(w, h), 0, Math.PI * 2);
    x.fillStyle = `hsl(${(hue + rnd() * 120) % 360} 85% ${40 + rnd() * 35}% / ${0.25 + rnd() * 0.4})`;
    x.fill();
  }
  x.fillStyle = "rgb(255 255 255 / 92%)";
  x.font = `800 ${Math.round(Math.min(w, h) * 0.13)}px "Bricolage Grotesque Variable"`;
  x.textAlign = "center";
  x.fillText(label.toUpperCase(), w / 2, h * 0.88);
  return c.toDataURL("image/jpeg", 0.9);
}

// ── Made-up year ───────────────────────────────────────────────────────────

const range = yearRange(2026, new Date(2026, 11, 20));
const DAY = 86_400_000;

const ARTISTS = ["Nova Lane", "The Paper Kites Club", "Mira Sol", "Hollow Coast", "Juniper", "Static Bloom", "Ada Quay"];
const SONGS = [
  ["Glasshouse", 0],
  ["Night Swim", 1],
  ["Golden Hour Again", 2],
  ["Tidewater", 3],
  ["Paper Planes Over Lisbon", 0],
  ["Afterglow", 4],
  ["Slow Motion", 5],
  ["Static", 5],
  ["Low Tide", 3],
  ["Neon Fields", 6],
  ["Overthinking", 2],
  ["Wildflower", 4],
] as const;
let covers: string[] = [];

function musicEvents(): WrappedEvent[] {
  const out: WrappedEvent[] = [];
  for (let d = 0; d < 340; d++) {
    if (rnd() < 0.18) continue;
    const plays = 4 + Math.floor(rnd() * 22);
    let t = range.from + d * DAY + (17 + rnd() * 6) * 3_600_000;
    for (let p = 0; p < plays; p++) {
      // Earlier songs come up more often.
      const i = Math.min(SONGS.length - 1, Math.floor(Math.pow(rnd(), 1.8) * SONGS.length));
      const [title, a] = SONGS[i];
      const secs = 150 + Math.floor(rnd() * 90);
      out.push({
        id: `m${d}-${p}`,
        kind: "music",
        at: t,
        end: t + secs * 1000,
        secs,
        data: { id: `s${i}`, title, artists: [{ id: `a${a}`, name: ARTISTS[a] }], album: `${title} (Deluxe)`, albumId: `al${i}`, thumb: covers[i] },
      });
      t += (secs + 8) * 1000;
    }
  }
  return out;
}

const TITLES = [
  { name: "The Long Quiet", kind: "series", genres: ["Drama", "Mystery"], hue: 210 },
  { name: "Orbital", kind: "movie", genres: ["Science Fiction", "Adventure"], hue: 260 },
  { name: "Kitchen Wars", kind: "series", genres: ["Comedy"], hue: 20 },
  { name: "Blade of the Ninth Moon", kind: "anime", genres: ["Animation", "Action"], hue: 330 },
  { name: "Harbour Lights", kind: "movie", genres: ["Romance", "Drama"], hue: 180 },
  { name: "Signal Lost", kind: "movie", genres: ["Thriller"], hue: 120 },
] as const;
let posters: string[] = [];
let backdrops: string[] = [];

function sittings(): Sitting[] {
  const out: Sitting[] = [];
  for (let d = 0; d < 340; d++) {
    if (rnd() < 0.35) continue;
    const i = Math.min(TITLES.length - 1, Math.floor(Math.pow(rnd(), 1.5) * TITLES.length));
    const t = TITLES[i];
    const n = t.kind === "movie" ? 1 : 1 + Math.floor(rnd() * 4);
    let at = range.from + d * DAY + (19 + rnd() * 3) * 3_600_000;
    for (let e = 0; e < n; e++) {
      const secs = t.kind === "movie" ? 6000 + Math.floor(rnd() * 1800) : 1400 + Math.floor(rnd() * 1300);
      out.push({
        k: `tmdb:${i}`,
        name: t.name,
        kind: t.kind,
        year: 2026,
        poster: posters[i],
        backdrop: backdrops[i],
        genres: [...t.genres],
        season: t.kind === "movie" ? undefined : 1,
        episode: t.kind === "movie" ? undefined : (d % 10) + e + 1,
        theatre: t.kind === "movie" && rnd() < 0.2 ? true : undefined,
        file: rnd() < 0.1 ? true : undefined,
        done: rnd() < 0.7 ? true : undefined,
        at,
        end: at + secs * 1000,
        secs,
      });
      at += (secs + 120) * 1000;
    }
  }
  return out;
}

// ── Draw ───────────────────────────────────────────────────────────────────

declare global {
  interface Window {
    samples?: { name: string; url: string }[];
    samplesDone?: boolean;
    samplesError?: string;
  }
}

async function toJpeg(blob: Blob): Promise<string> {
  const img = await createImageBitmap(blob);
  const c = document.createElement("canvas");
  c.width = img.width;
  c.height = img.height;
  c.getContext("2d")!.drawImage(img, 0, 0);
  return c.toDataURL("image/jpeg", 0.86);
}

async function run() {
  await document.fonts.load('800 40px "Bricolage Grotesque Variable"');
  // Art after the font, so its lettering uses it.
  covers = SONGS.map(([t], i) => art(t.split(" ")[0], (i * 47) % 360));
  posters = TITLES.map((t) => art(t.name.split(" ").slice(-1)[0], t.hue, 500, 750));
  backdrops = TITLES.map((t) => art(t.name.split(" ")[0], (t.hue + 30) % 360, 1280, 720));
  const music: Stats = musicStatsOf(range, musicEvents(), []);
  const watch: Stats = watchStatsOf(range, sittings());
  const stories = { music: buildStory(music), watch: buildStory(watch) };
  const me = { avatar: "animal:panda", name: "Ashfaq", username: "ashfaqizop" };
  const label = range.label;

  // Every preset: its summary, and one other card so each layout shows up.
  const extras: ["music" | "watch", string][] = [
    ["music", "minutes"],
    ["music", "artist"],
    ["watch", "titles"],
    ["music", "rhythm"],
    ["watch", "persona"],
    ["watch", "title"],
    ["music", "songs"],
    ["watch", "mix"],
    ["music", "persona"],
  ];
  const jobs: { name: string; side: "music" | "watch"; id: string; preset: number; size: Size }[] = [];
  PRESETS.forEach((p, i) => {
    const side = i % 2 ? "watch" : "music";
    jobs.push({ name: `${p.id}-summary-${side}`, side, id: "summary", preset: i, size: "portrait" });
    jobs.push({ name: `${p.id}-${extras[i][1]}-${extras[i][0]}`, side: extras[i][0], id: extras[i][1], preset: i, size: "portrait" });
  });
  // The other two sizes, in three looks.
  for (const [i, side] of [
    [0, "music"],
    [3, "watch"],
    [6, "music"],
  ] as const) {
    jobs.push({ name: `${PRESETS[i].id}-summary-${side}-landscape`, side, id: "summary", preset: i, size: "landscape" });
    jobs.push({ name: `${PRESETS[i].id}-summary-${side}-square`, side, id: "summary", preset: i, size: "square" });
  }

  window.samples = [];
  for (const j of jobs) {
    const cards = stories[j.side];
    const index = Math.max(0, cards.findIndex((c) => c.id === j.id));
    const blob = await renderShare({
      card: cards[index],
      index,
      preset: PRESETS[j.preset],
      size: j.size,
      me,
      brand: j.side === "music" ? "Wrapped" : "That's a Wrap",
      label,
    });
    const url = await toJpeg(blob);
    window.samples.push({ name: j.name, url });
    const img = document.createElement("img");
    img.src = url;
    img.title = j.name;
    document.body.append(img);
  }
  window.samplesDone = true;
}

run().catch((e) => {
  window.samplesError = String(e?.stack || e);
  console.error(e);
});
