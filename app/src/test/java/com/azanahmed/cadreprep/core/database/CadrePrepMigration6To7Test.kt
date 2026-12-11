package com.azanahmed.cadreprep.core.database

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.database.entity.AiOutputReportEntity
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.database.migration.DatabaseMigrations
import com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface
import com.azanahmed.cadreprep.core.model.AiOutputReportReason
import com.azanahmed.cadreprep.core.model.AiOutputReportStatus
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CadrePrepMigration6To7Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private var openDb: CadrePrepDatabase? = null

    @After
    fun tearDown() {
        openDb?.close()
        openDb = null
    }

    private fun locateSchemaV6File(): File {
        val relativeFromApp = File("schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/6.json")
        if (relativeFromApp.exists()) return relativeFromApp
        val relativeFromRoot = File("app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/6.json")
        if (relativeFromRoot.exists()) return relativeFromRoot
        error("Could not locate Room schema 6.json from working directory ${File(".").absolutePath}")
    }

    @Test
    fun `migration 6 to 7 preserves v6 records and enables owner-isolated ai output reports`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(tempFolder.newFolder(), "cadreprep_mig67_test.db")

        val schemaJson = Json.parseToJsonElement(locateSchemaV6File().readText()).jsonObject
        val databaseObj = schemaJson["database"]!!.jsonObject
        val entities = databaseObj["entities"]!!.jsonArray
        val setupQueries = databaseObj["setupQueries"]!!.jsonArray

        val v6Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(6) {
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

        val v6Db = v6Helper.writableDatabase
        v6Db.beginTransaction()
        try {
            v6Db.execSQL(
                "INSERT INTO local_account_profiles VALUES ('guest_local', NULL, 'Guest Candidate', NULL, NULL, 1, 1, NULL, NULL, 0, 0)",
            )
            v6Db.execSQL(
                "INSERT INTO account_preferences VALUES ('guest_local', 1, 'fpsc', 25, 1, 1, 1760000000000, NULL)",
            )
            v6Db.execSQL(
                "INSERT INTO ai_saved_learning_artifacts VALUES ('art_v6_1', 'guest_local', 'STUDY_MATERIAL', 'Saved V6 Notes', 'pak_studies', 'const_1973', '{}', 'Summary', 'gemini-3.5-flash-lite', 'cadreprep_ai_v1', 1760000000000, 1760000000000)",
            )
            v6Db.execSQL(
                "INSERT INTO user_entitlements_cache VALUES ('guest_local', 'free_core', 'free_core', 'FREE', 'ACTIVE', 'LOCAL_POLICY', NULL, NULL, 1760000000000, 0, 1760000000000)",
            )
            v6Db.setTransactionSuccessful()
        } finally {
            v6Db.endTransaction()
        }
        v6Helper.close()

        val migratedDb = Room.databaseBuilder(context, CadrePrepDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        openDb = migratedDb

        migratedDb.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { cursor ->
            assertEquals("Expected 0 foreign key violations after MIGRATION_6_7", 0, cursor.count)
        }

        // Existing v6 rows survive intact
        assertNotNull(migratedDb.accountDao().getProfile(OwnerScope.GUEST_OWNER_ID))
        assertEquals(25, migratedDb.accountDao().getPreferences(OwnerScope.GUEST_OWNER_ID)?.dailyQuestionTarget)
        assertNotNull(migratedDb.aiArtifactDao().getArtifactById("art_v6_1", OwnerScope.GUEST_OWNER_ID))
        assertEquals(1, migratedDb.entitlementDao().getEntitlementsForOwner(OwnerScope.GUEST_OWNER_ID).size)

        // ai_output_reports owner isolation
        val aliceOwner = OwnerScope.forFirebaseUid("alice_uid_67")
        val bobOwner = OwnerScope.forFirebaseUid("bob_uid_67")
        migratedDb.aiArtifactDao().upsertOutputReport(
            AiOutputReportEntity(
                reportId = "ai_rep_alice_1",
                ownerId = aliceOwner,
                featureSurface = AiOutputFeatureSurface.QUESTION_TUTOR,
                reason = AiOutputReportReason.INACCURATE_FACT,
                sanitizedNote = "Incorrect date mentioned.",
                subjectId = "pak_studies",
                topicId = "const_1973",
                questionId = "q_1",
                modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                promptVersion = AiPolicyConstants.PROMPT_VERSION,
                reportStatus = AiOutputReportStatus.QUEUED_OFFLINE,
                createdAtEpochMs = 1_760_000_000_000L,
                updatedAtEpochMs = 1_760_000_000_000L,
            ),
        )

        assertEquals(1, migratedDb.aiArtifactDao().observeOutputReports(aliceOwner).first().size)
        assertEquals(0, migratedDb.aiArtifactDao().observeOutputReports(bobOwner).first().size)
        assertEquals(0, migratedDb.aiArtifactDao().observeOutputReports(OwnerScope.GUEST_OWNER_ID).first().size)
    }

    @Test
    fun `guest merge reassigns ai output reports locally without sync ops and purge deletes only target owner`() = runBlocking {
        val dir = tempFolder.newFolder()
        val clock = FakeAppClock(1_760_300_000_000L)
        val container = TestAppContainer(
            prefsFile = File(dir, "prefs_mig67_merge.preferences_pb"),
            dbFile = File(dir, "cadreprep_mig67_merge.db"),
            isDebugContentAllowed = true,
            clock = clock,
        )
        try {
            container.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
            container.seedImporter.ensureSeeded()

            // Create guest AI output report
            container.database.aiArtifactDao().upsertOutputReport(
                AiOutputReportEntity(
                    reportId = "ai_rep_guest_1",
                    ownerId = OwnerScope.GUEST_OWNER_ID,
                    featureSurface = AiOutputFeatureSurface.STUDY_MATERIAL,
                    reason = AiOutputReportReason.OUTDATED_INFO,
                    sanitizedNote = "Old index value.",
                    subjectId = "current_affairs",
                    topicId = "global_indices",
                    questionId = null,
                    modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                    promptVersion = AiPolicyConstants.PROMPT_VERSION,
                    reportStatus = AiOutputReportStatus.QUEUED_OFFLINE,
                    createdAtEpochMs = clock.nowEpochMs(),
                    updatedAtEpochMs = clock.nowEpochMs(),
                ),
            )

            val targetUid = "uid_merge_67"
            val targetOwner = OwnerScope.forFirebaseUid(targetUid)
            container.database.accountDao().upsertProfile(
                LocalAccountProfileEntity(
                    ownerId = targetOwner,
                    firebaseUid = targetUid,
                    displayName = "Merged Candidate",
                    email = "candidate@example.com",
                    photoUrl = null,
                    isGuest = false,
                    isActive = false,
                    lastSignedInEpochMs = clock.nowEpochMs(),
                    lastSyncedEpochMs = null,
                    createdAtEpochMs = clock.nowEpochMs(),
                    updatedAtEpochMs = clock.nowEpochMs(),
                ),
            )

            container.accountMergeUseCase.mergeGuestIntoAccount(targetOwner).getOrThrow()

            // Reassigned locally without pushing AI output reports to Firestore sync
            assertEquals(0, container.database.aiArtifactDao().countOutputReportsForOwner(OwnerScope.GUEST_OWNER_ID))
            assertEquals(1, container.database.aiArtifactDao().countOutputReportsForOwner(targetOwner))
            assertTrue(container.database.syncDao().getAllOpsForOwner(targetOwner).none {
                it.entityId == "ai_rep_guest_1"
            })

            // Separate guest report remains isolated during purge of targetOwner
            container.database.aiArtifactDao().upsertOutputReport(
                AiOutputReportEntity(
                    reportId = "ai_rep_guest_2",
                    ownerId = OwnerScope.GUEST_OWNER_ID,
                    featureSurface = AiOutputFeatureSurface.STUDY_PLAN,
                    reason = AiOutputReportReason.MISLEADING_OR_CONFUSING,
                    sanitizedNote = "Schedule unclear.",
                    subjectId = null,
                    topicId = null,
                    questionId = null,
                    modelId = AiPolicyConstants.PRIMARY_MODEL_ID,
                    promptVersion = AiPolicyConstants.PROMPT_VERSION,
                    reportStatus = AiOutputReportStatus.QUEUED_OFFLINE,
                    createdAtEpochMs = clock.nowEpochMs(),
                    updatedAtEpochMs = clock.nowEpochMs(),
                ),
            )

            container.database.ownerDataDao().purgeAllLocalDataForOwner(targetOwner)
            assertEquals(0, container.database.aiArtifactDao().countOutputReportsForOwner(targetOwner))
            assertEquals(1, container.database.aiArtifactDao().countOutputReportsForOwner(OwnerScope.GUEST_OWNER_ID))
        } finally {
            container.close()
        }
    }
}
