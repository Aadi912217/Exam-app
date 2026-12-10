import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import App from '../../App';
import { computeNormalizedStemHash, detectQuestionDuplicates } from '../duplicateDetector';
import { evaluateReviewerApprovalGate } from '../lifecycle';
import { compileContentPackBundle } from '../packCompiler';
import { hasPermission, isValidAdminClaims } from '../permissions';
import { aggregateReportsByQuestion } from '../reportModeration';
import type { AdminSessionClaims, EditorialQuestion } from '../types';
import { ReviewQueuePage } from '../../pages/QuestionsSection';
import { SEED_SUBJECTS, SEED_TOPICS } from '../catalogSeed';

function sampleQuestion(overrides: Partial<EditorialQuestion> = {}): EditorialQuestion {
  return {
    questionId: 'q_sample_1',
    statement: 'Which constitutional document passed in 1949 defined the guiding principles of Pakistan?',
    options: [
      { optionId: 'opt_a', label: 'A', text: 'Objectives Resolution', orderIndex: 0 },
      { optionId: 'opt_b', label: 'B', text: 'Lahore Resolution', orderIndex: 1 },
      { optionId: 'opt_c', label: 'C', text: 'Simla Deputation', orderIndex: 2 },
      { optionId: 'opt_d', label: 'D', text: 'Lucknow Pact', orderIndex: 3 },
    ],
    correctOptionId: 'opt_a',
    explanation: 'The Objectives Resolution was adopted on 12 March 1949.',
    distractorExplanation: 'Lahore Resolution was 1940, Simla Deputation 1906, and Lucknow Pact 1916.',
    subjectId: 'pak_studies',
    topicId: 'pak_constitutional_history',
    difficulty: 'MEDIUM',
    language: 'en',
    examMappings: [
      { examId: 'fpsc_general_recruitment', mappingType: 'PRIMARY', sourceReference: 'FPSC Outline' },
    ],
    sourceTitle: 'Constitutional History of Pakistan',
    sourceReference: 'Constituent Assembly Debates, 12 March 1949',
    verificationStatus: 'UNDER_REVIEW',
    publicationStatus: 'UNPUBLISHED',
    contentVersion: 1,
    normalizedStemHash: '',
    isAiDraft: false,
    aiReviewedByHuman: true,
    isCurrentAffairs: false,
    authorUid: 'author_1',
    updatedByUid: 'author_1',
    createdAtEpochMs: 1733600000000,
    updatedAtEpochMs: 1733600000000,
    ...overrides,
  };
}

describe('Admin RBAC & Lifecycle Enforcement', () => {
  it('enforces valid admin custom claims and separates editor vs reviewer vs moderator roles', () => {
    const candidate: AdminSessionClaims = {
      uid: 'u1',
      email: 'u1@example.com',
      displayName: 'User',
      admin: false,
      adminRole: null,
    };
    expect(isValidAdminClaims(candidate)).toBe(false);
    expect(hasPermission(candidate, 'AUTHOR_CONTENT')).toBe(false);

    const editor: AdminSessionClaims = { ...candidate, admin: true, adminRole: 'CONTENT_EDITOR' };
    expect(hasPermission(editor, 'AUTHOR_CONTENT')).toBe(true);
    expect(hasPermission(editor, 'REVIEW_AND_PUBLISH_CONTENT')).toBe(false);
    expect(hasPermission(editor, 'MODERATE_REPORTS')).toBe(false);

    const moderator: AdminSessionClaims = { ...candidate, admin: true, adminRole: 'REPORT_MODERATOR' };
    expect(hasPermission(moderator, 'MODERATE_REPORTS')).toBe(true);
    expect(hasPermission(moderator, 'AUTHOR_CONTENT')).toBe(false);
  });

  it('blocks self-approval even by SUPER_ADMIN and blocks unreviewed AI drafts', () => {
    const authorReviewer: AdminSessionClaims = {
      uid: 'author_1',
      email: 'rev@example.com',
      displayName: 'Reviewer',
      admin: true,
      adminRole: 'SUPER_ADMIN',
    };
    const selfOwned = sampleQuestion({ authorUid: 'author_1' });
    const selfGate = evaluateReviewerApprovalGate(selfOwned, authorReviewer);
    expect(selfGate.allowed).toBe(false);
    expect(selfGate.reasons.some((r) => r.includes('cannot verify or publish their own'))).toBe(true);

    const independentReviewer: AdminSessionClaims = {
      uid: 'reviewer_2',
      email: 'rev2@example.com',
      displayName: 'Independent Reviewer',
      admin: true,
      adminRole: 'CONTENT_REVIEWER',
    };
    const aiUnreviewed = sampleQuestion({
      authorUid: 'author_1',
      isAiDraft: true,
      aiReviewedByHuman: false,
    });
    const aiGate = evaluateReviewerApprovalGate(aiUnreviewed, independentReviewer);
    expect(aiGate.allowed).toBe(false);
    expect(aiGate.reasons.some((r) => r.includes('AI-assisted draft'))).toBe(true);

    const peerQuestion = sampleQuestion({ authorUid: 'author_1' });
    expect(evaluateReviewerApprovalGate(peerQuestion, independentReviewer).allowed).toBe(true);
  });
});

