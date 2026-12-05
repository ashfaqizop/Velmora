<script lang="ts">
  import { flip } from "svelte/animate";
  import { scale } from "svelte/transition";
  import { reveal } from "../lib/reveal";
  import { spring } from "../lib/motion.svelte";
  import type { Snippet } from "svelte";
  import Poster from "../components/Poster.svelte";
  import AdSlot from "../components/AdSlot.svelte";
  import type { TitleSummary } from "../lib/types";
  import { keyOf } from "../lib/state.svelte";
  import { ui } from "../lib/ui.svelte";
  import PageHeader from "../reimagined/content/PageHeader.svelte";

  let {
    title,
    subtitle,
    items,
    loading = false,
    empty,
  }: { title: string; subtitle?: string; items: TitleSummary[]; loading?: boolean; empty?: Snippet } = $props();

  // Long lists get an ad between blocks of posters, at most two per page.
  const BLOCK = 30;
  const blocks = $derived(
    items.length > BLOCK
      ? [items.slice(0, BLOCK), items.slice(BLOCK, BLOCK * 2), items.slice(BLOCK * 2)].filter((b) => b.length)
      : [items],
  );
</script>

<div class="page" class:rx={ui.reimagined}>
  {#if ui.reimagined}
    <PageHeader {title} {subtitle} count={loading ? undefined : items.length} art={items.map((i) => i.poster ?? "").filter(Boolean)} />
  {:else}
    <header>
      <m3e-heading variant="headline" size="large" level={1}>{title}</m3e-heading>
      {#if subtitle}<p>{subtitle}</p>{/if}
    </header>
  {/if}

  {#if loading}
    <div class="grid">
      {#each Array(12) as _, i (i)}
        <m3e-skeleton animation="wave" shape="rounded" class="ghost"></m3e-skeleton>
      {/each}
    </div>
  {:else if items.length}
    {#each blocks as block, b (b)}
      <div class="grid">
        {#each block as t (keyOf(t))}
          <!-- Cards rise in as they scroll into view, and close ranks when one leaves (My List). -->
          <div class="cell" use:reveal animate:flip={spring("default-spatial")} out:scale={{ start: 0.9, opacity: 0, ...spring("fast-effects") }}>
            <Poster title={t} />
          </div>
        {/each}
      </div>
      {#if b < blocks.length - 1}<AdSlot id="grid" />{/if}
    {/each}
  {:else}
    <div class="empty">{@render empty?.()}</div>
  {/if}
</div>

<style>
  .page {
    display: flex;
    flex-direction: column;
    gap: 24px;
    padding-bottom: 32px;
  }
  header p {
    margin: 6px 0 0;
    color: var(--md-sys-color-on-surface-variant);
  }
  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
    gap: 20px 16px;
  }
  .ghost {
    aspect-ratio: 2 / 3;
  }
  .rx .grid {
    grid-template-columns: repeat(auto-fill, minmax(164px, 1fr));
    gap: 28px 20px;
  }
  .rx .ghost {
    border-radius: 16px;
  }
  .rx .empty {
    color: var(--rx-muted);
  }
  .cell {
    display: flex;
    flex-direction: column;
    min-width: 0;
  }
  .empty {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 12px;
    padding: 64px 0;
    text-align: center;
    color: var(--md-sys-color-on-surface-variant);
    --m3e-icon-size: 48px;
  }
</style>
