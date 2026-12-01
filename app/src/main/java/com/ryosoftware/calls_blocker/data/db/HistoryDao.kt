package com.ryosoftware.calls_blocker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getFirst(limit: Int): List<HistoryEntry>

    @Query("SELECT * FROM history WHERE instr(phone_number, :query) > 0 ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun searchFirst(query: String, limit: Int): List<HistoryEntry>

    @Query("SELECT COUNT(*) FROM history")
    fun countAll(): Flow<Int>

    @Query("SELECT COUNT(*) FROM history WHERE instr(phone_number, :query) > 0")
    fun countSearch(query: String): Flow<Int>

    @Query("SELECT * FROM history")
    suspend fun getAllList(): List<HistoryEntry>

    @Insert
    suspend fun insert(entry: HistoryEntry)

    @Insert
    suspend fun insertAll(entries: List<HistoryEntry>)

    @Delete
    suspend fun delete(entry: HistoryEntry)

    @Query("DELETE FROM history WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM history WHERE phone_number = :phoneNumber")
    suspend fun deleteByPhoneNumber(phoneNumber: String)

    @Query("DELETE FROM history WHERE timestamp < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int

    @Query("SELECT COUNT(*) FROM history WHERE phone_number = :phoneNumber")
    suspend fun countByPhoneNumber(phoneNumber: String): Int

    @Query("DELETE FROM history")
    suspend fun clearAll()
}
