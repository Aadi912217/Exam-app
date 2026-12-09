# Firebase Setup & Operations Guide — CadrePrep

**Product:** CadrePrep (*"Prepare with purpose."*)  
**Application ID / Namespace:** `com.azanahmed.cadreprep`  
**Firebase Project ID (Provisioned):** `gen-lang-client-0115949129`  
**Named Firestore Database ID:** `ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb`  
**Billing / Plan Target:** Firebase **Spark (Free)** Plan — no Cloud Functions, no Cloud Storage bucket, and no Blaze-only services required.

---

## 1. Local Configuration Files

| File | Purpose | Notes |
|---|---|---|
| `app/google-services.json` | Firebase Android client config (`project_id`, `mobilesdk_app_id`, OAuth clients, `certificate_hash`) | Generated via AI Studio Firebase provisioning for `com.azanahmed.cadreprep` |
| `app/src/main/res/values/firebase_applet_config.xml` | Stores `firestore_database_id` (`ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb`) | Consumed via `R.string.firestore_database_id` in `FirebaseEnvironment.kt` |
| `firebase.json` | Named Firestore database rules/index mapping, emulator port `8085`, and Hosting cache headers for `/packs/**` | `singleProjectMode: true` |
| `firestore.rules` | Zero-trust owner-scoped Firestore rules + read-only public `contentPacks` / `contentVersions` | Validated by `firestore.test.js` |
| `firestore.indexes.json` | Composite index definitions for incremental timestamp pulls (`updatedAtEpochMs`) | Deployed alongside `firestore.rules` |
| `.env.example` | Secrets Gradle Plugin template | `GEMINI_API_KEY` remains commented out; no committed API keys |

---

## 2. Signing Fingerprints & Google Sign-In Setup

Credential Manager (`GetSignInWithGoogleOption`) + Firebase Authentication requires Android OAuth client registrations matching each keystore's SHA-1/SHA-256 fingerprints:

1. **Debug Keystore (`debug.keystore`)**
   - Verify fingerprints locally:
     ```bash
     keytool -list -v -keystore debug.keystore -alias androiddebugkey -storepass android -keypass android
     ```
   - Current verified `debug.keystore` SHA-1: `A6:F2:F0:86:15:91:86:3F:92:00:B4:C9:57:E3:80:B3:BF:A9:EC:5F` (`a6f2f0861591863f9200b4c957e380b3bfa9ec5f`).
   - Current verified `debug.keystore` SHA-256: `AA:19:DA:3F:2F:48:19:23:12:DA:15:C1:A2:02:8E:9C:0C:99:AD:59:88:AB:34:D6:EC:C0:5D:61:A6:17:0E:F9`.
   - Ensure `default_web_client_id` generated from `google-services.json` belongs to the matching **Web application** OAuth client in the same GCP/Firebase project.
2. **Release / Play App Signing**
   - Before distributing a release AAB/APK, register both your upload keystore and **Google Play App Signing** SHA-1 and SHA-256 certificates in **Firebase Console -> Project Settings -> Your apps (`com.azanahmed.cadreprep`)**.
   - Re-download the updated `app/google-services.json` if new OAuth clients are added.

---

## 3. Firebase Authentication Policy

- **Allowed Provider:** **Google Sign-In only** via Android Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) -> `GoogleAuthProvider.getCredential(idToken, null)` -> `FirebaseAuth.getInstance(app).signInWithCredential(...)`.
- **Prohibited Auth Methods:** `signInAnonymously()` and email/password sign-in are disabled/prohibited.
- **Guest Mode:** Unauthenticated candidates run 100% locally under `OwnerScope.GUEST_OWNER_ID` (`"guest_local"`). No remote Firebase Auth session is created for guests.
- **Account Deletion:** Triggers interactive Google re-authentication first, deletes all private Firestore subcollections + `/users/{uid}`, deletes the Firebase Auth user, purges local Room records for `firebase:{uid}`, and switches back to Guest Mode.

---

## 4. Named Firestore Database Usage

`FirebaseEnvironment` strictly binds Firestore to the named database ID:

```kotlin
FirebaseFirestore.getInstance(app, dbId)
```

where `dbId = getString(R.string.firestore_database_id)`. Parameterless `FirebaseFirestore.getInstance()` is forbidden to prevent accidental writes to `(default)`.

---

## 5. Firebase App Check

- **Debug builds (`BuildConfig.DEBUG == true`):** Install `DebugAppCheckProviderFactory` (with support for `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra persistence via `SharedPreferences.commit()`). Register any emulator/device debug UUID under **Firebase Console -> App Check -> Apps -> Manage debug tokens**.
- **Release builds (`BuildConfig.DEBUG == false`):** Install `PlayIntegrityAppCheckProviderFactory` (ensure Google Play Integrity API is linked to the GCP project and release SHA-256 certificates are registered).

---

## 6. Firestore Rules Deployment & Local Emulator Testing

Run the mandatory Firestore Security Rules test suite against the local emulator:

```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

Deploy rules and indexes to the named database when updating rules:

```bash
firebase deploy --only firestore:rules,firestore:indexes
```

---

## 7. Static Content Pack Distribution (Firebase Hosting / Spark Plan)

To avoid Cloud Storage (Blaze) costs, verified `.json.gz` packs and `catalog_manifest.json` are served statically from `hosting/public/packs/`:

1. Compile verified production packs:
   ```bash
   python3 tools/pack-compiler/compile_pack.py \
     --catalog app/src/main/assets/seed/catalog_seed_v1.json \
     --source path/to/verified_pack.json \
     --base-url https://gen-lang-client-0115949129.web.app/packs \
     --title "Pack Title" \
     --description "Pack summary"
   ```
2. Deploy static pack files via Firebase Hosting:
   ```bash
   firebase deploy --only hosting
   ```
3. Only HTTPS URLs and SHA-256-verified `.json.gz` archives marked `VERIFIED` + `PUBLISHED` (`packTier == "PRODUCTION"`) are accepted by the compiler and Android `PackInstaller`.
