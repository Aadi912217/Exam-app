package com.azanahmed.cadreprep

import android.app.Activity
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.ads.AdConsentManager
import com.azanahmed.cadreprep.core.ads.DefaultAdConsentManager
import com.azanahmed.cadreprep.core.billing.BillingGateway
import com.azanahmed.cadreprep.core.billing.BillingGatewayState
import com.azanahmed.cadreprep.core.billing.EntitlementRepository
import com.azanahmed.cadreprep.core.billing.RoomEntitlementRepository
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.entity.PendingSyncOpEntity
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
import com.azanahmed.cadreprep.core.firebase.FirebaseEnvironment
import com.azanahmed.cadreprep.core.model.SyncEntityType
import com.azanahmed.cadreprep.core.model.SyncOperationType
import com.azanahmed.cadreprep.core.network.ConnectivityMonitor
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.PushOpResult
import com.azanahmed.cadreprep.core.sync.RemoteEntitlementDto
import com.azanahmed.cadreprep.core.sync.RemoteInstalledPackStateDto
import com.azanahmed.cadreprep.core.sync.RemotePublicPackDescriptor
import com.azanahmed.cadreprep.core.sync.RemotePullSnapshot
import com.azanahmed.cadreprep.core.sync.RemoteSyncGateway
import com.azanahmed.cadreprep.core.sync.RoomActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.RoomSyncOutboxWriter
import com.azanahmed.cadreprep.core.sync.SyncAttemptEventPayload
import com.azanahmed.cadreprep.core.sync.SyncBookmarkPayload
import com.azanahmed.cadreprep.core.sync.SyncDailyChallengePayload
import com.azanahmed.cadreprep.core.sync.SyncMockAttemptPayload
import com.azanahmed.cadreprep.core.sync.SyncOrchestrator
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import com.azanahmed.cadreprep.core.sync.SyncPackStatePayload
import com.azanahmed.cadreprep.core.sync.SyncPracticeSessionPayload
import com.azanahmed.cadreprep.core.sync.SyncPreferencePayload
import com.azanahmed.cadreprep.core.sync.SyncQuestionReportPayload
import com.azanahmed.cadreprep.core.sync.SyncRepository
import com.azanahmed.cadreprep.feature.account.data.AccountRepository
import com.azanahmed.cadreprep.feature.account.data.AuthenticatedGoogleUser
import com.azanahmed.cadreprep.feature.account.data.GoogleAuthGateway
import com.azanahmed.cadreprep.feature.account.data.GoogleSignInAttemptResult
import com.azanahmed.cadreprep.feature.account.domain.AccountDeletionUseCase
import com.azanahmed.cadreprep.feature.account.domain.AccountMergeUseCase
import com.azanahmed.cadreprep.feature.ai.data.AiGatewayJsonResult
import com.azanahmed.cadreprep.feature.ai.data.AiGatewayStreamEvent
import com.azanahmed.cadreprep.feature.ai.data.AiJsonGatewayRequest
import com.azanahmed.cadreprep.feature.ai.data.AiOutputReportGateway
import com.azanahmed.cadreprep.feature.ai.data.AiOutputReportRemoteOutcome
import com.azanahmed.cadreprep.feature.ai.data.AiTextGatewayRequest
import com.azanahmed.cadreprep.feature.ai.data.AiTutorGateway
import com.azanahmed.cadreprep.feature.ai.data.AiTutorRepository
import com.azanahmed.cadreprep.feature.ai.data.AiUsageLimiter
import com.azanahmed.cadreprep.feature.ai.data.DefaultAiTutorRepository
import com.azanahmed.cadreprep.feature.ai.data.SanitizedAiOutputReportPayload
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
import com.azanahmed.cadreprep.feature.packs.data.PackDownloader
import com.azanahmed.cadreprep.feature.packs.data.PackInstaller
import com.azanahmed.cadreprep.feature.packs.domain.PackCatalogManifestDto
import com.azanahmed.cadreprep.feature.packs.domain.PackRemovalUseCase
import com.azanahmed.cadreprep.feature.revision.data.RoomRevisionRepository
import com.azanahmed.cadreprep.feature.revision.domain.RevisionRepository
import com.azanahmed.cadreprep.feature.revision.domain.StartMistakesRevisionUseCase
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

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

