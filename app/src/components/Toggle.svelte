<script lang="ts">
  // A switch that follows the interface: Material's m3e-switch, or the
  // Reimagined kit switch with its spring thumb.
  import { ui } from "../lib/ui.svelte";
  import Switch from "../reimagined/kit/Switch.svelte";

  let {
    checked,
    label = "",
    disabled = false,
    onchange,
  }: { checked: boolean; label?: string; disabled?: boolean; onchange: (v: boolean) => void } = $props();
</script>

{#if ui.reimagined}
  <Switch {checked} {label} {disabled} {onchange} />
{:else}
  <m3e-switch
    {checked}
    {disabled}
    aria-label={label || undefined}
    onchange={(e: Event) => onchange((e.currentTarget as HTMLElement & { checked: boolean }).checked)}
  ></m3e-switch>
{/if}
