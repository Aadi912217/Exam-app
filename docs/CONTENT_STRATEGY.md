# Content Strategy & Quality Governance — CadrePrep

**Document Status:** Phase 7A Editorial CMS & Deterministic Pack Compiler Implemented + Phase 8B Content Readiness Audited (`catalog_seed_v1.json` + `/admin/` + `tools/pack-compiler/compile_pack.py`; see `CONTENT_READINESS_REPORT.md`)  
**Current Verified Production Inventory:** `0` `VERIFIED + PUBLISHED` production MCQs / mock blueprints / remote packs (`120` `UNDER_REVIEW`/`UNPUBLISHED` debug sample MCQs strictly isolated from release builds). Initial Closed Beta planning target remains ~800 human-SME-verified MCQs + complete mock blueprints before scaling external cohorts.

---

## 1. Content Principles & Intellectual Property Compliance

1. **Zero Unauthorized Scraping:** Project Exam will **never** scrape, copy, or redistribute copyrighted questions from commercial Pakistani MCQ websites, private publisher guides, or protected test-prep books without an explicit written license.
2. **Original & Properly Attributed Authoring:** Questions must be:
   - Originally authored by subject-matter contributors from verified primary educational sources (textbooks, official statutes/constitution texts, official economic surveys, authoritative encyclopedias, standard English grammar/math rules), **OR**
   - Properly licensed from vetted educational content partners under written agreements.
3. **Authoritative Syllabus Referencing:** Official examination syllabi, eligibility criteria, and pattern notices are linked via authoritative government/agency source URLs (`fpsc.gov.pk`, `ppsc.gop.pk`, `nts.org.pk`, `etea.edu.pk`, `kppsc.gov.pk`, `gilgitbaltistan.gov.pk`, `gbts.pmrugb.gov.pk`) with `lastVerifiedAt` timestamps—never invented or assumed.

---

## 2. Subject & Topic Taxonomy (Initial 10 Subjects)

The taxonomy uses immutable `subjectId` and `topicId` keys so future subjects (e.g., Pedagogy, Urdu Literature, Law, Computer Science Specialist, Engineering) can be added dynamically via `contentPacks` without database restructuring.

| # | `subjectId` | Subject Name | Sample Core Topic Areas | Special Lifecycle Rules |
|---|---|---|---|---|
| 1 | `pak_studies` | Pakistan Studies | Freedom Movement (1857–1947), Constitutional History, Geography & Rivers, Economy & Resources, Post-1947 Governance | Verify constitutional amendments against official Gazette/Constitution text |
| 2 | `eng_grammar` | English Grammar | Parts of Speech, Tenses, Active/Passive Voice, Direct/Indirect Narration, Prepositions, Sentence Correction | Standard prescriptive grammar rules |
| 3 | `eng_vocab` | English Vocabulary | Synonyms, Antonyms, Idioms & Phrases, One-Word Substitution, Analogies, Contextual Usage | Provide usage sentence in explanation |
| 4 | `gen_knowledge` | General Knowledge | World Geography, International Organizations, Capitals/Currencies, Awards, Historic Milestones | Flag time-sensitive facts (officeholders, rankings) for periodic review |
| 5 | `islamic_studies` | Islamic Studies | Quranic Basics, Seerah of the Prophet (PBUH), Pillars of Islam, Khulafa-e-Rashideen, Islamic Jurisprudence & History | Strict scholarly consensus; avoid sectarian controversy |
| 6 | `basic_math` | Basic Mathematics | Percentages, Ratios & Proportions, Profit/Loss, Averages, Algebra Basics, Geometry, Speed/Time/Distance | Step-by-step arithmetic derivation required in explanation |
| 7 | `comp_knowledge` | Computer Knowledge | Hardware/Software Basics, MS Office (Word/Excel/PowerPoint), Shortcuts, Networking & Internet, Cybersecurity Basics | Verify OS/Office version-neutral phrasing |
| 8 | `everyday_science` | Everyday Science | Human Biology, Physics Laws & Units, Chemistry Basics, Space & Solar System, Environment & Vitamins | Use SI units and peer-reviewed scientific consensus |
| 9 | `analytical_reasoning` | Analytical Reasoning | Deductive Puzzles, Syllogisms, Number/Letter Series, Coding-Decoding, Blood Relations, Direction Sense | Include step-by-step elimination logic in explanation |
| 10 | `current_affairs` | Current Affairs | Pakistan National Developments, Foreign Policy & Treaties, Budget/Economic Indicators, International Summits, Sports & Science | **Mandatory `effectiveDate`, `publishedAt`, `reviewDueAt` timestamps** |

