<script lang="ts">
  // Reimagined sign-in gate: the first thing a PC without an account sees
  // (logic as in components/SignInGate.svelte). The animal avatars drift
  // round a ring of light, and the card is glass with a beam running round
  // its edge.
  import { fade, fly } from "svelte/transition";
  import { getCurrentWindow } from "@tauri-apps/api/window";
  import Logo from "../../components/Logo.svelte";
  import Avatar from "../../components/Avatar.svelte";
  import Button from "../kit/Button.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import Aurora from "../kit/Aurora.svelte";
  import Particles from "../kit/Particles.svelte";
  import Ripple from "../kit/Ripple.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import { account } from "../../lib/account.svelte";
  import { network } from "../../lib/state.svelte";
  import { ANIMALS } from "../../lib/avatars";
  import { spring } from "../../lib/motion.svelte";

  const reason = account.gateReason;
  const win = getCurrentWindow();

  const TEXT = {
    new: {
      kicker: "Welcome",
      title: "Welcome to Velmora",
      body: "Sign in or create a free account to start. It takes a minute in your browser, with Google, Discord or an emailed code.",
    },
    upgrade: {
      kicker: "One more step",
      title: "From now on, Velmora needs an account",
      body: "Sign in or create a free account on the web to keep going. Your list, your progress and your settings on this PC stay, and move into your account.",
    },
    returning: {
      kicker: "Signed out",
      title: "Sign in to continue",
      body: "You're signed out on this PC. Sign in again and everything comes back.",
    },
  }[reason];

  const PERKS = [
    { icon: "sync", text: "Your list, progress and settings on every PC" },
    { icon: "workspace_premium", text: "Max comes with you to a new PC" },
    { icon: "wifi_off", text: "After this, Velmora opens even offline" },
  ];
  const waiting = $derived(account.status === "signing-in");
</script>

