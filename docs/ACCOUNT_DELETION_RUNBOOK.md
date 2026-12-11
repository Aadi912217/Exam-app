# Account & Data Deletion Runbook — CadrePrep

**Product:** CadrePrep (`com.azanahmed.cadreprep`)  
**Policy Reference:** Google Play User Data Policy — Dual Account Deletion Path (In-App + External Web URL)  
**Web Portal Source:** `/hosting/public/account-deletion/index.html`

---

## 1. Dual Deletion Pathways Summary

| Pathway | User State | Execution Mode | Completion Time |
|---|---|---|---|
| **In-App Deletion** (`Settings -> Account & Cloud Sync -> Delete Account & Data`) | Signed-in user with CadrePrep installed & network online | Automated atomic client + Firebase Auth & Firestore purge via `AccountDeletionUseCase` | **Immediate** (within active user session) |
| **External Web Deletion** (`/account-deletion/` hosted URL) | User who uninstalled CadrePrep | Email verification + manual Firebase Auth & Firestore `/users/{uid}` deletion by support operator | `[OWNER INPUT REQUIRED: SLA, e.g., 14 calendar days]` |

---

## 2. In-App Deletion Technical Execution Flow (`AccountDeletionUseCase.kt`)

1. **Connectivity & Session Gate:** Requires active internet connection and active Google-authenticated Firebase session (`uid != null`). Offline guest users hold zero cloud records and can clear local records anytime via *Clear Local Guest Data*.
2. **Recent Re-Authentication:** Prompts Google Credential Manager sign-in (`GoogleAuthClient`) so Firebase Auth accepts sensitive `user.delete()`.
3. **Cloud User Subcollection Purge (`FirestoreDataSource.deleteAllUserCloudData(uid)`):**
   - Deletes user profile `/users/{uid}` and all owned subcollections:
     - `preferences`
     - `bookmarks`
     - `userProgress`
     - `attemptEvents`
     - `practiceSessions`
     - `mockAttempts`
     - `dailyChallenges`
     - `packStates`
     - `questionReports`
4. **Firebase Auth Deletion:** Deletes the authenticated Firebase user record (`FirebaseAuth.currentUser.delete()`).
5. **Local Signed-In Owner Purge (`OwnerDataDao.purgeAllLocalDataForOwner("firebase:$uid")`):**
   - Deletes all Room rows scoped to `firebase:$uid`, including `user_entitlements_cache` (Room v6), `ai_saved_learning_artifacts` (Room v5), `ai_output_reports` (Room v7), `pending_sync_ops`, progress events, practice/mock attempts, and bookmarks.
6. **Clean Guest Reset:** Updates `AccountState` back to `GUEST_LOCAL`, preserving any isolated unmerged Guest workspace or resetting UI state cleanly without exposing deleted account records.

---

## 3. External Web Deletion Operator Procedure (For Uninstalled Users)

When a request arrives via the published instructions on `/account-deletion/`:

1. **Ownership Verification (Mandatory):** Confirm the request email matches the exact email address stored in Firebase Authentication for the target account (preventing unauthorized third-party deletion).
2. **Locate Target UID:** Look up `uid` in Firebase Console -> Authentication (by verified email) or inspect `/users/{uid}` inside named Firestore database `ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb`.
3. **Delete Firestore User Tree (`/users/{uid}`):**
   - Delete all subcollection documents (`preferences`, `bookmarks`, `userProgress`, `attemptEvents`, `practiceSessions`, `mockAttempts`, `dailyChallenges`, `packStates`, `questionReports`, `entitlements`, `subscriptions`) and the root `/users/{uid}` document.
4. **Delete Firebase Auth User:** Remove the user entry from Firebase Authentication.
5. **Record Confirmation & Respond:** Send deletion completion confirmation to the verified requesting email within `[OWNER INPUT REQUIRED: SLA]` and log non-PII completion metadata (timestamp only; do **not** retain the deleted user's email or display name in permanent logs).

---

## 4. Data Retention Boundaries & Honest Disclosures

- **Guest Mode:** Never stored in Firebase; clearing app data or uninstalling removes it completely.
- **Entitlements / Billing History (Future Phase 7C):** When Phase 7C activates Play Billing, non-PII payment/tax ledger retention rules required by law must be documented here before rollout. Currently in Phase 8 Closed Beta, billing is `DISABLED BY DESIGN`.
- **Editorial Audit Logs (`adminAuditLogs`, `editorialQuestionRevisions`):** Contain administrator action history only (never student emails or student names) and remain intact for syllabus accountability.
