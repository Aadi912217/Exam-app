# Phase 7A & 7B Implementation & Acceptance Report — CadrePrep

**Product:** CadrePrep — *"Prepare with purpose."*  
**Application ID / Namespace:** `com.azanahmed.cadreprep`  
**Scope Completed:** **Phase 7A** (Internal Admin CMS + CLI Custom Claims + Firestore RBAC + Pack Compiler) and **Phase 7B** (Android Monetization Readiness + Room v6 Entitlement Cache + Billing & Ad Policy Gates)  
**Current Project Boundary:** **STOPPED AFTER PHASE 7B** — Phase 7C (live Play Billing SKUs, server receipt verifier, AdMob/UMP activation) and Phase 8 (Release hardening & Closed Beta) await explicit stakeholder approval.

---

## 1. Honest Environment & Status Ledger

| Capability / Deliverable | Status | Notes |
|---|---|---|
| Admin CLI Custom Claims (`/scripts/admin/`) | `IMPLEMENTED` + `TESTED` | `grant-admin.mjs`, `revoke-admin.mjs`, `inspect-admin.mjs` verified (`4/4` Node tests); requires operator service account for live Firebase Auth execution |
| Internal Admin Web CMS (`/admin/`) | `IMPLEMENTED` + `TESTED` | React 19 + TypeScript + Vite SPA verified (`typecheck`, `eslint`, `7/7` Vitest, Vite production `build`); isolated from Android APK |
| Firestore Security Rules & Indexes | `IMPLEMENTED` + `TESTED` | Updated `firestore.rules`, `firebase-blueprint.json`, `firestore.indexes.json`; verified (`12/12` emulator tests); deploy manually to live project when ready |
| Offline Pack Compiler (`/tools/pack-compiler/`) | `IMPLEMENTED` + `TESTED` | Upgraded `compile_pack.py` verified (`3/3` Python `unittest`); enforces `PRODUCTION`, `VERIFIED+PUBLISHED`, overwrite protection, rollback history |
| Android Room v6 Schema (`user_entitlements_cache`) | `IMPLEMENTED` + `TESTED` | `CadrePrepDatabase` v6 (`39` entities, `MIGRATION_5_6`, `6.json`); verified via `CadrePrepMigration5To6Test` (`2`) + `CadrePrepMigration4To5Test` |
| Play Billing Client & Entitlement Validator | `IMPLEMENTED` + `TESTED` + `DISABLED BY DESIGN` | `billing-ktx:7.1.1`, `PlayBillingGateway(billingFeatureEnabled = false)`, `EntitlementValidator`, `RoomEntitlementRepository`, `MembershipScreen` (`88` Android tests passing) |
| Ad Policy & UMP Consent Readiness | `IMPLEMENTED` + `TESTED` + `DISABLED BY DESIGN` | `AdPolicy(DEFAULT_ADS_ENABLED = false)`, `DefaultAdConsentManager`; zero AdMob App ID, zero `play-services-ads` dependency, zero test/live ad units |
| Live Play Console SKUs, Server Receipt Verifier, AdMob/UMP Activation, Blaze Cloud Functions/Storage | `MANUAL ACTION REQUIRED` (Phase 7C) | Intentionally deferred pending stakeholder approval, Play Console setup, and beta PKR pricing research |

### Git Workspace Note (Honest Disclosure)
- The `/app/applet` execution container contains **no `.git` directory**. Consequently, no git commits or commit hashes were created or fabricated by this phase; all source, schema, rules, and test artifacts reside cleanly in the workspace tree.

---

## 2. Phase 7A Deliverables Summary

1. **CLI Custom-Claim Provisioning (`/scripts/admin/`):**
   - `common.mjs`, `grant-admin.mjs`, `revoke-admin.mjs`, `inspect-admin.mjs`, `package.json`, `test/admin-cli.test.mjs`.
   - Enforces the 4 RBAC roles (`SUPER_ADMIN`, `CONTENT_EDITOR`, `CONTENT_REVIEWER`, `REPORT_MODERATOR`), revokes stale refresh tokens on role change, and writes structured CLI audit entries to `adminAuditLogs`.
2. **Firestore Security Rules, Blueprint & Indexes (`/firestore.rules`, `/firebase-blueprint.json`, `/firestore.indexes.json`, `/firestore.test.js`):**
   - Enforces `request.auth.uid != existing().authorUid` independent peer verification on `editorialQuestions` and `editorialMockBlueprints`.
   - Blocks `isAiDraft == true` from transitioning to `VERIFIED` / `PUBLISHED` unless `aiReviewedByHuman == true`.
   - Requires `effectiveDateEpochMs`, `publishedAtEpochMs`, and `reviewDueAtEpochMs` on all Current Affairs questions.
   - Enforces append-only `editorialQuestionRevisions` and `adminAuditLogs` (`update, delete: if false`), moderator/reviewer `collectionGroup('questionReports')` read + `editorialReportTriage`, reviewer-gated `contentPacks` / `contentVersions`, and Phase 7B owner-read-only `/users/{userId}/entitlements` & `/subscriptions`.
3. **Internal Admin Web Console (`/admin/`):**
   - `src/domain/`: `types.ts`, `permissions.ts`, `lifecycle.ts`, `duplicateDetector.ts` (SHA-256 normalized stem + Jaccard similarity), `reportModeration.ts` (7-day >= 3 distinct reporter detection), `packCompiler.ts`, `catalogSeed.ts`.
   - `src/firebase/`: `client.ts`, `editorialRepository.ts`.
   - `src/pages/` & `src/components/`: `CatalogAndSyllabusSection.tsx`, `QuestionsSection.tsx`, `ModerationPacksAuditSection.tsx`, `ConfirmDialog.tsx`.
