# Monetization Strategy — Project Exam

**Document Status:** Phase 0 Baseline (Pending Stakeholder Approval)  
**Implementation Phase:** Phase 7 (Strictly excluded from Phase 0–6 implementation)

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

### 3.3 Responsible Advertising (Google AdMob — Free Tier Only)
**Non-Negotiable Ad Guardrails:**
1. **ZERO Ads During Active Assessment:** Never show banner, interstitial, or rewarded ads inside the **Mock Exam Runner**, **Practice Runner**, or **Daily Challenge Runner**.
2. **Permitted Placements Only:**
   - Bottom banner or native card on Home Dashboard / Examination Directory / Pack Store.
   - Optional frequency-capped interstitial *only after* viewing a Practice/Mock Result summary (never before showing the score, and never more than once every N completed sessions).
   - Optional user-initiated Rewarded Ad (e.g., "Watch a short video to unlock 1 extra Mock Exam attempt" — subject to UX review).
3. **Ad Quality:** Block deceptive "Download/Start Test" misleading ad categories in AdMob settings; comply fully with Google Play Better Ads / AdMob policies.

---

## 4. Technical Entitlement & Billing Integrity Architecture (Phase 7)

1. **Server-Side Purchase Verification:**
   - Client completes purchase via Google Play Billing Library -> sends `purchaseToken` + `productId` to backend verification endpoint (Cloud Function / Cloud Run).
   - Backend validates receipt directly with **Google Play Developer API** (`purchases.subscriptionsv2.get` / `purchases.products.get`) and writes the authoritative entitlement into `/users/{uid}/subscriptions/{id}` (`allow write: if false;` for clients).
2. **Offline Entitlement Grace Cache:**
   - Once verified online, entitlement status + `expiresAtEpochMs` (plus a short offline grace window for active subscriptions) is cached in Room `entitlements_cache` so Premium users retain offline access to already-downloaded packs while traveling in low-signal areas (e.g., Gilgit-Baltistan).
3. **Guest Purchase Policy:**
   - Require Google Sign-In **before** initiating any Google Play Billing purchase so entitlements bind durably to a cloud `uid` (prevents permanent loss of paid packs if a guest uninstalls the app or switches phones).

---

## 5. Phase 0 Decision Classification (Monetization)

| Classification | Item |
|---|---|
| **Confirmed** | Freemium model; zero monetization code in Phase 0–6; Google Play Billing + AdMob in Phase 7; Monthly, Quarterly, and Individual Exam Pack SKUs; zero ads during active practice/mock sessions; no arbitrary pricing without market validation. |
| **Assumptions** | Google Play Billing supports local PKR payment rails (cards, carrier billing, wallets) sufficiently for Pakistani candidates; Free Tier with non-intrusive ads will cover basic Firebase/AI costs or drive conversion. |
| **Recommendations** | Gate paid purchases behind Google Sign-In so purchases never trap in local-only Guest state; verify all Play Billing receipts server-side before writing `subscriptions`; keep AI Tutor quota-capped even on Premium to protect unit economics against Blaze token bills. |
| **Unresolved** | Exact PKR pricing for Monthly, Quarterly, and Exam Pack tiers; whether Free users get a small weekly AI Tutor allowance or AI is strictly Premium; whether Rewarded Ads for single mock unlocks fit brand positioning. |
| **Risks** | Low credit-card penetration in Pakistan (mitigated by Google Play local wallet/carrier billing + affordable single Exam Pack SKUs); AI token cost exceeding subscription ARPU (mitigated by `gemini-3.5-flash-lite` / `gemini-4-hydrogen` routing, strict per-user daily token caps, and Blaze budget alerts). |
