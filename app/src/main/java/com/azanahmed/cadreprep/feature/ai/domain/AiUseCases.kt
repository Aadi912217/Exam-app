package com.azanahmed.cadreprep.feature.ai.domain

import com.azanahmed.cadreprep.core.model.AiArtifactType
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import com.azanahmed.cadreprep.feature.ai.data.AiTutorRepository
import com.azanahmed.cadreprep.feature.analytics.domain.AnalyticsOverview
import kotlinx.coroutines.flow.Flow

class ExplainQuestionWithAiUseCase(
    private val repository: AiTutorRepository,
) {
    operator fun invoke(
        context: AiQuestionContext,
        preset: AiQuickPrompt?,
        followUpText: String? = null,
        priorTurns: List<AiConversationTurn> = emptyList(),
    ): Flow<AiStreamState> = repository.explainQuestionStream(
        context = context,
        preset = preset,
        followUpText = followUpText,
        priorTurns = priorTurns,
    )
}

class GenerateAiStudyPlanUseCase(
    private val repository: AiTutorRepository,
) {
    suspend operator fun invoke(
        overview: AnalyticsOverview,
        subjects: List<Subject>,
        topics: List<Topic>,
        selectedAuthorityShortNames: List<String>,
        dailyQuestionTarget: Int,
        dailyMinutesBudget: Int,
        targetDays: Int,
        focusPreference: StudyPlanFocusPreference,
    ): Result<StudyPlanDraft> = repository.generateStudyPlan(
        overview = overview,
        subjects = subjects,
        topics = topics,
        selectedAuthorityShortNames = selectedAuthorityShortNames,
        dailyQuestionTarget = dailyQuestionTarget,
        dailyMinutesBudget = dailyMinutesBudget,
        targetDays = targetDays,
        focusPreference = focusPreference,
    )
}

class GenerateAiStudyMaterialUseCase(
    private val repository: AiTutorRepository,
) {
    operator fun invoke(
        subject: Subject,
        topic: Topic,
        style: StudyMaterialStyle,
        customFocus: String? = null,
    ): Flow<AiStreamState> = repository.generateStudyMaterialStream(
        subject = subject,
        topic = topic,
        style = style,
        customFocus = customFocus,
    )
}

class ManageSavedAiArtifactsUseCase(
    private val repository: AiTutorRepository,
) {
    fun observeStudyPlans(): Flow<List<SavedAiArtifactSummary>> =
        repository.observeSavedArtifacts(AiArtifactType.STUDY_PLAN)

    fun observeStudyMaterials(): Flow<List<SavedAiArtifactSummary>> =
        repository.observeSavedArtifacts(AiArtifactType.STUDY_MATERIAL)

    suspend fun saveStudyPlan(draft: StudyPlanDraft): String =
        repository.saveStudyPlan(draft)

    suspend fun saveStudyMaterial(note: StudyMaterialNote): String =
        repository.saveStudyMaterial(note)

    suspend fun deleteArtifact(artifactId: String) =
        repository.deleteArtifact(artifactId)

    suspend fun clearStudyPlans() =
        repository.clearSavedArtifacts(AiArtifactType.STUDY_PLAN)

    suspend fun clearStudyMaterials() =
        repository.clearSavedArtifacts(AiArtifactType.STUDY_MATERIAL)
}
