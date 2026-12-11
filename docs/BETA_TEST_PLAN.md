# Closed Beta Test Plan — CadrePrep (Phase 8B)

**Product:** CadrePrep (`com.azanahmed.cadreprep`)  
**Scope Tested:** Phases 1–7A & 7B + Phase 8A/8C Release Hardening (`Billing` & `Ads` remain `DISABLED BY DESIGN`).  
**Target Duration:** **4 Weeks** (`28` calendar days)  
**Target Cohort Size:** **50–150** Android candidates across Federal (Islamabad), Punjab, KP, and Gilgit-Baltistan *(subject to Google Play Console's mandatory **12+ testers opted-in continuously for 14+ days** gate for personal developer accounts prior to Production access)*.

> **Honest Pre-Beta Dependency Gate:** As recorded in `CONTENT_READINESS_REPORT.md`, verified production MCQs currently stand at `0`. Closed Beta onboarding of external candidates must either supply SME-verified production Content Pack(s) compiled via `compile_pack.py` OR restrict early internal smoke testing to authorized testers aware of catalog-only / custom-study scope (`[OWNER INPUT REQUIRED: Beta Content Readiness Date]`).

---

## 1. 4-Week Closed Beta Execution Schedule

| Week | Cohort Scope | Key Validation Objectives | Feedback & Triage SLA |
|---|---|---|---|
| **Week 1 — Internal & Architecture Smoke** | `[OWNER INPUT REQUIRED: 12–20 Internal Testers]` (Team, SME reviewers, early Android cohort) | Fresh install -> Guest onboarding -> Dark/Light mode -> Custom Mock process-death recovery -> Practice & Mistakes mastery -> Google Sign-In Guest-to-Account merge -> In-App Account Deletion + Settings Legal dialogs | P0 crash/data-loss: immediate fix within `24h`; P1 sync/scoring defect: within `48h` |
| **Week 2 — Offline Packs, AI Tutor & Safety Reports** | Expand to **30–60** regional candidates across mid-range Android (`Android 8–16`, `2–4 GB RAM`) | Airplane-mode study & `.json.gz` pack download/update preservation, Daily Challenge `Asia/Karachi` midnight rollover & streak accuracy, AI Consent Gate + AI Question Tutor + Study Plan + Study Material + **Report AI Output** (online/offline/PII redaction) | Daily `firebase-tools` / tester log triage; verify `questionReports` & `ai_output_reports` integrity |
| **Week 3 — Sustained Play Requirement & Sync Stress** | Target **50–150** opted-in closed testers | Multi-device sign-in/out workspace isolation, account switching without cross-account leakage, Web Account Deletion test request end-to-end, Play Billing/Ads disabled verification (confirming zero purchase charges/ad distractions), willingness-to-pay survey for future Phase 7C PKR research | Validate `14+` continuous days of `>= 12` opted-in testers in Play Console Closed Testing dashboard |
| **Week 4 — Defect Freeze, Polish & Beta Exit Audit** | Full Closed Beta cohort freeze | Re-test all fixed defects, audit Play Console Pre-Launch Report across real/virtual device matrix, confirm zero P0/P1 open issues, record real crash-free rate (`[OWNER INPUT REQUIRED: Observed Play Console Crash-Free %]`) | Compile final Beta Exit Decision for Stakeholder Sign-Off |

---

## 2. Google Play Closed Testing Policy Gate (Personal Accounts)
- For personal Google Play Console developer accounts, Google Play requires **at least 12 testers** (originally 20 on older accounts, updated to 12 in Play Console rules — verify active threshold shown in your Play Console Closed Testing dashboard) opted in to a Closed Test track continuously for **at least 14 consecutive days** before **Apply for Production** unlocks.
- Keep **Track Name:** `Closed Beta (Phase 8)` cleanly scoped with accurate tester instructions (`BETA_TESTER_GUIDE.md`) and Data Safety disclosures matching `DATA_SAFETY_WORKSHEET.md`.

---

## 3. Exit Criteria for Stakeholder Approval Before Production Rollout

| Gate | Requirement | Current State |
|---|---|---|
| **Technical Stability** | Crash-free sessions `>= 99.5%` in Play Console / tester matrix (`0` open P0/P1 bugs) | `[OWNER INPUT REQUIRED: Post-Beta Measurement]` |
| **Content Readiness** | `~800` SME-verified `VERIFIED + PUBLISHED` MCQs & `4–6` verified exam blueprints published via `compile_pack.py` | `0` verified currently (`MANUAL ACTION REQUIRED`) |
| **Play Compliance** | Privacy Policy, Terms of Service, and Account Deletion URLs live (`firebase deploy --only hosting`); Data Safety verified; Play Console package check clear | Static HTML built under `/hosting/public/` (`MANUAL ACTION REQUIRED` to deploy) |
| **Play Personal Closed Test** | Minimum closed-test tester count (`12+`) completed `14+` continuous days with Production Access granted | `[OWNER INPUT REQUIRED: Track Start Date & Approval]` |
