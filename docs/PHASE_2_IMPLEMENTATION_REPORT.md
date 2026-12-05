# Phase 2 Implementation Report — CadrePrep

**Product:** CadrePrep — *"Prepare with purpose."*  
**Package / Application ID:** `com.azanahmed.cadreprep`  
**Phase:** Phase 2 — Offline Question Bank & Practice Engine  
**Status:** Completed (Verified via `gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` and release asset audit)

---

## 1. Executive Summary

Phase 2 transforms CadrePrep from an architectural and directory foundation into a complete **offline-first Room Question Bank and 5-Mode Practice Engine** while strictly preserving Phase 1's independence disclosures, zero-fabrication guarantees, and release-content isolation rules.

Candidates can now browse all **10 subjects** and **60 topics**, configure and launch **5 distinct practice modes**, answer MCQs in **Immediate Feedback** or **Check at End** mode, inspect full pedagogical and distractor explanations, bookmark questions and launch bookmarked drills, submit validated local error reports, review detailed session results and practice history, and resume interrupted sessions seamlessly across app kills / process death.

---

## 2. Branch & Environment Note

- The container environment hosting `/app/applet` does not contain a `.git` repository (`git` metadata is not mounted in the workspace). Consequently, branch creation (`feat/phase-2-question-bank-practice`) could not be executed locally and must be committed onto the target branch when syncing externally.
- Build commands in this container run using `gradle` directly (`gradle` CLI; `./gradlew` is not used).

---

## 3. Room Database & Persistence Architecture (`core/database`)

### 3.1 Schema & Entities (`CadrePrepDatabase` v1)
Implemented `CadrePrepDatabase` (`database = "cadreprep.db"`, `version = 1`, `exportSchema = true`) with KSP schema export verified at `app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/1.json`, custom `DatabaseConverters`, and explicit `DatabaseMigrations` scaffolding:

- **Catalog & Governance (9 tables):** `examination_authorities`, `authority_sources`, `exams`, `exam_focus_areas`, `subjects`, `topics`, `exam_configurations`, `syllabi`, `syllabus_entries`.
- **Question Bank (3 tables):** `questions` (unique `normalized_stem_hash`, foreign keys to `subjects`/`topics`, difficulty/verification/publication enums, Current Affairs `effective_date_epoch_ms`/`published_at_epoch_ms`/`review_due_at_epoch_ms`), `question_options` (composite PK `question_id + option_id`), `question_exam_links` (N:N mapping to `exams`).
- **Practice Sessions (4 tables):** `practice_sessions` (`practice_mode`, `feedback_mode`, `ordered_question_ids`, `current_question_index`, `accumulated_time_ms`, `status`), `practice_session_subject_filters`, `practice_session_questions` (composite PK `session_id + order_index`), `practice_answers` (per-question answer & duration).
- **Interactions & Metadata (4 tables):** `bookmarks`, `question_reports_outbox` (local `QUEUED_LOCAL` outbox with duplicate guard and `<= 500` char details validation), `seed_metadata`, `installed_content_metadata`.

### 3.2 Atomic, Idempotent Seeding (`SeedImporter`)
- Imports `app/src/main/assets/seed/catalog_seed_v1.json` in all builds (6 examination authorities, 6 exam profiles, 10 subjects, 60 topics) and records SHA-256 checksum metadata in `seed_metadata` & `installed_content_metadata`.
- Preserves existing user data (`practice_sessions`, `practice_answers`, `bookmarks`, `question_reports_outbox`) across seed upgrades and safely retires removed pack items (`RETIRED` / `ARCHIVED`) rather than deleting user history.

---

## 4. Question Bank, Taxonomy & Release Isolation