4. **Python Offline Content Pack Compiler (`/tools/pack-compiler/`):**
   - Updated `compile_pack.py`, `README.md`, and `test_compile_pack.py`: rejects non-`PRODUCTION`, non-`VERIFIED+PUBLISHED`, unreviewed AI drafts, missing Current Affairs temporal fields, broken foreign keys, duplicate stems, and inconsistent mock blueprint totals; protects published `.json.gz` artifacts from overwrite unless `--force` is specified; implements `--rollback-pack-id` + `--rollback-version`.

---

## 3. Phase 7B Deliverables Summary

1. **Room Schema Upgrade: v5 -> v6 (`CadrePrepDatabase`):**
   - `version = 6` (`39` entities total, `identityHash = 3f064b5adfaef0ea8be3e63a347b0441`, exported `6.json`).
   - Non-destructive `MIGRATION_5_6` creates `user_entitlements_cache` (`PK (owner_id, entitlement_id)`, indexes `idx_uec_owner` & `idx_uec_owner_status`) with `PRAGMA foreign_key_check == 0`.
   - Integrated `OwnerDataDao.deleteEntitlementsForOwner(ownerId)` into `purgeAllLocalDataForOwner(ownerId)` for clean account switching and deletion.
2. **Billing, Entitlements & Read-Only Sync (`core/billing/`, `core/sync/`, `core/model/`):**
   - Added `billing-ktx:7.1.1` in `gradle/libs.versions.toml` and `app/build.gradle.kts`.
   - `EntitlementValidator`: rejects unverified client claims, enforces `MAX_OFFLINE_GRACE_MS = 7 days` offline cap, and locks `isCoreStudyUnlocked`, `isAnalyticsUnlocked`, `isDailyChallengeUnlocked`, `isAiTutorUnlocked`, and `isHistoryPreserved` to `true` across all states.
   - `RoomEntitlementRepository` + `FirestoreDataSource.fetchUserEntitlements(uid)` read-only sync.
   - `PlayBillingGateway(billingFeatureEnabled = false)` preview catalog with zero hardcoded PKR prices and zero live purchase capability.
3. **Ad Readiness & Compliance (`core/ads/`):**
   - `AdPolicy.DEFAULT_ADS_ENABLED = false`; `AdPolicy.canShowAdAt(...)` permanently returns `false` on all `AdPlacement.isAssessmentScreen` routes (`PRACTICE_RUNNER`, `MOCK_RUNNER`, `DAILY_CHALLENGE_RUNNER`, `EXAM_RESULT_SCORING`, `MISTAKES_REVIEW`), for active Supporters (`isAdFree = true`), and whenever UMP consent is neither `OBTAINED` nor `NOT_REQUIRED`.
   - `DefaultAdConsentManager` safely stays in `ConsentUiState.DISABLED_PHASE_7B` without invoking advertising SDKs.
4. **Membership UI & Navigation (`feature/monetization/`, `feature/settings/`, `navigation/`):**
   - Added `MembershipRoute`, `MembershipScreen`, `MembershipViewModel`, `MembershipUiState`, and `settings_membership_row` inside `SettingsScreen`.

---

## 4. Exhaustive Verification Results

| Check / Command | Scope & Verified Outcome |
|---|---|
| `node --test scripts/admin/test/admin-cli.test.mjs` | **PASSED (`4 / 4`)** — CLI role/UID validation, audit payload, confirmation gating |
| `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js` | **PASSED (`12 / 12`)** — All Phase 5 user isolation rules + Phase 7A editorial/RBAC/report rules + Phase 7B entitlement write-denial rules |
| `python3 -m unittest discover -s tools/pack-compiler -p "test_*.py" -v` | **PASSED (`3 / 3`)** — Production pack compilation, rejection of unverified/AI/invalid packs, overwrite lock & rollback |
| `npm --prefix admin run typecheck` | **PASSED (`0` TypeScript errors)** |
| `npm --prefix admin run lint` | **PASSED (`0` ESLint errors)** |
| `npm --prefix admin run test` | **PASSED (`7 / 7` Vitest tests)** — Permissions, lifecycle, duplicate detector, 7-day >= 3 reporter triage, compiler JSON export |
| `npm --prefix admin run build` | **PASSED** — Vite production bundle emitted to `admin/dist/` |
| `./gradlew :app:testDebugUnitTest --console=plain` | **PASSED (`89` total run, `88` passed, `1` skipped [`FirebaseAiLiveSmokeTest`], `0` failed, `0` errors)** — Includes `CadrePrepMigration5To6Test` (`2`), updated `CadrePrepMigration4To5Test`, `BillingAndEntitlementTest` (`4`), `AdPolicyTest` (`4`), `CadrePrepPhase7RobolectricTest` (`1`), and all Phase 1–6 tests |
| `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:lintDebug :app:mergeReleaseAssets --console=plain` | **PASSED** — `0` Android Lint errors; `:app:mergeReleaseAssets` confirmed release assets contain strictly `seed/catalog_seed_v1.json` (zero `dev_questions_pack_v1.json`, zero `/admin/` files) |
| `compile_applet` | **PASSED** (Final verification after documentation updates) |
