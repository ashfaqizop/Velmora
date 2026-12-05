//! Live health checks run daily in CI. A failing *critical* check exits 1 and
//! the workflow opens an issue, so a site change is caught before users see it.

use std::future::Future;
use std::time::Instant;

use serde::Serialize;
use universeapi::model::{AudioMode, ExternalIds, MediaKind, ProviderId, ProviderRef, Target, TitleSummary};
use universeapi::providers::hdhub::HdHub;
use universeapi::Engine;

#[derive(Debug, Serialize)]
pub struct Check {
    pub name: String,
    pub critical: bool,
    pub ok: bool,
    pub millis: u128,
    pub detail: String,
}

#[derive(Debug, Default, Serialize)]
pub struct SmokeReport {
    pub checks: Vec<Check>,
}

impl SmokeReport {
    pub fn critical_failures(&self) -> usize {
        self.checks.iter().filter(|c| c.critical && !c.ok).count()
    }
}

async fn check<Fut>(report: &mut SmokeReport, name: &str, critical: bool, fut: Fut)
where
    Fut: Future<Output = anyhow::Result<String>>,
{
    let t = Instant::now();
    let (ok, detail) = match fut.await {
        Ok(d) => (true, d),
        Err(e) => (false, format!("{e:#}")),
    };
    report.checks.push(Check { name: name.into(), critical, ok, millis: t.elapsed().as_millis(), detail });
}

fn ensure(cond: bool, msg: impl Into<String>) -> anyhow::Result<()> {
    if cond {
        Ok(())
    } else {
        Err(anyhow::anyhow!(msg.into()))
    }
}

