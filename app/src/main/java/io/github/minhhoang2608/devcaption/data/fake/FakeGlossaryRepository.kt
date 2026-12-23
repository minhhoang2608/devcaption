package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.GlossaryRepository
import io.github.minhhoang2608.devcaption.domain.fold
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeGlossaryRepository : GlossaryRepository {
  private val entries =
    MutableStateFlow(
      listOf(
        GlossaryEntry(1, "deploy", "triển khai"),
        GlossaryEntry(2, "pull request", "yêu cầu hợp nhất"),
        GlossaryEntry(3, "backlog", "danh sách tồn đọng"),
        GlossaryEntry(4, "requirement", "yêu cầu"),
        GlossaryEntry(5, "on-call", "trực sự cố"),
        GlossaryEntry(6, "triển khai", "deploy", keepEnglish = true),
      )
    )
  private var nextId = 7L

  override fun observe(query: String): Flow<List<GlossaryEntry>> {
    val q = query.fold()
    return entries.map { list ->
      list
        .filter { q.isBlank() || it.term.fold().contains(q) || it.translation.fold().contains(q) }
        .sortedBy { it.term.fold() }
    }
  }

  override suspend fun add(entry: GlossaryEntry): Long {
    val id = nextId++
    entries.value = entries.value + entry.copy(id = id)
    return id
  }

  override suspend fun update(entry: GlossaryEntry) {
    entries.value = entries.value.map { if (it.id == entry.id) entry else it }
  }

  override suspend fun delete(entry: GlossaryEntry) {
    entries.value = entries.value.filterNot { it.id == entry.id }
  }

  override suspend fun restore(entry: GlossaryEntry): Boolean {
    val key = entry.term.trim().fold()
    if (entries.value.any { it.id == entry.id || it.term.trim().fold() == key }) return false
    entries.value = entries.value + entry
    if (entry.id >= nextId) nextId = entry.id + 1
    return true
  }

  override suspend fun upsertByTerm(entry: GlossaryEntry): Long {
    val key = entry.term.trim().fold()
    val existing = entries.value.firstOrNull { it.term.trim().fold() == key }
    if (existing == null) return add(entry)
    update(entry.copy(id = existing.id))
    return existing.id
  }

  override suspend fun all(): List<GlossaryEntry> = entries.value
}
