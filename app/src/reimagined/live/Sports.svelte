<script lang="ts">
  // Reimagined Sports: live, upcoming and results, grouped by league, the
  // same data as pages/Sports.svelte. Live matches glow red.
  import { onMount } from "svelte";
  import MatchCard from "../../components/MatchCard.svelte";
  import AdSlot from "../../components/AdSlot.svelte";
  import LiveSwitch from "../../components/LiveSwitch.svelte";
  import { sports } from "../../lib/live.svelte";
  import { groupByLeague } from "../../lib/sports";
  import Heading from "../content/Heading.svelte";
  import Segmented from "../kit/Segmented.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import Button from "../kit/Button.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import BlurFade from "../kit/BlurFade.svelte";

  type Tab = "live" | "upcoming" | "results";
  let picked = $state<Tab | null>(null);
  const tab = $derived<Tab>(picked ?? (sports.live.length ? "live" : "upcoming"));
  const list = $derived(tab === "live" ? sports.live : tab === "upcoming" ? sports.upcoming : sports.results);
  const groups = $derived(groupByLeague(list));
  const count = (id: Tab) => (id === "live" ? sports.live.length : id === "upcoming" ? sports.upcoming.length : sports.results.length);
  const label = (id: Tab, name: string) => (count(id) ? `${name} · ${count(id)}` : name);
  const EMPTY: Record<Tab, string> = {
    live: "Nothing is in play right now.",
    upcoming: "No matches coming up in the next two days.",
    results: "No recent results.",
  };

  onMount(() => {
    sports.load();
  });
</script>

<div class="rx-sports">
  <Heading kicker={sports.live.length ? `${sports.live.length} live now` : "Scores"} live={sports.live.length > 0} icon="scoreboard" title="Sports" sub="Live scores, fixtures and results. Free sources run a few minutes behind.">
    {#snippet aside()}
      <LiveSwitch current="sports" />
      <IconButton icon="refresh" label="Refresh" variant="glass" disabled={sports.loading} onclick={() => sports.load(true)} />
    {/snippet}
  </Heading>

  <div class="tabs">
    <Segmented
      size="lg"
      label="Show"
      value={tab}
      onchange={(v) => (picked = v)}
      options={[
        ["live", label("live", "Live"), "radio_button_checked"],
        ["upcoming", label("upcoming", "Upcoming"), "event"],
        ["results", label("results", "Results"), "sports_score"],
      ]}
    />
    {#if sports.loading && sports.loaded}<DotMatrix pattern="radar" size={16} glow={false} />{/if}
  </div>

  {#if !sports.loaded}
    <div class="grid">
      {#each Array(8) as _, i (i)}<span class="ghost" style:animation-delay="{i * 80}ms"></span>{/each}
    </div>
  {:else if sports.failed}
    <div class="empty">
      <DotMatrix pattern="blink" size={40} />
      <h2>Scores didn't load</h2>
      <p>Check your connection, then try again.</p>
      <Button variant="glass" icon="refresh" onclick={() => sports.load(true)}>Try again</Button>
    </div>
  {:else if groups.length}
    {#each groups as g, i (g.id)}
      <section>
        <h2>
          <span class="badge">{#if g.badge}<img src={g.badge} alt="" loading="lazy" />{:else}<span class="rx-icon">emoji_events</span>{/if}</span>
          <span class="name">{g.name}</span>
          <span class="n">{g.matches.length}</span>
        </h2>
        <div class="grid">
          {#each g.matches as m, k (m.id)}
            <BlurFade delay={Math.min(k, 12) * 30} y={6}><MatchCard match={m} /></BlurFade>
          {/each}
        </div>
      </section>
      {#if i === 1 && groups.length > 2}<AdSlot id="sports" />{/if}
    {/each}
  {:else}
    <div class="empty">
      <span class="big-icon"><span class="rx-icon">sports_score</span></span>
      <h2>All quiet</h2>
      <p>{EMPTY[tab]}</p>
    </div>
  {/if}
</div>

<style>
  .rx-sports {
    display: flex;
    flex-direction: column;
    gap: 22px;
    padding-bottom: 40px;
    font-family: var(--rx-font);
  }
  .tabs {
    display: flex;
    align-items: center;
    gap: 14px;
  }
  section {
    display: flex;
    flex-direction: column;
    gap: 12px;
  }
  h2 {
    display: flex;
    align-items: center;
    gap: 12px;
    margin: 8px 0 0;
    font: 640 20px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .badge {
    display: grid;
    place-items: center;
    width: 34px;
    height: 34px;
    border-radius: 11px;
    color: var(--rx-accent-2);
    background: linear-gradient(180deg, rgb(255 255 255 / 10%), rgb(255 255 255 / 3%));
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 18px;
  }
  .badge img {
    width: 22px;
    height: 22px;
    object-fit: contain;
  }
  .n {
    padding: 3px 8px;
    border-radius: 99px;
    font: 500 11px/1 var(--rx-mono);
    color: var(--rx-faint);
    background: var(--rx-fill-2);
  }
  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
    gap: 12px;
  }
  .ghost {
    height: 140px;
    border-radius: 20px;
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
  .empty {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 10px;
    padding: 56px 16px;
    text-align: center;
  }
  .empty h2 {
    justify-content: center;
  }
  .empty p {
    margin: 0 0 6px;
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
