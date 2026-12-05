<script lang="ts">
  // A round icon button: frosted on hover, with a label as its tooltip.
  import { spark } from "./actions";
  let {
    icon,
    label,
    size = 40,
    filled = false,
    variant = "plain",
    disabled = false,
    tip = true,
    class: cls = "",
    onclick,
    ...rest
  }: {
    icon: string;
    label: string;
    size?: number;
    filled?: boolean;
    variant?: "plain" | "glass" | "accent" | "danger";
    disabled?: boolean;
    tip?: boolean;
    class?: string;
    onclick?: (e: MouseEvent) => void;
    [k: string]: unknown;
  } = $props();
</script>

<button
  class="ib {variant} {cls}"
  style:--s="{size}px"
  style:--rx-icon-fill={filled ? 1 : 0}
  aria-label={label}
  data-tip={tip ? label : undefined}
  {disabled}
  {onclick}
  use:spark
  {...rest}
>
  <span class="rx-icon">{icon}</span>
</button>

<style>
  .ib {
    all: unset;
    box-sizing: border-box;
    position: relative;
    width: var(--s);
    height: var(--s);
    display: inline-grid;
    place-items: center;
    flex: none;
    border-radius: 999px;
    cursor: pointer;
    color: var(--rx-muted);
    --rx-icon-size: calc(var(--s) * 0.5);
    transition:
      background 200ms ease,
      color 200ms ease,
      transform 240ms var(--rx-ease),
      box-shadow 200ms ease;
  }
  .ib:hover:not(:disabled) {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
  }
  .ib:active:not(:disabled) {
    transform: scale(0.9);
  }
  .ib:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 2px;
  }
  .ib:disabled {
    opacity: 0.35;
    cursor: default;
  }
  .glass {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .accent {
    color: #fff;
    background: var(--rx-accent);
    box-shadow: 0 8px 24px -8px var(--rx-accent-glow);
  }
  .accent:hover:not(:disabled) {
    color: #fff;
    background: color-mix(in oklab, var(--rx-accent) 85%, #fff);
  }
  .danger:hover:not(:disabled) {
    color: #fff;
    background: #e5484d;
  }
  /* The tooltip: a small glass chip under the button. */
  .ib[data-tip]::after {
    content: attr(data-tip);
    position: absolute;
    top: calc(100% + 8px);
    left: 50%;
    translate: -50% -4px;
    padding: 5px 9px;
    border-radius: 8px;
    font: 500 12px/1 var(--rx-font);
    white-space: nowrap;
    color: var(--rx-ink);
    background: var(--rx-glass-strong);
    box-shadow: 0 0 0 1px var(--rx-line-2) inset, 0 10px 24px -8px rgb(0 0 0 / 70%);
    backdrop-filter: var(--rx-blur);
    opacity: 0;
    pointer-events: none;
    transition:
      opacity 160ms ease,
      translate 220ms var(--rx-ease);
    z-index: 50;
  }
  .ib[data-tip]:hover::after {
    opacity: 1;
    translate: -50% 0;
    transition-delay: 380ms;
  }
</style>
