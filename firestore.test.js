const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 1000) {
  return new Date(Date.now() - msOffset);
}

function futureDate(msOffset = 60000) {
  return new Date(Date.now() + msOffset);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user is denied on private user paths and arbitrary top-level paths", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(1500);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("preferences").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("attemptEvents").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("practiceSessions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("mockAttempts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("dailyChallenges").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("questionReports").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("installedPackStates").get());
  await assertFails(unauthDb.collection("unknownTopLevel").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("User profile: owner create, partial update keeping createdAt, delete; cross-user & ghost-field denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Candidate",
      email: "alice@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: pastDate(500),
    })
  );

  // Cannot mutate createdAt or inject ghost role field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future updatedAt timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: futureDate(),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijack",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("Preferences: valid doc 'preferences' create & update; invalid doc ID & bounds rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  const validPrefs = {
    userId: ALICE_UID,
    onboardingCompleted: true,
    selectedExamIds: ["exam_css_2025", "exam_pms_punjab"],
    dailyQuestionTarget: 30,
    wifiOnlyDownloads: true,
    cloudSyncEnabled: true,
    updatedAtEpochMs: 1733600000000,
    updatedAt: ts,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("preferences").set(validPrefs)
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("preferences").update({
      dailyQuestionTarget: 45,
      wifiOnlyDownloads: false,
      updatedAtEpochMs: 1733600005000,
      updatedAt: pastDate(500),
    })
  );

  // Wrong document ID rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("other_doc").set(validPrefs)
  );

  // Out-of-bounds dailyQuestionTarget rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("preferences").update({
      dailyQuestionTarget: 500,
      updatedAtEpochMs: 1733600009000,
      updatedAt: pastDate(100),
    })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("preferences").get());
});

