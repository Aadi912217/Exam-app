package com.azanahmed.cadreprep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.BookmarkEntity
import com.azanahmed.cadreprep.core.database.entity.BookmarkWithQuestion
import com.azanahmed.cadreprep.core.database.entity.InstalledContentMetadataEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionReportEntity
import com.azanahmed.cadreprep.core.database.entity.SeedMetadataEntity
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import com.azanahmed.cadreprep.core.model.ReportLocalStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface InteractionDao {

    @Transaction
    @Query("SELECT * FROM bookmarks WHERE owner_id = :ownerId AND is_deleted = 0 ORDER BY created_at_epoch_ms DESC")
    fun observeBookmarksWithQuestions(ownerId: String = OwnerScope.GUEST_OWNER_ID): Flow<List<BookmarkWithQuestion>>

    @Query("SELECT question_id FROM bookmarks WHERE owner_id = :ownerId AND is_deleted = 0")
    fun observeBookmarkedQuestionIds(ownerId: String = OwnerScope.GUEST_OWNER_ID): Flow<List<String>>

    @Query("SELECT question_id FROM bookmarks WHERE owner_id = :ownerId AND is_deleted = 0 ORDER BY created_at_epoch_ms DESC")
    suspend fun getBookmarkedQuestionIds(ownerId: String = OwnerScope.GUEST_OWNER_ID): List<String>

    @Query("SELECT * FROM bookmarks WHERE owner_id = :ownerId")
    suspend fun getAllBookmarksIncludingDeleted(ownerId: String): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE owner_id = :ownerId AND question_id = :questionId")
    suspend fun getBookmarkEntity(ownerId: String, questionId: String): BookmarkEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE owner_id = :ownerId AND question_id = :questionId AND is_deleted = 0)")
    suspend fun isBookmarked(questionId: String, ownerId: String = OwnerScope.GUEST_OWNER_ID): Boolean

    @Upsert
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query(
        """
        UPDATE bookmarks
        SET is_deleted = 1, updated_at_epoch_ms = :nowEpochMs
        WHERE owner_id = :ownerId AND question_id = :questionId
        """,
    )
    suspend fun softDeleteBookmark(
        questionId: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
        nowEpochMs: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM bookmarks WHERE owner_id = :ownerId AND question_id = :questionId")
    suspend fun deleteBookmark(questionId: String, ownerId: String = OwnerScope.GUEST_OWNER_ID)

    @Transaction
    suspend fun toggleBookmark(
        questionId: String,
        nowEpochMs: Long,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Boolean {
        val existing = getBookmarkEntity(ownerId, questionId)
        return if (existing != null && !existing.isDeleted) {
            upsertBookmark(
                existing.copy(
                    isDeleted = true,
                    updatedAtEpochMs = nowEpochMs,
                ),
            )
            false
        } else {
            upsertBookmark(
                BookmarkEntity(
                    ownerId = ownerId,
                    questionId = questionId,
                    createdAtEpochMs = existing?.createdAtEpochMs ?: nowEpochMs,
                    isDeleted = false,
                    updatedAtEpochMs = nowEpochMs,
                ),
            )
            true
        }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuestionReport(report: QuestionReportEntity): Long

    @Query("SELECT * FROM question_reports WHERE owner_id = :ownerId ORDER BY created_at_epoch_ms DESC")
    fun observeQuestionReports(ownerId: String = OwnerScope.GUEST_OWNER_ID): Flow<List<QuestionReportEntity>>

    @Query("SELECT * FROM question_reports WHERE owner_id = :ownerId ORDER BY created_at_epoch_ms DESC")
    suspend fun getReportsForOwner(ownerId: String): List<QuestionReportEntity>

    @Query("SELECT * FROM question_reports WHERE report_id = :reportId")
    suspend fun getReportById(reportId: String): QuestionReportEntity?

    @Query("SELECT * FROM question_reports WHERE owner_id = :ownerId AND question_id = :questionId ORDER BY created_at_epoch_ms DESC")
    suspend fun getReportsForQuestion(questionId: String, ownerId: String = OwnerScope.GUEST_OWNER_ID): List<QuestionReportEntity>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM question_reports
            WHERE owner_id = :ownerId
              AND question_id = :questionId
              AND report_type = :reportType
              AND content_version = :contentVersion
        )
        """,
    )
    suspend fun existsMatchingReport(
        questionId: String,
        reportType: QuestionReportReason,
        contentVersion: Int,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Boolean

    @Query("UPDATE question_reports SET owner_id = :targetOwnerId, updated_at_epoch_ms = :nowEpochMs WHERE report_id = :reportId")
    suspend fun reassignReportOwner(reportId: String, targetOwnerId: String, nowEpochMs: Long)

    @Query(
        """
        UPDATE question_reports
        SET local_status = :status,
            synced_at_epoch_ms = :syncedAtEpochMs,
            remote_doc_id = :remoteDocId,
            updated_at_epoch_ms = :updatedAtEpochMs
        WHERE report_id = :reportId
        """,
    )
    suspend fun updateReportSyncState(
        reportId: String,
        status: ReportLocalStatus,
        syncedAtEpochMs: Long?,
        remoteDocId: String?,
        updatedAtEpochMs: Long,
    )

    @Upsert
    suspend fun upsertReport(report: QuestionReportEntity)
}

@Dao
interface SeedMetadataDao {

    @Query("SELECT * FROM seed_metadata WHERE pack_id = :packId")
    suspend fun getSeedMetadata(packId: String): SeedMetadataEntity?

    @Query("SELECT * FROM seed_metadata ORDER BY imported_at_epoch_ms DESC")
    fun observeAllSeedMetadata(): Flow<List<SeedMetadataEntity>>

    @Upsert
    suspend fun upsertSeedMetadata(metadata: SeedMetadataEntity)

    @Upsert
    suspend fun upsertInstalledContentMetadata(metadata: InstalledContentMetadataEntity)

    @Query("SELECT * FROM installed_content_metadata WHERE content_key = :contentKey")
    suspend fun getInstalledContentMetadata(contentKey: String): InstalledContentMetadataEntity?

    @Query("DELETE FROM installed_content_metadata WHERE content_key = :contentKey")
    suspend fun deleteInstalledContentMetadata(contentKey: String)
}
