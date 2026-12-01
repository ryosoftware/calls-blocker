package com.ryosoftware.calls_blocker.data.repository

import com.ryosoftware.calls_blocker.data.db.Action
import com.ryosoftware.calls_blocker.data.db.Number
import com.ryosoftware.calls_blocker.data.db.NumberDao
import com.ryosoftware.calls_blocker.data.db.Type
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NumberRepository(private val dao: NumberDao) {
    private val mutex = Mutex()

    @Volatile
    private var loaded = false

    @Volatile
    private var blockedExact: Set<String> = emptySet()

    @Volatile
    private var allowedExact: Set<String> = emptySet()

    @Volatile
    private var blockedPrefixesByLength: Map<Int, Set<String>> = emptyMap()

    @Volatile
    private var allowedPrefixesByLength: Map<Int, Set<String>> = emptyMap()

    val incomingExactBlocks: Flow<List<Number>> =
        dao.getByType(Action.BLOCK, Type.EXACT_COINCIDENCE)

    val incomingPrefixBlocks: Flow<List<Number>> =
        dao.getByType(Action.BLOCK, Type.PREFIX)

    val incomingExactAllows: Flow<List<Number>> =
        dao.getByType(Action.ALLOW, Type.EXACT_COINCIDENCE)

    val incomingPrefixAllows: Flow<List<Number>> =
        dao.getByType(Action.ALLOW, Type.PREFIX)

    val blockedNumbersCount: Flow<Int> = dao.getCountByAction(Action.BLOCK)
    val allowedNumbersCount: Flow<Int> = dao.getCountByAction(Action.ALLOW)

    private class Snapshot(
        val blockedExact: Set<String>,
        val allowedExact: Set<String>,
        val blockedPrefixesByLength: Map<Int, Set<String>>,
        val allowedPrefixesByLength: Map<Int, Set<String>>,
    )

    private suspend fun readSnapshot(): Snapshot = Snapshot(
        blockedExact = dao.getNumbersByType(Action.BLOCK, Type.EXACT_COINCIDENCE).toHashSet(),
        allowedExact = dao.getNumbersByType(Action.ALLOW, Type.EXACT_COINCIDENCE).toHashSet(),
        blockedPrefixesByLength = groupPrefixesByLength(dao.getNumbersByType(Action.BLOCK, Type.PREFIX)),
        allowedPrefixesByLength = groupPrefixesByLength(dao.getNumbersByType(Action.ALLOW, Type.PREFIX)),
    )

    private fun applySnapshot(snapshot: Snapshot) {
        blockedExact = snapshot.blockedExact
        allowedExact = snapshot.allowedExact
        blockedPrefixesByLength = snapshot.blockedPrefixesByLength
        allowedPrefixesByLength = snapshot.allowedPrefixesByLength
    }

    private fun groupPrefixesByLength(prefixes: List<String>): Map<Int, Set<String>> =
        prefixes.groupBy { it.length }.mapValues { it.value.toHashSet() }

    private suspend fun ensureLoaded() {
        if (loaded) return

        mutex.withLock {
            if (loaded) return

            applySnapshot(readSnapshot())
            loaded = true
        }
    }

    suspend fun refresh() {
        mutex.withLock {
            applySnapshot(readSnapshot())
            loaded = true
        }
    }

    private fun addToIndexes(number: Number) {
        when (number.action) {
            Action.BLOCK -> when (number.type) {
                Type.EXACT_COINCIDENCE -> blockedExact = blockedExact + number.phoneNumber
                Type.PREFIX -> blockedPrefixesByLength = blockedPrefixesByLength.addPrefix(number.phoneNumber)
            }

            Action.ALLOW -> when (number.type) {
                Type.EXACT_COINCIDENCE -> allowedExact = allowedExact + number.phoneNumber
                Type.PREFIX -> allowedPrefixesByLength = allowedPrefixesByLength.addPrefix(number.phoneNumber)
            }
        }
    }

    private fun removeFromIndexes(number: Number) {
        when (number.action) {
            Action.BLOCK -> when (number.type) {
                Type.EXACT_COINCIDENCE -> blockedExact = blockedExact - number.phoneNumber
                Type.PREFIX -> blockedPrefixesByLength = blockedPrefixesByLength.removePrefix(number.phoneNumber)
            }

            Action.ALLOW -> when (number.type) {
                Type.EXACT_COINCIDENCE -> allowedExact = allowedExact - number.phoneNumber
                Type.PREFIX -> allowedPrefixesByLength = allowedPrefixesByLength.removePrefix(number.phoneNumber)
            }
        }
    }

    private fun Map<Int, Set<String>>.addPrefix(prefix: String): Map<Int, Set<String>> {
        val current = this[prefix.length].orEmpty()
        return this + (prefix.length to (current + prefix))
    }

    private fun Map<Int, Set<String>>.removePrefix(prefix: String): Map<Int, Set<String>> {
        val current = this[prefix.length] ?: return this
        val updated = current - prefix
        return if (updated.isEmpty()) this - prefix.length else this + (prefix.length to updated)
    }

    suspend fun add(phoneNumber: String, description: String, action: Action, type: Type) {
        val number = Number(phoneNumber = phoneNumber, description = description, action = action, type = type)

        mutex.withLock {
            dao.insert(number)

            if (loaded) addToIndexes(number)
        }
    }

    suspend fun addAll(numbers: List<Triple<String, Type, String?>>): Int {
        ensureLoaded()

        val entries = numbers.map { (phoneNumber, type, description) ->
            Number(phoneNumber = phoneNumber, description = description ?: "", action = Action.BLOCK, type = type)
        }

        return mutex.withLock {
            val before = blockedExact.size + blockedPrefixesByLength.values.sumOf { it.size }

            entries.chunked(500).forEach { chunk -> dao.insertAll(chunk) }
            entries.forEach { addToIndexes(it) }

            val after = blockedExact.size + blockedPrefixesByLength.values.sumOf { it.size }
            after - before
        }
    }

    suspend fun remove(number: Number) {
        mutex.withLock {
            dao.delete(number)

            if (loaded) removeFromIndexes(number)
        }
    }

    suspend fun updateDescription(number: Number) {
        dao.updateDescription(number.id, number.description)
    }

    suspend fun removeByPhoneNumber(phoneNumber: String) {
        mutex.withLock {
            dao.deleteByPhoneNumber(phoneNumber, Action.BLOCK)
            dao.deleteByPhoneNumber(phoneNumber, Action.ALLOW)

            if (loaded) applySnapshot(readSnapshot())
        }
    }

    suspend fun removeEntries(ids: List<Long>) {
        mutex.withLock {
            ids.chunked(500).forEach { chunk -> dao.deleteByIds(chunk) }

            if (loaded) applySnapshot(readSnapshot())
        }
    }

    suspend fun isIncomingBlockedExact(phoneNumber: String): Boolean {
        ensureLoaded()

        return phoneNumber in blockedExact
    }

    suspend fun isIncomingBlockedByPrefix(phoneNumber: String): Boolean {
        ensureLoaded()

        return blockedPrefixesByLength.matches(phoneNumber)
    }

    suspend fun isIncomingAllowedExact(phoneNumber: String): Boolean {
        ensureLoaded()

        return phoneNumber in allowedExact
    }

    suspend fun isIncomingAllowedByPrefix(phoneNumber: String): Boolean {
        ensureLoaded()

        return allowedPrefixesByLength.matches(phoneNumber)
    }

    suspend fun isIncomingAddedExact(phoneNumber: String): Boolean =
        isIncomingBlockedExact(phoneNumber) || isIncomingAllowedExact(phoneNumber)

    suspend fun isIncomingAddedPrefix(prefix: String): Boolean {
        ensureLoaded()

        return prefix in (blockedPrefixesByLength[prefix.length] ?: emptySet()) ||
            prefix in (allowedPrefixesByLength[prefix.length] ?: emptySet())
    }

    private fun Map<Int, Set<String>>.matches(phoneNumber: String): Boolean =
        any { (length, prefixes) ->
            phoneNumber.length >= length && phoneNumber.take(length) in prefixes
        }
}
