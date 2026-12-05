<script lang="ts">
  import { fade } from "svelte/transition";
  import AniSteps from "./AniSteps.svelte";
  import AniBlock from "./AniBlock.svelte";
  import { chats, type Turn } from "../../lib/ani/chat.svelte";
  import { personalize } from "../../lib/ani/personalize.svelte";
  import { renderMarkdown } from "../../lib/ani/markdown";
  import { ui } from "../../lib/ui.svelte";
  import Orb from "../../reimagined/ani/Orb.svelte";

  // One reply from Ani: research steps, then text and UI blocks in order.
  let { turn, last = false }: { turn: Extract<Turn, { role: "ani" }>; last?: boolean } = $props();

  const working = $derived(last && chats.busy);
  const empty = $derived(!turn.blocks.some((b) => b.kind !== "text" || b.text.trim()));

  function undoNote(id: string) {
    personalize.forgetNote(id);
    const b = turn.blocks.find((x) => x.kind === "note" && x.id === id);
    if (b && b.kind === "note") b.removed = true;
  }
</script>

<div class="msg">
  {#if ui.reimagined}
    <Orb size={34} busy={working} />
  {:else}
    <span class="on-shape avatar" aria-hidden="true">
      <m3e-shape name="very-sunny" class:spin={working}></m3e-shape>
      <m3e-icon name="wand_stars" filled></m3e-icon>
    </span>
  {/if}
  <div class="body">
    <AniSteps steps={turn.steps} thoughts={turn.thoughts} phase={turn.phase} thinkingMs={turn.thinkingMs} {working} />

    {#each turn.blocks as b, i (i)}
      {#if b.kind === "text"}
        {#if b.text.trim()}
          <div class="md">{@html renderMarkdown(b.text)}</div>
        {/if}
      {:else if b.kind === "ui"}
        <AniBlock name={b.name} args={b.args} refs={chats.book} live={last && !chats.busy} />
      {:else if b.kind === "note"}
        <div class="note" class:removed={b.removed} in:fade={{ duration: 200 }}>
          <m3e-icon name={b.removed ? "bookmark_remove" : "bookmark_added"} filled></m3e-icon>
          <span>{b.removed ? "Forgot" : "Noted"}: {b.text}</span>
          {#if !b.removed && personalize.notes.some((n) => n.id === b.id)}
            <m3e-button variant="text" size="extra-small" onclick={() => undoNote(b.id)}>Undo</m3e-button>
          {/if}
        </div>
      {/if}
    {/each}

    {#if working && empty && turn.phase === "writing"}
      <div class="typing" aria-label="Ani is writing"><span></span><span></span><span></span></div>
    {/if}

    {#if turn.error}
      <div class="error" role="alert">
        <m3e-icon name="error"></m3e-icon>
        <span>{turn.error}</span>
        {#if last}
          <m3e-button variant="tonal" size="small" disabled={chats.busy} onclick={() => chats.retry()}>
            <m3e-icon slot="icon" name="refresh"></m3e-icon>Try again
          </m3e-button>
        {/if}
      </div>
    {:else if turn.stopped}
      <span class="stopped">Stopped.</span>
    {/if}
  </div>
</div>

<style>
  .msg {
    display: grid;
    grid-template-columns: 36px minmax(0, 1fr);
    gap: 14px;
    align-items: start;
  }
  .avatar {
    --m3e-shape-size: 36px;
    --m3e-shape-container-color: var(--md-sys-color-primary);
    color: var(--md-sys-color-on-primary);
    --m3e-icon-size: 18px;
  }
  .avatar m3e-shape.spin {
    animation: spin 2.4s linear infinite;
  }
  @keyframes spin {
    to {
      rotate: 360deg;
    }
  }
  .body {
    display: flex;
    flex-direction: column;
    gap: 12px;
    min-width: 0;
    padding-top: 6px;
  }
  .md {
    font-size: 15px;
    line-height: 1.6;
  }
  .md :global(p) {
    margin: 0 0 10px;
  }
  .md :global(p:last-child) {
    margin-bottom: 0;
  }
  .md :global(ul),
  .md :global(ol) {
    margin: 0 0 10px;
    padding-left: 22px;
  }
  .md :global(li) {
    margin: 3px 0;
  }
  .md :global(h4) {
    margin: 14px 0 6px;
    font-size: 15px;
    font-weight: 700;
  }
  .md :global(code) {
    font-family: ui-monospace, "Cascadia Mono", Consolas, monospace;
    font-size: 13px;
    padding: 1px 6px;
    border-radius: 6px;
    background: var(--md-sys-color-surface-container-high);
  }
  .note {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    align-self: flex-start;
    padding: 4px 6px 4px 12px;
    border-radius: 999px;
    font-size: 13px;
    background: var(--md-sys-color-secondary-container);
    color: var(--md-sys-color-on-secondary-container);
    --m3e-icon-size: 16px;
  }
  .note.removed {
    background: var(--md-sys-color-surface-container-high);
    color: var(--md-sys-color-on-surface-variant);
    padding-right: 12px;
  }
  .typing {
    display: inline-flex;
    gap: 5px;
    padding: 8px 0;
  }
  .typing span {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--md-sys-color-primary);
    animation: bounce 1.2s ease-in-out infinite;
  }
  .typing span:nth-child(2) {
    animation-delay: 0.15s;
  }
  .typing span:nth-child(3) {
    animation-delay: 0.3s;
  }
  @keyframes bounce {
    0%,
    80%,
    100% {
      opacity: 0.3;
      translate: 0 0;
    }
    40% {
      opacity: 1;
      translate: 0 -4px;
    }
  }
  .error {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 10px 10px 10px 16px;
    border-radius: 18px;
    font-size: 14px;
    line-height: 1.45;
    background: color-mix(in srgb, var(--md-sys-color-error) 14%, var(--md-sys-color-surface-container));
    border: 1px solid color-mix(in srgb, var(--md-sys-color-error) 35%, transparent);
    --m3e-icon-size: 20px;
  }
  .error > m3e-icon {
    color: var(--md-sys-color-error);
    flex: none;
  }
  .error > span {
    flex: 1;
  }
  .stopped {
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }

  /* Reimagined */
  :global(html[data-ui="reimagined"]) .msg {
    font-family: var(--rx-font);
  }
  :global(html[data-ui="reimagined"]) .md {
    color: rgb(244 244 246 / 88%);
  }
  :global(html[data-ui="reimagined"]) .md :global(strong) {
    color: #fff;
  }
  :global(html[data-ui="reimagined"]) .md :global(h4) {
    font-weight: 640;
    letter-spacing: -0.02em;
  }
  :global(html[data-ui="reimagined"]) .md :global(code) {
    font-family: var(--rx-mono);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  :global(html[data-ui="reimagined"]) .md :global(a) {
    color: var(--rx-accent-2);
    text-underline-offset: 3px;
  }
  :global(html[data-ui="reimagined"]) .note {
    color: var(--rx-accent-2);
    background: var(--rx-accent-soft);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 30%, transparent) inset;
  }
  :global(html[data-ui="reimagined"]) .typing span {
    background: var(--rx-accent-2);
    box-shadow: 0 0 8px var(--rx-accent-glow);
  }
  :global(html[data-ui="reimagined"]) .error {
    border-radius: 16px;
    background: rgb(255 90 106 / 10%);
    border-color: rgb(255 90 106 / 30%);
  }
  :global(html[data-ui="reimagined"]) .stopped {
    font-family: var(--rx-mono);
    font-size: 12px;
    color: var(--rx-faint);
  }
</style>
