# Security Summary

**Reviewed Files**: 22 *(Android security, backup, pack downloader, AI sanitization/reporting, R8/Proguard, Firestore security rules, Admin CMS, CLI scripts, Python compiler, and Hosting legal pages)*  
**Issues Resolved**: 5

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Unredacted Phone Numbers in AI Prompts & Reports | `app/src/main/java/com/azanahmed/cadreprep/feature/ai/data/AiPrivacySanitizer.kt` | 47 | Phone redaction pattern omitted the leading `3` after `+92`, allowing international-format Pakistani mobile numbers (`+92300-1234567`) to bypass scrubbing. | High | Fixed | Updated pattern to `(?:\+92[-\s]?3\d{2}\|03\d{2})[-\s]?\d{7}\b` and verified against all formats in unit tests. |
| Release Logging Exposure | `app/src/main/java/com/azanahmed/cadreprep/core/firebase/FirestoreErrorHandler.kt` | 53 | Sync errors logged detailed JSON strings containing Firestore document paths and raw exception messages in both debug and release builds. | Medium | Fixed | Restricted structured JSON error details to `BuildConfig.DEBUG`; release builds log only operation type, status code, and signed-in flag. |
| Device Backup Scope | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml` | Manifest 9–11 | OS cloud backup and device transfer lacked explicit exclusions for Room databases, DataStore preferences, and downloaded packs. | Medium | Fixed | Disabled `android:allowBackup="false"` and explicitly excluded `database`, `sharedpref`, `datastore`, and `content_packs` domains. |
| Content Pack Path & Size Bounds | `app/src/main/java/com/azanahmed/cadreprep/feature/packs/data/PackDownloadManager.kt` | 50–120 | Pack downloads needed strict pack-ID validation, path confinement inside private storage, and decompressed payload size limits against oversized or malformed archives. | Medium | Fixed | Added `PACK_ID_REGEX`, canonical destination confinement inside `filesDir/content_packs`, 25 MB compressed / 50 MB decompressed limits, HTTPS enforcement, and SHA-256 verification. |
| Missing Negative Security Rule Coverage | `firestore.test.js` | 1003–1131 | Firestore rules needed automated proof against forged audit `actorRole`, moderator write escalation, HTTP pack URLs, out-of-range user preferences, and question report tampering. | Medium | Fixed | Verified existing strict rules with a dedicated emulator regression test (`13/13` passing against Firestore emulator). |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Per-User Data Isolation & Admin RBAC | `firestore.rules` | Requires matching signed-in UID for `/users/{uid}/...`, enforces read-only `/entitlements` and `/subscriptions`, blocks unreviewed AI drafts, enforces `authorUid != reviewerUid`, and restricts moderation reads to role-claimed accounts. |
| AI Privacy & Consent Gate | `AiConsentModal.kt`, `AiPrivacySanitizer.kt`, `AiOutputReportGateway.kt`, `MockRunnerScreen.kt` | Requires explicit consent before any AI call, excludes active timed mocks, scrubs emails/CNICs/phone numbers, avoids attaching raw chat history or user identity to `ai_output_reports`, and isolates saved artifacts locally in Room. |
| Keyless Cloud & App Check Attestation | `AppCheckInitializer.kt`, `FirebaseAiTutorGateway.kt`, `app/build.gradle.kts` | Uses Firebase project configuration and Firebase App Check (`PlayIntegrity` / `reCAPTCHA` in release builds; `Debug` provider in debug builds) with zero hardcoded secret API keys in Kotlin source. |
| Release Isolation & Binary Hardening | `app/build.gradle.kts`, `app/proguard-rules.pro` | Enables R8 code shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`), verifies release assets omit debug sample MCQs and `/admin/`, and ships 16 KB ELF-aligned native binaries (`0x4000`). |

---

## PoC Verification

### 1. International Pakistani Mobile Number PII Scrubbing Bypass
#### Summary
| Field | Value |
|---|---|
| Issue Type | Insufficient Input Redaction Before AI Prompt & Local Report Persistence |
| Impact | High |
| Affected File | `app/src/main/java/com/azanahmed/cadreprep/feature/ai/data/AiPrivacySanitizer.kt:47` |
| Test Scenario | User enters `"Please call +92300-1234567 or 03001234567 and CNIC 35202-1234567-1 via ahmad@example.com"` into AI follow-up input or AI output report note. |

