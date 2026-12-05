// SPDX-License-Identifier: GPL-3.0-or-later
//! Songs saved ahead of time, so the next ones start at once.
//!
//! The player asks for the next few songs in the queue; each is resolved with
//! yt-dlp and downloaded to `<app local data>/music/cache` as
//! `<videoId>.<quality>.<ext>`. googlevideo slows a whole-file download to
//! playback speed, so the file comes in 8 MB ranges, which it serves at full
//! speed. The folder has a size cap; the songs played longest ago go first.
//!
//! These files are a cache, not downloads: Velmora may delete them at any
//! time. Songs played are kept too (up to the cap), and Music's database
//! indexes each one with its details, synced lyrics and a small cover, so
//! Downloads > Cached can list and play them offline. "Keep as download"
//! copies one into the Music downloads for good.

use std::collections::HashSet;

use futures::StreamExt;
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use std::time::{Duration, SystemTime};

use rusqlite::{params, OptionalExtension};
use serde::Serialize;
use serde_json::Value;
use tauri::State;
use tokio::io::AsyncWriteExt;
use universeapi::music::{AudioQuality, MusicItem, Resolved, StreamMode};

use crate::musicdb::MusicDb;
use crate::AppState;

/// One request's worth; googlevideo throttles larger ones.
const CHUNK: u64 = 8 * 1024 * 1024;
/// A song bigger than this isn't worth caching (a long mix).
const MAX_FILE: u64 = 80 * 1024 * 1024;
const REQUEST_TIMEOUT: Duration = Duration::from_secs(60);

pub struct MusicCache {
    dir: PathBuf,
    /// Songs being fetched right now.
    busy: Mutex<HashSet<String>>,
}

impl MusicCache {
    pub fn new(dir: PathBuf) -> Self {
        let _ = std::fs::create_dir_all(&dir);
        // A fetch cut off by a quit leaves a .part; it's useless now.
        if let Ok(entries) = std::fs::read_dir(&dir) {
            for e in entries.flatten() {
                if e.path().extension().is_some_and(|x| x == "part") {
                    let _ = std::fs::remove_file(e.path());
                }
            }
        }
        Self { dir, busy: Mutex::new(HashSet::new()) }
    }

    /// The cached file for a song, at any quality, best first.
    pub(crate) fn find(&self, video_id: &str) -> Option<PathBuf> {
        let prefix = format!("{video_id}.");
        let mut found: Vec<PathBuf> = std::fs::read_dir(&self.dir)
            .ok()?
            .flatten()
            .map(|e| e.path())
            .filter(|p| {
                let name = p.file_name().and_then(|n| n.to_str()).unwrap_or("");
                name.starts_with(&prefix) && !name.ends_with(".part")
            })
            .collect();
        let rank = |p: &PathBuf| {
            let name = p.to_string_lossy();
            if name.contains(".high.") {
                0
            } else if name.contains(".normal.") {
                1
            } else {
                2
            }
        };
        found.sort_by_key(rank);
        found.into_iter().next()
    }

    /// Every finished file with its size and last use, oldest use first.
    fn files(&self) -> Vec<(PathBuf, u64, SystemTime)> {
        let mut list: Vec<(PathBuf, u64, SystemTime)> = std::fs::read_dir(&self.dir)
            .map(|rd| {
                rd.flatten()
                    .filter_map(|e| {
                        let p = e.path();
                        if p.extension().is_some_and(|x| x == "part") {
                            return None;
                        }
                        let m = e.metadata().ok()?;
                        m.is_file().then(|| (p, m.len(), m.modified().unwrap_or(SystemTime::UNIX_EPOCH)))
                    })
                    .collect()
            })
            .unwrap_or_default();
        list.sort_by_key(|(_, _, t)| *t);
        list
    }

    /// Delete the songs used longest ago until the folder fits in `cap`.
    fn trim(&self, cap: u64, keep: &Path) {
        let files = self.files();
        let mut total: u64 = files.iter().map(|(_, n, _)| n).sum();
        for (path, len, _) in files {
            if total <= cap {
                break;
            }
            if path == keep {
                continue;
            }
            if std::fs::remove_file(&path).is_ok() {
                total = total.saturating_sub(len);
            }
        }
    }
}

