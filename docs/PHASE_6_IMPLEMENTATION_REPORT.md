# Phase 6 Implementation & Acceptance Report — CadrePrep

**Product:** CadrePrep — *"Prepare with purpose."*  
**Tagline:** *Prepare with purpose.*  
**Application ID / Namespace:** `com.azanahmed.cadreprep`  
**Phase:** Phase 6 — AI Tutoring & Intelligent Learning Assistance (+ Verification of Phase 5 Baseline)  
**Document Status:** Implemented & Verified Locally (All 77 offline unit/Room/Compose Robolectric checks passing + `FirebaseAiLiveSmokeTest` `@Ignore`d in offline container; Release Kotlin, Lint, Release Assets, and 9/9 Firestore Rules checks passing)

---

## 1. Executive Summary

Phase 6 integrates strictly optional, non-blocking generative AI assistance into **CadrePrep** using **Firebase AI Logic (`Firebase.ai`)** and **Firebase App Check**, while preserving 100% offline reliability for Practice, Mock Examinations, Analytics, Mistakes Revision, Daily Challenge, and Content Packs.

Every design constraint and safety boundary was implemented and verified:
- **Zero embedded API keys:** No `GEMINI_API_KEY` in Kotlin source or `BuildConfig`; `.env.example` retains only a commented placeholder.
- **Zero active-exam AI leakage:** `MockRunnerScreen` strictly excludes AI Tutor UI and invocation paths; AI Question Tutor is permitted only in Practice Immediate Feedback, Practice Result Review, Submitted Mock Review, and Mistakes Revision.
- **Local-only AI storage:** Saved Study Plans and Study Notes reside in Room v5 (`ai_saved_learning_artifacts`, `MIGRATION_4_5`), never enter `pending_sync_ops` or Firestore, reassign cleanly under Guest-to-Google merge, and are deleted during category clear actions or `AccountDeletionUseCase`.

### Environment, Git & Live-Test Limitations (Honest Disclosure)
1. **No Git Metadata:** The workspace at `/app/applet` has **no `.git` repository** (`git status` fails with `not a git repository`). No git branches or commits were created or claimed from this environment.
2. **Offline AI Gateway Testing vs Live Gemini Inference:** Automated unit and Robolectric UI suites validate routing, privacy redaction, rate limiting, Room v5 migration, consent blocking, streaming UI states, cancellation, error states, and active-mock isolation deterministically via `FakeAiTutorGateway` inside `TestAppContainer`. `FirebaseAiLiveSmokeTest` (targeting live `FirebaseAiTutorGateway` + `configureAppCheck`) remains `@Ignore`d in headless offline test runs because live Gemini calls require Google Play Services / App Check registration and internet access.

---

## 2. Phase 5 Baseline Audit Resolution Summary

Prior to Phase 6 completion, missing Phase 5 documentation deliverables (`docs/PHASE_5_IMPLEMENTATION_REPORT.md` and `docs/FIREBASE_SETUP.md`) were created and verified directly against the codebase:
- Confirmed `FirebaseEnvironment` binds strictly to `R.string.firestore_database_id` (`ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb`).
- Confirmed `GoogleAuthClient` uses Credential Manager Google Sign-In exclusively (zero `signInAnonymously()`).
- Confirmed `firestore.rules` passes `9/9` emulator tests (`node --test firestore.test.js`).
- Upgraded `MainActivity.onCreate()` to call `configureAppCheck(this, intent)` early with `DebugAppCheckProviderFactory` (supporting `FIREBASE_APPCHECK_DEBUG_TOKEN` synchronous `SharedPreferences.commit()` persistence) in debug and `RecaptchaAppCheckProviderFactory` / `PlayIntegrityAppCheckProviderFactory` in release.

---

## 3. Room Schema Upgrade: v4 -> v5 (`CadrePrepDatabase`)

- **Schema Version:** `5` (`38` entities total; `identityHash = 136459bf6d0053204b649d4420879116`).
- **Exported Schema:** Verified present at `app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/5.json`.
- **Non-Destructive `MIGRATION_4_5` (`DatabaseMigrations.kt`):**
  - Creates `ai_saved_learning_artifacts` (`artifact_id` PK, `owner_id`, `artifact_type` [`STUDY_PLAN` | `STUDY_MATERIAL`], `title`, `subject_id`, `topic_id`, `content_json`, `summary_text`, `model_id`, `prompt_version`, `created_at_epoch_ms`, `updated_at_epoch_ms`) with composite index `idx_asla_owner_type_updated`.
  - Preserves all Phase 1–5 tables with `0` foreign-key violations (`PRAGMA foreign_key_check == 0`).
  - Integrated into `AccountMergeUseCase` (local-only `owner_id` reassignment without creating `pending_sync_ops`) and `OwnerDataDao.purgeAllLocalDataForOwner(ownerId)`.

---

## 4. Phase 6 Implemented Components

