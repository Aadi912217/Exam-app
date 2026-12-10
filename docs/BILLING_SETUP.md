# Google Play Billing & Entitlement Setup — CadrePrep

**Document Status:** Phase 7B Client Architecture Implemented (`DISABLED BY DESIGN`); Phase 7C Console/Backend Activation Pending Approval  
**Client Modules:** `core/billing/`, `core/database/` (Room v6 `user_entitlements_cache`), `feature/monetization/`

---

## 1. What Is Implemented in Phase 7B (`IMPLEMENTED` & `TESTED`)

- **Gradle Dependency:** `com.android.billingclient:billing-ktx:7.1.1` declared in `gradle/libs.versions.toml` and `app/build.gradle.kts`.
- **Room v6 Cache (`CadrePrepDatabase` v6, `MIGRATION_5_6`, `6.json`):**
  - Adds `user_entitlements_cache` (`PK (owner_id, entitlement_id)`) via `EntitlementCacheEntity` & `EntitlementDao`.
  - Automatically wiped for a signed-in owner on `OwnerDataDao.purgeAllLocalDataForOwner(ownerId)` during account deletion.
- **Zero-Trust Validation (`EntitlementValidator.kt`):**
  - Accepts **only** records marked `isVerifiedServerRecord = true` AND `verificationSource == VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED`.
  - Unverified client purchase claims are rejected and tracked in `ignoredUnverifiedCount`.
  - Enforces a hard upper bound of `7 days` (`MAX_OFFLINE_GRACE_MS`) on offline subscription grace periods from `lastVerifiedAtEpochMs`.
  - Preserves **100% permanent non-lockout** for `isCoreStudyUnlocked`, `isAnalyticsUnlocked`, `isDailyChallengeUnlocked`, `isAiTutorUnlocked`, and `isHistoryPreserved`, even on `EXPIRED` or `REVOKED` states.
- **Read-Only Cloud Pull (`FirestoreDataSource` + `firestore.rules`):**
  - Pulls `/users/{uid}/entitlements` (or `/subscriptions`) in `RoomEntitlementRepository.refreshServerEntitlementsForActiveUser()`.
  - `firestore.rules` permits `allow get, list: if isOwner(userId);` and blocks all client writes (`allow create, update, delete: if false;`).
- **Billing Gateway Safety Gate (`PlayBillingGateway`):**
  - `billingFeatureEnabled` defaults strictly to `false` (`BillingConnectionState.DISABLED_PHASE_7B`).
  - Displays preview SKU definitions (`cadreprep_supporter_monthly`, `cadreprep_supporter_quarterly`) inside `Settings -> CadrePrep Membership` (`MembershipScreen`) with `"Configured in Play Console when activated"` — zero fabricated PKR prices and zero live purchase calls.

---

## 2. Phase 7C Activation Checklist *(MANUAL ACTION REQUIRED — After Stakeholder Approval)*

Do **not** toggle `billingFeatureEnabled = true` until all items below are completed:

1. **Validate Pricing:** Run Closed Beta willingness-to-pay surveys across Pakistani candidates; never guess PKR amounts.
2. **Google Play Console Setup:**
   - Upload a signed build with `BILLING` permission (included via `billing-ktx`) to an internal testing track.
   - Create base plans/offers matching `cadreprep_supporter_monthly` and `cadreprep_supporter_quarterly` (or configured SKUs) in Play Console **Monetize -> Products -> Subscriptions**.
3. **Server-Side Play Developer API Verifier (Blaze / Backend Required):**
   - Deploy an authenticated backend verification service (e.g., Cloud Run / Cloud Functions + Google Play Android Publisher API `purchases.subscriptionsv2.get`).
   - Require Google Sign-In UID binding before purchase so entitlements are durably linked to an account.
   - On purchase confirmation or Real-Time Developer Notifications (RTDN via Cloud Pub/Sub), write verified entitlement docs (`verificationSource: "GOOGLE_PLAY_SERVER_VERIFIED"`, `expiresAtEpochMs`, `offlineGraceUntilEpochMs`, `verifiedAtEpochMs`) to `/users/{uid}/entitlements/{entitlementId}` using the Firebase Admin SDK.
4. **Update Android Gateway:**
   - Implement `queryProductDetailsAsync` + token forwarding to the verifier endpoint inside `PlayBillingGateway` and enable `billingFeatureEnabled = true` after end-to-end Play License Tester verification.
