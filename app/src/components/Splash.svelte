<script lang="ts">
  import { onMount } from "svelte";
  import { fade, fly } from "svelte/transition";
  import { cubicOut } from "svelte/easing";
  import Logo from "./Logo.svelte";
  import PoweredBy from "./PoweredBy.svelte";
  import { check } from "@tauri-apps/plugin-updater";
  import { relaunch } from "@tauri-apps/plugin-process";
  import * as api from "../lib/api";
  import { markConfigReady } from "../lib/state.svelte";
  import { ui } from "../lib/ui.svelte";
  import Aurora from "../reimagined/kit/Aurora.svelte";
  import Particles from "../reimagined/kit/Particles.svelte";
  import DotMatrix from "../reimagined/kit/DotMatrix.svelte";

  let { ondone }: { ondone: () => void } = $props();

  type Step =
    | { kind: "checking" }
    | { kind: "downloading"; version: string; connecting: boolean; percent: number }
    | { kind: "installing"; version: string }
    | { kind: "config" }
    | { kind: "components"; label: string; connecting: boolean; percent: number; received: number; total: number }
    | { kind: "ready"; note: string };

  let shown = $state(false);
  let docked = $state(false);
  let leaving = $state(false);
  let step = $state<Step | null>(null);

  const SHAPES = ["12-sided-cookie", "soft-burst", "flower", "sunny", "puffy-diamond", "9-sided-cookie"] as const;
  let morph = $state(0);
  let shapeA = $derived(SHAPES[morph % SHAPES.length]);
  let shapeB = $derived(SHAPES[(morph + 3) % SHAPES.length]);

  const mb = (n: number) => `${Math.round(n / 1_048_576)} MB`;
  const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));
  /** Keep each status on screen long enough to be read. */
  async function atLeast<T>(ms: number, work: Promise<T>): Promise<T> {
    const [value] = await Promise.all([work, sleep(ms)]);
    return value;
  }

  const copy = $derived.by(() => {
    switch (step?.kind) {
      case "checking":
        return { title: "Checking for updates", detail: "Looking for a newer Velmora on GitHub" };
      case "downloading":
        return {
          title: "Downloading update",
          detail: step.connecting ? "Connecting to the download server" : `Velmora ${step.version}`,
        };
      case "installing":
        return { title: "Installing update", detail: "Velmora restarts by itself when it's done" };
      case "config":
        return { title: "Updating config", detail: "Fetching the latest sources and mirrors" };
      case "components":
        return {
          title: "Setting up Velmora",
          detail: step.connecting
            ? "Connecting to GitHub"
            : `${step.label} · ${mb(step.received)} of ${mb(step.total)}`,
        };
      case "ready":
        return { title: "All set", detail: step.note };
      default:
        return null;
    }
  });

  const detailKey = $derived(step ? `${step.kind}:${"connecting" in step ? step.connecting : ""}` : "");

  async function checkForUpdate(): Promise<boolean> {
    const update = await atLeast(1100, check({ timeout: 8000 })).catch((e) => {
      console.warn("update check failed", e);
      return null;
    });
    if (!update) return false;

    step = { kind: "downloading", version: update.version, connecting: true, percent: 0 };
    let total = 0;
    let received = 0;
    try {
      await update.downloadAndInstall((ev) => {
        if (step?.kind !== "downloading") return;
        if (ev.event === "Started") {
          total = ev.data.contentLength ?? 0;
        } else if (ev.event === "Progress") {
          received += ev.data.chunkLength;
          step.connecting = false;
          step.percent = total ? Math.min(100, (received / total) * 100) : 0;
        } else if (ev.event === "Finished") {
          step = { kind: "installing", version: update.version };
        }
      });
      // Windows exits into the installer above; other platforms relaunch here.
      await relaunch();
      return true;
    } catch (e) {
      console.warn("update failed", e);
      return false;
    }
  }

  /** First launch only: fetch the player and download tools. Returns a note on failure. */
  async function installComponents(): Promise<string | null> {
    if (await api.runtimeReady().catch(() => false)) return null;
    step = { kind: "components", label: "", connecting: true, percent: 0, received: 0, total: 0 };
    try {
      await api.installRuntime((p) => {
        if (step?.kind !== "components") return;
        step.label = p.label;
        step.received = p.received;
        step.total = p.total;
        step.percent = p.total ? Math.min(100, (p.received / p.total) * 100) : 0;
        if (p.received > 0) step.connecting = false;
      });
      return null;
    } catch (e) {
      console.warn("component setup failed", e);
      return "Couldn't download the player yet, Velmora will retry next launch";
    }
  }

  async function run() {
    await sleep(60);
    shown = true;
    await sleep(1150);
    docked = true;
    await sleep(520);

    step = { kind: "checking" };
    const restarting = await checkForUpdate();
    if (restarting) return;

    step = { kind: "config" };
    const status = await atLeast(900, api.refreshConfig().catch(() => ({ updated: false, message: "offline" })));
    markConfigReady();

    const setup = await installComponents();
    const configNote = status.updated ? "Config is up to date" : "Couldn't reach GitHub, using saved config";
    step = { kind: "ready", note: setup ?? configNote };

    await sleep(650);
    leaving = true;
    await sleep(700);
    ondone();
  }

  onMount(() => {
    const timer = setInterval(() => morph++, 2600);
    run();
    return () => clearInterval(timer);
  });
