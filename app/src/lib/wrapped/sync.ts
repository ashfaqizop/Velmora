// Keeping Wrapped's log the same on every PC you sign in on.
//
// Runs as part of the regular sync (sync.svelte.ts), after My List and
// progress. The log is append-mostly: each PC pushes the events it played
// (supabase/wrapped.sql keeps the longest copy of a sitting) and pulls
// everyone else's through a synced_at cursor. "Clear history" travels as a
// reset mark, so it reaches the other PCs too. Errors here never stop the
// rest of the sync.

import { account } from "../account.svelte";
import * as api from "../api";

const PAGE = 500;
/** Push at most this many pages per run; the rest goes next time. */
const MAX_PAGES = 20;

type Row = {
  id: string;
  kind: api.WrappedKind;
  started_at: string;
  ended_at: string;
  secs: number;
  data: Record<string, unknown>;
  synced_at: string;
};

class WrappedSync {
  private busy = false;

  /** One sync pass for the signed-in account `uid`. */
  async run(uid: string) {
    if (this.busy) return;
    this.busy = true;
    try {
      await this.adoptOwner(uid);
      await this.pullResets();
      await this.pull();
      await this.push();
    } finally {
      this.busy = false;
    }
  }

  /** Forget this PC's history of `kind` and everywhere else's, from now back. */
  async clear(kind: api.WrappedKind) {
    if (account.signedIn) {
      const { error } = await account.client.rpc("wrapped_clear", { clear_kind: kind });
      if (error) throw new Error(error.message);
      await api.wrappedMetaSet(`reset:${kind}`, String(Date.now()));
    }
    await api.wrappedClear(kind, null);
  }

  /** A different account on this PC starts from its own log, not the last one's. */
  private async adoptOwner(uid: string) {
    const owner = await api.wrappedMetaGet("owner");
    if (owner === uid) return;
    if (owner) {
      await api.wrappedClear(null, null);
      await api.wrappedMetaSet("cursor", "");
      await api.wrappedMetaSet("reset:watch", "0");
      await api.wrappedMetaSet("reset:music", "0");
    }
    // Played before signing in for the first time: it becomes this account's.
    await api.wrappedMetaSet("owner", uid);
  }

  private async pullResets() {
    const { data, error } = await account.client.from("wrapped_resets").select("kind,before");
    if (error) throw new Error(error.message);
    for (const r of (data ?? []) as { kind: api.WrappedKind; before: string }[]) {
      const before = Date.parse(r.before);
      const seen = Number((await api.wrappedMetaGet(`reset:${r.kind}`)) ?? 0);
      if (!(before > seen)) continue;
      await api.wrappedClear(r.kind, before);
      await api.wrappedMetaSet(`reset:${r.kind}`, String(before));
    }
  }

  private async pull() {
    let at = (await api.wrappedMetaGet("cursor")) ?? "";
    for (;;) {
      let q = account.client.from("wrapped_events").select("id,kind,started_at,ended_at,secs,data,synced_at");
      // >= so rows sharing the last timestamp aren't missed; merging twice is harmless.
      if (at) q = q.gte("synced_at", at);
      const { data, error } = await q.order("synced_at", { ascending: true }).limit(PAGE);
      if (error) throw new Error(error.message);
      const rows = (data ?? []) as Row[];
      if (!rows.length) break;
      await api.wrappedMerge(
        rows.map((r) => ({ id: r.id, kind: r.kind, at: Date.parse(r.started_at), end: Date.parse(r.ended_at), secs: r.secs, data: r.data })),
      );
      const last = rows[rows.length - 1].synced_at;
      const same = last === at;
      at = last;
      await api.wrappedMetaSet("cursor", at);
      if (rows.length < PAGE || same) break;
    }
  }

  private async push() {
    for (let page = 0; page < MAX_PAGES; page++) {
      const dirty = await api.wrappedDirty(PAGE);
      if (!dirty.length) return;
      const rows = dirty.map((e) => ({
        id: e.id,
        kind: e.kind,
        started_at: new Date(e.at).toISOString(),
        ended_at: new Date(e.end).toISOString(),
        secs: e.secs,
        data: e.data,
      }));
      const { error } = await account.client.rpc("wrapped_push", { rows });
      if (error) throw new Error(error.message);
      await api.wrappedSettle(dirty.map((e) => [e.id, e.rev]));
      if (dirty.length < PAGE) return;
    }
  }
}

export const wrappedSync = new WrappedSync();
