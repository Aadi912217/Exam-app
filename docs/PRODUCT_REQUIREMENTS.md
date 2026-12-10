# Product Requirements Document (PRD) — CadrePrep

**Document Status:** Phases 1–7B Implemented (Phase 7C Activation & Phase 8 Release Pending Approval)  
**Commercial Brand:** **CadrePrep** (*"Prepare with purpose."*) — formerly codenamed Project Exam in Phase 0  
**Development Application ID:** `com.azanahmed.cadreprep`  
**Target Platform:** Android (Kotlin, Jetpack Compose, Material 3, Offline-First) + Internal React/Vite Admin CMS (`/admin/`)  
**Primary Market:** Pakistan (Federal, Provincial, Gilgit-Baltistan, Khyber Pakhtunkhwa)

---

## 1. Product Vision & Independence Statement

### 1.1 Vision
**Project Exam** is an independent, professional, Android-first competitive examination preparation platform built specifically for Pakistani job seekers and competitive examination candidates. It unifies syllabus-aligned learning, verified subject and topic-wise MCQ practice, realistic configurable mock simulations, granular performance analytics, structured mistake revision, and resilient offline study packs into a single cohesive preparation workflow.

### 1.2 Product Boundaries & Non-Goals
Project Exam is **not**:
- A school, college, or coaching-academy Learning Management System (LMS) or attendance/fee portal.
- An official institutional examination delivery or proctoring platform.
- A static, unverified MCQ dump or scraped PDF/past-paper catalogue.

### 1.3 Mandatory Independence & Non-Affiliation Disclosure
Project Exam is an **independently developed educational product**. It is **not** officially affiliated with, endorsed by, sponsored by, or connected to:
- Federal Public Service Commission (**FPSC** — `https://www.fpsc.gov.pk`)
- Punjab Public Service Commission (**PPSC** — `https://www.ppsc.gop.pk`)
- National Testing Service (**NTS** — `https://www.nts.org.pk`)
- Educational Testing and Evaluation Agency (**ETEA** — `https://etea.edu.pk`)
- Khyber Pakhtunkhwa Public Service Commission (**KPPSC** — `https://www.kppsc.gov.pk`)
- Gilgit-Baltistan recruitment authorities / Testing Service (**GBTS** — `https://gbts.pmrugb.gov.pk`, `https://gilgitbaltistan.gov.pk`)
- Any Ministry, Provincial Department, or the Government of Pakistan.

This disclosure must appear prominently during onboarding, in the Examination Directory, on the About/Legal screen, and in the Google Play Store listing.

---

## 2. Target Audience & User Personas

### 2.1 Market Context
Candidates across Pakistan—especially in Tier-2/Tier-3 cities and mountainous/remote regions such as **Gilgit-Baltistan (GB)** and **Khyber Pakhtunkhwa (KP)**—frequently study on mid-range Android devices (3–4 GB RAM, Android 8–15) over unstable mobile data or metered Wi-Fi. Offline reliability, low memory/battery footprint, clarity of Urdu-contextualized English content, and strict factual accuracy are mandatory product differentiators.

### 2.2 Core User Segments
1. **Graduate General-Recruitment Candidate:** Applying for BPS-16/17 federal/provincial posts (e.g., Assistant Director, Inspector, Assistant, Lecturer screening) via FPSC, PPSC, KPPSC, or GB recruitment. Needs multi-subject syllabus tracking, timed 90–120 minute simulations, and negative-marking awareness where applicable.
2. **Intermediate / Clerical / Police Applicant:** Applying for BPS-05 to BPS-14 roles (Junior Clerk, Constable, Patwari, Data Entry Operator, Teaching Cadre via NTS/ETEA/GBTS). Needs foundational Basic Math, English Grammar, Computer Knowledge, Pakistan/Islamic Studies, and clear simple explanations.
3. **Aptitude & Screening Test Candidate:** Preparing for NTS NAT/GAT-style or ETEA screening assessments. Needs Analytical Reasoning, Quantitative/Basic Math, and time-per-question pacing analytics.
4. **Regional Candidate (GB & KP Focus):** Needs dedicated visibility into regional recruitment patterns, offline question packs for low-connectivity areas, and reliable local persistence without losing work on battery/network drops.

