# Security, Privacy & Google Play Compliance — CadrePrep

**Document Status:** Phase 8 Release-Readiness Security Baseline (Built on Phase 7A & 7B; Phase 7C Billing & Ads `DISABLED BY DESIGN`; See `SECURITY_AUDIT_REPORT.md`)  
**Compliance Baseline:** Google Play Developer Program Policies, User Data & Data Safety Policy, Firebase Zero-Trust RBAC & Keyless AI Architecture, Android 16 (`targetSdk = 36`) 16 KB Alignment

---

## 1. Mandatory Non-Affiliation & Truth-in-Listing Policy

Project Exam must **never** impersonate, imply endorsement by, or mislead users regarding any government body or testing authority.
- **Required Disclosures (Onboarding, Directory Header, About Screen, Play Store Description):**
  > *"Project Exam is an independent educational preparation platform. It is not affiliated with, endorsed by, or officially connected to FPSC, PPSC, NTS, ETEA, KPPSC, GBTS, or any government body of Pakistan. Official exam schedules, eligibility criteria, and syllabi should always be confirmed directly on the respective authority's official website."*
- **Branding & Icon Rules:** App icons, banners, and store screenshots must not incorporate official government crests, national emblems, or agency logos (FPSC/PPSC/NTS/ETEA seals).

---

## 2. Data Minimization & Prohibited Data Collection

To protect candidate privacy and minimize compliance exposure:
- **Explicitly Prohibited Data (NEVER Collect):**
  - Pakistani CNIC (Computerized National Identity Card) numbers or B-Form numbers.
  - Precise or coarse device GPS location (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`).
  - Phone contacts, SMS/call logs, calendar, microphone (unless an explicit future voice feature is separately scoped), or broad media storage (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`).
  - Academic transcripts, roll-number slips, or official recruitment application numbers.
- **Minimum Permitted User Data:**
  - **Guest Mode:** Zero personal identifiers collected; only local device preferences and local Room study history.
  - **Signed-In Mode (Optional Google Sign-In):** Firebase `uid`, display name, email (from Google Identity token), optional Google profile photo URL, target exam selections, study goals, and preparation/attempt telemetry.
  - **User Feedback:** Structured `questionReports` linked to `uid` (stripped of sensitive device PII).

---

## 3. Authentication, Authorization & Secrets Security

1. **Zero Client-Trusted Roles & Entitlements (Phases 7A & 7B Implemented):**
   - The client app must **never** write or assert `admin`, `adminRole`, or `SUPPORTER` entitlements directly in Firestore or local claims.
   - Internal Admin CMS access (`/admin/`) requires Firebase Auth Custom Claims (`request.auth.token.admin == true` and `request.auth.token.adminRole in ['SUPER_ADMIN', 'CONTENT_EDITOR', 'CONTENT_REVIEWER', 'REPORT_MODERATOR']`), provisioned solely via privileged Admin SDK CLI scripts (`/scripts/admin/grant-admin.mjs`, `revoke-admin.mjs`, `inspect-admin.mjs`) which revoke refresh tokens and log to `adminAuditLogs`.
   - Firestore rules strictly block self-approval (`request.auth.uid != existing().authorUid` for `VERIFIED`/`PUBLISHED`), block unreviewed AI drafts (`!isAiDraft || aiReviewedByHuman == true`), and lock `/users/{userId}/entitlements/{id}` and `/users/{userId}/subscriptions/{id}` to owner-read-only (`allow create, update, delete: if false;`), while `EntitlementValidator` discards any cached row lacking `GOOGLE_PLAY_SERVER_VERIFIED`.
2. **Secure Sign-In Implementation (Phase 5):**
   - Use Jetpack **Credential Manager** (`GetSignInWithGoogleOption`) using `R.string.default_web_client_id`.
   - Gate authenticated Firestore listeners cleanly behind non-blank `uid`, tear down listeners inside `withContext(NonCancellable)` on sign-out, and isolate UI state via `key(uid)`.
