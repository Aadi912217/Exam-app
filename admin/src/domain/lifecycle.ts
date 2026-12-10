import { hasPermission } from './permissions';
import type { AdminSessionClaims, EditorialQuestion } from './types';

export interface ApprovalGateResult {
  allowed: boolean;
  reasons: string[];
}

export function validateQuestionEditorialFields(question: EditorialQuestion): string[] {
  const errors: string[] = [];

  if (!question.statement.trim() || question.statement.trim().length < 5) {
    errors.push('Question statement must be at least 5 characters.');
  }
  if (!question.explanation.trim() || question.explanation.trim().length < 5) {
    errors.push('Detailed explanation must be provided.');
  }
  if (!question.distractorExplanation.trim() || question.distractorExplanation.trim().length < 5) {
    errors.push('Distractor explanation must explain why incorrect options fail.');
  }
  if (!question.sourceTitle.trim() || !question.sourceReference.trim()) {
    errors.push('Verified source title and source reference are mandatory.');
  }
  if (question.options.length !== 4) {
    errors.push('Exactly 4 MCQ options (A, B, C, D) are required.');
  }
  if (question.options.some((o) => !o.text.trim())) {
    errors.push('All 4 options must have non-empty text.');
  }
  if (!question.options.some((o) => o.optionId === question.correctOptionId)) {
    errors.push('Selected correct option does not match options A-D.');
  }
  if (!question.subjectId || !question.topicId) {
    errors.push('Subject and topic must be selected.');
  }
  if (question.isCurrentAffairs) {
    if (
      question.effectiveDateEpochMs === undefined ||
      question.publishedAtEpochMs === undefined ||
      question.reviewDueAtEpochMs === undefined
    ) {
      errors.push('Current Affairs questions require effectiveDate, publishedAt, and reviewDueAt dates.');
    }
  }
  return errors;
}

/**
 * Enforces CadrePrep zero-trust separation of authoring vs verification:
 * - Authors (including SUPER_ADMIN) cannot self-approve or publish their own authored questions.
 * - AI-assisted drafts remain locked from verification/publication until marked human-reviewed.
 * - Unverified/draft items are strictly excluded from public release.
 */
export function evaluateReviewerApprovalGate(
  question: EditorialQuestion,
  claims: AdminSessionClaims | null,
): ApprovalGateResult {
  const reasons: string[] = [...validateQuestionEditorialFields(question)];

  if (!hasPermission(claims, 'REVIEW_AND_PUBLISH_CONTENT')) {
    reasons.push('Current account role lacks REVIEW_AND_PUBLISH_CONTENT permission.');
  }
  if (claims && claims.uid === question.authorUid) {
    reasons.push('Peer review required: question author cannot verify or publish their own question.');
  }
  if (question.isAiDraft && !question.aiReviewedByHuman) {
    reasons.push('AI-assisted draft must complete explicit human fact-checking before verification or publication.');
  }

  return {
    allowed: reasons.length === 0,
    reasons,
  };
}

export function canModerateQuestion(claims: AdminSessionClaims | null): boolean {
  return hasPermission(claims, 'MODERATE_REPORTS');
}

export function isCurrentAffairsReviewStale(
  question: EditorialQuestion,
  nowEpochMs: number = Date.now(),
): boolean {
  if (!question.isCurrentAffairs) return false;
  if (question.reviewDueAtEpochMs === undefined) return true;
  return question.reviewDueAtEpochMs <= nowEpochMs;
}
