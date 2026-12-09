# AI Tutor & Firebase AI Logic Setup Guide — CadrePrep

**Product:** CadrePrep — *"Prepare with purpose."*  
**Application ID / Namespace:** `com.azanahmed.cadreprep`  
**Firebase Project ID:** `gen-lang-client-0115949129`  
**AI SDK:** Firebase AI Logic (`com.google.firebase:firebase-ai` via Firebase BoM `35.1.0`)  
**Generative Backend:** Gemini Developer API (`GenerativeBackend.googleAI()`) — **no `GEMINI_API_KEY` embedded in APK or `.env`**

---

## 1. Security & Keyless Architecture

CadrePrep implements all Phase 6 AI capabilities using **Firebase AI Logic** (`Firebase.ai`) paired with **Firebase App Check**:

1. **Zero Client API Keys:**
   - `.env.example` retains `# GEMINI_API_KEY=MY_GEMINI_API_KEY` commented out, and no `.env` file or hardcoded API key exists anywhere in source code or build config.
   - `FirebaseAiTutorGateway.kt` connects exclusively via `Firebase.ai(app = app, backend = GenerativeBackend.googleAI())`.
2. **Early App Check Initialization (`MainActivity.onCreate` -> `configureAppCheck`):**
   - `AppCheckInitializer.kt` executes at startup before `setContent` and ViewModel creation.
   - **Debug builds (`BuildConfig.DEBUG == true`):** Installs `DebugAppCheckProviderFactory` and supports persisting `FIREBASE_APPCHECK_DEBUG_TOKEN` from launch intent extras into `SharedPreferences` via synchronous `.commit()`.
   - **Release builds (`BuildConfig.DEBUG == false`):** Uses `RecaptchaAppCheckProviderFactory` when `R.string.recaptcha_site_key` is present, falling back to `PlayIntegrityAppCheckProviderFactory` when `recaptcha_site_key` is absent.
   - HTTP `401`/`403` / App Check failures are mapped directly to `AiErrorKind.APP_CHECK_REJECTED` and **never** fail over silently across models.

---

## 2. Model Routing, Timeouts & Failover Policy (`AiPolicyConstants` / `AiModelRouterPolicy`)

| Role | Model ID | Thinking Level | Request Timeout | Trigger |
|---|---|---|---|---|
| **Primary Model** | `gemini-4-hydrogen` | `ThinkingLevel.LOW` | `25,000 ms` (`25s`) | Default for Question Tutor chat, Study Material Notes, and Structured Study Plans (`Schema.obj(...)`) |
| **Fallback Model** | `gemini-3.5-flash-lite` | `ThinkingLevel.MINIMAL` | `35,000 ms` (`35s`) | **Only** on `TimeoutCancellationException`, `RequestTimeoutException`, or transient HTTP `502`/`503`/`504` / service overload |

**Strict Non-Failover Rules (`AiModelRouterPolicy.shouldFailoverToSecondary`):**
- Never fails over on `CancellationException` (user cancel).
- Never fails over on HTTP `401`/`403` or App Check rejection (`APP_CHECK_REJECTED`).
- Never fails over on HTTP `400` Bad Request.
- Never fails over on `QuotaExceededException` or HTTP `429` / rate-limit errors (`QUOTA_EXCEEDED`).

---

## 3. Privacy, Consent & Usage Guardrails

1. **Explicit First-Use Consent (`AiConsentModal.kt` + `DataStorePreferencesRepository`):**
   - Stored locally in DataStore (`ai_tutor_enabled`, `ai_data_consent_accepted`, `ai_consent_version = 1`, `ai_consent_epoch_ms`).
   - Declining the consent modal cancels without dispatching any network call.
   - Users can disable AI entirely from **Settings -> AI Study Assistant** without affecting offline Practice, Mock Exams, Mistakes Revision, Analytics, or Daily Challenge.
2. **PII Redaction & Payload Minimization (`AiPrivacySanitizer.kt`):**
   - Strips email addresses, Pakistani CNIC numbers (`\d{5}-?\d{7}-?\d`), and `+92`/`03` phone numbers from candidate prompts (`MAX_FOLLOW_UP_CHARS = 500`, `MAX_CONVERSATION_TURNS = 6`).
   - Blocks `RETIRED` or `ARCHIVED` questions (and unverified development samples when `isDebugContentAllowed == false`) from remote AI requests.
   - Study Plan payloads exclude account `uid`, display name, and email, sending only anonymized aggregate accuracy, active mistake count, weak topic IDs, and selected authority short names.
3. **Client-Side Cooldown & Daily Soft Cap (`AiUsageLimiter.kt`):**
   - Prevents duplicate concurrent in-flight requests per key.
   - Enforces a `1,500 ms` cooldown between consecutive AI requests.
   - Enforces a `60` requests/day (`Asia/Karachi` PKT date rollover) local soft cap.
4. **Structured Study Plan Validation (`AiResponseValidator.kt`):**
   - Verifies JSON returned by `Schema.obj(...)` matches active local `subjectId` and `topicId` taxonomies (1 controlled repair retry max before failing cleanly with `INVALID_STRUCTURED_RESPONSE`).
   - AI study plans **never** overwrite the user's `dailyQuestionTarget` preference.

---

## 4. Academic Integrity & Temporal Caution Boundaries

- **Strictly Excluded From Active Timed Mocks:** `MockRunnerScreen` and its ViewModel contain **zero** references to AI Tutor buttons, sheets, or gateways.
- **Permitted Contextual Entry Points:** `PracticeRunnerScreen` (only after Immediate Feedback answer reveal), `PracticeResultScreen`, `MockReviewScreen` (submitted mocks only), `MistakesHubScreen`, `AnalyticsOverviewScreen`, `HomeScreen` (`AiTutorCard`, hidden if AI disabled), and `AiTutorHubScreen`.
- **Mandatory Disclaimers & Temporal Caution:** Every AI Tutor sheet, Study Material screen, and Study Plan screen renders a visible verification disclaimer. Current Affairs topics (`supportsTemporalExpiry = true`) also display a mandatory verification caution banner reminding candidates to confirm dates and statutory facts against official circulars.
- **100% Local AI Storage (`ai_saved_learning_artifacts`):** Saved AI study plans and study notes reside in Room v5 scoped by `owner_id`, are never written to `pending_sync_ops` or Firestore, transfer locally on explicit Guest-to-Google merge, and can be deleted individually, cleared per category in Settings, or purged on Account Deletion.

---

## 5. Manual Live Smoke Verification (`FirebaseAiLiveSmokeTest`)

`app/src/test/java/com/azanahmed/cadreprep/feature/ai/FirebaseAiLiveSmokeTest.kt` is marked `@Ignore` for offline container CI runs because real Gemini inference requires internet connectivity and registered Firebase App Check attestation.

To verify live Gemini streaming on a connected Firebase project (`gen-lang-client-0115949129`):
1. Ensure Firebase AI Logic / Gemini Developer API is enabled in Firebase Console for project `gen-lang-client-0115949129`.
2. Register your debug App Check UUID under **Firebase Console -> App Check -> Apps -> Manage debug tokens** (or pass `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra in debug builds).
3. Temporarily remove `@Ignore` locally on `FirebaseAiLiveSmokeTest` and run:
   ```bash
   ./gradlew :app:testDebugUnitTest --tests "com.azanahmed.cadreprep.feature.ai.FirebaseAiLiveSmokeTest"
   ```
   Restore `@Ignore` before committing CI test suites.
