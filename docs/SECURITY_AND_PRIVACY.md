# Security, Privacy & Google Play Compliance — CadrePrep

**Document Status:** Phase 6 Implemented Security Baseline (Pre-Phase 8 Store Audit)  
**Compliance Baseline:** Google Play Developer Program Policies, User Data & Data Safety Policy, Firebase Zero-Trust & Keyless AI Architecture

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

1. **Zero Client-Trusted Roles:**
   - The client app must **never** write or assert an `isAdmin`, `role`, or `isPremium` claim directly to Firestore.
   - Editorial/Admin operations require Firebase Auth Custom Claims (`request.auth.token.admin == true`) provisioned solely via privileged server-side Admin SDK scripts.
   - `subscriptions` entitlements are read-only for clients (`allow write: if false;`) and written exclusively by server-side Google Play Developer API receipt verification.
2. **Secure Sign-In Implementation (Phase 5):**
   - Use Jetpack **Credential Manager** (`GetSignInWithGoogleOption`) using `R.string.default_web_client_id`.
   - Gate authenticated Firestore listeners cleanly behind non-blank `uid`, tear down listeners inside `withContext(NonCancellable)` on sign-out, and isolate UI state via `key(uid)`.
3. **Firebase App Check:**
   - Enforced early in `MainActivity.onCreate()` (`AppCheckInitializer.kt`): `DebugAppCheckProviderFactory` (supporting `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra persistence) in debug builds; `RecaptchaAppCheckProviderFactory` (if `R.string.recaptcha_site_key` is present) or `PlayIntegrityAppCheckProviderFactory` in release builds.
4. **No Embedded Secret Keys:**
   - Zero API keys, service-account JSONs, or OAuth client secrets hardcoded in Kotlin source or `strings.xml` beyond public Firebase client config (`google-services.json` / `firebase_applet_config.xml`).
   - Firebase AI Logic (`Firebase.ai`) uses App Check attestation—never embed `GEMINI_API_KEY` in the APK.
5. **AI Privacy & Exam Safety Guardrails (Phase 6 Implemented):**
   - `AiConsentModal` requires explicit consent prior to any remote Gemini call; users can toggle AI off in Settings or purge saved local plans/notes anytime.
   - `AiPrivacySanitizer` redacts email addresses, CNIC patterns, and `+92`/`03` phone numbers from prompts, excludes `uid`/name/email from study-plan telemetry, and blocks `RETIRED`/`ARCHIVED` (and release-blocked development samples) from remote AI requests.
   - `ai_saved_learning_artifacts` are local-only Room rows never synced to Firestore, and `MockRunnerScreen` strictly blocks all AI interactions during active timed mocks.

---

## 4. Firestore Security Rules & Zero-Trust Boundaries

- **Named Database Enforcement:** Client connects strictly to `R.string.firestore_database_id`.
- **Per-User Isolation:** Every user-owned document under `/users/{userId}/...` requires:
  `request.auth != null && request.auth.uid == userId` (plus field-level type, string-length, enum, and `timestamp <= request.time` validation).
- **Public Catalog Protection:** `exams`, `examConfigurations`, `syllabi`, `subjects`, `topics`, `mockExams`, `contentPacks`, `contentVersions`, `dailyChallenges`:
  - `allow read: if resource.data.publicationStatus == "PUBLISHED";` (or authenticated/App Check verified).
  - `allow write: if request.auth != null && request.auth.token.admin == true;`
- **Automated Security Testing Gate:** Every change to `firestore.rules` must be accompanied by passing `@firebase/rules-unit-testing` JS tests (`node --test firestore.test.js`) against the local Firestore emulator before deployment.

---

## 5. Local Storage & Simulation Integrity Boundaries

1. **Local App Sandbox:** Room SQLite and DataStore files reside in Android's private `Context.filesDir` / `databases/` directory (`android:allowBackup` audited via `backup_rules.xml` & `data_extraction_rules.xml` so sensitive auth caches are excluded).
2. **Honest Assessment Disclaimer:** Project Exam is a **self-assessment and preparation tool**. Client-side mock exam timers and local Room scores are engineered to resist accidental loss (process-death recovery), **not** to act as tamper-proof high-stakes proctoring against rooted devices or clock manipulation. Never market or sell mock exam scores as certified or tamper-proof credentials.

---

## 6. Google Play Store Compliance Checklist (Mandatory Before Release)

| Policy Area | Requirement & Implementation Plan | Target Phase |
|---|---|---|
| **Privacy Policy** | Public, permanent HTTPS URL hosted outside the app, accessible from Play Store listing and in-app Settings/About. Plainly discloses Firebase Auth, Firestore, App Check, Crash/Analytics (if enabled), AI Logic (Phase 6), and AdMob/Billing (Phase 7). | Phase 8 |
| **Data Safety Form** | Accurate Play Console declaration covering Account Info (Name, Email, User ID), App Activity (Practice/Mock stats, Question Reports), App Info/Performance, and Device/Ad IDs (only once AdMob is integrated in Phase 7). | Phase 8 |
| **Account Deletion (Dual Path)** | 1. **In-App Deletion:** Account Settings -> "Delete Account & Data" -> re-authenticates recent Google session -> deletes Firestore `/users/{uid}` subcollections + Firebase Auth user + local signed-in data.<br>2. **External Web Deletion Link:** Publicly accessible web page/form linked in Play Console Data Safety allowing uninstalled users to request cloud account deletion; processed within documented SLA (e.g., 14–30 days). | Phase 5 (In-app) & Phase 8 (Web link + Play Console) |
| **Permissions & APIs** | Only `INTERNET` and `ACCESS_NETWORK_STATE` (install-time normal permissions); optional `POST_NOTIFICATIONS` (Android 13+ runtime prompt only if user enables study reminders). Zero broad storage/location permissions. | Phase 1 / Phase 5 |
| **System Integrity (No DCL)** | Downloadable `contentPacks` contain strictly **passive JSON data**, parsed via Moshi/Kotlinx Serialization—zero `.dex`, `.jar`, `.apk`, or `.so` downloads. | Phase 5 |
| **Play Metadata** | App title `<= 30` characters, no emojis, no ALL CAPS, no `"Free"`, `"Best"`, `"#1"`, `"Top"`. | Phase 8 |
| **AI Disclosures** | Phase 6 AI Tutor responses clearly badged as AI-generated educational assistance ("AI explanations can make mistakes; verify against official sources"). Disclose Gemini API data handling tier in Privacy Policy. | Phase 6 / Phase 8 |
| **Play Billing & Ads** | Transparent subscription renewal terms, price in PKR, cancel instructions via Play Store; zero ads during active exams; AdMob compliant placements only. | Phase 7 / Phase 8 |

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
