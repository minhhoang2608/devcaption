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
    assertEquals(3, flag.version)
  }

  @Test
  fun secondRun_doesNotDuplicate() = runBlocking {
    seeder().seedIfNeeded()
    val n = repo.all().size
    flag.version = 0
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

  @Test
  fun upgradeFromVersionOne_addsOnlyNewTerms_andKeepsDeletedAndUserEntries() = runBlocking {
    // An install seeded before versions existed: only the version-1 entries, minus one deletion.
    val v1 = GlossarySeed.parseVersioned(seedJson()).filter { it.since == 1 }.map { it.entry }
    for (e in v1) repo.upsertByTerm(e)
    repo.delete(repo.all().first { it.term == "backlog" })
    repo.upsertByTerm(GlossaryEntry(term = "Sidecar", translation = "xe kèm", keepEnglish = false))
    val upgraded = FakeSeedFlag(version = 1)

    seeder(upgraded).seedIfNeeded()

    val all = repo.all()
    assertTrue(all.none { it.term == "backlog" })
    assertEquals("xe kèm", all.single { it.term.equals("sidecar", ignoreCase = true) }.translation)
    for (t in listOf("readiness probe", "liveness probe", "init container", "rollout")) {
      assertTrue(t, all.any { it.term == t && it.keepEnglish })
    }
    assertEquals(3, upgraded.version)
  }

  @Test
  fun alreadyOnLatestVersion_addsNothing() = runBlocking {
    seeder(FakeSeedFlag(version = 3)).seedIfNeeded()
    assertTrue(repo.all().isEmpty())
  }

  @Test
  fun upgradeFromVersionTwo_addsOnlyPlurals_andKeepsDeletedTermDeleted() = runBlocking {
    val v2 = GlossarySeed.parseVersioned(seedJson()).filter { it.since <= 2 }.map { it.entry }
    for (e in v2) repo.upsertByTerm(e)
    repo.delete(repo.all().first { it.term == "sidecar" })
    val n = repo.all().size
    val upgraded = FakeSeedFlag(version = 2)

    seeder(upgraded).seedIfNeeded()

    val all = repo.all()
    val v3 = GlossarySeed.parseVersioned(seedJson()).count { it.since == 3 }
    assertEquals(n + v3, all.size)
    assertTrue(all.none { it.term == "sidecar" })
    assertTrue(all.any { it.term == "pods" && it.keepEnglish })
    assertEquals(3, upgraded.version)
  }

  private fun seedJson() =
    context.assets.open("glossary-seed.json").use { it.readBytes().toString(Charsets.UTF_8) }
}
