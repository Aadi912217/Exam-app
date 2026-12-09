# Phase 5 Implementation & Acceptance Audit Report — CadrePrep

**Product:** CadrePrep — *"Prepare with purpose."*  
**Application ID / Namespace:** `com.azanahmed.cadreprep`  
**Phase:** Phase 5 — Firebase Integration, Google Accounts, Content Packs & Offline Synchronisation  
**Audit & Report Status:** Verified & Accepted (All unit, Room v3->v4 migration, Robolectric UI, Release compilation, Lint, Pack Compiler, Release asset isolation, and 9/9 Firestore Security Rules emulator checks passed)

---

## 1. Executive Audit Summary

Phase 5 introduces optional Google accounts (`CredentialManager` + Firebase Authentication), owner-scoped multi-workspace isolation (`guest_local` vs `firebase:{uid}`), explicit Guest-to-Google workspace merge, interactive re-authenticated In-App Account Deletion, offline outbox synchronization via `WorkManager`, zero-trust `firestore.rules`, and verified `.json.gz` offline content pack downloads without breaking any Phase 1–4 offline guarantees.

During this Phase 5 acceptance audit, all existing source files, Room schemas, Firestore rules, pack compiler scripts, secrets configuration, and build/test outputs were inspected and executed directly.

### Workspace & Environment Disclosure
- The container workspace at `/app/applet` contains **no `.git` directory** (`git status` reports not a git repository). All source audits and test runs reflect the exact verified files present on disk.
- Live cloud network calls (interactive Google Sign-In UI on physical Play Services, real Firestore network writes/pulls, and live Firebase Hosting fetches) cannot run interactively inside a headless container without Play Services UI and were therefore verified via **Firebase Firestore Emulator (`firestore.test.js`)** and **faked repository/gateway abstractions (`FakeGoogleAuthGateway`, `FakeRemoteSyncGateway`, `FakePackDownloader`)** alongside **real Room v4 SQLite & Compose Robolectric execution**.

---

## 2. Database Upgrade: Room v3 -> v4 (`core/database`)

- **Schema Version:** `CadrePrepDatabase` upgraded from `version = 3` to `version = 4` (`37` entities, `exportSchema = true`).
- **Exported Schema:** Verified present at `app/schemas/com.azanahmed.cadreprep.core.database.CadrePrepDatabase/4.json`.
- **Non-Destructive Migration (`MIGRATION_3_4` in `core/database/migration/DatabaseMigrations.kt`):**
  - Adds 6 Phase 5 tables: `local_account_profiles`, `account_preferences`, `pending_sync_ops` (unique index on `(owner_id, entity_type, entity_id)`), `sync_state`, `content_packs`, `question_snapshots`.
  - Seeds default `'guest_local'` profile & `sync_state` row.
  - Extends `practice_sessions`, `mock_exam_attempts`, `question_reports`, and `installed_content_metadata` with `owner_id` (default `'guest_local'`) and sync metadata.
  - Rebuilds `bookmarks`, `question_attempt_events`, `user_progress`, `daily_challenges`, and `daily_challenge_questions` with owner-scoped composite keys/indices while preserving all Phase 1–4 rows.
- **Migration Verification:** `CadrePrepMigration3To4Test` constructs a genuine Room v3 SQLite database from `3.json`, inserts Phase 1–4 records, runs `MIGRATION_3_4`, verifies `PRAGMA foreign_key_check == 0`, confirms data survival under `guest_local`, verifies `firebase:{uid}` multi-owner isolation, and tests the unique outbox constraint.

---

## 3. Firebase, Security & Sync Verification Checklist

