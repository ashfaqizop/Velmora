<script lang="ts">
  // A drop-down: a glass field that opens a glass list in the top layer
  // (the popover API), so no parent can clip it and the browser's own menu
  // never shows. Arrow keys, Home/End, Enter, typing a letter and Escape
  // work as in a native select.
  import { tick } from "svelte";

  let {
    options,
    value,
    label,
    onchange,
    icon,
    width,
  }: {
    options: [string, string][];
    value: string;
    label: string;
    onchange: (v: string) => void;
    /** A leading icon in the field. */
    icon?: string;
    width?: number;
  } = $props();

  const id = `rx-sel-${Math.random().toString(36).slice(2, 9)}`;
  let field: HTMLButtonElement;
  let list = $state<HTMLElement>();
  let open = $state(false);
  let active = $state(0);
  let pos = $state({ left: 0, top: 0, width: 0, maxH: 320, up: false });

  const current = $derived(options.find(([v]) => v === value)?.[1] ?? value);

  function place() {
    const r = field.getBoundingClientRect();
    const below = innerHeight - r.bottom - 12;
    const above = r.top - 12;
    const up = below < 240 && above > below;
    pos = {
      left: Math.min(r.left, innerWidth - Math.max(r.width, 200) - 8),
      top: up ? r.top - 6 : r.bottom + 6,
      width: Math.max(r.width, 200),
      maxH: Math.min(340, up ? above : below),
      up,
    };
  }

  async function show() {
    if (!list) return;
    place();
    active = Math.max(0, options.findIndex(([v]) => v === value));
    list.showPopover();
    await tick();
    list.querySelector<HTMLElement>(`[data-i="${active}"]`)?.scrollIntoView({ block: "center" });
  }
  function hide(refocus = true) {
    list?.hidePopover();
    if (refocus) field.focus();
  }
  function choose(i: number) {
    const o = options[i];
    if (o && o[0] !== value) onchange(o[0]);
    hide();
  }
  function moveTo(i: number) {
    active = Math.max(0, Math.min(options.length - 1, i));
    list?.querySelector<HTMLElement>(`[data-i="${active}"]`)?.scrollIntoView({ block: "nearest" });
  }

  function key(e: KeyboardEvent) {
    if (!open) {
      if (["ArrowDown", "ArrowUp", "Enter", " "].includes(e.key)) {
        e.preventDefault();
        show();
      }
      return;
    }
    if (e.key === "ArrowDown") moveTo(active + 1);
    else if (e.key === "ArrowUp") moveTo(active - 1);
    else if (e.key === "Home") moveTo(0);
    else if (e.key === "End") moveTo(options.length - 1);
    else if (e.key === "Enter" || e.key === " ") choose(active);
    else if (e.key === "Escape") hide();
    else if (e.key === "Tab") return hide(false);
    else if (e.key.length === 1) {
      const k = e.key.toLowerCase();
      const from = options.findIndex(([, n], i) => i > active && n.toLowerCase().startsWith(k));
      const hit = from >= 0 ? from : options.findIndex(([, n]) => n.toLowerCase().startsWith(k));
      if (hit >= 0) moveTo(hit);
    } else return;
    e.preventDefault();
  }

  // Scrolling or resizing the page closes the list, like a native select.
  $effect(() => {
    if (!open) return;
    const close = (e: Event) => {
      if (e.target instanceof Node && list?.contains(e.target)) return;
      hide(false);
    };
    addEventListener("scroll", close, true);
    addEventListener("resize", close);
    return () => {
      removeEventListener("scroll", close, true);
      removeEventListener("resize", close);
    };
  });
</script>

<button
  bind:this={field}
  class="field"
  class:open
  type="button"
  role="combobox"
  aria-label={label}
  aria-expanded={open}
  aria-controls={id}
  aria-activedescendant={open ? `${id}-${active}` : undefined}
  style:width={width ? `${width}px` : undefined}
  onclick={() => (open ? hide() : show())}
  onkeydown={key}
