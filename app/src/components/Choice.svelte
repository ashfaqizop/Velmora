<script lang="ts" generics="T extends string | number">
  // A small one-of-a-few choice that follows the interface: Material's
  // segmented button, or the Reimagined sliding glass pill.
  import { ui } from "../lib/ui.svelte";
  import Segmented from "../reimagined/kit/Segmented.svelte";

  let {
    options,
    value,
    label,
    onchange,
  }: { options: [T, string, string?][]; value: T; label: string; onchange: (v: T) => void } = $props();

  // The kit control keys its options by string.
  const keyed = $derived(options.map(([v, name, icon]) => [String(v), name, icon] as [string, string, string?]));
  const pick = (k: string) => {
    const hit = options.find(([v]) => String(v) === k);
    if (hit) onchange(hit[0]);
  };
</script>

{#if ui.reimagined}
  <Segmented options={keyed} value={String(value)} {label} onchange={pick} />
{:else}
  <m3e-segmented-button aria-label={label}>
    {#each options as [v, name, icon] (v)}
      <m3e-button-segment checked={value === v} onclick={() => onchange(v)}>
        {#if icon}<m3e-icon slot="icon" name={icon}></m3e-icon>{/if}{name}
      </m3e-button-segment>
    {/each}
  </m3e-segmented-button>
{/if}
