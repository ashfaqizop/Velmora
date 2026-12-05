# Velmora Reimagined and Wrapped

Desktop only for now; Android later.

Reimagined is Velmora's default interface, with Material 3 kept next to it
and unchanged. Settings → Appearance picks one. People who set Velmora up in
Material before the switch move to Reimagined and see its welcome once. Reimagined is
built from Magic UI and React Bits components, ported to Svelte 5 with plain
CSS (both libraries are copy-in source, so the app gets no React and no
Tailwind), plus a dot-matrix loader.

Wrapped is a recap of what you watched and heard: Weekly, Monthly and Yearly,
for Movies and for Music. It is built from local logs, and nothing in it
leaves the PC: no sync, no analytics, no Social. Its share cards export as
images.

Wrapped comes last because its cards are designed in Reimagined's style.

## Phase 1: the foundation

- The switch: a first row in Settings → Appearance with two live preview
  cards, applied before the first frame (`html[data-ui]`).
- Tokens in `app/src/reimagined/tokens.css`:
  - near-black surfaces and the accent colour as light;
  - Geist and Geist Mono for text; Doto only inside the dot-matrix loader.
- The Material colour tokens are retinted under Reimagined, so pages not yet
  rebuilt still match.
- The kit in `app/src/reimagined/kit/`, every piece following the Motion
  setting:
  - Magic UI:
    - Shimmer and shiny buttons, magic card, border beam, shine border
    - Dock, marquee, number ticker, animated gradient text
    - Dot pattern, particles, meteors, ripple, blur fade
  - React Bits:
    - Aurora, Spotlight card, Shiny text, Blur text, Split text
    - Count up, Click spark, Gradient text, tilted cards, magnetic hover
  - The dot-matrix loader: twelve patterns on 3×3, 5×5 or 7×7 grids, plus a
    CSS version that replaces Material's spinners on pages not rebuilt yet.
  - A first-run welcome the first time Reimagined is switched on.
  - Browser preview: `npm run dev` in a normal browser, without Tauri
    (`?ui=reimagined` picks the interface).
- The Reimagined shell, which reuses the router, scroller and search logic:
  - a floating Dock in place of the sidebar, in Velmora mode and in Music mode;
  - a glass top bar with a command-style search;
  - an aurora and particle backdrop.
- Recording starts: a local watch log, plus Music plays kept for 400 days. A
  Yearly Wrapped needs a year of data, so this ships first, unseen.

## Phase 2: the main pages (done)

The pages live in `app/src/reimagined/content/`. The shared components
(Poster, Rail, ContinueCard) switch to their Reimagined versions by
themselves, so every page that uses them changes too.

- Home: a hero with Ken Burns artwork and story thumbnails, collection chips,
  Continue Watching, a Top 10 row with outlined rank numbers, and the rails.
- Movies, Series, Anime, My List, and collection grids: a page header made
  from the page's own artwork, and glass posters that tilt.
- Search: a gradient query heading and a glass status bar with live counts.
- The title page: a banner, a tilting poster, seasons and episodes, where to
  watch, people, gallery and details.
- The player: glass bars and sheets, and a dot-matrix loader while it opens.
- Downloads: stats, glowing progress bars and a file grid.

## Phase 3: everything else

Split in three so each part gets the full treatment.

### 3.1: Music (done)

- Home, explore, search, album, artist, playlist, library and the feed pages.
- Cards, shelves, song rows and mood tiles.
- The now playing bar and the full player, with lyrics and the queue.
- Music's sign-in page.
- Browser preview: sample music, so the pages can be looked at.

### 3.2: Theatre, Live, Sports and Ani (done)

- Theatre: projector beams over the title, a timeline per day, a big
  featured card with a countdown in glass tiles, and tickets drawn as stubs.
- The screening room: glass countdown tiles, the last five seconds in rings
  of light, and "You were there" with meteors; the chat goes glass.
- Live channels, Sports and the match page: an "On air" heading, sliding
  tabs, and live matches that glow red with mono scores.
