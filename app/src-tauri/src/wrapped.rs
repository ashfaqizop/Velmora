// SPDX-License-Identifier: GPL-3.0-or-later
//! The log behind Wrapped and That's a Wrap (SQLite, in the app data folder).
//!
//! - `events`: one row per watch sitting or song play. Times are ms since the
//!   epoch. A sitting grows while it lasts, so writes keep the longest copy.
//!   `dirty` marks rows the account hasn't got yet; `rev` counts edits, so a
//!   push only settles the version it sent.
//! - `stories`: finished Wrappeds, saved so a past one reopens as it was.
//! - `meta`: small values (the sync cursor, the account that owns the log,
//!   whether old history was imported).
//!
//! The app syncs the log to the account (lib/wrapped/sync.ts). Nothing here
//! is public.

use std::path::Path;
use std::sync::Mutex;

use rusqlite::{params, Connection, OptionalExtension};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use tauri::State;

pub struct WrappedDb {
    conn: Mutex<Connection>,
    /// Share images saved this session; only these can be shown in Explorer.
    saved: Mutex<Vec<std::path::PathBuf>>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Event {
    pub id: String,
    pub kind: String,
    pub at: i64,
    pub end: i64,
    pub secs: i64,
    pub data: Value,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Dirty {
    #[serde(flatten)]
    event: Event,
    rev: i64,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct StoryInfo {
    id: String,
    created: i64,
}

fn migrate(conn: &Connection) -> rusqlite::Result<()> {
    conn.pragma_update_and_check(None, "journal_mode", "WAL", |_| Ok(()))?;
    conn.pragma_update(None, "synchronous", "NORMAL")?;
    conn.execute_batch(
        "CREATE TABLE IF NOT EXISTS events (
             id     TEXT PRIMARY KEY,
             kind   TEXT NOT NULL,
             at     INTEGER NOT NULL,
             end_at INTEGER NOT NULL,
             secs   INTEGER NOT NULL,
             data   TEXT NOT NULL,
             dirty  INTEGER NOT NULL DEFAULT 1,
             rev    INTEGER NOT NULL DEFAULT 0
         );
         CREATE INDEX IF NOT EXISTS events_end ON events(kind, end_at);
         CREATE INDEX IF NOT EXISTS events_dirty ON events(dirty);
         CREATE TABLE IF NOT EXISTS stories (
             id      TEXT PRIMARY KEY,
             created INTEGER NOT NULL,
             data    TEXT NOT NULL
         );
         CREATE TABLE IF NOT EXISTS meta (
             key   TEXT PRIMARY KEY,
             value TEXT NOT NULL
         );",
    )
}

fn valid(e: &Event) -> bool {
    (1..=200).contains(&e.id.len())
        && (e.kind == "watch" || e.kind == "music")
        && e.at > 0
        && e.end >= e.at
        && (0..=86_400).contains(&e.secs)
        && e.data.is_object()
}

/// The parts of a Music item Wrapped needs (the full item is ~1 KB).
pub fn slim_song(item: &Value) -> Value {
    let s = |k: &str| item.get(k).cloned().unwrap_or(Value::Null);
    let artists: Vec<Value> = item
        .get("artists")
        .and_then(Value::as_array)
        .map(|a| {
            a.iter()
                .take(4)
                .map(|x| json!({ "id": x.get("id"), "name": x.get("name") }))
                .collect()
        })
        .unwrap_or_default();
    let thumb = item
        .get("thumbnails")
        .and_then(Value::as_array)
        .and_then(|t| {
            t.iter()
                .max_by_key(|x| x.get("width").and_then(Value::as_u64).unwrap_or(0))
        })
        .and_then(|t| t.get("url"))
        .cloned()
        .unwrap_or(Value::Null);
    json!({
        "id": s("id"),
        "title": s("title"),
        "artists": artists,
        "album": s("album"),
        "albumId": s("albumId"),
        "duration": s("duration"),
        "explicit": s("explicit"),
        "thumb": thumb,
    })
}

impl WrappedDb {
    /// `music_dir` holds Music's database; its play history is copied in once.
    pub fn open(dir: &Path, music_dir: &Path) -> Self {
        let _ = std::fs::create_dir_all(dir);
        let path = dir.join("wrapped.db");
        let open = |p: &Path| -> rusqlite::Result<Connection> {
            let c = Connection::open(p)?;
            migrate(&c)?;
            Ok(c)
        };
        let conn = open(&path).or_else(|e| {
            // Damaged: start again. The account still has everything synced.
            tracing::warn!("wrapped database unusable ({e}); starting a new one");
            for ext in ["", "-wal", "-shm"] {
                let _ = std::fs::remove_file(format!("{}{ext}", path.display()));
            }
            open(&path)
        });
        let conn = conn.unwrap_or_else(|e| {
            tracing::warn!("wrapped database can't open ({e}); keeping it in memory");
            let c = Connection::open_in_memory().expect("in-memory SQLite");
            let _ = migrate(&c);
            c
        });
        if let Err(e) = import_music(&conn, &music_dir.join("music.db")) {
            tracing::warn!("couldn't import music history into Wrapped: {e}");
        }
        Self {
            conn: Mutex::new(conn),
            saved: Mutex::new(Vec::new()),
        }
    }

    fn with<T>(&self, f: impl FnOnce(&mut Connection) -> rusqlite::Result<T>) -> Result<T, String> {
        let mut conn = self
            .conn
            .lock()
            .map_err(|_| "wrapped database is busy".to_string())?;
        f(&mut conn).map_err(|e| e.to_string())
    }
}

fn meta_get(c: &Connection, key: &str) -> rusqlite::Result<Option<String>> {
    c.query_row("SELECT value FROM meta WHERE key = ?1", params![key], |r| {
        r.get(0)
    })
    .optional()
}

fn meta_set(c: &Connection, key: &str, value: &str) -> rusqlite::Result<()> {
    c.execute(
        "INSERT INTO meta (key, value) VALUES (?1, ?2) ON CONFLICT(key) DO UPDATE SET value = excluded.value",
        params![key, value],
    )
    .map(|_| ())
}

/// Copy Music's play history (kept before Wrapped had its own log) once.
fn import_music(c: &Connection, music_db: &Path) -> rusqlite::Result<()> {
    if meta_get(c, "imported_music")?.is_some() {
        return Ok(());
    }
    if music_db.exists() {
        let src =
            Connection::open_with_flags(music_db, rusqlite::OpenFlags::SQLITE_OPEN_READ_ONLY)?;
        let mut stmt = src.prepare("SELECT video_id, at, seconds, item FROM plays ORDER BY id")?;
        let rows: Vec<(String, i64, i64, String)> = stmt
            .query_map([], |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?)))?
            .filter_map(Result::ok)
            .collect();
        let tx = c.unchecked_transaction()?;
        for (video, at, secs, item) in rows {
            let Ok(item) = serde_json::from_str::<Value>(&item) else {
                continue;
            };
            let end = at * 1000;
            let start = end - secs.clamp(0, 86_400) * 1000;
            let data = slim_song(&item).to_string();
            tx.execute(
                "INSERT OR IGNORE INTO events (id, kind, at, end_at, secs, data) VALUES (?1, 'music', ?2, ?3, ?4, ?5)",
                params![format!("m:{start}:{video}"), start, end, secs.clamp(0, 86_400), data],
            )?;
        }
        tx.commit()?;
    }
    meta_set(c, "imported_music", "1")
}

