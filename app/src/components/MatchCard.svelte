<script lang="ts">
  import { nav } from "../lib/state.svelte";
  import { hasScore, statusText, whenText } from "../lib/sports";
  import type { SportsMatch } from "../lib/types";

  // One match: league, status, both teams and the score.
  let { match, width }: { match: SportsMatch; width?: number } = $props();

  const isLive = $derived(match.status === "live");
  const score = $derived(hasScore(match));
  const lead = $derived.by(() => {
    if (!score) return null;
    const [h, a] = [match.home_score ?? 0, match.away_score ?? 0];
    return h === a ? null : h > a ? "home" : "away";
  });
</script>

{#snippet team(name: string, badge: string | undefined, goals: number | undefined, leading: boolean)}
  <div class="team" class:leading>
    <span class="badge">
      <span class="initial">{name.trim().charAt(0).toUpperCase()}</span>
      {#if badge}
        <img src={badge} alt="" loading="lazy" onerror={(e) => ((e.currentTarget as HTMLImageElement).style.display = "none")} />
      {/if}
    </span>
    <span class="name">{name}</span>
    {#if score}<b class="goals">{goals ?? 0}</b>{/if}
  </div>
{/snippet}

<button class="match" style:width={width ? `${width}px` : undefined} onclick={() => nav.go({ name: "match", match })}>
  <header>
    <span class="league">
      {#if match.league.badge}<img src={match.league.badge} alt="" loading="lazy" />{/if}
      <span>{match.league.name || match.sport}</span>
    </span>
    <span class="status" class:live={isLive}>
      {#if isLive}<i></i>{/if}{statusText(match)}
    </span>
  </header>

  {#if match.home && match.away}
    <div class="teams">
      {@render team(match.home.name, match.home.badge, match.home_score, lead === "home")}
      {@render team(match.away.name, match.away.badge, match.away_score, lead === "away")}
    </div>
  {:else}
    <div class="event">{match.title}</div>
  {/if}

  <footer>{match.status === "upcoming" || match.status === "postponed" ? whenText(match) : (match.round ?? match.sport)}</footer>
</button>

<style>
  .match {
    all: unset;
    box-sizing: border-box;
    display: flex;
    flex-direction: column;
    gap: 12px;
    padding: 14px 16px;
    min-width: 0;
    border-radius: 22px;
    cursor: pointer;
    background: var(--md-sys-color-surface-container);
    transition:
      background 0.2s,
      transform 0.25s cubic-bezier(0.2, 0.7, 0.2, 1);
  }
  .match:hover,
  .match:focus-visible {
    background: var(--md-sys-color-surface-container-high);
    transform: translateY(-2px);
  }
  .match:focus-visible {
    outline: 2px solid var(--md-sys-color-primary);
  }
  header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    font-size: 12px;
  }
  .league {
    min-width: 0;
    display: inline-flex;
    align-items: center;
    gap: 6px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .league span {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .league img {
    width: 16px;
    height: 16px;
    object-fit: contain;
  }
  .status {
    flex: none;
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 2px 9px;
    border-radius: 999px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    background: var(--md-sys-color-surface-container-highest);
  }
  .status.live {
    color: #ff8a92;
    background: rgb(255 59 71 / 18%);
    letter-spacing: 0.05em;
  }
  .status i {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: #ff3b47;
    box-shadow: 0 0 0 0 rgb(255 59 71 / 60%);
    animation: pulse 1.6s infinite;
  }
  @keyframes pulse {
    to {
      box-shadow: 0 0 0 7px rgb(255 59 71 / 0%);
    }
  }
  .teams {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .team {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
    color: var(--md-sys-color-on-surface-variant);
  }
  .team.leading {
    color: var(--md-sys-color-on-surface);
  }
  .badge {
    position: relative;
    flex: none;
    width: 28px;
    height: 28px;
    border-radius: 50%;
    display: grid;
    place-items: center;
    overflow: hidden;
    background: var(--md-sys-color-secondary-container);
    color: var(--md-sys-color-on-secondary-container);
    font-size: 13px;
    font-weight: 700;
  }
  .badge img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: contain;
    padding: 2px;
    background: var(--md-sys-color-surface-container);
  }
  .name {
    flex: 1;
    min-width: 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    font-weight: 600;
  }
  .goals {
    font-size: 18px;
    font-variant-numeric: tabular-nums;
  }
  .event {
    font-family: var(--app-display-font);
    font-size: 22px;
    line-height: 1.15;
  }
  footer {
    font-size: 12px;
    color: var(--md-sys-color-on-surface-variant);
  }

  /* Reimagined: glass, mono scores, and a red glow with a sweep for live games. */
  :global(html[data-ui="reimagined"]) .match {
    position: relative;
    overflow: hidden;
    isolation: isolate;
    border-radius: 20px;
    font-family: var(--rx-font);
    background: linear-gradient(180deg, rgb(255 255 255 / 5%), rgb(255 255 255 / 2%));
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      box-shadow 240ms ease,
      transform 300ms var(--rx-ease);
  }
  :global(html[data-ui="reimagined"]) .match:hover,
  :global(html[data-ui="reimagined"]) .match:focus-visible {
    background: linear-gradient(180deg, rgb(255 255 255 / 8%), rgb(255 255 255 / 3%));
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 20px 40px -22px rgb(0 0 0 / 95%);
  }
  :global(html[data-ui="reimagined"]) .match:has(.status.live) {
    background: linear-gradient(160deg, rgb(255 59 92 / 12%), rgb(255 255 255 / 2%) 60%);
    box-shadow:
      0 0 0 1px rgb(255 59 92 / 32%) inset,
      0 0 36px -18px var(--rx-live);
  }
  :global(html[data-ui="reimagined"]) .match:has(.status.live)::after {
    content: "";
    position: absolute;
    inset: 0;
    z-index: -1;
    background: linear-gradient(100deg, transparent 35%, rgb(255 59 92 / 10%) 50%, transparent 65%) 0 0 / 250% 100%;
    animation: rx-sweep 3.2s linear infinite;
  }
  @keyframes rx-sweep {
    from {
      background-position: 120% 0;
    }
    to {
      background-position: -120% 0;
    }
  }
  :global(html[data-ui="reimagined"]) .league {
    font: 500 11px/1 var(--rx-mono);
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--rx-faint);
  }
  :global(html[data-ui="reimagined"]) .status {
    font: 600 11px/1.5 var(--rx-mono);
    color: var(--rx-muted);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  :global(html[data-ui="reimagined"]) .status.live {
    color: #ffb3bf;
    background: rgb(255 59 92 / 18%);
    box-shadow: 0 0 0 1px rgb(255 59 92 / 40%) inset;
  }
  :global(html[data-ui="reimagined"]) .team {
    color: var(--rx-muted);
  }
  :global(html[data-ui="reimagined"]) .team.leading {
    color: var(--rx-ink);
  }
  :global(html[data-ui="reimagined"]) .badge {
    color: var(--rx-accent-2);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  :global(html[data-ui="reimagined"]) .badge img {
    background: transparent;
  }
  :global(html[data-ui="reimagined"]) .goals {
    font: 600 20px/1 var(--rx-mono);
    letter-spacing: -0.04em;
  }
  :global(html[data-ui="reimagined"]) .team.leading .goals {
    color: #fff;
    text-shadow: 0 0 14px var(--rx-accent-glow);
  }
  :global(html[data-ui="reimagined"]) .event {
    font: 680 20px/1.15 var(--rx-font);
    letter-spacing: -0.03em;
  }
  :global(html[data-ui="reimagined"]) footer {
    font: 500 11.5px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
  :global(:root:not([data-motion="full"])) .match::after {
    animation: none;
  }
</style>