test("Bookmarks: owner create & soft-delete update; cross-user & createdAtEpochMs mutation rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  const bookmarkRef = aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("q_pak_001");

  await assertSucceeds(
    bookmarkRef.set({
      userId: ALICE_UID,
      questionId: "q_pak_001",
      createdAtEpochMs: 1733600000000,
      isDeleted: false,
      updatedAtEpochMs: 1733600000000,
      updatedAt: ts,
    })
  );

  // Soft delete update succeeds
  await assertSucceeds(
    bookmarkRef.update({
      isDeleted: true,
      updatedAtEpochMs: 1733600010000,
      updatedAt: pastDate(500),
    })
  );

  // Cannot mutate createdAtEpochMs
  await assertFails(
    bookmarkRef.update({
      createdAtEpochMs: 1733600099999,
      updatedAtEpochMs: 1733600020000,
      updatedAt: pastDate(200),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertSucceeds(bookmarkRef.delete());
});

test("AttemptEvents: verified/published production composite eventId succeeds; dev/unverified/unpublished denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eventId = `firebase:${ALICE_UID}:PRACTICE:sess_001:q_pak_001`;
  const ts = pastDate(2000);

  const baseEvent = {
    userId: ALICE_UID,
    eventId,
    sourceType: "PRACTICE",
    sourceId: "sess_001",
    questionId: "q_pak_001",
    subjectId: "subj_pakistan_studies",
    topicId: "topic_const_1973",
    difficulty: "MEDIUM",
    selectedOptionId: "opt_b",
    isCorrect: true,
    answeringDurationMs: 14200,
    answeredAtEpochMs: 1733600000000,
    karachiDateKey: "2026-12-07",
    isMistakeRevision: false,
    contentVersion: 1,
    verificationStatusSnapshot: "VERIFIED",
    publicationStatusSnapshot: "PUBLISHED",
    isDevelopmentContent: false,
    updatedAtEpochMs: 1733600000000,
    updatedAt: ts,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attemptEvents").doc(eventId).set(baseEvent)
  );

  // Idempotent timestamp-only update succeeds; mutating isCorrect fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attemptEvents").doc(eventId).update({
      updatedAtEpochMs: 1733600005000,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("attemptEvents").doc(eventId).update({
      isCorrect: false,
      updatedAtEpochMs: 1733600009000,
      updatedAt: pastDate(200),
    })
  );

  // Reject development content, unverified, or draft events
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("attemptEvents").doc("evt_dev").set({
      ...baseEvent,
      eventId: "evt_dev",
      isDevelopmentContent: true,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("attemptEvents").doc("evt_unv").set({
      ...baseEvent,
      eventId: "evt_unv",
      verificationStatusSnapshot: "UNVERIFIED",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("attemptEvents").doc("evt_draft").set({
      ...baseEvent,
      eventId: "evt_draft",
      publicationStatusSnapshot: "DRAFT",
    })
  );

  // Filtered incremental pull query succeeds for Alice and fails for Bob
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("attemptEvents")
      .where("updatedAtEpochMs", ">=", 0)
      .get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("attemptEvents").get());
});

test("PracticeSessions: omit-null create & progress update succeed; dev session & null field rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(2000);

  const sessionRef = aliceDb.collection("users").doc(ALICE_UID).collection("practiceSessions").doc("sess_001");

  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      sessionId: "sess_001",
      practiceMode: "SUBJECT_PRACTICE",
      feedbackMode: "IMMEDIATE",
      title: "Pakistan Studies Practice",
      filterTopicId: "topic_const_1973",
      difficultyFilter: "ALL",
      attemptFilter: "ALL",
      status: "IN_PROGRESS",
      totalQuestions: 20,
      correctCount: 5,
      wrongCount: 1,
      unansweredCount: 14,
      startedAtEpochMs: 1733600000000,
      accumulatedTimeMs: 42000,
      lastActiveAtEpochMs: 1733600042000,
      isDevelopmentContent: false,
      updatedAtEpochMs: 1733600042000,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    sessionRef.update({
      status: "COMPLETED",
      correctCount: 16,
      wrongCount: 4,
      unansweredCount: 0,
      completedAtEpochMs: 1733600200000,
      accumulatedTimeMs: 180000,
      lastActiveAtEpochMs: 1733600200000,
      updatedAtEpochMs: 1733600200000,
      updatedAt: pastDate(300),
    })
  );

  // Reject explicit null optional field and dev session
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("practiceSessions").doc("sess_null").set({
      userId: ALICE_UID,
      sessionId: "sess_null",
      practiceMode: "TOPIC_PRACTICE",
      feedbackMode: "IMMEDIATE",
      title: "Bad Null Session",
      filterTopicId: null,
      difficultyFilter: "ALL",
      attemptFilter: "ALL",
      status: "IN_PROGRESS",
      totalQuestions: 10,
      correctCount: 0,
      wrongCount: 0,
      unansweredCount: 10,
      startedAtEpochMs: 1733600000000,
      accumulatedTimeMs: 0,
      lastActiveAtEpochMs: 1733600000000,
      isDevelopmentContent: false,
      updatedAtEpochMs: 1733600000000,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("practiceSessions").doc("sess_dev").set({
      userId: ALICE_UID,
      sessionId: "sess_dev",
      practiceMode: "TOPIC_PRACTICE",
      feedbackMode: "IMMEDIATE",
      title: "Dev Session",
      difficultyFilter: "ALL",
      attemptFilter: "ALL",
      status: "COMPLETED",
      totalQuestions: 5,
      correctCount: 5,
      wrongCount: 0,
      unansweredCount: 0,
      startedAtEpochMs: 1733600000000,
      accumulatedTimeMs: 10000,
      lastActiveAtEpochMs: 1733600010000,
      isDevelopmentContent: true,
      updatedAtEpochMs: 1733600010000,
      updatedAt: ts,
    })
  );
});

test("MockAttempts: immutable create succeeds, update denied, dev simulation denied, owner delete succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(2000);
  const mockRef = aliceDb.collection("users").doc(ALICE_UID).collection("mockAttempts").doc("mock_attempt_1");

  const validMock = {
    userId: ALICE_UID,
    attemptId: "mock_attempt_1",
    blueprintId: "bp_css_mpt_2025",
    blueprintType: "OFFICIAL_PATTERN",
    verificationStatus: "VERIFIED_PUBLIC_PATTERN",
    examId: "exam_css_mpt",
    authorityId: "auth_fpsc",
    titleSnapshot: "CSS MPT Full Simulation",
    durationSecondsSnapshot: 12000,
    totalQuestionsSnapshot: 200,
    positiveMarksSnapshot: "1.00",
    negativeMarksSnapshot: "0.00",
    unattemptedMarksSnapshot: "0.00",
    passingPercentageSnapshot: "33.00",
    status: "SUBMITTED",
    submittedAtEpochMs: 1733601000000,
    timeUsedSeconds: 9800,
    clockAnomalyDetected: false,
    isDevelopmentSimulation: false,
    rawScore: "148.00",
    maxScore: "200.00",
    percentageScore: "74.00",
    correctCount: 148,
    incorrectCount: 52,
    unansweredCount: 0,
    createdAtEpochMs: 1733600000000,
    updatedAtEpochMs: 1733601000000,
    updatedAt: ts,
  };

  await assertSucceeds(mockRef.set(validMock));

  // Updates are forbidden on immutable finalized mock attempts
  await assertFails(mockRef.update({ correctCount: 200, updatedAt: pastDate(100) }));

  // Dev simulation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("mockAttempts").doc("mock_dev").set({
      ...validMock,
      attemptId: "mock_dev",
      isDevelopmentSimulation: true,
    })
  );

  // In-progress status denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("mockAttempts").doc("mock_inprog").set({
      ...validMock,
      attemptId: "mock_inprog",
      status: "IN_PROGRESS",
    })
  );

  await assertSucceeds(mockRef.delete());
});