class FakeConnectivityMonitor(
    initialOnline: Boolean = true,
    initialWifi: Boolean = true,
) : ConnectivityMonitor {
    private val _isOnline = MutableStateFlow(initialOnline)
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isWifiConnected = MutableStateFlow(initialWifi)
    override val isWifiConnected: StateFlow<Boolean> = _isWifiConnected.asStateFlow()

    fun setConnectivity(online: Boolean, wifi: Boolean) {
        _isOnline.value = online
        _isWifiConnected.value = wifi
    }

    override fun isNetworkConnected(): Boolean = _isOnline.value

    override fun isUnmeteredWifiConnected(): Boolean = _isOnline.value && _isWifiConnected.value
}

class FakeGoogleAuthGateway(
    override var isConfigured: Boolean = true,
) : GoogleAuthGateway {
    var activeUser: AuthenticatedGoogleUser? = null
    var nextSignInResult: GoogleSignInAttemptResult = GoogleSignInAttemptResult.Cancelled
    var nextReauthResult: Result<AuthenticatedGoogleUser>? = null
    var nextDeleteResult: Result<Unit> = Result.success(Unit)
    var signOutCallCount: Int = 0
    var deleteCallCount: Int = 0

    override fun currentSignedInUser(): AuthenticatedGoogleUser? = activeUser

    override suspend fun signInInteractive(activityContext: Context): GoogleSignInAttemptResult {
        val result = nextSignInResult
        if (result is GoogleSignInAttemptResult.Success) {
            activeUser = result.user
        }
        return result
    }

    override suspend fun reauthenticateInteractive(activityContext: Context): Result<AuthenticatedGoogleUser> {
        nextReauthResult?.let { return it }
        val user = activeUser
            ?: return Result.failure(IllegalStateException("No active Google user."))
        return Result.success(user)
    }

    override suspend fun signOut(activityContext: Context?) {
        signOutCallCount += 1
        activeUser = null
    }

    override suspend fun deleteRemoteAuthUser(): Result<Unit> {
        deleteCallCount += 1
        if (nextDeleteResult.isSuccess) {
            activeUser = null
        }
        return nextDeleteResult
    }
}

