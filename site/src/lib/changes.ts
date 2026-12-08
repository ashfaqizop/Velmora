// The changelog, written for the website. It's kept here rather than read
// from GitHub so each release can have its own story, highlights and look.
// Add a new release at the top; set `soon` until it's actually out.

export type ChangeKind = "new" | "improved" | "fixed";

export interface Change {
  kind: ChangeKind;
  title: string;
  text: string;
}

export interface Highlight {
  icon: string;
  title: string;
  text: string;
}

export interface ReleaseNote {
  version: string;
  /** ISO date it shipped (or is planned for). */
  date: string;
  /** A short name for the release. */
  name: string;
  summary: string;
  /** Accent for this release's card and timeline node. */
  color: string;
  /** m3e-shape name for the timeline node. */
  shape: string;
  /** Built but not released yet. */
  soon?: boolean;
  highlights?: Highlight[];
  changes: Change[];
}

export const KIND_LABEL: Record<ChangeKind, string> = { new: "New", improved: "Improved", fixed: "Fixed" };
export const KIND_ICON: Record<ChangeKind, string> = { new: "add_circle", improved: "trending_up", fixed: "build" };

export const RELEASES: ReleaseNote[] = [
  {
    version: "0.8.0",
    date: "2026-12-08",
    name: "Liquid Glass, and Wrapped on Android",
    soon: true,
    summary:
      "Velmora for Android catches up with desktop and gets a new look. Wrapped and That's a Wrap come to your phone and count everything you play on any device. Liquid Glass is rebuilt, clearer and lit at the edges, Frosted Glass joins as a third look, and glass now reaches every screen. Downloads show their posters and a title page that works offline. Desktop takes the version number.",
    color: "#7aa7ff",
    shape: "soft-burst",
    highlights: [
      { icon: "blur_on", title: "Three looks", text: "Material You, a rebuilt Liquid Glass and a new Frosted Glass. Pick one in Settings, Appearance, or during setup." },
      { icon: "celebration", title: "Wrapped on Android", text: "Weekly, monthly, yearly and all-time recaps of your music and your watching, from your phone and your PC together." },
      { icon: "auto_awesome", title: "Glass that moves", text: "A tab bubble that stretches as it slides, buttons that swell under your finger, and a mini player that grows into the player." },
      { icon: "download_done", title: "Downloads with their pages", text: "A poster grid and a title page you can open with no internet." },
    ],
    changes: [
      { kind: "new", title: "Frosted Glass", text: "A third look: milky glass over a blurred copy of the poster or cover on every screen. It looks the same on Android 8 as on 16." },
      { kind: "improved", title: "Liquid Glass, rebuilt", text: "Nearly clear glass that takes its colour from what's behind it, with a bright edge where the light catches it. It used to look grey and flat." },
      { kind: "new", title: "Glass on every screen", text: "Home, Browse, title pages, Music, Settings, Downloads and Theatre, with grouped settings panels and a glass top bar." },
      { kind: "new", title: "Glass sheets and menus", text: "Sheets float with rounded corners and dim the page behind them; small menus like sort and country open right from their button." },
      { kind: "new", title: "Glass controls and player", text: "Glass buttons, switches, sliders and tabs, and a music player made of glass in the cover's colours." },
      { kind: "new", title: "Wrapped and That's a Wrap", text: "The same nine designs as desktop, a story you tap through, cards to save or share, and a notice when a new one is ready." },
      { kind: "new", title: "One count across devices", text: "Songs and movies you play on Android count in the same Wrapped as your PC. Your old Echo Music history counts too." },
      { kind: "new", title: "Downloads with their title pages", text: "Posters, a hero for the newest title, and an offline title page with every episode you've saved." },
      { kind: "new", title: "MovieLinkBD on Android", text: "The newest source reaches the Android app, including for people who had changed their source order." },
      { kind: "improved", title: "Switching modes", text: "Switch to Velmora is in Music's account panel too, and a switch can no longer leave you stuck between the two." },
      { kind: "fixed", title: "Glass on older phones", text: "On Android 8 to 11 the glass bars used to lose their background; they're frosted now." },
    ],
  },
  {
    version: "0.7.0",
    date: "2026-12-05",
    name: "Reimagined and Wrapped",
    summary:
      "A new look for desktop, and a recap of everything you heard and watched. Reimagined is Velmora's new default interface, with Material kept next to it. Wrapped and That's a Wrap turn your week, month, year or all time into a story you play card by card and share as images. Songs you play are kept for offline, and downloads show their title pages.",
    color: "#ff8a3d",
    shape: "sunny",
    highlights: [
      { icon: "auto_awesome", title: "Reimagined", text: "A new interface built from light, glass and motion, on every page. Material is still there in Settings, Appearance." },
      { icon: "celebration", title: "Wrapped and That's a Wrap", text: "Weekly, monthly, yearly and all time, for music and for movies, shows and anime. Synced with your account." },
      { icon: "palette", title: "Nine designs", text: "Each Wrapped gets one at random, built on moving Heatwave, Silk and Gradient ASCII backgrounds. Change it anytime." },
      { icon: "offline_pin", title: "Music that stays", text: "Songs you play are kept, with their covers and lyrics, so they play offline. Keep any of them as a download." },
    ],
    changes: [
      { kind: "new", title: "Reimagined interface", text: "The new default look on Windows, from Home to Settings, Theatre, Live and Music." },
      { kind: "new", title: "Wrapped", text: "Your top songs, artists and albums, your listening rhythm and your listener type, as a story you click through." },
      { kind: "new", title: "That's a Wrap", text: "The same for movies, shows and anime, including Theatre screenings and downloads you watched offline." },
      { kind: "new", title: "Share cards", text: "Export any card as a PNG, in story, wide or square sizes." },
      { kind: "new", title: "Wrapped is ready", text: "A Windows notification when a new weekly, monthly or yearly Wrapped is waiting." },
      { kind: "new", title: "Cached songs", text: "Up to 2 GB of the songs you play stay on your PC with covers and lyrics, and play with no internet." },
      { kind: "new", title: "Downloads with their title pages", text: "Posters, a hero and the title's page, saved with each download so they show offline." },
      { kind: "new", title: "MovieLinkBD", text: "A new source, which follows the site when it moves and finds the right page for long seasons." },
      { kind: "improved", title: "A branded installer", text: "The Windows installer has Velmora's own art." },
    ],
  },
  {
    version: "0.6.7",
    date: "2026-11-28",
    name: "Velmora for Android",
    summary:
      "Velmora is on Android. The whole app for phones and tablets: search, the player, downloads, live TV, sports, Theatre, Velmora Social and a full music app, with the same free account as desktop and no ads. Desktop gets announcements from the team and quieter Theatre fixes.",
    color: "#3ddc84",
    shape: "12-sided-cookie",
    highlights: [
      { icon: "android", title: "Velmora for Android", text: "Phones and tablets on Android 8 and up. Download the APK from the website; it updates itself after that." },
      { icon: "sync", title: "One account", text: "Sign in with your desktop account. My List and where you stopped follow you between Windows and Android." },
      { icon: "theaters", title: "Theatre on your phone", text: "Book a seat, wait in the lobby, count down together and chat, from the couch." },
      { icon: "library_music", title: "Music built in", text: "A whole YouTube Music app, and Transfer from Echo Music brings your library over." },
    ],
    changes: [
      { kind: "new", title: "Android app", text: "Home, Browse, title pages and one search across every source, on phones and tablets." },
      { kind: "new", title: "The player on Android", text: "Source picker, subtitles, audio tracks, quality, gestures, picture-in-picture, and cinema sound (AC3, E-AC3, DTS) on every phone." },
      { kind: "new", title: "Downloads on Android", text: "Movies and whole seasons, kept encrypted so only Velmora plays them, with a Wi-Fi only rule. They keep going in the background." },
      { kind: "new", title: "Live TV and sports on Android", text: "Channels that switch stream when one drops, favourites, match pages and where to watch in your country." },
      { kind: "new", title: "Theatre on Android", text: "The lineup, booking and reminders, the lobby with its countdown, the synced show, live chat and reactions." },
      { kind: "new", title: "Velmora Social in the app", text: "Your profile, friends, lists and reviews, inside the Android app and already signed in. Links to titles, profiles and screenings open the app." },
      { kind: "new", title: "Transfer from Echo Music", text: "Pick an Echo Music backup and Velmora shows what's in it, then brings over your songs, playlists, albums, artists and history." },
      { kind: "new", title: "Announcements", text: "Messages from the Velmora team now show in the app, on Windows and Android: news, heads-ups and maintenance." },
      { kind: "improved", title: "Theatre changes reach you", text: "If a screening you booked is cancelled or moved, you're told, and a short note from the team shows on its card." },
      { kind: "improved", title: "Downloads without ffmpeg", text: "Streams that come in pieces (HLS) now download even if ffmpeg is missing." },
      { kind: "fixed", title: "Theatre start reports", text: "Whether a screening started is reported once, anonymously, so problems with a show get noticed and fixed." },
    ],
  },
  {
    version: "0.6.6",
    date: "2026-11-24",
    name: "Theatre fixes",
    summary: "A quick fix for Theatre's live chat, and the chat on Velmora Social no longer freezes the page.",
    color: "#e5484d",
    shape: "pill",
    highlights: [],
    changes: [
      { kind: "fixed", title: "Live chat in the app", text: "Scrolling up in a busy chat could make Velmora stall as new messages arrived." },
      { kind: "new", title: "Follow the chat on the web", text: "Velmora Social's Theatre page has a Live chat button: read messages and see reactions as they happen. Chatting stays in the app." },
      { kind: "fixed", title: "Live chat on the web", text: "Opening it no longer freezes the page." },
    ],
  },
  {
    version: "0.6.5",
    date: "2026-11-24",
    name: "Theatre",
    summary: "Velmora now puts on movies everyone watches at the same moment. Every day a new lineup goes up: what people on Velmora are watching, plus one hidden gem. Book a seat in the app or on Velmora Social, meet in the lobby, count down together, and talk in a live chat that's never saved.",
    color: "#e5484d",
    shape: "flower",
    highlights: [
      { icon: "theaters", title: "Theatre", text: "Up to twelve screenings a day, picked by Velmora, each at one moment worldwide and shown in your own time." },
      { icon: "forum", title: "Live chat that vanishes", text: "Chat, @mentions and floating reactions during the movie, over it or beside it. Nothing is saved; it closes 30 minutes after the end." },
      { icon: "confirmation_number", title: "Book anywhere", text: "Book in the app or on Velmora Social. Busy screenings are ticketed with a waitlist; quiet ones are open to drop in." },
      { icon: "local_activity", title: "Stamps", text: "Every screening you attend puts a stamp on your Velmora Social profile, and the end screen asks how it was." },
    ],
    changes: [
      { kind: "new", title: "Theatre in the app", text: "A Theatre section with the lineup, your tickets, a Home row and a LIVE badge. Title pages say when a movie is screening." },
      { kind: "new", title: "The lobby", text: "Opens 30 minutes before with the chat and who's there. Velmora finds a source and loads the movie ahead while you wait, then the last five seconds count down into full screen." },
      { kind: "new", title: "Watching live", text: "Everyone is at the same point. Join late and you start where everyone is; pause and you fall behind, with Back to live to catch up." },
      { kind: "new", title: "Who's watching", text: "A live count and list, people you follow first. Hover a name for their profile, with a link to Velmora Social and a mute switch." },
      { kind: "new", title: "Reminders", text: "Windows notifications when the lobby opens, five minutes before, and when a waitlist seat frees up." },
      { kind: "new", title: "Theatre on Velmora Social", text: "The lineup and booking on the website, a countdown banner when your screening is near, and booked and attended screenings in your followers' feeds." },
      { kind: "new", title: "Max in Theatre", text: "No lobby ad, booking six hours before everyone else, and the front of every waitlist." },
      { kind: "improved", title: "Live and Sports together", text: "Live TV and Sports share one Live item in the sidebar, with a switch at the top of both pages." },
      { kind: "improved", title: "A new sign-in page", text: "Clearer Google and Discord buttons, a security check that only shows when it needs you, and one box per digit for emailed codes." },
    ],
  },
  {
    version: "0.6.0",
    date: "2026-11-24",
    name: "One account, every PC, and Velmora Social",
    summary: "Velmora now runs on a free account: sign in with Google, Discord or email on the website, pick a username, and your list, progress and settings follow you to every PC. Max follows you too. Your account comes with a page on Velmora Social, where you follow people, rate and review what you watch, make lists, and see what everyone is playing.",
    color: "#7c3aed",
    shape: "soft-burst",
    highlights: [
      { icon: "badge", title: "One free account", text: "Sign in on the website with Google, Discord or an emailed code, choose a username and one of nine animals, and Velmora picks it up. Only the first sign-in needs the internet." },
      { icon: "sync", title: "Your stuff on every PC", text: "My List, watch progress and settings sync in the background. It's instant and works offline; the newest change wins." },
      { icon: "workspace_premium", title: "Max follows you", text: "Link your Max key to your account and signing in on a new PC brings it along." },
      { icon: "groups", title: "Popular on Velmora", text: "A Home row of what people are watching this week, from anonymous counts." },
      { icon: "shield", title: "Privacy page", text: "One switch for anonymous stats, and a button that shows exactly what would be sent." },
      { icon: "person_heart", title: "Velmora Social", text: "Your own page at social.getvelmora.dpdns.org/@you: bio, links, favourites, lists, reviews, stats, followers and who dropped by." },
      { icon: "star", title: "Rate and review", text: "Rate any title out of five stars, with a short review, from its page in the app or on the web." },
    ],
    changes: [
      { kind: "new", title: "Sign in or sign up", text: "Google, Discord or an emailed code, done in your browser. X and GitHub can follow." },
      { kind: "new", title: "Usernames and profiles", text: "A unique username (capitals don't make it a different one), a display name and a picture: your Google or Discord photo, or one of nine animals." },
      { kind: "new", title: "Sync", text: "My List, watch progress and history, and your settings, kept in step across PCs. The download folder stays per PC." },
      { kind: "new", title: "Max on your account", text: "Link a key once; on a new PC, signing in moves Max over from the old one." },
      { kind: "new", title: "Works offline", text: "Open Velmora with no internet and you're still you; it reconnects on its own." },
      { kind: "new", title: "Your data, yours", text: "Copy everything Velmora holds about you, or delete the account and all of it, in Settings." },
      { kind: "new", title: "Anonymous usage statistics", text: "Daily totals of which sites and players get used and which titles get watched, with no ID and no account. On by default, off in Settings > Privacy." },
      { kind: "new", title: "Velmora by the numbers", text: "A public stats page on the website with the totals." },
      { kind: "new", title: "Profiles on Velmora Social", text: "A public page for every account with your picture, bio, up to six links and six favourites picked from My List. Edit it on the web or in the app." },
      { kind: "new", title: "Follow people", text: "Follow anyone, see your followers and who you follow, and find people by name or username." },
      { kind: "new", title: "Who visited", text: "Everyone sees how many visits a profile had this month. Only you see who they were." },
      { kind: "new", title: "Open in Velmora", text: "velmora:// links from the website open a title, a song or a profile straight in the app." },
      { kind: "new", title: "Your feed", text: "What the people you follow start, finish, add and rate, with their reviews. Sharing is on by default, never includes 18+ titles, and switches off in Settings > Privacy." },
      { kind: "new", title: "Ratings and reviews", text: "Half-star ratings and reviews up to 500 characters, with a spoiler cover. Each title gets a Velmora score." },
      { kind: "new", title: "Lists", text: "Make public or private lists of up to 100 titles and share the link." },
      { kind: "new", title: "Stats", text: "Hours watched, movies, shows, episodes and your top genres on your profile." },
      { kind: "new", title: "Trending and leaderboards", text: "The most played movies, shows, anime and songs this week, the best rated titles, and boards for hours watched, reviews and followers." },
    ],
  },
  {
    version: "0.5.0",
    date: "2026-11-23",
    name: "Plays anywhere, moves like it means it",
    summary: "Velmora now plays on PCs mpv can't start on, finds a title's sources while you're still reading its page so Play starts at once, opens every title with its proper details, and moves on springs: pages slide, posters grow into their page, and the player breathes with the song. And a new face: the nine-tailed fox.",
    color: "#3271fe",
    shape: "9-sided-cookie",
    highlights: [
      { icon: "memory", title: "Plays on older PCs", text: "If mpv won't start, Velmora tries simpler graphics modes down to software, and if none works, a built-in player takes over for movies, shows and Music." },
      { icon: "bolt", title: "Play starts at once", text: "While you read a title's page, Velmora asks every site for it. Where to watch fills in as they answer, and Play is ready before you press it." },
      { icon: "animation", title: "Motion everywhere", text: "Pages slide the way you go, posters grow into their page and back, the mini player opens into the full one, all on Material 3 Expressive springs." },
      { icon: "info", title: "Proper details for every title", text: "A title from a site's row now opens with its TMDB page: real poster, genres, cast and trailer." },
      { icon: "pets", title: "Meet the fox", text: "Velmora's new logo, in blue and cream, from the app icon to the website." },
    ],
    changes: [
      { kind: "new", title: "Graphics fallbacks", text: "mpv tries five graphics modes, from the best to plain software, and remembers the one that works on your PC." },
      { kind: "new", title: "A built-in player", text: "When mpv can't run, movies and shows play inside Velmora's window: ffmpeg repackages or converts the stream on the fly, with subtitles, audio tracks and seeking." },
      { kind: "new", title: "Music on the built-in player", text: "The same EQ, even volume, speed and gapless albums, without mpv." },
      { kind: "new", title: "Player settings and a report", text: "Settings > Playback > Player picks Automatic, mpv or Built-in, shows the graphics mode in use, and copies a report to send when something won't start." },
      { kind: "new", title: "Where to watch", text: "A row under Play with each site that has the title, its best quality and extras, filling in as each answers. Torrents wait behind one chip." },
      { kind: "new", title: "Sources remembered", text: "Each site's links are kept until they expire, so coming back to a title plays at once." },
      { kind: "new", title: "Motion setting", text: "Settings > Appearance > Motion: follow Windows, full, reduced to fades, or off." },
      { kind: "new", title: "Back and forward", text: "The mouse's side buttons and Alt+Left/Right, and Back returns you to where you were scrolled." },
      { kind: "new", title: "A wavy seek bar", text: "The full player's seek bar is a wave while the song plays and flattens when it pauses." },
      { kind: "improved", title: "Pages that move", text: "Rows rise in as you scroll, artwork fades in, lists slide items into place, buttons give when pressed, and the play button changes shape as it plays." },
      { kind: "improved", title: "A player that follows the song", text: "Colours blend between songs, the cover comes in from the side you skipped to, and lyrics scroll on a spring." },
      { kind: "improved", title: "A new look", text: "The fox logo everywhere, and blue and cream as Velmora's colours. Your own accent colour stays if you picked one." },
      { kind: "fixed", title: "Crossfade crashed the app", text: "Crossfade, and changing its seconds in Settings, could crash Velmora. It's gone; albums play gapless." },
      { kind: "fixed", title: "Titles opened with a site's page", text: "Titles from a site's row showed a release name, file tags as genres and screenshots that didn't load. They open with their TMDB page now." },
      { kind: "fixed", title: "A box before some names", text: "Some HDHub titles started with an empty box. They don't anymore." },
      { kind: "fixed", title: "Movies after Music ignored their settings", text: "A movie started after Music kept Music's player settings, including the audio and subtitle language. It gets its own now." },
    ],
  },
  {
    version: "0.4.0",
    date: "2026-11-12",
    name: "Music, all the way",
    summary: "Music grows into a full player: gapless albums or crossfades, a 10-band equalizer, even volume between songs, the next songs saved ahead, downloads as MP3, M4A or Opus, Windows media keys, and Home rows built from what you play. Settings is split into pages you can search.",
    color: "#2dd4bf",
    shape: "flower",
    highlights: [
      { icon: "queue_music", title: "Gapless and crossfade", text: "Albums play with no silence between tracks, or let songs fade into each other over up to 12 seconds." },
      { icon: "tune", title: "A 10-band equalizer", text: "Drag the curve, save your own presets, and a preamp that keeps boosts from clipping." },
      { icon: "volume_up", title: "Even volume", text: "Each song plays at the level YouTube measured for it, so loud and quiet tracks sit together." },
      { icon: "download", title: "Downloads you can keep", text: "Songs, albums and whole playlists as MP3, M4A or Opus, with the title, artist, album and cover inside." },
      { icon: "keyboard", title: "Media keys", text: "Play, pause and skip from your keyboard, headphones, the lock screen and the Windows volume flyout." },
    ],
    changes: [
      { kind: "new", title: "Crossfade", text: "Songs fade into each other over 1 to 12 seconds. At 0, albums play gapless." },
      { kind: "new", title: "Songs saved ahead", text: "The next three songs in your queue are saved on your PC while you listen, so skipping starts at once. You choose how much space they get." },
      { kind: "new", title: "Audio quality", text: "Low to save data, Normal, or High for the best YouTube has." },
      { kind: "new", title: "Speed and pitch", text: "Play from 0.5x to 2x, with voices kept at their pitch or not." },
      { kind: "new", title: "Equalizer", text: "Ten bands you can move, widen and narrow, eight presets, and your own saved curves." },
      { kind: "new", title: "Volume normalization", text: "Uses YouTube's loudness figure for each song. On by default." },
      { kind: "new", title: "Output device", text: "Send Music to headphones, speakers or a DAC without changing Windows' default." },
      { kind: "new", title: "Exclusive mode", text: "For bit-perfect sound, Music can take the device past the Windows mixer." },
      { kind: "new", title: "MP3, M4A and Opus downloads", text: "Tagged files with the cover, that play in any app. Velmora-only downloads are still there as an option." },
      { kind: "new", title: "Your own rows on Home", text: "Mixes from your top artists and this time of day, Recently played, On repeat and Forgotten favorites." },
      { kind: "new", title: "Windows media controls", text: "Velmora's Music shows in the volume flyout and on the lock screen, and answers the media keys." },
      { kind: "new", title: "A better Up next", text: "Drag to reorder, clear it, or save it as a playlist. Autoplay carries on with songs like your last few, under their own heading." },
      { kind: "new", title: "Your queue comes back", text: "Reopen Velmora on the same song, at the same second." },
      { kind: "new", title: "Recent searches", text: "The Music search box lists what you searched before." },
      { kind: "new", title: "Close the mini player", text: "An X stops the music and hides the bar, with Undo in case you didn't mean it." },
      { kind: "improved", title: "Pages open at once", text: "Home, your library, albums, artists and playlists show their last copy straight away, also offline, then refresh." },
      { kind: "improved", title: "Settings in pages", text: "Settings is split into pages, with Find a setting (Ctrl+F) that jumps right to it." },
      { kind: "improved", title: "Source logos", text: "Every source shows its logo, in Settings, the source list and the download picker." },
      { kind: "improved", title: "Every language looks right", text: "Lyrics and titles in Bengali, Hindi, Arabic, Thai, Chinese, Japanese, Korean and more use Noto Sans instead of a fallback font." },
      { kind: "fixed", title: "Music froze with no playlists", text: "On an account with no playlists of its own, opening Music made Velmora stop responding." },
    ],
  },
  {
    version: "0.3.6",
    date: "2026-11-11",
    name: "Music, fixed",
    summary: "Fixes for the full music player: lyrics that stay in place, controls that match what's playing, music videos that show, and an app that quits when you close it.",
    color: "#f472b6",
    shape: "4-sided-cookie",
    changes: [
      { kind: "fixed", title: "Lyrics moved the player", text: "On songs with synced lyrics, following the lyrics pushed the whole player up and cut off its top. Only the lyrics scroll now." },
      { kind: "fixed", title: "Play showed while a song played", text: "The play button, and pausing, now follow what's actually playing." },
      { kind: "fixed", title: "Video made the window see-through", text: "The player stays solid until the music video is on screen. A song without a video, or one that won't load, keeps playing as audio." },
      { kind: "fixed", title: "Velmora kept running after closing", text: "Closing the window now quits Velmora completely." },
      { kind: "fixed", title: "The ad covered the lyrics", text: "The ad in the full player has its own space under the lyrics and the queue. On smaller screens it only shows with Up next." },
      { kind: "fixed", title: "The current song in Up next", text: "Its title is readable on every artwork color." },
    ],
  },
  {
    version: "0.3.5",
    date: "2026-11-11",
    name: "Music",
    summary: "YouTube Music inside Velmora, with synced lyrics and a player that moves with the song. Velmora also comes two ways now: Public, with a few quiet ads, and Max, with none.",
    color: "#7b6cff",
    shape: "12-sided-cookie",
    highlights: [
      { icon: "library_music", title: "Music", text: "Sign in with Google once and your YouTube Music is here: mixes, playlists, likes and your library." },
      { icon: "lyrics", title: "Synced lyrics", text: "Big lines that follow the song. Click one to jump there." },
      { icon: "verified", title: "Velmora Public", text: "Everything stays free. A few quiet ads help pay for development, never while a video plays." },
      { icon: "workspace_premium", title: "Velmora Max", text: "No ads at all. Paste a Max key in Settings, under License." },
      { icon: "lock", title: "Ads in a sealed frame", text: "They can't see what you search or watch, and clicks open in your browser." },
    ],
    changes: [
      { kind: "new", title: "Music mode", text: "Music in the sidebar switches Velmora into a music app: Home, Explore, Library and your playlists." },
      { kind: "new", title: "A player that floats", text: "A small player follows you across the app. Open it for the cover, lyrics, the queue and the music video." },
      { kind: "new", title: "Your library, synced", text: "Likes and playlist edits go straight to your YouTube Music account." },
      { kind: "new", title: "Songs offline", text: "Download songs and albums as Velmora-only files." },
      { kind: "new", title: "Ani knows music", text: "Six more tools and two more cards: songs like one you love, charts, artists and albums." },
      { kind: "new", title: "License in Settings", text: "Activate, change or remove a Max key. A key works on one PC at a time." },
      { kind: "new", title: "Quiet ads in Public", text: "None on your first launch or in the first two minutes, and one on screen at a time." },
      { kind: "improved", title: "A simpler sidebar", text: "The rotating tips are gone." },
      { kind: "improved", title: "A side panel that folds", text: "The panel on Home is closed until you open it." },
      { kind: "new", title: "Privacy policy and terms", text: "Both are on the website, in plain language." },
    ],
  },
  {
    version: "0.3.0",
    date: "2026-11-09",
    name: "Sports and Live TV",
    summary: "Live scores and fixtures on Home, a Live TV page with free channels, Ani that knows both, and a search that finds the title you typed.",
    color: "#ff5a5a",
    shape: "sunny",
    highlights: [
      { icon: "sports_score", title: "Sports on Home", text: "Live now, upcoming and results in one rail, with a page for every match." },
      { icon: "tv", title: "Where to watch", text: "Official broadcasters in your country, with a Play button for free channels that carry the match." },
      { icon: "live_tv", title: "Live TV", text: "Browse channels by country and category, keep favorites, and watch in the built-in player." },
      { icon: "wand_stars", title: "Ani knows sports", text: "Ask who plays tonight, what the score was, or where a match is on." },
    ],
    changes: [
      { kind: "new", title: "Sports page and match pages", text: "Scores can run a few minutes behind, and the page says so." },
      { kind: "new", title: "Live TV", text: "Channels come from a public playlist. Velmora hosts none of them, and some may not play." },
      { kind: "new", title: "Ani: 8 more tools and 3 more cards", text: "Matches, where to watch and channels, all from real data." },
      { kind: "improved", title: "Search", text: "If a result is exactly the title you typed, only that shows, with a button for the full list." },
      { kind: "improved", title: "A new font", text: "Bricolage Grotesque for text, with Instrument Serif for headings as before." },
    ],
  },
  {
    version: "0.2.2",
    date: "2026-11-01",
    name: "Better sound",
    summary: "Four sound options for the player: clearer dialogue, a night mode, even volume between sources, and up to 200% volume.",
    color: "#ffb74d",
    shape: "soft-burst",
    highlights: [
      { icon: "record_voice_over", title: "Dialogue boost", text: "Raises the center channel on 5.1 and 7.1 audio, and lifts speech on stereo." },
      { icon: "bedtime", title: "Night mode", text: "Quiets explosions and lifts whispers, so you stop reaching for the volume." },
      { icon: "equalizer", title: "Even out volume", text: "Smooths the jump between loud scenes, quiet scenes and different sources." },
      { icon: "volume_up", title: "Up to 200%", text: "For quiet videos and laptop speakers. The bar turns amber past 100." },
    ],
    changes: [
      { kind: "new", title: "Sound menu in the player", text: "A new sound button next to the audio track button. Changes apply while the video plays." },
      { kind: "new", title: "Sound settings", text: "The same four switches in Settings, under Sound. Your choice carries over to every video." },
      { kind: "improved", title: "Sidebar tips", text: "New tips about the sound options." },
    ],
  },
  {
    version: "0.2.1",
    date: "2026-10-31",
    name: "Search, fixed",
    summary: "A quick fix: search works again.",
    color: "#2dd4bf",
    shape: "4-sided-cookie",
    changes: [
      {
        kind: "fixed",
        title: "Search never finished",
        text: "In 0.2.0, searching from the top bar stayed on \"0 sources answered\". Recording the search for Ani kept restarting it. Results arrive as each source answers again.",
      },
    ],
  },
  {
    version: "0.2.0",
    date: "2026-10-31",
    name: "Meet Ani",
    summary: "Velmora's own assistant. Ask it what to watch and it answers with titles you can play, save or download.",
    color: "#7b6cff",
    shape: "very-sunny",
    highlights: [
      { icon: "travel_explore", title: "Looks things up first", text: "37 lookup tools across every source, TMDB and AniList. You watch it work, live." },
      { icon: "view_carousel", title: "Answers with cards", text: "Posters with Play, My List and Download buttons, ranked rows, comparisons, watch orders and more." },
      { icon: "person_heart", title: "Knows your taste", text: "Learns from what you search, watch and download. Everything stays on your PC." },
      { icon: "back_hand", title: "You stay in charge", text: "Ani never plays, downloads or changes a setting on its own." },
    ],
    changes: [
      { kind: "new", title: "Ani", text: "In the menu on the left. Optional, and runs on Google Gemini with your own free key." },
      { kind: "new", title: "Personalize", text: "See and remove what Ani has learned in Settings, under Ani. Tell it \"I prefer dubs\" once and it remembers." },
      { kind: "improved", title: "Cleaner source names", text: "The player and download dialog show plain names instead of odd server nicknames." },
      { kind: "improved", title: "More sidebar tips", text: "Ten new tips about Ani." },
      { kind: "fixed", title: "Powered by UniverseAPI", text: "The mark no longer loses its asterisk when another copy of it is hidden." },
    ],
  },
  {
    version: "0.1.5",
    date: "2026-10-31",
    name: "Your folder, your files",
    summary: "Sliders that follow your mouse, a download folder you pick, and downloads that play only in Velmora.",
    color: "#ff5a5a",
    shape: "8-leaf-clover",
    highlights: [
      { icon: "folder_open", title: "Pick your download folder", text: "In Settings or during setup, with an Open folder button on the Downloads page." },
      { icon: "lock", title: "Private downloads", text: "New downloads are encrypted for this install and play only in Velmora, with seeking as before." },
    ],
    changes: [
      { kind: "new", title: "Download folder", text: "Choose where downloads go, in Settings under Downloads or during first-time setup." },
      { kind: "new", title: "Velmora-only files", text: "New downloads are saved as .vlm files. Files from 0.1.0 still play." },
      { kind: "fixed", title: "Sliders jumped", text: "Seek, volume and Settings sliders now stay under the pointer." },
      { kind: "fixed", title: "Switching subtitles or audio", text: "Works again, and a failed switch gives a plain message." },
      { kind: "fixed", title: "Downloads vanished after a restart", text: "Finished downloads show under \"On this PC\", ready to play." },
      { kind: "fixed", title: "Downloading twice overwrote the first copy", text: "The second one saves as \"Name (2)\", and the dialog tells you that you already have it." },
      { kind: "fixed", title: "Cancelled downloads left big files", text: "Cancelling now removes the partial file, and old leftovers are cleaned up at launch." },
      { kind: "fixed", title: "\"Clear finished\" removed failed downloads", text: "Failed ones stay, so you can retry from where they stopped." },
    ],
  },
  {
    version: "0.1.0",
    date: "2026-10-31",
    name: "Hello, Velmora",
    summary: "The first release: movies, series and anime from many sources, searched and played in one Windows app.",
    color: "#c38bff",
    shape: "12-sided-cookie",
    highlights: [
      { icon: "travel_explore", title: "Search everything", text: "Every source at once, with results arriving as each site answers." },
      { icon: "play_circle", title: "Built-in player", text: "MKV, HEVC, AC3 and 4K. If a link fails, the next one starts at the same spot." },
      { icon: "history", title: "Continue Watching", text: "Resume to the second, with up next at the end of each episode." },
      { icon: "sync", title: "AniList and Trakt", text: "What you finish is marked as watched for you." },
    ],
    changes: [
      { kind: "new", title: "Downloads", text: "Pause, resume and offline playback." },
      { kind: "new", title: "Torrents", text: "Stream while they download, with seeding off by default." },
      { kind: "new", title: "Title pages", text: "Cast and crew, trailer, gallery, ratings, release details and similar titles." },
      { kind: "new", title: "Settings", text: "Quality, codec, languages, source order and accent color, plus a short setup on first launch." },
      { kind: "new", title: "Self-updating", text: "New versions install themselves when the app starts." },
    ],
  },
];

/** What's being worked on, shown above the releases. */
export const NEXT = {
  chip: "Next for Android",
  title: "Look, layout and motion",
  text: "The next Android updates are about how it feels: one design language, colors from each poster, tablet layouts made on purpose, and transitions where nothing jumps.",
};

export const longDate = (iso: string) =>
  new Date(`${iso}T12:00:00`).toLocaleDateString(undefined, { day: "numeric", month: "long", year: "numeric" });
