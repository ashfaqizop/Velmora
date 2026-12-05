<script lang="ts">
  import { live, type FavChannel } from "../lib/live.svelte";

  // One TV channel: logo, name, where it's from, and a heart to keep it.
  let {
    channel,
    onopen,
  }: { channel: FavChannel & { categories?: string[] }; onopen: () => void } = $props();

  const fav = $derived(live.isFavorite(channel.id));
  const initial = $derived(channel.name.trim().charAt(0).toUpperCase());
  const meta = $derived([channel.country, channel.categories?.[0]].filter(Boolean).join(" · "));
</script>

<div class="card">
  <button class="open" onclick={onopen} aria-label="Watch {channel.name}">
    <span class="logo">
      <span class="initial">{initial}</span>
      {#if channel.logo}
        <img src={channel.logo} alt="" loading="lazy" onerror={(e) => ((e.currentTarget as HTMLImageElement).style.display = "none")} />
      {/if}
    </span>
    <span class="text">
      <strong>{channel.name}</strong>
      {#if meta}<span>{meta}</span>{/if}
    </span>
  </button>
  <m3e-icon-button
    class="heart"
    size="small"
    aria-label={fav ? "Remove from favorites" : "Add to favorites"}
    aria-pressed={fav}
    onclick={() => live.toggle(channel)}
  >
    <m3e-icon name="favorite" filled={fav}></m3e-icon>
  </m3e-icon-button>
</div>

<style>
  .card {
    position: relative;
  }
  .open {
    all: unset;
    box-sizing: border-box;
    width: 100%;
    display: flex;
    align-items: center;
    gap: 14px;
    padding: 12px 52px 12px 12px;
    border-radius: 20px;
    cursor: pointer;
    background: var(--md-sys-color-surface-container);
    transition: background 0.2s;
  }
  .open:hover,
  .open:focus-visible {
    background: var(--md-sys-color-surface-container-high);
  }
  .open:focus-visible {
    outline: 2px solid var(--md-sys-color-primary);
  }
  .logo {
    position: relative;
    flex: none;
    width: 56px;
    height: 56px;
    border-radius: 14px;
    overflow: hidden;
    display: grid;
    place-items: center;
    background: var(--md-sys-color-secondary-container);
    color: var(--md-sys-color-on-secondary-container);
  }
  .initial {
    font-family: var(--app-display-font);
    font-size: 28px;
  }
  .logo img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: contain;
    padding: 6px;
    background: #fff;
  }
  .text {
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .text strong {
    font-weight: 600;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .text span {
    font-size: 12.5px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .heart {
    position: absolute;
    right: 8px;
    top: 50%;
    translate: 0 -50%;
    color: var(--md-sys-color-on-surface-variant);
  }
  .heart[aria-pressed="true"] {
    color: #ff5a7a;
  }

  /* Reimagined: a glass tile; the logo sits on a small white card that lifts. */
  :global(html[data-ui="reimagined"]) .open {
    padding: 12px 52px 12px 12px;
    border-radius: 18px;
    font-family: var(--rx-font);
    background: linear-gradient(180deg, rgb(255 255 255 / 4.5%), rgb(255 255 255 / 2%));
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      background 200ms ease,
      box-shadow 240ms ease,
      translate 300ms var(--rx-ease);
  }
  :global(html[data-ui="reimagined"]) .open:hover,
  :global(html[data-ui="reimagined"]) .open:focus-visible {
    translate: 0 -2px;
    background: linear-gradient(180deg, rgb(255 255 255 / 8%), rgb(255 255 255 / 3%));
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 18px 36px -20px rgb(0 0 0 / 95%),
      0 0 30px -16px var(--rx-accent-glow);
  }
  :global(html[data-ui="reimagined"]) .open:focus-visible {
    outline: 2px solid var(--rx-accent);
  }
  :global(html[data-ui="reimagined"]) .logo {
    border-radius: 14px;
    color: var(--rx-accent-2);
    background: linear-gradient(140deg, color-mix(in oklab, var(--rx-accent) 30%, transparent), rgb(255 255 255 / 4%));
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 10%) inset,
      0 8px 18px -8px rgb(0 0 0 / 90%);
    transition: scale 300ms var(--rx-ease);
  }
  :global(html[data-ui="reimagined"]) .open:hover .logo {
    scale: 1.06;
  }
  :global(html[data-ui="reimagined"]) .initial {
    font: 700 24px/1 var(--rx-font);
    letter-spacing: -0.04em;
  }
  :global(html[data-ui="reimagined"]) .text strong {
    font-weight: 600;
    letter-spacing: -0.01em;
    color: var(--rx-ink);
  }
  :global(html[data-ui="reimagined"]) .text span {
    font: 500 11.5px/1.3 var(--rx-mono);
    color: var(--rx-faint);
    text-transform: uppercase;
    letter-spacing: 0.04em;
  }
  :global(html[data-ui="reimagined"]) .heart {
    color: var(--rx-faint);
  }
  :global(html[data-ui="reimagined"]) .heart[aria-pressed="true"] {
    color: #ff5a8a;
    filter: drop-shadow(0 0 6px rgb(255 90 138 / 70%));
  }
</style>
