import { useState } from 'react';
import { isCurrentAffairsReviewStale } from '../domain/lifecycle';
import { hasPermission } from '../domain/permissions';
import type {
  AdminSessionClaims,
  EditorialAuthority,
  EditorialExam,
  EditorialMockBlueprint,
  EditorialQuestion,
  EditorialSubject,
  EditorialSyllabus,
  EditorialTopic,
} from '../domain/types';

export function TaxonomyPage({
  subjects,
  topics,
  claims,
  onSaveSubject,
  onSaveTopic,
}: {
  subjects: EditorialSubject[];
  topics: EditorialTopic[];
  claims: AdminSessionClaims;
  onSaveSubject: (subject: EditorialSubject) => Promise<void>;
  onSaveTopic: (topic: EditorialTopic) => Promise<void>;
}) {
  const canManage = hasPermission(claims, 'MANAGE_TAXONOMY');
  const [subjectId, setSubjectId] = useState('');
  const [subjectName, setSubjectName] = useState('');
  const [topicId, setTopicId] = useState('');
  const [topicSubjectId, setTopicSubjectId] = useState(subjects[0]?.subjectId ?? 'pak_studies');
  const [topicName, setTopicName] = useState('');
  const [message, setMessage] = useState<string | null>(null);

  return (
    <div className="two-col">
      <div className="card">
        <h3 style={{ marginTop: 0 }}>Subjects ({subjects.length})</h3>
        {message && <div className="banner banner-info">{message}</div>}
        <table className="table">
          <thead>
            <tr>
              <th>ID</th>
              <th>Name</th>
              <th>Temporal Expiry</th>
            </tr>
          </thead>
          <tbody>
            {subjects.map((s) => (
              <tr key={s.subjectId}>
                <td className="mono">{s.subjectId}</td>
                <td>{s.name}</td>
                <td>{s.supportsTemporalExpiry ? 'Yes (Dated Events)' : 'No'}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {canManage && (
          <div style={{ display: 'flex', gap: 8, marginTop: 12 }}>
            <input
              className="input"
              placeholder="new_subject_id"
              value={subjectId}
              onChange={(e) => setSubjectId(e.target.value.trim())}
            />
            <input
              className="input"
              placeholder="Display Name"
              value={subjectName}
              onChange={(e) => setSubjectName(e.target.value)}
            />
            <button
              type="button"
              className="btn btn-primary"
              disabled={!subjectId || !subjectName}
              onClick={async () => {
                await onSaveSubject({
                  subjectId,
                  name: subjectName,
                  description: `${subjectName} syllabus domain.`,
                  displayOrder: subjects.length + 1,
                  supportsTemporalExpiry: false,
                  active: true,
                });
                setSubjectId('');
                setSubjectName('');
                setMessage('Subject saved cleanly.');
              }}
            >
              Save Subject
            </button>
          </div>
        )}
      </div>

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Topics ({topics.length})</h3>
        <table className="table">
          <thead>
            <tr>
              <th>Topic ID</th>
              <th>Subject</th>
              <th>Name</th>
            </tr>
          </thead>
          <tbody>
            {topics.slice(0, 18).map((t) => (
              <tr key={t.topicId}>
                <td className="mono">{t.topicId}</td>
                <td className="mono">{t.subjectId}</td>
                <td>{t.name}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {canManage && (
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr auto', gap: 8, marginTop: 12 }}>
            <select
              className="select"
              value={topicSubjectId}
              onChange={(e) => setTopicSubjectId(e.target.value)}
            >
              {subjects.map((s) => (
                <option key={s.subjectId} value={s.subjectId}>
                  {s.name}
                </option>
              ))}
            </select>
            <input
              className="input"
              placeholder="new_topic_id"
              value={topicId}
              onChange={(e) => setTopicId(e.target.value.trim())}
            />
            <input
              className="input"
              placeholder="Topic Name"
              value={topicName}
              onChange={(e) => setTopicName(e.target.value)}
            />
            <button
              type="button"
              className="btn btn-primary"
              disabled={!topicId || !topicName}
              onClick={async () => {
                await onSaveTopic({
                  topicId,
                  subjectId: topicSubjectId,
                  name: topicName,
                  description: `${topicName} preparation topic.`,
                  displayOrder: topics.length + 1,
                  active: true,
                });
                setTopicId('');
                setTopicName('');
                setMessage('Topic saved cleanly.');
              }}
            >
              Add Topic
            </button>
          </div>
        )}
      </div>
    </div>
  );
}

export function ExaminationsPage({
  authorities,
  exams,
  syllabi,
  claims,
  onUpdateExam,
}: {
  authorities: EditorialAuthority[];
  exams: EditorialExam[];
  syllabi: EditorialSyllabus[];
  claims: AdminSessionClaims;
  onUpdateExam: (exam: EditorialExam) => Promise<void>;
}) {
  const canEdit = hasPermission(claims, 'MANAGE_TAXONOMY');
  const [editingExam, setEditingExam] = useState<EditorialExam | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  return (
    <div>
      {notice && <div className="banner banner-info">{notice}</div>}
      <div className="banner banner-warn">
        CadrePrep prepares candidates independently and holds no official affiliation with FPSC, PPSC, NTS, ETEA, KPPSC, or Gilgit-Baltistan testing bodies.
        Unverified pattern metrics remain explicitly <span className="mono">UNVERIFIED_PENDING_OFFICIAL_SOURCE</span> with nullable counts until an official source URL is verified.
      </div>

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Recruitment Categories & Examination Patterns</h3>
        <table className="table">
          <thead>
            <tr>
              <th>Category / Exam</th>
              <th>Pattern Status</th>
              <th>Verified Metrics</th>
              <th>Official Portal</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {exams.map((ex) => {
              const auth = authorities.find((a) => a.authorityId === ex.authorityId);
              return (
                <tr key={ex.examId}>
                  <td>
                    <div style={{ fontWeight: 600 }}>{ex.title}</div>
                    <div style={{ fontSize: '0.78rem', color: '#475569' }}>
                      {auth?.fullName ?? ex.authorityId} · {auth?.classificationLabel ?? ''}
                    </div>
                  </td>
                  <td>
                    <span
                      className={`badge ${
                        ex.patternVerificationStatus === 'VERIFIED_PUBLIC_PATTERN'
                          ? 'badge-green'
                          : 'badge-amber'
                      }`}
                    >
                      {ex.patternVerificationStatus}
                    </span>
                  </td>
                  <td>
                    {ex.totalQuestionsPattern && ex.durationMinutesPattern
                      ? `${ex.totalQuestionsPattern} MCQs · ${ex.durationMinutesPattern} min`
                      : 'Pending official-source verification (nullable)'}
                  </td>
                  <td className="mono">{ex.officialSourceUrl}</td>
                  <td>
                    {canEdit && (
                      <button
                        type="button"
                        className="btn"
                        onClick={() => setEditingExam({ ...ex })}
                      >
                        Edit Pattern
                      </button>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      {editingExam && (
        <div className="card">
          <h4 style={{ marginTop: 0 }}>Edit Official Pattern Verification: {editingExam.title}</h4>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 10 }}>
            <label>
              <span className="stat-label">Pattern Status</span>
              <select
                className="select"
                value={editingExam.patternVerificationStatus}
                onChange={(e) =>
                  setEditingExam({
                    ...editingExam,
                    patternVerificationStatus: e.target.value as EditorialExam['patternVerificationStatus'],
                  })
                }
              >
                <option value="UNVERIFIED_PENDING_OFFICIAL_SOURCE">
                  UNVERIFIED_PENDING_OFFICIAL_SOURCE
                </option>
                <option value="VERIFIED_PUBLIC_PATTERN">VERIFIED_PUBLIC_PATTERN</option>
              </select>
            </label>
            <label>
              <span className="stat-label">Verified Question Count (leave blank if unverified)</span>
              <input
                type="number"
                className="input"
                value={editingExam.totalQuestionsPattern ?? ''}
                onChange={(e) =>
                  setEditingExam({
                    ...editingExam,
                    totalQuestionsPattern: e.target.value ? Number(e.target.value) : undefined,
                  })
                }
              />
            </label>
            <label>
              <span className="stat-label">Duration Minutes (leave blank if unverified)</span>
              <input
                type="number"
                className="input"
                value={editingExam.durationMinutesPattern ?? ''}
                onChange={(e) =>
                  setEditingExam({
                    ...editingExam,
                    durationMinutesPattern: e.target.value ? Number(e.target.value) : undefined,
                  })
                }
              />
            </label>
          </div>
          <div style={{ display: 'flex', gap: 8, marginTop: 12 }}>
            <button
              type="button"
              className="btn btn-primary"
              onClick={async () => {
                await onUpdateExam(editingExam);
                setEditingExam(null);
                setNotice('Exam pattern verification state updated.');
              }}
            >
              Save Pattern State
            </button>
            <button type="button" className="btn" onClick={() => setEditingExam(null)}>
              Cancel
            </button>
          </div>
        </div>
      )}

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Official Syllabi ({syllabi.length})</h3>
        {syllabi.length === 0 ? (
          <div style={{ color: '#475569' }}>
            No verified official syllabus records uploaded yet. Unverified exam patterns do not publish invented weightages.
          </div>
        ) : (
          <table className="table">
            <thead>
              <tr>
                <th>Title</th>
                <th>Exam</th>
                <th>Verification</th>
              </tr>
            </thead>
            <tbody>
              {syllabi.map((s) => (
                <tr key={s.syllabusId}>
                  <td>{s.title}</td>
                  <td className="mono">{s.examId}</td>
                  <td>
                    <span className="badge">{s.verificationStatus}</span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}

export function CurrentAffairsQueuePage({ questions }: { questions: EditorialQuestion[] }) {
  const currentAffairs = questions.filter(
    (q) => q.isCurrentAffairs || q.subjectId === 'current_affairs',
  );
  const staleItems = currentAffairs.filter((q) => isCurrentAffairsReviewStale(q));

  return (
    <div className="card">
      <h3 style={{ marginTop: 0 }}>
        Current Affairs Freshness & Review Due Queue ({staleItems.length} stale / {currentAffairs.length} total)
      </h3>
      <table className="table">
        <thead>
          <tr>
            <th>Question</th>
            <th>Effective Date</th>
            <th>Review Due Date</th>
            <th>Freshness Status</th>
          </tr>
        </thead>
        <tbody>
          {currentAffairs.length === 0 ? (
            <tr>
              <td colSpan={4} style={{ color: '#475569' }}>
                No Current Affairs editorial questions yet.
              </td>
            </tr>
          ) : (
            currentAffairs.map((q) => {
              const stale = isCurrentAffairsReviewStale(q);
              return (
                <tr key={q.questionId}>
                  <td>
                    <div style={{ fontWeight: 600 }}>{q.statement.slice(0, 96)}</div>
                    <div className="mono">{q.questionId}</div>
                  </td>
                  <td>
                    {q.effectiveDateEpochMs
                      ? new Date(q.effectiveDateEpochMs).toISOString().slice(0, 10)
                      : 'Missing'}
                  </td>
                  <td>
                    {q.reviewDueAtEpochMs
                      ? new Date(q.reviewDueAtEpochMs).toISOString().slice(0, 10)
                      : 'Missing'}
                  </td>
                  <td>
                    <span className={`badge ${stale ? 'badge-red' : 'badge-green'}`}>
                      {stale ? 'STALE / REVIEW DUE' : 'CURRENT'}
                    </span>
                  </td>
                </tr>
              );
            })
          )}
        </tbody>
      </table>
    </div>
  );
}

export function MockBlueprintsPage({
  blueprints,
  subjects,
  exams,
  claims,
  onSaveBlueprint,
}: {
  blueprints: EditorialMockBlueprint[];
  subjects: EditorialSubject[];
  exams: EditorialExam[];
  claims: AdminSessionClaims;
  onSaveBlueprint: (blueprint: EditorialMockBlueprint, isNew: boolean) => Promise<void>;
}) {
  const canAuthor = hasPermission(claims, 'AUTHOR_CONTENT');
  const [title, setTitle] = useState('');
  const [examId, setExamId] = useState(exams[0]?.examId ?? '');
  const [blueprintType, setBlueprintType] =
    useState<EditorialMockBlueprint['blueprintType']>('PRACTICE_SIMULATION');
  const [durationMinutes, setDurationMinutes] = useState(60);
  const [subjectId, setSubjectId] = useState(subjects[0]?.subjectId ?? 'pak_studies');
  const [questionCount, setQuestionCount] = useState(25);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  return (
    <div>
      {statusMsg && <div className="banner banner-info">{statusMsg}</div>}
      <div className="card">
        <h3 style={{ marginTop: 0 }}>Editorial Mock Blueprints ({blueprints.length})</h3>
        <table className="table">
          <thead>
            <tr>
              <th>Title</th>
              <th>Type</th>
              <th>Status</th>
              <th>Questions / Duration</th>
            </tr>
          </thead>
          <tbody>
            {blueprints.length === 0 ? (
              <tr>
                <td colSpan={4} style={{ color: '#475569' }}>
                  No editorial blueprints recorded yet.
                </td>
              </tr>
            ) : (
              blueprints.map((bp) => (
                <tr key={bp.blueprintId}>
                  <td>
                    <div style={{ fontWeight: 600 }}>{bp.title}</div>
                    <div className="mono">{bp.blueprintId}</div>
                  </td>
                  <td>{bp.blueprintType}</td>
                  <td>
                    <span className="badge badge-amber">
                      {bp.verificationStatus} / {bp.publicationStatus}
                    </span>
                  </td>
                  <td>
                    {bp.totalQuestions} MCQs · {Math.round(bp.durationSeconds / 60)} min
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {canAuthor && (
        <div className="card">
          <h4 style={{ marginTop: 0 }}>Create Mock Blueprint Draft</h4>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 10 }}>
            <input
              className="input"
              placeholder="Simulation title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
            />
            <select className="select" value={examId} onChange={(e) => setExamId(e.target.value)}>
              {exams.map((ex) => (
                <option key={ex.examId} value={ex.examId}>
                  {ex.title}
                </option>
              ))}
            </select>
            <select
              className="select"
              value={blueprintType}
              onChange={(e) =>
                setBlueprintType(e.target.value as EditorialMockBlueprint['blueprintType'])
              }
            >
              <option value="PRACTICE_SIMULATION">PRACTICE_SIMULATION (Independent)</option>
              <option value="OFFICIAL_VERIFIED">OFFICIAL_VERIFIED (Requires Source)</option>
            </select>
            <select
              className="select"
              value={subjectId}
              onChange={(e) => setSubjectId(e.target.value)}
            >
              {subjects.map((s) => (
                <option key={s.subjectId} value={s.subjectId}>
                  {s.name}
                </option>
              ))}
            </select>
            <input
              type="number"
              className="input"
              value={questionCount}
              onChange={(e) => setQuestionCount(Math.max(1, Number(e.target.value)))}
              placeholder="Questions"
            />
            <input
              type="number"
              className="input"
              value={durationMinutes}
              onChange={(e) => setDurationMinutes(Math.max(5, Number(e.target.value)))}
              placeholder="Duration (min)"
            />
          </div>
          <button
            type="button"
            className="btn btn-primary"
            style={{ marginTop: 12 }}
            disabled={!title.trim()}
            onClick={async () => {
              const id = `bp_${Date.now()}`;
              await onSaveBlueprint(
                {
                  blueprintId: id,
                  examId: examId || undefined,
                  title: title.trim(),
                  description: `${title.trim()} (${blueprintType})`,
                  blueprintType,
                  verificationStatus: 'UNDER_REVIEW',
                  publicationStatus: 'UNPUBLISHED',
                  durationSeconds: durationMinutes * 60,
                  totalQuestions: questionCount,
                  defaultPositiveMarks: '1.00',
                  defaultNegativeMarks: '0.00',
                  unattemptedMarks: '0.00',
                  sources: [],
                  sections: [
                    {
                      sectionId: 'sec_1',
                      orderIndex: 0,
                      title: subjects.find((s) => s.subjectId === subjectId)?.name ?? subjectId,
                      questionCount,
                      positiveMarks: '1.00',
                      negativeMarks: '0.00',
                      unattemptedMarks: '0.00',
                      filterSubjectIds: [subjectId],
                    },
                  ],
                  contentVersion: 1,
                  authorUid: claims.uid,
                  updatedByUid: claims.uid,
                  updatedAtEpochMs: Date.now(),
                },
                true,
              );
              setTitle('');
              setStatusMsg(`Saved blueprint ${id} as UNDER_REVIEW.`);
            }}
          >
            Save Blueprint Draft
          </button>
        </div>
      )}
    </div>
  );
}
