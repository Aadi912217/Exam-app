package com.azanahmed.cadreprep.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.AiOutputReportEntity
import com.azanahmed.cadreprep.core.database.entity.AiSavedArtifactEntity
import com.azanahmed.cadreprep.core.model.AiArtifactType
import kotlinx.coroutines.flow.Flow

@Dao
interface AiArtifactDao {

    @Query(
        """
        SELECT * FROM ai_saved_learning_artifacts
        WHERE owner_id = :ownerId AND artifact_type = :artifactType
        ORDER BY updated_at_epoch_ms DESC
        """,
    )
    fun observeArtifacts(ownerId: String, artifactType: AiArtifactType): Flow<List<AiSavedArtifactEntity>>

    @Query(
        """
        SELECT * FROM ai_saved_learning_artifacts
        WHERE owner_id = :ownerId
        ORDER BY updated_at_epoch_ms DESC
        """,
    )
    fun observeAllArtifactsForOwner(ownerId: String): Flow<List<AiSavedArtifactEntity>>

    @Query("SELECT * FROM ai_saved_learning_artifacts WHERE artifact_id = :artifactId AND owner_id = :ownerId LIMIT 1")
    suspend fun getArtifactById(artifactId: String, ownerId: String): AiSavedArtifactEntity?

    @Query("SELECT COUNT(*) FROM ai_saved_learning_artifacts WHERE owner_id = :ownerId AND artifact_type = :artifactType")
    suspend fun countArtifacts(ownerId: String, artifactType: AiArtifactType): Int

    @Upsert
    suspend fun upsertArtifact(artifact: AiSavedArtifactEntity)

    @Query("DELETE FROM ai_saved_learning_artifacts WHERE artifact_id = :artifactId AND owner_id = :ownerId")
    suspend fun deleteArtifact(artifactId: String, ownerId: String)

    @Query("DELETE FROM ai_saved_learning_artifacts WHERE owner_id = :ownerId AND artifact_type = :artifactType")
    suspend fun deleteByTypeForOwner(ownerId: String, artifactType: AiArtifactType)

    @Query("DELETE FROM ai_saved_learning_artifacts WHERE owner_id = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)

    @Upsert
    suspend fun upsertOutputReport(report: AiOutputReportEntity)

    @Query("SELECT * FROM ai_output_reports WHERE owner_id = :ownerId ORDER BY created_at_epoch_ms DESC")
    fun observeOutputReports(ownerId: String): Flow<List<AiOutputReportEntity>>

    @Query("SELECT * FROM ai_output_reports WHERE report_id = :reportId AND owner_id = :ownerId LIMIT 1")
    suspend fun getOutputReportById(reportId: String, ownerId: String): AiOutputReportEntity?

    @Query("SELECT COUNT(*) FROM ai_output_reports WHERE owner_id = :ownerId")
    suspend fun countOutputReportsForOwner(ownerId: String): Int

    @Query("DELETE FROM ai_output_reports WHERE owner_id = :ownerId")
    suspend fun deleteOutputReportsForOwner(ownerId: String)
}