test("DailyChallenges, QuestionReports, and InstalledPackStates enforce validation and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  // DailyChallenge
  const dcRef = aliceDb.collection("users").doc(ALICE_UID).collection("dailyChallenges").doc("2026-12-07");
  await assertSucceeds(
    dcRef.set({
      userId: ALICE_UID,
      dateKey: "2026-12-07",
      challengeId: "dc_2026_12_07",
      questionCount: 5,
      status: "IN_PROGRESS",
      correctCount: 2,
      wrongCount: 0,
      unansweredCount: 3,
      durationMs: 25000,
      createdAtEpochMs: 1733600000000,
      startedAtEpochMs: 1733600001000,
      questionIds: ["q_1", "q_2", "q_3", "q_4", "q_5"],
      isDevelopmentContent: false,
      updatedAtEpochMs: 1733600026000,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    dcRef.update({
      status: "COMPLETED",
      correctCount: 4,
      wrongCount: 1,
      unansweredCount: 0,
      durationMs: 60000,
      completedAtEpochMs: 1733600061000,
      updatedAtEpochMs: 1733600061000,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyChallenges").doc("invalid_date").set({
      userId: ALICE_UID,
      dateKey: "invalid_date",
      challengeId: "dc_bad",
      questionCount: 1,
      status: "NOT_STARTED",
      correctCount: 0,
      wrongCount: 0,
      unansweredCount: 1,
      durationMs: 0,
      createdAtEpochMs: 1733600000000,
      questionIds: ["q_1"],
      isDevelopmentContent: false,
      updatedAtEpochMs: 1733600000000,
      updatedAt: ts,
    })
  );

  // QuestionReports (create ok, >500 chars fail, update denied, delete ok)
  const reportRef = aliceDb.collection("users").doc(ALICE_UID).collection("questionReports").doc("rep_001");
  await assertSucceeds(
    reportRef.set({
      userId: ALICE_UID,
      reportId: "rep_001",
      questionId: "q_pak_001",
      contentVersion: 1,
      reportType: "OUTDATED_FACT",
      details: "Amendment details need updating for current year.",
      createdAtEpochMs: 1733600000000,
      updatedAtEpochMs: 1733600000000,
      updatedAt: ts,
    })
  );
  await assertFails(reportRef.update({ details: "Edited", updatedAt: pastDate(100) }));
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("questionReports").doc("rep_long").set({
      userId: ALICE_UID,
      reportId: "rep_long",
      questionId: "q_pak_001",
      contentVersion: 1,
      reportType: "OTHER",
      details: "x".repeat(501),
      createdAtEpochMs: 1733600000000,
      updatedAtEpochMs: 1733600000000,
      updatedAt: ts,
    })
  );
  await assertSucceeds(reportRef.delete());

  // InstalledPackStates
  const packStateRef = aliceDb.collection("users").doc(ALICE_UID).collection("installedPackStates").doc("pack_core_v1");
  await assertSucceeds(
    packStateRef.set({
      userId: ALICE_UID,
      packId: "pack_core_v1",
      installedVersion: 1,
      installState: "INSTALLED",
      updatedAtEpochMs: 1733600000000,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    packStateRef.update({
      installedVersion: 2,
      installState: "INSTALLED",
      updatedAtEpochMs: 1733600500000,
      updatedAt: pastDate(300),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("installedPackStates").get());
});

test("Public contentPacks and contentVersions are read-only for all users", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("contentPacks").doc("pack_pak_studies").set({
      packId: "pack_pak_studies",
      title: "Pakistan Studies Pack",
      packType: "SUBJECT_PACK",
      isFree: true,
      latestVersion: 1,
      downloadUrl: "https://example.web.app/packs/pack_pak_studies_v1.json.gz",
      sha256: "abc123",
      sizeBytes: 12000,
    });
    await db.collection("contentVersions").doc("pack_pak_studies_v1").set({
      packId: "pack_pak_studies",
      version: 1,
      downloadUrl: "https://example.web.app/packs/pack_pak_studies_v1.json.gz",
      sha256: "abc123",
      sizeBytes: 12000,
      publishedAt: pastDate(5000),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(unauthDb.collection("contentPacks").get());
  await assertSucceeds(aliceDb.collection("contentPacks").doc("pack_pak_studies").get());
  await assertSucceeds(unauthDb.collection("contentVersions").get());

  await assertFails(
    aliceDb.collection("contentPacks").doc("pack_fake").set({
      packId: "pack_fake",
      title: "Fake",
      isFree: true,
    })
  );
  await assertFails(aliceDb.collection("contentVersions").doc("pack_pak_studies_v1").delete());
});

test("Phase 7A Admin RBAC: non-admins denied, editors cannot self-approve, reviewers approve independently", async () => {
  const EDITOR_UID = "editor_uid_1";
  const REVIEWER_UID = "reviewer_uid_1";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const editorDb = testEnv
    .authenticatedContext(EDITOR_UID, { admin: true, adminRole: "CONTENT_EDITOR" })
    .firestore();
  const reviewerDb = testEnv
    .authenticatedContext(REVIEWER_UID, { admin: true, adminRole: "CONTENT_REVIEWER" })
    .firestore();

  const ts = pastDate(2000);
  const nowMs = Date.now() - 2000;
  const stemHash = "a".repeat(64);

  const draftQuestion = {
    questionId: "q_cms_001",
    statement: "Which article of the 1973 Constitution guarantees freedom of movement?",
    options: [
      { optionId: "opt_a", text: "Article 15", orderIndex: 0 },
      { optionId: "opt_b", text: "Article 25", orderIndex: 1 },
      { optionId: "opt_c", text: "Article 9", orderIndex: 2 },
      { optionId: "opt_d", text: "Article 10", orderIndex: 3 },
    ],
    correctOptionId: "opt_a",
    explanation: "Article 15 guarantees every citizen the right to remain in and move freely throughout Pakistan.",
    distractorExplanation: "Article 9 covers security of person, Article 10 covers arrest safeguards, Article 25 covers equality.",
    subjectId: "pak_studies",
    topicId: "pak_constitutional_history",
    difficulty: "MEDIUM",
    language: "en",
    examMappings: [{ examId: "fpsc_general_recruitment", sourceReference: "1973 Constitution Part II" }],
    sourceTitle: "Constitution of the Islamic Republic of Pakistan 1973",
    sourceReference: "Article 15, Part II Chapter 1",
    verificationStatus: "DRAFT",
    publicationStatus: "UNPUBLISHED",
    contentVersion: 1,
    normalizedStemHash: stemHash,
    isAiDraft: false,
    aiReviewedByHuman: true,
    isCurrentAffairs: false,
    authorUid: EDITOR_UID,
    updatedByUid: EDITOR_UID,
    createdAtEpochMs: nowMs,
    updatedAtEpochMs: nowMs,
    updatedAt: ts,
  };

  // Non-admin user cannot read or write editorialQuestions
  await assertFails(aliceDb.collection("editorialQuestions").get());
  await assertFails(aliceDb.collection("editorialQuestions").doc("q_cms_001").set(draftQuestion));

  // Editor cannot create already VERIFIED or PUBLISHED question
  await assertFails(
    editorDb.collection("editorialQuestions").doc("q_bad_pub").set({
      ...draftQuestion,
      questionId: "q_bad_pub",
      verificationStatus: "VERIFIED",
      publicationStatus: "PUBLISHED",
    })
  );

  // Editor creates valid DRAFT question
  await assertSucceeds(editorDb.collection("editorialQuestions").doc("q_cms_001").set(draftQuestion));

  // Editor submits own draft for review
  await assertSucceeds(
    editorDb.collection("editorialQuestions").doc("q_cms_001").update({
      verificationStatus: "UNDER_REVIEW",
      updatedAtEpochMs: nowMs + 500,
      updatedAt: pastDate(500),
    })
  );

  // Editor cannot publish or verify own question even under review
  await assertFails(
    editorDb.collection("editorialQuestions").doc("q_cms_001").update({
      verificationStatus: "VERIFIED",
      publicationStatus: "PUBLISHED",
      reviewerUid: EDITOR_UID,
      reviewedAtEpochMs: nowMs + 600,
      updatedAtEpochMs: nowMs + 600,
      updatedAt: pastDate(400),
    })
  );

  // Reviewer creates own draft -> Reviewer CANNOT self-approve own draft!
  await assertSucceeds(
    reviewerDb.collection("editorialQuestions").doc("q_rev_own").set({
      ...draftQuestion,
      questionId: "q_rev_own",
      authorUid: REVIEWER_UID,
      updatedByUid: REVIEWER_UID,
      verificationStatus: "UNDER_REVIEW",
    })
  );
  await assertFails(
    reviewerDb.collection("editorialQuestions").doc("q_rev_own").update({
      verificationStatus: "VERIFIED",
      publicationStatus: "PUBLISHED",
      reviewerUid: REVIEWER_UID,
      reviewedAtEpochMs: nowMs + 700,
      updatedByUid: REVIEWER_UID,
      updatedAtEpochMs: nowMs + 700,
      updatedAt: pastDate(300),
    })
  );

  // Independent Reviewer CAN verify & publish Editor's question
  await assertSucceeds(
    reviewerDb.collection("editorialQuestions").doc("q_cms_001").update({
      verificationStatus: "VERIFIED",
      publicationStatus: "PUBLISHED",
      reviewerUid: REVIEWER_UID,
      reviewedAtEpochMs: nowMs + 800,
      updatedByUid: REVIEWER_UID,
      updatedAtEpochMs: nowMs + 800,
      updatedAt: pastDate(200),
    })
  );

  // AI draft without aiReviewedByHuman == true cannot be published even by independent Reviewer
  await assertSucceeds(
    editorDb.collection("editorialQuestions").doc("q_ai_unreviewed").set({
      ...draftQuestion,
      questionId: "q_ai_unreviewed",
      isAiDraft: true,
      aiReviewedByHuman: false,
      verificationStatus: "UNDER_REVIEW",
    })
  );
  await assertFails(
    reviewerDb.collection("editorialQuestions").doc("q_ai_unreviewed").update({
      verificationStatus: "VERIFIED",
      publicationStatus: "PUBLISHED",
      reviewerUid: REVIEWER_UID,
      reviewedAtEpochMs: nowMs + 900,
      updatedByUid: REVIEWER_UID,
      updatedAtEpochMs: nowMs + 900,
      updatedAt: pastDate(150),
    })
  );

  // Current Affairs question missing dates is rejected
  await assertFails(
    editorDb.collection("editorialQuestions").doc("q_ca_nodates").set({
      ...draftQuestion,
      questionId: "q_ca_nodates",
      subjectId: "current_affairs",
      topicId: "ca_pakistan_dev",
      isCurrentAffairs: true,
    })
  );

  // Deletes remain strictly forbidden
  await assertFails(reviewerDb.collection("editorialQuestions").doc("q_cms_001").delete());
});

test("Phase 7A Immutable Audit/Revisions, Pack Publishing & Report Moderator CollectionGroup", async () => {
  const EDITOR_UID = "editor_uid_2";
  const REVIEWER_UID = "reviewer_uid_2";
  const MODERATOR_UID = "moderator_uid_1";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const editorDb = testEnv
    .authenticatedContext(EDITOR_UID, { admin: true, adminRole: "CONTENT_EDITOR" })
    .firestore();
  const reviewerDb = testEnv
    .authenticatedContext(REVIEWER_UID, { admin: true, adminRole: "CONTENT_REVIEWER" })
    .firestore();
  const moderatorDb = testEnv
    .authenticatedContext(MODERATOR_UID, { admin: true, adminRole: "REPORT_MODERATOR" })
    .firestore();

  const ts = pastDate(2000);
  const nowMs = Date.now() - 2000;
  const validSha = "b".repeat(64);

  // Seed a candidate report to verify collectionGroup moderator read vs non-moderator denial
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("questionReports").doc("rep_mod_1").set({
      userId: ALICE_UID,
      reportId: "rep_mod_1",
      questionId: "q_cms_001",
      contentVersion: 1,
      reportType: "OUTDATED_FACT",
      details: "Needs current year update.",
      createdAtEpochMs: nowMs,
      updatedAtEpochMs: nowMs,
      updatedAt: ts,
    })
  );

  await assertFails(aliceDb.collectionGroup("questionReports").get());
  await assertFails(editorDb.collectionGroup("questionReports").get());
  const modSnap = await assertSucceeds(moderatorDb.collectionGroup("questionReports").get());
  if (modSnap.size !== 1) {
    throw new Error(`Expected 1 report in moderator collectionGroup query, got ${modSnap.size}`);
  }

  // Moderator triage write succeeds; editor triage write fails
  const triagePayload = {
    questionId: "q_cms_001",
    triageStatus: "FLAGGED",
    distinctReporterCount: 3,
    recent7DayDistinctReporterCount: 3,
    priorityThresholdReached: true,
    thresholdRuleApplied: "CLIENT_ADMIN_7D_3_DISTINCT_REPORTERS",
    triagedByUid: MODERATOR_UID,
    notes: "Reached 3 distinct reporters in 7 days; flagged for content review.",
    updatedAtEpochMs: nowMs + 100,
    updatedAt: pastDate(500),
  };
  await assertFails(
    editorDb.collection("editorialReportTriage").doc("q_cms_001").set({
      ...triagePayload,
      triagedByUid: EDITOR_UID,
    })
  );
  await assertSucceeds(
    moderatorDb.collection("editorialReportTriage").doc("q_cms_001").set(triagePayload)
  );

  // Immutable editorialQuestionRevisions & adminAuditLogs
  await assertSucceeds(
    editorDb.collection("editorialQuestionRevisions").doc("q_cms_001_v1").set({
      revisionId: "q_cms_001_v1",
      questionId: "q_cms_001",
      contentVersion: 1,
      action: "CREATED",
      actorUid: EDITOR_UID,
      actorRole: "CONTENT_EDITOR",
      summary: "Initial verified constitution question draft",
      snapshot: { statement: "Sample", correctOptionId: "opt_a" },
      createdAtEpochMs: nowMs,
      createdAt: ts,
    })
  );
  await assertFails(
    reviewerDb.collection("editorialQuestionRevisions").doc("q_cms_001_v1").update({ summary: "Tamper" })
  );
  await assertFails(
    reviewerDb.collection("editorialQuestionRevisions").doc("q_cms_001_v1").delete()
  );

  await assertSucceeds(
    reviewerDb.collection("adminAuditLogs").doc("log_001").set({
      logId: "log_001",
      actorUid: REVIEWER_UID,
      actorRole: "CONTENT_REVIEWER",
      action: "QUESTION_PUBLISHED",
      targetType: "editorialQuestion",
      targetId: "q_cms_001",
      details: "Approved and published q_cms_001",
      createdAtEpochMs: nowMs,
      createdAt: ts,
    })
  );
  await assertFails(reviewerDb.collection("adminAuditLogs").doc("log_001").update({ details: "Edit" }));
  await assertFails(reviewerDb.collection("adminAuditLogs").doc("log_001").delete());

  // Pack publisher writes allowed only for REVIEWER/SUPER_ADMIN and strict metadata
  const packDescriptor = {
    packId: "pack_fpsc_core",
    title: "FPSC Core Pack",
    description: "Verified Pakistan Studies & Constitution pack.",
    packType: "QUESTIONS",
    isFree: true,
    latestVersion: 1,
    downloadUrl: "https://example.web.app/packs/pack_fpsc_core_v1.json.gz",
    sha256: validSha,
    sizeBytes: 24500,
    uncompressedSizeBytes: 88200,
    questionCount: 40,
    blueprintCount: 0,
    minAppVersionCode: 1,
    schemaVersion: 1,
    sourceRevision: 1,
    packStatus: "PUBLISHED",
    subjectsCovered: ["pak_studies"],
    examsCovered: ["fpsc_general_recruitment"],
    publishedByUid: REVIEWER_UID,
    updatedAt: ts,
  };
  await assertFails(
    editorDb.collection("contentPacks").doc("pack_fpsc_core").set({
      ...packDescriptor,
      publishedByUid: EDITOR_UID,
    })
  );
  await assertSucceeds(reviewerDb.collection("contentPacks").doc("pack_fpsc_core").set(packDescriptor));

  await assertSucceeds(
    reviewerDb.collection("contentVersions").doc("pack_fpsc_core_v1").set({
      packId: "pack_fpsc_core",
      version: 1,
      downloadUrl: "https://example.web.app/packs/pack_fpsc_core_v1.json.gz",
      sha256: validSha,
      sizeBytes: 24500,
      uncompressedSizeBytes: 88200,
      minAppVersionCode: 1,
      schemaVersion: 1,
      sourceRevision: 1,
      packStatus: "PUBLISHED",
      changelog: "Initial verified pack release",
      publishedByUid: REVIEWER_UID,
      publishedAt: ts,
    })
  );
  await assertFails(
    reviewerDb.collection("contentVersions").doc("pack_fpsc_core_v1").update({ changelog: "Overwrite" })
  );
});

test("Phase 7B Entitlements & Subscriptions: owner read-only; all client writes strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("entitlements")
      .doc("supporter_pass")
      .set({
        entitlementId: "supporter_pass",
        productId: "cadreprep_supporter_annual",
        tier: "SUPPORTER",
        status: "ACTIVE",
        verificationSource: "GOOGLE_PLAY_SERVER_VERIFIED",
        expiresAtEpochMs: Date.now() + 86400000,
        updatedAtEpochMs: Date.now(),
      });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("subscriptions")
      .doc("sub_001")
      .set({
        subscriptionId: "sub_001",
        productId: "cadreprep_supporter_annual",
        state: "ACTIVE",
        expiryTimeEpochMs: Date.now() + 86400000,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const superAdminDb = testEnv
    .authenticatedContext("super_uid_1", { admin: true, adminRole: "SUPER_ADMIN" })
    .firestore();

  // Owner can read own entitlements & subscriptions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("entitlements").doc("supporter_pass").get()
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("entitlements").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_001").get()
  );

  // Cross-user cannot read
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("entitlements").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("subscriptions").get());

  // No client (owner, another user, or even admin claim client) may write entitlements or subscriptions
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("entitlements").doc("supporter_pass").set({
      tier: "SUPPORTER",
      status: "ACTIVE",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("entitlements").doc("supporter_pass").update({
      status: "ACTIVE",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("entitlements").doc("supporter_pass").delete()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_001").set({
      state: "ACTIVE",
    })
  );
  await assertFails(
    superAdminDb.collection("users").doc(ALICE_UID).collection("entitlements").doc("supporter_pass").set({
      tier: "SUPPORTER",
      status: "ACTIVE",
    })
  );
});

test("Phase 8 Hardening: role escalation, audit log actorRole forgery, http URL, and preference bounds are rejected", async () => {
  const editorUid = "editor_uid_p8";
  const editorDb = testEnv
    .authenticatedContext(editorUid, { admin: true, adminRole: "CONTENT_EDITOR" })
    .firestore();
  const moderatorDb = testEnv
    .authenticatedContext("mod_uid_1", { admin: true, adminRole: "REPORT_MODERATOR" })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(1500);
  const nowMs = Date.now();
  const validSha = "a".repeat(64);

  // 1. Audit log actorRole forgery rejected (EDITOR claiming SUPER_ADMIN)
  await assertFails(
    editorDb.collection("adminAuditLogs").doc("log_forged_01").set({
      logId: "log_forged_01",
      actorUid: editorUid,
      actorRole: "SUPER_ADMIN",
      action: "QUESTION_PUBLISHED",
      targetType: "editorialQuestion",
      targetId: "q_1",
      details: "Forged claim attempt",
      createdAtEpochMs: nowMs,
      createdAt: ts,
    })
  );

  // 2. REPORT_MODERATOR denied write/publish on editorialQuestions & contentPacks
  await assertFails(
    moderatorDb.collection("contentPacks").doc("pack_mod_illegal").set({
      packId: "pack_mod_illegal",
      title: "Unauthorized Pack",
      description: "Must be rejected",
      packType: "QUESTIONS",
      isFree: true,
      latestVersion: 1,
      downloadUrl: "https://example.web.app/packs/pack.json.gz",
      sha256: validSha,
      sizeBytes: 1024,
      uncompressedSizeBytes: 4096,
      questionCount: 10,
      blueprintCount: 0,
      minAppVersionCode: 1,
      schemaVersion: 1,
      sourceRevision: 1,
      packStatus: "PUBLISHED",
      subjectsCovered: ["pak_studies"],
      examsCovered: ["fpsc"],
      publishedByUid: "mod_uid_1",
      updatedAt: ts,
    })
  );

  // 3. Non-HTTPS content pack downloadUrl rejected even for SUPER_ADMIN
  const superAdminDb = testEnv
    .authenticatedContext("super_uid_1", { admin: true, adminRole: "SUPER_ADMIN" })
    .firestore();
  await assertFails(
    superAdminDb.collection("contentPacks").doc("pack_http_illegal").set({
      packId: "pack_http_illegal",
      title: "HTTP Pack",
      description: "Must be rejected",
      packType: "QUESTIONS",
      isFree: true,
      latestVersion: 1,
      downloadUrl: "http://example.web.app/packs/pack.json.gz",
      sha256: validSha,
      sizeBytes: 1024,
      uncompressedSizeBytes: 4096,
      questionCount: 10,
      blueprintCount: 0,
      minAppVersionCode: 1,
      schemaVersion: 1,
      sourceRevision: 1,
      packStatus: "PUBLISHED",
      subjectsCovered: ["pak_studies"],
      examsCovered: ["fpsc"],
      publishedByUid: "super_uid_1",
      updatedAt: ts,
    })
  );

  // 4. Out-of-range user dailyQuestionTarget rejected (< 5 or > 200)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("preferences").set({
      userId: ALICE_UID,
      onboardingCompleted: true,
      selectedExamIds: ["fpsc"],
      dailyQuestionTarget: 4,
      wifiOnlyDownloads: true,
      cloudSyncEnabled: true,
      updatedAtEpochMs: nowMs,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("preferences").set({
      userId: ALICE_UID,
      onboardingCompleted: true,
      selectedExamIds: ["fpsc"],
      dailyQuestionTarget: 201,
      wifiOnlyDownloads: true,
      cloudSyncEnabled: true,
      updatedAtEpochMs: nowMs,
      updatedAt: ts,
    })
  );

  // 5. Question report cannot be mutated after creation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("questionReports").doc("rep_immutable_1").set({
      userId: ALICE_UID,
      reportId: "rep_immutable_1",
      questionId: "q_1",
      contentVersion: 1,
      reportType: "WRONG_ANSWER",
      details: "Option B appears correct.",
      createdAtEpochMs: nowMs,
      updatedAtEpochMs: nowMs,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("questionReports").doc("rep_immutable_1").update({
      createdAtEpochMs: nowMs + 1000,
    })
  );
});


