# Phased Development Roadmap — CadrePrep

**Document Status:** Phase 8 Release-Readiness Complete (Built on Phases 0–7B; Phase 7C Disabled by Design; Stopping for Owner Sign-Off Before Live Beta / Deploy)  
**Rule:** Phases execute sequentially respecting hard technical dependencies. Phase 7A (Admin CMS), Phase 7B (Disabled-by-Design Monetization Readiness), and Phase 8 (Security, Privacy, Room v7 AI Output Reporting, R8/16 KB Hardening, Legal Pages & Closed Beta Prep) are complete and verified locally. Phase 7C (live Play Console SKUs, server receipt verifier, AdMob/UMP activation) remains disabled until explicit stakeholder approval.

---

## Roadmap Overview
- **Phase 0:** Product definition and architecture *(Completed)*
- **Phase 1:** Application foundation, design system and navigation *(Completed — `com.azanahmed.cadreprep`)*
- **Phase 2:** Question bank and practice engine *(Completed — Offline Room v1 + 5-mode Practice Engine)*
- **Phase 3:** Mock examination engine *(Completed — Room v2 + Timed Simulation & `BigDecimal` Scoring)*
- **Phase 4:** Performance analytics and revision *(Completed — Room v3 + Progress Pipeline, Mistakes & Revision, Canvas Analytics, PKT Daily Challenge)*
- **Phase 5:** Firebase integration and offline synchronisation *(Completed — Room v4 + Google Auth, Cloud Sync Outbox, Zero-Trust Firestore Rules, Offline Content Packs)*
- **Phase 6:** AI tutoring and intelligent recommendations *(Completed — Room v5 + Firebase AI Logic, App Check, Grounded Tutor, Study Plans & Study Material)*
- **Phase 7A:** Internal Admin CMS, CLI Custom Claims & Pack Publishing *(Completed — React/Vite CMS `/admin/`, CLI `/scripts/admin/`, upgraded `compile_pack.py`, Firestore RBAC rules)*
- **Phase 7B:** Android Monetization Architecture, Entitlement Cache & Ad/Billing Readiness *(Completed & Disabled by Design — Room v6 `user_entitlements_cache`, `EntitlementValidator`, `PlayBillingGateway`, `AdPolicy`, `MembershipScreen`)*
- **Phase 7C:** Live Play Console SKUs, Server Receipt Verifier, UMP & AdMob Activation *(Disabled by Design — Pending Stakeholder Approval)*
- **Phase 8:** Testing, security, privacy, content validation and Closed Beta readiness *(Completed Engineering & Documentation Gate — Stopping for Owner Sign-Off & External Keystore / SME Content / Hosting Deploy)*

---

## Phase 0: Product Definition and Architecture
- **Objectives:** Establish complete product scope, technical architecture, dual-layer schema, content governance, monetization framework, UX guidelines, Play compliance baseline, and dependency-aware roadmap.
- **Features:** None (specification phase).
- **Dependencies:** Stakeholder requirements and Pakistan exam market context.
- **Deliverables:** All 9 `docs/*.md` specification files + Phase 0 Completion Report.
- **Technical Risks:** Premature technology lock-in without billing/policy verification (mitigated by documenting trade-offs and open decisions).
- **Testing Requirements:** Cross-document consistency review; verification of toolchain versions against `libs.versions.toml` and Firebase service plans.
- **Acceptance Criteria:** All 9 documents internally consistent, zero invented official exam rules, explicit decision classification, stakeholder sign-off before Phase 1.
- **Explicit Exclusions:** Any UI screens, ViewModels, Room DAOs, Firebase provisioning, AI calls, or monetization code.

---

