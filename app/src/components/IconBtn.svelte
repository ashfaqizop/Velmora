<script lang="ts">
  // An icon button that follows the interface (see Btn.svelte).
  import { ui } from "../lib/ui.svelte";
  import IconButton from "../reimagined/kit/IconButton.svelte";

  let {
    icon,
    label,
    variant = "tonal",
    filled = false,
    disabled = false,
    onclick,
  }: {
    icon: string;
    label: string;
    variant?: "tonal" | "standard";
    filled?: boolean;
    disabled?: boolean;
    onclick?: (e: MouseEvent) => void;
  } = $props();
</script>

{#if ui.reimagined}
  <IconButton {icon} {label} {filled} {disabled} variant={variant === "tonal" ? "glass" : "plain"} {onclick} />
{:else}
  <m3e-icon-button {variant} aria-label={label} {disabled} {onclick}>
    <m3e-icon name={icon} {filled}></m3e-icon>
  </m3e-icon-button>
{/if}