### 4.1 Seeded Taxonomy & Development Sample Questions
- **Catalog (`catalog_seed_v1.json`):** 6 authorities (`fpsc`, `ppsc`, `nts`, `etea`, `kppsc`, `gb_recruitment`), 6 exam profiles, 10 subjects (`pak_studies`, `eng_grammar`, `eng_vocab`, `gen_knowledge`, `islamic_studies`, `basic_math`, `comp_knowledge`, `everyday_science`, `analytical_reasoning`, `current_affairs`), and 60 topics (6 topics per subject).
- **Development Samples (`app/src/debug/assets/seed/dev_questions_pack_v1.json`):** 120 sample MCQs (`12` per subject, `2` per topic, 4 options each with `explanation`, `distractorExplanation`, `sourceTitle`, `sourceReference`, normalized SHA-256 stem hashes, and explicit temporal dates on Current Affairs items). Every development sample carries `verificationStatus = UNDER_REVIEW` and `publicationStatus = UNPUBLISHED`.

### 4.2 Release Build Content Isolation (Verified)
1. **Asset Packaging Isolation:** `dev_questions_pack_v1.json` is stored solely under `app/src/debug/assets/seed/`. Inspection of `app/build/intermediates/assets/release/mergeReleaseAssets/seed/` confirms only `catalog_seed_v1.json` is packaged in release builds (whereas debug builds include both).
2. **Importer & Repository Enforcement:** `AppContainer.isDebugContentAllowed` binds to `BuildConfig.DEBUG`. When `false`:
   - `SeedImporter` skips debug packs (`dev_questions_pack_v1.json`) and rejects any non-`VERIFIED` or non-`PUBLISHED` questions.
   - `RoomQuestionRepository` hard-forces `onlyVerifiedPublished = true` on all count and query DAO calls.
   - `RoomBookmarkRepository` excludes hidden debug/unpublished questions from active release bookmark lists and drills.
3. **Honest UI Disclosures:** Debug builds display *"Development sample content — pending independent editorial review."* banners on Practice Hub, Practice Setup, and Practice Runner; release builds with 0 `VERIFIED + PUBLISHED` questions display a clean editorial-pending state rather than fake questions.

---

## 5. Practice Engine & Integrated UI Features (`feature/practice` + `feature/home`)

- **5 Practice Modes + Bookmarked Drill:**
  1. `SUBJECT` (Single or multi-subject selection)
  2. `TOPIC` (Subject -> Topic selector, also deep-linkable from Practice Hub topic chips)
  3. `RANDOM` (Mixed drill across all 10 subjects)
  4. `DIFFICULTY` (`Easy`, `Medium`, `Hard`)
  5. `EXAM` (Exam-Specific Prep linked from Practice Hub or `ExamProfileDetailScreen`, displaying the mandatory notice clarifying that official timing, sections, and negative-marking mock rules remain Phase 3 and unverified patterns are not invented)
- **Session Configuration (`PracticeSetupScreen`):** Live matching question count from Room, Batch Size (`10`, `20`, `30`, `50`), Attempt Filter (`All Matching`, `Unattempted Only`, `Previously Attempted`), Feedback Mode (`Immediate Feedback` vs `Check at End`), and zero negative marking.
- **Practice Runner (`PracticeRunnerScreen`):** Metadata badges (subject, topic, difficulty, feedback mode, Current Affairs `"As of <date>"` tag), immediate rationale + distractor explanations in Immediate Feedback mode, deferred review in Check at End mode, bookmark toggle, local error-report dialog (`ReportQuestionDialog`), pause & save confirmation, and finish confirmation when unanswered questions remain.
- **Process-Death Recovery:** Active session question order, `currentQuestionIndex`, `accumulatedTimeMs`, and per-answer selections persist immediately in Room and on lifecycle `ON_PAUSE`, restoring cleanly to the Home **Continue Practice** card and Practice Hub resume card after simulated process death.
- **Session Result, Bookmarks & Practice History:**
  - `PracticeResultScreen`: Accuracy %, total/correct/incorrect/skipped pills (zero negative marking), total & average time, `All`/`Incorrect`/`Correct`/`Skipped` filter chips, full explanations, bookmarking, and reporting.
  - `BookmarksScreen`: Lists bookmarked MCQs with **"Practice Bookmarked Questions"** launcher and inline unbookmark actions.
  - `PracticeHistoryScreen`: Separates resumable in-progress sessions from completed sessions and links back into `PracticeResultScreen`.
