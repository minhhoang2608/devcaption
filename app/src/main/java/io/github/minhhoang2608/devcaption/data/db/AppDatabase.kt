package io.github.minhhoang2608.devcaption.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Version 2 (history + FTS4). Version bumps need real Migrations, never destructive fallback. */
@Database(
  entities =
    [GlossaryEntity::class, UsageDayEntity::class, HistoryEntity::class, HistoryFtsEntity::class],
  version = 2,
  exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun glossaryDao(): GlossaryDao

  abstract fun usageDayDao(): UsageDayDao

  abstract fun historyDao(): HistoryDao

  companion object {
    const val FILE_NAME = "devcaption.db"

    fun build(context: Context): AppDatabase =
      Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, FILE_NAME)
        .addMigrations(MIGRATION_1_2)
        .build()

    fun inMemory(context: Context): AppDatabase =
      Room.inMemoryDatabaseBuilder(context.applicationContext, AppDatabase::class.java).build()
  }
}
