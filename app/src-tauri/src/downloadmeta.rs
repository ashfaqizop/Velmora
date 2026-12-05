// SPDX-License-Identifier: GPL-3.0-or-later
//! A saved copy of each download's title page, so Downloads can show cover
//! art and the title's page with no internet.
//!
//! Downloads are named after a label ("Dune (2021)", "Frieren S01E03") and
//! every file of one starts with it, so the copy is kept under that label in
//! `<app local data>/downloads-meta/index.json`, with the poster and backdrop
//! beside it as files. Files from before this existed are matched once by
//! name from the app (`missing` marks a label nothing was found for).

use std::collections::BTreeMap;
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use std::time::{Duration, SystemTime};

use base64::Engine as _;
use serde::{Deserialize, Serialize};
use serde_json::Value;
use tauri::State;

use crate::AppState;

pub struct DownloadMeta {
    dir: PathBuf,
    lock: Mutex<()>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct Entry {
    /// The TitleSummary.
    title: Value,
    /// The TitleDetail, when it was at hand.
    #[serde(default, skip_serializing_if = "Value::is_null")]
    detail: Value,
    /// The Target ("movie", or an episode).
    #[serde(default, skip_serializing_if = "Value::is_null")]
    target: Value,
    /// Image files beside the index.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    poster: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    backdrop: Option<String>,
    /// Nothing was found for this label; don't look again.
    #[serde(default, skip_serializing_if = "std::ops::Not::not")]
    missing: bool,
    saved: u64,
}

/// One saved title page, images inlined so they show offline.
#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Saved {
    label: String,
    title: Value,
    detail: Value,
    target: Value,
    poster: Option<String>,
    backdrop: Option<String>,
    missing: bool,
}

impl DownloadMeta {
    pub fn new(dir: PathBuf) -> Self {
        let _ = std::fs::create_dir_all(&dir);
        Self { dir, lock: Mutex::new(()) }
    }

    fn index_path(&self) -> PathBuf {
        self.dir.join("index.json")
    }

    fn read(&self) -> BTreeMap<String, Entry> {
        std::fs::read(self.index_path()).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default()
    }

    fn write(&self, index: &BTreeMap<String, Entry>) -> Result<(), String> {
        let text = serde_json::to_vec(index).map_err(|e| e.to_string())?;
        let tmp = self.dir.join("index.json.tmp");
        std::fs::write(&tmp, text).map_err(|e| e.to_string())?;
        std::fs::rename(&tmp, self.index_path()).map_err(|e| e.to_string())
    }
}

fn now() -> u64 {
    SystemTime::now().duration_since(SystemTime::UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0)
}

/// A file name for a label's image: letters and digits, then a hash so two
/// labels that clean up the same don't collide.
fn file_for(label: &str, what: &str) -> String {
    let clean: String = label.chars().filter(|c| c.is_ascii_alphanumeric()).take(40).collect();
    let mut h: u64 = 1469598103934665603;
    for b in label.bytes() {
        h ^= u64::from(b);
        h = h.wrapping_mul(1099511628211);
    }
    format!("{clean}-{h:016x}.{what}.img")
}

async fn fetch_image(state: &AppState, url: &str, dest: &Path) -> bool {
    if !url.starts_with("https://") {
        return false;
    }
    let client = state.engine.ctx().http.client().clone();
    let Ok(resp) = client.get(url).timeout(Duration::from_secs(20)).send().await else { return false };
    if !resp.status().is_success() {
        return false;
    }
    let Ok(bytes) = resp.bytes().await else { return false };
    if bytes.is_empty() || bytes.len() > 4 * 1024 * 1024 {
        return false;
    }
    tokio::fs::write(dest, &bytes).await.is_ok()
}

fn data_url(path: &Path) -> Option<String> {
    let bytes = std::fs::read(path).ok()?;
    let kind = if bytes.starts_with(&[0x89, b'P', b'N', b'G']) {
        "image/png"
    } else if bytes.starts_with(b"RIFF") {
        "image/webp"
    } else {
        "image/jpeg"
    };
    Some(format!("data:{kind};base64,{}", base64::engine::general_purpose::STANDARD.encode(bytes)))
}

