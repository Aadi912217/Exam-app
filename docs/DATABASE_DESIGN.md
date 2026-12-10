# Database Design Specification — CadrePrep

**Document Status:** Phase 7B Live Room v6 Schema (`CadrePrepDatabase`, `39` Tables, `1.json`..`6.json` Exported) & Phase 7A/7B Firestore Cloud Layer  
**Scope:** Local Room SQLite Schema (Offline Source of Truth), Cloud Firestore Schema (Named Database `R.string.firestore_database_id`), DataStore Preferences, and Sync Ownership

---

## 1. Architectural Principles

1. **Dual-Layer Design (Room + Firestore):**
   - **Room (SQLite) — Live at `CadrePrepDatabase` v6 (`39` tables, non-destructive `MIGRATION_1_2` through `MIGRATION_5_6`, `identityHash = 3f064b5adfaef0ea8be3e63a347b0441`):**
     - *Phase 2 (`version = 1`, `1.json`, 20 tables):* Catalog taxonomy (`examination_authorities`, `authority_sources`, `exams`, `exam_focus_areas`, `subjects`, `topics`, `exam_configurations`, `syllabi`, `syllabus_entries`), normalized question bank (`questions`, `question_options`, `question_exam_links`), practice state & answers (`practice_sessions`, `practice_session_subject_filters`, `practice_session_questions`, `practice_answers`), candidate interactions (`bookmarks`, `question_reports_outbox` / `question_reports`), and seed/pack audit metadata (`seed_metadata`, `installed_content_metadata`).
     - *Phase 3 (`version = 2`, `2.json`, +7 tables):* Mock blueprints & immutable attempt snapshots (`mock_blueprints`, `mock_blueprint_sources`, `mock_sections`, `mock_exam_attempts`, `mock_attempt_sections`, `mock_attempt_questions`, `mock_attempt_answers`).
     - *Phase 4 (`version = 3`, `3.json`, +4 tables & `practice_sessions.challenge_date_key`):* Immutable chronological attempt ledger (`question_attempt_events`), reduced per-question mastery & revision state (`user_progress`), PKT daily challenge headers (`daily_challenges`), and deterministic daily challenge question lists (`daily_challenge_questions`).
     - *Phase 5 (`version = 4`, `4.json`, +6 tables & multi-owner scoping):* Owner-isolated workspaces (`local_account_profiles`, `account_preferences`, `pending_sync_ops`, `sync_state`, `content_packs`, `question_snapshots`), with `owner_id` scoping (`guest_local` vs `firebase:{uid}`) across user tables.
     - *Phase 6 (`version = 5`, `5.json`, +1 local-only table):* Saved AI study plans & topic study notes (`ai_saved_learning_artifacts`, `idx_asla_owner_type_updated`) scoped by `owner_id` — strictly local to Room and excluded from `pending_sync_ops` / Firestore sync.
     - *Phase 7B (`version = 6`, `6.json`, +1 local entitlement cache table):* Read-only server-verified entitlement cache (`user_entitlements_cache`, PK `(owner_id, entitlement_id)`, indexes `idx_uec_owner` & `idx_uec_owner_status`) synced downward from Firestore `/users/{userId}/entitlements` (or `/subscriptions`) and purged by `OwnerDataDao.deleteEntitlementsForOwner(ownerId)`.
   - **Cloud Firestore (Phase 5–7B):** Stores user account/sync state under `/users/{userId}/...`, owner-read-only `/users/{userId}/entitlements/{id}` & `/subscriptions/{id}`, Admin CMS editorial collections (`editorialAuthorities`, `editorialExams`, `editorialSubjects`, `editorialTopics`, `editorialSyllabi`, `editorialQuestions`, `editorialMockBlueprints`, `editorialQuestionRevisions`, `editorialReportTriage`, `adminAuditLogs`), lightweight published `contentPacks`/`contentVersions`, and candidate-submitted `questionReports` on the named database (`R.string.firestore_database_id`).
   - **Why `questions` are NOT fetched 1-by-1 from Firestore by mobile clients:** Storing 800–20,000 MCQs as individual Firestore reads per user install would multiply read billing linearly. Instead, `questions` live in Firestore/Admin CMS as the **authoring/publishing source of truth**, are compiled into versioned `.json.gz` `contentPacks`, and are imported atomically into Room on the client.
