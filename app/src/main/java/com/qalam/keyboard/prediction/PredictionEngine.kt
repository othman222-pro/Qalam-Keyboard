package com.qalam.keyboard.prediction

import com.qalam.keyboard.common.ArabicNormalizer
import com.qalam.keyboard.common.Clock
import com.qalam.keyboard.common.SystemClock
import com.qalam.keyboard.common.TextGuard
import com.qalam.keyboard.dictionary.DictionaryRepository
import com.qalam.keyboard.learning.LearningRepository
import kotlin.math.exp

enum class SuggestionSource {
    PERSONAL_PINNED,
    PERSONAL_LEARNED,
    BIGRAM,
    DICTIONARY_EXACT,
    DICTIONARY_FUZZY
}

data class Suggestion(
    val text: String,
    val score: Double,
    val language: String,
    val source: SuggestionSource,
    val isCorrection: Boolean = false
)

data class AutocorrectUndoState(
    val originalWord: String,
    val correctedWord: String
)

/**
 * Offline prediction engine combining built-in Arabic/English dictionaries,
 * personalized learning (frequency + recency + pinned words), bigram next-word
 * predictions, Arabic diacritic/spelling normalization, and technical string protection.
 */
class PredictionEngine(
    private val dictionaryRepository: DictionaryRepository,
    private val learningRepository: LearningRepository? = null,
    private val clock: Clock = SystemClock
) {
    suspend fun suggestForPrefix(
        prefix: String,
        activeLanguage: String,
        limit: Int = 6,
        allowFuzzy: Boolean = true
    ): List<Suggestion> {
        val trimmed = prefix.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Detect mixed-language input automatically
        val detectedLang = when {
            ArabicNormalizer.isArabicText(trimmed) -> "ar"
            trimmed.any { ArabicNormalizer.isEnglishChar(it) } -> "en"
            else -> activeLanguage
        }
        val normPrefix = if (detectedLang == "ar") {
            ArabicNormalizer.normalize(trimmed)
        } else {
            trimmed.lowercase()
        }

        val now = clock.currentTimeMillis()
        val bestByNorm = LinkedHashMap<String, Suggestion>()

        fun upsert(candidateNorm: String, suggestion: Suggestion) {
            val prev = bestByNorm[candidateNorm]
            if (prev == null || suggestion.score > prev.score) {
                bestByNorm[candidateNorm] = suggestion
            }
        }

        // 1. Personal & learned words (boosted by pin, frequency, and recency)
        if (learningRepository != null) {
            val learned = learningRepository.findByPrefix(detectedLang, normPrefix, limit * 2)
            for (item in learned) {
                val ageHours = ((now - item.lastUsedAt).coerceAtLeast(0L)) / (1000.0 * 3600.0)
                val recencyBoost = 50000.0 * exp(-ageHours / 72.0)
                val pinBoost = if (item.isPinned) 1_000_000_000.0 else 0.0
                val freqBoost = item.frequency * 25000.0
                val score = pinBoost + 500000.0 + freqBoost + recencyBoost
                val src = if (item.isPinned) SuggestionSource.PERSONAL_PINNED else SuggestionSource.PERSONAL_LEARNED
                upsert(item.normalizedWord, Suggestion(item.word, score, detectedLang, src))
            }
        }

        // 2. Offline dictionary prefix lookup
        val dict = dictionaryRepository.getDictionary(detectedLang)
        if (dict != null) {
            val matches = dict.searchPrefix(normPrefix, limit * 2)
            for (entry in matches) {
                val exactBonus = if (entry.normalized == normPrefix) 10000.0 else 0.0
                upsert(
                    entry.normalized,
                    Suggestion(
                        text = entry.word,
                        score = entry.frequency.toDouble() + exactBonus,
                        language = detectedLang,
                        source = SuggestionSource.DICTIONARY_EXACT
                    )
                )
            }

            // 3. Fuzzy spelling suggestions when prefix returns few results
            if (allowFuzzy && bestByNorm.size < limit && !TextGuard.isProtectedFromAutocorrect(trimmed)) {
                val fuzzy = dict.searchFuzzy(trimmed, limit)
                for (entry in fuzzy) {
                    upsert(
                        entry.normalized,
                        Suggestion(
                            text = entry.word,
                            score = entry.frequency * 0.4,
                            language = detectedLang,
                            source = SuggestionSource.DICTIONARY_FUZZY,
                            isCorrection = true
                        )
                    )
                }
            }
        }

        return bestByNorm.values
            .sortedByDescending { it.score }
            .take(limit)
    }

    suspend fun suggestNextWords(
        previousWord: String,
        activeLanguage: String,
        limit: Int = 5
    ): List<Suggestion> {
        val cleaned = previousWord.trim()
        if (cleaned.isEmpty()) return emptyList()
        val lang = if (ArabicNormalizer.isArabicText(cleaned)) "ar" else activeLanguage
        if (learningRepository == null) return emptyList()

        val bigrams = learningRepository.findNextWords(lang, cleaned, limit)
        return bigrams.map {
            Suggestion(
                text = it.nextWord,
                score = it.frequency * 1000.0,
                language = lang,
                source = SuggestionSource.BIGRAM
            )
        }
    }

    /**
     * Returns an autocorrection replacement only when safe:
     * - Autocorrect enabled & field allows autocorrection
     * - Token is not protected (commands, URLs, paths, flags, code, camelCase, numbers)
     * - Token is not already a valid word in dictionary or personal vocabulary
     */
    suspend fun computeAutocorrect(
        word: String,
        activeLanguage: String,
        autocorrectEnabled: Boolean,
        fieldAllowsAutocorrect: Boolean,
        isTerminalOrCodeContext: Boolean = false
    ): String? {
        if (!autocorrectEnabled || !fieldAllowsAutocorrect) return null
        val trimmed = word.trim()
        if (trimmed.length < 3) return null
        if (TextGuard.isProtectedFromAutocorrect(trimmed, isTerminalOrCodeContext)) return null

        val lang = when {
            ArabicNormalizer.isArabicText(trimmed) -> "ar"
            trimmed.any { ArabicNormalizer.isEnglishChar(it) } -> "en"
            else -> activeLanguage
        }
        val norm = if (lang == "ar") ArabicNormalizer.normalize(trimmed) else trimmed.lowercase()

        val dict = dictionaryRepository.getDictionary(lang) ?: return null
        if (dict.contains(norm)) return null

        if (learningRepository != null) {
            val learnedExact = learningRepository.findByPrefix(lang, norm, 5)
                .any { it.normalizedWord == norm }
            if (learnedExact) return null
        }

        val fuzzy = dict.searchFuzzy(trimmed, 1)
        val best = fuzzy.firstOrNull() ?: return null
        return if (best.normalized != norm) best.word else null
    }
}
