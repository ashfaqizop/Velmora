<script lang="ts">
  // Reimagined Ani. Same chat as pages/Ani.svelte: the orb and a big title
  // to start, starter prompts as spotlight cards, the reply thread, and a
  // glass composer with a beam running round it while Ani works.
  import { tick } from "svelte";
  import { fade, fly } from "svelte/transition";
  import { cubicOut } from "svelte/easing";
  import AniKey from "../../components/AniKey.svelte";
  import AniMessage from "../../components/ani/AniMessage.svelte";
  import { chats } from "../../lib/ani/chat.svelte";
  import { personalize } from "../../lib/ani/personalize.svelte";
  import { ani, library } from "../../lib/state.svelte";
  import Orb from "./Orb.svelte";
  import SplitText from "../kit/SplitText.svelte";
  import BlurFade from "../kit/BlurFade.svelte";
  import MagicCard from "../kit/MagicCard.svelte";
  import BorderBeam from "../kit/BorderBeam.svelte";
  import Ripple from "../kit/Ripple.svelte";
  import IconButton from "../kit/IconButton.svelte";
  import Button from "../kit/Button.svelte";
  import GradientText from "../kit/GradientText.svelte";

  ani.loadKey().catch((e) => console.warn("ani key status", e));

  let draft = $state("");
  $effect(() => {
    if (ani.prefill) {
      draft = ani.prefill;
      ani.prefill = null;
    }
  });
  let collapsed = $state(localStorage.getItem("velmora.ani.listCollapsed") === "1");
  function toggleList() {
    collapsed = !collapsed;
    localStorage.setItem("velmora.ani.listCollapsed", collapsed ? "1" : "0");
  }
  let thread: HTMLElement;
  let focused = $state(false);

  const chat = $derived(chats.current);
  const ready = $derived(!!ani.key?.set);

  const STARTER_ICONS = ["movie_filter", "sentiment_very_satisfied", "calendar_month", "help", "download"];
  const suggestions = $derived.by(() => {
    const out: [string, string][] = [];
    const watched = personalize.recentTitles(["finish", "stream"], 1)[0] ?? library.history[0]?.title;
    if (watched) out.push([`More like ${watched.name}`, "movie_filter"]);
    out.push(["Something short and funny for tonight", "sentiment_very_satisfied"]);
    out.push(["What anime is airing this week?", "calendar_month"]);
    const cont = library.continueWatching[0];
    if (cont) out.push([`Is ${cont.title.name} worth finishing?`, "help"]);
    else out.push(["Underrated sci-fi from the last ten years", "rocket_launch"]);
    out.push(["Best 1080p download of a movie I've been meaning to see", STARTER_ICONS[4]]);
    return out.slice(0, 4);
  });

  async function send(text = draft) {
    if (!text.trim() || chats.busy || !ready) return;
    draft = "";
    const sending = chats.send(text);
    await tick();
    scrollDown(true);
    await sending;
  }
  function onKey(e: KeyboardEvent) {
    if (e.key === "Enter" && !e.shiftKey && !e.isComposing) {
      e.preventDefault();
      send();
    }
  }
  function scrollDown(force = false) {
    const scroller = thread?.closest("main");
    if (!scroller) return;
    const near = scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight < 160;
    if (force || near) scroller.scrollTo({ top: scroller.scrollHeight, behavior: force ? "smooth" : "auto" });
  }
  $effect(() => {
    void JSON.stringify(chats.current?.turns.at(-1));
    tick().then(() => scrollDown());
  });
  function openChat(id: string) {
    chats.open(id);
    tick().then(() => scrollDown(true));
  }
  function when(at: number) {
    const d = Math.floor((Date.now() - at) / 86_400_000);
    if (d < 1) return "Today";
    if (d < 2) return "Yesterday";
    if (d < 7) return `${d} days ago`;
    return new Date(at).toLocaleDateString(undefined, { day: "numeric", month: "short" });
  }
</script>

