// The watch log behind Wrapped: what was watched, when and for how long.
//
// It lives in this PC's storage only. Nothing here is synced, sent to
// analytics or posted to Social, and nothing reads it except Wrapped.
// Watch history (state.svelte.ts) keeps one entry per title for Continue
// Watching; this keeps every sitting, for 400 days.

import type { Target, TitleDetail, TitleSummary } from "../types";

const KEY = "velmora.wrapped.watch";
const KEEP_MS = 400 * 86_400_000;
const MAX = 8000;
/** A pause longer than this starts a new sitting. */
const GAP_MS = 30 * 60_000;
/** Ticks come every ~10 s; a bigger jump in position is a seek, not watching. */
const MAX_STEP = 25;

export interface Sitting {
  /** provider:id, as keyOf() in state.svelte.ts. */
  k: string;
  name: string;
  kind: TitleSummary["kind"];
  year?: number;
  poster?: string;
  backdrop?: string;
  genres?: string[];
  season?: number;
  episode?: number;
  /** A downloaded file rather than a stream. */
  file?: boolean;
  /** Started and last seen, ms since epoch. */
  at: number;
  end: number;
  /** Seconds actually watched (seeks and pauses don't count). */
  secs: number;
  /** Reached the end (95%). */
  done?: boolean;
}

function read(): Sitting[] {
  try {
    const v = JSON.parse(localStorage.getItem(KEY) ?? "[]");
    return Array.isArray(v) ? v : [];
  } catch {
    return [];
  }
}

function write(all: Sitting[]) {
  const cutoff = Date.now() - KEEP_MS;
  const kept = all.filter((s) => s.end >= cutoff).slice(-MAX);
  try {
    localStorage.setItem(KEY, JSON.stringify(kept));
  } catch {
    // Storage full: drop the oldest quarter and try once more.
    try {
      localStorage.setItem(KEY, JSON.stringify(kept.slice(Math.floor(kept.length / 4))));
    } catch {
      // Lost at worst.
    }
  }
}

class WatchLog {
  private open: { sitting: Sitting; pos: number } | null = null;

  /**
   * Called by the player every few seconds while it plays. `pos` is the
   * position in seconds; only steady forward progress counts.
   */
  tick(title: TitleSummary, target: Target, pos: number, duration: number, detail?: TitleDetail, file = false) {
    const now = Date.now();
    const k = `${title.origin.provider}:${title.origin.id}`;
    const season = target.type === "episode" ? target.season : undefined;
    const episode = target.type === "episode" ? target.episode : undefined;
    const cur = this.open;
    const same = cur && cur.sitting.k === k && cur.sitting.season === season && cur.sitting.episode === episode && now - cur.sitting.end < GAP_MS;

    if (!same) {
      this.open = {
        pos,
        sitting: {
          k,
          name: title.name,
          kind: title.kind,
          year: title.year,
          poster: title.poster,
          backdrop: title.backdrop,
          genres: detail?.genres?.length ? detail.genres.slice(0, 4) : undefined,
          season,
          episode,
          file: file || undefined,
          at: now,
          end: now,
          secs: 0,
        },
      };
      return;
    }

    const step = pos - cur.pos;
    cur.pos = pos;
    cur.sitting.end = now;
    if (step > 0 && step <= MAX_STEP) cur.sitting.secs += step;
    if (duration > 0 && pos / duration >= 0.95) cur.sitting.done = true;
    if (cur.sitting.secs >= 60) this.save(cur.sitting);
  }

  /** Write the open sitting (once it's a minute long), replacing its last copy. */
  private save(s: Sitting) {
    const all = read();
    let i = all.length - 1;
    while (i >= 0 && !(all[i].k === s.k && all[i].at === s.at)) i--;
    const row = { ...s, secs: Math.round(s.secs) };
    if (i >= 0) all[i] = row;
    else all.push(row);
    write(all);
  }

  /** Every sitting that ended in [from, to). */
  between(from: number, to: number): Sitting[] {
    return read().filter((s) => s.end >= from && s.end < to);
  }
}

export const watchLog = new WatchLog();
