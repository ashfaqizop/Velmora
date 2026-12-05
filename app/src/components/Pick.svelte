<script lang="ts">
  // A drop-down that follows the interface: Material's select in a form
  // field, or the Reimagined glass select.
  import { ui } from "../lib/ui.svelte";
  import Select from "../reimagined/kit/Select.svelte";

  let {
    options,
    value,
    label,
    onchange,
    width = 220,
  }: { options: [string, string][]; value: string; label: string; onchange: (v: string) => void; width?: number } = $props();
</script>

{#if ui.reimagined}
  <Select {options} {value} {label} {onchange} {width} />
{:else}
  <m3e-form-field style:width="{width}px">
    <m3e-select
      aria-label={label}
      {value}
      onchange={(e: Event) => onchange((e.currentTarget as HTMLElement & { value: string }).value)}
    >
      {#each options as [v, name] (v)}
        <m3e-option value={v} selected={v === value}>{name}</m3e-option>
      {/each}
    </m3e-select>
  </m3e-form-field>
{/if}
