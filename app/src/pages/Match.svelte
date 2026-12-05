<script lang="ts">
  import { onMount } from "svelte";
  import * as api from "../lib/api";
  import WatchList from "../components/WatchList.svelte";
  import { hasScore, statusText, whenText } from "../lib/sports";
  import type { SportsMatch } from "../lib/types";
  import { ui } from "../lib/ui.svelte";
  import DotPattern from "../reimagined/kit/DotPattern.svelte";
  import BorderBeam from "../reimagined/kit/BorderBeam.svelte";

  let { match: initial }: { match: SportsMatch } = $props();

  // Start from the card's data, then refresh it from the source.
  let fresh = $state<SportsMatch | null>(null);
  const m = $derived(fresh ?? initial);
  const score = $derived(hasScore(m));
  const isLive = $derived(m.status === "live");

  onMount(() => {
    api
      .sportsLookup(initial.id)
      .then((x) => (fresh = x))
      .catch(() => {});
  });
</script>

{#snippet side(name: string, badge: string | undefined, goals: number | undefined)}
  <div class="side">
    <span class="badge">
      <span class="initial">{name.trim().charAt(0).toUpperCase()}</span>
      {#if badge}<img src={badge} alt="" onerror={(e) => ((e.currentTarget as HTMLImageElement).style.display = "none")} />{/if}
    </span>
    <strong>{name}</strong>
    {#if score}<span class="goals">{goals ?? 0}</span>{/if}
  </div>
{/snippet}

<div class="page">
  <section class="score">
    {#if ui.reimagined}
      <DotPattern gap={18} mask="radial-gradient(ellipse 60% 80% at 50% 50%, #000 10%, transparent 75%)" />
      <BorderBeam size={200} duration={9} from={isLive ? "var(--rx-live)" : "var(--rx-accent)"} />
    {/if}
    <div class="league">
      {#if m.league.badge}<img src={m.league.badge} alt="" />{/if}
      <span>{m.league.name || m.sport}</span>
      {#if m.round}<span class="round">· {m.round}</span>{/if}
    </div>

    {#if m.home && m.away}
      <div class="board">
        {@render side(m.home.name, m.home.badge, m.home_score)}
        <div class="mid">
          <span class="status" class:live={isLive}>{#if isLive}<i></i>{/if}{statusText(m)}</span>
          {#if m.status === "upcoming"}<span class="when">{whenText(m)}</span>{/if}
        </div>
        {@render side(m.away.name, m.away.badge, m.away_score)}
      </div>
    {:else}
      <m3e-heading variant="headline" size="large" level={1} class="event">{m.title}</m3e-heading>
      <div class="mid"><span class="status" class:live={isLive}>{statusText(m)}</span><span class="when">{whenText(m)}</span></div>
    {/if}

    <div class="meta">
      {#if m.venue}<span><m3e-icon name="location_on"></m3e-icon>{m.venue}</span>{/if}
      {#if m.status !== "upcoming" && m.kickoff}<span><m3e-icon name="schedule"></m3e-icon>{whenText(m)}</span>{/if}
      <span><m3e-icon name="sports"></m3e-icon>{m.sport}</span>
    </div>
    <p class="fine">Scores can run a few minutes behind.</p>
  </section>

  <section class="watch">
    <WatchList match={initial} />
  </section>
</div>

<style>
  .page {
    display: flex;
    flex-direction: column;
    gap: 22px;
    padding-bottom: 32px;
    max-width: 880px;
  }
  .score {
    display: flex;
    flex-direction: column;
    gap: 18px;
    padding: 26px;
    border-radius: 30px;
    background:
      radial-gradient(80% 120% at 0% 0%, color-mix(in srgb, var(--md-sys-color-primary) 22%, transparent), transparent 60%),
      var(--md-sys-color-surface-container);
  }
  .league {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 14px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .league img {
    width: 22px;
    height: 22px;
    object-fit: contain;
  }
  .board {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
    align-items: center;
    gap: 12px;
  }
  .side {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 10px;
    text-align: center;
  }
  .side strong {
    font-family: var(--app-display-font);
    font-weight: 400;
    font-size: 26px;
    line-height: 1.1;
  }
  .badge {
    position: relative;
    display: grid;
    place-items: center;
    overflow: hidden;
    background: var(--md-sys-color-secondary-container);
    color: var(--md-sys-color-on-secondary-container);
  }
  .badge {
    width: 84px;
    height: 84px;
    border-radius: 50%;
    font-size: 36px;
    font-weight: 700;
  }
  .badge img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: contain;
    padding: 8px;
    background: var(--md-sys-color-surface-container);
  }
  .goals {
    font-family: var(--app-display-font);
    font-size: 64px;
    line-height: 1;
    font-variant-numeric: tabular-nums;
  }
  .mid {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
  }
  .status {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 4px 12px;
    border-radius: 999px;
    font-size: 13px;
    font-weight: 700;
    background: var(--md-sys-color-surface-container-highest);
  }
  .status.live {
    color: #ff8a92;
    background: rgb(255 59 71 / 18%);
  }
  .status i {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #ff3b47;
    box-shadow: 0 0 0 0 rgb(255 59 71 / 60%);
    animation: pulse 1.6s infinite;
  }
  @keyframes pulse {
    to {
      box-shadow: 0 0 0 8px rgb(255 59 71 / 0%);
    }
  }
  .when {
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .meta {
    display: flex;
    flex-wrap: wrap;
    gap: 8px 20px;
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .meta span {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    --m3e-icon-size: 18px;
  }
  .fine {
    margin: 0;
    font-size: 12px;
    color: var(--md-sys-color-on-surface-variant);
    opacity: 0.8;
  }
  @media (max-width: 700px) {
    .badge {
      width: 60px;
      height: 60px;
      font-size: 26px;
    }
    .side strong {
      font-size: 20px;
    }
    .goals {
      font-size: 44px;
    }
  }

  /* Reimagined: a glass scoreboard, mono numbers that glow. */
  :global(html[data-ui="reimagined"]) .page {
    font-family: var(--rx-font);
    max-width: 960px;
  }
  :global(html[data-ui="reimagined"]) .score {
    position: relative;
    isolation: isolate;
    overflow: hidden;
    padding: 30px;
    border-radius: var(--rx-r-xl);
    background:
      radial-gradient(60% 100% at 50% 0%, var(--rx-accent-soft), transparent 70%),
      linear-gradient(180deg, rgb(255 255 255 / 5%), rgb(255 255 255 / 2%));
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      var(--rx-shadow);
  }
  :global(html[data-ui="reimagined"]) .score:has(.status.live) {
    background:
      radial-gradient(60% 100% at 50% 0%, rgb(255 59 92 / 16%), transparent 70%),
      linear-gradient(180deg, rgb(255 255 255 / 5%), rgb(255 255 255 / 2%));
  }
  :global(html[data-ui="reimagined"]) .score :global(.dots) {
    z-index: -1;
    opacity: 0.3;
  }
  :global(html[data-ui="reimagined"]) .league {
    justify-content: center;
    font: 500 12px/1 var(--rx-mono);
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--rx-muted);
  }
  :global(html[data-ui="reimagined"]) .side strong {
    font: 680 24px/1.1 var(--rx-font);
    letter-spacing: -0.035em;
  }
  :global(html[data-ui="reimagined"]) .badge {
    color: var(--rx-accent-2);
    background: radial-gradient(circle at 50% 30%, rgb(255 255 255 / 12%), rgb(255 255 255 / 3%));
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 20px 40px -18px rgb(0 0 0 / 95%),
      0 0 50px -16px var(--rx-accent-glow);
  }
  :global(html[data-ui="reimagined"]) .badge img {
    background: transparent;
    padding: 12px;
  }
  :global(html[data-ui="reimagined"]) .goals {
    font: 600 72px/1 var(--rx-mono);
    letter-spacing: -0.06em;
    color: #fff;
    text-shadow: 0 0 30px var(--rx-accent-glow);
  }
  :global(html[data-ui="reimagined"]) .status {
    font: 600 12px/1.5 var(--rx-mono);
    letter-spacing: 0.04em;
    padding: 6px 14px;
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  :global(html[data-ui="reimagined"]) .status.live {
    color: #ffb3bf;
    background: rgb(255 59 92 / 18%);
    box-shadow:
      0 0 0 1px rgb(255 59 92 / 45%) inset,
      0 0 24px -6px var(--rx-live);
  }
  :global(html[data-ui="reimagined"]) .when,
  :global(html[data-ui="reimagined"]) .fine {
    font-family: var(--rx-mono);
    font-size: 12px;
    color: var(--rx-faint);
  }
  :global(html[data-ui="reimagined"]) .meta {
    justify-content: center;
    color: var(--rx-muted);
  }
  :global(html[data-ui="reimagined"]) .meta span {
    padding: 6px 12px;
    border-radius: 99px;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  :global(html[data-ui="reimagined"]) .fine {
    text-align: center;
  }
</style>
