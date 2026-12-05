<script lang="ts">
  // The Reimagined button.
  //  shimmer: Magic UI's Shimmer Button, a spark running round a dark pill
  //  primary: accent fill with a shine sweeping across (Shiny Button)
  //  glass:   frosted, hairline edge
  //  ghost:   text only
  // Every click throws a Click Spark (React Bits).
  import type { Snippet } from "svelte";
  import { spark } from "./actions";

  let {
    children,
    variant = "glass",
    size = "md",
    icon,
    trailing,
    disabled = false,
    type = "button",
    full = false,
    class: cls = "",
    onclick,
    ...rest
  }: {
    children?: Snippet;
    variant?: "shimmer" | "primary" | "glass" | "ghost" | "danger";
    size?: "sm" | "md" | "lg";
    icon?: string;
    trailing?: string;
    disabled?: boolean;
    type?: "button" | "submit";
    full?: boolean;
    class?: string;
    onclick?: (e: MouseEvent) => void;
    [k: string]: unknown;
  } = $props();
</script>

<button class="btn {variant} {size} {cls}" class:full {type} {disabled} {onclick} use:spark {...rest}>
  {#if variant === "shimmer"}
    <span class="spark-wrap" aria-hidden="true"><span class="spark"></span></span>
    <span class="backdrop" aria-hidden="true"></span>
  {/if}
  {#if variant === "primary"}<span class="sheen" aria-hidden="true"></span>{/if}
  {#if icon}<span class="rx-icon">{icon}</span>{/if}
  {#if children}<span class="label">{@render children()}</span>{/if}
  {#if trailing}<span class="rx-icon trail">{trailing}</span>{/if}
</button>

<style>
  .btn {
    all: unset;
    box-sizing: border-box;
    position: relative;
    isolation: isolate;
    overflow: hidden;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    white-space: nowrap;
    cursor: pointer;
    font-family: var(--rx-font);
    font-weight: 560;
    letter-spacing: -0.01em;
    color: var(--rx-ink);
    border-radius: 999px;
    transition:
      transform 260ms var(--rx-ease),
      background 220ms ease,
      box-shadow 260ms ease,
      color 200ms ease,
      opacity 200ms ease;
  }
  .btn:active:not(:disabled) {
    transform: scale(0.96);
  }
  .btn:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  .btn:disabled {
    opacity: 0.42;
    cursor: default;
  }
  .full {
    width: 100%;
  }
  .sm {
    height: 32px;
    padding: 0 14px;
    font-size: 13px;
    --rx-icon-size: 17px;
  }
  .md {
    height: 40px;
    padding: 0 18px;
    font-size: 14px;
    --rx-icon-size: 19px;
  }
  .lg {
    height: 50px;
    padding: 0 26px;
    font-size: 15.5px;
    --rx-icon-size: 21px;
  }
  .label,
  .rx-icon {
    position: relative;
    z-index: 2;
  }
  .trail {
    margin-right: -4px;
    transition: translate 260ms var(--rx-ease);
  }
  .btn:hover .trail {
    translate: 3px 0;
  }

  /* glass */
  .glass {
    background: var(--rx-fill-2);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 1px 0 rgb(255 255 255 / 6%) inset;
    backdrop-filter: var(--rx-blur);
  }
  .glass:hover:not(:disabled) {
    background: var(--rx-fill-3);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 1px 0 rgb(255 255 255 / 10%) inset;
  }

  /* ghost */
  .ghost {
    color: var(--rx-muted);
  }
  .ghost:hover:not(:disabled) {
    color: var(--rx-ink);
    background: var(--rx-fill);
  }

  /* danger */
  .danger {
    color: var(--rx-danger);
    background: color-mix(in oklab, var(--rx-danger) 12%, transparent);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-danger) 30%, transparent) inset;
  }
  .danger:hover:not(:disabled) {
    background: color-mix(in oklab, var(--rx-danger) 20%, transparent);
  }

  /* primary: accent with a moving sheen and a soft glow */
  .primary {
    color: var(--rx-on-accent);
    background: linear-gradient(180deg, color-mix(in oklab, var(--rx-accent) 82%, #fff), var(--rx-accent));
    box-shadow:
      0 1px 0 rgb(255 255 255 / 35%) inset,
      0 -1px 0 rgb(0 0 0 / 20%) inset,
      0 10px 30px -10px var(--rx-accent-glow);
  }
  .primary:hover:not(:disabled) {
    box-shadow:
      0 1px 0 rgb(255 255 255 / 35%) inset,
      0 -1px 0 rgb(0 0 0 / 20%) inset,
      0 14px 40px -8px var(--rx-accent-glow);
  }
  .sheen {
    position: absolute;
    inset: 0;
    z-index: 1;
    background: linear-gradient(105deg, transparent 30%, rgb(255 255 255 / 45%) 50%, transparent 70%);
    background-size: 250% 100%;
    background-position: 120% 0;
    animation: sheen 3.6s var(--rx-ease-in-out) infinite;
    mix-blend-mode: overlay;
  }
  @keyframes sheen {
    0%,
    40% {
      background-position: 120% 0;
    }
    100% {
      background-position: -120% 0;
    }
  }

  .primary,
  .shimmer {
    --rx-icon-fill: 1;
  }
  /* shimmer: Magic UI's spark running round the edge */
  .shimmer {
    background: #060609;
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 10%) inset,
      0 -8px 10px rgb(255 255 255 / 6%) inset,
      0 10px 30px -14px var(--rx-accent-glow);
  }
  .spark-wrap {
    position: absolute;
    inset: 0;
    z-index: 0;
    overflow: visible;
    filter: blur(2px);
    container-type: size;
  }
  .spark {
    position: absolute;
    inset: -100%;
    background: conic-gradient(from 0deg, transparent 0 300deg, var(--rx-accent-2) 340deg, #fff 360deg);
    animation: spin 2.8s linear infinite;
  }
  .backdrop {
    position: absolute;
    inset: 1.5px;
    z-index: 1;
    border-radius: inherit;
    background:
      radial-gradient(120% 120% at 50% 120%, color-mix(in oklab, var(--rx-accent) 35%, transparent), transparent 60%),
      #07070b;
  }
  .shimmer:hover:not(:disabled) .backdrop {
    background:
      radial-gradient(120% 120% at 50% 110%, color-mix(in oklab, var(--rx-accent) 55%, transparent), transparent 65%),
      #08080d;
  }
  @keyframes spin {
    to {
      rotate: 360deg;
    }
  }
  :global(:root:not([data-motion="full"])) .spark,
  :global(:root:not([data-motion="full"])) .sheen {
    animation: none;
  }
</style>
