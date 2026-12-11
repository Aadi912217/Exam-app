# CadrePrep

**Prepare with purpose.**

CadrePrep is an independent, Android-first competitive examination preparation platform for Pakistani candidates targeting **FPSC**, **PPSC**, **NTS**, **ETEA**, **KPPSC**, and **Gilgit-Baltistan Regional Recruitment** examinations.

> **Independence & Non-Affiliation Notice:** CadrePrep is an independently developed educational platform. It is **not** affiliated with, endorsed by, or connected to FPSC, PPSC, NTS, ETEA, KPPSC, GBTS, or any government ministry or department.

---

## Current Project Status: Phase 8 Release-Readiness Complete (Built on Phase 7A & 7B; Phase 7C Disabled by Design; Stopping for Owner Sign-Off)

**Application Identity:**
- **Display Name:** `CadrePrep`
- **Tagline:** `Prepare with purpose.`
- **Development Application ID & Namespace:** `com.azanahmed.cadreprep`
- **Repository Name:** `Exam-app`

### Implemented Across Phases 1–7B
- **Phase 1 — Foundation & Directory:** Feature-oriented Kotlin + Jetpack Compose + Material 3 architecture (`MVVM + Repository + Manual DI` via `AppContainer`), custom adaptive launcher icon, bundled typography (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`), Light/Dark/System themes via DataStore, adaptive `NavigationBar`/`NavigationRail` shell with `@Serializable` Navigation Compose routes, 3-step Guest Mode onboarding, Examination Directory (6 authorities, 6 profiles), and Settings.
- **Phase 2 — Question Bank & Practice Engine:** Room `CadrePrepDatabase` (`catalog_seed_v1.json` with 6 authorities, 6 exams, 10 subjects, 60 topics; debug-only `dev_questions_pack_v1.json` with 120 sample MCQs isolated from release builds), 5 Practice modes (Subject, Topic, Random Mixed, Difficulty, Exam-Specific), Immediate Feedback vs Check at End, Bookmarks + Practice Bookmarked, Practice History, process-death resume, and local `question_reports_outbox`.
- **Phase 3 — Mock Examination Engine:** Room schema v2 (`MIGRATION_1_2`, `2.json`), Mock Hub with honest *"Pattern Unverified"* disclosures across authorities, Custom Mock setup & Pre-Exam Briefing, fullscreen distraction-free timed runner, Question Palette (`200+` items), `Mark for Review` & `Clear Answer`, tamper/reboot-resistant countdown recovery, background/cold-start auto-submit, exact `BigDecimal` scoring, post-exam Review, and Mock History.
- **Phase 4 — Performance Analytics, Mistakes & Revision, Daily Challenge:** Room schema v3 (`MIGRATION_2_3`, `3.json`, 31 tables), deterministic event-sourced progress ledger (`question_attempt_events` + `user_progress`), **Mistakes & Revision Hub** (2-consecutive-correct revision mastery rule, independent bookmarks, status/sort/subject/topic filters, 1-tap retry drills), **Analytics Overview & Subject Detail** (KPIs, native Compose `Canvas` volume & accuracy trend charts, Weak-Topic detector, deterministic practice recommendations), **PKT (`Asia/Karachi`) Daily Challenge** (10 mixed non-expired questions, process-death resume, non-restartable completed challenge, consecutive streak counter), and live Home Dashboard integration.
- **Phase 5 — Firebase Accounts, Synchronisation & Offline Packs:** Room schema v4 (`MIGRATION_3_4`, `4.json`, 37 tables), Credential Manager Google Sign-In (`GetSignInWithGoogleOption`), owner-scoped local workspaces (`guest_local` vs `firebase:{uid}`) with explicit Guest-to-Google merge & re-authenticated in-app account deletion, named Firestore DB (`R.string.firestore_database_id`) + zero-trust `firestore.rules`, idempotent `WorkManager` sync outbox (`pending_sync_ops`), and SHA-256-verified `.json.gz` offline Content Packs (`feature/packs` + `tools/pack-compiler`).
- **Phase 6 — AI Tutoring & Intelligent Learning Assistance:** Room schema v5 (`MIGRATION_4_5`, `5.json`, 38 tables with local-only `ai_saved_learning_artifacts`), Firebase AI Logic (`Firebase.ai` + App Check; zero embedded API keys) powering `AiTutorBottomSheet` (Practice Immediate Feedback, Practice Results, Submitted Mock Review, Mistakes Hub — **strictly excluded** from active `MockRunnerScreen`), `AiStudyPlanScreen` (taxonomy-validated structured JSON plans), `AiStudyMaterialScreen` (with Current Affairs temporal caution), explicit first-use `AiConsentModal`, PII sanitization, PKT rate limiting, and primary/fallback routing (`gemini-4-hydrogen` -> `gemini-3.5-flash-lite` on timeout/5xx only).
- **Phase 7A — Internal Admin CMS, CLI Custom Claims & Pack Publishing:** React 19 + TypeScript + Vite Internal Admin Console (`/admin/`), Firebase Auth custom-claim RBAC provisioning scripts (`/scripts/admin/` supporting `SUPER_ADMIN`, `CONTENT_EDITOR`, `CONTENT_REVIEWER`, `REPORT_MODERATOR`), zero-trust `firestore.rules` + `firestore.indexes.json` enforcing author != reviewer separation, AI human-review locks, Current Affairs temporal validation, immutable revisions & `adminAuditLogs`, client-admin 7-day >= 3 distinct-reporter triage (`editorialReportTriage`), and upgraded deterministic `tools/pack-compiler/compile_pack.py` with version overwrite protection and rollback history.
- **Phase 7B — Android Monetization Architecture, Play Billing & Ad Readiness (Disabled by Design):** Room schema v6 (`MIGRATION_5_6`, `6.json`, 39 tables adding `user_entitlements_cache`), `billing-ktx:7.1.1` adapter (`PlayBillingGateway`), pure `EntitlementValidator` (rejecting unverified client claims, enforcing bounded 7-day offline grace, guaranteeing 100% permanent non-lockout for core study/analytics/AI/history), read-only Firestore `/users/{uid}/entitlements` & `/subscriptions`, `AdPolicy` + `DefaultAdConsentManager` (strictly inactive in Phase 7B with zero AdMob App ID or live/test ad units, and permanent prohibition on Practice/Mock/DailyChallenge/Scoring/MistakesReview), and `MembershipScreen` accessible from `Settings`.

- **Phase 8 — Release Readiness, Security, Privacy, Content Validation & Closed Beta Prep:** Room schema v7 (`MIGRATION_6_7`, `7.json`, `40` entities adding `ai_output_reports`), accessible **Report AI output** across AI Tutor / Study Plan / Study Material with `AiPrivacySanitizer` (`+923XX` regex fix), `allowBackup="false"` + XML backup/transfer exclusions, release log PII suppression, pack path/size hardening, release R8 shrinking & obfuscation (`proguard-rules.pro` + `mapping.txt`), `8/8` `.so` ELF `16 KB` page-size alignment verified (`0x4000`), Settings Legal/Privacy/Deletion dialogs + static HTML legal bundle under `/hosting/public/`, honest `0`-verified-MCQ inventory report, 4-week Closed Beta plan, and Play Console compliance checklist (`97/97` active Android tests + `13/13` Firestore emulator tests passing).

*(Phase 7C live Play Console SKUs / server receipt verifier / AdMob activation remain **`DISABLED BY DESIGN`**; live Firebase Hosting deploy, upload keystore AAB packaging, verified beta MCQs, and Play Console upload await owner input & explicit approval.)*

---

## Project Documentation (`docs/`)

- `docs/PRODUCT_REQUIREMENTS.md` — Product vision, target personas, functional requirements, and release gates
- `docs/TECHNICAL_ARCHITECTURE.md` — Kotlin/Compose architecture, Room v6 + Sync + Firebase AI Logic + Billing/Ads readiness + Admin CMS stack
- `docs/DATABASE_DESIGN.md` — Room v6 SQLite schema (39 tables) & Firestore cloud + Phase 7A/7B schemas
- `docs/CONTENT_STRATEGY.md` — 10-subject taxonomy (60 topics), CMS quality gates, duplicate detection, moderation & publishing standards
- `docs/MONETIZATION_STRATEGY.md` — Freemium non-lockout model, Phase 7B client entitlement readiness, and Phase 7C activation boundaries
- `docs/UI_UX_GUIDELINES.md` — CadrePrep M3 design tokens, typography, and UX patterns
- `docs/SECURITY_AND_PRIVACY.md` — Zero-trust Firestore rules, RBAC custom claims, AI privacy/safety, billing integrity, and Play Store compliance
- `docs/DEVELOPMENT_ROADMAP.md` — Phased delivery plan (Phases 0–8, showing Phases 1–7B complete)
- `docs/PROJECT_DECISIONS.md` — Decision log, assumptions, and open items
- `docs/FIREBASE_SETUP.md` — Firebase project, named Firestore DB, Google Sign-In, App Check, and Spark Hosting pack guide
- `docs/AI_TUTOR_SETUP.md` — Firebase AI Logic (`Firebase.ai`), App Check, model failover, PII redaction, and smoke-test guide
- `docs/ADMIN_CMS_SETUP.md` — Internal Admin Console (`/admin/`) & CLI custom-claim setup guide
- `docs/ADMIN_SECURITY_MODEL.md` — Admin RBAC roles, Firestore separation-of-duties rules, and Spark-compatible moderation design
- `docs/CONTENT_PUBLISHING_RUNBOOK.md` — Editorial approval -> `compile_pack.py` -> Spark Hosting release & rollback runbook
- `docs/BILLING_SETUP.md` — Phase 7B Play Billing & entitlement cache readiness + Phase 7C Play Console & server receipt verification steps
- `docs/ADMOB_SETUP.md` — Phase 7B AdPolicy & UMP consent readiness + Phase 7C AdMob activation checklist
- `docs/PHASE_1_IMPLEMENTATION_REPORT.md` — Phase 1 deliverables and verification summary
- `docs/PHASE_2_IMPLEMENTATION_REPORT.md` — Phase 2 deliverables, schema/seed summary, and verification results
- `docs/PHASE_3_IMPLEMENTATION_REPORT.md` — Phase 3 deliverables, Room v2 migration, and mock engine verification
- `docs/PHASE_4_IMPLEMENTATION_REPORT.md` — Phase 4 deliverables, Room v3 migration, analytics/revision/daily challenge verification
- `docs/PHASE_5_IMPLEMENTATION_REPORT.md` — Phase 5 audit, Room v4 migration, sync/content-pack/account verification
- `docs/PHASE_6_IMPLEMENTATION_REPORT.md` — Phase 6 deliverables, Room v5 migration, AI Tutor/Notes/Study Plan verification
- `docs/PHASE_7_IMPLEMENTATION_REPORT.md` — Phase 7A & 7B audit report, verification matrix, and manual Phase 7C action items
- `docs/PHASE_8_IMPLEMENTATION_REPORT.md` — Comprehensive 25-section Phase 8 release-readiness, security, content & Closed Beta report
- `docs/SECURITY_AUDIT_REPORT.md` — Threat model, P0–P2 audit ledger, and supply-chain vulnerability assessment
- `docs/PRIVACY_POLICY.md` & `docs/TERMS_OF_SERVICE.md` — Legal policy mirrors matching `/hosting/public/` static pages
- `docs/DATA_SAFETY_WORKSHEET.md` & `docs/ACCOUNT_DELETION_RUNBOOK.md` — Play Console Data Safety mapping & dual deletion runbook
- `docs/CONTENT_READINESS_REPORT.md` — Honest seed vs production MCQ/blueprint inventory (`0` verified currently)
- `docs/BETA_TEST_PLAN.md` & `docs/BETA_TESTER_GUIDE.md` — 4-week Closed Beta plan & tester instructions
- `docs/PLAY_CONSOLE_RELEASE_CHECKLIST.md` & `docs/RELEASE_RUNBOOK.md` — Play Store compliance checklist, signing & rollback guide

---

## Building & Testing Locally

Use `./gradlew` (or `gradle`):

```bash
# Android debug build, JVM unit + Robolectric Room/Compose tests, release Kotlin, R8, native libs & lint
./gradlew :app:testDebugUnitTest --console=plain
./gradlew :app:compileReleaseKotlin :app:lintDebug :app:mergeReleaseAssets :app:mergeReleaseNativeLibs --console=plain
./gradlew :app:minifyReleaseWithR8 --console=plain

# Internal Admin CMS (/admin/)
npm --prefix admin run typecheck
npm --prefix admin run lint
npm --prefix admin run test
npm --prefix admin run build

# Admin CLI custom-claim provisioning unit tests
node --test scripts/admin/test/admin-cli.test.mjs

# Python offline content pack compiler unit tests
python3 -m unittest discover -s tools/pack-compiler -p "test_*.py" -v

# Firestore Security Rules emulator suite
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

