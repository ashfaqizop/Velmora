<script lang="ts">
  // Reimagined Downloads. Same behaviour as pages/Downloads.svelte: the live
  // list (newest first) and what's already on this PC. A running download
  // shows a dot-matrix rain and a glowing bar with a moving sheen.
  import { flip } from "svelte/animate";
  import { fade, fly } from "svelte/transition";
  import { onMount } from "svelte";
  import { spring, travel } from "../../lib/motion.svelte";
  import AdSlot from "../../components/AdSlot.svelte";
  import * as api from "../../lib/api";
  import { formatBytes } from "../../lib/sources";
  import { downloads, nav } from "../../lib/state.svelte";
  import type { DownloadStatus, LocalFile } from "../../lib/types";
  import Button from "../kit/Button.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import Ripple from "../kit/Ripple.svelte";
  import MagicCard from "../kit/MagicCard.svelte";
  import NumberTicker from "../kit/NumberTicker.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import CachedSongs from "./CachedSongs.svelte";

  onMount(() => downloads.watch());

  let folder = $state("");
  let library = $state<LocalFile[]>([]);
  api.downloadFolder().then((f) => (folder = f)).catch(() => {});
  const loadLibrary = () =>
    api
      .downloadsLibrary()
      .then((l) => (library = l))
      .catch((e) => console.warn("downloads library failed", e));

  const completed = $derived(downloads.items.filter((d) => d.state.state === "completed").length);
  $effect(() => {
    void completed;
    loadLibrary();
  });

  const shown = $derived(new Set(downloads.items.map((d) => (d.state.state === "completed" ? d.state.path : ""))));
  const onDisk = $derived(library.filter((f) => !shown.has(f.path)));
  const totalBytes = $derived(onDisk.reduce((n, f) => n + f.size, 0));
  const speed = $derived(downloads.items.reduce((n, d) => n + (d.state.state === "running" ? d.bytes_per_sec ?? 0 : 0), 0));

  function playFile(path: string, name: string) {
    nav.go({
      name: "player",
      title: { origin: { provider: "local", id: path }, name, kind: "movie", ids: {} },
      target: { type: "movie" },
      mode: "sub",
      file: path,
    });
  }
  const ago = (secs: number) => new Date(secs * 1000).toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" });
  const STATE_LABEL: Record<string, string> = {
    queued: "Waiting",
    running: "Downloading",
    paused: "Paused",
    extracting: "Unpacking",
    completed: "Done",
    failed: "Failed",
    cancelled: "Cancelled",
  };
  const finished = $derived(downloads.items.some((d) => ["completed", "failed", "cancelled"].includes(d.state.state)));
  function percent(d: DownloadStatus) {
    if (d.state.state === "completed") return 100;
    return d.total ? Math.min(100, (d.downloaded / d.total) * 100) : 0;
  }
  function detail(d: DownloadStatus) {
    if (d.state.state === "failed") return d.state.error;
    const size = d.total ? `${formatBytes(d.downloaded)} of ${formatBytes(d.total)}` : formatBytes(d.downloaded);
    if (d.state.state !== "running" || !d.bytes_per_sec) return size;
    const left = d.total ? Math.max(0, d.total - d.downloaded) / d.bytes_per_sec : 0;
    const eta = left ? ` · ${left >= 3600 ? `${Math.round(left / 3600)} h` : left >= 60 ? `${Math.round(left / 60)} min` : `${Math.round(left)} s`} left` : "";
    return `${size} · ${formatBytes(d.bytes_per_sec)}/s${eta}`;
  }
  const act = (p: Promise<unknown>) => p.catch((e) => console.warn(e)).finally(() => downloads.refresh());
</script>

