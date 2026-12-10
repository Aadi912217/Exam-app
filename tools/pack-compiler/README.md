# CadrePrep Offline Content Pack Compiler

This CLI utility validates verified editorial question packs and mock blueprints against `app/src/main/assets/seed/catalog_seed_v1.json`, produces deterministic `.json.gz` offline bundles under `hosting/public/packs/`, computes SHA-256 checksums and compressed/uncompressed byte sizes, protects published version files from silent overwrite, and maintains `hosting/public/packs/catalog_manifest.json` with rollback version history.

## Rules Enforced
1. Only `packTier == "PRODUCTION"` packs are eligible for public compilation.
2. Every question must have `verificationStatus == "VERIFIED"` and `publicationStatus == "PUBLISHED"`.
3. Unreviewed AI drafts (`isAiDraft == true && !aiReviewedByHuman`), draft/retired/flagged items, duplicate stems, invalid subject/topic/exam foreign keys, and Current Affairs questions missing temporal dates are strictly rejected.
4. Mock blueprints require valid section counts matching `totalQuestions`, verified subject/topic/exam filters, and HTTPS official sources when marked as official patterns.
5. Existing versioned archives (`<packId>_v<version>.json.gz`) cannot be overwritten unless `--force` is explicitly provided.
6. All download URLs must use `https://`.

## Example Usage
```bash
python3 tools/pack-compiler/compile_pack.py \
  --catalog app/src/main/assets/seed/catalog_seed_v1.json \
  --source path/to/verified_pack_v1.json \
  --base-url https://gen-lang-client-0115949129.web.app/packs \
  --title "Pakistan Studies Core Pack" \
  --description "Verified Pakistan Studies MCQs for FPSC and PPSC preparation." \
  --min-app-version 1 \
  --source-revision 1 \
  --changelog "Initial verified release"
```

## Rollback Usage
```bash
python3 tools/pack-compiler/compile_pack.py \
  --manifest hosting/public/packs/catalog_manifest.json \
  --rollback-pack-id pack_pak_studies \
  --rollback-version 1
```

## Run Tests
```bash
python3 -m unittest discover -s tools/pack-compiler -p "test_*.py"
```
