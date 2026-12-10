import {
  collection,
  collectionGroup,
  doc,
  getDocs,
  limit,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  type Firestore,
} from 'firebase/firestore';
import { SEED_AUTHORITIES, SEED_EXAMS, SEED_SUBJECTS, SEED_TOPICS } from '../domain/catalogSeed';
import { computeNormalizedStemHash } from '../domain/duplicateDetector';
import { evaluateReviewerApprovalGate } from '../domain/lifecycle';
import type {
  AdminAuditLog,
  AdminSessionClaims,
  CandidateQuestionReport,
  ContentPackCatalogDescriptor,
  EditorialAuthority,
  EditorialExam,
  EditorialMockBlueprint,
  EditorialQuestion,
  EditorialSubject,
  EditorialSyllabus,
  EditorialTopic,
  QuestionRevision,
  ReportTriageRecord,
} from '../domain/types';

export interface EditorialWorkspaceSnapshot {
  authorities: EditorialAuthority[];
  exams: EditorialExam[];
  subjects: EditorialSubject[];
  topics: EditorialTopic[];
  syllabi: EditorialSyllabus[];
  questions: EditorialQuestion[];
  blueprints: EditorialMockBlueprint[];
  revisions: QuestionRevision[];
  reports: CandidateQuestionReport[];
  triageRecords: ReportTriageRecord[];
  contentPacks: ContentPackCatalogDescriptor[];
  auditLogs: AdminAuditLog[];
}

function omitUndefined<T extends Record<string, unknown>>(obj: T): Record<string, unknown> {
  return Object.fromEntries(Object.entries(obj).filter(([, v]) => v !== undefined));
}

