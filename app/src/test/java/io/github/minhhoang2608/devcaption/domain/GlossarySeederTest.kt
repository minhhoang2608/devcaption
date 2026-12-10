package io.github.minhhoang2608.devcaption.domain

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.db.AppDatabase
import io.github.minhhoang2608.devcaption.data.fake.FakeSeedFlag
import io.github.minhhoang2608.devcaption.data.glossary.RoomGlossaryRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GlossarySeederTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private lateinit var db: AppDatabase
  private lateinit var repo: RoomGlossaryRepository
  private val flag = FakeSeedFlag()

  @Before
  fun setUp() {
    db = AppDatabase.inMemory(context)
    repo = RoomGlossaryRepository(db)
  }

  @After fun tearDown() = db.close()

  private fun seeder(f: SeedFlag = flag) =
    GlossarySeeder(repo, f) {
      context.assets.open("glossary-seed.json").use { it.readBytes().toString(Charsets.UTF_8) }
    }

  @Test
  fun freshDatabase_seedsAtLeast150IncludingNamedTerms() = runBlocking {
    seeder().seedIfNeeded()
    val all = repo.all()
    assertTrue(all.size >= 150)
    val terms = all.map { it.term }
    for (t in listOf("deploy", "pull request", "backlog", "requirement", "on-call")) {
      assertTrue(t, t in terms)
    }
    assertTrue(flag.seeded)
  }

  @Test
  fun secondRun_doesNotDuplicate() = runBlocking {
    seeder().seedIfNeeded()
    val n = repo.all().size
    flag.seeded = false
    seeder().seedIfNeeded()
    assertEquals(n, repo.all().size)
  }

  @Test
  fun userEditedDeploy_survivesSecondStart() = runBlocking {
    seeder().seedIfNeeded()
    val deploy = repo.all().first { it.term == "deploy" }
    repo.update(deploy.copy(translation = "đẩy lên prod"))
    val n = repo.all().size
    seeder(flag).seedIfNeeded()
    assertEquals("đẩy lên prod", repo.all().first { it.term == "deploy" }.translation)
    assertEquals(n, repo.all().size)
  }

  @Test
  fun userEditedDeploy_survivesEvenWhenFlagLost() = runBlocking {
    seeder().seedIfNeeded()
    val deploy = repo.all().first { it.term == "deploy" }
    repo.update(deploy.copy(translation = "đẩy lên prod"))
    val n = repo.all().size
    seeder(FakeSeedFlag()).seedIfNeeded()
    assertEquals("đẩy lên prod", repo.all().first { it.term == "deploy" }.translation)
    assertEquals(n, repo.all().size)
  }

  @Test
  fun deletedSeedEntry_staysDeleted() = runBlocking {
    seeder().seedIfNeeded()
    repo.delete(repo.all().first { it.term == "backlog" })
    seeder().seedIfNeeded()
    assertTrue(repo.all().none { it.term == "backlog" })
  }
}