### 2.1 Phase 2 Bundled Seeds & Debug Sample Isolation
- **Production Catalog Seed (`app/src/main/assets/seed/catalog_seed_v1.json`):** Bundled in both `debug` and `release` builds. Seeds all `6` examination authorities, `6` exam profiles (`patternVerificationStatus = UNVERIFIED_PHASE_1` / `syllabusVerificationStatus = UNVERIFIED_PHASE_1`), `10` subjects, and `60` topics (`6` topics per subject) atomically on first launch without touching user data.
- **Development Sample Question Pack (`app/src/debug/assets/seed/dev_questions_pack_v1.json`):** Contains `120` original sample MCQs (`12` per subject, `2` per topic across `Easy`/`Medium`/`Hard`, linked across exam profiles with distractor rationales and `effectiveDateEpochMs`/`publishedAtEpochMs`/`reviewDueAtEpochMs` on Current Affairs).
  - **Mandatory Status Lock:** Every sample question is marked `verificationStatus = UNDER_REVIEW` and `publicationStatus = UNPUBLISHED` (never `VERIFIED` or `PUBLISHED` until independent human SME review).
  - **Release Isolation:** Placed strictly under `app/src/debug/assets/seed/` so Android Gradle excludes it from `release` APKs (`mergeReleaseAssets`), paired with `SeedImporter` and `RoomQuestionRepository` enforcement rejecting or hiding non-`VERIFIED`/`PUBLISHED` questions whenever `isDebugContentAllowed == false`.
  - **UI Disclosure:** Debug screens prominently display *"Development sample content — pending independent editorial review."* whenever sample MCQs are active; release builds with zero `VERIFIED + PUBLISHED` questions display an honest editorial-pending empty state.

---

## 3. Current Affairs Temporal Governance

Current Affairs MCQs decay rapidly (e.g., "Who is the current Chief Justice / Federal Minister / UN Secretary-General?" or annual GDP/budget metrics).

### Temporal Rules
1. **Required Metadata:** Every Current Affairs item MUST carry `effectiveDateEpochMs` (when the fact became true), `publishedAtEpochMs`, and `reviewDueAtEpochMs` (maximum `90–180 days` for dynamic officeholders/economic figures, or `365 days` for dated historical events).
2. **Evergreen Framing Preferred:** Wherever possible, anchor questions by year/event (e.g., *"According to the Pakistan Economic Survey 2025–26..."* or *"Who chaired COP30 in..."*) rather than timeless *"Who is the current..."* wording.
3. **Automated Staleness Quarantine:** When `now > reviewDueAtEpochMs`, the backend flags the item `FLAGGED_STALE` for editorial re-verification or retirement (`RETIRED`), excluding unverified stale items from new Daily Challenges and Mock Exams.

---

## 4. Question Quality Standard & Editorial Rubric

Every published MCQ must pass the following **6-Point Quality Gate**:
1. **Unambiguous Stem:** Clear, grammatically clean, self-contained question without double negatives or trick ambiguity.
2. **Plausible Distractors:** 4 options (or 5 if matching a specific exam pattern) of similar length, grammatical form, and plausibility; avoid joke options or overuse of `"All of the above"` / `"None of the above"` unless conceptually justified.
3. **Single Verified Key:** `correctOptionId` verified independently by a second reviewer against `sourceReference`.
4. **Pedagogical Explanation:** Must explain **both** why the correct option is right **and** why the primary distractors are wrong (plus worked math/logic steps for Basic Math & Analytical Reasoning).
5. **Syllabus & Difficulty Calibration:** Mapped to exact `subjectId`, `topicId`, `associatedExamIds`, and calibrated `difficulty` (`EASY` = direct recall, `MEDIUM` = application/2-step, `HARD` = multi-step/nuanced).
6. **Duplicate Prevention:** Normalized text hash (`lowercase`, stripped punctuation/whitespace) + fuzzy/semantic similarity check against existing repository before entering `VERIFIED`.

---

## 5. Editorial Lifecycle & Error Reporting Workflow

### 5.1 Publication State Machine
```text
[DRAFT] ──(Author Submit)──> [UNDER_REVIEW] ──(2nd SME Approval + Source Check)──> [VERIFIED]
                                   │                                                  │
                              (Reject/Edit)                                     (Pack Build)
                                   │                                                  v
                                   └───────────────────────────────────────────> [PUBLISHED]
                                                                                      │
                    ┌──────────────(Error Report Threshold / Stale Date)──────────────┘
                    v
                [FLAGGED] ──(Editorial Fix -> Re-verify -> Increment contentVersion)──> [PUBLISHED]
                    │
                    └──(Obsolete / Invalid)──> [RETIRED] (Hidden from new drills; history preserved)
```

