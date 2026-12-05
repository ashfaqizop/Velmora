<script lang="ts">
  import InterfacePicker from "../components/InterfacePicker.svelte";
  import { indicator } from "../lib/indicator";
  import { finder } from "../lib/finder.svelte";
  import { motion, type MotionPref } from "../lib/motion.svelte";
  import { onDestroy, onMount } from "svelte";
  import { listen } from "@tauri-apps/api/event";
  import { M3eSnackbar } from "@m3e/web/snackbar";
  import PoweredBy from "../components/PoweredBy.svelte";
  import Btn from "../components/Btn.svelte";
  import Toggle from "../components/Toggle.svelte";
  import Choice from "../components/Choice.svelte";
  import Pick from "../components/Pick.svelte";
  import { ui } from "../lib/ui.svelte";
  import RxHeading from "../reimagined/content/Heading.svelte";
  import DotMatrix from "../reimagined/kit/DotMatrix.svelte";
  import { pointer } from "../reimagined/kit/actions";
  import ProviderLogo from "../components/ProviderLogo.svelte";
  import DownloadFolder from "../components/DownloadFolder.svelte";
  import AniKey from "../components/AniKey.svelte";
  import MaxLicense from "../components/MaxLicense.svelte";
  import AccountCard from "../components/AccountCard.svelte";
  import PrivacyCard from "../components/PrivacyCard.svelte";
  import MusicSettings from "../components/music/MusicSettings.svelte";
  import MusicStorage from "../components/music/MusicStorage.svelte";
  import MusicOutput from "../components/music/MusicOutput.svelte";
  import PlayerEngine from "../components/PlayerEngine.svelte";
  import EqEditor from "../components/music/EqEditor.svelte";
  import { musicExports, type DownloadFormat } from "../lib/music/exports.svelte";
  import { musicPlayer } from "../lib/music/player.svelte";
  import { tick } from "svelte";
  import { SETTINGS_GROUPS, SETTINGS_PAGES, findSettings, isSettingsPage, type SettingsPage } from "../lib/settings-pages";
  import PersonalizeDialog from "../components/PersonalizeDialog.svelte";
  import { personalize } from "../lib/ani/personalize.svelte";
  import * as api from "../lib/api";
  import { LANGUAGES, PROVIDER_GROUPS, providerLabel } from "../lib/options";
  import { ani, ANI_CHAT_MODEL, ANI_TOOL_MODEL, nav, settings } from "../lib/state.svelte";
  import { slider } from "../lib/slider";
  import { sound, type SoundOption } from "../lib/audio.svelte";
  import type { AniModel, AppInfo, MediaKind, Preferences, ProviderId } from "../lib/types";

  // ── Pages and search ──
  const PAGE_KEY = "velmora.settings.page";
  function lastPage(): SettingsPage {
    try {
      const v = localStorage.getItem(PAGE_KEY);
      return isSettingsPage(v) ? v : "playback";
    } catch {
      return "playback";
    }
  }
  let page = $state<SettingsPage>(lastPage());
  let find = $state("");
  let findInput: HTMLInputElement;
  const searching = $derived(find.trim().length > 0);
  const results = $derived(findSettings(find));
  const pageLabel = (id: SettingsPage) => SETTINGS_PAGES.find((x) => x.id === id)?.label ?? "";

  // A link straight to a page (nav.go({ name: "settings", page: "music" })).
  $effect(() => {
    const r = nav.route;
    if (r.name === "settings" && r.page && isSettingsPage(r.page)) open(r.page, r.setting);
  });

  /** Show a page, and with `setting`, scroll to that row and flash it. */
  async function open(to: SettingsPage, setting?: string) {
    find = "";
    page = to;
    try {
      localStorage.setItem(PAGE_KEY, to);
    } catch {
      // Not remembered.
    }
    await tick();
    if (!setting) {
      document.querySelector(".settings-content")?.scrollIntoView({ block: "start" });
      return;
    }
    // The page's settings may still be loading; give them a moment.
    for (let i = 0; i < 20; i++) {
      const el = document.querySelector<HTMLElement>(`[data-setting="${setting}"]`);
      if (el) {
        el.scrollIntoView({ block: "center", behavior: "smooth" });
        el.classList.remove("flash");
        void el.offsetWidth;
        el.classList.add("flash");
        setTimeout(() => el.classList.remove("flash"), 1800);
        return;
      }
      await new Promise((r) => setTimeout(r, 100));
    }
  }

  let info = $state<AppInfo | null>(null);
  const p = $derived(settings.prefs);

  let sync = $state<api.SyncStatus | null>(null);
  const unlisten: (() => void)[] = [];

  const refreshSync = () => api.syncStatus().then((s) => (sync = s));

  onMount(() => {
    // Ctrl+F finds a setting while Settings is open.
    const onKey = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "f") {
        e.preventDefault();
        findInput?.focus();
      }
    };
    window.addEventListener("keydown", onKey);
    unlisten.push(() => window.removeEventListener("keydown", onKey));
    settings.load();
    api.appInfo().then((i) => (info = i));
    refreshSync();
    ani.loadKey().catch((e) => console.warn("ani key status", e));
    listen("sync-changed", refreshSync).then((u) => unlisten.push(u));
    listen<string>("sync-error", (e) => M3eSnackbar.open(e.payload, true)).then((u) => unlisten.push(u));
  });

  onDestroy(() => unlisten.forEach((u) => u()));

  // Models the saved key can use; fetched again whenever the key changes.
  let models = $state<AniModel[]>([]);
  let personalizeDialog: ReturnType<typeof PersonalizeDialog>;
  const learned = $derived.by(() => {
    const c = personalize.counts;
    const titles = c.view + c.stream + c.finish + c.download;
    const parts = [`${titles} title${titles === 1 ? "" : "s"}`, `${c.search} search${c.search === 1 ? "" : "es"}`];
    if (personalize.notes.length) parts.push(`${personalize.notes.length} note${personalize.notes.length === 1 ? "" : "s"}`);
    return parts.join(", ");
  });
  $effect(() => {
    if (!ani.key?.set) {
      models = [];
      return;
    }
    api
      .aniModels()
      .then((m) => (models = m))
      .catch((e) => console.warn("ani models", e));
  });

  /** The picker's choices, always including the current pick and the default. */
  function modelChoices(current: string, fallback: string): AniModel[] {
    const list = models.length ? [...models] : [];
    for (const id of [fallback, current]) {
      if (!list.some((m) => m.id === id)) list.unshift({ id, displayName: id });
    }
    return list;
  }

  const ACCENTS: [string, string][] = [
    ["#3271FE", "Velmora blue"],
    ["#6015EA", "Violet"],
    ["#FF5A5A", "Coral"],
    ["#0B7FD9", "Ocean"],
    ["#00A67E", "Jade"],
    ["#E8A317", "Amber"],
    ["#D6336C", "Rose"],
    ["#7B6CFF", "Iris"],
    ["#4E5D6C", "Slate"],
  ];
  const MOTION_PREFS: [MotionPref, string][] = [
    ["system", "System"],
    ["full", "Full"],
    ["reduced", "Reduced"],
    ["off", "Off"],
  ];
  const isAccent = (c: string) => settings.accent.toLowerCase() === c.toLowerCase();

  const set = (patch: Partial<Preferences>) => settings.update(patch);

  const SOUND: [SoundOption, string, string][] = [
    ["dialogue", "Dialogue boost", "Makes voices clearer over music and effects. Works best on 5.1 and 7.1 audio."],
    ["night", "Night mode", "Quiets explosions and lifts whispers, so you don't keep reaching for the volume."],
    ["normalize", "Even out volume", "Keeps the level steady between scenes and between sources."],
    ["boost", "Volume up to 200%", "For quiet videos and laptop speakers. Above 100% can distort."],
  ];

  /** Put the chosen language first and keep the rest as fallbacks. */
  function preferLanguage(list: string[], lang: string) {
    return [lang, ...list.filter((l) => l !== lang)];
  }

  function move(kind: MediaKind, id: ProviderId, delta: number) {
    if (!p) return;
    const order = [...(p.provider_order[kind] ?? [])];
    const i = order.indexOf(id);
    const j = i + delta;
    if (i < 0 || j < 0 || j >= order.length) return;
    [order[i], order[j]] = [order[j], order[i]];
    set({ provider_order: { ...p.provider_order, [kind]: order } });
  }

  function toggleProvider(id: ProviderId, on: boolean) {
    if (!p) return;
    const disabled = p.disabled_providers.filter((x) => x !== id);
    set({ disabled_providers: on ? disabled : [...disabled, id] });
  }
