import { useMemo, useState } from 'react';
import { evaluateReviewerApprovalGate } from '../domain/lifecycle';
import { hasPermission } from '../domain/permissions';
import type {
  AdminSessionClaims,
  EditorialExam,
  EditorialQuestion,
  EditorialSubject,
  EditorialTopic,
  QuestionRevision,
} from '../domain/types';
import { MobilePreviewCard } from '../components/MobilePreviewCard';
import { QuestionEditorModal } from '../components/QuestionEditorModal';

interface QuestionsDirectoryProps {
  questions: EditorialQuestion[];
  subjects: EditorialSubject[];
  topics: EditorialTopic[];
  exams: EditorialExam[];
  revisions: QuestionRevision[];
  claims: AdminSessionClaims;
  onSaveDraft: (question: EditorialQuestion, isNew: boolean, submitForReview: boolean) => Promise<void>;
}

function buildBlankDraft(
  claims: AdminSessionClaims,
  subjects: EditorialSubject[],
  topics: EditorialTopic[],
): EditorialQuestion {
  const subj = subjects[0]?.subjectId ?? 'pak_studies';
  const topic = topics.find((t) => t.subjectId === subj)?.topicId ?? 'pak_constitutional_history';
  return {
    questionId: `q_${Date.now()}`,
    statement: '',
    options: [
      { optionId: 'opt_a', label: 'A', text: '', orderIndex: 0 },
      { optionId: 'opt_b', label: 'B', text: '', orderIndex: 1 },
      { optionId: 'opt_c', label: 'C', text: '', orderIndex: 2 },
      { optionId: 'opt_d', label: 'D', text: '', orderIndex: 3 },
    ],
    correctOptionId: 'opt_a',
    explanation: '',
    distractorExplanation: '',
    subjectId: subj,
    topicId: topic,
    difficulty: 'MEDIUM',
    language: 'en',
    examMappings: [],
    sourceTitle: '',
    sourceReference: '',
    verificationStatus: 'DRAFT',
    publicationStatus: 'UNPUBLISHED',
    contentVersion: 1,
    normalizedStemHash: '',
    isAiDraft: false,
    aiReviewedByHuman: true,
    isCurrentAffairs: Boolean(subjects[0]?.supportsTemporalExpiry),
    authorUid: claims.uid,
    updatedByUid: claims.uid,
    createdAtEpochMs: Date.now(),
    updatedAtEpochMs: Date.now(),
  };
}

