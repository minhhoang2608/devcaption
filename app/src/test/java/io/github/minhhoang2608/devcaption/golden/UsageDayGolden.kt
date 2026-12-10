package io.github.minhhoang2608.devcaption.golden

import io.github.minhhoang2608.devcaption.data.db.UsageDayDao
import io.github.minhhoang2608.devcaption.data.db.UsageDayEntity
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.usage.RoomUsageCounter
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.utcDate
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** Plain-JVM [UsageDayDao]; inherits the `@Transaction` default methods. */
class InMemoryUsageDayDao : UsageDayDao {
  val rows = sortedMapOf<String, UsageDayEntity>()

  override suspend fun get(date: String) = rows[date]

  override suspend fun range(from: String, to: String) = rows.values.filter { it.date in from..to }

  override suspend fun insertIfAbsent(entity: UsageDayEntity) {
    rows.putIfAbsent(entity.date, entity)
  }

  override suspend fun incrementOpenRouterCalls(date: String) {
    rows.computeIfPresent(date) { _, e -> e.copy(openRouterCalls = e.openRouterCalls + 1) }
  }

  override suspend fun incrementOfflineCalls(date: String) {
    rows.computeIfPresent(date) { _, e -> e.copy(offlineCalls = e.offlineCalls + 1) }
  }

  override suspend fun incrementDeepgramSeconds(date: String, seconds: Long) {
    rows.computeIfPresent(date) { _, e -> e.copy(deepgramSeconds = e.deepgramSeconds + seconds) }
  }

  override suspend fun incrementSonioxSeconds(date: String, seconds: Long) {
    rows.computeIfPresent(date) { _, e -> e.copy(sonioxSeconds = e.sonioxSeconds + seconds) }
  }
}

private fun parseInstant(s: String): Instant =
  Instant.from(DateTimeFormatter.ISO_OFFSET_DATE_TIME.parse(s))

fun usageDayCase(input: JsonObject): JsonObject {
  val op = input.getValue("op").jsonPrimitive.content
  if (op == "date") {
    val instant = parseInstant(input.getValue("instant").jsonPrimitive.content)
    return buildJsonObject { put("date", JsonPrimitive(utcDate(instant))) }
  }
  val cap = input.getValue("dailyCap").jsonPrimitive.int
  val dao = InMemoryUsageDayDao()
  val counter = RoomUsageCounter(dao, FakeSettingsRepository(AppSettings(dailyCap = cap)))
  return runBlocking {
    when (op) {
      "count" -> {
        input.getValue("callsAt").jsonArray.forEach {
          counter.record(parseInstant(it.jsonPrimitive.content))
        }
        buildJsonObject {
          put(
            "perDay",
            buildJsonObject {
              dao.rows.values.forEach { put(it.date, JsonPrimitive(it.openRouterCalls)) }
            },
          )
        }
      }
      "remaining" -> {
        val now = Instant.parse("2026-12-15T12:00:00Z")
        repeat(input.getValue("usedToday").jsonPrimitive.int) { counter.record(now) }
        val allowed = mutableListOf<JsonPrimitive>()
        repeat(input.getValue("newCalls").jsonPrimitive.int) {
          val ok = counter.usage(now).remaining > 0
          if (ok) counter.record(now)
          allowed.add(JsonPrimitive(ok))
        }
        buildJsonObject {
          put("allowed", JsonArray(allowed))
          put("remainingAfter", JsonPrimitive(counter.usage(now).remaining))
        }
      }
      else -> error("unknown op $op")
    }
  }
}