class FakeRemoteSyncGateway(
    override var isAvailable: Boolean = true,
) : RemoteSyncGateway {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    data class UserCloudBucket(
        var profileName: String? = null,
        var profileEmail: String? = null,
        var preferences: SyncPreferencePayload? = null,
        val bookmarks: MutableMap<String, SyncBookmarkPayload> = linkedMapOf(),
        val attemptEvents: MutableMap<String, SyncAttemptEventPayload> = linkedMapOf(),
        val practiceSessions: MutableMap<String, SyncPracticeSessionPayload> = linkedMapOf(),
        val mockAttempts: MutableMap<String, SyncMockAttemptPayload> = linkedMapOf(),
        val dailyChallenges: MutableMap<String, SyncDailyChallengePayload> = linkedMapOf(),
        val questionReports: MutableMap<String, SyncQuestionReportPayload> = linkedMapOf(),
        val packStates: MutableMap<String, RemoteInstalledPackStateDto> = linkedMapOf(),
        val entitlements: MutableMap<String, RemoteEntitlementDto> = linkedMapOf(),
    )

    val bucketsByUid = linkedMapOf<String, UserCloudBucket>()
    val pushedOpsLog = mutableListOf<Pair<String, PendingSyncOpEntity>>()
    var publicPacks: List<RemotePublicPackDescriptor> = emptyList()
    var forcedPushOverride: ((String, List<PendingSyncOpEntity>) -> List<PushOpResult>)? = null
    var forcedPullError: Throwable? = null
    var forcedDeleteError: Throwable? = null
    var deleteUserCloudDataCallCount: Int = 0

    fun bucket(uid: String): UserCloudBucket = bucketsByUid.getOrPut(uid) { UserCloudBucket() }

    override suspend fun upsertUserProfile(
        uid: String,
        displayName: String?,
        email: String?,
        photoUrl: String?,
    ): Result<Unit> {
        val b = bucket(uid)
        if (displayName != null) b.profileName = displayName
        if (email != null) b.profileEmail = email
        return Result.success(Unit)
    }

    override suspend fun pushSyncOps(uid: String, ops: List<PendingSyncOpEntity>): List<PushOpResult> {
        forcedPushOverride?.let { return it(uid, ops) }
        val b = bucket(uid)
        return ops.map { op ->
            pushedOpsLog += uid to op
            when (op.entityType) {
                SyncEntityType.ACCOUNT_PREFERENCES -> {
                    b.preferences = json.decodeFromString<SyncPreferencePayload>(op.payloadJson)
                }
                SyncEntityType.BOOKMARK -> {
                    val p = json.decodeFromString<SyncBookmarkPayload>(op.payloadJson)
                    b.bookmarks[p.questionId] = p
                }
                SyncEntityType.ATTEMPT_EVENT -> {
                    val p = json.decodeFromString<SyncAttemptEventPayload>(op.payloadJson)
                    b.attemptEvents[p.eventId] = p
                }
                SyncEntityType.PRACTICE_SESSION -> {
                    val p = json.decodeFromString<SyncPracticeSessionPayload>(op.payloadJson)
                    b.practiceSessions[p.sessionId] = p
                }
                SyncEntityType.MOCK_ATTEMPT -> {
                    val p = json.decodeFromString<SyncMockAttemptPayload>(op.payloadJson)
                    b.mockAttempts[p.attemptId] = p
                }
                SyncEntityType.DAILY_CHALLENGE -> {
                    val p = json.decodeFromString<SyncDailyChallengePayload>(op.payloadJson)
                    b.dailyChallenges[p.dateKey] = p
                }
                SyncEntityType.QUESTION_REPORT -> {
                    val p = json.decodeFromString<SyncQuestionReportPayload>(op.payloadJson)
                    b.questionReports[p.reportId] = p
                }
                SyncEntityType.CONTENT_PACK_STATE -> {
                    val p = json.decodeFromString<SyncPackStatePayload>(op.payloadJson)
                    b.packStates[p.packId] = RemoteInstalledPackStateDto(
                        packId = p.packId,
                        installedVersion = p.installedVersion,
                        installState = p.installState,
                        updatedAtEpochMs = p.updatedAtEpochMs,
                    )
                }
            }
            PushOpResult.Success(op.opId)
        }
    }

    override suspend fun pullUpdatesSince(uid: String, sinceEpochMs: Long): Result<RemotePullSnapshot> {
        forcedPullError?.let { return Result.failure(it) }
        val b = bucket(uid)
        val events = b.attemptEvents.values.filter { it.updatedAtEpochMs >= sinceEpochMs }
        val bookmarks = b.bookmarks.values.filter { it.updatedAtEpochMs >= sinceEpochMs }
        val sessions = b.practiceSessions.values.filter { it.updatedAtEpochMs >= sinceEpochMs }
        val mocks = b.mockAttempts.values.filter { it.updatedAtEpochMs >= sinceEpochMs }
        val challenges = b.dailyChallenges.values.filter { it.updatedAtEpochMs >= sinceEpochMs }
        val reports = b.questionReports.values.filter { it.updatedAtEpochMs >= sinceEpochMs }
        val packs = b.packStates.values.filter { it.updatedAtEpochMs >= sinceEpochMs }
        val maxCursor = listOfNotNull(
            b.preferences?.updatedAtEpochMs,
            events.maxOfOrNull { it.updatedAtEpochMs },
            bookmarks.maxOfOrNull { it.updatedAtEpochMs },
            sessions.maxOfOrNull { it.updatedAtEpochMs },
            mocks.maxOfOrNull { it.updatedAtEpochMs },
            challenges.maxOfOrNull { it.updatedAtEpochMs },
            reports.maxOfOrNull { it.updatedAtEpochMs },
            packs.maxOfOrNull { it.updatedAtEpochMs },
            sinceEpochMs,
        ).maxOrNull() ?: sinceEpochMs

        return Result.success(
            RemotePullSnapshot(
                preferences = b.preferences,
                bookmarks = bookmarks,
                attemptEvents = events,
                practiceSessions = sessions,
                mockAttempts = mocks,
                dailyChallenges = challenges,
                questionReports = reports,
                installedPackStates = packs,
                maxCursorEpochMs = maxCursor,
            ),
        )
    }

    override suspend fun deleteAllUserCloudData(uid: String): Result<Unit> {
        deleteUserCloudDataCallCount += 1
        forcedDeleteError?.let { return Result.failure(it) }
        bucketsByUid.remove(uid)
        return Result.success(Unit)
    }

    override suspend fun fetchPublicContentPacks(): Result<List<RemotePublicPackDescriptor>> =
        Result.success(publicPacks)

    override suspend fun fetchUserEntitlements(uid: String): Result<List<RemoteEntitlementDto>> =
        Result.success(bucket(uid).entitlements.values.toList())
}