- **Home Dashboard Integration:** Surfaces live `todayAnsweredCount` (distinct questions answered locally today) in `DailyGoalCard`, live **Continue Practice** resume card when an `IN_PROGRESS` session exists, and a direct **Start Practice** CTA, while keeping Daily Challenge and Progress Overview as honest Phase 4 placeholders.

---

## 6. Automated Verification Results

- **Unit + Robolectric Suite (`gradle :app:assembleDebug :app:testDebugUnitTest --console=plain`):**
  - **Passed (`31/31` tests across all suites, 0 failures, exit code `0`):**
    - `CadrePrepAppRobolectricTest` (6 tests): Brand/package identity, guest onboarding flow, 5-tab navigation, `NavigationRail` expanded layout, Room-backed Directory search/filter/detail, Settings DataStore persistence.
    - `SeedDirectoryRepositoryTest` (2 tests): Room catalog seeding integrity (6 authorities, 6 exam profiles, 10 subjects, 60 topics) and category filtering.
    - `CadrePrepDatabaseTest`: 20-table schema integrity, Room foreign keys, unique `normalized_stem_hash` strict insert enforcement, idempotent `SeedImporter` upgrade preservation of user sessions/answers/bookmarks/reports, and Room-backed schema verification (`1.json`).
    - `PracticeRepositoryTest`: All 5 practice modes, Attempt Filter (`Unattempted` vs `Previously Attempted`), zero negative marking score calculation, process-death session restoration, Bookmark toggle + Practice Bookmarked drill, and local Report validation & duplicate prevention.
    - `ContentVisibilityPolicyTest`: Confirms `isDebugContentAllowed = false` excludes `dev_questions_pack_v1.json` and enforces `VERIFIED + PUBLISHED` visibility across repository queries and bookmarks.
    - `CadrePrepPhase2RobolectricTest` (3 tests): End-to-end Immediate Feedback practice -> bookmark -> local report dialog -> simulated process death (`ViewModelStore` clear + container/DB reopen) -> Home Resume -> Session Result -> Home Daily Goal (`2 of 20 questions today`); Check-at-End Exam-Specific Prep -> verified notice -> Practice History -> Bookmarks -> Practice Bookmarked drill; and Release-mode empty editorial banner verification.
- **Android Lint (`gradle :app:lintDebug --console=plain`):** Passed with **0 errors**.
- **Release Asset & Compilation Audit (`gradle :app:assembleRelease --console=plain`):**
  - `:app:compileReleaseKotlin`, `:app:compileReleaseJavaWithJavac`, `:app:dexBuilderRelease`, `:app:mergeDexRelease`, `:app:mergeReleaseAssets`, and `:app:lintVitalRelease` all **succeeded**.
  - Verified `app/build/intermediates/assets/release/mergeReleaseAssets/seed/` contains only `catalog_seed_v1.json` (zero dev questions).
  - `:app:packageRelease` failed solely because the pre-existing release signing config references `/app/applet/my-upload-key.jks`, which is intentionally absent in this development container (`signingConfigs` left unmodified per policy).

---

## 7. Explicit Phase 2 Exclusions (Preserved for Phases 3–7)

The following items were **intentionally excluded** from Phase 2 and remain deferred to their scheduled phases:
- **Phase 3 (Mock Examination Engine):** Countdown mock timers, auto-timeout submission, configurable negative marking (`negativeMarksPerWrong`), question palette (`Marked for Review`), section locking, and official pattern mock blueprints.
- **Phase 4 (Analytics & Revision):** Multi-session analytics charts, weak-topic ranking engine, mistake mastery clearing drills, and Daily Challenge streaks.
- **Phase 5–7:** Firebase Auth/Firestore sync, downloadable remote `.json.gz` Content Packs, WorkManager sync, Firebase AI Logic (`Firebase.ai`), Admin CMS tooling, Google Play Billing, and AdMob.

---

**Ready for Stakeholder Review & Explicit Phase 3 Approval.**
