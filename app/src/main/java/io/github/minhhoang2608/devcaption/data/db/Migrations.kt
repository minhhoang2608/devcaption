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

/** Adds the live-caption session and segment tables with the segment FTS4 index. */
val MIGRATION_4_5 =
  object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL(
        "CREATE TABLE IF NOT EXISTS `session` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
          "`title` TEXT NOT NULL, `titleFolded` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, " +
          "`durationSec` INTEGER NOT NULL DEFAULT 0, `llmCalls` INTEGER NOT NULL DEFAULT 0, " +
          "`offlineCalls` INTEGER NOT NULL DEFAULT 0)"
      )
      db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_startedAt` ON `session` (`startedAt`)")
      db.execSQL(
        "CREATE TABLE IF NOT EXISTS `segment` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
          "`sessionId` INTEGER NOT NULL, `speaker` INTEGER NOT NULL, `startMs` INTEGER NOT NULL, " +
          "`textEn` TEXT NOT NULL, `textVi` TEXT, `engine` TEXT, `textEnFolded` TEXT NOT NULL, " +
          "`textViFolded` TEXT NOT NULL, FOREIGN KEY(`sessionId`) REFERENCES `session`(`id`) " +
          "ON UPDATE NO ACTION ON DELETE CASCADE )"
      )
      db.execSQL("CREATE INDEX IF NOT EXISTS `index_segment_sessionId` ON `segment` (`sessionId`)")
      db.execSQL(
        "CREATE VIRTUAL TABLE IF NOT EXISTS `segment_fts` USING FTS4(`textEnFolded` TEXT NOT " +
          "NULL, `textViFolded` TEXT NOT NULL, content=`segment`)"
      )
      db.execSQL(
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_segment_fts_BEFORE_UPDATE " +
          "BEFORE UPDATE ON `segment` BEGIN DELETE FROM `segment_fts` WHERE `docid`=OLD.`rowid`; END"
      )
      db.execSQL(
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_segment_fts_BEFORE_DELETE " +
          "BEFORE DELETE ON `segment` BEGIN DELETE FROM `segment_fts` WHERE `docid`=OLD.`rowid`; END"
      )
      db.execSQL(
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_segment_fts_AFTER_UPDATE " +
          "AFTER UPDATE ON `segment` BEGIN INSERT INTO `segment_fts`(`docid`, `textEnFolded`, " +
          "`textViFolded`) VALUES (NEW.`rowid`, NEW.`textEnFolded`, NEW.`textViFolded`); END"
      )
      db.execSQL(
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_segment_fts_AFTER_INSERT " +
          "AFTER INSERT ON `segment` BEGIN INSERT INTO `segment_fts`(`docid`, `textEnFolded`, " +
          "`textViFolded`) VALUES (NEW.`rowid`, NEW.`textEnFolded`, NEW.`textViFolded`); END"
      )
    }
  }

/** Adds the per-session speaker names and "Tôi" flag. */
val MIGRATION_5_6 =
  object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL(
        "CREATE TABLE IF NOT EXISTS `speaker` (`sessionId` INTEGER NOT NULL, `index` INTEGER NOT " +
          "NULL, `name` TEXT, `color` INTEGER NOT NULL, `isMe` INTEGER NOT NULL DEFAULT 0, " +
          "PRIMARY KEY(`sessionId`, `index`), FOREIGN KEY(`sessionId`) REFERENCES `session`(`id`) " +
          "ON UPDATE NO ACTION ON DELETE CASCADE )"
      )
      db.execSQL("CREATE INDEX IF NOT EXISTS `index_speaker_sessionId` ON `speaker` (`sessionId`)")
    }
  }

/** Adds the session summary columns; existing sessions read back with status NONE. */
val MIGRATION_6_7 =
  object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE `session` ADD COLUMN `summaryText` TEXT")
      db.execSQL("ALTER TABLE `session` ADD COLUMN `summaryStatus` TEXT NOT NULL DEFAULT 'NONE'")
      db.execSQL("ALTER TABLE `session` ADD COLUMN `summaryError` TEXT")
      db.execSQL("ALTER TABLE `session` ADD COLUMN `summaryUpdatedAt` INTEGER")
    }
  }

/** Adds the pending-delete mark of a session; existing sessions stay visible (null). */
val MIGRATION_7_8 =
  object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE `session` ADD COLUMN `pendingDeleteAt` INTEGER")
    }
  }