export function QuestionsDirectoryPage({
  questions,
  subjects,
  topics,
  exams,
  revisions,
  claims,
  onSaveDraft,
}: QuestionsDirectoryProps) {
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [editing, setEditing] = useState<{ question: EditorialQuestion; isNew: boolean } | null>(null);

  const canAuthor = hasPermission(claims, 'AUTHOR_CONTENT');

  const filtered = useMemo(() => {
    return questions.filter((q) => {
      if (statusFilter !== 'ALL' && q.verificationStatus !== statusFilter) return false;
      if (search.trim()) {
        const needle = search.toLowerCase();
        return (
          q.questionId.toLowerCase().includes(needle) ||
          q.statement.toLowerCase().includes(needle) ||
          q.sourceTitle.toLowerCase().includes(needle)
        );
      }
      return true;
    });
  }, [questions, search, statusFilter]);

  return (
    <div>
      <div className="card" style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
        <input
          className="input"
          style={{ maxWidth: 320 }}
          placeholder="Search statement, ID, or source..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <select
          className="select"
          style={{ maxWidth: 220 }}
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
        >
          <option value="ALL">All Verification States</option>
          <option value="DRAFT">DRAFT</option>
          <option value="UNDER_REVIEW">UNDER_REVIEW</option>
          <option value="VERIFIED">VERIFIED</option>
          <option value="FLAGGED">FLAGGED</option>
          <option value="RETIRED">RETIRED</option>
        </select>
        {canAuthor && (
          <button
            type="button"
            className="btn btn-primary"
            onClick={() =>
              setEditing({
                question: buildBlankDraft(claims, subjects, topics),
                isNew: true,
              })
            }
          >
            New Question Draft
          </button>
        )}
      </div>

      <div className="card">
        <table className="table">
          <thead>
            <tr>
              <th>Question</th>
              <th>Subject / Topic</th>
              <th>Verification</th>
              <th>Publication</th>
              <th>Version</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {filtered.length === 0 ? (
              <tr>
                <td colSpan={6} style={{ color: '#475569' }}>
                  No editorial questions found matching current filters.
                </td>
              </tr>
            ) : (
              filtered.map((q) => (
                <tr key={q.questionId}>
                  <td>
                    <div style={{ fontWeight: 600 }}>{q.statement.slice(0, 110)}</div>
                    <div className="mono" style={{ color: '#64748b' }}>
                      {q.questionId} · Source: {q.sourceTitle || 'Missing'}
                      {q.isAiDraft && !q.aiReviewedByHuman && ' · AI UNREVIEWED'}
                    </div>
                  </td>
                  <td>
                    <div>{subjects.find((s) => s.subjectId === q.subjectId)?.name ?? q.subjectId}</div>
                    <div style={{ fontSize: '0.78rem', color: '#64748b' }}>
                      {topics.find((t) => t.topicId === q.topicId)?.name ?? q.topicId}
                    </div>
                  </td>
                  <td>
                    <span
                      className={`badge ${
                        q.verificationStatus === 'VERIFIED'
                          ? 'badge-green'
                          : q.verificationStatus === 'FLAGGED' || q.verificationStatus === 'RETIRED'
                            ? 'badge-red'
                            : 'badge-amber'
                      }`}
                    >
                      {q.verificationStatus}
                    </span>
                  </td>
                  <td>
                    <span className={`badge ${q.publicationStatus === 'PUBLISHED' ? 'badge-blue' : ''}`}>
                      {q.publicationStatus}
                    </span>
                  </td>
                  <td>v{q.contentVersion}</td>
                  <td>
                    {canAuthor && (
                      <button
                        type="button"
                        className="btn"
                        onClick={() => setEditing({ question: q, isNew: false })}
                      >
                        Edit / Preview
                      </button>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {editing && (
        <QuestionEditorModal
          initialQuestion={editing.question}
          isNew={editing.isNew}
          subjects={subjects}
          topics={topics}
          exams={exams}
          existingQuestions={questions}
          revisions={revisions.filter((r) => r.questionId === editing.question.questionId)}
          onClose={() => setEditing(null)}
          onSave={async (updated, submitForReview) => {
            await onSaveDraft(updated, editing.isNew, submitForReview);
          }}
        />
      )}
    </div>
  );
}

interface ReviewQueueProps {
  questions: EditorialQuestion[];
  subjects: EditorialSubject[];
  topics: EditorialTopic[];
  claims: AdminSessionClaims;
  onApprove: (question: EditorialQuestion, publishImmediately: boolean) => Promise<void>;
  onFlag: (question: EditorialQuestion, reason: string) => Promise<void>;
}

export function ReviewQueuePage({
  questions,
  subjects,
  topics,
  claims,
  onApprove,
  onFlag,
}: ReviewQueueProps) {
  const pending = questions.filter((q) => q.verificationStatus === 'UNDER_REVIEW');
  const [selectedId, setSelectedId] = useState<string>(pending[0]?.questionId ?? '');
  const [rejectNote, setRejectNote] = useState('');
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const selected = pending.find((q) => q.questionId === selectedId) ?? pending[0];
  const gate = selected ? evaluateReviewerApprovalGate(selected, claims) : null;

  async function runApprove(publishNow: boolean) {
    if (!selected) return;
    setBusy(true);
    setStatusMessage(null);
    try {
      await onApprove(selected, publishNow);
      setStatusMessage(
        publishNow
          ? `Approved and published ${selected.questionId} v${selected.contentVersion}.`
          : `Verified ${selected.questionId} v${selected.contentVersion}.`,
      );
    } catch (e) {
      setStatusMessage(e instanceof Error ? e.message : 'Approval failed.');
    } finally {
      setBusy(false);
    }
  }

  async function runFlag() {
    if (!selected) return;
    setBusy(true);
    setStatusMessage(null);
    try {
      await onFlag(selected, rejectNote || 'Returned by reviewer for source or clarity revision.');
      setRejectNote('');
      setStatusMessage(`Flagged ${selected.questionId} for editorial revision.`);
    } catch (e) {
      setStatusMessage(e instanceof Error ? e.message : 'Flagging failed.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      {statusMessage && <div className="banner banner-info">{statusMessage}</div>}
      {pending.length === 0 ? (
        <div className="card">No questions currently queued in UNDER_REVIEW status.</div>
      ) : (
        <div className="two-col">
          <div className="card">
            <h3 style={{ marginTop: 0 }}>Pending Peer Verification ({pending.length})</h3>
            <table className="table">
              <thead>
                <tr>
                  <th>Question</th>
                  <th>Author</th>
                  <th>Select</th>
                </tr>
              </thead>
              <tbody>
                {pending.map((q) => (
                  <tr key={q.questionId}>
                    <td>
                      <div style={{ fontWeight: 600 }}>{q.statement.slice(0, 90)}</div>
                      <div className="mono">{q.questionId}</div>
                    </td>
                    <td className="mono">{q.authorUid.slice(0, 12)}</td>
                    <td>
                      <button
                        type="button"
                        className="btn"
                        onClick={() => setSelectedId(q.questionId)}
                      >
                        Inspect
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {selected && gate && (
            <div className="card">
              <h3 style={{ marginTop: 0 }}>Side-by-Side Verification Inspector</h3>
              <MobilePreviewCard
                question={selected}
                subjectName={subjects.find((s) => s.subjectId === selected.subjectId)?.name ?? selected.subjectId}
                topicName={topics.find((t) => t.topicId === selected.topicId)?.name ?? selected.topicId}
              />

              <div style={{ marginTop: 14 }}>
                <div className="stat-label">Peer-Review Safety Gate</div>
                {!gate.allowed ? (
                  <div className="banner banner-danger" style={{ marginTop: 8 }}>
                    {gate.reasons.map((r) => (
                      <div key={r}>{r}</div>
                    ))}
                  </div>
                ) : (
                  <div className="banner banner-info" style={{ marginTop: 8 }}>
                    All editorial fields, source citations, and independent-reviewer checks passed.
                  </div>
                )}

                <label style={{ display: 'block', marginTop: 10 }}>
                  <span className="stat-label">Return / Flag Reason</span>
                  <input
                    className="input"
                    value={rejectNote}
                    onChange={(e) => setRejectNote(e.target.value)}
                    placeholder="Reason if returning or flagging..."
                  />
                </label>

                <div style={{ display: 'flex', gap: 10, marginTop: 12, flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="btn btn-primary"
                    disabled={!gate.allowed || busy}
                    onClick={() => runApprove(true)}
                  >
                    Approve & Mark Published
                  </button>
                  <button
                    type="button"
                    className="btn"
                    disabled={!gate.allowed || busy}
                    onClick={() => runApprove(false)}
                  >
                    Verify Only (Unpublished)
                  </button>
                  <button
                    type="button"
                    className="btn btn-danger"
                    disabled={busy || !hasPermission(claims, 'MODERATE_REPORTS')}
                    onClick={runFlag}
                  >
                    Flag / Return
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