fn row_event(r: &rusqlite::Row<'_>) -> rusqlite::Result<Event> {
    let data: String = r.get(5)?;
    Ok(Event {
        id: r.get(0)?,
        kind: r.get(1)?,
        at: r.get(2)?,
        end: r.get(3)?,
        secs: r.get(4)?,
        data: serde_json::from_str(&data).unwrap_or(Value::Null),
    })
}

/// Add or grow events played on this PC.
#[tauri::command]
pub async fn wrapped_log(db: State<'_, WrappedDb>, events: Vec<Event>) -> Result<(), String> {
    db.log(events)
}

impl WrappedDb {
    pub fn log(&self, events: Vec<Event>) -> Result<(), String> {
        self.with(|c| {
            let tx = c.transaction()?;
            for e in events.iter().filter(|e| valid(e)) {
                tx.execute(
                    "INSERT INTO events (id, kind, at, end_at, secs, data, dirty, rev) VALUES (?1, ?2, ?3, ?4, ?5, ?6, 1, 1)
                     ON CONFLICT(id) DO UPDATE SET
                         end_at = MAX(end_at, excluded.end_at),
                         secs = MAX(secs, excluded.secs),
                         data = excluded.data,
                         dirty = 1,
                         rev = rev + 1",
                    params![e.id, e.kind, e.at, e.end, e.secs, e.data.to_string()],
                )?;
            }
            tx.commit()
        })
    }
}

/// Events from the account (other PCs). They never count as edits made here.
#[tauri::command]
pub async fn wrapped_merge(db: State<'_, WrappedDb>, events: Vec<Event>) -> Result<(), String> {
    db.with(|c| {
        let tx = c.transaction()?;
        for e in events.iter().filter(|e| valid(e)) {
            tx.execute(
                "INSERT INTO events (id, kind, at, end_at, secs, data, dirty, rev) VALUES (?1, ?2, ?3, ?4, ?5, ?6, 0, 0)
                 ON CONFLICT(id) DO UPDATE SET
                     end_at = MAX(end_at, excluded.end_at),
                     secs = MAX(secs, excluded.secs),
                     data = CASE WHEN excluded.secs > secs THEN excluded.data ELSE data END",
                params![e.id, e.kind, e.at, e.end, e.secs, e.data.to_string()],
            )?;
        }
        tx.commit()
    })
}

