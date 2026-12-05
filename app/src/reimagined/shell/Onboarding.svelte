<script lang="ts">
  // Reimagined onboarding: five steps over an aurora. The steps run down the
  // left with a line of light filling as you go; each step's choices sit in
  // a glass panel on the right and rise in when it opens. The picks are the
  // same as Material's (components/Onboarding.svelte) and save together at
  // the end.
  import { onMount } from "svelte";
  import { fade, fly } from "svelte/transition";
  import { cubicOut } from "svelte/easing";
  import Logo from "../../components/Logo.svelte";
  import PoweredBy from "../../components/PoweredBy.svelte";
  import DownloadFolder from "../../components/DownloadFolder.svelte";
  import AniKey from "../../components/AniKey.svelte";
  import Choice from "../../components/Choice.svelte";
  import Pick from "../../components/Pick.svelte";
  import Switch from "../kit/Switch.svelte";
  import Button from "../kit/Button.svelte";
  import Aurora from "../kit/Aurora.svelte";
  import Particles from "../kit/Particles.svelte";
  import DotPattern from "../kit/DotPattern.svelte";
  import Ripple from "../kit/Ripple.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import Orb from "../ani/Orb.svelte";
  import { LANGUAGES } from "../../lib/options";
  import { ani, settings } from "../../lib/state.svelte";
  import { motion } from "../../lib/motion.svelte";

  let { ondone }: { ondone: () => void } = $props();

  const STEPS = [
    { id: "welcome", name: "Welcome", icon: "waving_hand" },
    { id: "watch", name: "Watching", icon: "play_circle" },
    { id: "sources", name: "Sources", icon: "hub" },
    { id: "downloads", name: "Downloads", icon: "download" },
    { id: "ani", name: "Ani", icon: "auto_awesome" },
  ] as const;

  let at = $state(0);
  let dir = $state(1);
  const go = (i: number) => {
    if (i < 0 || i >= STEPS.length || i === at) return;
    dir = i > at ? 1 : -1;
    at = i;
  };

  // Local picks, saved together on finish.
  let quality = $state(1080);
  let audio = $state("en");
  let subs = $state("en");
  let torrents = $state(true);
  let french = $state(true);
  let adult = $state(false);
  let aniOn = $state(true);
  let saving = $state(false);

  onMount(async () => {
    const p = await settings.load();
    quality = p.preferred_resolution;
    audio = p.audio_languages[0] ?? "en";
    subs = p.subtitle_languages[0] ?? "en";
    torrents = p.include_torrents;
    french = p.include_french;
    adult = p.show_adult;
  });

  const first = (lang: string, list: string[]) => [lang, ...list.filter((l) => l !== lang)];

  async function finish() {
    saving = true;
    const p = await settings.load();
    await settings
      .update({
        preferred_resolution: quality,
        max_auto_resolution: quality === 2160 ? 2160 : p.max_auto_resolution,
        audio_languages: first(audio, p.audio_languages),
        subtitle_languages: first(subs, p.subtitle_languages),
        include_torrents: torrents,
        include_french: french,
        show_adult: adult,
      })
      .catch((e) => console.warn("saving preferences failed", e));
    // Turning torrents on here counts as reading the VPN note.
    if (torrents) localStorage.setItem("velmora.torrentNoticeAccepted", "1");
    ani.setEnabled(aniOn);
    localStorage.setItem("velmora.onboarded", "1");
    localStorage.setItem("velmora.rx.welcomed", "1");
    ondone();
  }

  const still = $derived(motion.level !== "full");
  const enter = (_: Element) => fly(_, { x: still ? 0 : 40 * dir, duration: still ? 0 : 520, delay: still ? 0 : 120, easing: cubicOut, opacity: 0 });
  const leave = (_: Element) => fly(_, { x: still ? 0 : -30 * dir, duration: still ? 0 : 220, opacity: 0 });
</script>