2. **Firestore Type-Safety & Rules Parity Conventions:**
   - All Firestore writes use `FieldValue.serverTimestamp()` for server audit timestamps (`createdAt`, `updatedAt`) alongside `clientUpdatedAtEpochMs` for offline conflict resolution.
   - Avoid `is`-prefixed Kotlin `Boolean` properties in Firestore DTOs (use `deleted`, `completed`, `active`, `verified`, or explicit `@get:PropertyName` + `@PropertyName` annotations).
   - Every Firestore DTO uses `@Keep`, `@IgnoreExtraProperties`, `@DocumentId val id: String = ""`, and default values on all constructor parameters.
   - Strip `null` optional keys before writing maps; never write `"id"` into document payloads if using `@DocumentId`.
3. **Extensible Taxonomy & Duplicate Guard:** Subjects and topics use normalized string IDs (`subjectId`, `topicId`) and a join table (`question_exam_links` in Room) rather than rigid columns, enabling new subjects or authorities without destructive migrations, while `questions.normalized_stem_hash` enforces a unique index preventing duplicate question stems.

---

## 2. Entity Ownership & Relationship Overview

### 2.1 Ownership Domains
| Domain | Entities | Primary Owner / Writer | Client Read/Write Access |
|---|---|---|---|
| **Published Catalog & Content** | `contentPacks`, `contentVersions` (published descriptors), `/packs/*.json.gz` | `CONTENT_REVIEWER` / `SUPER_ADMIN` (`admin == true`) | Public Read; **Reviewer/SuperAdmin-only Write** (`delete: if false`) |
| **Editorial CMS Collections (Phase 7A)** | `editorialAuthorities`, `editorialExams`, `editorialSubjects`, `editorialTopics`, `editorialSyllabi`, `editorialQuestions`, `editorialMockBlueprints`, `editorialQuestionRevisions`, `editorialReportTriage`, `adminAuditLogs` | Admin Console Users (`admin == true` + RBAC `adminRole`) | **Admin-only Read/Write** with `authorUid != reviewerUid` peer-review gate, immutable revisions & audit logs, and AI human-review locks |
| **User-Scoped Sync Data** | `users`, `preferences`, `bookmarks`, `attemptEvents`, `practiceSessions`, `mockAttempts`, `dailyChallenges`, `installedPackStates` | Owning Authenticated User (`request.auth.uid == userId`) | Owner Read/Write (strict schema validation); Guest stored locally in Room under `guest_local` until sign-in merge |
| **User Feedback** | `/users/{userId}/questionReports/{reportId}` (+ `collectionGroup` for moderators) | Owning User (Create) / Moderator (`editorialReportTriage`) | Owner Create/Read/Delete-Own (immutable update); Moderator/Reviewer `collectionGroup('questionReports')` read + triage write |
| **Commercial Entitlements (Phase 7B)** | `/users/{userId}/entitlements/{id}` & `/users/{userId}/subscriptions/{id}` | Backend Billing Verifier (Admin SDK in Phase 7C) | Owner Read-Only (`uid`); **Client `create, update, delete: if false`** (`user_entitlements_cache` locally in Room v6) |

### 2.2 Core Entity Relationships
- `exams` (1) ── (1..N) `examConfigurations` (one exam can have versioned or tier-specific official patterns).
- `exams` (1) ── (1) `syllabi` ── (N) `syllabus_items` referencing `subjects` & `topics`.
- `subjects` (1) ── (N) `topics`.
- `questions` (N) ── (N) `exams` (via `associatedExamIds` / Room `question_exam_map`); `questions` (N) ── (1) `subjects` and (1) `topics`.
- `mockExams` (1) ── (1) `examConfigurations` and ordered `questionIds` (or deterministic blueprint selection rules per section).
- `contentPacks` (1) ── (N) `contentVersions`; each `contentVersion` bundles a snapshot of `questions` + `mockExams` + `exams`/`syllabi` deltas.
- `users` (1) ── (N) `practiceSessions`, `mockExamAttempts`, `bookmarks`, `userProgress`, `studyGoals`, `subscriptions`.