### 2.3 Initial & Future Examination Coverage
**Initial Coverage (Configurable Per Examination Profile):**
- FPSC general recruitment (One-Paper / Screening patterns)
- PPSC general recruitment (One-Paper MCQs)
- NTS recruitment and general aptitude tests
- ETEA recruitment and aptitude tests
- Relevant Gilgit-Baltistan recruitment examinations
- Relevant Khyber Pakhtunkhwa recruitment examinations

**Future Expansion (Post-Launch Roadmap):**
- CSS (Central Superior Services) MPT & Screening
- PMS (Provincial Management Service) Screening
- Specialized technical/subject-specialist examinations (Pedagogy, CS, Engineering, Law)
- University entrance examinations (MDCAT, ECAT, NET)

**Non-Uniformity Rule:** The platform **must never** hardcode or assume uniform exam duration, question count, section structure, passing threshold, or negative-marking rules across examination bodies. Every examination profile uses an independent, reference-backed `ExamConfiguration` record.

---

## 3. Functional Requirements (Areas A–K)

### A. Home Dashboard
- **Welcome & Context Header:** Displays candidate greeting, active primary target examination(s), and offline/sync status indicator (non-intrusive).
- **Selected Examinations Switcher:** Quick access to switch between pinned examinations or manage examination preferences.
- **Continue Preparation Card:** One-tap resume for the last interrupted practice session, revision queue, or in-progress/scheduled study plan item.
- **Daily Study Goal Tracker:** Configurable daily target (e.g., 20 / 30 / 50 questions or 15 / 30 / 45 minutes) showing today's progress ring.
- **Daily Challenge Card:** Highlights today's curated 5–10 question mixed set, current streak count, and completion status (`Not Started`, `In Progress`, `Completed`).
- **Recommended Practice:** Deterministic rule-based weak-topic suggestions (Phase 4) and optional AI study recommendations (Phase 6) based on low accuracy, high mistake density, or untouched syllabus topics.
- **Recent Activity & Progress Summary:** Compact snapshot of recent sessions/mock attempts, 7-day accuracy trend, and total questions mastered.

### B. Examination Directory
- **Structured Hierarchy:** Browse by Examination Category (Federal, Punjab, KP, Gilgit-Baltistan, Aptitude/Testing Agencies) -> Authority -> Examination Name -> Job/Cadre Type.
- **Syllabus & Subject Mapping:** Full breakdown of subjects, topic weights (only where officially published and verified; otherwise marked `"Weightage Not Officially Specified"`), and topics linked directly to practice actions.
- **Examination Configuration Card:** Displays verified duration, total questions, sections, marking scheme (positive marks & negative marking penalty if applicable), and eligibility/reference notes where publicly documented.
- **Authoritative Source Attribution:** Every official exam profile displays the **Authoritative Source URL** (e.g., `fpsc.gov.pk`, `ppsc.gop.pk`, `nts.org.pk`, `etea.edu.pk`, `kppsc.gov.pk`, `gbts.pmrugb.gov.pk`) and **Last Verified Date** (`lastVerifiedAt`), plus a clear disclaimer reminding candidates to check official notices for advertisement-specific changes.

