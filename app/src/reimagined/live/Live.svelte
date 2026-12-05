<script lang="ts">
  // Reimagined Live TV. Same channel list and filters as pages/Live.svelte:
  // a glass search with the country beside it, category chips with icons,
  // and the channels as glass tiles.
  import { onMount } from "svelte";
  import LiveSwitch from "../../components/LiveSwitch.svelte";
  import ChannelCard from "../../components/ChannelCard.svelte";
  import AdSlot from "../../components/AdSlot.svelte";
  import * as api from "../../lib/api";
  import { live, sports } from "../../lib/live.svelte";
  import type { Facet, TvChannel } from "../../lib/types";
  import Heading from "../content/Heading.svelte";
  import Button from "../kit/Button.svelte";
  import Select from "../kit/Select.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import NumberTicker from "../kit/NumberTicker.svelte";
  import BlurFade from "../kit/BlurFade.svelte";

  const PAGE = 60;
  const FEATURED = ["sports", "news", "movies", "music", "kids", "documentary", "entertainment"];
  const ICONS: Record<string, string> = {
    sports: "sports_soccer",
    news: "newspaper",
    movies: "movie",
    music: "music_note",
    kids: "child_care",
    documentary: "travel_explore",
    entertainment: "theater_comedy",
  };

  let text = $state("");
  let country = $state(sports.region);
  let category = $state("");
  let favoritesOnly = $state(false);
  let limit = $state(PAGE);

  let items = $state<TvChannel[]>([]);
  let total = $state(0);
  let loading = $state(true);
  let error = $state<string | null>(null);
  let countries = $state<Facet[]>([]);
  let categories = $state<Facet[]>([]);
  let attempt = $state(0);
  let run = 0;

  const chips = $derived(FEATURED.map((id) => categories.find((c) => c.id === id)).filter((c): c is Facet => !!c));
  const favorites = $derived(live.favorites.filter((f) => !text.trim() || f.name.toLowerCase().includes(text.trim().toLowerCase())));

  onMount(() => {
    Promise.all([api.tvCountries(), api.tvCategories()])
      .then(([co, ca]) => {
        countries = co.slice(0, 120);
        categories = ca;
      })
      .catch(() => {});
  });

  $effect(() => {
    const query = { country: country || undefined, category: category || undefined, text: text.trim() || undefined, offset: 0, limit };
    void attempt;
    if (favoritesOnly) return;
    const mine = ++run;
    loading = true;
    error = null;
    const timer = setTimeout(
      () => {
        api
          .tvChannels(query)
          .then((p) => {
            if (mine !== run) return;
            items = p.items;
            total = p.total;
          })
          .catch((e) => mine === run && (error = String(e)))
          .finally(() => mine === run && (loading = false));
      },
      query.text ? 250 : 0,
    );
    return () => clearTimeout(timer);
  });

  const pick = (id: string) => {
    favoritesOnly = false;
    category = category === id ? "" : id;
  };
</script>

