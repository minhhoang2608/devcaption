package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeModelListManager
import io.github.minhhoang2608.devcaption.domain.AddResult
import io.github.minhhoang2608.devcaption.domain.ModelEntry
import io.github.minhhoang2608.devcaption.domain.ModelListKind.TRANSLATE
import io.github.minhhoang2608.devcaption.domain.ModelListKind.VISION
import io.github.minhhoang2608.devcaption.domain.ModelListManager
import io.github.minhhoang2608.devcaption.domain.ModelRole.ACTIVE
import io.github.minhhoang2608.devcaption.domain.ModelRole.BACKUP
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** Model list operations over the stored settings, reopened like after a process restart. */
class ModelListPersistenceTest {
  @TempDir lateinit var dir: File

  /** Opens the settings file, runs [block] and closes it again. */
  private fun session(block: suspend (ModelListManager) -> Unit) = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    block(FakeModelListManager(DataStoreSettingsRepository(ds), FakeModelAvailability(), KNOWN))
    (scope.coroutineContext[Job])!!.cancelAndJoin()
  }

  /** Writes the entries exactly as 1.0.0-rc.7 does. */
  private fun writeRc7() = runBlocking {
    val scope = CoroutineScope(Dispatchers.IO + Job())
    val ds = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    ds.edit {
      it[stringPreferencesKey("models")] = "a:free\nb:free\nc:free"
      it[stringPreferencesKey("vision_model")] = "v1:free"
      it[stringPreferencesKey("vision_backup_model")] = "v2:free"
    }
    (scope.coroutineContext[Job])!!.cancelAndJoin()
  }

  @Test
  fun rc7ListsAreRead_firstIsActiveOthersBackup() {
    writeRc7()
    session {
      assertEquals(
        listOf(
          ModelEntry("a:free", ACTIVE),
          ModelEntry("b:free", BACKUP),
          ModelEntry("c:free", BACKUP),
        ),
        it.models(TRANSLATE).first(),
      )
      assertEquals(
        listOf(ModelEntry("v1:free", ACTIVE), ModelEntry("v2:free", BACKUP)),
        it.models(VISION).first(),
      )
    }
  }

  @Test
  fun translateMoveRemoveAndAddArePersisted() {
    writeRc7()
    session {
      assertTrue(it.move("c:free", up = true))
      assertTrue(it.move("a:free", up = false))
      assertFalse(it.move("c:free", up = true))
      assertFalse(it.move("unknown", up = true))
    }
    session {
      assertEquals(
        listOf(
          ModelEntry("c:free", ACTIVE),
          ModelEntry("a:free", BACKUP),
          ModelEntry("b:free", BACKUP),
        ),
        it.models(TRANSLATE).first(),
      )
      assertTrue(it.remove("c:free"))
      assertEquals(AddResult.Added, it.add("d:free"))
    }
    session {
      assertEquals(
        listOf(
          ModelEntry("a:free", ACTIVE),
          ModelEntry("b:free", BACKUP),
          ModelEntry("d:free", BACKUP),
        ),
        it.models(TRANSLATE).first(),
      )
      assertTrue(it.remove("b:free"))
      assertTrue(it.remove("d:free"))
      assertFalse(it.remove("a:free"))
    }
  }

  @Test
  fun visionMoveSwapsTheTwoModels() {
    writeRc7()
    session {
      assertFalse(it.move("v1:free", up = true, VISION))
      assertFalse(it.move("v2:free", up = false, VISION))
      assertTrue(it.move("v2:free", up = true, VISION))
    }
    session {
      assertEquals(
        listOf(ModelEntry("v2:free", ACTIVE), ModelEntry("v1:free", BACKUP)),
        it.models(VISION).first(),
      )
      assertTrue(it.move("v2:free", up = false, VISION))
    }
    session { assertEquals("v1:free", it.models(VISION).first().first().id) }
  }

  @Test
  fun visionRemovePromotesTheBackupAndKeepsTheLastModel() {
    writeRc7()
    session { assertTrue(it.remove("v1:free", VISION)) }
    session {
      assertEquals(listOf(ModelEntry("v2:free", ACTIVE)), it.models(VISION).first())
      assertFalse(it.remove("v2:free", VISION))
      assertFalse(it.move("v2:free", up = false, VISION))
      assertEquals(AddResult.Added, it.add("v3:free", VISION))
    }
    session {
      assertEquals(
        listOf(ModelEntry("v2:free", ACTIVE), ModelEntry("v3:free", BACKUP)),
        it.models(VISION).first(),
      )
      assertTrue(it.remove("v3:free", VISION))
      assertEquals(listOf(ModelEntry("v2:free", ACTIVE)), it.models(VISION).first())
    }
  }

  @Test
  fun visionAddAppendsAndRefusesUnknownIds() {
    writeRc7()
    session {
      assertEquals(AddResult.NotFound, it.add("unknown", VISION))
      assertEquals(AddResult.AlreadyInList, it.add("v1:free", VISION))
      assertEquals(listOf("v1:free", "v2:free"), it.models(VISION).first().map { m -> m.id })
      assertEquals(AddResult.Added, it.add(" v3:free ", VISION))
      assertEquals(
        listOf("v1:free", "v2:free", "v3:free"),
        it.models(VISION).first().map { m -> m.id },
      )
      assertEquals(
        listOf("a:free", "b:free", "c:free"),
        it.models(TRANSLATE).first().map { m -> m.id },
      )
    }
  }

  private companion object {
    val KNOWN = setOf("a:free", "b:free", "c:free", "d:free", "v1:free", "v2:free", "v3:free")
  }
}
