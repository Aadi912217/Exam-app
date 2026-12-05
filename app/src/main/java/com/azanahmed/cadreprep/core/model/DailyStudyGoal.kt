package com.azanahmed.cadreprep.core.model

data class DailyStudyGoal(
    val questionsPerDay: Int = DEFAULT_TARGET,
) {
    companion object {
        const val DEFAULT_TARGET = 20
        val PRESET_TARGETS: List<Int> = listOf(10, 20, 30, 50)

        fun sanitize(value: Int?): Int =
            if (value != null && value in PRESET_TARGETS) value else DEFAULT_TARGET
    }
}
