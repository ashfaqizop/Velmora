<script lang="ts">
  // One story card, drawn in its preset's style. Bold sets heavy grotesque
  // type to the left; editorial centres a serif with thin rules; terminal
  // frames mono type with bracket corners. Every layout enters in its own
  // way: numbers count up, lists stagger in, bars grow from the floor, art
  // scales in with a glow of the preset's colour.
  import SplitText from "../kit/SplitText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import NumberTicker from "../kit/NumberTicker.svelte";
  import GradientText from "../kit/GradientText.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import Avatar from "../../components/Avatar.svelte";
  import type { Preset } from "../../lib/wrapped/presets";
  import type { Art, Card } from "../../lib/wrapped/story";

  let {
    card,
    preset,
    me,
  }: {
    card: Card;
    preset: Preset;
    me: { avatar: string; name: string; username?: string };
  } = $props();

  const f = $derived(preset.font);
  const vars = $derived(
    [
      `--w-display:${f.display}`,
      `--w-body:${f.body}`,
      `--w-mono:${f.mono}`,
      `--w-weight:${f.weight}`,
      `--w-italic:${f.italic ? "italic" : "normal"}`,
      `--w-case:${f.upper ? "uppercase" : "none"}`,
      `--w-tracking:${f.tracking}em`,
      `--w-ink:${preset.ink}`,
      `--w-sub:${preset.sub}`,
      `--w-accent:${preset.accent}`,
      `--w-panel:${preset.panel}`,
    ].join(";"),
  );
  const kicker = $derived(preset.style === "terminal" ? `> ${card.kicker}` : card.kicker);
</script>

