# Instagram posters

Velmora's Instagram posts, kept as source so they're never lost again.

- `posters.html` holds every poster as a 1080x1350 `<section class="poster">`
  (Instagram's 4:5). Open it in Chrome to preview. The glass is real CSS, so
  it matches the app.
- `node render.mjs` writes each poster to `out/` as a PNG. It uses your
  installed Chrome through the Playwright in the global `@playwright/mcp`
  install; set `PLAYWRIGHT` to another `playwright` package path if needed.
- `fonts/` has Instrument Serif and Plus Jakarta Sans (both SIL Open Font
  License), `assets/` the Velmora icon.

For a new campaign, copy `posters.html` to a new file (or add sections), change
the copy and colours, and render. Keep the finished PNGs in `out/`.

## 0.8.0 (2026-12-08)

Five posters for the Android update: Just updated, Liquid Glass rebuilt, Meet
Frosted Glass, Wrapped in your pocket, And more.
