<script lang="ts">
  // Reimagined screening card, in three shapes:
  //  row:    glass, with the poster, the time, seats and the action
  //  big:    the featured screening, cinematic, with a live countdown
  //  ticket: a booked screening drawn as a ticket stub
  import Avatar from "../../components/Avatar.svelte";
  import { theatre, type Screening } from "../../lib/theatre.svelte";
  import { clock, dayLabel, runtime, span } from "../../components/theatre/time";
  import Button from "../kit/Button.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import { pointer, tilt } from "../kit/actions";

  let {
    s,
    big = false,
    ticket: asTicket = false,
    onenter,
  }: { s: Screening; big?: boolean; ticket?: boolean; onenter?: (s: Screening) => void } = $props();

  const phase = $derived(theatre.phase(s));
  const ticket = $derived(theatre.ticket(s));
  const opens = $derived(theatre.opensAt(s));
  const going = $derived(theatre.friends[s.id] ?? []);
  const busy = $derived(theatre.busy === s.id);
  const start = $derived(Date.parse(s.starts_at));
  const end = $derived(Date.parse(s.ends_at));
  const left = $derived(theatre.seatsLeft(s));
  const progress = $derived(phase === "live" ? Math.min(1, (theatre.now - start) / (end - start)) : 0);
  const canEnter = $derived(["lobby", "live", "after"].includes(phase) && (s.mode === "open" || ticket === "booked"));
  const filled = $derived(s.mode === "open" || !s.capacity ? 0 : Math.min(1, s.booked / s.capacity));

  const when = $derived(
    phase === "upcoming"
      ? `${dayLabel(start, theatre.now)}, ${clock(start)}`
      : phase === "lobby"
        ? `Starts in ${span(start - theatre.now)}`
        : phase === "live"
          ? `${span(theatre.now - start)} in · ${span(end - theatre.now)} left`
          : phase === "after"
            ? `Chat open for ${span(end + 30 * 60_000 - theatre.now)}`
            : "Finished",
  );
  const seats = $derived(
    s.mode === "open" ? "Open · no ticket needed" : left > 0 ? `${left} of ${s.capacity} seats left` : "Sold out · waitlist open",
  );

  // The featured card's countdown: hours, minutes, seconds.
  const parts = $derived.by(() => {
    const ms = Math.max(0, start - theatre.now);
    const t = Math.floor(ms / 1000);
    return [Math.floor(t / 3600), Math.floor((t % 3600) / 60), t % 60].map((n) => String(n).padStart(2, "0"));
  });
</script>