### 5.2 Candidate Error Reporting Loop
- Users report issues directly from Practice Feedback, Mock Review, or Bookmarks via `questionReports`.
- **Spark-Compatible Triage & Priority Quarantine Rule (Phase 7A Implemented):** `ReportModeration` (`/admin/` + `firestore.rules` `editorialReportTriage`) aggregates `collectionGroup('questionReports')` counts per `questionId`. Whenever a question accumulates `>= 3` distinct reporter UIDs within the trailing `7` days (`CLIENT_ADMIN_7D_3_DISTINCT_REPORTERS`), the console marks `priorityThresholdReached = true` so `REPORT_MODERATOR` or `CONTENT_REVIEWER` staff can immediately transition the question to `FLAGGED` (`UNPUBLISHED`) or `RETIRED` (`ARCHIVED`) without requiring Blaze Cloud Functions.
- **Revision History:** Every edit/approval/flag/retire action appends an immutable `editorialQuestionRevisions` snapshot (`previous`, `action`, `actorUid`, `actorRole`, `summary`, `createdAt`) and an `adminAuditLogs` entry while incrementing `contentVersion`.

---

## 6. Initial Beta Content Target (~800 Verified MCQs)

To support realistic practice and multi-exam mocks during the Closed Beta without sacrificing accuracy, the beta target distribution is proposed as:

| Subject | Target Beta MCQs | Rationale |
|---|---|---|
| English Grammar & Vocabulary | ~140 (70 + 70) | High weightage across FPSC, PPSC, NTS, ETEA, GB/KP screening |
| Pakistan Studies | ~100 | Core compulsory component across federal & provincial tests |
| General Knowledge | ~100 | Broad coverage for one-paper & screening exams |
| Basic Mathematics | ~90 | Core quantitative component (NTS/ETEA/FPSC) |
| Islamic Studies | ~80 | Compulsory general recruitment component |
| Computer Knowledge | ~80 | Heavy weightage in clerical, DEO, IT & one-paper posts |
| Everyday Science | ~80 | Standard federal/provincial screening subject |
| Analytical Reasoning | ~70 | Crucial for NTS NAT/GAT & ETEA aptitude patterns |
| Current Affairs (Dated) | ~60 | Recent 12–18 months verified events with explicit dates |
| **Total Target** | **~800 MCQs** | **Plus 4–6 complete blueprint Mock Exams (e.g., 1 per initial authority category)** |

*Note: This ~800 MCQ figure is a planning target for Closed Beta readiness, not a justification to ship unreviewed or AI-fabricated questions.*

---

## 7. Implemented Administration & Publishing Pipeline (Phase 7A)

1. **Internal Admin Web Console (`/admin/`):** React 19 + TypeScript + Vite internal console authenticated with Firebase Auth custom claims (`admin == true` + `adminRole` in `SUPER_ADMIN | CONTENT_EDITOR | CONTENT_REVIEWER | REPORT_MODERATOR`) provisioned via `/scripts/admin/`.
2. **Author vs Reviewer Separation & AI Lock:** `firestore.rules` enforces `request.auth.uid != existing().authorUid` when verifying/publishing `editorialQuestions` and `editorialMockBlueprints`, requires `aiReviewedByHuman == true` whenever `isAiDraft == true` moves to `VERIFIED`/`PUBLISHED`, and mandates `effectiveDateEpochMs`, `publishedAtEpochMs`, and `reviewDueAtEpochMs` for Current Affairs items.
3. **Bulk JSON Import & Duplicate Detection:** Validates schema, foreign keys (`catalogSeed.ts`), citations, and temporal fields, computing normalized stem SHA-256 hashes plus Jaccard similarity warnings (`duplicateDetector.ts`) before landing rows strictly in `DRAFT`.
4. **Deterministic Pack Compiler (`tools/pack-compiler/compile_pack.py` & CMS Preview):** Validates `packTier == "PRODUCTION"`, `VERIFIED + PUBLISHED` status, foreign keys, and mock blueprint totals; emits `.json.gz` bundles + SHA-256 checksums + `catalog_manifest.json` with overwrite protection (`--force` required) and `--rollback-pack-id` / `--rollback-version` support.

---

## 8. Phase 0 Decision Classification (Content Strategy)

| Classification | Item |
|---|---|
| **Confirmed** | 10 initial subjects with extensible taxonomy; Current Affairs requires `effectiveDate`, `publishedAt`, `reviewDueAt`; zero scraping of commercial banks; AI-generated content cannot self-publish; ~800 MCQs is a quality-gated beta target. |
| **Assumptions** | Initial beta content will be authored/curated in English with clear Pakistani context; human SME reviewers will verify questions prior to Closed Beta pack compilation. |
| **Recommendations** | Use normalized stem SHA-256 + similarity checks in bulk import; mandate distractor rationale inside explanations; enforce auto-quarantine on repeated user error reports. |
| **Unresolved** | Exact hiring/workflow model for SME reviewers (in-house editors vs contracted subject specialists); whether Phase 1/2 bundled seed contains ~100–150 sample verified questions for early engineering/UX testing. |
| **Risks** | Editorial bottleneck delaying the 800-MCQ beta target; stale Current Affairs damaging user trust (mitigated by strict `reviewDueAt` expiry and prominent `lastVerifiedAt` badges). |
