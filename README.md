# CadrePrep

**Prepare with purpose.**

CadrePrep is an independent, Android-first competitive examination preparation platform for Pakistani candidates targeting **FPSC**, **PPSC**, **NTS**, **ETEA**, **KPPSC**, and **Gilgit-Baltistan Regional Recruitment** examinations.

> **Independence & Non-Affiliation Notice:** CadrePrep is an independently developed educational platform. It is **not** affiliated with, endorsed by, or connected to FPSC, PPSC, NTS, ETEA, KPPSC, GBTS, or any government ministry or department.

---

## Current Project Status: Phase 4 Complete

**Application Identity:**
- **Display Name:** `CadrePrep`
- **Tagline:** `Prepare with purpose.`
- **Development Application ID & Namespace:** `com.azanahmed.cadreprep`
- **Repository Name:** `Exam-app`

### Implemented Across Phases 1–4
- **Phase 1 — Foundation & Directory:** Feature-oriented Kotlin + Jetpack Compose + Material 3 architecture (`MVVM + Repository + Manual DI` via `AppContainer`), custom adaptive launcher icon, bundled typography (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`), Light/Dark/System themes via DataStore, adaptive `NavigationBar`/`NavigationRail` shell with `@Serializable` Navigation Compose routes, 3-step Guest Mode onboarding, Examination Directory (6 authorities, 6 profiles), and Settings.
- **Phase 2 — Question Bank & Practice Engine:** Room `CadrePrepDatabase` (`catalog_seed_v1.json` with 6 authorities, 6 exams, 10 subjects, 60 topics; debug-only `dev_questions_pack_v1.json` with 120 sample MCQs isolated from release builds), 5 Practice modes (Subject, Topic, Random Mixed, Difficulty, Exam-Specific), Immediate Feedback vs Check at End, Bookmarks + Practice Bookmarked, Practice History, process-death resume, and local `question_reports_outbox`.
- **Phase 3 — Mock Examination Engine:** Room schema v2 (`MIGRATION_1_2`, `2.json`), Mock Hub with honest *"Pattern Unverified"* disclosures across authorities, Custom Mock setup & Pre-Exam Briefing, fullscreen distraction-free timed runner, Question Palette (`200+` items), `Mark for Review` & `Clear Answer`, tamper/reboot-resistant countdown recovery, background/cold-start auto-submit, exact `BigDecimal` scoring, post-exam Review, and Mock History.
- **Phase 4 — Performance Analytics, Mistakes & Revision, Daily Challenge:** Room schema v3 (`MIGRATION_2_3`, `3.json`, 31 tables), deterministic event-sourced progress ledger (`question_attempt_events` + `user_progress`), **Mistakes & Revision Hub** (2-consecutive-correct revision mastery rule, independent bookmarks, status/sort/subject/topic filters, 1-tap retry drills), **Analytics Overview & Subject Detail** (KPIs, native Compose `Canvas` volume & accuracy trend charts, Weak-Topic detector, deterministic practice recommendations), **PKT (`Asia/Karachi`) Daily Challenge** (10 mixed non-expired questions, process-death resume, non-restartable completed challenge, consecutive streak counter), and live Home Dashboard integration.

*(Phase 5 Firebase Cloud Sync & Downloadable Packs, Phase 6 AI Tutor, and Phase 7 Admin & Monetization remain cleanly scoped and excluded from Phase 4.)*

---

## Project Documentation (`docs/`)

- `docs/PRODUCT_REQUIREMENTS.md` — Product vision, target personas, functional requirements, and release gates
- `docs/TECHNICAL_ARCHITECTURE.md` — Kotlin/Compose architecture, Room v3 + SeedImporter + Learning Loop design
- `docs/DATABASE_DESIGN.md` — Room v3 SQLite schema (31 tables) & target Firestore schemas
- `docs/CONTENT_STRATEGY.md` — 10-subject taxonomy (60 topics), authoring standards, and debug vs production visibility rules
- `docs/MONETIZATION_STRATEGY.md` — Deferred Phase 7 freemium & ad-exclusion rules
- `docs/UI_UX_GUIDELINES.md` — CadrePrep M3 design tokens, typography, and UX patterns
- `docs/SECURITY_AND_PRIVACY.md` — Zero-trust Firestore rules, Play Store & privacy compliance
- `docs/DEVELOPMENT_ROADMAP.md` — Phased delivery plan (Phases 0–8)
- `docs/PROJECT_DECISIONS.md` — Decision log, assumptions, and open items
- `docs/PHASE_1_IMPLEMENTATION_REPORT.md` — Phase 1 deliverables and verification summary
- `docs/PHASE_2_IMPLEMENTATION_REPORT.md` — Phase 2 deliverables, schema/seed summary, and verification results
- `docs/PHASE_3_IMPLEMENTATION_REPORT.md` — Phase 3 deliverables, Room v2 migration, and mock engine verification
- `docs/PHASE_4_IMPLEMENTATION_REPORT.md` — Phase 4 deliverables, Room v3 migration, analytics/revision/daily challenge verification

---

## Building & Testing Locally

Use `gradle` (in container environments without `./gradlew`):

```bash
# Build debug APK
gradle :app:assembleDebug

# Run JVM unit + Robolectric Room & Compose UI tests
gradle :app:testDebugUnitTest

# Verify release Kotlin compilation & Android Lint
gradle :app:compileReleaseKotlin
gradle :app:lintDebug
```