class FakeBillingGateway(
    override val isBillingEnabled: Boolean = false,
) : BillingGateway {
    private val _state = MutableStateFlow(BillingGatewayState(billingFeatureEnabled = isBillingEnabled))
    override val state: StateFlow<BillingGatewayState> = _state.asStateFlow()

    override suspend fun initializeAndRefreshCatalog() = Unit

    override suspend fun launchPurchaseFlow(activity: Activity, productId: String): Result<Unit> =
        Result.failure(IllegalStateException("Purchases are inactive in Phase 7B."))

    override suspend fun queryPendingPurchases(): Result<Unit> = Result.success(Unit)
}

class FakePackCatalogDataSource : ContentPackCatalogDataSource {
    var nextManifest: Result<PackCatalogManifestDto> = Result.success(
        PackCatalogManifestDto(
            schemaVersion = 1,
            catalogVersion = 1,
            generatedAtEpochMs = 0L,
            packs = emptyList(),
        ),
    )

    override suspend fun fetchCatalogManifest(): Result<PackCatalogManifestDto> = nextManifest
}

class FakePackDownloader(
    private val context: Context,
) : PackDownloader {
    val packGzipBytesByUrl = linkedMapOf<String, ByteArray>()
    var deletedFiles = mutableListOf<String>()

    fun registerJsonPack(url: String, jsonText: String): Pair<String, Long> {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { gz ->
            gz.write(jsonText.toByteArray(Charsets.UTF_8))
        }
        val gzBytes = out.toByteArray()
        packGzipBytesByUrl[url] = gzBytes
        val sha = MessageDigest.getInstance("SHA-256")
            .digest(gzBytes)
            .joinToString("") { "%02x".format(it) }
        return sha to gzBytes.size.toLong()
    }

    override suspend fun downloadPack(
        packId: String,
        version: Int,
        downloadUrl: String,
        expectedSha256: String,
        expectedSizeBytes: Long,
        onProgress: suspend (Int) -> Unit,
    ): Result<File> {
        val bytes = packGzipBytesByUrl[downloadUrl]
            ?: return Result.failure(IllegalArgumentException("No fake pack registered for $downloadUrl"))
        onProgress(50)
        val actualSha = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
        if (!actualSha.equals(expectedSha256, ignoreCase = true)) {
            return Result.failure(SecurityException("Checksum mismatch in test downloader"))
        }
        val dir = File(context.cacheDir, "test_packs").apply { mkdirs() }
        val file = File(dir, "${packId}_v$version.json.gz")
        FileOutputStream(file).use { it.write(bytes) }
        onProgress(100)
        return Result.success(file)
    }

    override suspend fun readDecompressedPackJson(file: File): Result<String> = runCatching {
        GZIPInputStream(FileInputStream(file)).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    override fun deleteLocalPackFile(localFilePath: String?) {
        if (!localFilePath.isNullOrBlank()) {
            deletedFiles += localFilePath
            runCatching { File(localFilePath).delete() }
        }
    }
}

class FakeAiTutorGateway(
    var configured: Boolean = true,
) : AiTutorGateway {
    val recordedTextRequests = mutableListOf<AiTextGatewayRequest>()
    val recordedJsonRequests = mutableListOf<AiJsonGatewayRequest>()
    var customTextFlowProvider: ((AiTextGatewayRequest) -> kotlinx.coroutines.flow.Flow<AiGatewayStreamEvent>)? = null
    var jsonResponsesQueue: ArrayDeque<Result<AiGatewayJsonResult>> = ArrayDeque()
    var defaultPlanJsonResult: Result<AiGatewayJsonResult>? = null
    var nextTextError: Throwable? = null
    var artificialDelayMs: Long = 0L

    override fun isConfigured(): Boolean = configured

    override fun streamText(request: AiTextGatewayRequest): kotlinx.coroutines.flow.Flow<AiGatewayStreamEvent> {
        recordedTextRequests += request
        customTextFlowProvider?.let { return it(request) }
        return kotlinx.coroutines.flow.flow {
            nextTextError?.let { err ->
                nextTextError = null
                throw err
            }
            if (artificialDelayMs > 0L) {
                kotlinx.coroutines.delay(artificialDelayMs)
            }
            val modelId = com.azanahmed.cadreprep.core.model.AiPolicyConstants.PRIMARY_MODEL_ID
            val part1 = "Based on the verified explanation, "
            val full = "$part1 the correct choice directly satisfies the core concept and rules out the distractors."
            emit(AiGatewayStreamEvent.Partial(part1, modelId))
            if (artificialDelayMs > 0L) {
                kotlinx.coroutines.delay(artificialDelayMs)
            }
            emit(AiGatewayStreamEvent.Completed(full, modelId))
        }
    }

    override suspend fun generateStudyPlanJson(request: AiJsonGatewayRequest): AiGatewayJsonResult {
        recordedJsonRequests += request
        if (artificialDelayMs > 0L) {
            kotlinx.coroutines.delay(artificialDelayMs)
        }
        val queued = if (jsonResponsesQueue.isNotEmpty()) jsonResponsesQueue.removeFirst() else null
        val resolved = queued ?: defaultPlanJsonResult
        if (resolved != null) {
            return resolved.getOrThrow()
        }
        return AiGatewayJsonResult(
            jsonText = """
                {
                  "planTitle": "7-Day Focused Prep Plan",
                  "summary": "Prioritizes active weak topics and clears due mistakes alongside daily practice.",
                  "dailyMinutesTarget": 45,
                  "cautionNote": "AI-suggested schedule. Check official authority advertisements for current syllabus updates.",
                  "days": [
                    {
                      "dayNumber": 1,
                      "dayLabel": "Day 1",
                      "focusTitle": "Clear Active Mistakes Queue",
                      "actionType": "REVISE_MISTAKES",
                      "subjectId": null,
                      "topicId": null,
                      "estimatedMinutes": 35,
                      "recommendedQuestions": 15,
                      "rationale": "Clearing due wrong answers builds retention before introducing new drills."
                    },
                    {
                      "dayNumber": 2,
                      "dayLabel": "Day 2",
                      "focusTitle": "Targeted Subject Practice",
                      "actionType": "DAILY_CHALLENGE",
                      "subjectId": null,
                      "topicId": null,
                      "estimatedMinutes": 30,
                      "recommendedQuestions": 10,
                      "rationale": "Maintain daily consistency across mixed competitive subjects."
                    },
                    {
                      "dayNumber": 3,
                      "dayLabel": "Day 3",
                      "focusTitle": "Timed Mock Review",
                      "actionType": "MOCK_BLUEPRINT",
                      "subjectId": null,
                      "topicId": null,
                      "estimatedMinutes": 45,
                      "recommendedQuestions": 25,
                      "rationale": "Test pacing and accuracy under timed simulation."
                    }
                  ]
                }
            """.trimIndent(),
            modelId = com.azanahmed.cadreprep.core.model.AiPolicyConstants.PRIMARY_MODEL_ID,
        )
    }
}

class FakeAiOutputReportGateway : AiOutputReportGateway {
    val submittedPayloads = mutableListOf<SanitizedAiOutputReportPayload>()
    var nextOutcome: AiOutputReportRemoteOutcome =
        AiOutputReportRemoteOutcome.Sent("AI output report submitted for review.")

    override suspend fun submitReport(payload: SanitizedAiOutputReportPayload): AiOutputReportRemoteOutcome {
        submittedPayloads += payload
        return nextOutcome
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

    override val activeOwnerProvider: ActiveOwnerProvider =
        RoomActiveOwnerProvider(
            accountDao = database.accountDao(),
            clock = clock,
        )

    override val firebaseEnvironment: FirebaseEnvironment = FirebaseEnvironment(context)

    val fakeConnectivityMonitor = FakeConnectivityMonitor()
    override val connectivityMonitor: ConnectivityMonitor = fakeConnectivityMonitor

    val fakeGoogleAuthGateway = FakeGoogleAuthGateway()
    override val googleAuthGateway: GoogleAuthGateway = fakeGoogleAuthGateway

    val fakeRemoteSyncGateway = FakeRemoteSyncGateway()
    override val remoteSyncGateway: RemoteSyncGateway = fakeRemoteSyncGateway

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
            context = context,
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

    private val dataStoreJob = SupervisorJob()

    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = CoroutineScope(dataStoreJob + Dispatchers.IO),
        produceFile = { prefsFile },
    )

    override val preferencesRepository: PreferencesRepository =
        DataStorePreferencesRepository(
            dataStore = dataStore,
            accountDao = database.accountDao(),
            activeOwnerProvider = activeOwnerProvider,
            syncOutboxWriter = syncOutboxWriter,
            clock = clock,
        )

    val fakePackCatalogDataSource = FakePackCatalogDataSource()
    override val packCatalogDataSource: ContentPackCatalogDataSource = fakePackCatalogDataSource

    val fakePackDownloader = FakePackDownloader(context)
    override val packDownloader: PackDownloader = fakePackDownloader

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
            context = context,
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
            random = random,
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
            random = random,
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
        AiUsageLimiter(
            clock = clock,
            cooldownMs = 0L,
        )

    val fakeAiTutorGateway = FakeAiTutorGateway()
    override val aiTutorGateway: AiTutorGateway = fakeAiTutorGateway

    val fakeAiOutputReportGateway = FakeAiOutputReportGateway()
    override val aiOutputReportGateway: AiOutputReportGateway = fakeAiOutputReportGateway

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

    val fakeBillingGateway = FakeBillingGateway(isBillingEnabled = false)
    override val billingGateway: BillingGateway = fakeBillingGateway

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

    fun close() {
        kotlinx.coroutines.runBlocking {
            dataStoreJob.cancel()
            dataStoreJob.join()
        }
        database.close()
    }
}
