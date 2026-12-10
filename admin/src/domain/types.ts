export type AdminRole =
  | 'SUPER_ADMIN'
  | 'CONTENT_EDITOR'
  | 'CONTENT_REVIEWER'
  | 'REPORT_MODERATOR';

export interface AdminSessionClaims {
  uid: string;
  email: string | null;
  displayName: string | null;
  admin: boolean;
  adminRole: AdminRole | null;
}

export type QuestionVerificationStatus =
  | 'DRAFT'
  | 'UNDER_REVIEW'
  | 'VERIFIED'
  | 'FLAGGED'
  | 'RETIRED';

export type QuestionPublicationStatus = 'UNPUBLISHED' | 'PUBLISHED' | 'ARCHIVED';

export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';

export interface QuestionOptionDraft {
  optionId: 'opt_a' | 'opt_b' | 'opt_c' | 'opt_d';
  label: 'A' | 'B' | 'C' | 'D';
  text: string;
  orderIndex: 0 | 1 | 2 | 3;
}

export interface ExamMappingDraft {
  examId: string;
  mappingType: 'PRIMARY' | 'SECONDARY';
  sourceReference: string;
}

export interface EditorialQuestion {
  questionId: string;
  statement: string;
  options: QuestionOptionDraft[];
  correctOptionId: 'opt_a' | 'opt_b' | 'opt_c' | 'opt_d';
  explanation: string;
  distractorExplanation: string;
  subjectId: string;
  topicId: string;
  difficulty: Difficulty;
  language: string;
  examMappings: ExamMappingDraft[];
  sourceTitle: string;
  sourceReference: string;
  sourceLocation?: string;
  verificationStatus: QuestionVerificationStatus;
  publicationStatus: QuestionPublicationStatus;
  contentVersion: number;
  normalizedStemHash: string;
  isAiDraft: boolean;
  aiReviewedByHuman: boolean;
  isCurrentAffairs: boolean;
  effectiveDateEpochMs?: number;
  publishedAtEpochMs?: number;
  reviewDueAtEpochMs?: number;
  packId?: string;
  authorUid: string;
  reviewerUid?: string;
  reviewedAtEpochMs?: number;
  updatedByUid: string;
  createdAtEpochMs: number;
  updatedAtEpochMs: number;
}

export interface QuestionRevision {
  revisionId: string;
  questionId: string;
  contentVersion: number;
  action:
    | 'CREATED'
    | 'EDITED'
    | 'SUBMITTED_FOR_REVIEW'
    | 'APPROVED'
    | 'REJECTED'
    | 'PUBLISHED'
    | 'FLAGGED'
    | 'RETIRED'
    | 'RESTORED';
  actorUid: string;
  actorRole: AdminRole;
  summary: string;
  snapshot: Partial<EditorialQuestion>;
  createdAtEpochMs: number;
}

export interface EditorialAuthority {
  authorityId: string;
  shortName: string;
  fullName: string;
  category: string;
  classificationLabel: string;
  isOfficialCommission: boolean;
  summary: string;
  verificationNotice: string;
  displayOrder: number;
  officialSources: { label: string; url: string; description: string }[];
  updatedByUid: string;
  updatedAtEpochMs: number;
}

export interface EditorialExam {
  examId: string;
  authorityId: string;
  title: string;
  categoryTag: string;
  description: string;
  patternVerificationStatus: 'UNVERIFIED_PENDING_OFFICIAL_SOURCE' | 'VERIFIED_PUBLIC_PATTERN';
  officialSourceUrl: string;
  totalQuestionsPattern?: number;
  durationMinutesPattern?: number;
  negativeMarkingRule?: string;
  patternSourceReference?: string;
  updatedByUid: string;
  updatedAtEpochMs: number;
}

export interface EditorialSubject {
  subjectId: string;
  name: string;
  description: string;
  displayOrder: number;
  supportsTemporalExpiry: boolean;
  active: boolean;
  updatedByUid?: string;
  updatedAtEpochMs?: number;
}

