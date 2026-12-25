package com.qalam.keyboard.learning

import com.qalam.keyboard.common.ArabicNormalizer
import com.qalam.keyboard.common.Clock
import com.qalam.keyboard.common.SystemClock
import com.qalam.keyboard.database.BigramDao
import com.qalam.keyboard.database.BigramEntity
import com.qalam.keyboard.database.PersonalWordDao
import com.qalam.keyboard.database.PersonalWordEntity
import kotlinx.coroutines.flow.Flow

/**
 * Manages local personalized learning (frequency, recency, bigrams, pinned words).
 * Never learns passwords, sensitive input, or IME_FLAG_NO_PERSONALIZED_LEARNING fields.
 */
class LearningRepository(
    private val wordDao: PersonalWordDao,
    private val bigramDao: BigramDao,
    private val clock: Clock = SystemClock
) {
    fun observeWords(): Flow<List<PersonalWordEntity>> = wordDao.observeAll()

    suspend fun getAllWords(): List<PersonalWordEntity> = wordDao.getAll()

    suspend fun countWords(): Int = wordDao.count()

    suspend fun findByPrefix(language: String, prefix: String, limit: Int = 8): List<PersonalWordEntity> {
        val norm = normalize(language, prefix)
        if (norm.isEmpty()) return emptyList()
        return wordDao.findByPrefix(language, norm, limit)
    }

    suspend fun findNextWords(language: String, previousWord: String, limit: Int = 6): List<BigramEntity> {
        val prevNorm = normalize(language, previousWord)
        if (prevNorm.isEmpty()) return emptyList()
        return bigramDao.findNextWords(prevNorm, language, limit)
    }

    suspend fun recordWordUsage(
        word: String,
        language: String,
        previousWord: String? = null,
        learningEnabled: Boolean = true,
        allowsLearning: Boolean = true
    ) {
        if (!learningEnabled || !allowsLearning) return
        val cleaned = word.trim()
        if (cleaned.length < 2 || cleaned.length > 40) return
        val norm = normalize(language, cleaned)
        if (norm.isEmpty()) return
        val now = clock.currentTimeMillis()

        val existing = wordDao.findExact(norm, language)
        if (existing != null) {
            wordDao.update(
                existing.copy(
                    word = if (existing.source == "user") existing.word else cleaned,
                    frequency = existing.frequency + 1,
                    lastUsedAt = now
                )
            )
        } else {
            wordDao.insert(
                PersonalWordEntity(
                    word = cleaned,
                    normalizedWord = norm,
                    language = language,
                    frequency = 1,
                    lastUsedAt = now,
                    isPinned = false,
                    source = "learned"
                )
            )
        }

        if (!previousWord.isNullOrBlank()) {
            val prevNorm = normalize(language, previousWord)
            if (prevNorm.isNotEmpty()) {
                val existingBigram = bigramDao.findExact(prevNorm, norm, language)
                if (existingBigram != null) {
                    bigramDao.update(
                        existingBigram.copy(
                            frequency = existingBigram.frequency + 1,
                            lastUsedAt = now
                        )
                    )
                } else {
                    bigramDao.insert(
                        BigramEntity(
                            prevNormalized = prevNorm,
                            nextWord = cleaned,
                            nextNormalized = norm,
                            language = language,
                            frequency = 1,
                            lastUsedAt = now
                        )
                    )
                }
            }
        }
    }

    suspend fun addOrUpdateUserWord(word: String, language: String, pinned: Boolean = false): Long? {
        val cleaned = word.trim()
        if (cleaned.isEmpty()) return null
        val norm = normalize(language, cleaned)
        val now = clock.currentTimeMillis()
        val existing = wordDao.findExact(norm, language)
        return if (existing != null) {
            wordDao.update(
                existing.copy(
                    word = cleaned,
                    isPinned = pinned,
                    lastUsedAt = now,
                    source = "user"
                )
            )
            existing.id
        } else {
            wordDao.insert(
                PersonalWordEntity(
                    word = cleaned,
                    normalizedWord = norm,
                    language = language,
                    frequency = 10,
                    lastUsedAt = now,
                    isPinned = pinned,
                    source = "user"
                )
            )
        }
    }

    suspend fun editWord(id: Long, newWord: String, language: String): Boolean {
        val existing = wordDao.getById(id) ?: return false
        val cleaned = newWord.trim()
        if (cleaned.isEmpty()) return false
        val norm = normalize(language, cleaned)
        wordDao.update(
            existing.copy(
                word = cleaned,
                normalizedWord = norm,
                language = language,
                lastUsedAt = clock.currentTimeMillis(),
                source = "user"
            )
        )
        return true
    }

    suspend fun togglePin(id: Long): Boolean {
        val existing = wordDao.getById(id) ?: return false
        val newPinned = !existing.isPinned
        wordDao.update(existing.copy(isPinned = newPinned))
        return newPinned
    }

    suspend fun deleteWord(id: Long) {
        wordDao.deleteById(id)
    }

    suspend fun clearLearnedVocabulary() {
        wordDao.clearAll()
        bigramDao.clearAll()
    }

    private fun normalize(language: String, text: String): String {
        return if (language == "ar") ArabicNormalizer.normalize(text) else text.trim().lowercase()
    }
}