#### How It Was Fixed
Updated `phoneRegex` in `AiPrivacySanitizer` to match optional `+92` country code followed by `3\d{2}` and 7 subscriber digits alongside local `03\d{2}` numbers before any string reaches Firebase AI Logic or Room `ai_output_reports`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Input arrives at `AiPrivacySanitizer.sanitizeUserInput(raw)` from `AiTutorRepository.submitAiOutputReport` or prompt builder. | Input trimmed and bounded to `500` characters (`MAX_FOLLOW_UP_CHARS`). |
| 2 | Passes sequentially through `emailRegex`, `cnicRegex`, `phoneRegex` (`AiPrivacySanitizer.kt:45-55`), and control-char filter. | `ahmad@example.com`, `35202-1234567-1`, `+92300-1234567`, and `03001234567` are replaced with `[redacted-email]`, `[redacted-id]`, and `[redacted-phone]`. |
| 3 | Redacted string is stored in `AiOutputReportEntity.sanitizedNote` / sent in minimized prompt context. | **Handled Safely** — Verified by `Phase8SecurityAndPrivacyTest`. |

#### Conclusion
**Fix Verified** — Both domestic `03XX` and international `+923XX` Pakistani mobile numbers, CNICs, and emails are reliably redacted before storage or remote AI transmission.

---

### 2. Crafted Content Pack ID / Path Traversal & HTTP Downgrade Attempt
#### Summary
| Field | Value |
|---|---|
| Issue Type | Path Confinement & Transport Validation on Downloaded Archives |
| Impact | High |
| Affected File | `app/src/main/java/com/azanahmed/cadreprep/feature/packs/data/PackDownloadManager.kt:50-120` |
| Test Scenario | Malicious manifest triggers `downloadPack(packId = "../../evil", version = 1, downloadUrl = "http://insecure.example/pack.json.gz", ...)` or a pack whose decompressed JSON exceeds 50 MB. |

#### How It Was Fixed
Added strict allowlist validation (`PACK_ID_REGEX`), canonical directory boundary verification against `filesDir/content_packs`, HTTPS-only scheme check, and compressed (`25 MB`) / decompressed (`50 MB`) byte caps alongside streaming SHA-256 verification.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Crafted request enters `OkHttpPackDownloader.downloadPack(...)` (`PackDownloadManager.kt:49`). | Checked against `PACK_ID_REGEX` (`^[a-z0-9][a-z0-9_-]{1,63}$`), `version >= 1`, and `downloadUrl.startsWith("https://")`. |
| 2 | Target and `.tmp` file paths pass through `resolveConfinedPackFile(...)` comparing canonical paths with `packsDir.canonicalPath + File.separator`. | Any traversal path outside `filesDir/content_packs` fails closed before network/disk write. |
| 3 | GZIP decompression (`readDecompressedPackJson`) caps decoded bytes at `50 * 1024 * 1024`. | **Handled Safely** — Rejected before exhausting memory; verified by `Phase8SecurityAndPrivacyTest`. |

#### Conclusion
**Fix Verified** — Crafted pack identifiers, path traversal targets, insecure HTTP URLs, mismatched checksums, and oversized GZIP payloads are cleanly rejected before Room import.

---

### 3. Firestore Rules Role Escalation & Audit Forgery Attempt
#### Summary
| Field | Value |
|---|---|
| Issue Type | Privilege Escalation & Audit Metadata Integrity Check |
| Impact | High |
| Affected File | `firestore.rules` (verified in `firestore.test.js:1003-1131`) |
| Test Scenario | `CONTENT_EDITOR` writes an `adminAuditLogs` document claiming `actorRole: "SUPER_ADMIN"`; `REPORT_MODERATOR` attempts publishing `contentPacks`; `SUPER_ADMIN` attempts publishing a non-HTTPS `http://` pack URL; authenticated candidate sets `dailyQuestionTarget: 4` or `201` or modifies a submitted `questionReport`. |

#### How It Was Fixed
Verified `firestore.rules` validates exact token claim equality (`actorRole == request.auth.token.adminRole`), restricts `contentPacks` to `CONTENT_REVIEWER` / `SUPER_ADMIN` with `https://` URL matching, bounds user targets (`5..200`), and locks `questionReports` immutability on critical fields.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Each forged write arrives at Firestore Security Rules evaluator against emulator (`127.0.0.1:8085`). | Evaluator inspects token claims (`admin`, `adminRole`) and document payload constraints. |
| 2 | Claims mismatch, unauthorized moderator role, non-`https://` URL, out-of-range integer (`<5` / `>200`), and `createdAtEpochMs` tamper fail rule predicates. | Emulator rejects every malicious request with `7 PERMISSION_DENIED`. |
| 3 | Test suite verifies all denials cleanly (`ok 13` in `firestore.test.js`). | **Handled Safely** — `13/13` Firestore emulator tests pass. |

#### Conclusion
**Fix Verified** — Firestore rules consistently reject privilege forgery, insecure pack URLs, invalid preference bounds, and report tampering across roles.
