package com.azanahmed.cadreprep

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.repository.BookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionReportRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.database.repository.RoomBookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.RoomCatalogRepository
import com.azanahmed.cadreprep.core.database.repository.RoomPracticeRepository
import com.azanahmed.cadreprep.core.database.repository.RoomQuestionReportRepository
import com.azanahmed.cadreprep.core.database.repository.RoomQuestionRepository
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.datastore.DataStorePreferencesRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.di.AppContainer
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FakeAppClock(
    var currentEpochMs: Long = 1_760_000_000_000L,
    var currentElapsedMs: Long = 10_000L,
) : AppClock {
    override fun nowEpochMs(): Long = currentEpochMs
    override fun elapsedRealtimeMs(): Long = currentElapsedMs
}

class TestAppContainer(
    prefsFile: File,
    dbFile: File? = null,
    override val isDebugContentAllowed: Boolean = true,
    override val clock: AppClock = FakeAppClock(),
    random: Random = Random(42),
) : AppContainer {
    private val context: Context = ApplicationProvider.getApplicationContext()

    override val dispatchers: AppDispatchers = AppDispatchers(
        io = Dispatchers.Unconfined,
        default = Dispatchers.Unconfined,
        main = Dispatchers.Main,
    )

    override val database: CadrePrepDatabase = if (dbFile == null) {
        Room.inMemoryDatabaseBuilder(context, CadrePrepDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    } else {
        Room.databaseBuilder(context, CadrePrepDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
    }

    override val seedImporter: SeedImporter = SeedImporter(
        context = context,
        database = database,
        dispatchers = dispatchers,
        clock = clock,
        isDebugContentAllowed = isDebugContentAllowed,
    )

    private val dataStoreJob = SupervisorJob()

    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = CoroutineScope(dataStoreJob + Dispatchers.IO),
        produceFile = { prefsFile },
    )

    override val preferencesRepository: PreferencesRepository =
        DataStorePreferencesRepository(dataStore)

    override val directoryRepository: DirectoryRepository =
        RoomCatalogRepository(
            catalogDao = database.catalogDao(),
            seedImporter = seedImporter,
            dispatchers = dispatchers,
        )

    override val questionRepository: QuestionRepository =
        RoomQuestionRepository(
            questionDao = database.questionDao(),
            seedImporter = seedImporter,
            dispatchers = dispatchers,
            isDebugContentAllowed = isDebugContentAllowed,
        )

    override val practiceRepository: PracticeRepository =
        RoomPracticeRepository(
            practiceDao = database.practiceDao(),
            catalogDao = database.catalogDao(),
            questionRepository = questionRepository,
            interactionDao = database.interactionDao(),
            dispatchers = dispatchers,
            clock = clock,
            random = random,
        )

    override val bookmarkRepository: BookmarkRepository =
        RoomBookmarkRepository(
            interactionDao = database.interactionDao(),
            isDebugContentAllowed = isDebugContentAllowed,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val questionReportRepository: QuestionReportRepository =
        RoomQuestionReportRepository(
            interactionDao = database.interactionDao(),
            dispatchers = dispatchers,
            clock = clock,
        )

    fun close() {
        kotlinx.coroutines.runBlocking {
            dataStoreJob.cancel()
            dataStoreJob.join()
        }
        database.close()
    }
}
