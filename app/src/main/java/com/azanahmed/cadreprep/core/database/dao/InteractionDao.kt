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
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import kotlinx.coroutines.flow.Flow

@Dao
interface InteractionDao {

    @Transaction
    @Query("SELECT * FROM bookmarks ORDER BY created_at_epoch_ms DESC")
    fun observeBookmarksWithQuestions(): Flow<List<BookmarkWithQuestion>>

    @Query("SELECT question_id FROM bookmarks")
    fun observeBookmarkedQuestionIds(): Flow<List<String>>

    @Query("SELECT question_id FROM bookmarks ORDER BY created_at_epoch_ms DESC")
    suspend fun getBookmarkedQuestionIds(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE question_id = :questionId)")
    suspend fun isBookmarked(questionId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE question_id = :questionId")
    suspend fun deleteBookmark(questionId: String)

    @Transaction
    suspend fun toggleBookmark(questionId: String, nowEpochMs: Long): Boolean {
        return if (isBookmarked(questionId)) {
            deleteBookmark(questionId)
            false
        } else {
            insertBookmark(BookmarkEntity(questionId = questionId, createdAtEpochMs = nowEpochMs))
            true
        }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuestionReport(report: QuestionReportEntity): Long

    @Query("SELECT * FROM question_reports ORDER BY created_at_epoch_ms DESC")
    fun observeQuestionReports(): Flow<List<QuestionReportEntity>>

    @Query("SELECT * FROM question_reports WHERE question_id = :questionId ORDER BY created_at_epoch_ms DESC")
    suspend fun getReportsForQuestion(questionId: String): List<QuestionReportEntity>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM question_reports
            WHERE question_id = :questionId
              AND report_type = :reportType
              AND content_version = :contentVersion
        )
        """,
    )
    suspend fun existsMatchingReport(
        questionId: String,
        reportType: QuestionReportReason,
        contentVersion: Int,
    ): Boolean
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
}
