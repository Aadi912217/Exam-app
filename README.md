# CadrePrep

**Prepare with purpose.**

CadrePrep is an independent, Android-first competitive examination preparation platform for Pakistani candidates targeting **FPSC**, **PPSC**, **NTS**, **ETEA**, **KPPSC**, and **Gilgit-Baltistan Regional Recruitment** examinations.

> **Independence & Non-Affiliation Notice:** CadrePrep is an independently developed educational platform. It is **not** affiliated with, endorsed by, or connected to FPSC, PPSC, NTS, ETEA, KPPSC, GBTS, or any government ministry or department.

---

## Current Project Status: Phase 1 Complete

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
- Home Dashboard with honest zero-data states (no fabricated stats or streaks).
- Examination Directory with live search, category filtering, official source attribution, unverified-pattern notices, and Authority/Exam Profile detail screens.
- Explicit Phase 2–4 placeholders for Practice, Mocks, and Progress, plus a functional Settings screen.

*(Phase 2 Question Bank & Practice Engine, Phase 3 Mock Engine, Phase 4 Analytics & Revision, Phase 5 Firebase & Offline Packs, Phase 6 AI Tutor, and Phase 7 Monetization/Admin remain cleanly scoped for subsequent phases.)*

---

## Project Documentation (`docs/`)

- `docs/PRODUCT_REQUIREMENTS.md` — Product vision, target personas, functional requirements, and release gates
- `docs/TECHNICAL_ARCHITECTURE.md` — Kotlin/Compose architecture, content pack pipeline, and offline-first sync design
- `docs/DATABASE_DESIGN.md` — Dual-layer Room & Firestore schemas
- `docs/CONTENT_STRATEGY.md` — 10-subject taxonomy, authoring standards, and quality governance
- `docs/MONETIZATION_STRATEGY.md` — Deferred Phase 7 freemium & ad-exclusion rules
- `docs/UI_UX_GUIDELINES.md` — CadrePrep M3 design tokens, typography, and UX patterns
- `docs/SECURITY_AND_PRIVACY.md` — Zero-trust Firestore rules, Play Store & privacy compliance
- `docs/DEVELOPMENT_ROADMAP.md` — Phased delivery plan (Phases 0–8)
- `docs/PROJECT_DECISIONS.md` — Decision log, assumptions, and open items
- `docs/PHASE_1_IMPLEMENTATION_REPORT.md` — Phase 1 deliverables and verification summary

---

## Building & Testing Locally

Use `gradle` (in container environments without `./gradlew`):

```bash
# Build debug APK
gradle :app:assembleDebug

# Run JVM unit + Robolectric Compose UI tests
gradle :app:testDebugUnitTest

# Run Android Lint
gradle :app:lintDebug
```
