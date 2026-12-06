# Phase 3 Implementation Report — CadrePrep

**Product:** CadrePrep — *"Prepare with purpose."*  
**Package / Application ID:** `com.azanahmed.cadreprep`  
**Phase:** Phase 3 — Mock Exam Engine & Timed Simulation  
**Status:** Completed (Verified via `compile_applet`, `gradle :app:testDebugUnitTest`, `gradle :app:compileReleaseKotlin`, `gradle :app:lintDebug`, and release asset isolation audit)

---

## 1. Executive Summary

Phase 3 delivers the complete **Mock Exam Engine & Timed Simulation** subsystem on top of CadrePrep's Phase 1–2 Room + Compose architecture while maintaining strict factual integrity, zero fabricated official exam patterns, and release-build development-content isolation.

Candidates can browse the **Mock Exams Hub** (with transparent *"Pattern Unverified"* notices across all 6 authorities when no verified official blueprint exists), configure and launch **Custom Mock Simulations** (duration, question count, positive/negative marking rules, subjects, and difficulty), review pre-exam rules & verified authoritative sources on the **Pre-Exam Briefing** screen, sit fullscreen timed examinations with a live countdown badge, tamper/reboot-resistant timer recovery, **Question Palette** bottom sheet, **Mark for Review**, **Clear Answer** (preserving review marks), background/cold-start **Auto-Submission** on expiry, exact `BigDecimal` score breakdowns, post-exam **Answer Review** (filtering, bookmarking, and local error reporting), and **Mock History**.

---

## 2. Branch & Environment Note

- The container environment hosting `/app/applet` does not contain a `.git` repository; branch creation (`feat/phase-3-mock-examination`) must be handled when syncing externally.
- Gradle commands run directly via `gradle` CLI (`./gradlew` is not used).

---

## 3. Room v1 -> v2 Non-Destructive Migration & Persistence (`core/database`)

### 3.1 Schema v2 & Migration (`MIGRATION_1_2`)
- Upgraded `CadrePrepDatabase` from `version = 1` to `version = 2` (`exportSchema = true`) with exported schema verified at `app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/2.json` (`identityHash = e8a3185dbc353e1210797bc30c4e7c20`).
- Implemented non-destructive `MIGRATION_1_2` in `core/database/migration/DatabaseMigrations.kt`, preserving all existing Phase 1–2 tables and user data (`practice_sessions`, `practice_answers`, `bookmarks`, `question_reports_outbox`, `seed_metadata`, etc.) and adding 7 mock tables:
  1. `mock_blueprints`
  2. `mock_blueprint_sources`
  3. `mock_sections`
  4. `mock_exam_attempts`
  5. `mock_attempt_sections`
  6. `mock_attempt_questions`
  7. `mock_attempt_answers`
- Enforced foreign keys, unique indices (e.g., `(attempt_id, order_index)` and `(attempt_id, question_id)` on `mock_attempt_questions`), and immutable attempt snapshots so post-start blueprint edits cannot alter active or submitted attempts.

---

## 4. Mock Domain Engine, Clock Recovery & Exact Scoring (`feature/mockexam`)

### 4.1 Verified Official vs Custom Simulation Integrity
- `MockBlueprintValidator` enforces non-blank titles, positive durations and counts, valid negative marks (`>= 0`), matching section sums, and—for `OFFICIAL_VERIFIED` blueprints—at least one HTTPS authoritative source citation and `VERIFIED` status.
- `MockHubScreen` displays honest *"Pattern Unverified"* notices for all 6 authorities (`fpsc`, `ppsc`, `nts`, `etea`, `kppsc`, `gb_recruitment`) whenever no `OFFICIAL_VERIFIED + PUBLISHED` blueprint is present, instead of fabricating official question distributions or negative-marking schemes.
- Release-build isolation (`isDebugContentAllowed = BuildConfig.DEBUG`) blocks unverified development sample MCQs from custom mock pools and hides development simulation banners when `false`.