## Phase 1: Application Foundation, Design System and Navigation *(Completed)*
- **Objectives:** Set up clean feature-oriented Kotlin architecture, locked `CadrePrep` brand identity (`com.azanahmed.cadreprep`), Material 3 theme, adaptive navigation shell, DataStore preferences, onboarding, Home dashboard, Examination Directory, and roadmap placeholders.
- **Delivered Features:**
  - Locked brand **CadrePrep** (*"Prepare with purpose."*), `applicationId` & `namespace` `com.azanahmed.cadreprep`, root Gradle project `CadrePrep`, custom adaptive launcher icon (`mipmap-*` + `mipmap-anydpi-v26`), local typography (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono` via `font-util`).
  - Material 3 `ColorScheme` (Light & Dark), `Typography`, `Shapes`, reusable components (`CadrePrepTopBar`, `ExamCard`, `AuthorityCard`, `SectionHeader`, `ActionButtons`, `SelectionChip`, `DisclaimerBanner`, `StateViews`, `ProgressIndicatorCard`, `DailyGoalCard`).
  - Type-safe `@Serializable` Navigation Compose shell (`NavigationBar` on `< 600.dp`, `NavigationRail` on `>= 600.dp`).
  - 3-step Guest Mode onboarding (Independence disclosure, initial exam selection, daily goal setup).
  - Home Dashboard with zero-data honest states, Settings screen (`ThemeMode`, Daily Goal, Preferred Exams, Non-Affiliation disclosure), Examination Directory (search + category filters + `AuthorityDetailScreen` + `ExamProfileDetailScreen` with verified official URLs and unverified-pattern notices), and Phase 2–4 placeholder screens.
- **Dependencies:** Phase 0 stakeholder sign-off and locked brand identity.
- **Actual Deliverables:** `core/common`, `core/data`, `core/datastore`, `core/designsystem`, `core/di`, `core/model`, `navigation/`, `feature/{onboarding,home,directory,placeholders,settings}`, unit & Robolectric UI tests, `docs/PHASE_1_IMPLEMENTATION_REPORT.md`, `README.md`.
- **Verification Results:** `gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passed (`14/14` tests passing; `0` lint errors).
- **Explicit Exclusions (Preserved):** Room question bank, Practice runner, Mock exam engine, Analytics charts, Firebase cloud sync, AI Tutor, Billing/Ads.

---

## Phase 2: Question Bank and Practice Engine *(Completed)*
- **Objectives:** Build the offline Room database layer, seed importer, full 5-mode Practice Engine, Immediate Feedback vs Check-at-End modes, Bookmarks, Practice History, and local Question Reporting queue.
- **Delivered Features:**
  - Room `CadrePrepDatabase` v1 (`20` tables including `examination_authorities`, `authority_sources`, `exams`, `exam_focus_areas`, `subjects`, `topics`, `exam_configurations`, `syllabi`, `syllabus_entries`, `questions`, `question_options`, `question_exam_links`, `practice_sessions`, `practice_session_subject_filters`, `practice_session_questions`, `practice_answers`, `bookmarks`, `question_reports_outbox`, `seed_metadata`, `installed_content_metadata`) with `exportSchema = true` (`1.json`).
  - Idempotent transactional `SeedImporter` loading `catalog_seed_v1.json` (6 authorities, 6 exams, 10 subjects, 60 topics) and debug-only `app/src/debug/assets/seed/dev_questions_pack_v1.json` (120 development sample MCQs strictly `UNDER_REVIEW` + `UNPUBLISHED`, hidden in release builds).
  - Practice Hub, Practice Setup (Subject, Topic, Random Mixed, Difficulty, Exam-Specific Prep modes; batch size `10`/`20`/`30`/`50`; `All`/`Unattempted`/`Previously Attempted`; `Immediate Feedback` vs `Check at End`), Practice Runner with explanations/distractor breakdowns/process-death recovery, Practice Result with review filters, Bookmarks + Practice Bookmarked, Practice History, Local Report Dialog, and real Home Resume & Daily Goal integration.
- **Actual Deliverables:** `core/database`, updated `core/data` & `core/di`, `feature/practice`, updated `feature/{home,directory,onboarding,settings}`, `app/schemas/.../1.json`, JVM unit + Robolectric database & end-to-end UI tests, `docs/PHASE_2_IMPLEMENTATION_REPORT.md`.
- **Verification Results:** `gradle :app:assembleDebug :app:testDebugUnitTest` (`31/31` passing) and `gradle :app:lintDebug` (`0` errors); `mergeReleaseAssets` verified to omit `dev_questions_pack_v1.json` while `:app:packageRelease` awaits an external upload keystore.
- **Explicit Exclusions (Preserved):** Timed Mock Exam countdown/auto-submit engine, negative marking, question palette grid, analytics charts, weak-topic diagnostics, Daily Challenge streaks, Firebase cloud sync, AI Tutor, Billing/Ads.

---

## Phase 3: Mock Examination Engine *(Completed)*
- **Objectives:** Deliver the realistic, configurable, distraction-free Mock Examination simulation engine supporting independent marking/negative-marking rules per exam.
- **Delivered Features:**
  - Mock Exam Hub & Pre-Exam Briefing with transparent *"Pattern Unverified"* notices across all 6 authorities whenever no `OFFICIAL_VERIFIED + PUBLISHED` blueprint exists, plus full Custom Mock configuration.
  - Fullscreen Mock Runner (`MockRunnerScreen`), Question Palette grid (`200+` items), `Mark for Review`, `Clear Answer` (preserving review marks), tamper/reboot-resistant countdown recovery (`ClockRecoveryPolicy`), and background/cold-start `AUTO_SUBMITTED` expiry sweep.
  - Pure-Kotlin exact `BigDecimal` scoring (`ScoreMockAttemptUseCase`), section-wise breakdown, post-mock Answer Review, Mock History, and Home active/recent mock cards.
- **Actual Deliverables:** Room `CadrePrepDatabase` v2 (`MIGRATION_1_2`, `2.json`, 7 mock tables), `feature/mockexam`, updated `HomeViewModel`/`HomeScreen`/`CadrePrepNavHost`, `docs/PHASE_3_IMPLEMENTATION_REPORT.md`.
- **Verification Results:** `gradle :app:testDebugUnitTest` (`45/45` passing), `compile_applet`, `compileReleaseKotlin`, `lintDebug` (`0` errors), and release asset isolation verified.
- **Explicit Exclusions (Preserved):** Performance analytics dashboard, Daily Challenge streaks, Cloud sync, AI, Monetization.

---

## Phase 4: Performance Analytics, Mistakes & Revision, and Daily Challenge *(Completed)*
- **Objectives:** Close the learning loop with actionable performance insights, automated mistake capture, structured revision drills, and Daily Challenge streaks.
- **Delivered Features:**
  - Room v3 (`MIGRATION_2_3`, `3.json`) adding `question_attempt_events`, `user_progress`, `daily_challenges`, `daily_challenge_questions`, and `practice_sessions.challenge_date_key`.
  - Pure `UserProgressReducer` + transactional recording across Practice, Daily Challenge, and submitted Mock Exams (`IN_PROGRESS` mocks excluded); 2-consecutive-correct mastery in `MISTAKES_REVISION` with independent bookmarks.
  - Mistakes & Revision Hub (`MistakesHubScreen`) with status (`Needs Revision`, `Mastered`, `All`), sort (`Most Recent`, `Frequently Missed`), subject/topic filters, and 1-tap Retry drills.
  - Analytics Overview & Subject Analytics Detail screens (`feature/analytics`) with KPI cards, native Jetpack Compose `Canvas` daily volume & accuracy trend charts, subject/topic mastery breakdown, Weak-Topic detection (`>= 5` distinct questions, `>= 8` attempts, `< 60%` accuracy), and deterministic `RecommendPracticeUseCase`.
  - Daily Challenge & `Asia/Karachi` (PKT) Streak Engine (`feature/dailychallenge`) supporting 10-question mixed challenges, process-death resume via `practice_sessions`, expired Current Affairs exclusion, 14-day recent-question avoidance, non-restartable completed state, and Home Dashboard live progress/streak/recommendation integration.
- **Actual Deliverables:** `core/common/KarachiTime.kt`, `core/domain/`, `core/database` v3, `feature/analytics`, `feature/revision`, `feature/dailychallenge`, updated `feature/home`, `feature/practice`, `feature/mockexam`, `docs/PHASE_4_IMPLEMENTATION_REPORT.md`.
- **Verification Results:** `gradle :app:testDebugUnitTest` (`63/63` passing across 16 test classes), `compile_applet`, `compileReleaseKotlin`, `lintDebug` (`0` errors), and release asset isolation verified.
- **Explicit Exclusions (Preserved):** Firebase cloud sync, downloadable remote content packs, AI Tutor, Billing/Ads.

---

## Phase 5: Firebase Integration, Content Packs & Offline Synchronisation *(Completed)*
- **Objectives:** Provision Firebase backend, enable optional Google Sign-In with Local-to-Cloud merge, deploy zero-trust Firestore rules, and ship versioned offline Content Pack downloads via WorkManager.
- **Delivered Features:**
  - Named Firestore instance (`R.string.firestore_database_id`), Credential Manager Google Sign-In (`GetSignInWithGoogleOption`), owner-scoped isolation (`guest_local` vs `firebase:{uid}`), explicit Guest-to-Google `AccountMergeUseCase`, and re-authenticated `AccountDeletionUseCase`.
  - Room v4 (`MIGRATION_3_4`, `4.json`, 37 tables) + idempotent `WorkManager` sync outbox (`pending_sync_ops`) + zero-trust `firestore.rules`.
  - Versioned `.json.gz` Content Pack Manager (`feature/packs`), Spark Hosting `/packs/` distribution, SHA-256 verification, atomic Room upsert preserving progress snapshots, and `tools/pack-compiler/compile_pack.py`.
- **Actual Deliverables:** `firebase.json`, `firestore.rules`, `firestore.test.js`, `core/firebase`, `core/network`, `core/sync`, `feature/packs`, `feature/account`, `docs/FIREBASE_SETUP.md`, `docs/PHASE_5_IMPLEMENTATION_REPORT.md`.
- **Verification Results:** `68/68` unit/Robolectric tests, `9/9` Firestore emulator rules tests, `compileReleaseKotlin`, `lintDebug`, release asset isolation, and `compile_pack.py` check passed.
- **Explicit Exclusions (Preserved):** Gemini AI features, Admin CMS web tool, Play Billing/AdMob.

---

## Phase 6: AI Tutoring and Intelligent Recommendations *(Completed)*
- **Objectives:** Add strictly optional, App-Check-protected Gemini AI capabilities via Firebase AI Logic (`Firebase.ai`) without degrading offline or core test-prep reliability or active timed mock exam integrity.
- **Delivered Features:**
  - Contextual **AI Question Tutor Sheet** (`AiTutorBottomSheet`: quick prompts, bounded 500-char follow-ups, streaming output, cancel, offline/quota/App Check errors) on Practice Immediate Feedback, Practice Results, Submitted Mock Review, and Mistakes Hub — **strictly excluded** from active `MockRunnerScreen`.
  - **AI Study-Plan Assistant** (`AiStudyPlanScreen`) generating taxonomy-validated `Schema.obj(...)` JSON plans grounded in local analytics & active mistakes without overwriting `dailyQuestionTarget`.
  - **AI Study Material Helper** (`AiStudyMaterialScreen`) generating topic revision notes (`Structured Notes`, `Step-by-Step Rules`, `Mistakes & Traps`) with prominent temporal caution for Current Affairs topics.
  - Primary `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25s` timeout) + automatic failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `35s` timeout) strictly on timeouts/5xx (never on 400/401/403/429/cancel), explicit `AiConsentModal`, regex PII redaction, PKT rate limiting (`AiUsageLimiter`), Settings AI toggle + local purge controls, and local-only Room v5 `ai_saved_learning_artifacts`.
