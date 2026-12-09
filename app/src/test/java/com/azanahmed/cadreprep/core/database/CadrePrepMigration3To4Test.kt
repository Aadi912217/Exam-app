package com.azanahmed.cadreprep.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.database.entity.AccountPreferenceEntity
import com.azanahmed.cadreprep.core.database.entity.BookmarkEntity
import com.azanahmed.cadreprep.core.database.entity.ContentPackEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.database.entity.PendingSyncOpEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionSnapshotEntity
import com.azanahmed.cadreprep.core.database.entity.SyncStateEntity
import com.azanahmed.cadreprep.core.database.entity.UserProgressEntity
import com.azanahmed.cadreprep.core.database.migration.DatabaseMigrations
import com.azanahmed.cadreprep.core.model.ContentPackInstallState
import com.azanahmed.cadreprep.core.model.ContentPackType
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.MergeStatus
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.SyncEntityType
import com.azanahmed.cadreprep.core.model.SyncOpStatus
import com.azanahmed.cadreprep.core.model.SyncOperationType
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CadrePrepMigration3To4Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private var openDb: CadrePrepDatabase? = null

    @After
    fun tearDown() {
        openDb?.close()
        openDb = null
    }

    private fun locateSchemaV3File(): File {
        val relativeFromApp = File("schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/3.json")
        if (relativeFromApp.exists()) return relativeFromApp
        val relativeFromRoot = File("app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/3.json")
        if (relativeFromRoot.exists()) return relativeFromRoot
        error("Could not locate Room schema 3.json from working directory ${File(".").absolutePath}")
    }

    @Test
    fun `migration 3 to 4 preserves Phase 1 to 4 data backfills guest_local and creates Phase 5 tables`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(tempFolder.newFolder(), "cadreprep_mig34_test.db")

        // 1. Build a true v3 SQLite database directly from exported Room schema 3.json
        val schemaJson = Json.parseToJsonElement(locateSchemaV3File().readText()).jsonObject
        val databaseObj = schemaJson["database"]!!.jsonObject
        val entities = databaseObj["entities"]!!.jsonArray
        val setupQueries = databaseObj["setupQueries"]!!.jsonArray

        val v3Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(3) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            entities.forEach { entityElement ->
                                val obj = entityElement.jsonObject
                                val tableName = obj["tableName"]!!.jsonPrimitive.content
                                val createSql = obj["createSql"]!!.jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", tableName)
                                db.execSQL(createSql)
                                obj["indices"]?.jsonArray?.forEach { idxElement ->
                                    val idxSql = idxElement.jsonObject["createSql"]!!.jsonPrimitive.content
                                        .replace("\${TABLE_NAME}", tableName)
                                    db.execSQL(idxSql)
                                }
                            }
                            setupQueries.forEach { q ->
                                db.execSQL(q.jsonPrimitive.content)
                            }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )

        val v3Db = v3Helper.writableDatabase
        v3Db.beginTransaction()
        try {
            v3Db.execSQL(
                "INSERT INTO examination_authorities VALUES ('fpsc', 'FPSC', 'Federal Public Service Commission', 'FEDERAL_CIVIL_SERVICE', 'Federal Commission', 1, 'Federal recruiting commission', 'Pending notice', 1)",
            )
            v3Db.execSQL(
                "INSERT INTO exams VALUES ('fpsc_one_paper', 'fpsc', 'One-Paper Screening', 'BPS-16/17', 'Graduates', 'General MCQ screening', 'UNVERIFIED_PENDING_OFFICIAL_SOURCE', 'https://www.fpsc.gov.pk/', 1)",
            )
            v3Db.execSQL(
                "INSERT INTO subjects VALUES ('pak_studies', 'Pakistan Studies', 'History and constitution', 1, 0, 1)",
            )
            v3Db.execSQL(
                "INSERT INTO topics VALUES ('pak_geo', 'pak_studies', 'Geography', 'Landforms and rivers', 1, 1)",
            )
            v3Db.execSQL(
                "INSERT INTO questions VALUES ('q_mig34_1', 'Which mountain range hosts K2?', 'a', 'Karakoram hosts K2.', 'Himalayas and Hindu Kush are distinct ranges.', 'pak_studies', 'pak_geo', 'EASY', 'en', 'Survey of Pakistan', 'Geography Atlas', NULL, 'VERIFIED', 'PUBLISHED', 1, 1760000000000, 1760000000000, NULL, NULL, NULL, 'prod_pack_1', 'hash_mig34_1')",
            )
            v3Db.execSQL("INSERT INTO question_options VALUES ('q_mig34_1', 'a', 'A', 'Karakoram', 0)")
            v3Db.execSQL("INSERT INTO question_options VALUES ('q_mig34_1', 'b', 'B', 'Hindu Kush', 1)")
            v3Db.execSQL(
                "INSERT INTO installed_content_metadata VALUES ('question_pack_prod', 1, 'seed/prod.json', 1760000000000, 1)",
            )
            v3Db.execSQL(
                "INSERT INTO practice_sessions VALUES ('sess_mig34_1', 'SUBJECT', 'IMMEDIATE', 'Pakistan Studies Drill', NULL, NULL, 'MIXED', 'ALL', 0, 'COMPLETED', 1, 1, 0, 0, 1760000000000, 1760000060000, 60000, 1760000060000, NULL)",
            )
            v3Db.execSQL("INSERT INTO practice_session_questions VALUES ('sess_mig34_1', 0, 'q_mig34_1')")
            v3Db.execSQL("INSERT INTO practice_answers VALUES ('sess_mig34_1', 'q_mig34_1', 'a', 1, 5000, 1760000050000)")
            v3Db.execSQL("INSERT INTO bookmarks VALUES ('q_mig34_1', 1760000070000)")
            v3Db.execSQL("INSERT INTO question_reports VALUES ('rep_mig34_1', 'q_mig34_1', 1, 'TYPO_GRAMMAR', 'Check wording', 1760000080000, 'QUEUED_LOCAL')")
            v3Db.execSQL(
                "INSERT INTO mock_blueprints VALUES ('bp_mig34_1', 'fpsc_one_paper', 'fpsc', 'Verified Sample Mock', 'Desc', 'CUSTOM_SIMULATION', 'UNVERIFIED', 'PUBLISHED', 600, 1, '1.00', '0.25', '0', NULL, 1, 1, 0, 1, 'Rules', 1, 1760000000000, 1760000000000)",
            )
            v3Db.execSQL(
                "INSERT INTO mock_exam_attempts VALUES ('att_mig34_1', 'bp_mig34_1', 'CUSTOM_SIMULATION', 'UNVERIFIED', 'fpsc_one_paper', 'fpsc', 'Mock Snapshot', 600, 1, '1.00', '0.25', '0', NULL, 1, 0, NULL, 'SUBMITTED', 0, 1760000100000, 10000, 1, 1760000700000, 500000, 110000, 1760000200000, 1760000200000, 100, 0, NULL, 0, '1.00', '1.00', '100.00', 1, 0, 0, 1760000100000)",
            )
            v3Db.execSQL("INSERT INTO mock_attempt_sections VALUES ('att_mig34_1', 'sec_1', 0, 'General', 1, '1.00', '0.25', '0')")
            v3Db.execSQL("INSERT INTO mock_attempt_questions VALUES ('att_mig34_1', 0, 0, 'General', 'q_mig34_1')")
            v3Db.execSQL("INSERT INTO mock_attempt_answers VALUES ('att_mig34_1', 'q_mig34_1', 'a', 0, 1, 8000, 1760000150000)")
            v3Db.execSQL(
                "INSERT INTO question_attempt_events VALUES ('PRACTICE:sess_mig34_1:q_mig34_1', 'PRACTICE', 'sess_mig34_1', 'q_mig34_1', 'pak_studies', 'pak_geo', 'EASY', 'a', 1, 5000, 1760000050000, '2025-10-09', 0, 0, 'VERIFIED', 'PUBLISHED')",
            )
            v3Db.execSQL(
                "INSERT INTO user_progress VALUES ('q_mig34_1', 'pak_studies', 'pak_geo', 1, 1, 0, 1760000050000, 5000, 5000, 0, 0, 1, NULL, NULL, 0)",
            )
            v3Db.execSQL(
                "INSERT INTO daily_challenges VALUES ('2025-10-09', 'dc_2025-10-09', 0, 1, 'sess_mig34_1', 'COMPLETED', 1, 0, 0, 5000, 1760000000000, 1760000010000, 1760000060000)",
            )
            v3Db.execSQL("INSERT INTO daily_challenge_questions VALUES ('2025-10-09', 0, 'q_mig34_1')")
            v3Db.setTransactionSuccessful()
        } finally {
            v3Db.endTransaction()
        }
        v3Helper.close()

        // 2. Open with Room using ALL_MIGRATIONS (migrates v3 -> v4 -> v5 and triggers strict onValidateSchema)
        val migratedDb = Room.databaseBuilder(context, CadrePrepDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        openDb = migratedDb

        // Force open + verify foreign keys clean
        migratedDb.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { cursor ->
            assertEquals("Expected 0 foreign key violations after MIGRATION_3_4", 0, cursor.count)
        }

        // 3. Verify seeded guest profile & sync_state
        val guestProfile = migratedDb.accountDao().getProfile(OwnerScope.GUEST_OWNER_ID)
        assertNotNull(guestProfile)
        assertTrue(guestProfile!!.isGuest)
        assertTrue(guestProfile.isActive)
        val guestSyncState = migratedDb.syncDao().getSyncState(OwnerScope.GUEST_OWNER_ID)
        assertNotNull(guestSyncState)

        // 4. Verify all Phase 1-4 records survived and were backfilled to guest_local
        val session = migratedDb.practiceDao().getSessionWithRelations("sess_mig34_1")
        assertNotNull(session)
        assertEquals(OwnerScope.GUEST_OWNER_ID, session!!.session.ownerId)
        assertEquals(1760000060000L, session.session.updatedAtEpochMs)

        val mockAttempt = migratedDb.mockExamDao().getAttemptEntity("att_mig34_1")
        assertNotNull(mockAttempt)
        assertEquals(OwnerScope.GUEST_OWNER_ID, mockAttempt!!.ownerId)
        assertEquals("1.00", mockAttempt.rawScore)

        assertTrue(migratedDb.interactionDao().isBookmarked("q_mig34_1", OwnerScope.GUEST_OWNER_ID))
        val guestReports = migratedDb.interactionDao().getReportsForOwner(OwnerScope.GUEST_OWNER_ID)
        assertEquals(1, guestReports.size)
        assertEquals(OwnerScope.GUEST_OWNER_ID, guestReports.first().ownerId)

        val guestEvents = migratedDb.progressDao().getAttemptEventsForOwner(OwnerScope.GUEST_OWNER_ID)
        assertEquals(1, guestEvents.size)
        assertEquals(1, guestEvents.first().contentVersion)

        val guestProgress = migratedDb.progressDao().getUserProgress("q_mig34_1", OwnerScope.GUEST_OWNER_ID)
        assertNotNull(guestProgress)
        assertEquals(1, guestProgress!!.correctCount)

        val guestDc = migratedDb.dailyChallengeDao().getChallengeEntity("2025-10-09", OwnerScope.GUEST_OWNER_ID)
        assertNotNull(guestDc)
        assertEquals(DailyChallengeStatus.COMPLETED, guestDc!!.status)
        val guestDcQuestions = migratedDb.dailyChallengeDao().getChallengeQuestionEntities("2025-10-09", OwnerScope.GUEST_OWNER_ID)
        assertEquals(1, guestDcQuestions.size)

        // 5. Verify multi-owner composite keys isolate a Google account from guest_local
        val aliceOwnerId = OwnerScope.forFirebaseUid("alice_uid")
        migratedDb.accountDao().upsertProfile(
            LocalAccountProfileEntity(
                ownerId = aliceOwnerId,
                firebaseUid = "alice_uid",
                displayName = "Alice Candidate",
                email = "alice@example.com",
                photoUrl = null,
                isGuest = false,
                isActive = false,
                lastSignedInEpochMs = 1760000900000L,
                lastSyncedEpochMs = null,
                createdAtEpochMs = 1760000900000L,
                updatedAtEpochMs = 1760000900000L,
            ),
        )
        migratedDb.accountDao().upsertPreferences(
            AccountPreferenceEntity(
                ownerId = aliceOwnerId,
                onboardingCompleted = true,
                selectedExamIdsCsv = "fpsc",
                dailyQuestionTarget = 20,
                wifiOnlyDownloads = true,
                cloudSyncEnabled = true,
                updatedAtEpochMs = 1760000900000L,
            ),
        )
        assertFalse(migratedDb.interactionDao().isBookmarked("q_mig34_1", aliceOwnerId))
        migratedDb.interactionDao().upsertBookmark(
            BookmarkEntity(
                ownerId = aliceOwnerId,
                questionId = "q_mig34_1",
                createdAtEpochMs = 1760000900000L,
                isDeleted = false,
                updatedAtEpochMs = 1760000900000L,
            ),
        )
        assertTrue(migratedDb.interactionDao().isBookmarked("q_mig34_1", aliceOwnerId))

        migratedDb.progressDao().upsertUserProgress(
            UserProgressEntity(
                ownerId = aliceOwnerId,
                questionId = "q_mig34_1",
                subjectId = "pak_studies",
                topicId = "pak_geo",
                totalAttempts = 1,
                correctCount = 0,
                incorrectCount = 1,
                lastAttemptedAtEpochMs = 1760000900000L,
                totalDurationMs = 4000L,
                avgDurationMs = 4000L,
                needsRevision = true,
                consecutiveCorrectRevision = 0,
                lastCorrect = false,
                lastIncorrectAtEpochMs = 1760000900000L,
                masteredAtEpochMs = null,
                isDevelopmentContent = false,
            ),
        )
        // Guest progress must remain completely unchanged
        assertEquals(1, migratedDb.progressDao().getUserProgress("q_mig34_1", OwnerScope.GUEST_OWNER_ID)!!.correctCount)
        assertEquals(1, migratedDb.progressDao().getUserProgress("q_mig34_1", aliceOwnerId)!!.incorrectCount)

        migratedDb.dailyChallengeDao().insertChallengeWithQuestions(
            challenge = DailyChallengeEntity(
                ownerId = aliceOwnerId,
                dateKey = "2025-10-09",
                challengeId = "dc_alice_2025-10-09",
                isDevelopmentContent = false,
                questionCount = 1,
                practiceSessionId = null,
                status = DailyChallengeStatus.NOT_STARTED,
                correctCount = 0,
                wrongCount = 0,
                unansweredCount = 1,
                durationMs = 0L,
                createdAtEpochMs = 1760000900000L,
                startedAtEpochMs = null,
                completedAtEpochMs = null,
                updatedAtEpochMs = 1760000900000L,
            ),
            questions = listOf(
                DailyChallengeQuestionEntity(
                    ownerId = aliceOwnerId,
                    dateKey = "2025-10-09",
                    orderIndex = 0,
                    questionId = "q_mig34_1",
                ),
            ),
        )
        assertEquals(DailyChallengeStatus.COMPLETED, migratedDb.dailyChallengeDao().getChallengeEntity("2025-10-09", OwnerScope.GUEST_OWNER_ID)!!.status)
        assertEquals(DailyChallengeStatus.NOT_STARTED, migratedDb.dailyChallengeDao().getChallengeEntity("2025-10-09", aliceOwnerId)!!.status)

        // 6. Verify content_packs, question_snapshots, sync_state & pending_sync_ops unique index
        migratedDb.contentPackDao().upsertPack(
            ContentPackEntity(
                packId = "pack_test_1",
                title = "Sample Pack",
                description = "Desc",
                packType = ContentPackType.QUESTIONS,
                isFree = true,
                remoteLatestVersion = 1,
                installedVersion = 0,
                downloadUrl = "https://example.com/pack.json.gz",
                sha256 = "abc",
                sizeBytes = 1024L,
                questionCount = 10,
                blueprintCount = 0,
                installState = ContentPackInstallState.AVAILABLE,
                progressPercent = 0,
                localFilePath = null,
                lastError = null,
                installedAtEpochMs = null,
                updatedAtEpochMs = 1760000900000L,
            ),
        )
        assertEquals(1, migratedDb.contentPackDao().observeAllPacks().first().size)

        migratedDb.contentPackDao().insertQuestionSnapshots(
            listOf(
                QuestionSnapshotEntity(
                    questionId = "q_mig34_1",
                    contentVersion = 1,
                    packId = "prod_pack_1",
                    statement = "Which mountain range hosts K2?",
                    optionsJson = "[]",
                    correctOptionId = "a",
                    explanation = "Karakoram hosts K2.",
                    distractorExplanation = "Others do not.",
                    subjectId = "pak_studies",
                    topicId = "pak_geo",
                    difficulty = "EASY",
                    sourceReference = "Survey of Pakistan",
                    sourceTitle = "Geography Atlas",
                    sourceLocation = null,
                    verificationStatus = "VERIFIED",
                    publicationStatus = "PUBLISHED",
                    capturedAtEpochMs = 1760000900000L,
                ),
            ),
        )
        assertNotNull(migratedDb.contentPackDao().getSnapshot("q_mig34_1", 1))

        migratedDb.syncDao().upsertSyncState(
            SyncStateEntity(
                ownerId = aliceOwnerId,
                mergeStatus = MergeStatus.COMPLETED,
                updatedAtEpochMs = 1760000900000L,
            ),
        )
        migratedDb.syncDao().upsertPendingOp(
            PendingSyncOpEntity(
                opId = "op_1",
                ownerId = aliceOwnerId,
                entityType = SyncEntityType.BOOKMARK,
                entityId = "q_mig34_1",
                operationType = SyncOperationType.UPSERT,
                payloadJson = "{}",
                idempotencyKey = "k1",
                status = SyncOpStatus.PENDING,
                retryCount = 0,
                lastError = null,
                createdAtEpochMs = 1760000900000L,
                updatedAtEpochMs = 1760000900000L,
                nextRetryAtEpochMs = 0L,
            ),
        )
        var duplicateOutboxRejected = false
        try {
            migratedDb.openHelper.writableDatabase.execSQL(
                "INSERT INTO pending_sync_ops VALUES ('op_2', '$aliceOwnerId', 'BOOKMARK', 'q_mig34_1', 'UPSERT', '{}', 'k2', 'PENDING', 0, NULL, 1760000900000, 1760000900000, 0)",
            )
        } catch (_: SQLiteConstraintException) {
            duplicateOutboxRejected = true
        }
        assertTrue("Unique index idx_pso_owner_entity_unique must reject duplicate owner+entity op", duplicateOutboxRejected)
    }
}
