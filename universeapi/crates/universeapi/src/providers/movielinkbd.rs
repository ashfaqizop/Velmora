//! MovieLinkBD: films and shows with Hindi and dual-audio releases, plus
//! anime and Asian drama. Ported from a reverse-engineered Python client.
//!
//! * The hub (`registry.mirrors.movie_link_bd`) names the content host, which
//!   rotates; it's read from the hub's `data-mlbd-suggest-origin` and kept a day.
//! * Search is the `/search` page. Its links carry a token that changes on
//!   every load, so each hit is matched to its stable slug through the
//!   suggest endpoint (`/api/search-suggest-live.php`) when it can be.
//! * A title page has the site's player (`/p/<token>`, whose `__PD2` config
//!   holds an HLS master per episode) and download buttons whose `/file/`
//!   links are hidden with an LCG-XOR cipher ([`decode_dl`]).
//! * A `/file/` page lists mirrors; each mirror page holds the file's
//!   direct links: Cloudflare R2 (the file and an MP4 copy), FSL, and a Google
//!   video link behind an XOR-coded `/go/` redirect that wants the page's cookies.
//! * Series pages hold one season each; [`MovieLinkBd::season_detail`] moves
//!   to the right season's page when the one found is another's.

use std::collections::BTreeMap;
use std::sync::{Arc, LazyLock};
use std::time::Duration;

use async_trait::async_trait;
use futures::stream::{self, StreamExt};
use regex::Regex;
use scraper::{ElementRef, Html, Selector};
use serde::Deserialize;

use super::{norm_title, Ctx, Provider};
use crate::cache::ttl;
use crate::error::{Error, Result};
use crate::model::*;
use crate::release::{parse_size, ReleaseTags};
use crate::util::{absolutize, b64_decode, collapse_ws, host_of, text_of, xor};

pub struct MovieLinkBd {
    ctx: Arc<Ctx>,
    /// Follows no redirects and keeps no cookies: the Google button is a
    /// `/go/` redirect whose Location is the file, and it only answers with
    /// the cookies its page set, sent back by hand.
    raw: Option<reqwest::Client>,
}

macro_rules! sel {
    ($name:ident, $css:expr) => {
        static $name: LazyLock<Selector> = LazyLock::new(|| Selector::parse($css).expect("selector"));
    };
}

macro_rules! re {
    ($name:ident, $pat:expr) => {
        static $name: LazyLock<Regex> = LazyLock::new(|| Regex::new($pat).expect("regex"));
    };
}

