<script lang="ts">
  // Explore: charts, new releases, and moods and genres.
  import FeedView from "../../components/music/FeedView.svelte";
  import { nav } from "../../lib/state.svelte";
  import Tabs from "../../components/Tabs.svelte";

  let { tab = "charts" }: { tab?: "charts" | "new" | "moods" } = $props();

  const TABS = [
    { id: "charts", label: "Charts", icon: "leaderboard", browseId: "FEmusic_charts" },
    { id: "new", label: "New releases", icon: "auto_awesome", browseId: "FEmusic_new_releases" },
    { id: "moods", label: "Moods and genres", icon: "mood", browseId: "FEmusic_moods_and_genres" },
  ] as const;

  const current = $derived(TABS.find((t) => t.id === tab) ?? TABS[0]);
</script>

<div class="explore">
  <h1 class="display">Explore</h1>
  <Tabs
    class="tabs"
    label="Explore"
    tabs={TABS.map((t) => [t.id, t.label, t.icon])}
    value={current.id}
    onchange={(id) => nav.replace({ name: "music-explore", tab: id })}
  />
  {#key current.id}
    <FeedView browseId={current.browseId} />
  {/key}
</div>

<style>
  .explore {
    display: flex;
    flex-direction: column;
    gap: 20px;
  }
  h1 {
    margin: 8px 0 0;
    font-size: clamp(40px, 4.6vw, 64px);
    font-weight: 400;
    line-height: 1;
  }
  .explore :global(.tabs) {
    align-self: flex-start;
  }

  :global(html[data-ui="reimagined"]) h1 {
    font-family: var(--rx-font);
    font-weight: 700;
    letter-spacing: -0.055em;
    background: linear-gradient(180deg, #fff 30%, rgb(255 255 255 / 55%));
    -webkit-background-clip: text;
    background-clip: text;
    color: transparent;
    padding-bottom: 0.06em;
  }
</style>
