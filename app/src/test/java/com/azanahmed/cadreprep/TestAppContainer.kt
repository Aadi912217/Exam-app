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
import com.azanahmed.cadreprep.core.database.repository.QuestionProgressRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionReportRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.database.repository.RoomBookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.RoomCatalogRepository
import com.azanahmed.cadreprep.core.database.repository.RoomPracticeRepository
import com.azanahmed.cadreprep.core.database.repository.RoomQuestionProgressRepository
import com.azanahmed.cadreprep.core.database.repository.RoomQuestionReportRepository
import com.azanahmed.cadreprep.core.database.repository.RoomQuestionRepository
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.datastore.DataStorePreferencesRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.di.AppContainer
import com.azanahmed.cadreprep.core.domain.RebuildUserProgressUseCase
import com.azanahmed.cadreprep.core.domain.RecordQuestionAttemptUseCase
import com.azanahmed.cadreprep.feature.analytics.data.AnalyticsRepository
import com.azanahmed.cadreprep.feature.analytics.data.RoomAnalyticsRepository
import com.azanahmed.cadreprep.feature.dailychallenge.data.DailyChallengeRepository
import com.azanahmed.cadreprep.feature.dailychallenge.data.RoomDailyChallengeRepository
import com.azanahmed.cadreprep.feature.mockexam.data.RoomMockAttemptRepository
import com.azanahmed.cadreprep.feature.mockexam.data.RoomMockBlueprintRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.AutoSubmitExpiredAttemptUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.GetRemainingTimeUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.RestoreActiveMockAttemptUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.ScoreMockAttemptUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.StartMockAttemptUseCase
import com.azanahmed.cadreprep.feature.revision.data.RoomRevisionRepository
import com.azanahmed.cadreprep.feature.revision.domain.RevisionRepository
import com.azanahmed.cadreprep.feature.revision.domain.StartMistakesRevisionUseCase
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FakeAppClock(
    var currentEpochMs: Long = 1_760_000_000_000L,
    var currentElapsedMs: Long = 10_000L,
    var currentBootCount: Int = 1,
) : AppClock {
    override fun nowEpochMs(): Long = currentEpochMs
    override fun elapsedRealtimeMs(): Long = currentElapsedMs
    override fun bootCount(): Int = currentBootCount

    fun advanceBy(ms: Long) {
        currentEpochMs += ms
        currentElapsedMs += ms
    }

    fun simulateReboot(offlineDurationMs: Long, newUptimeMs: Long = 2_000L) {
        currentBootCount += 1
        currentEpochMs += offlineDurationMs
        currentElapsedMs = newUptimeMs
    }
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
            .addMigrations(*com.azanahmed.cadreprep.core.database.migration.DatabaseMigrations.ALL_MIGRATIONS)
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

    override val questionProgressRepository: QuestionProgressRepository =
        RoomQuestionProgressRepository(
            database = database,
            progressDao = database.progressDao(),
            dispatchers = dispatchers,
            clock = clock,
        )

    override val recordQuestionAttemptUseCase: RecordQuestionAttemptUseCase =
        RecordQuestionAttemptUseCase(questionProgressRepository)

    override val rebuildUserProgressUseCase: RebuildUserProgressUseCase =
        RebuildUserProgressUseCase(questionProgressRepository)

    override val practiceRepository: PracticeRepository =
        RoomPracticeRepository(
            database = database,
            practiceDao = database.practiceDao(),
            catalogDao = database.catalogDao(),
            questionRepository = questionRepository,
            interactionDao = database.interactionDao(),
            progressDao = database.progressDao(),
            dailyChallengeDao = database.dailyChallengeDao(),
            questionProgressRepository = questionProgressRepository,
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

    override val revisionRepository: RevisionRepository =
        RoomRevisionRepository(
            revisionDao = database.revisionDao(),
            questionRepository = questionRepository,
            dispatchers = dispatchers,
        )

    override val startMistakesRevisionUseCase: StartMistakesRevisionUseCase =
        StartMistakesRevisionUseCase(
            revisionRepository = revisionRepository,
            practiceRepository = practiceRepository,
        )

    override val analyticsRepository: AnalyticsRepository =
        RoomAnalyticsRepository(
            analyticsDao = database.analyticsDao(),
            revisionDao = database.revisionDao(),
            dailyChallengeDao = database.dailyChallengeDao(),
            questionRepository = questionRepository,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val dailyChallengeRepository: DailyChallengeRepository =
        RoomDailyChallengeRepository(
            database = database,
            dailyChallengeDao = database.dailyChallengeDao(),
            practiceDao = database.practiceDao(),
            catalogDao = database.catalogDao(),
            questionRepository = questionRepository,
            seedImporter = seedImporter,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val scoreMockAttemptUseCase: ScoreMockAttemptUseCase = ScoreMockAttemptUseCase()

    override val getRemainingTimeUseCase: GetRemainingTimeUseCase = GetRemainingTimeUseCase(clock = clock)

    override val mockBlueprintRepository: MockBlueprintRepository =
        RoomMockBlueprintRepository(
            mockExamDao = database.mockExamDao(),
            questionRepository = questionRepository,
            seedImporter = seedImporter,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val mockAttemptRepository: MockAttemptRepository =
        RoomMockAttemptRepository(
            database = database,
            mockExamDao = database.mockExamDao(),
            questionRepository = questionRepository,
            interactionDao = database.interactionDao(),
            questionProgressRepository = questionProgressRepository,
            seedImporter = seedImporter,
            dispatchers = dispatchers,
            clock = clock,
            random = random,
            scoreUseCase = scoreMockAttemptUseCase,
        )

    override val startMockAttemptUseCase: StartMockAttemptUseCase =
        StartMockAttemptUseCase(
            blueprintRepository = mockBlueprintRepository,
            attemptRepository = mockAttemptRepository,
        )

    override val autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase =
        AutoSubmitExpiredAttemptUseCase(attemptRepository = mockAttemptRepository)

    override val restoreActiveMockAttemptUseCase: RestoreActiveMockAttemptUseCase =
        RestoreActiveMockAttemptUseCase(
            attemptRepository = mockAttemptRepository,
            getRemainingTimeUseCase = getRemainingTimeUseCase,
        )

    fun close() {
        kotlinx.coroutines.runBlocking {
            dataStoreJob.cancel()
            dataStoreJob.join()
        }
        database.close()
    }
}
