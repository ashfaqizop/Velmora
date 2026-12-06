// SPDX-License-Identifier: GPL-3.0-or-later
// The log behind Wrapped and That's a Wrap on the phone: a small SQLite file of
// its own (wrapped.db), the same tables as desktop's wrapped.rs. Echo's Room
// database is not touched, so a damaged or cleared music library never takes
// the log with it.
//
// events: one row per watch sitting or song play. A sitting grows while it
//   lasts, so a write keeps the longer copy. dirty marks rows the account
//   hasn't got yet; rev counts edits, so a push only settles the version it
//   sent.
// stories: finished Wrappeds, saved so a past one reopens as it was.
// meta: small values (sync cursor, owner account, import flags).

package com.velmora.stepbyte.velmora.wrapped

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** An event the account hasn't got yet, with the edit count it had when read. */
data class DirtyEvent(val event: WrappedEvent, val rev: Long)

/** A saved story: its id and when it was first saved (ms). */
data class StoryInfo(val id: String, val created: Long)

object WrappedLog {
  private const val TAG = "WrappedLog"
  private const val FILE = "wrapped.db"
  private const val VERSION = 1

  private val json = Json { ignoreUnknownKeys = true }
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val lock = Any()

  private var helper: Helper? = null

  private val _changed = MutableStateFlow(0L)

  /** Ticks (a new number) after every write, so screens can reload. */
  val changed: StateFlow<Long> = _changed.asStateFlow()

  private class Helper(context: Context) : SQLiteOpenHelper(context, FILE, null, VERSION) {
    override fun onConfigure(db: SQLiteDatabase) {
      super.onConfigure(db)
      db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
      db.execSQL(
        "CREATE TABLE IF NOT EXISTS events (" +
          "id TEXT PRIMARY KEY, kind TEXT NOT NULL, at INTEGER NOT NULL, end_at INTEGER NOT NULL, " +
          "secs INTEGER NOT NULL, data TEXT NOT NULL, dirty INTEGER NOT NULL DEFAULT 1, rev INTEGER NOT NULL DEFAULT 0)",
      )
      db.execSQL("CREATE INDEX IF NOT EXISTS events_end ON events(kind, end_at)")
      db.execSQL("CREATE INDEX IF NOT EXISTS events_dirty ON events(dirty)")
      db.execSQL("CREATE TABLE IF NOT EXISTS stories (id TEXT PRIMARY KEY, created INTEGER NOT NULL, data TEXT NOT NULL)")
      db.execSQL("CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
  }

  /** Open the log; safe to call more than once. */
  fun init(context: Context) {
    synchronized(lock) {
      if (helper == null) helper = Helper(context.applicationContext)
    }
  }

  private fun db(): SQLiteDatabase = synchronized(lock) { (helper ?: error("WrappedLog.init was not called")).writableDatabase }

  private fun valid(e: WrappedEvent): Boolean =
    e.id.length in 1..200 && (e.kind == "watch" || e.kind == "music") && e.at > 0 && e.end >= e.at && e.secs in 0..86_400

  private fun touch() {
    _changed.value = _changed.value + 1
  }

  // ---- Writing ----

  /** Add an event played on this phone, or grow it. Returns at once; the write happens on IO. */
  fun log(e: WrappedEvent) = log(listOf(e))

  fun log(events: List<WrappedEvent>) {
    scope.launch {
      try {
        logNow(events)
      } catch (t: Exception) {
        Log.w(TAG, "couldn't write to the log", t)
      }
    }
  }

  /** Same as [log] but waits for the write; for imports. */
  suspend fun logNow(events: List<WrappedEvent>) {
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        val d = db()
        d.beginTransaction()
        try {
          for (e in events.filter { valid(it) }) {
            // No upsert: Android 9 ships SQLite 3.22, which doesn't have it.
            d.execSQL(
              "INSERT OR IGNORE INTO events (id, kind, at, end_at, secs, data, dirty, rev) VALUES (?, ?, ?, ?, ?, ?, 1, 0)",
              arrayOf<Any>(e.id, e.kind, e.at, e.end, e.secs, e.data.toString()),
            )
            d.execSQL(
              "UPDATE events SET end_at = MAX(end_at, ?), secs = MAX(secs, ?), data = ?, dirty = 1, rev = rev + 1 WHERE id = ?",
              arrayOf<Any>(e.end, e.secs, e.data.toString(), e.id),
            )
          }
          d.setTransactionSuccessful()
        } finally {
          d.endTransaction()
        }
      }
    }
    touch()
  }