<div class="rx-ani" class:wide={collapsed}>
  <aside class="history" class:collapsed>
    <div class="tools">
      <IconButton icon={collapsed ? "left_panel_open" : "left_panel_close"} label={collapsed ? "Show chats" : "Hide chats"} onclick={toggleList} />
      {#if collapsed}
        <IconButton icon="edit_square" label="New chat" variant="glass" disabled={!chat && !chats.busy} onclick={() => chats.newChat()} />
      {:else}
        <Button variant="glass" size="sm" icon="edit_square" disabled={!chat && !chats.busy} onclick={() => chats.newChat()}>New chat</Button>
      {/if}
    </div>
    {#if !collapsed && chats.list.length}
      <span class="label" transition:fade={{ duration: 150 }}>Recent</span>
      <div class="list" transition:fade={{ duration: 150 }}>
        {#each chats.list as c (c.id)}
          <div class="item" class:current={chat?.id === c.id} role="button" tabindex="0" onclick={() => openChat(c.id)} onkeydown={(e) => e.key === "Enter" && openChat(c.id)}>
            <span class="it">
              <span class="name">{c.title}</span>
              <span class="when">{when(c.updated)}</span>
            </span>
            <button
              class="del"
              aria-label="Delete chat"
              onclick={(e) => {
                e.stopPropagation();
                chats.remove(c.id);
              }}><span class="rx-icon">delete</span></button
            >
          </div>
        {/each}
      </div>
    {/if}
  </aside>

  <section class="chat" bind:this={thread}>
    {#if !chat?.turns.length}
      <header class="intro">
        <div class="orb-wrap">
          <span class="rings"><Ripple rings={5} base={110} step={56} /></span>
          <BlurFade delay={40}><Orb size={84} /></BlurFade>
        </div>
        <h1><SplitText text="Ask Ani" start={160} delay={45} /></h1>
        <BlurFade delay={520}>
          <p>Recommendations from <GradientText>what you watch</GradientText>, answers about any title, and links found by UniverseAPI.</p>
        </BlurFade>
      </header>

      {#if ani.key && !ready}
        <BlurFade delay={640}>
          <MagicCard class="setup">
            <div class="setup-body">
              <h2>Add your Gemini key</h2>
              <p>Ani runs on Google's Gemini with a key you bring. Getting one is free and takes a minute.</p>
              <AniKey />
            </div>
          </MagicCard>
        </BlurFade>
      {:else if ready}
        <div class="starters">
          {#each suggestions as [s, icon], i (s)}
            <BlurFade delay={620 + i * 90}>
              <MagicCard as="button" interactive class="starter" onclick={() => send(s)}>
                <span class="st-in">
                  <span class="st-icon"><span class="rx-icon">{icon}</span></span>
                  <span class="st-text">{s}</span>
                  <span class="rx-icon st-go">arrow_outward</span>
                </span>
              </MagicCard>
            </BlurFade>
          {/each}
        </div>
      {/if}
    {:else}
      <div class="thread">
        {#each chat.turns as t, i (t.id)}
          {#if t.role === "user"}
            <div class="you" in:fly={{ y: 8, duration: 260, easing: cubicOut }}>{t.text}</div>
          {:else}
            <AniMessage turn={t} last={i === chat.turns.length - 1} />
          {/if}
        {/each}
      </div>
    {/if}

    <div class="composer">
      <div class="box" class:disabled={!ready} class:focused class:busy={chats.busy}>
        {#if chats.busy || focused}<BorderBeam size={160} duration={chats.busy ? 3 : 7} />{/if}
        <textarea
          bind:value={draft}
          rows="1"
          placeholder={ready ? "Ask Ani about movies, series or anime" : "Add a Gemini key to talk to Ani"}
          disabled={!ready}
          onkeydown={onKey}
          onfocus={() => (focused = true)}
          onblur={() => (focused = false)}
          aria-label="Message Ani"
        ></textarea>
        {#if chats.busy}
          <IconButton icon="stop" label="Stop" variant="accent" filled size={42} onclick={() => chats.stop()} />
        {:else}
          <IconButton icon="arrow_upward" label="Send" variant="accent" size={42} disabled={!draft.trim() || !ready} onclick={() => send()} />
        {/if}
      </div>
      <span class="fine">Ani runs on Gemini with your key and can get things wrong. Links are found by UniverseAPI.</span>
    </div>
  </section>
</div>

<style>
  .rx-ani {
    display: grid;
    grid-template-columns: 250px minmax(0, 1fr);
    gap: 28px;
    min-height: calc(100vh - var(--app-titlebar-height) - 60px);
    font-family: var(--rx-font);
    transition: grid-template-columns 360ms var(--rx-ease);
  }
  .rx-ani.wide {
    grid-template-columns: 52px minmax(0, 1fr);
  }
  .history {
    position: sticky;
    top: 0;
    align-self: start;
    display: flex;
    flex-direction: column;
    gap: 8px;
    max-height: calc(100vh - var(--app-titlebar-height) - 60px);
    overflow-y: auto;
    scrollbar-width: none;
    padding: 10px;
    border-radius: var(--rx-r-lg);
    background: linear-gradient(180deg, rgb(255 255 255 / 4%), rgb(255 255 255 / 1.5%));
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .history.collapsed {
    padding: 6px;
  }
  .tools {
    display: flex;
    align-items: center;
    gap: 6px;
  }
  .collapsed .tools {
    flex-direction: column;
  }
  .label {
    margin: 12px 0 2px 8px;
    font: 500 10.5px/1 var(--rx-mono);
    letter-spacing: 0.1em;
    text-transform: uppercase;
    color: var(--rx-faint);
  }
  .list {
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .item {
    position: relative;
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 9px 6px 9px 12px;
    border-radius: 12px;
    cursor: pointer;
    outline: none;
    transition: background 180ms ease;
  }
  .item:hover,
  .item:focus-visible {
    background: var(--rx-fill-2);
  }
  .item.current {
    background: linear-gradient(90deg, var(--rx-accent-soft), transparent);
    box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 30%, transparent) inset;
  }
  .item.current::before {
    content: "";
    position: absolute;
    left: 0;
    top: 10px;
    bottom: 10px;
    width: 2px;
    border-radius: 2px;
    background: var(--rx-accent-2);
    box-shadow: 0 0 8px var(--rx-accent-glow);
  }
  .it {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 3px;
  }
  .name {
    font-size: 13.5px;
    font-weight: 540;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .when {
    font: 500 10.5px/1 var(--rx-mono);
    color: var(--rx-faint);
  }
  .del {
    all: unset;
    display: grid;
    place-items: center;
    width: 28px;
    height: 28px;
    border-radius: 8px;
    cursor: pointer;
    color: var(--rx-faint);
    opacity: 0;
    transition: opacity 150ms ease;
    --rx-icon-size: 17px;
  }
  .item:hover .del {
    opacity: 1;
  }
  .del:hover {
    color: var(--rx-danger);
    background: var(--rx-fill-3);
  }
  .chat {
    display: flex;
    flex-direction: column;
    gap: 30px;
    max-width: 840px;
    width: 100%;
    margin: 0 auto;
    min-height: 100%;
  }
  .intro {
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    gap: 12px;
    margin-top: 7vh;
  }
  .orb-wrap {
    position: relative;
    display: grid;
    place-items: center;
    width: 84px;
    height: 84px;
    margin-bottom: 8px;
  }
  .rings :global(.ripple) {
    inset: auto;
    left: 50%;
    top: 50%;
    width: 520px;
    height: 520px;
    translate: -50% -50%;
    mask-image: radial-gradient(closest-side, #000 40%, transparent);
  }
  .rings {
    position: absolute;
    left: 50%;
    top: 50%;
    z-index: -1;
  }
  h1 {
    margin: 10px 0 0;
    font-size: clamp(56px, 6vw, 88px);
    font-weight: 700;
    letter-spacing: -0.06em;
    line-height: 0.95;
    color: #fff;
  }
  .intro p {
    max-width: 520px;
    margin: 8px 0 0;
    font-size: 15.5px;
    line-height: 1.6;
    color: var(--rx-muted);
  }
  .chat :global(.setup) {
    width: 100%;
  }
  .setup-body {
    display: flex;
    flex-direction: column;
    gap: 12px;
    padding: 24px;
  }
  .setup-body h2 {
    margin: 0;
    font: 640 20px/1.2 var(--rx-font);
    letter-spacing: -0.03em;
  }
  .setup-body p {
    margin: 0;
    color: var(--rx-muted);
    line-height: 1.55;
  }
  .starters {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
  }
  .starters :global(.starter) {
    width: 100%;
    height: 100%;
  }
  .st-in {
    display: flex;
    align-items: center;
    gap: 14px;
    padding: 16px;
    text-align: left;
  }
  .st-icon {
    flex: none;
    display: grid;
    place-items: center;
    width: 38px;
    height: 38px;
    border-radius: 12px;
    color: var(--rx-accent-2);
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    --rx-icon-size: 20px;
  }
  .st-text {
    flex: 1;
    font-size: 14px;
    font-weight: 520;
    line-height: 1.4;
    color: var(--rx-ink);
  }
  .st-go {
    color: var(--rx-faint);
    --rx-icon-size: 18px;
    transition:
      translate 300ms var(--rx-ease),
      color 200ms ease;
  }
  .starters :global(.starter:hover .st-go) {
    translate: 2px -2px;
    color: var(--rx-accent-2);
  }
  .thread {
    display: flex;
    flex-direction: column;
    gap: 28px;
    padding-top: 8px;
  }
  .you {
    align-self: flex-end;
    max-width: 75%;
    padding: 11px 17px;
    border-radius: 22px 22px 6px 22px;
    font-size: 15px;
    line-height: 1.5;
    color: #fff;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    background: linear-gradient(140deg, var(--rx-accent), color-mix(in oklab, var(--rx-accent-2) 70%, var(--rx-accent)));
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 18%) inset,
      0 14px 30px -14px var(--rx-accent-glow);
  }
  .composer {
    position: sticky;
    bottom: 0;
    margin-top: auto;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    padding: 18px 0 14px;
    background: linear-gradient(transparent, rgb(4 4 6 / 92%) 35%);
  }
  .box {
    position: relative;
    width: 100%;
    box-sizing: border-box;
    display: flex;
    align-items: flex-end;
    gap: 8px;
    padding: 9px 9px 9px 22px;
    border-radius: 26px;
    background: linear-gradient(180deg, rgb(28 28 38 / 75%), rgb(14 14 20 / 85%));
    box-shadow:
      0 0 0 1px var(--rx-line-2) inset,
      0 24px 50px -24px rgb(0 0 0 / 95%);
    backdrop-filter: blur(24px) saturate(160%);
    transition: box-shadow 260ms ease;
  }
  .box.focused {
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 45%, transparent) inset,
      0 0 0 5px var(--rx-accent-soft),
      0 24px 50px -24px rgb(0 0 0 / 95%);
  }
  .box.disabled {
    opacity: 0.6;
  }
  .box :global(.beam) {
    border-radius: 26px;
  }
  textarea {
    flex: 1;
    min-height: 24px;
    max-height: 180px;
    field-sizing: content;
    resize: none;
    border: none;
    outline: none;
    background: none;
    color: var(--rx-ink);
    font: 400 15px/1.5 var(--rx-font);
    padding: 9px 0;
  }
  textarea::placeholder {
    color: var(--rx-faint);
  }
  .fine {
    font: 500 11px/1.4 var(--rx-mono);
    color: var(--rx-faint);
    text-align: center;
  }
  @media (max-width: 1100px) {
    .rx-ani {
      grid-template-columns: minmax(0, 1fr);
    }
    .history {
      display: none;
    }
  }
</style>