<div class="rx-onboarding" transition:fade={{ duration: 420 }}>
  <div class="sky" aria-hidden="true">
    <Aurora amplitude={1.1} speed={0.6} />
    <Particles quantity={60} />
    <DotPattern gap={22} mask="radial-gradient(ellipse 60% 60% at 70% 50%, #000 10%, transparent 75%)" />
  </div>

  <aside class="steps" data-tauri-drag-region>
    <Logo size={30} />
    <ol style:--fill={at / (STEPS.length - 1)}>
      <span class="line" aria-hidden="true"><span></span></span>
      {#each STEPS as s, i (s.id)}
        <li>
          <button class:done={i < at} class:on={i === at} disabled={i > at} aria-current={i === at ? "step" : undefined} onclick={() => go(i)}>
            <span class="node"><span class="rx-icon">{i < at ? "check" : s.icon}</span></span>
            <span class="label">
              <span class="n">Step {i + 1}</span>
              {s.name}
            </span>
          </button>
        </li>
      {/each}
    </ol>
    <div class="credit"><PoweredBy height={11} /></div>
  </aside>

  <main class="stage">
    <div class="panel">
      <BorderBeam duration={9} size={200} />
      {#key at}
        <div class="step" in:enter out:leave>
          {#if at === 0}
            <div class="hero">
              <div class="mark">
                <Ripple rings={5} base={120} step={62} class="mark-ring" />
                <Logo size={64} word={false} />
              </div>
              <h1><SplitText text="Movies, series and anime, all in one place." delay={34} /></h1>
              <p>Velmora searches many sources at once and plays the best link it finds. A few quick choices and you're in.</p>
            </div>
          {:else if at === 1}
            <header>
              <span class="kicker"><span class="rx-icon">play_circle</span>Watching</span>
              <h2>How do you like to watch?</h2>
            </header>
            <div class="rows">
              <div class="row">
                <div class="text"><strong>Quality</strong><span>Velmora picks the closest match first.</span></div>
                <Choice label="Quality" options={[[720, "720p"], [1080, "1080p"], [2160, "4K"]]} value={quality} onchange={(r) => (quality = r)} />
              </div>
              <div class="row">
                <div class="text"><strong>Audio</strong><span>The language played first.</span></div>
                <Pick label="Audio language" options={LANGUAGES} value={audio} onchange={(v) => (audio = v)} />
              </div>
              <div class="row">
                <div class="text"><strong>Subtitles</strong><span>Shown when the audio isn't yours.</span></div>
                <Pick label="Subtitle language" options={LANGUAGES} value={subs} onchange={(v) => (subs = v)} />
              </div>
              <div class="row">
                <div class="text"><strong>Anime</strong><span>Subtitled Japanese or an English dub.</span></div>
                <Choice label="Anime audio" options={[["sub", "Sub"], ["dub", "Dub"]]} value={settings.audioMode} onchange={(m) => settings.setAudioMode(m)} />
              </div>
            </div>
          {:else if at === 2}
            <header>
              <span class="kicker"><span class="rx-icon">hub</span>Sources</span>
              <h2>Where should Velmora look?</h2>
            </header>
            <div class="rows">
              <label class="row">
                <div class="text">
                  <strong>Torrents</strong>
                  <span>More choice and higher quality. Peers can see your IP, so use a VPN if you're unsure.</span>
                </div>
                <Switch checked={torrents} label="Torrents" onchange={(v) => (torrents = v)} />
              </label>
              <label class="row">
                <div class="text"><strong>French sources</strong><span>VF and VOSTFR releases, always labelled.</span></div>
                <Switch checked={french} label="French sources" onchange={(v) => (french = v)} />
              </label>
              <label class="row">
                <div class="text"><strong>Show 18+ titles</strong><span>Hidden unless you turn this on.</span></div>
                <Switch checked={adult} label="Show 18+ titles" onchange={(v) => (adult = v)} />
              </label>
            </div>
          {:else if at === 3}
            <header>
              <span class="kicker"><span class="rx-icon">download</span>Downloads</span>
              <h2>Where should downloads go?</h2>
              <p>Downloaded movies and episodes play offline inside Velmora. Pick a drive with room to spare.</p>
            </header>
            <div class="folder"><DownloadFolder /></div>
          {:else}
            <header class="ani-head">
              <Orb size={64} />
              <div>
                <span class="kicker"><span class="rx-icon">auto_awesome</span>Ani</span>
                <h2>Meet Ani</h2>
              </div>
            </header>
            <p>
              Ani is Velmora's assistant. Ask for "more like Saiyaara" or "a short anime for tonight" and it searches for you,
              learns what you like from what you watch, and answers with titles you can open.
            </p>
            <div class="rows">
              <label class="row">
                <div class="text">
                  <strong>Use Ani</strong>
                  <span>Adds Ani to the Dock. It runs on your own Gemini key, so nothing is sent anywhere without one.</span>
                </div>
                <Switch checked={aniOn} label="Use Ani" onchange={(v) => (aniOn = v)} />
              </label>
              {#if aniOn}
                <div class="row key" transition:fade={{ duration: 200 }}><AniKey /></div>
              {/if}
            </div>
            <p class="small">You can change all of this later in Settings.</p>
          {/if}
        </div>
      {/key}

      <footer class="actions">
        <span class="count">{String(at + 1).padStart(2, "0")} / {String(STEPS.length).padStart(2, "0")}</span>
        {#if at > 0}<Button variant="ghost" icon="arrow_back" onclick={() => go(at - 1)}>Back</Button>{/if}
        {#if at < STEPS.length - 1}
          <Button variant="shimmer" trailing="arrow_forward" onclick={() => go(at + 1)}>{at === 0 ? "Get started" : "Next"}</Button>
        {:else}
          <Button variant="shimmer" icon="play_arrow" disabled={saving} onclick={finish}>Start watching</Button>
        {/if}
      </footer>
    </div>
  </main>
</div>

<style>
  .rx-onboarding {
    position: fixed;
    inset: 0;
    z-index: 90;
    display: grid;
    grid-template-columns: 300px minmax(0, 1fr);
    overflow: hidden;
    color: var(--rx-ink);
    font-family: var(--rx-font);
    background: var(--rx-bg);
  }
  .sky {
    position: absolute;
    inset: 0;
    pointer-events: none;
  }
  .sky > :global(*) {
    position: absolute;
    inset: 0;
  }
  .sky :global(.dots) {
    opacity: 0.45;
  }

  /* ── Steps down the left ── */
  .steps {
    position: relative;
    display: flex;
    flex-direction: column;
    gap: 44px;
    padding: 34px 28px 28px 36px;
    background: linear-gradient(90deg, rgb(6 6 10 / 70%), transparent);
    border-right: 1px solid var(--rx-line);
    backdrop-filter: blur(8px);
  }
  ol {
    position: relative;
    margin: 0;
    padding: 0;
    list-style: none;
    display: flex;
    flex-direction: column;
    gap: 14px;
  }
  .line {
    position: absolute;
    left: 19px;
    top: 22px;
    bottom: 22px;
    width: 2px;
    border-radius: 2px;
    background: var(--rx-line-2);
  }
  .line span {
    position: absolute;
    inset: 0 0 auto;
    height: calc(var(--fill) * 100%);
    border-radius: inherit;
    background: linear-gradient(180deg, var(--rx-accent-2), var(--rx-accent));
    box-shadow: 0 0 12px var(--rx-accent-glow);
    transition: height 700ms var(--rx-ease);
  }
  li button {
    all: unset;
    position: relative;
    display: flex;
    align-items: center;
    gap: 14px;
    width: 100%;
    cursor: pointer;
  }
  li button:disabled {
    cursor: default;
  }
  .node {
    display: grid;
    place-items: center;
    flex: none;
    width: 40px;
    height: 40px;
    border-radius: 13px;
    color: var(--rx-faint);
    background: #0d0d13;
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
    transition:
      background 300ms ease,
      color 300ms ease,
      box-shadow 300ms ease,
      scale 400ms cubic-bezier(0.34, 1.56, 0.64, 1);
    --rx-icon-size: 19px;
  }
  .done .node {
    color: #fff;
    background: color-mix(in oklab, var(--rx-accent) 45%, #0d0d13);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 60%, transparent) inset;
  }
  .on .node {
    color: #fff;
    background: linear-gradient(140deg, var(--rx-accent), var(--rx-accent-3));
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 20%) inset,
      0 0 24px -2px var(--rx-accent-glow);
    scale: 1.08;
    --rx-icon-fill: 1;
  }
  .label {
    display: flex;
    flex-direction: column;
    gap: 4px;
    font: 560 15px/1 var(--rx-font);
    color: var(--rx-muted);
    transition: color 300ms ease;
  }
  .on .label {
    color: #fff;
  }
  .n {
    font: 500 10.5px/1 var(--rx-mono);
    letter-spacing: 0.14em;
    text-transform: uppercase;
    color: var(--rx-faint);
  }
  li button:not(:disabled):hover .label {
    color: var(--rx-ink);
  }
  li button:focus-visible .node {
    outline: 2px solid var(--rx-accent-2);
    outline-offset: 3px;
  }
  .credit {
    margin-top: auto;
    opacity: 0.8;
  }

  /* ── The panel ── */
  .stage {
    position: relative;
    display: grid;
    place-items: center;
    padding: 48px;
    min-width: 0;
  }
  .panel {
    position: relative;
    display: grid;
    grid-template-rows: minmax(0, 1fr) auto;
    width: min(760px, 100%);
    min-height: min(560px, calc(100vh - 96px));
    max-height: calc(100vh - 96px);
    border-radius: 30px;
    background: color-mix(in oklab, #0e0e15 78%, transparent);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 50px 120px -40px rgb(0 0 0 / 95%),
      0 0 80px -40px var(--rx-accent-glow);
    backdrop-filter: blur(26px) saturate(1.3);
    overflow: hidden;
  }
  .step {
    grid-area: 1 / 1;
    display: flex;
    flex-direction: column;
    gap: 22px;
    padding: 42px 44px 12px;
    min-height: 0;
    overflow-y: auto;
  }
  header {
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .kicker {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    align-self: flex-start;
    padding: 6px 11px 6px 8px;
    border-radius: 99px;
    font: 500 11px/1 var(--rx-mono);
    letter-spacing: 0.12em;
    text-transform: uppercase;
    color: var(--rx-accent-2);
    background: var(--rx-accent-soft);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 35%, transparent) inset;
    --rx-icon-size: 15px;
    --rx-icon-fill: 1;
  }
  h1,
  h2 {
    margin: 0;
    letter-spacing: -0.04em;
    color: #fff;
  }
  h1 {
    font: 700 50px/1.02 var(--rx-font);
    mask-image: linear-gradient(180deg, #000 40%, rgb(0 0 0 / 55%));
  }
  h2 {
    font: 680 36px/1.08 var(--rx-font);
  }
  p {
    margin: 0;
    font-size: 15.5px;
    line-height: 1.6;
    color: var(--rx-muted);
  }
  .small {
    font: 400 12.5px/1.4 var(--rx-mono);
    color: var(--rx-faint);
  }
  .hero {
    display: flex;
    flex-direction: column;
    gap: 22px;
    margin: auto 0;
  }
  .mark {
    position: relative;
    display: grid;
    place-items: center;
    width: 96px;
    height: 96px;
    border-radius: 28px;
    background: radial-gradient(70% 70% at 30% 20%, rgb(255 255 255 / 12%), transparent 60%), #111119;
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 20px 50px -16px var(--rx-accent-glow);
  }
  .mark :global(.mark-ring) {
    inset: auto;
    left: 50%;
    top: 50%;
    width: 480px;
    height: 480px;
    translate: -50% -50%;
    z-index: -1;
    mask-image: radial-gradient(closest-side, #000 40%, transparent);
  }
  .rows {
    display: flex;
    flex-direction: column;
    border-radius: 20px;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
    padding: 16px 18px;
  }
  .row + .row {
    border-top: 1px solid var(--rx-line);
  }
  .row.key {
    display: block;
  }
  .text {
    display: flex;
    flex-direction: column;
    gap: 3px;
    min-width: 0;
  }
  .text strong {
    font: 600 15px/1.3 var(--rx-font);
    color: var(--rx-ink);
  }
  .text span {
    font-size: 13px;
    line-height: 1.5;
    color: var(--rx-muted);
  }
  .folder {
    padding: 16px 18px;
    border-radius: 20px;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .ani-head {
    flex-direction: row;
    align-items: center;
    gap: 18px;
  }
  .ani-head > div {
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .actions {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: 10px;
    padding: 18px 28px 24px 44px;
  }
  .count {
    margin-right: auto;
    font: 500 12px/1 var(--rx-mono);
    letter-spacing: 0.1em;
    color: var(--rx-faint);
  }
  @media (max-width: 980px) {
    .rx-onboarding {
      grid-template-columns: 84px minmax(0, 1fr);
    }
    .steps {
      padding: 28px 22px;
    }
    .label,
    .credit,
    .steps > :global(.logo) {
      display: none;
    }
  }
</style>