{#snippet action()}
  {#if phase === "over"}
    <span class="muted">Finished</span>
  {:else if canEnter}
    <Button variant="shimmer" size={big ? "lg" : "sm"} icon={phase === "live" ? "play_arrow" : "door_open"} onclick={() => onenter?.(s)}>
      {phase === "live" ? "Join now" : "Enter the lobby"}
    </Button>
  {:else if ticket === "booked"}
    <span class="held"><span class="rx-icon">confirmation_number</span>Booked</span>
    <IconButton icon="close" label="Cancel ticket" size={34} variant="glass" disabled={busy} onclick={() => theatre.cancel(s)} />
  {:else if ticket === "waitlist"}
    <span class="held wait"><span class="rx-icon">hourglass_top</span>Waitlist</span>
    <IconButton icon="close" label="Leave the waitlist" size={34} variant="glass" disabled={busy} onclick={() => theatre.cancel(s)} />
  {:else if opens}
    <Button variant="glass" size={big ? "md" : "sm"} icon="lock_clock" disabled>Booking opens {clock(opens)}</Button>
  {:else if phase === "upcoming" || s.mode === "fixed"}
    <Button
      variant={big ? "shimmer" : "primary"}
      size={big ? "lg" : "sm"}
      icon="confirmation_number"
      disabled={busy || theatre.settings.paused}
      onclick={() => theatre.book(s)}
    >
      {theatre.settings.paused ? "Booking paused" : s.mode === "fixed" && left <= 0 ? "Join waitlist" : "Book a seat"}
    </Button>
  {/if}
{/snippet}

{#snippet tags()}
  {#if phase === "live"}<span class="tag live"><span class="dot"></span>Live</span>
  {:else if phase === "lobby"}<span class="tag lobby"><span class="dot"></span>Lobby open</span>
  {:else if phase === "after"}<span class="tag lobby">Just ended</span>{/if}
  {#if s.special}<span class="tag pick"><span class="rx-icon">auto_awesome</span>Special</span>
  {:else if s.kind === "pick"}<span class="tag pick"><span class="rx-icon">auto_awesome</span>Tonight's pick</span>{/if}
{/snippet}

{#snippet friends()}
  {#if going.length}
    <div class="going">
      <span class="faces">{#each going.slice(0, 3) as f (f.id)}<span class="face" title={f.display_name}><Avatar value={f.avatar} size={22} /></span>{/each}</span>
      <span>{going[0].display_name}{going.length > 1 ? ` and ${going.length - 1} more` : ""} going</span>
    </div>
  {/if}
{/snippet}

{#if big}
  <article class="big" class:live={phase === "live"} use:pointer>
    {#if s.backdrop}<span class="bg" style:background-image="url(&quot;{s.backdrop}&quot;)" aria-hidden="true"></span>{/if}
    <span class="shade" aria-hidden="true"></span>
    <span class="light" aria-hidden="true"></span>
    <BorderBeam size={220} duration={10} from={phase === "live" ? "var(--rx-live)" : "var(--rx-accent)"} />
    <div class="big-in">
      {#if s.poster}
        <div class="poster-wrap" use:tilt={9}><img class="poster" src={s.poster} alt="" /></div>
      {/if}
      <div class="info">
        <div class="tags">{@render tags()}<span class="tag plain">Featured</span></div>
        <h2>{s.name}{#if s.year}<span class="year">{s.year}</span>{/if}</h2>
        <p class="meta">{runtime(s.runtime)}<span>/</span>{seats}{#if s.note}<span>/</span>{s.note}{/if}</p>
        {#if phase === "upcoming" || phase === "lobby"}
          <div class="count" aria-label="Starts in {span(start - theatre.now)}">
            {#each parts as p, i (i)}
              {#if i}<span class="colon">:</span>{/if}
              <span class="unit"><span class="num">{p}</span><span class="lbl">{["hours", "min", "sec"][i]}</span></span>
            {/each}
          </div>
        {:else}
          <p class="when"><span class="rx-icon">schedule</span>{when}</p>
        {/if}
        {#if phase === "live"}<span class="bar"><span style:width="{progress * 100}%"></span></span>{/if}
        {@render friends()}
        <div class="actions">{@render action()}</div>
      </div>
    </div>
  </article>
{:else if asTicket}
  <article class="ticket" class:live={phase === "live"}>
    <div class="stub-main">
      {#if s.poster}<img class="poster" src={s.poster} alt="" loading="lazy" />{/if}
      <div class="info">
        <div class="tags">{@render tags()}</div>
        <h3>{s.name}</h3>
        <p class="when"><span class="rx-icon">schedule</span>{when}</p>
        <p class="meta">{runtime(s.runtime)}<span>/</span>{clock(start)} – {clock(end)}</p>
        {@render friends()}
      </div>
    </div>
    <div class="stub" aria-hidden="true">
      <span class="admit">Admit one</span>
      <span class="code">{s.id.replace(/-/g, "").slice(0, 8).toUpperCase()}</span>
      <span class="barcode"></span>
    </div>
    <div class="ticket-actions">{@render action()}</div>
  </article>
{:else}
  <article class="row" class:live={phase === "live"} use:pointer>
    <span class="light" aria-hidden="true"></span>
    {#if s.poster}<img class="poster" src={s.poster} alt="" loading="lazy" />{:else}<span class="poster none"></span>{/if}
    <div class="info">
      <div class="tags">{@render tags()}</div>
      <h3>{s.name}{#if s.year}<span class="year">{s.year}</span>{/if}</h3>
      <p class="meta">{runtime(s.runtime)}<span>/</span>{seats}</p>
      {#if s.mode !== "open" && s.capacity}
        <span class="seats" title={seats}><span style:width="{filled * 100}%"></span></span>
      {/if}
      {#if phase === "live"}<span class="bar"><span style:width="{progress * 100}%"></span></span>{/if}
      {@render friends()}
    </div>
    <div class="actions">{@render action()}</div>
  </article>
{/if}

<style>
  article {
    position: relative;
    font-family: var(--rx-font);
    color: var(--rx-ink);
    isolation: isolate;
    --hover: 0;
  }
  .light {
    position: absolute;
    inset: 0;
    z-index: -1;
    border-radius: inherit;
    background: radial-gradient(360px circle at var(--mx, 50%) var(--my, 50%), rgb(255 255 255 / 6%), transparent 70%);
    opacity: var(--hover);
    transition: opacity 300ms ease;
    pointer-events: none;
  }

  /* ── Row ── */
  .row {
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 12px 16px 12px 12px;
    border-radius: var(--rx-r-lg);
    background: linear-gradient(180deg, rgb(255 255 255 / 4.5%), rgb(255 255 255 / 2%));
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      box-shadow 260ms ease,
      translate 320ms var(--rx-ease);
  }
  .row:hover {
    translate: 4px 0;
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 18px 40px -24px rgb(0 0 0 / 95%);
  }
  .row.live {
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-live) 45%, transparent) inset,
      0 0 40px -18px var(--rx-live);
  }
  .poster {
    flex: none;
    width: 58px;
    aspect-ratio: 2 / 3;
    object-fit: cover;
    border-radius: 10px;
    background: var(--rx-fill-2);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 10%),
      0 10px 20px -10px rgb(0 0 0 / 90%);
  }
  .info {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 5px;
  }
  .tags {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .tags:empty {
    display: none;
  }
  .tag {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 4px 9px;
    border-radius: 99px;
    font: 600 10.5px/1 var(--rx-mono);
    letter-spacing: 0.07em;
    text-transform: uppercase;
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 13px;
    --rx-icon-fill: 1;
  }
  .tag.live {
    color: #fff;
    background: color-mix(in oklab, var(--rx-live) 85%, transparent);
    box-shadow: 0 0 16px -2px var(--rx-live);
  }
  .tag.lobby {
    color: #9ff5c9;
    background: rgb(62 207 142 / 14%);
    box-shadow: 0 0 0 1px rgb(62 207 142 / 30%) inset;
  }
  .tag.pick {
    color: #ffe2a8;
    background: rgb(255 196 87 / 12%);
    box-shadow: 0 0 0 1px rgb(255 196 87 / 28%) inset;
  }
  .tag.plain {
    color: var(--rx-muted);
  }
  .dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: currentColor;
    animation: rx-blink 1.4s ease-in-out infinite;
  }
  @keyframes rx-blink {
    50% {
      opacity: 0.3;
    }
  }
  h3 {
    margin: 0;
    font-size: 16px;
    font-weight: 640;
    letter-spacing: -0.02em;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .year {
    margin-left: 0.45em;
    font-weight: 400;
    color: var(--rx-faint);
  }
  .meta {
    display: flex;
    flex-wrap: wrap;
    gap: 7px;
    margin: 0;
    font: 500 12px/1.4 var(--rx-mono);
    color: var(--rx-muted);
  }
  .meta span {
    color: var(--rx-faint);
  }
  .when {
    display: flex;
    align-items: center;
    gap: 7px;
    margin: 0;
    font-size: 14px;
    font-weight: 600;
    --rx-icon-size: 16px;
  }
  .live .when {
    color: #ff8a9b;
  }
  .seats,
  .bar {
    display: block;
    height: 3px;
    max-width: 260px;
    border-radius: 3px;
    background: var(--rx-fill-2);
    overflow: hidden;
  }
  .seats span,
  .bar span {
    display: block;
    height: 100%;
    border-radius: inherit;
    background: linear-gradient(90deg, var(--rx-accent), var(--rx-accent-2));
    box-shadow: 0 0 10px var(--rx-accent-glow);
    transition: width 1s linear;
  }
  .bar span {
    background: linear-gradient(90deg, color-mix(in oklab, var(--rx-live) 50%, transparent), var(--rx-live));
    box-shadow: 0 0 10px var(--rx-live);
  }
  .going {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 12.5px;
    color: var(--rx-muted);
  }
  .faces {
    display: flex;
  }
  .face {
    display: inline-grid;
    margin-left: -6px;
    border-radius: 50%;
    box-shadow: 0 0 0 2px var(--rx-bg);
  }
  .face:first-child {
    margin-left: 0;
  }
  .actions,
  .ticket-actions {
    flex: none;
    display: flex;
    align-items: center;
    gap: 6px;
  }
  .held {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 7px 12px;
    border-radius: 99px;
    font-size: 13px;
    font-weight: 600;
    color: var(--rx-accent-2);
    background: var(--rx-accent-soft);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 35%, transparent) inset;
    --rx-icon-size: 16px;
    --rx-icon-fill: 1;
  }
  .held.wait {
    color: var(--rx-muted);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .muted {
    font-size: 13px;
    color: var(--rx-faint);
  }

  /* ── Featured ── */
  .big {
    overflow: hidden;
    min-height: 340px;
    display: flex;
    align-items: flex-end;
    border-radius: var(--rx-r-xl);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      var(--rx-shadow);
  }
  .bg {
    position: absolute;
    inset: 0;
    z-index: -3;
    background-size: cover;
    background-position: center 30%;
    animation: rx-kb 30s ease-in-out infinite alternate;
  }
  @keyframes rx-kb {
    from {
      transform: scale(1.04);
    }
    to {
      transform: scale(1.14) translate(-1.5%, -1%);
    }
  }
  .shade {
    position: absolute;
    inset: 0;
    z-index: -2;
    background:
      linear-gradient(90deg, rgb(4 4 6 / 94%) 20%, rgb(4 4 6 / 55%) 60%, rgb(4 4 6 / 20%)),
      linear-gradient(0deg, rgb(4 4 6 / 90%), transparent 55%);
  }
  .big .light {
    background: radial-gradient(520px circle at var(--mx, 50%) var(--my, 50%), rgb(255 255 255 / 7%), transparent 70%);
  }
  .big-in {
    display: flex;
    align-items: flex-end;
    gap: 32px;
    width: 100%;
    padding: 36px;
  }
  .poster-wrap {
    flex: none;
    transform-style: preserve-3d;
    transition: transform 420ms var(--rx-ease);
  }
  .big .poster {
    width: 150px;
    border-radius: 16px;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 14%),
      0 30px 60px -20px rgb(0 0 0 / 95%);
  }
  .big .info {
    gap: 10px;
  }
  h2 {
    margin: 0;
    font-size: clamp(34px, 4vw, 58px);
    font-weight: 700;
    letter-spacing: -0.05em;
    line-height: 1;
    color: #fff;
  }
  .count {
    display: flex;
    align-items: flex-start;
    gap: 6px;
    margin-top: 6px;
  }
  .unit {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
  }
  .num {
    min-width: 1.45em;
    padding: 8px 10px;
    border-radius: 14px;
    text-align: center;
    font: 600 40px/1 var(--rx-mono);
    font-variant-numeric: tabular-nums;
    letter-spacing: -0.04em;
    color: #fff;
    background: linear-gradient(180deg, rgb(255 255 255 / 12%), rgb(255 255 255 / 3%));
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 12%) inset,
      0 1px 0 rgb(255 255 255 / 14%) inset,
      0 14px 30px -14px rgb(0 0 0 / 90%);
    backdrop-filter: blur(12px);
    text-shadow: 0 0 20px var(--rx-accent-glow);
  }
  .lbl {
    font: 500 10px/1 var(--rx-mono);
    letter-spacing: 0.12em;
    text-transform: uppercase;
    color: var(--rx-faint);
  }
  .colon {
    padding-top: 10px;
    font: 600 34px/1 var(--rx-mono);
    color: var(--rx-faint);
    animation: rx-blink 1s steps(2) infinite;
  }
  .big .actions {
    margin-top: 10px;
  }

  /* ── Ticket ── */
  .ticket {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 132px;
    grid-template-rows: auto auto;
    border-radius: var(--rx-r-lg);
    background: linear-gradient(120deg, rgb(255 255 255 / 7%), rgb(255 255 255 / 2.5%));
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
    /* Notches where the stub tears off. */
    mask:
      radial-gradient(circle 11px at calc(100% - 132px) 0, transparent 98%, #000) top / 100% 51% no-repeat,
      radial-gradient(circle 11px at calc(100% - 132px) 100%, transparent 98%, #000) bottom / 100% 51% no-repeat;
    transition: translate 320ms var(--rx-ease);
  }
  .ticket:hover {
    translate: 0 -3px;
  }
  .ticket.live {
    background: linear-gradient(120deg, color-mix(in oklab, var(--rx-live) 18%, transparent), rgb(255 255 255 / 3%));
  }
  .stub-main {
    display: flex;
    gap: 16px;
    padding: 16px 18px 8px 16px;
    min-width: 0;
  }
  .stub-main .poster {
    width: 64px;
  }
  .stub {
    grid-row: 1 / 3;
    grid-column: 2;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 8px;
    padding: 14px;
    border-left: 2px dashed rgb(255 255 255 / 14%);
    background: linear-gradient(180deg, var(--rx-accent-soft), transparent);
  }
  .admit {
    font: 700 11px/1 var(--rx-mono);
    letter-spacing: 0.18em;
    text-transform: uppercase;
    color: var(--rx-accent-2);
    writing-mode: horizontal-tb;
  }
  .code {
    font: 500 11px/1 var(--rx-mono);
    letter-spacing: 0.1em;
    color: var(--rx-faint);
  }
  .barcode {
    width: 84px;
    height: 34px;
    border-radius: 3px;
    background: repeating-linear-gradient(90deg, rgb(255 255 255 / 70%) 0 2px, transparent 2px 4px, rgb(255 255 255 / 70%) 4px 5px, transparent 5px 8px, rgb(255 255 255 / 70%) 8px 11px, transparent 11px 12px);
    opacity: 0.55;
  }
  .ticket-actions {
    grid-column: 1;
    padding: 4px 16px 16px 96px;
  }
  :global(:root:not([data-motion="full"])) .bg,
  :global(:root:not([data-motion="full"])) .dot,
  :global(:root:not([data-motion="full"])) .colon {
    animation: none;
  }
</style>
