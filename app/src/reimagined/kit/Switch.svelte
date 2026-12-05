<script lang="ts">
  // A switch: the thumb slides on a spring and the track fills with the accent.
  let {
    checked = $bindable(false),
    label = "",
    disabled = false,
    onchange,
  }: { checked?: boolean; label?: string; disabled?: boolean; onchange?: (v: boolean) => void } = $props();
  function flip() {
    if (disabled) return;
    checked = !checked;
    onchange?.(checked);
  }
</script>

<button class="sw" class:on={checked} role="switch" aria-checked={checked} aria-label={label} {disabled} onclick={flip}>
  <span class="thumb"></span>
</button>

<style>
  .sw {
    all: unset;
    box-sizing: border-box;
    position: relative;
    flex: none;
    width: 46px;
    height: 26px;
    border-radius: 99px;
    cursor: pointer;
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
    transition:
      background 260ms ease,
      box-shadow 260ms ease;
  }
  .sw.on {
    background: var(--rx-accent);
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 70%, #fff) inset,
      0 0 18px -4px var(--rx-accent-glow);
  }
  .thumb {
    position: absolute;
    top: 3px;
    left: 3px;
    width: 20px;
    height: 20px;
    border-radius: 50%;
    background: #fff;
    box-shadow: 0 2px 6px rgb(0 0 0 / 40%);
    transition:
      translate 420ms cubic-bezier(0.34, 1.56, 0.64, 1),
      width 200ms ease;
  }
  .on .thumb {
    translate: 20px 0;
  }
  .sw:active .thumb {
    width: 24px;
  }
  .on:active .thumb {
    translate: 16px 0;
  }
  .sw:focus-visible {
    outline: 2px solid var(--rx-accent);
    outline-offset: 3px;
  }
  .sw:disabled {
    opacity: 0.4;
    cursor: default;
  }
</style>
