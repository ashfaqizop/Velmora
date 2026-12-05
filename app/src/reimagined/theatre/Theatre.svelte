<script lang="ts">
  // Reimagined Theatre: projector light sweeping down over the heading, the
  // featured screening as a cinematic card with a live countdown, the rest
  // of the lineup on a timeline per day, and your bookings as ticket stubs.
  import ScreeningCard from "./ScreeningCard.svelte";
  import { clock, dayLabel } from "../../components/theatre/time";
  import { account } from "../../lib/account.svelte";
  import { theatre, type Screening } from "../../lib/theatre.svelte";
  import { nav } from "../../lib/state.svelte";
  import Segmented from "../kit/Segmented.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import GradientText from "../kit/GradientText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import Button from "../kit/Button.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import DotPattern from "../kit/DotPattern.svelte";
  import NumberTicker from "../kit/NumberTicker.svelte";

  let { tab = "lineup" }: { tab?: "lineup" | "tickets" } = $props();

  $effect(() => {
    theatre.load();
  });

  const featured = $derived(
    theatre.current.find((s) => ["live", "lobby"].includes(theatre.phase(s))) ?? theatre.current.find((s) => theatre.phase(s) === "upcoming") ?? null,
  );
  const days = $derived.by(() => {
    const out: { label: string; items: Screening[] }[] = [];
    for (const s of theatre.current) {
      if (s.id === featured?.id) continue;
      const label = dayLabel(s.starts_at, theatre.now);
      const group = out.find((g) => g.label === label);
      if (group) group.items.push(s);
      else out.push({ label, items: [s] });
    }
    return out;
  });
  const mine = $derived(theatre.lineup.filter((s) => theatre.holding(s)));
  const liveNow = $derived(theatre.current.filter((s) => theatre.phase(s) === "live").length);
  const today = $derived(theatre.current.filter((s) => dayLabel(s.starts_at, theatre.now) === "Today").length);

  const enter = (s: Screening) => nav.go({ name: "screening", id: s.id });
  const setTab = (t: "lineup" | "tickets") => nav.go({ name: "theatre", tab: t });
</script>