/// Download a resolved song to `part`, in 8 MB ranges (googlevideo slows a
/// whole-file request to playback speed). `progress` gets (bytes so far,
/// total if known). Removes nothing on failure; the caller owns `part`.
pub(crate) async fn fetch(
    state: &AppState,
    r: &Resolved,
    part: &Path,
    progress: &(dyn Fn(u64, Option<u64>) + Send + Sync),
) -> Result<u64, String> {
    let client = state.engine.ctx().http.client().clone();
    let mut file = tokio::fs::File::create(part).await.map_err(|e| e.to_string())?;
    let mut have: u64 = 0;
    loop {
        let end = have + CHUNK - 1;
        let mut req = client.get(&r.audio_url).timeout(REQUEST_TIMEOUT).header("Range", format!("bytes={have}-{end}"));
        for (k, v) in &r.headers {
            req = req.header(k.as_str(), v.as_str());
        }
        let resp = req.send().await.map_err(|e| e.to_string())?;
        let status = resp.status().as_u16();
        if status == 416 {
            break; // Asked past the end: done.
        }
        if !(200..300).contains(&status) {
            return Err(format!("googlevideo answered {status}"));
        }
        let whole = status == 200; // The range was ignored: this is everything.
        let mut got: u64 = 0;
        let mut body = resp.bytes_stream();
        while let Some(chunk) = body.next().await {
            let chunk = chunk.map_err(|e| e.to_string())?;
            file.write_all(&chunk).await.map_err(|e| e.to_string())?;
            got += chunk.len() as u64;
            have += chunk.len() as u64;
            if have > MAX_FILE {
                return Err("too big".into());
            }
            progress(have, r.filesize);
        }
        if whole || got < CHUNK {
            break;
        }
    }
    file.flush().await.map_err(|e| e.to_string())?;
    if have == 0 {
        return Err("nothing came back".into());
    }
    Ok(have)
}

/// Mark a file as just used, so the size cap keeps it longest.
fn touch(path: &Path) {
    if let Ok(f) = std::fs::File::options().append(true).open(path) {
        let _ = f.set_modified(SystemTime::now());
    }
}

/// Drops the song from the busy set however the fetch ends.
struct Busy<'a>(&'a Mutex<HashSet<String>>, String);
impl Drop for Busy<'_> {
    fn drop(&mut self) {
        if let Ok(mut set) = self.0.lock() {
            set.remove(&self.1);
        }
    }
}

/// The cached copy of a song, if there is one. Playing it counts as a use.
#[tauri::command]
pub async fn music_cached(cache: State<'_, MusicCache>, video_id: String) -> Result<Option<String>, String> {
    Ok(cache.find(&video_id).map(|p| {
        touch(&p);
        p.to_string_lossy().into_owned()
    }))
}