3. **Firebase App Check:**
   - Enforced early in `MainActivity.onCreate()` (`AppCheckInitializer.kt`): `DebugAppCheckProviderFactory` (supporting `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra persistence) in debug builds; `RecaptchaAppCheckProviderFactory` (if `R.string.recaptcha_site_key` is present) or `PlayIntegrityAppCheckProviderFactory` in release builds.
4. **No Embedded Secret Keys:**
   - Zero API keys, service-account JSONs, or OAuth client secrets hardcoded in Kotlin source or `strings.xml` beyond public Firebase client config (`google-services.json` / `firebase_applet_config.xml`).
   - Firebase AI Logic (`Firebase.ai`) uses App Check attestation—never embed `GEMINI_API_KEY` in the APK.
5. **AI Privacy, Output Reporting & Exam Safety Guardrails (Phases 6 & 8 Implemented):**
   - `AiConsentModal` requires explicit consent prior to any remote Gemini call; users can toggle AI off in Settings or purge saved local plans/notes anytime.
   - `AiPrivacySanitizer` redacts email addresses, CNIC patterns, and `+923XX`/`03XX` Pakistani mobile numbers from prompts and AI output report notes, excludes `uid`/name/email from study-plan telemetry, and blocks `RETIRED`/`ARCHIVED` (and release-blocked development samples) from remote AI requests.
   - `ai_saved_learning_artifacts` (Room v5) and `ai_output_reports` (Room v7) are local-only Room rows never exposing raw chat history or user PII, accessible across AI Tutor, Study Plan, and Study Material screens; `MockRunnerScreen` strictly blocks all AI interactions during active timed mocks.

---

## 4. Firestore Security Rules & Zero-Trust Boundaries

- **Named Database Enforcement:** Client connects strictly to `R.string.firestore_database_id`.
- **Per-User Isolation:** Every user-owned document under `/users/{userId}/...` requires:
  `request.auth != null && request.auth.uid == userId` (plus field-level type, string-length, enum, and `timestamp <= request.time` validation).
- **Public Pack Catalog & Editorial Isolation (Phase 7A):** `contentPacks` and `contentVersions` are publicly readable while writable only by `CONTENT_REVIEWER` / `SUPER_ADMIN` claims with HTTPS URL & SHA-256 validation (`delete: if false`). All `editorial*` collections, `editorialQuestionRevisions`, `editorialReportTriage`, and `adminAuditLogs` deny unauthenticated or non-admin users completely. `collectionGroup('questionReports')` is readable only by `REPORT_MODERATOR`, `CONTENT_REVIEWER`, and `SUPER_ADMIN` (containing no user email/displayName).
- **Automated Security Testing Gate:** Every change to `firestore.rules` must be accompanied by passing `@firebase/rules-unit-testing` JS tests (`node --test firestore.test.js`) against the local Firestore emulator (`13/13` passing in Phase 8).

---

## 5. Local Storage & Simulation Integrity Boundaries

1. **Local App Sandbox:** Room SQLite and DataStore files reside in Android's private `Context.filesDir` / `databases/` directory with `android:allowBackup="false"` and explicit XML exclusions (`backup_rules.xml`, `data_extraction_rules.xml`) preventing backup or transfer of databases, SharedPreferences, DataStore, and downloaded packs; R8 minification (`proguard-rules.pro`) hardens release binaries.
2. **Honest Assessment Disclaimer:** CadrePrep is a **self-assessment and preparation tool**. Client-side mock exam timers and local Room scores are engineered to resist accidental loss (process-death recovery), **not** to act as tamper-proof high-stakes proctoring against rooted devices or clock manipulation. Never market or sell mock exam scores as certified or tamper-proof credentials.

---

## 6. Google Play Store Compliance Checklist (Mandatory Before Release)

| Policy Area | Requirement & Implementation Plan | Target Phase |
|---|---|---|
| **Privacy Policy** | Static HTML (`hosting/public/privacy-policy/index.html`) + `docs/PRIVACY_POLICY.md` + in-app Settings Privacy dialog ready (`MANUAL ACTION REQUIRED` to deploy and populate entity/email). | Phase 8 (`IMPLEMENTED`) |
| **Data Safety Form** | Accurate worksheet completed in `docs/DATA_SAFETY_WORKSHEET.md` reflecting optional Sign-In/AI and disabled Billing/Ads. | Phase 8 (`IMPLEMENTED`) |
| **Account Deletion (Dual Path)** | 1. **In-App Deletion:** Account Settings -> "Delete Account & Data" -> re-authenticates recent Google session -> deletes Firestore `/users/{uid}` subcollections + Firebase Auth user + local signed-in data.<br>2. **External Web Deletion Link:** Publicly accessible static page (`hosting/public/account-deletion/index.html`) + `docs/ACCOUNT_DELETION_RUNBOOK.md`. | Phase 5 + Phase 8 (`IMPLEMENTED`) |
| **Permissions & APIs** | Strictly `INTERNET` and `ACCESS_NETWORK_STATE`; zero storage/location/camera/mic permissions. | Phase 8 (`VERIFIED`) |
| **System Integrity (No DCL)** | Downloadable `contentPacks` contain strictly passive gzipped JSON verified via SHA-256 and directory confinement—zero `.dex`, `.jar`, `.apk`, or `.so` DCL. | Phase 8 (`VERIFIED`) |
| **Play Metadata** | Title `CadrePrep` (`9 <= 30` chars), zero emojis/ALL CAPS/buzzwords; full checklist in `docs/PLAY_CONSOLE_RELEASE_CHECKLIST.md`. | Phase 8 (`VERIFIED`) |
| **AI Disclosures & Reporting** | Phase 6 AI Tutor disclaimers + Phase 8 accessible **Report AI output** across Tutor/Study Plan/Study Material (`ai_output_reports`, Room v7). | Phase 6 + Phase 8 (`TESTED`) |
| **Play Billing & Ads** | Client entitlement cache (`Room v6`), read-only Firestore rules, `AdPolicy` assessment-screen block, and `DefaultAdConsentManager` UMP hooks remain **`DISABLED BY DESIGN`** in Phase 8 Closed Beta until Phase 7C activation. | Phase 7B (`DISABLED BY DESIGN`) -> Phase 7C |

---

## 7. Retention & Deletion Policy (Baseline Proposal)
- **Active Account Data:** Retained as long as the user maintains an account.
- **Account Deletion Request:** Purges `/users/{userId}` document and subcollections (`bookmarks`, `practiceSessions`, `mockExamAttempts`, `userProgress`, `studyGoals`, `dailyChallengeAttempts`) and deletes the Firebase Auth record.
- **Anonymized `questionReports`:** Upon user deletion, either delete or irreversibly strip `userId` (`userId = "deleted_user"`) so editorial audit trails for corrected MCQs remain intact without retaining PII (must be disclosed accurately in Privacy Policy).
- **Billing Audit Records (Phase 7):** Retain minimal non-PII transaction/tax audit logs only as legally required, disclosed in the Data Safety deletion exceptions if applicable.

---

## 8. Phase 0 Decision Classification (Security & Privacy)

| Classification | Item |
|---|---|
| **Confirmed** | Non-affiliation disclosure across app & Play Store; strict prohibition on CNIC/GPS/broad-storage collection; zero client-trusted admin/premium flags; in-app + web account deletion routes; zero DCL (JSON-only packs); App Check enforcement. |
| **Assumptions** | Only `INTERNET`, `ACCESS_NETWORK_STATE`, and optional user-initiated `POST_NOTIFICATIONS` (study reminders) will be required in the manifest. |
| **Recommendations** | Anonymize `userId` on resolved `questionReports` upon account deletion rather than losing editorial fix history; configure `backup_rules.xml` cleanly; host Privacy Policy + Account Deletion Web Portal on a dedicated domain/Firebase Hosting prior to Closed Beta. |
| **Unresolved** | Choice of legal entity / publisher name for Play Console & Privacy Policy; whether Crashlytics/Firebase Analytics will be included in Phase 5/8 (requires Data Safety disclosure update). |
| **Risks** | Play Store rejection due to perceived government impersonation in app name, icon, or screenshots (mitigated by strict anti-impersonation design review and explicit disclaimers). |
