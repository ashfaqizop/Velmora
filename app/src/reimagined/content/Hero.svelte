<script lang="ts">
  // Reimagined Home hero: a full-bleed spotlight. The artwork drifts slowly
  // and leans away from the pointer, the title rises letter by letter, a
  // beam runs round the frame, and story-style thumbnails at the bottom
  // right fill up as each slide plays.
  import { onMount } from "svelte";
  import { fade } from "svelte/transition";
  import type { TitleSummary } from "../../lib/types";
  import { kindLabel, library, nav } from "../../lib/state.svelte";
  import { pointer } from "../kit/actions";
  import SplitText from "../kit/SplitText.svelte";
  import ShinyText from "../kit/ShinyText.svelte";
  import Button from "../kit/Button.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";

  let { items, loading = false }: { items: TitleSummary[]; loading?: boolean } = $props();

  const SLIDE_MS = 8000;
  let index = $state(0);
  let paused = $state(false);
  let started = $state(performance.now());
  const current = $derived(items[index % Math.max(items.length, 1)]);
  const saved = $derived(current ? library.has(current) : false);

  function go(i: number) {
    index = (i + items.length) % items.length;
    started = performance.now();
  }

  // Progress of the current slide, for the story bar (paused on hover).
  let progress = $state(0);
  onMount(() => {
    let raf = 0;
    let last = performance.now();
    const tick = (now: number) => {
      raf = requestAnimationFrame(tick);
      if (paused || document.hidden || items.length < 2) {
        started += now - last;
      } else if (now - started >= SLIDE_MS) go(index + 1);
      last = now;
      progress = Math.min(1, (now - started) / SLIDE_MS);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  });
</script>

{#if loading || !current}
  <div class="hero ghost">
    <DotMatrix pattern="ripple" size={44} text="Loading" />
  </div>
{:else}
  <section
    class="hero"
    aria-roledescription="carousel"
    aria-label="Trending now"
    onmouseenter={() => (paused = true)}
    onmouseleave={() => (paused = false)}
    use:pointer
  >
    {#key current}
      <div class="art" style:background-image={`url("${current.backdrop ?? current.poster}")`} transition:fade={{ duration: 900 }}></div>
    {/key}
    <div class="scrim"></div>
    <div class="spot"></div>

    {#key current}
      <div class="content">
        <span class="pill" in:fade={{ duration: 400 }}>
          <span class="flame rx-icon">local_fire_department</span>
          <ShinyText>Trending now · #{index + 1}</ShinyText>
        </span>
        <h1><SplitText text={current.name} delay={22} start={80} /></h1>
        <div class="meta" in:fade={{ duration: 500, delay: 250 }}>
          {#if current.rating}<span class="chip star"><span class="rx-icon">star</span>{current.rating.toFixed(1)}</span>{/if}
          {#if current.year}<span class="chip">{current.year}</span>{/if}
          <span class="chip">{kindLabel[current.kind]}</span>
          {#each current.badges ?? [] as b (b)}<span class="chip tag">{b}</span>{/each}
        </div>
        {#if current.overview}<p class="overview" in:fade={{ duration: 600, delay: 350 }}>{current.overview}</p>{/if}
        <div class="actions" in:fade={{ duration: 600, delay: 420 }}>
          <Button variant="shimmer" size="lg" icon="play_arrow" onclick={() => nav.go({ name: "title", title: current })}>Watch now</Button>
          <Button variant="glass" size="lg" icon={saved ? "check" : "add"} onclick={() => library.toggle(current)}>{saved ? "In My List" : "My List"}</Button>
          <IconButton icon="info" label="Details" variant="glass" size={50} onclick={() => nav.go({ name: "title", title: current })} />
        </div>
      </div>
    {/key}

    {#if items.length > 1}
      <div class="stories" role="tablist" aria-label="Choose slide">
        {#each items as item, i (item.origin.id + i)}
          <button
            class="story"
            class:on={i === index}
            role="tab"
            aria-selected={i === index}
            aria-label={item.name}
            onclick={() => go(i)}
            style:background-image={`url("${item.backdrop ?? item.poster}")`}
          >
            <span class="fill" style:width="{i === index ? progress * 100 : i < index ? 100 : 0}%"></span>
          </button>
        {/each}
      </div>
    {/if}
    <BorderBeam size={220} duration={10} />
  </section>
{/if}

<style>
  .hero {
    position: relative;
    height: clamp(420px, 58vh, 600px);
    border-radius: 28px;
    overflow: hidden;
    isolation: isolate;
    background: #08080c;
    box-shadow:
      0 0 0 1px var(--rx-line),
      0 40px 80px -40px rgb(0 0 0 / 95%);
  }
  .ghost {
    display: grid;
    place-items: center;
    background:
      radial-gradient(60% 80% at 30% 40%, color-mix(in oklab, var(--rx-accent) 14%, transparent), transparent 70%),
      rgb(255 255 255 / 2.5%);
  }
  .art {
    position: absolute;
    inset: -4%;
    background: center 25% / cover no-repeat;
    translate: calc((var(--mx-p, 0.5) - 0.5) * -18px) calc((var(--my-p, 0.5) - 0.5) * -12px);
    animation: kenburns 24s ease-in-out infinite alternate;
    transition: translate 900ms var(--rx-ease);
  }
  @keyframes kenburns {
    from {
      scale: 1.02;
    }
    to {
      scale: 1.12;
    }
  }
  .scrim {
    position: absolute;
    inset: 0;
    background:
      linear-gradient(90deg, rgb(4 4 6 / 92%) 0%, rgb(4 4 6 / 65%) 32%, transparent 68%),
      linear-gradient(0deg, rgb(4 4 6 / 90%) 0%, transparent 45%),
      linear-gradient(180deg, rgb(4 4 6 / 35%), transparent 25%);
  }
  .spot {
    position: absolute;
    inset: 0;
    background: radial-gradient(520px circle at var(--mx, 30%) var(--my, 40%), color-mix(in oklab, var(--rx-accent) 16%, transparent), transparent 65%);
    mix-blend-mode: screen;
    opacity: var(--hover, 0);
    transition: opacity 400ms ease;
    pointer-events: none;
  }
  .content {
    position: absolute;
    left: 48px;
    bottom: 48px;
    width: min(620px, 55%);
    display: flex;
    flex-direction: column;
    gap: 16px;
    color: #fff;
  }
  .pill {
    align-self: flex-start;
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 6px 13px 6px 9px;
    border-radius: 99px;
    font: 520 12.5px/1 var(--rx-font);
    background: rgb(255 255 255 / 8%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 14%) inset;
    backdrop-filter: blur(12px);
  }
  .flame {
    color: #ff8a4c;
    --rx-icon-size: 16px;
    --rx-icon-fill: 1;
  }
  h1 {
    margin: 0;
    font: 700 clamp(40px, 5vw, 72px)/0.98 var(--rx-font);
    letter-spacing: -0.05em;
    text-wrap: balance;
    text-shadow: 0 10px 40px rgb(0 0 0 / 50%);
  }
  .meta {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .chip {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    padding: 5px 9px;
    border-radius: 8px;
    font: 500 12px/1 var(--rx-mono);
    color: rgb(255 255 255 / 85%);
    background: rgb(255 255 255 / 8%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
    --rx-icon-size: 14px;
    --rx-icon-fill: 1;
  }
  .star .rx-icon {
    color: #ffcf5a;
  }
  .tag {
    color: var(--rx-accent-2);
  }
  .overview {
    margin: 0;
    font: 400 15px/1.55 var(--rx-font);
    color: rgb(255 255 255 / 72%);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
  .actions {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-top: 6px;
  }
  .stories {
    position: absolute;
    right: 28px;
    bottom: 28px;
    display: flex;
    gap: 10px;
  }
  .story {
    all: unset;
    position: relative;
    width: 92px;
    aspect-ratio: 16 / 10;
    border-radius: 10px;
    overflow: hidden;
    cursor: pointer;
    background: #111 center / cover;
    opacity: 0.5;
    box-shadow: 0 0 0 1px rgb(255 255 255 / 14%) inset;
    transition:
      opacity 300ms ease,
      transform 400ms var(--rx-ease),
      width 500ms var(--rx-ease);
  }
  .story:hover {
    opacity: 0.85;
    transform: translateY(-2px);
  }
  .story.on {
    opacity: 1;
    width: 120px;
    box-shadow:
      0 0 0 1.5px rgb(255 255 255 / 70%) inset,
      0 10px 30px -10px rgb(0 0 0 / 90%);
  }
  .story:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 2px;
  }
  .fill {
    position: absolute;
    left: 0;
    bottom: 0;
    height: 3px;
    background: linear-gradient(90deg, var(--rx-accent), var(--rx-accent-2));
    box-shadow: 0 0 8px var(--rx-accent-glow);
  }
  :global(:root:not([data-motion="full"])) .art {
    animation: none;
    translate: none;
  }
  @media (max-width: 1100px) {
    .stories {
      display: none;
    }
    .content {
      width: auto;
      right: 32px;
      left: 32px;
      bottom: 32px;
    }
  }
</style>
