# CadrePrep Offline Content Pack Compiler

This CLI utility validates verified editorial question packs against `app/src/main/assets/seed/catalog_seed_v1.json`, produces `.json.gz` offline bundles under `hosting/public/packs/`, computes SHA-256 checksums, and updates `hosting/public/packs/catalog_manifest.json`.

## Rules Enforced
1. Only `packTier == "PRODUCTION"` packs are eligible for public compilation.
2. Every question must have `verificationStatus == "VERIFIED"` and `publicationStatus == "PUBLISHED"`.
3. Development, unverified, draft, duplicate stem, invalid subject/topic/exam FK, and incomplete temporal Current Affairs items are strictly rejected.
4. All download URLs must use `https://`.

## Example Usage
```bash
python3 tools/pack-compiler/compile_pack.py \
  --catalog app/src/main/assets/seed/catalog_seed_v1.json \
  --source path/to/verified_pack_v1.json \
  --base-url https://gen-lang-client-0115949129.web.app/packs \
  --title "Pakistan Studies Core Pack" \
  --description "Verified Pakistan Studies MCQs for FPSC and PPSC preparation."
```
