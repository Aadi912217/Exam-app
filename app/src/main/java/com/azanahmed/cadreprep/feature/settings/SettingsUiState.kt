package com.azanahmed.cadreprep.feature.settings

import com.azanahmed.cadreprep.core.model.AccountProfile
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.core.model.SyncStatusSummary
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserExamPreference

enum class SettingsLegalDialog {
    PRIVACY_POLICY,
    TERMS_OF_SERVICE,
    ACCOUNT_DELETION,
}

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyQuestionTarget: Int = DailyStudyGoal.DEFAULT_TARGET,
    val examPreferences: List<UserExamPreference> = emptyList(),
    val accountProfile: AccountProfile = AccountProfile(),
    val syncStatus: SyncStatusSummary = SyncStatusSummary(),
    val installedPacksCount: Int = 0,
    val activeEntitlementTier: EntitlementTier = EntitlementTier.FREE,
    val aiTutorEnabled: Boolean = true,
    val aiDataUseConsentAccepted: Boolean = false,
    val savedAiPlansCount: Int = 0,
    val savedAiMaterialsCount: Int = 0,
    val showAiDisclosureDialog: Boolean = false,
    val aiStatusMessage: String? = null,
    val activeLegalDialog: SettingsLegalDialog? = null,
)
