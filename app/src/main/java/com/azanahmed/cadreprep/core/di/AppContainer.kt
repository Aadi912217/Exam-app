package com.azanahmed.cadreprep.core.di

import android.content.Context
import com.azanahmed.cadreprep.BuildConfig
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.common.SystemAppClock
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

interface AppContainer {
    val dispatchers: AppDispatchers
    val clock: AppClock
    val isDebugContentAllowed: Boolean
    val database: CadrePrepDatabase
    val seedImporter: SeedImporter
    val preferencesRepository: PreferencesRepository
    val directoryRepository: DirectoryRepository
    val questionRepository: QuestionRepository
    val questionProgressRepository: QuestionProgressRepository
    val recordQuestionAttemptUseCase: RecordQuestionAttemptUseCase
    val rebuildUserProgressUseCase: RebuildUserProgressUseCase
    val practiceRepository: PracticeRepository
    val bookmarkRepository: BookmarkRepository
    val questionReportRepository: QuestionReportRepository
    val revisionRepository: RevisionRepository
    val startMistakesRevisionUseCase: StartMistakesRevisionUseCase
    val analyticsRepository: AnalyticsRepository
    val dailyChallengeRepository: DailyChallengeRepository
    val mockBlueprintRepository: MockBlueprintRepository
    val mockAttemptRepository: MockAttemptRepository
    val scoreMockAttemptUseCase: ScoreMockAttemptUseCase
    val getRemainingTimeUseCase: GetRemainingTimeUseCase
    val startMockAttemptUseCase: StartMockAttemptUseCase
    val autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase
    val restoreActiveMockAttemptUseCase: RestoreActiveMockAttemptUseCase
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {
    override val dispatchers: AppDispatchers = AppDispatchers()

    override val clock: AppClock = SystemAppClock(context.applicationContext)

    override val isDebugContentAllowed: Boolean = BuildConfig.DEBUG

    override val database: CadrePrepDatabase = CadrePrepDatabase.create(context)

    override val seedImporter: SeedImporter = SeedImporter(
        context = context.applicationContext,
        database = database,
        dispatchers = dispatchers,
        clock = clock,
        isDebugContentAllowed = isDebugContentAllowed,
    )

    private val preferencesDataStore = DataStorePreferencesRepository.createDataStore(context)

    override val preferencesRepository: PreferencesRepository =
        DataStorePreferencesRepository(preferencesDataStore)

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
}
