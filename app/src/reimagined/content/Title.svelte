<script lang="ts">
  // Reimagined title page. The data and actions are the same as the Material
  // page (pages/Title.svelte); keep the two in step. The look is new: a
  // cinematic banner, a tilting poster, glass chips and buttons, episode
  // rows with glowing progress, and a details card that catches the light.
  import { fly } from "svelte/transition";
  import Button from "../kit/Button.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import Segmented from "../kit/Segmented.svelte";
  import MagicCard from "../kit/MagicCard.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import { pointer, tilt } from "../kit/actions";
  import ProviderLogo from "../../components/ProviderLogo.svelte";
  import { personalize } from "../../lib/ani/personalize.svelte";
  import { fade } from "svelte/transition";
  import Poster from "../../components/Poster.svelte";
  import RateButton from "../../components/RateButton.svelte";
  import { theatre } from "../../lib/theatre.svelte";
  import { titleKey } from "../../lib/analytics.svelte";
  import { clock, dayLabel } from "../../components/theatre/time";
  import WhereToWatch from "../../components/WhereToWatch.svelte";
  import { finder, lookupTitle, type Finding } from "../../lib/finder.svelte";
  import type { Source } from "../../lib/types";
  import Rail from "../../components/Rail.svelte";
  import AdSlot from "../../components/AdSlot.svelte";
  import * as api from "../../lib/api";
  import { providerLabel } from "../../lib/options";
  import { openDownload } from "../../lib/overlays";
  import type { Person, Target, TitleDetail, TitleSummary } from "../../lib/types";
  import { formatLeft, keyOf, kindLabel, library, nav, nextEpisode, settings, targetLabel } from "../../lib/state.svelte";

  let { title }: { title: TitleSummary } = $props();

  // Showing in Theatre soon: a link on the page.
  const screening = $derived(title.kind === "movie" ? theatre.forTitle(titleKey(title)) : null);

  let detail = $state<TitleDetail | null>(null);
  let error = $state<string | null>(null);
  let season = $state(1);
  let attempt = $state(0);

  let trailerDialog: HTMLElement & { show(): Promise<void> };
  let trailerOpen = $state(false);
  let galleryDialog: HTMLElement & { show(): Promise<void> };
  let galleryIndex = $state(0);

  $effect(() => {
    const t = title;
    void attempt;
    detail = null;
    error = null;
    api
      .detail(t.origin)
      .then((d) => {
        if (t !== title) return;
        detail = d;
        personalize.view(d);
        const last = library.last(t);
        season = last?.season ?? d.seasons[0]?.number ?? 1;
      })
      .catch((e) => (error = String(e)));
  });

  const s = $derived(detail?.summary ?? title);
  const x = $derived(detail?.extra);
  const saved = $derived(library.has(title));
  const episodes = $derived(detail?.seasons.find((v) => v.number === season)?.episodes ?? []);
  const episodic = $derived(s.kind !== "movie");
  const last = $derived(library.last(title));

  /** What Play starts: the resume point, the episode after a finished one, or the very first. */
  const playTarget = $derived.by((): Target | null => {
    if (!episodic) return { type: "movie" };
    if (!detail) return null;
    if (last?.episode !== undefined) {
      const at: Target = { type: "episode", season: last.season ?? 1, episode: last.episode };
      const done = last.duration > 0 && last.position / last.duration >= 0.95;
      return done ? (nextEpisode(detail, at) ?? at) : at;
    }
    const first = [...detail.seasons].sort((a, b) => a.number - b.number)[0];
    const ep = first?.episodes.slice().sort((a, b) => a.number - b.number)[0];
    return first && ep ? { type: "episode", season: first.number, episode: ep.number } : null;
  });
  const resuming = $derived(playTarget ? library.resumeAt(title, playTarget) > 0 : false);
  // ── Sources, found while you look at the page ──
  // Once the page has settled (details in, half a second on it), the sources
  // for what Play would play are looked up in the background; the row under
  // the buttons fills in as each site answers, and Play then starts at once.
  const lookup = $derived(lookupTitle(title, detail));
  let finding = $state<Finding | null>(null);
  $effect(() => {
    const target = playTarget;
    const ready = !!detail || !!error;
    if (!finder.ahead || !target || !ready) return;
    const t = lookup;
    const mode = settings.audioMode;
    const timer = setTimeout(() => (finding = finder.find(t, target, mode)), 500);
    return () => clearTimeout(timer);
  });

  /** Pointing at an episode starts finding its sources too. */
  let hoverTimer: ReturnType<typeof setTimeout> | undefined;
  function warm(target: Target) {
    clearTimeout(hoverTimer);
    if (!finder.ahead || (!detail && !error)) return;
    hoverTimer = setTimeout(() => finder.find(lookup, target, settings.audioMode), 350);
  }

  const bestQuality = $derived.by(() => {
    const r = finding?.best?.tags.resolution;
    return r ? (r >= 2160 ? "4K" : `${r}p`) : "";
  });
  const playLabel = $derived.by(() => {
    if (!playTarget) return "Play";
    const ep = playTarget.type === "episode" ? ` ${targetLabel(playTarget)}` : "";
    return `${resuming ? "Resume" : "Play"}${ep}${bestQuality ? ` · ${bestQuality}` : ""}`;
  });

  /** Open the player; `source` plays that link first (a chip in the row). */
  function play(target: Target | null, source?: Source) {
    if (!target) return;
    nav.go({ name: "player", title, target, mode: settings.audioMode, detail: detail ?? undefined, source: source?.url });
  }

  /** Progress through an episode, for the bar under its row. */
  function watched(n: number) {
    if (!last || last.season !== season || last.episode !== n || !last.duration) return 0;
    return (last.position / last.duration) * 100;
  }

  /** Site categories that some providers list as genres ("300MB Movies", "BollyWood"). */
  const NOT_GENRE = /(\d+\s*mb\b|\bmovies?\b|\bhd\b|\d{3,4}p\b|web-?dl|blu-?ray|dual audio|\b(bolly|holly|tolly|kolly)wood\b)/i;
  const genres = $derived((detail?.genres ?? []).filter((g) => !NOT_GENRE.test(g)));

  const runtime = $derived.by(() => {
    const m = detail?.runtime_minutes;
    if (!m) return null;
    return m >= 60 ? `${Math.floor(m / 60)}h ${m % 60}m` : `${m}m`;
  });

  // ── Formatting ───────────────────────────────────────────────────

  const languageNames = new Intl.DisplayNames(["en"], { type: "language" });
  const language = (code?: string) => {
    if (!code) return null;
    try {
      return languageNames.of(code) ?? code;
    } catch {
      return code;
    }
  };
  const money = (n?: number) =>
    n ? new Intl.NumberFormat("en-US", { style: "currency", currency: "USD", notation: "compact", maximumFractionDigits: 1 }).format(n) : null;
  const count = (n?: number) => (n ? new Intl.NumberFormat("en-US", { notation: "compact", maximumFractionDigits: 1 }).format(n) : null);
  function longDate(iso?: string) {
    if (!iso) return null;
    const [y, m, d] = iso.split("-").map(Number);
    if (!m) return String(y);
    const date = new Date(Date.UTC(y, m - 1, d || 1));
    return date.toLocaleDateString("en-GB", { day: d ? "numeric" : undefined, month: "long", year: "numeric", timeZone: "UTC" });
  }

  /** Cast with photos and roles; falls back to plain names from older sources. */
  const cast = $derived<Person[]>(x?.cast.length ? x.cast : (detail?.cast ?? []).map((name) => ({ name })));
  const crew = $derived<Person[]>(
    x?.crew.length ? x.crew : (detail?.directors ?? []).map((name) => ({ name, role: "Director" })),
  );

  /** Label/value rows for the details card; empty ones are left out. */
  const facts = $derived.by(() => {
    if (!detail) return [];
    const rows: [string, string | null | undefined][] = [
      ["Released", longDate(x?.release_date)],
      ["Status", x?.status],
      ["Rated", x?.certification],
      ["Format", x?.format],
      ["Season", x?.season_label],
      ["Based on", x?.source_material],
      ["Seasons", x?.season_count ? String(x.season_count) : null],
      ["Episodes", x?.episode_count ? String(x.episode_count) : null],
      ["Runtime", runtime ? (episodic ? `${runtime} per episode` : runtime) : null],
      ["Original language", language(x?.original_language)],
      ["Spoken languages", x?.languages.join(", ")],
      ["Country", x?.countries.join(", ")],
      [s.kind === "anime" ? "Studio" : episodic ? "Network" : "Studios", x?.studios.slice(0, 4).join(", ")],
      ["Budget", money(x?.budget)],
      ["Box office", money(x?.revenue)],
      ["Awards", x?.awards],
      ["Original title", s.original_name],
    ];
    return rows.filter((r): r is [string, string] => !!r[1]);
  });

  /** Every provider known to carry this title. */
  const availableOn = $derived([...new Set([s.origin.provider, ...(s.also_on ?? []).map((r) => r.provider)])]);

  const links = $derived.by(() => {
    const ids = s.ids ?? {};
    const out: { label: string; url: string }[] = [];
    if (ids.imdb) out.push({ label: "IMDb", url: `https://www.imdb.com/title/${ids.imdb}/` });
    if (ids.tmdb) {
      const kind = s.origin.provider === "tmdb" ? s.origin.id.split("/")[0] : episodic ? "tv" : "movie";
      out.push({ label: "TMDB", url: `https://www.themoviedb.org/${kind}/${ids.tmdb}` });
    }
    if (ids.anilist) out.push({ label: "AniList", url: `https://anilist.co/anime/${ids.anilist}` });
    if (ids.mal) out.push({ label: "MyAnimeList", url: `https://myanimelist.net/anime/${ids.mal}` });
    if (x?.homepage) out.push({ label: "Official site", url: x.homepage });
    return out;
  });

  /** YouTube embeds go through the privacy-enhanced domain and start playing on open. */
  const trailerSrc = $derived(
    detail?.trailer ? `${detail.trailer.replace("www.youtube.com", "www.youtube-nocookie.com")}?autoplay=1&rel=0` : null,
  );

  function openTrailer() {
    trailerOpen = true;
    trailerDialog.show();
  }

  function openGallery(i: number) {
    galleryIndex = i;
    galleryDialog.show();
  }

  const initials = (name: string) =>
    name
      .split(/\s+/)
      .slice(0, 2)
      .map((w) => w[0])
      .join("")
      .toUpperCase();
