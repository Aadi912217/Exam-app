# Security Audit Report — CadrePrep (Phase 8A)

**Product:** CadrePrep — *"Prepare with purpose."*  
**Application ID / Namespace:** `com.azanahmed.cadreprep`  
**Audit Baseline:** Phase 7A + 7B (`Room v6` -> upgraded to `Room v7`), excluding deferred Phase 7C (Play Billing live SKUs, server receipt verifier, and AdMob SDK remain `DISABLED BY DESIGN`).  
**Verification Scope:** Android source (`app/src/main/`), Gradle/R8/Manifest config (`app/build.gradle.kts`, `AndroidManifest.xml`, `proguard-rules.pro`, `backup_rules.xml`, `data_extraction_rules.xml`), Firestore security rules (`firestore.rules` + `firestore.test.js`), Internal Admin CMS (`/admin/`), CLI tools (`/scripts/admin/`), Python Pack Compiler (`/tools/pack-compiler/`), and static hosting (`/hosting/public/`).

---

## 1. Threat Model Summary

| Trust Boundary | Entry Points | Primary Assets Protected | Controls Verified |
|---|---|---|---|
| **Android Client <-> Device Storage** | Local SQLite (`CadrePrepDatabase` v7), DataStore prefs, private `filesDir/content_packs` | User attempt history, bookmarks, local AI saved notes (`ai_saved_learning_artifacts`), AI output reports (`ai_output_reports`), pack archives | `android:allowBackup="false"`, XML backup/extraction exclusions (`database`, `sharedpref`, `datastore`, `content_packs`), `owner_id` row scoping |
| **Android Client <-> Firebase Auth & Named Firestore DB** | Credential Manager Google Sign-In, `FirestoreDataSource`, `SyncRepository` | Per-user Firestore `/users/{uid}/...`, read-only `/users/{uid}/entitlements` & `subscriptions`, public `contentPacks` | Non-anonymous Auth gate, named DB `R.string.firestore_database_id`, zero-trust `firestore.rules`, debug-only detailed logs |
| **Android Client <-> Pack Hosting (HTTPS)** | `OkHttpPackDownloader`, `PackDownloadWorker` | Room question bank & mock blueprints | Strict `https://` scheme check, `PACK_ID_REGEX` + canonical path confinement, 25 MB compressed / 50 MB decompressed bounds, streaming SHA-256 verification, zero `.dex`/`.jar`/`.so` DCL |
| **Android Client <-> Firebase AI Logic (Gemini)** | `AiTutorBottomSheet`, `AiStudyPlanScreen`, `AiStudyMaterialScreen` | Candidate privacy (zero email/CNIC/phone/UID prompts), active timed mock exam integrity | First-use `AiConsentModal`, `AiPrivacySanitizer` PII regex redaction, `MockRunnerScreen` AI exclusion, PKT daily quotas, `AppCheckInitializer` attestation |
| **Admin CMS / CLI <-> Editorial Firestore** | `/admin/` React SPA, `/scripts/admin/*.mjs` | Published catalog integrity, separation of duties, auditability | Auth custom claims (`SUPER_ADMIN`, `CONTENT_EDITOR`, `CONTENT_REVIEWER`, `REPORT_MODERATOR`), `authorUid != reviewerUid`, AI human-review lock, immutable logs |

---

## 2. Detailed Security Audit Ledger