---

## 3. Complete Specification of All 18 Core Collections / Entities

### 3.1 `users`
- **Firestore Path:** `/users/{userId}` | **Room Table:** `user_profiles`
- **Fields:**
  - `userId: String` (Firebase UID or `"guest"` locally)
  - `authProvider: String` (`"GUEST"` | `"GOOGLE"`)
  - `displayName: String`
  - `email: String?` (optional, never collected in Guest mode)
  - `selectedExamIds: List<String>`
  - `primaryExamId: String?`
  - `preferredLanguage: String` (`"en"`)
  - `currentStreakDays: Int`
  - `longestStreakDays: Int`
  - `lastChallengeDateKey: String?` (YYYY-MM-DD in Asia/Karachi PKT)
  - `deletionRequested: Boolean`
  - `createdAt: Timestamp?`, `updatedAt: Timestamp?`, `clientUpdatedAtEpochMs: Long`
- **Rules:** Only `request.auth.uid == userId` can read/create/update; `deletionRequested` triggers backend cleanup; no `role` or `isAdmin` field trusted on client.

### 3.2 `exams`
- **Firestore Path:** `/exams/{examId}` | **Room Table:** `exams`
- **Fields:**
  - `examId: String` (e.g., `"fpsc_inspector_customs"`, `"ppsc_one_paper_general"`)
  - `authorityCode: String` (`"FPSC"`, `"PPSC"`, `"NTS"`, `"ETEA"`, `"KPPSC"`, `"GBTS"`)
  - `authorityName: String`
  - `category: String` (`"FEDERAL"`, `"PROVINCIAL_PUNJAB"`, `"PROVINCIAL_KP"`, `"GILGIT_BALTISTAN"`, `"APTITUDE"`)
  - `title: String`, `jobOrExamType: String` (e.g., `"General Recruitment"`, `"Aptitude Screening"`)
  - `eligibilityNotes: String?` (summary only, non-authoritative)
  - `officialSourceUrl: String` (required authoritative reference URL)
  - `lastVerifiedAtEpochMs: Long`
  - `activeConfigId: String`
  - `activeSyllabusId: String`
  - `publicationStatus: String` (`"PUBLISHED"` | `"ARCHIVED"`)
  - `contentVersion: Int`

### 3.3 `examConfigurations`
- **Firestore Path:** `/examConfigurations/{configId}` | **Room Table:** `exam_configurations`
- **Why Separate:** Supports independent marking schemes and multi-section rules per exam without universal assumptions.
- **Fields:**
  - `configId: String`, `examId: String`
  - `durationMinutes: Int`
  - `totalQuestions: Int`
  - `marksPerCorrect: Double` (e.g., `1.0`)
  - `negativeMarkingEnabled: Boolean`
  - `negativeMarksPerWrong: Double` (e.g., `0.0`, `0.25`, `0.20` — strictly per verified exam)
  - `passingPercentage: Double?` (nullable if not officially fixed)
  - `sectionLockEnabled: Boolean`
  - `sections: List<ExamSectionConfig>` (`sectionId`, `title`, `subjectId`, `questionCount`, `timeLimitMinutes?`, `orderIndex`)
  - `officialSourceUrl: String`, `lastVerifiedAtEpochMs: Long`

