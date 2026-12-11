package com.azanahmed.cadreprep.core.di

import android.content.Context
import com.azanahmed.cadreprep.BuildConfig
import com.azanahmed.cadreprep.core.ads.AdConsentManager
import com.azanahmed.cadreprep.core.ads.DefaultAdConsentManager
import com.azanahmed.cadreprep.core.billing.BillingGateway
import com.azanahmed.cadreprep.core.billing.EntitlementRepository
import com.azanahmed.cadreprep.core.billing.PlayBillingGateway
import com.azanahmed.cadreprep.core.billing.RoomEntitlementRepository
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
import com.azanahmed.cadreprep.core.firebase.FirebaseEnvironment
import com.azanahmed.cadreprep.core.network.AndroidConnectivityMonitor
import com.azanahmed.cadreprep.core.network.ConnectivityMonitor
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.FirestoreRemoteSyncGateway
import com.azanahmed.cadreprep.core.sync.RemoteSyncGateway
import com.azanahmed.cadreprep.core.sync.RoomActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.RoomSyncOutboxWriter
import com.azanahmed.cadreprep.core.sync.SyncOrchestrator
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import com.azanahmed.cadreprep.core.sync.SyncRepository
import com.azanahmed.cadreprep.feature.account.data.AccountRepository
import com.azanahmed.cadreprep.feature.account.data.FirebaseGoogleAuthGateway
import com.azanahmed.cadreprep.feature.account.data.GoogleAuthGateway
import com.azanahmed.cadreprep.feature.account.domain.AccountDeletionUseCase
import com.azanahmed.cadreprep.feature.account.domain.AccountMergeUseCase
import com.azanahmed.cadreprep.feature.ai.data.AiOutputReportGateway
import com.azanahmed.cadreprep.feature.ai.data.AiTutorGateway
import com.azanahmed.cadreprep.feature.ai.data.AiTutorRepository
import com.azanahmed.cadreprep.feature.ai.data.AiUsageLimiter
import com.azanahmed.cadreprep.feature.ai.data.DefaultAiTutorRepository
import com.azanahmed.cadreprep.feature.ai.data.FirebaseAiTutorGateway
import com.azanahmed.cadreprep.feature.ai.data.LocalAuditAiOutputReportGateway
import com.azanahmed.cadreprep.feature.ai.domain.ExplainQuestionWithAiUseCase
import com.azanahmed.cadreprep.feature.ai.domain.GenerateAiStudyMaterialUseCase
import com.azanahmed.cadreprep.feature.ai.domain.GenerateAiStudyPlanUseCase
import com.azanahmed.cadreprep.feature.ai.domain.ManageSavedAiArtifactsUseCase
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
import com.azanahmed.cadreprep.feature.packs.data.ContentPackCatalogDataSource
import com.azanahmed.cadreprep.feature.packs.data.ContentPackRepository
import com.azanahmed.cadreprep.feature.packs.data.FirebaseHostingCatalogDataSource
import com.azanahmed.cadreprep.feature.packs.data.OkHttpPackDownloader
import com.azanahmed.cadreprep.feature.packs.data.PackDownloader
import com.azanahmed.cadreprep.feature.packs.data.PackInstaller
import com.azanahmed.cadreprep.feature.packs.domain.PackRemovalUseCase
import com.azanahmed.cadreprep.feature.revision.data.RoomRevisionRepository
import com.azanahmed.cadreprep.feature.revision.domain.RevisionRepository
import com.azanahmed.cadreprep.feature.revision.domain.StartMistakesRevisionUseCase
import okhttp3.OkHttpClient