export interface EditorialTopic {
  topicId: string;
  subjectId: string;
  name: string;
  description: string;
  displayOrder: number;
  active: boolean;
  updatedByUid?: string;
  updatedAtEpochMs?: number;
}

export interface EditorialSyllabus {
  syllabusId: string;
  examId: string;
  title: string;
  verificationStatus: 'UNVERIFIED_DRAFT' | 'VERIFIED_OFFICIAL_SYLLABUS';
  officialSourceUrl?: string;
  entries: { subjectId: string; topicIds: string[]; weightageNote: string }[];
  updatedByUid: string;
  updatedAtEpochMs: number;
}

export interface EditorialMockBlueprint {
  blueprintId: string;
  examId?: string;
  authorityId?: string;
  title: string;
  description: string;
  blueprintType: 'OFFICIAL_VERIFIED' | 'PRACTICE_SIMULATION';
  verificationStatus:
    | 'DRAFT'
    | 'UNDER_REVIEW'
    | 'VERIFIED'
    | 'VERIFIED_PUBLIC_PATTERN'
    | 'PRACTICE_SIMULATION';
  publicationStatus: QuestionPublicationStatus;
  durationSeconds: number;
  totalQuestions: number;
  defaultPositiveMarks: string;
  defaultNegativeMarks: string;
  unattemptedMarks: string;
  passingPercentage?: string;
  sources: {
    sourceId: string;
    sourceTitle: string;
    issuingAuthority: string;
    officialUrl: string;
    verificationDateEpochMs: number;
    applicableExamNote: string;
  }[];
  sections: {
    sectionId: string;
    orderIndex: number;
    title: string;
    questionCount: number;
    positiveMarks: string;
    negativeMarks: string;
    unattemptedMarks: string;
    filterSubjectIds: string[];
    filterTopicId?: string;
    filterExamId?: string;
  }[];
  contentVersion: number;
  authorUid: string;
  reviewerUid?: string;
  updatedByUid: string;
  updatedAtEpochMs: number;
}

export type ReportType =
  | 'WRONG_ANSWER'
  | 'TYPO_GRAMMAR'
  | 'OUTDATED_FACT'
  | 'AMBIGUOUS_QUESTION'
  | 'SYLLABUS_MISMATCH'
  | 'OTHER';

export interface CandidateQuestionReport {
  userId: string;
  reportId: string;
  questionId: string;
  contentVersion: number;
  reportType: ReportType;
  details: string;
  createdAtEpochMs: number;
}

export interface ReportTriageRecord {
  questionId: string;
  triageStatus: 'OPEN' | 'UNDER_REVIEW' | 'FLAGGED' | 'RESOLVED_CORRECTED' | 'RETIRED' | 'DISMISSED';
  distinctReporterCount: number;
  recent7DayDistinctReporterCount: number;
  priorityThresholdReached: boolean;
  thresholdRuleApplied: 'CLIENT_ADMIN_7D_3_DISTINCT_REPORTERS';
  triagedByUid: string;
  notes: string;
  updatedAtEpochMs: number;
}

export interface ContentPackCatalogDescriptor {
  packId: string;
  title: string;
  description: string;
  packType: 'QUESTIONS' | 'MOCK_BLUEPRINTS' | 'COMBINED';
  isFree: true;
  latestVersion: number;
  downloadUrl: string;
  sha256: string;
  sizeBytes: number;
  uncompressedSizeBytes: number;
  questionCount: number;
  blueprintCount: number;
  minAppVersionCode: number;
  schemaVersion: number;
  sourceRevision: number;
  packStatus: 'PUBLISHED' | 'ROLLED_BACK';
  subjectsCovered: string[];
  examsCovered: string[];
  publishedByUid?: string;
  updatedAtEpochMs?: number;
}

export interface AdminAuditLog {
  logId: string;
  actorUid: string;
  actorRole: AdminRole;
  action: string;
  targetType: string;
  targetId: string;
  details: string;
  createdAtEpochMs: number;
}
