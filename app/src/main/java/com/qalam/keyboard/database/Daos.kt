package com.qalam.keyboard.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_entries ORDER BY isPinned DESC, CASE WHEN isPinned = 1 THEN pinnedOrder ELSE 0 END ASC, createdAt DESC")
    fun observeAll(): Flow<List<ClipboardEntryEntity>>

    @Query("SELECT * FROM clipboard_entries ORDER BY isPinned DESC, CASE WHEN isPinned = 1 THEN pinnedOrder ELSE 0 END ASC, createdAt DESC")
    suspend fun getAll(): List<ClipboardEntryEntity>

    @Query("SELECT * FROM clipboard_entries WHERE isPinned = 1 ORDER BY pinnedOrder ASC, updatedAt DESC")
    suspend fun getPinned(): List<ClipboardEntryEntity>

    @Query("SELECT * FROM clipboard_entries WHERE isPinned = 0 ORDER BY createdAt ASC")
    suspend fun getUnpinnedOldestFirst(): List<ClipboardEntryEntity>

    @Query("SELECT * FROM clipboard_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ClipboardEntryEntity?

    @Query("SELECT * FROM clipboard_entries WHERE contentHash = :hash LIMIT 1")
    suspend fun findByHash(hash: String): ClipboardEntryEntity?

    @Query("SELECT COUNT(*) FROM clipboard_entries WHERE isPinned = 0")
    suspend fun countUnpinned(): Int

    @Query("SELECT COALESCE(MAX(pinnedOrder), -1) FROM clipboard_entries WHERE isPinned = 1")
    suspend fun getMaxPinnedOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ClipboardEntryEntity): Long

    @Update
    suspend fun update(entry: ClipboardEntryEntity)

    @Update
    suspend fun updateAll(entries: List<ClipboardEntryEntity>)

    @Query("DELETE FROM clipboard_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM clipboard_entries WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM clipboard_entries WHERE isPinned = 0")
    suspend fun clearUnpinned()

    @Query("DELETE FROM clipboard_entries")
    suspend fun clearAll()
}

@Dao
interface PersonalWordDao {
    @Query("SELECT * FROM personal_words ORDER BY isPinned DESC, frequency DESC, lastUsedAt DESC")
    fun observeAll(): Flow<List<PersonalWordEntity>>

    @Query("SELECT * FROM personal_words ORDER BY isPinned DESC, frequency DESC, lastUsedAt DESC")
    suspend fun getAll(): List<PersonalWordEntity>

    @Query("SELECT * FROM personal_words WHERE language = :language AND normalizedWord LIKE :prefix || '%' ORDER BY isPinned DESC, frequency DESC, lastUsedAt DESC LIMIT :limit")
    suspend fun findByPrefix(language: String, prefix: String, limit: Int): List<PersonalWordEntity>

    @Query("SELECT * FROM personal_words WHERE normalizedWord = :normalized AND language = :language LIMIT 1")
    suspend fun findExact(normalized: String, language: String): PersonalWordEntity?

    @Query("SELECT * FROM personal_words WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PersonalWordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(word: PersonalWordEntity): Long

    @Update
    suspend fun update(word: PersonalWordEntity)

    @Query("DELETE FROM personal_words WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM personal_words")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM personal_words")
    suspend fun count(): Int
}

@Dao
interface BigramDao {
    @Query("SELECT * FROM bigrams WHERE prevNormalized = :prevNormalized AND language = :language ORDER BY frequency DESC, lastUsedAt DESC LIMIT :limit")
    suspend fun findNextWords(prevNormalized: String, language: String, limit: Int): List<BigramEntity>

    @Query("SELECT * FROM bigrams WHERE prevNormalized = :prevNormalized AND nextNormalized = :nextNormalized AND language = :language LIMIT 1")
    suspend fun findExact(prevNormalized: String, nextNormalized: String, language: String): BigramEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bigram: BigramEntity): Long

    @Update
    suspend fun update(bigram: BigramEntity)

    @Query("DELETE FROM bigrams")
    suspend fun clearAll()
}