| Finding ID | Component | Severity | Evidence | Remediation | Test | Status |
|---|---|---|---|---|---|---|
| **SEC-P8-01** | Android Backup & Device Transfer (`AndroidManifest.xml`, `backup_rules.xml`, `data_extraction_rules.xml`) | **P1** | Manifest previously enabled OS backup without explicit exclusion rules for Room DBs, DataStore preferences, or local pack archives. | Set `android:allowBackup="false"` in `app/src/main/AndroidManifest.xml`; added explicit `<exclude>` rules for `database`, `sharedpref`, `datastore`, and `content_packs` in `backup_rules.xml` and `data_extraction_rules.xml`. | `Phase8SecurityAndPrivacyTest` + release manifest inspection | `VERIFIED` |
| **SEC-P8-02** | Release Error Logging Hygiene (`core/firebase/FirestoreErrorHandler.kt`) | **P2** | `handleFirestoreError` formatted full JSON error payloads including exception message and Firestore path unconditionally across debug and release builds. | Restricted detailed JSON telemetry to `BuildConfig.DEBUG`; release builds emit scrubbed metadata (`op`, `code`, `signedIn`) without raw exception strings or full paths. | `Phase8SecurityAndPrivacyTest` + `:app:compileReleaseKotlin` | `VERIFIED` |
| **SEC-P8-03** | Pack Downloader Path & Resource Hardening (`feature/packs/data/PackDownloadManager.kt`) | **P1** | Compressed pack downloads and GZIP decompression must resist crafted IDs, path traversal filenames, oversized compressed/decompressed payloads, and tampered files. | Added `PACK_ID_REGEX` validation, `canonicalPath` confinement within `filesDir/content_packs`, `version >= 1`, `https://` enforcement, 64-char SHA-256 digest validation, 25 MB compressed / 50 MB uncompressed ceilings, and atomic `.tmp` swap. | `Phase8SecurityAndPrivacyTest` (`downloadPack rejects path traversal...`) | `VERIFIED` |
| **SEC-P8-04** | Release Code Shrinking & Metadata Obfuscation (`app/build.gradle.kts`, `app/proguard-rules.pro`) | **P2** | Release build type had `isMinifyEnabled = false` and lacked tuned keep rules for `kotlinx.serialization`, `WorkManager` workers, and Room entities. | Enabled `isMinifyEnabled = true` and `isShrinkResources = true` in `release`, added scoped `proguard-rules.pro` with `-renamesourcefileattribute SourceFile` while preserving crash line numbers. | `:app:minifyReleaseWithR8` (`81 MB` `mapping.txt` emitted cleanly) | `VERIFIED` |
| **SEC-P8-05** | Pakistani Mobile Number PII Redaction (`feature/ai/data/AiPrivacySanitizer.kt`) | **P1** | `phoneRegex` matched `(?:\+92\|03)\d{2}[-\s]?\d{7}\b`, which matched `0300-1234567` but missed `+92300-1234567` (dropped the `3` after `+92`). | Fixed `phoneRegex` to `(?:\+92[-\s]?3\d{2}\|03\d{2})[-\s]?\d{7}\b`; covers emails, CNIC (`XXXXX-XXXXXXX-X`), `+923XX-XXXXXXX`, and `03XX-XXXXXXX` across tutor prompts and `ai_output_reports`. | `Phase8SecurityAndPrivacyTest` (`AiPrivacySanitizer redacts emails CNICs and Pakistani mobile numbers...`) | `VERIFIED` |
| **SEC-P8-06** | Firestore Rules Negative Hardening (`firestore.rules`, `firestore.test.js`) | **P1** | Needed negative test proof against `adminAuditLogs` `actorRole` forgery, `REPORT_MODERATOR` unauthorized pack writes, non-HTTPS `contentPacks` URLs, out-of-range preference targets, and mutation of submitted `questionReports`. | Added dedicated emulator security regression test (`Test #13`) asserting `PERMISSION_DENIED` across all five attack vectors; `firestore.rules` blocked every forged write without modification. | `firebase emulators:exec --only firestore "node --test firestore.test.js"` (`13/13` passing) | `VERIFIED` |
| **SEC-P8-07** | AI Output Safety & Quality Reporting (`AiOutputReportEntity`, `AiOutputReportGateway`, Room v7) | **P2** | Users could inspect AI explanations, plans, and study material without an accessible safety/accuracy reporting flow; required strict local persistence, PII scrubbing, offline queuing, and zero raw chat leakage. | Added Room v7 (`MIGRATION_6_7`, `40` entities) `ai_output_reports`, gateway with clean online/offline/failure outcomes, `AiPrivacySanitizer` note redaction, and `AiReportOutputDialog` (`>= 48.dp` targets) on all 3 AI surfaces (`QUESTION_TUTOR`, `STUDY_PLAN`, `STUDY_MATERIAL`). | `CadrePrepMigration6To7Test`, `Phase8SecurityAndPrivacyTest`, `CadrePrepPhase8RobolectricTest` | `VERIFIED` |
| **SEC-P8-08** | Release Asset Isolation (`mergeReleaseAssets` / `app/src/debug/assets/`) | **P0** | Development sample MCQs (`120` `UNDER_REVIEW`/`UNPUBLISHED` questions) and `/admin/` source must never ship in release APKs. | Audited `:app:mergeReleaseAssets` output (`seed/catalog_seed_v1.json` only); verified zero debug MCQs and zero `/admin/` files in release bundle. | `./gradlew :app:mergeReleaseAssets` + asset tree inspection | `VERIFIED` |
| **SEC-P8-09** | Client Monetization & Entitlement Forgery Prevention (Phase 7B Baseline) | **P0** | Malicious clients must never self-grant `SUPPORTER` status or trigger unauthorized Billing/AdMob flows during Closed Beta. | Confirmed `PlayBillingGateway(billingFeatureEnabled = false)`, `AdPolicy.DEFAULT_ADS_ENABLED = false`, `EntitlementValidator` server-verification check, and `firestore.rules` read-only `/users/{uid}/entitlements` + `/subscriptions`. | `BillingAndEntitlementTest` (`4/4`), `AdPolicyTest` (`4/4`), `firestore.test.js` (`#12`) | `VERIFIED` + `DISABLED BY DESIGN` |

