// The watch log behind That's a Wrap: what was watched, when and for how long.
//
// Each sitting goes into Wrapped's log (wrapped.rs), which syncs to the
// account so That's a Wrap covers every PC you sign in on. Only you can read
// it, and nothing here goes to analytics or Social. Watch history
// (state.svelte.ts) keeps one entry per title for Continue Watching; this
// keeps every sitting.
//
// Movies, shows, anime, Theatre screenings and downloaded files all count.
// Live TV never reaches here (the player doesn't tick for it).

import * as api from "../api";
import type { Target, TitleDetail, TitleSummary } from "../types";

/** Where sittings lived before the log moved to wrapped.rs; imported once. */
const OLD_KEY = "velmora.wrapped.watch";
/** A pause longer than this starts a new sitting. */
const GAP_MS = 30 * 60_000;
/** Ticks come every ~10 s; a bigger jump in position is a seek, not watching. */
const MAX_STEP = 25;
/** A sitting is saved once it's this long, then again as it grows. */
const MIN_SECS = 60;
const SAVE_EVERY_MS = 30_000;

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
  /** A Theatre screening. */
  theatre?: boolean;
  /** Started and last seen, ms since epoch. */
  at: number;
  end: number;
  /** Seconds actually watched (seeks and pauses don't count). */
  secs: number;
  /** Reached the end (95%). */
  done?: boolean;
}

/** What the log stores besides the times. */
export type SittingData = Omit<Sitting, "at" | "end" | "secs">;

export function toEvent(s: Sitting): api.WrappedEvent {
  const { at, end, secs, ...data } = s;
  return { id: `w:${at}:${s.k}`.slice(0, 200), kind: "watch", at, end, secs: Math.round(secs), data: data as Record<string, unknown> };
}

export function fromEvent(e: api.WrappedEvent<SittingData>): Sitting {
  return { ...e.data, at: e.at, end: e.end, secs: e.secs };
}

class WatchLog {
  private open: { sitting: Sitting; pos: number; savedAt: number } | null = null;

  constructor() {
    void this.importOld();
  }

  /**
   * Called by the player every few seconds while it plays. `pos` is the
   * position in seconds; only steady forward progress counts.
   */
  tick(title: TitleSummary, target: Target, pos: number, duration: number, detail?: TitleDetail, file = false, theatre = false) {
    const now = Date.now();
    const k = `${title.origin.provider}:${title.origin.id}`;
    const season = target.type === "episode" ? target.season : undefined;
    const episode = target.type === "episode" ? target.episode : undefined;
    const cur = this.open;
    const same = cur && cur.sitting.k === k && cur.sitting.season === season && cur.sitting.episode === episode && now - cur.sitting.end < GAP_MS;

    if (!same) {
      if (cur) this.save(cur.sitting);
      this.open = {
        pos,
        savedAt: 0,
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
          theatre: theatre || undefined,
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
    if (cur.sitting.secs >= MIN_SECS && now - cur.savedAt >= SAVE_EVERY_MS) {
      cur.savedAt = now;
      this.save(cur.sitting);
    }
  }

  /** Write the sitting (once it's a minute long); later writes grow the same row. */
  private save(s: Sitting) {
    if (s.secs < MIN_SECS) return;
    api.wrappedLog([toEvent({ ...s })]).catch(() => {});
  }

  /** Move sittings kept in localStorage by older versions into the log. */
  private async importOld() {
    let old: Sitting[];
    try {
      const raw = localStorage.getItem(OLD_KEY);
      if (!raw) return;
      const v = JSON.parse(raw);
      old = Array.isArray(v) ? v : [];
    } catch {
      return;
    }
    try {
      for (let i = 0; i < old.length; i += 500) {
        await api.wrappedLog(old.slice(i, i + 500).filter((s) => s && s.k && s.at && s.secs >= MIN_SECS).map(toEvent));
      }
      localStorage.removeItem(OLD_KEY);
    } catch {
      // Tried again next start.
    }
  }
}

export const watchLog = new WatchLog();