describe('Duplicate Stem Detection', () => {
  it('flags exact normalized stem hash duplicates and high-similarity near-duplicates', async () => {
    const stem = 'Which article guarantees freedom of movement in Pakistan?';
    const hash = await computeNormalizedStemHash(stem);
    const existing = [sampleQuestion({ questionId: 'q_old', statement: stem, normalizedStemHash: hash })];

    const exact = await detectQuestionDuplicates(
      '  which ARTICLE guarantees   freedom of movement in pakistan?  ',
      existing,
    );
    expect(exact.length).toBe(1);
    expect(exact[0].matchType).toBe('EXACT_STEM_HASH');

    const near = await detectQuestionDuplicates(
      'Which article guarantees freedom of movement across Pakistan?',
      existing,
    );
    expect(near.length).toBe(1);
    expect(near[0].matchType).toBe('HIGH_SIMILARITY');
  });
});

describe('Report Moderation 7-Day Threshold Aggregator', () => {
  it('requires >= 3 distinct reporters in 7 days and counts duplicate reports from same user once', () => {
    const now = 1_765_152_000_000;
    const sameUserFlood = [
      { userId: 'u1', reportId: 'r1', questionId: 'q_flood', contentVersion: 1, reportType: 'WRONG_ANSWER' as const, details: 'a', createdAtEpochMs: now - 1000 },
      { userId: 'u1', reportId: 'r2', questionId: 'q_flood', contentVersion: 1, reportType: 'WRONG_ANSWER' as const, details: 'b', createdAtEpochMs: now - 2000 },
      { userId: 'u1', reportId: 'r3', questionId: 'q_flood', contentVersion: 1, reportType: 'WRONG_ANSWER' as const, details: 'c', createdAtEpochMs: now - 3000 },
      { userId: 'u1', reportId: 'r4', questionId: 'q_priority', contentVersion: 1, reportType: 'OUTDATED_FACT' as const, details: 'x', createdAtEpochMs: now - 10_000 },
      { userId: 'u2', reportId: 'r5', questionId: 'q_priority', contentVersion: 1, reportType: 'OUTDATED_FACT' as const, details: 'y', createdAtEpochMs: now - 20_000 },
      { userId: 'u3', reportId: 'r6', questionId: 'q_priority', contentVersion: 1, reportType: 'OUTDATED_FACT' as const, details: 'z', createdAtEpochMs: now - 30_000 },
    ];

    const items = aggregateReportsByQuestion(sameUserFlood, {}, now);
    const floodItem = items.find((i) => i.questionId === 'q_flood')!;
    const priorityItem = items.find((i) => i.questionId === 'q_priority')!;

    expect(floodItem.distinctReporterCount).toBe(1);
    expect(floodItem.priorityThresholdReached).toBe(false);
    expect(priorityItem.recent7DayDistinctReporterCount).toBe(3);
    expect(priorityItem.priorityThresholdReached).toBe(true);
  });
});

describe('Admin Content Pack Compiler', () => {
  it('rejects draft/unverified/Current Affairs missing dates and compiles verified bundles with sha256', async () => {
    await expect(
      compileContentPackBundle({
        packId: 'pack_bad',
        packVersion: 1,
        title: 'Bad Pack',
        description: 'Desc',
        baseUrl: 'https://example.web.app/packs',
        minAppVersionCode: 1,
        sourceRevision: 1,
        questions: [sampleQuestion({ verificationStatus: 'DRAFT', publicationStatus: 'UNPUBLISHED' })],
        blueprints: [],
      }),
    ).rejects.toThrow(/VERIFIED\/PUBLISHED/);

    await expect(
      compileContentPackBundle({
        packId: 'pack_ca',
        packVersion: 1,
        title: 'CA Pack',
        description: 'Desc',
        baseUrl: 'https://example.web.app/packs',
        minAppVersionCode: 1,
        sourceRevision: 1,
        questions: [
          sampleQuestion({
            verificationStatus: 'VERIFIED',
            publicationStatus: 'PUBLISHED',
            subjectId: 'current_affairs',
            topicId: 'ca_pakistan_dev',
            isCurrentAffairs: true,
          }),
        ],
        blueprints: [],
      }),
    ).rejects.toThrow(/effectiveDate/);

    const ok = await compileContentPackBundle({
      packId: 'pack_ok',
      packVersion: 1,
      title: 'Verified Pack',
      description: 'Valid',
      baseUrl: 'https://example.web.app/packs',
      minAppVersionCode: 1,
      sourceRevision: 1,
      questions: [
        sampleQuestion({
          verificationStatus: 'VERIFIED',
          publicationStatus: 'PUBLISHED',
          reviewerUid: 'rev_2',
        }),
      ],
      blueprints: [],
    });
    expect(ok.sha256).toHaveLength(64);
    expect(ok.descriptor.sizeBytes).toBeGreaterThan(0);
    expect(ok.descriptor.uncompressedSizeBytes).toBeGreaterThan(ok.descriptor.sizeBytes);
  });
});

describe('Admin UI Components', () => {
  it('renders transparent Not Configured setup guide when Firebase env vars are absent', () => {
    render(<App />);
    expect(screen.getByText(/CadrePrep Editorial CMS — Not Configured/i)).toBeInTheDocument();
  });

  it('disables Approve button when reviewer is the question author', () => {
    const claims: AdminSessionClaims = {
      uid: 'author_1',
      email: 'author@example.com',
      displayName: 'Author',
      admin: true,
      adminRole: 'CONTENT_REVIEWER',
    };
    render(
      <ReviewQueuePage
        questions={[sampleQuestion({ authorUid: 'author_1' })]}
        subjects={SEED_SUBJECTS}
        topics={SEED_TOPICS}
        claims={claims}
        onApprove={async () => {}}
        onFlag={async () => {}}
      />,
    );
    expect(screen.getByText(/question author cannot verify or publish their own question/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Approve & Mark Published/i })).toBeDisabled();
  });
});