### C. Question Bank
Every question entity must support:
- `questionId` (immutable unique identifier)
- `statement` (plain/formatted text; clean mathematical notation support)
- `options` (ordered list of 4–5 options with stable option IDs)
- `correctOptionId` (verified answer key)
- `explanation` (structured explanation covering why the answer is correct and why key distractors are incorrect)
- `subjectId` & `topicId` (extensible taxonomy)
- `difficulty` (`EASY`, `MEDIUM`, `HARD`)
- `associatedExamIds` (many-to-many mapping to exam profiles/syllabi)
- `language` (ISO code, e.g., `"en"`, future `"ur"`)
- `sourceReference` (editorial citation / authoritative reference URL or original-authoring note; never scraped commercial test prep banks)
- `verificationStatus` (`DRAFT`, `UNDER_REVIEW`, `VERIFIED`, `FLAGGED`, `RETIRED`)
- `lastVerifiedAt` (timestamp)
- `publicationStatus` (`UNPUBLISHED`, `PUBLISHED`, `ARCHIVED`)
- `contentVersion` (semantic/integer version for delta sync & pack verification)
- **Temporal fields for Current Affairs:** `effectiveDate`, `publishedAt`, `reviewDueAt`

**Candidate Question Actions:**
- Bookmark / unbookmark (with optional user tag/note in future enhancement).
- Report an issue (`WRONG_ANSWER`, `TYPO_GRAMMAR`, `OUTDATED_FACT`, `AMBIGUOUS_QUESTION`, `SYLLABUS_MISMATCH`, `OTHER`) with optional free-text comment.
- Add/remove from Revision Queue.

### D. Practice Engine
- **Practice Modes:**
  1. Subject-wise practice
  2. Topic-wise practice
  3. Random mixed drill
  4. Difficulty-filtered practice (`Easy`, `Medium`, `Hard`, `Adaptive/Mixed`)
  5. Examination-specific practice (filtered by selected exam syllabus)
- **Session Controls:** Configurable batch size (10, 20, 30, 50 questions), optional timer per question or untimed study mode, "Unattempted Only" or "Include Previously Attempted" filter.
- **Feedback Behavior:** Immediate answer reveal with detailed explanation and source citation after selecting an option (or toggleable "Check at End" mode).
- **Session Persistence & History:** Active session state persisted locally on every answer so process death or app exit never loses progress; completed sessions logged to `practiceSessions`.

### E. Mock Exam Engine
- **Pre-Exam Briefing Screen:** Shows exam title, authority reference, total questions, total duration, section breakdown, passing criteria (if officially defined), and explicit negative-marking rules (e.g., `0.00` or `-0.25` per wrong answer as configured—never hardcoded globally).
- **Active Simulation Mode:**
  - Distraction-free UI (no ads, no external navigation tabs, Back gesture guarded by pause/exit confirmation).
  - Live countdown timer persisted via elapsed monotonic time + Room checkpointing so timer/answers survive process death.
  - Section tabs / section-locked navigation (configurable per `ExamConfiguration`).
  - Question Palette / Navigator Grid showing status: `Unvisited`, `Answered`, `Marked for Review`, `Answered & Marked`.
  - Clear Answer, Mark for Review, Previous, Next actions.
- **Submission:**
  - Manual submission with unanswered/marked-for-review summary confirmation dialog.
  - Automatic submission when countdown reaches `00:00`.
- **Scoring & Detailed Review:**
  - Calculates raw score, positive marks, negative deductions (only if configured for that exam), net percentage, section-wise breakdown, and time per section/question.
  - Full post-exam solution review filterable by `All`, `Incorrect`, `Skipped`, `Correct`, `Marked for Review`.
- **Assessment Integrity Boundary:** UI clearly states that mock examinations are self-assessment simulations and do not provide tamper-proof proctoring or official score certification.

### F. Performance Analytics
- **Overall Metrics:** Overall accuracy %, total questions attempted, unique questions mastered, total correct/incorrect/skipped, total study time, average answering speed (seconds/question).
- **Granular Breakdowns:** Subject-level accuracy & volume; Topic-level accuracy & speed matrix.
- **Trend Visualizations:** 7-day / 30-day / All-time progress over time (accuracy & daily volume charts, plus mock score trajectory).
- **Weak-Topic Detection:** Deterministic algorithm flagging topics below configurable mastery thresholds (e.g., `< 60%` accuracy with `>= 5` attempts, weighted by recency) alongside actionable "Practice Weak Topic" CTAs.