### 4.2 Tamper & Reboot-Resistant Countdown Recovery (`ClockRecoveryPolicy`)
- Combines monotonic `elapsedRealtimeMs`, `bootCount`, `startedEpochMs`, `deadlineEpochMs`, and `lastKnownRemainingMs` checkpoints (`ON_PAUSE`, navigation, and answer saves).
- Detects backward and forward wall-clock manipulation (`CLOCK_MOVED_BACKWARD`, `CLOCK_MOVED_FORWARD`), clamps elapsed time across reboots, never grants extra time, and marks `clockAnomalyReason` on suspicious shifts.
- Background/cold-start expiry sweep (`AutoSubmitExpiredAttemptUseCase`, `RestoreActiveMockAttemptUseCase`) transitions expired `IN_PROGRESS` attempts to `AUTO_SUBMITTED` idempotently and locks all post-submission edits (`MockAttemptLockedException`).

### 4.3 Exact `BigDecimal` Scoring (`ScoreMockAttemptUseCase`)
- Computes per-section and total positive marks, negative deductions, unattempted marks, raw/net score (preserving negative net totals), maximum marks, overall %, attempted accuracy %, and optional passing threshold evaluation (`PASSED` / `FAILED` / `NOT_CONFIGURED`) using exact `BigDecimal` arithmetic.

---

## 5. Compose UI & Navigation Integration

- **Mock Routes (`CadrePrepRoutes` & `CadrePrepNavHost`):** Added type-safe `@Serializable` routes `MocksRoute`, `CustomMockSetupRoute`, `MockBriefingRoute`, `MockRunnerRoute`, `MockResultRoute`, `MockReviewRoute`, and `MockHistoryRoute`.
- **Fullscreen Runner (`MockRunnerScreen` & `QuestionPaletteSheet`):** Hides bottom navigation during active timed mocks, displays a tabular-numeral countdown badge with urgency states, supports `Mark for Review`, `Clear` (keeping `isMarkedForReview`), section/status filtering in a scalable grid palette (`200+` items tested), and confirmation dialogs for exit/submit.
- **Home Dashboard (`HomeScreen` & `HomeViewModel`):** Surfaces **Continue Mock Examination** when an active non-expired `IN_PROGRESS` mock exists, **Timed Competitive Exam Simulations** shortcut card, and **Recent Mock Result** (including `Auto-Submitted` status) after sweep/submission.
- Removed `MocksPlaceholderScreen`; preserved `ProgressPlaceholderScreen` for Phase 4.

---

## 6. Automated Verification Results

- **Unit, Migration & Robolectric Suite (`gradle :app:testDebugUnitTest --console=plain`):**
  - **Passed (`45/45` tests across all suites, 0 failures, exit code `0`):**
    - `CadrePrepMigration1To2Test`: Real Room v1 -> v2 upgrade preserving Phase 1–2 records, validating `2.json` schema, FK cascades, and unique indices.
    - `ScoreMockAttemptUseCaseTest`: Positive, fractional negative (`0.25` / `0.33`), negative net score preservation, section-specific marks, and threshold pass/fail calculation.
    - `MockEngineDomainAndRepoTest`: Blueprint validation, monotonic/wall-clock tampering + reboot clamping + idempotent auto-submit + edit locking, `clearAnswer` mark preservation, cross-section deduplication, immutable attempt snapshots, and release-mode content isolation.
    - `CadrePrepPhase3RobolectricTest` (6 end-to-end UI tests): Unverified pattern honesty across all 6 authorities, release-mode disabled custom mock flow, full 50-question custom mock surviving simulated process death + clock advance -> review (`MARKED` filter, bookmark, local report) -> history, 200-question palette scroll & jump to Q195, cold-start background expiry auto-submission to Home card, and verified official blueprint source citation + threshold + section breakdown.
    - All existing Phase 1 & Phase 2 suites (`CadrePrepAppRobolectricTest`, `CadrePrepDatabaseTest`, `CadrePrepPhase2RobolectricTest`, `PracticeRepositoryTest`, `ContentVisibilityPolicyTest`, `SeedDirectoryRepositoryTest`, `DataStorePreferencesRepositoryTest`).
- **Debug Compilation (`compile_applet`):** Succeeded.
- **Release Compilation & Asset Audit (`gradle :app:compileReleaseKotlin :app:mergeReleaseAssets`):** Succeeded; `app/build/intermediates/assets/release/mergeReleaseAssets/seed/` contains solely `catalog_seed_v1.json`.
- **Android Lint (`gradle :app:lintDebug --console=plain`):** Passed with **0 errors**.
