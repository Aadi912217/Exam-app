package com.azanahmed.cadreprep.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.AuthoritySourceEntity
import com.azanahmed.cadreprep.core.database.entity.AuthorityWithSources
import com.azanahmed.cadreprep.core.database.entity.ExamConfigurationEntity
import com.azanahmed.cadreprep.core.database.entity.ExamEntity
import com.azanahmed.cadreprep.core.database.entity.ExamFocusAreaEntity
import com.azanahmed.cadreprep.core.database.entity.ExamWithFocusAreas
import com.azanahmed.cadreprep.core.database.entity.ExaminationAuthorityEntity
import com.azanahmed.cadreprep.core.database.entity.SubjectEntity
import com.azanahmed.cadreprep.core.database.entity.SyllabusEntity
import com.azanahmed.cadreprep.core.database.entity.SyllabusEntryEntity
import com.azanahmed.cadreprep.core.database.entity.TopicEntity
import com.azanahmed.cadreprep.core.model.ExamCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {

    @Transaction
    @Query("SELECT * FROM examination_authorities ORDER BY display_order ASC")
    fun observeAuthoritiesWithSources(): Flow<List<AuthorityWithSources>>

    @Transaction
    @Query("SELECT * FROM examination_authorities ORDER BY display_order ASC")
    suspend fun getAuthoritiesWithSources(): List<AuthorityWithSources>

    @Transaction
    @Query("SELECT * FROM examination_authorities WHERE (:category IS NULL OR category = :category) ORDER BY display_order ASC")
    fun observeAuthoritiesByCategory(category: ExamCategory?): Flow<List<AuthorityWithSources>>

    @Transaction
    @Query("SELECT * FROM examination_authorities WHERE id = :authorityId")
    fun observeAuthorityById(authorityId: String): Flow<AuthorityWithSources?>

    @Transaction
    @Query("SELECT * FROM examination_authorities WHERE id = :authorityId")
    suspend fun getAuthorityById(authorityId: String): AuthorityWithSources?

    @Transaction
    @Query("SELECT * FROM exams ORDER BY display_order ASC")
    fun observeExamsWithFocusAreas(): Flow<List<ExamWithFocusAreas>>

    @Transaction
    @Query("SELECT * FROM exams ORDER BY display_order ASC")
    suspend fun getExamsWithFocusAreas(): List<ExamWithFocusAreas>

    @Transaction
    @Query("SELECT * FROM exams WHERE authority_id = :authorityId ORDER BY display_order ASC")
    fun observeExamsForAuthority(authorityId: String): Flow<List<ExamWithFocusAreas>>

    @Transaction
    @Query("SELECT * FROM exams WHERE authority_id = :authorityId ORDER BY display_order ASC")
    suspend fun getExamsForAuthority(authorityId: String): List<ExamWithFocusAreas>

    @Transaction
    @Query("SELECT * FROM exams WHERE id = :examId")
    fun observeExamById(examId: String): Flow<ExamWithFocusAreas?>

    @Transaction
    @Query("SELECT * FROM exams WHERE id = :examId")
    suspend fun getExamById(examId: String): ExamWithFocusAreas?

    @Query("SELECT * FROM subjects WHERE active = 1 ORDER BY display_order ASC")
    fun observeActiveSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE active = 1 ORDER BY display_order ASC")
    suspend fun getActiveSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE subject_id = :subjectId")
    suspend fun getSubjectById(subjectId: String): SubjectEntity?

    @Query("SELECT * FROM topics WHERE subject_id = :subjectId AND active = 1 ORDER BY display_order ASC")
    fun observeActiveTopicsForSubject(subjectId: String): Flow<List<TopicEntity>>

    @Query("SELECT * FROM topics WHERE active = 1 ORDER BY subject_id ASC, display_order ASC")
    fun observeAllActiveTopics(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM topics WHERE active = 1 ORDER BY subject_id ASC, display_order ASC")
    suspend fun getAllActiveTopics(): List<TopicEntity>

    @Query("SELECT * FROM exam_configurations WHERE exam_id = :examId")
    fun observeConfigurationsForExam(examId: String): Flow<List<ExamConfigurationEntity>>

    @Query("SELECT * FROM syllabi WHERE exam_id = :examId")
    fun observeSyllabiForExam(examId: String): Flow<List<SyllabusEntity>>

    @Upsert
    suspend fun upsertAuthorities(authorities: List<ExaminationAuthorityEntity>)

    @Query("DELETE FROM authority_sources WHERE authority_id = :authorityId")
    suspend fun deleteSourcesForAuthority(authorityId: String)

    @Upsert
    suspend fun upsertAuthoritySources(sources: List<AuthoritySourceEntity>)

    @Upsert
    suspend fun upsertExams(exams: List<ExamEntity>)

    @Query("DELETE FROM exam_focus_areas WHERE exam_id = :examId")
    suspend fun deleteFocusAreasForExam(examId: String)

    @Upsert
    suspend fun upsertExamFocusAreas(focusAreas: List<ExamFocusAreaEntity>)

    @Upsert
    suspend fun upsertSubjects(subjects: List<SubjectEntity>)

    @Upsert
    suspend fun upsertTopics(topics: List<TopicEntity>)

    @Upsert
    suspend fun upsertExamConfigurations(configs: List<ExamConfigurationEntity>)

    @Upsert
    suspend fun upsertSyllabi(syllabi: List<SyllabusEntity>)

    @Upsert
    suspend fun upsertSyllabusEntries(entries: List<SyllabusEntryEntity>)

    @Transaction
    suspend fun upsertCatalogSeed(
        authorities: List<ExaminationAuthorityEntity>,
        sources: List<AuthoritySourceEntity>,
        exams: List<ExamEntity>,
        focusAreas: List<ExamFocusAreaEntity>,
        subjects: List<SubjectEntity>,
        topics: List<TopicEntity>,
    ) {
        upsertAuthorities(authorities)
        authorities.forEach { deleteSourcesForAuthority(it.id) }
        if (sources.isNotEmpty()) upsertAuthoritySources(sources)

        upsertExams(exams)
        exams.forEach { deleteFocusAreasForExam(it.id) }
        if (focusAreas.isNotEmpty()) upsertExamFocusAreas(focusAreas)

        upsertSubjects(subjects)
        upsertTopics(topics)
    }
}