</script>

<div class="splash" class:docked class:leaving class:rx={ui.reimagined} data-tauri-drag-region>
  <div class="ambient" aria-hidden="true">
    {#if ui.reimagined}
      <div class="rx-sky" class:on={shown}>
        <Aurora amplitude={1} speed={0.7} />
        <Particles quantity={70} />
      </div>
    {:else}
      <m3e-shape class="blob a" name={shapeA}></m3e-shape>
      <m3e-shape class="blob b" name={shapeB}></m3e-shape>
    {/if}
  </div>

  <div class="brand">
    <div class="intro" class:shown>
      <Logo size={96} />
    </div>
  </div>

  {#if step && copy}
    <section class="status" in:fade={{ duration: 400 }} aria-live="polite">
      <div class="text">
        {#key copy.title}
          <div class="line" in:fly={{ y: 18, duration: 520, easing: cubicOut }} out:fade={{ duration: 160 }}>
            {#if ui.reimagined}
              <h1 class="rx-title">{copy.title}</h1>
            {:else}
              <m3e-heading variant="display" size="small" level={1}>{copy.title}</m3e-heading>
            {/if}
          </div>
        {/key}
        <!-- Animate when the step changes, not on every progress tick (the MB count updates in place). -->
        {#key detailKey}
          <p class="detail" in:fade={{ duration: 300, delay: 120 }} out:fade={{ duration: 120 }}>{copy.detail}</p>
        {/key}
      </div>

      <div class="indicator">
        {#if ui.reimagined}
          {@const pct = "percent" in step && !step.connecting ? step.percent : null}
          {#if step.kind === "ready"}
            <div class="ring visible" in:fade={{ duration: 250 }}>
              <span class="rx-done"><span class="rx-icon">check</span></span>
            </div>
          {:else if pct !== null}
            <div class="ring visible">
              <svg class="rx-meter" viewBox="0 0 112 112" aria-hidden="true">
                <circle cx="56" cy="56" r="48" class="track" />
                <circle cx="56" cy="56" r="48" class="fill" pathLength="100" style:stroke-dashoffset={100 - pct} />
              </svg>
              <span class="rx-pct">{Math.round(pct)}<small>%</small></span>
            </div>
          {:else}
            <div class="ring visible"><DotMatrix pattern="spiral" n={7} size={76} /></div>
          {/if}
        {:else if step.kind === "downloading" || step.kind === "components"}
          <div class="ring" class:visible={step.connecting}>
            <m3e-circular-progress-indicator variant="wavy" indeterminate></m3e-circular-progress-indicator>
          </div>
          <div class="ring" class:visible={!step.connecting}>
            <m3e-circular-progress-indicator variant="wavy" value={step.percent}>
              <span class="pct">{Math.round(step.percent)}%</span>
            </m3e-circular-progress-indicator>
          </div>
        {:else if step.kind === "installing"}
          <div class="ring visible">
            <m3e-circular-progress-indicator variant="wavy" indeterminate></m3e-circular-progress-indicator>
          </div>
        {:else if step.kind === "ready"}
          <div class="ring visible" in:fade={{ duration: 250 }}>
            <m3e-icon class="done" name="check_circle" filled></m3e-icon>
          </div>
        {:else}
          <div class="ring visible">
            <m3e-loading-indicator variant="contained"></m3e-loading-indicator>
          </div>
        {/if}
      </div>
    </section>

    <footer class="credit" in:fade={{ duration: 600, delay: 200 }}>
      <PoweredBy height={13} />
    </footer>
  {/if}
</div>

<style>
  .splash {
    position: fixed;
    inset: 0;
    z-index: 100;
    overflow: hidden;
    background:
      radial-gradient(120% 80% at 50% 120%, color-mix(in srgb, var(--md-sys-color-primary) 16%, transparent), transparent 60%),
      #0a0d16;
    transition: opacity 650ms var(--md-sys-motion-easing-emphasized, ease), filter 650ms ease;
  }
  .splash.leaving {
    opacity: 0;
    filter: blur(6px);
    pointer-events: none;
  }

  /* Morphing glow behind everything. */
  .ambient {
    position: absolute;
    inset: 0;
    pointer-events: none;
  }
  .blob {
    position: absolute;
    left: 50%;
    top: 50%;
    --m3e-shape-size: 520px;
    --m3e-shape-transition: 2400ms cubic-bezier(0.34, 0.8, 0.34, 1);
    filter: blur(90px);
    opacity: 0;
    transition:
      opacity 1400ms ease,
      transform 1800ms var(--md-sys-motion-easing-emphasized, ease);
  }
  .blob.a {
    --m3e-shape-container-color: var(--md-sys-color-primary);
    transform: translate(-75%, -60%) rotate(0deg);
    animation: spin 40s linear infinite;
  }
  .blob.b {
    --m3e-shape-container-color: var(--brand-cream);
    transform: translate(-20%, -35%) scale(0.8);
    animation: spin 55s linear infinite reverse;
  }
  .splash:has(.intro.shown) .blob.a {
    opacity: 0.42;
  }
  .splash:has(.intro.shown) .blob.b {
    opacity: 0.22;
  }
  .docked .blob.a {
    transform: translate(-110%, -10%) scale(1.25);
  }
  .docked .blob.b {
    transform: translate(10%, -70%) scale(1.1);
  }
  .leaving .blob {
    opacity: 0 !important;
  }
  @keyframes spin {
    to {
      rotate: 360deg;
    }
  }

  /* Logo: centred and large, then docks where the shell's logo sits. */
  .brand {
    position: absolute;
    left: 50%;
    top: 50%;
    transform-origin: top left;
    transform: translate(-50%, -50%) scale(1);
    transition:
      left 900ms var(--md-sys-motion-easing-emphasized, ease),
      top 900ms var(--md-sys-motion-easing-emphasized, ease),
      transform 900ms var(--md-sys-motion-easing-emphasized, ease);
  }
  .docked .brand {
    left: 28px;
    top: 20px;
    transform: translate(0, 0) scale(0.3334);
  }
  .intro {
    opacity: 0;
    transform: scale(0.9);
    filter: blur(14px);
    transition:
      opacity 900ms ease,
      transform 1100ms var(--md-sys-motion-easing-emphasized-decelerate, ease-out),
      filter 900ms ease;
  }
  .intro.shown {
    opacity: 1;
    transform: none;
    filter: none;
  }

  /* Status row: title left, indicator right. */
  .status {
    position: absolute;
    left: 50%;
    top: 50%;
    width: min(880px, calc(100% - 96px));
    transform: translate(-50%, -50%);
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 48px;
  }
  .text {
    display: grid;
    min-width: 0;
  }
  .text > * {
    grid-area: 1 / 1;
  }
  .line {
    align-self: end;
  }
  .line m3e-heading {
    color: var(--md-sys-color-on-surface);
  }
  .detail {
    grid-area: 2 / 1;
    margin: 10px 0 0;
    font-size: 16px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .indicator {
    position: relative;
    flex: none;
    width: 112px;
    height: 112px;
  }
  .ring {
    position: absolute;
    inset: 0;
    display: grid;
    place-items: center;
    opacity: 0;
    transform: scale(0.85);
    transition:
      opacity 450ms ease,
      transform var(--md-sys-motion-spring-default-spatial, 500ms ease);
  }
  .ring.visible {
    opacity: 1;
    transform: none;
  }
  m3e-loading-indicator {
    --m3e-loading-indicator-container-size: 96px;
    --m3e-loading-indicator-active-indicator-size: 72px;
  }
  m3e-circular-progress-indicator {
    --m3e-circular-wavy-progress-indicator-diameter: 104px;
    --m3e-circular-progress-indicator-thickness: 6px;
  }
  .pct {
    font-size: 18px;
    font-weight: 600;
    font-variant-numeric: tabular-nums;
    color: var(--md-sys-color-on-surface);
  }
  .done {
    --m3e-icon-size: 72px;
    color: var(--md-sys-color-primary);
  }

  .credit {
    position: absolute;
    left: 50%;
    bottom: 32px;
    transform: translateX(-50%);
    opacity: 0.85;
  }
  /* ── Reimagined ── */
  .rx {
    background: var(--rx-bg);
    font-family: var(--rx-font);
  }
  .rx-sky {
    position: absolute;
    inset: 0;
    opacity: 0;
    transition: opacity 1600ms ease;
  }
  .rx-sky.on {
    opacity: 1;
  }
  .rx-sky > :global(canvas) {
    position: absolute;
    inset: 0;
  }
  .rx.leaving .rx-sky {
    opacity: 0;
  }
  .rx-title {
    margin: 0;
    font: 700 46px/1.05 var(--rx-font);
    letter-spacing: -0.045em;
    color: #fff;
    mask-image: linear-gradient(180deg, #000 40%, rgb(0 0 0 / 55%));
  }
  .rx .detail {
    font: 400 13px/1.5 var(--rx-mono);
    color: var(--rx-muted);
  }
  .rx-meter {
    position: absolute;
    inset: 0;
    rotate: -90deg;
    overflow: visible;
  }
  .rx-meter circle {
    fill: none;
    stroke-width: 5;
  }
  .rx-meter .track {
    stroke: var(--rx-line-2);
  }
  .rx-meter .fill {
    stroke: var(--rx-accent-2);
    stroke-linecap: round;
    stroke-dasharray: 100;
    filter: drop-shadow(0 0 8px var(--rx-accent-glow));
    transition: stroke-dashoffset 300ms ease;
  }
  .rx-pct {
    font: 600 24px/1 var(--rx-mono);
    letter-spacing: -0.04em;
    font-variant-numeric: tabular-nums;
    color: #fff;
  }
  .rx-pct small {
    font-size: 13px;
    color: var(--rx-muted);
  }
  .rx-done {
    display: grid;
    place-items: center;
    width: 84px;
    height: 84px;
    border-radius: 50%;
    color: #fff;
    background: linear-gradient(140deg, var(--rx-accent), var(--rx-accent-3));
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 22%) inset,
      0 0 50px -6px var(--rx-accent-glow);
    --rx-icon-size: 44px;
  }
</style>