### 3.4 `syllabi`
- **Firestore Path:** `/syllabi/{syllabusId}` | **Room Table:** `syllabi` + `syllabus_entries`
- **Fields:**
  - `syllabusId: String`, `examId: String`, `title: String`, `effectiveYear: String?`
  - `entries: List<SyllabusEntry>` (`subjectId`, `topicIds: List<String>`, `weightagePercent: Double?`, `weightageVerified: Boolean`, `notes: String?`)
  - `officialSourceUrl: String`, `lastVerifiedAtEpochMs: Long`

### 3.5 `subjects`
- **Firestore Path:** `/subjects/{subjectId}` | **Room Table:** `subjects`
- **Fields:**
  - `subjectId: String` (e.g., `"pak_studies"`, `"eng_grammar"`, `"basic_math"`, `"current_affairs"`)
  - `name: String`, `description: String`, `iconKey: String`, `displayOrder: Int`
  - `supportsTemporalExpiry: Boolean` (`true` for Current Affairs, `false` otherwise)
  - `active: Boolean`

### 3.6 `topics`
- **Firestore Path:** `/topics/{topicId}` | **Room Table:** `topics`
- **Fields:**
  - `topicId: String`, `subjectId: String`, `name: String`, `description: String`, `displayOrder: Int`, `active: Boolean`

### 3.7 `questions`
- **Firestore Path (Editorial CMS Source):** `/questions/{questionId}` | **Room Table (Runtime):** `questions` + `question_options` + `question_exam_links`
- **Fields:**
  - `questionId: String` (UUID / deterministic slug)
  - `statement: String`
  - `options: List<QuestionOption>` (`optionId: String`, `label: String` ["A".."E"], `text: String`, `orderIndex: Int`)
  - `correctOptionId: String`
  - `explanation: String` (detailed solution + distractor breakdown)
  - `subjectId: String`, `topicId: String`
  - `difficulty: String` (`"EASY"` | `"MEDIUM"` | `"HARD"`)
  - `associatedExamIds: List<String>`
  - `language: String` (`"en"`)
  - `sourceReference: String` (original authoring note or authoritative reference URL)
  - `verificationStatus: String` (`"DRAFT"` | `"UNDER_REVIEW"` | `"VERIFIED"` | `"FLAGGED"` | `"RETIRED"`)
  - `publicationStatus: String` (`"UNPUBLISHED"` | `"PUBLISHED"` | `"ARCHIVED"`)
  - `lastVerifiedAtEpochMs: Long`
  - `contentVersion: Int`
  - `packId: String` (tracks which downloaded pack owns this question)
  - **Current Affairs Lifecycle Fields (nullable for evergreen subjects):**
    - `effectiveDateEpochMs: Long?`
    - `publishedAtEpochMs: Long?`
    - `reviewDueAtEpochMs: Long?`
  - `normalizedStemHash: String` (SHA-256 of normalized text for duplicate detection)
- **Room Indexes:** `index(subjectId, topicId)`, `index(difficulty)`, `index(packId)`, `index(publicationStatus)`.

### 3.8 `questionReports`
- **Firestore Path:** `/questionReports/{reportId}` | **Room Table:** `question_reports_outbox`
- **Fields:**
  - `reportId: String` (client UUID — idempotent)
  - `questionId: String`, `contentVersion: Int`, `packId: String`
  - `userId: String` (`request.auth.uid`)
  - `reason: String` (`"WRONG_ANSWER"`, `"TYPO_GRAMMAR"`, `"OUTDATED_FACT"`, `"AMBIGUOUS_QUESTION"`, `"SYLLABUS_MISMATCH"`, `"OTHER"`)
  - `details: String` (bounded <= 500 chars)
  - `status: String` (`"OPEN"`, `"TRIAGED"`, `"RESOLVED"`, `"DISMISSED"` — client can only create with `"OPEN"`)
  - `createdAt: Timestamp?`
- **Rules:** Authenticated user can create if `userId == request.auth.uid && status == "OPEN"`; user can read own reports; only Admin can update `status`.