  /** Import rows that are already on the account's side of things: stored clean-dirty like a fresh play. */
  suspend fun importNew(events: List<WrappedEvent>) {
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        val d = db()
        d.beginTransaction()
        try {
          for (e in events.filter { valid(it) }) {
            d.execSQL(
              "INSERT OR IGNORE INTO events (id, kind, at, end_at, secs, data, dirty, rev) VALUES (?, ?, ?, ?, ?, ?, 1, 1)",
              arrayOf<Any>(e.id, e.kind, e.at, e.end, e.secs, e.data.toString()),
            )
          }
          d.setTransactionSuccessful()
        } finally {
          d.endTransaction()
        }
      }
    }
    touch()
  }

  /** Events from the account (other devices). They never count as edits made here. */
  suspend fun merge(events: List<WrappedEvent>) {
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        val d = db()
        d.beginTransaction()
        try {
          for (e in events.filter { valid(it) }) {
            d.execSQL(
              "INSERT OR IGNORE INTO events (id, kind, at, end_at, secs, data, dirty, rev) VALUES (?, ?, ?, ?, ?, ?, 0, 0)",
              arrayOf<Any>(e.id, e.kind, e.at, e.end, e.secs, e.data.toString()),
            )
            d.execSQL(
              "UPDATE events SET end_at = MAX(end_at, ?), data = CASE WHEN ? > secs THEN ? ELSE data END, secs = MAX(secs, ?) WHERE id = ?",
              arrayOf<Any>(e.end, e.secs, e.data.toString(), e.secs, e.id),
            )
          }
          d.setTransactionSuccessful()
        } finally {
          d.endTransaction()
        }
      }
    }
    touch()
  }

  // ---- Reading ----

  private fun parse(text: String): JsonObject = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: JsonObject(emptyMap())

  /** Every event of [kind] that ended in [from, to), oldest first. */
  suspend fun events(kind: String, from: Long, to: Long): List<WrappedEvent> =
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        db().rawQuery(
          "SELECT id, kind, at, end_at, secs, data FROM events WHERE kind = ? AND end_at >= ? AND end_at < ? ORDER BY at",
          arrayOf(kind, from.toString(), to.toString()),
        ).use { c ->
          val out = ArrayList<WrappedEvent>()
          while (c.moveToNext()) out.add(WrappedEvent(c.getString(0), c.getString(1), c.getLong(2), c.getLong(3), c.getLong(4), parse(c.getString(5))))
          out
        }
      }
    }

  /** When the log of [kind] starts (ms), if it has anything. */
  suspend fun first(kind: String): Long? =
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        db().rawQuery("SELECT MIN(at) FROM events WHERE kind = ?", arrayOf(kind)).use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
      }
    }

  // ---- Sync support ----

  /** Events the account hasn't got yet, oldest first. */
  suspend fun dirty(limit: Int): List<DirtyEvent> =
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        db().rawQuery(
          "SELECT id, kind, at, end_at, secs, data, rev FROM events WHERE dirty = 1 ORDER BY at LIMIT ?",
          arrayOf(limit.coerceIn(1, 1000).toString()),
        ).use { c ->
          val out = ArrayList<DirtyEvent>()
          while (c.moveToNext()) {
            out.add(DirtyEvent(WrappedEvent(c.getString(0), c.getString(1), c.getLong(2), c.getLong(3), c.getLong(4), parse(c.getString(5))), c.getLong(6)))
          }
          out
        }
      }
    }

  /** The account has these versions now (id to rev). Rows edited since stay dirty. */
  suspend fun settle(sent: List<Pair<String, Long>>) {
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        val d = db()
        d.beginTransaction()
        try {
          for ((id, rev) in sent) d.execSQL("UPDATE events SET dirty = 0 WHERE id = ? AND rev = ?", arrayOf<Any>(id, rev))
          d.setTransactionSuccessful()
        } finally {
          d.endTransaction()
        }
      }
    }
  }

  /** Drop events of [kind] that ended before [before] (ms); all of them with null. Null kind means both kinds. */
  suspend fun clear(kind: String?, before: Long?) {
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        val d = db()
        val limit = before ?: Long.MAX_VALUE
        if (kind != null) {
          d.execSQL("DELETE FROM events WHERE kind = ? AND end_at < ?", arrayOf<Any>(kind, limit))
        } else {
          d.execSQL("DELETE FROM events WHERE end_at < ?", arrayOf<Any>(limit))
        }
        if (limit == Long.MAX_VALUE) d.execSQL("DELETE FROM stories")
      }
    }
    touch()
  }

  // ---- Meta ----

  suspend fun metaGet(key: String): String? =
    withContext(Dispatchers.IO) {
      synchronized(lock) { db().rawQuery("SELECT value FROM meta WHERE key = ?", arrayOf(key)).use { c -> if (c.moveToFirst()) c.getString(0) else null } }
    }

  suspend fun metaSet(key: String, value: String) {
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        db().execSQL("INSERT OR REPLACE INTO meta (key, value) VALUES (?, ?)", arrayOf<Any>(key, value))
      }
    }
  }

  // ---- Saved stories (the story is a JSON string; the UI serializes it) ----

  suspend fun storyPut(id: String, data: String) {
    if (id.isEmpty() || id.length > 200) return
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        val d = db()
        // Saving again keeps the first created time.
        d.execSQL("INSERT OR IGNORE INTO stories (id, created, data) VALUES (?, ?, ?)", arrayOf<Any>(id, System.currentTimeMillis(), data))
        d.execSQL("UPDATE stories SET data = ? WHERE id = ?", arrayOf<Any>(data, id))
      }
    }
    touch()
  }

  suspend fun storyGet(id: String): String? =
    withContext(Dispatchers.IO) {
      synchronized(lock) { db().rawQuery("SELECT data FROM stories WHERE id = ?", arrayOf(id)).use { c -> if (c.moveToFirst()) c.getString(0) else null } }
    }

  /** Saved stories, newest first. */
  suspend fun storyList(): List<StoryInfo> =
    withContext(Dispatchers.IO) {
      synchronized(lock) {
        db().rawQuery("SELECT id, created FROM stories ORDER BY created DESC", null).use { c ->
          val out = ArrayList<StoryInfo>()
          while (c.moveToNext()) out.add(StoryInfo(c.getString(0), c.getLong(1)))
          out
        }
      }
    }

  suspend fun storyDelete(id: String) {
    withContext(Dispatchers.IO) { synchronized(lock) { db().execSQL("DELETE FROM stories WHERE id = ?", arrayOf<Any>(id)) } }
    touch()
  }
}