- **Actual Deliverables:** Room v5 (`MIGRATION_4_5`, `5.json`, 38 tables), `AppCheckInitializer.kt`, `feature/ai`, Settings/Home/Practice/Review/Mistakes/Analytics integrations, `docs/AI_TUTOR_SETUP.md`, `docs/PHASE_6_IMPLEMENTATION_REPORT.md`.
- **Verification Results:** `78` tests (`77` passed offline + `1` `@Ignore`d `FirebaseAiLiveSmokeTest`, `0` failures across 3 consecutive runs), `compileReleaseKotlin`, `lintDebug` (`0` errors), release asset isolation, `9/9` Firestore emulator tests, and `compile_applet` passed.
- **Explicit Exclusions (Preserved):** Auto-publishing AI-generated questions directly to students; Google Play Billing / AdMob.

---

## Phase 7A: Internal Admin CMS, CLI Custom Claims & Pack Publishing *(Completed)*
- **Objectives:** Deliver an independent internal CMS, role-based custom claims provisioning, Firestore separation-of-duties rules, report triage, and deterministic `.json.gz` pack compilation.
- **Delivered Features:**
  - CLI provisioning tools (`/scripts/admin/`: `grant-admin.mjs`, `revoke-admin.mjs`, `inspect-admin.mjs`) supporting `SUPER_ADMIN`, `CONTENT_EDITOR`, `CONTENT_REVIEWER`, `REPORT_MODERATOR`, token revocation, and `adminAuditLogs`.
  - React 19 + TypeScript + Vite Internal Admin Console (`/admin/`) for Authorities, Exams, Syllabi, Questions (bulk JSON import, SHA-256 + Jaccard duplicate check, Current Affairs dates, `isAiDraft` human-review lock, `authorUid != reviewerUid` peer approval, revision history), Mock Blueprints, 7-day >= 3 distinct-reporter triage (`editorialReportTriage`), Pack Compiler preview, and Audit Logs.
  - Upgraded `/tools/pack-compiler/compile_pack.py` enforcing `PRODUCTION`, `VERIFIED + PUBLISHED`, foreign keys, mock section parity, overwrite protection (`--force`), and version rollback (`--rollback-pack-id` / `--rollback-version`).
