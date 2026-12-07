// SPDX-License-Identifier: GPL-3.0-or-later
// A finished Wrapped is kept as JSON in WrappedLog's stories table.

package com.velmora.stepbyte.velmora.wrapped.ui

import com.velmora.stepbyte.velmora.wrapped.Art
import com.velmora.stepbyte.velmora.wrapped.Bars
import com.velmora.stepbyte.velmora.wrapped.Big
import com.velmora.stepbyte.velmora.wrapped.Card
import com.velmora.stepbyte.velmora.wrapped.Chip
import com.velmora.stepbyte.velmora.wrapped.Hero
import com.velmora.stepbyte.velmora.wrapped.Layout
import com.velmora.stepbyte.velmora.wrapped.Period
import com.velmora.stepbyte.velmora.wrapped.Persona
import com.velmora.stepbyte.velmora.wrapped.Range
import com.velmora.stepbyte.velmora.wrapped.Row
import com.velmora.stepbyte.velmora.wrapped.Side
import com.velmora.stepbyte.velmora.wrapped.Story
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object WrappedStoryJson {
  private val json = Json { ignoreUnknownKeys = true }

  fun encode(s: Story): String = json.encodeToString(JsonElement.serializer(), story(s))

  /** Null when the text isn't a story this version understands. */
  fun decode(text: String): Story? =
    runCatching { readStory(json.parseToJsonElement(text).jsonObject) }.getOrNull()

  private fun str(v: String?): JsonElement = if (v == null) kotlinx.serialization.json.JsonNull else JsonPrimitive(v)

  private fun art(a: Art) = buildJsonObject {
    put("url", str(a.url))
    put("shape", JsonPrimitive(a.shape))
    put("icon", JsonPrimitive(a.icon))
  }

  private fun row(r: Row) = buildJsonObject {
    put("name", JsonPrimitive(r.name))
    put("sub", str(r.sub))
    put("art", r.art?.let { art(it) } ?: kotlinx.serialization.json.JsonNull)
    put("value", str(r.value))
  }

  private fun card(c: Card) = buildJsonObject {
    put("id", JsonPrimitive(c.id))
    put("layout", JsonPrimitive(c.layout.name))
    put("kicker", JsonPrimitive(c.kicker))
    put("title", JsonPrimitive(c.title))
    put("sub", str(c.sub))
    c.big?.let { b -> put("big", buildJsonObject { put("value", JsonPrimitive(b.value)); put("unit", JsonPrimitive(b.unit)) }) }
    c.hero?.let { h ->
      put("hero", buildJsonObject {
        put("art", art(h.art))
        put("name", JsonPrimitive(h.name))
        put("sub", str(h.sub))
      })
    }
    c.rows?.let { rs -> put("rows", buildJsonArray { rs.forEach { add(row(it)) } }) }
    c.bars?.let { b ->
      put("bars", buildJsonObject {
        put("values", buildJsonArray { b.values.forEach { add(JsonPrimitive(it)) } })
        put("labels", buildJsonArray { b.labels.forEach { add(JsonPrimitive(it)) } })
        put("peak", JsonPrimitive(b.peak))
        put("caption", JsonPrimitive(b.caption))
      })
    }
    c.chips?.let { cs ->
      put("chips", buildJsonArray {
        cs.forEach { add(buildJsonObject { put("icon", JsonPrimitive(it.icon)); put("label", JsonPrimitive(it.label)); put("value", JsonPrimitive(it.value)) }) }
      })
    }
    c.persona?.let { p -> put("persona", buildJsonObject { put("name", JsonPrimitive(p.name)); put("line", JsonPrimitive(p.line)) }) }
  }

  private fun story(s: Story) = buildJsonObject {
    put("v", JsonPrimitive(1))
    put("side", JsonPrimitive(s.side.kind))
    put("range", buildJsonObject {
      put("period", JsonPrimitive(s.range.period.name))
      put("start", JsonPrimitive(s.range.start))
      put("end", JsonPrimitive(s.range.end))
      put("label", JsonPrimitive(s.range.label))
      put("id", JsonPrimitive(s.range.id))
    })
    put("cards", buildJsonArray { s.cards.forEach { add(card(it)) } })
  }

  private fun JsonObject.s(k: String): String? = (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
  private fun JsonObject.o(k: String): JsonObject? = this[k] as? JsonObject
  private fun JsonObject.a(k: String): JsonArray? = this[k] as? JsonArray

  private fun readArt(o: JsonObject) = Art(o.s("url"), o.s("shape") ?: "square", o.s("icon") ?: "")

  private fun readRow(o: JsonObject) = Row(o.s("name") ?: "", o.s("sub"), o.o("art")?.let { readArt(it) }, o.s("value"))

  private fun readCard(o: JsonObject): Card =
    Card(
      id = o.s("id") ?: "",
      layout = Layout.valueOf(o.s("layout") ?: "QUIET"),
      kicker = o.s("kicker") ?: "",
      title = o.s("title") ?: "",
      sub = o.s("sub"),
      big = o.o("big")?.let { Big(it["value"]?.jsonPrimitive?.doubleOrNull ?: 0.0, it.s("unit") ?: "") },
      hero = o.o("hero")?.let { h -> Hero(readArt(h.o("art") ?: JsonObject(emptyMap())), h.s("name") ?: "", h.s("sub")) },
      rows = o.a("rows")?.map { readRow(it.jsonObject) },
      bars = o.o("bars")?.let { b ->
        Bars(
          values = b.a("values")?.map { it.jsonPrimitive.doubleOrNull ?: 0.0 } ?: emptyList(),
          labels = b.a("labels")?.map { it.jsonPrimitive.contentOrNull ?: "" } ?: emptyList(),
          peak = b["peak"]?.jsonPrimitive?.longOrNull?.toInt() ?: 0,
          caption = b.s("caption") ?: "",
        )
      },
      chips = o.a("chips")?.map { c -> c.jsonObject.let { Chip(it.s("icon") ?: "", it.s("label") ?: "", it.s("value") ?: "") } },
      persona = o.o("persona")?.let { Persona(it.s("name") ?: "", it.s("line") ?: "") },
    )

  private fun readStory(o: JsonObject): Story {
    val r = o.o("range")!!
    return Story(
      side = Side.of(o.s("side") ?: "")!!,
      range = Range(
        period = Period.valueOf(r.s("period")!!),
        start = r["start"]!!.jsonPrimitive.longOrNull!!,
        end = r["end"]!!.jsonPrimitive.longOrNull!!,
        label = r.s("label") ?: "",
        id = r.s("id")!!,
      ),
      cards = o.a("cards")!!.map { readCard(it.jsonObject) },
    )
  }
}
