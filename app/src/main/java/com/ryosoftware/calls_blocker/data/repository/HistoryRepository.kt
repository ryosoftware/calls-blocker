package com.ryosoftware.calls_blocker.data.repository

import com.ryosoftware.calls_blocker.data.db.HistoryDao
import com.ryosoftware.calls_blocker.data.db.HistoryEntry
import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {
    fun countAll(): Flow<Int> = dao.countAll()

    fun countSearch(query: String): Flow<Int> = dao.countSearch(query)

    suspend fun getFirst(limit: Int): List<HistoryEntry> = dao.getFirst(limit)

    suspend fun searchFirst(query: String, limit: Int): List<HistoryEntry> = dao.searchFirst(query, limit)

    suspend fun getAllList(): List<HistoryEntry> = dao.getAllList()

    suspend fun add(entry: HistoryEntry) = dao.insert(entry)

    suspend fun remove(entry: HistoryEntry) = dao.delete(entry)

    suspend fun removeEntries(ids: List<Long>) {
        ids.chunked(500).forEach { chunk -> dao.deleteByIds(chunk) }
    }

    suspend fun removeByPhoneNumber(phoneNumber: String) = dao.deleteByPhoneNumber(phoneNumber)

    suspend fun countByPhoneNumber(phoneNumber: String): Int = dao.countByPhoneNumber(phoneNumber)

    suspend fun prune(retentionDays: Int, now: Long = System.currentTimeMillis()): Int {
        if (retentionDays <= 0) return 0

        val cutoff = now - retentionDays.toLong() * DAY_MILLIS
        return dao.deleteOlderThan(cutoff)
    }

    companion object {
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