</script>

{#snippet findBox()}
    <label class="find">
      <m3e-icon name="search"></m3e-icon>
      <input
        bind:this={findInput}
        bind:value={find}
        placeholder="Find a setting"
        aria-label="Find a setting"
        onkeydown={(e) => {
          if (e.key === "Escape") find = "";
          else if (e.key === "Enter" && results[0]) open(results[0].page, results[0].id);
        }}
      />
      {#if find}
        <button class="find-x" aria-label="Clear search" onclick={() => (find = "")}><m3e-icon name="close"></m3e-icon></button>
      {:else if ui.reimagined}
        <kbd>Ctrl F</kbd>
      {/if}
    </label>
{/snippet}

{#snippet h2(text: string)}
  {#if ui.reimagined}
    {@const info = SETTINGS_PAGES.find((x) => x.id === page)}
    <div class="rx-h2">
      <span class="rx-h2-icon"><span class="rx-icon">{searching ? "search" : (info?.icon ?? "tune")}</span></span>
      <h2>{text}</h2>
      {#if !searching && info}
        <span class="rx-h2-n">{String(SETTINGS_PAGES.indexOf(info) + 1).padStart(2, "0")} / {String(SETTINGS_PAGES.length).padStart(2, "0")}</span>
      {/if}
    </div>
  {:else}
    <m3e-heading variant="title" size="large" level={2}>{text}</m3e-heading>
  {/if}
{/snippet}

<div class="page" class:rx={ui.reimagined}>
  {#if ui.reimagined}
    <RxHeading title="Settings" kicker="Velmora" icon="tune" aside={findBox} />
  {:else}
    <header class="head">
      <m3e-heading variant="headline" size="large" level={1}>Settings</m3e-heading>
      {@render findBox()}
    </header>
  {/if}

  <div class="layout">
    <nav class="rail" class:rx={ui.reimagined} aria-label="Settings pages" use:indicator={{ selector: ".rail-item.on", radius: "22px" }}>
      {#each SETTINGS_GROUPS as g (g.label)}
        <div class="rail-group">{g.label}</div>
        {#each g.pages as pg (pg.id)}
          <button class="rail-item" class:on={page === pg.id && !searching} aria-current={page === pg.id ? "page" : undefined} onclick={() => open(pg.id)}>
            {#if ui.reimagined}
              <span class="rx-tile"><span class="rx-icon">{pg.icon}</span></span>{pg.label}
            {:else}
              <m3e-icon name={pg.icon} filled={page === pg.id && !searching}></m3e-icon>{pg.label}
            {/if}
          </button>
        {/each}
      {/each}
    </nav>

    <div class="settings-content">
  {#if searching}
    <section>
      {@render h2("Results")}
      {#if results.length}
        <m3e-card use:pointer variant="filled">
          <div slot="content" class="rows">
            {#each results as r, i (r.id)}
              {#if i}<m3e-divider></m3e-divider>{/if}
              <button class="row result" onclick={() => open(r.page, r.id)}>
                <div class="text">
                  <strong>{r.label}</strong>
                  <span>{pageLabel(r.page)} · {r.hint}</span>
                </div>
                <m3e-icon name="arrow_forward"></m3e-icon>
              </button>
            {/each}
          </div>
        </m3e-card>
      {:else}
        <p class="none">No setting matches "{find.trim()}".</p>
      {/if}
    </section>
  {:else if !p}
    {#if ui.reimagined}
      <div class="rx-wait"><DotMatrix pattern="spiral" size={44} /></div>
    {:else}
      <m3e-skeleton animation="wave" shape="rounded" class="ghost"></m3e-skeleton>
    {/if}
  {:else}
    {#if page === "playback"}
    <section>
      {@render h2("Playback")}
      <m3e-card use:pointer variant="filled">
        <div slot="content"><PlayerEngine /></div>
      </m3e-card>
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <div class="row" data-setting="quality">
            <div class="text"><strong>Preferred quality</strong><span>Velmora picks the closest match first.</span></div>
            <Choice
              label="Preferred quality"
              options={[[720, "720p"], [1080, "1080p"], [2160, "4K"]]}
              value={p.preferred_resolution}
              onchange={(r) => set({ preferred_resolution: r, max_auto_resolution: r === 2160 ? 2160 : p.max_auto_resolution })}
            />
          </div>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="auto4k">
            <div class="text"><strong>Pick 4K automatically</strong><span>Off keeps 4K for when you choose it yourself; it uses a lot of data.</span></div>
            <Toggle checked={p.max_auto_resolution >= 2160} onchange={(v) => set({ max_auto_resolution: v ? 2160 : 1080 })} />
          </label>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="codec">
            <div class="text"><strong>Video codec</strong><span>HEVC and AV1 are smaller but need a newer GPU to decode smoothly.</span></div>
            <Choice
              label="Video codec"
              options={[["h264", "H.264"], ["h265", "HEVC"], ["av1", "AV1"]] as [Preferences["preferred_codec"], string][]}
              value={p.preferred_codec}
              onchange={(c) => set({ preferred_codec: c })}
            />
          </div>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="audio-lang">
            <div class="text"><strong>Audio language</strong></div>
            <Pick
              label="Audio language"
              options={LANGUAGES}
              value={p.audio_languages[0] ?? "en"}
              onchange={(v) => set({ audio_languages: preferLanguage(p.audio_languages, v) })}
            />
          </div>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="sub-lang">
            <div class="text"><strong>Subtitle language</strong></div>
            <Pick
              label="Subtitle language"
              options={LANGUAGES}
              value={p.subtitle_languages[0] ?? "en"}
              onchange={(v) => set({ subtitle_languages: preferLanguage(p.subtitle_languages, v) })}
            />
          </div>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="anime-audio">
            <div class="text"><strong>Anime audio</strong><span>Subtitled Japanese or an English dub when there is one.</span></div>
            <Choice
              label="Anime audio"
              options={[["sub", "Sub"], ["dub", "Dub"]]}
              value={settings.audioMode}
              onchange={(m) => settings.setAudioMode(m)}
            />
          </div>
        </div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "sound"}
    <section>
      {@render h2("Sound")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          {#each SOUND as [option, name, hint], i (option)}
            {#if i}<m3e-divider></m3e-divider>{/if}
            <label class="row" data-setting={option}>
              <div class="text"><strong>{name}</strong><span>{hint}</span></div>
              <Toggle checked={sound[option]} onchange={(v) => sound.set(option, v)} />
            </label>
          {/each}
        </div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "sources"}
    <section>
      {@render h2("Sources")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <label class="row" data-setting="sources-ahead">
            <div class="text">
              <strong>Find sources while I browse</strong>
              <span>
                A title's page looks up where it plays while you read it, so Play starts at once and the page shows each site
                as it answers. Uses a little data in the background; links are remembered until they expire.
              </span>
            </div>
            <Toggle checked={finder.ahead} onchange={(v) => finder.setAhead(v)} />
          </label>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="torrents">
            <div class="text"><strong>Torrents</strong><span>Adds YTS, EZTV and Nyaa. Your IP is visible to peers, so a VPN is a good idea.</span></div>
            <Toggle checked={p.include_torrents} onchange={(v) => set({ include_torrents: v })} />
          </label>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="french">
            <div class="text"><strong>French sources</strong><span>VF and VOSTFR releases, labelled as such.</span></div>
            <Toggle checked={p.include_french} onchange={(v) => set({ include_french: v })} />
          </label>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="verify">
            <div class="text"><strong>Check links first</strong><span>Drops dead links and ad pages before you see them. Slightly slower.</span></div>
            <Toggle checked={p.verify_sources} onchange={(v) => set({ verify_sources: v })} />
          </label>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="adult">
            <div class="text"><strong>Show 18+ titles</strong></div>
            <Toggle checked={p.show_adult} onchange={(v) => set({ show_adult: v })} />
          </label>
        </div>
      </m3e-card>

      <!-- Provider order per content type; closed by default to keep the page short. -->
      <m3e-accordion multi class="providers" data-setting="providers">
        {#each PROVIDER_GROUPS as group (group.kind)}
          {@const order = p.provider_order[group.kind] ?? []}
          {@const on = order.filter((id) => !p.disabled_providers.includes(id))}
          <m3e-expansion-panel>
            <div slot="header" class="group-head">
              <strong>{group.label} sources</strong>
              <span>
                {on.length ? `${providerLabel(on[0])} first` : "All off"} · {on.length} of {order.length} on
              </span>
            </div>
            <p class="group-hint">Tried from top to bottom. Turn one off to skip it.</p>
            <m3e-list>
              {#each order as id, i (id)}
                <m3e-list-item>
                  <span slot="leading" class="rank">{i + 1}</span>
                  <span class="pname"><ProviderLogo {id} size={26} />{providerLabel(id)}</span>
                  <div slot="trailing" class="provider-actions">
                    <m3e-icon-button size="small" aria-label="Move up" disabled={i === 0} onclick={() => move(group.kind, id, -1)}>
                      <m3e-icon name="arrow_upward"></m3e-icon>
                    </m3e-icon-button>
                    <m3e-icon-button
                      size="small"
                      aria-label="Move down"
                      disabled={i === order.length - 1}
                      onclick={() => move(group.kind, id, 1)}
                    >
                      <m3e-icon name="arrow_downward"></m3e-icon>
                    </m3e-icon-button>
                    <Toggle label="Use {providerLabel(id)}" checked={!p.disabled_providers.includes(id)} onchange={(v) => toggleProvider(id, v)} />
                  </div>
                </m3e-list-item>
              {/each}
            </m3e-list>
          </m3e-expansion-panel>
        {/each}
      </m3e-accordion>
    </section>
    {/if}

    {#if page === "downloads"}
    <section>
      {@render h2("Downloads")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <div class="row folder-row" data-setting="folder">
            <div class="text"><strong>Download folder</strong><span>Movies and episodes you download are saved here.</span></div>
            <DownloadFolder />
          </div>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="concurrent">
            <div class="text"><strong>Downloads at once</strong><span>{p.max_concurrent_downloads} at a time; the rest wait in line.</span></div>
            <m3e-slider class="slider" min="1" max="5" step="1" discrete labelled aria-label="Downloads at once" use:slider>
              <m3e-slider-thumb
                value={p.max_concurrent_downloads}
                onchange={(e: Event) => set({ max_concurrent_downloads: Number((e.currentTarget as HTMLElement & { value: number }).value) })}
              ></m3e-slider-thumb>
            </m3e-slider>
          </div>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="seeding">
            <div class="text"><strong>Keep seeding finished torrents</strong><span>Off stops uploading as soon as a download completes.</span></div>
            <Toggle checked={p.seed_after_download} onchange={(v) => set({ seed_after_download: v })} />
          </label>
        </div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "music"}
    <section>
      {@render h2("Music")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <label class="row" data-setting="autoplay">
            <div class="text">
              <strong>Autoplay</strong>
              <span>When an album, playlist or your queue ends, keep going with songs like the last few you played.</span>
            </div>
            <Toggle checked={musicPlayer.autoplay} onchange={(v) => musicPlayer.setAutoplay(v)} />
          </label>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="music-quality">
            <div class="text">
              <strong>Audio quality</strong>
              <span>Low saves data (about 64 kbps). High is the best YouTube has, usually Opus at about 160 kbps.</span>
            </div>
            <Choice
              label="Audio quality"
              options={[["low", "Low"], ["normal", "Normal"], ["high", "High"]]}
              value={musicPlayer.prefs.quality}
              onchange={(q) => musicPlayer.setPrefs({ quality: q })}
            />
          </div>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="precache">
            <div class="text">
              <strong>Save the next songs ahead</strong>
              <span>Keeps the next 3 songs on this PC so skipping starts at once. Old ones are cleared past the limit below.</span>
            </div>
            <Toggle checked={musicPlayer.prefs.precache} onchange={(v) => musicPlayer.setPrefs({ precache: v })} />
          </label>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="keep-played">
            <div class="text">
              <strong>Keep songs you play for offline</strong>
              <span>Every song you listen to stays on this PC with its cover and lyrics, in Downloads under Cached. Old ones are cleared past the limit below.</span>
            </div>
            <Toggle checked={musicPlayer.prefs.keepPlayed} onchange={(v) => musicPlayer.setPrefs({ keepPlayed: v })} />
          </label>
          {#if musicPlayer.prefs.precache || musicPlayer.prefs.keepPlayed}
            <m3e-divider></m3e-divider>
            <div class="row">
              <div class="text"><strong>Space for saved songs</strong><span>About 5 MB a song at High, so 2 GB is around 400 songs.</span></div>
              <Choice
                label="Space for saved songs"
                options={[500, 1000, 2000, 4000].map((mb) => [mb, mb >= 1000 ? `${mb / 1000} GB` : `${mb} MB`] as [number, string])}
                value={musicPlayer.prefs.cacheMb}
                onchange={(mb) => musicPlayer.setPrefs({ cacheMb: mb })}
              />
            </div>
          {/if}
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="speed">
            <div class="text">
              <strong>Speed</strong>
              <span>{musicPlayer.prefs.speed === 1 ? "Normal speed." : `${musicPlayer.prefs.speed}× for every song.`} Also in the full player.</span>
            </div>
            <m3e-slider class="slider" min="0.5" max="2" step="0.05" labelled aria-label="Speed" use:slider>
              <m3e-slider-thumb
                value={musicPlayer.prefs.speed}
                onchange={(e: Event) => musicPlayer.setPrefs({ speed: Number((e.currentTarget as HTMLElement & { value: number }).value) })}
              ></m3e-slider-thumb>
            </m3e-slider>
          </div>
          <m3e-divider></m3e-divider>
          <label class="row" data-setting="pitch">
            <div class="text">
              <strong>Keep pitch</strong>
              <span>Voices sound natural at any speed. Off makes faster songs higher, like a sped-up track.</span>
            </div>
            <Toggle checked={musicPlayer.prefs.keepPitch} onchange={(v) => musicPlayer.setPrefs({ keepPitch: v })} />
          </label>
        </div>
      </m3e-card>
      <m3e-heading variant="title" size="medium" level={3}>Sound</m3e-heading>
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <label class="row" data-setting="music-normalize">
            <div class="text">
              <strong>Volume normalization</strong>
              <span>
                Uses YouTube's own loudness figure for each song, so loud masters come down and quiet ones come up a little.
                The level changes between songs, never inside one.
              </span>
            </div>
            <Toggle checked={musicPlayer.prefs.normalize} onchange={(v) => musicPlayer.setPrefs({ normalize: v })} />
          </label>
          <m3e-divider></m3e-divider>
          <MusicOutput />
        </div>
      </m3e-card>
      <m3e-card use:pointer variant="filled" data-setting="eq">
        <div slot="content"><EqEditor /></div>
      </m3e-card>
      <m3e-heading variant="title" size="medium" level={3}>Downloads</m3e-heading>
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <div class="row" data-setting="music-format">
            <div class="text">
              <strong>Download as</strong>
              <span>
                {#if musicExports.format === "vault"}Velmora only: protected files that play in Velmora and nowhere else.
                {:else if musicExports.format === "mp3"}MP3 (V0, about 245 kbps): plays everywhere, from old car stereos to phones.
                {:else if musicExports.format === "opus"}Opus: YouTube's own audio, untouched. Smallest files, newer players.
                {:else}M4A (AAC): plays on phones, iTunes and most players, at 256 kbps.{/if}
                Title, artist, album, track number and the cover are in every file.
              </span>
            </div>
            <Choice
              label="Download format"
              options={[["m4a", "M4A"], ["mp3", "MP3"], ["opus", "Opus"], ["vault", "Velmora only"]] as [DownloadFormat, string][]}
              value={musicExports.format}
              onchange={(f) => musicExports.setFormat(f)}
            />
          </div>
        </div>
      </m3e-card>
      <m3e-heading variant="title" size="medium" level={3}>Account</m3e-heading>
      <m3e-card use:pointer variant="filled">
        <div slot="content"><MusicSettings /></div>
      </m3e-card>
    </section>
    {/if}
    {#if page === "music-storage"}
    <section>
      {@render h2("Storage and history")}
      <m3e-card use:pointer variant="filled">
        <div slot="content"><MusicStorage /></div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "ani"}
    <section>
      {@render h2("Ani")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <label class="row" data-setting="ani-use">
            <div class="text">
              <strong>Use Ani</strong>
              <span>Velmora's assistant, in the menu on the left. It runs on your own Gemini key.</span>
            </div>
            <Toggle checked={ani.enabled} onchange={(v) => ani.setEnabled(v)} />
          </label>
          {#if ani.enabled}
            <m3e-divider></m3e-divider>
            <div class="row key-row" data-setting="ani-key">
              <AniKey />
            </div>
            <m3e-divider></m3e-divider>
            <label class="row" data-setting="ani-learn">
              <div class="text">
                <strong>Learn from what I watch</strong>
                <span>Searches, titles you open, watch and download go into Personalize, so Ani's picks fit you.</span>
              </div>
              <Toggle checked={personalize.learning} onchange={(v) => personalize.setLearning(v)} />
            </label>
            <m3e-divider></m3e-divider>
            <div class="row" data-setting="ani-personalize">
              <div class="text"><strong>Personalize</strong><span>{learned}. Stays on this PC.</span></div>
              <Btn icon="person_heart" onclick={() => personalizeDialog.open()}>See what Ani knows</Btn>
            </div>
            {#if ani.key?.set}
              <m3e-divider></m3e-divider>
              <div class="row" data-setting="ani-models">
                <div class="text"><strong>Chat model</strong><span>Writes Ani's answers.</span></div>
                <Pick
                  label="Chat model"
                  options={modelChoices(ani.chatModel, ANI_CHAT_MODEL).map((m) => [m.id, m.displayName] as [string, string])}
                  value={ani.chatModel}
                  onchange={(v) => ani.setChatModel(v)}
                />
              </div>
              <m3e-divider></m3e-divider>
              <div class="row">
                <div class="text"><strong>Research model</strong><span>Looks things up before Ani answers. A small, fast model works best.</span></div>
                <Pick
                  label="Research model"
                  options={modelChoices(ani.toolModel, ANI_TOOL_MODEL).map((m) => [m.id, m.displayName] as [string, string])}
                  value={ani.toolModel}
                  onchange={(v) => ani.setToolModel(v)}
                />
              </div>
            {/if}
          {/if}
        </div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "account"}
    <section>
      {@render h2("Velmora account")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" data-setting="account-profile"><AccountCard /></div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "privacy"}
    <section>
      {@render h2("Privacy")}
      <m3e-card use:pointer variant="filled">
        <div slot="content"><PrivacyCard /></div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "accounts"}
    <section>
      {@render h2("Linked accounts")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <div class="row" data-setting="anilist">
            <div class="text">
              <strong>AniList</strong>
              <span>
                {#if !sync?.anilistAvailable}Not set up in this build.
                {:else if sync.anilistUser}Signed in as {sync.anilistUser}. Finished anime episodes update your list.
                {:else}Keep your anime progress in step with your AniList list.{/if}
              </span>
            </div>
            {#if sync?.anilistUser}
              <Btn variant="outlined" onclick={() => api.syncDisconnect("anilist")}>Disconnect</Btn>
            {:else}
              <Btn icon="login" disabled={!sync?.anilistAvailable} onclick={() => api.anilistLogin()}>Connect</Btn>
            {/if}
          </div>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="trakt">
            <div class="text">
              <strong>Trakt</strong>
              <span>
                {#if !sync?.traktAvailable}Not set up in this build.
                {:else if sync.traktUser}Signed in as {sync.traktUser}. Finished movies and episodes go to your history.
                {:else}Add what you finish to your Trakt history.{/if}
              </span>
            </div>
            {#if sync?.traktUser}
              <Btn variant="outlined" onclick={() => api.syncDisconnect("trakt")}>Disconnect</Btn>
            {:else}
              <Btn icon="login" disabled={!sync?.traktAvailable} onclick={() => api.traktLogin()}>Connect</Btn>
            {/if}
          </div>
        </div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "appearance"}
    <section>
      {@render h2("Appearance")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <div class="row interface" data-setting="interface">
            <div class="text"><strong>Interface</strong><span>How Velmora looks. Everything works the same in both.</span></div>
            <InterfacePicker />
          </div>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="accent">
            <div class="text"><strong>Accent colour</strong><span>The whole palette is generated from it.</span></div>
            <div class="swatches" role="radiogroup" aria-label="Accent colour">
              {#each ACCENTS as [color, name] (color)}
                <button
                  class="swatch"
                  role="radio"
                  aria-checked={isAccent(color)}
                  aria-label={name}
                  title={name}
                  onclick={() => settings.setAccent(color)}
                >
                  {#if ui.reimagined}
                    <!-- An orb of the colour; the chosen one glows inside a ring. -->
                    <span class="orb" style:--c={color}>
                      {#if isAccent(color)}<span class="rx-icon">check</span>{/if}
                    </span>
                  {:else}
                    <!-- Circle when idle; morphs to a cookie shape when chosen. -->
                    <span class="on-shape" style:--m3e-shape-container-color={color}>
                      <m3e-shape name={isAccent(color) ? "12-sided-cookie" : "circle"}></m3e-shape>
                      {#if isAccent(color)}<m3e-icon name="check"></m3e-icon>{/if}
                    </span>
                  {/if}
                </button>
              {/each}
            </div>
          </div>
          <m3e-divider></m3e-divider>
          <div class="row" data-setting="motion">
            <div class="text">
              <strong>Motion</strong>
              <span>
                {#if motion.pref === "system"}
                  Follows Windows' Animation effects{motion.level === "reduced" ? ", which are off, so pages fade without moving" : ""}.
                {:else if motion.pref === "full"}
                  Pages slide, artwork grows into the page it opens, and everything moves on springs.
                {:else if motion.pref === "reduced"}
                  Pages and panels fade; nothing slides, grows or bounces.
                {:else}
                  Nothing animates. Every change happens at once.
                {/if}
              </span>
            </div>
            <Choice label="Motion" options={MOTION_PREFS} value={motion.pref} onchange={(m) => motion.set(m)} />
          </div>
        </div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "license"}
    <section>
      {@render h2("License")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows" data-setting="license"><MaxLicense /></div>
      </m3e-card>
    </section>
    {/if}

    {#if page === "about"}
    <section>
      {@render h2("About")}
      <m3e-card use:pointer variant="filled">
        <div slot="content" class="rows">
          <div class="row" data-setting="version">
            <div class="text">
              <strong>Velmora {info?.version ?? ""}</strong>
              <span>Updates install by themselves when Velmora starts.</span>
            </div>
            <Btn icon="update" onclick={() => location.reload()}>Check now</Btn>
          </div>
          <m3e-divider></m3e-divider>
          <div class="row">
            <PoweredBy height={14} />
          </div>
        </div>
      </m3e-card>
    </section>
    {/if}
  {/if}
    </div>
  </div>
</div>

<PersonalizeDialog bind:this={personalizeDialog} />

<style>
  .page {
    display: flex;
    flex-direction: column;
    gap: 20px;
    padding-bottom: 40px;
    max-width: 1100px;
  }
  .head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
  }
  .find {
    display: flex;
    align-items: center;
    gap: 10px;
    width: min(360px, 50%);
    height: 48px;
    padding: 0 8px 0 16px;
    border-radius: 24px;
    background: var(--md-sys-color-surface-container-high);
    color: var(--md-sys-color-on-surface-variant);
    --m3e-icon-size: 22px;
  }
  .find:focus-within {
    outline: 2px solid var(--md-sys-color-primary);
  }
  .find input {
    all: unset;
    flex: 1;
    min-width: 0;
    font-size: 15px;
    color: var(--md-sys-color-on-surface);
  }
  .find input::placeholder {
    color: var(--md-sys-color-on-surface-variant);
  }
  .find-x {
    all: unset;
    cursor: pointer;
    display: grid;
    place-items: center;
    width: 32px;
    height: 32px;
    border-radius: 50%;
    --m3e-icon-size: 18px;
  }
  .find-x:hover {
    background: var(--md-sys-color-surface-container-highest);
  }
  .layout {
    display: grid;
    grid-template-columns: 220px minmax(0, 1fr);
    gap: 28px;
    align-items: start;
  }
  .rail {
    position: sticky;
    top: 12px;
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .rail-group {
    padding: 14px 16px 6px;
    font-size: 12px;
    font-weight: 700;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--md-sys-color-on-surface-variant);
  }
  .rail-group:first-child {
    padding-top: 0;
  }
  .rail-item {
    all: unset;
    cursor: pointer;
    display: flex;
    align-items: center;
    gap: 12px;
    height: 44px;
    padding: 0 16px;
    border-radius: 22px;
    font-size: 14.5px;
    font-weight: 600;
    color: var(--md-sys-color-on-surface-variant);
    --m3e-icon-size: 22px;
    transition: background 150ms;
  }
  .rail-item:hover {
    background: color-mix(in srgb, var(--md-sys-color-on-surface) 8%, transparent);
  }
  .rail-item:focus-visible {
    outline: 2px solid var(--md-sys-color-primary);
  }
  /* The selected background is the pill that slides between items (lib/indicator.ts). */
  .rail-item.on {
    background: transparent;
    color: var(--md-sys-color-on-secondary-container);
    transition: color var(--spring-default-effects);
  }
  .rail-item.on:hover {
    background: color-mix(in srgb, var(--md-sys-color-on-secondary-container) 8%, transparent);
  }
  .settings-content {
    display: flex;
    flex-direction: column;
    gap: 28px;
    min-width: 0;
    scroll-margin-top: 12px;
  }
  .result {
    all: unset;
    cursor: pointer;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
    padding: 14px 8px;
    border-radius: 12px;
  }
  .result:hover {
    background: var(--md-sys-color-surface-container-high);
  }
  .none {
    margin: 0;
    color: var(--md-sys-color-on-surface-variant);
  }
  /* A row found by search flashes once. */
  :global([data-setting].flash) {
    animation: flash 1.8s ease-out;
    border-radius: 12px;
  }
  @keyframes flash {
    0%,
    30% {
      background: color-mix(in srgb, var(--md-sys-color-primary) 22%, transparent);
    }
    100% {
      background: transparent;
    }
  }
  /* Narrow windows: the pages become a row of tabs along the top. */
  @media (max-width: 1180px) {
    .layout {
      grid-template-columns: minmax(0, 1fr);
      gap: 16px;
    }
    .rail {
      position: static;
      flex-direction: row;
      overflow-x: auto;
      scrollbar-width: none;
      gap: 6px;
    }
    .rail-group {
      display: none;
    }
    .rail-item {
      flex: none;
      height: 40px;
      background: var(--md-sys-color-surface-container);
    }
  }
  section {
    display: flex;
    flex-direction: column;
    gap: 12px;
  }
  .rows {
    display: flex;
    flex-direction: column;
  }
  .row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
    padding: 14px 4px;
  }
  .text {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
  }
  .folder-row .text {
    flex: none;
  }
  /* The path takes the rest of the row and ellipsises. */
  .folder-row > :global(.folder) {
    flex: 1;
    max-width: 560px;
  }
  .text strong {
    font-weight: 700;
  }
  .key-row {
    display: block;
  }
  .text span,
  .group-head span {
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .slider {
    width: 220px;
  }
  .providers {
    display: block;
    --m3e-expansion-panel-container-color: var(--md-sys-color-surface-container);
    --m3e-expansion-header-collapsed-height: 68px;
    --m3e-expansion-header-expanded-height: 68px;
  }
  .group-head {
    display: flex;
    flex-direction: column;
    gap: 2px;
  }
  .group-head strong {
    font-weight: 700;
  }
  .group-hint {
    margin: 0 0 4px;
    font-size: 13px;
    color: var(--md-sys-color-on-surface-variant);
  }
  .rank {
    display: grid;
    place-items: center;
    width: 28px;
    height: 28px;
    border-radius: 50%;
    font-size: 13px;
    font-weight: 700;
    background: var(--md-sys-color-secondary-container);
    color: var(--md-sys-color-on-secondary-container);
  }
  .pname {
    display: inline-flex;
    align-items: center;
    gap: 12px;
  }
  .provider-actions {
    display: flex;
    align-items: center;
    gap: 4px;
  }
  .provider-actions > :global(:last-child) {
    margin-left: 8px;
  }
  .row.interface {
    flex-direction: column;
    align-items: stretch;
    gap: 14px;
  }
  .swatches {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    justify-content: flex-end;
  }
  .swatch {
    all: unset;
    cursor: pointer;
    display: grid;
    border-radius: 50%;
    transition: transform var(--md-sys-motion-spring-fast-spatial, 350ms ease);
  }
  .swatch:hover {
    transform: scale(1.1);
  }
  .swatch:focus-visible {
    outline: 2px solid var(--md-sys-color-on-surface);
    outline-offset: 3px;
  }
  .swatch .on-shape {
    --m3e-shape-size: 40px;
    --m3e-shape-transition: var(--md-sys-motion-spring-default-spatial, 500ms ease);
    color: #fff;
    --m3e-icon-size: 22px;
  }
  .ghost {
    height: 320px;
  }
  /* ── Reimagined ── */
  .page.rx {
    gap: 26px;
    max-width: 1180px;
    font-family: var(--rx-font);
  }
  .rx .find {
    width: min(380px, 100%);
    height: 48px;
    padding: 0 10px 0 16px;
    border-radius: 16px;
    color: var(--rx-muted);
    background: var(--rx-glass);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 12px 30px -20px rgb(0 0 0 / 90%);
    backdrop-filter: var(--rx-blur);
    transition: box-shadow 200ms ease;
  }
  .rx .find:focus-within {
    outline: none;
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 60%, transparent) inset,
      0 0 0 4px var(--rx-accent-soft);
  }
  .rx .find input {
    font: 500 14.5px/1 var(--rx-font);
    color: var(--rx-ink);
  }
  .rx .find input::placeholder {
    color: var(--rx-faint);
  }
  .rx .find-x:hover {
    background: var(--rx-fill-2);
  }
  kbd {
    padding: 5px 8px;
    border-radius: 8px;
    font: 500 11px/1 var(--rx-mono);
    color: var(--rx-faint);
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
  }
  .rx .layout {
    grid-template-columns: 236px minmax(0, 1fr);
    gap: 30px;
  }

  /* The page rail: a glass panel, each page an icon tile, and the chosen
     one lit by a glass pill that slides between them. */
  .rail.rx {
    top: 16px;
    padding: 10px;
    border-radius: 22px;
    background: var(--rx-glass);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 24px 50px -30px rgb(0 0 0 / 90%);
    backdrop-filter: var(--rx-blur);
  }
  .rail.rx :global(.slide-indicator) {
    background: linear-gradient(90deg, var(--rx-accent-soft), rgb(255 255 255 / 5%)) !important;
    box-shadow:
      0 0 0 1px color-mix(in oklab, var(--rx-accent) 35%, transparent) inset,
      0 8px 24px -12px var(--rx-accent-glow);
  }
  .rail.rx .rail-group {
    padding: 16px 12px 6px;
    font: 500 10.5px/1 var(--rx-mono);
    letter-spacing: 0.14em;
    color: var(--rx-faint);
  }
  .rail.rx .rail-group:first-child {
    padding-top: 6px;
  }
  .rail.rx .rail-item {
    height: 42px;
    padding: 0 8px;
    gap: 11px;
    border-radius: 14px;
    font: 520 14px/1 var(--rx-font);
    color: var(--rx-muted);
    transition:
      background 160ms ease,
      color 160ms ease;
  }
  .rail.rx .rail-item:hover {
    color: var(--rx-ink);
    background: var(--rx-fill);
  }
  .rail.rx .rail-item.on {
    color: #fff;
  }
  .rail.rx .rail-item.on:hover {
    background: transparent;
  }
  .rx-tile {
    display: grid;
    place-items: center;
    flex: none;
    width: 28px;
    height: 28px;
    border-radius: 9px;
    background: var(--rx-fill);
    box-shadow: 0 0 0 1px var(--rx-line) inset;
    transition:
      background 220ms ease,
      box-shadow 220ms ease,
      color 220ms ease;
    --rx-icon-size: 17px;
  }
  .rail-item.on .rx-tile {
    color: #fff;
    background: var(--rx-accent);
    box-shadow: 0 0 16px -2px var(--rx-accent-glow);
    --rx-icon-fill: 1;
  }

  /* Page titles: an icon tile, the name, and where the page sits. */
  .rx-h2 {
    display: flex;
    align-items: center;
    gap: 14px;
    margin: 4px 0 6px;
  }
  .rx-h2 h2 {
    margin: 0;
    font: 680 30px/1.1 var(--rx-font);
    letter-spacing: -0.035em;
    background: linear-gradient(180deg, #fff 30%, rgb(255 255 255 / 55%));
    -webkit-background-clip: text;
    background-clip: text;
    color: transparent;
  }
  .rx-h2-icon {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    border-radius: 14px;
    color: #fff;
    background:
      radial-gradient(80% 80% at 30% 20%, rgb(255 255 255 / 30%), transparent 60%),
      linear-gradient(140deg, var(--rx-accent), var(--rx-accent-3));
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 18%) inset,
      0 10px 30px -8px var(--rx-accent-glow);
    --rx-icon-size: 23px;
    --rx-icon-fill: 1;
  }
  .rx-h2-n {
    margin-left: auto;
    font: 500 12px/1 var(--rx-mono);
    letter-spacing: 0.08em;
    color: var(--rx-faint);
  }
  .rx section :global(m3e-heading[level="3"]) {
    margin-top: 10px;
    font: 500 11.5px/1 var(--rx-mono);
    letter-spacing: 0.14em;
    text-transform: uppercase;
    color: var(--rx-faint);
  }

  /* Cards: glass, with a soft light under the pointer. */
  .rx :global(m3e-card) {
    --m3e-card-container-color: transparent;
    --m3e-filled-card-container-color: transparent;
    --m3e-card-shape: 22px;
    --m3e-card-hover-state-layer-opacity: 0;
    --m3e-divider-color: var(--rx-line);
    border-radius: 22px;
    background:
      radial-gradient(520px circle at var(--mx, -999px) var(--my, -999px), color-mix(in oklab, var(--rx-accent) 9%, transparent), transparent 60%),
      var(--rx-glass);
    box-shadow:
      0 0 0 1px var(--rx-line) inset,
      0 24px 50px -32px rgb(0 0 0 / 90%);
    backdrop-filter: var(--rx-blur);
  }
  .rx .row {
    gap: 28px;
    padding: 16px 10px;
    border-radius: 14px;
  }
  .rx .text strong {
    font: 600 15px/1.3 var(--rx-font);
    letter-spacing: -0.01em;
    color: var(--rx-ink);
  }
  .rx .text span,
  .rx .group-head span,
  .rx .group-hint {
    font: 400 13px/1.5 var(--rx-font);
    color: var(--rx-muted);
  }
  .rx .result:hover {
    background: var(--rx-fill);
  }
  .rx .result :global(m3e-icon) {
    color: var(--rx-accent-2);
  }
  .rx .none {
    color: var(--rx-muted);
  }
  .rx :global([data-setting].flash) {
    animation-name: rx-flash;
  }
  @keyframes rx-flash {
    0%,
    30% {
      background: var(--rx-accent-soft);
      box-shadow: 0 0 0 1px color-mix(in oklab, var(--rx-accent) 50%, transparent) inset;
    }
    100% {
      background: transparent;
    }
  }
  .rx-wait {
    display: grid;
    place-items: center;
    height: 320px;
  }
  .rx .providers {
    --m3e-expansion-panel-container-color: var(--rx-glass);
    --m3e-expansion-panel-shape: 18px;
    --m3e-expansion-panel-open-shape: 18px;
    --m3e-divider-color: var(--rx-line);
  }
  .rx .rank {
    font: 600 12px/1 var(--rx-mono);
    color: #fff;
    background: var(--rx-fill-2);
    box-shadow: 0 0 0 1px var(--rx-line-2) inset;
  }
  .rx .slider {
    --m3e-slider-active-track-color: var(--rx-accent);
    --m3e-slider-inactive-track-color: var(--rx-fill-3);
    --m3e-slider-handle-color: #fff;
  }

  /* Accent swatches: orbs of colour; the chosen one glows in a ring. */
  .rx .swatches {
    gap: 12px;
  }
  .orb {
    position: relative;
    display: grid;
    place-items: center;
    width: 34px;
    height: 34px;
    border-radius: 50%;
    color: #fff;
    background:
      radial-gradient(70% 70% at 32% 26%, rgb(255 255 255 / 55%), transparent 55%),
      var(--c);
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 18%) inset,
      0 6px 16px -6px var(--c);
    transition:
      box-shadow 300ms ease,
      scale 400ms cubic-bezier(0.34, 1.56, 0.64, 1);
    --rx-icon-size: 18px;
  }
  .rx .swatch:hover {
    transform: none;
  }
  .rx .swatch:hover .orb {
    scale: 1.12;
  }
  .rx .swatch[aria-checked="true"] .orb {
    box-shadow:
      0 0 0 1px rgb(255 255 255 / 30%) inset,
      0 0 0 3px #0a0a0f,
      0 0 0 5px var(--c),
      0 0 26px 2px var(--c);
  }
  .rx .swatch:focus-visible {
    outline-color: var(--rx-accent-2);
  }
  @media (max-width: 1180px) {
    .rx .layout {
      grid-template-columns: minmax(0, 1fr);
    }
    .rail.rx {
      padding: 6px;
      border-radius: 18px;
    }
    .rail.rx .rail-item {
      background: transparent;
      padding: 0 12px 0 7px;
    }
  }
</style>
