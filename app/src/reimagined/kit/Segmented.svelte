<script lang="ts" generics="T extends string">
  // Segmented control: a glass pill that slides to the chosen option.
  let {
    options,
    value,
    label,
    onchange,
  }: { options: [T, string][]; value: T; label: string; onchange: (v: T) => void } = $props();

  let host: HTMLElement;
  let x = $state(0);
  let w = $state(0);
  let ready = $state(false);

  $effect(() => {
    void options;
    const el = host?.querySelector<HTMLElement>(`[data-v="${CSS.escape(value)}"]`);
    if (!el) return;
    x = el.offsetLeft;
    w = el.offsetWidth;
    // Slide only after the first placement.
    requestAnimationFrame(() => (ready = true));
  });
</script>

<div class="seg" role="radiogroup" aria-label={label} bind:this={host}>
  <span class="pill" class:ready style:translate="{x}px 0" style:width="{w}px" aria-hidden="true"></span>
  {#each options as [v, name] (v)}
    <button role="radio" aria-checked={v === value} class:on={v === value} data-v={v} onclick={() => onchange(v)}>{name}</button>
  {/each}
</div>

<style>
  .seg {
    position: relative;
    display: inline-flex;
    padding: 4px;
    border-radius: 99px;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .pill {
    position: absolute;
    top: 4px;
    bottom: 4px;
    left: 0;
    border-radius: 99px;
    background: linear-gradient(180deg, rgb(255 255 255 / 14%), rgb(255 255 255 / 7%));
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 6px 16px -6px rgb(0 0 0 / 70%);
  }
  .pill.ready {
    transition:
      translate 460ms cubic-bezier(0.34, 1.3, 0.64, 1),
      width 460ms cubic-bezier(0.34, 1.3, 0.64, 1);
  }
  button {
    all: unset;
    position: relative;
    z-index: 1;
    padding: 7px 16px;
    border-radius: 99px;
    cursor: pointer;
    font: 540 13px/1.2 var(--rx-font);
    color: var(--rx-muted);
    transition: color 200ms ease;
  }
  button.on,
  button:hover {
    color: var(--rx-ink);
  }
  button:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 1px;
  }
</style>
