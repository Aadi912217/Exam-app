package com.azanahmed.cadreprep.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.database.entity.UserProgressEntity
import com.azanahmed.cadreprep.core.database.migration.DatabaseMigrations
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CadrePrepMigration2To3Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private var openDb: CadrePrepDatabase? = null

    @After
    fun tearDown() {
        openDb?.close()
        openDb = null
    }

    private fun locateSchemaV2File(): File {
        val relativeFromApp = File("schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/2.json")
        if (relativeFromApp.exists()) return relativeFromApp
        val relativeFromRoot = File("app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/2.json")
        if (relativeFromRoot.exists()) return relativeFromRoot
        error("Could not locate Room schema 2.json from working directory ${File(".").absolutePath}")
    }

    @Test
    fun `migration 2 to 3 preserves Phase 1 to 3 data adds Phase 4 schema and passes foreign key check`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(tempFolder.newFolder(), "cadreprep_mig23_test.db")

        // 1. Build a true v2 SQLite database directly from exported Room schema 2.json
        val schemaJson = Json.parseToJsonElement(locateSchemaV2File().readText()).jsonObject
        val databaseObj = schemaJson["database"]!!.jsonObject
        val entities = databaseObj["entities"]!!.jsonArray
        val setupQueries = databaseObj["setupQueries"]!!.jsonArray

        val v2Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(2) {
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

        val v2Db = v2Helper.writableDatabase
        v2Db.beginTransaction()
        try {
            v2Db.execSQL(
                "INSERT INTO examination_authorities VALUES ('fpsc', 'FPSC', 'Federal Public Service Commission', 'FEDERAL_CIVIL_SERVICE', 'Federal Commission', 1, 'Federal recruiting commission', 'Pending notice', 1)",
            )
            v2Db.execSQL(
                "INSERT INTO exams VALUES ('fpsc_one_paper', 'fpsc', 'One-Paper Screening', 'BPS-16/17', 'Graduates', 'General MCQ screening', 'UNVERIFIED_PENDING_OFFICIAL_SOURCE', 'https://www.fpsc.gov.pk/', 1)",
            )
            v2Db.execSQL(
                "INSERT INTO subjects VALUES ('pak_studies', 'Pakistan Studies', 'History and constitution', 1, 0, 1)",
            )
            v2Db.execSQL(
                "INSERT INTO topics VALUES ('pak_geo', 'pak_studies', 'Geography', 'Landforms and rivers', 1, 1)",
            )
            v2Db.execSQL(
                "INSERT INTO questions VALUES ('q_mig23_1', 'Which is the highest peak of Pakistan?', 'a', 'K2 is the highest peak in Pakistan.', 'Nanga Parbat is second.', 'pak_studies', 'pak_geo', 'EASY', 'en', 'Survey of Pakistan', 'Geography Atlas', NULL, 'VERIFIED', 'PUBLISHED', 1, 1760000000000, 1760000000000, NULL, NULL, NULL, 'prod_test', 'hash_mig23_1')",
            )
            v2Db.execSQL("INSERT INTO question_options VALUES ('q_mig23_1', 'a', 'A', 'K2', 0)")
            v2Db.execSQL("INSERT INTO question_options VALUES ('q_mig23_1', 'b', 'B', 'Tirich Mir', 1)")
            v2Db.execSQL(
                "INSERT INTO practice_sessions VALUES ('sess_mig23_1', 'SUBJECT', 'IMMEDIATE', 'Pakistan Studies Drill', NULL, NULL, 'MIXED', 'ALL', 0, 'COMPLETED', 1, 1, 0, 0, 1760000000000, 1760000060000, 60000, 1760000060000)",
            )
            v2Db.execSQL("INSERT INTO practice_session_questions VALUES ('sess_mig23_1', 0, 'q_mig23_1')")
            v2Db.execSQL("INSERT INTO practice_answers VALUES ('sess_mig23_1', 'q_mig23_1', 'a', 1, 5000, 1760000050000)")
            v2Db.execSQL("INSERT INTO bookmarks VALUES ('q_mig23_1', 1760000070000)")
            v2Db.execSQL("INSERT INTO question_reports VALUES ('rep_mig23_1', 'q_mig23_1', 1, 'TYPO_GRAMMAR', 'Check wording', 1760000080000, 'QUEUED_LOCAL')")
            v2Db.execSQL(
                "INSERT INTO mock_blueprints VALUES ('bp_mig23_1', 'fpsc_one_paper', 'fpsc', 'Verified FPSC Sample', 'Desc', 'CUSTOM_SIMULATION', 'UNVERIFIED', 'PUBLISHED', 600, 1, '1.00', '0.25', '0', NULL, 1, 1, 0, 1, 'Rules', 1, 1760000000000, 1760000000000)",
            )
            v2Db.execSQL(
                "INSERT INTO mock_exam_attempts VALUES ('att_mig23_1', 'bp_mig23_1', 'CUSTOM_SIMULATION', 'UNVERIFIED', 'fpsc_one_paper', 'fpsc', 'Mock Snapshot', 600, 1, '1.00', '0.25', '0', NULL, 1, 0, NULL, 'SUBMITTED', 0, 1760000100000, 10000, 1, 1760000700000, 500000, 110000, 1760000200000, 1760000200000, 100, 0, NULL, 0, '1.00', '1.00', '100.00', 1, 0, 0, 1760000100000)",
            )
            v2Db.execSQL("INSERT INTO mock_attempt_sections VALUES ('att_mig23_1', 'sec_1', 0, 'General', 1, '1.00', '0.25', '0')")
            v2Db.execSQL("INSERT INTO mock_attempt_questions VALUES ('att_mig23_1', 0, 0, 'General', 'q_mig23_1')")
            v2Db.execSQL("INSERT INTO mock_attempt_answers VALUES ('att_mig23_1', 'q_mig23_1', 'a', 0, 1, 8000, 1760000150000)")
            v2Db.setTransactionSuccessful()
        } finally {
            v2Db.endTransaction()
        }
        v2Helper.close()

        // 2. Open with Room using all migrations up to the current schema version (strict schema validation!)
        val migratedDb = Room.databaseBuilder(context, CadrePrepDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        openDb = migratedDb

        // Verify Phase 1-3 records survived
        val session = migratedDb.practiceDao().getSessionWithRelations("sess_mig23_1")
        assertNotNull(session)
        assertNull(session!!.session.challengeDateKey)
        assertEquals(1, session.answers.size)
        assertTrue(migratedDb.interactionDao().isBookmarked("q_mig23_1"))
        val mockAttempt = migratedDb.mockExamDao().getAttemptEntity("att_mig23_1")
        assertNotNull(mockAttempt)
        assertEquals("1.00", mockAttempt!!.rawScore)

        // Verify foreign_key_check is completely clean
        migratedDb.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { cursor ->
            assertEquals("Expected 0 foreign key violations after MIGRATION_2_3", 0, cursor.count)
        }

        // Verify new v3 tables work and enforce unique constraints
        migratedDb.progressDao().upsertAttemptEvent(
            QuestionAttemptEventEntity(
                eventId = "PRACTICE:sess_mig23_1:q_mig23_1",
                sourceType = AttemptSourceType.PRACTICE,
                sourceId = "sess_mig23_1",
                questionId = "q_mig23_1",
                subjectId = "pak_studies",
                topicId = "pak_geo",
                difficulty = Difficulty.EASY,
                selectedOptionId = "a",
                isCorrect = true,
                answeringDurationMs = 5_000L,
                answeredAtEpochMs = 1_760_000_050_000L,
                karachiDateKey = "2025-10-09",
                isMistakeRevision = false,
                isDevelopmentContent = false,
                verificationStatusSnapshot = VerificationStatus.VERIFIED,
                publicationStatusSnapshot = PublicationStatus.PUBLISHED,
            ),
        )
        migratedDb.progressDao().upsertUserProgress(
            UserProgressEntity(
                questionId = "q_mig23_1",
                subjectId = "pak_studies",
                topicId = "pak_geo",
                totalAttempts = 1,
                correctCount = 1,
                incorrectCount = 0,
                lastAttemptedAtEpochMs = 1_760_000_050_000L,
                totalDurationMs = 5_000L,
                avgDurationMs = 5_000L,
                needsRevision = false,
                consecutiveCorrectRevision = 0,
                lastCorrect = true,
                lastIncorrectAtEpochMs = null,
                masteredAtEpochMs = null,
                isDevelopmentContent = false,
            ),
        )
        assertEquals(1, migratedDb.progressDao().getEventsForQuestion("q_mig23_1").size)
        assertNotNull(migratedDb.progressDao().getUserProgress("q_mig23_1"))

        migratedDb.dailyChallengeDao().insertChallengeWithQuestions(
            challenge = DailyChallengeEntity(
                dateKey = "2025-10-09",
                challengeId = "dc_2025-10-09",
                isDevelopmentContent = false,
                questionCount = 1,
                practiceSessionId = null,
                status = DailyChallengeStatus.NOT_STARTED,
                correctCount = 0,
                wrongCount = 0,
                unansweredCount = 1,
                durationMs = 0L,
                createdAtEpochMs = 1_760_000_000_000L,
                startedAtEpochMs = null,
                completedAtEpochMs = null,
            ),
            questions = listOf(
                DailyChallengeQuestionEntity(
                    dateKey = "2025-10-09",
                    orderIndex = 0,
                    questionId = "q_mig23_1",
                ),
            ),
        )
        val loadedDc = migratedDb.dailyChallengeDao().observeChallengeWithQuestions("2025-10-09").first()
        assertNotNull(loadedDc)
        assertEquals(1, loadedDc!!.questions.size)

        // Unique index on (owner_id, source_type, source_id, question_id) must reject duplicate source-question with different eventId
        var duplicateSourceRejected = false
        try {
            migratedDb.openHelper.writableDatabase.execSQL(
                """
                INSERT INTO question_attempt_events (
                    event_id, source_type, source_id, question_id, subject_id, topic_id,
                    difficulty, selected_option_id, is_correct, answering_duration_ms,
                    answered_at_epoch_ms, karachi_date_key, is_mistake_revision, is_development_content,
                    verification_status_snapshot, publication_status_snapshot
                ) VALUES (
                    'different_id', 'PRACTICE', 'sess_mig23_1', 'q_mig23_1', 'pak_studies', 'pak_geo',
                    'EASY', 'a', 1, 4000, 1760000051000, '2025-10-09', 0, 0, 'VERIFIED', 'PUBLISHED'
                )
                """.trimIndent(),
            )
        } catch (_: SQLiteConstraintException) {
            duplicateSourceRejected = true
        }
        assertTrue("Unique index idx_qae_unique_source_question must reject duplicate event", duplicateSourceRejected)
    }
}
