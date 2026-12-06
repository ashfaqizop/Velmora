// SPDX-License-Identifier: GPL-3.0-or-later
// Keeping Wrapped's log the same on every device you sign in on. A port of
// app/src/lib/wrapped/sync.ts against the same tables (supabase/wrapped.sql).
//
// The log is append-mostly: each device pushes the events it played (the
// server keeps the longest copy of a sitting) and pulls everyone else's
// through a synced_at cursor. "Clear history" travels as a reset mark, so it
// reaches the other devices too. Plays made offline stay dirty and go up the
// next time this runs, however many there are (in batches). Errors here are
// logged and never stop anything else.

package com.velmora.stepbyte.velmora.wrapped

import android.util.Log
import com.velmora.stepbyte.velmora.account.AccountState
import com.velmora.stepbyte.velmora.account.Supa
import com.velmora.stepbyte.velmora.account.VelmoraAccount
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

object WrappedSync {
  private const val TAG = "WrappedSync"
  private const val PAGE = 500

  private val json = Json { ignoreUnknownKeys = true }
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val busy = Mutex()
  private var started = false

  /** Follow the account: catch up whenever a confirmed, online sign-in shows up. */
  fun start() {
    if (started) return
    started = true
    scope.launch {
      VelmoraAccount.state.collect { s -> if (s is AccountState.SignedIn && !s.offline) run() }
    }
  }

  /** One pass: adopt owner, pull resets, pull events, push what's dirty. Quiet when signed out or offline. */
  suspend fun run() {
    val account = VelmoraAccount.state.value as? AccountState.SignedIn ?: return
    if (!busy.tryLock()) return
    try {
      val uid = account.profile.id.ifEmpty { VelmoraAccount.uid ?: return }
      val token = VelmoraAccount.accessToken() ?: return
      adoptOwner(uid)
      pullResets(token)
      pull(token)
      push(token)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Supa.Offline) {
      Log.i(TAG, "sync waits for the network: ${e.message}")
    } catch (e: Exception) {
      Log.w(TAG, "sync failed", e)
    } finally {
      busy.unlock()
    }
  }

  /** Forget the history of [kind] here and on every other device, from now back. */
  suspend fun clear(kind: String) {
    val token = if (VelmoraAccount.state.value is AccountState.SignedIn) VelmoraAccount.accessToken() else null
    if (token != null) {
      val reply = Supa.request("POST", "${Supa.BASE}/rest/v1/rpc/wrapped_clear", buildJsonObject { put("clear_kind", kind) }.toString(), token = token)
      if (!reply.ok) throw IllegalStateException("wrapped_clear: HTTP ${reply.code} ${reply.body.take(200)}")
      WrappedLog.metaSet("reset:$kind", System.currentTimeMillis().toString())
    }
    WrappedLog.clear(kind, null)
  }

  /** A different account on this phone starts from its own log, not the last one's. */
  private suspend fun adoptOwner(uid: String) {
    val owner = WrappedLog.metaGet("owner")
    if (owner == uid) return
    if (owner != null) {
      WrappedLog.clear(null, null)
      WrappedLog.metaSet("cursor", "")
      WrappedLog.metaSet("reset:watch", "0")
      WrappedLog.metaSet("reset:music", "0")
    }
    // Played before signing in for the first time: it becomes this account's.
    WrappedLog.metaSet("owner", uid)
  }

  private fun JsonObject.str(k: String): String? = this[k]?.jsonPrimitive?.contentOrNull

  private fun time(iso: String?): Long? = iso?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

  private fun rows(body: String): List<JsonObject> = (json.parseToJsonElement(body) as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()

  private suspend fun pullResets(token: String) {
    val reply = Supa.request("GET", "${Supa.BASE}/rest/v1/wrapped_resets?select=kind,before", token = token)
    if (!reply.ok) throw IllegalStateException("wrapped_resets: HTTP ${reply.code}")
    for (r in rows(reply.body)) {
      val kind = r.str("kind") ?: continue
      val before = time(r.str("before")) ?: continue
      val seen = WrappedLog.metaGet("reset:$kind")?.toLongOrNull() ?: 0L
      if (before <= seen) continue
      WrappedLog.clear(kind, before)
      WrappedLog.metaSet("reset:$kind", before.toString())
    }
  }

  private suspend fun pull(token: String) {
    var at = WrappedLog.metaGet("cursor") ?: ""
    while (true) {
      // gte so rows sharing the last timestamp aren't missed; merging twice is harmless.
      val filter = if (at.isNotEmpty()) "&synced_at=gte.${URLEncoder.encode(at, "UTF-8")}" else ""
      val reply =
        Supa.request(
          "GET",
          "${Supa.BASE}/rest/v1/wrapped_events?select=id,kind,started_at,ended_at,secs,data,synced_at&order=synced_at.asc&limit=$PAGE$filter",
          token = token,
        )
      if (!reply.ok) throw IllegalStateException("wrapped_events: HTTP ${reply.code}")
      val page = rows(reply.body)
      if (page.isEmpty()) break
      val events =
        page.mapNotNull { r ->
          val id = r.str("id") ?: return@mapNotNull null
          val kind = r.str("kind") ?: return@mapNotNull null
          val at0 = time(r.str("started_at")) ?: return@mapNotNull null
          val end = time(r.str("ended_at")) ?: return@mapNotNull null
          val secs = r["secs"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
          val data = r["data"] as? JsonObject ?: JsonObject(emptyMap())
          WrappedEvent(id, kind, at0, end, secs, data)
        }
      WrappedLog.merge(events)
      val last = page.last().str("synced_at") ?: break
      val same = last == at
      at = last
      WrappedLog.metaSet("cursor", at)
      if (page.size < PAGE || same) break
    }
  }

  private suspend fun push(token: String) {
    // No page limit: a long offline stretch all goes up in one run.
    while (true) {
      val dirty = WrappedLog.dirty(PAGE)
      if (dirty.isEmpty()) return
      val batch =
        buildJsonArray {
          for (d in dirty) {
            val e = d.event
            add(
              buildJsonObject {
                put("id", e.id)
                put("kind", e.kind)
                put("started_at", Instant.ofEpochMilli(e.at).toString())
                put("ended_at", Instant.ofEpochMilli(e.end).toString())
                put("secs", e.secs)
                put("data", e.data)
              },
            )
          }
        }
      val reply = Supa.request("POST", "${Supa.BASE}/rest/v1/rpc/wrapped_push", buildJsonObject { put("rows", batch) }.toString(), token = token)
      if (!reply.ok) throw IllegalStateException("wrapped_push: HTTP ${reply.code} ${reply.body.take(200)}")
      WrappedLog.settle(dirty.map { it.event.id to it.rev })
      if (dirty.size < PAGE) return
    }
  }
}