/// Every event of `kind` that ended in [from, to), oldest first.
#[tauri::command]
pub async fn wrapped_events(
    db: State<'_, WrappedDb>,
    kind: String,
    from: i64,
    to: i64,
) -> Result<Vec<Event>, String> {
    db.with(|c| {
        let mut stmt = c.prepare(
            "SELECT id, kind, at, end_at, secs, data FROM events
             WHERE kind = ?1 AND end_at >= ?2 AND end_at < ?3 ORDER BY at",
        )?;
        let rows = stmt
            .query_map(params![kind, from, to], row_event)?
            .filter_map(Result::ok)
            .collect();
        Ok(rows)
    })
}

/// When the log of `kind` starts (ms), if it has anything.
#[tauri::command]
pub async fn wrapped_first(db: State<'_, WrappedDb>, kind: String) -> Result<Option<i64>, String> {
    db.with(|c| {
        c.query_row(
            "SELECT MIN(at) FROM events WHERE kind = ?1",
            params![kind],
            |r| r.get(0),
        )
    })
}

/// Events the account hasn't got yet.
#[tauri::command]
pub async fn wrapped_dirty(db: State<'_, WrappedDb>, limit: u32) -> Result<Vec<Dirty>, String> {
    db.with(|c| {
        let mut stmt = c.prepare(
            "SELECT id, kind, at, end_at, secs, data, rev FROM events WHERE dirty = 1 ORDER BY at LIMIT ?1",
        )?;
        let rows = stmt
            .query_map(params![limit.clamp(1, 1000)], |r| Ok(Dirty { event: row_event(r)?, rev: r.get(6)? }))?
            .filter_map(Result::ok)
            .collect();
        Ok(rows)
    })
}

/// The account has these versions now. Rows edited since stay dirty.
#[tauri::command]
pub async fn wrapped_settle(
    db: State<'_, WrappedDb>,
    sent: Vec<(String, i64)>,
) -> Result<(), String> {
    db.with(|c| {
        let tx = c.transaction()?;
        for (id, rev) in &sent {
            tx.execute(
                "UPDATE events SET dirty = 0 WHERE id = ?1 AND rev = ?2",
                params![id, rev],
            )?;
        }
        tx.commit()
    })
}

/// Drop events of `kind` that ended before `before` (ms); all of them with `None`.
#[tauri::command]
pub async fn wrapped_clear(
    db: State<'_, WrappedDb>,
    kind: Option<String>,
    before: Option<i64>,
) -> Result<(), String> {
    db.with(|c| {
        let before = before.unwrap_or(i64::MAX);
        match kind {
            Some(k) => c.execute(
                "DELETE FROM events WHERE kind = ?1 AND end_at < ?2",
                params![k, before],
            )?,
            None => c.execute("DELETE FROM events WHERE end_at < ?1", params![before])?,
        };
        if before == i64::MAX {
            c.execute("DELETE FROM stories", [])?;
        }
        Ok(())
    })
}

#[tauri::command]
pub async fn wrapped_meta_get(
    db: State<'_, WrappedDb>,
    key: String,
) -> Result<Option<String>, String> {
    db.with(|c| meta_get(c, &key))
}

#[tauri::command]
pub async fn wrapped_meta_set(
    db: State<'_, WrappedDb>,
    key: String,
    value: String,
) -> Result<(), String> {
    db.with(|c| meta_set(c, &key, &value))
}

// ── Saved stories ───────────────────────────────────────────────────

#[tauri::command]
pub async fn wrapped_story_put(
    db: State<'_, WrappedDb>,
    id: String,
    data: Value,
) -> Result<(), String> {
    if id.is_empty() || id.len() > 200 {
        return Ok(());
    }
    let created = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0);
    db.with(|c| {
        c.execute(
            "INSERT INTO stories (id, created, data) VALUES (?1, ?2, ?3)
             ON CONFLICT(id) DO UPDATE SET data = excluded.data",
            params![id, created, data.to_string()],
        )
        .map(|_| ())
    })
}

#[tauri::command]
pub async fn wrapped_story_get(
    db: State<'_, WrappedDb>,
    id: String,
) -> Result<Option<Value>, String> {
    let text: Option<String> = db.with(|c| {
        c.query_row("SELECT data FROM stories WHERE id = ?1", params![id], |r| {
            r.get(0)
        })
        .optional()
    })?;
    Ok(text.and_then(|t| serde_json::from_str(&t).ok()))
}

