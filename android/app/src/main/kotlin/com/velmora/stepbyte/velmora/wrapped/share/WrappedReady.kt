// SPDX-License-Identifier: GPL-3.0-or-later
// "Your Wrapped is ready" notices, ported from desktop's ready.ts: a new weekly
// (Monday), monthly (the 1st) or yearly (December) Wrapped has come out and has
// something in it. A WorkManager job checks every few hours; a notice goes out
// once per period, from 10 am local time. The first check on a phone only
// notes what is out already, so a new install gets no pile of notices.

package com.velmora.stepbyte.velmora.wrapped.share

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.velmora.stepbyte.MainActivity
import com.velmora.stepbyte.R
import com.velmora.stepbyte.velmora.wrapped.READY_CHECK_EVERY_MS
import com.velmora.stepbyte.velmora.wrapped.READY_PERIODS
import com.velmora.stepbyte.velmora.wrapped.WrappedLog
import com.velmora.stepbyte.velmora.wrapped.readyBody
import com.velmora.stepbyte.velmora.wrapped.readyCheck
import com.velmora.stepbyte.velmora.wrapped.readyMetaKey
import com.velmora.stepbyte.velmora.wrapped.readyTitle
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object WrappedReady {
  private const val TAG = "WrappedReady"
  private const val CHANNEL = "velmora_wrapped"
  private const val WORK = "velmora_wrapped_ready"

  /** Intent extra on MainActivity: "music" or "watch", the Wrapped to open. */
  const val EXTRA_OPEN = "velmora_open_wrapped"

  private fun prefs(c: Context) = c.getSharedPreferences("velmora_wrapped", Context.MODE_PRIVATE)

  /** Settings > Velmora > Wrapped. On by default. */
  fun enabled(c: Context): Boolean = prefs(c).getBoolean("ready_notify", true)

  fun setEnabled(c: Context, on: Boolean) = prefs(c).edit().putBoolean("ready_notify", on).apply()

  /** Queue the periodic check; keeps the one already queued. Call at app start. */
  fun schedule(context: Context) {
    runCatching {
      val every = maxOf(READY_CHECK_EVERY_MS, 15 * 60_000L)
      val request = PeriodicWorkRequestBuilder<WrappedReadyWorker>(every, TimeUnit.MILLISECONDS).build()
      WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }.onFailure { Log.w(TAG, "couldn't schedule the check", it) }
  }

  /** One pass over weekly, monthly and yearly. */
  suspend fun check(context: Context) {
    if (!enabled(context)) return
    WrappedLog.init(context)
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val tenAm = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalTime() >= java.time.LocalTime.of(10, 0)
    for (period in READY_PERIODS) {
      val key = readyMetaKey(period)
      val seen = WrappedLog.metaGet(key)
      val c = readyCheck(period, seen, now, zone)
      if (!c.changed) continue
      // First run: only note what is out. Otherwise wait for 10 am.
      if (!c.notify) {
        WrappedLog.metaSet(key, c.range.id)
        continue
      }
      if (!tenAm) continue
      val music = WrappedLog.events("music", c.range.start, c.range.end)
      val watch = WrappedLog.events("watch", c.range.start, c.range.end)
      WrappedLog.metaSet(key, c.range.id)
      val title = readyTitle(period, music.isNotEmpty(), watch.isNotEmpty()) ?: continue
      post(context, period.ordinal, title, readyBody(c.range), if (music.isNotEmpty()) "music" else "watch")
    }
  }

  private fun post(context: Context, id: Int, title: String, body: String, side: String) {
    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(NotificationChannel(CHANNEL, "Wrapped", NotificationManager.IMPORTANCE_DEFAULT))
    }
    val open =
      PendingIntent.getActivity(
        context,
        4200 + id,
        Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(EXTRA_OPEN, side).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val n =
      NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_velmora_wrapped)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(open)
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
        .build()
    runCatching { NotificationManagerCompat.from(context).notify(4200 + id, n) }
  }
}

/** The periodic check behind [WrappedReady]. */
class WrappedReadyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    try {
      WrappedReady.check(applicationContext)
    } catch (t: Exception) {
      Log.w("WrappedReady", "check failed", t)
    }
    return Result.success()
  }
}