### 3.9 `bookmarks`
- **Firestore Path:** `/users/{userId}/bookmarks/{questionId}` | **Room Table:** `bookmarks`
- **Fields:**
  - `questionId: String`, `userId: String`, `subjectId: String`, `topicId: String`
  - `deleted: Boolean` (tombstone for offline unbookmark sync)
  - `clientUpdatedAtEpochMs: Long`, `updatedAt: Timestamp?`

### 3.10 `practiceSessions`
- **Firestore Path:** `/users/{userId}/practiceSessions/{sessionId}` | **Room Table:** `practice_sessions` + `practice_answers`
- **Fields:**
  - `sessionId: String` (client UUID)
  - `userId: String`, `mode: String` (`"SUBJECT"`, `"TOPIC"`, `"RANDOM"`, `"DIFFICULTY"`, `"EXAM"`, `"REVISION"`)
  - `filterSubjectId: String?`, `filterTopicId: String?`, `filterExamId: String?`, `filterDifficulty: String?`
  - `questionIds: List<String>` (ordered list in Room; compact summary/answer map in Firestore)
  - `answers: Map<String, PracticeAnswerRecord>` (`selectedOptionId`, `correct: Boolean`, `timeSpentMs: Long`, `answeredAtEpochMs: Long`)
  - `currentIndex: Int`, `status: String` (`"IN_PROGRESS"` | `"COMPLETED"` | `"ABANDONED"`)
  - `totalQuestions: Int`, `correctCount: Int`, `wrongCount: Int`, `totalTimeMs: Long`
  - `startedAtEpochMs: Long`, `completedAtEpochMs: Long?`, `clientUpdatedAtEpochMs: Long`
- **Sync Policy:** Only `COMPLETED` (or periodic checkpointed) sessions sync to Firestore to minimize write operations.

### 3.11 `mockExams`
- **Firestore Path:** `/mockExams/{mockExamId}` | **Room Table:** `mock_exams`
- **Fields:**
  - `mockExamId: String`, `examId: String`, `configId: String`, `packId: String`
  - `title: String`, `description: String`, `accessTier: String` (`"FREE"` | `"PREMIUM"`)
  - `orderedQuestionIds: List<String>` (pre-curated balanced paper matching `ExamConfiguration` sections)
  - `publicationStatus: String`, `contentVersion: Int`

### 3.12 `mockExamAttempts`
- **Firestore Path:** `/users/{userId}/mockExamAttempts/{attemptId}` | **Room Table:** `mock_exam_attempts` + `mock_attempt_responses`
- **Fields:**
  - `attemptId: String` (client UUID — idempotent)
  - `userId: String`, `mockExamId: String`, `examId: String`, `configId: String`
  - `status: String` (`"IN_PROGRESS"`, `"SUBMITTED_MANUAL"`, `"SUBMITTED_TIMEOUT"`)
  - `currentQuestionIndex: Int`, `currentSectionId: String?`
  - `remainingSeconds: Int`, `elapsedActiveSeconds: Int`
  - `responses: Map<String, MockResponse>` (`selectedOptionId: String?`, `markedForReview: Boolean`, `timeSpentMs: Long`, `visited: Boolean`)
  - **Computed Score Snapshot (persisted at submission):**
    - `correctCount: Int`, `wrongCount: Int`, `unattemptedCount: Int`
    - `positiveMarks: Double`, `negativeMarksDeducted: Double`, `netScore: Double`, `maxPossibleScore: Double`, `percentage: Double`
    - `sectionBreakdownJson: String`
  - `startedAtEpochMs: Long`, `submittedAtEpochMs: Long?`, `clientUpdatedAtEpochMs: Long`