---

## 3. Supply-Chain & Dependency Audit

### 3.1 Root Node Workspace (`package.json` / `package-lock.json`)
- Executed `npm audit --omit=dev`: **`found 0 vulnerabilities`**.
- `@firebase/rules-unit-testing` is restricted solely to `devDependencies` for local emulator verification (`firestore.test.js`).

### 3.2 Internal Admin Console (`/admin/package.json` / `/admin/package-lock.json`)
- Audited cleanly via `npm --prefix admin audit` after `npm --prefix admin ci`.
- **Reported Advisories (`7` transitive entries across `@grpc/grpc-js <=1.13.5` under `firebase`, and `vitest`/`tinypool`/`@vitest/mocker` under `devDependencies`):**
  1. `@grpc/grpc-js <=1.13.5` (`4` high advisories via `@firebase/firestore`): Applies to the Node.js gRPC transport inside the Firebase SDK. `/admin/` builds strictly as a browser SPA (`admin/dist/`, Vite browser external stub `__vite-browser-external_node_zlib`) deployed only for claim-authenticated internal administrators—never packaged in the Android APK or run as an untrusted multi-tenant Node server. Resolving upstream requires a breaking major upgrade (`firebase@13.5.0`). Accepted with documented compensating control (internal staff claim gating, browser-only bundle) until scheduled maintenance outside Phase 8 release freeze.
  2. `vitest <=4.1.10` / `tinypool <=2.1.1` / `@vitest/mocker` (`1` moderate, `2` critical): Strictly CI/local test-runner `devDependencies` never shipped in `admin/dist/` or Android artifacts. Resolving requires breaking upgrade (`vitest@5.1.2`); tracked for post-beta tooling refresh.

### 3.3 Android Gradle Dependencies (`gradle/libs.versions.toml` + `app/build.gradle.kts`)
- Confirmed zero hardcoded API keys in Kotlin source, XML resources, or `gradle.properties`.
- `Firebase.ai` authenticates solely via Firebase project app config (`google-services.json`) + `AppCheckInitializer` (`PlayIntegrityAppCheckProviderFactory` / `RecaptchaAppCheckProviderFactory` in release builds; `DebugAppCheckProviderFactory` in debug builds).
- Confirmed zero advertising SDKs (`com.google.android.gms:play-services-ads` absent) and zero dynamic code loading (`DexClassLoader`, `PathClassLoader` external loads absent).

---

## 4. Residual Items Requiring Owner Action Before Production Rollout

| Item | Current State | Owner Action | Status |
|---|---|---|---|
| **Firebase Rules Deployment** | Tested locally against Firestore emulator (`13/13` passing). | Operator manually runs `firebase deploy --only firestore:rules,firestore:indexes` against live project. | `MANUAL ACTION REQUIRED` |
| **External Upload Keystore** | `:app:minifyReleaseWithR8` & `:app:lintVitalRelease` succeeded; `:app:packageRelease` halted on missing `/app/applet/my-upload-key.jks`. | Generate/supply `my-upload-key.jks` via CI secrets (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) before Play Console AAB upload. | `MANUAL ACTION REQUIRED` |
| **Legal Pages Deployment** | Static HTML pages built under `/hosting/public/`. | Populate `[OWNER INPUT REQUIRED]` entity/email/date fields and run `firebase deploy --only hosting`. | `MANUAL ACTION REQUIRED` |