{#snippet art(a: Art, cls = "")}
  <span class="art {a.shape} {cls}">
    {#if a.url}<img src={a.url} alt="" referrerpolicy="no-referrer" draggable="false" />{:else}<span class="rx-icon">{a.icon}</span>{/if}
  </span>
{/snippet}

{#snippet head()}
  <p class="kicker">{kicker}</p>
  <h2 class="title"><SplitText text={card.title} delay={22} start={120} /></h2>
{/snippet}

<article class="card {card.layout} {preset.style}" style={vars}>
  {#if preset.style === "terminal"}
    <span class="corner tl" aria-hidden="true"></span><span class="corner tr" aria-hidden="true"></span>
    <span class="corner bl" aria-hidden="true"></span><span class="corner br" aria-hidden="true"></span>
  {/if}

  {#if card.layout === "number" && card.big}
    {@render head()}
    <div class="big">
      <NumberTicker value={card.big.value} duration={1800} class="num" />
      <span class="unit">{card.big.unit}</span>
    </div>
    {#if card.sub}<BlurFade delay={900}><p class="sub">{card.sub}</p></BlurFade>{/if}
  {:else if card.layout === "hero" && card.hero}
    <div class="hero-wrap">
      <div class="hero-art">{@render art(card.hero, "glow")}</div>
      <div class="hero-text">
        {@render head()}
        <BlurFade delay={520} y={16}><p class="name">{card.hero.name}</p></BlurFade>
        {#if card.hero.sub}<BlurFade delay={700}><p class="sub">{card.hero.sub}</p></BlurFade>{/if}
      </div>
    </div>
  {:else if card.layout === "list" && card.rows}
    {@render head()}
    <ol class="rows">
      {#each card.rows as r, i (i)}
        <BlurFade delay={260 + i * 110} y={14}>
          <li>
            <span class="rank">{preset.style === "terminal" ? String(i + 1).padStart(2, "0") : i + 1}</span>
            {#if r.art}{@render art(r.art)}{/if}
            <span class="txt"><b>{r.name}</b>{#if r.sub}<small>{r.sub}</small>{/if}</span>
            {#if r.value}<span class="val">{r.value}</span>{/if}
          </li>
        </BlurFade>
      {/each}
    </ol>
    {#if card.chips}
      <BlurFade delay={900}>
        <div class="chips">
          {#each card.chips as c (c.label)}<span class="chip"><span class="rx-icon">{c.icon}</span><b>{c.value}</b>{c.label}</span>{/each}
        </div>
      </BlurFade>
    {/if}
  {:else if card.layout === "bars" && card.bars}
    {@render head()}
    <div class="bars" role="img" aria-label="Listening by hour of the day">
      {#each card.bars.values as v, i (i)}
        <span class="col" class:peak={i === card.bars.peak} style:--h={Math.max(0.03, v)} style:--d="{200 + i * 28}ms">
          <span class="bar"></span>
          <small>{card.bars.labels[i]}</small>
        </span>
      {/each}
    </div>
    <BlurFade delay={1000}><p class="caption">{card.bars.caption}</p></BlurFade>
    {#if card.sub}<BlurFade delay={1150}><p class="sub">{card.sub}</p></BlurFade>{/if}
  {:else if card.layout === "persona" && card.persona}
    <p class="kicker">{kicker}</p>
    <p class="lead"><SplitText text={card.title} start={80} /></p>
    <h2 class="persona-name">
      <GradientText colors={[preset.ink, preset.accent, preset.ink, preset.accent]} speed={6}>{card.persona.name}</GradientText>
    </h2>
    <BlurFade delay={700}><p class="sub">{card.persona.line}</p></BlurFade>
  {:else if card.layout === "summary"}
    <div class="panel">
      <BorderBeam duration={10} size={260} from={preset.accent} to={preset.ink} />
      <div class="side">
        <div class="me">
          <Avatar value={me.avatar} size={64} ring={2} />
          <div><b>{me.name}</b>{#if me.username}<small>@{me.username}</small>{/if}</div>
        </div>
        <p class="kicker">{kicker}</p>
        <h2 class="title">{card.title}</h2>
        {#if card.persona}<p class="persona-small">{card.persona.name}</p>{/if}
        {#if card.big}
          <div class="big small">
            <NumberTicker value={card.big.value} duration={1500} class="num" />
            <span class="unit">{card.big.unit}</span>
          </div>
        {/if}
      </div>
      {#if card.rows?.length}
        <ol class="rows compact">
          {#each card.rows as r, i (i)}
            <BlurFade delay={200 + i * 90}>
              <li>
                <span class="rank">{i + 1}</span>
                {#if r.art}{@render art(r.art)}{/if}
                <span class="txt"><b>{r.name}</b>{#if r.sub}<small>{r.sub}</small>{/if}</span>
              </li>
            </BlurFade>
          {/each}
        </ol>
      {/if}
      {#if card.chips}
        <div class="chips wide">
          {#each card.chips as c (c.label)}<span class="chip"><span class="rx-icon">{c.icon}</span><b>{c.value}</b>{c.label}</span>{/each}
        </div>
      {/if}
    </div>
  {:else}
    <span class="moon rx-icon" aria-hidden="true">bedtime</span>
    {@render head()}
    {#if card.sub}<BlurFade delay={600}><p class="sub">{card.sub}</p></BlurFade>{/if}
  {/if}
</article>

<style>
  .card {
    position: relative;
    width: min(1120px, 100%);
    max-height: 100%;
    box-sizing: border-box;
    display: flex;
    flex-direction: column;
    justify-content: center;
    gap: 18px;
    padding: 24px 40px;
    color: var(--w-ink);
    font-family: var(--w-body);
  }
  .editorial {
    align-items: center;
    text-align: center;
  }

  .kicker {
    margin: 0;
    font: 500 13px/1 var(--w-mono);
    letter-spacing: 0.2em;
    text-transform: uppercase;
    color: var(--w-accent);
  }
  .editorial .kicker::before,
  .editorial .kicker::after {
    content: "";
    display: inline-block;
    width: 34px;
    height: 1px;
    margin: 0 14px;
    vertical-align: middle;
    background: currentColor;
    opacity: 0.6;
  }
  .title {
    margin: 0;
    max-width: 18ch;
    font-family: var(--w-display);
    font-weight: var(--w-weight);
    font-style: var(--w-italic);
    text-transform: var(--w-case);
    letter-spacing: var(--w-tracking);
    font-size: clamp(38px, 5.2vw, 76px);
    line-height: 0.98;
    text-wrap: balance;
    text-shadow: 0 12px 60px rgb(0 0 0 / 40%);
  }
  .editorial .title {
    font-size: clamp(46px, 6.2vw, 92px);
    line-height: 0.95;
  }
  .terminal .title {
    font-size: clamp(30px, 4vw, 56px);
    line-height: 1.05;
  }
  .sub {
    margin: 0;
    max-width: 46ch;
    font-size: clamp(16px, 1.45vw, 20px);
    line-height: 1.5;
    color: var(--w-sub);
  }
  .editorial .sub {
    margin-inline: auto;
  }

  /* ── Big number ── */
  .big {
    display: flex;
    align-items: baseline;
    flex-wrap: wrap;
    gap: 0 22px;
  }
  .editorial .big {
    justify-content: center;
  }
  .big :global(.num) {
    font-family: var(--w-display);
    font-weight: var(--w-weight);
    font-style: var(--w-italic);
    font-size: clamp(110px, 17vw, 260px);
    line-height: 0.82;
    letter-spacing: -0.06em;
    font-variant-numeric: tabular-nums;
    background: linear-gradient(180deg, var(--w-ink) 30%, var(--w-accent));
    -webkit-background-clip: text;
    background-clip: text;
    color: transparent;
    filter: drop-shadow(0 18px 60px rgb(0 0 0 / 35%));
  }
  .terminal .big :global(.num) {
    letter-spacing: -0.04em;
  }
  .unit {
    font: 600 clamp(20px, 2.2vw, 30px) / 1 var(--w-mono);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--w-sub);
  }
  .big.small :global(.num) {
    font-size: clamp(64px, 7vw, 104px);
  }
  .big.small .unit {
    font-size: 15px;
  }

  /* ── Art ── */
  .art {
    flex: none;
    display: grid;
    place-items: center;
    overflow: hidden;
    background: rgb(255 255 255 / 8%);
    color: var(--w-sub);
  }
  .art img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .art.square {
    width: 56px;
    height: 56px;
    border-radius: 12px;
  }
  .art.round {
    width: 56px;
    height: 56px;
    border-radius: 50%;
  }
  .art.poster {
    width: 44px;
    height: 66px;
    border-radius: 9px;
  }
  .art.wide {
    width: 96px;
    height: 54px;
    border-radius: 10px;
  }
  .terminal .art {
    border-radius: 2px;
  }

  /* ── Hero ── */
  .hero-wrap {
    display: grid;
    grid-template-columns: auto 1fr;
    align-items: center;
    gap: clamp(28px, 4vw, 64px);
  }
  .editorial .hero-wrap {
    grid-template-columns: 1fr;
    justify-items: center;
  }
  .hero-text {
    display: flex;
    flex-direction: column;
    gap: 16px;
  }
  .editorial .hero-text {
    align-items: center;
  }
  .hero-art .art {
    animation: rise 1100ms var(--rx-ease) both;
  }
  .hero-art .art.square,
  .hero-art .art.round {
    width: clamp(220px, 26vw, 380px);
    height: clamp(220px, 26vw, 380px);
    border-radius: 28px;
  }
  .hero-art .art.round {
    border-radius: 50%;
  }
  .hero-art .art.poster {
    width: clamp(180px, 19vw, 280px);
    height: clamp(270px, 28.5vw, 420px);
    border-radius: 20px;
  }
  .hero-art .art.wide {
    width: clamp(320px, 38vw, 560px);
    height: clamp(180px, 21.4vw, 315px);
    border-radius: 22px;
  }
  .editorial .hero-art .art.square,
  .editorial .hero-art .art.round {
    width: clamp(180px, 20vw, 290px);
    height: clamp(180px, 20vw, 290px);
  }
  .editorial .hero-art .art.wide {
    width: clamp(280px, 30vw, 460px);
    height: clamp(158px, 17vw, 259px);
  }
  .terminal .hero-art .art {
    border-radius: 4px;
    outline: 1px solid var(--w-accent);
    outline-offset: 8px;
  }
  .art.glow {
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 14%) inset,
      0 40px 90px -30px rgb(0 0 0 / 80%),
      0 0 120px -20px var(--w-accent);
  }
  .art.glow .rx-icon {
    --rx-icon-size: 72px;
  }
  @keyframes rise {
    from {
      opacity: 0;
      transform: scale(0.86) translateY(24px);
      filter: blur(12px);
    }
  }
  .name {
    margin: 0;
    font-family: var(--w-display);
    font-weight: var(--w-weight);
    font-style: var(--w-italic);
    text-transform: var(--w-case);
    letter-spacing: var(--w-tracking);
    font-size: clamp(40px, 5.4vw, 84px);
    line-height: 0.95;
    color: var(--w-accent);
    text-wrap: balance;
  }
  .hero .title {
    font-size: clamp(22px, 2.4vw, 34px);
    line-height: 1.1;
    color: var(--w-sub);
    text-shadow: none;
  }
  .editorial.hero .title {
    font-size: clamp(26px, 2.8vw, 40px);
  }

  /* ── List ── */
  .rows {
    list-style: none;
    margin: 6px 0 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: 8px;
    width: min(760px, 100%);
  }
  .editorial .rows {
    margin-inline: auto;
    text-align: left;
  }
  li {
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 10px 16px 10px 10px;
    border-radius: 18px;
    background: var(--w-panel);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 9%) inset;
    backdrop-filter: blur(18px);
  }
  .terminal li {
    border-radius: 2px;
    background: transparent;
    box-shadow: none;
    border-bottom: 1px dashed color-mix(in oklab, var(--w-accent) 45%, transparent);
  }
  .rank {
    width: 44px;
    flex: none;
    text-align: center;
    font-family: var(--w-display);
    font-weight: var(--w-weight);
    font-style: var(--w-italic);
    font-size: 30px;
    letter-spacing: -0.04em;
    color: var(--w-ink);
  }
  li:first-child .rank {
    color: var(--w-accent);
  }
  .terminal .rank {
    font-size: 18px;
    color: var(--w-accent);
  }
  .txt {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 3px;
  }
  .txt b,
  .txt small {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .txt b {
    font-size: 18px;
    font-weight: 650;
  }
  .txt small {
    font-size: 13.5px;
    color: var(--w-sub);
  }
  .val {
    font: 500 13px/1 var(--w-mono);
    color: var(--w-sub);
    white-space: nowrap;
  }

  .chips {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 6px;
  }
  .editorial .chips {
    justify-content: center;
  }
  .chip {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 8px 13px;
    border-radius: 99px;
    font-size: 13px;
    color: var(--w-sub);
    background: var(--w-panel);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
    --rx-icon-size: 16px;
  }
  .chip .rx-icon {
    color: var(--w-accent);
  }
  .chip b {
    color: var(--w-ink);
  }
  .terminal .chip {
    border-radius: 2px;
  }

  /* ── Bars ── */
  .bars {
    width: 100%;
    height: clamp(180px, 30vh, 300px);
    display: grid;
    grid-template-columns: repeat(24, 1fr);
    align-items: end;
    gap: clamp(3px, 0.5vw, 8px);
    margin-top: 10px;
  }
  .col {
    height: 100%;
    display: flex;
    flex-direction: column;
    justify-content: flex-end;
    align-items: center;
    gap: 8px;
  }
  .bar {
    width: 100%;
    height: calc(var(--h) * 100%);
    border-radius: 8px 8px 3px 3px;
    background: linear-gradient(180deg, color-mix(in oklab, var(--w-ink) 75%, transparent), color-mix(in oklab, var(--w-ink) 18%, transparent));
    transform-origin: bottom;
    animation: grow 900ms var(--rx-ease) var(--d) both;
  }
  .peak .bar {
    background: linear-gradient(180deg, var(--w-accent), color-mix(in oklab, var(--w-accent) 30%, transparent));
    box-shadow: 0 0 40px -6px var(--w-accent);
  }
  .terminal .bar {
    border-radius: 0;
  }
  .col small {
    height: 12px;
    font: 500 11px/1 var(--w-mono);
    color: var(--w-sub);
  }
  @keyframes grow {
    from {
      transform: scaleY(0);
      opacity: 0;
    }
  }
  .caption {
    margin: 0;
    font: 500 13px/1.4 var(--w-mono);
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--w-sub);
  }

  /* ── Persona ── */
  .lead {
    margin: 0;
    font-size: clamp(20px, 2vw, 28px);
    color: var(--w-sub);
  }
  .persona-name {
    margin: 0;
    font-family: var(--w-display);
    font-weight: var(--w-weight);
    font-style: var(--w-italic);
    text-transform: var(--w-case);
    letter-spacing: var(--w-tracking);
    font-size: clamp(64px, 10vw, 160px);
    line-height: 0.88;
    text-wrap: balance;
    animation: rise 1200ms var(--rx-ease) 250ms both;
  }

  /* ── Summary ── */
  .summary {
    padding: 0;
  }
  .panel {
    position: relative;
    display: grid;
    grid-template-columns: minmax(300px, 0.9fr) 1.1fr;
    gap: 28px 36px;
    padding: 34px;
    border-radius: 34px;
    text-align: left;
    background: var(--w-panel);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 12%) inset,
      0 50px 120px -40px rgb(0 0 0 / 90%);
    backdrop-filter: blur(28px) saturate(1.3);
    animation: rise 900ms var(--rx-ease) both;
  }
  .terminal .panel {
    border-radius: 4px;
  }
  .side {
    display: flex;
    flex-direction: column;
    gap: 12px;
  }
  .me {
    display: flex;
    align-items: center;
    gap: 14px;
    margin-bottom: 14px;
  }
  .me b {
    display: block;
    font-size: 19px;
  }
  .me small {
    font: 400 12.5px/1.4 var(--w-mono);
    color: var(--w-sub);
  }
  .summary .title {
    font-size: clamp(34px, 3.6vw, 54px);
  }
  .summary .kicker::before,
  .summary .kicker::after {
    display: none;
  }
  .persona-small {
    margin: 0;
    font-family: var(--w-display);
    font-style: var(--w-italic);
    font-weight: var(--w-weight);
    font-size: clamp(22px, 2.2vw, 30px);
    color: var(--w-accent);
  }
  .side .big {
    margin-top: auto;
  }
  .rows.compact {
    margin: 0;
    width: 100%;
    gap: 6px;
  }
  .rows.compact li {
    padding: 7px 12px 7px 8px;
  }
  .rows.compact .rank {
    width: 30px;
    font-size: 22px;
  }
  .rows.compact .art.square,
  .rows.compact .art.round {
    width: 46px;
    height: 46px;
  }
  .rows.compact .art.poster {
    width: 36px;
    height: 54px;
  }
  .chips.wide {
    grid-column: 1 / -1;
    margin: 0;
  }

  /* ── Quiet ── */
  .moon {
    --rx-icon-size: 64px;
    color: var(--w-accent);
  }

  /* ── Terminal frame ── */
  .corner {
    position: absolute;
    width: 22px;
    height: 22px;
    border: 0 solid var(--w-accent);
    opacity: 0.8;
  }
  .tl {
    top: 0;
    left: 0;
    border-width: 2px 0 0 2px;
  }
  .tr {
    top: 0;
    right: 0;
    border-width: 2px 2px 0 0;
  }
  .bl {
    bottom: 0;
    left: 0;
    border-width: 0 0 2px 2px;
  }
  .br {
    bottom: 0;
    right: 0;
    border-width: 0 2px 2px 0;
  }

  @media (max-width: 900px) {
    .hero-wrap,
    .panel {
      grid-template-columns: 1fr;
    }
  }
  :global(:root:not([data-motion="full"])) .hero-art .art,
  :global(:root:not([data-motion="full"])) .bar,
  :global(:root:not([data-motion="full"])) .persona-name,
  :global(:root:not([data-motion="full"])) .panel {
    animation: none;
  }
</style>
