package io.github.minhhoang2608.devcaption.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.minhhoang2608.devcaption.domain.fold

/** Adds the history table, its createdAt index and the FTS4 index with content-sync triggers. */
val MIGRATION_1_2 =
  object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL(
        "CREATE TABLE IF NOT EXISTS `history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
          "`source` TEXT NOT NULL, `result` TEXT NOT NULL, `sourceFolded` TEXT NOT NULL, " +
          "`resultFolded` TEXT NOT NULL, `direction` TEXT NOT NULL, `engine` TEXT NOT NULL, " +
          "`favorite` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL)"
      )
      db.execSQL("CREATE INDEX IF NOT EXISTS `index_history_createdAt` ON `history` (`createdAt`)")
      db.execSQL(
        "CREATE VIRTUAL TABLE IF NOT EXISTS `history_fts` USING FTS4(`sourceFolded` TEXT NOT " +
          "NULL, `resultFolded` TEXT NOT NULL, content=`history`)"
      )
      db.execSQL(
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_history_fts_BEFORE_UPDATE " +
          "BEFORE UPDATE ON `history` BEGIN DELETE FROM `history_fts` WHERE `docid`=OLD.`rowid`; END"
      )
      db.execSQL(
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_history_fts_BEFORE_DELETE " +
          "BEFORE DELETE ON `history` BEGIN DELETE FROM `history_fts` WHERE `docid`=OLD.`rowid`; END"
      )
      db.execSQL(
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_history_fts_AFTER_UPDATE " +
          "AFTER UPDATE ON `history` BEGIN INSERT INTO `history_fts`(`docid`, `sourceFolded`, " +
          "`resultFolded`) VALUES (NEW.`rowid`, NEW.`sourceFolded`, NEW.`resultFolded`); END"
      )
      db.execSQL(
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_history_fts_AFTER_INSERT " +
          "AFTER INSERT ON `history` BEGIN INSERT INTO `history_fts`(`docid`, `sourceFolded`, " +
          "`resultFolded`) VALUES (NEW.`rowid`, NEW.`sourceFolded`, NEW.`resultFolded`); END"
      )
      db.execSQL("INSERT INTO `history_fts`(`history_fts`) VALUES('rebuild')")
    }
  }

/** Adds the per-day count of offline (ML Kit) translations to `usage_day`. */
val MIGRATION_2_3 =
  object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE `usage_day` ADD COLUMN `offlineCalls` INTEGER NOT NULL DEFAULT 0")
    }
  }

/** Adds the folded translation column to `glossary` and backfills it with the Kotlin fold. */
val MIGRATION_3_4 =
  object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE `glossary` ADD COLUMN `translationFolded` TEXT NOT NULL DEFAULT ''")
      val rows = mutableListOf<Pair<Long, String>>()
      db.query("SELECT id, translation FROM glossary WHERE translation IS NOT NULL").use {
        while (it.moveToNext()) rows += it.getLong(0) to it.getString(1)
      }
      for ((id, translation) in rows) {
        db.execSQL(
          "UPDATE glossary SET translationFolded = ? WHERE id = ?",
          arrayOf(translation.fold(), id),
        )
      }
    }
  }