</script>

<article class="rx-title" use:pointer>
  <div class="banner" aria-hidden="true">
    {#if s.backdrop || s.poster}
      <div class="art" class:scroll-drift={!!s.backdrop} class:soft={!s.backdrop} style:background-image={`url("${s.backdrop ?? s.poster}")`}></div>
    {/if}
    <div class="scrim"></div>
    <div class="spot"></div>
  </div>

  <div class="head">
    <div class="poster-wrap" use:tilt={8}>
      <div class="poster" data-vt-hero style:background-image={s.poster ? `url("${s.poster}")` : undefined}>
        {#if !s.poster}<span>{initials(s.name)}</span>{/if}
      </div>
      <BorderBeam size={140} duration={8} />
    </div>
    <div class="info">
      <div class="eyebrow">
        <span class="kind">{kindLabel[s.kind]}</span>
        {#if s.year}<span>{s.year}</span>{/if}
        {#if runtime}<span>{runtime}</span>{/if}
        {#if x?.season_count}<span>{x.season_count} {x.season_count === 1 ? "season" : "seasons"}</span>{/if}
        {#if x?.certification}<span class="cert">{x.certification}</span>{/if}
      </div>
      <h1>{#key s.name}<SplitText text={s.name} delay={18} />{/key}</h1>
      {#if x?.tagline}<p class="tagline">{x.tagline}</p>{/if}
      <div class="meta">
        {#if s.rating}
          <span class="score">
            <span class="rx-icon">star</span><b>{s.rating.toFixed(1)}</b>
            {#if x?.rating_source || x?.vote_count}
              <span class="votes">{[x?.rating_source, x?.vote_count ? `${count(x.vote_count)} votes` : null].filter(Boolean).join(" · ")}</span>
            {/if}
          </span>
        {/if}
        {#each genres as g (g)}<span class="genre">{g}</span>{/each}
        {#each s.badges ?? [] as b (b)}<span class="genre badge">{b}</span>{/each}
      </div>

      <div class="actions">
        <Button variant="shimmer" size="lg" icon="play_arrow" disabled={!playTarget} onclick={() => play(playTarget)}>{playLabel}</Button>
        <Button variant="glass" size="lg" icon={saved ? "check" : "add"} onclick={() => library.toggle(title)}>{saved ? "In My List" : "My List"}</Button>
        {#if trailerSrc}<Button variant="glass" size="lg" icon="smart_display" onclick={openTrailer}>Trailer</Button>{/if}
        {#if !episodic}<IconButton icon="download" label="Download" variant="glass" size={50} onclick={() => openDownload(title, { type: "movie" })} />{/if}
        <span class="rate"><RateButton {title} /></span>
        {#if s.kind === "anime"}
          <Segmented label="Audio" options={[["sub", "Sub"], ["dub", "Dub"]]} value={settings.audioMode} onchange={(v) => settings.setAudioMode(v)} />
        {/if}
      </div>
      {#if screening}
        <button class="theatre" onclick={() => nav.go({ name: "theatre" })}>
          <span class="live-dot" class:on={theatre.phase(screening) === "live"}></span>
          <span class="rx-icon">theaters</span>
          {theatre.phase(screening) === "live" ? "Live in Theatre now" : `In Theatre ${dayLabel(screening.starts_at, theatre.now).toLowerCase()}, ${clock(screening.starts_at)}`}
          <span class="rx-icon">arrow_forward</span>
        </button>
      {/if}
      {#if resuming && last}<span class="resume-hint"><span class="rx-icon">history</span>{formatLeft(last.duration - last.position)}</span>{/if}
      {#if finding && finder.ahead}
        <div class="where"><WhereToWatch {finding} onplay={(src) => play(playTarget, src)} /></div>
      {/if}
    </div>
  </div>

  {#if error}
    <div class="error">
      <span class="rx-icon">cloud_off</span>
      <p>Couldn't load the details: {error}</p>
      <Button variant="glass" icon="refresh" onclick={() => attempt++}>Try again</Button>
    </div>
  {/if}

  <div class="body">
    <div class="main">
      {#if s.overview}
        <BlurFade>
          <section>
            <h2>Story</h2>
            <p class="overview">{s.overview}</p>
          </section>
        </BlurFade>
      {/if}

      {#if !detail && !error}
        <div class="loading"><DotMatrix pattern="spiral" size={40} text="Loading" /></div>
      {:else if detail}
        {#if detail.seasons.length}
          <section class="episodes" in:fade={{ duration: 250 }}>
            <div class="ep-head">
              <h2>Episodes</h2>
              {#if detail.seasons.length > 1}
                <div class="seasons" role="tablist" aria-label="Seasons">
                  {#each detail.seasons as v (v.number)}
                    <button role="tab" aria-selected={v.number === season} class:on={v.number === season} onclick={() => (season = v.number)}>
                      {v.name ?? `Season ${v.number}`}
                    </button>
                  {/each}
                </div>
              {/if}
            </div>
            <div class="eps">
              {#key season}
                {#each episodes as ep, i (ep.number)}
                  <div
                    class="ep"
                    role="button"
                    tabindex="0"
                    in:fly={{ y: 8, opacity: 0, duration: 380, delay: Math.min(i, 12) * 30 }}
                    onclick={() => play({ type: "episode", season, episode: ep.number })}
                    onkeydown={(e) => (e.key === "Enter" || e.key === " ") && play({ type: "episode", season, episode: ep.number })}
                    onmouseenter={() => warm({ type: "episode", season, episode: ep.number })}
                    onmouseleave={() => clearTimeout(hoverTimer)}
                  >
                    <span class="thumb" style:background-image={ep.thumbnail ? `url("${ep.thumbnail}")` : undefined}>
                      <span class="num">{String(ep.number).padStart(2, "0")}</span>
                      <span class="ep-play"><span class="rx-icon">play_arrow</span></span>
                      {#if watched(ep.number) > 0}<span class="ep-bar"><span style:width="{watched(ep.number)}%"></span></span>{/if}
                    </span>
                    <span class="ep-text">
                      <strong>{ep.title ?? `Episode ${ep.number}`}</strong>
                      {#if ep.overview || ep.air_date}<span>{ep.overview ?? longDate(ep.air_date)}</span>{/if}
                    </span>
                    <IconButton
                      icon="download"
                      label="Download episode {ep.number}"
                      onclick={(e) => {
                        e.stopPropagation();
                        openDownload(title, { type: "episode", season, episode: ep.number }, detail ?? undefined);
                      }}
                    />
                  </div>
                {/each}
              {/key}
            </div>
          </section>
        {/if}

        {#if cast.length}
          <section in:fade={{ duration: 250 }}>
            <h2>Cast</h2>
            <div class="people">{#each cast as p, i (p.name + i)}{@render person(p)}{/each}</div>
          </section>
        {/if}

        {#if crew.length}
          <section in:fade={{ duration: 250 }}>
            <h2>{s.kind === "anime" ? "Staff" : "Crew"}</h2>
            <div class="people">{#each crew as p, i (p.name + i)}{@render person(p)}{/each}</div>
          </section>
        {/if}

        {#if detail.screenshots.length}
          <section in:fade={{ duration: 250 }}>
            <h2>Gallery</h2>
            <div class="gallery">
              {#each detail.screenshots as src, i (src)}
                <button class="shot" aria-label="Open image {i + 1}" onclick={() => openGallery(i)}>
                  <img {src} alt="" loading="lazy" decoding="async" />
                </button>
              {/each}
            </div>
          </section>
        {/if}

        {#if x?.keywords.length}
          <section in:fade={{ duration: 250 }}>
            <h2>{s.kind === "anime" ? "Tags" : "Keywords"}</h2>
            <div class="tags">{#each x.keywords as k (k)}<span class="tag">#{k}</span>{/each}</div>
          </section>
        {/if}
      {/if}
    </div>

    {#if detail && (facts.length || availableOn.length || links.length)}
      <aside class="side" in:fade={{ duration: 250 }}>
        <MagicCard>
          <div class="details">
            <h3>Details</h3>
            <dl>
              {#each facts as [label, value] (label)}
                <dt>{label}</dt>
                <dd>{value}</dd>
              {/each}
              {#if availableOn.length}
                <dt>Available on</dt>
                <dd class="on">
                  {#each availableOn as id (id)}<span class="on-item"><ProviderLogo {id} size={16} />{providerLabel(id)}</span>{/each}
                </dd>
              {/if}
            </dl>
            {#if links.length}
              <div class="links">
                {#each links as l (l.url)}
                  <button onclick={() => api.openExternal(l.url)}>{l.label}<span class="rx-icon">north_east</span></button>
                {/each}
              </div>
            {/if}
          </div>
        </MagicCard>
      </aside>
    {/if}
  </div>

  {#if x?.recommendations.length}
    <div class="more" in:fade={{ duration: 250 }}>
      <Rail title="More like this" icon="recommend">
        {#each x.recommendations as t (keyOf(t))}
          <Poster title={t} width={150} />
        {/each}
      </Rail>
    </div>
  {/if}

  <div class="bottom-ad"><AdSlot id="title" /></div>
</article>

{#snippet person(p: Person)}
  <div class="person">
    <span class="face">{#if p.photo}<img src={p.photo} alt="" loading="lazy" />{:else}{initials(p.name)}{/if}</span>
    <span class="person-name">{p.name}</span>
    {#if p.role}<span class="person-role">{p.role}</span>{/if}
  </div>
{/snippet}

<m3e-dialog bind:this={trailerDialog} dismissible onclosed={() => (trailerOpen = false)} class="trailer">
  <span slot="header">{s.name}: trailer</span>
  <div class="video">
    <!-- Only mounted while open, so closing the dialog stops playback. -->
    {#if trailerOpen && trailerSrc}
      <iframe src={trailerSrc} title="Trailer" allow="autoplay; encrypted-media; fullscreen" allowfullscreen></iframe>
    {/if}
  </div>
</m3e-dialog>

<m3e-dialog bind:this={galleryDialog} dismissible class="lightbox">
  <span slot="header">{s.name}</span>
  {#if detail?.screenshots.length}
    <div class="lightbox-body">
      <img src={detail.screenshots[galleryIndex]} alt="" />
      <div class="lightbox-nav">
        <m3e-icon-button
          variant="tonal"
          aria-label="Previous image"
          disabled={galleryIndex === 0}
          onclick={() => (galleryIndex = Math.max(0, galleryIndex - 1))}
        >
          <m3e-icon name="chevron_left"></m3e-icon>
        </m3e-icon-button>
        <span>{galleryIndex + 1} / {detail.screenshots.length}</span>
        <m3e-icon-button
          variant="tonal"
          aria-label="Next image"
          disabled={galleryIndex === detail.screenshots.length - 1}
          onclick={() => detail && (galleryIndex = Math.min(detail.screenshots.length - 1, galleryIndex + 1))}
        >
          <m3e-icon name="chevron_right"></m3e-icon>
        </m3e-icon-button>
      </div>
    </div>
  {/if}
</m3e-dialog>

<style>
  .rx-title {
    position: relative;
    padding-bottom: 48px;
    --hover: 0;
  }
  .banner {
    position: relative;
    height: clamp(360px, 52vh, 520px);
    border-radius: 28px;
    overflow: hidden;
    isolation: isolate;
    background: #09090d;
    box-shadow: 0 0 0 1px var(--rx-line);
  }
  .art {
    position: absolute;
    inset: -3%;
    background: center 22% / cover no-repeat;
    translate: calc((var(--mx-p, 0.5) - 0.5) * -14px) 0;
    transition: translate 1s var(--rx-ease);
  }
  .art.soft {
    filter: blur(36px) saturate(1.4);
    transform: scale(1.3);
    opacity: 0.7;
  }
  .scrim {
    position: absolute;
    inset: 0;
    background:
      linear-gradient(0deg, var(--rx-bg) 0%, rgb(4 4 6 / 70%) 30%, transparent 70%),
      linear-gradient(90deg, rgb(4 4 6 / 70%), transparent 60%);
  }
  .spot {
    position: absolute;
    inset: 0;
    background: radial-gradient(600px circle at var(--mx, 50%) var(--my, 30%), color-mix(in oklab, var(--rx-accent) 14%, transparent), transparent 60%);
    mix-blend-mode: screen;
    opacity: var(--hover);
    transition: opacity 500ms ease;
  }
  .head {
    position: relative;
    display: flex;
    gap: 34px;
    margin: -230px 40px 0;
    align-items: flex-end;
  }
  .poster-wrap {
    position: relative;
    flex: none;
    width: 210px;
    aspect-ratio: 2 / 3;
    border-radius: 18px;
    transition: transform 500ms var(--rx-ease);
  }
  .poster {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    border-radius: inherit;
    background: #121218 center / cover;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 12%),
      0 30px 60px -20px rgb(0 0 0 / 95%),
      0 0 60px -20px var(--rx-accent-glow);
    font: 700 34px/1 var(--rx-font);
  }
  .info {
    display: flex;
    flex-direction: column;
    gap: 14px;
    padding-bottom: 4px;
    min-width: 0;
  }
  .eyebrow {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    font: 500 11.5px/1 var(--rx-mono);
    color: var(--rx-muted);
  }
  .eyebrow span {
    padding: 5px 8px;
    border-radius: 7px;
    background: rgb(255 255 255 / 7%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 9%) inset;
    backdrop-filter: blur(10px);
  }
  .eyebrow .kind {
    color: #fff;
    background: color-mix(in oklab, var(--rx-accent) 45%, transparent);
  }
  .eyebrow .cert {
    color: #ffcf5a;
  }
  h1 {
    margin: 0;
    font: 720 clamp(40px, 5vw, 72px)/0.98 var(--rx-font);
    letter-spacing: -0.05em;
    text-wrap: balance;
    text-shadow: 0 12px 40px rgb(0 0 0 / 55%);
  }
  .tagline {
    margin: -4px 0 0;
    font-size: 17px;
    font-style: italic;
    color: var(--rx-muted);
  }
  .meta {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    align-items: center;
  }
  .score {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    padding: 5px 10px 5px 7px;
    border-radius: 9px;
    font-size: 13px;
    background: rgb(255 207 90 / 12%);
    box-shadow: 0 0 0 1px rgb(255 207 90 / 25%) inset;
    --rx-icon-size: 16px;
    --rx-icon-fill: 1;
  }
  .score .rx-icon {
    color: #ffcf5a;
  }
  .score b {
    font-weight: 650;
  }
  .votes {
    font: 400 11px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
  .genre {
    padding: 6px 10px;
    border-radius: 9px;
    font-size: 12.5px;
    color: var(--rx-ink);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .genre.badge {
    color: var(--rx-accent-2);
  }
  .actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
    margin-top: 4px;
  }
  .theatre {
    all: unset;
    align-self: flex-start;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 9px 12px;
    border-radius: 12px;
    cursor: pointer;
    font-size: 13px;
    background: linear-gradient(90deg, color-mix(in oklab, var(--rx-accent) 22%, transparent), var(--rx-fill));
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 40%, transparent) inset;
    --rx-icon-size: 17px;
  }
  .theatre:hover {
    background: linear-gradient(90deg, color-mix(in oklab, var(--rx-accent) 32%, transparent), var(--rx-fill-2));
  }
  .live-dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--rx-faint);
  }
  .live-dot.on {
    background: var(--rx-live);
    box-shadow: 0 0 10px var(--rx-live);
  }
  .resume-hint {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    font: 400 12px/1 var(--rx-mono);
    color: var(--rx-muted);
    --rx-icon-size: 15px;
  }
  .error {
    display: flex;
    align-items: center;
    gap: 14px;
    margin: 28px 40px 0;
    padding: 14px 16px;
    border-radius: 16px;
    background: color-mix(in oklab, var(--rx-danger) 9%, transparent);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-danger) 30%, transparent) inset;
  }
  .error p {
    flex: 1;
    margin: 0;
    color: var(--rx-muted);
  }
  .body {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 320px;
    gap: 36px;
    margin: 44px 40px 0;
    align-items: start;
  }
  .main {
    display: flex;
    flex-direction: column;
    gap: 40px;
    min-width: 0;
  }
  h2 {
    margin: 0 0 14px;
    font: 650 21px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .overview {
    margin: 0;
    max-width: 760px;
    font-size: 16px;
    line-height: 1.7;
    color: rgb(244 244 246 / 78%);
  }
  .loading {
    display: grid;
    place-items: center;
    padding: 48px 0;
  }
  .ep-head {
    display: flex;
    align-items: center;
    gap: 16px;
    flex-wrap: wrap;
    margin-bottom: 14px;
  }
  .ep-head h2 {
    margin: 0;
  }
  .seasons {
    display: flex;
    gap: 4px;
    padding: 4px;
    border-radius: 12px;
    overflow-x: auto;
    scrollbar-width: none;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .seasons button {
    all: unset;
    flex: none;
    padding: 7px 12px;
    border-radius: 9px;
    cursor: pointer;
    font-size: 13px;
    color: var(--rx-muted);
    transition:
      background 200ms ease,
      color 200ms ease;
  }
  .seasons button:hover {
    color: var(--rx-ink);
  }
  .seasons button.on {
    color: #fff;
    background: linear-gradient(180deg, rgb(255 255 255 / 14%), rgb(255 255 255 / 7%));
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
  }
  .eps {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .ep {
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 8px 10px 8px 8px;
    border-radius: 16px;
    cursor: pointer;
    transition:
      background 200ms ease,
      box-shadow 200ms ease;
  }
  .ep:hover,
  .ep:focus-visible {
    outline: none;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .thumb {
    position: relative;
    flex: none;
    width: 168px;
    aspect-ratio: 16 / 9;
    border-radius: 11px;
    overflow: hidden;
    background: #121218 center / cover;
    box-shadow: 0 0 0 1px rgb(255 255 255 / 8%) inset;
  }
  .num {
    position: absolute;
    left: 8px;
    bottom: 6px;
    font: 700 20px/1 var(--rx-mono);
    color: #fff;
    text-shadow: 0 2px 10px rgb(0 0 0 / 80%);
  }
  .ep-play {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    background: rgb(0 0 0 / 35%);
    opacity: 0;
    transition: opacity 200ms ease;
    --rx-icon-size: 34px;
    --rx-icon-fill: 1;
  }
  .ep:hover .ep-play {
    opacity: 1;
  }
  .ep-bar {
    position: absolute;
    left: 0;
    right: 0;
    bottom: 0;
    height: 3px;
    background: rgb(255 255 255 / 20%);
  }
  .ep-bar span {
    display: block;
    height: 100%;
    background: linear-gradient(90deg, var(--rx-accent), var(--rx-accent-2));
    box-shadow: 0 0 8px var(--rx-accent-glow);
  }
  .ep-text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 5px;
  }
  .ep-text strong {
    font-weight: 600;
    letter-spacing: -0.01em;
  }
  .ep-text span {
    font-size: 13px;
    line-height: 1.5;
    color: var(--rx-muted);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  .people {
    display: flex;
    gap: 18px;
    overflow-x: auto;
    scrollbar-width: none;
    padding: 4px 2px;
    mask-image: linear-gradient(90deg, #000 90%, transparent);
  }
  .person {
    flex: none;
    width: 92px;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
    text-align: center;
  }
  .face {
    display: grid;
    place-items: center;
    width: 76px;
    height: 76px;
    margin-bottom: 6px;
    border-radius: 50%;
    overflow: hidden;
    font-weight: 650;
    background: var(--rx-fill-2);
    box-shadow:
      0 0 0 1px var(--rx-line-2),
      0 10px 24px -12px rgb(0 0 0 / 90%);
    transition:
      box-shadow 300ms ease,
      transform 400ms var(--rx-ease);
  }
  .person:hover .face {
    transform: translateY(-3px);
    box-shadow:
      0 0 0 2px var(--rx-accent),
      0 12px 30px -10px var(--rx-accent-glow);
  }
  .face img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .person-name {
    font-size: 12.5px;
    font-weight: 560;
  }
  .person-role {
    font-size: 11.5px;
    color: var(--rx-faint);
  }
  .gallery {
    display: flex;
    gap: 12px;
    overflow-x: auto;
    scrollbar-width: none;
    padding: 4px 2px;
  }
  .shot {
    all: unset;
    flex: none;
    width: 300px;
    aspect-ratio: 16 / 9;
    border-radius: 14px;
    overflow: hidden;
    cursor: zoom-in;
    box-shadow: 0 0 0 1px var(--rx-line);
  }
  .shot img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: scale 600ms var(--rx-ease);
  }
  .shot:hover img {
    scale: 1.07;
  }
  .shot:focus-visible {
    outline: 2px solid var(--rx-accent);
  }
  .tags {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .tag {
    padding: 5px 9px;
    border-radius: 8px;
    font: 400 12px/1 var(--rx-mono);
    color: var(--rx-muted);
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .side {
    position: sticky;
    top: 12px;
  }
  .details {
    padding: 20px;
  }
  h3 {
    margin: 0 0 14px;
    font: 650 16px/1 var(--rx-font);
    letter-spacing: -0.02em;
  }
  dl {
    display: grid;
    grid-template-columns: auto 1fr;
    gap: 10px 14px;
    margin: 0;
    font-size: 13px;
  }
  dt {
    font: 400 11px/1.5 var(--rx-mono);
    text-transform: uppercase;
    letter-spacing: 0.04em;
    color: var(--rx-faint);
  }
  dd {
    margin: 0;
    color: var(--rx-ink);
  }
  dd.on {
    display: flex;
    flex-wrap: wrap;
    gap: 6px 12px;
  }
  .on-item {
    display: inline-flex;
    align-items: center;
    gap: 6px;
  }
  .links {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-top: 16px;
    padding-top: 16px;
    border-top: 1px solid var(--rx-line);
  }
  .links button {
    all: unset;
    display: inline-flex;
    align-items: center;
    gap: 4px;
    padding: 6px 10px;
    border-radius: 9px;
    cursor: pointer;
    font-size: 12.5px;
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 14px;
    transition: background 200ms ease;
  }
  .links button:hover {
    background: var(--rx-fill-3);
  }
  .more {
    margin: 48px 40px 0;
  }
  .bottom-ad {
    margin: 28px 40px 0;
  }
  .trailer {
    --m3e-dialog-max-width: min(960px, 92vw);
    --m3e-dialog-min-width: min(960px, 92vw);
  }
  .video {
    aspect-ratio: 16 / 9;
    border-radius: 16px;
    overflow: hidden;
    background: #000;
  }
  .video iframe {
    width: 100%;
    height: 100%;
    border: 0;
    display: block;
  }
  .lightbox {
    --m3e-dialog-max-width: min(1200px, 94vw);
    --m3e-dialog-min-width: min(1200px, 94vw);
  }
  .lightbox-body {
    display: flex;
    flex-direction: column;
    gap: 12px;
    align-items: center;
  }
  .lightbox-body img {
    width: 100%;
    max-height: 72vh;
    object-fit: contain;
    border-radius: 16px;
  }
  .lightbox-nav {
    display: flex;
    align-items: center;
    gap: 16px;
    font-size: 14px;
    font-variant-numeric: tabular-nums;
  }
  :global(:root:not([data-motion="full"])) .art {
    translate: none;
  }
  @media (max-width: 1150px) {
    .body {
      grid-template-columns: minmax(0, 1fr);
    }
    .side {
      position: static;
    }
    .poster-wrap {
      width: 160px;
    }
    .head {
      margin: -180px 28px 0;
    }
  }
</style>