### 3.13 `userProgress` & `question_attempt_events`
- **Firestore Path:** `/users/{userId}/userProgress/{questionId}` | **Room Tables (v3):** `question_attempt_events` + `user_progress`
- **Purpose:** `question_attempt_events` records idempotent chronological attempt events (`event_id = "${source_type}:${source_id}:${question_id}"`, unique index on `(source_type, source_id, question_id)`) across `PRACTICE`, `MOCK_EXAM`, and `DAILY_CHALLENGE` (submitted mocks record answered items only; `IN_PROGRESS` mocks excluded). `UserProgressReducer` deterministically reduces events per `question_id` into `user_progress`.
- **Room `user_progress` Fields:**
  - `question_id`, `subject_id`, `topic_id`, `total_attempts`, `correct_count`, `incorrect_count`, `last_attempted_at_epoch_ms`, `total_duration_ms`, `avg_duration_ms`, `needs_revision`, `consecutive_correct_revision` (incremented **only** when `needs_revision == true && is_mistake_revision == true`; mastery cleared at `2` consecutive correct answers setting `mastered_at_epoch_ms`), `last_correct`, `last_incorrect_at_epoch_ms`, `mastered_at_epoch_ms`, `is_development_content`.
- **Room Indexes (`user_progress`):** `idx_up_revision_subject (needs_revision, subject_id)`, `idx_up_topic (topic_id)`, `idx_up_last_attempted (last_attempted_at_epoch_ms)`, `idx_up_subject_revision (subject_id, needs_revision)`.

### 3.14 `studyGoals`
- **Firestore Path:** `/users/{userId}/studyGoals/{goalId}` | **Room Table (Phase 5+ Sync Target; currently DataStore `daily_question_target`):** `study_goals`
- **Fields:**
  - `goalId: String` (e.g., `"default"`), `userId: String`
  - `dailyQuestionTarget: Int` (e.g., `25`), `dailyMinutesTarget: Int` (e.g., `30`)
  - `targetExamId: String?`, `reminderEnabled: Boolean`, `reminderHourLocal: Int?`, `reminderMinuteLocal: Int?`
  - `clientUpdatedAtEpochMs: Long`

### 3.15 `dailyChallenges`
- **Firestore Path:** `/dailyChallenges/{dateKey}` (Catalog) & `/users/{userId}/dailyChallengeAttempts/{dateKey}` (User completion)
- **Room Tables (v3):** `daily_challenges`, `daily_challenge_questions` (linked via `practice_sessions.challenge_date_key` & `daily_challenges.practice_session_id`)
- **Room `daily_challenges` Fields:** `date_key` (`YYYY-MM-DD` in `Asia/Karachi` PKT), `challenge_id`, `is_development_content`, `question_count` (fixed `10`), `practice_session_id` (nullable FK to `practice_sessions.session_id`), `status` (`NOT_STARTED` | `IN_PROGRESS` | `COMPLETED`), `correct_count`, `wrong_count`, `unanswered_count`, `duration_ms`, `created_at_epoch_ms`, `started_at_epoch_ms`, `completed_at_epoch_ms`.
- **Room `daily_challenge_questions` Fields:** `(date_key, order_index)` PK, `question_id` FK, unique index `(date_key, question_id)`.

### 3.16 `contentPacks`
- **Firestore Path:** `/contentPacks/{packId}` | **Room Table:** `content_packs` (plus `installed_pack_state`)
- **Fields:**
  - `packId: String` (e.g., `"pack_fpsc_core_v1"`, `"pack_subj_pak_studies"`)
  - `title: String`, `description: String`
  - `scopeType: String` (`"BASELINE"` | `"EXAM"` | `"SUBJECT"`)
  - `examIds: List<String>`, `subjectIds: List<String>`
  - `accessTier: String` (`"FREE"` | `"PREMIUM"`)
  - `latestVersion: Int`, `questionCount: Int`, `mockExamCount: Int`
  - `publicationStatus: String` (`"PUBLISHED"` | `"ARCHIVED"`)

### 3.17 `contentVersions`
- **Firestore Path:** `/contentPacks/{packId}/versions/{versionNumber}` (or top-level `/contentVersions/{packId_version}`) | **Room Table:** `content_versions`
- **Fields:**
  - `versionId: String`, `packId: String`, `versionNumber: Int`
  - `minAppVersionCode: Int`
  - `storagePathOrUrl: String` (Firebase Storage path or HTTPS CDN URL)
  - `compressedSizeBytes: Long`, `uncompressedSizeBytes: Long`
  - `sha256Checksum: String`
  - `releaseNotes: String`, `publishedAt: Timestamp?`