- **Verification Results:** `node --test scripts/admin/test/admin-cli.test.mjs` (`4/4` passed), `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js` (`12/12` passed), `python3 -m unittest discover -s tools/pack-compiler -p "test_*.py" -v` (`3/3` passed), `npm --prefix admin run typecheck/lint/test/build` (`7/7` Vitest passed, `0` TS/ESLint errors).

---

## Phase 7B: Android Monetization Architecture, Entitlement Cache & Readiness *(Completed — Disabled by Design)*
- **Objectives:** Build secure client-side Play Billing & AdMob readiness architecture cleanly gated off until Phase 7C activation, with non-destructive Room v5->v6 migration and permanent free non-lockout guarantees.
- **Delivered Features:**
  - Room `CadrePrepDatabase` v6 (`MIGRATION_5_6`, `6.json`, `39` tables adding `user_entitlements_cache`), integrated with `OwnerDataDao.purgeAllLocalDataForOwner`.
  - Read-only Firestore rules for `/users/{userId}/entitlements/{id}` and `/users/{userId}/subscriptions/{id}` (`allow create, update, delete: if false;`) + `FirestoreDataSource.fetchUserEntitlements(uid)`.
  - `EntitlementValidator` (rejecting unverified client claims, bounding offline grace to `7 days`), `RoomEntitlementRepository`, `PlayBillingGateway` (`billing-ktx:7.1.1`, `billingFeatureEnabled = false`), `AdPolicy` (`DEFAULT_ADS_ENABLED = false`, permanent block on Practice/Mock/DailyChallenge/Scoring/MistakesReview), `DefaultAdConsentManager`, and `MembershipScreen` wired via `SettingsScreen`.
