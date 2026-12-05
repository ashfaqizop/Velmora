<script lang="ts">
  // Reimagined Music Home: a greeting in big type over a dot field lit by
  // what's playing (or the accent), a card to pick up the current song or
  // shuffle Quick picks, mood pills, your own mixes, then YouTube Music's
  // shelves, with more as you scroll.
  import { onMount } from "svelte";
  import * as api from "../../lib/api";
  import Shelf from "./Shelf.svelte";
  import Mixes from "./Mixes.svelte";
  import Art from "../../components/music/Art.svelte";
  import AdSlot from "../../components/AdSlot.svelte";
  import { artists, greeting, musicUi, openItem } from "../../lib/music/ui.svelte";
  import { musicHome } from "../../lib/music/feeds.svelte";
  import { musicSession } from "../../lib/music/session.svelte";
  import { musicPlayer } from "../../lib/music/player.svelte";
  import DotPattern from "../kit/DotPattern.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import GradientText from "../kit/GradientText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import MagicCard from "../kit/MagicCard.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import Button from "../kit/Button.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import { pointer } from "../kit/actions";
  import type { MusicItem } from "../../lib/types";

  let moods = $state<MusicItem[]>([]);
  let sentinel = $state<HTMLElement>();

  const first = $derived(musicSession.account?.name?.split(" ")[0]);
  const cur = $derived(musicPlayer.current);
  const tint = $derived(musicUi.colors?.base ?? "var(--rx-accent)");
  const quick = $derived(musicHome.shelves.find((s) => s.display === "list"));
  const today = new Date().toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" });
  const hour = new Date().getHours();
  const sky = hour < 5 || hour >= 20 ? "bedtime" : hour < 12 ? "wb_twilight" : hour < 18 ? "light_mode" : "wb_twilight";

  onMount(() => {
    musicHome.load();
    api
      .musicFeed("FEmusic_moods_and_genres")
      .then((f) => (moods = f.shelves[0]?.items.slice(0, 14) ?? []))
      .catch(() => {});
    const io = new IntersectionObserver(([e]) => e.isIntersecting && musicHome.more(), { rootMargin: "600px" });
    if (sentinel) io.observe(sentinel);
    return () => io.disconnect();
  });

  function shuffleQuick() {
    if (!quick) return;
    if (!musicPlayer.shuffle) musicPlayer.toggleShuffle();
    musicPlayer.playList(quick.items, Math.floor(Math.random() * quick.items.length), quick.title);
  }
  function openFull() {
    musicUi.fullTab = "lyrics";
    musicUi.setFull(true);
  }
</script>

