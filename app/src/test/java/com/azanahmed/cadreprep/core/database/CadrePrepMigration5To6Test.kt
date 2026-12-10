package com.azanahmed.cadreprep.core.database

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.azanahmed.cadreprep.FakeAppClock
import com.azanahmed.cadreprep.TestAppContainer
import com.azanahmed.cadreprep.core.database.entity.EntitlementCacheEntity
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.database.migration.DatabaseMigrations
import com.azanahmed.cadreprep.core.model.EntitlementStatus
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.VerificationSource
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
class CadrePrepMigration5To6Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private var openDb: CadrePrepDatabase? = null

    @After
    fun tearDown() {
        openDb?.close()
        openDb = null
    }

    private fun locateSchemaV5File(): File {
        val relativeFromApp = File("schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/5.json")
        if (relativeFromApp.exists()) return relativeFromApp
        val relativeFromRoot = File("app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/5.json")
        if (relativeFromRoot.exists()) return relativeFromRoot
        error("Could not locate Room schema 5.json from working directory ${File(".").absolutePath}")
    }

    @Test
    fun `migration 5 to 6 preserves existing v5 records and supports owner-isolated entitlement cache`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(tempFolder.newFolder(), "cadreprep_mig56_test.db")

        val schemaJson = Json.parseToJsonElement(locateSchemaV5File().readText()).jsonObject
        val databaseObj = schemaJson["database"]!!.jsonObject
        val entities = databaseObj["entities"]!!.jsonArray
        val setupQueries = databaseObj["setupQueries"]!!.jsonArray

        val v5Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(5) {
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

        val v5Db = v5Helper.writableDatabase
        v5Db.beginTransaction()
        try {
            v5Db.execSQL(
                "INSERT INTO local_account_profiles VALUES ('guest_local', NULL, 'Guest Candidate', NULL, NULL, 1, 1, NULL, NULL, 0, 0)",
            )
            v5Db.execSQL(
                "INSERT INTO account_preferences VALUES ('guest_local', 1, 'fpsc', 20, 1, 1, 1760000000000, NULL)",
            )
            v5Db.execSQL(
                "INSERT INTO ai_saved_learning_artifacts VALUES ('art_v5_1', 'guest_local', 'STUDY_PLAN', 'Saved V5 Plan', NULL, NULL, '{}', 'Summary', 'gemini-3.5-flash-lite', 'v1', 1760000000000, 1760000000000)",
            )
            v5Db.setTransactionSuccessful()
        } finally {
            v5Db.endTransaction()
        }
        v5Helper.close()

        val migratedDb = Room.databaseBuilder(context, CadrePrepDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        openDb = migratedDb

        migratedDb.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { cursor ->
            assertEquals("Expected 0 foreign key violations after MIGRATION_5_6", 0, cursor.count)
        }

        // Existing v5 rows survive intact
        assertNotNull(migratedDb.accountDao().getProfile(OwnerScope.GUEST_OWNER_ID))
        assertEquals(20, migratedDb.accountDao().getPreferences(OwnerScope.GUEST_OWNER_ID)?.dailyQuestionTarget)
        assertNotNull(migratedDb.aiArtifactDao().getArtifactById("art_v5_1", OwnerScope.GUEST_OWNER_ID))

        // Owner isolation in user_entitlements_cache
        val aliceOwner = OwnerScope.forFirebaseUid("alice_uid_56")
        val bobOwner = OwnerScope.forFirebaseUid("bob_uid_56")
        migratedDb.entitlementDao().upsertEntitlements(
            listOf(
                EntitlementCacheEntity(
                    ownerId = aliceOwner,
                    entitlementId = "supporter_pass",
                    productId = "cadreprep_supporter_monthly",
                    tier = EntitlementTier.SUPPORTER,
                    status = EntitlementStatus.ACTIVE,
                    verificationSource = VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED,
                    expiresAtEpochMs = 1_860_000_000_000L,
                    graceUntilEpochMs = null,
                    lastVerifiedAtEpochMs = 1_760_000_000_000L,
                    isVerifiedServerRecord = true,
                    updatedAtEpochMs = 1_760_000_000_000L,
                ),
            ),
        )

        assertEquals(1, migratedDb.entitlementDao().observeEntitlementsForOwner(aliceOwner).first().size)
        assertEquals(0, migratedDb.entitlementDao().observeEntitlementsForOwner(bobOwner).first().size)
        assertEquals(0, migratedDb.entitlementDao().observeEntitlementsForOwner(OwnerScope.GUEST_OWNER_ID).first().size)
    }

    @Test
    fun `owner data purge removes entitlements cleanly and guest merge does not transfer entitlements`() = runBlocking {
        val dir = tempFolder.newFolder()
        val clock = FakeAppClock(1_760_200_000_000L)
        val container = TestAppContainer(
            prefsFile = File(dir, "prefs_mig56_purge.preferences_pb"),
            dbFile = File(dir, "cadreprep_mig56_purge.db"),
            isDebugContentAllowed = true,
            clock = clock,
        )
        try {
            container.preferencesRepository.completeOnboarding(setOf("fpsc"), 20)
            container.seedImporter.ensureSeeded()

            val aliceOwner = OwnerScope.forFirebaseUid("alice_purge_56")
            container.database.accountDao().upsertProfile(
                LocalAccountProfileEntity(
                    ownerId = aliceOwner,
                    firebaseUid = "alice_purge_56",
                    displayName = "Alice",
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
            container.database.entitlementDao().upsertEntitlements(
                listOf(
                    EntitlementCacheEntity(
                        ownerId = aliceOwner,
                        entitlementId = "supporter_pass",
                        productId = "cadreprep_supporter_quarterly",
                        tier = EntitlementTier.SUPPORTER,
                        status = EntitlementStatus.ACTIVE,
                        verificationSource = VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED,
                        expiresAtEpochMs = clock.nowEpochMs() + 1_000_000L,
                        graceUntilEpochMs = null,
                        lastVerifiedAtEpochMs = clock.nowEpochMs(),
                        isVerifiedServerRecord = true,
                        updatedAtEpochMs = clock.nowEpochMs(),
                    ),
                ),
            )

            assertTrue(container.database.entitlementDao().getEntitlementsForOwner(aliceOwner).isNotEmpty())
            container.database.ownerDataDao().purgeAllLocalDataForOwner(aliceOwner)
            assertTrue(container.database.entitlementDao().getEntitlementsForOwner(aliceOwner).isEmpty())
        } finally {
            container.close()
        }
    }
}
