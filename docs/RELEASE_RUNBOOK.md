# Release Engineering & Rollback Runbook — CadrePrep (Phase 8C)

**Application ID:** `com.azanahmed.cadreprep`  
**Version Baseline in `app/build.gradle.kts`:** `versionCode = 1`, `versionName = "1.0"` *(increment cleanly on each Play Console upload `[OWNER INPUT REQUIRED]`)*

---

## 1. Pre-Release Automated Verification Commands

Execute every command cleanly from the repository root before building a signed AAB:

```bash
# 1. Android Debug & Robolectric Unit/UI Test Suite
./gradlew :app:testDebugUnitTest --console=plain

# 2. Release Kotlin Compilation, Lint, Assets Isolation & Native Libs
./gradlew :app:compileReleaseKotlin :app:lintDebug :app:mergeReleaseAssets :app:mergeReleaseNativeLibs --console=plain

# 3. Release R8 Minification & Resource Shrinking
./gradlew :app:minifyReleaseWithR8 --console=plain

# 4. Verify zero dev question pack leaked into release assets
find app/build/intermediates/assets/release -type f

# 5. Firestore Rules Security Regression Suite (Emulator)
firebase emulators:exec --only firestore "node --test firestore.test.js"

# 6. Internal Admin CMS, CLI & Content Pack Compiler Checks
npm --prefix admin run typecheck && npm --prefix admin run lint && npm --prefix admin run test && npm --prefix admin run build
node --test scripts/admin/test/admin-cli.test.mjs
python3 -m unittest discover -s tools/pack-compiler -p "test_*.py" -v
```

---

## 2. Building Signed Release AAB & Uploading

1. **Provision External Upload Keystore (`MANUAL ACTION REQUIRED`):**
   - Never commit `.jks` keystores or passwords into the repository.
   - Configure environment variables before Gradle invocation:
     ```bash
     export KEYSTORE_PATH=/secure/path/to/my-upload-key.jks
     export STORE_PASSWORD=...
     export KEY_PASSWORD=...
     ```
2. **Build Release Bundle (`.aab`):**
   ```bash
   ./gradlew :app:bundleRelease --console=plain
   ```
   - Emits signed `.aab` at `app/build/outputs/bundle/release/app-release.aab`.
   - Emits R8 deobfuscation mapping at `app/build/outputs/mapping/release/mapping.txt` (**upload both** to Google Play Console for release crash symbolication).
3. **Verify Play Integrity / App Check Release SHA-256 Fingerprints:**
   - Ensure the Google Play App Signing certificate SHA-256 and upload key SHA-256 are registered in Firebase Console -> App Check (Play Integrity) and Authentication -> OAuth SHA fingerprints.

---

## 3. Hosting, Firestore & Content Pack Deployment (`MANUAL ACTION REQUIRED`)

Before inviting external beta testers:
1. Replace all `[OWNER INPUT REQUIRED: ...]` tokens inside `/hosting/public/index.html`, `/hosting/public/privacy-policy/index.html`, `/hosting/public/terms-of-service/index.html`, and `/hosting/public/account-deletion/index.html`.
2. Deploy Firestore rules, indexes, and static legal/pack hosting cleanly:
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes,hosting
   ```
3. Compile verified MCQs/blueprints via `tools/pack-compiler/compile_pack.py` and confirm SHA-256 integrity matches `hosting/public/packs/catalog_manifest.json` + Firestore `contentPacks`.

---

## 4. Incident & Rollback Procedures

| Scenario | Rollback / Mitigation Action |
|---|---|
| **Defective Android Release Build** | Halt Play Console rollout percentage immediately (`0%`); increment `versionCode` in `app/build.gradle.kts`, patch, re-run full verification matrix, and promote fixed AAB. |
| **Defective Content Pack Published** | Run `python3 tools/pack-compiler/compile_pack.py --rollback-pack-id <packId> --rollback-version <prevVersion>` to restore prior verified `catalog_manifest.json` pointer, re-deploy Hosting, and update Firestore `contentPacks`. |
| **Bad MCQ Reported by Beta Testers** | In `/admin/` Moderation & Triage (`REPORT_MODERATOR` / `CONTENT_REVIEWER`), transition question to `FLAGGED` or `RETIRED` and publish a patched pack version (`RoomQuestionRepository` immediately stops serving `FLAGGED`/`RETIRED` items after pack sync). |
| **AI Quality / Safety Incident** | Disable feature flag remotely or instruct testers to turn off AI in Settings while auditing `ai_output_reports` behavior / model prompts; update prompt/sanitization rules cleanly. |
