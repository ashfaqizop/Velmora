<script lang="ts">
  // Reimagined Music sign-in: columns of chart artwork drift up and down on
  // a tilted plane behind a glass card, with rings of light round the icon.
  import { onMount } from "svelte";
  import * as api from "../../lib/api";
  import Art from "../../components/music/Art.svelte";
  import { musicSession } from "../../lib/music/session.svelte";
  import Marquee from "../kit/Marquee.svelte";
  import Ripple from "../kit/Ripple.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import GradientText from "../kit/GradientText.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import Button from "../kit/Button.svelte";
  import type { MusicItem } from "../../lib/types";

  let preview = $state<MusicItem[]>([]);

  onMount(async () => {
    try {
      const charts = await api.musicFeed("FEmusic_charts");
      preview = charts.shelves.flatMap((s) => s.items).filter((i) => i.thumbnails.length).slice(0, 30);
    } catch {
      // The card works without the wall.
    }
  });

  const COLS = 6;
  const columns = $derived(Array.from({ length: COLS }, (_, c) => preview.filter((_, i) => i % COLS === c)));
</script>

<div class="rx-gate">
  {#if preview.length}
    <div class="wall" aria-hidden="true">
      {#each columns as col, c (c)}
        <Marquee vertical reverse={c % 2 === 1} duration={38 + c * 6} gap={16} repeat={2} class="col">
          {#each col as p, i (p.id + i)}
            <Art thumbs={p.thumbnails} size={150} round={p.kind === "artist"} />
          {/each}
        </Marquee>
      {/each}
    </div>
  {/if}
  <div class="veil" aria-hidden="true"></div>

  <div class="card">
    <BorderBeam size={180} duration={9} />
    <div class="badge">
      <Ripple rings={4} base={70} step={34} />
      <span class="mark"><span class="rx-icon">music_note</span></span>
    </div>
    {#if musicSession.expired}
      <h1><SplitText text="Sign in again" /></h1>
      <BlurFade delay={300}>
        <p>Google ended your YouTube Music session. Sign in once more and everything picks up where it was.</p>
      </BlurFade>
    {:else}
      <h1><SplitText text="Your music," /> <BlurFade delay={360} y={10} class="in"><GradientText>in Velmora.</GradientText></BlurFade></h1>
      <BlurFade delay={500}>
        <p>Your mixes, playlists, likes and library from YouTube Music, with synced lyrics and the music videos.</p>
      </BlurFade>
    {/if}
    <BlurFade delay={650}>
      <Button variant="shimmer" size="lg" icon="login" disabled={musicSession.signingIn} onclick={() => musicSession.signIn()}>
        {musicSession.signingIn ? "Finish signing in in the window…" : "Sign in with Google"}
      </Button>
    </BlurFade>
    <BlurFade delay={800}>
      <ul>
        <li><span class="rx-icon">lock</span>You sign in on Google's own page. Your password never reaches Velmora.</li>
        <li><span class="rx-icon">info</span>Only Music needs it. Movies, series, anime and sports stay as they are.</li>
        <li><span class="rx-icon">logout</span>Sign out any time in Settings, under Music.</li>
      </ul>
    </BlurFade>
  </div>
</div>

<style>
  .rx-gate {
    position: relative;
    isolation: isolate;
    min-height: calc(100vh - 140px);
    display: grid;
    place-items: center;
    overflow: hidden;
    border-radius: var(--rx-r-xl);
    font-family: var(--rx-font);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .wall {
    position: absolute;
    inset: -30% -10%;
    z-index: -2;
    display: grid;
    grid-template-columns: repeat(6, 150px);
    gap: 16px;
    justify-content: center;
    transform: perspective(1200px) rotateX(28deg) rotateZ(-14deg) scale(1.1);
    opacity: 0.45;
  }
  .wall :global(.col) {
    height: 100%;
  }
  .wall :global(.art) {
    border-radius: 18px;
    box-shadow: 0 0 0 1px rgb(255 255 255 / 8%);
  }
  .veil {
    position: absolute;
    inset: 0;
    z-index: -1;
    background:
      radial-gradient(45% 55% at 50% 50%, rgb(4 4 6 / 92%), rgb(4 4 6 / 55%) 70%, rgb(4 4 6 / 80%)),
      radial-gradient(60% 50% at 50% 100%, var(--rx-accent-soft), transparent 70%);
  }
  .card {
    position: relative;
    width: min(540px, 90%);
    padding: 40px 40px 34px;
    border-radius: 32px;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 16px;
    background: linear-gradient(180deg, rgb(24 24 34 / 72%), rgb(10 10 16 / 82%));
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 40px 100px -30px rgb(0 0 0 / 95%),
      0 0 80px -40px var(--rx-accent-glow);
    backdrop-filter: blur(26px) saturate(160%);
  }
  .badge {
    position: relative;
    width: 64px;
    height: 64px;
    display: grid;
    place-items: center;
  }
  .badge :global(.ripple) {
    inset: auto;
    left: 50%;
    top: 50%;
    width: 340px;
    height: 340px;
    translate: -50% -50%;
    mask-image: radial-gradient(closest-side, #000 50%, transparent);
  }
  .mark {
    position: relative;
    display: grid;
    place-items: center;
    width: 56px;
    height: 56px;
    border-radius: 18px;
    color: #fff;
    background: linear-gradient(140deg, var(--rx-accent), var(--rx-accent-2));
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 30%) inset,
      0 14px 34px -8px var(--rx-accent-glow);
    --rx-icon-size: 28px;
    --rx-icon-fill: 1;
  }
  h1 {
    margin: 8px 0 0;
    font-size: 44px;
    font-weight: 700;
    letter-spacing: -0.05em;
    line-height: 1.02;
  }
  h1 :global(.in) {
    display: inline-block;
  }
  p {
    margin: 0;
    color: var(--rx-muted);
    line-height: 1.6;
  }
  ul {
    list-style: none;
    margin: 8px 0 0;
    padding: 16px 0 0;
    display: flex;
    flex-direction: column;
    gap: 10px;
    font-size: 13px;
    color: var(--rx-muted);
    border-top: 1px solid var(--rx-line);
  }
  li {
    display: flex;
    gap: 10px;
    align-items: flex-start;
    --rx-icon-size: 17px;
  }
  li .rx-icon {
    color: var(--rx-accent-2);
  }
</style>
