# Content Readiness Report — CadrePrep (Phase 8B)

**Product:** CadrePrep — *"Prepare with purpose."*  
**Package:** `com.azanahmed.cadreprep`  
**Core Rule:** Never fabricate verified MCQs, fake verified blueprints, or promote development samples into release builds.

---

## 1. Exact Seed & Production Content Inventory

| Artifact / Collection | Build Visibility | Exact Verified Count | Lifecycle Status | Notes |
|---|---|---|---|---|
| `app/src/main/assets/seed/catalog_seed_v1.json` | Debug & Release (`:app:mergeReleaseAssets` `VERIFIED`) | **6** Authorities, **6** Exam Profiles, **10** Subjects, **60** Topics | Catalog metadata active; all 6 exam profiles carry honest unverified pattern/syllabus notices | Official authority links included with verified-at notices |
| `app/src/debug/assets/seed/dev_questions_pack_v1.json` | Debug builds ONLY (stripped completely from release) | **120** sample MCQs (`12` per subject, `2` per topic across `Easy`/`Medium`/`Hard`) | `packTier = DEVELOPMENT_SAMPLE`, `verificationStatus = UNDER_REVIEW`, `publicationStatus = UNPUBLISHED` | Strictly hidden in release via `isDebugContentAllowed = false` and asset directory exclusion |
| Production Verified MCQs (`VERIFIED + PUBLISHED`) | Release & Content Packs | **0** | `MANUAL ACTION REQUIRED` *(Editorial Content Ops)* | Pending SME authoring/licensing via `/admin/` + second-reviewer approval |
| Official Verified Mock Blueprints (`OFFICIAL_VERIFIED + PUBLISHED`) | Release & Content Packs | **0** | `MANUAL ACTION REQUIRED` *(Editorial Content Ops)* | Release UI displays honest *"Pattern Unverified"* notice; Custom Mock builder remains active |
| Published Remote Content Packs (`hosting/public/packs/catalog_manifest.json`) | Spark Hosting `/packs/` | **0** (`"packs": []`) | `CONFIGURED` (infrastructure ready, manifest intentionally empty) | Populated via `tools/pack-compiler/compile_pack.py` once verified packs exist |

---

## 2. Pack Compiler & Editorial Gate Verification

| Check | Scope Verified | Status |
|---|---|---|
| Release Asset Isolation (`./gradlew :app:mergeReleaseAssets`) | Inspected `app/build/intermediates/assets/release/` — contains solely `seed/catalog_seed_v1.json`; zero `dev_questions_pack_v1.json` or `/admin/` files. | `VERIFIED` |
| Python Pack Compiler (`tools/pack-compiler/compile_pack.py`) | `python3 -m unittest discover -s tools/pack-compiler -p "test_*.py" -v` (`3/3` passed): rejects `DEVELOPMENT_SAMPLE`, rejects non-`VERIFIED`/`PUBLISHED`, rejects `isAiDraft == true && !aiReviewedByHuman`, rejects missing Current Affairs dates, enforces SHA-256 + overwrite protection + rollback history. | `VERIFIED` |
| Admin CMS Lifecycle & Duplicate Gates (`/admin/`) | `npm --prefix admin run typecheck/lint/test/build` (`7/7` Vitest passed): validates SHA-256 normalized stem duplicates, Jaccard similarity, 7-day >= 3 distinct-reporter triage (`editorialReportTriage`), and peer review separation. | `VERIFIED` |
| Room Query-Layer Isolation (`ContentVisibilityPolicyTest`) | Verified `RoomQuestionRepository` excludes `UNDER_REVIEW`, `UNPUBLISHED`, `FLAGGED`, `RETIRED`, and `ARCHIVED` questions whenever `isDebugContentAllowed == false`. | `TESTED` |

---

## 3. Pre-Beta Editorial Backlog Gate (To Close Before Expanding Beta Cohort)

1. **Author & Independently Review Verified MCQs:** Use `/admin/` (`CONTENT_EDITOR` drafts + independent `CONTENT_REVIEWER` approval) toward the `docs/CONTENT_STRATEGY.md` Closed Beta target (~**800 verified MCQs** across the 10 subjects) — `[OWNER INPUT REQUIRED: Editorial Roster & Schedule]`.
2. **Verify 4–6 Official Exam Blueprints:** Confirm question counts, timing windows, sections, and negative-marking rules from official authority circulars (`fpsc.gov.pk`, `ppsc.gop.pk`, `nts.org.pk`, `etea.edu.pk`, `kppsc.gov.pk`, `gbts.pmrugb.gov.pk`) and publish verified blueprints in `/admin/` — `[OWNER INPUT REQUIRED: Verified Official Circulars]`.
3. **Compile & Publish Production Starter Pack(s):** Run `tools/pack-compiler/compile_pack.py` cleanly, commit updated `catalog_manifest.json` + `.json.gz` artifacts to `hosting/public/packs/`, and sync metadata to Firestore `contentPacks` / `contentVersions`.
