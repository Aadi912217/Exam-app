package com.azanahmed.cadreprep.core.data

import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority

interface DirectoryRepository {
    fun getAllAuthorities(): List<ExaminationAuthority>

    fun getAuthoritiesByCategory(category: ExamCategory?): List<ExaminationAuthority>

    fun searchAuthorities(query: String, category: ExamCategory?): List<ExaminationAuthority>

    fun getAuthorityById(authorityId: String): ExaminationAuthority?

    fun getExamProfilesForAuthority(authorityId: String): List<ExamProfileSummary>

    fun getExamProfileById(profileId: String): ExamProfileSummary?

    fun getAllExamProfiles(): List<ExamProfileSummary>

    fun getCoreSubjects(): List<String>
}

class SeedDirectoryRepository : DirectoryRepository {
    override fun getAllAuthorities(): List<ExaminationAuthority> = DirectorySeedData.authorities

    override fun getAuthoritiesByCategory(category: ExamCategory?): List<ExaminationAuthority> =
        if (category == null) {
            DirectorySeedData.authorities
        } else {
            DirectorySeedData.authorities.filter { it.category == category }
        }

    override fun searchAuthorities(
        query: String,
        category: ExamCategory?,
    ): List<ExaminationAuthority> {
        val trimmed = query.trim()
        return getAuthoritiesByCategory(category).filter { authority ->
            if (trimmed.isEmpty()) {
                true
            } else {
                authority.shortName.contains(trimmed, ignoreCase = true) ||
                    authority.fullName.contains(trimmed, ignoreCase = true) ||
                    authority.classificationLabel.contains(trimmed, ignoreCase = true) ||
                    authority.summary.contains(trimmed, ignoreCase = true) ||
                    authority.category.displayName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    override fun getAuthorityById(authorityId: String): ExaminationAuthority? =
        DirectorySeedData.authorities.firstOrNull { it.id == authorityId }

    override fun getExamProfilesForAuthority(authorityId: String): List<ExamProfileSummary> =
        DirectorySeedData.examProfiles.filter { it.authorityId == authorityId }

    override fun getExamProfileById(profileId: String): ExamProfileSummary? =
        DirectorySeedData.examProfiles.firstOrNull { it.id == profileId }

    override fun getAllExamProfiles(): List<ExamProfileSummary> = DirectorySeedData.examProfiles

    override fun getCoreSubjects(): List<String> = DirectorySeedData.coreSubjectNames
}