### G. Mistakes and Revision
- **Automatic Mistake Capture:** Every incorrectly answered question in Practice, Mock Exam, or Daily Challenge is automatically recorded in the user's mistake ledger (`userProgress` / mistake state) with wrong-attempt count and last-missed timestamp.
- **Mistake Lifecycle:** Questions remain in "Needs Revision" until the candidate retries and answers correctly consecutively (configurable mastery rule, e.g., 1 or 2 clean retries, while preserving historical error stats).
- **Bookmarks & Saved Sets:** Dedicated tab for Bookmarked Questions, Incorrect Questions, and Custom Revision Drills (retry all mistakes, retry by subject, retry bookmarks).

### H. Offline Learning
- **Downloadable Content Packs:** Candidates can browse, download, update, and delete **Examination Packs** and **Subject Packs** over Wi-Fi or mobile data (with pack size preview in MB/KB before download).
- **Full Offline Capability:** Once a pack is downloaded, Practice Engine, Mock Exam Engine, Bookmarks, Mistakes Revision, and Performance Analytics operate 100% offline with zero network dependency.
- **Resilient Sync & Versioning:** Local sessions and mock attempts are stored durably in Room and queued for idempotent synchronization via WorkManager when connectivity resumes. Stale cloud state must never overwrite newer local progress. Content packs track `contentVersion` for incremental or clean replacement updates without wiping user attempt history.

### I. User Accounts & Guest Access
- **Immediate Trial Without Forced Sign-Up:** Candidates can launch the app, select exams, download free baseline packs, practice, and run mock exams immediately in **Guest Mode**.
- **Optional Google Sign-In & Account Linking:** Users may sign in at any time using **Google Sign-In** (Jetpack Credential Manager) to enable cloud backup and cross-device progress synchronization.
  - **Architectural Note on Firebase Anonymous Auth vs Local-First Guest Mode:** While the initial prompt lists Firebase anonymous authentication alongside Guest access, the target Firebase backend environment provisions Google Sign-In via Credential Manager and leaves `signInAnonymously()` unprovisioned/prohibited by default (requiring manual Firebase Console configuration and introducing orphaned anonymous UIDs). Therefore, **Phase 0 recommends a Local-First Guest Mode (Room + DataStore) with seamless Local-to-Cloud Merge upon optional Google Sign-In**, while documenting Firebase Anonymous Auth as an unresolved decision if pre-login cloud sync is deemed mandatory (see `docs/TECHNICAL_ARCHITECTURE.md` §7 and `docs/PROJECT_DECISIONS.md`).
- **Profile & Preferences:** Display name, target examinations, daily goal, theme (`System`, `Light`, `Dark`), download-over-Wi-Fi-only toggle, notification preferences.
- **Account Deletion:** Compliant in-app "Delete Account & Cloud Data" flow plus an externally accessible web deletion request URL (Play Policy requirement).

### J. Daily Challenge
- **Daily Set:** Server-seeded (or offline-fallback cached) daily set of 5–10 verified questions across core general subjects.
- **Streaks & History:** Tracks current streak, longest streak, completion status per calendar day (PKT / device local date clearly normalized), and historical challenge scorecards.
- **Offline Tolerance:** Pre-caches upcoming 3–7 days of daily challenge metadata inside downloaded baseline packs where possible, syncing completion once online.

### K. Future AI Features (Phase 6 — Non-Blocking & Strictly Governed)
- **AI Tutor & Question Explanation Assistant:** Contextual conversational follow-up on a specific question ("Explain why Option B is wrong", "Give a simpler example for this math rule") powered by Firebase AI Logic (`Firebase.ai`, Gemini models).
- **Study-Plan Recommendations:** Personalized weekly revision suggestions combining analytics data with exam syllabus weights.
- **Study Material Assistance:** Concise concept summaries and mnemonic aids linked to syllabus topics.
- **Controlled Question Variation Generation (Internal/Editorial):** Generates candidate practice variations strictly into an editorial `DRAFT` sandbox—**never** auto-published as verified exam content without human SME review.
- **Hard Guardrails:** AI is strictly optional, requires network connectivity, clearly labels AI-generated responses with a disclaimer, and **never** gates basic practice, mock scoring, submission, or offline operation.

