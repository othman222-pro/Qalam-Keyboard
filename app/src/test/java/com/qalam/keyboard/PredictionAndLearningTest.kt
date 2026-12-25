package com.qalam.keyboard

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.qalam.keyboard.common.ArabicNormalizer
import com.qalam.keyboard.common.FakeClock
import com.qalam.keyboard.common.TextGuard
import com.qalam.keyboard.database.QalamDatabase
import com.qalam.keyboard.dictionary.DictionaryRepository
import com.qalam.keyboard.dictionary.OfflineDictionary
import com.qalam.keyboard.learning.LearningRepository
import com.qalam.keyboard.prediction.PredictionEngine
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PredictionAndLearningTest {

    private lateinit var db: QalamDatabase
    private lateinit var clock: FakeClock
    private lateinit var learning: LearningRepository
    private lateinit var dictRepo: DictionaryRepository
    private lateinit var engine: PredictionEngine

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, QalamDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = FakeClock(1_700_000_000_000L)
        learning = LearningRepository(db.personalWordDao(), db.bigramDao(), clock)

        val arFile = File("src/main/assets/dictionaries/ar_dict.txt")
        val enFile = File("src/main/assets/dictionaries/en_dict.txt")
        val arDict = arFile.inputStream().use { OfflineDictionary.fromStream("ar", it) }
        val enDict = enFile.inputStream().use { OfflineDictionary.fromStream("en", it) }
        dictRepo = DictionaryRepository(initialArabic = arDict, initialEnglish = enDict)
        engine = PredictionEngine(dictRepo, learning, clock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun offlineDictionariesAreSubstantialAndLoaded() {
        assertTrue((dictRepo.getDictionary("ar")?.size ?: 0) >= 20000)
        assertTrue((dictRepo.getDictionary("en")?.size ?: 0) >= 20000)
    }

    @Test
    fun arabicPrefixMatchingReturnsRelevantDynamicSuggestions() = runTest {
        val results = engine.suggestForPrefix("مر", "ar", limit = 6)
        assertTrue(results.size >= 4)
        assertTrue(results.any { it.text == "مرحبا" })
    }

    @Test
    fun englishPrefixMatchingReturnsRelevantDynamicSuggestions() = runTest {
        val results = engine.suggestForPrefix("hel", "en", limit = 6)
        assertTrue(results.size >= 4)
        assertTrue(results.any { it.text == "hello" })
        assertTrue(results.any { it.text == "help" })
    }

    @Test
    fun arabicNormalizationHandlesDiacriticsAndHamzaVariants() {
        assertEquals(ArabicNormalizer.normalize("مرحبا"), ArabicNormalizer.normalize("مَرْحَباً"))
        assertEquals(ArabicNormalizer.normalize("أحمد"), ArabicNormalizer.normalize("احمد"))
        assertEquals(ArabicNormalizer.normalize("مدرسة"), ArabicNormalizer.normalize("مدرسه"))
        assertEquals(ArabicNormalizer.normalize("على"), ArabicNormalizer.normalize("علي"))
    }

    @Test
    fun personalizedLearningBoostsFrequencyAndNextWordPrediction() = runTest {
        // Teach a brand new technical word
        learning.recordWordUsage("qalamctl", "en", previousWord = "run", learningEnabled = true, allowsLearning = true)
        learning.recordWordUsage("qalamctl", "en", previousWord = "run", learningEnabled = true, allowsLearning = true)

        val prefixResults = engine.suggestForPrefix("qal", "en", limit = 5)
        assertEquals("qalamctl", prefixResults.first().text)

        val nextResults = engine.suggestNextWords("run", "en", limit = 5)
        assertEquals("qalamctl", nextResults.first().text)
    }

    @Test
    fun sensitiveFieldsAreNeverLearned() = runTest {
        learning.recordWordUsage("secretword", "en", learningEnabled = true, allowsLearning = false)
        assertEquals(0, learning.countWords())
    }

    @Test
    fun technicalStringsAndCommandsAreProtectedFromAutocorrect() = runTest {
        assertTrue(TextGuard.isProtectedFromAutocorrect("grep"))
        assertTrue(TextGuard.isProtectedFromAutocorrect("https://github.com/test"))
        assertTrue(TextGuard.isProtectedFromAutocorrect("/etc/hosts"))
        assertTrue(TextGuard.isProtectedFromAutocorrect("--no-daemon"))
        assertTrue(TextGuard.isProtectedFromAutocorrect("InputMethodService"))
        assertFalse(TextGuard.isProtectedFromAutocorrect("helo"))

        assertNull(
            engine.computeAutocorrect(
                word = "grep",
                activeLanguage = "en",
                autocorrectEnabled = true,
                fieldAllowsAutocorrect = true
            )
        )
        assertNull(
            engine.computeAutocorrect(
                word = "/usr/bin/bash",
                activeLanguage = "en",
                autocorrectEnabled = true,
                fieldAllowsAutocorrect = true
            )
        )
    }
}
