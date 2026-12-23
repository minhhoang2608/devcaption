package io.github.minhhoang2608.devcaption.data.glossary

import androidx.room.withTransaction
import io.github.minhhoang2608.devcaption.data.db.AppDatabase
import io.github.minhhoang2608.devcaption.data.db.GlossaryEntity
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.GlossaryRepository
import io.github.minhhoang2608.devcaption.domain.fold
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed glossary. Search compares the folded query with the folded term and translation
 * columns through LIKE, so it matches
 * [io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository].
 */
class RoomGlossaryRepository(private val db: AppDatabase) : GlossaryRepository {
  private val dao = db.glossaryDao()

  override fun observe(query: String): Flow<List<GlossaryEntry>> {
    val q = query.trim().fold()
    val rows = if (q.isEmpty()) dao.observeAll() else dao.observeSearch("%${escapeLike(q)}%")
    return rows.map { list -> list.map { it.toEntry() } }
  }

  override suspend fun add(entry: GlossaryEntry): Long = dao.insert(entry.toEntity(id = 0))

  override suspend fun update(entry: GlossaryEntry) = dao.update(entry.toEntity())

  override suspend fun delete(entry: GlossaryEntry) = dao.deleteById(entry.id)

  override suspend fun restore(entry: GlossaryEntry): Boolean =
    db.withTransaction {
      val clash = dao.findByTermFolded(entry.term.trim().fold())
      if (clash != null && clash.id != entry.id) false
      else dao.insertOrIgnore(entry.toEntity()) != -1L
    }

  override suspend fun upsertByTerm(entry: GlossaryEntry): Long =
    db.withTransaction {
      val existing = dao.findByTermFolded(entry.term.trim().fold())
      if (existing == null) {
        dao.insert(entry.toEntity(id = 0))
      } else {
        dao.update(entry.toEntity(id = existing.id))
        existing.id
      }
    }

  override suspend fun all(): List<GlossaryEntry> = dao.all().map { it.toEntry() }

  private fun escapeLike(s: String) =
    s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

  private fun GlossaryEntry.toEntity(id: Long = this.id) =
    GlossaryEntity(
      id = id,
      term = term,
      termFolded = term.trim().fold(),
      translation = translation,
      translationFolded = translation.fold(),
      keepEnglish = keepEnglish,
      note = note,
    )

  private fun GlossaryEntity.toEntry() =
    GlossaryEntry(
      id = id,
      term = term,
      translation = translation.orEmpty(),
      keepEnglish = keepEnglish,
      note = note,
    )
}
