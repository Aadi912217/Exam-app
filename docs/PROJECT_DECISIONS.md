# Project Decisions Register & Consistency Baseline — CadrePrep

**Document Status:** Phase 8 Release-Readiness Active Decision Log (Built on Phase 7A & 7B with Room v7 `ai_output_reports`, R8 Release Hardening, Legal Web Pages & Closed Beta Preparation; Phase 7C Disabled by Design)

This document consolidates every architectural, product, commercial, content, and compliance decision across all specifications (`docs/*.md`), explicitly separating confirmed facts from assumptions, recommendations, unresolved choices, and risks.

---

## 1. Confirmed Product & Technical Decisions

| ID | Category | Decision | Reference Doc |
|---|---|---|---|
| **CD-01** | Product Positioning | Independent competitive exam prep platform for Pakistan; strictly NOT an LMS, institutional exam proctor, or official government portal. | `PRODUCT_REQUIREMENTS.md` |
| **CD-02** | Non-Affiliation | Mandatory non-affiliation disclosures regarding FPSC, PPSC, NTS, ETEA, KPPSC, GBTS, and Government of Pakistan across UI and Play Store. | `SECURITY_AND_PRIVACY.md` |
| **CD-03** | Exam Configurability | Every exam profile uses independent `ExamConfiguration` (duration, count, sections, positive/negative marks) backed by authoritative URLs and `lastVerifiedAt` dates. Zero global marking rules. | `PRODUCT_REQUIREMENTS.md` |
| **CD-04** | Initial Taxonomy | 10 core subjects (`pak_studies`, `eng_grammar`, `eng_vocab`, `gen_knowledge`, `islamic_studies`, `basic_math`, `comp_knowledge`, `everyday_science`, `analytical_reasoning`, `current_affairs`) with extensible normalized IDs. | `CONTENT_STRATEGY.md` |
| **CD-05** | Current Affairs Lifecycle | Current Affairs questions require `effectiveDateEpochMs`, `publishedAtEpochMs`, and `reviewDueAtEpochMs` to prevent stale facts remaining active. | `CONTENT_STRATEGY.md`, `DATABASE_DESIGN.md` |
| **CD-06** | Android Stack | Kotlin, Jetpack Compose, Material 3, MVVM + Repository, Coroutines/Flow, Navigation Compose (`@Serializable` routes), Room, DataStore, WorkManager. | `TECHNICAL_ARCHITECTURE.md` |
| **CD-07** | Offline-First Core | Room is the local single source of truth; Practice, Mock Exams, Analytics, and Mistakes Revision work 100% offline once packs are downloaded; process-death recovery persisted in Room. | `TECHNICAL_ARCHITECTURE.md` |
| **CD-08** | Named Firestore DB | Client Firestore connects strictly via `R.string.firestore_database_id` (never parameterless `Firebase.firestore`), paired with zero-trust `firestore.rules` and emulator JS tests. | `DATABASE_DESIGN.md`, `SECURITY_AND_PRIVACY.md` |
| **CD-09** | Content IP & Quality | Zero scraping of commercial question banks; ~800 MCQs is a quality-gated Closed Beta target; AI-generated drafts never self-publish without human SME approval. | `CONTENT_STRATEGY.md` |
| **CD-10** | Monetization Guardrails | No monetization in Phase 0–6; Freemium (Play Billing Monthly/Quarterly/Exam Packs + AdMob Free Tier) deferred to Phase 7; **zero ads during active Practice/Mock/Challenge runners**; no arbitrary PKR prices in Phase 0. | `MONETIZATION_STRATEGY.md` |
| **CD-11** | Privacy & Play Compliance | Never collect CNIC, GPS location, or broad storage permissions (`READ_EXTERNAL_STORAGE`/`READ_MEDIA_*`); JSON-only packs (no DCL); mandatory In-App + Web Account Deletion routes. | `SECURITY_AND_PRIVACY.md` |
| **CD-12** | AI Non-Dependency | Future Firebase AI Logic (`Firebase.ai` + App Check, no embedded `GEMINI_API_KEY`) in Phase 6 is strictly optional and never required for practice, mock scoring, or offline use. | `PRODUCT_REQUIREMENTS.md`, `TECHNICAL_ARCHITECTURE.md` |
| **CD-13** | Locked Brand Identity | Official commercial brand locked to **CadrePrep** (*"Prepare with purpose."*); root Gradle project name `CadrePrep`; repository name remains `Exam-app`. | `UI_UX_GUIDELINES.md`, `PHASE_1_IMPLEMENTATION_REPORT.md` |
| **CD-14** | Approved Development Identity | Android `applicationId` and `namespace` set to **`com.azanahmed.cadreprep`** as the approved development identity (migrated cleanly from `com.example`). Final Google Play package registration availability and IPO trademark clearance must still be verified prior to public publishing. | `PHASE_1_IMPLEMENTATION_REPORT.md`, `app/build.gradle.kts` |
| **CD-15** | GB Directory Classification | Gilgit-Baltistan is modeled explicitly in the Phase 1 Examination Directory as a **Regional Recruitment Category** (`gb_recruitment`), linking official GB/Federal portals rather than fabricating a standalone "GBPSC" statutory body or unverified test rules. | `DirectorySeedData.kt`, `PHASE_1_IMPLEMENTATION_REPORT.md` |
| **CD-16** | Zero Fake Metrics & Unverified Pattern Policy | Phase 1 Home Dashboard displays real `0`-of-target / `"Not Started"` states only, and all Examination Directory profiles keep `patternVerificationStatus = UNVERIFIED_PHASE_1` with an explicit notice until official patterns are verified in Phase 2–3. | `HomeScreen.kt`, `DirectorySeedData.kt` |
| **CD-17** | Debug vs Release Question Isolation | Bundled development sample MCQs (`dev_questions_pack_v1.json`, 120 MCQs) reside strictly under `app/src/debug/assets/seed/` with `UNDER_REVIEW` + `UNPUBLISHED` status and a prominent UI sample banner. Release builds exclude the debug asset directory and enforce `verification_status = 'VERIFIED' AND publication_status = 'PUBLISHED'` at both `SeedImporter` and `RoomQuestionRepository` layers. | `SeedImporter.kt`, `QuestionRepository.kt`, `PHASE_2_IMPLEMENTATION_REPORT.md` |
| **CD-18** | Room Schema v1 & Atomic Seed Import | `CadrePrepDatabase` v1 implements 20 normalized Room tables with `exportSchema = true` (`1.json`), SHA-256 checksum tracking (`seed_metadata`, `installed_content_metadata`), unique `normalized_stem_hash`, and non-destructive user progress preservation on catalog/pack upserts. | `CadrePrepDatabase.kt`, `DatabaseMigrations.kt`, `PHASE_2_IMPLEMENTATION_REPORT.md` |
| **CD-19** | Phase 2 Practice vs Mock Boundary | All Phase 2 practice modes (`SUBJECT`, `TOPIC`, `RANDOM`, `DIFFICULTY`, `EXAM`, plus bookmarked drills) apply **zero negative marking** and elapsed study timing only. Exam-Specific Prep explicitly discloses that official exam timing, sections, and negative-marking mock blueprints belong to Phase 3. | `PracticeSetupScreen.kt`, `PracticeRunnerScreen.kt`, `PHASE_2_IMPLEMENTATION_REPORT.md` |
| **CD-20** | Room Schema v2 & Exact Mock Scoring | `CadrePrepDatabase` v2 (`MIGRATION_1_2`, `2.json`) adds 7 mock tables with immutable attempt snapshots, tamper/reboot-resistant countdown recovery (`ClockRecoveryPolicy`), and exact `BigDecimal` scoring (`ScoreMockAttemptUseCase`). Unverified official patterns are disclosed honestly rather than invented. | `DatabaseMigrations.kt`, `ScoreMockAttemptUseCase.kt`, `PHASE_3_IMPLEMENTATION_REPORT.md` |
| **CD-21** | Room Schema v3 & Event-Sourced Progress | `CadrePrepDatabase` v3 (`MIGRATION_2_3`, `3.json`) stores immutable `question_attempt_events` (`${sourceType}:${sourceId}:${questionId}`) reduced deterministically by `UserProgressReducer` into `user_progress`. `IN_PROGRESS` mocks emit zero events; submitted mocks emit answered items only without altering mock `BigDecimal` scoring. | `UserProgressReducer.kt`, `QuestionProgressRepository.kt`, `PHASE_4_IMPLEMENTATION_REPORT.md` |
| **CD-22** | Mistake Mastery Threshold | Mistakes captured from any source require **2 consecutive correct answers inside `MISTAKES_REVISION`** to clear `needsRevision` and set `masteredAtEpochMs`. Correct answers in normal Practice, Mock, or Daily Challenge do not clear `needsRevision`; any wrong answer resets streak to `0`. Bookmarks remain strictly independent. | `UserProgressReducer.kt`, `MistakesHubViewModel.kt`, `PHASE_4_IMPLEMENTATION_REPORT.md` |
| **CD-23** | PKT Timezone Compatibility (`minSdk = 24`) | Daily Challenge date keys (`YYYY-MM-DD`) and consecutive streaks use `java.util.TimeZone.getTimeZone("Asia/Karachi")` via `KarachiTime` (avoiding `java.time.*` API 26 calls) to guarantee `minSdk = 24` compatibility without core library desugaring issues. | `KarachiTime.kt`, `RoomDailyChallengeRepository.kt`, `PHASE_4_IMPLEMENTATION_REPORT.md` |
| **CD-24** | Single-Source Study Time Accounting | Because Daily Challenges execute via `practice_sessions` (`challenge_date_key != null`), `RoomAnalyticsRepository` computes total study time from `practice_sessions.accumulated_time_ms` + submitted `mock_exam_attempts.time_used_seconds`, preventing double-counting of Daily Challenge durations. | `RoomAnalyticsRepository.kt`, `AnalyticsAndWeakTopicsTest.kt` |
| **CD-25** | Native Compose `Canvas` Analytics Charts | Daily attempt volume and accuracy trend charts (`AnalyticsCharts.kt`) are rendered directly with Jetpack Compose `Canvas` and Material 3 theme tokens rather than adding an external charting dependency, keeping APK footprint small and theme parity exact. | `AnalyticsCharts.kt`, `TECHNICAL_ARCHITECTURE.md` |
| **CD-26** | Multi-Owner Room v4, Sync Outbox & Spark Packs | `CadrePrepDatabase` v4 (`MIGRATION_3_4`, `4.json`) scopes user tables by `owner_id` (`guest_local` vs `firebase:{uid}`), queues idempotent Firestore sync via `pending_sync_ops`, verifies HTTPS `.json.gz` Content Packs via SHA-256 on Spark Firebase Hosting `/packs/`, and uses Credential Manager Google Sign-In exclusively (`signInAnonymously()` prohibited). | `DatabaseMigrations.kt`, `GoogleAuthClient.kt`, `PHASE_5_IMPLEMENTATION_REPORT.md` |
| **CD-27** | Keyless `Firebase.ai` & Primary/Fallback Routing | Phase 6 uses `Firebase.ai(app, GenerativeBackend.googleAI())` + early `configureAppCheck` (`MainActivity.onCreate`) with zero embedded API key. Primary `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25s`) fails over to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `35s`) strictly on timeouts or transient `502`/`503`/`504`/overload — never on `CancellationException`, HTTP `400`, `401`/`403` App Check, or `429`/quota errors. | `FirebaseAiTutorGateway.kt`, `AiModelRouterPolicy.kt`, `AI_TUTOR_SETUP.md` |
| **CD-28** | Exam-Free AI, PII Sanitization & Local-Only Room v5 | Active `MockRunnerScreen` strictly forbids AI features; `AiConsentModal` gates first remote AI use; `AiPrivacySanitizer` redacts email/CNIC/phone and blocks retired/archived questions; saved AI plans/notes (`ai_saved_learning_artifacts`, Room v5 `MIGRATION_4_5`) remain local-only without overwriting `dailyQuestionTarget` and purge cleanly on Settings clear or account deletion. | `MockRunnerScreen.kt`, `AiPrivacySanitizer.kt`, `PHASE_6_IMPLEMENTATION_REPORT.md` |
| **CD-29** | Internal React/Vite Admin CMS + CLI Custom Claims | Phase 7A ships `/admin/` (React 19, Vite 6, TypeScript, Firebase JS SDK) separately from the Android APK (`mergeReleaseAssets` verified clean) alongside `/scripts/admin/` Node Admin SDK scripts provisioning 4 RBAC custom claims (`SUPER_ADMIN`, `CONTENT_EDITOR`, `CONTENT_REVIEWER`, `REPORT_MODERATOR`), token revocation, and `adminAuditLogs`. | `ADMIN_CMS_SETUP.md`, `ADMIN_SECURITY_MODEL.md`, `PHASE_7_IMPLEMENTATION_REPORT.md` |
| **CD-30** | Peer-Review Separation & Spark Moderation | `firestore.rules` enforces `authorUid != reviewerUid` before questions or blueprints reach `VERIFIED`/`PUBLISHED`, mandates `aiReviewedByHuman == true` on AI drafts, requires Current Affairs temporal dates, and supports Spark-compatible client-admin 7-day >= 3 distinct-reporter triage (`editorialReportTriage`) without Blaze Cloud Functions. | `firestore.rules`, `ADMIN_SECURITY_MODEL.md`, `CONTENT_STRATEGY.md` |
| **CD-31** | Deterministic Compiler Overwrite & Rollback Guards | `tools/pack-compiler/compile_pack.py` accepts only `PRODUCTION` + `VERIFIED` + `PUBLISHED` items, validates foreign keys and mock totals, refuses silent overwrites of existing `.json.gz` versions unless `--force` is passed, and supports instant rollback in `catalog_manifest.json`. | `CONTENT_PUBLISHING_RUNBOOK.md`, `tools/pack-compiler/compile_pack.py` |
| **CD-32** | Room v6 Read-Only Entitlement Cache & Non-Lockout | `CadrePrepDatabase` v6 (`MIGRATION_5_6`, `6.json`, `39` tables) adds `user_entitlements_cache`. `EntitlementValidator` accepts only `GOOGLE_PLAY_SERVER_VERIFIED` records, caps offline grace at 7 days, ignores client-originated claims, and guarantees core study, analytics, Daily Challenge, AI Tutor, and past history stay permanently unlocked. | `EntitlementValidator.kt`, `DATABASE_DESIGN.md`, `BILLING_SETUP.md` |
| **CD-33** | Phase 7B Billing & Ads Disabled by Design | `PlayBillingGateway(billingFeatureEnabled = false)` and `AdPolicy.DEFAULT_ADS_ENABLED = false` keep live purchases, PKR pricing guesses, AdMob SDK dependencies (`play-services-ads`), and test/live ad units inactive until Phase 7C stakeholder sign-off, while unconditionally blocking `AdPlacement.isAssessmentScreen` routes in code and tests. | `PlayBillingGateway.kt`, `AdPolicy.kt`, `ADMOB_SETUP.md`, `MONETIZATION_STRATEGY.md` |
| **CD-34** | Phase 8 Security & Backup Hardening | Disables `android:allowBackup="false"`, excludes Room/DataStore/ContentPacks in XML rules, restricts detailed Firestore JSON logs to `BuildConfig.DEBUG`, hardens pack downloader path confinement and decompressed payload limits (`50 MB`), enables release R8 minification (`proguard-rules.pro`), and verifies `16 KB` ELF `.so` alignment (`0x4000`). | `SECURITY_AUDIT_REPORT.md`, `app/build.gradle.kts`, `PackDownloadManager.kt` |
| **CD-35** | Room Schema v7 & PII-Safe AI Output Reporting | `CadrePrepDatabase` v7 (`MIGRATION_6_7`, `7.json`, `40` entities) adds local `ai_output_reports`, wired cleanly across `AiTutorBottomSheet`, `AiStudyPlanScreen`, and `AiStudyMaterialScreen` with `AiPrivacySanitizer` (`+923XX` + `03XX` phone/CNIC/email scrubbing), zero raw chat attachment, and offline honesty. | `AiOutputReportGateway.kt`, `AiReportOutputDialog.kt`, `PHASE_8_IMPLEMENTATION_REPORT.md` |
| **CD-36** | Static Legal Bundle & Honest Content Gate | Publishes standalone `/hosting/public/` Privacy Policy, Terms of Service, and Account Deletion HTML pages + Settings Legal dialogs with `[OWNER INPUT REQUIRED]` placeholders, while honestly recording `0` verified production MCQs/blueprints/packs (`CONTENT_READINESS_REPORT.md`) prior to SME curation and Closed Beta. | `PRIVACY_POLICY.md`, `DATA_SAFETY_WORKSHEET.md`, `CONTENT_READINESS_REPORT.md` |

