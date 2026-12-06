package com.azanahmed.cadreprep.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.core.database.entity.MockAttemptQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptSectionEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintEntity
import com.azanahmed.cadreprep.core.database.entity.MockExamAttemptEntity
import com.azanahmed.cadreprep.core.database.migration.DatabaseMigrations
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintPublicationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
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
class CadrePrepMigration1To2Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private var openDb: CadrePrepDatabase? = null

    @After
    fun tearDown() {
        openDb?.close()
        openDb = null
    }

    private fun locateSchemaV1File(): File {
        val relativeFromApp = File("schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/1.json")
        if (relativeFromApp.exists()) return relativeFromApp
        val relativeFromRoot = File("app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/1.json")
        if (relativeFromRoot.exists()) return relativeFromRoot
        error("Could not locate Room schema 1.json from working directory ${File(".").absolutePath}")
    }

    @Test
    fun `migration 1 to 2 preserves all Phase 1 and 2 data and passes strict schema validation`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(tempFolder.newFolder(), "cadreprep_mig_test.db")

        // 1. Build a true v1 SQLite database using exported Room schema 1.json
        val schemaJson = Json.parseToJsonElement(locateSchemaV1File().readText()).jsonObject
        val databaseObj = schemaJson["database"]!!.jsonObject
        val entities = databaseObj["entities"]!!.jsonArray
        val setupQueries = databaseObj["setupQueries"]!!.jsonArray

        val v1Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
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

        val v1Db = v1Helper.writableDatabase
        v1Db.beginTransaction()
        try {
            // Seed v1 rows across Phase 1 & Phase 2 tables
            v1Db.execSQL(
                "INSERT INTO examination_authorities VALUES ('fpsc', 'FPSC', 'Federal Public Service Commission', 'FEDERAL_CIVIL_SERVICE', 'Federal Commission', 1, 'Federal recruiting commission', 'Pending notice', 1)",
            )
            v1Db.execSQL(
                "INSERT INTO exams VALUES ('fpsc_one_paper', 'fpsc', 'One-Paper Screening', 'BPS-16/17', 'Graduates', 'General MCQ screening', 'UNVERIFIED_PENDING_OFFICIAL_SOURCE', 'https://www.fpsc.gov.pk/', 1)",
            )
            v1Db.execSQL(
                "INSERT INTO subjects VALUES ('pak_studies', 'Pakistan Studies', 'History and constitution', 1, 0, 1)",
            )
            v1Db.execSQL(
                "INSERT INTO topics VALUES ('pak_geo', 'pak_studies', 'Geography', 'Landforms and rivers', 1, 1)",
            )
            v1Db.execSQL(
                "INSERT INTO questions VALUES ('q_mig_1', 'Which is the longest river of Pakistan?', 'a', 'Indus is the longest river.', 'Jhelum and Chenab are tributaries.', 'pak_studies', 'pak_geo', 'EASY', 'en', 'Survey of Pakistan', 'Geography Atlas', NULL, 'VERIFIED', 'PUBLISHED', 1, 1760000000000, 1760000000000, NULL, NULL, NULL, 'prod_test', 'hash_mig_1')",
            )
            v1Db.execSQL("INSERT INTO question_options VALUES ('q_mig_1', 'a', 'A', 'Indus', 0)")
            v1Db.execSQL("INSERT INTO question_options VALUES ('q_mig_1', 'b', 'B', 'Jhelum', 1)")
            v1Db.execSQL(
                "INSERT INTO practice_sessions VALUES ('sess_mig_1', 'SUBJECT', 'IMMEDIATE', 'Pakistan Studies Drill', NULL, NULL, 'MIXED', 'ALL', 0, 'COMPLETED', 1, 1, 0, 0, 1760000000000, 1760000060000, 60000, 1760000060000)",
            )
            v1Db.execSQL("INSERT INTO practice_session_questions VALUES ('sess_mig_1', 0, 'q_mig_1')")
            v1Db.execSQL("INSERT INTO practice_answers VALUES ('sess_mig_1', 'q_mig_1', 'a', 1, 5000, 1760000050000)")
            v1Db.execSQL("INSERT INTO bookmarks VALUES ('q_mig_1', 1760000070000)")
            v1Db.execSQL("INSERT INTO question_reports VALUES ('rep_mig_1', 'q_mig_1', 1, 'TYPO_GRAMMAR', 'Check comma', 1760000080000, 'QUEUED_LOCAL')")
            v1Db.setTransactionSuccessful()
        } finally {
            v1Db.endTransaction()
        }
        v1Helper.close()

        // 2. Open with Room latest (v3) using chained non-destructive migrations 1 -> 2 -> 3
        val migratedDb = Room.databaseBuilder(context, CadrePrepDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        openDb = migratedDb

        // Force open + Room strict onValidateSchema
        val authorities = migratedDb.catalogDao().getAuthoritiesWithSources()
        assertEquals(1, authorities.size)
        assertEquals("FPSC", authorities.first().authority.shortName)

        // Verify foreign keys clean
        migratedDb.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { cursor ->
            assertEquals("Expected zero foreign key violations after migration", 0, cursor.count)
        }

        // Verify Phase 2 data survived intact
        val session = migratedDb.practiceDao().getSessionWithRelations("sess_mig_1")
        assertNotNull(session)
        assertEquals(1, session!!.answers.size)
        assertTrue(migratedDb.interactionDao().isBookmarked("q_mig_1"))
        assertEquals(1, migratedDb.interactionDao().getReportsForQuestion("q_mig_1").size)

        // Verify v2 mock tables accept valid inserts and enforce unique attempt-question constraint
        migratedDb.mockExamDao().upsertBlueprint(
            MockBlueprintEntity(
                blueprintId = "bp_mig_test",
                examId = "fpsc_one_paper",
                authorityId = "fpsc",
                title = "Migration Verified Blueprint",
                description = "Test",
                blueprintType = MockBlueprintType.CUSTOM_SIMULATION,
                verificationStatus = MockBlueprintVerificationStatus.UNVERIFIED,
                publicationStatus = MockBlueprintPublicationStatus.PUBLISHED,
                durationSeconds = 600,
                totalQuestions = 1,
                defaultPositiveMarks = "1.00",
                defaultNegativeMarks = "0.25",
                unattemptedMarks = "0",
                passingPercentage = null,
                allowPauseExit = true,
                allowSectionJumping = true,
                sectionLocked = false,
                shuffleQuestions = true,
                instructionsText = "Instructions",
                contentVersion = 1,
                createdAtEpochMs = 1760000000000L,
                updatedAtEpochMs = 1760000000000L,
            ),
        )
        migratedDb.mockExamDao().createAttemptSnapshot(
            attempt = MockExamAttemptEntity(
                attemptId = "att_mig_test",
                blueprintId = "bp_mig_test",
                blueprintType = MockBlueprintType.CUSTOM_SIMULATION,
                verificationStatus = MockBlueprintVerificationStatus.UNVERIFIED,
                examId = "fpsc_one_paper",
                authorityId = "fpsc",
                titleSnapshot = "Migration Attempt",
                durationSecondsSnapshot = 600,
                totalQuestionsSnapshot = 1,
                positiveMarksSnapshot = "1.00",
                negativeMarksSnapshot = "0.25",
                unattemptedMarksSnapshot = "0",
                passingPercentageSnapshot = null,
                allowPauseExitSnapshot = true,
                sectionLockedSnapshot = false,
                authoritativeSourceSummarySnapshot = null,
                status = MockAttemptStatus.IN_PROGRESS,
                currentQuestionIndex = 0,
                startedAtEpochMs = 1760000100000L,
                startedElapsedRealtimeMs = 10_000L,
                startedBootCount = 1,
                deadlineEpochMs = 1760000700000L,
                lastKnownRemainingMs = 600_000L,
                lastUpdatedElapsedRealtimeMs = 10_000L,
                lastUpdatedEpochMs = 1760000100000L,
                submittedAtEpochMs = null,
                timeUsedSeconds = 0,
                clockAnomalyDetected = false,
                clockAnomalyReason = null,
                isDevelopmentSimulation = false,
                rawScore = null,
                maxScore = null,
                percentageScore = null,
                correctCount = 0,
                incorrectCount = 0,
                unansweredCount = 1,
                createdAtEpochMs = 1760000100000L,
            ),
            sections = listOf(
                MockAttemptSectionEntity(
                    attemptId = "att_mig_test",
                    sectionId = "sec_1",
                    orderIndex = 0,
                    title = "General",
                    questionCount = 1,
                    positiveMarks = "1.00",
                    negativeMarks = "0.25",
                    unattemptedMarks = "0",
                ),
            ),
            questions = listOf(
                MockAttemptQuestionEntity(
                    attemptId = "att_mig_test",
                    orderIndex = 0,
                    sectionIndex = 0,
                    sectionTitle = "General",
                    questionId = "q_mig_1",
                ),
            ),
        )

        var duplicateRejected = false
        try {
            migratedDb.mockExamDao().insertAttemptQuestions(
                listOf(
                    MockAttemptQuestionEntity(
                        attemptId = "att_mig_test",
                        orderIndex = 1,
                        sectionIndex = 0,
                        sectionTitle = "General",
                        questionId = "q_mig_1",
                    ),
                ),
            )
        } catch (_: SQLiteConstraintException) {
            duplicateRejected = true
        }
        assertTrue("Unique index must prevent duplicate question within same attempt", duplicateRejected)
    }
}