<div class="rx-mhome">
  <header class="hero" style:--tint={tint} use:pointer>
    <DotPattern gap={20} glow mask="radial-gradient(ellipse 70% 90% at 20% 40%, #000 20%, transparent 75%)" />
    <span class="light" aria-hidden="true"></span>
    <div class="hello">
      <BlurFade delay={60}>
        <span class="kicker"><span class="rx-icon">{sky}</span>{today}</span>
      </BlurFade>
      <h1>
        <SplitText text={greeting() + (first ? "," : "")} start={120} />
        {#if first}<BlurFade delay={520} y={12} class="name-wrap"><GradientText class="name">{first}</GradientText></BlurFade>{/if}
      </h1>
      <BlurFade delay={700}>
        <p class="lede">Your mixes, your library and everything new from YouTube Music.</p>
      </BlurFade>
    </div>

    <BlurFade delay={420} class="side">
      {#if cur}
        <MagicCard class="np" spot={tint} interactive onclick={openFull}>
          <BorderBeam size={140} duration={6} from={tint} to="var(--rx-accent-2)" />
          <div class="np-in">
            <span class="np-art"><Art thumbs={cur.thumbnails} size={92} alt="" /></span>
            <span class="np-text">
              <span class="np-label">
                {#if musicPlayer.playing}<span class="eq"><i></i><i></i><i></i></span>Now playing{:else}Paused{/if}
              </span>
              <strong>{cur.title}</strong>
              <span class="np-by">{artists(cur)}</span>
            </span>
            <span class="rx-icon np-go">open_in_full</span>
          </div>
        </MagicCard>
      {:else if quick}
        <MagicCard class="np">
          <div class="np-in start">
            <span class="stack" aria-hidden="true">
              {#each quick.items.slice(0, 3) as s, i (s.id + i)}
                <span class="stack-art" style:--k={i}><Art thumbs={s.thumbnails} size={72} alt="" /></span>
              {/each}
            </span>
            <span class="np-text">
              <span class="np-label">Ready when you are</span>
              <strong>{quick.title}</strong>
              <span class="np-by">{quick.items.length} songs picked for you</span>
            </span>
          </div>
          <div class="np-actions">
            <Button variant="shimmer" icon="shuffle" onclick={shuffleQuick}>Shuffle</Button>
          </div>
        </MagicCard>
      {/if}
    </BlurFade>
  </header>

  {#if moods.length}
    <nav class="moods" aria-label="Moods and genres">
      {#each moods as m, i (m.id + (m.params ?? ""))}
        <button class="mood" style:--tint={m.tint ?? "var(--rx-accent)"} style:--i={i} onclick={() => openItem(m)}>
          <span class="dot" aria-hidden="true"></span>{m.title}
        </button>
      {/each}
    </nav>
  {/if}

  {#if musicHome.loading && !musicHome.shelves.length}
    <div class="loading">
      <DotMatrix pattern="bars" size={30} label="Loading your music" />
      {#each Array(3) as _, i (i)}
        <div class="ghost">
          <span class="g-title"></span>
          <div class="g-row">
            {#each Array(7) as __, j (j)}<span class="g-card" style:animation-delay="{j * 90}ms"></span>{/each}
          </div>
        </div>
      {/each}
    </div>
  {:else if musicHome.error && !musicHome.shelves.length}
    <div class="empty">
      <DotMatrix pattern="blink" size={40} />
      <h2>YouTube Music didn't answer</h2>
      <p>{musicHome.error}</p>
      <Button variant="glass" icon="refresh" onclick={() => musicHome.load(true)}>Try again</Button>
    </div>
  {:else}
    <Mixes />
    {#each musicHome.shelves as shelf, i (shelf.id)}
      <Shelf {shelf} />
      {#if i === 2}<AdSlot id="music" />{/if}
    {/each}
  {/if}
  <div bind:this={sentinel} class="sentinel">
    {#if musicHome.loadingMore}<DotMatrix pattern="snake" size={22} />{/if}
  </div>
</div>

<style>
  .rx-mhome {
    display: flex;
    flex-direction: column;
    gap: 40px;
    padding-bottom: 140px;
    font-family: var(--rx-font);
  }
  .hero {
    position: relative;
    isolation: isolate;
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(300px, 400px);
    align-items: end;
    gap: 32px;
    padding: 44px 40px 40px;
    margin-top: 4px;
    border-radius: var(--rx-r-xl);
    overflow: hidden;
    background:
      radial-gradient(90% 120% at 0% 0%, color-mix(in oklab, var(--tint) 22%, transparent), transparent 60%),
      linear-gradient(180deg, rgb(255 255 255 / 3%), rgb(255 255 255 / 1%));
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      var(--rx-shadow);
    transition: background 900ms ease;
    --hover: 0;
  }
  .hero :global(.dots) {
    z-index: -1;
    color: color-mix(in oklab, var(--tint) 60%, white);
    opacity: 0.35;
  }
  .light {
    position: absolute;
    inset: 0;
    z-index: -1;
    background: radial-gradient(420px circle at var(--mx, 30%) var(--my, 40%), color-mix(in oklab, var(--tint) 18%, transparent), transparent 70%);
    opacity: var(--hover);
    transition: opacity 500ms ease;
    pointer-events: none;
  }
  .hello {
    min-width: 0;
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 6px 12px 6px 9px;
    border-radius: 99px;
    font: 500 12px/1 var(--rx-mono);
    letter-spacing: 0.02em;
    color: var(--rx-muted);
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 15px;
  }
  .kicker .rx-icon {
    color: var(--rx-accent-2);
  }
  h1 {
    margin: 18px 0 0;
    font-size: clamp(44px, 5.4vw, 80px);
    line-height: 0.98;
    font-weight: 680;
    letter-spacing: -0.055em;
    color: var(--rx-ink);
  }
  h1 :global(.name-wrap) {
    display: block;
  }
  h1 :global(.name) {
    display: inline-block;
    padding-bottom: 0.08em;
  }
  .lede {
    margin: 16px 0 0;
    max-width: 460px;
    font-size: 15px;
    line-height: 1.55;
    color: var(--rx-muted);
  }
  .hero :global(.side) {
    min-width: 0;
  }
  .hero :global(.np) {
    width: 100%;
  }
  .np-in {
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 16px;
  }
  .np-art {
    flex: none;
    border-radius: 14px;
    overflow: hidden;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 10%),
      0 16px 30px -12px rgb(0 0 0 / 90%);
  }
  .np-art :global(.art) {
    border-radius: 14px;
  }
  .np-text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 3px;
  }
  .np-label {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    font: 500 11px/1.3 var(--rx-mono);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--rx-accent-2);
  }
  .np-text strong {
    font-size: 17px;
    font-weight: 640;
    letter-spacing: -0.02em;
    color: var(--rx-ink);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .np-by {
    font-size: 13px;
    color: var(--rx-muted);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .np-go {
    color: var(--rx-faint);
    --rx-icon-size: 18px;
    align-self: flex-start;
  }
  .stack {
    position: relative;
    flex: none;
    width: 112px;
    height: 80px;
  }
  .stack-art {
    position: absolute;
    top: 4px;
    left: calc(var(--k) * 20px);
    z-index: calc(3 - var(--k));
    border-radius: 12px;
    overflow: hidden;
    rotate: calc((var(--k) - 1) * 6deg);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 12%),
      0 12px 24px -8px rgb(0 0 0 / 90%);
    transition: rotate 500ms var(--rx-ease), translate 500ms var(--rx-ease);
  }
  .stack-art :global(.art) {
    border-radius: 12px;
  }
  .hero:hover .stack-art {
    rotate: calc((var(--k) - 1) * 11deg);
    translate: calc((var(--k) - 1) * 6px) -3px;
  }
  .np-actions {
    display: flex;
    gap: 8px;
    padding: 0 16px 16px;
  }
  .eq {
    display: inline-flex;
    align-items: flex-end;
    gap: 2px;
    height: 11px;
  }
  .eq i {
    width: 2.5px;
    border-radius: 2px;
    background: currentColor;
    animation: rx-eq 900ms ease-in-out infinite;
  }
  .eq i:nth-child(2) {
    animation-delay: -300ms;
  }
  .eq i:nth-child(3) {
    animation-delay: -600ms;
  }
  @keyframes rx-eq {
    0%,
    100% {
      height: 30%;
    }
    50% {
      height: 100%;
    }
  }

  .moods {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: -14px;
  }
  .mood {
    all: unset;
    display: inline-flex;
    align-items: center;
    gap: 9px;
    padding: 9px 16px 9px 13px;
    border-radius: 99px;
    cursor: pointer;
    font: 560 13.5px/1 var(--rx-font);
    color: var(--rx-ink);
    background: linear-gradient(180deg, rgb(255 255 255 / 6%), rgb(255 255 255 / 2%));
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    animation: rx-pop 560ms var(--rx-ease) both;
    animation-delay: calc(var(--i) * 30ms + 300ms);
    transition:
      background 220ms ease,
      box-shadow 260ms ease,
      translate 300ms var(--rx-ease);
  }
  .mood:hover,
  .mood:focus-visible {
    translate: 0 -2px;
    background: linear-gradient(180deg, color-mix(in oklab, var(--tint) 22%, transparent), color-mix(in oklab, var(--tint) 8%, transparent));
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--tint) 50%, transparent) inset,
      0 10px 24px -12px color-mix(in oklab, var(--tint) 70%, transparent);
  }
  .dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: var(--tint);
    box-shadow: 0 0 10px 1px color-mix(in oklab, var(--tint) 70%, transparent);
  }
  @keyframes rx-pop {
    from {
      opacity: 0;
      translate: 0 8px;
      scale: 0.96;
    }
  }

  .loading {
    display: flex;
    flex-direction: column;
    gap: 30px;
  }
  .ghost {
    display: flex;
    flex-direction: column;
    gap: 14px;
  }
  .g-title {
    width: 220px;
    height: 24px;
    border-radius: 8px;
    background: rgb(255 255 255 / 4%);
  }
  .g-row {
    display: flex;
    gap: 20px;
    overflow: hidden;
  }
  .g-card {
    flex: none;
    width: 168px;
    aspect-ratio: 1;
    border-radius: 16px;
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
    gap: 12px;
    padding: 70px 0;
    text-align: center;
  }
  .empty h2 {
    margin: 10px 0 0;
    font: 640 22px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .empty p {
    margin: 0 0 8px;
    color: var(--rx-muted);
  }
  .sentinel {
    display: grid;
    place-items: center;
    min-height: 40px;
  }
  :global(:root:not([data-motion="full"])) .mood,
  :global(:root:not([data-motion="full"])) .g-card,
  :global(:root:not([data-motion="full"])) .eq i {
    animation: none;
  }
  @media (max-width: 1100px) {
    .hero {
      grid-template-columns: 1fr;
    }
  }
</style>
