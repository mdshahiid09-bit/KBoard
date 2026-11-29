package com.kboard.shahid.app.data.repository

import com.kboard.shahid.app.data.local.ClipboardDao
import com.kboard.shahid.app.data.local.ClipboardItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class ClipboardRepository(private val dao: ClipboardDao) {

    val itemsFlow: Flow<List<ClipboardItemEntity>> = dao.observeItems()

    suspend fun saveClip(text: String) = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 5000) return@withContext
        val now = System.currentTimeMillis()
        val existing = dao.findByText(trimmed)
        if (existing != null) {
            dao.updateTimestamp(existing.id, now)
        } else {
            dao.insert(ClipboardItemEntity(text = trimmed, timestamp = now))
            dao.trimToLimit()
        }
    }

    suspend fun togglePin(item: ClipboardItemEntity) = withContext(Dispatchers.IO) {
        dao.setPinned(item.id, !item.isPinned)
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        dao.delete(id)
    }

    suspend fun clearUnpinned() = withContext(Dispatchers.IO) {
        dao.clearUnpinned()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAll()
    }

    suspend fun purgeExpired(expiryHours: Int) = withContext(Dispatchers.IO) {
        if (expiryHours <= 0) return@withContext
        val cutoff = System.currentTimeMillis() - expiryHours * 3_600_000L
        dao.deleteExpired(cutoff)
    }
}
