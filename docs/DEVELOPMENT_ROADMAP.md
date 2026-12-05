# Phased Development Roadmap — CadrePrep

**Document Status:** Phase 2 Completed (Awaiting Approval to Begin Phase 3)  
**Rule:** Phases execute sequentially respecting hard technical dependencies. No premature implementation of future-phase features (e.g., monetization or AI before core offline preparation is solid).

---

## Roadmap Overview
- **Phase 0:** Product definition and architecture *(Completed)*
- **Phase 1:** Application foundation, design system and navigation *(Completed — `com.azanahmed.cadreprep`)*
- **Phase 2:** Question bank and practice engine *(Completed — Offline Room + 5-mode Practice Engine)*
- **Phase 3:** Mock examination engine *(Pending Approval)*
- **Phase 4:** Performance analytics and revision
- **Phase 5:** Firebase integration and offline synchronisation
- **Phase 6:** AI tutoring and intelligent recommendations
- **Phase 7:** Administration system and monetization
- **Phase 8:** Testing, security, privacy and Play Store release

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

## Phase 3: Mock Examination Engine
- **Objectives:** Deliver the realistic, configurable, distraction-free Mock Examination simulation engine supporting independent marking/negative-marking rules per exam.
- **Features:**
  - Mock Exam Hub & Pre-Exam Briefing (duration, question count, section rules, explicit negative-marking rules from `ExamConfiguration`, self-assessment disclaimer).
  - Distraction-free Mock Runner: persistent countdown timer, section navigation, Question Palette grid (`Unvisited`, `Answered`, `Marked`, `Answered & Marked`), Clear Answer, `BackHandler` exit guard.
  - Manual submission confirmation & automatic timeout submission.
  - Pure-Kotlin Scoring Engine supporting positive marks, configurable negative marking, unattempted marks, and section-wise breakdowns.
  - Detailed Post-Mock Solution Review (filter by `All`, `Incorrect`, `Skipped`, `Correct`, `Marked`) + attempt history.
- **Dependencies:** Phase 2 Room question bank & `ExamConfiguration` models, curated blueprint Mock Exams in starter/local packs.
- **Deliverables:** `feature/mockexam`, `ScoreMockAttemptUseCase`, Mock Runner & Review UIs.
- **Technical Risks:** Timer drift or lost answers during backgrounding/OS kill (mitigated by elapsed-time wall-clock + Room checkpointing every answer and timer interval).
- **Testing Requirements:** Pure JVM unit tests for scoring edge cases (zero negative marking vs `-0.25` negative marking, boundary `00:00` auto-submit, section math); Robolectric CUJ tests for full mock flow & process-death recovery.
- **Acceptance Criteria:** Accurate deterministic scoring across distinct exam configs; zero lost answers on background/kill; smooth scrolling on 100-question palette & review lists.
- **Explicit Exclusions:** Performance analytics dashboard, Daily Challenge streaks, Cloud sync, AI, Monetization.

---

## Phase 4: Performance Analytics, Mistakes & Revision, and Daily Challenge
- **Objectives:** Close the learning loop with actionable performance insights, automated mistake capture, structured revision drills, and Daily Challenge streaks.
- **Features:**
  - `user_progress` ledger updated automatically on every Practice, Mock, and Daily Challenge answer.
  - Mistakes & Bookmarks Hub: view incorrect questions, filter by subject, launch "Retry Mistakes" and "Retry Bookmarks" drills, track consecutive mastery clearing.
  - Performance Analytics Dashboard: overall accuracy, attempted count, avg answering speed, subject & topic breakdown, progress-over-time charts (`Vico` or `Compose-Charts` vetted via `dependency-advisor`), deterministic Weak-Topic detector + 1-tap drill CTA.
  - Home Dashboard upgrades: Daily Study Goal progress ring, Daily Challenge card, streak counter, Recent Activity, Recommended Practice.
