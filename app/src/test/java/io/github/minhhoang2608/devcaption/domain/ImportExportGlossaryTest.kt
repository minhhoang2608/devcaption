package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.domain.GlossaryCsv.Reason
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ImportExportGlossaryTest {
  private val h = "term,translation,keep_english,note\r\n"

  @Test
  fun importingExportedFileSkipsNothing() = runTest {
    val src = FakeGlossaryRepository()
    val csv = ExportGlossary(src)()
    val dst = FakeGlossaryRepository()
    val r = ImportGlossary(dst)(csv)
    assertEquals(0, r.skipped)
    assertEquals(6, r.updated)
    assertEquals(0, r.added)
    assertEquals(6, dst.all().size)
    val r2 = ImportGlossary(dst)("${h}new one,mới,false,\r\n")
    assertEquals(1, r2.added)
    assertEquals(7, dst.all().size)
  }

  @Test
  fun existingTermInAnyCasingIsUpdated() = runTest {
    val repo = FakeGlossaryRepository()
    val r = ImportGlossary(repo)("${h} DEPLOY ,phát hành,false,\r\n")
    assertEquals(1, r.updated)
    assertEquals(0, r.added)
    assertEquals("phát hành", repo.all().single { it.id == 1L }.translation)
    assertEquals(1, repo.all().count { it.term.trim().fold() == "deploy" })
  }

  @Test
  fun duplicateTermInSameFileDoesNotDuplicate() = runTest {
    val repo = FakeGlossaryRepository()
    val r = ImportGlossary(repo)("${h}foo,a,false,\r\nFOO,b,false,\r\n")
    assertEquals(1, r.added)
    assertEquals(1, r.updated)
    assertEquals(1, repo.all().count { it.term.fold() == "foo" })
    assertEquals("b", repo.all().single { it.term.fold() == "foo" }.translation)
  }

  @Test
  fun badRowsAreSkippedOthersImported() = runTest {
    val repo = FakeGlossaryRepository()
    val r =
      ImportGlossary(repo)(
        "${h}a,1,false,\r\nb,2,true,\r\n,3,true,\r\nc,4,maybe,\r\ndeploy,5,false,\r\n"
      )
    assertEquals(2, r.added)
    assertEquals(1, r.updated)
    assertEquals(2, r.skipped)
    assertEquals(
      listOf(
        GlossaryCsv.CsvRowError(4, Reason.MISSING_TERM),
        GlossaryCsv.CsvRowError(5, Reason.BAD_KEEP_ENGLISH),
      ),
      r.errors,
    )
  }
}
