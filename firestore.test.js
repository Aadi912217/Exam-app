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