### L. Internal Editorial CMS & Publishing (Phase 7A Implemented)
- **Independent Admin Web Console (`/admin/`):** Protected by Firebase Auth custom claims (`admin == true` + `adminRole`), completely separated from candidate mobile apps and release APK assets.
- **Editorial Lifecycle Enforcement:** Enforces `authorUid != reviewerUid` peer verification in Firestore rules, normalized duplicate detection (`SHA-256` + Jaccard similarity), required Current Affairs temporal dates (`effectiveDate`, `publishedAt`, `reviewDueAt`), human review locks on AI-assisted drafts (`aiReviewedByHuman == true`), immutable revision snapshots, and 7-day >= 3 distinct-reporter triage.
- **Deterministic Offline Compilation:** Validated `VERIFIED + PUBLISHED` items compile via `tools/pack-compiler/compile_pack.py` into SHA-256-verified `.json.gz` bundles with explicit version rollback history.

### M. Membership & Non-Lockout Monetization Architecture (Phase 7B Implemented, Inactive Until Phase 7C)
- **Permanent Non-Lockout Guarantees:** Core offline study (Practice, Mock Exams, Mistakes & Revision, Analytics, Daily Challenge), AI Tutor, existing free offline packs, and past attempt history remain **100% free and never paywalled**, even if a future Supporter entitlement expires or is revoked.
- **Settings -> CadrePrep Membership (`MembershipScreen`):** Displays active owner tier (`FREE` vs `SUPPORTER`), billing connection readiness (`DISABLED_PHASE_7B`), server-verification policy disclosures, and future UMP consent readiness without showing fabricated PKR pricing, live purchase prompts, or test/live ads prior to Phase 7C Play Console configuration.

---

## 4. Non-Functional Requirements

| Category | Requirement | Target / Constraint |
|---|---|---|
| **Performance** | Cold start to interactive Home screen | `< 2.0s` on mid-range Android (Snapdragon 6xx/Helio G8x class) |
| **Memory & Battery** | Peak RSS during 100-MCQ Mock Exam | Smooth 60fps scrolling (`LazyColumn`), zero unnecessary background wakeups |
| **Offline Reliability** | Core practice, mocks, analytics, revision | 100% functional offline for downloaded packs; zero data loss on process death |
| **Responsive UI** | Window Size Classes | `Compact` (phones), `Medium` (foldables/small tablets), `Expanded` (tablets/ChromeOS) |
| **Accessibility** | Touch targets & screen readers | Minimum `48.dp` touch targets, TalkBack `contentDescription`s, WCAG AA text contrast |
| **Device Support** | Android SDK range | `minSdk = 24` (Android 7.0), `targetSdk = 36`, `compileSdk = 36.1` |
| **App Size** | Initial APK/AAB footprint | Lean APK; core baseline seed compact (`< 2 MB` compressed), bulk packs on-demand |

---

## 5. Product Success Metrics, Beta Plan & Release Gates