interface AppContainer {
    val dispatchers: AppDispatchers
    val clock: AppClock
    val isDebugContentAllowed: Boolean
    val database: CadrePrepDatabase
    val seedImporter: SeedImporter
    val activeOwnerProvider: ActiveOwnerProvider
    val syncOutboxWriter: SyncOutboxWriter
    val firebaseEnvironment: FirebaseEnvironment
    val connectivityMonitor: ConnectivityMonitor
    val googleAuthGateway: GoogleAuthGateway
    val remoteSyncGateway: RemoteSyncGateway
    val syncRepository: SyncRepository
    val syncOrchestrator: SyncOrchestrator
    val accountMergeUseCase: AccountMergeUseCase
    val accountDeletionUseCase: AccountDeletionUseCase
    val accountRepository: AccountRepository
    val packCatalogDataSource: ContentPackCatalogDataSource
    val packDownloader: PackDownloader
    val packInstaller: PackInstaller
    val packRemovalUseCase: PackRemovalUseCase
    val contentPackRepository: ContentPackRepository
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
    val aiUsageLimiter: AiUsageLimiter
    val aiTutorGateway: AiTutorGateway
    val aiOutputReportGateway: AiOutputReportGateway
    val aiTutorRepository: AiTutorRepository
    val explainQuestionWithAiUseCase: ExplainQuestionWithAiUseCase
    val generateAiStudyPlanUseCase: GenerateAiStudyPlanUseCase
    val generateAiStudyMaterialUseCase: GenerateAiStudyMaterialUseCase
    val manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase
    val billingGateway: BillingGateway
    val entitlementRepository: EntitlementRepository
    val adConsentManager: AdConsentManager
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {
    private val appContext = context.applicationContext

    override val dispatchers: AppDispatchers = AppDispatchers()

    override val clock: AppClock = SystemAppClock(appContext)

    override val isDebugContentAllowed: Boolean = BuildConfig.DEBUG

    override val database: CadrePrepDatabase = CadrePrepDatabase.create(appContext)

    override val seedImporter: SeedImporter = SeedImporter(
        context = appContext,
        database = database,
        dispatchers = dispatchers,
        clock = clock,
        isDebugContentAllowed = isDebugContentAllowed,
    )

    override val activeOwnerProvider: ActiveOwnerProvider =
        RoomActiveOwnerProvider(
            accountDao = database.accountDao(),
            clock = clock,
        )

    override val firebaseEnvironment: FirebaseEnvironment = FirebaseEnvironment(appContext)

    override val connectivityMonitor: ConnectivityMonitor = AndroidConnectivityMonitor(appContext)

    override val googleAuthGateway: GoogleAuthGateway =
        FirebaseGoogleAuthGateway(
            appContext = appContext,
            firebaseEnvironment = firebaseEnvironment,
        )

    override val remoteSyncGateway: RemoteSyncGateway =
        FirestoreRemoteSyncGateway(firebaseEnvironment = firebaseEnvironment)

    override val syncRepository: SyncRepository =
        SyncRepository(
            database = database,
            accountDao = database.accountDao(),
            syncDao = database.syncDao(),
            questionDao = database.questionDao(),
            progressDao = database.progressDao(),
            practiceDao = database.practiceDao(),
            mockExamDao = database.mockExamDao(),
            dailyChallengeDao = database.dailyChallengeDao(),
            interactionDao = database.interactionDao(),
            activeOwnerProvider = activeOwnerProvider,
            remoteSyncGateway = remoteSyncGateway,
            connectivityMonitor = connectivityMonitor,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val syncOrchestrator: SyncOrchestrator =
        SyncOrchestrator(
            context = appContext,
            activeOwnerProvider = activeOwnerProvider,
            accountDao = database.accountDao(),
            syncRepository = syncRepository,
            connectivityMonitor = connectivityMonitor,
            dispatchers = dispatchers,
        )

    override val syncOutboxWriter: SyncOutboxWriter =
        RoomSyncOutboxWriter(
            syncDao = database.syncDao(),
            clock = clock,
            onEnqueued = { ownerId -> syncOrchestrator.requestBackgroundSync(ownerId) },
        )

    override val accountMergeUseCase: AccountMergeUseCase =
        AccountMergeUseCase(
            database = database,
            accountDao = database.accountDao(),
            syncDao = database.syncDao(),
            ownerDataDao = database.ownerDataDao(),
            practiceDao = database.practiceDao(),
            mockExamDao = database.mockExamDao(),
            progressDao = database.progressDao(),
            interactionDao = database.interactionDao(),
            dailyChallengeDao = database.dailyChallengeDao(),
            questionDao = database.questionDao(),
            syncOutboxWriter = syncOutboxWriter,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val accountDeletionUseCase: AccountDeletionUseCase =
        AccountDeletionUseCase(
            database = database,
            accountDao = database.accountDao(),
            syncDao = database.syncDao(),
            ownerDataDao = database.ownerDataDao(),
            activeOwnerProvider = activeOwnerProvider,
            googleAuthGateway = googleAuthGateway,
            remoteSyncGateway = remoteSyncGateway,
            dispatchers = dispatchers,
        )

    override val accountRepository: AccountRepository =
        AccountRepository(
            accountDao = database.accountDao(),
            syncDao = database.syncDao(),
            activeOwnerProvider = activeOwnerProvider,
            googleAuthGateway = googleAuthGateway,
            accountMergeUseCase = accountMergeUseCase,
            accountDeletionUseCase = accountDeletionUseCase,
            syncScheduler = syncOrchestrator,
            dispatchers = dispatchers,
            clock = clock,
        )

    private val preferencesDataStore = DataStorePreferencesRepository.createDataStore(appContext)

    override val preferencesRepository: PreferencesRepository =
        DataStorePreferencesRepository(
            dataStore = preferencesDataStore,
            accountDao = database.accountDao(),
            activeOwnerProvider = activeOwnerProvider,
            syncOutboxWriter = syncOutboxWriter,
            clock = clock,
        )

    private val okHttpClient = OkHttpClient()

    override val packCatalogDataSource: ContentPackCatalogDataSource =
        FirebaseHostingCatalogDataSource(
            okHttpClient = okHttpClient,
            firebaseEnvironment = firebaseEnvironment,
            remoteSyncGateway = remoteSyncGateway,
            dispatchers = dispatchers,
        )

    override val packDownloader: PackDownloader =
        OkHttpPackDownloader(
            context = appContext,
            okHttpClient = okHttpClient,
            dispatchers = dispatchers,
        )

    override val packInstaller: PackInstaller =
        PackInstaller(
            database = database,
            catalogDao = database.catalogDao(),
            questionDao = database.questionDao(),
            mockExamDao = database.mockExamDao(),
            contentPackDao = database.contentPackDao(),
            seedMetadataDao = database.seedMetadataDao(),
            activeOwnerProvider = activeOwnerProvider,
            syncOutboxWriter = syncOutboxWriter,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val packRemovalUseCase: PackRemovalUseCase =
        PackRemovalUseCase(
            database = database,
            contentPackDao = database.contentPackDao(),
            questionDao = database.questionDao(),
            seedMetadataDao = database.seedMetadataDao(),
            packDownloader = packDownloader,
            activeOwnerProvider = activeOwnerProvider,
            syncOutboxWriter = syncOutboxWriter,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val contentPackRepository: ContentPackRepository =
        ContentPackRepository(
            context = appContext,
            contentPackDao = database.contentPackDao(),
            catalogDataSource = packCatalogDataSource,
            packDownloader = packDownloader,
            packInstaller = packInstaller,
            packRemovalUseCase = packRemovalUseCase,
            preferencesRepository = preferencesRepository,
            connectivityMonitor = connectivityMonitor,
            dispatchers = dispatchers,
            clock = clock,
        )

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
            activeOwnerProvider = activeOwnerProvider,
            syncOutboxWriter = syncOutboxWriter,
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
            activeOwnerProvider = activeOwnerProvider,
            syncOutboxWriter = syncOutboxWriter,
        )

    override val bookmarkRepository: BookmarkRepository =
        RoomBookmarkRepository(
            interactionDao = database.interactionDao(),
            isDebugContentAllowed = isDebugContentAllowed,
            dispatchers = dispatchers,
            clock = clock,
            activeOwnerProvider = activeOwnerProvider,
            questionDao = database.questionDao(),
            syncOutboxWriter = syncOutboxWriter,
        )

    override val questionReportRepository: QuestionReportRepository =
        RoomQuestionReportRepository(
            interactionDao = database.interactionDao(),
            dispatchers = dispatchers,
            clock = clock,
            activeOwnerProvider = activeOwnerProvider,
            questionDao = database.questionDao(),
            syncOutboxWriter = syncOutboxWriter,
        )

    override val revisionRepository: RevisionRepository =
        RoomRevisionRepository(
            revisionDao = database.revisionDao(),
            questionRepository = questionRepository,
            dispatchers = dispatchers,
            activeOwnerProvider = activeOwnerProvider,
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
            activeOwnerProvider = activeOwnerProvider,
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
            activeOwnerProvider = activeOwnerProvider,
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
            activeOwnerProvider = activeOwnerProvider,
            syncOutboxWriter = syncOutboxWriter,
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

    override val aiUsageLimiter: AiUsageLimiter =
        AiUsageLimiter(clock = clock)

    override val aiTutorGateway: AiTutorGateway =
        FirebaseAiTutorGateway(firebaseEnvironment = firebaseEnvironment)

    override val aiOutputReportGateway: AiOutputReportGateway =
        LocalAuditAiOutputReportGateway()

    override val aiTutorRepository: AiTutorRepository =
        DefaultAiTutorRepository(
            aiTutorGateway = aiTutorGateway,
            aiArtifactDao = database.aiArtifactDao(),
            activeOwnerProvider = activeOwnerProvider,
            preferencesRepository = preferencesRepository,
            connectivityMonitor = connectivityMonitor,
            usageLimiter = aiUsageLimiter,
            clock = clock,
            dispatchers = dispatchers,
            isDebugContentAllowed = isDebugContentAllowed,
            aiOutputReportGateway = aiOutputReportGateway,
        )

    override val explainQuestionWithAiUseCase: ExplainQuestionWithAiUseCase =
        ExplainQuestionWithAiUseCase(aiTutorRepository)

    override val generateAiStudyPlanUseCase: GenerateAiStudyPlanUseCase =
        GenerateAiStudyPlanUseCase(aiTutorRepository)

    override val generateAiStudyMaterialUseCase: GenerateAiStudyMaterialUseCase =
        GenerateAiStudyMaterialUseCase(aiTutorRepository)

    override val manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase =
        ManageSavedAiArtifactsUseCase(aiTutorRepository)

    override val billingGateway: BillingGateway =
        PlayBillingGateway(
            appContext = appContext,
            billingFeatureEnabled = false,
        )

    override val entitlementRepository: EntitlementRepository =
        RoomEntitlementRepository(
            database = database,
            entitlementDao = database.entitlementDao(),
            activeOwnerProvider = activeOwnerProvider,
            remoteSyncGateway = remoteSyncGateway,
            dispatchers = dispatchers,
            clock = clock,
        )

    override val adConsentManager: AdConsentManager =
        DefaultAdConsentManager(adsFeatureEnabled = false)
}