#[tauri::command]
pub async fn wrapped_story_list(db: State<'_, WrappedDb>) -> Result<Vec<StoryInfo>, String> {
    db.with(|c| {
        let mut stmt = c.prepare("SELECT id, created FROM stories ORDER BY created DESC")?;
        let rows = stmt
            .query_map([], |r| {
                Ok(StoryInfo {
                    id: r.get(0)?,
                    created: r.get(1)?,
                })
            })?
            .filter_map(Result::ok)
            .collect();
        Ok(rows)
    })
}

// ── Share images ────────────────────────────────────────────────────

/// Save a share card. The body is the PNG; the `x-path` header is the
/// base64 of the path the save dialog returned.
#[tauri::command]
pub fn wrapped_save_png(
    db: State<'_, WrappedDb>,
    request: tauri::ipc::Request<'_>,
) -> Result<(), String> {
    use base64::Engine as _;
    let tauri::ipc::InvokeBody::Raw(bytes) = request.body() else {
        return Err("expected the image".into());
    };
    let path = request
        .headers()
        .get("x-path")
        .and_then(|v| v.to_str().ok())
        .and_then(|v| base64::engine::general_purpose::STANDARD.decode(v).ok())
        .and_then(|v| String::from_utf8(v).ok())
        .ok_or("no path")?;
    let path = std::path::PathBuf::from(path);
    let png = path
        .extension()
        .and_then(|e| e.to_str())
        .is_some_and(|e| e.eq_ignore_ascii_case("png"));
    if !png || !path.is_absolute() || !bytes.starts_with(&[0x89, b'P', b'N', b'G']) {
        return Err("not a PNG".into());
    }
    std::fs::write(&path, bytes).map_err(|e| format!("Couldn't save the image: {e}"))?;
    if let Ok(mut saved) = db.saved.lock() {
        saved.push(path);
    }
    Ok(())
}

/// Show a share image saved this session in Explorer.
#[tauri::command]
pub fn wrapped_reveal(db: State<'_, WrappedDb>, path: String) -> Result<(), String> {
    let path = std::path::PathBuf::from(path);
    let known = db.saved.lock().map(|s| s.contains(&path)).unwrap_or(false);
    if !known {
        return Err("not a saved Wrapped image".into());
    }
    #[cfg(windows)]
    std::process::Command::new("explorer")
        .arg(format!("/select,{}", path.display()))
        .spawn()
        .map_err(|e| e.to_string())?;
    #[cfg(not(windows))]
    std::process::Command::new("xdg-open")
        .arg(path.parent().unwrap_or(&path))
        .spawn()
        .map_err(|e| e.to_string())?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn db() -> Connection {
        let c = Connection::open_in_memory().unwrap();
        migrate(&c).unwrap();
        c
    }

    #[test]
    fn songs_are_slimmed() {
        let item = json!({
            "id": "abc", "title": "Song", "album": "LP", "albumId": "MPRE1", "duration": 200, "explicit": false,
            "artists": [{"id": "UC1", "name": "Band"}],
            "thumbnails": [{"url": "s", "width": 60}, {"url": "l", "width": 544}],
            "playCount": "1M", "params": "x"
        });
        let s = slim_song(&item);
        assert_eq!(s["thumb"], "l");
        assert_eq!(s["artists"][0]["name"], "Band");
        assert!(s.get("params").is_none());
    }

    #[test]
    fn music_history_imports_once() {
        let dir = std::env::temp_dir().join(format!("velmora-wrapped-{}", std::process::id()));
        let _ = std::fs::create_dir_all(&dir);
        let music = dir.join("music.db");
        let _ = std::fs::remove_file(&music);
        let m = Connection::open(&music).unwrap();
        m.execute_batch(
            "CREATE TABLE plays (id INTEGER PRIMARY KEY, video_id TEXT, at INTEGER, seconds INTEGER, item TEXT);
             INSERT INTO plays (video_id, at, seconds, item) VALUES ('v1', 1000, 180, '{\"id\":\"v1\",\"title\":\"A\"}');",
        )
        .unwrap();
        drop(m);
        let c = db();
        import_music(&c, &music).unwrap();
        import_music(&c, &music).unwrap();
        let (n, at, end): (i64, i64, i64) = c
            .query_row(
                "SELECT COUNT(*), MIN(at), MAX(end_at) FROM events",
                [],
                |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?)),
            )
            .unwrap();
        assert_eq!((n, at, end), (1, 820_000, 1_000_000));
        let _ = std::fs::remove_dir_all(&dir);
    }
}
