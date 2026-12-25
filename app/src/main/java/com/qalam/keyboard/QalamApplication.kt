package com.qalam.keyboard

import android.app.Application
import com.qalam.keyboard.clipboard.ClipboardRepository
import com.qalam.keyboard.common.PreferencesManager
import com.qalam.keyboard.database.QalamDatabase
import com.qalam.keyboard.dictionary.DictionaryRepository
import com.qalam.keyboard.learning.LearningRepository
import com.qalam.keyboard.prediction.PredictionEngine
import com.qalam.keyboard.security.KeystoreCrypto
import com.qalam.keyboard.themes.QalamTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class QalamApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var preferences: PreferencesManager
        private set
    lateinit var database: QalamDatabase
        private set
    lateinit var clipboardRepository: ClipboardRepository
        private set
    lateinit var dictionaryRepository: DictionaryRepository
        private set
    lateinit var learningRepository: LearningRepository
        private set
    lateinit var predictionEngine: PredictionEngine
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = PreferencesManager(this)
        QalamTheme.applyAppTheme(preferences.themeMode)

        database = QalamDatabase.getInstance(this)
        clipboardRepository = ClipboardRepository(
            dao = database.clipboardDao(),
            cipher = KeystoreCrypto()
        )
        dictionaryRepository = DictionaryRepository(this)
        learningRepository = LearningRepository(
            wordDao = database.personalWordDao(),
            bigramDao = database.bigramDao()
        )
        predictionEngine = PredictionEngine(
            dictionaryRepository = dictionaryRepository,
            learningRepository = learningRepository
        )

        applicationScope.launch {
            dictionaryRepository.ensureLoaded()
            clipboardRepository.applyRetentionCleanup(
                maxUnpinned = preferences.clipboardMaxUnpinned,
                retentionHours = preferences.clipboardRetentionHours
            )
        }
    }
}
