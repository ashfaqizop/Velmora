<script lang="ts">
  // Reimagined Home. The same rows as Material's Home (pages/Home.svelte);
  // Rail, Poster and Continue Watching switch to their Reimagined versions
  // by themselves. New here: the spotlight hero, glass collection chips and
  // a Top 10 row with big outlined numbers.
  import Hero from "./Hero.svelte";
  import Rail from "../../components/Rail.svelte";
  import Poster from "../../components/Poster.svelte";
  import ContinueCard from "../../components/ContinueCard.svelte";
  import SportsRail from "../../components/SportsRail.svelte";
  import AdSlot from "../../components/AdSlot.svelte";
  import TheatreCard from "../../components/theatre/TheatreCard.svelte";
  import Ripple from "../kit/Ripple.svelte";
  import Button from "../kit/Button.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import { onMount } from "svelte";
  import { sports } from "../../lib/live.svelte";
  import { feed, keyOf, library, nav } from "../../lib/state.svelte";
  import { trending } from "../../lib/trending.svelte";
  import { theatre } from "../../lib/theatre.svelte";
  import { spark } from "../kit/actions";

  onMount(() => {
    sports.load();
    trending.load();
    const timer = setInterval(() => sports.load(), 60_000);
    return () => clearInterval(timer);
  });

  const DOTS = ["#ff6b6b", "#ffb547", "#5ad17a", "#4fa3ff", "#a77bff", "#ff7ad9", "#3fd3c6", "#c792ea"];
  const ICONS: Record<string, string> = {
    trending_movies: "local_fire_department",
    trending_series: "tv",
    trending_anime: "animation",
    airing_today: "event_upcoming",
    hdhub_latest: "new_releases",
    kdrama: "favorite",
    hdhub_bollywood: "theaters",
    hdhub_south: "translate",
  };

  // The Top 10: what Velmora users play most, or the top trending films.
  const top = $derived((trending.items.length >= 4 ? trending.items : (feed.rail("trending_movies")?.items ?? [])).slice(0, 10));
  const topFromUsers = $derived(trending.items.length >= 4);
</script>

<div class="home">
  <Hero items={feed.spotlight} loading={feed.loading} />

  {#if feed.rails.length}
    <nav class="collections" aria-label="Collections">
      {#each feed.rails as rail, i (rail.id)}
        <button class="coll" onclick={() => nav.go({ name: "collection", id: rail.id })} use:spark style:--dot={DOTS[i % DOTS.length]}>
          <span class="dot"></span>{rail.title}<span class="n">{rail.items.length}</span>
        </button>
      {/each}
    </nav>
  {/if}

  {#if library.continueWatching.length}
    <Rail title="Continue watching" icon="resume">
      {#each library.continueWatching as entry (keyOf(entry.title))}
        <ContinueCard {entry} />
      {/each}
    </Rail>
  {/if}

  {#if top.length >= 4}
    <Rail title={topFromUsers ? "Top 10 on Velmora" : "Top 10 films today"} icon="trophy">
      {#each top as t, i (keyOf(t))}
        <div class="ranked">
          <span class="rank" aria-hidden="true">{i + 1}</span>
          <Poster title={t} width={150} />
        </div>
      {/each}
    </Rail>
  {/if}

  <SportsRail />

  {#if theatre.current.length}
    <Rail title="Tonight in Theatre" icon="theaters" onseeall={() => nav.go({ name: "theatre" })}>
      {#each theatre.current.slice(0, 8) as s (s.id)}
        <TheatreCard {s} />
      {/each}
    </Rail>
  {/if}

  {#if feed.loading}
    <Rail title="Trending movies" icon="local_fire_department" loading />
    <Rail title="Trending series" icon="tv" loading />
  {:else if feed.error || !feed.rails.length}
    <BlurFade>
      <div class="empty">
        <Ripple rings={6} base={120} step={70} />
        <DotMatrix pattern="blink" size={48} />
        <h2>Nothing to show yet</h2>
        <p>{feed.error ?? "None of the sources answered. Check your connection and try again."}</p>
        <Button variant="primary" icon="refresh" onclick={() => feed.load()}>Try again</Button>
      </div>
    </BlurFade>
  {:else}
    {#each feed.rails as rail, i (rail.id)}
      <Rail title={rail.title} icon={ICONS[rail.id] ?? "movie"} onseeall={() => nav.go({ name: "collection", id: rail.id })}>
        {#each rail.items as t (keyOf(t))}
          <Poster title={t} width={160} />
        {/each}
      </Rail>
      {#if i === 2}<AdSlot id="home" />{/if}
    {/each}
  {/if}
</div>

<style>
  .home {
    display: flex;
    flex-direction: column;
    gap: 40px;
    padding: 4px 0 48px;
  }
  .collections {
    display: flex;
    gap: 8px;
    margin-top: -18px;
    overflow-x: auto;
    scrollbar-width: none;
    padding: 2px;
    mask-image: linear-gradient(90deg, #000 92%, transparent);
  }
  .coll {
    all: unset;
    flex: none;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 8px 10px 8px 12px;
    border-radius: 12px;
    cursor: pointer;
    font: 520 13px/1 var(--rx-font);
    color: var(--rx-muted);
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      color 200ms ease,
      background 200ms ease,
      box-shadow 200ms ease,
      transform 300ms var(--rx-ease);
  }
  .coll:hover {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--dot) 45%, transparent) inset,
      0 0 22px -8px var(--dot);
    transform: translateY(-1px);
  }
  .coll:focus-visible {
    outline: 2px solid var(--rx-accent);
  }
  .dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: var(--dot);
    box-shadow: 0 0 10px 1px var(--dot);
  }
  .n {
    padding: 3px 6px;
    border-radius: 6px;
    font: 500 10.5px/1 var(--rx-mono);
    color: var(--rx-faint);
    background: var(--rx-fill);
  }
  /* Top 10: a huge outlined number peeking out from behind each poster. */
  .ranked {
    position: relative;
    flex: none;
    display: flex;
    align-items: flex-end;
    padding-left: 70px;
  }
  .ranked:first-child {
    padding-left: 58px;
  }
  .rank {
    position: absolute;
    left: 0;
    bottom: 34px;
    font: 800 168px/0.8 var(--rx-font);
    letter-spacing: -0.08em;
    color: transparent;
    -webkit-text-stroke: 2px rgb(255 255 255 / 30%);
    background: linear-gradient(180deg, rgb(255 255 255 / 14%), transparent 80%);
    -webkit-background-clip: text;
    background-clip: text;
    z-index: 0;
    pointer-events: none;
    transition: -webkit-text-stroke-color 300ms ease;
  }
  .ranked:hover .rank {
    -webkit-text-stroke-color: var(--rx-accent-2);
  }
  .ranked :global(.rx-poster) {
    position: relative;
    z-index: 1;
  }
  .empty {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 14px;
    padding: 72px 24px;
    text-align: center;
    border-radius: 28px;
    overflow: hidden;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .empty h2 {
    margin: 8px 0 0;
    font: 650 24px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .empty p {
    margin: 0 0 6px;
    max-width: 420px;
    color: var(--rx-muted);
  }
</style>