---

## 2. Explicit Assumptions (To Validate During Execution)

| ID | Assumption | Validation Trigger |
|---|---|---|
| **AS-01** | Target candidates predominantly use mid-range Android devices (`minSdk = 24+`) with intermittent mobile data, making `< 200 KB` compressed starter/pack downloads high-impact. | Closed Beta telemetry (Phase 8) |
| **AS-02** | Initial V1 examination content and UI can launch in English (LTR), with Urdu-script localization/bilingual MCQs deferred to V2. | Stakeholder sign-off before Phase 1 / Beta feedback |
| **AS-03** | Manual constructor DI (`AppContainer`) remains maintainable through Phase 5 without adding Hilt compile-time overhead. | Re-evaluate at Phase 5 kickoff |
| **AS-04** | Google Play Billing local PKR carrier/wallet/card rails are viable for Pakistani candidates once paired with single-purchase Exam Packs alongside subscriptions. | Market & Play Console check before Phase 7 |
| **AS-05** | Only `INTERNET`, `ACCESS_NETWORK_STATE`, and optional `POST_NOTIFICATIONS` (for study reminders) are needed in `AndroidManifest.xml`. | Phase 1 & Phase 5 manifest audits |

---

## 3. Architectural & Product Recommendations

| ID | Recommendation | Trade-Off & Rationale |
|---|---|---|
| **REC-01** | **Local-First Guest Mode + Optional Credential Manager Google Sign-In + Deterministic Local-to-Cloud Merge** (instead of `signInAnonymously()`). | Satisfies zero-friction trial without forced signup while respecting the AI Studio Firebase backend constraint (where Anonymous Auth is unprovisioned/prohibited) and avoiding orphaned anonymous UIDs. |
| **REC-02** | **Hybrid Pre-Bundled Seed + Versioned `.json.gz` Content Packs + Firestore Manifest** (instead of fetching 800–10,000 raw question documents from Firestore). | Eliminates linear Firestore read-quota exhaustion, cuts mobile data usage ~4–5x via gzip, guarantees atomic Room SQLite transactions via SHA-256 verification, and enables clean pack versioning. |
| **REC-03** | **Server-Write-Only `subscriptions` & Admin Custom Claims** | Prevents client-side tampering of premium status or catalog content; Play Billing receipts validated strictly on backend via Google Play Developer API. |
| **REC-04** | **Shortlist Top 3 Brand Names (`MeritPath`, `Qabil`, `CadrePrep`)** from the 10 proposed candidates. | Balances merit-focused credibility (`MeritPath`), cultural resonance (`Qabil`), and recruitment specificity (`CadrePrep`); all `<= 12` chars (well under Play's 30-char limit). |
| **REC-05** | **Gate Paid Purchases Behind Google Sign-In** | Prevents users from losing paid Exam Packs/Subscriptions on device loss or uninstall when operating in Guest Mode. |

---

## 4. Unresolved Decisions Requiring Human / Stakeholder Approval

| ID | Decision Required | Options | Impacted Phase |
|---|---|---|---|
| **UD-01** | **Public Publishing Checks for Brand & Package ID** | **CadrePrep** (*"Prepare with purpose."*) and `com.azanahmed.cadreprep` are locked as the development identity (CD-13, CD-14). Verify IPO Pakistan trademark, domain availability, and Google Play Console package availability before public release. | Phase 8 (Pre-Release) |
| **UD-02** | **Content Pack Hosting Backend & Blaze Billing Approval** | **Option A:** Firebase Storage (requires upgrading project to **Blaze** pay-as-you-go + manual Firebase Console bucket setup; supports native Storage rules/signed URLs for Premium packs).<br>**Option B:** Firebase Hosting / external static HTTPS CDN for free packs initially, deferring Blaze/signed URLs until Phase 7. | Phase 5 |
| **UD-03** | **Guest Mode Auth Implementation** | **Option A (Adopted in Phase 1 + Recommended for Phase 5):** Pure Local-First Guest Mode (DataStore + Room) + Credential Manager Google Sign-In merge.<br>**Option B:** Manually enable Firebase Anonymous Auth in Firebase Console + `linkWithCredential` (requires manual console step; unsupported in automated AI Studio backend provisioning). | Phase 5 |
| **UD-04** | **Verified Exam Configurations & Production SME MCQs** | Verify exact official durations, question counts, section breakdowns, and negative-marking rules from official FPSC/PPSC/NTS/ETEA/KPPSC/GB circulars before Phase 3 Mock Engine rollout, and review/author SME-verified `VERIFIED + PUBLISHED` production MCQs (replacing the Phase 2 debug-only sample pack). | Phase 3 / Content Ops |
| **UD-05** | **Urdu Support Timing** | Confirm English-only V1 vs Urdu-script UI/MCQs in V1. | Phase 2 |
| **UD-06** | **Phase 6 AI Tier Access & Phase 7 PKR Pricing** | Decide whether Free users receive a tiny weekly AI Tutor preview or AI is Premium-only; approve beta willingness-to-pay research before setting Monthly/Quarterly/Pack PKR prices. | Phase 6–7 |
| **UD-07** | **Admin CMS Hosting Stack *(Resolved in Phase 7A)*** | **Resolved (CD-29):** Lightweight standalone React 19 + TypeScript + Vite SPA in `/admin/` + Node Admin SDK CLI (`/scripts/admin/`) + Python compiler (`tools/pack-compiler/compile_pack.py`). | Phase 7A *(Resolved)* |

---

## 5. Risks Requiring Active Validation

| ID | Risk | Severity | Likelihood | Mitigation & Validation Plan |
|---|---|---|---|---|
| **RK-01** | **Firebase Storage / Blaze Billing Surprise Costs** | High | Medium | Cloud Storage is no longer on Spark; verify Blaze free-tier region (`us-central1`/`us-west1`/`us-east1`), configure strict Google Cloud Billing budget alerts/caps, and use gzipped packs + CDN caching. |
| **RK-02** | **Firestore Enterprise Edition Quota/Pricing Nuances** | Medium | Medium | Verify Enterprise edition read/write/egress quotas before Phase 5 rollout; keep `questions` in compressed packs and batch sync writes. |
| **RK-03** | **Content Accuracy & Editorial Bottleneck (~800 MCQs)** | High | High | Start SME authoring/licensing in parallel with Phase 1–4 engineering; enforce 6-point editorial gate, normalized duplicate hash, and `>= 3` error-report auto-quarantine. |
| **RK-04** | **Official Exam Pattern Changes Without Notice** | Medium | High | Never hardcode patterns in Kotlin; store `ExamConfiguration` in versioned JSON packs with prominent `officialSourceUrl` + `lastVerifiedAt` dates. |
| **RK-05** | **Sync Conflicts / Data Loss Across Devices or Process Death** | High | Medium | Persist active mock/practice answers & timer on every interaction in Room; use client UUIDs + deterministic merge rules + `pending_sync_ops` idempotent WorkManager outbox. |
| **RK-06** | **Google Play Rejection (Government Impersonation or Deletion Policy)** | High | Medium | Explicit non-affiliation notices, custom non-governmental icon/branding, zero CNIC/GPS/storage permissions, both In-App and Web Account Deletion before Phase 8 submission. |
| **RK-07** | **AI Hallucination / Token Cost Overrun (Phase 6)** | Medium | Medium | Strict Gemini `ThinkingLevel.LOW` / `gemini-3.5-flash-lite` failover, per-user daily quotas, clear AI accuracy disclaimer, zero auto-publishing of AI drafts. |

---

## 6. Cross-Document Consistency Verification

| Topic | Verified Consistent Across |
|---|---|
| **No Official Affiliation** | `PRODUCT_REQUIREMENTS.md`, `UI_UX_GUIDELINES.md`, `SECURITY_AND_PRIVACY.md` |
| **10 Initial Subjects + Current Affairs Expiry** | `PRODUCT_REQUIREMENTS.md`, `DATABASE_DESIGN.md`, `CONTENT_STRATEGY.md` |
| **18 Core Entities & Ownership** | `TECHNICAL_ARCHITECTURE.md`, `DATABASE_DESIGN.md`, `SECURITY_AND_PRIVACY.md` |
| **Hybrid `.json.gz` Packs vs Raw Firestore Reads** | `TECHNICAL_ARCHITECTURE.md`, `DATABASE_DESIGN.md`, `CONTENT_STRATEGY.md`, `DEVELOPMENT_ROADMAP.md` |
| **Guest Mode + Credential Manager Google Sign-In** | `PRODUCT_REQUIREMENTS.md`, `TECHNICAL_ARCHITECTURE.md`, `SECURITY_AND_PRIVACY.md`, `DEVELOPMENT_ROADMAP.md` |
| **No Ads in Exams / No Phase 0–6 Monetization** | `PRODUCT_REQUIREMENTS.md`, `MONETIZATION_STRATEGY.md`, `UI_UX_GUIDELINES.md`, `DEVELOPMENT_ROADMAP.md` |
| **Phases 0–8 Sequencing & Exclusions** | `DEVELOPMENT_ROADMAP.md` aligned 1:1 with all feature/security/monetization docs |