pub async fn run(engine: &Engine) -> SmokeReport {
    let mut r = SmokeReport::default();

    // The published config branch must always parse with this engine build;
    // a bad edit there fails the daily run before users launch the app.
    check(&mut r, "registry: published config parses", true, async {
        let text = engine.ctx().http.get_text(universeapi::config::REGISTRY_URL, &[]).await?;
        let reg = universeapi::Registry::from_json_over_defaults(&text)?;
        let hd = reg.mirror(ProviderId::HdHub).unwrap_or_default().to_string();
        anyhow::Ok(format!("version {}, {} mirror lists, HDHub {hd}", reg.version, reg.mirrors.len()))
    })
    .await;
    let hd = HdHub::new(engine.ctx().clone());

    // ── HDHub (custom API) ─────────────────────────────────────────────
    check(&mut r, "hdhub: live mirror", true, async {
        let m = hd.mirror().await?;
        ensure(m.starts_with("http"), "no mirror")?;
        anyhow::Ok(m)
    })
    .await;

    check(&mut r, "hdhub: typesense search", true, async {
        let hits = engine.provider(ProviderId::HdHub).unwrap().search("avengers").await?;
        ensure(!hits.is_empty(), "0 hits")?;
        anyhow::Ok(format!("{} hits, first: {}", hits.len(), hits[0].name))
    })
    .await;

    let mut latest: Vec<TitleSummary> = Vec::new();
    check(&mut r, "hdhub: latest listing", true, async {
        let (items, pages) = hd.listing("", 1).await?;
        ensure(items.len() >= 10, format!("only {} items", items.len()))?;
        latest = items.clone();
        anyhow::Ok(format!("{} items, {pages} pages", items.len()))
    })
    .await;

    let movie = latest.iter().find(|t| t.kind == MediaKind::Movie).cloned();
    let series = latest.iter().find(|t| t.kind == MediaKind::Series).cloned();

    if let Some(m) = movie.clone() {
        check(&mut r, "hdhub: movie detail + links", true, async {
            let d = engine.detail(&m.origin).await?;
            ensure(!d.links.is_empty(), "no download links parsed")?;
            anyhow::Ok(format!("{} — {} links, genres {:?}", d.summary.name, d.links.len(), d.genres))
        })
        .await;
        check(&mut r, "hdhub: movie sources verified", true, async {
            let rep = engine.sources(&m, Target::Movie, AudioMode::Sub).await;
            let ok = rep.sources.iter().filter(|s| s.verified == Some(true)).count();
            ensure(ok > 0, format!("0 verified of {} (errors: {:?})", rep.sources.len(), rep.errors))?;
            let hosts: Vec<_> = rep.sources.iter().map(|s| s.host.as_str()).collect();
            anyhow::Ok(format!("{ok} verified; hosts {hosts:?}"))
        })
        .await;
    }
    if let Some(s) = series.clone() {
        check(&mut r, "hdhub: series episode sources", false, async {
            let d = engine.detail(&s.origin).await?;
            let ep = d.seasons.first().and_then(|se| se.episodes.first()).map(|e| (e.season, e.number));
            let target = ep.map(|(se, e)| Target::Episode { season: se, episode: e }).unwrap_or(Target::Season { season: 1 });
            let rep = engine.sources(&s, target, AudioMode::Sub).await;
            let ok = rep.sources.iter().filter(|x| x.verified == Some(true)).count();
            ensure(ok > 0, format!("0 verified for {:?} of {}", target, d.summary.name))?;
            anyhow::Ok(format!("{} {:?}: {ok} verified", d.summary.name, target))
        })
        .await;
    }

    // ── MovieBox ───────────────────────────────────────────────────────
    let mb = engine.provider(ProviderId::MovieBox).unwrap();
    let mut mb_movie: Option<TitleSummary> = None;
    check(&mut r, "moviebox: signed login + search", true, async {
        let hits = mb.search("the batman").await?;
        ensure(!hits.is_empty(), "0 hits")?;
        mb_movie = hits.iter().find(|h| h.kind == MediaKind::Movie).cloned();
        anyhow::Ok(format!("{} hits, first: {} ({:?})", hits.len(), hits[0].name, hits[0].year))
    })
    .await;

    if let Some(m) = mb_movie.clone() {
        check(&mut r, "moviebox: movie sources verified", true, async {
            let d = mb.detail(&m.origin.id).await?;
            let mut src = mb.sources(&d, Target::Movie, AudioMode::Sub).await?;
            engine.verify(&mut src).await;
            let ok: Vec<_> = src.iter().filter(|s| s.verified == Some(true)).collect();
            ensure(!ok.is_empty(), format!("0 verified of {}", src.len()))?;
            let subs = src.iter().map(|s| s.subtitles.len()).max().unwrap_or(0);
            let kinds: Vec<String> = ok.iter().map(|s| format!("{:?}/{:?}", s.format, s.tags.resolution)).collect();
            anyhow::Ok(format!("{} — {} verified {:?}, {subs} subtitle tracks", d.summary.name, ok.len(), kinds))
        })
        .await;
    }

    check(&mut r, "moviebox: series episode (files or members-only gate)", true, async {
        let hits = mb.search("breaking bad").await?;
        let show = hits.iter().find(|h| h.kind.is_episodic()).ok_or_else(|| anyhow::anyhow!("no series hit"))?;
        let d = mb.detail(&show.origin.id).await?;
        ensure(!d.seasons.is_empty(), "no seasons parsed")?;
        match mb.sources(&d, Target::Episode { season: 1, episode: 1 }, AudioMode::Sub).await {
            Ok(mut src) => {
                engine.verify(&mut src).await;
                let ok = src.iter().filter(|s| s.verified == Some(true)).count();
                ensure(ok > 0, format!("0 verified of {}", src.len()))?;
                anyhow::Ok(format!("{} — {} seasons, S1E1 {ok} verified", d.summary.name, d.seasons.len()))
            }
            // Members-only series are expected; the engine falls through to other providers.
            Err(universeapi::Error::NotFound(m)) if m == universeapi::providers::moviebox::MEMBERS_ONLY => {
                anyhow::Ok(format!("{} — members-only on MovieBox, handled", d.summary.name))
            }
            Err(e) => Err(e.into()),
        }
    })
    .await;

    check(&mut r, "engine: series episode across providers", true, async {
        let hits = engine.search("breaking bad").await;
        let show = hits.iter().find(|h| h.kind.is_episodic()).ok_or_else(|| anyhow::anyhow!("no series hit"))?;
        let rep = engine.sources(show, Target::Episode { season: 1, episode: 1 }, AudioMode::Sub).await;
        let best = rep.sources.first().ok_or_else(|| anyhow::anyhow!("no sources at all: {:?}", rep.errors))?;
        let providers: std::collections::BTreeSet<String> = rep.sources.iter().map(|s| s.provider.to_string()).collect();
        anyhow::Ok(format!("{} sources from {providers:?}; best {} {} {:?}", rep.sources.len(), best.provider, best.host, best.tags.resolution))
    })
    .await;

    // ── MovieLinkBD (hub → content host, coded download buttons) ──────
    let ml = engine.provider(ProviderId::MovieLinkBd).unwrap();
    check(&mut r, "movielinkbd: search + detail + sources", false, async {
        let hits = ml.search("dune").await?;
        let m = hits.iter().find(|h| h.kind == MediaKind::Movie).ok_or_else(|| anyhow::anyhow!("no movie hit"))?;
        let d = ml.detail(&m.origin.id).await?;
        ensure(d.links.iter().any(|l| !l.is_stream_page), "no download links decoded")?;
        let sources = ml.sources(&d, Target::Movie, AudioMode::Sub).await?;
        let hosts: std::collections::BTreeSet<&str> = sources.iter().map(|s| s.host.as_str()).collect();
        let name = format!("{} ({:?}) at {}", d.summary.name, d.summary.year, d.summary.origin.id);
        anyhow::Ok(format!("{name}: {} sources from {hosts:?}", sources.len()))
    })
    .await;

    // ── 4KHDHub + GreenMotors (no browser) ─────────────────────────────
    let fk = engine.provider(ProviderId::FourKHdHub).unwrap();
    let mut fk_movie: Option<TitleSummary> = None;
    check(&mut r, "4khdhub: search + detail links", true, async {
        let hits = fk.search("dune").await?;
        let m = hits.iter().find(|h| h.kind == MediaKind::Movie).ok_or_else(|| anyhow::anyhow!("no movie hit"))?;
        let d = fk.detail(&m.origin.id).await?;
        ensure(!d.links.is_empty(), "no download links parsed")?;
        fk_movie = Some(m.clone());
        anyhow::Ok(format!("{} ({:?}) — {} links", d.summary.name, d.summary.year, d.links.len()))
    })
    .await;

    if let Some(m) = fk_movie.clone() {
        check(&mut r, "greenmotors: gate decoded over HTTP", true, async {
            let d = fk.detail(&m.origin.id).await?;
            let gate = d
                .links
                .iter()
                .find(|l| l.host == "GreenMotors")
                .ok_or_else(|| anyhow::anyhow!("no GreenMotors link on page"))?;
            let html = engine.ctx().http.get_text(&gate.url, &[]).await?;
            let target = universeapi::resolvers::greenmotors_decode(&html).ok_or_else(|| anyhow::anyhow!("gate not decodable"))?;
            anyhow::Ok(target)
        })
        .await;

        check(&mut r, "4khdhub: movie sources verified", false, async {
            let d = fk.detail(&m.origin.id).await?;
            let mut src = fk.sources(&d, Target::Movie, AudioMode::Sub).await?;
            engine.verify(&mut src).await;
            let ok = src.iter().filter(|s| s.verified == Some(true)).count();
            ensure(ok > 0, format!("0 verified of {}", src.len()))?;
            let hosts: Vec<_> = src.iter().filter(|s| s.verified == Some(true)).map(|s| s.host.as_str()).collect();
            anyhow::Ok(format!("{ok} verified; {hosts:?}"))
        })
        .await;
    }

    // ── Dramachi ───────────────────────────────────────────────────────
    check(&mut r, "dramachi: search → episode → CDN file", false, async {
        let p = engine.provider(ProviderId::Dramachi).unwrap();
        let hits = p.search("queen of tears").await?;
        let t = hits.first().ok_or_else(|| anyhow::anyhow!("0 hits"))?;
        let d = p.detail(&t.origin.id).await?;
        let eps = d.seasons.first().map(|s| s.episodes.len()).unwrap_or(0);
        ensure(eps > 0, "no episodes")?;
        let mut src = p.sources(&d, Target::Episode { season: 1, episode: 1 }, AudioMode::Sub).await?;
        engine.verify(&mut src).await;
        let ok = src.iter().filter(|s| s.verified == Some(true)).count();
        ensure(ok > 0, format!("0 verified of {}", src.len()))?;
        anyhow::Ok(format!("{} — {eps} eps, S1E1 {ok} verified ({})", d.summary.name, src.iter().map(|s| s.label.as_str()).collect::<Vec<_>>().join(" | ")))
    })
    .await;

    // ── French sources ─────────────────────────────────────────────────
    check(&mut r, "anime-sama: search → season → VOSTFR player", false, async {
        let p = engine.provider(ProviderId::AnimeSama).unwrap();
        let hits = p.search("frieren").await?;
        let t = hits.first().ok_or_else(|| anyhow::anyhow!("0 hits"))?;
        let d = p.detail(&t.origin.id).await?;
        ensure(!d.seasons.is_empty(), "no seasons")?;
        let mut src = p.sources(&d, Target::Episode { season: 1, episode: 1 }, AudioMode::Sub).await?;
        engine.verify(&mut src).await;
        let ok: Vec<_> = src.iter().filter(|s| s.verified == Some(true)).map(|s| s.host.clone()).collect();
        ensure(!ok.is_empty(), format!("0 verified of {}", src.len()))?;
        anyhow::Ok(format!("{} — {} seasons; verified {ok:?}", d.summary.name, d.seasons.len()))
    })
    .await;

    check(&mut r, "french-stream: movie players", false, async {
        let p = engine.provider(ProviderId::FrenchStream).unwrap();
        let hits = p.search("dune").await?;
        let m = hits.iter().find(|h| h.kind == MediaKind::Movie).ok_or_else(|| anyhow::anyhow!("no movie hit"))?;
        let d = p.detail(&m.origin.id).await?;
        let mut src = p.sources(&d, Target::Movie, AudioMode::Dub).await?;
        engine.verify(&mut src).await;
        let ok: Vec<_> = src.iter().filter(|s| s.verified == Some(true)).map(|s| s.label.clone()).collect();
        ensure(!ok.is_empty(), format!("0 verified of {}", src.len()))?;
        anyhow::Ok(format!("{} ({:?}) — verified {ok:?}", d.summary.name, m.year))
    })
    .await;

    check(&mut r, "coflix: movie players", false, async {
        let p = engine.provider(ProviderId::Coflix).unwrap();
        let hits = p.search("dune").await?;
        let m = hits.iter().find(|h| h.kind == MediaKind::Movie).ok_or_else(|| anyhow::anyhow!("no movie hit"))?;
        let d = p.detail(&m.origin.id).await?;
        let mut src = p.sources(&d, Target::Movie, AudioMode::Dub).await?;
        engine.verify(&mut src).await;
        let ok: Vec<_> = src.iter().filter(|s| s.verified == Some(true)).map(|s| s.host.clone()).collect();
        ensure(!ok.is_empty(), format!("0 verified of {}", src.len()))?;
        anyhow::Ok(format!("{} — verified {ok:?}", d.summary.name))
    })
    .await;

    // ── Torrents ───────────────────────────────────────────────────────
    let torrent_check = |provider: ProviderId, ids: ExternalIds, kind: MediaKind, target: Target| async move {
        let p = engine.provider(provider).unwrap();
        let s = p.sources_by_ids(&ids, kind, target, AudioMode::Sub).await?.unwrap_or_default();
        let best = s.iter().filter_map(|x| x.torrent.as_ref().and_then(|t| t.seeders)).max().unwrap_or(0);
        ensure(!s.is_empty() && best > 0, format!("{} torrents, best seeders {best}", s.len()))?;
        anyhow::Ok(format!("{} torrents, best seeders {best}", s.len()))
    };
    check(
        &mut r,
        "yts: Dune (tt1160419) by IMDb id",
        false,
        torrent_check(ProviderId::Yts, ExternalIds { imdb: Some("tt1160419".into()), ..Default::default() }, MediaKind::Movie, Target::Movie),
    )
    .await;
    check(
        &mut r,
        "eztv: Breaking Bad S01E01 by IMDb id",
        false,
        torrent_check(
            ProviderId::Eztv,
            ExternalIds { imdb: Some("tt0903747".into()), ..Default::default() },
            MediaKind::Series,
            Target::Episode { season: 1, episode: 1 },
        ),
    )
    .await;
    check(&mut r, "nyaa: Frieren episode 3", false, async {
        let p = engine.provider(ProviderId::Nyaa).unwrap();
        let d = p.detail("Sousou no Frieren").await?;
        let s = p.sources(&d, Target::Episode { season: 1, episode: 3 }, AudioMode::Sub).await?;
        anyhow::Ok(format!("{} torrents; top: {}", s.len(), s.first().map(|x| x.label.as_str()).unwrap_or("")))
    })
    .await;

    // ── Torrent engine (librqbit): legal, well-seeded Ubuntu ISO ────────
    check(&mut r, "torrent engine: metadata + stream first 256 KiB", false, async {
        use tokio::io::AsyncReadExt;
        let page = engine.ctx().http.get_text("https://releases.ubuntu.com/24.04/", &[]).await?;
        let name = page
            .split('"')
            .find(|s| s.ends_with("-live-server-amd64.iso.torrent"))
            .ok_or_else(|| anyhow::anyhow!("no .torrent link on releases page"))?;
        let url = format!("https://releases.ubuntu.com/24.04/{name}");
        let te = engine.torrents().await?;
        let job = te.add(&url, None).await?;
        let file = job.selected_file().map(|f| (f.name.clone(), f.len)).unwrap_or_default();
        let mut reader = te.stream(&job).await?;
        let mut buf = vec![0u8; 256 * 1024];
        tokio::time::timeout(std::time::Duration::from_secs(120), reader.read_exact(&mut buf))
            .await
            .map_err(|_| anyhow::anyhow!("no data within 120 s"))??;
        let p = te.progress(&job);
        te.remove(job, true).await?;
        anyhow::Ok(format!("{} ({} MB) streamed 256 KiB; {} bytes fetched", file.0, file.1 / 1_000_000, p.downloaded))
    })
    .await;

    // ── Download manager ───────────────────────────────────────────────
    check(&mut r, "downloads: direct file, then HLS remux + cancel", false, async {
        use universeapi::download::{DownloadRequest, DownloadState};
        use universeapi::model::Source;
        let dm = engine.downloads().clone();
        let wait = |id: u64, done: fn(&universeapi::download::DownloadStatus) -> bool, secs: u64| {
            let dm = dm.clone();
            async move {
                let deadline = std::time::Instant::now() + std::time::Duration::from_secs(secs);
                loop {
                    let st = dm.list().await.into_iter().find(|s| s.id == id).ok_or_else(|| anyhow::anyhow!("job vanished"))?;
                    if done(&st) {
                        return anyhow::Ok(st);
                    }
                    if let DownloadState::Failed { error } = &st.state {
                        anyhow::bail!("job failed: {error}");
                    }
                    ensure(std::time::Instant::now() < deadline, format!("timed out in state {:?}", st.state))?;
                    tokio::time::sleep(std::time::Duration::from_millis(500)).await;
                }
            }
        };

        let mut file = Source::new(ProviderId::HdHub, "test", "SHA256SUMS", "https://releases.ubuntu.com/24.04/SHA256SUMS");
        file.filename = Some("SHA256SUMS.txt".into());
        let id = dm.enqueue(DownloadRequest { source: file, title: "ubuntu-sums".into(), dest_dir: None, episode: None }).await;
        let st = wait(id, |s| matches!(s.state, DownloadState::Completed { .. }), 60).await?;
        let DownloadState::Completed { path } = &st.state else { unreachable!() };
        let bytes = std::fs::metadata(path)?.len();
        ensure(bytes > 0, "empty file")?;

        let hls = Source::new(ProviderId::HdHub, "test", "HLS test", "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8");
        let id2 = dm.enqueue(DownloadRequest { source: hls, title: "hls-test".into(), dest_dir: None, episode: None }).await;
        let st2 = wait(id2, |s| s.downloaded > 2_000_000, 90).await?;
        dm.cancel(id2).await;
        wait(id2, |s| s.state == DownloadState::Cancelled, 30).await?;
        anyhow::Ok(format!("direct {bytes} B ok; ffmpeg remuxed {} KB before cancel", st2.downloaded / 1000))
    })
    .await;

    // ── Media proxy: master → variant → segment, headers injected ──────
    check(&mut r, "proxy: HLS master, variant and segment", false, async {
        use universeapi::proxy::ProxyBody;
        let ids = ExternalIds { mal: Some(52991), ..Default::default() };
        let p = engine.provider(ProviderId::ZokoAnime).unwrap();
        let src = p
            .sources_by_ids(&ids, MediaKind::Anime, Target::Episode { season: 1, episode: 1 }, AudioMode::Sub)
            .await?
            .unwrap_or_default()
            .into_iter()
            .find(|s| s.format == universeapi::model::StreamFormat::Hls)
            .ok_or_else(|| anyhow::anyhow!("no HLS source"))?;
        let proxy = engine.proxy();
        let master = proxy.register(&src)?;

        // resolve a playlist entry the way a player does, relative to the proxied URL
        let resolve = |base: &str, entry: &str| -> String {
            if entry.starts_with('/') {
                return entry.to_string();
            }
            let path = base.split('?').next().unwrap_or(base);
            format!("{}/{entry}", &path[..path.rfind('/').unwrap_or(0)])
        };
        let text = |b: ProxyBody| match b {
            ProxyBody::Bytes(v) => String::from_utf8_lossy(&v).into_owned(),
            ProxyBody::Stream(_) => String::new(),
        };
        let first_uri = |t: &str| t.lines().map(str::trim).find(|l| !l.is_empty() && !l.starts_with('#')).map(str::to_string);

        let m = proxy.handle(&master, None).await?;
        ensure(m.status == 200, format!("master status {}", m.status))?;
        let mt = text(m.body);
        ensure(mt.starts_with("#EXTM3U"), "master is not a playlist")?;
        let variant = resolve(&master, &first_uri(&mt).ok_or_else(|| anyhow::anyhow!("empty master"))?);
        let v = proxy.handle(&variant, None).await?;
        let vt = text(v.body);
        ensure(vt.starts_with("#EXTM3U"), format!("variant {} is not a playlist", v.status))?;
        let seg = resolve(&variant, &first_uri(&vt).ok_or_else(|| anyhow::anyhow!("empty variant"))?);
        let s = proxy.handle(&seg, Some("bytes=0-65535")).await?;
        let got = match s.body {
            ProxyBody::Stream(mut st) => {
                use futures::StreamExt;
                let mut n = 0usize;
                while let Some(chunk) = st.next().await {
                    n += chunk?.len();
                    if n >= 4096 {
                        break;
                    }
                }
                n
            }
            ProxyBody::Bytes(b) => b.len(),
        };
        ensure((200..300).contains(&s.status) && got > 0, format!("segment status {} with {got} bytes", s.status))?;
        anyhow::Ok(format!("master → variant → segment ok ({} → {got} bytes)", s.status))
    })
    .await;

    // ── Anime ──────────────────────────────────────────────────────────
    check(&mut r, "zokoanime: MAL fast path (Frieren ep1)", true, async {
        let ids = ExternalIds { mal: Some(52991), ..Default::default() };
        let p = engine.provider(ProviderId::ZokoAnime).unwrap();
        let mut s = p
            .sources_by_ids(&ids, MediaKind::Anime, Target::Episode { season: 1, episode: 1 }, AudioMode::Sub)
            .await?
            .unwrap_or_default();
        engine.verify(&mut s).await;
        let hls = s.iter().find(|x| x.format == universeapi::model::StreamFormat::Hls);
        ensure(hls.is_some_and(|h| h.verified == Some(true)), format!("no verified HLS in {} sources", s.len()))?;
        anyhow::Ok(format!("{} sources, {} subtitle tracks", s.len(), hls.map(|h| h.subtitles.len()).unwrap_or(0)))
    })
    .await;

    check(&mut r, "hianime: search → detail → episode", false, async {
        let p = engine.provider(ProviderId::HiAnime).unwrap();
        let hits = p.search("frieren").await?;
        let first = hits.first().ok_or_else(|| anyhow::anyhow!("0 hits"))?;
        let d = p.detail(&first.origin.id).await?;
        let eps = d.seasons.first().map(|s| s.episodes.len()).unwrap_or(0);
        ensure(eps > 0, "no episodes")?;
        ensure(d.summary.ids.mal.is_some(), "MAL id not recovered")?;
        let src = p.sources(&d, Target::Episode { season: 1, episode: 1 }, AudioMode::Sub).await?;
        ensure(!src.is_empty(), "no sources")?;
        anyhow::Ok(format!("{} — {eps} eps, mal {:?}", d.summary.name, d.summary.ids.mal))
    })
    .await;

    // ── Metadata ───────────────────────────────────────────────────────
    check(&mut r, "anilist: trending + detail", true, async {
        let a = engine.provider(ProviderId::Anilist).unwrap();
        let rails = a.rails().await?;
        let items = rails.first().map(|r| r.items.len()).unwrap_or(0);
        ensure(items > 0, "empty trending")?;
        let d = engine.detail(&ProviderRef { provider: ProviderId::Anilist, id: "154587".into() }).await?;
        ensure(d.summary.ids.mal == Some(52991), "Frieren MAL id mismatch")?;
        anyhow::Ok(format!("{} rails, trending {items}", rails.len()))
    })
    .await;

    check(&mut r, "cinemeta: trending + series detail", true, async {
        let c = engine.provider(ProviderId::Cinemeta).unwrap();
        let rails = c.rails().await?;
        ensure(rails.iter().all(|r| !r.items.is_empty()), "empty rail")?;
        let d = engine.detail(&ProviderRef { provider: ProviderId::Cinemeta, id: "series/tt0903747".into() }).await?;
        ensure(d.seasons.len() >= 5, format!("Breaking Bad seasons: {}", d.seasons.len()))?;
        anyhow::Ok(format!("{} rails; BB {} seasons", rails.len(), d.seasons.len()))
    })
    .await;

    let has_tmdb = engine.registry().has_tmdb();
    check(&mut r, "tmdb: trending + tv detail", has_tmdb, async {
        ensure(has_tmdb, "no TMDB key in environment (set UNIVERSEAPI_TMDB_READ_TOKEN)")?;
        let t = engine.provider(ProviderId::Tmdb).unwrap();
        let rails = t.rails().await?;
        let d = t.detail("tv/1396").await?;
        ensure(d.summary.ids.imdb.as_deref() == Some("tt0903747"), "imdb id via external_ids missing")?;
        anyhow::Ok(format!("{} rails; {} seasons", rails.len(), d.seasons.len()))
    })
    .await;

    // ── Engine end-to-end ──────────────────────────────────────────────
    check(&mut r, "engine: home feed", true, async {
        let rails = engine.home().await;
        ensure(rails.len() >= 4, format!("only {} rails", rails.len()))?;
        anyhow::Ok(rails.iter().map(|r| format!("{}:{}", r.id, r.items.len())).collect::<Vec<_>>().join(" "))
    })
    .await;

    check(&mut r, "engine: an exact title leads smart search", false, async {
        let n = engine.search_smart("Inception").await;
        ensure(!n.exact.is_empty(), format!("no exact match for Inception among {} results", n.ranked.len()))?;
        ensure(n.exact.len() <= n.ranked.len(), "more exact matches than results")?;
        ensure(n.ranked.first().map(|t| t.name.as_str()) == n.exact.first().map(|t| t.name.as_str()), "the exact match is not first")?;
        anyhow::Ok(format!("{} exact of {} results: {}", n.exact.len(), n.ranked.len(), n.exact[0].name))
    })
    .await;

    check(&mut r, "engine: merged search + anime sources", true, async {
        let hits = engine.search("frieren").await;
        let t = hits
            .iter()
            .find(|h| h.kind == MediaKind::Anime && h.ids.mal.is_some())
            .ok_or_else(|| anyhow::anyhow!("no anime hit with MAL id"))?;
        let rep = engine.sources(t, Target::Episode { season: 1, episode: 1 }, AudioMode::Sub).await;
        ensure(rep.sources.first().is_some_and(|s| s.verified == Some(true)), format!("best source unverified: {:?}", rep.errors))?;
        anyhow::Ok(format!("{} on {} providers; best {} {}", t.name, 1 + t.also_on.len(), rep.sources[0].provider, rep.sources[0].host))
    })
    .await;

    // ── Sports ─────────────────────────────────────────────────────────
    // The free tiers are thin and sometimes slow, so these warn instead of
    // failing the run. A WARN here still shows up in the report.
    let sports = engine.sports();
    let mut first_id: Option<String> = None;
    check(&mut r, "sports: today's matches parse", false, async {
        let day = sports.today().await?;
        ensure(day.delayed, "a free-tier day must say it is delayed")?;
        first_id = day.matches.iter().find(|m| m.id.starts_with("tsdb:")).map(|m| m.id.clone());
        let live = day.matches.iter().filter(|m| m.status == universeapi::sports::MatchStatus::Live).count();
        ensure(!day.matches.is_empty(), format!("0 matches today (errors: {:?})", day.errors))?;
        anyhow::Ok(format!("{} matches, {live} live, from {:?}, errors {:?}", day.matches.len(), day.sources, day.errors))
    })
    .await;

    check(&mut r, "sports: upcoming and results", false, async {
        let up = sports.upcoming(2).await?;
        let done = sports.results(2).await?;
        ensure(!up.is_empty() || !done.is_empty(), "no upcoming and no finished matches")?;
        anyhow::Ok(format!("{} upcoming, {} finished", up.len(), done.len()))
    })
    .await;

    if let Some(id) = first_id {
        check(&mut r, "sports: match lookup + where to watch", false, async {
            let m = sports.lookup(&id).await?;
            let options = engine.sports_watch(&m, "US").await;
            ensure(options.iter().all(|o| o.source != "thesportsdb" || o.play_channel.is_none()), "a listed channel got a Play button")?;
            anyhow::Ok(format!("{} ({}), {} where-to-watch rows", m.title, m.league.name, options.len()))
        })
        .await;
    }

    if sports.sources().contains(&universeapi::sports::SportsSource::FootballData) {
        check(&mut r, "sports: football-data.org", false, async {
            let day = sports.today().await?;
            ensure(
                day.sources.contains(&universeapi::sports::SportsSource::FootballData),
                format!("football-data.org did not answer: {:?}", day.errors),
            )?;
            let fd = day.matches.iter().filter(|m| m.id.starts_with("fd:")).count();
            anyhow::Ok(format!("{fd} matches from football-data.org"))
        })
        .await;
    } else {
        check(&mut r, "sports: football-data.org", false, async {
            anyhow::Ok("skipped: no football-data token in the environment".to_string())
        })
        .await;
    }

    // ── Live TV (iptv-org) ─────────────────────────────────────────────
    let tv = engine.tv();
    check(&mut r, "tv: library loads and is filtered", true, async {
        let lib = tv.library().await?;
        ensure(lib.channels.len() >= 1000, format!("only {} channels", lib.channels.len()))?;
        ensure(lib.channels.iter().all(|c| !c.streams.is_empty()), "a channel without streams got through")?;
        ensure(lib.blocked > 0, "the playlist's blocklist removed nothing")?;
        anyhow::Ok(format!("{} channels, {} blocked, {} countries", lib.channels.len(), lib.blocked, lib.countries.len()))
    })
    .await;

    check(&mut r, "tv: search and facets", false, async {
        let news = tv
            .channels(&universeapi::tv::TvQuery { country: Some("US".into()), category: Some("news".into()), ..Default::default() })
            .await?;
        ensure(news.total > 0, "no US news channels")?;
        let countries = tv.countries().await?;
        let categories = tv.categories().await?;
        ensure(countries.len() > 50 && categories.len() > 10, format!("{} countries, {} categories", countries.len(), categories.len()))?;
        anyhow::Ok(format!("{} US news channels, {} countries, {} categories", news.total, countries.len(), categories.len()))
    })
    .await;

    check(&mut r, "tv: a stream plays through the proxy path", false, async {
        let page = tv
            .channels(&universeapi::tv::TvQuery { category: Some("news".into()), limit: 8, ..Default::default() })
            .await?;
        let mut tried = 0;
        for c in &page.items {
            tried += 1;
            let health = tv.check(&c.id).await?;
            if let Some(i) = health.iter().position(|h| h.ok) {
                let src = c.source(i).ok_or_else(|| anyhow::anyhow!("no source for {}", c.id))?;
                ensure(src.url.starts_with("http"), "source url is not http")?;
                let path = engine.proxy().register(&src)?;
                engine.proxy().unregister(&path);
                return anyhow::Ok(format!("{} ({}/{} streams ok) after {tried} channel(s)", c.name, health.iter().filter(|h| h.ok).count(), health.len()));
            }
        }
        Err(anyhow::anyhow!("none of {tried} news channels had a working stream"))
    })
    .await;

    // ── YouTube Music (anonymous) ─────────────────────────────────────
    // The app needs sign-in for Music, but browsing works without it, so the
    // parsers can be checked here without an account.
    let music = engine.music();
    let mut song: Option<universeapi::music::MusicItem> = None;
    let mut album_id: Option<String> = None;

    check(&mut r, "music: search", false, async {
        let res = music.search("Daft Punk", universeapi::music::SearchFilter::All).await?;
        let songs = res.shelves.iter().find(|s| s.title == "Songs").map(|s| s.items.clone()).unwrap_or_default();
        ensure(!songs.is_empty(), format!("no songs among {} shelves", res.shelves.len()))?;
        ensure(songs.iter().all(|s| universeapi::music::ytdlp::valid_video_id(&s.id)), "a song without a video ID")?;
        song = songs.first().cloned();
        album_id = res
            .shelves
            .iter()
            .flat_map(|s| &s.items)
            .find(|i| i.kind == universeapi::music::ItemKind::Album)
            .map(|i| i.id.clone())
            .or_else(|| songs.iter().find_map(|s| s.album_id.clone()));
        anyhow::Ok(format!("{} shelves, top: {:?}", res.shelves.len(), res.top.as_ref().map(|t| &t.title)))
    })
    .await;

    check(&mut r, "music: home shelves", false, async {
        let page = music.home(None).await?;
        ensure(!page.shelves.is_empty(), "no shelves")?;
        let names = page.shelves.iter().map(|s| s.title.as_str()).take(4).collect::<Vec<_>>().join(", ");
        anyhow::Ok(format!("{} shelves: {names}", page.shelves.len()))
    })
    .await;

    check(&mut r, "music: charts and moods", false, async {
        let charts = music.feed("FEmusic_charts", None, None).await?;
        let moods = music.feed("FEmusic_moods_and_genres", None, None).await?;
        let tiles = moods.shelves.iter().flat_map(|s| &s.items).filter(|i| i.kind == universeapi::music::ItemKind::Category).count();
        ensure(!charts.shelves.is_empty() && tiles > 0, format!("{} chart shelves, {tiles} mood tiles", charts.shelves.len()))?;
        anyhow::Ok(format!("{} chart shelves, {tiles} mood tiles", charts.shelves.len()))
    })
    .await;

    if let Some(id) = album_id.clone() {
        check(&mut r, "music: album page", false, async {
            let a = music.album(&id).await?;
            ensure(!a.tracks.is_empty(), "no tracks")?;
            anyhow::Ok(format!("{} · {} tracks · {:?}", a.title, a.tracks.len(), a.year))
        })
        .await;
    }

    if let Some(s) = song.clone() {
        check(&mut r, "music: radio queue", false, async {
            let q = music.radio(&s.id).await?;
            ensure(q.tracks.len() >= 5, format!("only {} tracks", q.tracks.len()))?;
            anyhow::Ok(format!("{} tracks after {}", q.tracks.len(), s.title))
        })
        .await;

        check(&mut r, "music: lyrics", false, async {
            let l = music.lyrics(&s.id, &s.title, &s.artist_names(), s.duration).await?;
            anyhow::Ok(match l {
                Some(l) => format!("{} lines from {} ({})", l.lines.len(), l.source, if l.synced { "synced" } else { "plain" }),
                None => "none found (not a failure)".into(),
            })
        })
        .await;

        check(&mut r, "music: yt-dlp resolves audio", false, async {
            let res = music.resolve(&s.id, universeapi::music::StreamMode::Audio, 720).await?;
            ensure(res.audio_url.starts_with("https://"), "no https stream")?;
            anyhow::Ok(format!("{} · {:?} {:?} kbps", res.title, res.audio_codec, res.audio_bitrate.map(|b| b.round())))
        })
        .await;
    }

    r
}

pub fn print(r: &SmokeReport) {
    println!("UniverseAPI smoke test\n");
    for c in &r.checks {
        let mark = match (c.ok, c.critical) {
            (true, _) => "PASS",
            (false, true) => "FAIL",
            (false, false) => "WARN",
        };
        println!("{mark}  {:>6} ms  {}", c.millis, c.name);
        println!("               {}", c.detail);
    }
    let pass = r.checks.iter().filter(|c| c.ok).count();
    println!("\n{pass}/{} passed, {} critical failure(s)", r.checks.len(), r.critical_failures());
}
