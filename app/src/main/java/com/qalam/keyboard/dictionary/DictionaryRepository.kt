package com.qalam.keyboard.dictionary

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads and caches bundled offline Arabic and English dictionaries from APK assets.
 * No internet connection, login, or separate download is required.
 */
class DictionaryRepository(
    private val context: Context? = null,
    initialArabic: OfflineDictionary? = null,
    initialEnglish: OfflineDictionary? = null
) {
    @Volatile
    private var arabicDict: OfflineDictionary? = initialArabic

    @Volatile
    private var englishDict: OfflineDictionary? = initialEnglish

    suspend fun ensureLoaded() = withContext(Dispatchers.IO) {
        if (arabicDict == null && context != null) {
            runCatching {
                context.assets.open(ARABIC_ASSET).use { stream ->
                    arabicDict = OfflineDictionary.fromStream("ar", stream)
                }
            }.onFailure {
                arabicDict = OfflineDictionary.fromPairs("ar", emptyList())
            }
        }
        if (englishDict == null && context != null) {
            runCatching {
                context.assets.open(ENGLISH_ASSET).use { stream ->
                    englishDict = OfflineDictionary.fromStream("en", stream)
                }
            }.onFailure {
                englishDict = OfflineDictionary.fromPairs("en", emptyList())
            }
        }
    }

    fun getDictionary(language: String): OfflineDictionary? {
        return if (language == "ar") arabicDict else englishDict
    }

    fun getDictionariesInfo(): List<DictionaryInfo> {
        return listOf(
            DictionaryInfo(
                id = "ar_builtin",
                displayName = "Qalam Arabic Frequency Dictionary",
                languageCode = "ar",
                sourceName = "hermitdave/FrequencyWords (OpenSubtitles 2018) + Qalam Arabic supplement",
                sourceUrl = "https://github.com/hermitdave/FrequencyWords",
                license = "MIT License",
                attribution = "Copyright (c) 2016 Hermit Dave; supplemental everyday/technical Arabic terms by Qalam Keyboard.",
                wordCount = arabicDict?.size ?: 0
            ),
            DictionaryInfo(
                id = "en_builtin",
                displayName = "Qalam English Frequency Dictionary",
                languageCode = "en",
                sourceName = "hermitdave/FrequencyWords (OpenSubtitles 2018) + Qalam English tech supplement",
                sourceUrl = "https://github.com/hermitdave/FrequencyWords",
                license = "MIT License",
                attribution = "Copyright (c) 2016 Hermit Dave; supplemental technical English terms by Qalam Keyboard.",
                wordCount = englishDict?.size ?: 0
            )
        )
    }

    companion object {
        const val ARABIC_ASSET = "dictionaries/ar_dict.txt"
        const val ENGLISH_ASSET = "dictionaries/en_dict.txt"
    }
}
