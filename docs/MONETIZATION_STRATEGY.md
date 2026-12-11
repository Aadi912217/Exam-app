# Monetization Strategy — CadrePrep

**Document Status:** Phase 7B Architecture Implemented & Confirmed **`DISABLED BY DESIGN`** Throughout Phase 8 Closed Beta (`MembershipScreen` + `EntitlementValidator` + `AdPolicy`)  
**Activation Phase:** Deferred Phase 7C (Play Console SKUs, Server-Side Play Developer API Receipt Verifier & AdMob/UMP Activation — Pending Post-Beta Stakeholder Approval)

---

## 1. Strategic Commercial Philosophy

Competitive examination candidates in Pakistan are price-sensitive, skeptical of predatory "paywall-everything" apps, and reliant on word-of-mouth trust among peers and academy cohorts. Therefore, Project Exam adopts a **Trust-First Freemium Model**:
- **Free Tier must be genuinely useful:** A candidate should be able to explore the full Examination Directory, complete meaningful subject/topic practice, take representative Free Mock Exams, track basic progress, bookmark questions, and download selected free offline packs without hitting an immediate paywall.
- **Premium Tier monetizes depth, scale, convenience, and advanced coaching:** Full mock exam series, expanded/specialized question banks, deep topic-level analytics, unlimited offline packs, ad-free focus, and controlled AI Tutor quotas.

---

## 2. Free vs. Premium Value Matrix

| Capability | Free Tier | Premium Tier |
|---|---|---|
| **Examination Directory & Syllabi** | Full access (all authorities, verified links, exam configs) | Full access |
| **Question Bank & Practice** | Selected core practice sets & starter packs across all 10 subjects | Full expanded question banks & specialized exam packs |
| **Mock Examinations** | Limited mock exams (e.g., 1 full-length mock per exam category) | Full multi-paper mock exam series + fresh mock rotations |
| **Performance Analytics** | Overall accuracy, total attempted, basic subject summary | Granular topic-level accuracy/speed matrix, historical trendlines, deep weak-topic diagnostics |
| **Mistakes & Bookmarks** | Bookmarks & mistake review for attempted questions | Unlimited revision playlists, smart spaced-retry drills |
| **Offline Learning** | Baseline seed + selected free downloadable packs | Unlimited downloadable exam & subject packs |
| **Daily Challenge** | Full access (daily set + streak tracking) | Full access + unlimited historical challenge archive access |
| **Advertising** | Non-intrusive banner/native ads on non-exam screens only | **100% Ad-Free** |
| **AI Features (Phase 6+)** | Strictly capped starter preview (e.g., few free AI explanations/week if cost-sustainable) or Premium-only *(Unresolved — validate API unit economics)* | Generous monthly AI Tutor explanations & personalized study-plan quota (rate-limited for cost control) |

---

## 3. Monetization Channels (Phase 7)

### 3.1 Google Play Billing (In-App Purchases & Subscriptions)
1. **Monthly Subscription:** Recurring 30-day full access (ideal for candidates 1–2 months before a test date).
2. **Quarterly Subscription:** Recurring 90-day full access at a meaningful per-month discount (matches typical 3-month FPSC/PPSC/NTS preparation cycles).
3. **Individual Examination Packs (Non-Consumable / Fixed-Term Entitlement):** One-time purchase unlocking a specific authority/exam bundle (e.g., "PPSC One-Paper Complete Pack" or "ETEA Screening Complete Pack") for candidates who dislike recurring subscriptions or prefer local carrier/wallet single payments via Google Play Billing.

### 3.2 Pricing Validation Policy (No Arbitrary Numbers)
- **Strict Rule:** Do **NOT** lock arbitrary PKR subscription prices in Phase 0 without real market validation.
- **Beta Validation Plan:** During Phase 8 Closed Beta (and post-Phase 5 usage), conduct structured willingness-to-pay surveys (Van Westendorp / tiered choice) with Pakistani candidates across Islamabad, Lahore, Peshawar, and Gilgit-Baltistan, checking Google Play Pakistan carrier billing (Jazz/Telenor/Zong/Ufone) & Easypaisa/JazzCash/debit-card friction and Play Console local currency minimums.

