<script lang="ts">
  // The first time Reimagined opens: a short welcome over the new interface.
  // Shown once (velmora.rx.welcomed); Escape or either button closes it.
  import { fade } from "svelte/transition";
  import { onMount } from "svelte";
  import Meteors from "../kit/Meteors.svelte";
  import Ripple from "../kit/Ripple.svelte";
  import DotPattern from "../kit/DotPattern.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import BlurText from "../kit/BlurText.svelte";
  import GradientText from "../kit/GradientText.svelte";
  import ShinyText from "../kit/ShinyText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import MagicCard from "../kit/MagicCard.svelte";
  import Button from "../kit/Button.svelte";
  import DotMatrix from "../kit/DotMatrix.svelte";
  import { ui } from "../../lib/ui.svelte";

  const KEY = "velmora.rx.welcomed";
  let open = $state(false);

  // Opens when Reimagined is switched on, and once for people who set
  // Velmora up in Material before Reimagined became the default.
  let was = ui.kind;
  onMount(() => {
    if (ui.reimagined && localStorage.getItem("velmora.onboarded") === "1" && localStorage.getItem(KEY) !== "1")
      setTimeout(() => (open = true), 1400);
  });
  $effect(() => {
    const now = ui.kind;
    if (now === "reimagined" && was === "material" && localStorage.getItem(KEY) !== "1") setTimeout(() => (open = true), 650);
    was = now;
  });

  function close() {
    open = false;
    localStorage.setItem(KEY, "1");
  }
  function back(e: MouseEvent) {
    close();
    ui.set("material", { x: e.clientX, y: e.clientY });
  }

  onMount(() => {
    const k = (e: KeyboardEvent) => {
      if (open && e.key === "Escape") close();
    };
    addEventListener("keydown", k);
    return () => removeEventListener("keydown", k);
  });

  const FEATURES = [
    { icon: "dock_to_left", title: "The Dock", text: "Every page down the left edge. Icons swell as you pass." },
    { icon: "flashlight_on", title: "Light that follows you", text: "Cards and borders catch the light where your pointer is." },
    { icon: null, title: "Dot-matrix loaders", text: "Anything loading shows a little matrix of light." },
  ];
</script>

{#if open}
  <div class="welcome" role="dialog" aria-modal="true" aria-labelledby="rx-welcome-title" transition:fade={{ duration: 380 }}>
    <DotPattern gap={26} mask="radial-gradient(ellipse 60% 60% at 50% 45%, #000, transparent 75%)" />
    <Ripple rings={8} base={180} step={90} />
    <Meteors count={18} />

    <div class="content">
      <BlurFade delay={100}>
        <span class="pill"><span class="dot"></span><ShinyText>Introducing a new look</ShinyText></span>
      </BlurFade>

      <h1 id="rx-welcome-title">
        <SplitText text="Velmora," start={250} />
        <BlurFade delay={700} y={14}><GradientText class="big">reimagined.</GradientText></BlurFade>
      </h1>

      <BlurText class="sub" as="p" text="A whole new interface made for Velmora, next to Material 3. Everything works the same, it just looks different." start={1000} delay={28} />

      <div class="cards">
        {#each FEATURES as f, i (f.title)}
          <BlurFade delay={1500 + i * 140}>
            <MagicCard class="feat" tilt>
              <div class="feat-in">
                <span class="ic">
                  {#if f.icon}<span class="rx-icon">{f.icon}</span>{:else}<DotMatrix pattern="ripple" size={22} />{/if}
                </span>
                <strong>{f.title}</strong>
                <span>{f.text}</span>
              </div>
            </MagicCard>
          </BlurFade>
        {/each}
      </div>

      <BlurFade delay={2000}>
        <div class="actions">
          <Button variant="shimmer" size="lg" trailing="arrow_forward" onclick={close}>Start exploring</Button>
          <Button variant="ghost" onclick={back}>Back to Material 3</Button>
        </div>
        <p class="note">Switch any time in Settings → Appearance.</p>
      </BlurFade>
    </div>
  </div>
{/if}

<style>
  .welcome {
    position: fixed;
    inset: 0;
    z-index: 3000;
    display: grid;
    place-items: center;
    overflow: hidden;
    background:
      radial-gradient(60% 50% at 50% 40%, color-mix(in oklab, var(--rx-accent) 14%, transparent), transparent 70%),
      rgb(3 3 5 / 88%);
    backdrop-filter: blur(16px);
    font-family: var(--rx-font);
    color: var(--rx-ink);
  }
  .content {
    position: relative;
    z-index: 1;
    width: min(880px, 92vw);
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
  }
  .pill {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    padding: 6px 14px 6px 10px;
    border-radius: 99px;
    font-size: 13px;
    font-weight: 500;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
  }
  .dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--rx-accent-2);
    box-shadow: 0 0 10px 2px var(--rx-accent-glow);
  }
  h1 {
    margin: 26px 0 0;
    font-size: clamp(54px, 7.5vw, 104px);
    line-height: 0.98;
    font-weight: 680;
    letter-spacing: -0.055em;
  }
  h1 :global(.big) {
    display: inline-block;
    padding-bottom: 0.08em;
  }
  .content :global(.sub) {
    max-width: 560px;
    margin: 22px 0 0;
    font-size: 17px;
    line-height: 1.55;
    color: var(--rx-muted);
  }
  .cards {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 14px;
    width: 100%;
    margin-top: 40px;
    text-align: left;
  }
  .cards :global(.feat) {
    height: 100%;
  }
  .feat-in {
    display: flex;
    flex-direction: column;
    gap: 6px;
    padding: 18px;
  }
  .ic {
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    margin-bottom: 8px;
    border-radius: 12px;
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    color: var(--rx-accent-2);
    --rx-icon-size: 21px;
  }
  .feat-in strong {
    font-size: 15px;
    font-weight: 620;
    letter-spacing: -0.015em;
  }
  .feat-in > span:last-child {
    font-size: 13px;
    line-height: 1.5;
    color: var(--rx-muted);
  }
  .actions {
    display: flex;
    gap: 10px;
    justify-content: center;
    margin-top: 40px;
  }
  .note {
    margin: 14px 0 0;
    font: 400 12px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
  @media (max-width: 820px) {
    .cards {
      grid-template-columns: 1fr;
    }
  }
</style>
