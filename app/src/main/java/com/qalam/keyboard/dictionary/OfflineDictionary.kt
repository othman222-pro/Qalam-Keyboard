package com.qalam.keyboard.dictionary

import com.qalam.keyboard.common.ArabicNormalizer
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

data class DictionaryEntry(
    val word: String,
    val normalized: String,
    val frequency: Int,
    val language: String
)

data class DictionaryInfo(
    val id: String,
    val displayName: String,
    val languageCode: String,
    val sourceName: String,
    val sourceUrl: String,
    val license: String,
    val attribution: String,
    val wordCount: Int
)

/**
 * Memory-efficient offline dictionary with normalized prefix index for fast
 * lookup (Arabic diacritic/hamza/taa-marbuta tolerant, English case-insensitive)
 * while preserving the original word spelling.
 */
class OfflineDictionary(
    val language: String,
    private val entriesSortedByNorm: List<DictionaryEntry>
) {
    private val wordSet: HashSet<String> = HashSet(entriesSortedByNorm.size * 2)
    private val normArray: Array<String> = Array(entriesSortedByNorm.size) { entriesSortedByNorm[it].normalized }

    init {
        for (e in entriesSortedByNorm) {
            wordSet.add(e.normalized)
        }
    }

    val size: Int
        get() = entriesSortedByNorm.size

    fun contains(word: String): Boolean {
        return wordSet.contains(normalize(word))
    }

    fun searchPrefix(prefix: String, limit: Int = 12): List<DictionaryEntry> {
        val normPrefix = normalize(prefix)
        if (normPrefix.isEmpty()) return emptyList()

        val startIdx = lowerBound(normPrefix)
        val matches = ArrayList<DictionaryEntry>(limit * 2)
        var i = startIdx
        // Scan bounded window for speed even on 1-letter prefixes
        val maxScan = 1500
        var scanned = 0
        while (i < normArray.size && scanned < maxScan) {
            val candidate = normArray[i]
            if (!candidate.startsWith(normPrefix)) break
            matches.add(entriesSortedByNorm[i])
            i++
            scanned++
        }
        matches.sortWith(compareByDescending<DictionaryEntry> { it.frequency }.thenBy { it.word.length })
        return if (matches.size > limit) matches.subList(0, limit) else matches
    }

    /**
     * Lightweight fuzzy matching (edit distance 1) for spelling suggestions
     * when prefix lookup produces few or no exact matches.
     */
    fun searchFuzzy(input: String, limit: Int = 5): List<DictionaryEntry> {
        val normInput = normalize(input)
        if (normInput.length < 3) return emptyList()
        val firstChar = normInput.take(1)
        val startIdx = lowerBound(firstChar)
        val candidates = ArrayList<DictionaryEntry>()
        var i = startIdx
        var scanned = 0
        while (i < normArray.size && scanned < 2500) {
            val cand = normArray[i]
            if (!cand.startsWith(firstChar)) break
            if (kotlin.math.abs(cand.length - normInput.length) <= 1 && isEditDistanceOne(normInput, cand)) {
                candidates.add(entriesSortedByNorm[i])
            }
            i++
            scanned++
        }
        candidates.sortByDescending { it.frequency }
        return if (candidates.size > limit) candidates.subList(0, limit) else candidates
    }

    private fun lowerBound(target: String): Int {
        var lo = 0
        var hi = normArray.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (normArray[mid] < target) {
                lo = mid + 1
            } else {
                hi = mid
            }
        }
        return lo
    }

    private fun normalize(word: String): String {
        return if (language == "ar") {
            ArabicNormalizer.normalize(word)
        } else {
            word.trim().lowercase()
        }
    }

    private fun isEditDistanceOne(a: String, b: String): Boolean {
        val la = a.length
        val lb = b.length
        if (kotlin.math.abs(la - lb) > 1) return false
        if (a == b) return false

        var i = 0
        var j = 0
        var edits = 0
        while (i < la && j < lb) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                edits++
                if (edits > 1) return false
                // Check adjacent transposition
                if (i + 1 < la && j + 1 < lb && a[i] == b[j + 1] && a[i + 1] == b[j]) {
                    i += 2
                    j += 2
                } else if (la > lb) {
                    i++
                } else if (lb > la) {
                    j++
                } else {
                    i++
                    j++
                }
            }
        }
        if (i < la || j < lb) edits++
        return edits == 1
    }

    companion object {
        fun fromStream(language: String, stream: InputStream): OfflineDictionary {
            val map = HashMap<String, DictionaryEntry>(26000)
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).useLines { lines ->
                for (line in lines) {
                    if (line.isBlank()) continue
                    val tab = line.indexOf('\t')
                    if (tab <= 0) continue
                    val word = line.substring(0, tab).trim()
                    val freq = line.substring(tab + 1).trim().toIntOrNull() ?: 1
                    val norm = if (language == "ar") ArabicNormalizer.normalize(word) else word.lowercase()
                    if (norm.isEmpty()) continue
                    val existing = map[norm]
                    if (existing == null || freq > existing.frequency) {
                        map[norm] = DictionaryEntry(word, norm, freq, language)
                    }
                }
            }
            val sorted = map.values.sortedBy { it.normalized }
            return OfflineDictionary(language, sorted)
        }

        fun fromPairs(language: String, pairs: List<Pair<String, Int>>): OfflineDictionary {
            val map = HashMap<String, DictionaryEntry>()
            for ((word, freq) in pairs) {
                val norm = if (language == "ar") ArabicNormalizer.normalize(word) else word.lowercase()
                if (norm.isEmpty()) continue
                val existing = map[norm]
                if (existing == null || freq > existing.frequency) {
                    map[norm] = DictionaryEntry(word, norm, freq, language)
                }
            }
            return OfflineDictionary(language, map.values.sortedBy { it.normalized })
        }
    }
}
