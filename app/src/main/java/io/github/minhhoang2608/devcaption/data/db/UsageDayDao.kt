package io.github.minhhoang2608.devcaption.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface UsageDayDao {
  @Query("SELECT * FROM usage_day WHERE date = :date")
  suspend fun get(date: String): UsageDayEntity?

  @Query("SELECT * FROM usage_day WHERE date >= :from AND date <= :to ORDER BY date")
  suspend fun range(from: String, to: String): List<UsageDayEntity>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIfAbsent(entity: UsageDayEntity)

  @Query("UPDATE usage_day SET openRouterCalls = openRouterCalls + 1 WHERE date = :date")
  suspend fun incrementOpenRouterCalls(date: String)

  @Query("UPDATE usage_day SET deepgramSeconds = deepgramSeconds + :seconds WHERE date = :date")
  suspend fun incrementDeepgramSeconds(date: String, seconds: Long)

  @Query("UPDATE usage_day SET sonioxSeconds = sonioxSeconds + :seconds WHERE date = :date")
  suspend fun incrementSonioxSeconds(date: String, seconds: Long)

  @Query("UPDATE usage_day SET offlineCalls = offlineCalls + 1 WHERE date = :date")
  suspend fun incrementOfflineCalls(date: String)

  @Transaction
  suspend fun addOfflineCall(date: String) {
    insertIfAbsent(UsageDayEntity(date))
    incrementOfflineCalls(date)
  }

  @Transaction
  suspend fun addOpenRouterCall(date: String) {
    insertIfAbsent(UsageDayEntity(date))
    incrementOpenRouterCalls(date)
  }

  @Transaction
  suspend fun addDeepgramSeconds(date: String, seconds: Long) {
    insertIfAbsent(UsageDayEntity(date))
    incrementDeepgramSeconds(date, seconds)
  }

  @Transaction
  suspend fun addSonioxSeconds(date: String, seconds: Long) {
    insertIfAbsent(UsageDayEntity(date))
    incrementSonioxSeconds(date, seconds)
  }
}
