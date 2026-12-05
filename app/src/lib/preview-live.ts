// Sample Live TV, Sports and Ani for the browser preview (see preview.ts).
// Dev builds only. Made-up channels, clubs and scores.

import type { Facet, SportsMatch, TvChannel } from "./types";

const CATS = ["sports", "news", "movies", "music", "kids", "documentary", "entertainment"];
const COUNTRIES: Facet[] = [
  { id: "US", name: "United States", count: 412 },
  { id: "GB", name: "United Kingdom", count: 188 },
  { id: "IN", name: "India", count: 240 },
  { id: "PK", name: "Pakistan", count: 64 },
  { id: "FR", name: "France", count: 131 },
];
const CHANNELS = [
  "Northwind News", "Lumen Sports", "Cinema One", "Pulse Music", "Tiny Planet Kids", "Deep Earth", "Studio Nine", "Metro 24",
  "Arena HD", "Classic Reels", "Beat Radio TV", "Wild Frontier", "Comedy Lane", "Global Brief", "Racing Line", "Indie Screen",
  "Sunrise TV", "Coastline", "Odyssey Docs", "Prime Kick", "Nightowl", "Velvet Jazz", "Kids Galaxy", "City Lights",
];

function channels(category?: string, text?: string): TvChannel[] {
  return CHANNELS.map((name, i) => ({
    id: `ch-${i}`,
    name,
    country: COUNTRIES[i % COUNTRIES.length].id,
    categories: [CATS[i % CATS.length]],
    streams: [],
  })).filter((c) => (!category || c.categories.includes(category)) && (!text || c.name.toLowerCase().includes(text.toLowerCase())));
}

const CLUBS = ["Northbridge", "Redhaven", "Ashford City", "Kingsport", "Marlow United", "Eastvale", "Port Sable", "Westerly", "Ironwood", "Lakeside"];
const LEAGUES = [
  { id: "l1", name: "Premier Division", country: "England" },
  { id: "l2", name: "Continental Cup", country: "Europe" },
  { id: "l3", name: "Coastal League", country: "Spain" },
];

function matches(status: "live" | "upcoming" | "finished"): SportsMatch[] {
  const now = Math.floor(Date.now() / 1000);
  return Array.from({ length: status === "live" ? 5 : 8 }, (_, i) => {
    const h = CLUBS[(i * 2 + (status === "live" ? 0 : status === "upcoming" ? 3 : 5)) % CLUBS.length];
    const a = CLUBS[(i * 2 + 1 + (status === "live" ? 0 : status === "upcoming" ? 3 : 5)) % CLUBS.length];
    const scored = status !== "upcoming";
    return {
      id: `tsdb:${status}-${i}`,
      source: "the_sports_db" as const,
      sport: "Soccer",
      league: LEAGUES[i % LEAGUES.length],
      title: `${h} vs ${a}`,
      home: { name: h },
      away: { name: a },
      status: status as SportsMatch["status"],
      kickoff: status === "upcoming" ? now + 3600 * (i + 2) : now - 3600 * (status === "live" ? 1 : 26 + i),
      home_score: scored ? (i * 7) % 4 : undefined,
      away_score: scored ? (i * 5 + 1) % 3 : undefined,
      phase: status === "live" ? `${30 + i * 11}'` : undefined,
      venue: `${h} Park`,
      round: `Round ${12 + i}`,
    };
  });
}

export function previewLive(cmd: string, args: Record<string, unknown> = {}): unknown {
  switch (cmd) {
    case "tv_countries":
      return COUNTRIES;
    case "tv_categories":
      return CATS.map((id, i) => ({ id, name: id[0].toUpperCase() + id.slice(1), count: 40 + i * 13 }));
    case "tv_channels": {
      const q = (args.query ?? {}) as { category?: string; text?: string; limit?: number };
      const all = channels(q.category, q.text);
      return { total: all.length, items: all.slice(0, q.limit ?? 60) };
    }
    case "sports_live":
      return matches("live");
    case "sports_upcoming":
      return matches("upcoming");
    case "sports_results":
      return matches("finished");
    case "sports_lookup":
      return [...matches("live"), ...matches("upcoming"), ...matches("finished")].find((m) => m.id === args.id) ?? matches("live")[0];
    case "sports_watch":
      return [];
    case "ani_key_status":
      return { set: true, hint: "…prev" };
  }
  throw new Error(`Browser preview: "${cmd}" needs the desktop app`);
}
