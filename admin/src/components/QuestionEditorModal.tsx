import { useEffect, useState } from 'react';
import {
  computeNormalizedStemHash,
  detectQuestionDuplicates,
  type DuplicateMatchWarning,
} from '../domain/duplicateDetector';
import { validateQuestionEditorialFields } from '../domain/lifecycle';
import type {
  EditorialExam,
  EditorialQuestion,
  EditorialSubject,
  EditorialTopic,
  QuestionRevision,
} from '../domain/types';
import { MobilePreviewCard } from './MobilePreviewCard';

interface Props {
  initialQuestion: EditorialQuestion;
  isNew: boolean;
  subjects: EditorialSubject[];
  topics: EditorialTopic[];
  exams: EditorialExam[];
  existingQuestions: EditorialQuestion[];
  revisions: QuestionRevision[];
  onClose: () => void;
  onSave: (question: EditorialQuestion, submitForReview: boolean) => Promise<void>;
}

export function QuestionEditorModal({
  initialQuestion,
  isNew,
  subjects,
  topics,
  exams,
  existingQuestions,
  revisions,
  onClose,
  onSave,
}: Props) {
  const [draft, setDraft] = useState<EditorialQuestion>(initialQuestion);
  const [duplicates, setDuplicates] = useState<DuplicateMatchWarning[]>([]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [selectedRevisionId, setSelectedRevisionId] = useState<string>(
    revisions[0]?.revisionId ?? '',
  );

  const subjectTopics = topics.filter((t) => t.subjectId === draft.subjectId);
  const selectedSubject = subjects.find((s) => s.subjectId === draft.subjectId);
  const selectedTopic = topics.find((t) => t.topicId === draft.topicId);

  useEffect(() => {
    let active = true;
    const timer = setTimeout(async () => {
      const hash = await computeNormalizedStemHash(draft.statement);
      const warnings = await detectQuestionDuplicates(
        draft.statement,
        existingQuestions,
        isNew ? undefined : draft.questionId,
      );
      if (active) {
        setDuplicates(warnings);
        setDraft((prev) => ({ ...prev, normalizedStemHash: hash }));
      }
    }, 220);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [draft.statement, draft.questionId, existingQuestions, isNew]);

  const fieldErrors = validateQuestionEditorialFields(draft);
  const exactDuplicate = duplicates.some((d) => d.matchType === 'EXACT_STEM_HASH');

  async function handleSubmit(submitForReview: boolean) {
    if (exactDuplicate) {
      setError('Exact normalized stem duplicate detected. Resolve duplicate before saving.');
      return;
    }
    if (submitForReview && fieldErrors.length > 0) {
      setError(fieldErrors.join(' '));
      return;
    }
    setSaving(true);
    setError(null);
    try {
      await onSave(draft, submitForReview);
      onClose();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to save draft.');
    } finally {
      setSaving(false);
    }
  }

  const comparedRevision = revisions.find((r) => r.revisionId === selectedRevisionId);

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label="Question Editor">
      <div className="modal-panel">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <div>
            <h2 style={{ margin: 0 }}>
              {isNew ? 'Create Verified MCQ Draft' : `Edit ${draft.questionId} (v${draft.contentVersion})`}
            </h2>
            <div className="mono" style={{ color: '#475569', marginTop: 4 }}>
              Stem SHA-256: {draft.normalizedStemHash.slice(0, 24)}...
            </div>
          </div>
          <button type="button" className="btn" onClick={onClose}>
            Close
          </button>
        </div>

        {error && <div className="banner banner-danger">{error}</div>}
        {duplicates.length > 0 && (
          <div className={`banner ${exactDuplicate ? 'banner-danger' : 'banner-warn'}`}>
            <strong>Duplicate Detection Warning:</strong>
            <ul style={{ margin: '6px 0 0 18px' }}>
              {duplicates.map((d) => (
                <li key={d.questionId}>
                  [{d.matchType} · {(d.similarityScore * 100).toFixed(0)}%] {d.questionId}:{' '}
                  {d.statement.slice(0, 120)}
                </li>
              ))}
            </ul>
          </div>
        )}

        <div className="two-col">
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 10 }}>
              <label>
                <span className="stat-label">Question ID</span>
                <input
                  className="input"
                  value={draft.questionId}
                  disabled={!isNew}
                  onChange={(e) => setDraft({ ...draft, questionId: e.target.value.trim() })}
                />
              </label>
              <label>
                <span className="stat-label">Difficulty</span>
                <select
                  className="select"
                  value={draft.difficulty}
                  onChange={(e) =>
                    setDraft({ ...draft, difficulty: e.target.value as EditorialQuestion['difficulty'] })
                  }
                >
                  <option value="EASY">EASY</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="HARD">HARD</option>
                </select>
              </label>
              <label>
                <span className="stat-label">Language</span>
                <input
                  className="input"
                  value={draft.language}
                  onChange={(e) => setDraft({ ...draft, language: e.target.value.trim() })}
                />
              </label>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
              <label>
                <span className="stat-label">Subject</span>
                <select
                  className="select"
                  value={draft.subjectId}
                  onChange={(e) => {
                    const nextSubjectId = e.target.value;
                    const firstTopic = topics.find((t) => t.subjectId === nextSubjectId);
                    const subj = subjects.find((s) => s.subjectId === nextSubjectId);
                    setDraft({
                      ...draft,
                      subjectId: nextSubjectId,
                      topicId: firstTopic?.topicId ?? '',
                      isCurrentAffairs: Boolean(subj?.supportsTemporalExpiry),
                    });
                  }}
                >
                  {subjects.map((s) => (
                    <option key={s.subjectId} value={s.subjectId}>
                      {s.name}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                <span className="stat-label">Topic</span>
                <select
                  className="select"
                  value={draft.topicId}
                  onChange={(e) => setDraft({ ...draft, topicId: e.target.value })}
                >
                  {subjectTopics.map((t) => (
                    <option key={t.topicId} value={t.topicId}>
                      {t.name}
                    </option>
                  ))}
                </select>
              </label>
            </div>

            <label>
              <span className="stat-label">Question Statement</span>
              <textarea
                className="textarea"
                value={draft.statement}
                onChange={(e) => setDraft({ ...draft, statement: e.target.value })}
              />
            </label>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
              {draft.options.map((opt, idx) => (
                <label key={opt.optionId}>
                  <span className="stat-label">
                    Option {opt.label}{' '}
                    <input
                      type="radio"
                      name="correctOption"
                      checked={draft.correctOptionId === opt.optionId}
                      onChange={() => setDraft({ ...draft, correctOptionId: opt.optionId })}
                    />{' '}
                    Correct
                  </span>
                  <input
                    className="input"
                    value={opt.text}
                    onChange={(e) => {
                      const next = [...draft.options];
                      next[idx] = { ...opt, text: e.target.value };
                      setDraft({ ...draft, options: next });
                    }}
                  />
                </label>
              ))}
            </div>

            <label>
              <span className="stat-label">Explanation</span>
              <textarea
                className="textarea"
                value={draft.explanation}
                onChange={(e) => setDraft({ ...draft, explanation: e.target.value })}
              />
            </label>

            <label>
              <span className="stat-label">Distractor Explanation (Why incorrect choices fail)</span>
              <textarea
                className="textarea"
                value={draft.distractorExplanation}
                onChange={(e) => setDraft({ ...draft, distractorExplanation: e.target.value })}
              />
            </label>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 10 }}>
              <label>
                <span className="stat-label">Source Title</span>
                <input
                  className="input"
                  value={draft.sourceTitle}
                  onChange={(e) => setDraft({ ...draft, sourceTitle: e.target.value })}
                />
              </label>
              <label>
                <span className="stat-label">Source Reference / Edition</span>
                <input
                  className="input"
                  value={draft.sourceReference}
                  onChange={(e) => setDraft({ ...draft, sourceReference: e.target.value })}
                />
              </label>
              <label>
                <span className="stat-label">Source Location (Optional)</span>
                <input
                  className="input"
                  value={draft.sourceLocation ?? ''}
                  onChange={(e) =>
                    setDraft({ ...draft, sourceLocation: e.target.value || undefined })
                  }
                />
              </label>
            </div>

            <div className="card" style={{ padding: 12, marginBottom: 0 }}>
              <div className="stat-label" style={{ marginBottom: 6 }}>
                Exam Mappings
              </div>
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
                {exams.map((exam) => {
                  const mapped = draft.examMappings.some((m) => m.examId === exam.examId);
                  return (
                    <label key={exam.examId} style={{ fontSize: '0.82rem', display: 'flex', gap: 4 }}>
                      <input
                        type="checkbox"
                        checked={mapped}
                        onChange={(e) => {
                          if (e.target.checked) {
                            setDraft({
                              ...draft,
                              examMappings: [
                                ...draft.examMappings,
                                {
                                  examId: exam.examId,
                                  mappingType: 'PRIMARY',
                                  sourceReference: exam.title,
                                },
                              ],
                            });
                          } else {
                            setDraft({
                              ...draft,
                              examMappings: draft.examMappings.filter((m) => m.examId !== exam.examId),
                            });
                          }
                        }}
                      />
                      {exam.title}
                    </label>
                  );
                })}
              </div>
            </div>

            <div style={{ display: 'flex', gap: 18, flexWrap: 'wrap', alignItems: 'center' }}>
              <label style={{ fontSize: '0.84rem' }}>
                <input
                  type="checkbox"
                  checked={draft.isAiDraft}
                  onChange={(e) =>
                    setDraft({
                      ...draft,
                      isAiDraft: e.target.checked,
                      aiReviewedByHuman: e.target.checked ? false : true,
                    })
                  }
                />{' '}
                AI-Assisted Draft
              </label>
              {draft.isAiDraft && (
                <label style={{ fontSize: '0.84rem' }}>
                  <input
                    type="checkbox"
                    checked={draft.aiReviewedByHuman}
                    onChange={(e) => setDraft({ ...draft, aiReviewedByHuman: e.target.checked })}
                  />{' '}
                  Human Fact-Check Verified
                </label>
              )}
              <label style={{ fontSize: '0.84rem' }}>
                <input
                  type="checkbox"
                  checked={draft.isCurrentAffairs}
                  onChange={(e) => setDraft({ ...draft, isCurrentAffairs: e.target.checked })}
                />{' '}
                Current Affairs Temporal Item
              </label>
            </div>

            {draft.isCurrentAffairs && (
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 10 }}>
                <label>
                  <span className="stat-label">Effective Date (Epoch ms)</span>
                  <input
                    type="number"
                    className="input"
                    value={draft.effectiveDateEpochMs ?? ''}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        effectiveDateEpochMs: e.target.value ? Number(e.target.value) : undefined,
                      })
                    }
                  />
                </label>
                <label>
                  <span className="stat-label">Published Date (Epoch ms)</span>
                  <input
                    type="number"
                    className="input"
                    value={draft.publishedAtEpochMs ?? ''}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        publishedAtEpochMs: e.target.value ? Number(e.target.value) : undefined,
                      })
                    }
                  />
                </label>
                <label>
                  <span className="stat-label">Review Due Date (Epoch ms)</span>
                  <input
                    type="number"
                    className="input"
                    value={draft.reviewDueAtEpochMs ?? ''}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        reviewDueAtEpochMs: e.target.value ? Number(e.target.value) : undefined,
                      })
                    }
                  />
                </label>
              </div>
            )}

            <div style={{ display: 'flex', gap: 10, marginTop: 8 }}>
              <button
                type="button"
                className="btn"
                disabled={saving || exactDuplicate}
                onClick={() => handleSubmit(false)}
              >
                Save as DRAFT
              </button>
              <button
                type="button"
                className="btn btn-primary"
                disabled={saving || exactDuplicate || fieldErrors.length > 0}
                onClick={() => handleSubmit(true)}
              >
                Submit for Independent Review
              </button>
            </div>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
            <MobilePreviewCard
              question={draft}
              subjectName={selectedSubject?.name ?? draft.subjectId}
              topicName={selectedTopic?.name ?? draft.topicId}
            />

            {revisions.length > 0 && (
              <div className="card" style={{ marginBottom: 0 }}>
                <h4 style={{ marginTop: 0 }}>Revision History & Snapshot Diff</h4>
                <select
                  className="select"
                  value={selectedRevisionId}
                  onChange={(e) => setSelectedRevisionId(e.target.value)}
                >
                  {revisions.map((r) => (
                    <option key={r.revisionId} value={r.revisionId}>
                      v{r.contentVersion} · {r.action} · {r.actorRole} (
                      {new Date(r.createdAtEpochMs).toLocaleDateString()})
                    </option>
                  ))}
                </select>
                {comparedRevision && (
                  <div style={{ fontSize: '0.8rem', marginTop: 10 }}>
                    <div>
                      <strong>Revision Statement:</strong>{' '}
                      {comparedRevision.snapshot.statement ?? '—'}
                    </div>
                    <div style={{ marginTop: 6 }}>
                      <strong>Diff Status:</strong>{' '}
                      {comparedRevision.snapshot.statement === draft.statement
                        ? 'Statement matches current draft'
                        : 'Statement modified since this snapshot'}
                    </div>
                    <div style={{ marginTop: 4, color: '#475569' }}>{comparedRevision.summary}</div>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