- **Dependencies:** Phase 2 & Phase 3 attempt/session pipelines.
- **Deliverables:** `feature/analytics`, `feature/revision`, Daily Challenge engine, Weak-Topic scoring algorithm.
- **Technical Risks:** Expensive Room aggregate queries lagging UI on large attempt histories (mitigated by pre-aggregated `user_progress` table + SQL indexes + `Flow` on `Dispatchers.IO`).
- **Testing Requirements:** Unit tests for weak-topic ranking, streak timezone/date rollovers (PKT), and mistake mastery clearing; Robolectric UI tests for Analytics & Revision flows.
- **Acceptance Criteria:** Incorrect answers automatically enter Revision; retrying correctly updates mastery and analytics trends accurately in real time without UI jank.
- **Explicit Exclusions:** Firebase cloud sync, downloadable remote content packs, AI Tutor, Monetization.

---

## Phase 5: Firebase Integration, Content Packs & Offline Synchronisation
- **Objectives:** Provision Firebase backend, enable optional Google Sign-In with Local-to-Cloud merge, deploy zero-trust Firestore rules, and ship versioned offline Content Pack downloads via WorkManager.
- **Features:**
  - Firebase provisioning (`ProvisionFirebase` for Firestore, Auth Google Sign-In, App Check) + named `R.string.firestore_database_id` integration.
  - Credential Manager Google Sign-In (`GetSignInWithGoogleOption`), Local-to-Cloud Guest Merge (`AccountMergeUseCase`), multi-account `key(uid)` isolation, and **In-App Account Deletion**.
  - Versioned `.json.gz` Content Pack Manager (`feature/packs`): browse packs, Wi-Fi-only toggle, WorkManager download, SHA-256 verification, atomic Room upsert preserving user progress, pack updates & delete-to-free-space.
  - Idempotent `SyncWorker` flushing `pending_sync_ops` (`practiceSessions`, `mockExamAttempts`, `userProgress`, `bookmarks`, `studyGoals`, `dailyChallengeAttempts`, `questionReports`) + Current Affairs staleness filtering.
- **Dependencies:** Phase 4 complete local UX; human decision on Firebase Storage (Blaze) vs Firebase Hosting/CDN for `.json.gz` pack hosting; Blaze billing verification if Storage is chosen.
- **Deliverables:** `firebase-blueprint.json`, `firestore.rules`, `firestore.test.js`, `core/network`, `core/sync`, `feature/packs`, `feature/account`.
- **Technical Risks:** Stale cloud overwriting newer local progress; partial pack import corrupting Room DB; Firestore quota/App Check failures.
- **Testing Requirements:** Mandatory `node --test firestore.test.js` against local Firestore emulator (port `8085`) covering cross-user isolation & validation; unit tests for deterministic conflict resolution & SHA-256 verification; Robolectric tests for Guest-to-Google merge & WorkManager sync.
- **Acceptance Criteria:** Guest works seamlessly; Google Sign-In merges local history cleanly; repeated sync is 100% idempotent; downloaded packs work fully in airplane mode; all Firestore rules tests pass.
- **Explicit Exclusions:** Gemini AI features, Admin CMS web tool, Play Billing/AdMob.

---

## Phase 6: AI Tutoring and Intelligent Recommendations
- **Objectives:** Add strictly optional, App-Check-protected Gemini AI capabilities via Firebase AI Logic (`Firebase.ai`) without degrading offline or core test-prep reliability.
- **Features:**
  - Contextual **AI Question Explanation Assistant** ("Ask why Option B is wrong / simplify step") on Practice Feedback & Mock Review screens.
  - **AI Study-Plan Assistant** generating structured weekly focus recommendations (`Schema.obj(...)` JSON) grounded in the user's real analytics & weak topics.
  - **AI Study Material Helper** (concise topic revision notes on demand).
  - Primary `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25s` timeout) + automatic failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `35s` timeout) on transient errors; clear AI disclaimer badge; graceful offline/error states.