sel!(CARD, ".movie-card");
sel!(CARD_LINK, ".image-container a[href]");
sel!(CARD_TITLE, "a.title");
sel!(IMG, "img");
sel!(LANGUAGE, ".language");
sel!(TYPE, ".type");
sel!(H1, "h1");
sel!(OG_IMAGE, r#"meta[property="og:image"]"#);
sel!(OG_URL, r#"meta[property="og:url"]"#);
sel!(INFO, "p.info-line");
sel!(STORY, ".story-text");
sel!(CAST, r#"a[href*="/cast/"]"#);
sel!(B, "b");
sel!(SMALL, "small");
sel!(TRAILER, "[data-mlbd-trailer]");
sel!(IMDB_LINK, r#"a[href*="imdb.com/title/"]"#);
sel!(PLAYER, "iframe#mlbdHdFrame");
sel!(DL, "a[data-dl]");
sel!(PLAIN_FILE, r#"a[href*="/file/"]"#);
sel!(EP_CARD, "#mlbdEpisodeDownloads .card-body");
sel!(ZIP_CARD, "#mlbdSeasonZipDownloads .mlbd-zip-card");
sel!(EP_TITLE, ".mlbd-episode-title");
sel!(TITLE, "title");
sel!(FILE_META, ".dlh-meta span");
sel!(MIRROR, r#"a[href^="/file/"]"#);
sel!(EXT_LINK, r#"a[href^="http"]"#);
sel!(GO_LINK, "a[data-g]");

re!(YEAR, r"\(\s*((?:19|20)\d{2})\s*\)");
re!(SEASON, r"(?i)\bS(?:eason\s*)?0*(\d{1,2})\b");
re!(EPISODE, r"(?i)(?:\bS0*(\d{1,2})\s*•\s*)?\bEpisode\s*0*(\d{1,4})(?:\s*-\s*0*(\d{1,4}))?");
re!(
    TITLE_CUT,
    r"(?i)\s*(\(\s*(?:19|20)\d{2}|\[|\||\bS\d{1,2}\b|\bseason\s*\d|-\s*full\s*hd\b|\bhindi\b|\bdual\b|\b(?:480|720|1080|2160)p\b)"
);
re!(EP_RANGE, r"(?i)\bEp(?:isodes?)?\.?\s*0*(\d{1,4})(?:\s*-\s*0*(\d{1,4}))?");
re!(ORIGIN, r#"data-mlbd-suggest-origin="(https://[^"]+)""#);
re!(LEAF_KEY, r#"var K="([0-9a-f]+)""#);
re!(HLS_HEIGHT, r"RESOLUTION=\d+x(\d+)");

const HOST_KEY: &str = "mlbd:host";
/// The content host moves every few hours, and the old one redirects to the new.
const HOST_TTL: Duration = Duration::from_secs(2 * 60 * 60);
const NAME: &str = "MovieLinkBD";

/// Hosts on a mirror page that are the site's own, its ads or its assets.
const NOT_FILES: &[&str] = &[
    "movielinkbd.",
    "movielinkapp.com",
    "facebook.com",
    "play.google.com",
    "jsdelivr",
    "fonts.g",
    "cdnjs",
    "bootstrap",
    "t.me",
    "telegram",
];

impl MovieLinkBd {
    pub fn new(ctx: Arc<Ctx>) -> Self {
        let raw = reqwest::Client::builder()
            .user_agent(ctx.http.user_agent())
            .redirect(reqwest::redirect::Policy::none())
            .connect_timeout(Duration::from_secs(10))
            .timeout(Duration::from_secs(25))
            .build()
            .ok();
        Self { ctx, raw }
    }

    /// The live content host. Each mirror is asked in turn; a hub names the
    /// host, and a mirror that is a content host already is used as it is.
    pub async fn host(&self) -> Result<String> {
        if let Some(h) = self.ctx.cache.get::<String>(HOST_KEY).await {
            return Ok(h);
        }
        let mirrors = self.ctx.registry().mirrors(ProviderId::MovieLinkBd).to_vec();
        let mut fallback = None;
        for m in &mirrors {
            let m = m.trim_end_matches('/');
            match self.ctx.http.get_text(&format!("{m}/"), &[]).await {
                Ok(html) => {
                    if let Some(h) = content_host(&html) {
                        self.ctx.cache.put(HOST_KEY, &h, HOST_TTL).await;
                        return Ok(h);
                    }
                    if fallback.is_none() && html.contains("movie-card") {
                        fallback = Some(m.to_string());
                    }
                }
                Err(e) => tracing::debug!(mirror = %m, "movielinkbd mirror failed: {e}"),
            }
        }
        let host = fallback
            .or_else(|| mirrors.last().map(|m| m.trim_end_matches('/').to_string()))
            .ok_or_else(|| Error::Config(format!("no mirror configured for {NAME}")))?;
        self.ctx.cache.put(HOST_KEY, &host, Duration::from_secs(30 * 60)).await;
        Ok(host)
    }

    /// A page on the content host (a path, or a full URL as given).
    async fn page(&self, path: &str) -> Result<String> {
        match self.fetch(path).await {
            // The host rotated and the old one stopped answering: ask the hub and try once more.
            Err(Error::Network { .. } | Error::Http { .. }) => {
                self.ctx.cache.invalidate(HOST_KEY).await;
                self.fetch(path).await
            }
            r => r,
        }
    }

    async fn fetch(&self, path: &str) -> Result<String> {
        let host = self.host().await?;
        let url = if path.starts_with("http") {
            path.to_string()
        } else {
            format!("{host}/{}", path.trim_start_matches('/'))
        };
        let referer = format!("{host}/");
        let resp = self.ctx.http.get(&url, &[("Referer", referer.as_str())]).await?;
        let status = resp.status();
        if status.is_redirection() {
            return Err(Error::Http { status: status.as_u16(), url });
        }
        // Followed a redirect to the new host: remember it.
        let landed = crate::util::origin_of(resp.url().as_str());
        let landed = landed.trim_end_matches('/');
        if !landed.is_empty() && landed != host && landed.contains("movielinkbd.") {
            self.ctx.cache.put(HOST_KEY, &landed.to_string(), HOST_TTL).await;
        }
        resp.text().await.map_err(|e| Error::Network { url, source: e })
    }

    /// Slugs for the titles a query's suggest shard knows, keyed by title.
    async fn slugs(&self, query: &str) -> BTreeMap<String, String> {
        let Some(key) = shard_key(query) else { return BTreeMap::new() };
        match self.page(&format!("api/search-suggest-live.php?k={key}")).await {
            Ok(json) => parse_suggest(&json),
            Err(e) => {
                tracing::debug!("movielinkbd suggest failed: {e}");
                BTreeMap::new()
            }
        }
    }

    /// Series pages hold one season each. When the page found for a show is
    /// another season's, find the wanted season's page from a search.
    async fn season_detail(&self, d: &TitleDetail, target: Target) -> Option<TitleDetail> {
        let (want, episode) = match target {
            Target::Episode { season, episode } => (season, Some(episode)),
            Target::Season { season } => (season, None),
            Target::Movie => return None,
        };
        let files: Vec<&HostedLink> = d.links.iter().filter(|l| !l.is_stream_page).collect();
        let here =
            files.iter().any(|l| l.season == Some(want) && (episode.is_none() || l.episode == episode || l.is_pack));
        if !d.summary.kind.is_episodic() || files.is_empty() || here {
            return None;
        }
        // Long seasons come in pages of a few episodes each ("Ep 129-134"):
        // find the one that holds the episode, or any page of the season.
        let name = norm_title(&d.summary.name);
        let badge = format!("S{want:02}");
        let hits = self.search(&d.summary.name).await.ok()?;
        let same: Vec<&TitleSummary> = hits
            .iter()
            .filter(|h| h.origin.id != d.summary.origin.id && norm_title(&h.name) == name && h.badges.contains(&badge))
            .collect();
        let hit = match episode {
            Some(ep) => same
                .iter()
                .find(|h| covers(&h.badges, ep))
                .or_else(|| same.iter().find(|h| ep_range(&h.badges).is_none())),
            None => same.first(),
        }?;
        self.detail(&hit.origin.id).await.ok()
    }

    /// The player's HLS stream (and its MP4 copy) for the target.
    async fn streams(&self, player: &HostedLink, target: Target) -> Result<Vec<Source>> {
        let html = self.page(&player.url).await?;
        let cfg = player_config(&html).ok_or_else(|| Error::parse("movielinkbd player", "no __PD2 config"))?;
        let mut out = stream_sources(&cfg, target, &player.tags);
        // The master's best variant is the stream's resolution.
        if let Some(s) = out.iter_mut().find(|s| s.format == StreamFormat::Hls) {
            if let Ok(text) = self.ctx.http.get_text(&s.url, &[]).await {
                s.tags.resolution =
                    HLS_HEIGHT.captures_iter(&text).filter_map(|c| c[1].parse::<u16>().ok()).max().map(|h| match h {
                        1600.. => 2160,
                        900.. => 1080,
                        600.. => 720,
                        400.. => 480,
                        _ => 360,
                    });
            }
        }
        Ok(out)
    }

    /// Direct links for one `/file/` page: every mirror but Telegram.
    async fn resolve_file(&self, link: &HostedLink) -> Result<Vec<Source>> {
        let host = self.host().await?;
        let html = self.page(&link.url).await?;
        let page = parse_file_page(&html);
        let leaves: Vec<String> = if page.mirrors.is_empty() {
            vec![link.url.clone()]
        } else {
            page.mirrors.iter().map(|href| absolutize(&format!("{host}/"), href)).collect()
        };
        let futs: Vec<_> = leaves.iter().map(|u| self.leaf_links(&host, u)).collect();
        let results: Vec<Result<Vec<String>>> = stream::iter(futs).buffer_unordered(4).collect().await;

        let filename = page.filename.clone().filter(|f| !f.is_empty());
        let size = page.size.as_deref().and_then(parse_size);
        let mut out: Vec<Source> = Vec::new();
        let mut last_err = None;
        for r in results {
            let urls = match r {
                Ok(u) => u,
                Err(e) => {
                    last_err = Some(e);
                    continue;
                }
            };
            for url in urls {
                if out.iter().any(|s| s.url == url) {
                    continue;
                }
                let server = server_name(&url);
                let title = filename.clone().unwrap_or_else(|| link.label.clone());
                let mut s = Source::new(ProviderId::MovieLinkBd, server, format!("{title} · {server}"), url);
                s.tags = link.tags.clone();
                s.filename = filename.clone();
                s.size_bytes = if server == "R2 MP4" { None } else { size };
                s.expires_at = amz_expiry(&s.url);
                s.is_pack = link.is_pack;
                if s.format == StreamFormat::Unknown {
                    if let Some(f) = &filename {
                        s.format = StreamFormat::from_url_or_name(f);
                    }
                }
                s.retag();
                out.push(s);
            }
        }
        if out.is_empty() {
            return Err(last_err.unwrap_or_else(|| Error::NotFound(format!("no {NAME} mirror had the file"))));
        }
        Ok(out)
    }

    /// The file links on one mirror page, the Google one followed through its redirect.
    async fn leaf_links(&self, host: &str, url: &str) -> Result<Vec<String>> {
        let referer = format!("{host}/");
        let (html, cookies) = match &self.raw {
            Some(client) => {
                let net = |e| Error::Network { url: url.to_string(), source: e };
                let resp = client.get(url).header("Referer", &referer).send().await.map_err(net)?;
                let status = resp.status();
                if !status.is_success() {
                    return Err(Error::Http { status: status.as_u16(), url: url.to_string() });
                }
                let cookies: Vec<String> = resp
                    .headers()
                    .get_all(reqwest::header::SET_COOKIE)
                    .iter()
                    .filter_map(|v| v.to_str().ok())
                    .filter_map(|v| v.split(';').next())
                    .map(|v| v.trim().to_string())
                    .filter(|v| v.contains('='))
                    .collect();
                (resp.text().await.map_err(net)?, cookies)
            }
            None => (self.ctx.http.get_text(url, &[("Referer", referer.as_str())]).await?, Vec::new()),
        };

        let mut links = direct_links(&html);
        let (Some(key), Some(client)) = (LEAF_KEY.captures(&html).map(|c| c[1].to_string()), &self.raw) else {
            return Ok(links);
        };
        let mut cookie = cookies;
        cookie.push(format!("mlbd_gk={key}"));
        let cookie = cookie.join("; ");
        for go in go_paths(&html, &key) {
            let Ok(resp) =
                client.get(format!("{host}{go}")).header("Referer", url).header("Cookie", &cookie).send().await
            else {
                continue;
            };
            let Some(loc) = resp.headers().get(reqwest::header::LOCATION).and_then(|v| v.to_str().ok()) else {
                continue;
            };
            if is_file_link(loc) && !links.iter().any(|l| l == loc) {
                links.push(loc.to_string());
            }
        }
        Ok(links)
    }
}

/// Port of the site's decoder for `<a data-dl data-ds data-dr>`: an LCG
/// seeded with `seed_hex`, stepped `rounds` times, then XORed byte by byte.
pub fn decode_dl(b64: &str, seed_hex: &str, rounds: u32) -> Option<String> {
    let step = |x: u32| x.wrapping_mul(1_103_515_245).wrapping_add(12_345);
    let mut x = u64::from_str_radix(seed_hex.trim(), 16).ok()? as u32;
    for _ in 0..rounds.min(100_000) {
        x = step(x);
    }
    let bytes = b64_decode(b64)?;
    let out: Vec<u8> = bytes
        .iter()
        .map(|b| {
            x = step(x);
            b ^ ((x >> 16) & 0xff) as u8
        })
        .collect();
    String::from_utf8(out).ok()
}

/// The content host a hub page points at.
pub fn content_host(html: &str) -> Option<String> {
    ORIGIN.captures(html).map(|c| c[1].trim_end_matches('/').to_string())
}

/// The suggest shard for a query: the first two letters of its last word
/// of two or more letters, as the site's own search box does it.
fn shard_key(query: &str) -> Option<String> {
    let norm: String = query.to_lowercase().chars().map(|c| if c.is_alphanumeric() { c } else { ' ' }).collect();
    let word = norm.split_whitespace().rfind(|w| w.chars().count() >= 2)?;
    let key: String = word.chars().take(2).collect();
    Some(url::form_urlencoded::byte_serialize(key.as_bytes()).collect())
}

/// `[[title, slug, poster, section, year, 0], ...]` → title → `/section/slug`.
fn parse_suggest(json: &str) -> BTreeMap<String, String> {
    let rows: Vec<Vec<serde_json::Value>> = serde_json::from_str(json).unwrap_or_default();
    rows.into_iter()
        .filter_map(|r| {
            let title = r.first()?.as_str()?;
            let slug = r.get(1)?.as_str()?.trim();
            let section = r.get(3)?.as_str()?.trim();
            (!slug.is_empty() && !section.is_empty()).then(|| (collapse_ws(title), format!("/{section}/{slug}")))
        })
        .collect()
}

/// "The Boys (2026) S05 [Ep 01-08 Completed] [ORG Hindi]" → "The Boys".
pub fn clean_title(raw: &str) -> String {
    let t = collapse_ws(raw);
    let cut = TITLE_CUT.find(&t).map(|m| &t[..m.start()]).unwrap_or(&t);
    let s = cut.trim().trim_end_matches(['-', ':', '–', ',', '.']).trim();
    if s.is_empty() {
        t.trim().to_string()
    } else {
        s.to_string()
    }
}

/// "Bachelor Point (2026) S05 [Ep 135-140 Completed]" → "Ep 135–140".
fn range_badge(raw: &str) -> Option<String> {
    let c = EP_RANGE.captures(raw)?;
    let from: u32 = c[1].parse().ok()?;
    match c.get(2).and_then(|m| m.as_str().parse::<u32>().ok()) {
        Some(to) if to > from => Some(format!("Ep {from}–{to}")),
        _ => Some(format!("Ep {from}")),
    }
}

/// The episode range a page's "Ep …" badge names.
fn ep_range(badges: &[String]) -> Option<(u32, u32)> {
    let b = badges.iter().find_map(|b| b.strip_prefix("Ep "))?;
    let mut it = b.split('–').filter_map(|n| n.trim().parse::<u32>().ok());
    let from = it.next()?;
    Some((from, it.next().unwrap_or(from)))
}

fn covers(badges: &[String], ep: u32) -> bool {
    ep_range(badges).is_some_and(|(a, b)| (a..=b).contains(&ep))
}

fn year_of(raw: &str) -> Option<u16> {
    YEAR.captures(raw).and_then(|c| c[1].parse().ok())
}

fn season_of(raw: &str) -> Option<u32> {
    SEASON.captures(raw).and_then(|c| c[1].parse().ok())
}

fn path_of(href: &str) -> String {
    url::Url::parse(href).map(|u| u.path().to_string()).unwrap_or_else(|_| href.to_string())
}

fn section_of(path: &str) -> String {
    path.trim_start_matches('/').split('/').next().unwrap_or_default().to_string()
}

fn kind_of(section: &str, label: &str) -> MediaKind {
    match section {
        "anime" => MediaKind::Anime,
        "drama" => MediaKind::AsianDrama,
        "series" => MediaKind::Series,
        "movie" => MediaKind::Movie,
        _ => {
            let l = label.to_ascii_lowercase();
            if l.contains("anime") {
                MediaKind::Anime
            } else if l.contains("drama") {
                MediaKind::AsianDrama
            } else if l.contains("series") {
                MediaKind::Series
            } else {
                MediaKind::Movie
            }
        }
    }
}

fn is_dual(lang: &str) -> bool {
    let l = lang.to_ascii_lowercase();
    l.contains("dual") || l.contains("multi")
}

pub fn parse_search(html: &str, slugs: &BTreeMap<String, String>) -> Vec<TitleSummary> {
    let doc = Html::parse_document(html);
    let mut out = Vec::new();
    for card in doc.select(&CARD) {
        let Some(href) = card.select(&CARD_LINK).next().and_then(|a| a.value().attr("href")) else { continue };
        let path = path_of(href);
        let section = section_of(&path);
        let img = card.select(&IMG).next();
        let raw = card
            .select(&CARD_TITLE)
            .next()
            .map(text_of)
            .filter(|t| !t.is_empty())
            .or_else(|| img.and_then(|i| i.value().attr("alt")).map(collapse_ws))
            .unwrap_or_default();
        if raw.is_empty() {
            continue;
        }
        let label = card.select(&TYPE).next().map(text_of).unwrap_or_default();
        let kind = kind_of(&section, &label);
        let id = slugs.get(&raw).cloned().unwrap_or(path);
        let mut s = TitleSummary::new(ProviderId::MovieLinkBd, id, clean_title(&raw), kind);
        let season = season_of(&raw).filter(|_| kind.is_episodic());
        // A later season's page carries that season's year, not the show's.
        s.year = year_of(&raw).filter(|_| season.unwrap_or(1) <= 1);
        s.poster = img
            .and_then(|i| i.value().attr("data-src").or_else(|| i.value().attr("src")))
            .filter(|u| u.starts_with("http"))
            .map(str::to_string);
        if card.value().attr("data-18") == Some("1") {
            s.badges.push("18+".into());
        }
        if let Some(sn) = season {
            s.badges.push(format!("S{sn:02}"));
            if let Some(b) = range_badge(&raw) {
                s.badges.push(b);
            }
        }
        if is_dual(&card.select(&LANGUAGE).next().map(text_of).unwrap_or_default()) {
            s.badges.push("Dual Audio".into());
        }
        out.push(s);
    }
    out
}

/// The value of a `<p class="info-line">⭐ <b>IMDb:</b> 7.8/10</p>` line.
fn info(lines: &[String], label: &str) -> Option<String> {
    lines.iter().find_map(|line| {
        let (k, v) = line.split_once(':')?;
        k.trim_end().ends_with(label).then(|| v.trim().to_string()).filter(|v| !v.is_empty())
    })
}

/// The `/file/` links of the download buttons inside `scope`.
fn files_in(scope: ElementRef<'_>, host: &str) -> Vec<(String, String)> {
    scope
        .select(&DL)
        .filter_map(|a| {
            let v = a.value();
            let rounds = v.attr("data-dr").and_then(|r| r.trim().parse().ok()).unwrap_or(0);
            let href = decode_dl(v.attr("data-dl")?, v.attr("data-ds").unwrap_or("0"), rounds)?;
            href.contains("/file/").then(|| (text_of(a), absolutize(&format!("{host}/"), &href)))
        })
        .collect()
}

/// (season, first episode, last episode) from "S05 • Episode 1" or "Episode 01-02".
fn episode_range(title: &str) -> (Option<u32>, Option<u32>, Option<u32>) {
    let Some(c) = EPISODE.captures(title) else { return (season_of(title), None, None) };
    let num = |i: usize| c.get(i).and_then(|m| m.as_str().parse().ok());
    (num(1).or_else(|| season_of(title)), num(2), num(3))
}

pub fn parse_detail(html: &str, id: &str, host: &str) -> Result<TitleDetail> {
    let doc = Html::parse_document(html);
    let has_media = doc.select(&PLAYER).next().is_some()
        || doc.select(&DL).next().is_some()
        || doc.select(&PLAIN_FILE).next().is_some();
    let raw = doc.select(&H1).map(text_of).find(|t| !t.is_empty());
    let (Some(raw), true) = (raw, has_media) else {
        // Unknown or expired tokens land on the home page.
        return Err(Error::NotFound(format!("{NAME} has no title at {id}")));
    };
    let canonical = doc
        .select(&OG_URL)
        .next()
        .and_then(|m| m.value().attr("content"))
        .map(path_of)
        .filter(|p| p.trim_matches('/').contains('/'));
    let page_id = canonical.unwrap_or_else(|| id.to_string());
    let lines: Vec<String> = doc.select(&INFO).map(text_of).collect();
    let season = season_of(&raw);
    let has_eps = doc.select(&EP_CARD).next().is_some() || doc.select(&ZIP_CARD).next().is_some();
    let kind = match kind_of(&section_of(&page_id), "") {
        MediaKind::Movie if section_of(&page_id) != "movie" && (has_eps || season.is_some()) => MediaKind::Series,
        k => k,
    };

    let mut s = TitleSummary::new(ProviderId::MovieLinkBd, page_id, clean_title(&raw), kind);
    let released = info(&lines, "Released");
    s.year = year_of(&raw).or_else(|| released.as_deref().and_then(crate::util::year_from));
    s.poster = doc.select(&OG_IMAGE).next().and_then(|m| m.value().attr("content")).map(str::to_string);
    s.rating = info(&lines, "IMDb").and_then(|r| r.split('/').next().and_then(|n| n.trim().parse().ok()));
    s.overview = doc.select(&STORY).map(text_of).find(|t| t.len() > 20);
    s.ids.imdb = doc.select(&IMDB_LINK).filter_map(|a| a.value().attr("href")).find_map(|h| {
        h.split("/title/").nth(1).and_then(|r| r.split('/').next()).and_then(ExternalIds::normalize_imdb)
    });
    let language = info(&lines, "Language").unwrap_or_default();
    if is_dual(&language) {
        s.badges.push("Dual Audio".into());
    }
    if let Some(sn) = season.filter(|_| kind.is_episodic()) {
        s.badges.push(format!("S{sn:02}"));
        if let Some(b) = range_badge(&raw) {
            s.badges.push(b);
        }
    }

    let mut d = TitleDetail::from_summary(s);
    d.genres = info(&lines, "Genre")
        .map(|g| g.split(',').map(|x| x.trim().to_string()).filter(|x| !x.is_empty()).collect())
        .unwrap_or_default();
    d.trailer = doc
        .select(&TRAILER)
        .next()
        .and_then(|t| t.value().attr("data-mlbd-trailer"))
        .filter(|v| !v.is_empty())
        .map(|v| format!("https://www.youtube.com/watch?v={v}"));
    for a in doc.select(&CAST) {
        let name = a.select(&B).next().map(text_of).unwrap_or_else(|| text_of(a));
        if name.is_empty() || d.cast.contains(&name) {
            continue;
        }
        d.extra.cast.push(Person {
            name: name.clone(),
            role: a.select(&SMALL).next().map(text_of).filter(|r| !r.is_empty()),
            photo: a.select(&IMG).next().and_then(|i| i.value().attr("src")).map(str::to_string),
        });
        d.cast.push(name);
    }
    d.extra.release_date = released
        .as_deref()
        .map(|r| r.split('(').next().unwrap_or(r).trim().to_string())
        .and_then(|r| chrono::NaiveDate::parse_from_str(&r, "%d %b %Y").ok())
        .map(|date| date.format("%Y-%m-%d").to_string());

    let mut tags = ReleaseTags::parse(&format!("{language} {}", info(&lines, "Quality").unwrap_or_default()));
    tags.multi_audio |= is_dual(&language);
    let mut links = Vec::new();
    if let Some(src) = doc.select(&PLAYER).next().and_then(|f| f.value().attr("src")) {
        links.push(HostedLink {
            label: "Stream".into(),
            url: absolutize(&format!("{host}/"), src),
            host: NAME.into(),
            tags: tags.clone(),
            episode: None,
            season: None,
            is_pack: false,
            is_stream_page: true,
        });
    }
    let mut push = |label: String, url: String, season: Option<u32>, episode: Option<u32>, is_pack: bool| {
        if links.iter().any(|l: &HostedLink| l.url == url && l.episode == episode) {
            return;
        }
        let mut t = ReleaseTags::parse(&label);
        t.merge_missing(&tags);
        t.is_pack = is_pack;
        links.push(HostedLink {
            label,
            url,
            host: NAME.into(),
            tags: t,
            episode,
            season,
            is_pack,
            is_stream_page: false,
        });
    };
    for card in doc.select(&EP_CARD) {
        let title = card.select(&EP_TITLE).next().map(text_of).unwrap_or_default();
        let (sn, from, to) = episode_range(&title);
        let Some(from) = from else { continue };
        let sn = sn.or(season).unwrap_or(1);
        let to = to.unwrap_or(from).clamp(from, from + 50);
        for (label, url) in files_in(card, host) {
            for ep in from..=to {
                push(format!("{title} · {label}"), url.clone(), Some(sn), Some(ep), false);
            }
        }
    }
    for card in doc.select(&ZIP_CARD) {
        let title = card.select(&EP_TITLE).next().map(text_of).unwrap_or_default();
        let sn = card.value().attr("data-zip-season").and_then(|v| v.trim().parse().ok()).or(season).unwrap_or(1);
        for (label, url) in files_in(card, host) {
            push(format!("{title} · {label}"), url, Some(sn), None, true);
        }
    }
    if !has_eps {
        for (label, url) in files_in(doc.root_element(), host) {
            push(label, url, None, None, false);
        }
        if doc.select(&DL).next().is_none() {
            for a in doc.select(&PLAIN_FILE) {
                if let Some(href) = a.value().attr("href") {
                    push(text_of(a), absolutize(&format!("{host}/"), href), None, None, false);
                }
            }
        }
    }

    let mut seasons: BTreeMap<u32, Vec<u32>> = BTreeMap::new();
    for l in &links {
        if let (Some(sn), Some(ep)) = (l.season, l.episode) {
            let eps = seasons.entry(sn).or_default();
            if !eps.contains(&ep) {
                eps.push(ep);
            }
        }
    }
    d.seasons = seasons
        .into_iter()
        .map(|(number, mut eps)| {
            eps.sort_unstable();
            Season {
                number,
                name: None,
                episodes: eps
                    .into_iter()
                    .map(|n| Episode {
                        season: number,
                        number: n,
                        title: None,
                        overview: None,
                        air_date: None,
                        thumbnail: None,
                        key: None,
                    })
                    .collect(),
            }
        })
        .collect();
    d.links = links;
    Ok(d)
}

/// The player page's `window.__PD2` config.
#[derive(Debug, Default, Deserialize)]
#[serde(default)]
pub struct PlayerConfig {
    pub master: Option<String>,
    pub mp4: Option<String>,
    pub langs: Option<String>,
    #[serde(deserialize_with = "crate::util::null_default")]
    pub audio: Vec<PlayerAudio>,
    #[serde(deserialize_with = "crate::util::null_default")]
    pub subs: Vec<PlayerSub>,
    #[serde(deserialize_with = "crate::util::null_default")]
    pub episodes: Vec<PlayerEpisode>,
}

#[derive(Debug, Default, Deserialize)]
#[serde(default)]
pub struct PlayerEpisode {
    pub label: Option<String>,
    pub number: serde_json::Value,
    pub num_end: serde_json::Value,
    pub season: serde_json::Value,
    pub master: Option<String>,
    pub mp4: Option<String>,
    #[serde(deserialize_with = "crate::util::null_default")]
    pub audio: Vec<PlayerAudio>,
}

#[derive(Debug, Default, Clone, Deserialize)]
#[serde(default)]
pub struct PlayerAudio {
    pub language: Option<String>,
    pub label: Option<String>,
    pub is_default: serde_json::Value,
}

#[derive(Debug, Default, Clone, Deserialize)]
#[serde(default)]
pub struct PlayerSub {
    pub label: Option<String>,
    pub lang: Option<String>,
}

/// A JSON number or numeric string.
fn num(v: &serde_json::Value) -> Option<u32> {
    v.as_u64().map(|n| n as u32).or_else(|| v.as_str().and_then(|s| s.trim().parse().ok()))
}

fn truthy(v: &serde_json::Value) -> bool {
    v.as_bool().unwrap_or_else(|| v.as_u64().is_some_and(|n| n > 0))
}

pub fn player_config(html: &str) -> Option<PlayerConfig> {
    let start = html.find("window.__PD2")?;
    let rest = &html[start..];
    let json = &rest[rest.find('{')?..];
    // Read exactly one JSON value; whatever follows it is ignored.
    serde_json::Deserializer::from_str(json).into_iter::<PlayerConfig>().next()?.ok()
}

fn non_empty(s: &Option<String>) -> Option<String> {
    s.as_deref().map(str::trim).filter(|u| u.starts_with("http")).map(str::to_string)
}

/// The HLS stream and MP4 copy the player has for the target.
pub fn stream_sources(cfg: &PlayerConfig, target: Target, page_tags: &ReleaseTags) -> Vec<Source> {
    let films = cfg.episodes.iter().all(|e| num(&e.number).unwrap_or(0) == 0);
    let episode = match target {
        Target::Episode { season, episode } if !films => {
            let hit = cfg.episodes.iter().find(|e| {
                let n = num(&e.number).unwrap_or(0);
                let end = num(&e.num_end).unwrap_or(n).max(n);
                let s = num(&e.season).unwrap_or(0);
                n > 0 && (s == 0 || s == season) && (n..=end).contains(&episode)
            });
            match hit {
                Some(e) => Some(e),
                None => return Vec::new(),
            }
        }
        Target::Season { .. } => return Vec::new(),
        _ => None,
    };
    let first = cfg.episodes.first();
    let (master, mp4, audio, label) = match episode {
        Some(e) => (non_empty(&e.master), non_empty(&e.mp4), e.audio.clone(), e.label.clone()),
        None => (
            non_empty(&cfg.master).or_else(|| first.and_then(|e| non_empty(&e.master))),
            non_empty(&cfg.mp4).or_else(|| first.and_then(|e| non_empty(&e.mp4))),
            if cfg.audio.is_empty() { first.map(|e| e.audio.clone()).unwrap_or_default() } else { cfg.audio.clone() },
            None,
        ),
    };

    let langs = cfg.langs.clone().unwrap_or_default();
    let mut tags = ReleaseTags::parse(&langs);
    tags.merge_missing(page_tags);
    tags.multi_audio |= is_dual(&langs) || audio.len() >= 2;
    tags.is_pack = false;
    for a in &audio {
        if let Some(l) = a.language.as_deref().filter(|l| !l.is_empty()) {
            if !tags.languages.iter().any(|x| x == l) {
                tags.languages.push(l.to_string());
            }
        }
    }
    let tracks: Vec<Track> = audio
        .iter()
        .map(|a| Track {
            lang: a.language.clone().filter(|l| !l.is_empty()),
            label: a.label.clone().or_else(|| a.language.clone()).unwrap_or_default(),
            url: None,
            default: truthy(&a.is_default),
        })
        .collect();
    let subtitles: Vec<Track> = cfg
        .subs
        .iter()
        .map(|s| Track {
            lang: s.lang.clone().filter(|l| !l.is_empty()),
            label: s.label.clone().or_else(|| s.lang.clone()).unwrap_or_default(),
            url: None,
            default: false,
        })
        .collect();
    let what = label.map(|l| format!(" · {l}")).unwrap_or_default();
    let langs = if langs.is_empty() { String::new() } else { format!(" · {langs}") };

    let mut out = Vec::new();
    for (url, kind) in [(master, "HLS"), (mp4, "MP4")] {
        let Some(url) = url else { continue };
        let mut s = Source::new(ProviderId::MovieLinkBd, NAME, format!("{NAME} stream ({kind}){what}{langs}"), url);
        if kind == "HLS" {
            s.format = StreamFormat::Hls;
        }
        s.tags = tags.clone();
        s.audio = tracks.clone();
        s.subtitles = subtitles.clone();
        out.push(s);
    }
    out
}

/// What a `/file/` page says about its file, and its mirror pages.
#[derive(Debug, Default)]
pub struct FilePage {
    pub filename: Option<String>,
    pub size: Option<String>,
    pub mirrors: Vec<String>,
}

pub fn parse_file_page(html: &str) -> FilePage {
    let doc = Html::parse_document(html);
    let filename = doc
        .select(&TITLE)
        .next()
        .map(text_of)
        .map(|t| t.trim_start_matches("MovieLinkBD.com - ").trim().to_string())
        .filter(|t| !t.is_empty() && t.contains('.'));
    let size = doc.select(&FILE_META).map(text_of).find(|t| parse_size(t).is_some());
    let mut mirrors: Vec<String> = Vec::new();
    for a in doc.select(&MIRROR) {
        let host = a.value().attr("data-host").unwrap_or_default().to_ascii_lowercase();
        let label = text_of(a).to_ascii_lowercase();
        if host.contains("telegram") || label.contains("telegram") {
            continue;
        }
        if let Some(href) = a.value().attr("href") {
            if !mirrors.iter().any(|m| m == href) {
                mirrors.push(href.to_string());
            }
        }
    }
    FilePage { filename, size, mirrors }
}

fn is_file_link(url: &str) -> bool {
    let host = host_of(url);
    url.starts_with("https://") && !host.is_empty() && !NOT_FILES.iter().any(|n| host.contains(n))
}

/// The plain file links on a mirror page.
pub fn direct_links(html: &str) -> Vec<String> {
    let doc = Html::parse_document(html);
    let mut out: Vec<String> = Vec::new();
    for a in doc.select(&EXT_LINK) {
        let Some(href) = a.value().attr("href") else { continue };
        if is_file_link(href) && !out.iter().any(|x| x == href) {
            out.push(href.to_string());
        }
    }
    out
}

/// The `/go/` paths behind a mirror page's XOR-coded buttons.
pub fn go_paths(html: &str, key: &str) -> Vec<String> {
    let doc = Html::parse_document(html);
    let mut out: Vec<String> = Vec::new();
    for a in doc.select(&GO_LINK) {
        let Some(code) = a.value().attr("data-g") else { continue };
        let Some(path) = b64_decode(code).map(|b| xor(&b, key.as_bytes())).and_then(|b| String::from_utf8(b).ok())
        else {
            continue;
        };
        if path.starts_with("/go/") && !out.contains(&path) {
            out.push(path);
        }
    }
    out
}

/// A short name for the server a file link is on.
fn server_name(url: &str) -> &'static str {
    let host = host_of(url);
    if host.ends_with("r2.cloudflarestorage.com") {
        let path = url.split('?').next().unwrap_or(url);
        if path.ends_with(".mp4") {
            "R2 MP4"
        } else {
            "R2"
        }
    } else if host.contains("fsl") {
        "FSL"
    } else if host.contains("googleusercontent") {
        "Google"
    } else {
        "Mirror"
    }
}

/// When a presigned S3/R2 link stops working (`X-Amz-Date` + `X-Amz-Expires`).
fn amz_expiry(url: &str) -> Option<i64> {
    let u = url::Url::parse(url).ok()?;
    let q: BTreeMap<String, String> = u.query_pairs().map(|(k, v)| (k.into_owned(), v.into_owned())).collect();
    let date = chrono::NaiveDateTime::parse_from_str(q.get("X-Amz-Date")?, "%Y%m%dT%H%M%SZ").ok()?;
    let secs: i64 = q.get("X-Amz-Expires")?.parse().ok()?;
    Some(date.and_utc().timestamp() + secs)
}

#[async_trait]
impl Provider for MovieLinkBd {
    fn id(&self) -> ProviderId {
        ProviderId::MovieLinkBd
    }

    fn kinds(&self) -> &'static [MediaKind] {
        &[MediaKind::Movie, MediaKind::Series, MediaKind::Anime, MediaKind::AsianDrama]
    }

    async fn search(&self, query: &str) -> Result<Vec<TitleSummary>> {
        let key = format!("mlbd:search:{}", query.trim().to_lowercase());
        if let Some(hit) = self.ctx.cache.get::<Vec<TitleSummary>>(&key).await {
            return Ok(hit);
        }
        let q: String = url::form_urlencoded::byte_serialize(query.trim().as_bytes()).collect();
        let path = format!("search?q={q}");
        let (html, slugs) = tokio::join!(self.page(&path), self.slugs(query));
        let found = parse_search(&html?, &slugs);
        self.ctx.cache.put(&key, &found, ttl::SEARCH).await;
        Ok(found)
    }

    async fn detail(&self, id: &str) -> Result<TitleDetail> {
        let key = format!("mlbd:detail:{id}");
        if let Some(d) = self.ctx.cache.get::<TitleDetail>(&key).await {
            return Ok(d);
        }
        let host = self.host().await?;
        let html = self.page(id).await?;
        let d = parse_detail(&html, id, &host)?;
        // The file and player tokens on the page don't last, so neither does this.
        self.ctx.cache.put(&key, &d, ttl::SOURCES).await;
        Ok(d)
    }

    async fn sources(&self, detail: &TitleDetail, target: Target, _mode: AudioMode) -> Result<Vec<Source>> {
        let moved = self.season_detail(detail, target).await;
        let detail = moved.as_ref().unwrap_or(detail);
        let files: Vec<&HostedLink> = detail.links.iter().filter(|l| !l.is_stream_page).collect();
        let film_like = !files.iter().any(|l| l.episode.is_some() || l.is_pack);
        let wanted: Vec<&HostedLink> = files
            .into_iter()
            .filter(|l| match target {
                Target::Movie => !l.is_pack && l.episode.is_none(),
                // A one-file title (an anime film) answers for its "episode 1".
                Target::Episode { season, episode } if film_like => season <= 1 && episode <= 1,
                Target::Episode { season, episode } => l.season == Some(season) && l.episode == Some(episode),
                Target::Season { season } => l.is_pack && l.season == Some(season),
            })
            .collect();

        let mut out: Vec<Source> = Vec::new();
        let mut last_err = None;
        if let Some(player) = detail.links.iter().find(|l| l.is_stream_page) {
            let stream_target = match target {
                Target::Episode { .. } if film_like => Target::Movie,
                t => t,
            };
            match self.streams(player, stream_target).await {
                Ok(s) => out.extend(s),
                Err(e) => {
                    tracing::debug!("movielinkbd stream failed: {e}");
                    last_err = Some(e);
                }
            }
        }

        let futs: Vec<_> = wanted.into_iter().map(|l| self.resolve_file(l)).collect();
        let results: Vec<Result<Vec<Source>>> = stream::iter(futs).buffer_unordered(3).collect().await;
        for r in results {
            match r {
                Ok(list) => {
                    for s in list {
                        if !out.iter().any(|x| x.url == s.url) {
                            out.push(s);
                        }
                    }
                }
                Err(e) => {
                    tracing::debug!("movielinkbd file failed: {e}");
                    last_err = Some(e);
                }
            }
        }
        if out.is_empty() {
            return Err(last_err.unwrap_or_else(|| Error::NotFound(format!("{NAME} has nothing for {target:?}"))));
        }
        Ok(out)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn download_links_decode() {
        let href = decode_dl(
            "FHPcj+oTCKNaBcIdDa+pTULG7YhElsii5iIM+XVhJtEqP+bBjcJ6fjJkf2Og6rMdvAQeRZ/iJJ/fywDIrUMlavSxDyoTPiC3E019Xpmww/MTC667CclW/ld3Z9j97OQOYeheGSqNtRw=",
            "adb7e779",
            300,
        );
        assert_eq!(
            href.as_deref(),
            Some("/file/BCZ0Z2nj4YN9GTd3N5qfmkalYJNJF5UNKmqzJCqfA62cEu-0eRq_8uZCova4Qsy-FMPx1M9WYwW7ENrxCmy9t_ZnQ5DTXU5D4Q")
        );
    }

    #[test]
    fn go_buttons_decode() {
        let html = r#"<a class="dlh-cta green" href="dl" data-g="GwVeSVUAUjkZUw">GP</a>"#;
        assert_eq!(go_paths(html, "4b1f"), vec!["/go/abc_-1".to_string()]);
    }

    #[test]
    fn titles_clean() {
        assert_eq!(clean_title("The Boys (2026) S05 [Ep 01-08 Completed] [ORG Hindi]"), "The Boys");
        assert_eq!(clean_title("Dune: Part Two (2024)-Full HD"), "Dune: Part Two");
        assert_eq!(clean_title("Dune (1984) Hindi ORG"), "Dune");
        assert_eq!(year_of("Dune (1984) Hindi ORG"), Some(1984));
        assert_eq!(season_of("The Boys (2026) S05 [Ep 01-08]"), Some(5));
        assert_eq!(episode_range("S05 • Episode 1"), (Some(5), Some(1), None));
        assert_eq!(episode_range("Episode 01-02 Added"), (None, Some(1), Some(2)));
        let b = range_badge("Bachelor Point (2026) S05 [Ep 135-140 Completed]").unwrap();
        assert_eq!(b, "Ep 135–140");
        assert!(covers(std::slice::from_ref(&b), 137) && !covers(std::slice::from_ref(&b), 134));
        assert_eq!(range_badge("Dune (2021)"), None);
    }

    #[test]
    fn hub_and_suggest() {
        let hub = r#"<body data-mlbd-suggest-origin="https://zgspwt.movielinkbd.de/">"#;
        assert_eq!(content_host(hub).as_deref(), Some("https://zgspwt.movielinkbd.de"));
        assert_eq!(shard_key("the boys").as_deref(), Some("bo"));
        assert_eq!(shard_key("a"), None);
        let map = parse_suggest(r#"[["Dune (2021)","dune-2021","https://p.jpg","movie","2021",0]]"#);
        assert_eq!(map.get("Dune (2021)").map(String::as_str), Some("/movie/dune-2021"));
    }

    #[test]
    fn search_cards() {
        let html = r#"<div class="movie-card" data-18="0"><div class="image-container"><a href="/movie/mKs_tok1">
            <img data-src="https://img.movielinkapp.com/a.jpg" alt="Dune (2021)"></a>
            <span class="language">Dual [Hindi&ndash;English]</span><span class="type type-movie">Movie</span></div>
            <div class="content"><a href="/movie/mKs_tok1" class="title">Dune (2021)</a></div></div>
            <div class="movie-card" data-18="0"><div class="image-container"><a href="/series/mKs_tok2"><img alt="x"></a>
            <span class="type type-series">Series</span></div>
            <div class="content"><a href="/series/mKs_tok2" class="title">The Boys (2026) S05 [Ep 01-08 Completed]</a></div></div>"#;
        let mut slugs = BTreeMap::new();
        slugs.insert("Dune (2021)".to_string(), "/movie/dune-2021".to_string());
        let r = parse_search(html, &slugs);
        assert_eq!(r.len(), 2);
        assert_eq!(r[0].origin.id, "/movie/dune-2021");
        assert_eq!(r[0].year, Some(2021));
        assert!(r[0].badges.contains(&"Dual Audio".to_string()));
        assert_eq!(r[1].origin.id, "/series/mKs_tok2");
        assert_eq!(r[1].kind, MediaKind::Series);
        assert_eq!(r[1].name, "The Boys");
        assert_eq!(r[1].year, None, "a later season's year isn't the show's");
        assert!(r[1].badges.contains(&"S05".to_string()));
    }

    #[test]
    fn detail_movie_and_series() {
        let host = "https://zgspwt.movielinkbd.de";
        let movie = r#"<meta property="og:url" content="https://zgspwt.movielinkbd.de/movie/dune-2021">
            <meta property="og:image" content="https://img.movielinkapp.com/p.jpg"><h1>Dune (2021)</h1>
            <p class="info-line">⭐ <b>IMDb:</b> 7.8/10</p><p class="info-line">🎬 <b>Genre:</b> Adventure, Sci-Fi</p>
            <p class="info-line">🗣️ <b>Language:</b> Dual [Hindi–English]</p>
            <p class="info-line">📅 <b>Released:</b> 15 Sep 2021 (United States of America)</p>
            <a class="mlbd-cast__p" href="/cast/timothee-chalamet"><img src="https://image.tmdb.org/a.jpg"><b>Timothée Chalamet</b><small>Paul Atreides</small></a>
            <p class="story-text">Paul Atreides travels to the most dangerous planet in the universe.</p>
            <iframe id="mlbdHdFrame" src="/p/TOKEN"></iframe>
            <a href="/" data-dl="FHPcj+oTCKNaBcIdDa+pTULG7YhElsii5iIM+XVhJtEqP+bBjcJ6fjJkf2Og6rMdvAQeRZ/iJJ/fywDIrUMlavSxDyoTPiC3E019Xpmww/MTC667CclW/ld3Z9j97OQOYeheGSqNtRw=" data-ds="adb7e779" data-dr="300"><b>Download [480p • 636 MB]</b></a>"#;
        let d = parse_detail(movie, "/movie/mKs_tok", host).unwrap();
        assert_eq!(d.summary.origin.id, "/movie/dune-2021");
        assert_eq!(d.summary.name, "Dune");
        assert_eq!(d.summary.year, Some(2021));
        assert_eq!(d.summary.rating, Some(7.8));
        assert_eq!(d.genres, vec!["Adventure", "Sci-Fi"]);
        assert_eq!(d.cast, vec!["Timothée Chalamet"]);
        assert_eq!(d.extra.release_date.as_deref(), Some("2021-09-15"));
        assert_eq!(d.links.len(), 2);
        assert!(d.links[0].is_stream_page && d.links[0].url == format!("{host}/p/TOKEN"));
        let f = &d.links[1];
        assert!(f.url.starts_with(&format!("{host}/file/")));
        assert_eq!(f.tags.resolution, Some(480));
        assert!(f.episode.is_none() && !f.is_pack);

        let series = r#"<h1>The Boys (2026) S05 [Ep 01-08 Completed]</h1><iframe id="mlbdHdFrame" src="/p/T"></iframe>
            <div id="mlbdSeasonZipDownloads"><div class="mlbd-zip-card" data-zip-season=""><div class="card-body">
              <h5 class="mlbd-episode-title">Episode 01-02 Added</h5>
              <a href="/" data-dl="FHPcj+oTCKNaBcIdDa+pTULG7YhElsii5iIM+XVhJtEqP+bBjcJ6fjJkf2Og6rMdvAQeRZ/iJJ/fywDIrUMlavSxDyoTPiC3E019Xpmww/MTC667CclW/ld3Z9j97OQOYeheGSqNtRw=" data-ds="adb7e779" data-dr="300">Download ZIP [720p • 1.3 GB]</a></div></div></div>
            <div id="mlbdEpisodeDownloads"><div class="card-body"><h5 class="mlbd-episode-title">S05 • Episode 1</h5>
              <a href="/" data-dl="FHPcj+oTCKNaBcIdDa+pTULG7YhElsii5iIM+XVhJtEqP+bBjcJ6fjJkf2Og6rMdvAQeRZ/iJJ/fywDIrUMlavSxDyoTPiC3E019Xpmww/MTC667CclW/ld3Z9j97OQOYeheGSqNtRw=" data-ds="adb7e779" data-dr="300">Download [720p • 703 MB]</a></div></div>"#;
        let d = parse_detail(series, "/series/the-boys-s5", host).unwrap();
        assert_eq!(d.summary.kind, MediaKind::Series);
        assert_eq!(d.summary.name, "The Boys");
        let ep = d.links.iter().find(|l| l.episode == Some(1)).unwrap();
        assert_eq!(ep.season, Some(5));
        let pack = d.links.iter().find(|l| l.is_pack).unwrap();
        assert_eq!(pack.season, Some(5), "a zip without its own season takes the page's");
        assert_eq!(d.seasons.len(), 1);
        assert_eq!(d.seasons[0].number, 5);

        assert!(parse_detail("<h1>Home</h1>", "/movie/mKs_bad", host).is_err(), "the home page isn't a title");
    }

    #[test]
    fn player_streams() {
        let html = r#"<script>window.__PD2 = {"master":"https://hls.example/m/a","notready":0,"title":"The Boys (2026)",
            "langs":"Dual [Hindi–English]","audio":[],"subs":[{"label":"English","lang":"en","url":"x"}],
            "episodes":[{"label":"Season 5 Episode 1","number":1,"num_end":1,"season":5,"master":"https://hls.example/m/e1",
              "mp4":"https://fsl.example/p/e1","audio":[{"language":"hi","label":"Hindi","is_default":true},{"language":"en","label":"English","is_default":false}]},
             {"label":"Season 5 Episode 2","number":2,"num_end":2,"season":5,"master":"https://hls.example/m/e2","mp4":"","audio":[]}],
            "mp4":""};</script>"#;
        let cfg = player_config(html).unwrap();
        let s = stream_sources(&cfg, Target::Episode { season: 5, episode: 1 }, &ReleaseTags::default());
        assert_eq!(s.len(), 2);
        assert_eq!(s[0].url, "https://hls.example/m/e1");
        assert_eq!(s[0].format, StreamFormat::Hls);
        assert_eq!(s[0].audio.len(), 2);
        assert!(s[0].tags.languages.iter().any(|l| l == "hi"));
        assert_eq!(stream_sources(&cfg, Target::Episode { season: 5, episode: 2 }, &ReleaseTags::default()).len(), 1);
        assert!(stream_sources(&cfg, Target::Episode { season: 5, episode: 9 }, &ReleaseTags::default()).is_empty());
        assert!(stream_sources(&cfg, Target::Season { season: 5 }, &ReleaseTags::default()).is_empty());
    }

    #[test]
    fn file_and_mirror_pages() {
        let file = r#"<title>MovieLinkBD.com - Dune.2021.720p.Dual[Hindi-English].AAC.BluRay.HEVC.h265.ESub.mkv</title>
            <div class="dlh-meta"><span>920.63 MB</span><span>720P</span></div>
            <a href="/file/A" data-host="oneclick">One Click</a><a href="/file/B" data-host="mp4-entry">MP4</a>
            <a href="/file/C" data-host="telegram">Telegram</a><a href="/file/A" data-host="oneclick">again</a>"#;
        let p = parse_file_page(file);
        assert_eq!(p.filename.as_deref(), Some("Dune.2021.720p.Dual[Hindi-English].AAC.BluRay.HEVC.h265.ESub.mkv"));
        assert!(parse_size(p.size.as_deref().unwrap()).is_some());
        assert_eq!(p.mirrors, vec!["/file/A", "/file/B"]);

        let leaf = r#"<a href="https://abc.r2.cloudflarestorage.com/movielinkbd/media/x/main?X-Amz-Date=20261205T060000Z&amp;X-Amz-Expires=172800">Fast</a>
            <a href="https://fsl-cdn.movielinkbdcdn1.workers.dev/d/tok">FSL</a><a href="https://movielinkbd.com/">Home</a>
            <a href="https://t.me/+abc">Join</a><a href="https://cdnjs.cloudflare.com/x.css">css</a>"#;
        let links = direct_links(leaf);
        assert_eq!(links.len(), 2);
        assert_eq!(server_name(&links[0]), "R2");
        assert_eq!(server_name(&links[1]), "FSL");
        assert_eq!(amz_expiry(&links[0]), Some(1_796_450_400 + 172_800));
    }
}
