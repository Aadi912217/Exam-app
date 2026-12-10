package com.azanahmed.cadreprep.core.database

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.database.entity.AiSavedArtifactEntity
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.database.migration.DatabaseMigrations
import com.azanahmed.cadreprep.core.model.AiArtifactType
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.OwnerScope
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
class CadrePrepMigration4To5Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private var openDb: CadrePrepDatabase? = null

    @After
    fun tearDown() {
        openDb?.close()
        openDb = null
    }

    private fun locateSchemaV4File(): File {
        val relativeFromApp = File("schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/4.json")
        if (relativeFromApp.exists()) return relativeFromApp
        val relativeFromRoot = File("app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/4.json")
        if (relativeFromRoot.exists()) return relativeFromRoot
        error("Could not locate Room schema 4.json from working directory ${File(".").absolutePath}")
    }

    @Test
    fun `migration 4 to 5 preserves v4 data and isolates local-only AI artifacts without sync ops`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(tempFolder.newFolder(), "cadreprep_mig45_test.db")

        // 1. Build a true v4 SQLite database directly from exported Room schema 4.json
        val schemaJson = Json.parseToJsonElement(locateSchemaV4File().readText()).jsonObject
        val databaseObj = schemaJson["database"]!!.jsonObject
        val entities = databaseObj["entities"]!!.jsonArray
        val setupQueries = databaseObj["setupQueries"]!!.jsonArray

        val v4Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(4) {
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

        val v4Db = v4Helper.writableDatabase
        v4Db.beginTransaction()
        try {
            v4Db.execSQL(
                "INSERT INTO local_account_profiles VALUES ('guest_local', NULL, 'Guest Candidate', NULL, NULL, 1, 1, NULL, NULL, 0, 0)",
            )
            v4Db.execSQL(
                "INSERT INTO account_preferences VALUES ('guest_local', 1, 'fpsc', 25, 1, 1, 1760000000000, NULL)",
            )
            v4Db.execSQL(
                "INSERT INTO sync_state VALUES ('guest_local', NULL, NULL, 0, NULL, 'NONE', NULL, 0)",
            )
            v4Db.execSQL(
                "INSERT INTO examination_authorities VALUES ('fpsc', 'FPSC', 'Federal Public Service Commission', 'FEDERAL_CIVIL_SERVICE', 'Federal Commission', 1, 'Federal recruiting commission', 'Pending notice', 1)",
            )
            v4Db.execSQL(
                "INSERT INTO exams VALUES ('fpsc_one_paper', 'fpsc', 'One-Paper Screening', 'BPS-16/17', 'Graduates', 'General MCQ screening', 'UNVERIFIED_PENDING_OFFICIAL_SOURCE', 'https://www.fpsc.gov.pk/', 1)",
            )
            v4Db.execSQL(
                "INSERT INTO subjects VALUES ('pak_studies', 'Pakistan Studies', 'History and constitution', 1, 0, 1)",
            )
            v4Db.execSQL(
                "INSERT INTO topics VALUES ('pak_geo', 'pak_studies', 'Geography', 'Landforms and rivers', 1, 1)",
            )
            v4Db.execSQL(
                "INSERT INTO questions VALUES ('q_mig45_1', 'Which mountain range hosts K2?', 'a', 'Karakoram hosts K2.', 'Himalayas and Hindu Kush are distinct ranges.', 'pak_studies', 'pak_geo', 'EASY', 'en', 'Survey of Pakistan', 'Geography Atlas', NULL, 'VERIFIED', 'PUBLISHED', 1, 1760000000000, 1760000000000, NULL, NULL, NULL, 'prod_pack_1', 'hash_mig45_1')",
            )
            v4Db.execSQL("INSERT INTO question_options VALUES ('q_mig45_1', 'a', 'A', 'Karakoram', 0)")
            v4Db.execSQL("INSERT INTO question_options VALUES ('q_mig45_1', 'b', 'B', 'Hindu Kush', 1)")
            v4Db.execSQL(
                "INSERT INTO practice_sessions VALUES ('sess_mig45_1', 'SUBJECT', 'IMMEDIATE', 'Pakistan Studies Drill', NULL, NULL, 'MIXED', 'ALL', 0, 'COMPLETED', 1, 1, 0, 0, 1760000000000, 1760000060000, 60000, 1760000060000, NULL, 'guest_local', 1760000060000)",
            )
            v4Db.execSQL("INSERT INTO practice_session_questions VALUES ('sess_mig45_1', 0, 'q_mig45_1')")
            v4Db.execSQL("INSERT INTO practice_answers VALUES ('sess_mig45_1', 'q_mig45_1', 'a', 1, 5000, 1760000050000)")
            v4Db.execSQL("INSERT INTO bookmarks VALUES ('guest_local', 'q_mig45_1', 1760000070000, 0, 1760000070000)")
            v4Db.setTransactionSuccessful()
        } finally {
            v4Db.endTransaction()
        }
        v4Helper.close()

        // 2. Open with Room v5 using MIGRATION_4_5 (validates schema strictly)
        val migratedDb = Room.databaseBuilder(context, CadrePrepDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        openDb = migratedDb

        migratedDb.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { cursor ->
            assertEquals("Expected 0 foreign key violations after MIGRATION_4_5", 0, cursor.count)
        }

        // 3. Verify all v4 tables survived cleanly
        assertNotNull(migratedDb.accountDao().getProfile(OwnerScope.GUEST_OWNER_ID))
        assertEquals(25, migratedDb.accountDao().getPreferences(OwnerScope.GUEST_OWNER_ID)?.dailyQuestionTarget)
        assertNotNull(migratedDb.practiceDao().getSessionWithRelations("sess_mig45_1"))
        assertTrue(migratedDb.interactionDao().isBookmarked("q_mig45_1", OwnerScope.GUEST_OWNER_ID))

        // 4. Verify Phase 6 ai_saved_learning_artifacts table supports owner isolation and zero sync ops
        val aliceOwnerId = OwnerScope.forFirebaseUid("alice_uid")
        val guestPlan = AiSavedArtifactEntity(
            artifactId = "plan_guest_1",
            ownerId = OwnerScope.GUEST_OWNER_ID,
            artifactType = AiArtifactType.STUDY_PLAN,
            title = "Guest 7-Day Plan",
            subjectId = "pak_studies",
            topicId = "pak_geo",
            contentJson = "{}",
            summaryText = "Guest summary",
            modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
            promptVersion = AiPolicyConstants.PROMPT_VERSION,
            createdAtEpochMs = 1_760_000_100_000L,
            updatedAtEpochMs = 1_760_000_100_000L,
        )
        val aliceNote = AiSavedArtifactEntity(
            artifactId = "note_alice_1",
            ownerId = aliceOwnerId,
            artifactType = AiArtifactType.STUDY_MATERIAL,
            title = "Alice Revision Note",
            subjectId = "pak_studies",
            topicId = "pak_geo",
            contentJson = "{}",
            summaryText = "Alice summary",
            modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
            promptVersion = AiPolicyConstants.PROMPT_VERSION,
            createdAtEpochMs = 1_760_000_200_000L,
            updatedAtEpochMs = 1_760_000_200_000L,
        )
        migratedDb.aiArtifactDao().upsertArtifact(guestPlan)
        migratedDb.aiArtifactDao().upsertArtifact(aliceNote)

        assertEquals(1, migratedDb.aiArtifactDao().observeArtifacts(OwnerScope.GUEST_OWNER_ID, AiArtifactType.STUDY_PLAN).first().size)
        assertEquals(0, migratedDb.aiArtifactDao().observeArtifacts(aliceOwnerId, AiArtifactType.STUDY_PLAN).first().size)
        assertEquals(1, migratedDb.aiArtifactDao().observeArtifacts(aliceOwnerId, AiArtifactType.STUDY_MATERIAL).first().size)

        // Ensure zero cloud sync outbox rows exist for AI artifacts
        assertTrue(migratedDb.syncDao().getAllOpsForOwner(OwnerScope.GUEST_OWNER_ID).isEmpty())
        assertTrue(migratedDb.syncDao().getAllOpsForOwner(aliceOwnerId).isEmpty())
    }

    @Test
    fun `account merge reassigns AI artifacts locally without sync ops and owner purge clears them`() = runBlocking {
        val dir = tempFolder.newFolder()
        val clock = FakeAppClock(1_760_100_000_000L)
        val container = TestAppContainer(
            prefsFile = File(dir, "prefs_mig45_merge.preferences_pb"),
            dbFile = File(dir, "cadreprep_mig45_merge.db"),
            isDebugContentAllowed = true,
            clock = clock,
        )
        try {
            container.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
            container.seedImporter.ensureSeeded()

            // Save a guest AI artifact
            container.database.aiArtifactDao().upsertArtifact(
                AiSavedArtifactEntity(
                    artifactId = "plan_guest_merge_1",
                    ownerId = OwnerScope.GUEST_OWNER_ID,
                    artifactType = AiArtifactType.STUDY_PLAN,
                    title = "Guest Pre-Merge Plan",
                    subjectId = "pak_studies",
                    topicId = null,
                    contentJson = "{}",
                    summaryText = "Local draft",
                    modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                    promptVersion = AiPolicyConstants.PROMPT_VERSION,
                    createdAtEpochMs = clock.nowEpochMs(),
                    updatedAtEpochMs = clock.nowEpochMs(),
                ),
            )

            val aliceOwnerId = OwnerScope.forFirebaseUid("alice_merge_uid")
            container.database.accountDao().upsertProfile(
                LocalAccountProfileEntity(
                    ownerId = aliceOwnerId,
                    firebaseUid = "alice_merge_uid",
                    displayName = "Alice Merge",
                    email = "alice@example.com",
                    photoUrl = null,
                    isGuest = false,
                    isActive = false,
                    lastSignedInEpochMs = clock.nowEpochMs(),
                    lastSyncedEpochMs = null,
                    createdAtEpochMs = clock.nowEpochMs(),
                    updatedAtEpochMs = clock.nowEpochMs(),
                ),
            )

            // Merge guest into Alice
            val mergeResult = container.accountMergeUseCase.mergeGuestIntoAccount(aliceOwnerId)
            assertTrue(mergeResult.isSuccess)

            assertNull(container.database.aiArtifactDao().getArtifactById("plan_guest_merge_1", OwnerScope.GUEST_OWNER_ID))
            assertNotNull(container.database.aiArtifactDao().getArtifactById("plan_guest_merge_1", aliceOwnerId))

            // Outbox must NOT contain any op referencing AI artifacts
            val ops = container.database.syncDao().getAllOpsForOwner(aliceOwnerId)
            assertTrue(ops.none { it.entityId == "plan_guest_merge_1" })

            // Purge local data for Alice (as AccountDeletionUseCase does) deletes AI artifacts too
            container.database.ownerDataDao().purgeAllLocalDataForOwner(aliceOwnerId)
            assertNull(container.database.aiArtifactDao().getArtifactById("plan_guest_merge_1", aliceOwnerId))
        } finally {
            container.close()
        }
    }
}
