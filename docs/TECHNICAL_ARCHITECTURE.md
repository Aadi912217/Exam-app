# Technical Architecture Document — CadrePrep

**Document Status:** Phase 7A & 7B Implemented (`com.azanahmed.cadreprep`); Phase 7C Live Billing/AdMob Activation Pending Approval  
**Current Phase 7B Stack:** Kotlin `2.4.21`, Jetpack Compose, Material 3, Room `2.7.0` (v6, `39` tables, KSP `2.3.14`), DataStore Preferences `1.1.7`, Navigation Compose `2.8.9`, `kotlinx-serialization-json` `1.13.0`, WorkManager `2.10.1`, OkHttp `4.10.0`, Firebase BoM `35.1.0` (Firestore, Auth, App Check, `firebase-ai`), Credential Manager `1.5.0`, Play Billing `billing-ktx:7.1.1` (gated off in Phase 7B), native Compose `Canvas` charts + Internal Admin Web CMS (`/admin/`, React `19.0.0`, Vite `6.1.0`, TypeScript `5.7.2`, Firebase JS SDK `11.4.0`) + CLI Custom-Claim Tooling (`/scripts/admin/`) + Python Pack Compiler (`/tools/pack-compiler/`)  
**Deferred Until Phase 7C Approval:** Live Play Console SKUs, server-side Google Play Developer API receipt verifier, and Google Mobile Ads (`play-services-ads`) / UMP SDK activation

---

## 1. Workspace Baseline & Toolchain Inventory

All architectural decisions align strictly with the verified project configuration in `gradle/libs.versions.toml` and `app/build.gradle.kts` (no invented versions):