- **Verification Results:** `./gradlew :app:testDebugUnitTest --console=plain` (`89` run, `88` passed, `1` skipped `FirebaseAiLiveSmokeTest`, `0` failed), `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:lintDebug :app:mergeReleaseAssets --console=plain` (`0` lint errors, clean release assets excluding dev MCQs and `/admin/`).

---

## Phase 7C: Live Billing SKUs, Server Receipt Verifier & AdMob Activation *(Pending Approval)*
- **Objectives:** Connect live Play Console SKUs, deploy a server-side Google Play Developer API receipt verification service (writing `/users/{uid}/entitlements`), register an AdMob App ID + UMP SDK (`play-services-ads`), and validate PKR pricing via Closed Beta surveys.
- **Explicit Pre-Condition:** Requires stakeholder approval, Google Play Console & AdMob account setup, and Blaze billing/server-endpoint provisioning — intentionally NOT started during Phase 7A/7B.

---

## Phase 8: Testing, Security Audit, Privacy & Closed Beta Readiness *(Completed Engineering & Documentation Gate — Owner Sign-Off Pending)*
- **Objectives:** Execute full security/privacy hardening, Room v7 AI output reporting, static legal web pages, honest content readiness auditing, R8/16 KB release verification, and Closed Beta + Play Console readiness documentation built strictly on **Phase 7A + 7B** (without activating Phase 7C).
- **Delivered Features:**
  - **Phase 8A:** `android:allowBackup="false"` + XML exclusions (`backup_rules.xml`, `data_extraction_rules.xml`), release log sanitization (`FirestoreErrorHandler`), pack download confinement & byte limits (`PackDownloadManager`), Pakistani `+923XX` phone regex fix (`AiPrivacySanitizer`), Room v7 (`MIGRATION_6_7`, `7.json`, `40` entities adding `ai_output_reports`), accessible **Report AI output** across `AiTutorBottomSheet`, `AiStudyPlanScreen`, and `AiStudyMaterialScreen`, static HTML legal portal under `/hosting/public/`, and `docs/{SECURITY_AUDIT_REPORT,PRIVACY_POLICY,TERMS_OF_SERVICE,DATA_SAFETY_WORKSHEET,ACCOUNT_DELETION_RUNBOOK}.md`.
  - **Phase 8B:** Honest inventory (`CONTENT_READINESS_REPORT.md`: `0` verified production MCQs/blueprints/packs vs `120` debug-only sample MCQs), 4-week `BETA_TEST_PLAN.md` (with Play `12`-tester / `14`-day personal account gate) and `BETA_TESTER_GUIDE.md`.
  - **Phase 8C:** Release R8 shrinking/obfuscation (`isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-rules.pro`), Settings Legal/Privacy/Deletion dialogs, `8/8` `.so` ELF `16 KB` alignment verified (`0x4000`), `PLAY_CONSOLE_RELEASE_CHECKLIST.md`, `RELEASE_RUNBOOK.md`, and 25-section `PHASE_8_IMPLEMENTATION_REPORT.md`.
- **Verification Results:** `98` Android tests (`97` passed, `1` skipped `FirebaseAiLiveSmokeTest`, `0` failed), `13/13` Firestore emulator tests, `4/4` CLI tests, `3/3` Python compiler tests, `7/7` Admin Vitest tests, `:app:lintDebug` (`0` errors), `:app:minifyReleaseWithR8`, `:app:mergeReleaseAssets` clean, `8/8` `.so` 16 KB aligned. `:app:packageRelease` awaits external upload keystore (`my-upload-key.jks`).
- **Remaining Owner Actions (`MANUAL ACTION REQUIRED`):** Fill `[OWNER INPUT REQUIRED]` entity/email fields, deploy `/hosting/public/` and `firestore.rules`, supply upload keystore, curate SME-verified MCQs (`~800`), and run Play Closed Beta (`12+` testers / `14+` days).