/// Keep a copy of the title page for downloads named `label`. `title` is the
/// TitleSummary; `detail` the TitleDetail if the page had it. The poster and
/// backdrop are fetched now, while there's internet.
#[tauri::command]
pub async fn download_meta_save(
    state: State<'_, AppState>,
    meta: State<'_, DownloadMeta>,
    label: String,
    title: Value,
    detail: Option<Value>,
    target: Option<Value>,
) -> Result<(), String> {
    let label = label.trim().to_string();
    if label.is_empty() || label.len() > 300 || !title.is_object() {
        return Ok(());
    }
    let detail = detail.unwrap_or(Value::Null);
    let pick = |k: &str| {
        title
            .get(k)
            .and_then(Value::as_str)
            .or_else(|| detail.pointer(&format!("/summary/{k}")).and_then(Value::as_str))
    };
    let poster_url = pick("poster").map(str::to_string);
    let backdrop_url = pick("backdrop").map(str::to_string);

    let mut poster = None;
    if let Some(url) = &poster_url {
        let name = file_for(&label, "poster");
        if fetch_image(&state, url, &meta.dir.join(&name)).await {
            poster = Some(name);
        }
    }
    let mut backdrop = None;
    if let Some(url) = &backdrop_url {
        let name = file_for(&label, "backdrop");
        if fetch_image(&state, url, &meta.dir.join(&name)).await {
            backdrop = Some(name);
        }
    }

    let _guard = meta.lock.lock().map_err(|_| "busy".to_string())?;
    let mut index = meta.read();
    let old = index.remove(&label).unwrap_or_default();
    index.insert(
        label,
        Entry {
            title,
            detail: if detail.is_null() { old.detail } else { detail },
            target: target.unwrap_or(old.target),
            poster: poster.or(old.poster),
            backdrop: backdrop.or(old.backdrop),
            missing: false,
            saved: now(),
        },
    );
    meta.write(&index)
}

/// Note that nothing was found for `label`, so the app stops looking.
#[tauri::command]
pub fn download_meta_missing(meta: State<'_, DownloadMeta>, label: String) -> Result<(), String> {
    let _guard = meta.lock.lock().map_err(|_| "busy".to_string())?;
    let mut index = meta.read();
    index.entry(label).or_insert(Entry { missing: true, saved: now(), ..Default::default() });
    meta.write(&index)
}

/// Every saved title page.
#[tauri::command]
pub async fn download_meta_all(meta: State<'_, DownloadMeta>) -> Result<Vec<Saved>, String> {
    let index = meta.read();
    Ok(index
        .into_iter()
        .map(|(label, e)| Saved {
            poster: e.poster.as_deref().and_then(|n| data_url(&meta.dir.join(n))),
            backdrop: e.backdrop.as_deref().and_then(|n| data_url(&meta.dir.join(n))),
            label,
            title: e.title,
            detail: e.detail,
            target: e.target,
            missing: e.missing,
        })
        .collect())
}

/// Forget a label's saved page and its images (its files were deleted).
#[tauri::command]
pub fn download_meta_forget(meta: State<'_, DownloadMeta>, label: String) -> Result<(), String> {
    let _guard = meta.lock.lock().map_err(|_| "busy".to_string())?;
    let mut index = meta.read();
    if let Some(e) = index.remove(&label) {
        for n in [e.poster, e.backdrop].into_iter().flatten() {
            let _ = std::fs::remove_file(meta.dir.join(n));
        }
    }
    meta.write(&index)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn image_names_are_safe_and_distinct() {
        let a = file_for("Dune (2021)", "poster");
        let b = file_for("Dune 2021", "poster");
        assert!(a.starts_with("Dune2021-") && a.ends_with(".poster.img"));
        assert_ne!(a, b);
        assert!(file_for("../../x", "poster").starts_with("x-"));
    }
}