- **Build & Language:** Android Gradle Plugin `9.1.1`, Kotlin `2.4.21`, KSP `2.3.14`, Java 11 bytecode target (`gradle` CLI in headless container environments).
- **SDK Levels:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`.
- **UI & Navigation:** Compose BOM `2024.09.00`, Material 3, Material Icons Extended, Navigation Compose `2.8.9`, Activity Compose `1.10.1`, Lifecycle Compose `2.8.7`.
- **Local Persistence:** Room `2.7.0` (`room-runtime`, `room-ktx`, `room-testing`, `room-compiler` via KSP with `room.schemaLocation` -> `app/schemas/`), DataStore Preferences `1.1.7`.
- **Networking & Serialization:** `kotlinx-serialization-json` `1.13.0` (added and enabled in Phase 1 for Navigation Compose type-safe `@Serializable` routes); Retrofit `2.12.0`, OkHttp `4.10.0`, Moshi `1.15.2` reserved in `libs.versions.toml` and commented out in `app/build.gradle.kts` until Phase 5+.
- **Async:** Kotlin Coroutines `1.10.2` (`coroutines-core`, `coroutines-android`, `coroutines-test`).
- **Firebase & Identity:** Firebase BoM `35.1.0` (`firebase-firestore`, `firebase-auth`, `firebase-ai`, `firebase-appcheck-recaptcha`, `firebase-appcheck-debug`), Jetpack Credential Manager `1.5.0`, Google Identity (`googleid` `1.1.1`).
- **Testing:** JUnit `4.13.2`, Robolectric `4.16.1`, Compose UI Test, Coroutines Test.
- **Analytics Visualization (Phase 4):** Native Jetpack Compose `Canvas` charts (`AnalyticsCharts.kt`) driven directly from Room `AnalyticsSnapshot` aggregates without adding heavyweight external charting dependencies.
- **Monetization & Compliance Readiness (Phase 7B):** Google Play Billing (`com.android.billingclient:billing-ktx:7.1.1`) compiled behind `PlayBillingGateway(billingFeatureEnabled = false)`. Google Mobile Ads (`play-services-ads`) is deliberately omitted until Phase 7C provides a real AdMob App ID (preventing manifest initialization crashes while enforcing `AdPolicy` and `DefaultAdConsentManager` readiness invariants).

---

## 2. Client Application Architecture

### 2.1 Layered MVVM + Clean Repository Pattern
The app follows a pragmatic 3-layer **MVVM + Repository** architecture optimized for offline-first reliability and modular growth:

1. **UI Layer (Jetpack Compose + ViewModels):**
   - Pure declarative `@Composable` screens observing immutable `StateFlow<UiState>` via `collectAsStateWithLifecycle()`.
   - Sealed `UiState` hierarchies (`Loading`, `Success`, `Error`, `Empty`) — zero `Any` or unsafe casts.
   - `ViewModel`s depend only on Domain Use Cases or Repository interfaces, never on Android `Context` (except via `Application` when strictly needed) or raw Room DAOs.
2. **Domain Layer (Use Cases & Pure Kotlin Models):**
   - Encapsulates exam scoring rules (positive marks, configurable negative marking, unattempted handling), weak-topic detection formulas, mistake mastery progression, streak calculation, and pack validation checksums.
   - 100% pure Kotlin unit-testable on the JVM without Android framework dependencies.
3. **Data Layer (Offline-First Repositories + Local/Remote Sources):**
   - **Single Source of Truth:** UI always reads from **Room** (and **DataStore** for preferences). Remote network responses write into Room; Room `Flow<T>` updates the UI reactively.
   - **Local Data Sources:** Room DAOs + `AppDatabase`, DataStore Preferences, internal app file staging directory for pack decompression/verification.
   - **Remote Data Sources (Phase 5+):** `FirestoreDataSource`, `ContentPackDownloader` (OkHttp streaming / Firebase Storage / CDN), `AiTutorDataSource` (`Firebase.ai` in Phase 6).

### 2.2 Feature-Oriented Package Structure (Phase 2 Implemented + Future Targets)
```text
com.azanahmed.cadreprep (namespace & applicationId locked in Phase 1)
├── CadrePrepApplication.kt  # Initializes DefaultAppContainer & non-blocking IO SeedImporter warmup
├── MainActivity.kt          # Edge-to-edge MainActivity + MainViewModel + CadrePrepRoot
├── core/
│   ├── ads/                 # [Phase 7B] AdPolicy (assessment-screen permanent block, DEFAULT_ADS_ENABLED=false) & DefaultAdConsentManager
│   ├── billing/             # [Phase 7B] BillingGateway, PlayBillingGateway (disabled by design), EntitlementValidator, RoomEntitlementRepository
│   ├── common/              # [Phase 1–4] AppDispatchers, AppClock (SystemAppClock), KarachiTime (Asia/Karachi PKT for minSdk 24+)
│   ├── data/                # [Phase 1–2] DirectoryRepository interface (backed by RoomCatalogRepository)
│   ├── database/            # [Phase 2–7B] CadrePrepDatabase v6 (39 tables), converters, entities, DAOs, MIGRATION_1_2..MIGRATION_5_6, SeedImporter
│   ├── datastore/           # [Phase 1–6] PreferencesRepository, DataStorePreferencesRepository (incl. AI toggle & consent versioning)
│   ├── designsystem/        # [Phase 1–6] Theme, Color, Typography, Shapes, reusable M3 components (incl. ProgressIndicatorCard, DailyGoalCard)
│   ├── di/                  # [Phase 1–7B] AppContainer & DefaultAppContainer manual DI (Room, Practice, Mock, Analytics, Account/Sync, Packs, AI Tutor, Billing/Ads)
│   ├── domain/              # [Phase 4] UserProgressReducer (2-consecutive-correct mastery), RecordQuestionAttemptUseCase, RebuildUserProgressUseCase
│   ├── firebase/            # [Phase 5–6] FirebaseEnvironment (named Firestore DB), AppCheckInitializer, FirestoreErrorHandler
│   ├── model/               # [Phase 1–7B] Taxonomy, Question, Practice, Mock, Progress, Revision, Analytics, Daily Challenge, Sync/Packs, AiPolicyConstants, MonetizationModels
│   ├── network/             # [Phase 5] ConnectivityMonitor, OkHttp PackDownloadManager, SHA-256 verification
│   └── sync/                # [Phase 5–7B] WorkManager SyncWorker, SyncOrchestrator, ActiveOwnerProvider, FirestoreDataSource (incl. read-only fetchUserEntitlements)
├── feature/
│   ├── onboarding/          # [Phase 1–2] 3-step Guest Mode onboarding + Room-backed authority selection
│   ├── home/                # [Phase 1–6] Live Home Dashboard (Mock/Practice resume, daily goal, progress, Daily Challenge + streak, recommendations, AI Tutor card)
│   ├── directory/           # [Phase 1–2] Room-backed Directory search/filter + AuthorityDetail + ExamProfileDetail
│   ├── settings/            # [Phase 1–7B] Theme, Daily Goal, Preferred Exams, Account & Sync, Membership & Support link, AI Tutor toggle + purge, Non-Affiliation info
│   ├── monetization/        # [Phase 7B] MembershipScreen, MembershipViewModel, MembershipUiState (preview catalog, grace/non-lockout status)
│   ├── practice/            # [Phase 2–6] PracticeHub, Setup, Runner (with Revision, Daily Challenge & post-reveal AI Tutor), Result, Bookmarks, History
│   ├── mockexam/            # [Phase 3–6] MockHub, CustomMockSetup, Briefing, MockRunner (AI-free), Palette, BigDecimal Scoring, Review (with AI Tutor), History
│   ├── analytics/           # [Phase 4–6] AnalyticsOverviewScreen, SubjectAnalyticsDetailScreen, Canvas charts, WeakTopicDetector, RecommendPracticeUseCase
│   ├── revision/            # [Phase 4–6] MistakesHubScreen, filtering/sorting, 2-consecutive-correct mastery tracking, Retry Mistakes Drills, AI Tutor
│   ├── dailychallenge/      # [Phase 4] DailyChallengeScreen, RoomDailyChallengeRepository, PKT midnight rollover & consecutive streak engine
│   ├── packs/               # [Phase 5] Offline exam/subject pack manager, storage usage, SHA-256 updates, safe removal
│   ├── account/             # [Phase 5] Google Sign-In (Credential Manager), Guest-to-Google merge, sync diagnostics, re-auth account deletion
│   └── ai/                  # [Phase 6] AiTutorHub, AiTutorBottomSheet, AiStudyPlanScreen, AiStudyMaterialScreen, AiConsentModal, Policy/Sanitizer/Limiter
└── navigation/              # [Phase 1–7B] @Serializable CadrePrepRoutes (incl. MembershipRoute), TopLevelDestination, CadrePrepAppShell, CadrePrepNavHost
```

### 2.3 Dependency Injection Strategy
- **Default:** Simple **Manual Constructor Injection** via an `AppContainer` attached to `Application` (zero annotation-processing overhead, fastest build times, easy testing).
- **Escape Hatch:** Re-evaluate **Hilt** only if the DI graph exceeds ~25–30 bindings across Phase 5–7; keep `Repository` and `DataSource` interfaces clean so migrating is mechanical if ever needed.

### 2.4 Navigation & Process-Death Resilience & Learning Loop
- **Navigation Compose** with `@Serializable` type-safe destination objects (`HomeRoute`, `ExamsRoute`, `PracticeRoute`, `MocksRoute`, `ProgressRoute`, `SubjectAnalyticsRoute`, `MistakesHubRoute`, `DailyChallengeRoute`, `PracticeSetupRoute`, `PracticeRunnerRoute`, `MockRunnerRoute`, etc.).
- **Adaptive Chrome:** `NavigationBar` on `Compact` screens; `NavigationRail` on `Medium`/`Expanded` screens; chrome automatically hidden on Practice/Mock setup, runner, result, review, history, Mistakes Hub, Subject Analytics, Daily Challenge, Bookmarks, and Settings screens.
- **Process Death Protection (Implemented in Phases 2–4):**
  - Active `PracticeSession` state (`orderedQuestionIds`, `currentQuestionIndex`, `accumulatedTimeMs`, `feedbackMode`, optional `challengeDateKey`, and every `PracticeAnswer` row) and `MockExamAttempt` state (monotonic + wall-clock recovery + responses) are persisted transactionally in Room.
  - Every Practice, Daily Challenge, and submitted Mock answer records an idempotent `QuestionAttemptEventEntity` inside the same Room transaction and recomputes `UserProgressEntity` via `UserProgressReducer`, keeping Analytics, Mistakes Revision, Daily Challenge progress, and Streaks consistent across process kills and relaunches.
  - **Single-Source Study Time Invariant:** Because Daily Challenges execute through `practice_sessions` (`challenge_date_key != null`), `RoomAnalyticsRepository` computes total study time from `practice_sessions.accumulated_time_ms` + submitted `mock_exam_attempts.time_used_seconds` without double-counting `daily_challenges.duration_ms`.

---

## 3. Content-Pack Distribution Architecture (Trade-Off Analysis & Recommendation)

Because Project Exam distributes structured question banks (initially ~800 MCQs, scaling to 5,000–20,000+ MCQs across exams and subjects) to users on metered connections, choosing the wrong distribution mechanism creates severe Firestore read-bill spikes or broken Spark-plan deployments.

### 3.1 Verified Firebase Service Availability & Pricing Facts (Checked Prior to Decision)
*(Verified against current Firebase documentation — subject to ongoing monitoring before Phase 5 billing setup):*
1. **Cloud Storage for Firebase:** **No longer available on the free Spark plan** for new buckets (`*.firebasestorage.app`). Projects must be upgraded to the pay-as-you-go **Blaze plan** (linking a Google Cloud Billing account), though Blaze includes daily/monthly no-cost quotas (e.g., ~5 GB storage and free egress/operations tiers primarily in US regions `us-central1`, `us-west1`, `us-east1`). Also, AI Studio's automated `ProvisionFirebase` provisions Firestore, Auth, and AI Logic—it does **not** auto-provision Firebase Storage buckets.
2. **Cloud Firestore:** Available on Spark (Standard free quotas: 1 GiB storage, 50,000 reads/day, 20,000 writes/day, 10 GiB/month egress) and Blaze. Note that AI Studio's backend provisions a named **Firestore Enterprise edition** database (`R.string.firestore_database_id`), so production quota/pricing for Enterprise edition must be verified when scaling.
3. **Firebase Authentication:** Google Sign-In is no-cost up to 50,000 Monthly Active Users (MAUs). **Constraint:** `signInAnonymously()` is unprovisioned in the AI Studio backend.
4. **Firebase App Check:** Base attestation layer is no-cost; Play Integrity / reCAPTCHA Enterprise tiers apply beyond high thresholds.
5. **Firebase AI Logic:** Free prototyping tier exists on Spark via the Gemini Developer API (`gemini-4-hydrogen`, `gemini-3.5-flash-lite`); Blaze plan is required for higher quotas, `gemini-4-argon`, image generation models, or the Vertex AI provider.

### 3.2 Architecture Options Evaluated

| Dimension | Option A: Raw Questions in Firestore Collections | Option B: Versioned Gzipped JSON Packs on Firebase Storage + Firestore Manifest | Option C: Versioned Gzipped JSON Packs on Static HTTPS CDN / Firebase Hosting + Firestore Manifest |
|---|---|---|---|
| **Read Cost at Scale** | **Poor.** Downloading 800 questions = 800 document reads per user. 1,000 users = 800,000 reads (16x Spark daily quota). | **Excellent.** 1 Firestore read for `contentPacks` manifest + 1 binary download (cached/compressed). | **Excellent.** 1 Firestore read for manifest + CDN edge-cached download. |
| **Download Speed & Data Usage** | Slow pagination; verbose JSON overhead per doc. | Fast single HTTP stream; `.json.gz` reduces 800 MCQs (~600 KB JSON) to **~120–180 KB**. | Fastest; global edge CDN caching (Cloudflare / Firebase Hosting). |
| **Security & Paid Pack Gating** | Firestore Rules per-doc, expensive to maintain. | Firebase Storage Security Rules + signed tokens / App Check. | Public CDN requires signed URLs (Cloud Function) for Premium packs; free packs can be public with SHA-256 integrity checks. |
| **Billing / Provisioning Requirement** | Works on Spark up to 50k reads/day, fails fast at scale. | **Requires Blaze plan** for Cloud Storage + manual Firebase Console bucket setup. | Firebase Hosting offers 10 GiB/month free transfer on Spark, or Cloudflare R2/CDN; signed premium URLs require Blaze Cloud Functions. |
| **Atomic Versioning & Offline Import** | Hard (partial pagination failures leave half-downloaded subjects). | **Clean.** Download file -> verify SHA-256 -> parse -> single Room `@Transaction` upsert. | **Clean.** Same atomic staging + Room transaction pipeline. |

### 3.3 Recommended Content-Pack Architecture
Adopt **Hybrid Seeded Baseline + Versioned Compressed JSON Packs (`.json.gz`)**:
1. **Pre-Bundled Baseline Seed (`assets/seed/`):** Ship a lightweight, verified starter dataset (~100–150 free questions + exam directory & taxonomy metadata) inside the APK so first-run onboarding and immediate Guest Practice work with **zero network calls**.
2. **Firestore `contentPacks` & `contentVersions` Manifests:** Lightweight metadata documents listing `packId`, `title`, `scope` (`EXAM` or `SUBJECT`), `version`, `sizeBytes`, `compressedBytes`, `sha256`, `downloadUrl`, `accessTier` (`FREE` | `PREMIUM`), and `minAppVersion`.
3. **Pack Payload Delivery:**
   - **Recommended Production Target:** **Firebase Storage (Blaze plan with Cloud Billing alerts)** paired with App Check + Storage Rules for `FREE` and `PREMIUM` entitlement-gated packs (or Cloud Function signed URLs for strict premium verification).
   - **Alternative if staying on Spark during early prototyping:** Host public/free `.json.gz` packs on **Firebase Hosting** (static HTTPS origin) while deferring premium gated packs until Phase 7 Blaze activation.
4. **Atomic On-Device Import Pipeline (WorkManager):**
   - Check manifest version against Room `installed_packs`.
   - Download `.json.gz` via OkHttp with resume/WorkManager `NetworkType.CONNECTED` (respecting user's "Wi-Fi only" preference).
   - Verify **SHA-256 checksum** before parsing (prevents corrupt or tampered packs; note packs contain strictly JSON data—never executable code, preserving Google Play DCL compliance).
   - Stream-parse JSON via Moshi/Kotlinx Serialization and execute a single Room `@Transaction` that upserts questions/exam mappings and updates `installed_packs.installedVersion` atomically. User progress/bookmarks referencing `questionId` are preserved across pack updates!

---

## 4. Offline-First & Idempotent Synchronization Architecture

### 4.1 Hard Offline-First Guarantees
1. **UI Never Blocks on Network:** All Home, Directory, Practice, Mock Exam, Analytics, and Revision screens read strictly from local Room `Flow`s.
2. **Idempotent Client-Generated Identifiers:** Every `practiceSession`, `mockExamAttempt`, and `questionReport` is assigned a client-generated `UUID` (`id`) at creation time. Re-uploading the same record on network retry performs an idempotent `set()` / `merge` on the same Firestore document ID—never creating duplicate attempts.
3. **Stale Cloud Data Never Overwrites Newer Local Progress:**
   - Each mutable user progress entity (`userProgress`, `bookmarks`, `studyGoals`, `dailyChallenges`) carries `clientUpdatedAtEpochMs` and `syncVersion` alongside Firestore `serverUpdatedAt`.
   - **Conflict Resolution Rules:**
     - **Attempt Logs (`practiceSessions`, `mockExamAttempts`):** Append-only immutable once submitted; union merge by `attemptId` across devices.
     - **Question Progress (`userProgress` per `questionId`):** Deterministic monotonic merge: `attemptsCount = max(...)` or sum by unique `attemptId` ledger; `needsRevision` resolved by the record with the newest `lastAttemptedAtEpochMs`.
     - **Bookmarks (`bookmarks` per `questionId`):** Last-Write-Wins (LWW) using `clientUpdatedAtEpochMs` + soft-delete tombstone (`isDeleted` / `deletedAt`) so an offline unbookmark isn't resurrected by stale cloud state.
     - **Study Goals & Preferences:** LWW by `clientUpdatedAtEpochMs`.
4. **Resilient Sync Queue (`pending_sync_ops` Room table + WorkManager):**
   - Every local mutation writes both to the primary Room entity and an outbox row in `pending_sync_ops`.
   - When signed in and online, `SyncWorker` flushes batches to Firestore using `WriteBatch` (max 500 ops/batch) with exponential backoff.

---

## 5. Authentication & Guest-to-Cloud Linking Architecture

### 5.1 Local-First Guest Mode (Recommended)
- **Why:** Users must be able to try Project Exam immediately without creating an account. Simultaneously, `signInAnonymously()` is unprovisioned in the AI Studio Firebase backend and creates disposable anonymous accounts that complicate cleanup and billing MAUs.
- **How It Works:**
  1. First launch initializes a local profile row in Room/DataStore (`localProfileId = "guest"`, `authState = GUEST`).
  2. Candidate can select exams, practice bundled/free packs, take mocks, and build analytics/mistakes completely offline.
  3. **Optional Google Sign-In (`CredentialManager`):** Using `GetSignInWithGoogleOption` (`R.string.default_web_client_id`), when the user taps "Sign in with Google", Firebase Auth authenticates their Google identity (`uid`).
  4. **Local-to-Cloud Account Linking (Merge):** A dedicated `AccountMergeUseCase` detects local `"guest"` records in Room, re-tags/merges them under the authenticated `uid`, pulls any existing cloud history for that `uid` (if returning user on a new device), reconciles via the deterministic rules in §4.1, and schedules `SyncWorker` to upload the merged state.
  5. **Sign-Out & Multi-Account Safety:** Signing out cancels active Firestore snapshot listeners via `withContext(NonCancellable)` before `Firebase.auth.signOut()`, scopes Compose UI state with `key(uid)`, and either clears cloud-cached user rows or returns cleanly to Guest mode without leaking Account A's progress into Account B.

---

## 6. Firebase Backend & Security Integration (Phase 5+)

- **Named Firestore Database:** Must ALWAYS instantiate via `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))` — never parameterless `Firebase.firestore`.
- **App Check:** Mandatory `configureAppCheck(this, intent)` in `MainActivity.onCreate()` before `setContent` / ViewModels (`PlayIntegrityAppCheckProviderFactory` in release / `DebugAppCheckProviderFactory` in debug). Note: AI Studio template includes `firebase-appcheck-recaptcha` + `debug`; verify Play Integrity vs reCAPTCHA Enterprise provider requirement for Phase 5/6.
- **Admin Privilege Isolation:** Zero client-writable admin flags. Publishing `exams`, `questions`, `contentPacks`, `dailyChallenges`, and verifying `subscriptions` happens exclusively via privileged backend/admin tooling with Firebase Auth custom claims (`admin == true`) or Admin SDK.

---

## 7. Implemented AI Architecture (Phase 6)

- **SDK & Keyless Setup:** `com.google.firebase:firebase-ai` (`Firebase.ai(app, GenerativeBackend.googleAI())`) authenticated via App Check (`AppCheckInitializer.kt`, installed early in `MainActivity.onCreate()`). Zero `GEMINI_API_KEY` embedded in APK or `.env`.
- **Models & Latency Policy (`AiPolicyConstants` / `AiModelRouterPolicy`):**
  - Primary: `gemini-4-hydrogen` with `ThinkingLevel.LOW` (`25_000L` timeout).
  - Automatic Failover: `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL` (`35_000L` timeout) strictly on `TimeoutCancellationException`, `RequestTimeoutException`, or HTTP `502`/`503`/`504`/overload — never failing over on `CancellationException`, HTTP `400`, HTTP `401`/`403` (App Check), or HTTP `429` / `QuotaExceededException`.
- **Streaming, Structured JSON & Local-Only Artifacts:** `generateContentStream()` / `startChat().sendMessageStream()` for AI Tutor chat and Study Material Notes; `Schema.obj(...)` with `responseMimeType = "application/json"` + `AiResponseValidator` taxonomy checks (max `1` controlled repair retry) for `StudyPlanDraft`. Saved artifacts reside in Room v5 `ai_saved_learning_artifacts` scoped by `owner_id` (excluded from Firestore sync).
- **Strict Non-Dependency & Exam Integrity:** Core practice, mock exams, scoring, analytics, and offline packs have zero runtime dependency on `Firebase.ai`, and `MockRunnerScreen` strictly excludes all AI entry points.

---

## 8. Implemented Phase 7A & 7B Architecture

### 8.1 Phase 7A — Internal Admin Console, CLI RBAC & Pack Compiler
- **Admin Web Console (`/admin/`):** Separate React 19 + TypeScript + Vite SPA authenticating against the same Firebase project + named Firestore database (`R.string.firestore_database_id` / `VITE_FIREBASE_FIRESTORE_DATABASE_ID`) and enforcing custom claims `{ admin: true, adminRole }`. Never bundled into the Android APK (`mergeReleaseAssets` verified).
- **CLI Claim Provisioning (`/scripts/admin/`):** `grant-admin.mjs`, `revoke-admin.mjs`, `inspect-admin.mjs` (via `firebase-admin` SDK) assign/revoke `admin` + `adminRole`, revoke refresh tokens on role changes, and append audit records to `adminAuditLogs`.
- **Pack Compiler (`/tools/pack-compiler/compile_pack.py`):** Compiles validated `VERIFIED + PUBLISHED` editorial exports into deterministic gzipped JSON bundles under `hosting/public/packs/`, prevents accidental overwrites of published versions, and tracks rollback history in `catalog_manifest.json`.

### 8.2 Phase 7B — Android Entitlement Cache, Billing & Ad Readiness (Disabled by Design)
- **Server-Verified Entitlement Cache (Room v6 `user_entitlements_cache`):** `EntitlementValidator.evaluate()` accepts **only** records marked `isVerifiedServerRecord = true` and `verificationSource = GOOGLE_PLAY_SERVER_VERIFIED`, ignores client-originated claims (`ignoredUnverifiedCount`), and caps offline grace windows at `MAX_OFFLINE_GRACE_MS = 7 days` from `lastVerifiedAtEpochMs`.
- **Disabled-by-Design Billing & Ad Gates:** `PlayBillingGateway(billingFeatureEnabled = false)` exposes preview product definitions without opening live billing flows, and `AdPolicy.DEFAULT_ADS_ENABLED = false` + `DefaultAdConsentManager` guarantee zero ad SDK calls while permanently blocking all `isAssessmentScreen` placements (`PRACTICE_RUNNER`, `MOCK_RUNNER`, `DAILY_CHALLENGE_RUNNER`, `EXAM_RESULT_SCORING`, `MISTAKES_REVIEW`).

---

## 8. Phase 0 Decision Classification (Technical Architecture)

| Classification | Item |
|---|---|
| **Confirmed** | Kotlin + Jetpack Compose + Material 3; MVVM + Repository; Room as offline-first single source of truth; DataStore for preferences; WorkManager for sync/downloads; Navigation Compose `@Serializable` routes; `Firebase.ai` (Phase 6) with App Check and no client API key; named Firestore instance `R.string.firestore_database_id`. |
| **Assumptions** | Manual constructor DI (`AppContainer`) suffices through Phase 4–5 without Hilt bloat; WorkManager + Play Billing + Charting library versions will be vetted via `dependency-advisor` in their respective implementation phases. |
| **Recommendations** | Use **Hybrid Seeded Baseline + Versioned `.json.gz` Packs** instead of raw Firestore per-question reads; use **Local-First Guest Mode + Credential Manager Google Sign-In + Deterministic Merge** instead of Firebase Anonymous Auth. |
| **Unresolved** | Choice between **Firebase Storage (requires Blaze plan)** vs **Firebase Hosting / CDN** for `.json.gz` pack hosting; choice of charting library (`Vico` vs `Compose-Charts`) before Phase 4; whether Firebase Anonymous Auth is still desired (requires manual Console setup). |
| **Risks** | Firestore Enterprise edition pricing/quota behavior under high read/write sync volume; Blaze billing cost spikes if unguarded AI/Storage abuse occurs (mitigated by App Check, rate limits, and GCP budget alerts); App Check Play Integrity failure on non-GMS/emulated devices during testing (mitigated by Debug provider in debug builds). |
