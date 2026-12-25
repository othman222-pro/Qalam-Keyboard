package com.qalam.keyboard.clipboard

import com.qalam.keyboard.common.Clock
import com.qalam.keyboard.common.SystemClock
import com.qalam.keyboard.common.TextGuard
import com.qalam.keyboard.database.ClipboardDao
import com.qalam.keyboard.database.ClipboardEntryEntity
import com.qalam.keyboard.security.ContentCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

class ClipboardRepository(
    private val dao: ClipboardDao,
    private val cipher: ContentCipher,
    private val clock: Clock = SystemClock
) {
    fun observeItems(): Flow<List<ClipboardItem>> {
        return dao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    suspend fun getAllItems(): List<ClipboardItem> {
        return dao.getAll().map { it.toDomain() }
    }

    suspend fun searchItems(query: String): List<ClipboardItem> {
        val all = getAllItems()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return all
        return all.filter {
            it.text.contains(trimmed, ignoreCase = true) ||
                it.mimeType.contains(trimmed, ignoreCase = true)
        }
    }

    /**
     * Saves a clipboard item while preventing duplicates and applying retention rules.
     * Never saves empty text (unless a mediaUri is supplied) or sensitive content.
     */
    suspend fun saveItem(
        text: String,
        mimeType: String = "text/plain",
        mediaUri: String? = null,
        explicitType: ClipboardContentType? = null,
        isSensitive: Boolean = false,
        maxUnpinned: Int = ClipboardRetentionPolicy.DEFAULT_MAX_UNPINNED,
        retentionHours: Int = ClipboardRetentionPolicy.DEFAULT_RETENTION_HOURS
    ): Long? {
        if (isSensitive) return null
        if (text.isBlank() && mediaUri.isNullOrBlank()) return null

        val normalizedKey = if (!mediaUri.isNullOrBlank()) "$mediaUri|$text" else text
        val hash = sha256(normalizedKey)
        val now = clock.currentTimeMillis()
        val existing = dao.findByHash(hash)

        if (existing != null) {
            // Preserve pin state & pinned order while bumping timestamps so newest appears first.
            val updated = existing.copy(
                createdAt = if (existing.isPinned) existing.createdAt else now,
                updatedAt = now
            )
            dao.update(updated)
            return existing.id
        }

        val type = explicitType ?: classifyContent(text, mimeType, mediaUri)
        val encrypted = cipher.encrypt(text)
        val entity = ClipboardEntryEntity(
            encryptedContent = encrypted,
            contentHash = hash,
            contentType = type.name,
            mimeType = mimeType,
            mediaUri = mediaUri,
            isPinned = false,
            pinnedOrder = 0,
            createdAt = now,
            updatedAt = now,
            contentLength = text.length
        )
        val id = dao.insert(entity)
        applyRetentionCleanup(maxUnpinned, retentionHours)
        return id
    }

    suspend fun togglePin(id: Long): Boolean {
        val existing = dao.getById(id) ?: return false
        val newPinned = !existing.isPinned
        val order = if (newPinned) dao.getMaxPinnedOrder() + 1 else 0
        dao.update(
            existing.copy(
                isPinned = newPinned,
                pinnedOrder = order,
                updatedAt = clock.currentTimeMillis()
            )
        )
        return newPinned
    }

    suspend fun setPinned(id: Long, pinned: Boolean) {
        val existing = dao.getById(id) ?: return
        if (existing.isPinned == pinned) return
        val order = if (pinned) dao.getMaxPinnedOrder() + 1 else 0
        dao.update(
            existing.copy(
                isPinned = pinned,
                pinnedOrder = order,
                updatedAt = clock.currentTimeMillis()
            )
        )
    }

    suspend fun movePinnedItem(id: Long, moveUp: Boolean) {
        val pinned = dao.getPinned().toMutableList()
        val index = pinned.indexOfFirst { it.id == id }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in pinned.indices) return
        val temp = pinned[index]
        pinned[index] = pinned[targetIndex]
        pinned[targetIndex] = temp
        val reordered = pinned.mapIndexed { idx, entry ->
            entry.copy(pinnedOrder = idx, updatedAt = clock.currentTimeMillis())
        }
        dao.updateAll(reordered)
    }

    suspend fun editItemText(id: Long, newText: String): Boolean {
        val existing = dao.getById(id) ?: return false
        if (newText.isBlank() && existing.mediaUri.isNullOrBlank()) return false
        val normalizedKey = if (!existing.mediaUri.isNullOrBlank()) "${existing.mediaUri}|$newText" else newText
        val type = if (existing.mediaUri != null) {
            ClipboardContentType.fromString(existing.contentType)
        } else {
            classifyContent(newText, existing.mimeType, null)
        }
        dao.update(
            existing.copy(
                encryptedContent = cipher.encrypt(newText),
                contentHash = sha256(normalizedKey),
                contentType = type.name,
                contentLength = newText.length,
                updatedAt = clock.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun deleteItem(id: Long) {
        dao.deleteById(id)
    }

    suspend fun deleteItems(ids: List<Long>) {
        if (ids.isEmpty()) return
        dao.deleteByIds(ids)
    }

    suspend fun clearUnpinned() {
        dao.clearUnpinned()
    }

    suspend fun clearAll() {
        dao.clearAll()
    }

    /**
     * Runs the exact retention policy and returns the number of deleted items.
     */
    suspend fun applyRetentionCleanup(
        maxUnpinned: Int = ClipboardRetentionPolicy.DEFAULT_MAX_UNPINNED,
        retentionHours: Int = ClipboardRetentionPolicy.DEFAULT_RETENTION_HOURS
    ): Int {
        val entries = dao.getAll()
        val idsToDelete = ClipboardRetentionPolicy.selectIdsToDelete(
            entries = entries,
            clock = clock,
            maxUnpinned = maxUnpinned,
            retentionHours = retentionHours
        )
        if (idsToDelete.isNotEmpty()) {
            dao.deleteByIds(idsToDelete)
        }
        return idsToDelete.size
    }

    private fun ClipboardEntryEntity.toDomain(): ClipboardItem {
        return ClipboardItem(
            id = id,
            text = cipher.decrypt(encryptedContent),
            contentType = ClipboardContentType.fromString(contentType),
            mimeType = mimeType,
            mediaUri = mediaUri,
            isPinned = isPinned,
            pinnedOrder = pinnedOrder,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun classifyContent(
        text: String,
        mimeType: String,
        mediaUri: String?
    ): ClipboardContentType {
        if (!mediaUri.isNullOrBlank()) {
            return if (mimeType.startsWith("image/")) ClipboardContentType.IMAGE else ClipboardContentType.FILE
        }
        if (TextGuard.isUrl(text)) return ClipboardContentType.URL
        if (TextGuard.isCodeOrCommand(text)) return ClipboardContentType.CODE
        return ClipboardContentType.TEXT
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
