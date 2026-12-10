# Content Authoring, Pack Compilation & Publishing Runbook — CadrePrep

**Document Status:** Implemented & Tested (Phase 7A)  
**Compiler Tool:** `/tools/pack-compiler/compile_pack.py` (`3/3` unittest checks passing)  
**Static Pack Output:** `/hosting/public/packs/` (Spark Firebase Hosting CDN)

---

## 1. End-to-End Editorial Workflow

1. **Author (`CONTENT_EDITOR` / `CONTENT_REVIEWER` / `SUPER_ADMIN`):**
   - Create individual questions or bulk JSON imports inside `/admin/` -> `QuestionsSection`.
   - Verify duplicate warnings (`SHA-256` normalized stem + Jaccard token overlap), citation fields (`sourceTitle`, `sourceReference`), and Current Affairs dates (`effectiveDateEpochMs`, `publishedAtEpochMs`, `reviewDueAtEpochMs`).
   - Submit candidate item to `UNDER_REVIEW` (still `UNPUBLISHED`).
2. **Independent SME Review (`CONTENT_REVIEWER` / `SUPER_ADMIN` with `uid != authorUid`):**
   - Independently validate stem clarity, 4 options, `correctOptionId`, distractor rationale, taxonomy mapping, and official references.
   - If `isAiDraft == true`, verify factual accuracy and explicitly confirm `aiReviewedByHuman = true`.
   - Approve to `VERIFIED` and mark `PUBLISHED` (appends immutable `editorialQuestionRevisions` + `adminAuditLogs`).
3. **Export Verified Production Bundle JSON:**
   - Export `VERIFIED + PUBLISHED` items + verified `MockBlueprints` JSON with `packTier: "PRODUCTION"`.

---

## 2. Deterministic Pack Compilation (`compile_pack.py`)

Run the compiler against the canonical `catalog_seed_v1.json`:

```bash
python3 tools/pack-compiler/compile_pack.py \
  --catalog app/src/main/assets/seed/catalog_seed_v1.json \
  --source path/to/verified_pack_v1.json \
  --base-url https://gen-lang-client-0115949129.web.app/packs \
  --title "Pakistan Studies Core Pack" \
  --description "Verified Pakistan Studies MCQs for FPSC and PPSC preparation." \
  --min-app-version 1 \
  --source-revision 1 \
  --changelog "Initial verified editorial release"
```

### Automated Compiler Safety Gates
- Rejects any pack unless `packTier == "PRODUCTION"`.
- Rejects any question lacking `verificationStatus == "VERIFIED"` and `publicationStatus == "PUBLISHED"`.
- Rejects unreviewed AI drafts (`isAiDraft == true && !aiReviewedByHuman`), invalid `subjectId`/`topicId`/`examId` foreign keys, duplicate stems, and Current Affairs entries missing temporal dates.
- Validates mock blueprint sections (`sum(section.questionCount) == totalQuestions`) and HTTPS official source URLs.
- Emits deterministic `.json.gz` (mtime `0`), computes `sha256`, `sizeBytes`, and `uncompressedSizeBytes`, refuses silent overwrite of existing `<packId>_v<version>.json.gz` unless `--force` is passed, and records full `versionHistory` in `hosting/public/packs/catalog_manifest.json`.

---

## 3. Firebase Hosting Deployment & Firestore Descriptor Update *(Manual Action Required per Release)*

1. Deploy the static `.json.gz` bundle and `catalog_manifest.json` to Firebase Hosting:
   ```bash
   firebase deploy --only hosting
   ```
2. Verify the HTTPS `.json.gz` URL responds with `200 OK` and matches the SHA-256 checksum printed by `compile_pack.py`.
3. Update `contentPacks/{packId}` and `contentVersions/{packId}_v{version}` in Firestore (from `/admin/` Pack Publishing panel or authorized reviewer session; never delete historical descriptors).

---

## 4. Instant Rollback Procedure

If a published pack introduces a faulty question or checksum regression:

1. Roll back `catalog_manifest.json` locally using the built-in compiler command:
   ```bash
   python3 tools/pack-compiler/compile_pack.py \
     --manifest hosting/public/packs/catalog_manifest.json \
     --rollback-pack-id <PACK_ID> \
     --rollback-version <PREVIOUS_VERSION>
   ```
2. Re-deploy Firebase Hosting (`firebase deploy --only hosting`) and update the Firestore `contentPacks/{packId}` descriptor (`latestVersion`, `downloadUrl`, `sha256`) to the prior known-good version while marking the defective version `packStatus = "ROLLED_BACK"`.
3. Existing user bookmarks, attempt events, and analytics in Room remain intact across pack updates/rollbacks.
