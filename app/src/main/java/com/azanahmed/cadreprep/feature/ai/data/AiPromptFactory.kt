package com.azanahmed.cadreprep.feature.ai.data

import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.feature.ai.domain.AiQuestionContext
import com.azanahmed.cadreprep.feature.ai.domain.AiQuickPrompt
import com.azanahmed.cadreprep.feature.ai.domain.StudyMaterialStyle

object AiPromptFactory {

    val questionTutorSystemInstruction: String = """
        You are CadrePrep's AI Study Assistant helping Pakistani competitive exam candidates understand MCQs (FPSC, PPSC, NTS, ETEA, KPPSC, GB).
        Rules:
        1. Anchor every answer strictly to the provided verified question, options, correct option, explanation, and source reference.
        2. Never invent official syllabus percentages, cutoffs, exam schedules, or override the verified correct option.
        3. Be concise (120-240 words), structured with short bullet points or step-by-step math where helpful.
        4. If a user asks about current affairs dates or laws, remind them to cross-check official notifications.
    """.trimIndent()

    fun buildQuestionExplanationPrompt(
        context: AiQuestionContext,
        preset: AiQuickPrompt?,
        followUpText: String?,
    ): String {
        val optionsText = context.options.joinToString("\n") { (label, text) ->
            "  $label. $text"
        }
        val cleanFollowUp = followUpText?.let { AiPrivacySanitizer.sanitizeUserInput(it) }?.takeIf { it.isNotBlank() }
        val taskInstruction = cleanFollowUp
            ?: preset?.instruction
            ?: AiQuickPrompt.WHY_CORRECT.instruction

        return buildString {
            appendLine("Subject: ${context.subjectName} | Topic: ${context.topicName} | Difficulty: ${context.difficulty.label}")
            appendLine("Question: ${context.statement}")
            appendLine("Options:")
            appendLine(optionsText)
            appendLine("Verified Correct Option ID: ${context.correctOptionId.uppercase()}")
            context.selectedOptionId?.let {
                appendLine("Candidate Selected Option ID: ${it.uppercase()}")
            }
            appendLine("Verified Local Explanation: ${context.explanation}")
            if (context.distractorExplanation.isNotBlank()) {
                appendLine("Distractor Note: ${context.distractorExplanation}")
            }
            appendLine("Authoritative Source Reference: ${context.sourceTitle} (${context.sourceReference})")
            appendLine()
            appendLine("Student Request: $taskInstruction")
        }.trim()
    }

    val studyPlanSystemInstruction: String = """
        You are CadrePrep's Study Plan Assistant for Pakistani competitive exam preparation.
        Output ONLY valid JSON matching the requested schema.
        Rules:
        1. Every subjectId and topicId MUST come verbatim from the ALLOWED TAXONOMY list below, or be null. Never invent new IDs.
        2. Never claim or invent official FPSC/PPSC/NTS/ETEA/KPPSC exam weightage percentages or merit formulas.
        3. Keep each day's estimatedMinutes between 15 and 180 and recommendedQuestions between 5 and 60.
        4. Use actionType values strictly from: PRACTICE_TOPIC, REVISE_MISTAKES, PRACTICE_SUBJECT, DAILY_CHALLENGE, MOCK_BLUEPRINT.
        5. Keep rationales concise and grounded in the candidate's weak topics, active mistakes count, and study budget.
    """.trimIndent()

    fun buildStudyPlanPrompt(input: MinimizedStudyPlanInput): String = buildString {
        appendLine("Generate a ${input.targetDays}-day personalized preparation plan.")
        appendLine("Focus Preference: ${input.focusPreference.label} — ${input.focusPreference.promptGuidance}")
        appendLine("Daily Study Budget: ${input.dailyMinutesBudget} minutes/day | Current User Daily Goal: ${input.userDailyQuestionTarget} questions/day")
        appendLine("Active Mistakes Requiring Revision: ${input.activeMistakesCount}")
        if (input.selectedAuthorityShortNames.isNotEmpty()) {
            appendLine("Selected Exam Pathways: ${input.selectedAuthorityShortNames.joinToString(", ")}")
        }
        appendLine()
        appendLine("Weak Topics (90-day qualified):")
        if (input.weakTopics.isEmpty()) {
            appendLine("  None qualified yet.")
        } else {
            input.weakTopics.forEach { wt ->
                appendLine("  - topicId=${wt.topicId}, subjectId=${wt.subjectId}, name=${wt.topicName}, accuracy=${wt.accuracyPercent}%")
            }
        }
        appendLine()
        appendLine("Subject Summaries:")
        input.subjects.forEach { s ->
            appendLine("  - subjectId=${s.subjectId}, name=${s.subjectName}, accuracy=${s.accuracyPercent}%, distinctAttempted=${s.attemptedQuestions}")
        }
        appendLine()
        appendLine("ALLOWED TAXONOMY (subjectId -> topicIds):")
        val topicsBySubject = input.topicToSubjectMap.entries.groupBy({ it.value }, { it.key })
        input.validSubjectIds.sorted().forEach { sid ->
            val tids = topicsBySubject[sid].orEmpty().sorted().joinToString(", ")
            appendLine("  $sid: [$tids]")
        }
    }.trim()

    fun buildStudyPlanRepairPrompt(
        originalPrompt: String,
        validationError: String,
    ): String = buildString {
        appendLine(originalPrompt)
        appendLine()
        appendLine("PREVIOUS RESPONSE FAILED STRICT VALIDATION: $validationError")
        appendLine("Regenerate the complete JSON strictly obeying every rule and exact ID from ALLOWED TAXONOMY.")
    }.trim()

    val studyMaterialSystemInstruction: String = """
        You are CadrePrep's Study Material Assistant creating crisp revision sheets for Pakistani competitive exams.
        Rules:
        1. Organize output clearly with headings and concise bullet points (180-320 words).
        2. For Mathematics/Quantitative items, walk through formulas and steps explicitly.
        3. For English grammar/usage, show rule + short contrast example.
        4. For Pakistan Affairs, Islamic Studies, Constitutional History, or General Knowledge, state well-established facts only and never fabricate dates, clauses, or citations.
        5. For Current Affairs topics, remind candidates that appointments, indices, and policies change and must be verified against official bulletins.
    """.trimIndent()

    fun buildStudyMaterialPrompt(
        subjectName: String,
        topicName: String,
        style: StudyMaterialStyle,
        supportsTemporalExpiry: Boolean,
        customFocus: String?,
    ): String {
        val cleanFocus = customFocus?.let { AiPrivacySanitizer.sanitizeUserInput(it) }?.takeIf { it.isNotBlank() }
        return buildString {
            appendLine("Subject: $subjectName")
            appendLine("Topic: $topicName")
            appendLine("Material Format: ${style.label} — ${style.guidance}")
            if (supportsTemporalExpiry) {
                appendLine("Note: This subject has time-sensitive facts; clearly advise checking recent official updates.")
            }
            if (cleanFocus != null) {
                appendLine("Candidate Focus Request (max ${AiPolicyConstants.MAX_FOLLOW_UP_CHARS} chars): $cleanFocus")
            }
            appendLine("Produce a clean revision sheet ready for quick study.")
        }.trim()
    }
}