### 3.3 Responsible Advertising Readiness (`AdPolicy` & `DefaultAdConsentManager` — Inactive in Phase 7B)
**Implemented Phase 7B Code Invariants (`core/ads/`):**
1. **Ads Strictly Inactive in Phase 7B:** `AdPolicy.DEFAULT_ADS_ENABLED = false` and `play-services-ads` is intentionally omitted until a real AdMob App ID is configured in Phase 7C (zero test/live AdMob IDs and zero ad SDK calls in Phase 7B).
2. **ZERO Ads During Active Assessment (`AdPlacement.isAssessmentScreen`):** `AdPolicy.canShowAdAt(...)` unconditionally blocks `PRACTICE_RUNNER`, `MOCK_RUNNER`, `DAILY_CHALLENGE_RUNNER`, `EXAM_RESULT_SCORING`, and `MISTAKES_REVIEW` even if `adsEnabled` is later toggled on.
3. **Supporter & UMP Consent Gates:** Any Supporter entitlement (`isAdFree = true`) suppresses all future ads, and non-assessment slots (`HOME_BANNER_SLOT_FUTURE`, `PACK_CATALOG_FOOTER_FUTURE`) remain blocked unless `DefaultAdConsentManager` reports `OBTAINED` or `NOT_REQUIRED`.

---

## 4. Technical Entitlement & Billing Integrity Architecture (Phase 7B Implemented, Phase 7C Backend Pending)

1. **Client Entitlement Cache & Validator (`core/billing/` + Room v6 `user_entitlements_cache`):**
   - `EntitlementValidator.evaluate()` accepts **only** records verified by backend billing (`isVerifiedServerRecord = true` and `verificationSource = GOOGLE_PLAY_SERVER_VERIFIED`), discards client-originated claims (`ignoredUnverifiedCount`), and bounds offline grace periods to `MAX_OFFLINE_GRACE_MS = 7 days` from `lastVerifiedAtEpochMs`.
   - `FirestoreDataSource.fetchUserEntitlements(uid)` performs owner-scoped **read-only** pulls from `/users/{uid}/entitlements` (or `/subscriptions`), where `firestore.rules` strictly enforces `allow create, update, delete: if false;`.
2. **Play Billing Adapter Disabled by Design (`PlayBillingGateway`):**
   - Integrates `com.android.billingclient:billing-ktx:7.1.1` guarded behind `billingFeatureEnabled = false`, exposing preview SKU identifiers (`cadreprep_supporter_monthly`, `cadreprep_supporter_quarterly`) with `"Configured in Play Console when activated"` instead of invented PKR pricing or live purchase flows.
3. **Non-Lockout Policy Guarantees:**
   - Core offline Practice, Mock Exams, Mistakes & Revision, Analytics, Daily Challenge, AI Tutor, existing free offline packs, and past attempt history stay `100%` unlocked permanently (`isCoreStudyUnlocked = true`, `isAnalyticsUnlocked = true`, `isDailyChallengeUnlocked = true`, `isAiTutorUnlocked = true`, `isHistoryPreserved = true`) regardless of whether a Supporter plan is `FREE`, `EXPIRED`, or `REVOKED`.
4. **Phase 7C Backend Activation Prerequisites (Manual Action Required):**
   - Create Play Console SKUs with validated PKR pricing, deploy a server-side Play Developer API verifier (`purchases.subscriptionsv2.get` / `purchases.products.get`) writing `/users/{uid}/entitlements/{id}`, and enable Google Sign-In gating before launching purchases.

---

## 5. Phase 0 Decision Classification (Monetization)

| Classification | Item |
|---|---|
| **Confirmed** | Freemium model; zero monetization code in Phase 0–6; Google Play Billing + AdMob in Phase 7; Monthly, Quarterly, and Individual Exam Pack SKUs; zero ads during active practice/mock sessions; no arbitrary pricing without market validation. |
| **Assumptions** | Google Play Billing supports local PKR payment rails (cards, carrier billing, wallets) sufficiently for Pakistani candidates; Free Tier with non-intrusive ads will cover basic Firebase/AI costs or drive conversion. |
| **Recommendations** | Gate paid purchases behind Google Sign-In so purchases never trap in local-only Guest state; verify all Play Billing receipts server-side before writing `subscriptions`; keep AI Tutor quota-capped even on Premium to protect unit economics against Blaze token bills. |
| **Unresolved** | Exact PKR pricing for Monthly, Quarterly, and Exam Pack tiers; whether Free users get a small weekly AI Tutor allowance or AI is strictly Premium; whether Rewarded Ads for single mock unlocks fit brand positioning. |
| **Risks** | Low credit-card penetration in Pakistan (mitigated by Google Play local wallet/carrier billing + affordable single Exam Pack SKUs); AI token cost exceeding subscription ARPU (mitigated by `gemini-3.5-flash-lite` / `gemini-4-hydrogen` routing, strict per-user daily token caps, and Blaze budget alerts). |
