<script lang="ts">
  // What's downloaded, laid out like Home: the newest title as a big hero,
  // then every title as a poster, each opening its saved title page (offline
  // too) with its episodes and files. Files with no saved page are listed
  // plainly underneath. Pages come from downloadmeta.svelte.ts; older files
  // are matched by name in the background, a few at a time.
  import { onMount } from "svelte";
  import { fade, fly } from "svelte/transition";
  import * as api from "../../lib/api";
  import { formatBytes } from "../../lib/sources";
  import { nav } from "../../lib/state.svelte";
  import { downloadMeta, guess, titleKeyOf } from "../../lib/downloadmeta.svelte";
  import { spring } from "../../lib/motion.svelte";
  import type { LocalFile, Target, TitleSummary } from "../../lib/types";
  import Button from "../kit/Button.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";

  let { files, onchange }: { files: LocalFile[]; onchange: () => void } = $props();

  type Item = { file: LocalFile; target: Target; saved: api.SavedTitle | null };
  type Group = { key: string; title: TitleSummary | null; saved: api.SavedTitle | null; items: Item[]; bytes: number; newest: number };

  onMount(() => {
    downloadMeta.load().then(() => downloadMeta.backfill(files));
  });
  $effect(() => {
    // New files on disk: match any without a page.
    if (files.length && downloadMeta.saved.length >= 0) void downloadMeta.backfill(files);
  });

  const groups = $derived.by((): Group[] => {
    const map = new Map<string, Group>();
    for (const f of files) {
      const saved = downloadMeta.of(f.title);
      const t = saved?.title ?? null;
      const key = t ? titleKeyOf(t) : `file:${f.path}`;
      const target = saved?.target ?? guess(f.title).target;
      const g = map.get(key) ?? { key, title: t, saved, items: [], bytes: 0, newest: 0 };
      g.items.push({ file: f, target, saved });
      g.bytes += f.size;
      g.newest = Math.max(g.newest, f.modified);
      // The page with art wins as the group's face.
      if (!g.saved?.poster && saved?.poster) g.saved = saved;
      map.set(key, g);
    }
    return [...map.values()].sort((a, b) => b.newest - a.newest);
  });
  const titled = $derived(groups.filter((g) => g.title));
  const loose = $derived(groups.filter((g) => !g.title).flatMap((g) => g.items));
  const hero = $derived(titled[0] ?? null);

  let open = $state<Group | null>(null);

  const epLabel = (t: Target) => (t.type === "episode" ? `S${String(t.season).padStart(2, "0")} · E${String(t.episode).padStart(2, "0")}` : "Film");
  const extra = (it: Item) => it.file.title.slice((it.saved?.label ?? "").length).replace(/^[\s.]+/, "") || "";
  const overview = (g: Group) => g.saved?.detail?.summary.overview ?? g.title?.overview ?? "";
  const genres = (g: Group) => g.saved?.detail?.genres?.slice(0, 3) ?? [];
  const sub = (g: Group) => {
    const eps = g.items.filter((i) => i.target.type === "episode").length;
    return [eps ? `${eps} ${eps === 1 ? "episode" : "episodes"}` : g.title?.kind === "movie" ? "Film" : "", formatBytes(g.bytes)].filter(Boolean).join(" · ");
  };
  const sorted = (g: Group) =>
    [...g.items].sort((a, b) =>
      a.target.type === "episode" && b.target.type === "episode" ? a.target.season - b.target.season || a.target.episode - b.target.episode : b.file.modified - a.file.modified,
    );

  function play(it: Item, g: Group | null) {
    const title: TitleSummary = g?.title ? JSON.parse(JSON.stringify(g.title)) : { origin: { provider: "local", id: it.file.path }, name: it.file.title, kind: "movie", ids: {} };
    nav.go({ name: "player", title, target: it.target, mode: "sub", file: it.file.path, detail: g?.saved?.detail ?? undefined });
  }
</script>

<svelte:window onkeydown={(e) => e.key === "Escape" && open && (open = null)} />

