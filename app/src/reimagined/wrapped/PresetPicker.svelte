<script lang="ts">
  // The design picker: the nine presets, grouped by background. Each tile is
  // a small still of its look (palette, background shape, typeface) so the
  // WebGL backgrounds aren't run nine times over.
  import { fly, fade } from "svelte/transition";
  import { spring } from "../../lib/motion.svelte";
  import { PRESETS, type BgKind, type Preset } from "../../lib/wrapped/presets";

  let { current, onpick, onclose }: { current: Preset; onpick: (p: Preset) => void; onclose: () => void } = $props();

  const GROUPS: [BgKind, string][] = [
    ["heatwave", "Heatwave"],
    ["ascii", "Gradient ASCII"],
    ["silk", "Silk"],
  ];

  function look(p: Preset): string {
    const [a, b, c, d] = p.swatch;
    if (p.bg === "heatwave") return `radial-gradient(120% 90% at 50% 110%, ${d} 0%, ${c} 22%, ${b} 48%, ${a} 78%)`;
    if (p.bg === "silk") return `linear-gradient(125deg, ${a} 0%, ${b} 30%, ${c} 46%, ${b} 58%, ${a} 72%, ${c} 88%, ${d} 100%)`;
    return `radial-gradient(70% 60% at 50% 70%, ${c} 0%, ${b} 40%, ${a} 80%)`;
  }
</script>

<svelte:window onkeydown={(e) => e.key === "Escape" && (e.stopPropagation(), onclose())} />

<div class="scrim" role="presentation" onclick={onclose} transition:fade={{ duration: 220 }}></div>
<div class="sheet" role="dialog" aria-modal="true" aria-label="Choose a design" transition:fly={{ y: 30, ...spring("default-spatial") }}>
  <header>
    <div>
      <h2>Choose a design</h2>
      <p>Each one changes the background, the type and the colours, and the share images follow.</p>
    </div>
    <button class="x" aria-label="Close" onclick={onclose}><span class="rx-icon">close</span></button>
  </header>

  {#each GROUPS as [kind, name] (kind)}
    <section>
      <h3>{name}</h3>
      <div class="tiles">
        {#each PRESETS.filter((p) => p.bg === kind) as p (p.id)}
          <button class="tile" class:on={p.id === current.id} aria-pressed={p.id === current.id} onclick={() => onpick(p)}>
            <span class="look {p.bg}" style:background={look(p)} style:--accent={p.accent}>
              {#if p.bg === "ascii"}<span class="glyphs" style:color={p.ink}>{"·:+=*#%@".repeat(40)}</span>{/if}
              {#if p.bg === "silk"}<span class="sheen"></span>{/if}
              <span
                class="sample"
                style:font-family={p.font.display}
                style:font-weight={p.font.weight}
                style:font-style={p.font.italic ? "italic" : "normal"}
                style:text-transform={p.font.upper ? "uppercase" : "none"}
                style:letter-spacing="{p.font.tracking}em"
                style:color={p.ink}>{p.name}</span
              >
              {#if p.id === current.id}<span class="tick rx-icon">check</span>{/if}
            </span>
            <span class="blurb">{p.blurb}</span>
          </button>
        {/each}
      </div>
    </section>
  {/each}
</div>

<style>
  .scrim {
    position: absolute;
    inset: 0;
    z-index: 20;
    background: rgb(4 3 8 / 55%);
    backdrop-filter: blur(6px);
  }
  .sheet {
    position: absolute;
    z-index: 21;
    left: 50%;
    bottom: 28px;
    translate: -50% 0;
    width: min(980px, calc(100% - 48px));
    max-height: calc(100% - 120px);
    overflow: auto;
    box-sizing: border-box;
    padding: 26px 28px 30px;
    border-radius: 30px;
    color: #fff;
    background: rgb(14 12 22 / 88%);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 12%) inset,
      0 50px 120px -30px rgb(0 0 0 / 90%);
    backdrop-filter: blur(30px) saturate(1.4);
    scrollbar-width: thin;
  }
  header {
    display: flex;
    justify-content: space-between;
    gap: 20px;
    margin-bottom: 8px;
  }
  h2 {
    margin: 0;
    font: 700 24px/1.1 var(--rx-font);
    letter-spacing: -0.02em;
  }
  header p {
    margin: 6px 0 0;
    font-size: 14px;
    color: rgb(255 255 255 / 60%);
  }
  .x {
    all: unset;
    cursor: pointer;
    flex: none;
    display: grid;
    place-items: center;
    width: 38px;
    height: 38px;
    border-radius: 50%;
    color: rgb(255 255 255 / 70%);
    transition: background 180ms ease;
  }
  .x:hover {
    color: #fff;
    background: rgb(255 255 255 / 10%);
  }
  .x:focus-visible,
  .tile:focus-visible {
    outline: 2px solid #fff;
    outline-offset: 3px;
  }
  section {
    margin-top: 18px;
  }
  h3 {
    margin: 0 0 10px;
    font: 500 11.5px/1 var(--rx-mono);
    letter-spacing: 0.16em;
    text-transform: uppercase;
    color: rgb(255 255 255 / 50%);
  }
  .tiles {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 14px;
  }
  .tile {
    all: unset;
    cursor: pointer;
    display: flex;
    flex-direction: column;
    gap: 9px;
    border-radius: 20px;
  }
  .look {
    position: relative;
    height: 128px;
    border-radius: 18px;
    overflow: hidden;
    display: grid;
    place-items: center;
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
    transition:
      transform 260ms var(--rx-ease),
      box-shadow 260ms ease;
  }
  .tile:hover .look {
    transform: translateY(-3px);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 22%) inset,
      0 20px 40px -18px var(--accent);
  }
  .tile.on .look {
    box-shadow:
      0 0 0 2px var(--accent) inset,
      0 20px 50px -16px var(--accent);
  }
  .glyphs {
    position: absolute;
    inset: -4px;
    font: 500 11px/12px var(--rx-mono);
    letter-spacing: 3px;
    word-break: break-all;
    opacity: 0.32;
    mix-blend-mode: screen;
  }
  .sheen {
    position: absolute;
    inset: 0;
    background: linear-gradient(110deg, transparent 30%, rgb(255 255 255 / 22%) 45%, transparent 60%);
  }
  .sample {
    position: relative;
    font-size: 30px;
    line-height: 1;
    text-shadow: 0 6px 30px rgb(0 0 0 / 50%);
  }
  .tick {
    position: absolute;
    top: 10px;
    right: 10px;
    display: grid;
    place-items: center;
    width: 26px;
    height: 26px;
    border-radius: 50%;
    color: #000;
    background: var(--accent);
    --rx-icon-size: 17px;
  }
  .blurb {
    padding: 0 4px;
    font-size: 13px;
    color: rgb(255 255 255 / 65%);
  }
  .tile.on .blurb {
    color: #fff;
  }
  @media (max-width: 760px) {
    .tiles {
      grid-template-columns: repeat(2, 1fr);
    }
  }
</style>
