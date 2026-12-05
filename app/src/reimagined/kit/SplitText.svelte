<script lang="ts">
  // Split Text (React Bits): letters rise into place on a stagger.
  import { inview, motionFull } from "./actions";
  let { text, delay = 28, start = 0, as = "span", class: cls = "" }: { text: string; delay?: number; start?: number; as?: string; class?: string } = $props();
  let shown = $state(false);
  const words = $derived(text.split(" "));
</script>

<svelte:element this={as} class="split {cls}" class:shown aria-label={text} use:inview={() => (shown = true)}>
  {#each words as w, wi (wi)}
    <span class="word" aria-hidden="true">
      {#each Array.from(w) as ch, ci (ci)}
        {@const n = words.slice(0, wi).join("").length + ci}
        <span class="ch" style:transition-delay="{motionFull() ? start + n * delay : 0}ms">{ch}</span>
      {/each}
    </span>{wi < words.length - 1 ? " " : ""}
  {/each}
</svelte:element>

<style>
  .word {
    display: inline-block;
    white-space: nowrap;
  }
  .ch {
    display: inline-block;
    opacity: 0;
    translate: 0 0.6em;
    transition:
      opacity 600ms var(--rx-ease),
      translate 760ms cubic-bezier(0.18, 1.25, 0.4, 1);
  }
  .shown .ch {
    opacity: 1;
    translate: 0 0;
  }
  :global(:root:not([data-motion="full"])) .ch {
    translate: none;
  }
</style>
