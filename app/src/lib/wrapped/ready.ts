// "Your Wrapped is ready": a Windows notification when a new weekly (Monday),
// monthly (the 1st) or yearly (December) Wrapped comes out and has something
// in it. The first run only notes what's out already, so a new install isn't
// greeted with a pile of notifications.

import { isPermissionGranted, requestPermission, sendNotification } from "@tauri-apps/plugin-notification";
import * as api from "../api";
import { latest, type Period } from "./stats";

const CHECK_EVERY = 3 * 60 * 60_000;
const NAMES: Record<Exclude<Period, "all">, string> = { week: "weekly", month: "monthly", year: "yearly" };

async function allowed(): Promise<boolean> {
  try {
    if (await isPermissionGranted()) return true;
    return (await requestPermission()) === "granted";
  } catch {
    return false;
  }
}

async function check() {
  for (const period of ["week", "month", "year"] as const) {
    const r = latest(period);
    const key = `notified:${period}`;
    const seen = await api.wrappedMetaGet(key);
    if (seen === r.key) continue;
    await api.wrappedMetaSet(key, r.key);
    if (seen === null) continue;
    const [music, watch] = await Promise.all([api.wrappedEvents("music", r.from, r.to), api.wrappedEvents("watch", r.from, r.to)]);
    if (!music.length && !watch.length) continue;
    if (!(await allowed())) return;
    const what = music.length && watch.length ? "Wrapped and That's a Wrap are" : music.length ? "Wrapped is" : "That's a Wrap is";
    sendNotification({ title: `Your ${NAMES[period]} ${what} ready`, body: `${r.label}. Open Velmora to see it.` });
  }
}

let started = false;

/** Call once at startup. */
export function startWrappedReady() {
  if (started) return;
  started = true;
  const run = () => check().catch((e) => console.warn("wrapped: ready check", e));
  setTimeout(run, 20_000);
  setInterval(run, CHECK_EVERY);
}
