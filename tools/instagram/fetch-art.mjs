// Downloads the real artwork the posters use into assets/art/ (kept out of git:
// the art belongs to its owners, and the repo is public).
//   Movie and show posters and backdrops: TMDB. Needs TMDB_READ_TOKEN in the
//   environment, or in video-work/.env.
//   Album covers: Apple's iTunes Search API, no key.
// Usage: node fetch-art.mjs
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const dir = path.join(here, "assets", "art");
fs.mkdirSync(dir, { recursive: true });

function token() {
  if (process.env.TMDB_READ_TOKEN) return process.env.TMDB_READ_TOKEN;
  const env = path.join(here, "..", "..", "video-work", ".env");
  const line = fs.existsSync(env) && fs.readFileSync(env, "utf8").split(/\r?\n/).find((l) => l.startsWith("TMDB_READ_TOKEN="));
  if (!line) throw new Error("Set TMDB_READ_TOKEN");
  return line.slice("TMDB_READ_TOKEN=".length).trim().replace(/^"|"$/g, "");
}

// name -> [search kind, query, year]
const TITLES = {
  dune: ["movie", "Dune: Part Two", 2024],
  oppenheimer: ["movie", "Oppenheimer", 2023],
  batman: ["movie", "The Batman", 2022],
  spiderverse: ["movie", "Spider-Man: Across the Spider-Verse", 2023],
  interstellar: ["movie", "Interstellar", 2014],
  furiosa: ["movie", "Furiosa: A Mad Max Saga", 2024],
  frieren: ["tv", "Frieren: Beyond Journey's End", 2023],
  sololeveling: ["tv", "Solo Leveling", 2024],
};

// name -> iTunes album search
const ALBUMS = {
  afterhours: "After Hours The Weeknd",
  hmhas: "HIT ME HARD AND SOFT Billie Eilish",
  sos: "SOS SZA",
  gnx: "GNX Kendrick Lamar",
  shortnsweet: "Short n' Sweet Sabrina Carpenter",
  manning: "Man's Best Friend Sabrina Carpenter",
};

async function save(url, file) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(`${r.status} ${url}`);
  fs.writeFileSync(path.join(dir, file), Buffer.from(await r.arrayBuffer()));
  console.log("saved", file);
}

const auth = { headers: { Authorization: `Bearer ${token()}` } };
for (const [name, [kind, q, year]] of Object.entries(TITLES)) {
  const yk = kind === "movie" ? "year" : "first_air_date_year";
  const r = await fetch(`https://api.themoviedb.org/3/search/${kind}?query=${encodeURIComponent(q)}&${yk}=${year}`, auth);
  const hit = (await r.json()).results?.[0];
  if (!hit) {
    console.warn("no TMDB match for", q);
    continue;
  }
  if (hit.poster_path) await save(`https://image.tmdb.org/t/p/w780${hit.poster_path}`, `${name}-poster.jpg`);
  if (hit.backdrop_path) await save(`https://image.tmdb.org/t/p/w1280${hit.backdrop_path}`, `${name}-backdrop.jpg`);
}

for (const [name, q] of Object.entries(ALBUMS)) {
  const r = await fetch(`https://itunes.apple.com/search?term=${encodeURIComponent(q)}&entity=album&limit=1&country=us`);
  const hit = (await r.json()).results?.[0];
  if (!hit) {
    console.warn("no iTunes match for", q);
    continue;
  }
  await save(hit.artworkUrl100.replace("100x100bb", "1000x1000bb"), `${name}-cover.jpg`);
}