<div class="rx-live">
  <Heading kicker="On air" live title="Live TV" sub="Channels from a public playlist. Velmora hosts none of them, and some may not play.">
    {#snippet aside()}<LiveSwitch current="live" />{/snippet}
  </Heading>

  <div class="controls">
    <label class="search">
      <span class="rx-icon">search</span>
      <input type="search" placeholder="Search channels" autocomplete="off" spellcheck="false" bind:value={text} />
      {#if loading && !favoritesOnly}<DotMatrix pattern="radar" size={14} glow={false} />{/if}
    </label>
    <div class="country">
      <Select
        label="Country"
        icon="public"
        value={country}
        options={[["", "All countries"], ...countries.map((c) => [c.id, `${c.name} (${c.count})`] as [string, string])]}
        onchange={(v) => (country = v)}
      />
    </div>
  </div>

  <div class="chips" role="group" aria-label="Categories">
    <button class="chip fav" class:on={favoritesOnly} onclick={() => (favoritesOnly = !favoritesOnly)}>
      <span class="rx-icon">favorite</span>Favorites<span class="n">{live.favorites.length}</span>
    </button>
    <span class="sep" aria-hidden="true"></span>
    {#each chips as c (c.id)}
      <button class="chip" class:on={category === c.id && !favoritesOnly} onclick={() => pick(c.id)}>
        <span class="rx-icon">{ICONS[c.id] ?? "tv"}</span>{c.name}
      </button>
    {/each}
  </div>

  {#if favoritesOnly}
    {#if favorites.length}
      <div class="grid">
        {#each favorites as f (f.id)}<ChannelCard channel={f} onopen={() => live.playById(f.id)} />{/each}
      </div>
    {:else}
      <div class="empty">
        <span class="big-icon"><span class="rx-icon">favorite</span></span>
        <h2>No favorites yet</h2>
        <p>Tap the heart on a channel to keep it here.</p>
      </div>
    {/if}
  {:else if error}
    <div class="empty">
      <DotMatrix pattern="blink" size={40} />
      <h2>The channel list didn't load</h2>
      <p>{error}</p>
      <Button variant="glass" icon="refresh" onclick={() => attempt++}>Try again</Button>
    </div>
  {:else if loading && !items.length}
    <div class="loading">
      <DotMatrix pattern="scan" size={32} label="Loading channels" />
      <p>Loading the channel list. The first time can take a few seconds.</p>
    </div>
    <div class="grid">
      {#each Array(12) as _, i (i)}<span class="ghost" style:animation-delay="{i * 70}ms"></span>{/each}
    </div>
  {:else if items.length}
    <p class="count"><strong><NumberTicker value={total} /></strong> {total === 1 ? "channel" : "channels"}</p>
    <div class="grid">
      {#each items as c, i (c.id)}
        <BlurFade delay={Math.min(i, 24) * 18} y={6}><ChannelCard channel={c} onopen={() => live.play(c)} /></BlurFade>
      {/each}
    </div>
    {#if items.length >= 24}<AdSlot id="live" />{/if}
    {#if items.length < total}
      <div class="more"><Button variant="glass" icon="expand_more" onclick={() => (limit += PAGE)}>Show more</Button></div>
    {/if}
  {:else}
    <div class="empty">
      <span class="big-icon"><span class="rx-icon">search_off</span></span>
      <h2>No channels found</h2>
      <p>Try another country or category, or clear the search.</p>
    </div>
  {/if}
</div>

<style>
  .rx-live {
    display: flex;
    flex-direction: column;
    gap: 20px;
    padding-bottom: 40px;
    font-family: var(--rx-font);
  }
  .controls {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
  }
  .search {
    position: relative;
    display: flex;
    align-items: center;
    gap: 10px;
    height: 48px;
    padding: 0 16px;
    border-radius: 16px;
    color: var(--rx-muted);
    background: var(--rx-glass);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 12px 30px -20px rgb(0 0 0 / 90%);
    backdrop-filter: var(--rx-blur);
    transition: box-shadow 200ms ease;
    --rx-icon-size: 20px;
  }
  .search:focus-within {
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 60%, transparent) inset,
      0 0 0 4px var(--rx-accent-soft);
  }
  .search {
    flex: 1 1 320px;
  }
  .country {
    flex: 0 1 280px;
    min-width: 0;
  }
  .country :global(.field) {
    width: 100%;
    height: 48px;
    padding: 0 12px 0 16px;
    border-radius: 16px;
    background: var(--rx-glass);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 12px 30px -20px rgb(0 0 0 / 90%);
    backdrop-filter: var(--rx-blur);
    --rx-icon-size: 20px;
  }
  input {
    all: unset;
    flex: 1;
    min-width: 0;
    font: 500 14.5px/1 var(--rx-font);
    color: var(--rx-ink);
  }
  input::placeholder {
    color: var(--rx-faint);
  }
  .chips {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
  }
  .sep {
    width: 1px;
    height: 22px;
    margin: 0 4px;
    background: var(--rx-line-2);
  }
  .chip {
    all: unset;
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 8px 14px 8px 11px;
    border-radius: 99px;
    cursor: pointer;
    font: 560 13px/1 var(--rx-font);
    color: var(--rx-muted);
    background: rgb(255 255 255 / 4%);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      color 180ms ease,
      background 200ms ease,
      box-shadow 220ms ease;
    --rx-icon-size: 17px;
  }
  .chip:hover {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
  }
  .chip.on {
    color: #fff;
    background: linear-gradient(180deg, color-mix(in oklab, var(--rx-accent) 45%, transparent), color-mix(in oklab, var(--rx-accent) 25%, transparent));
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 70%, transparent) inset,
      0 8px 22px -10px var(--rx-accent-glow);
    --rx-icon-fill: 1;
  }
  .chip.fav.on {
    background: linear-gradient(180deg, rgb(255 90 138 / 40%), rgb(255 90 138 / 20%));
    box-shadow:
      0 0 0 1px rgb(255 90 138 / 60%) inset,
      0 8px 22px -10px rgb(255 90 138 / 70%);
  }
  .n {
    padding: 2px 6px;
    border-radius: 99px;
    font: 500 10.5px/1.2 var(--rx-mono);
    background: rgb(255 255 255 / 8%);
  }
  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
    gap: 10px;
  }
  .count {
    margin: 0;
    font: 500 12px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
  .count strong {
    color: var(--rx-ink);
    font-weight: 600;
  }
  .loading {
    display: flex;
    align-items: center;
    gap: 14px;
    color: var(--rx-muted);
    font-size: 13.5px;
  }
  .loading p {
    margin: 0;
  }
  .ghost {
    height: 80px;
    border-radius: 18px;
    background:
      linear-gradient(100deg, transparent 30%, rgb(255 255 255 / 6%) 50%, transparent 70%) 0 0 / 250% 100%,
      rgb(255 255 255 / 3.5%);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    animation: rx-shimmer 1.6s ease-in-out infinite;
  }
  @keyframes rx-shimmer {
    from {
      background-position: 120% 0, 0 0;
    }
    to {
      background-position: -120% 0, 0 0;
    }
  }
  .more {
    display: flex;
    justify-content: center;
    padding-top: 6px;
  }
  .empty {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 10px;
    padding: 56px 16px;
    text-align: center;
  }
  .empty h2 {
    margin: 8px 0 0;
    font: 640 22px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .empty p {
    margin: 0 0 6px;
    max-width: 46ch;
    color: var(--rx-muted);
  }
  .big-icon {
    display: grid;
    place-items: center;
    width: 72px;
    height: 72px;
    border-radius: 22px;
    color: var(--rx-accent-2);
    background: linear-gradient(180deg, rgb(255 255 255 / 8%), rgb(255 255 255 / 2%));
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 0 40px -10px var(--rx-accent-glow);
    --rx-icon-size: 32px;
  }
  :global(:root:not([data-motion="full"])) .ghost {
    animation: none;
  }
</style>
