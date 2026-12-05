<script lang="ts" generics="T extends string">
  // Page tabs that follow the interface: Material's segmented button, or the
  // Reimagined sliding glass pill.
  import { ui } from "../lib/ui.svelte";
  import Segmented from "../reimagined/kit/Segmented.svelte";

  let {
    tabs,
    value,
    label,
    onchange,
    class: cls = "",
  }: { tabs: [T, string, string?][]; value: T; label: string; onchange: (v: T) => void; class?: string } = $props();
</script>

{#if ui.reimagined}
  <div class="rx-tabs {cls}"><Segmented options={tabs} {value} {label} {onchange} size="lg" /></div>
{:else}
  <m3e-segmented-button class={cls}>
    {#each tabs as [id, name, icon] (id)}
      <m3e-button-segment checked={value === id} onclick={() => onchange(id)}>
        {#if icon}<m3e-icon slot="icon" name={icon}></m3e-icon>{/if}{name}
      </m3e-button-segment>
    {/each}
  </m3e-segmented-button>
{/if}

<style>
  .rx-tabs {
    display: flex;
    max-width: 100%;
    overflow-x: auto;
    scrollbar-width: none;
  }
</style>