### 3.18 `entitlements` & `subscriptions` (Phase 7B Implemented Rules + Room v6 `user_entitlements_cache`)
- **Firestore Paths:** `/users/{userId}/entitlements/{entitlementId}` and `/users/{userId}/subscriptions/{subscriptionId}` | **Room Table (v6):** `user_entitlements_cache`
- **Room `user_entitlements_cache` Fields:**
  - `owner_id` + `entitlement_id` (composite PK)
  - `product_id: String` (Play SKU when activated in Phase 7C)
  - `tier: String` (`"FREE"` | `"SUPPORTER"`)
  - `status: String` (`"ACTIVE"` | `"GRACE_PERIOD"` | `"EXPIRED"` | `"REVOKED"` | `"UNVERIFIED_PENDING_BACKEND"`)
  - `verification_source: String` (`"LOCAL_FREE_BASELINE"` | `"GOOGLE_PLAY_SERVER_VERIFIED"` | `"UNVERIFIED_CLIENT_CLAIM"`)
  - `expires_at_epoch_ms: Long?`, `grace_until_epoch_ms: Long?`, `last_verified_at_epoch_ms: Long`
  - `is_verified_server_record: Boolean`, `updated_at_epoch_ms: Long`
- **Indexes:** `idx_uec_owner (owner_id)`, `idx_uec_owner_status (owner_id, status)`
- **Firestore Security Rule:** `allow get, list: if isOwner(userId); allow create, update, delete: if false;` — client apps can never forge or modify entitlements. Note: `firebase.json` & `firestore.indexes.json` also define `collectionGroup` `questionReports` descending `createdAtEpochMs` + editorial listing indexes.

---

## 4. DataStore Preferences Schema (`cadreprep_user_preferences.preferences_pb`)
Strictly lightweight UI/device preferences and AI consent flags:
- `onboarding_completed`: `Boolean`
- `selected_exam_ids`: `Set<String>`
- `daily_question_target`: `Int`
- `theme_mode`: `"SYSTEM"` | `"LIGHT"` | `"DARK"`
- `wifi_only_downloads`: `Boolean` (default `true`)
- `cloud_sync_enabled`: `Boolean` (default `true`)
- `ai_tutor_enabled`: `Boolean` (default `true`)
- `ai_data_consent_accepted`: `Boolean` (default `false`)
- `ai_consent_version`: `Int` (`1` when accepted)
- `ai_consent_epoch_ms`: `Long?`

---

## 5. Phase 0 Decision Classification (Database Design)

| Classification | Item |
|---|---|
| **Confirmed** | Dual-layer Room + Firestore architecture; bulk MCQs delivered via `contentPacks`/`contentVersions` rather than per-question Firestore reads; all 18 entities mapped with explicit ownership; `subscriptions` strictly server-write-only; Current Affairs lifecycle timestamps; client UUID idempotency keys. |
| **Assumptions** | A single user's `userProgress` document count stays under ~5,000–15,000 rows over their prep lifecycle, fitting cleanly in Room SQLite and incremental Firestore sync batches. |
| **Recommendations** | Store `practiceSessions` and `mockExamAttempts` sub-responses in normalized Room tables (`practice_answers`, `mock_attempt_responses`) while syncing compact attempt summaries/response maps to Firestore upon completion to minimize Firestore write volume. |
| **Unresolved** | Whether `userProgress` syncs 1 document per `questionId` or batches per `subjectId` (sharded map) if Firestore write-quota optimization on Spark/Blaze becomes critical during beta. |
| **Risks** | Room schema migrations across Phases 2–7 (mitigated by `exportSchema = true` + unit-tested Room `Migration` objects from Phase 2 onward); Firestore read/write cost spike if `userProgress` writes every single tap immediately (mitigated by batching sync on session completion/periodic WorkManager flush). |
