<script lang="ts">
  // Reimagined poster: artwork in a glass frame that tilts toward the
  // pointer and catches the light. Hover lifts it, sharpens a glow round the
  // edge and slides up a bar with Play and My List. The artwork still grows
  // into the title page (data-vt-key), as in Material.
  import { fadeImage } from "../../lib/reveal";
  import type { TitleSummary } from "../../lib/types";
  import { keyOf, library, meta, nav, settings } from "../../lib/state.svelte";
  import { pointer, spark, tilt } from "../kit/actions";

  let { title, width }: { title: TitleSummary; width?: number } = $props();

  let failed = $state(false);
  const initials = $derived(
    title.name
      .split(/\s+/)
      .slice(0, 2)
      .map((w) => w[0])
      .join("")
      .toUpperCase(),
  );
  const saved = $derived(library.has(title));
  let art = $state<HTMLElement>();
  const key = $derived(`title:${keyOf(title)}`);
  const open = () => nav.go({ name: "title", title }, { from: art, key });
  const play = (e: MouseEvent) => {
    e.stopPropagation();
    if (title.kind === "movie") nav.go({ name: "player", title, target: { type: "movie" }, mode: settings.audioMode });
    else open();
  };
  const toggle = (e: MouseEvent) => {
    e.stopPropagation();
    library.toggle(title);
  };
</script>

