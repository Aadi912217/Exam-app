package com.azanahmed.cadreprep.core.data

import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.ExamConfiguration
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import kotlinx.coroutines.flow.Flow

interface DirectoryRepository {
    fun observeAllAuthorities(): Flow<List<ExaminationAuthority>>

    fun observeAuthoritiesByCategory(category: ExamCategory?): Flow<List<ExaminationAuthority>>

    fun observeAuthorityById(authorityId: String): Flow<ExaminationAuthority?>

    fun observeAllExamProfiles(): Flow<List<ExamProfileSummary>>

    fun observeExamProfilesForAuthority(authorityId: String): Flow<List<ExamProfileSummary>>

    fun observeExamProfileById(profileId: String): Flow<ExamProfileSummary?>

    fun observeSubjects(): Flow<List<Subject>>

    fun observeTopicsForSubject(subjectId: String): Flow<List<Topic>>

    fun observeAllTopics(): Flow<List<Topic>>

    fun observeExamConfigurations(examId: String): Flow<List<ExamConfiguration>>

    suspend fun getAllAuthorities(): List<ExaminationAuthority>

    suspend fun searchAuthorities(query: String, category: ExamCategory?): List<ExaminationAuthority>

    suspend fun getAuthorityById(authorityId: String): ExaminationAuthority?

    suspend fun getExamProfilesForAuthority(authorityId: String): List<ExamProfileSummary>

    suspend fun getExamProfileById(profileId: String): ExamProfileSummary?

    suspend fun getAllExamProfiles(): List<ExamProfileSummary>

    suspend fun getSubjects(): List<Subject>

    suspend fun getTopics(): List<Topic>
}
