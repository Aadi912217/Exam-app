# Google AdMob & UMP Consent Readiness Guide — CadrePrep

**Document Status:** Phase 7B Policy & Consent Architecture Implemented (`DISABLED BY DESIGN`); Phase 7C SDK Activation Pending Approval  
**Client Modules:** `core/ads/AdPolicy.kt`, `core/ads/AdConsentManager.kt`, `core/model/MonetizationModels.kt`

---

## 1. Phase 7B Safety & Policy Architecture (`IMPLEMENTED` & `TESTED`)

- **No Ad SDK or Fake IDs Bundled in Phase 7B:**
  - `com.google.android.gms:play-services-ads` is deliberately **excluded** from `app/build.gradle.kts` in Phase 7B because Google Mobile Ads crashes on startup if `APPLICATION_ID` meta-data is missing or placeholder-invalid.
  - Zero AdMob App IDs, zero live ad unit IDs, and zero test ad unit IDs exist anywhere in the codebase.
- **Unconditional Assessment Screen Lockout (`AdPolicy.canShowAdAt`):**
  - `AdPolicy.DEFAULT_ADS_ENABLED` is `false`.
  - Even if `adsEnabled` is enabled in Phase 7C, `AdPolicy.canShowAdAt(...)` unconditionally returns `false` whenever `placement.isAssessmentScreen == true`:
    - `AdPlacement.PRACTICE_RUNNER`
    - `AdPlacement.MOCK_RUNNER`
    - `AdPlacement.DAILY_CHALLENGE_RUNNER`
    - `AdPlacement.EXAM_RESULT_SCORING`
    - `AdPlacement.MISTAKES_REVIEW`
- **Supporter & UMP Consent Gates:**
  - `entitlementSummary.isAdFree == true` disables all future ad slots.
  - Non-assessment future slots (`HOME_BANNER_SLOT_FUTURE`, `PACK_CATALOG_FOOTER_FUTURE`) remain suppressed unless `consentState` is `ConsentUiState.OBTAINED` or `ConsentUiState.NOT_REQUIRED`.

---

## 2. Phase 7C Activation Checklist *(MANUAL ACTION REQUIRED — After Stakeholder Approval)*

1. **AdMob Account & App Registration:**
   - Register `CadrePrep` (`com.azanahmed.cadreprep`) in Google AdMob, obtain the production **AdMob App ID**, and create banner/native ad unit IDs strictly for non-assessment placements (`HOME_BANNER_SLOT_FUTURE`, `PACK_CATALOG_FOOTER_FUTURE`).
   - Block misleading "Download / Start Exam" ad categories in AdMob Brand Safety controls.
2. **Android Manifest & Dependencies:**
   - Add `com.google.android.gms:play-services-ads` and Google User Messaging Platform (`com.google.android.ump:user-messaging-platform`) via `libs.versions.toml` and `app/build.gradle.kts`.
   - Declare `<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" android:value="@string/admob_app_id"/>` inside `AndroidManifest.xml` (using environment/build-config values rather than committing live secrets if gated per build).
3. **Replace `DefaultAdConsentManager` Stub with Live UMP Flow:**
   - Call `UserMessagingPlatform.getConsentInformation(context)` inside `refreshConsentReadiness()` and expose a Privacy Options entry point in `Settings` / `MembershipScreen` when `privacyOptionsRequired == true`.
4. **Update Play Store Data Safety & `app-ads.txt` (Phase 8):**
   - Declare Advertising ID / Ad interaction telemetry accurately in Play Console Data Safety and publish `app-ads.txt` on the verified developer domain before production rollout.