### 5.1 Measurable Success KPIs
1. **Onboarding Completion Rate:** `>= 75%` of new installs select at least 1 examination and reach Home Dashboard.
2. **Examination Selection Engagement:** `>= 85%` of active users pin a primary target exam within Day 1.
3. **Practice Session Completion Rate:** `>= 70%` of started practice sessions reach completion.
4. **Mock Exam Completion Rate:** `>= 60%` of started mock exams result in manual or timer-based submission.
5. **Question Reporting & Quality Loop:** `< 1.5%` valid error report rate per 1,000 question attempts; `100%` of high-severity answer-key reports triaged within `72 hours` during active ops.
6. **Content Accuracy Rate:** `>= 99.5%` verified answer-key accuracy across published packs prior to public launch.
7. **Offline Reliability:** `>= 99.5%` pack download + atomic SQLite import success rate; `0` lost mock submissions during airplane-mode testing.
8. **Sync Reliability:** `>= 99%` idempotent sync completion within 24 hours of connectivity restoration; `0` duplicate attempt records.
9. **7-Day Retention (D7):** `>= 22%` in initial beta cohort (target benchmark to validate with real users).
10. **Free-to-Premium Conversion:** Tracked post-Phase 7; target benchmark `2%–5%` among D30 retained users (to be validated via pricing experiments, not assumed upfront).
11. **Crash-Free Sessions:** `>= 99.5%` crash-free user sessions before public Play Store production rollout.

### 5.2 Controlled Beta Testing Programme
Before public Play Store launch, run a structured **4-week Closed Beta** (Google Play Closed Testing track) with **50–150 active Pakistani candidates** distributed across:
- Federal/Punjab (FPSC/PPSC aspirants)
- Khyber Pakhtunkhwa (ETEA/KPPSC aspirants)
- Gilgit-Baltistan (GB recruitment/FPSC aspirants in low-bandwidth conditions)

**Beta Validation Focus:**
- Fact-checking and explanation clarity feedback on the ~800 beta MCQs.
- Real-world offline download and process-death testing on mid-range Xiaomi/Samsung/Infinix/Tecno devices.
- Willingness-to-pay survey & feature prioritization (never guessing PKR pricing blind).

### 5.3 Minimum Release Gates (Before Public Production Launch)
1. Minimum ~800 verified MCQs and complete mock blueprints covering all initial exam categories, with 0 unresolved critical error reports.
2. All official exam configurations linked to verified authoritative URLs and `lastVerifiedAt` dates.
3. Crash-free rate `>= 99.5%` across Closed Beta.
4. 100% pass rate on Firestore Security Rules automated tests, Room migration tests, and Robolectric CUJ tests.
5. Completed Google Play compliance checklist (Privacy Policy, Data Safety, In-App + Web Account Deletion, Independence Disclosure, zero prohibited permissions).

---

## 6. Decision Classification Summary (Updated for Phase 1)

| Classification | Item |
|---|---|
| **Confirmed** | Locked brand **CadrePrep** (*"Prepare with purpose."*) with `com.azanahmed.cadreprep` development identifier; independent Pakistan exam prep platform (not LMS/official portal); FPSC/PPSC/NTS/ETEA/KPPSC/GB Recruitment initial coverage (GB classified explicitly as Regional Recruitment Category); non-uniform configurable exam profiles with explicit unverified-pattern notices until verified; offline-first architecture; guest trial without mandatory signup; no ads during active exams; AI strictly optional/non-blocking. |
| **Assumptions** | Target candidates primarily use mid-range Android devices (`minSdk 24+`) with intermittent mobile connectivity; English is the primary initial assessment language for general recruitment MCQs (Urdu support deferred). |
| **Recommendations** | Use Local-First Guest Mode + Credential Manager Google Sign-In with Local-to-Cloud merge rather than Firebase Anonymous Auth; launch Closed Beta in GB/KP/Punjab/Federal cohorts before monetization. |
| **Unresolved** | Google Play Store final package registration availability check for `com.azanahmed.cadreprep` before public release; exact verified question counts/durations/marking schemes for Phase 2–3 mock blueprints; whether Urdu-script MCQs are required in V1 or V2; whether Firebase Anonymous Auth must be manually enabled. |
| **Risks** | Exam authorities changing syllabus/marking patterns without notice (mitigated by `lastVerifiedAt` + source URLs + modular configs); mid-range device storage/OOM pressure on large packs (mitigated by compressed JSON streaming import). |