>
  {#if icon}<span class="rx-icon lead">{icon}</span>{/if}
  <span class="value">{current}</span>
  <span class="rx-icon caret" aria-hidden="true">expand_more</span>
</button>

<div
  bind:this={list}
  {id}
  class="menu"
  class:up={pos.up}
  popover="auto"
  role="listbox"
  aria-label={label}
  style:left="{pos.left}px"
  style:top="{pos.top}px"
  style:width="{pos.width}px"
  style:max-height="{pos.maxH}px"
  ontoggle={(e) => (open = (e as ToggleEvent).newState === "open")}
>
  {#each options as [v, name], i (v)}
    <button
      id="{id}-{i}"
      data-i={i}
      type="button"
      role="option"
      tabindex="-1"
      aria-selected={v === value}
      class:active={i === active}
      class:on={v === value}
      onpointermove={() => (active = i)}
      onclick={() => choose(i)}
    >
      <span class="name">{name}</span>
      {#if v === value}<span class="rx-icon tick">check</span>{/if}
    </button>
  {/each}
</div>

<style>
  .field {
    all: unset;
    box-sizing: border-box;
    display: flex;
    align-items: center;
    gap: 10px;
    max-width: 100%;
    min-width: 0;
    height: 42px;
    padding: 0 10px 0 14px;
    border-radius: 13px;
    cursor: pointer;
    font: 500 14px/1 var(--rx-font);
    color: var(--rx-ink);
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      background 200ms ease,
      box-shadow 200ms ease;
    --rx-icon-size: 19px;
  }
  .field:hover {
    background: var(--rx-fill-2);
  }
  .field:focus-visible,
  .field.open {
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 60%, transparent) inset,
      0 0 0 4px var(--rx-accent-soft);
  }
  .lead {
    color: var(--rx-muted);
  }
  .value {
    flex: 1;
    min-width: 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .caret {
    color: var(--rx-muted);
    transition: rotate 300ms var(--rx-ease);
  }
  .open .caret {
    rotate: 180deg;
  }

  .menu {
    position: fixed;
    inset: auto;
    margin: 0;
    box-sizing: border-box;
    padding: 6px;
    border: 0;
    border-radius: 16px;
    overflow-y: auto;
    overscroll-behavior: contain;
    scrollbar-width: thin;
    color: var(--rx-ink);
    background: color-mix(in oklab, #101017 86%, transparent);
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 24px 60px -18px rgb(0 0 0 / 90%),
      0 0 40px -20px var(--rx-accent-glow);
    backdrop-filter: blur(24px) saturate(1.4);
    font-family: var(--rx-font);
    transform-origin: top center;
    opacity: 0;
    scale: 0.96;
    translate: 0 -6px;
    transition:
      opacity 180ms ease,
      scale 260ms var(--rx-ease),
      translate 260ms var(--rx-ease),
      overlay 260ms allow-discrete,
      display 260ms allow-discrete;
  }
  .menu.up {
    transform-origin: bottom center;
    translate: 0 calc(-100% + 6px);
  }
  .menu:popover-open {
    display: block;
    opacity: 1;
    scale: 1;
    translate: 0 0;
  }
  .menu.up:popover-open {
    translate: 0 -100%;
  }
  @starting-style {
    .menu:popover-open {
      opacity: 0;
      scale: 0.96;
    }
  }
  :global(:root:not([data-motion="full"])) .menu {
    transition: none;
  }
  .menu button {
    all: unset;
    box-sizing: border-box;
    display: flex;
    align-items: center;
    gap: 10px;
    width: 100%;
    min-height: 38px;
    padding: 0 12px;
    border-radius: 10px;
    cursor: pointer;
    font: 500 14px/1.2 var(--rx-font);
    color: var(--rx-muted);
    --rx-icon-size: 18px;
  }
  .menu button.active {
    color: var(--rx-ink);
    background: var(--rx-fill-2);
  }
  .menu button.on {
    color: #fff;
    background: linear-gradient(90deg, var(--rx-accent-soft), transparent);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 30%, transparent) inset;
  }
  .name {
    flex: 1;
    min-width: 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .tick {
    color: var(--rx-accent-2);
  }
</style>
