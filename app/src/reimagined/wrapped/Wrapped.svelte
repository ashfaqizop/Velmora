<script lang="ts">
  // The Wrapped space: Wrapped (music) and That's a Wrap (watching), each for
  // a week, a month, a year or all time. It takes the whole window (no top
  // bar, no Dock) and fades in over its own background. The profile window
  // holds the summary; the story and the share cards build on it.
  import { onMount, untrack } from "svelte";
  import { fade, fly, scale } from "svelte/transition";
  import { getCurrentWindow } from "@tauri-apps/api/window";
  import Heatwave from "../kit/Heatwave.svelte";
  import Silk from "../kit/Silk.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import NumberTicker from "../kit/NumberTicker.svelte";
  import GradientText from "../kit/GradientText.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import Button from "../kit/Button.svelte";
  import Story from "./Story.svelte";
  import ExportMenu from "./ExportMenu.svelte";
  import PresetPicker from "./PresetPicker.svelte";
  import { choosePreset, presetFor, type Preset } from "../../lib/wrapped/presets";
  import { buildStory } from "../../lib/wrapped/story";
  import Avatar from "../../components/Avatar.svelte";
  import { account } from "../../lib/account.svelte";
  import { nav } from "../../lib/state.svelte";
  import { ANIMALS } from "../../lib/avatars";
  import { spring } from "../../lib/motion.svelte";
  import * as api from "../../lib/api";
  import { previous, rangeOf, statsFor, type Period, type Range, type Side, type Stats } from "../../lib/wrapped/stats";

  let { side: first = "music" }: { side?: Side } = $props();

  let side = $state<Side>(untrack(() => first));
  let period = $state<Period>("week");
  /** A past Wrapped picked from "Earlier"; null = the newest. */
  let picked = $state<Range | null>(null);
  let range = $state<Range | null>(null);
  let stats = $state<Stats | null>(null);
  let earlier = $state<Range[]>([]);
  let loading = $state(true);
  let problem = $state<string | null>(null);
  let shown = $state(false);
  let preset = $state<Preset | null>(null);
  let story = $state(false);
  let exporting = $state(false);
  let picking = $state(false);

  const win = getCurrentWindow();
  const PERIODS: [Period, string][] = [
    ["week", "Weekly"],
    ["month", "Monthly"],
    ["year", "Yearly"],
    ["all", "All time"],
  ];
  const NOUN: Record<Period, string> = { week: "week", month: "month", year: "year", all: "time with Velmora" };
  /** A finished period settles two days after it ends (sync from other PCs), then it's kept as it was. */
  const SETTLE = 2 * 86_400_000;

  const who = $derived(account.profile);
  const avatar = $derived(who?.avatar || ANIMALS[0].id);
  const me = $derived({ avatar, name: who?.display_name || "You", username: who?.username });
  const brand = $derived(side === "music" ? "Wrapped" : "That's a Wrap");
  const cards = $derived(stats ? buildStory(stats) : []);

  function pick(p: Preset) {
    preset = p;
    if (range) choosePreset(side, range.key, p);
  }

  async function statsOf(s: Side, r: Range): Promise<Stats> {
    const id = `stats:${s}:${r.key}`;
    const final = !r.live && r.to + SETTLE < Date.now();
    if (final) {
      const saved = await api.wrappedStoryGet<Stats>(id).catch(() => null);
      if (saved) return saved;
    }
    const fresh = await statsFor(s, r);
    if (final) api.wrappedStoryPut(id, $state.snapshot(fresh)).catch(() => {});
    return fresh;
  }

  let ticket = 0;
  async function load() {
    const mine = ++ticket;
    loading = true;
    problem = null;
    try {
      const r = picked ?? (await rangeOf(side, period));
      const s = await statsOf(side, r);
      if (mine !== ticket) return;
      const p = await presetFor(side, r.key);
      if (mine !== ticket) return;
      range = r;
      stats = s;
      preset = p;
      loading = false;
      earlier = await earlierOf(side, picked ?? r);
    } catch (e) {
      if (mine !== ticket) return;
      problem = (e as Error).message || "Couldn't put this together.";
      loading = false;
    }
  }

  /** The six Wrappeds of this period before the newest one that have something in them. */
  async function earlierOf(s: Side, newest: Range): Promise<Range[]> {
    if (newest.period === "all") return [];
    const base = picked ? await rangeOf(s, newest.period) : newest;
    const out: Range[] = [];
    let r = previous(base);
    for (let i = 0; r && i < 12 && out.length < 6; i++, r = previous(r)) {
      const any = await api.wrappedEvents(s, r.from, r.to).catch(() => []);
      if (any.length) out.push(r);
    }
    return out;
  }

  function setSide(s: Side) {
    if (s === side) return;
    side = s;
    picked = null;
    load();
  }

  function setPeriod(p: Period) {
    period = p;
    picked = null;
    load();
  }

  function close() {
    shown = false;
    nav.back();
  }

  onMount(() => {
    shown = true;
    load();
  });

  const minutes = $derived(stats ? Math.round(stats.secs / 60) : 0);
  const hours = $derived(stats ? stats.secs / 3600 : 0);
  const hourName = (h: number | null) => (h === null ? "–" : new Date(2000, 0, 1, h).toLocaleTimeString(undefined, { hour: "numeric" }));
  const dayName = (d: string | undefined) => (d ? new Date(`${d}T12:00:00`).toLocaleDateString(undefined, { weekday: "long", month: "short", day: "numeric" }) : "–");
  const heading = $derived(
    !range ? "" : range.period === "all" ? (side === "music" ? "All your music" : "Everything you've watched") : `Your ${NOUN[range.period]} in ${side === "music" ? "music" : "watching"}`,
  );

  type Top = { key: string; name: string; sub: string; art: string | null; secs: number; count: number };
  const top = $derived.by((): Top[] => {
    if (!stats) return [];
    if (stats.side === "music")
      return stats.topSongs.slice(0, 5).map((r) => ({
        key: r.item.id,
        name: r.item.title,
        sub: r.item.artists.map((a) => a.name).join(", "),
        art: r.item.thumb,
        secs: r.secs,
        count: r.count,
      }));
    return stats.topTitles.slice(0, 5).map((r) => ({
      key: r.item.k,
      name: r.item.name,
      sub: [r.item.year, r.item.kind === "movie" ? "Film" : r.item.kind === "anime" ? "Anime" : "Series"].filter(Boolean).join(" · "),
      art: r.item.poster ?? r.item.backdrop ?? null,
      secs: r.secs,
      count: r.count,
    }));
  });

  type Tile = { icon: string; label: string; value: string; sub?: string };
  const tiles = $derived.by((): Tile[] => {
    if (!stats || stats.quiet) return [];
    const r = stats.rhythm;
    const common: Tile[] = [
      { icon: "local_fire_department", label: "Longest streak", value: `${r.streak} ${r.streak === 1 ? "day" : "days"}`, sub: `${r.daysActive} days active` },
      { icon: "schedule", label: "Favourite hour", value: hourName(r.busiestHour), sub: `Busiest: ${dayName(r.busiestDay?.date)}` },
    ];
    if (stats.side === "music")
      return [
        { icon: "music_note", label: "Songs", value: stats.songs.toLocaleString(), sub: `${stats.plays.toLocaleString()} plays` },
        { icon: "artist", label: "Artists", value: stats.artists.toLocaleString(), sub: stats.range.period === "all" ? undefined : `${stats.newArtists.length ? `${stats.newArtists.length}+ new to you` : "Old favourites"}` },
        ...common,
      ];
    return [
      { icon: "movie", label: "Titles", value: stats.titles.toLocaleString(), sub: `${stats.movies} films · ${stats.episodes} episodes` },
      { icon: "check_circle", label: "Finished", value: stats.finished.toLocaleString(), sub: [stats.theatre ? `${stats.theatre} in Theatre` : "", stats.offline ? `${stats.offline} offline` : ""].filter(Boolean).join(" · ") || "Watched to the end" },
      ...common,
    ];
  });
