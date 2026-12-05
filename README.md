# CadrePrep

**Prepare with purpose.**

CadrePrep is an independent, Android-first competitive examination preparation platform for Pakistani candidates targeting **FPSC**, **PPSC**, **NTS**, **ETEA**, **KPPSC**, and **Gilgit-Baltistan Regional Recruitment** examinations.

> **Independence & Non-Affiliation Notice:** CadrePrep is an independently developed educational platform. It is **not** affiliated with, endorsed by, or connected to FPSC, PPSC, NTS, ETEA, KPPSC, GBTS, or any government ministry or department.

---

## Current Project Status: Phase 2 Complete

**Application Identity:**
- **Display Name:** `CadrePrep`
- **Tagline:** `Prepare with purpose.`
- **Development Application ID & Namespace:** `com.azanahmed.cadreprep`
- **Repository Name:** `Exam-app`

### Implemented in Phase 1
- Feature-oriented Kotlin + Jetpack Compose + Material 3 foundation (`MVVM + Repository + Manual DI` via `AppContainer`).
- Custom adaptive launcher icon and bundled typography (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`).
- Light, Dark, and System themes persisted via Jetpack DataStore (`PreferencesRepository`).
- Adaptive navigation shell (`NavigationBar` on Compact `< 600.dp`, `NavigationRail` on Medium/Expanded `>= 600.dp`) with type-safe `@Serializable` routes.
- 3-step Guest Mode onboarding with non-affiliation disclosure, exam interest pinning, and daily question goal setup.
- Home Dashboard, Settings screen, and Examination Directory with official source attribution and unverified-pattern notices.

### Implemented in Phase 2
- **Room Offline Database (`CadrePrepDatabase` v1, 20 tables):** Exported schema (`app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/1.json`), foreign keys, indexes, `normalized_stem_hash` unique constraint, and `DatabaseMigrations` baseline.
- **Catalog & Development Sample Seeding (`SeedImporter`):**
  - Production catalog seed (`app/src/main/assets/seed/catalog_seed_v1.json`): 6 examination authorities, 6 exam profiles, 10 core subjects, and 60 topics imported atomically while preserving user data.
  - Debug-only sample MCQ pack (`app/src/debug/assets/seed/dev_questions_pack_v1.json`): 120 sample MCQs (12 per subject) strictly tagged `UNDER_REVIEW` + `UNPUBLISHED` and excluded from `release` builds at both asset-packaging and repository query levels.
- **5-Mode Offline Practice Engine:** Subject Practice, Topic Practice, Random Mixed Practice, Difficulty Practice (`Easy`/`Medium`/`Hard`), and Exam-Specific Prep (with explicit verification-pending notice), configurable batch sizes (`10`/`20`/`30`/`50`), attempt filters, and **Immediate Feedback** vs **Check at End** feedback modes.
- **Process-Death Resilience & Session Resume:** Room-backed checkpointing on every answer and index navigation, with automatic **Continue Practice** cards on Home and Practice Hub.
- **Session Results, Bookmarks, History & Local Error Reporting:** Accuracy and timing breakdown (zero negative marking), `All`/`Incorrect`/`Correct`/`Skipped` answer review filters, offline bookmarks with "Practice Bookmarked Questions", completed & active practice history, and validated `<= 500` char local `question_reports_outbox`.
- **Home Integration:** Real local daily practiced question counter (`todayAnsweredCount`) and direct practice resume/entry actions.

*(Phase 3 Timed Mock Engine, Phase 4 Analytics & Revision, Phase 5 Firebase & Sync Packs, Phase 6 AI Tutor, and Phase 7 Monetization/Admin remain cleanly scoped and excluded from Phase 2.)*

---

## Project Documentation (`docs/`)

- `docs/PRODUCT_REQUIREMENTS.md` — Product vision, target personas, functional requirements, and release gates
- `docs/TECHNICAL_ARCHITECTURE.md` — Kotlin/Compose architecture, Room + SeedImporter pipeline, and offline-first sync design
- `docs/DATABASE_DESIGN.md` — Room v1 SQLite schema & target Firestore schemas
- `docs/CONTENT_STRATEGY.md` — 10-subject taxonomy (60 topics), authoring standards, and debug vs production visibility rules
- `docs/MONETIZATION_STRATEGY.md` — Deferred Phase 7 freemium & ad-exclusion rules
- `docs/UI_UX_GUIDELINES.md` — CadrePrep M3 design tokens, typography, and UX patterns
- `docs/SECURITY_AND_PRIVACY.md` — Zero-trust Firestore rules, Play Store & privacy compliance
- `docs/DEVELOPMENT_ROADMAP.md` — Phased delivery plan (Phases 0–8)
- `docs/PROJECT_DECISIONS.md` — Decision log, assumptions, and open items
- `docs/PHASE_1_IMPLEMENTATION_REPORT.md` — Phase 1 deliverables and verification summary
- `docs/PHASE_2_IMPLEMENTATION_REPORT.md` — Phase 2 deliverables, schema/seed summary, and verification results

---

## Building & Testing Locally

Use `gradle` (in container environments without `./gradlew`):

```bash
# Build debug APK
gradle :app:assembleDebug

# Run JVM unit + Robolectric Room & Compose UI tests
gradle :app:testDebugUnitTest

# Run Android Lint
gradle :app:lintDebug
```
