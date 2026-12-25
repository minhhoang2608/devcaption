package io.github.minhhoang2608.devcaption.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Version 7 (v7 session summary; v6 speaker; v5 sessions, segments + FTS4; v4
 * glossary.translationFolded; v3 history + FTS4). Version bumps need real Migrations, never
 * destructive fallback.
 */
@Database(
  entities =
    [
      GlossaryEntity::class,
      UsageDayEntity::class,
      HistoryEntity::class,
      HistoryFtsEntity::class,
      SessionEntity::class,
      SegmentEntity::class,
      SegmentFtsEntity::class,
      SpeakerEntity::class,
    ],
  version = 8,
  exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun glossaryDao(): GlossaryDao

  abstract fun usageDayDao(): UsageDayDao

  abstract fun historyDao(): HistoryDao

  abstract fun sessionDao(): SessionDao

  companion object {
    const val FILE_NAME = "devcaption.db"

    /** On-disk database of the E2E build, so data survives a process restart inside a flow. */
    const val E2E_FILE_NAME = "devcaption-e2e.db"

    fun build(context: Context, fileName: String = FILE_NAME): AppDatabase =
      Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, fileName)
        .addMigrations(
          MIGRATION_1_2,
          MIGRATION_2_3,
          MIGRATION_3_4,
          MIGRATION_4_5,
          MIGRATION_5_6,
          MIGRATION_6_7,
          MIGRATION_7_8,
        )
        .build()

    fun inMemory(context: Context): AppDatabase =
      Room.inMemoryDatabaseBuilder(context.applicationContext, AppDatabase::class.java).build()
  }
}
