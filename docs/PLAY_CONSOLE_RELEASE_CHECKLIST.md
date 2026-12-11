# Google Play Console Release Checklist — CadrePrep (Phase 8C)

**Product:** CadrePrep (`com.azanahmed.cadreprep`)  
**Build Target:** `compileSdk = 36` (Android 16, `minorApiLevel = 1`), `targetSdk = 36`, `minSdk = 24`

---

## 1. Technical Binary & Play Compliance Checks

| Check Item | Verification Result / Value | Status |
|---|---|---|
| **App Title Length (`app_name`)** | `CadrePrep` (`9` characters <= `30`-char limit; zero emojis, zero ALL CAPS, zero `"Free"`/`"Best"`/`"#1"` buzzwords) | `VERIFIED` |
| **Mandatory Non-Affiliation Notice** | Present in Onboarding, Examination Directory header, Mock Hub, Settings About, Legal dialogs, Privacy Policy, and Terms of Service | `VERIFIED` |
| **Custom Adaptive Launcher Icon** | `ic_launcher` / `ic_launcher_round` custom XML + bitmap drawables (no default Android robot; no official government seals) | `VERIFIED` |
| **Target SDK & Compile SDK** | `compileSdk = 36 (minorApiLevel = 1)`, `targetSdk = 36`, `minSdk = 24` in `app/build.gradle.kts` | `VERIFIED` |
| **R8 Code Shrinking & Resource Shrinking** | `isMinifyEnabled = true`, `isShrinkResources = true`, scoped `proguard-rules.pro` (`mapping.txt` generated at `app/build/outputs/mapping/release/mapping.txt`) | `VERIFIED` |
| **16 KB ELF Page-Size Alignment (Android 15/16 Gate)** | Inspected all **8** `.so` files in `app/build/intermediates/merged_native_libs/release/` (`libandroidx.graphics.path.so` & `libdatastore_shared_counter.so` across `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`): every `PT_LOAD` segment reports `p_align = 0x4000` (`>= 16 KB`) | `VERIFIED` |
| **Edge-to-Edge & Predictive Back** | `enableEdgeToEdge()`, `Scaffold` `WindowInsets` padding, and `BackHandler` confirmation on active Practice & Mock runners | `VERIFIED` |
| **Minimum Touch Targets (`>= 48.dp`)** | Verified interactive buttons/rows across Settings Legal controls, Mock Runner, Practice Runner, and `AiReportOutputDialog` (`assertHeightIsAtLeast(48.dp)`) | `VERIFIED` |
| **Manifest Least-Privilege Permissions** | Strictly `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE`. Zero storage (`READ_MEDIA_*` / `READ_EXTERNAL_STORAGE`), zero location, zero camera, zero microphone | `VERIFIED` |
| **System Integrity (Zero DCL)** | Downloadable `contentPacks` deserialize strict JSON schemas via `kotlinx.serialization`; zero `.dex`/`.jar`/`.so` runtime code loading | `VERIFIED` |
| **Device Backup Exclusion** | `android:allowBackup="false"`, `backup_rules.xml`, and `data_extraction_rules.xml` exclude `database`, `sharedpref`, `datastore`, `content_packs` | `VERIFIED` |
| **Release Asset Isolation** | `:app:mergeReleaseAssets` contains strictly `seed/catalog_seed_v1.json` (zero `dev_questions_pack_v1.json`, zero `/admin/`) | `VERIFIED` |

---

## 2. Play Console Console-Side Declarations & Gatekeeping

| Play Console Section | Required Declaration for Phase 8 Closed Beta | Status |
|---|---|---|
| **App Access** | App usable offline in Guest Mode without login; optional Google Sign-In reviewer account instructions provided only if testing cloud sync `[OWNER INPUT REQUIRED: Optional Test Google Account Credentials if Needed]` | `MANUAL ACTION REQUIRED` |
| **Ads Declaration** | Select **"No, my app does not contain ads"** (zero `play-services-ads` SDK and `AdPolicy.DEFAULT_ADS_ENABLED = false` in Phase 8 Closed Beta; re-declare before Phase 7C) | `DISABLED BY DESIGN` |
| **In-App Purchases / Billing** | No active paid Play Billing products (`PlayBillingGateway(billingFeatureEnabled = false)`); wait until Phase 7C before enabling SKU sales | `DISABLED BY DESIGN` |
| **Data Safety Form** | Enter exact responses from `docs/DATA_SAFETY_WORKSHEET.md` | `MANUAL ACTION REQUIRED` |
| **Privacy Policy URL & Account Deletion URL** | Deploy `/hosting/public/` and paste live HTTPS URLs (`/privacy-policy/` and `/account-deletion/`) into Play Console | `MANUAL ACTION REQUIRED` |
| **Government Apps Declaration** | Select **No** (CadrePrep is an independent educational study app and must NEVER claim government authorization) + ensure Store Listing carries the non-affiliation disclaimer prominently | `MANUAL ACTION REQUIRED` |
| **Content Rating (IARC)** | Complete questionnaire honestly (Reference/Education; user-generated AI interaction strictly optional & moderated/reported; no real-money gambling/ads) | `MANUAL ACTION REQUIRED` |
| **Signed Release AAB + R8 Mapping** | Build signed `:app:bundleRelease` with external upload keystore (`my-upload-key.jks`), upload AAB + `mapping.txt` to Play Console Closed Testing track | `MANUAL ACTION REQUIRED` |
| **Store Listing Graphics & Screenshots** | App screenshots showing real UI (no unverified claims, no official government logos/seals) — `[OWNER INPUT REQUIRED: High-Res Store Screenshots & Feature Graphic]` | `MANUAL ACTION REQUIRED` |
| **Personal Account Closed Testing Rule** | Recruit `>= 12` opted-in closed testers for `>= 14` continuous days prior to Production release application | `MANUAL ACTION REQUIRED` |