<div class="rx-poster" style:width={width ? `${width}px` : undefined}>
  <button class="frame" onclick={open} title={title.name} use:pointer use:tilt={6}>
    <div class="art" bind:this={art} data-vt-key={key}>
      {#if title.poster && !failed}
        <img src={title.poster} alt="" loading="lazy" decoding="async" use:fadeImage onerror={() => (failed = true)} />
      {:else}
        <div class="fallback"><span>{initials}</span></div>
      {/if}
    </div>
    <span class="shade" aria-hidden="true"></span>
    <span class="glare" aria-hidden="true"></span>
    <span class="edge" aria-hidden="true"></span>
    {#if title.rating}
      <span class="rating"><span class="rx-icon">star</span>{title.rating.toFixed(1)}</span>
    {/if}
    {#if saved}<span class="saved" aria-label="In My List"><span class="rx-icon">bookmark</span></span>{/if}
    <span class="hover-bar">
      <span class="play" role="button" tabindex="-1" aria-label="Play {title.name}" onclick={play} onkeydown={() => {}} use:spark>
        <span class="rx-icon">play_arrow</span>
      </span>
      <span class="list" role="button" tabindex="-1" aria-label={saved ? "Remove from My List" : "Add to My List"} onclick={toggle} onkeydown={() => {}}>
        <span class="rx-icon">{saved ? "check" : "add"}</span>
      </span>
    </span>
  </button>
  <div class="info">
    <span class="name">{title.name}</span>
    <span class="meta">{meta(title)}</span>
  </div>
</div>

<style>
  .rx-poster {
    flex: none;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .frame {
    all: unset;
    position: relative;
    display: block;
    aspect-ratio: 2 / 3;
    border-radius: 16px;
    cursor: pointer;
    isolation: isolate;
    transform-style: preserve-3d;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 7%),
      0 14px 30px -18px rgb(0 0 0 / 90%);
    transition:
      transform 420ms var(--rx-ease),
      box-shadow 360ms ease;
    --hover: 0;
  }
  .frame:hover {
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 14%),
      0 28px 50px -22px rgb(0 0 0 / 95%),
      0 0 40px -12px var(--rx-accent-glow);
  }
  .frame:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  .art {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    overflow: hidden;
    background: linear-gradient(160deg, #15151d, #0b0b10);
  }
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    display: block;
    transition: scale 700ms var(--rx-ease);
  }
  .frame:hover img {
    scale: 1.06;
  }
  .fallback {
    height: 100%;
    display: grid;
    place-items: center;
    background:
      radial-gradient(80% 60% at 30% 20%, color-mix(in oklab, var(--rx-accent) 40%, transparent), transparent 70%),
      #0e0e14;
  }
  .fallback span {
    font: 680 30px/1 var(--rx-font);
    letter-spacing: -0.04em;
    color: rgb(255 255 255 / 80%);
  }
  .shade {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    background: linear-gradient(180deg, rgb(0 0 0 / 30%), transparent 28%, transparent 55%, rgb(0 0 0 / 75%));
    opacity: calc(0.35 + var(--hover) * 0.65);
    transition: opacity 300ms ease;
  }
  /* Glare that follows the pointer across the artwork. */
  .glare {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    background: radial-gradient(240px circle at var(--mx, 50%) var(--my, 0%), rgb(255 255 255 / 22%), transparent 55%);
    mix-blend-mode: overlay;
    opacity: var(--hover);
    transition: opacity 300ms ease;
    pointer-events: none;
  }
  .edge {
    position: absolute;
    inset: 0;
    border-radius: inherit;
    padding: 1px;
    background: radial-gradient(180px circle at var(--mx, -99px) var(--my, -99px), var(--rx-accent-2), transparent 70%);
    mask:
      linear-gradient(#000 0 0) content-box,
      linear-gradient(#000 0 0);
    mask-composite: exclude;
    opacity: var(--hover);
    transition: opacity 300ms ease;
    pointer-events: none;
  }
  .rating {
    position: absolute;
    top: 8px;
    left: 8px;
    display: inline-flex;
    align-items: center;
    gap: 3px;
    padding: 4px 8px 4px 6px;
    border-radius: 8px;
    font: 600 11.5px/1 var(--rx-mono);
    color: #fff;
    background: rgb(10 10 14 / 55%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
    backdrop-filter: blur(10px);
    --rx-icon-size: 13px;
    --rx-icon-fill: 1;
  }
  .rating .rx-icon {
    color: #ffcf5a;
  }
  .saved {
    position: absolute;
    top: 8px;
    right: 8px;
    display: grid;
    place-items: center;
    width: 26px;
    height: 26px;
    border-radius: 8px;
    color: #fff;
    background: var(--rx-accent);
    box-shadow: 0 6px 16px -4px var(--rx-accent-glow);
    --rx-icon-size: 15px;
    --rx-icon-fill: 1;
  }
  .hover-bar {
    position: absolute;
    left: 10px;
    right: 10px;
    bottom: 10px;
    display: flex;
    gap: 8px;
    opacity: 0;
    translate: 0 10px;
    transition:
      opacity 260ms ease,
      translate 360ms var(--rx-ease);
  }
  .frame:hover .hover-bar,
  .frame:focus-visible .hover-bar {
    opacity: 1;
    translate: 0 0;
  }
  .play,
  .list {
    display: grid;
    place-items: center;
    height: 36px;
    border-radius: 11px;
    cursor: pointer;
    transition:
      transform 200ms var(--rx-ease),
      background 200ms ease;
  }
  .play {
    flex: 1;
    color: #0a0a0f;
    background: #fff;
    --rx-icon-size: 22px;
    --rx-icon-fill: 1;
  }
  .play:hover {
    background: color-mix(in oklab, #fff 85%, var(--rx-accent));
  }
  .list {
    width: 36px;
    color: #fff;
    background: rgb(255 255 255 / 16%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 18%) inset;
    backdrop-filter: blur(10px);
    --rx-icon-size: 19px;
  }
  .list:hover {
    background: rgb(255 255 255 / 26%);
  }
  .play:active,
  .list:active {
    transform: scale(0.92);
  }
  .info {
    display: flex;
    flex-direction: column;
    gap: 3px;
    padding: 0 2px;
    min-width: 0;
  }
  .name {
    font: 560 14px/1.25 var(--rx-font);
    letter-spacing: -0.01em;
    color: var(--rx-ink);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .meta {
    font: 400 11.5px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
</style>