- **Dependencies:** Phase 5 Firebase & App Check provisioning (`"ai_logic"` enabled via `ProvisionFirebase`), Phase 4 Analytics data.
- **Deliverables:** `feature/ai`, streaming chat sheet, structured study-plan UI, per-user rate-limiting/quota guardrails.
- **Technical Risks:** HTTP 403 App Check errors on misconfigured builds; tail latency timeouts; runaway token consumption if unthrottled (mitigated by strict prompt bounds, client/server rate limits, and failover timeouts).
- **Testing Requirements:** Unit tests for failover logic & structured JSON parsing; Robolectric UI tests for `Loading`/`Streaming`/`Error`/offline states.
- **Acceptance Criteria:** AI assists only when online and explicitly invoked; core app & offline mocks remain 100% functional if AI fails or device is offline; zero `GEMINI_API_KEY` in codebase.
- **Explicit Exclusions:** Auto-publishing AI-generated questions directly to students; Google Play Billing / AdMob.

---

## Phase 7: Administration System and Monetization
- **Objectives:** Enable scalable editorial content operations (~800+ MCQ management & pack publishing) and launch responsible Freemium monetization.
- **Features:**
  - **Admin & Bulk Import Pipeline:** Authenticated admin workflow (`admin == true` custom claim) supporting CSV/JSON bulk import, duplicate detection, SME review queue, Current Affairs expiry queue, `questionReports` triage dashboard, and `.json.gz` pack compiler. (Includes internal-only AI variation drafting strictly locked to `DRAFT` status).
  - **Google Play Billing:** Monthly subscription, Quarterly subscription, and Individual Exam Pack unlocks (requiring Google Sign-In + server-side Play Developer API receipt validation writing `subscriptions` + offline grace cache).
  - **Google AdMob (Free Tier Only):** Non-intrusive banners/native cards strictly excluded from active Practice/Mock/Challenge runners.
- **Dependencies:** Phase 5 backend & pack distribution, Phase 6 AI (for internal draft assistance if enabled), beta willingness-to-pay pricing validation.
- **Deliverables:** Admin import/publish tooling & scripts, `BillingRepository`, `AdManager` with active-session suppression guard, server-side receipt verifier.
- **Technical Risks:** Client-side entitlement spoofing (mitigated by server-only `subscriptions` writes); accidental ad leakage into mock exams (mitigated by explicit route-level ad-suppression invariant + UI tests).
- **Testing Requirements:** Billing entitlement state machine tests; Firestore rule tests verifying clients cannot write `subscriptions` or `questions`; UI tests proving zero ads render inside Practice/Mock runners.
- **Acceptance Criteria:** End-to-end editorial draft -> review -> pack publish -> client update works cleanly; test purchases grant entitlements securely; active exam screens have 0 ad views.
- **Explicit Exclusions:** Unverified direct-to-public AI question publishing.

---

## Phase 8: Testing, Security Audit, Privacy & Play Store Release
- **Objectives:** Execute full security hardening, Play policy verification, real-candidate Closed Beta (~800 verified MCQs), and production Google Play rollout.
- **Features:**
  - Finalized ~800+ SME-verified MCQs and 4–6 complete blueprint Mock Exams across FPSC, PPSC, NTS, ETEA, GB, and KP categories.
  - Public Privacy Policy URL, Terms of Service, and External Web Account Deletion Portal.
  - Google Play Console Data Safety Form, Content Rating, Store Listing (validated `<= 30` char title, non-affiliation disclosure, authentic screenshots).
  - 4-week Closed Beta with 50–150 candidates across Federal, Punjab, KP, and Gilgit-Baltistan.
- **Dependencies:** All Phases 1–7 complete, beta content verified.
- **Deliverables:** Signed release AAB, Play Console compliance package, beta defect triage report, production monitoring & GCP budget alert configuration.
- **Technical Risks:** Play Store review rejection (impersonation or Data Safety mismatch); unexpected traffic spike on Firestore/Blaze quotas upon launch.
- **Testing Requirements:** Full regression suite (`gradle :app:testDebugUnitTest`), JS Firestore rules suite, `compile_applet` + `lint_applet` final verification, manual QA on physical mid-range Android devices (low memory, offline/airplane toggles, Dark mode, TalkBack).
- **Acceptance Criteria:** Crash-free sessions `>= 99.5%`, `0` unresolved P0/P1 content accuracy issues, all Play Store compliance gates green, explicit stakeholder release sign-off.
- **Explicit Exclusions:** Post-launch V2 expansions (CSS/PMS/Urdu RTL/MDCAT — queued for post-launch roadmap).
