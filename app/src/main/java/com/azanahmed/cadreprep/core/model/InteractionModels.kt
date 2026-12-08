package com.azanahmed.cadreprep.core.model

enum class QuestionReportReason(val label: String) {
    WRONG_ANSWER("Wrong Answer Key"),
    TYPO_GRAMMAR("Typo or Grammar Issue"),
    OUTDATED_FACT("Outdated Fact"),
    AMBIGUOUS_QUESTION("Ambiguous Question"),
    SYLLABUS_MISMATCH("Syllabus / Subject Mismatch"),
    OTHER("Other Issue"),
}

enum class ReportLocalStatus {
    QUEUED_LOCAL,
    PENDING_SYNC,
    SYNCED,
}

data class BookmarkEntry(
    val questionId: String,
    val createdAtEpochMs: Long,
    val question: Question,
)

data class QuestionReport(
    val reportId: String,
    val questionId: String,
    val contentVersion: Int,
    val reportType: QuestionReportReason,
    val details: String,
    val createdAtEpochMs: Long,
    val localStatus: ReportLocalStatus,
) {
    companion object {
        const val MAX_DETAILS_LENGTH = 500
    }
}
