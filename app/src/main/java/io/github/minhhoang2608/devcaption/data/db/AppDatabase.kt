package io.github.minhhoang2608.devcaption.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Version 1. Later versions need real Migrations, never destructive fallback. */
@Database(
  entities = [GlossaryEntity::class, UsageDayEntity::class],
  version = 1,
  exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun glossaryDao(): GlossaryDao

  abstract fun usageDayDao(): UsageDayDao

  companion object {
    const val FILE_NAME = "devcaption.db"

    fun build(context: Context): AppDatabase =
      Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, FILE_NAME).build()

    fun inMemory(context: Context): AppDatabase =
      Room.inMemoryDatabaseBuilder(context.applicationContext, AppDatabase::class.java).build()
  }
}
