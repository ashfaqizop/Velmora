// The saved title pages behind Downloads (downloadmeta.rs).
//
// A download's files are named after its label ("Dune (2021)",
// "Frieren S01E03"), so a file belongs to the saved page whose label it
// starts with. New downloads save their page when they start; files from
// before that are matched once by name here, a few at a time.

import * as api from "./api";
import type { LocalFile, SearchBatch, Target, TitleSummary } from "./types";

const keyOf = (t: TitleSummary) => `${t.origin.provider}:${t.origin.id}`;

/** The label a file was probably saved under, and what to search for. */
export function guess(fileTitle: string): { label: string; query: string; year?: number; target: Target } {
  const ep = /^(.*?)\s+S(\d{1,2})E(\d{1,3})\b/i.exec(fileTitle);
  if (ep) return { label: `${ep[1]} S${ep[2].padStart(2, "0")}E${ep[3].padStart(2, "0")}`, query: ep[1], target: { type: "episode", season: +ep[2], episode: +ep[3] } };
  const yr = /^(.*?)\s*\((\d{4})\)/.exec(fileTitle);
  if (yr) return { label: `${yr[1]} (${yr[2]})`, query: yr[1], year: +yr[2], target: { type: "movie" } };
  const bare = fileTitle.replace(/\s+(\d{3,4}p|4k|2160p|web|bluray|hdrip).*$/i, "").trim() || fileTitle;
  return { label: bare, query: bare, target: { type: "movie" } };
}

class DownloadMetaStore {
  saved = $state<api.SavedTitle[]>([]);
  private busy = false;

  async load() {
    try {
      this.saved = await api.downloadMetaAll();
    } catch (e) {
      console.warn("download pages", e);
    }
  }

  /** The saved page a file belongs to: the longest label it starts with. */
  of(fileTitle: string): api.SavedTitle | null {
    let best: api.SavedTitle | null = null;
    for (const s of this.saved) {
      if (!fileTitle.startsWith(s.label)) continue;
      const next = fileTitle.charAt(s.label.length);
      if (next && next !== " " && next !== ".") continue;
      if (!best || s.label.length > best.label.length) best = s;
    }
    return best;
  }

  /** Save the page for a download that's starting (details fetched if they can be). */
  async remember(label: string, title: TitleSummary, target: Target) {
    const plain = JSON.parse(JSON.stringify(title)) as TitleSummary;
    const detail = await api.detail(plain.origin).catch(() => null);
    await api.downloadMetaSave(label, plain, detail, target).catch((e) => console.warn("download page", e));
  }

  /** Match up to `max` older files that have no page yet, then reload. */
  async backfill(files: LocalFile[], max = 6) {
    if (this.busy || !navigator.onLine) return;
    this.busy = true;
    try {
      const todo = new Map<string, ReturnType<typeof guess>>();
      for (const f of files) {
        if (this.of(f.title)) continue;
        const g = guess(f.title);
        if (!todo.has(g.label)) todo.set(g.label, g);
        if (todo.size >= max) break;
      }
      for (const g of todo.values()) {
        const hit = await this.find(g.query, g.year, g.target.type === "episode");
        if (hit) await this.remember(g.label, hit, g.target);
        else await api.downloadMetaMissing(g.label).catch(() => {});
      }
      if (todo.size) await this.load();
    } finally {
      this.busy = false;
    }
  }

  private async find(query: string, year: number | undefined, episodic: boolean): Promise<TitleSummary | null> {
    const all: TitleSummary[] = [];
    await api.searchStream(query, (b: SearchBatch) => all.push(...b.items)).catch(() => {});
    if (!all.length) return null;
    const narrowed = await api.searchNarrow(query, all).catch(() => null);
    const pool = (narrowed?.exact?.length ? narrowed.exact : (narrowed?.ranked ?? all)) as TitleSummary[];
    const fits = (t: TitleSummary) => (episodic ? t.kind !== "movie" : true) && (!year || !t.year || Math.abs(t.year - year) <= 1);
    const norm = (s: string) => s.toLowerCase().replace(/[^a-z0-9]+/g, "");
    const best = pool.find((t) => fits(t) && norm(t.name) === norm(query)) ?? pool.find(fits);
    return best && (best.poster || best.backdrop) ? best : (best ?? null);
  }
}

export const downloadMeta = new DownloadMetaStore();
export { keyOf as titleKeyOf };