</script>

<svelte:window onkeydown={(e) => e.key === "Escape" && !story && !exporting && !picking && close()} />

{#if shown}
  <div class="wrapped" class:watch={side === "watch"} role="dialog" aria-modal="true" aria-label="Wrapped" transition:fade={{ duration: 650 }}>
    <div class="sky" aria-hidden="true">
      {#key side}
        <div class="layer" transition:fade={{ duration: 900 }}>
          {#if side === "music"}
            <Heatwave colors={["#1a0b3d", "var(--rx-accent)", "var(--rx-accent-2)", "#ffb38a", "#fff4d6"]} source="bottom" spread={1.4} heat={1.1} fill={0.35} haze={0.4} shimmer={0.6} grain={0.18} speed={0.8} />
          {:else}
            <Silk color="#4b3a8f" sheenColor="#d9c9ff" speed={3} scale={1.1} depth={0.7} glow={0.45} sheen={0.7} noiseIntensity={1.2} rotation={0.3} />
          {/if}
        </div>
      {/key}
      <div class="vignette"></div>
    </div>

    <header class="bar" data-tauri-drag-region>
      <div class="brand" data-tauri-drag-region>
        <span class="spark rx-icon">auto_awesome</span>
        <span>Velmora <b>Wrapped</b></span>
      </div>
      <div class="sides" role="tablist" aria-label="Which Wrapped">
        <button role="tab" aria-selected={side === "music"} class:on={side === "music"} onclick={() => setSide("music")}>
          <span class="rx-icon">graphic_eq</span>Wrapped
        </button>
        <button role="tab" aria-selected={side === "watch"} class:on={side === "watch"} onclick={() => setSide("watch")}>
          <span class="rx-icon">movie</span>That's a Wrap
        </button>
      </div>
      <div class="win">
        <IconButton icon="remove" label="Minimize" size={36} onclick={() => win.minimize()} />
        <IconButton icon="close" label="Close Wrapped" size={36} class="x" onclick={close} />
      </div>
    </header>

    <nav class="periods" aria-label="Period">
      {#each PERIODS as [p, name] (p)}
        <button class:on={period === p && !picked} aria-pressed={period === p && !picked} onclick={() => setPeriod(p)}>{name}</button>
      {/each}
    </nav>

    <main class="stage">
      {#if loading && !stats}
        <div class="wait" in:fade><DotMatrix pattern="spiral" size={64} /></div>
      {:else if problem}
        <div class="wait"><p>{problem}</p></div>
      {:else if stats && range}
        {#key `${side}:${range.key}`}
          <section class="hero" in:fly={{ y: 24, ...spring("slow-spatial") }}>
            <p class="kicker">{range.label}{range.live && range.period !== "all" ? " · still filling in" : ""}</p>
            <h1>{heading}</h1>
          </section>

          {#if stats.quiet}
            <section class="quiet" in:scale={{ start: 0.96, ...spring("default-spatial") }}>
              <span class="rx-icon">bedtime</span>
              <h2>{range.period === "all" ? "Nothing here yet" : `This ${NOUN[range.period]} was quiet`}</h2>
              <p>{side === "music" ? "Nothing was played in Music" : "Nothing was watched"} {range.period === "all" ? "yet" : "in this stretch"}. Your next {brand} fills in as you {side === "music" ? "listen" : "watch"}.</p>
            </section>
          {:else}
            <div class="grid">
              <section class="window" in:fly={{ y: 30, ...spring("slow-spatial", { delay: 80 }) }}>
                <BorderBeam duration={9} size={220} />
                <div class="me">
                  <Avatar value={avatar} size={88} ring={3} />
                  <div>
                    <strong>{who?.display_name || "You"}</strong>
                    {#if who?.username}<span>@{who.username}</span>{/if}
                  </div>
                </div>
                <p class="label">You were</p>
                <h2 class="persona"><GradientText>{stats.persona.name}</GradientText></h2>
                <p class="line">{stats.persona.line}</p>
                <div class="big">
                  <NumberTicker value={hours >= 100 ? Math.round(hours) : minutes} />
                  <span>{hours >= 100 ? "hours" : "minutes"} {side === "music" ? "of music" : "watched"}</span>
                </div>
                {#if preset}
                  <div class="actions">
                    <Button variant="shimmer" size="lg" icon="play_arrow" onclick={() => (story = true)}>Play your story</Button>
                    <Button variant="glass" icon="ios_share" onclick={() => (exporting = true)}>Export</Button>
                  </div>
                  <button class="design" onclick={() => (picking = true)} aria-haspopup="dialog">
                    <span class="dot" style:background="linear-gradient(135deg, {preset.swatch.join(', ')})"></span>
                    <span>Design: <b>{preset.name}</b></span>
                    <span class="rx-icon">expand_more</span>
                  </button>
                {/if}
              </section>

              <section class="top" in:fly={{ y: 30, ...spring("slow-spatial", { delay: 160 }) }}>
                <h3>{side === "music" ? "Top songs" : "Top titles"}</h3>
                <ol>
                  {#each top as t, i (t.key)}
                    <BlurFade delay={220 + i * 70}>
                      <li>
                        <span class="n">{i + 1}</span>
                        <span class="art" class:poster={side === "watch"}>
                          {#if t.art}<img src={t.art} alt="" loading="lazy" referrerpolicy="no-referrer" />{:else}<span class="rx-icon">{side === "music" ? "music_note" : "movie"}</span>{/if}
                        </span>
                        <span class="txt"><b>{t.name}</b><small>{t.sub}</small></span>
                        <span class="amt">{side === "music" ? `${t.count} ${t.count === 1 ? "play" : "plays"}` : `${Math.max(1, Math.round(t.secs / 60))} min`}</span>
                      </li>
                    </BlurFade>
                  {/each}
                </ol>
              </section>

              <section class="tiles">
                {#each tiles as t, i (t.label)}
                  <BlurFade delay={360 + i * 80}>
                    <div class="tile">
                      <span class="rx-icon">{t.icon}</span>
                      <small>{t.label}</small>
                      <b>{t.value}</b>
                      {#if t.sub}<em>{t.sub}</em>{/if}
                    </div>
                  </BlurFade>
                {/each}
              </section>
            </div>
          {/if}
        {/key}

        {#if earlier.length}
          <footer class="earlier" in:fade={{ delay: 400 }}>
            <span>Earlier</span>
            {#if picked}
              <button onclick={() => setPeriod(period)}><span class="rx-icon">arrow_back</span>Newest</button>
            {/if}
            {#each earlier as r (r.key)}
              <button class:on={picked?.key === r.key} onclick={() => ((picked = r), load())}>{r.label}</button>
            {/each}
          </footer>
        {/if}
      {/if}
    </main>

    {#if story && preset && range && cards.length}
      <Story {cards} {preset} {me} {brand} label={range.label} onpreset={pick} onclose={() => (story = false)} />
    {/if}
    {#if exporting && preset && range && cards.length}
      <ExportMenu {cards} index={cards.length - 1} {preset} {me} {brand} label={range.label} onclose={() => (exporting = false)} />
    {/if}
    {#if picking && preset}
      <PresetPicker
        current={preset}
        onpick={(p) => {
          pick(p);
          picking = false;
        }}
        onclose={() => (picking = false)}
      />
    {/if}
  </div>
{/if}

<style>
  .wrapped {
    position: fixed;
    inset: 0;
    z-index: 80;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    color: #fff;
    font-family: var(--rx-font);
    background: #06050b;
  }
  .sky,
  .layer {
    position: absolute;
    inset: 0;
  }
  .sky {
    pointer-events: none;
  }
  .vignette {
    position: absolute;
    inset: 0;
    background:
      radial-gradient(120% 80% at 50% 0%, transparent 40%, rgb(6 5 11 / 70%)),
      linear-gradient(180deg, rgb(6 5 11 / 55%), transparent 30%, transparent 70%, rgb(6 5 11 / 65%));
  }

  .bar {
    position: relative;
    z-index: 2;
    height: 64px;
    flex: none;
    display: grid;
    grid-template-columns: 1fr auto 1fr;
    align-items: center;
    padding: 0 14px 0 26px;
  }
  .brand {
    display: flex;
    align-items: center;
    gap: 10px;
    font: 500 13px/1 var(--rx-mono);
    letter-spacing: 0.12em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 70%);
  }
  .brand b {
    color: #fff;
  }
  .spark {
    --rx-icon-size: 18px;
    color: var(--rx-accent-2);
  }
  .sides {
    display: flex;
    gap: 4px;
    padding: 4px;
    border-radius: 99px;
    background: rgb(255 255 255 / 7%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 12%) inset;
    backdrop-filter: blur(18px);
  }
  .sides button,
  .periods button,
  .earlier button {
    all: unset;
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    border-radius: 99px;
    transition:
      background 220ms ease,
      color 220ms ease,
      box-shadow 220ms ease;
  }
  .sides button {
    padding: 10px 20px;
    font: 600 14.5px/1 var(--rx-font);
    color: rgb(255 255 255 / 65%);
    --rx-icon-size: 18px;
  }
  .sides button:hover {
    color: #fff;
  }
  .sides button.on {
    color: #120d22;
    background: #fff;
    box-shadow: 0 8px 30px -8px rgb(255 255 255 / 60%);
  }
  .sides button:focus-visible,
  .periods button:focus-visible,
  .earlier button:focus-visible {
    outline: 2px solid #fff;
    outline-offset: 2px;
  }
  .win {
    justify-self: end;
    display: flex;
    gap: 4px;
  }
  .win :global(.x:hover) {
    background: var(--rx-danger);
    color: #fff;
  }

  .periods {
    position: relative;
    z-index: 2;
    align-self: center;
    display: flex;
    gap: 6px;
    margin-top: 4px;
  }
  .periods button {
    padding: 8px 16px;
    font: 500 12.5px/1 var(--rx-mono);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 60%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 14%) inset;
  }
  .periods button:hover {
    color: #fff;
    background: rgb(255 255 255 / 8%);
  }
  .periods button.on {
    color: #fff;
    background: rgb(255 255 255 / 16%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 40%) inset;
  }

  .stage {
    position: relative;
    z-index: 1;
    flex: 1;
    min-height: 0;
    overflow: auto;
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 26px 48px 32px;
    scrollbar-width: none;
  }
  .wait {
    flex: 1;
    display: grid;
    place-items: center;
    color: rgb(255 255 255 / 75%);
  }
  .hero {
    text-align: center;
    margin-bottom: 26px;
  }
  .kicker {
    margin: 0 0 10px;
    font: 500 12px/1 var(--rx-mono);
    letter-spacing: 0.16em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 70%);
  }
  h1 {
    margin: 0;
    font: 800 clamp(38px, 5.4vw, 72px) / 0.98 var(--rx-font);
    letter-spacing: -0.045em;
    text-wrap: balance;
    text-shadow: 0 10px 60px rgb(0 0 0 / 45%);
  }

  .quiet {
    margin-top: 6vh;
    max-width: 520px;
    text-align: center;
    padding: 44px 40px;
    border-radius: 32px;
    background: rgb(10 8 20 / 55%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 12%) inset;
    backdrop-filter: blur(24px);
  }
  .quiet .rx-icon {
    --rx-icon-size: 44px;
    color: var(--rx-accent-2);
  }
  .quiet h2 {
    margin: 12px 0 8px;
    font: 700 30px/1.1 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .quiet p {
    margin: 0;
    color: rgb(255 255 255 / 72%);
    line-height: 1.55;
  }

  .grid {
    width: min(1180px, 100%);
    display: grid;
    grid-template-columns: minmax(340px, 440px) 1fr;
    gap: 22px;
  }
  .window,
  .top,
  .tile {
    position: relative;
    border-radius: 28px;
    background: rgb(10 8 20 / 52%);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 12%) inset,
      0 40px 90px -40px rgb(0 0 0 / 90%);
    backdrop-filter: blur(26px) saturate(1.3);
  }
  .window {
    padding: 30px;
    display: flex;
    flex-direction: column;
  }
  .me {
    display: flex;
    align-items: center;
    gap: 16px;
  }
  .me strong {
    display: block;
    font: 700 22px/1.1 var(--rx-font);
    letter-spacing: -0.02em;
  }
  .me span {
    font: 400 13px/1.4 var(--rx-mono);
    color: rgb(255 255 255 / 60%);
  }
  .label {
    margin: 28px 0 4px;
    font: 500 11.5px/1 var(--rx-mono);
    letter-spacing: 0.16em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 55%);
  }
  .persona {
    margin: 0;
    font: 800 40px/1.02 var(--rx-font);
    letter-spacing: -0.04em;
  }
  .line {
    margin: 10px 0 0;
    color: rgb(255 255 255 / 75%);
    line-height: 1.5;
  }
  .big {
    margin-top: auto;
    padding-top: 30px;
    display: flex;
    flex-direction: column;
  }
  .big :global(.ticker),
  .big > :global(span:first-child) {
    font: 800 76px/0.95 var(--rx-font);
    letter-spacing: -0.05em;
    font-variant-numeric: tabular-nums;
  }
  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    margin-top: 26px;
  }
  .design {
    all: unset;
    cursor: pointer;
    align-self: flex-start;
    display: inline-flex;
    align-items: center;
    gap: 9px;
    margin-top: 14px;
    padding: 7px 12px 7px 8px;
    border-radius: 99px;
    font-size: 13px;
    color: rgb(255 255 255 / 70%);
    transition: background 180ms ease;
    --rx-icon-size: 18px;
  }
  .design:hover {
    color: #fff;
    background: rgb(255 255 255 / 8%);
  }
  .design:focus-visible {
    outline: 2px solid #fff;
    outline-offset: 2px;
  }
  .design b {
    color: #fff;
  }
  .dot {
    width: 18px;
    height: 18px;
    border-radius: 50%;
    box-shadow: 0 0 0 1px rgb(255 255 255 / 30%) inset;
  }
  .big > span:last-child {
    margin-top: 6px;
    font: 500 13px/1 var(--rx-mono);
    letter-spacing: 0.1em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 65%);
  }

  .top {
    padding: 26px 26px 18px;
  }
  .top h3 {
    margin: 0 0 14px;
    font: 500 12px/1 var(--rx-mono);
    letter-spacing: 0.16em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 60%);
  }
  ol {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  li {
    display: grid;
    grid-template-columns: 36px auto 1fr auto;
    align-items: center;
    gap: 14px;
    padding: 8px 10px;
    border-radius: 16px;
    transition: background 200ms ease;
  }
  li:hover {
    background: rgb(255 255 255 / 6%);
  }
  .n {
    font: 800 30px/1 var(--rx-font);
    letter-spacing: -0.04em;
    color: rgb(255 255 255 / 85%);
    text-align: center;
  }
  li:first-child .n {
    color: var(--rx-accent-2);
  }
  .art {
    width: 58px;
    height: 58px;
    border-radius: 12px;
    overflow: hidden;
    display: grid;
    place-items: center;
    background: rgb(255 255 255 / 8%);
  }
  .art.poster {
    width: 46px;
    height: 68px;
    border-radius: 10px;
  }
  .art img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .txt {
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 4px;
  }
  .txt b,
  .txt small {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .txt b {
    font: 650 16px/1.2 var(--rx-font);
  }
  .txt small {
    font-size: 13px;
    color: rgb(255 255 255 / 60%);
  }
  .amt {
    font: 500 12px/1 var(--rx-mono);
    color: rgb(255 255 255 / 65%);
  }

  .tiles {
    grid-column: 1 / -1;
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 14px;
  }
  .tile {
    height: 100%;
    box-sizing: border-box;
    padding: 20px 22px;
    display: flex;
    flex-direction: column;
    gap: 6px;
    border-radius: 22px;
  }
  .tile .rx-icon {
    --rx-icon-size: 22px;
    color: var(--rx-accent-2);
    margin-bottom: 6px;
  }
  .tile small {
    font: 500 11px/1 var(--rx-mono);
    letter-spacing: 0.14em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 55%);
  }
  .tile b {
    font: 750 28px/1.05 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .tile em {
    font-style: normal;
    font-size: 12.5px;
    color: rgb(255 255 255 / 60%);
  }

  .earlier {
    margin-top: 26px;
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    align-items: center;
    gap: 8px;
  }
  .earlier > span {
    font: 500 11px/1 var(--rx-mono);
    letter-spacing: 0.16em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 50%);
    margin-right: 6px;
  }
  .earlier button {
    padding: 8px 14px;
    font-size: 13px;
    color: rgb(255 255 255 / 75%);
    background: rgb(255 255 255 / 6%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
    --rx-icon-size: 16px;
  }
  .earlier button:hover,
  .earlier button.on {
    color: #fff;
    background: rgb(255 255 255 / 14%);
  }

  @media (max-width: 1000px) {
    .grid {
      grid-template-columns: 1fr;
    }
    .tiles {
      grid-template-columns: repeat(2, 1fr);
    }
    .bar {
      grid-template-columns: auto 1fr auto;
    }
    .brand span:last-child {
      display: none;
    }
    .sides {
      justify-self: center;
    }
  }
</style>
