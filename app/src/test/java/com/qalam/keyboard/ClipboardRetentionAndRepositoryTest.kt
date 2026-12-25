package com.qalam.keyboard

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.qalam.keyboard.clipboard.ClipboardRepository
import com.qalam.keyboard.clipboard.ClipboardRetentionPolicy
import com.qalam.keyboard.common.FakeClock
import com.qalam.keyboard.database.ClipboardEntryEntity
import com.qalam.keyboard.database.QalamDatabase
import com.qalam.keyboard.security.PassThroughTestCipher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ClipboardRetentionAndRepositoryTest {

    private lateinit var db: QalamDatabase
    private lateinit var clock: FakeClock
    private lateinit var repo: ClipboardRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, QalamDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = FakeClock(1_700_000_000_000L)
        repo = ClipboardRepository(db.clipboardDao(), PassThroughTestCipher(), clock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun policyRetainsAllWhen30OrFewerUnpinned() {
        val now = 100L * 3600_000L
        val oldTime = now - 100L * 3600_000L
        val entries = (1..30).map { i ->
            ClipboardEntryEntity(
                id = i.toLong(),
                encryptedContent = "c$i",
                contentHash = "h$i",
                contentType = "TEXT",
                isPinned = false,
                createdAt = oldTime,
                updatedAt = oldTime
            )
        }
        val toDelete = ClipboardRetentionPolicy.selectIdsToDelete(entries, now, 30, 48)
        assertTrue(toDelete.isEmpty())
    }

    @Test
    fun policyDoesNotDeleteItemsNewerThan48HoursEvenAbove30() {
        val now = 100L * 3600_000L
        val recentTime = now - 47L * 3600_000L
        val entries = (1..35).map { i ->
            ClipboardEntryEntity(
                id = i.toLong(),
                encryptedContent = "c$i",
                contentHash = "h$i",
                contentType = "TEXT",
                isPinned = false,
                createdAt = recentTime,
                updatedAt = recentTime
            )
        }
        val toDelete = ClipboardRetentionPolicy.selectIdsToDelete(entries, now, 30, 48)
        assertTrue(toDelete.isEmpty())
    }

    @Test
    fun policyDeletesOldestEligibleUntil30AndNeverDeletesPinned() {
        val now = 200L * 3600_000L
        val entries = mutableListOf<ClipboardEntryEntity>()

        // 5 very old pinned items — MUST NEVER be deleted
        for (i in 1..5) {
            entries.add(
                ClipboardEntryEntity(
                    id = i.toLong(),
                    encryptedContent = "pin$i",
                    contentHash = "hp$i",
                    contentType = "TEXT",
                    isPinned = true,
                    createdAt = now - 500L * 3600_000L,
                    updatedAt = now
                )
            )
        }
        // 35 unpinned items: IDs 10..14 are >= 48h old (55h..51h old, oldest first), IDs 15..44 are recent
        for (i in 10..14) {
            entries.add(
                ClipboardEntryEntity(
                    id = i.toLong(),
                    encryptedContent = "old$i",
                    contentHash = "ho$i",
                    contentType = "TEXT",
                    isPinned = false,
                    createdAt = now - (65L - i) * 3600_000L,
                    updatedAt = now
                )
            )
        }
        for (i in 15..44) {
            entries.add(
                ClipboardEntryEntity(
                    id = i.toLong(),
                    encryptedContent = "new$i",
                    contentHash = "hn$i",
                    contentType = "TEXT",
                    isPinned = false,
                    createdAt = now - 5L * 3600_000L,
                    updatedAt = now
                )
            )
        }

        val toDelete = ClipboardRetentionPolicy.selectIdsToDelete(entries, now, 30, 48)
        assertEquals(listOf(10L, 11L, 12L, 13L, 14L), toDelete)
    }

    @Test
    fun repositorySavePinEditSearchDeduplicateAndSensitiveExclusion() = runTest {
        // Sensitive items are never stored
        assertNull(repo.saveItem("secret-password", isSensitive = true))

        val id1 = repo.saveItem("hello world")!!
        val id2 = repo.saveItem("https://github.com/othman222-pro/Qalam-Keyboard")!!
        val idDup = repo.saveItem("hello world")!!
        assertEquals(id1, idDup) // duplicate prevented

        // Pin & edit
        assertTrue(repo.togglePin(id2))
        assertTrue(repo.editItemText(id1, "hello updated"))

        val searchResults = repo.searchItems("updated")
        assertEquals(1, searchResults.size)
        assertEquals("hello updated", searchResults[0].text)

        // Verify pinned item appears before unpinned
        val all = repo.getAllItems()
        assertEquals(2, all.size)
        assertTrue(all[0].isPinned)
        assertFalse(all[1].isPinned)

        // Verify clearUnpinned keeps pinned items
        repo.clearUnpinned()
        val afterClear = repo.getAllItems()
        assertEquals(1, afterClear.size)
        assertEquals(id2, afterClear[0].id)

        // Verify clearAll removes everything
        repo.clearAll()
        assertTrue(repo.getAllItems().isEmpty())
    }

    @Test
    fun repositoryAutomatic48HourCleanupWithFakeClock() = runTest {
        // Save 35 items at t=0
        for (i in 1..35) {
            repo.saveItem("clip item $i", maxUnpinned = 30, retentionHours = 48)
            clock.advanceByMillis(1000L)
        }
        // Not yet 48 hours old -> all 35 retained
        assertEquals(35, repo.getAllItems().size)

        // Pin the oldest item so it must survive cleanup
        val oldest = repo.getAllItems().last()
        repo.setPinned(oldest.id, true)

        // Advance clock by 49 hours -> 34 unpinned items are >48h old -> delete 4 oldest unpinned
        clock.advanceByHours(49)
        val deleted = repo.applyRetentionCleanup(maxUnpinned = 30, retentionHours = 48)
        assertEquals(4, deleted)

        val remaining = repo.getAllItems()
        assertEquals(31, remaining.size) // 30 unpinned + 1 pinned
        assertTrue(remaining.any { it.id == oldest.id && it.isPinned })
    }
}