/// Save a song ahead of time. Returns its path; does nothing if it's already
/// there or being fetched. `cap_mb` is the folder's size cap.
#[tauri::command]
pub async fn music_precache(
    state: State<'_, AppState>,
    cache: State<'_, MusicCache>,
    video_id: String,
    quality: AudioQuality,
    cap_mb: u64,
) -> Result<Option<String>, String> {
    if let Some(p) = cache.find(&video_id) {
        return Ok(Some(p.to_string_lossy().into_owned()));
    }
    {
        let mut busy = cache.busy.lock().map_err(|_| "cache is busy".to_string())?;
        if !busy.insert(video_id.clone()) {
            return Ok(None);
        }
    }
    let _busy = Busy(&cache.busy, video_id.clone());

    let r =
        state.engine.music().resolve_with(&video_id, StreamMode::Audio, 0, quality).await.map_err(|e| e.to_string())?;
    if r.filesize.is_some_and(|n| n > MAX_FILE) {
        return Ok(None);
    }
    let q = match quality {
        AudioQuality::Low => "low",
        AudioQuality::Normal => "normal",
        AudioQuality::High => "high",
    };
    let ext =
        r.ext.as_deref().filter(|e| e.chars().all(|c| c.is_ascii_alphanumeric()) && e.len() <= 5).unwrap_or("webm");
    let path = cache.dir.join(format!("{video_id}.{q}.{ext}"));
    let part = cache.dir.join(format!("{video_id}.{q}.{ext}.part"));

    if let Err(e) = fetch(&state, &r, &part, &|_, _| {}).await {
        let _ = tokio::fs::remove_file(&part).await;
        return Err(e);
    }
    tokio::fs::rename(&part, &path).await.map_err(|e| e.to_string())?;
    cache.trim(cap_mb.max(50) * 1024 * 1024, &path);
    Ok(Some(path.to_string_lossy().into_owned()))
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CacheSize {
    songs: usize,
    bytes: u64,
}

#[tauri::command]
pub async fn music_precache_size(cache: State<'_, MusicCache>) -> Result<CacheSize, String> {
    let files = cache.files();
    Ok(CacheSize { songs: files.len(), bytes: files.iter().map(|(_, n, _)| n).sum() })
}

/// Empty the folder. A file mpv has open stays until it lets go.
#[tauri::command]
pub async fn music_precache_clear(cache: State<'_, MusicCache>, db: State<'_, MusicDb>) -> Result<(), String> {
    for (path, _, _) in cache.files() {
        let _ = std::fs::remove_file(path);
    }
    db.with(|c| c.execute("DELETE FROM cached", []).map(|_| ()))
}

// ── The index (Downloads > Cached) ──────────────────────────────────

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CachedSong {
    item: Value,
    path: String,
    size: u64,
    /// A small cover as a data URL, so it shows offline.
    cover: Option<String>,
    lyrics: bool,
    /// When it was cached, seconds since the epoch.
    added: i64,
}

fn now_secs() -> i64 {
    SystemTime::now().duration_since(SystemTime::UNIX_EPOCH).map(|d| d.as_secs() as i64).unwrap_or(0)
}

/// The cover to keep: the smallest one at least 200 px wide, or the biggest.
fn cover_url(item: &Value) -> Option<String> {
    let thumbs = item.get("thumbnails")?.as_array()?;
    let width = |t: &Value| t.get("width").and_then(Value::as_u64).unwrap_or(0);
    let pick = thumbs
        .iter()
        .filter(|t| width(t) >= 200)
        .min_by_key(|t| width(t))
        .or_else(|| thumbs.iter().max_by_key(|t| width(t)))?;
    pick.get("url")?.as_str().filter(|u| u.starts_with("https://")).map(str::to_string)
}

/// Add a cached song to the index with its details and, when given, its
/// lyrics. The cover is fetched once. Does nothing if the song isn't cached.
#[tauri::command]
pub async fn music_cache_index(
    state: State<'_, AppState>,
    cache: State<'_, MusicCache>,
    db: State<'_, MusicDb>,
    item: Value,
    lyrics: Option<Value>,
) -> Result<(), String> {
    let Some(id) = item.get("id").and_then(Value::as_str).map(str::to_string) else {
        return Ok(());
    };
    if cache.find(&id).is_none() {
        return Ok(());
    }
    let has_cover: bool = db.with(|c| {
        c.query_row("SELECT cover IS NOT NULL FROM cached WHERE video_id = ?1", params![id], |r| r.get(0))
            .optional()
            .map(|v| v.unwrap_or(false))
    })?;
    let mut cover: Option<(Vec<u8>, String)> = None;
    if !has_cover {
        if let Some(url) = cover_url(&item) {
            let client = state.engine.ctx().http.client().clone();
            if let Ok(resp) = client.get(&url).timeout(Duration::from_secs(15)).send().await {
                let kind = resp
                    .headers()
                    .get("content-type")
                    .and_then(|v| v.to_str().ok())
                    .filter(|t| t.starts_with("image/"))
                    .unwrap_or("image/jpeg")
                    .to_string();
                if let Ok(bytes) = resp.bytes().await {
                    if !bytes.is_empty() && bytes.len() <= 512 * 1024 {
                        cover = Some((bytes.to_vec(), kind));
                    }
                }
            }
        }
    }
    let text = serde_json::to_string(&item).map_err(|e| e.to_string())?;
    let lyrics = lyrics.filter(|l| !l.is_null()).map(|l| l.to_string());
    db.with(|c| {
        c.execute(
            "INSERT INTO cached (video_id, item, lyrics, added) VALUES (?1, ?2, ?3, ?4)
             ON CONFLICT(video_id) DO UPDATE SET item = excluded.item, lyrics = COALESCE(excluded.lyrics, lyrics)",
            params![id, text, lyrics, now_secs()],
        )?;
        if let Some((bytes, kind)) = &cover {
            c.execute("UPDATE cached SET cover = ?2, cover_type = ?3 WHERE video_id = ?1", params![id, bytes, kind])?;
        }
        Ok(())
    })
}

/// Every cached song the index knows, newest first. Rows whose file the cap
/// already cleared are dropped.
#[tauri::command]
pub async fn music_cache_list(cache: State<'_, MusicCache>, db: State<'_, MusicDb>) -> Result<Vec<CachedSong>, String> {
    use base64::Engine as _;
    type Row = (String, String, bool, Option<Vec<u8>>, Option<String>, i64);
    let rows: Vec<Row> = db.with(|c| {
        let mut stmt = c.prepare(
            "SELECT video_id, item, lyrics IS NOT NULL, cover, cover_type, added FROM cached ORDER BY added DESC",
        )?;
        let rows = stmt
            .query_map([], |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?, r.get(4)?, r.get(5)?)))?
            .filter_map(Result::ok)
            .collect();
        Ok(rows)
    })?;
    let mut out = Vec::new();
    let mut gone = Vec::new();
    for (id, item, lyrics, cover, kind, added) in rows {
        let Some(path) = cache.find(&id) else {
            gone.push(id);
            continue;
        };
        let size = std::fs::metadata(&path).map(|m| m.len()).unwrap_or(0);
        let cover = cover.map(|b| {
            format!(
                "data:{};base64,{}",
                kind.as_deref().unwrap_or("image/jpeg"),
                base64::engine::general_purpose::STANDARD.encode(b)
            )
        });
        let Ok(item) = serde_json::from_str::<Value>(&item) else {
            continue;
        };
        out.push(CachedSong { item, path: path.to_string_lossy().into_owned(), size, cover, lyrics, added });
    }
    if !gone.is_empty() {
        db.with(|c| {
            for id in &gone {
                c.execute("DELETE FROM cached WHERE video_id = ?1", params![id])?;
            }
            Ok(())
        })?;
    }
    Ok(out)
}