| Audit Item | Verified Implementation & Result |
|---|---|
| Named Firestore Database | `FirebaseEnvironment.kt` uses `FirebaseFirestore.getInstance(app, dbId)` with `R.string.firestore_database_id` (`ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb`). Zero parameterless `FirebaseFirestore.getInstance()` calls found. |
| Auth Policy Compliance | `GoogleAuthClient.kt` uses Android `CredentialManager` (`GetSignInWithGoogleOption`) + `FirebaseAuth.signInWithCredential`. Zero `signInAnonymously()`, zero email/password auth, zero hardcoded `.apps.googleusercontent.com` literals. |
| Keystore Fingerprint Match | `debug.keystore` SHA-1 (`a6f2f0861591863f9200b4c957e380b3bfa9ec5f`) matches `app/google-services.json`. |
| Firestore Rules & Validation | `firestore.rules` enforces `request.auth != null && request.auth.uid == uid`, immutable `createdAtEpochMs`, field/length bounds, and rejects `isDevelopmentContent`, non-`VERIFIED`, or non-`PUBLISHED` attempt events/sessions/mocks. Public `contentPacks` & `contentVersions` are read-only. |
| Production-Only Sync Gate | `RoomSyncOutboxWriter` & `SyncRepository` block guest writes, `isDevelopmentContent`, `isDevelopmentSimulation`, and non-`VERIFIED`/non-`PUBLISHED` records from uploading to Firestore. |
| Guest Merge & Account Deletion | `AccountMergeUseCase` offers explicit Merge vs Start Fresh vs Cancel consent dialog, deterministically rebuilds `UserProgress`, and keeps `guest_local` clean post-merge. `AccountDeletionUseCase` requires fresh Google re-authentication before deleting cloud data, auth user, and owner-scoped local Room tables. |
| Content Packs & Compiler | `PackDownloadManager` enforces `https://`, `25 MB` compressed / `50 MB` decompressed limits, and SHA-256 verification. `PackInstaller` validates production FKs/statuses, preserves `question_snapshots`, and `PackRemovalUseCase` removes active questions safely while retaining user progress snapshots. `tools/pack-compiler/compile_pack.py` compiles `.json.gz` packs & `catalog_manifest.json` while rejecting `DEVELOPMENT_SAMPLE`/unverified packs. |
| Spark Plan & Secret Hygiene | Uses Spark-compatible Firestore, Auth, App Check (`DebugAppCheckProviderFactory` / `PlayIntegrityAppCheckProviderFactory`), and static Hosting `/packs/`. Zero Cloud Storage, zero Cloud Functions, zero `.env` committed (`ls .env*` shows only `.env.example` with commented placeholder). |
| Release Asset Isolation | `:app:mergeReleaseAssets` output contains only `catalog_seed_v1.json`; `dev_questions_pack_v1.json` is excluded from release builds. |

---

## 4. Verification Command Evidence (Executed Directly)

1. **`./gradlew :app:testDebugUnitTest --console=plain`** — **PASSED**
   - `18` test suites, **`68` tests**, `0` failures, `0` errors, `0` skipped.
   - Includes `CadrePrepMigration3To4Test`, `CadrePrepPhase5RobolectricTest` (Guest-to-Google merge + dev isolation, Fresh sign-in + offline outbox sync + sign-out, Content Pack Wi-Fi gate + SHA-256 install + safe removal preserving snapshots, 2-step re-authenticated Account Deletion), `ContentPackCompiler` & `SyncConflictAndOutboxTest` tests, plus all Phase 1–4 tests.
2. **`./gradlew :app:compileDebugKotlin --console=plain`** — **PASSED**
3. **`./gradlew :app:compileReleaseKotlin --console=plain`** — **PASSED**
4. **`./gradlew :app:lintDebug --console=plain`** — **PASSED** (`0 errors, 58 warnings`)
5. **`firebase emulators:exec --only firestore "node --test firestore.test.js"`** — **PASSED** (`9 / 9` rules tests passing, `0` failed)
6. **`python3 -m py_compile tools/pack-compiler/compile_pack.py`** — **PASSED**
7. **`./gradlew :app:mergeReleaseAssets --console=plain`** — **PASSED** (`app/build/intermediates/assets/release/mergeReleaseAssets/seed/` contains only `catalog_seed_v1.json`)

---

## 5. Gate Verdict

**APPROVED TO PROCEED TO PHASE 6.**  
*(Note: For Phase 6 Firebase AI Logic, App Check initialization in `MainActivity.onCreate()` should be upgraded with early `configureAppCheck(this, intent)` debug-token persistence per Firebase AI Logic App Check guidance, and Firebase provisioning updated to include `"ai_logic"`.)*
