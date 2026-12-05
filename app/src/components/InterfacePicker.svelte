<script lang="ts">
  // Settings → Appearance: Material 3 or Reimagined, side by side, each a
  // small live picture of itself. Picking one opens it as a circle growing
  // from the click (lib/ui.svelte.ts). It looks the same under both
  // interfaces, so it never jumps while you choose.
  import { ui, type UiKind } from "../lib/ui.svelte";
  import DotMatrix from "../reimagined/kit/DotMatrix.svelte";
  import BorderBeam from "../reimagined/kit/BorderBeam.svelte";
  import { pointer } from "../reimagined/kit/actions";

  function pick(kind: UiKind, e: MouseEvent) {
    const from = e.clientX || e.clientY ? { x: e.clientX, y: e.clientY } : undefined;
    ui.set(kind, from);
  }
</script>

<div class="picker" role="radiogroup" aria-label="Interface">
  <button class="opt m3" role="radio" aria-checked={ui.kind === "material"} onclick={(e) => pick("material", e)}>
    <div class="preview">
      <div class="m-side">
        <span class="m-logo"></span>
        <span class="m-pill on"></span>
        <span class="m-pill"></span>
        <span class="m-pill"></span>
        <span class="m-pill"></span>
      </div>
      <div class="m-main">
        <span class="m-search"></span>
        <div class="m-hero"><span class="m-shape"></span></div>
        <div class="m-row"><span></span><span></span><span></span><span></span></div>
      </div>
    </div>
    <div class="label">
      <span class="check" aria-hidden="true"></span>
      <div>
        <strong>Material 3</strong>
        <span>Google's Material You: soft shapes, tonal colour and springy motion.</span>
      </div>
    </div>
  </button>

  <button class="opt rx" role="radio" aria-checked={ui.kind === "reimagined"} onclick={(e) => pick("reimagined", e)} use:pointer>
    <div class="preview">
      <div class="r-aurora"></div>
      <div class="r-dots"></div>
      <div class="r-dock">
        <span class="on"></span><span></span><span></span><span></span><span></span>
      </div>
      <div class="r-main">
        <span class="r-search"></span>
        <div class="r-hero">
          <span class="r-title"></span>
          <span class="r-sub"></span>
          <span class="r-btn"></span>
        </div>
        <div class="r-row"><span></span><span></span><span></span><span></span></div>
      </div>
      <div class="r-loader"><DotMatrix pattern="spiral" size={22} /></div>
      <span class="r-spot" aria-hidden="true"></span>
    </div>
    <div class="label">
      <span class="check" aria-hidden="true"></span>
      <div>
        <strong>Reimagined <em>New</em></strong>
        <span>Made for Velmora: dark glass, light that follows you, and a dock.</span>
      </div>
    </div>
    {#if ui.kind === "reimagined"}<BorderBeam size={160} duration={6} />{/if}
  </button>
</div>

<style>
  .picker {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 14px;
    width: 100%;
  }
  .opt {
    all: unset;
    box-sizing: border-box;
    position: relative;
    display: flex;
    flex-direction: column;
    gap: 12px;
    padding: 10px 10px 14px;
    border-radius: 22px;
    cursor: pointer;
    background: rgb(255 255 255 / 3%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 9%) inset;
    transition:
      transform 300ms cubic-bezier(0.22, 1, 0.36, 1),
      box-shadow 260ms ease,
      background 260ms ease;
  }
  .opt:hover {
    background: rgb(255 255 255 / 5%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 16%) inset;
  }
  .opt:active {
    transform: scale(0.985);
  }
  .opt:focus-visible {
    outline: 2px solid var(--md-sys-color-primary);
    outline-offset: 3px;
  }
  .opt[aria-checked="true"] {
    background: color-mix(in oklab, var(--rx-accent) 9%, transparent);
    box-shadow:
      0 0 0 1.5px color-mix(in oklab, var(--rx-accent) 75%, transparent) inset,
      0 20px 50px -24px color-mix(in oklab, var(--rx-accent) 60%, transparent);
  }
  .preview {
    position: relative;
    aspect-ratio: 16 / 9.4;
    border-radius: 14px;
    overflow: hidden;
    display: flex;
  }
  .label {
    display: flex;
    gap: 12px;
    align-items: flex-start;
    padding: 0 6px;
  }
  .label div {
    display: flex;
    flex-direction: column;
    gap: 4px;
  }
  .label strong {
    font-size: 15px;
    font-weight: 650;
    color: #f4f1fb;
    display: flex;
    align-items: center;
    gap: 8px;
  }
  .label em {
    font-style: normal;
    font-size: 10.5px;
    font-weight: 700;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    padding: 3px 7px;
    border-radius: 99px;
    color: #fff;
    background: linear-gradient(90deg, var(--rx-accent), oklch(from var(--rx-accent) calc(l + 0.08) c calc(h + 55)));
  }
  .label span {
    font-size: 12.5px;
    line-height: 1.45;
    color: rgb(244 241 251 / 62%);
  }
  .check {
    flex: none;
    width: 18px;
    height: 18px;
    margin-top: 1px;
    border-radius: 50%;
    box-shadow: 0 0 0 1.5px rgb(255 255 255 / 30%) inset;
    transition: box-shadow 220ms ease;
  }
  .opt[aria-checked="true"] .check {
    box-shadow:
      0 0 0 5px var(--rx-accent) inset,
      0 0 0 9px #fff inset;
  }

  /* ── Material preview ── */
  .m3 .preview {
    background: #15121c;
  }
  .m-side {
    width: 26%;
    padding: 10px 8px;
    display: flex;
    flex-direction: column;
    gap: 6px;
  }
  .m-logo {
    width: 60%;
    height: 8px;
    border-radius: 4px;
    background: #e6e0ef;
    opacity: 0.8;
    margin-bottom: 6px;
  }
  .m-pill {
    height: 12px;
    border-radius: 99px;
    background: rgb(230 224 239 / 10%);
  }
  .m-pill.on {
    background: var(--rx-accent);
  }
  .m-main {
    flex: 1;
    padding: 8px 10px 10px 2px;
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .m-search {
    align-self: center;
    width: 60%;
    height: 12px;
    border-radius: 99px;
    background: #2a2533;
  }
  .m-hero {
    position: relative;
    flex: 1;
    border-radius: 16px;
    overflow: hidden;
    background: linear-gradient(135deg, color-mix(in srgb, var(--rx-accent) 55%, #1c1726), #241e2e);
  }
  .m-shape {
    position: absolute;
    right: 10%;
    top: 18%;
    width: 30%;
    aspect-ratio: 1;
    background: #f8e8c8;
    opacity: 0.7;
    clip-path: polygon(50% 0, 61% 35%, 98% 35%, 68% 57%, 79% 91%, 50% 70%, 21% 91%, 32% 57%, 2% 35%, 39% 35%);
    border-radius: 30%;
  }
  .m-row {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 6px;
    height: 26%;
  }
  .m-row span {
    border-radius: 12px;
    background: #2a2533;
  }

  /* ── Reimagined preview ── */
  .rx .preview {
    background: #040406;
    isolation: isolate;
  }
  .r-aurora {
    position: absolute;
    inset: -20% -10% 40%;
    background:
      radial-gradient(40% 60% at 25% 30%, var(--rx-accent), transparent 70%),
      radial-gradient(35% 55% at 65% 20%, oklch(from var(--rx-accent) calc(l + 0.08) c calc(h + 55)), transparent 70%),
      radial-gradient(30% 50% at 90% 40%, oklch(from var(--rx-accent) calc(l + 0.12) calc(c * 0.9) calc(h - 50)), transparent 70%);
    filter: blur(18px);
    opacity: 0.6;
    animation: sway 9s ease-in-out infinite alternate;
  }
  @keyframes sway {
    to {
      translate: 6% 4%;
    }
  }
  .r-dots {
    position: absolute;
    inset: 0;
    background-image: radial-gradient(rgb(255 255 255 / 18%) 0.8px, transparent 1px);
    background-size: 9px 9px;
    mask-image: radial-gradient(ellipse 80% 70% at 50% 0%, #000, transparent 75%);
  }
  .r-dock {
    position: relative;
    margin: 10px 0 10px 8px;
    width: 18px;
    padding: 6px 0;
    border-radius: 9px;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 5px;
    background: rgb(255 255 255 / 6%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
  }
  .r-dock span {
    width: 8px;
    height: 8px;
    border-radius: 3px;
    background: rgb(255 255 255 / 30%);
  }
  .r-dock span.on {
    background: #fff;
    box-shadow: 0 0 8px 2px color-mix(in oklab, var(--rx-accent) 80%, transparent);
  }
  .r-main {
    position: relative;
    flex: 1;
    padding: 8px 10px 10px 8px;
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .r-search {
    align-self: center;
    width: 52%;
    height: 11px;
    border-radius: 5px;
    background: rgb(255 255 255 / 6%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 12%) inset;
  }
  .r-hero {
    flex: 1;
    display: flex;
    flex-direction: column;
    justify-content: flex-end;
    gap: 5px;
    padding: 10px;
    border-radius: 10px;
    background: linear-gradient(180deg, transparent, rgb(0 0 0 / 30%));
    box-shadow: 0 0 0 1px rgb(255 255 255 / 9%) inset;
  }
  .r-title {
    width: 55%;
    height: 10px;
    border-radius: 3px;
    background: linear-gradient(90deg, #fff, rgb(255 255 255 / 60%));
  }
  .r-sub {
    width: 38%;
    height: 5px;
    border-radius: 3px;
    background: rgb(255 255 255 / 30%);
  }
  .r-btn {
    width: 22%;
    height: 10px;
    margin-top: 3px;
    border-radius: 99px;
    background: var(--rx-accent);
    box-shadow: 0 0 12px -2px var(--rx-accent);
  }
  .r-row {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 6px;
    height: 24%;
  }
  .r-row span {
    border-radius: 7px;
    background: rgb(255 255 255 / 4%);
    box-shadow: 0 0 0 1px rgb(255 255 255 / 10%) inset;
  }
  .r-loader {
    position: absolute;
    right: 12px;
    top: 30px;
  }
  .r-spot {
    position: absolute;
    inset: 0;
    background: radial-gradient(140px circle at var(--mx, -999px) var(--my, -999px), rgb(255 255 255 / 10%), transparent 70%);
    pointer-events: none;
    z-index: 2;
  }
  :global(:root:not([data-motion="full"])) .r-aurora {
    animation: none;
  }
  @media (max-width: 760px) {
    .picker {
      grid-template-columns: 1fr;
    }
  }
</style>