<div class="page">
  <header>
    <div class="title">
      <h1><SplitText text="Downloads" /></h1>
      {#if folder}<span class="folder" title={folder}><span class="rx-icon">folder</span>{folder}</span>{/if}
    </div>
    <div class="stats">
      {#if downloads.active}
        <span class="stat live"><DotMatrix pattern="rain" size={18} glow={false} /><span><b><NumberTicker value={downloads.active} /></b> active · {formatBytes(speed)}/s</span></span>
      {/if}
      {#if onDisk.length}<span class="stat"><b><NumberTicker value={onDisk.length} /></b> on this PC · {formatBytes(totalBytes)}</span>{/if}
    </div>
    <div class="head-actions">
      {#if finished}<Button variant="ghost" icon="clear_all" onclick={() => act(api.downloadsClear())}>Clear finished</Button>{/if}
      <Button variant="glass" icon="folder_open" onclick={() => api.openDownloadFolder().catch((e) => console.warn(e))}>Open folder</Button>
    </div>
  </header>

  {#if downloads.items.length}
    <div class="list">
      {#each [...downloads.items].reverse() as d (d.id)}
        {@const s = d.state.state}
        <div
          class="item"
          class:running={s === "running" || s === "extracting"}
          class:done={s === "completed"}
          class:bad={s === "failed"}
          animate:flip={spring("default-spatial")}
          in:fly={{ y: travel(-12), opacity: 0, ...spring("default-spatial") }}
          out:fade={spring("fast-effects")}
        >
          <span class="badge">
            {#if s === "running" || s === "extracting"}
              <DotMatrix pattern={s === "extracting" ? "spiral" : "rain"} size={24} />
            {:else}
              <span class="rx-icon">{s === "completed" ? "check" : s === "failed" ? "error" : s === "paused" ? "pause" : "schedule"}</span>
            {/if}
          </span>
          <div class="main">
            <div class="top">
              <span class="name">{d.title}</span>
              <span class="state">{STATE_LABEL[s]}{#if s === "running" && d.total} · {Math.round(percent(d))}%{/if}</span>
            </div>
            {#if s !== "completed" && s !== "cancelled"}
              <div class="bar" class:indet={!d.total && s === "running"}><span style:width="{percent(d)}%"></span></div>
            {/if}
            <span class="detail" class:error={s === "failed"}>{detail(d)}</span>
          </div>
          <div class="actions">
            {#if s === "completed"}
              <IconButton icon="play_arrow" label="Play" variant="accent" filled onclick={() => d.state.state === "completed" && playFile(d.state.path, d.title)} />
              <IconButton icon="folder_open" label="Show in folder" onclick={() => d.state.state === "completed" && act(api.revealFile(d.state.path))} />
            {:else if s === "running" || s === "queued"}
              <IconButton icon="pause" label="Pause" onclick={() => act(api.downloadPause(d.id))} />
            {:else if s === "paused" || s === "failed"}
              <IconButton icon={s === "failed" ? "refresh" : "play_arrow"} label="Resume" onclick={() => act(api.downloadResume(d.id))} />
            {/if}
            {#if s !== "completed" && s !== "cancelled"}
              <IconButton icon="close" label="Cancel" variant="danger" onclick={() => act(api.downloadCancel(d.id))} />
            {/if}
          </div>
        </div>
      {/each}
    </div>
  {/if}

  {#if onDisk.length}
    <section class="disk">
      <h2>On this PC</h2>
      <div class="files">
        {#each onDisk as f, i (f.path)}
          <BlurFade delay={Math.min(i, 10) * 40}>
            <MagicCard class="file" onclick={() => playFile(f.path, f.title)}>
              <div class="file-in">
                <span class="file-icon"><span class="rx-icon">movie</span></span>
                <span class="file-text">
                  <strong>{f.title}</strong>
                  <span>{formatBytes(f.size)} · {ago(f.modified)}</span>
                </span>
                <span class="file-actions">
                  <IconButton icon="folder_open" label="Show in folder" size={34} onclick={(e) => { e.stopPropagation(); act(api.revealFile(f.path)); }} />
                  <span class="file-play"><span class="rx-icon">play_arrow</span></span>
                </span>
              </div>
            </MagicCard>
          </BlurFade>
        {/each}
      </div>
    </section>
  {/if}

  <CachedSongs />

  {#if downloads.active}<AdSlot id="downloads" />{/if}

  {#if !downloads.items.length && !onDisk.length}
    <BlurFade>
      <div class="empty">
        <Ripple rings={6} base={120} step={70} />
        <DotMatrix pattern="rain" size={48} />
        <h2>Nothing downloaded yet</h2>
        <p>Use Download on any movie or episode to keep it for watching offline.</p>
      </div>
    </BlurFade>
  {/if}
</div>

<style>
  .page {
    display: flex;
    flex-direction: column;
    gap: 28px;
    padding: 8px 0 40px;
  }
  header {
    display: flex;
    align-items: flex-end;
    gap: 20px;
    flex-wrap: wrap;
  }
  .title {
    display: flex;
    flex-direction: column;
    gap: 10px;
    min-width: 0;
    flex: 1;
  }
  h1 {
    margin: 0;
    font: 700 clamp(36px, 4vw, 52px)/1 var(--rx-font);
    letter-spacing: -0.045em;
  }
  .folder {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    max-width: 100%;
    font: 400 12px/1 var(--rx-mono);
    color: var(--rx-faint);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    --rx-icon-size: 15px;
  }
  .stats {
    display: flex;
    gap: 8px;
  }
  .stat {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 8px 12px;
    border-radius: 12px;
    font: 400 12px/1 var(--rx-mono);
    color: var(--rx-muted);
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .stat b {
    color: var(--rx-ink);
    font-weight: 650;
  }
  .stat.live {
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 45%, transparent) inset,
      0 0 24px -10px var(--rx-accent-glow);
  }
  .head-actions {
    display: flex;
    gap: 8px;
  }
  .list {
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .item {
    position: relative;
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 14px 14px 14px 14px;
    border-radius: 18px;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    overflow: hidden;
  }
  .item.running {
    background: linear-gradient(90deg, color-mix(in oklab, var(--rx-accent) 9%, transparent), var(--rx-fill) 55%);
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 30%, transparent) inset,
      0 20px 40px -30px var(--rx-accent-glow);
  }
  .badge {
    flex: none;
    display: grid;
    place-items: center;
    width: 48px;
    height: 48px;
    border-radius: 14px;
    color: var(--rx-muted);
    background: rgb(0 0 0 / 30%);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 22px;
  }
  .done .badge {
    color: #4ade80;
    --rx-icon-fill: 1;
  }
  .bad .badge {
    color: var(--rx-danger);
  }
  .main {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 9px;
  }
  .top {
    display: flex;
    justify-content: space-between;
    gap: 12px;
  }
  .name {
    font-weight: 600;
    letter-spacing: -0.01em;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .state {
    flex: none;
    font: 500 12px/1.4 var(--rx-mono);
    color: var(--rx-accent-2);
  }
  .bar {
    position: relative;
    height: 6px;
    border-radius: 99px;
    overflow: hidden;
    background: rgb(255 255 255 / 7%);
  }
  .bar span {
    position: relative;
    display: block;
    height: 100%;
    border-radius: inherit;
    background: linear-gradient(90deg, var(--rx-accent), var(--rx-accent-2));
    box-shadow: 0 0 12px var(--rx-accent-glow);
    transition: width 600ms var(--rx-ease);
    overflow: hidden;
  }
  .running .bar span::after {
    content: "";
    position: absolute;
    inset: 0;
    background: linear-gradient(90deg, transparent, rgb(255 255 255 / 55%), transparent);
    width: 40%;
    animation: sheen 1.6s ease-in-out infinite;
  }
  @keyframes sheen {
    from {
      translate: -100% 0;
    }
    to {
      translate: 260% 0;
    }
  }
  .bar.indet span {
    width: 35% !important;
    animation: indet 1.4s ease-in-out infinite;
  }
  @keyframes indet {
    from {
      translate: -100% 0;
    }
    to {
      translate: 300% 0;
    }
  }
  .detail {
    font: 400 12px/1.3 var(--rx-mono);
    color: var(--rx-faint);
  }
  .detail.error {
    color: var(--rx-danger);
  }
  .actions {
    flex: none;
    display: flex;
    gap: 4px;
  }
  .disk {
    display: flex;
    flex-direction: column;
    gap: 14px;
  }
  h2 {
    margin: 0;
    font: 650 21px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .files {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
    gap: 12px;
  }
  .file-in {
    display: flex;
    align-items: center;
    gap: 14px;
    padding: 14px;
  }
  .file-icon {
    flex: none;
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    border-radius: 12px;
    color: var(--rx-accent-2);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .file-text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 5px;
  }
  .file-text strong {
    font-weight: 600;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .file-text span {
    font: 400 11.5px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
  .file-actions {
    display: flex;
    align-items: center;
    gap: 6px;
  }
  .file-play {
    display: grid;
    place-items: center;
    width: 36px;
    height: 36px;
    border-radius: 50%;
    color: #0a0a0f;
    background: #fff;
    --rx-icon-fill: 1;
    scale: 0.85;
    opacity: 0.7;
    transition:
      scale 300ms var(--rx-ease),
      opacity 200ms ease;
  }
  :global(.file:hover) .file-play {
    scale: 1;
    opacity: 1;
  }
  .empty {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 12px;
    padding: 80px 24px;
    border-radius: 26px;
    overflow: hidden;
    text-align: center;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .empty h2 {
    margin-top: 8px;
    font-size: 24px;
  }
  .empty p {
    margin: 0;
    color: var(--rx-muted);
  }
  :global(:root:not([data-motion="full"])) .running .bar span::after {
    animation: none;
  }
</style>
