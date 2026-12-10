package com.azanahmed.cadreprep.core.sync

import com.azanahmed.cadreprep.core.database.entity.PendingSyncOpEntity
import com.azanahmed.cadreprep.core.firebase.FirebaseEnvironment
import com.azanahmed.cadreprep.core.firebase.FirestoreErrorHandler
import com.azanahmed.cadreprep.core.firebase.OperationType
import com.azanahmed.cadreprep.core.model.ContentPackType
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.SyncEntityType
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json

sealed interface PushOpResult {
    val opId: String

    data class Success(override val opId: String) : PushOpResult
    data class RetryableFailure(override val opId: String, val error: String) : PushOpResult
    data class PermanentFailure(override val opId: String, val error: String) : PushOpResult
}

data class RemoteUserProfileDto(
    val userId: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?,
)

data class RemoteInstalledPackStateDto(
    val packId: String,
    val installedVersion: Int,
    val installState: String,
    val updatedAtEpochMs: Long,
)

data class RemotePublicPackDescriptor(
    val packId: String,
    val title: String,
    val description: String,
    val packType: ContentPackType,
    val isFree: Boolean,
    val latestVersion: Int,
    val downloadUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val questionCount: Int,
    val blueprintCount: Int,
)

data class RemoteEntitlementDto(
    val entitlementId: String,
    val productId: String,
    val tier: String,
    val status: String,
    val verificationSource: String,
    val expiresAtEpochMs: Long? = null,
    val offlineGraceUntilEpochMs: Long? = null,
    val verifiedAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

data class RemotePullSnapshot(
    val preferences: SyncPreferencePayload? = null,
    val bookmarks: List<SyncBookmarkPayload> = emptyList(),
    val attemptEvents: List<SyncAttemptEventPayload> = emptyList(),
    val practiceSessions: List<SyncPracticeSessionPayload> = emptyList(),
    val mockAttempts: List<SyncMockAttemptPayload> = emptyList(),
    val dailyChallenges: List<SyncDailyChallengePayload> = emptyList(),
    val questionReports: List<SyncQuestionReportPayload> = emptyList(),
    val installedPackStates: List<RemoteInstalledPackStateDto> = emptyList(),
    val maxCursorEpochMs: Long = 0L,
)

interface RemoteSyncGateway {
    val isAvailable: Boolean

    suspend fun upsertUserProfile(
        uid: String,
        displayName: String?,
        email: String?,
        photoUrl: String?,
    ): Result<Unit>

    suspend fun pushSyncOps(
        uid: String,
        ops: List<PendingSyncOpEntity>,
    ): List<PushOpResult>

    suspend fun pullUpdatesSince(
        uid: String,
        sinceEpochMs: Long,
    ): Result<RemotePullSnapshot>

    suspend fun deleteAllUserCloudData(uid: String): Result<Unit>

    suspend fun fetchPublicContentPacks(): Result<List<RemotePublicPackDescriptor>>

    suspend fun fetchUserEntitlements(uid: String): Result<List<RemoteEntitlementDto>>
}

class FirestoreRemoteSyncGateway(
    private val firebaseEnvironment: FirebaseEnvironment,
) : RemoteSyncGateway {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override val isAvailable: Boolean
        get() = firebaseEnvironment.firestore != null

    private fun requireAuthorizedFirestore(expectedUid: String): FirebaseFirestore? {
        if (expectedUid.isBlank()) return null
        val authUid = firebaseEnvironment.firebaseAuth?.currentUser?.uid
        if (authUid.isNullOrBlank() || authUid != expectedUid) return null
        return firebaseEnvironment.firestore
    }

    override suspend fun upsertUserProfile(
        uid: String,
        displayName: String?,
        email: String?,
        photoUrl: String?,
    ): Result<Unit> {
        val db = requireAuthorizedFirestore(uid)
            ?: return Result.failure(IllegalStateException("Authenticated Firestore session unavailable."))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get(Source.SERVER).await()
            val cleanDisplay = displayName?.takeIf { it.isNotBlank() }?.take(120)
            val cleanEmail = email?.takeIf { it.isNotBlank() }?.take(254)
            val cleanPhoto = photoUrl?.takeIf { it.isNotBlank() }?.take(512)
            if (!snap.exists()) {
                val createMap = buildMap<String, Any> {
                    put("userId", uid)
                    if (cleanDisplay != null) put("displayName", cleanDisplay)
                    if (cleanEmail != null) put("email", cleanEmail)
                    if (cleanPhoto != null) put("photoUrl", cleanPhoto)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createMap).await()
            } else {
                val updateMap = buildMap<String, Any> {
                    if (cleanDisplay != null) put("displayName", cleanDisplay)
                    if (cleanEmail != null) put("email", cleanEmail)
                    if (cleanPhoto != null) put("photoUrl", cleanPhoto)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val classified = FirestoreErrorHandler.handleFirestoreError(
                exception = e,
                operationType = OperationType.WRITE,
                path = path,
                auth = firebaseEnvironment.firebaseAuth,
            )
            Result.failure(IllegalStateException(classified.friendlyMessage, e))
        }
    }

    override suspend fun pushSyncOps(
        uid: String,
        ops: List<PendingSyncOpEntity>,
    ): List<PushOpResult> {
        if (ops.isEmpty()) return emptyList()
        val db = requireAuthorizedFirestore(uid)
            ?: return ops.map {
                PushOpResult.RetryableFailure(
                    opId = it.opId,
                    error = "Authenticated Firestore session unavailable.",
                )
            }

        return ops.map { op ->
            pushSingleOp(db = db, uid = uid, op = op)
        }
    }

    private suspend fun pushSingleOp(
        db: FirebaseFirestore,
        uid: String,
        op: PendingSyncOpEntity,
    ): PushOpResult {
        val userDoc = db.collection("users").document(uid)
        var targetPath = "users/$uid"
        return try {
            when (op.entityType) {
                SyncEntityType.ACCOUNT_PREFERENCES -> {
                    val payload = json.decodeFromString<SyncPreferencePayload>(op.payloadJson)
                    targetPath = "users/$uid/preferences/preferences"
                    val docRef = userDoc.collection("preferences").document("preferences")
                    val map = mapOf(
                        "userId" to uid,
                        "onboardingCompleted" to payload.onboardingCompleted,
                        "selectedExamIds" to payload.selectedExamIds.take(50),
                        "dailyQuestionTarget" to payload.dailyQuestionTarget.coerceIn(5, 200),
                        "wifiOnlyDownloads" to payload.wifiOnlyDownloads,
                        "cloudSyncEnabled" to payload.cloudSyncEnabled,
                        "updatedAtEpochMs" to payload.updatedAtEpochMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    val snap = docRef.get().await()
                    if (snap.exists()) {
                        docRef.update(
                            mapOf(
                                "onboardingCompleted" to payload.onboardingCompleted,
                                "selectedExamIds" to payload.selectedExamIds.take(50),
                                "dailyQuestionTarget" to payload.dailyQuestionTarget.coerceIn(5, 200),
                                "wifiOnlyDownloads" to payload.wifiOnlyDownloads,
                                "cloudSyncEnabled" to payload.cloudSyncEnabled,
                                "updatedAtEpochMs" to payload.updatedAtEpochMs,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    } else {
                        docRef.set(map).await()
                    }
                }

                SyncEntityType.BOOKMARK -> {
                    val payload = json.decodeFromString<SyncBookmarkPayload>(op.payloadJson)
                    targetPath = "users/$uid/bookmarks/${payload.questionId}"
                    val docRef = userDoc.collection("bookmarks").document(payload.questionId)
                    val snap = docRef.get().await()
                    if (snap.exists()) {
                        docRef.update(
                            mapOf(
                                "isDeleted" to payload.isDeleted,
                                "updatedAtEpochMs" to payload.updatedAtEpochMs,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    } else {
                        docRef.set(
                            mapOf(
                                "userId" to uid,
                                "questionId" to payload.questionId,
                                "createdAtEpochMs" to payload.createdAtEpochMs,
                                "isDeleted" to payload.isDeleted,
                                "updatedAtEpochMs" to payload.updatedAtEpochMs,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    }
                }

                SyncEntityType.ATTEMPT_EVENT -> {
                    val payload = json.decodeFromString<SyncAttemptEventPayload>(op.payloadJson)
                    if (payload.verificationStatusSnapshot != VerificationStatus.VERIFIED.name ||
                        payload.publicationStatusSnapshot != PublicationStatus.PUBLISHED.name
                    ) {
                        return PushOpResult.PermanentFailure(
                            opId = op.opId,
                            error = "Blocked non-production attempt event from cloud upload.",
                        )
                    }
                    targetPath = "users/$uid/attemptEvents/${payload.eventId}"
                    val docRef = userDoc.collection("attemptEvents").document(payload.eventId)
                    val snap = docRef.get().await()
                    if (!snap.exists()) {
                        docRef.set(
                            mapOf(
                                "userId" to uid,
                                "eventId" to payload.eventId,
                                "sourceType" to payload.sourceType,
                                "sourceId" to payload.sourceId.take(128),
                                "questionId" to payload.questionId.take(128),
                                "subjectId" to payload.subjectId.take(64),
                                "topicId" to payload.topicId.take(64),
                                "difficulty" to payload.difficulty,
                                "selectedOptionId" to payload.selectedOptionId.take(32),
                                "isCorrect" to payload.isCorrect,
                                "answeringDurationMs" to payload.answeringDurationMs.coerceAtLeast(0L),
                                "answeredAtEpochMs" to payload.answeredAtEpochMs.coerceAtLeast(0L),
                                "karachiDateKey" to payload.karachiDateKey,
                                "isMistakeRevision" to payload.isMistakeRevision,
                                "contentVersion" to payload.contentVersion.coerceAtLeast(1),
                                "verificationStatusSnapshot" to payload.verificationStatusSnapshot,
                                "publicationStatusSnapshot" to payload.publicationStatusSnapshot,
                                "isDevelopmentContent" to false,
                                "updatedAtEpochMs" to payload.updatedAtEpochMs.coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    }
                }

                SyncEntityType.PRACTICE_SESSION -> {
                    val payload = json.decodeFromString<SyncPracticeSessionPayload>(op.payloadJson)
                    targetPath = "users/$uid/practiceSessions/${payload.sessionId}"
                    val docRef = userDoc.collection("practiceSessions").document(payload.sessionId)
                    val snap = docRef.get().await()
                    if (snap.exists()) {
                        val updateMap = buildMap<String, Any> {
                            put("status", payload.status.take(32))
                            put("correctCount", payload.correctCount.coerceAtLeast(0))
                            put("wrongCount", payload.wrongCount.coerceAtLeast(0))
                            put("unansweredCount", payload.unansweredCount.coerceAtLeast(0))
                            payload.completedAtEpochMs?.let { put("completedAtEpochMs", it.coerceAtLeast(0L)) }
                            put("accumulatedTimeMs", payload.accumulatedTimeMs.coerceAtLeast(0L))
                            put("lastActiveAtEpochMs", payload.lastActiveAtEpochMs.coerceAtLeast(0L))
                            put("updatedAtEpochMs", payload.updatedAtEpochMs.coerceAtLeast(0L))
                            put("updatedAt", FieldValue.serverTimestamp())
                        }
                        docRef.update(updateMap).await()
                    } else {
                        val createMap = buildMap<String, Any> {
                            put("userId", uid)
                            put("sessionId", payload.sessionId)
                            put("practiceMode", payload.practiceMode.take(32))
                            put("feedbackMode", payload.feedbackMode.take(32))
                            put("title", payload.title.take(200))
                            payload.filterTopicId?.takeIf { it.isNotBlank() }?.let { put("filterTopicId", it.take(128)) }
                            payload.filterExamId?.takeIf { it.isNotBlank() }?.let { put("filterExamId", it.take(128)) }
                            put("difficultyFilter", payload.difficultyFilter.take(32))
                            put("attemptFilter", payload.attemptFilter.take(32))
                            put("status", payload.status.take(32))
                            put("totalQuestions", payload.totalQuestions.coerceAtLeast(0))
                            put("correctCount", payload.correctCount.coerceAtLeast(0))
                            put("wrongCount", payload.wrongCount.coerceAtLeast(0))
                            put("unansweredCount", payload.unansweredCount.coerceAtLeast(0))
                            put("startedAtEpochMs", payload.startedAtEpochMs.coerceAtLeast(0L))
                            payload.completedAtEpochMs?.let { put("completedAtEpochMs", it.coerceAtLeast(0L)) }
                            put("accumulatedTimeMs", payload.accumulatedTimeMs.coerceAtLeast(0L))
                            put("lastActiveAtEpochMs", payload.lastActiveAtEpochMs.coerceAtLeast(0L))
                            payload.challengeDateKey?.takeIf { it.length == 10 }?.let { put("challengeDateKey", it) }
                            put("isDevelopmentContent", false)
                            put("updatedAtEpochMs", payload.updatedAtEpochMs.coerceAtLeast(0L))
                            put("updatedAt", FieldValue.serverTimestamp())
                        }
                        docRef.set(createMap).await()
                    }
                }

                SyncEntityType.MOCK_ATTEMPT -> {
                    val payload = json.decodeFromString<SyncMockAttemptPayload>(op.payloadJson)
                    targetPath = "users/$uid/mockAttempts/${payload.attemptId}"
                    val docRef = userDoc.collection("mockAttempts").document(payload.attemptId)
                    // Mock attempts are immutable snapshots in firestore.rules
                    if (!docRef.get().await().exists()) {
                        val createMap = buildMap<String, Any> {
                            put("userId", uid)
                            put("attemptId", payload.attemptId)
                            payload.blueprintId?.takeIf { it.isNotBlank() }?.let { put("blueprintId", it.take(128)) }
                            put("blueprintType", payload.blueprintType.take(64))
                            put("verificationStatus", payload.verificationStatus.take(64))
                            payload.examId?.takeIf { it.isNotBlank() }?.let { put("examId", it.take(128)) }
                            payload.authorityId?.takeIf { it.isNotBlank() }?.let { put("authorityId", it.take(64)) }
                            put("titleSnapshot", payload.titleSnapshot.take(200))
                            put("durationSecondsSnapshot", payload.durationSecondsSnapshot.coerceAtLeast(1))
                            put("totalQuestionsSnapshot", payload.totalQuestionsSnapshot.coerceAtLeast(1))
                            put("positiveMarksSnapshot", payload.positiveMarksSnapshot.take(16))
                            put("negativeMarksSnapshot", payload.negativeMarksSnapshot.take(16))
                            put("unattemptedMarksSnapshot", payload.unattemptedMarksSnapshot.take(16))
                            payload.passingPercentageSnapshot?.takeIf { it.isNotBlank() }?.let {
                                put("passingPercentageSnapshot", it.take(16))
                            }
                            put("status", payload.status)
                            payload.submittedAtEpochMs?.let { put("submittedAtEpochMs", it.coerceAtLeast(0L)) }
                            put("timeUsedSeconds", payload.timeUsedSeconds.coerceAtLeast(0))
                            put("clockAnomalyDetected", payload.clockAnomalyDetected)
                            put("isDevelopmentSimulation", false)
                            payload.rawScore?.takeIf { it.isNotBlank() }?.let { put("rawScore", it.take(32)) }
                            payload.maxScore?.takeIf { it.isNotBlank() }?.let { put("maxScore", it.take(32)) }
                            payload.percentageScore?.takeIf { it.isNotBlank() }?.let { put("percentageScore", it.take(32)) }
                            put("correctCount", payload.correctCount.coerceAtLeast(0))
                            put("incorrectCount", payload.incorrectCount.coerceAtLeast(0))
                            put("unansweredCount", payload.unansweredCount.coerceAtLeast(0))
                            put("createdAtEpochMs", payload.createdAtEpochMs.coerceAtLeast(0L))
                            put("updatedAtEpochMs", payload.updatedAtEpochMs.coerceAtLeast(0L))
                            put("updatedAt", FieldValue.serverTimestamp())
                        }
                        docRef.set(createMap).await()
                    }
                }

                SyncEntityType.DAILY_CHALLENGE -> {
                    val payload = json.decodeFromString<SyncDailyChallengePayload>(op.payloadJson)
                    targetPath = "users/$uid/dailyChallenges/${payload.dateKey}"
                    val docRef = userDoc.collection("dailyChallenges").document(payload.dateKey)
                    val snap = docRef.get().await()
                    if (snap.exists()) {
                        val updateMap = buildMap<String, Any> {
                            put("status", payload.status.take(32))
                            put("correctCount", payload.correctCount.coerceAtLeast(0))
                            put("wrongCount", payload.wrongCount.coerceAtLeast(0))
                            put("unansweredCount", payload.unansweredCount.coerceAtLeast(0))
                            put("durationMs", payload.durationMs.coerceAtLeast(0L))
                            payload.startedAtEpochMs?.let { put("startedAtEpochMs", it.coerceAtLeast(0L)) }
                            payload.completedAtEpochMs?.let { put("completedAtEpochMs", it.coerceAtLeast(0L)) }
                            put("updatedAtEpochMs", payload.updatedAtEpochMs.coerceAtLeast(0L))
                            put("updatedAt", FieldValue.serverTimestamp())
                        }
                        docRef.update(updateMap).await()
                    } else {
                        val createMap = buildMap<String, Any> {
                            put("userId", uid)
                            put("dateKey", payload.dateKey)
                            put("challengeId", payload.challengeId.take(128))
                            put("questionCount", payload.questionCount.coerceIn(0, 50))
                            put("status", payload.status.take(32))
                            put("correctCount", payload.correctCount.coerceAtLeast(0))
                            put("wrongCount", payload.wrongCount.coerceAtLeast(0))
                            put("unansweredCount", payload.unansweredCount.coerceAtLeast(0))
                            put("durationMs", payload.durationMs.coerceAtLeast(0L))
                            put("createdAtEpochMs", payload.createdAtEpochMs.coerceAtLeast(0L))
                            payload.startedAtEpochMs?.let { put("startedAtEpochMs", it.coerceAtLeast(0L)) }
                            payload.completedAtEpochMs?.let { put("completedAtEpochMs", it.coerceAtLeast(0L)) }
                            put("questionIds", payload.questionIds.take(50))
                            put("isDevelopmentContent", false)
                            put("updatedAtEpochMs", payload.updatedAtEpochMs.coerceAtLeast(0L))
                            put("updatedAt", FieldValue.serverTimestamp())
                        }
                        docRef.set(createMap).await()
                    }
                }

                SyncEntityType.QUESTION_REPORT -> {
                    val payload = json.decodeFromString<SyncQuestionReportPayload>(op.payloadJson)
                    targetPath = "users/$uid/questionReports/${payload.reportId}"
                    val docRef = userDoc.collection("questionReports").document(payload.reportId)
                    // Reports are immutable in firestore.rules
                    if (!docRef.get().await().exists()) {
                        docRef.set(
                            mapOf(
                                "userId" to uid,
                                "reportId" to payload.reportId,
                                "questionId" to payload.questionId.take(128),
                                "contentVersion" to payload.contentVersion.coerceAtLeast(1),
                                "reportType" to payload.reportType,
                                "details" to payload.details.take(500),
                                "createdAtEpochMs" to payload.createdAtEpochMs.coerceAtLeast(0L),
                                "updatedAtEpochMs" to payload.updatedAtEpochMs.coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    }
                }

                SyncEntityType.CONTENT_PACK_STATE -> {
                    val payload = json.decodeFromString<SyncPackStatePayload>(op.payloadJson)
                    targetPath = "users/$uid/installedPackStates/${payload.packId}"
                    val docRef = userDoc.collection("installedPackStates").document(payload.packId)
                    val snap = docRef.get().await()
                    if (snap.exists()) {
                        docRef.update(
                            mapOf(
                                "installedVersion" to payload.installedVersion.coerceAtLeast(0),
                                "installState" to payload.installState.take(32),
                                "updatedAtEpochMs" to payload.updatedAtEpochMs.coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    } else {
                        docRef.set(
                            mapOf(
                                "userId" to uid,
                                "packId" to payload.packId,
                                "installedVersion" to payload.installedVersion.coerceAtLeast(0),
                                "installState" to payload.installState.take(32),
                                "updatedAtEpochMs" to payload.updatedAtEpochMs.coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    }
                }
            }
            PushOpResult.Success(op.opId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val classified = FirestoreErrorHandler.handleFirestoreError(
                exception = e,
                operationType = OperationType.WRITE,
                path = targetPath,
                auth = firebaseEnvironment.firebaseAuth,
            )
            if (classified.isPermanent) {
                PushOpResult.PermanentFailure(op.opId, classified.friendlyMessage)
            } else {
                PushOpResult.RetryableFailure(op.opId, classified.friendlyMessage)
            }
        }
    }

    override suspend fun pullUpdatesSince(
        uid: String,
        sinceEpochMs: Long,
    ): Result<RemotePullSnapshot> {
        val db = requireAuthorizedFirestore(uid)
            ?: return Result.failure(IllegalStateException("Authenticated Firestore session unavailable."))
        val userDoc = db.collection("users").document(uid)
        val cursorFloor = sinceEpochMs.coerceAtLeast(0L)
        return try {
            var maxCursor = cursorFloor

            val prefSnap = userDoc.collection("preferences").document("preferences")
                .get(Source.SERVER).await()
            val prefs = prefSnap.takeIf { it.exists() }?.let { snap ->
                val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                val updatedAt = data.asLong("updatedAtEpochMs")
                if (updatedAt > maxCursor) maxCursor = updatedAt
                SyncPreferencePayload(
                    onboardingCompleted = (data["onboardingCompleted"] as? Boolean) ?: false,
                    selectedExamIds = data.asStringList("selectedExamIds"),
                    dailyQuestionTarget = data.asInt("dailyQuestionTarget", 20),
                    wifiOnlyDownloads = (data["wifiOnlyDownloads"] as? Boolean) ?: true,
                    cloudSyncEnabled = (data["cloudSyncEnabled"] as? Boolean) ?: true,
                    updatedAtEpochMs = updatedAt,
                )
            }

            val bookmarkSnaps = userDoc.collection("bookmarks")
                .whereGreaterThanOrEqualTo("updatedAtEpochMs", cursorFloor)
                .get(Source.SERVER).await()
            val bookmarks = bookmarkSnaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                val questionId = (d["questionId"] as? String) ?: doc.id
                val updatedAt = d.asLong("updatedAtEpochMs")
                if (updatedAt > maxCursor) maxCursor = updatedAt
                SyncBookmarkPayload(
                    questionId = questionId,
                    createdAtEpochMs = d.asLong("createdAtEpochMs", updatedAt),
                    isDeleted = (d["isDeleted"] as? Boolean) ?: false,
                    updatedAtEpochMs = updatedAt,
                )
            }

            val eventSnaps = userDoc.collection("attemptEvents")
                .whereGreaterThanOrEqualTo("updatedAtEpochMs", cursorFloor)
                .get(Source.SERVER).await()
            val attemptEvents = eventSnaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                if ((d["isDevelopmentContent"] as? Boolean) == true) return@mapNotNull null
                val updatedAt = d.asLong("updatedAtEpochMs")
                if (updatedAt > maxCursor) maxCursor = updatedAt
                SyncAttemptEventPayload(
                    eventId = (d["eventId"] as? String) ?: doc.id,
                    sourceType = (d["sourceType"] as? String) ?: return@mapNotNull null,
                    sourceId = (d["sourceId"] as? String) ?: return@mapNotNull null,
                    questionId = (d["questionId"] as? String) ?: return@mapNotNull null,
                    subjectId = (d["subjectId"] as? String) ?: return@mapNotNull null,
                    topicId = (d["topicId"] as? String) ?: return@mapNotNull null,
                    difficulty = (d["difficulty"] as? String) ?: "MEDIUM",
                    selectedOptionId = (d["selectedOptionId"] as? String) ?: return@mapNotNull null,
                    isCorrect = (d["isCorrect"] as? Boolean) ?: false,
                    answeringDurationMs = d.asLong("answeringDurationMs"),
                    answeredAtEpochMs = d.asLong("answeredAtEpochMs"),
                    karachiDateKey = (d["karachiDateKey"] as? String) ?: return@mapNotNull null,
                    isMistakeRevision = (d["isMistakeRevision"] as? Boolean) ?: false,
                    contentVersion = d.asInt("contentVersion", 1),
                    verificationStatusSnapshot = (d["verificationStatusSnapshot"] as? String) ?: "VERIFIED",
                    publicationStatusSnapshot = (d["publicationStatusSnapshot"] as? String) ?: "PUBLISHED",
                    updatedAtEpochMs = updatedAt,
                )
            }

            val sessionSnaps = userDoc.collection("practiceSessions")
                .whereGreaterThanOrEqualTo("updatedAtEpochMs", cursorFloor)
                .get(Source.SERVER).await()
            val practiceSessions = sessionSnaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                if ((d["isDevelopmentContent"] as? Boolean) == true) return@mapNotNull null
                val updatedAt = d.asLong("updatedAtEpochMs")
                if (updatedAt > maxCursor) maxCursor = updatedAt
                SyncPracticeSessionPayload(
                    sessionId = (d["sessionId"] as? String) ?: doc.id,
                    practiceMode = (d["practiceMode"] as? String) ?: return@mapNotNull null,
                    feedbackMode = (d["feedbackMode"] as? String) ?: "IMMEDIATE",
                    title = (d["title"] as? String) ?: return@mapNotNull null,
                    filterTopicId = d["filterTopicId"] as? String,
                    filterExamId = d["filterExamId"] as? String,
                    difficultyFilter = (d["difficultyFilter"] as? String) ?: "ALL",
                    attemptFilter = (d["attemptFilter"] as? String) ?: "ALL",
                    status = (d["status"] as? String) ?: "COMPLETED",
                    totalQuestions = d.asInt("totalQuestions"),
                    correctCount = d.asInt("correctCount"),
                    wrongCount = d.asInt("wrongCount"),
                    unansweredCount = d.asInt("unansweredCount"),
                    startedAtEpochMs = d.asLong("startedAtEpochMs"),
                    completedAtEpochMs = (d["completedAtEpochMs"] as? Number)?.toLong(),
                    accumulatedTimeMs = d.asLong("accumulatedTimeMs"),
                    lastActiveAtEpochMs = d.asLong("lastActiveAtEpochMs"),
                    challengeDateKey = d["challengeDateKey"] as? String,
                    updatedAtEpochMs = updatedAt,
                )
            }

            val mockSnaps = userDoc.collection("mockAttempts")
                .whereGreaterThanOrEqualTo("updatedAtEpochMs", cursorFloor)
                .get(Source.SERVER).await()
            val mockAttempts = mockSnaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                if ((d["isDevelopmentSimulation"] as? Boolean) == true) return@mapNotNull null
                val updatedAt = d.asLong("updatedAtEpochMs")
                if (updatedAt > maxCursor) maxCursor = updatedAt
                SyncMockAttemptPayload(
                    attemptId = (d["attemptId"] as? String) ?: doc.id,
                    blueprintId = d["blueprintId"] as? String,
                    blueprintType = (d["blueprintType"] as? String) ?: return@mapNotNull null,
                    verificationStatus = (d["verificationStatus"] as? String) ?: return@mapNotNull null,
                    examId = d["examId"] as? String,
                    authorityId = d["authorityId"] as? String,
                    titleSnapshot = (d["titleSnapshot"] as? String) ?: return@mapNotNull null,
                    durationSecondsSnapshot = d.asInt("durationSecondsSnapshot", 60),
                    totalQuestionsSnapshot = d.asInt("totalQuestionsSnapshot", 1),
                    positiveMarksSnapshot = (d["positiveMarksSnapshot"] as? String) ?: "1",
                    negativeMarksSnapshot = (d["negativeMarksSnapshot"] as? String) ?: "0",
                    unattemptedMarksSnapshot = (d["unattemptedMarksSnapshot"] as? String) ?: "0",
                    passingPercentageSnapshot = d["passingPercentageSnapshot"] as? String,
                    status = (d["status"] as? String) ?: "SUBMITTED",
                    submittedAtEpochMs = (d["submittedAtEpochMs"] as? Number)?.toLong(),
                    timeUsedSeconds = d.asInt("timeUsedSeconds"),
                    clockAnomalyDetected = (d["clockAnomalyDetected"] as? Boolean) ?: false,
                    rawScore = d["rawScore"] as? String,
                    maxScore = d["maxScore"] as? String,
                    percentageScore = d["percentageScore"] as? String,
                    correctCount = d.asInt("correctCount"),
                    incorrectCount = d.asInt("incorrectCount"),
                    unansweredCount = d.asInt("unansweredCount"),
                    createdAtEpochMs = d.asLong("createdAtEpochMs"),
                    updatedAtEpochMs = updatedAt,
                )
            }

            val challengeSnaps = userDoc.collection("dailyChallenges")
                .whereGreaterThanOrEqualTo("updatedAtEpochMs", cursorFloor)
                .get(Source.SERVER).await()
            val dailyChallenges = challengeSnaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                if ((d["isDevelopmentContent"] as? Boolean) == true) return@mapNotNull null
                val updatedAt = d.asLong("updatedAtEpochMs")
                if (updatedAt > maxCursor) maxCursor = updatedAt
                SyncDailyChallengePayload(
                    dateKey = (d["dateKey"] as? String) ?: doc.id,
                    challengeId = (d["challengeId"] as? String) ?: return@mapNotNull null,
                    questionCount = d.asInt("questionCount"),
                    status = (d["status"] as? String) ?: "NOT_STARTED",
                    correctCount = d.asInt("correctCount"),
                    wrongCount = d.asInt("wrongCount"),
                    unansweredCount = d.asInt("unansweredCount"),
                    durationMs = d.asLong("durationMs"),
                    createdAtEpochMs = d.asLong("createdAtEpochMs"),
                    startedAtEpochMs = (d["startedAtEpochMs"] as? Number)?.toLong(),
                    completedAtEpochMs = (d["completedAtEpochMs"] as? Number)?.toLong(),
                    questionIds = d.asStringList("questionIds"),
                    updatedAtEpochMs = updatedAt,
                )
            }

            val reportSnaps = userDoc.collection("questionReports")
                .whereGreaterThanOrEqualTo("updatedAtEpochMs", cursorFloor)
                .get(Source.SERVER).await()
            val questionReports = reportSnaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                val updatedAt = d.asLong("updatedAtEpochMs")
                if (updatedAt > maxCursor) maxCursor = updatedAt
                SyncQuestionReportPayload(
                    reportId = (d["reportId"] as? String) ?: doc.id,
                    questionId = (d["questionId"] as? String) ?: return@mapNotNull null,
                    contentVersion = d.asInt("contentVersion", 1),
                    reportType = (d["reportType"] as? String) ?: "OTHER",
                    details = (d["details"] as? String) ?: "",
                    createdAtEpochMs = d.asLong("createdAtEpochMs"),
                    updatedAtEpochMs = updatedAt,
                )
            }

            val packSnaps = userDoc.collection("installedPackStates")
                .whereGreaterThanOrEqualTo("updatedAtEpochMs", cursorFloor)
                .get(Source.SERVER).await()
            val packStates = packSnaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                val updatedAt = d.asLong("updatedAtEpochMs")
                if (updatedAt > maxCursor) maxCursor = updatedAt
                RemoteInstalledPackStateDto(
                    packId = (d["packId"] as? String) ?: doc.id,
                    installedVersion = d.asInt("installedVersion"),
                    installState = (d["installState"] as? String) ?: "INSTALLED",
                    updatedAtEpochMs = updatedAt,
                )
            }

            Result.success(
                RemotePullSnapshot(
                    preferences = prefs,
                    bookmarks = bookmarks,
                    attemptEvents = attemptEvents,
                    practiceSessions = practiceSessions,
                    mockAttempts = mockAttempts,
                    dailyChallenges = dailyChallenges,
                    questionReports = questionReports,
                    installedPackStates = packStates,
                    maxCursorEpochMs = maxCursor,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val classified = FirestoreErrorHandler.handleFirestoreError(
                exception = e,
                operationType = OperationType.LIST,
                path = "users/$uid",
                auth = firebaseEnvironment.firebaseAuth,
            )
            Result.failure(IllegalStateException(classified.friendlyMessage, e))
        }
    }

    override suspend fun deleteAllUserCloudData(uid: String): Result<Unit> {
        val db = requireAuthorizedFirestore(uid)
            ?: return Result.failure(IllegalStateException("Authenticated Firestore session unavailable."))
        val userDoc = db.collection("users").document(uid)
        val subcollections = listOf(
            "preferences",
            "bookmarks",
            "attemptEvents",
            "practiceSessions",
            "mockAttempts",
            "dailyChallenges",
            "questionReports",
            "installedPackStates",
        )
        return try {
            for (subcollection in subcollections) {
                deleteCollectionInBatches(db = db, userDoc = userDoc, subcollection = subcollection)
            }
            userDoc.delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val classified = FirestoreErrorHandler.handleFirestoreError(
                exception = e,
                operationType = OperationType.DELETE,
                path = "users/$uid",
                auth = firebaseEnvironment.firebaseAuth,
            )
            Result.failure(IllegalStateException(classified.friendlyMessage, e))
        }
    }

    override suspend fun fetchPublicContentPacks(): Result<List<RemotePublicPackDescriptor>> {
        val db = firebaseEnvironment.firestore
            ?: return Result.failure(IllegalStateException("Firestore unavailable."))
        return try {
            val snaps = db.collection("contentPacks").get(Source.SERVER).await()
            val list = snaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                val isFree = (d["isFree"] as? Boolean) ?: false
                if (!isFree) return@mapNotNull null
                val packId = (d["packId"] as? String) ?: doc.id
                val title = (d["title"] as? String) ?: return@mapNotNull null
                val downloadUrl = (d["downloadUrl"] as? String) ?: return@mapNotNull null
                val sha256 = (d["sha256"] as? String) ?: return@mapNotNull null
                val rawType = (d["packType"] as? String) ?: ContentPackType.QUESTIONS.name
                val packType = enumValues<ContentPackType>().firstOrNull { it.name == rawType }
                    ?: ContentPackType.QUESTIONS
                RemotePublicPackDescriptor(
                    packId = packId,
                    title = title,
                    description = (d["description"] as? String) ?: "",
                    packType = packType,
                    isFree = true,
                    latestVersion = d.asInt("latestVersion", 1),
                    downloadUrl = downloadUrl,
                    sha256 = sha256,
                    sizeBytes = d.asLong("sizeBytes", 0L),
                    questionCount = d.asInt("questionCount", 0),
                    blueprintCount = d.asInt("blueprintCount", 0),
                )
            }
            Result.success(list)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val classified = FirestoreErrorHandler.handleFirestoreError(
                exception = e,
                operationType = OperationType.LIST,
                path = "contentPacks",
                auth = firebaseEnvironment.firebaseAuth,
            )
            Result.failure(IllegalStateException(classified.friendlyMessage, e))
        }
    }

    override suspend fun fetchUserEntitlements(uid: String): Result<List<RemoteEntitlementDto>> {
        val db = requireAuthorizedFirestore(uid)
            ?: return Result.failure(IllegalStateException("Authenticated Firestore session unavailable."))
        return try {
            val snaps = db.collection("users").document(uid)
                .collection("entitlements")
                .get(Source.SERVER)
                .await()
            val list = snaps.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                val entitlementId = (d["entitlementId"] as? String) ?: doc.id
                val productId = (d["productId"] as? String) ?: return@mapNotNull null
                val tier = (d["tier"] as? String)
                    ?: (d["entitlementType"] as? String)
                    ?: "FREE"
                val status = (d["status"] as? String) ?: "UNVERIFIED_PENDING_BACKEND"
                val verificationSource = (d["verificationSource"] as? String) ?: "UNVERIFIED_CLIENT_CLAIM"
                val updatedAtMs = d.asLong("updatedAtEpochMs", 0L)
                val verifiedAtMs = d.asLong("verifiedAtEpochMs", updatedAtMs)
                RemoteEntitlementDto(
                    entitlementId = entitlementId,
                    productId = productId,
                    tier = tier,
                    status = status,
                    verificationSource = verificationSource,
                    expiresAtEpochMs = (d["expiresAtEpochMs"] as? Number)?.toLong(),
                    offlineGraceUntilEpochMs = (d["offlineGraceUntilEpochMs"] as? Number)?.toLong(),
                    verifiedAtEpochMs = verifiedAtMs,
                    updatedAtEpochMs = updatedAtMs,
                )
            }
            Result.success(list)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val classified = FirestoreErrorHandler.handleFirestoreError(
                exception = e,
                operationType = OperationType.LIST,
                path = "users/$uid/entitlements",
                auth = firebaseEnvironment.firebaseAuth,
            )
            Result.failure(IllegalStateException(classified.friendlyMessage, e))
        }
    }

    private suspend fun deleteCollectionInBatches(
        db: FirebaseFirestore,
        userDoc: DocumentReference,
        subcollection: String,
    ) {
        val colRef = userDoc.collection(subcollection)
        while (true) {
            val snapshot = colRef.limit(MAX_DELETE_BATCH).get(Source.SERVER).await()
            if (snapshot.isEmpty) break
            val batch = db.batch()
            snapshot.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            if (snapshot.size() < MAX_DELETE_BATCH) break
        }
    }

    private fun Map<String, Any?>.asLong(key: String, defaultValue: Long = 0L): Long =
        (this[key] as? Number)?.toLong() ?: defaultValue

    private fun Map<String, Any?>.asInt(key: String, defaultValue: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: defaultValue

    private fun Map<String, Any?>.asStringList(key: String): List<String> =
        (this[key] as? List<*>)?.filterIsInstance<String>().orEmpty()

    companion object {
        private const val MAX_DELETE_BATCH = 400L
    }
}
