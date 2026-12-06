package com.velmora.stepbyte.velmora.downloads

import android.content.Context
import android.util.Log
import com.velmora.stepbyte.engine.Target
import com.velmora.stepbyte.engine.Title
import com.velmora.stepbyte.engine.TitleDetailInfo
import com.velmora.stepbyte.engine.TitleSummary
import com.velmora.stepbyte.engine.Universe
import com.velmora.stepbyte.velmora.player.PlayerPrefs
import com.velmora.stepbyte.velmora.screens.DetailCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject

/**
 * A saved copy of each download's title page, so Downloads can show cover art
 * and the title's page with no internet (the desktop app's downloadmeta.rs).
 *
 * Files are named after a label ("Dune (2021)", "Frieren"; an episode saves
 * under its show's name) and a file belongs to the saved page whose label it
 * starts with. The copy sits in `files/downloads-meta/index.json` with the
 * poster and backdrop beside it as `.img` files.
 */
object DownloadMeta {
  private const val TAG = "DownloadMeta"
  private const val MAX_IMAGE = 4 * 1024 * 1024

  @Serializable
  private data class Entry(
    /** The title's `provider:id`, to find its page again. */
    val key: String? = null,
    val title: JsonObject = JsonObject(emptyMap()),
    val detail: JsonObject? = null,
    val target: JsonObject? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    /** Nothing was found for this label; don't look again. */
    val missing: Boolean = false,
    val saved: Long = 0,
  )

  /** One saved title page, with its images as local files (when they're there). */
  class Saved(
    val label: String,
    val key: String?,
    val title: TitleSummary?,
    val detail: TitleDetailInfo?,
    val poster: File?,
    val backdrop: File?,
    val missing: Boolean,
    val saved: Long,
  )

  /** What a file name was probably saved under, and what to search for. */
  class Guess(val label: String, val query: String, val year: Int?, val target: Target)

  private val lock = Any()
  private lateinit var dir: File
  private var entries: Map<String, Entry> = emptyMap()

  private val _saved = MutableStateFlow<List<Saved>>(emptyList())
  val saved: StateFlow<List<Saved>> = _saved.asStateFlow()

  fun init(context: Context) {
    if (::dir.isInitialized) return
    dir = File(context.applicationContext.filesDir, "downloads-meta").apply { mkdirs() }
    synchronized(lock) {
      entries = read()
      publish()
    }
  }

  private fun indexFile() = File(dir, "index.json")

  private fun read(): Map<String, Entry> =
    runCatching { Universe.json.decodeFromString(MapSerializer(String.serializer(), Entry.serializer()), indexFile().readText()) }.getOrDefault(emptyMap())

  private fun write(map: Map<String, Entry>) {
    runCatching {
      val tmp = File(dir, "index.json.tmp")
      tmp.writeText(Universe.json.encodeToString(MapSerializer(String.serializer(), Entry.serializer()), map))
      if (!tmp.renameTo(indexFile())) {
        indexFile().delete()
        tmp.renameTo(indexFile())
      }
    }
      .onFailure { Log.w(TAG, "couldn't save the index", it) }
  }

  /** Callers hold [lock]. */
  private fun publish() {
    _saved.value =
      entries.map { (label, e) ->
        Saved(
          label = label,
          key = e.key,
          title = if (e.missing) null else runCatching { Universe.json.decodeFromJsonElement(TitleSummary.serializer(), e.title) }.getOrNull(),
          detail = e.detail?.let { d -> runCatching { Universe.json.decodeFromJsonElement(TitleDetailInfo.serializer(), d) }.getOrNull() },
          poster = e.poster?.let { File(dir, it) }?.takeIf { it.isFile },
          backdrop = e.backdrop?.let { File(dir, it) }?.takeIf { it.isFile },
          missing = e.missing,
          saved = e.saved,
        )
      }
  }

  // ── Naming ──

  /** The label a download is saved under: "Dune (2021)" for a movie, the show's name for episodes. */
  fun labelFor(title: TitleSummary, episode: Boolean): String =
    if (episode) title.name.trim() else title.name.trim() + (title.year?.let { " ($it)" } ?: "")

