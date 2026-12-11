# Google Play Data Safety Worksheet — CadrePrep (Phase 8 Closed Beta)

**Application ID:** `com.azanahmed.cadreprep`  
**Scope:** Exact mapping of the Phase 8 Closed Beta release (`Billing` and `Ads` **`DISABLED BY DESIGN`**; `firebase-analytics` and `firebase-crashlytics` **not** included in dependencies).

---

## 1. Top-Level Play Console Declarations

| Play Console Prompt | Exact Value | Engineering Evidence |
|---|---|---|
| Does your app collect or share any required user data types? | **Yes** *(strictly optional, only when user signs in with Google or enables AI Assistant; Guest Mode collects zero cloud personal data)* | `AccountRepository.kt`, `FirestoreDataSource.kt`, `AiConsentModal.kt` |
| Is all of the user data collected by your app encrypted in transit? | **Yes** (HTTPS / TLS via Firebase Auth, Firestore, `OkHttpPackDownloader` `https://`-only check, and Firebase AI Logic) | `PackDownloadManager.kt` L56, Firebase Android SDK |
| Do you provide a way for users to request that their data is deleted? | **Yes — Both In-App Deletion and Web Deletion URL** | `AccountDeletionUseCase.kt` + `/hosting/public/account-deletion/index.html` |
| Do you allow users to request deletion of some data without deleting their full account? | **Yes (Local Device Controls)** — Users can clear local Guest data, delete individual saved AI plans/notes, or wipe all local saved AI artifacts via Settings (`account_clear_guest_button`, `settings_ai_clear_button`). | `SettingsScreen.kt`, `AccountScreen.kt` |
| Is any data "Shared" (transferred to third parties outside core service providers acting as data processors)? | **No** *(no ad networks, no data brokers, no `play-services-ads` SDK in APK)* | `app/build.gradle.kts`, `AdPolicy.kt` |

---

## 2. Exact Data Types Collected Matrix

| Category | Play Data Type | Collected? | Optional or Required? | Purposes Selected in Play Console | Evidence & Notes |
|---|---|---|---|---|---|
| **Personal Info** | **Name** | **Yes** *(only if user chooses Google Sign-In)* | Optional | App functionality, Account management | Google display name saved in `/users/{uid}`; Guest Mode = not collected |
| **Personal Info** | **Email address** | **Yes** *(only if user chooses Google Sign-In)* | Optional | App functionality, Account management | Google account email stored in `/users/{uid}`; stripped from moderator `questionReports` |
| **Personal Info** | **User IDs** | **Yes** *(only if user chooses Google Sign-In)* | Optional | App functionality, Account management, Fraud prevention & security | Firebase Auth `uid` scoping Firestore `/users/{uid}`; Guest uses device-local `"guest_local"` only |
| **Personal Info** | **Other personal info** (Profile photo URL) | **Yes** *(if returned by Google account; optional)* | Optional | App functionality | Stored on user profile doc only if signed in |
| **App Activity** | **App interactions / In-app study records** | **Yes** *(when cloud sync or optional AI Assistant is used)* | Optional | App functionality, Personalization (study plans) | Bookmarks, practice/mock summaries, question attempts, Daily Challenge dates, selected exams/goals synced to `/users/{uid}`; AI Tutor sends minimized context only after `AiConsentModal` |
| **App Activity** | **User-generated feedback / reports** | **Yes** *(when user submits Question Report or AI Output Report)* | Optional | App functionality, Fraud prevention & compliance (AI safety/fact-check) | `questionReports` synced only when signed in; `ai_output_reports` saved locally with regex PII redaction |
| **App Info & Performance** | **Diagnostics / Integrity Signals** | **Yes** *(Firebase App Check attestation tokens)* | Required for protected cloud APIs when online | Fraud prevention, security, and compliance | Play Integrity / App Check verification in `AppCheckInitializer.kt`. Zero third-party analytics/Crashlytics SDKs in `app/build.gradle.kts`. |
| **Financial Info** | Purchase history / Payment info | **No** *(Closed Beta)* | N/A | N/A | Phase 7C billing is `DISABLED BY DESIGN` (`billingFeatureEnabled = false`). Re-update worksheet before Phase 7C launch. |
| **Device or Other IDs** | Advertising ID | **No** *(Closed Beta)* | N/A | N/A | Zero AdMob SDK (`play-services-ads` absent) in Phase 8 Closed Beta build. |
| **Location / Contacts / Messages / Photos & Videos / Files / Audio** | All sub-types | **No** | N/A | N/A | Manifest declares only `INTERNET` and `ACCESS_NETWORK_STATE`. |

---

## 3. Ephemeral vs. Stored Cloud Processing Notes
- **AI Tutor / Study Plan / Study Material Requests (`Firebase.ai`):** Processed transiently via Firebase AI Logic with regex PII scrubbing (`AiPrivacySanitizer` strips emails, CNICs, and `+92`/`03` phone numbers). CadrePrep writes **zero** AI prompt/chat transcripts to Firestore and keeps saved AI artifacts (`ai_saved_learning_artifacts`) and `ai_output_reports` strictly in local Room storage.
- **Play Console Pre-Submission Reminder:** Verify that every answer in Google Play Console matches `PHASE_8_IMPLEMENTATION_REPORT.md` and `/docs/PRIVACY_POLICY.md` before submitting Closed Beta for review. If Phase 7C later activates Play Billing or AdMob, mark *Financial Info (Purchase history)* and/or *Device or Other IDs (Advertising ID)* and update this worksheet prior to shipping.
