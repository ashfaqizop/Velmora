<script lang="ts">
  // Blur Text (React Bits): words arrive one by one, out of a blur.
  // Split Text's sibling; `by="letters"` does it per character.
  import { inview, motionFull } from "./actions";
  let {
    text,
    by = "words",
    delay = 60,
    start = 0,
    as = "span",
    class: cls = "",
  }: { text: string; by?: "words" | "letters"; delay?: number; start?: number; as?: string; class?: string } = $props();
  const parts = $derived(by === "words" ? text.split(/(\s+)/) : Array.from(text));
  let shown = $state(false);
</script>

<svelte:element this={as} class="blur-text {cls}" class:shown aria-label={text} use:inview={() => (shown = true)}>
  {#each parts as p, i (i)}
    {#if /^\s+$/.test(p)}{p}{:else}<span class="part" aria-hidden="true" style:transition-delay="{motionFull() ? start + i * delay : 0}ms">{p}</span>{/if}
  {/each}
</svelte:element>

<style>
  .part {
    display: inline-block;
    opacity: 0;
    filter: blur(10px);
    translate: 0 -0.35em;
    transition:
      opacity 700ms var(--rx-ease),
      filter 700ms var(--rx-ease),
      translate 700ms var(--rx-ease);
  }
  .shown .part {
    opacity: 1;
    filter: none;
    translate: 0 0;
  }
  :global(:root:not([data-motion="full"])) .part {
    filter: none;
    translate: none;
  }
</style>
