package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.dao.CatalogDao
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.ExamConfiguration
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomCatalogRepository(
    private val catalogDao: CatalogDao,
    private val seedImporter: SeedImporter,
    private val dispatchers: AppDispatchers,
) : DirectoryRepository {

    private fun <T> seededFlow(source: () -> Flow<T>): Flow<T> = flow {
        seedImporter.ensureSeeded()
        emitAll(source())
    }.flowOn(dispatchers.io)

    override fun observeAllAuthorities(): Flow<List<ExaminationAuthority>> =
        seededFlow {
            catalogDao.observeAuthoritiesWithSources()
                .map { list -> list.map { it.toDomain() } }
        }

    override fun observeAuthoritiesByCategory(category: ExamCategory?): Flow<List<ExaminationAuthority>> =
        seededFlow {
            catalogDao.observeAuthoritiesByCategory(category)
                .map { list -> list.map { it.toDomain() } }
        }

    override fun observeAuthorityById(authorityId: String): Flow<ExaminationAuthority?> =
        seededFlow {
            catalogDao.observeAuthorityById(authorityId)
                .map { it?.toDomain() }
        }

    override fun observeAllExamProfiles(): Flow<List<ExamProfileSummary>> =
        seededFlow {
            catalogDao.observeExamsWithFocusAreas()
                .map { list -> list.map { it.toDomain() } }
        }

    override fun observeExamProfilesForAuthority(authorityId: String): Flow<List<ExamProfileSummary>> =
        seededFlow {
            catalogDao.observeExamsForAuthority(authorityId)
                .map { list -> list.map { it.toDomain() } }
        }

    override fun observeExamProfileById(profileId: String): Flow<ExamProfileSummary?> =
        seededFlow {
            catalogDao.observeExamById(profileId)
                .map { it?.toDomain() }
        }

    override fun observeSubjects(): Flow<List<Subject>> =
        seededFlow {
            catalogDao.observeActiveSubjects()
                .map { list -> list.map { it.toDomain() } }
        }

    override fun observeTopicsForSubject(subjectId: String): Flow<List<Topic>> =
        seededFlow {
            catalogDao.observeActiveTopicsForSubject(subjectId)
                .map { list -> list.map { it.toDomain() } }
        }

    override fun observeAllTopics(): Flow<List<Topic>> =
        seededFlow {
            catalogDao.observeAllActiveTopics()
                .map { list -> list.map { it.toDomain() } }
        }

    override fun observeExamConfigurations(examId: String): Flow<List<ExamConfiguration>> =
        seededFlow {
            catalogDao.observeConfigurationsForExam(examId)
                .map { list -> list.map { it.toDomain() } }
        }

    override suspend fun getAllAuthorities(): List<ExaminationAuthority> =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            catalogDao.getAuthoritiesWithSources().map { it.toDomain() }
        }

    override suspend fun searchAuthorities(
        query: String,
        category: ExamCategory?,
    ): List<ExaminationAuthority> {
        val trimmed = query.trim()
        val all = getAllAuthorities()
        val byCategory = if (category == null) all else all.filter { it.category == category }
        if (trimmed.isEmpty()) return byCategory
        return byCategory.filter { authority ->
            authority.shortName.contains(trimmed, ignoreCase = true) ||
                authority.fullName.contains(trimmed, ignoreCase = true) ||
                authority.classificationLabel.contains(trimmed, ignoreCase = true) ||
                authority.summary.contains(trimmed, ignoreCase = true) ||
                authority.category.displayName.contains(trimmed, ignoreCase = true)
        }
    }

    override suspend fun getAuthorityById(authorityId: String): ExaminationAuthority? =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            catalogDao.getAuthorityById(authorityId)?.toDomain()
        }

    override suspend fun getExamProfilesForAuthority(authorityId: String): List<ExamProfileSummary> =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            catalogDao.getExamsForAuthority(authorityId).map { it.toDomain() }
        }

    override suspend fun getExamProfileById(profileId: String): ExamProfileSummary? =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            catalogDao.getExamById(profileId)?.toDomain()
        }

    override suspend fun getAllExamProfiles(): List<ExamProfileSummary> =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            catalogDao.getExamsWithFocusAreas().map { it.toDomain() }
        }

    override suspend fun getSubjects(): List<Subject> =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            catalogDao.getActiveSubjects().map { it.toDomain() }
        }

    override suspend fun getTopics(): List<Topic> =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            catalogDao.getAllActiveTopics().map { it.toDomain() }
        }
}
