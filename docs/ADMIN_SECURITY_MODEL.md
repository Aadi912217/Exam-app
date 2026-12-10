# Admin Security Model & RBAC Architecture — CadrePrep

**Document Status:** Implemented & Tested Against Local Firestore Emulator (`12/12` Passing in `firestore.test.js`)  
**Enforced By:** `/firestore.rules`, `/scripts/admin/`, `/admin/src/domain/permissions.ts`

---

## 1. Role-Based Access Control (RBAC) Matrix

Access requires **both** `request.auth.token.admin == true` and an explicit `adminRole` custom claim:

| Role (`adminRole`) | Catalog & Editorial Drafts (`editorialAuthorities`, `editorialExams`, `editorialQuestions`, `editorialMockBlueprints`) | Independent Peer Verification (`VERIFIED` / `PUBLISHED`) | Public Pack Descriptors (`contentPacks`, `contentVersions`) | Report Triage (`collectionGroup('questionReports')`, `editorialReportTriage`, `FLAGGED`/`RETIRED`) |
|---|---|---|---|---|
| `SUPER_ADMIN` | Read & Write | Allowed (unless `uid == authorUid`) | Write (`delete: if false`) | Read & Write |
| `CONTENT_REVIEWER` | Read & Write | Allowed (unless `uid == authorUid`) | Write (`delete: if false`) | Read & Write |
| `CONTENT_EDITOR` | Read & Author (`DRAFT` / `UNDER_REVIEW` only) | **Denied by Firestore Rules** | **Denied** | Read triage only (no triage write) |
| `REPORT_MODERATOR` | Read only | **Denied** | **Denied** | Read & Flag / Retire / Dismiss |

---

## 2. Hard Firestore Security Invariants (`/firestore.rules`)

1. **Zero Client Self-Promotion:**
   - Custom claims (`admin`, `adminRole`) can only be mutated via Firebase Admin SDK (`/scripts/admin/grant-admin.mjs`, `revoke-admin.mjs`), which also calls `auth.revokeRefreshTokens(uid)` and writes an immutable entry to `adminAuditLogs`.
2. **Mandatory Author != Reviewer Separation:**
   - On both `editorialQuestions` and `editorialMockBlueprints`, creating a record locks `authorUid == request.auth.uid`, `verificationStatus in ['DRAFT', 'UNDER_REVIEW']`, and `publicationStatus == 'UNPUBLISHED'`.
   - Transitioning to `VERIFIED` or `PUBLISHED` enforces `request.auth.uid != existing().authorUid` alongside `reviewerUid == request.auth.uid` and `reviewedAtEpochMs is int`.
3. **AI-Assisted Draft Lock:**
   - Rule condition: `(!data.isAiDraft || !(data.verificationStatus == 'VERIFIED' || data.publicationStatus == 'PUBLISHED') || data.aiReviewedByHuman == true)`. Unreviewed AI output is blocked at the database boundary.
4. **Current Affairs Temporal Enforcement:**
   - Any question with `isCurrentAffairs == true` must provide integer `effectiveDateEpochMs`, `publishedAtEpochMs`, and `reviewDueAtEpochMs`.
5. **Immutable Audit & Revision Trails:**
   - `editorialQuestionRevisions` and `adminAuditLogs` allow authenticated admin `create` with matching `actorUid == request.auth.uid` and `actorRole == request.auth.token.adminRole`, and enforce `allow update, delete: if false;`.
   - Core editorial documents (`editorialQuestions`, `editorialMockBlueprints`, `editorialAuthorities`, `editorialExams`, `contentPacks`, `contentVersions`) set `allow delete: if false;` so mistakes are retired (`RETIRED` / `ARCHIVED` / `ROLLED_BACK`) rather than erased.
6. **Spark-Compatible 7-Day Report Moderation (`CLIENT_ADMIN_7D_3_DISTINCT_REPORTERS`):**
   - `REPORT_MODERATOR` and `CONTENT_REVIEWER` roles hold read access via `match /{path=**}/questionReports/{reportId}` (candidate reports store `userId` and report details—zero email or display name PII).
   - Because Firebase Spark does not provision Cloud Functions, the Admin CMS computes distinct reporters over the trailing 7 days and writes validated dispositions to `editorialReportTriage/{questionId}` without needing Blaze billing.
7. **Phase 7B Monetization Lockdown:**
   - `/users/{userId}/entitlements/{entitlementId}` and `/users/{userId}/subscriptions/{subscriptionId}` grant `allow get, list: if isOwner(userId);` and `allow create, update, delete: if false;` so client sessions can never forge Supporter status.

---

## 3. Emulator Verification Summary

Run against Firestore Emulator (`127.0.0.1:8085`) via `node --test firestore.test.js`: **`12 / 12` security tests passed**, explicitly verifying non-admin rejection, editor self-approval denial, independent reviewer approval, AI unreviewed-draft rejection, Current Affairs missing-date rejection, moderator `collectionGroup('questionReports')` triage, immutable audit logs, public pack descriptor rules, and Phase 7B client entitlement write denial.
