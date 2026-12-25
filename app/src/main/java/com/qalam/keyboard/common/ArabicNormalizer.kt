package com.qalam.keyboard.common

/**
 * Arabic text normalization utilities for prefix matching, deduplication,
 * and diacritic-insensitive lookup while preserving original spelling.
 */
object ArabicNormalizer {
    private val DIACRITICS_REGEX = Regex("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06DC\u06DF-\u06E4\u06E7\u06E8\u06EA-\u06ED\u0640]")
    private val ARABIC_LETTER_REGEX = Regex("[\u0621-\u064A\u0671]")

    fun stripDiacriticsAndTatweel(input: String): String {
        return input.replace(DIACRITICS_REGEX, "")
    }

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val stripped = stripDiacriticsAndTatweel(input.trim())
        val sb = StringBuilder(stripped.length)
        for (ch in stripped) {
            sb.append(
                when (ch) {
                    '\u0622', '\u0623', '\u0625', '\u0671' -> '\u0627' // آ أ إ ٱ -> ا
                    '\u0649' -> '\u064A' // ى -> ي
                    '\u0629' -> '\u0647' // ة -> ه
                    '\u0624' -> '\u0648' // ؤ -> و
                    '\u0626' -> '\u064A' // ئ -> ي
                    else -> ch
                }
            )
        }
        return sb.toString().lowercase()
    }

    fun isArabicText(text: String): Boolean {
        return ARABIC_LETTER_REGEX.containsMatchIn(text)
    }

    fun isArabicChar(ch: Char): Boolean {
        return ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F'
    }

    fun isEnglishChar(ch: Char): Boolean {
        return ch in 'a'..'z' || ch in 'A'..'Z'
    }
}