  /** A file name for a label's image: letters and digits, then a hash so two labels that clean up the same don't collide. */
  private fun fileFor(label: String, what: String): String {
    val clean = label.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }.take(40)
    var h = 1469598103934665603L
    for (b in label.toByteArray(Charsets.UTF_8)) {
      h = (h xor (b.toLong() and 0xff)) * 1099511628211L
    }
    return "$clean-${java.lang.Long.toHexString(h).padStart(16, '0')}.$what.img"
  }

  /** The label a file was probably saved under, and what to search for. */
  fun guess(fileTitle: String): Guess {
    Regex("""^(.*?)\s+S(\d{1,2})E(\d{1,3})\b""", RegexOption.IGNORE_CASE).find(fileTitle)?.let { m ->
      val name = m.groupValues[1].trim()
      return Guess(name, name, null, Target.Episode(m.groupValues[2].toInt(), m.groupValues[3].toInt()))
    }
    Regex("""^(.*?)\s*\((\d{4})\)""").find(fileTitle)?.let { m ->
      val name = m.groupValues[1].trim()
      val year = m.groupValues[2].toInt()
      return Guess("$name ($year)", name, year, Target.Movie)
    }
    val bare = fileTitle.replace(Regex("""\s+(\d{3,4}p|4k|2160p|web|bluray|hdrip).*$""", RegexOption.IGNORE_CASE), "").trim().ifEmpty { fileTitle }
    return Guess(bare, bare, null, Target.Movie)
  }

  // ── Reading ──

  /** Every saved page, missing marks included. */
  fun all(): List<Saved> = _saved.value

  /** Is there an entry for [label] (a page, or a mark that none was found)? */
  fun has(label: String): Boolean = synchronized(lock) { entries.containsKey(label) }

  fun isMissing(label: String): Boolean = synchronized(lock) { entries[label]?.missing == true }

  /** The saved page a file belongs to: the longest label it starts with. */
  fun of(fileTitle: String): Saved? {
    var best: Saved? = null
    for (s in _saved.value) {
      if (s.missing || !fileTitle.startsWith(s.label)) continue
      if (fileTitle.length > s.label.length) {
        val next = fileTitle[s.label.length]
        if (next != ' ' && next != '.') continue
      }
      if (best == null || s.label.length > best.label.length) best = s
    }
    return best
  }

  /** TitleDetailInfo as JSON, to keep next to the title. */
  fun encodeDetail(info: TitleDetailInfo): JsonObject? =
    runCatching { Universe.json.encodeToJsonElement(TitleDetailInfo.serializer(), info) as? JsonObject }.getOrNull()

  // ── Writing ──

  /**
   * Keep a copy of the title page for downloads named [label]. [titleJson] is
   * the TitleSummary, [detailJson] the details if the page had them. The poster
   * and backdrop are fetched now, while there's internet; ones already saved
   * are kept.
   */
  suspend fun save(label: String, titleJson: JsonObject, detailJson: JsonObject?, target: Target) {
    if (!::dir.isInitialized) return
    val name = label.trim()
    if (name.isEmpty() || name.length > 300) return
    val summary = runCatching { Universe.json.decodeFromJsonElement(TitleSummary.serializer(), titleJson) }.getOrNull() ?: return
    val before = synchronized(lock) { entries[name] }
    val posterName = fileFor(name, "poster")
    val backdropName = fileFor(name, "backdrop")
    var poster: String? = null
    var backdrop: String? = null
    withContext(Dispatchers.IO) {
      val posterUrl = summary.poster
      val backdropUrl = summary.backdrop
      if (File(dir, posterName).isFile) {
        poster = posterName
      } else if (posterUrl != null && fetch(posterUrl, File(dir, posterName))) {
        poster = posterName
      }
      if (File(dir, backdropName).isFile) {
        backdrop = backdropName
      } else if (backdropUrl != null && fetch(backdropUrl, File(dir, backdropName))) {
        backdrop = backdropName
      }
    }
    val entry =
      Entry(
        key = "${summary.origin.provider}:${summary.origin.id}",
        title = titleJson,
        detail = detailJson ?: before?.detail,
        target = target.toJson(),
        poster = poster,
        backdrop = backdrop,
        missing = false,
        saved = System.currentTimeMillis(),
      )
    synchronized(lock) {
      entries = entries + (name to entry)
      write(entries)
      publish()
    }
  }

  /** Mark that nothing was found for [label], so it isn't looked for again. */
  fun missing(label: String) {
    if (!::dir.isInitialized) return
    val name = label.trim()
    if (name.isEmpty()) return
    synchronized(lock) {
      if (entries.containsKey(name)) return
      entries = entries + (name to Entry(missing = true, saved = System.currentTimeMillis()))
      write(entries)
      publish()
    }
  }

  /** Drop a label's saved page and its images (call when all of its files are gone). */
  fun forget(label: String) {
    if (!::dir.isInitialized) return
    synchronized(lock) {
      val e = entries[label] ?: return
      listOfNotNull(e.poster, e.backdrop).forEach { runCatching { File(dir, it).delete() } }
      entries = entries - label
      write(entries)
      publish()
    }
  }

  @Volatile private var backfilling = false

  /**
   * Save pages for older downloads, a few at a time and only on an unmetered
   * network. First finished downloads this app knows ([records]) that have no
   * page; then files in the download folder that no record owns, found by name
   * through the engine's search.
   */
  suspend fun backfill(context: Context, records: List<DownloadRecord>, max: Int = 4) {
    if (!::dir.isInitialized || backfilling || PlayerPrefs.metered(context)) return
    backfilling = true
    try {
      var left = max
      for (r in records) {
        if (left <= 0 || PlayerPrefs.metered(context)) return
        if (r.phase != DownloadPhase.Done) continue
        val summary = runCatching { Universe.json.decodeFromJsonElement(TitleSummary.serializer(), r.title) }.getOrNull() ?: continue
        val label = labelFor(summary, r.season != null)
        if (has(label)) continue
        val info = DetailCache.get("${summary.origin.provider}:${summary.origin.id}")?.info
        save(label, r.title, info?.let { encodeDetail(it) }, r.target)
        left--
      }
      val known = records.mapNotNull { it.path }.toSet()
      val files = runCatching { Universe.get(context).downloadsLibrary() }.getOrDefault(emptyList())
      for (f in files) {
        if (left <= 0 || PlayerPrefs.metered(context)) return
        if (f.path in known || of(f.title) != null) continue
        val g = guess(f.title)
        if (has(g.label)) continue
        val hit = find(context, g.query, g.year, g.target is Target.Episode)
        if (hit != null) save(g.label, hit.json, null, g.target) else missing(g.label)
        left--
      }
    } finally {
      backfilling = false
    }
  }

  private suspend fun find(context: Context, query: String, year: Int?, episodic: Boolean): Title? {
    val all = runCatching { Universe.get(context).search(query) }.getOrDefault(emptyList())
    if (all.isEmpty()) return null
    fun norm(s: String) = s.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
    fun fits(t: Title): Boolean {
      val y = t.value.year
      return (!episodic || t.value.kind != "movie") && (year == null || y == null || kotlin.math.abs(y - year) <= 1)
    }
    return all.firstOrNull { fits(it) && norm(it.value.name) == norm(query) } ?: all.firstOrNull { fits(it) }
  }

  private fun fetch(url: String, dest: File): Boolean {
    if (!url.startsWith("https://")) return false
    var conn: HttpURLConnection? = null
    return try {
      conn = URL(url).openConnection() as HttpURLConnection
      conn.connectTimeout = 15_000
      conn.readTimeout = 20_000
      conn.instanceFollowRedirects = true
      if (conn.responseCode !in 200..299) {
        false
      } else {
        val bytes = conn.inputStream.use { it.readBytes() }
        if (bytes.isEmpty() || bytes.size > MAX_IMAGE) {
          false
        } else {
          dest.writeBytes(bytes)
          true
        }
      }
    } catch (e: Exception) {
      false
    } finally {
      conn?.disconnect()
    }
  }
}