function makeLogId(prefix: string): string {
  return `${prefix}_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
}

export async function loadEditorialWorkspace(
  db: Firestore,
  canReadReports: boolean,
): Promise<EditorialWorkspaceSnapshot> {
  const [
    authSnap,
    examSnap,
    subjSnap,
    topicSnap,
    sylSnap,
    qSnap,
    bpSnap,
    revSnap,
    triageSnap,
    packsSnap,
    auditSnap,
  ] = await Promise.all([
    getDocs(collection(db, 'editorialAuthorities')),
    getDocs(collection(db, 'editorialExams')),
    getDocs(collection(db, 'editorialSubjects')),
    getDocs(collection(db, 'editorialTopics')),
    getDocs(collection(db, 'editorialSyllabi')),
    getDocs(collection(db, 'editorialQuestions')),
    getDocs(collection(db, 'editorialMockBlueprints')),
    getDocs(query(collection(db, 'editorialQuestionRevisions'), orderBy('createdAtEpochMs', 'desc'), limit(200))),
    getDocs(collection(db, 'editorialReportTriage')),
    getDocs(collection(db, 'contentPacks')),
    getDocs(query(collection(db, 'adminAuditLogs'), orderBy('createdAtEpochMs', 'desc'), limit(200))),
  ]);

  let reports: CandidateQuestionReport[] = [];
  if (canReadReports) {
    const repSnap = await getDocs(
      query(collectionGroup(db, 'questionReports'), orderBy('createdAtEpochMs', 'desc'), limit(500)),
    );
    reports = repSnap.docs.map((d) => d.data() as CandidateQuestionReport);
  }

  return {
    authorities: authSnap.docs.map((d) => d.data() as EditorialAuthority).sort((a, b) => a.displayOrder - b.displayOrder),
    exams: examSnap.docs.map((d) => d.data() as EditorialExam),
    subjects: subjSnap.docs.map((d) => d.data() as EditorialSubject).sort((a, b) => a.displayOrder - b.displayOrder),
    topics: topicSnap.docs.map((d) => d.data() as EditorialTopic).sort((a, b) => a.displayOrder - b.displayOrder),
    syllabi: sylSnap.docs.map((d) => d.data() as EditorialSyllabus),
    questions: qSnap.docs.map((d) => d.data() as EditorialQuestion).sort((a, b) => b.updatedAtEpochMs - a.updatedAtEpochMs),
    blueprints: bpSnap.docs.map((d) => d.data() as EditorialMockBlueprint),
    revisions: revSnap.docs.map((d) => d.data() as QuestionRevision),
    reports,
    triageRecords: triageSnap.docs.map((d) => d.data() as ReportTriageRecord),
    contentPacks: packsSnap.docs.map((d) => d.data() as ContentPackCatalogDescriptor),
    auditLogs: auditSnap.docs.map((d) => d.data() as AdminAuditLog),
  };
}

export async function appendAdminAuditLog(
  db: Firestore,
  claims: AdminSessionClaims,
  action: string,
  targetType: string,
  targetId: string,
  details: string,
): Promise<void> {
  if (!claims.adminRole) throw new Error('Admin role required to record audit logs.');
  const logId = makeLogId('audit');
  await setDoc(doc(db, 'adminAuditLogs', logId), {
    logId,
    actorUid: claims.uid,
    actorRole: claims.adminRole,
    action,
    targetType,
    targetId,
    details,
    createdAtEpochMs: Date.now(),
    createdAt: serverTimestamp(),
  });
}

export async function seedBaselineEditorialCatalog(
  db: Firestore,
  claims: AdminSessionClaims,
): Promise<void> {
  const now = Date.now();
  await Promise.all([
    ...SEED_AUTHORITIES.map((a) =>
      setDoc(doc(db, 'editorialAuthorities', a.authorityId), {
        ...a,
        updatedByUid: claims.uid,
        updatedAtEpochMs: now,
        updatedAt: serverTimestamp(),
      }),
    ),
    ...SEED_EXAMS.map((e) =>
      setDoc(doc(db, 'editorialExams', e.examId), {
        ...e,
        updatedByUid: claims.uid,
        updatedAtEpochMs: now,
        updatedAt: serverTimestamp(),
      }),
    ),
    ...SEED_SUBJECTS.map((s) =>
      setDoc(doc(db, 'editorialSubjects', s.subjectId), {
        ...s,
        updatedByUid: claims.uid,
        updatedAtEpochMs: now,
        updatedAt: serverTimestamp(),
      }),
    ),
    ...SEED_TOPICS.map((t) =>
      setDoc(doc(db, 'editorialTopics', t.topicId), {
        ...t,
        updatedByUid: claims.uid,
        updatedAtEpochMs: now,
        updatedAt: serverTimestamp(),
      }),
    ),
  ]);

  await appendAdminAuditLog(
    db,
    claims,
    'BASELINE_CATALOG_SEEDED',
    'catalog',
    'catalog_seed_v1',
    'Seeded 6 Pakistan recruitment categories, 6 exams, 10 subjects, and baseline topics.',
  );
}

export async function saveEditorialQuestionDraft(
  db: Firestore,
  claims: AdminSessionClaims,
  question: EditorialQuestion,
  isNew: boolean,
  submitForReview: boolean,
): Promise<EditorialQuestion> {
  if (!claims.adminRole) throw new Error('Missing admin role.');
  const now = Date.now();
  const normalizedStemHash = await computeNormalizedStemHash(question.statement);
  const nextVersion = isNew ? 1 : question.contentVersion + 1;

  const payload: EditorialQuestion = {
    ...question,
    normalizedStemHash,
    contentVersion: nextVersion,
    verificationStatus: submitForReview ? 'UNDER_REVIEW' : 'DRAFT',
    publicationStatus: 'UNPUBLISHED',
    authorUid: isNew ? claims.uid : question.authorUid,
    updatedByUid: claims.uid,
    createdAtEpochMs: isNew ? now : question.createdAtEpochMs,
    updatedAtEpochMs: now,
  };

  await setDoc(
    doc(db, 'editorialQuestions', payload.questionId),
    omitUndefined({
      ...payload,
      updatedAt: serverTimestamp(),
    }),
  );

  const revId = `${payload.questionId}_v${payload.contentVersion}_${now}`;
  await setDoc(doc(db, 'editorialQuestionRevisions', revId), {
    revisionId: revId,
    questionId: payload.questionId,
    contentVersion: payload.contentVersion,
    action: submitForReview ? 'SUBMITTED_FOR_REVIEW' : isNew ? 'CREATED' : 'EDITED',
    actorUid: claims.uid,
    actorRole: claims.adminRole,
    summary: submitForReview
      ? 'Submitted draft for independent reviewer verification'
      : isNew
        ? 'Created initial question draft'
        : 'Edited draft content and bumped contentVersion',
    snapshot: omitUndefined({ ...payload }),
    createdAtEpochMs: now,
    createdAt: serverTimestamp(),
  });

  await appendAdminAuditLog(
    db,
    claims,
    submitForReview ? 'QUESTION_SUBMITTED_FOR_REVIEW' : 'QUESTION_SAVED_DRAFT',
    'editorialQuestion',
    payload.questionId,
    `Saved ${payload.questionId} v${payload.contentVersion} (${payload.verificationStatus})`,
  );

  return payload;
}

export async function approveAndPublishQuestion(
  db: Firestore,
  claims: AdminSessionClaims,
  question: EditorialQuestion,
  publishImmediately: boolean,
): Promise<EditorialQuestion> {
  if (!claims.adminRole) throw new Error('Missing admin role.');
  const gate = evaluateReviewerApprovalGate(question, claims);
  if (!gate.allowed) {
    throw new Error(gate.reasons.join(' '));
  }

  const now = Date.now();
  const updated: EditorialQuestion = {
    ...question,
    verificationStatus: 'VERIFIED',
    publicationStatus: publishImmediately ? 'PUBLISHED' : 'UNPUBLISHED',
    reviewerUid: claims.uid,
    reviewedAtEpochMs: now,
    updatedByUid: claims.uid,
    updatedAtEpochMs: now,
  };

  await setDoc(
    doc(db, 'editorialQuestions', updated.questionId),
    omitUndefined({
      ...updated,
      updatedAt: serverTimestamp(),
    }),
  );

  const revId = `${updated.questionId}_v${updated.contentVersion}_${now}`;
  await setDoc(doc(db, 'editorialQuestionRevisions', revId), {
    revisionId: revId,
    questionId: updated.questionId,
    contentVersion: updated.contentVersion,
    action: publishImmediately ? 'PUBLISHED' : 'APPROVED',
    actorUid: claims.uid,
    actorRole: claims.adminRole,
    summary: publishImmediately
      ? 'Peer-reviewed, verified, and marked eligible for content pack publication'
      : 'Peer-reviewed and marked VERIFIED (awaiting pack release)',
    snapshot: omitUndefined({ ...updated }),
    createdAtEpochMs: now,
    createdAt: serverTimestamp(),
  });

  await appendAdminAuditLog(
    db,
    claims,
    publishImmediately ? 'QUESTION_VERIFIED_AND_PUBLISHED' : 'QUESTION_VERIFIED',
    'editorialQuestion',
    updated.questionId,
    `Reviewer ${claims.uid} verified ${updated.questionId} v${updated.contentVersion}`,
  );

  return updated;
}

export async function moderateQuestionDisposition(
  db: Firestore,
  claims: AdminSessionClaims,
  question: EditorialQuestion | undefined,
  questionId: string,
  triageStatus: ReportTriageRecord['triageStatus'],
  distinctReporterCount: number,
  recent7DayDistinctReporterCount: number,
  priorityThresholdReached: boolean,
  notes: string,
): Promise<void> {
  if (!claims.adminRole) throw new Error('Missing admin role.');
  const now = Date.now();

  await setDoc(doc(db, 'editorialReportTriage', questionId), {
    questionId,
    triageStatus,
    distinctReporterCount,
    recent7DayDistinctReporterCount,
    priorityThresholdReached,
    thresholdRuleApplied: 'CLIENT_ADMIN_7D_3_DISTINCT_REPORTERS',
    triagedByUid: claims.uid,
    notes: notes.slice(0, 1000),
    updatedAtEpochMs: now,
    updatedAt: serverTimestamp(),
  });

  if (question && (triageStatus === 'FLAGGED' || triageStatus === 'RETIRED')) {
    const updated: EditorialQuestion = {
      ...question,
      verificationStatus: triageStatus,
      publicationStatus: triageStatus === 'RETIRED' ? 'ARCHIVED' : 'UNPUBLISHED',
      updatedByUid: claims.uid,
      updatedAtEpochMs: now,
    };
    await setDoc(
      doc(db, 'editorialQuestions', questionId),
      omitUndefined({ ...updated, updatedAt: serverTimestamp() }),
    );
    const revId = `${questionId}_v${question.contentVersion}_${now}`;
    await setDoc(doc(db, 'editorialQuestionRevisions', revId), {
      revisionId: revId,
      questionId,
      contentVersion: question.contentVersion,
      action: triageStatus,
      actorUid: claims.uid,
      actorRole: claims.adminRole,
      summary: `Moderation triage: ${triageStatus} — ${notes}`,
      snapshot: omitUndefined({ ...updated }),
      createdAtEpochMs: now,
      createdAt: serverTimestamp(),
    });
  }

  await appendAdminAuditLog(
    db,
    claims,
    `REPORT_TRIAGE_${triageStatus}`,
    'editorialQuestion',
    questionId,
    notes || `Triaged reports for ${questionId} as ${triageStatus}`,
  );
}

export async function saveEditorialMockBlueprint(
  db: Firestore,
  claims: AdminSessionClaims,
  blueprint: EditorialMockBlueprint,
  isNew: boolean,
): Promise<void> {
  if (!claims.adminRole) throw new Error('Missing admin role.');
  const now = Date.now();
  await setDoc(
    doc(db, 'editorialMockBlueprints', blueprint.blueprintId),
    omitUndefined({
      ...blueprint,
      authorUid: isNew ? claims.uid : blueprint.authorUid,
      verificationStatus: 'UNDER_REVIEW',
      publicationStatus: 'UNPUBLISHED',
      updatedByUid: claims.uid,
      updatedAtEpochMs: now,
      updatedAt: serverTimestamp(),
    }),
  );
  await appendAdminAuditLog(
    db,
    claims,
    isNew ? 'BLUEPRINT_CREATED' : 'BLUEPRINT_UPDATED',
    'editorialMockBlueprint',
    blueprint.blueprintId,
    `Saved blueprint ${blueprint.blueprintId} v${blueprint.contentVersion}`,
  );
}

export async function publishPackDescriptorToCatalog(
  db: Firestore,
  claims: AdminSessionClaims,
  descriptor: ContentPackCatalogDescriptor,
  changelog: string,
): Promise<void> {
  if (!claims.adminRole) throw new Error('Missing admin role.');

  await setDoc(doc(db, 'contentPacks', descriptor.packId), {
    ...descriptor,
    publishedByUid: claims.uid,
    updatedAt: serverTimestamp(),
  });

  const versionId = `${descriptor.packId}_v${descriptor.latestVersion}`;
  await setDoc(doc(db, 'contentVersions', versionId), {
    packId: descriptor.packId,
    version: descriptor.latestVersion,
    downloadUrl: descriptor.downloadUrl,
    sha256: descriptor.sha256,
    sizeBytes: descriptor.sizeBytes,
    uncompressedSizeBytes: descriptor.uncompressedSizeBytes,
    minAppVersionCode: descriptor.minAppVersionCode,
    schemaVersion: descriptor.schemaVersion,
    sourceRevision: descriptor.sourceRevision,
    packStatus: descriptor.packStatus,
    changelog: changelog || `Published v${descriptor.latestVersion}`,
    publishedByUid: claims.uid,
    publishedAt: serverTimestamp(),
  });

  await appendAdminAuditLog(
    db,
    claims,
    'CONTENT_PACK_PUBLISHED',
    'contentPack',
    descriptor.packId,
    `Published ${versionId} (${descriptor.questionCount} questions, ${descriptor.blueprintCount} blueprints, sha256=${descriptor.sha256.slice(0, 12)}...)`,
  );
}

export async function saveSubjectOrTopic(
  db: Firestore,
  claims: AdminSessionClaims,
  type: 'SUBJECT' | 'TOPIC',
  record: EditorialSubject | EditorialTopic,
): Promise<void> {
  if (!claims.adminRole) throw new Error('Missing admin role.');
  const now = Date.now();
  if (type === 'SUBJECT') {
    const subj = record as EditorialSubject;
    await setDoc(doc(db, 'editorialSubjects', subj.subjectId), {
      ...subj,
      updatedByUid: claims.uid,
      updatedAtEpochMs: now,
      updatedAt: serverTimestamp(),
    });
    await appendAdminAuditLog(db, claims, 'SUBJECT_UPSERTED', 'editorialSubject', subj.subjectId, subj.name);
  } else {
    const topic = record as EditorialTopic;
    await setDoc(doc(db, 'editorialTopics', topic.topicId), {
      ...topic,
      updatedByUid: claims.uid,
      updatedAtEpochMs: now,
      updatedAt: serverTimestamp(),
    });
    await appendAdminAuditLog(db, claims, 'TOPIC_UPSERTED', 'editorialTopic', topic.topicId, topic.name);
  }
}

export async function updateExamPatternVerification(
  db: Firestore,
  claims: AdminSessionClaims,
  exam: EditorialExam,
): Promise<void> {
  if (!claims.adminRole) throw new Error('Missing admin role.');
  const now = Date.now();
  await setDoc(
    doc(db, 'editorialExams', exam.examId),
    omitUndefined({
      ...exam,
      updatedByUid: claims.uid,
      updatedAtEpochMs: now,
      updatedAt: serverTimestamp(),
    }),
  );
  await appendAdminAuditLog(
    db,
    claims,
    'EXAM_PATTERN_UPDATED',
    'editorialExam',
    exam.examId,
    `${exam.title} -> ${exam.patternVerificationStatus}`,
  );
}
