# Internal Admin CMS Setup Guide — CadrePrep

**Document Status:** Implemented & Verified Locally (Phase 7A)  
**Target Directory:** `/admin/` (Standalone Internal React 19 + TypeScript + Vite SPA; strictly excluded from Android APK builds)  
**Firebase Project:** `gen-lang-client-0115949129` | **Named Firestore DB:** `ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb`

---

## 1. Architecture & Isolation Overview

The CadrePrep Internal Admin Console is an isolated web workspace for editorial authoring, peer review, report moderation, mock blueprint curation, and `.json.gz` pack preparation.

- **Stack:** React `19.0.0`, TypeScript `5.7.2`, Vite `6.1.0`, Firebase JS SDK `11.4.0`, Vitest `3.0.7`, ESLint `9.20.0`.
- **Release APK Isolation:** `/admin/` lives completely outside `app/`. Android `:app:mergeReleaseAssets` verification confirms zero admin files enter release builds.
- **No Cloud Functions / No Blaze Required:** All editorial checks, duplicate hashing, 7-day >= 3 distinct-reporter calculations, and pack compilation previews run safely under Firebase Spark rules (`firestore.rules`) plus `/tools/pack-compiler/compile_pack.py`.

---

## 2. Environment Setup (`/admin/.env.local`) *(Manual Action Required for Live Firebase Project)*

1. Copy the public client template:
   ```bash
   cp admin/.env.example admin/.env.local
   ```
2. Populate the public Firebase Web App config from **Firebase Console -> Project Settings -> Your apps (Web app)**:
   - `VITE_FIREBASE_API_KEY`
   - `VITE_FIREBASE_AUTH_DOMAIN`
   - `VITE_FIREBASE_PROJECT_ID=gen-lang-client-0115949129`
   - `VITE_FIREBASE_STORAGE_BUCKET`
   - `VITE_FIREBASE_MESSAGING_SENDER_ID`
   - `VITE_FIREBASE_APP_ID`
   - `VITE_FIREBASE_FIRESTORE_DATABASE_ID=ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb`
   - `VITE_ADMIN_PACKS_BASE_URL=https://gen-lang-client-0115949129.web.app/packs`
3. **Zero Secrets in `.env.local`:** Never store Admin SDK service-account keys or private secrets in `/admin/.env*`.

---

## 3. Provisioning Admin Access (`/scripts/admin/`)

Admin CMS login requires a signed-in Google account carrying Firebase Auth custom claims `{ admin: true, adminRole }`.

1. Install dependencies (if running in a clean environment) and inspect/grant/revoke claims using a local privileged service account JSON (never commit the JSON file):
   ```bash
   # Inspect a user's current claims
   node scripts/admin/inspect-admin.mjs --uid <FIREBASE_UID> --service-account /secure/path/sa.json

   # Grant one of: SUPER_ADMIN | CONTENT_EDITOR | CONTENT_REVIEWER | REPORT_MODERATOR
   node scripts/admin/grant-admin.mjs --uid <FIREBASE_UID> --role CONTENT_REVIEWER --service-account /secure/path/sa.json --yes

   # Revoke admin privileges and refresh tokens immediately
   node scripts/admin/revoke-admin.mjs --uid <FIREBASE_UID> --service-account /secure/path/sa.json --yes
   ```
2. After granting or revoking claims, the operator must sign out and sign back in (or force ID token refresh) so the updated JWT custom claims take effect.

---

## 4. Console Sections & Modules

- **`CatalogAndSyllabusSection.tsx`:** Edit `editorialAuthorities`, `editorialExams` (`UNVERIFIED_PENDING_OFFICIAL_SOURCE` vs `VERIFIED_PUBLIC_PATTERN` + mandatory HTTPS `officialSourceUrl`), `editorialSubjects`, `editorialTopics`, `editorialSyllabi`, and `editorialMockBlueprints` (`authorUid != reviewerUid` review workflow).
- **`QuestionsSection.tsx`:** Authoring, bulk JSON import, normalized stem SHA-256 + Jaccard similarity duplicate checks (`duplicateDetector.ts`), Current Affairs temporal date validation (`effectiveDateEpochMs`, `publishedAtEpochMs`, `reviewDueAtEpochMs`), `isAiDraft` human-review gating (`aiReviewedByHuman`), peer approval/rejection (`lifecycle.ts`), and `editorialQuestionRevisions` history inspection.
- **`ModerationPacksAuditSection.tsx`:** Candidate `collectionGroup('questionReports')` triage (`reportModeration.ts` highlighting questions with >= 3 distinct reporter UIDs within 7 days), Pack Compiler JSON export/manifest preview (`packCompiler.ts`), and immutable `adminAuditLogs` viewer.

---

## 5. Verification Commands (All Passing Locally)

```bash
# Admin CMS static checks, Vitest suite (7/7), and production bundle
npm --prefix admin run typecheck
npm --prefix admin run lint
npm --prefix admin run test
npm --prefix admin run build

# Admin CLI custom-claim unit tests (4/4)
node --test scripts/admin/test/admin-cli.test.mjs
```
