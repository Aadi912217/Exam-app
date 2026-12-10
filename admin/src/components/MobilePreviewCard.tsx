import type { EditorialQuestion } from '../domain/types';

interface Props {
  question: EditorialQuestion;
  subjectName: string;
  topicName: string;
}

export function MobilePreviewCard({ question, subjectName, topicName }: Props) {
  return (
    <div className="phone-preview" aria-label="Android Question Preview">
      <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 10 }}>
        <span className="badge badge-green">{subjectName || question.subjectId}</span>
        <span className="badge">{question.difficulty}</span>
      </div>
      <div style={{ fontSize: '0.76rem', color: '#475569', marginBottom: 8 }}>
        Topic: {topicName || question.topicId} · v{question.contentVersion}
      </div>
      <p style={{ fontWeight: 600, fontSize: '0.95rem', marginTop: 0 }}>
        {question.statement || 'Question stem preview...'}
      </p>

      <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginBottom: 14 }}>
        {question.options.map((opt) => {
          const isCorrect = opt.optionId === question.correctOptionId;
          return (
            <div
              key={opt.optionId}
              style={{
                border: `1px solid ${isCorrect ? '#059669' : '#cbd5e1'}`,
                background: isCorrect ? '#ecfdf5' : '#ffffff',
                borderRadius: 10,
                padding: '8px 10px',
                fontSize: '0.84rem',
              }}
            >
              <strong>{opt.label}.</strong> {opt.text || 'Option text...'}
            </div>
          );
        })}
      </div>

      <div style={{ background: '#f8fafc', borderRadius: 8, padding: 10, fontSize: '0.8rem' }}>
        <div style={{ fontWeight: 700, marginBottom: 4 }}>Verified Explanation</div>
        <div>{question.explanation || 'Explanation preview...'}</div>
        <div style={{ fontWeight: 700, marginTop: 8, marginBottom: 4 }}>Distractor Analysis</div>
        <div>{question.distractorExplanation || 'Distractor analysis preview...'}</div>
        <div style={{ marginTop: 8, color: '#475569' }}>
          Source: <strong>{question.sourceTitle || '—'}</strong> ({question.sourceReference || '—'})
        </div>
      </div>
    </div>
  );
}
