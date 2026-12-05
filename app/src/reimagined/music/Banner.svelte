<script lang="ts">
  // Reimagined header for album, playlist and artist pages.
  // Albums and playlists: the cover tilts in a glass frame with a beam round
  // it, over its own colours blurred into a slow-moving wash.
  // Artists: the photo fills the whole band and the name sits over it in
  // giant type.
  import type { Snippet } from "svelte";
  import Art from "../../components/music/Art.svelte";
  import { art } from "../../lib/music/ui.svelte";
  import DotPattern from "../kit/DotPattern.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import { pointer, tilt } from "../kit/actions";
  import type { MusicThumb } from "../../lib/types";

  let {
    title,
    thumbs,
    kicker,
    meta,
    description,
    round = false,
    actions,
  }: {
    title: string;
    thumbs: MusicThumb[];
    kicker?: string;
    meta?: string;
    description?: string | null;
    round?: boolean;
    actions?: Snippet;
  } = $props();

  const bg = $derived(art(thumbs, round ? 1200 : 600));
  const parts = $derived((meta ?? "").split(" · ").filter(Boolean));
  let open = $state(false);
</script>

<header class="rx-banner" class:artist={round} use:pointer>
  {#if bg}
    <div class="wash" style:background-image="url(&quot;{bg}&quot;)" aria-hidden="true"></div>
  {/if}
  <div class="shade" aria-hidden="true"></div>
  <DotPattern gap={18} mask="radial-gradient(ellipse 80% 80% at 70% 30%, #000 10%, transparent 70%)" />
  <span class="light" aria-hidden="true"></span>

  <div class="inner">
    {#if !round}
      <div class="cover" data-vt-hero use:tilt={8}>
        {#if bg}<span class="reflect" style:background-image="url(&quot;{bg}&quot;)" aria-hidden="true"></span>{/if}
        <Art {thumbs} size={236} alt={title} />
        <BorderBeam size={160} duration={8} />
      </div>
    {/if}
    <div class="text">
      {#if kicker}
        <BlurFade delay={40}><span class="kicker"><span class="dot"></span>{kicker}</span></BlurFade>
      {/if}
      <h1><SplitText text={title} start={80} delay={22} /></h1>
      {#if parts.length}
        <BlurFade delay={260}>
          <span class="meta">
            {#each parts as p, i (i)}{#if i}<span class="sep">/</span>{/if}<span>{p}</span>{/each}
          </span>
        </BlurFade>
      {/if}
      {#if description}
        <BlurFade delay={340}>
          <button class="desc" class:open onclick={() => (open = !open)}>{description}</button>
        </BlurFade>
      {/if}
      {#if actions}
        <BlurFade delay={420}><div class="actions">{@render actions()}</div></BlurFade>
      {/if}
    </div>
  </div>
</header>

<style>
  .rx-banner {
    position: relative;
    isolation: isolate;
    overflow: hidden;
    margin: 4px 0 6px;
    border-radius: var(--rx-r-xl);
    font-family: var(--rx-font);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      var(--rx-shadow);
    --hover: 0;
  }
  .wash {
    position: absolute;
    inset: -80px;
    z-index: -3;
    background-size: cover;
    background-position: center;
    filter: blur(70px) saturate(1.7);
    opacity: 0.6;
    animation: rx-drift 22s ease-in-out infinite alternate;
  }
  .artist .wash {
    inset: 0;
    filter: saturate(1.05);
    opacity: 1;
    background-position: center 25%;
    animation: rx-kb 30s ease-in-out infinite alternate;
  }
  @keyframes rx-drift {
    to {
      transform: scale(1.15) translate(3%, -3%) rotate(3deg);
    }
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
      linear-gradient(180deg, rgb(4 4 6 / 10%), rgb(4 4 6 / 78%)),
      linear-gradient(90deg, rgb(4 4 6 / 55%), transparent 70%);
  }
  .artist .shade {
    background:
      linear-gradient(180deg, rgb(4 4 6 / 0%) 30%, rgb(4 4 6 / 92%)),
      linear-gradient(90deg, rgb(4 4 6 / 70%), transparent 65%);
  }
  .rx-banner :global(.dots) {
    z-index: -1;
    opacity: 0.25;
  }
  .light {
    position: absolute;
    inset: 0;
    z-index: -1;
    background: radial-gradient(480px circle at var(--mx, 50%) var(--my, 50%), rgb(255 255 255 / 7%), transparent 70%);
    opacity: var(--hover);
    transition: opacity 500ms ease;
    pointer-events: none;
  }
  .inner {
    display: flex;
    align-items: flex-end;
    gap: 36px;
    padding: 44px 40px 36px;
  }
  .artist .inner {
    min-height: 380px;
    padding-top: 120px;
  }
  .cover {
    position: relative;
    flex: none;
    border-radius: 22px;
    transform-style: preserve-3d;
    transition: transform 420ms var(--rx-ease);
  }
  .cover :global(.art) {
    position: relative;
    border-radius: 22px;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 14%),
      0 34px 70px -26px rgb(0 0 0 / 95%);
  }
  .reflect {
    position: absolute;
    inset: 18% 6% -10%;
    border-radius: 22px;
    background-size: cover;
    filter: blur(34px) saturate(2);
    opacity: 0.75;
  }
  .cover :global(.beam) {
    border-radius: 22px;
  }
  .text {
    display: flex;
    flex-direction: column;
    gap: 12px;
    min-width: 0;
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 6px 12px 6px 10px;
    border-radius: 99px;
    font: 500 11.5px/1 var(--rx-mono);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--rx-ink);
    background: rgb(255 255 255 / 8%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 12%) inset;
    backdrop-filter: blur(10px);
  }
  .dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: var(--rx-accent-2);
    box-shadow: 0 0 10px 2px var(--rx-accent-glow);
  }
  h1 {
    margin: 0;
    font-size: clamp(40px, 5.2vw, 78px);
    font-weight: 700;
    letter-spacing: -0.055em;
    line-height: 0.98;
    color: #fff;
    text-wrap: balance;
  }
  .artist h1 {
    font-size: clamp(56px, 8vw, 120px);
    letter-spacing: -0.065em;
    text-shadow: 0 10px 40px rgb(0 0 0 / 50%);
  }
  .meta {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
    font: 500 12.5px/1.4 var(--rx-mono);
    color: rgb(255 255 255 / 72%);
  }
  .sep {
    color: rgb(255 255 255 / 28%);
  }
  .desc {
    all: unset;
    cursor: pointer;
    max-width: 720px;
    font-size: 13.5px;
    line-height: 1.6;
    color: rgb(255 255 255 / 62%);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  .desc.open {
    -webkit-line-clamp: unset;
    line-clamp: unset;
  }
  .actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
    margin-top: 6px;
  }
  :global(:root:not([data-motion="full"])) .wash {
    animation: none;
  }
</style>