### 4.1 Domain, Data & Policy Guardrails (`core/firebase`, `core/model`, `core/datastore`, `feature/ai/data`, `feature/ai/domain`)
- `AppCheckInitializer.kt` — Early startup initialization (`MainActivity.onCreate`) for Debug/reCAPTCHA/Play Integrity App Check.
- `AiCoreModels.kt` / `AiModels.kt` — `AiPolicyConstants` (`PRIMARY_MODEL_ID = "gemini-4-hydrogen"`, `FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"`, `PRIMARY_TIMEOUT_MS = 25_000L`, `FALLBACK_TIMEOUT_MS = 35_000L`, `MAX_FOLLOW_UP_CHARS = 500`, `MAX_CONVERSATION_TURNS = 6`, `MIN_COOLDOWN_BETWEEN_REQUESTS_MS = 1_500L`, `DAILY_AI_REQUEST_SOFT_CAP = 60`), `AiStreamState`, `StudyPlanDraft`, `StudyMaterialNote`, `AiQuestionContext`.
- `FirebaseAiTutorGateway.kt` — `Firebase.ai(app, GenerativeBackend.googleAI())` streaming text chat (`generateContentStream` / `startChat`) and structured JSON study plans (`Schema.obj(...)` + `responseMimeType = "application/json"`), pairing `ThinkingLevel.LOW` primary with `ThinkingLevel.MINIMAL` fallback.
- `AiModelRouterPolicy.kt` — Failover strictly allowed on timeouts and transient `502`/`503`/`504`/overload; forbidden on `CancellationException`, HTTP `400`, HTTP `401`/`403` App Check rejection, and HTTP `429` / `QuotaExceededException`.
- `AiPrivacySanitizer.kt` & `AiResponseValidator.kt` — Regex redaction for emails, CNICs, and `+92`/`03` phone numbers; blocks `RETIRED`/`ARCHIVED` (and release-blocked dev samples) from remote AI; minimizes analytics inputs; validates study plan taxonomy IDs and day/minute bounds with max `1` controlled repair retry.
- `AiUsageLimiter.kt` — Mutex-protected duplicate rejection, `1,500 ms` cooldown, and `60/day` PKT daily cap.
- `DataStorePreferencesRepository.kt` — `ai_tutor_enabled`, `ai_data_consent_accepted`, `ai_consent_version`, `ai_consent_epoch_ms`.

### 4.2 Presentation & UI (`feature/ai/presentation`, `feature/ai/ui`, Navigation & Feature Integrations)
- **`AiConsentModal.kt`:** Explicit first-use data-use consent disclosure; declining sends zero network requests.
- **`AiTutorBottomSheet.kt` + `AiQuestionTutorViewModel.kt`:** Quick prompts (`Why is this correct?`, `Why other options are wrong`, `Simplify step by step`, `Common exam trap`), bounded 500-char follow-up input, streaming partial output, mid-stream cancellation, offline/quota/App Check error states, and verification disclaimer. Embedded in `PracticeRunnerScreen` (post-reveal only), `PracticeResultScreen`, `MockReviewScreen`, and `MistakesHubScreen`.
- **`AiTutorHubScreen.kt`:** Entry hub accessible from Home (`HomeScreen` `AiTutorCard`, hidden when `aiTutorEnabled == false`) and Analytics.
- **`AiStudyPlanScreen.kt` + `AiStudyPlanViewModel.kt`:** Generates 3–7 day personalized plans grounded in local analytics & active mistakes without ever overwriting `dailyQuestionTarget`; supports minute edits, deep-links back into Practice/Mocks/Daily Challenge, offline Room saving, and deletion.
- **`AiStudyMaterialScreen.kt` + `AiStudyMaterialViewModel.kt`:** Generates focused topic notes (`Structured Notes`, `Step-by-Step Rules`, `Mistakes & Traps`) with prominent temporal caution banner for Current Affairs (`supportsTemporalExpiry = true`), offline Room saving, and deletion.
- **`SettingsScreen.kt` & `SettingsViewModel.kt`:** Toggle to enable/disable AI Study Assistant and one-tap `Clear AI Plans` / `Clear AI Notes` local purge controls.

### 4.3 Stability Fixes Completed During Final Verification
- **Robolectric Test Isolation (`app/src/test/resources/robolectric.properties`):** Configured `application=android.app.Application` so per-test `TestAppContainer` instances never contend with leaked `CadrePrepApplication` background SQLite/DataStore initialization tasks across the 22 test suites.
- **`HomeViewModel` Room Observer Ordering (`HomeViewModel.kt`):** Sequenced `autoSubmitExpiredAttemptUseCase.sweepExpiredAttempts()` ahead of `sessionFeed` Room `Flow` subscriptions via `flatMapLatest`, eliminating a Room `InvalidationTracker` race on expired active mock auto-submission.
- **`CadrePrepAppRobolectricTest` Async Readiness:** Updated 4 shell readiness assertions to wait for rendered navigation semantics rather than calling `waitForIdle()` during async `MainViewModel` startup.

---

## 5. Verification Evidence Summary

| Check / Command | Scope & Outcome |
|---|---|
| `./gradlew :app:testDebugUnitTest --console=plain` (and verified across 3 consecutive `--rerun` runs) | **PASSED:** `22` test classes, **`78` total tests (`77` passed, `1` skipped [`FirebaseAiLiveSmokeTest`], `0` failures, `0` errors)**. Includes `CadrePrepMigration4To5Test` (`2`), `AiPolicyAndSchemaTest` (`4`), `CadrePrepPhase6RobolectricTest` (`3`), plus all Phase 1–5 suites. |
| `./gradlew :app:compileReleaseKotlin --console=plain` | **PASSED:** Clean release Kotlin compilation (with existing non-blocking compiler warnings in `RoomAnalyticsRepository.kt` and `DailyChallengeUseCases.kt`). |
| `./gradlew :app:lintDebug --console=plain` | **PASSED:** `0` Android Lint errors (`abortOnError` default satisfied). |
| `./gradlew :app:mergeReleaseAssets --console=plain` | **PASSED:** Release assets contain only `seed/catalog_seed_v1.json`; `dev_questions_pack_v1.json` is excluded. |
| `firebase emulators:exec --only firestore "node --test firestore.test.js"` | **PASSED:** `9 / 9` Firestore security rules tests passed (`0` failures). |
| `compile_applet` | **PASSED** (Final verification after documentation updates). |