- Ani: an orb of moving light as Ani's mark, spotlight starter cards, accent
  bubbles and a glass composer with a beam while busy.
- Browser preview: sample channels and matches.

### 3.3: Settings, account and the edges (done)

- Settings: a glass page rail with a sliding lit pill, page titles with an
  icon tile, glass cards lit under the pointer, and accent colours as orbs.
- Switches, choices, drop-downs and buttons that follow the interface
  (`Toggle`, `Choice`, `Pick`, `Btn`), used across Settings, the account,
  privacy, license and music panels. Reimagined's drop-down is a glass list,
  never the browser's menu.
- Material's dialogs, menus, snackbars and text fields go glass.
- Onboarding: the steps down the left on a line of light, each step in a
  glass panel over an aurora.
- The sign-in gate: a glass card with a beam, the avatars orbiting.
- The splash: aurora, a glowing progress ring and the dot-matrix loader.
- Browser preview: `?show=onboarding` and `?show=gate`.

## Phase 4: Wrapped, and offline polish

The last phase, Windows only for now. It has two Wrappeds, both linked to
the account:

- **Wrapped** for music.
- **That's a Wrap** for movies, shows and anime.

Each comes in four periods: weekly, monthly, yearly and all time. Phase 4 also
adds a music cache you can play offline, and makes movie downloads look like
the rest of the app.

### 4.1: Stats and sync (done)

- Both logs feed one stats engine:
  - Music Wrapped reads Music's play log.
  - That's a Wrap reads the watch log.
- What That's a Wrap counts: movies, shows, anime, Theatre screenings and
  downloads played offline. Live TV doesn't count.
- The logs sync to the account, so a Wrapped covers every PC you're signed in
  on.
- Stats:

  | That's a Wrap | Wrapped |
  |---|---|
  | minutes watched, top titles, top genres | minutes heard, top songs, top artists, top albums |
  | longest binge, busiest day and hour, streak | most replayed song, longest session, new finds |
  | watcher type | listener type |

- When each period appears:
  - weekly on Monday;
  - monthly on the 1st;
  - yearly in December;
  - all time whenever you open Wrapped.
- Past Wrappeds are saved and reopen exactly as they were.
- A quiet week still gets a story, built from whatever was played. A week with
  nothing played shows "This week was quiet".
- A Windows notification says when a new Wrapped is ready.

### 4.2: The Wrapped space (done)

- Opening Wrapped fades the whole window into its own page, with no nav bar or
  Dock.
- Wrapped and That's a Wrap sit side by side, with a period picker.
- A profile window shows your avatar and the whole summary.
- The backgrounds come from React Bits: Heatwave, Gradient ASCII and Silk,
  ported in `reimagined/kit/gl/`.

### 4.3: Presets and the story (done)

- A preset is a full design: a background, a layout, a typeface, a palette and
  its own motion.
- Each period gets a preset at random, and you can change it.
- The story plays card by card, moved through with the arrow keys or clicks. It
  uses the React Bits and Magic UI parts of the kit.

### 4.4: Export (done)

- "Export as image" opens a size menu: portrait (1080×1920), landscape
  (1920×1080) or square (1080×1080).
- Each card is drawn off screen at full size and saved as a PNG.
- Any card can be exported, not just the summary. Samples of every design:
  [docs/wrapped-samples](wrapped-samples/README.md).

### 4.5: Music cache (done)

- Songs you play are cached up to 2 GB, with their metadata, cover and synced
  lyrics, in a local index. They start at once.
- The songs played longest ago are cleared first.
- A Cached section under Downloads plays them offline.
- "Keep as download" moves a cached song into your downloads.

### 4.6: Movie downloads (done)

- Each download keeps a copy of its title page: details, poster, backdrop, cast
  and episodes.
- The Downloads page gets large cover art in the style of Home. Opening a
  download shows its saved title page, even offline.
- Files downloaded before this update get their art and title page fetched
  once, in the background.
