# Privacy Policy — CadrePrep

**Effective Date:** `[OWNER INPUT REQUIRED: Beta Launch Date]`  
**Product:** CadrePrep (*"Prepare with purpose."*)  
**Android Application ID:** `com.azanahmed.cadreprep`  
**Operator / Legal Entity:** `[OWNER INPUT REQUIRED: Publisher / Legal Entity Name]`  
**Privacy Contact:** `[OWNER INPUT REQUIRED: Official Support Email]`  
**Hosted Web Path:** `/hosting/public/privacy-policy/index.html` *(deploy at `[OWNER INPUT REQUIRED: Production Hosting URL]/privacy-policy/`)*

---

## 1. Independent Educational Platform Notice
CadrePrep is an independent examination preparation platform for Pakistani competitive examination candidates (FPSC, PPSC, NTS, ETEA, KPPSC, and Gilgit-Baltistan Regional Recruitment). CadrePrep is **not** affiliated with, endorsed by, sponsored by, or officially connected with any federal or provincial public service commission, testing agency, or government authority.

---

## 2. Guest Mode & Offline-First Privacy
You may use CadrePrep completely in **Guest Mode** without creating an account or signing in:
- Guest preferences, practice sessions, mock exam attempts, bookmarks, mistakes/revision streaks, Daily Challenge completions, and downloaded packs remain strictly local inside Android's private app storage (`Room` SQLite and `DataStore`).
- Guest Mode transmits zero personal identity information (`name`, `email`, `uid`) to CadrePrep servers.

---

## 3. Data We Strictly Never Collect
CadrePrep enforces hard data-minimization boundaries. The application **never** requests or collects:
- Pakistani **CNIC** or **B-Form** numbers, official application roll numbers, or academic transcripts;
- Precise or coarse **device GPS location** (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`);
- Contacts, SMS messages, call logs, calendar events, or microphone audio;
- Broad device photo/video/file storage (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`).

---

## 4. Data Collected When You Choose Optional Features

### 4.1 Optional Google Sign-In & Cloud Synchronization (Firebase Authentication & Firestore)
When you explicitly choose **Sign in with Google** via Android Credential Manager:
- **Account Identifiers:** Firebase `uid`, Google display name, email address, and optional profile photo URL stored under `/users/{uid}`.
- **Preparation & Study Records:** Selected target exams, daily question goal, theme preference, cloud-sync toggle, bookmarks, completed practice sessions, submitted mock exam attempts, Daily Challenge dates/streaks, question progress events, and installed content-pack version metadata.
- **Account Merge Consent:** Guest-mode history merges into your signed-in account only when you explicitly confirm the merge prompt.

### 4.2 Question Error Reports & AI Output Safety Reports
- **Question Error Reports (`questionReports`):** When signed in, submitted reports include question ID, content version, reason category, optional note, and timestamps so editors can fix inaccurate questions. Internal moderation triage views read strictly `questionId`, reason, timestamps, and UID counts—never displaying your name or email.
- **AI Output Reports (`ai_output_reports`):** Stored locally on your device (`Room` `ai_output_reports`), containing feature surface (`QUESTION_TUTOR`, `STUDY_PLAN`, `STUDY_MATERIAL`), reason category, optional note sanitized via regex redaction against email addresses, CNIC patterns, and `+92`/`03` phone numbers, model identifier, and prompt version. Raw AI conversation transcripts and user emails/names are **not** included. *(Remote moderation forwarding for AI output reports is not enabled in the current Spark-plan release; where offline or gateway transmission is unavailable, status is displayed transparently in the app.)*

### 4.3 Optional AI Study Assistant (Firebase AI Logic / Gemini)
- Disabled until you review and accept the explicit first-use **AI Consent Dialog**. Can be disabled anytime in *Settings -> AI Tutor*.
- **Minimized Payload:** Sends only the sanitized question/option context (excluding `RETIRED`/`ARCHIVED` items and excluding development sample MCQs in release builds), subject/topic accuracy summaries (never your name, email, Firebase `uid`, CNIC, phone number, or raw timestamped activity logs), and user follow-up prompts capped at `500` characters and scrubbed by `AiPrivacySanitizer`.
- Saved AI study plans and study notes (`ai_saved_learning_artifacts`) remain stored **locally on your device only** and can be deleted individually or wiped all at once in *Settings*.

### 4.4 App Integrity & Hosting Security (Firebase App Check)
- Release builds use Firebase App Check (`Play Integrity` / `reCAPTCHA` fallback if configured) to protect backend AI and Firestore endpoints from automated abuse without embedding secret API keys in the APK.

---

## 5. Closed Beta Monetization & Advertising Status
During the Phase 8 Closed Beta (`Billing` and `Ads` remain **`DISABLED BY DESIGN`**):
- Paid Google Play Billing purchases are inactive; no financial transactions or PKR subscription charges occur in this build.
- Live advertisements, Google AdMob SDK dependencies (`play-services-ads`), and Advertising ID access are omitted from this build.
- Before any future release enables subscriptions or non-assessment ads (Phase 7C), this Privacy Policy and the Google Play Console Data Safety disclosure will be updated first.

---

## 6. Device Backup Exclusion & Data Retention
- **Android OS Backup Disabled (`android:allowBackup="false"`):** Local Room SQLite databases, DataStore preferences, and content-pack caches are excluded from Android Auto Backup and device-to-device cable transfers via `backup_rules.xml` and `data_extraction_rules.xml`.
- **Cloud Data Retention:** Active signed-in data is retained until you delete your account.

---

## 7. Your Rights & Account Deletion (In-App & Web)
1. **Instant In-App Deletion:** While signed in and online, open *Settings -> Account & Cloud Sync -> Delete Account & Data* (also linked from *Settings -> Privacy, Legal & Data Control*). After confirming recent Google re-authentication, CadrePrep immediately deletes your `/users/{uid}` Firestore documents/subcollections, deletes your Firebase Auth user record, purges all signed-in local Room tables, and switches cleanly back to Guest Mode.
2. **External Web Deletion (Uninstalled Users):** Follow the public [Account & Data Deletion Portal](/hosting/public/account-deletion/index.html) (`[OWNER INPUT REQUIRED: Production Hosting URL]/account-deletion/`) to request permanent server deletion without reinstalling the app, completed within `[OWNER INPUT REQUIRED: SLA, e.g., 14 calendar days]`.

---

## 8. Contact & Updates
For privacy questions, data-deletion assistance, or corrections, contact:  
`[OWNER INPUT REQUIRED: Publisher / Legal Entity Name]` — `[OWNER INPUT REQUIRED: Official Support Email]`
