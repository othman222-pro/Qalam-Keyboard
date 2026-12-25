package com.qalam.keyboard.clipboard

import com.qalam.keyboard.common.Clock
import com.qalam.keyboard.database.ClipboardEntryEntity

/**
 * Exact implementation of the Qalam Keyboard clipboard retention policy:
 *
 * 1. Pinned items are never automatically deleted.
 * 2. If there are [maxUnpinned] (default 30) or fewer unpinned items, retain all of them.
 * 3. If there are more than [maxUnpinned] unpinned items, identify items at least
 *    [retentionHours] (default 48) hours old.
 * 4. Delete eligible items starting with the oldest.
 * 5. Continue until the unpinned count reaches [maxUnpinned] or no eligible items remain.
 * 6. Never delete pinned items during automatic cleanup.
 */
object ClipboardRetentionPolicy {
    const val DEFAULT_MAX_UNPINNED = 30
    const val DEFAULT_RETENTION_HOURS = 48

    fun selectIdsToDelete(
        entries: List<ClipboardEntryEntity>,
        nowMillis: Long,
        maxUnpinned: Int = DEFAULT_MAX_UNPINNED,
        retentionHours: Int = DEFAULT_RETENTION_HOURS
    ): List<Long> {
        val unpinnedOldestFirst = entries
            .filter { !it.isPinned }
            .sortedWith(compareBy<ClipboardEntryEntity> { it.createdAt }.thenBy { it.id })

        if (unpinnedOldestFirst.size <= maxUnpinned) {
            return emptyList()
        }

        val excessCount = unpinnedOldestFirst.size - maxUnpinned
        val retentionMillis = retentionHours.toLong() * 60L * 60L * 1000L
        val cutoffTimestamp = nowMillis - retentionMillis

        val toDelete = ArrayList<Long>(excessCount)
        for (entry in unpinnedOldestFirst) {
            if (toDelete.size >= excessCount) break
            if (entry.createdAt <= cutoffTimestamp) {
                toDelete.add(entry.id)
            }
        }
        return toDelete
    }

    fun selectIdsToDelete(
        entries: List<ClipboardEntryEntity>,
        clock: Clock,
        maxUnpinned: Int = DEFAULT_MAX_UNPINNED,
        retentionHours: Int = DEFAULT_RETENTION_HOURS
    ): List<Long> {
        return selectIdsToDelete(
            entries = entries,
            nowMillis = clock.currentTimeMillis(),
            maxUnpinned = maxUnpinned,
            retentionHours = retentionHours
        )
    }
}