<div class="rx-theatre">
  <header class="hero">
    <span class="beam l" aria-hidden="true"></span>
    <span class="beam r" aria-hidden="true"></span>
    <DotPattern gap={20} mask="radial-gradient(ellipse 60% 90% at 50% 0%, #000 10%, transparent 70%)" />
    <BlurFade delay={40}><span class="kicker"><span class="rx-icon">theaters</span>Watch together</span></BlurFade>
    <h1><SplitText text="Theatre" start={80} delay={40} /></h1>
    <BlurFade delay={420}>
      <p class="sub">
        Movies everyone on Velmora watches at the <GradientText>same moment</GradientText>. Each lobby and its chat open 30 minutes
        before. The chat is never saved.
      </p>
    </BlurFade>
    {#if theatre.loaded && !theatre.failed}
      <BlurFade delay={560}>
        <div class="stats">
          <span><strong><NumberTicker value={theatre.current.length} /></strong> in the lineup</span>
          <span><strong><NumberTicker value={today} /></strong> today</span>
          {#if liveNow}<span class="on"><span class="dot"></span><strong><NumberTicker value={liveNow} /></strong> live now</span>{/if}
          {#if mine.length}<span><strong><NumberTicker value={mine.length} /></strong> booked</span>{/if}
        </div>
      </BlurFade>
    {/if}
  </header>

  {#if theatre.settings.paused || theatre.settings.banner}
    <div class="announce" role="status">
      <span class="rx-icon">{theatre.settings.paused ? "pause_circle" : "campaign"}</span>
      <span>{#if theatre.settings.paused}<strong>Theatre is paused.</strong> Nobody can book right now; screenings already running carry on. {/if}{theatre.settings.banner}</span>
    </div>
  {/if}

  <div class="tabs">
    <Segmented
      size="lg"
      label="Theatre"
      value={tab}
      onchange={setTab}
      options={[
        ["lineup", "Lineup", "theaters"],
        ["tickets", mine.length ? `My tickets · ${mine.length}` : "My tickets", "confirmation_number"],
      ]}
    />
  </div>

  {#if !theatre.loaded}
    <div class="loading">
      <DotMatrix pattern="scan" size={34} label="Loading the lineup" />
      <span class="ghost big"></span>
      {#each Array(3) as _, i (i)}<span class="ghost" style:animation-delay="{i * 120}ms"></span>{/each}
    </div>
  {:else if theatre.failed}
    <div class="empty">
      <DotMatrix pattern="blink" size={40} />
      <h2>The lineup didn't load</h2>
      <p>Theatre needs the internet. Check your connection.</p>
      <Button variant="glass" icon="refresh" onclick={() => theatre.load()}>Try again</Button>
    </div>
  {:else if tab === "tickets"}
    {#if !account.signedIn}
      <div class="empty">
        <span class="big-icon"><span class="rx-icon">confirmation_number</span></span>
        <h2>Sign in to book</h2>
        <p>Tickets are tied to your Velmora account.</p>
      </div>
    {:else if !mine.length}
      <div class="empty">
        <span class="big-icon"><span class="rx-icon">confirmation_number</span></span>
        <h2>No tickets yet</h2>
        <p>Book a screening from the lineup and it shows up here, with a reminder before it starts.</p>
        <Button variant="glass" icon="theaters" onclick={() => setTab("lineup")}>See the lineup</Button>
      </div>
    {:else}
      <div class="tickets">
        {#each mine as s, i (s.id)}
          <BlurFade delay={i * 60}><ScreeningCard {s} ticket onenter={enter} /></BlurFade>
        {/each}
      </div>
    {/if}
  {:else if !featured}
    <div class="empty">
      <span class="big-icon"><span class="rx-icon">theaters</span></span>
      <h2>Nothing scheduled right now</h2>
      <p>Velmora puts together a new lineup every day. Check back soon.</p>
    </div>
  {:else}
    <BlurFade delay={80}><ScreeningCard s={featured} big onenter={enter} /></BlurFade>
    {#each days as d, gi (d.label)}
      <section class="day">
        <h2><span class="day-dot"></span>{d.label}<span class="n">{d.items.length}</span></h2>
        <div class="timeline">
          {#each d.items as s, i (s.id)}
            <BlurFade delay={gi * 60 + i * 40} class="slot">
              <span class="time" class:live={theatre.phase(s) === "live"}>{clock(s.starts_at)}</span>
              <span class="node" class:live={theatre.phase(s) === "live"} aria-hidden="true"></span>
              <ScreeningCard {s} onenter={enter} />
            </BlurFade>
          {/each}
        </div>
      </section>
    {/each}
    <p class="note">Times are in your time zone. Velmora picks the lineup every day from what people watch, plus one hidden gem.</p>
  {/if}
</div>

<style>
  .rx-theatre {
    display: flex;
    flex-direction: column;
    gap: 24px;
    padding-bottom: 40px;
    font-family: var(--rx-font);
  }
  .hero {
    position: relative;
    isolation: isolate;
    overflow: hidden;
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    padding: 56px 24px 40px;
    margin-top: 4px;
    border-radius: var(--rx-r-xl);
    background: radial-gradient(70% 100% at 50% 0%, rgb(255 255 255 / 5%), transparent 70%);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .hero :global(.dots) {
    z-index: -1;
    opacity: 0.4;
  }
  /* Two projector beams sweeping slowly from the top. */
  .beam {
    position: absolute;
    top: -40px;
    z-index: -1;
    width: 60%;
    height: 160%;
    background: conic-gradient(from 180deg at 50% 0%, transparent 160deg, color-mix(in oklab, var(--rx-accent) 26%, transparent) 175deg, rgb(255 255 255 / 10%) 180deg, color-mix(in oklab, var(--rx-accent-2) 22%, transparent) 185deg, transparent 200deg);
    filter: blur(6px);
    transform-origin: 50% 0;
    mix-blend-mode: screen;
    animation: rx-sweep 9s ease-in-out infinite alternate;
  }
  .beam.l {
    left: -5%;
    rotate: -18deg;
  }
  .beam.r {
    right: -5%;
    rotate: 18deg;
    animation-delay: -4.5s;
  }
  @keyframes rx-sweep {
    to {
      rotate: 0deg;
      opacity: 0.6;
    }
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 6px 13px 6px 10px;
    border-radius: 99px;
    font: 500 11.5px/1 var(--rx-mono);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--rx-muted);
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 15px;
  }
  .kicker .rx-icon {
    color: var(--rx-accent-2);
  }
  h1 {
    margin: 16px 0 0;
    font-size: clamp(64px, 9vw, 132px);
    font-weight: 720;
    letter-spacing: -0.065em;
    line-height: 0.92;
    color: #fff;
    /* Fades toward the bottom; a mask works through SplitText's letters. */
    mask-image: linear-gradient(180deg, #000 45%, rgb(0 0 0 / 40%));
  }
  .sub {
    max-width: 560px;
    margin: 18px auto 0;
    font-size: 15px;
    line-height: 1.6;
    color: var(--rx-muted);
  }
  .stats {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: 8px;
    margin-top: 22px;
  }
  .stats span {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 7px 13px;
    border-radius: 99px;
    font-size: 13px;
    color: var(--rx-muted);
    background: rgb(255 255 255 / 4%);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .stats strong {
    font: 600 13px/1 var(--rx-mono);
    color: var(--rx-ink);
  }
  .stats .on {
    color: #ffb3bf;
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-live) 40%, transparent) inset;
  }
  .dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--rx-live);
    box-shadow: 0 0 10px 2px var(--rx-live);
    animation: rx-blink 1.4s ease-in-out infinite;
  }
  @keyframes rx-blink {
    50% {
      opacity: 0.3;
    }
  }
  .announce {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 14px 18px;
    border-radius: var(--rx-r-lg);
    font-size: 14px;
    color: #ffe2a8;
    background: linear-gradient(90deg, rgb(255 196 87 / 14%), rgb(255 196 87 / 4%));
    box-shadow: 0 0 0 1px rgb(255 196 87 / 28%) inset;
    --rx-icon-size: 22px;
  }
  .tabs {
    display: flex;
    justify-content: center;
  }
  .day {
    display: flex;
    flex-direction: column;
    gap: 14px;
    margin-top: 10px;
  }
  .day h2 {
    display: flex;
    align-items: center;
    gap: 10px;
    margin: 0;
    font: 640 20px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .day-dot {
    width: 10px;
    height: 10px;
    border-radius: 50%;
    background: var(--rx-accent-2);
    box-shadow: 0 0 12px 2px var(--rx-accent-glow);
  }
  .n {
    padding: 3px 8px;
    border-radius: 99px;
    font: 500 11px/1 var(--rx-mono);
    color: var(--rx-faint);
    background: var(--rx-fill-2);
  }
  /* The day's screenings on a line: the time, a node, the card. */
  .timeline {
    position: relative;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .timeline::before {
    content: "";
    position: absolute;
    left: 88px;
    top: 8px;
    bottom: 8px;
    width: 1px;
    background: linear-gradient(180deg, var(--rx-accent-glow), var(--rx-line) 30%, var(--rx-line) 70%, transparent);
  }
  .timeline :global(.slot) {
    display: grid;
    grid-template-columns: 72px 32px minmax(0, 1fr);
    align-items: center;
  }
  .time {
    text-align: right;
    font: 500 13px/1 var(--rx-mono);
    color: var(--rx-muted);
  }
  .time.live {
    color: #ff8a9b;
  }
  .node {
    justify-self: center;
    width: 9px;
    height: 9px;
    border-radius: 50%;
    background: var(--rx-bg);
    box-shadow:
      0 0 0 2px var(--rx-line-2),
      0 0 0 5px var(--rx-bg);
  }
  .node.live {
    background: var(--rx-live);
    box-shadow:
      0 0 0 2px color-mix(in oklab, var(--rx-live) 50%, transparent),
      0 0 14px 3px var(--rx-live);
  }
  .tickets {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 520px), 1fr));
    gap: 16px;
  }
  .note {
    margin: 0;
    text-align: center;
    font: 500 11.5px/1.6 var(--rx-mono);
    color: var(--rx-faint);
  }
  .loading {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 12px;
  }
  .ghost {
    width: 100%;
    height: 84px;
    border-radius: var(--rx-r-lg);
    background:
      linear-gradient(100deg, transparent 30%, rgb(255 255 255 / 6%) 50%, transparent 70%) 0 0 / 250% 100%,
      rgb(255 255 255 / 3.5%);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    animation: rx-shimmer 1.6s ease-in-out infinite;
  }
  .ghost.big {
    height: 320px;
    border-radius: var(--rx-r-xl);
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
    margin: 8px 0 0;
    font: 640 22px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .empty p {
    margin: 0 0 6px;
    max-width: 46ch;
    color: var(--rx-muted);
    line-height: 1.55;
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
  :global(:root:not([data-motion="full"])) .beam,
  :global(:root:not([data-motion="full"])) .dot,
  :global(:root:not([data-motion="full"])) .ghost {
    animation: none;
  }
</style>