/// The synced lyrics kept with a cached song, for playing offline.
#[tauri::command]
pub async fn music_cache_lyrics(db: State<'_, MusicDb>, video_id: String) -> Result<Option<Value>, String> {
    let text: Option<Option<String>> = db.with(|c| {
        c.query_row("SELECT lyrics FROM cached WHERE video_id = ?1", params![video_id], |r| r.get(0)).optional()
    })?;
    Ok(text.flatten().and_then(|t| serde_json::from_str(&t).ok()))
}

/// Take one song out of the cache.
#[tauri::command]
pub async fn music_cache_remove(
    cache: State<'_, MusicCache>,
    db: State<'_, MusicDb>,
    video_id: String,
) -> Result<(), String> {
    while let Some(p) = cache.find(&video_id) {
        std::fs::remove_file(&p).map_err(|e| e.to_string())?;
    }
    db.with(|c| c.execute("DELETE FROM cached WHERE video_id = ?1", params![video_id]).map(|_| ()))
}

/// Keep a cached song for good: copy it into the Music downloads, where the
/// cap never clears it. Returns the new file's path.
#[tauri::command]
pub async fn music_cache_keep(
    state: State<'_, AppState>,
    store: State<'_, crate::music::MusicStore>,
    cache: State<'_, MusicCache>,
    db: State<'_, MusicDb>,
    video_id: String,
) -> Result<String, String> {
    let src = cache.find(&video_id).ok_or("That song isn't in the cache any more.")?;
    let item: Option<String> = db.with(|c| {
        c.query_row("SELECT item FROM cached WHERE video_id = ?1", params![video_id], |r| r.get(0)).optional()
    })?;
    let item: MusicItem =
        serde_json::from_str(&item.ok_or("That song isn't in the cache any more.")?).map_err(|e| e.to_string())?;
    let dir = crate::music::music_dir(&state);
    std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    let title = crate::music::file_title(&item);
    let ext = src.extension().and_then(|e| e.to_str()).unwrap_or("webm");
    let mut dest = dir.join(format!("{title}.{ext}"));
    let mut n = 2;
    while dest.exists() {
        dest = dir.join(format!("{title} ({n}).{ext}"));
        n += 1;
    }
    tokio::fs::copy(&src, &dest).await.map_err(|e| format!("Couldn't keep the song: {e}"))?;
    let mut index = crate::music::read_index(&store);
    index.retain(|e| e.item.id != item.id);
    index.push(crate::music::IndexEntry { file_title: title, item });
    crate::music::write_index(&store, &index);
    Ok(dest.to_string_lossy().into_owned())
}