{#if hero}
  {@const g = hero}
  <BlurFade>
    <section class="hero" style:--bg={g.saved?.backdrop ? `url(${g.saved.backdrop})` : "none"}>
      <BorderBeam duration={10} size={240} />
      <div class="hero-in">
        {#if g.saved?.poster}<img class="hero-poster" src={g.saved.poster} alt="" draggable="false" />{/if}
        <div class="hero-text">
          <span class="kicker"><span class="rx-icon">download_done</span>Latest download</span>
          <h2>{g.title?.name}</h2>
          <p class="meta">{[g.title?.year, ...genres(g)].filter(Boolean).join(" · ")}{g.title?.year || genres(g).length ? " · " : ""}{sub(g)}</p>
          {#if overview(g)}<p class="ov">{overview(g)}</p>{/if}
          <div class="hero-actions">
            <Button variant="shimmer" size="lg" icon="play_arrow" onclick={() => play(sorted(g)[0], g)}>Play {sorted(g)[0].target.type === "episode" ? epLabel(sorted(g)[0].target) : ""}</Button>
            <Button variant="glass" icon="info" onclick={() => (open = g)}>Details</Button>
          </div>
        </div>
      </div>
    </section>
  </BlurFade>
{/if}

{#if titled.length}
  <section class="shelf">
    <h2>Your downloads</h2>
    <div class="posters">
      {#each titled as g, i (g.key)}
        <BlurFade delay={Math.min(i, 12) * 35}>
          <button class="poster" onclick={() => (open = g)} aria-label="{g.title?.name}, {sub(g)}">
            <span class="art">
              {#if g.saved?.poster}<img src={g.saved.poster} alt="" draggable="false" />{:else}<span class="ph">{g.title?.name}</span>{/if}
              <span class="count">{sub(g)}</span>
            </span>
            <b>{g.title?.name}</b>
            <small>{[g.title?.year, g.title?.kind === "movie" ? "Film" : g.title?.kind === "anime" ? "Anime" : "Series"].filter(Boolean).join(" · ")}</small>
          </button>
        </BlurFade>
      {/each}
    </div>
  </section>
{/if}

{#if loose.length}
  <section class="shelf">
    <h2>Other files</h2>
    <div class="loose">
      {#each loose as it (it.file.path)}
        <div class="row">
          <span class="ic"><span class="rx-icon">movie</span></span>
          <span class="rt"><b>{it.file.title}</b><small>{formatBytes(it.file.size)}</small></span>
          <IconButton icon="folder_open" label="Show in folder" size={34} onclick={() => api.revealFile(it.file.path).catch(() => {})} />
          <IconButton icon="play_arrow" label="Play" variant="accent" filled size={36} onclick={() => play(it, null)} />
        </div>
      {/each}
    </div>
  </section>
{/if}

{#if open}
  {@const g = open}
  <div class="scrim" role="presentation" onclick={() => (open = null)} transition:fade={{ duration: 200 }}></div>
  <div class="sheet" role="dialog" aria-modal="true" aria-label={g.title?.name} transition:fly={{ y: 40, ...spring("default-spatial") }}>
    <div class="sheet-hero" style:--bg={g.saved?.backdrop ? `url(${g.saved.backdrop})` : "none"}>
      <IconButton icon="close" label="Close" size={38} class="x" onclick={() => (open = null)} />
      <div class="sheet-head">
        {#if g.saved?.poster}<img class="sheet-poster" src={g.saved.poster} alt="" draggable="false" />{/if}
        <div>
          <span class="kicker"><span class="rx-icon">offline_pin</span>Saved on this PC</span>
          <h2>{g.title?.name}</h2>
          <p class="meta">{[g.title?.year, g.saved?.detail?.runtime_minutes ? `${g.saved.detail.runtime_minutes} min` : "", ...genres(g)].filter(Boolean).join(" · ")}</p>
        </div>
      </div>
    </div>
    <div class="sheet-body">
      {#if overview(g)}<p class="ov">{overview(g)}</p>{/if}
      {#if g.saved?.detail?.cast?.length}<p class="cast"><b>Cast</b> {g.saved.detail.cast.slice(0, 6).join(", ")}</p>{/if}
      <h3>{g.items.some((i) => i.target.type === "episode") ? "Episodes on this PC" : "On this PC"}</h3>
      <div class="files">
        {#each sorted(g) as it (it.file.path)}
          <div class="file">
            <button class="fplay" onclick={() => play(it, g)} aria-label="Play {epLabel(it.target)}"><span class="rx-icon">play_arrow</span></button>
            <span class="ft"><b>{epLabel(it.target)}</b><small>{[extra(it), formatBytes(it.file.size)].filter(Boolean).join(" · ")}</small></span>
            <IconButton icon="folder_open" label="Show in folder" size={34} onclick={() => api.revealFile(it.file.path).then(onchange).catch(() => {})} />
          </div>
        {/each}
      </div>
      {#if g.title}
        <Button variant="ghost" icon="open_in_new" onclick={() => g.title && nav.go({ name: "title", title: JSON.parse(JSON.stringify(g.title)) })}>Open the full title page</Button>
      {/if}
    </div>
  </div>
{/if}

<style>
  .hero {
    position: relative;
    border-radius: 30px;
    overflow: hidden;
    min-height: 340px;
    display: flex;
    align-items: flex-end;
    background:
      linear-gradient(90deg, rgb(6 5 11 / 92%) 0%, rgb(6 5 11 / 70%) 45%, rgb(6 5 11 / 15%) 100%),
      linear-gradient(0deg, rgb(6 5 11 / 80%), transparent 50%),
      var(--bg) center / cover no-repeat,
      var(--rx-fill-2);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 40px 90px -50px rgb(0 0 0 / 90%);
  }
  .hero-in {
    display: flex;
    align-items: flex-end;
    gap: 28px;
    padding: 32px;
  }
  .hero-poster {
    width: 150px;
    aspect-ratio: 2 / 3;
    object-fit: cover;
    border-radius: 16px;
    box-shadow:
      0 30px 60px -20px rgb(0 0 0 / 90%),
      0 0 0 1px rgb(255 255 255 / 12%);
  }
  .hero-text {
    max-width: 620px;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    font: 500 11.5px/1 var(--rx-mono);
    letter-spacing: 0.14em;
    text-transform: uppercase;
    color: var(--rx-accent-2);
    --rx-icon-size: 16px;
  }
  .hero h2,
  .sheet h2 {
    margin: 0;
    font: 750 clamp(30px, 3.4vw, 46px) / 1 var(--rx-font);
    letter-spacing: -0.04em;
    color: #fff;
  }
  .meta {
    margin: 0;
    font: 500 12.5px/1.4 var(--rx-mono);
    color: var(--rx-muted);
  }
  .ov {
    margin: 0;
    font-size: 14.5px;
    line-height: 1.55;
    color: var(--rx-muted);
    display: -webkit-box;
    -webkit-line-clamp: 3;
    line-clamp: 3;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  .hero-actions {
    display: flex;
    gap: 10px;
    margin-top: 6px;
  }
  .shelf {
    display: flex;
    flex-direction: column;
    gap: 14px;
  }
  .shelf h2 {
    margin: 0;
    font: 650 22px/1.1 var(--rx-font);
    letter-spacing: -0.02em;
  }
  .posters {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(156px, 1fr));
    gap: 20px 16px;
  }
  .poster {
    all: unset;
    cursor: pointer;
    display: flex;
    flex-direction: column;
    gap: 4px;
    min-width: 0;
  }
  .art {
    position: relative;
    aspect-ratio: 2 / 3;
    border-radius: 16px;
    overflow: hidden;
    display: grid;
    place-items: center;
    background: linear-gradient(160deg, var(--rx-fill-2), var(--rx-fill));
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      transform 280ms var(--rx-ease),
      box-shadow 280ms ease;
  }
  .art img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .ph {
    padding: 12px;
    text-align: center;
    font: 650 15px/1.2 var(--rx-font);
    color: var(--rx-muted);
  }
  .count {
    position: absolute;
    left: 8px;
    bottom: 8px;
    padding: 5px 9px;
    border-radius: 99px;
    font: 500 11px/1 var(--rx-mono);
    color: #fff;
    background: rgb(0 0 0 / 60%);
    backdrop-filter: blur(10px);
  }
  .poster:hover .art,
  .poster:focus-visible .art {
    transform: translateY(-4px);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 24px 50px -22px var(--rx-accent-glow);
  }
  .poster:focus-visible .art {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  .poster b,
  .poster small {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .poster b {
    margin-top: 8px;
    font-size: 14.5px;
    font-weight: 620;
  }
  .poster small {
    font-size: 12.5px;
    color: var(--rx-muted);
  }
  .loose {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .row,
  .file {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 10px 12px;
    border-radius: 16px;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .ic {
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    border-radius: 12px;
    background: var(--rx-fill-2);
    color: var(--rx-faint);
  }
  .rt,
  .ft {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .rt b,
  .ft b {
    font-size: 14.5px;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .rt small,
  .ft small {
    font: 400 12px/1.3 var(--rx-mono);
    color: var(--rx-faint);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .scrim {
    position: fixed;
    inset: 0;
    z-index: 50;
    background: rgb(4 3 8 / 60%);
    backdrop-filter: blur(6px);
  }
  .sheet {
    position: fixed;
    z-index: 51;
    left: 50%;
    top: 50%;
    translate: -50% -50%;
    width: min(860px, calc(100vw - 64px));
    max-height: calc(100vh - 80px);
    overflow: auto;
    border-radius: 30px;
    background: rgb(12 11 19 / 96%);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 60px 140px -40px rgb(0 0 0 / 95%);
    scrollbar-width: thin;
  }
  .sheet-hero {
    position: relative;
    min-height: 260px;
    display: flex;
    align-items: flex-end;
    background:
      linear-gradient(0deg, rgb(12 11 19) 0%, rgb(12 11 19 / 40%) 60%, rgb(12 11 19 / 10%)),
      var(--bg) center / cover no-repeat,
      var(--rx-fill-2);
  }
  .sheet-hero :global(.x) {
    position: absolute;
    top: 14px;
    right: 14px;
    background: rgb(0 0 0 / 45%);
  }
  .sheet-head {
    display: flex;
    align-items: flex-end;
    gap: 22px;
    padding: 0 28px 4px;
    transform: translateY(30px);
  }
  .sheet-poster {
    width: 120px;
    aspect-ratio: 2 / 3;
    object-fit: cover;
    border-radius: 14px;
    box-shadow:
      0 24px 50px -18px rgb(0 0 0 / 90%),
      0 0 0 1px rgb(255 255 255 / 12%);
  }
  .sheet-head > div {
    display: flex;
    flex-direction: column;
    gap: 8px;
    padding-bottom: 6px;
  }
  .sheet-body {
    display: flex;
    flex-direction: column;
    gap: 14px;
    padding: 46px 28px 28px;
  }
  .sheet-body .ov {
    -webkit-line-clamp: 6;
    line-clamp: 6;
  }
  .cast {
    margin: 0;
    font-size: 13.5px;
    color: var(--rx-muted);
  }
  .cast b {
    margin-right: 6px;
    color: var(--rx-ink);
  }
  h3 {
    margin: 6px 0 0;
    font: 500 11.5px/1 var(--rx-mono);
    letter-spacing: 0.14em;
    text-transform: uppercase;
    color: var(--rx-faint);
  }
  .files {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .fplay {
    all: unset;
    cursor: pointer;
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    border-radius: 50%;
    color: #0b0910;
    background: #fff;
    transition: transform 200ms var(--rx-ease);
    --rx-icon-size: 22px;
  }
  .fplay:hover {
    transform: scale(1.08);
  }
  .fplay:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 2px;
  }
</style>
