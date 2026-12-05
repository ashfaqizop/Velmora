<script lang="ts">
  // Reimagined Continue Watching card: wide artwork, a glowing progress line,
  // and a play button that blooms on hover.
  import type { HistoryEntry, Target } from "../../lib/types";
  import { formatLeft, nav, settings } from "../../lib/state.svelte";
  import { pointer, spark } from "../kit/actions";

  let { entry }: { entry: HistoryEntry } = $props();

  const t = $derived(entry.title);
  const art = $derived(t.backdrop ?? t.poster);
  const percent = $derived(entry.duration ? Math.min(100, (entry.position / entry.duration) * 100) : 0);
  const target = $derived<Target>(
    entry.episode !== undefined ? { type: "episode", season: entry.season ?? 1, episode: entry.episode } : { type: "movie" },
  );
  const ep = $derived(entry.episode ? `S${entry.season ?? 1} · E${entry.episode}` : null);
</script>

<button class="cw" onclick={() => nav.go({ name: "player", title: t, target, mode: settings.audioMode })} use:pointer use:spark>
  <span class="art" style:background-image={art ? `url("${art}")` : undefined}></span>
  <span class="shade"></span>
  <span class="glow"></span>
  <span class="play"><span class="rx-icon">play_arrow</span></span>
  <span class="text">
    {#if ep}<span class="ep">{ep}</span>{/if}
    <strong>{t.name}</strong>
    <span class="left">{formatLeft(entry.duration - entry.position)}</span>
  </span>
  <span class="bar"><span style:width="{percent}%"></span></span>
</button>

<style>
  .cw {
    all: unset;
    position: relative;
    flex: none;
    width: 300px;
    aspect-ratio: 16 / 9.5;
    border-radius: 18px;
    overflow: hidden;
    cursor: pointer;
    isolation: isolate;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 8%),
      0 16px 34px -20px rgb(0 0 0 / 90%);
    transition:
      transform 380ms var(--rx-ease),
      box-shadow 300ms ease;
    --hover: 0;
  }
  .cw:hover {
    transform: translateY(-3px);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 14%),
      0 26px 46px -22px rgb(0 0 0 / 95%);
  }
  .cw:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  .art {
    position: absolute;
    inset: 0;
    background: #111 center / cover;
    transition: scale 700ms var(--rx-ease);
  }
  .cw:hover .art {
    scale: 1.05;
  }
  .shade {
    position: absolute;
    inset: 0;
    background: linear-gradient(180deg, transparent 30%, rgb(0 0 0 / 85%));
  }
  .glow {
    position: absolute;
    inset: 0;
    background: radial-gradient(220px circle at var(--mx, 50%) var(--my, 50%), rgb(255 255 255 / 12%), transparent 60%);
    opacity: var(--hover);
    transition: opacity 300ms ease;
  }
  .play {
    position: absolute;
    top: 12px;
    right: 12px;
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    border-radius: 50%;
    color: #fff;
    background: rgb(255 255 255 / 16%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 22%) inset;
    backdrop-filter: blur(10px);
    --rx-icon-size: 24px;
    --rx-icon-fill: 1;
    transition:
      background 250ms ease,
      color 250ms ease,
      scale 350ms var(--rx-ease);
  }
  .cw:hover .play {
    color: #0a0a0f;
    background: #fff;
    scale: 1.08;
  }
  .text {
    position: absolute;
    left: 14px;
    right: 14px;
    bottom: 16px;
    display: flex;
    flex-direction: column;
    gap: 3px;
    color: #fff;
  }
  .ep {
    font: 600 10.5px/1 var(--rx-mono);
    letter-spacing: 0.08em;
    color: var(--rx-accent-2);
  }
  strong {
    font: 620 15px/1.2 var(--rx-font);
    letter-spacing: -0.015em;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .left {
    font: 400 11.5px/1 var(--rx-mono);
    color: rgb(255 255 255 / 60%);
  }
  .bar {
    position: absolute;
    left: 0;
    right: 0;
    bottom: 0;
    height: 3px;
    background: rgb(255 255 255 / 14%);
  }
  .bar span {
    display: block;
    height: 100%;
    background: linear-gradient(90deg, var(--rx-accent), var(--rx-accent-2));
    box-shadow: 0 0 10px var(--rx-accent-glow);
  }
</style>