<div class="rx-gate" role="dialog" aria-modal="true" aria-labelledby="rx-gate-title" transition:fade={spring("default-effects")}>
  <div class="sky" aria-hidden="true">
    <Aurora amplitude={0.9} speed={0.5} />
    <Particles quantity={50} />
    <Ripple rings={8} base={320} step={110} class="halo" />
  </div>

  <div class="drag" data-tauri-drag-region>
    <IconButton icon="remove" label="Minimize" variant="plain" size={34} onclick={() => win.minimize()} />
    <IconButton icon="close" label="Close" variant="plain" size={34} class="close" onclick={() => win.close()} />
  </div>

  <div class="faces" aria-hidden="true">
    {#each ANIMALS as a, i (a.id)}
      <span class="face" style:--i={i} style:--n={ANIMALS.length}><Avatar value={a.id} size={60} ring={2} /></span>
    {/each}
  </div>

  <main class="card" in:fly={{ y: 24, ...spring("default-spatial") }}>
    <BorderBeam duration={8} size={180} />
    <div class="top">
      <Logo size={36} />
      <span class="kicker">{TEXT.kicker}</span>
    </div>
    <h1 id="rx-gate-title"><SplitText text={TEXT.title} start={120} delay={34} /></h1>
    <BlurFade delay={360}><p class="body">{TEXT.body}</p></BlurFade>

    <ul class="perks">
      {#each PERKS as p, i (p.icon)}
        <BlurFade delay={460 + i * 80}>
          <li><span class="tile"><span class="rx-icon">{p.icon}</span></span>{p.text}</li>
        </BlurFade>
      {/each}
    </ul>

    {#if !network.online}
      <p class="note offline" role="status">
        <span class="rx-icon">wifi_off</span>You're offline. The first sign-in needs the internet; this page carries on once you're connected.
      </p>
    {/if}
    {#if account.error}<p class="note error" role="alert"><span class="rx-icon">error</span>{account.error}</p>{/if}

    <Button variant="shimmer" size="lg" full icon={waiting ? undefined : "open_in_new"} disabled={!network.online || waiting} onclick={() => account.signIn()}>
      {#if waiting}<DotMatrix pattern="orbit" size={16} />{/if}
      {waiting ? "Waiting for your browser…" : "Continue on the web"}
    </Button>
    <span class="fine">Opens auth.getvelmora.dpdns.org in your browser, then brings you straight back.</span>
  </main>
</div>

<style>
  .rx-gate {
    position: fixed;
    inset: 0;
    z-index: 1500;
    display: grid;
    place-items: center;
    padding: 48px 24px;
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
  .sky > :global(canvas),
  .sky > :global(.aurora) {
    position: absolute;
    inset: 0;
  }
  .sky :global(.halo) {
    inset: auto;
    left: 50%;
    top: 50%;
    width: 1400px;
    height: 1400px;
    translate: -50% -50%;
    mask-image: radial-gradient(closest-side, #000 30%, transparent);
    opacity: 0.7;
  }
  .drag {
    position: absolute;
    inset: 0 0 auto;
    z-index: 2;
    height: 48px;
    display: flex;
    justify-content: flex-end;
    align-items: center;
    gap: 4px;
    padding: 0 12px;
  }
  .drag :global(.close:hover) {
    color: #fff;
    background: var(--rx-danger);
  }
  .faces {
    position: absolute;
    inset: 0;
    pointer-events: none;
  }
  .face {
    position: absolute;
    left: 50%;
    top: 50%;
    margin: -30px 0 0 -30px;
    opacity: 0.5;
    filter: saturate(0.9);
    --a: calc(360deg / var(--n) * var(--i));
    transform: rotate(var(--a)) translate(min(42vw, 470px)) rotate(calc(-1 * var(--a)));
    animation: orbit 90s linear infinite;
  }
  @keyframes orbit {
    to {
      transform: rotate(calc(var(--a) + 360deg)) translate(min(42vw, 470px)) rotate(calc(-1 * var(--a) - 360deg));
    }
  }
  :global(:root:not([data-motion="full"])) .face {
    animation: none;
  }
  .card {
    position: relative;
    z-index: 1;
    width: min(520px, 100%);
    display: flex;
    flex-direction: column;
    gap: 18px;
    padding: 38px;
    border-radius: 32px;
    background: color-mix(in oklab, #0e0e15 80%, transparent);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 50px 120px -40px rgb(0 0 0 / 95%),
      0 0 90px -40px var(--rx-accent-glow);
    backdrop-filter: blur(26px) saturate(1.3);
  }
  .top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
  }
  .kicker {
    padding: 6px 11px;
    border-radius: 99px;
    font: 500 10.5px/1 var(--rx-mono);
    letter-spacing: 0.14em;
    text-transform: uppercase;
    color: var(--rx-accent-2);
    background: var(--rx-accent-soft);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 35%, transparent) inset;
  }
  h1 {
    margin: 4px 0 0;
    font: 700 38px/1.05 var(--rx-font);
    letter-spacing: -0.04em;
    color: #fff;
    mask-image: linear-gradient(180deg, #000 45%, rgb(0 0 0 / 60%));
  }
  .body {
    margin: 0;
    font-size: 15.5px;
    line-height: 1.6;
    color: var(--rx-muted);
  }
  .perks {
    list-style: none;
    margin: 2px 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .perks li {
    display: flex;
    align-items: center;
    gap: 12px;
    font-size: 14px;
    color: var(--rx-ink);
  }
  .tile {
    display: grid;
    place-items: center;
    flex: none;
    width: 30px;
    height: 30px;
    border-radius: 10px;
    color: var(--rx-accent-2);
    background: var(--rx-accent-soft);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 30%, transparent) inset;
    --rx-icon-size: 17px;
  }
  .note {
    margin: 0;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 12px 14px;
    border-radius: 14px;
    font-size: 13.5px;
    line-height: 1.45;
    --rx-icon-size: 19px;
  }
  .offline {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
  }
  .error {
    color: #ffd6d6;
    background: color-mix(in oklab, var(--rx-danger) 18%, transparent);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-danger) 45%, transparent) inset;
  }
  .fine {
    align-self: center;
    font: 400 11.5px/1.4 var(--rx-mono);
    color: var(--rx-faint);
    text-align: center;
  }
</style>
