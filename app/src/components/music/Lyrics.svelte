<script lang="ts">
  import { springScrollTo, stopSpringScroll } from "../../lib/reveal";
  // Synced lyrics: big lines, the current one bright, the rest dimmed, kept
  // centred as the song plays. Click a line to jump there. Plain lyrics just
  // scroll.
  import * as api from "../../lib/api";
  import { musicPlayer } from "../../lib/music/player.svelte";
  import { artists } from "../../lib/music/ui.svelte";
  import type { MusicLyrics } from "../../lib/types";

  const cache = new Map<string, MusicLyrics | null>();

  let lyrics = $state<MusicLyrics | null>(null);
  let loading = $state(false);
  let box = $state<HTMLElement>();
  let userScrolled = 0;

  const cur = $derived(musicPlayer.current);

  $effect(() => {
    const song = cur;
    if (!song) return;
    if (cache.has(song.id)) {
      lyrics = cache.get(song.id) ?? null;
      return;
    }
    lyrics = null;
    loading = true;
    api
      .musicLyrics(song.id, song.title, artists(song), song.duration)
      // Offline (or not found online): the copy kept with a cached song.
      .then((l) => l ?? api.musicCacheLyrics(song.id).catch(() => null))
      .catch(() => api.musicCacheLyrics(song.id).catch(() => null))
      .then((l) => {
        cache.set(song.id, l);
        if (musicPlayer.current?.id === song.id) lyrics = l;
      })
      .finally(() => (loading = false));
  });

  // The line being sung: the last one that has started (a little early, so it lands on the beat).
  /** The lyrics' language from their characters, so CJK lines get the right
   *  font (Japanese and Chinese share Han but draw it differently). */
  const lang = $derived.by(() => {
    const text = lyrics?.lines.map((l) => l.text).join("") ?? "";
    if (/[぀-ヿ]/.test(text)) return "ja";
    if (/[가-힯ᄀ-ᇿ]/.test(text)) return "ko";
    if (/[一-鿿]/.test(text)) return "zh";
    return undefined;
  });

  const active = $derived.by(() => {
    if (!lyrics?.synced) return -1;
    const t = musicPlayer.position + 0.3;
    let idx = -1;
    for (let i = 0; i < lyrics.lines.length; i++) {
      if ((lyrics.lines[i].time ?? 0) <= t) idx = i;
      else break;
    }
    return idx;
  });

  // Centre the current line by scrolling the lyrics box only. (scrollIntoView
  // also scrolled every box around it, which pushed the whole player up.)
  $effect(() => {
    const i = active;
    if (i < 0 || !box || Date.now() - userScrolled < 4000) return;
    const el = box.children[i] as HTMLElement | undefined;
    if (!el) return;
    const top = el.offsetTop - box.clientHeight / 2 + el.offsetHeight / 2;
    // On a spring, so a line change glides and settles instead of sliding at one speed.
    springScrollTo(box, top);
  });
</script>

<div class="lyrics" {lang} bind:this={box} onwheel={() => {
    userScrolled = Date.now();
    if (box) stopSpringScroll(box);
  }}>
  {#if loading}
    <p class="note">Finding lyrics…</p>
  {:else if !lyrics}
    <p class="note">No lyrics for this song.</p>
  {:else}
    {#each lyrics.lines as line, i (i)}
      {#if lyrics.synced}
        <button
          class="line"
          class:active={i === active}
          class:past={i < active}
          onclick={() => line.time !== null && musicPlayer.seek(line.time)}
        >
          {line.text || "♪"}
        </button>
      {:else}
        <p class="plain">{line.text}&nbsp;</p>
      {/if}
    {/each}
    <p class="source">Lyrics from {lyrics.source}</p>
  {/if}
</div>

<style>
  .lyrics {
    /* Declared here so the lang attribute can reorder the CJK fonts. */
    font-family: var(--app-font);
    position: absolute;
    inset: 0;
    overflow-y: auto;
    scrollbar-width: none;
    /* Half the panel above and below, so the first and last lines can sit in the middle. */
    padding: 45cqh 8px 45cqh 4px;
    box-sizing: border-box;
    mask-image: linear-gradient(180deg, transparent 0%, black 18%, black 82%, transparent 100%);
  }
  .line {
    all: unset;
    display: block;
    cursor: pointer;
    padding: 8px 0;
    font-size: clamp(22px, 2.3vw, 34px);
    font-weight: 700;
    line-height: 1.25;
    color: rgb(255 255 255 / 30%);
    transform-origin: left center;
    transition:
      color var(--spring-slow-effects),
      transform var(--spring-default-spatial),
      filter var(--spring-slow-effects);
    filter: blur(0.4px);
  }
  .line:hover {
    color: rgb(255 255 255 / 60%);
  }
  .line.past {
    color: rgb(255 255 255 / 45%);
  }
  .line.active {
    color: #fff;
    transform: scale(1.04);
    filter: none;
  }
  .plain {
    margin: 0;
    font-size: 20px;
    line-height: 1.6;
    color: rgb(255 255 255 / 80%);
  }
  .note,
  .source {
    color: rgb(255 255 255 / 55%);
    font-size: 14px;
  }
  .source {
    margin-top: 24px;
  }

  /* Reimagined: Geist, wider blur on far lines, the sung line glowing. */
  :global(html[data-ui="reimagined"]) .lyrics {
    font-family: var(--rx-font);
  }
  :global(html[data-ui="reimagined"]) .line {
    letter-spacing: -0.035em;
    font-weight: 700;
    color: rgb(255 255 255 / 26%);
    filter: blur(1.2px);
  }
  :global(html[data-ui="reimagined"]) .line.past {
    color: rgb(255 255 255 / 40%);
    filter: blur(0.6px);
  }
  :global(html[data-ui="reimagined"]) .line:hover {
    color: rgb(255 255 255 / 70%);
    filter: none;
  }
  :global(html[data-ui="reimagined"]) .line.active {
    color: #fff;
    filter: none;
    text-shadow:
      0 0 24px color-mix(in oklab, var(--np, var(--rx-accent)) 70%, transparent),
      0 0 2px rgb(255 255 255 / 40%);
  }
  :global(html[data-ui="reimagined"]) .note,
  :global(html[data-ui="reimagined"]) .source {
    font-family: var(--rx-mono);
    font-size: 12px;
  }
</style>
