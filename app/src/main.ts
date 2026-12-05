// First: in a plain browser (npm run dev without Tauri) this stands in for Tauri.
import { PREVIEW } from "./lib/preview";
import "@fontsource-variable/bricolage-grotesque/wght.css";
import "@fontsource/instrument-serif/400.css";
import "@fontsource/instrument-serif/400-italic.css";
// Noto Sans for every other script (lyrics, titles). Each family is split by
// Unicode range, so a script's font only loads when its text is on screen.
import "./lib/fonts/noto.css";
import "material-symbols/outlined.css";
import "./lib/m3e";
import "./app.css";
// Velmora Reimagined: its fonts and tokens, and <html data-ui> before the first frame.
import "@fontsource-variable/geist/wght.css";
import "@fontsource-variable/geist-mono/wght.css";
import "@fontsource-variable/doto/wght.css";
import "./reimagined/tokens.css";
import "./lib/ui.svelte";
// Puts the motion springs and the Motion level on the page before anything draws.
import "./lib/motion.svelte";

import { mount } from "svelte";
import App from "./App.svelte";
import { getCurrentWindow } from "@tauri-apps/api/window";
import { M3eSnackbar } from "@m3e/web/snackbar";
import { applyAccent, DEFAULT_ACCENT } from "./lib/state.svelte";

applyAccent(localStorage.getItem("velmora.accent") ?? DEFAULT_ACCENT);

// Anything that fails without its own handling still tells the user.
window.addEventListener("unhandledrejection", (e) => {
  console.error(e.reason);
  if (PREVIEW) return;
  const message = String(e.reason?.message ?? e.reason ?? "Something went wrong");
  M3eSnackbar.open(message.length > 120 ? `${message.slice(0, 117)}...` : message, true);
});

mount(App, { target: document.getElementById("app")! });

// The window starts hidden (it is transparent for mpv); show it maximized on the first painted frame.
requestAnimationFrame(async () => {
  const win = getCurrentWindow();
  await win.maximize().catch(() => {});
  await win.show();
});
