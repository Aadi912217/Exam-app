import { useMemo, useState } from 'react';
import { compileContentPackBundle, type CompiledPackArtifacts } from '../domain/packCompiler';
import { describeRoleCapabilities, hasPermission } from '../domain/permissions';
import { aggregateReportsByQuestion } from '../domain/reportModeration';
import type {
  AdminAuditLog,
  AdminSessionClaims,
  CandidateQuestionReport,
  ContentPackCatalogDescriptor,
  EditorialMockBlueprint,
  EditorialQuestion,
  ReportTriageRecord,
} from '../domain/types';

function downloadBytes(filename: string, bytes: Uint8Array, mimeType: string) {
  const copy = new Uint8Array(bytes.byteLength);
  copy.set(bytes);
  const blob = new Blob([copy.buffer], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

export function ReportModerationPage({
  reports,
  triageRecords,
  questions,
  claims,
  onTriage,
}: {
  reports: CandidateQuestionReport[];
  triageRecords: ReportTriageRecord[];
  questions: EditorialQuestion[];
  claims: AdminSessionClaims;
  onTriage: (
    question: EditorialQuestion | undefined,
    questionId: string,
    status: ReportTriageRecord['triageStatus'],
    distinctCount: number,
    recent7dCount: number,
    thresholdReached: boolean,
    notes: string,
  ) => Promise<void>;
}) {
  const canModerate = hasPermission(claims, 'MODERATE_REPORTS');
  const [notesByQid, setNotesByQid] = useState<Record<string, string>>({});
  const [notice, setNotice] = useState<string | null>(null);

  const queue = useMemo(() => {
    const map: Record<string, ReportTriageRecord> = {};
    for (const r of triageRecords) map[r.questionId] = r;
    return aggregateReportsByQuestion(reports, map);
  }, [reports, triageRecords]);

  return (
    <div>
      {notice && <div className="banner banner-info">{notice}</div>}
      <div className="banner banner-warn">
        Spark Architecture Note: Priority thresholding (<strong>≥ 3 distinct reporters within 7 days</strong>) is computed in the Admin Console across moderator-scoped <span className="mono">collectionGroup('questionReports')</span> results and recorded in <span className="mono">editorialReportTriage</span>. Multiple reports from the same UID count as 1 distinct reporter.
      </div>

      {!canModerate ? (
        <div className="card">Your current role ({claims.adminRole}) does not include MODERATE_REPORTS access.</div>
      ) : queue.length === 0 ? (
        <div className="card">No candidate question reports currently queued.</div>
      ) : (
        <div className="card">
          <table className="table">
            <thead>
              <tr>
                <th>Question ID & Priority</th>
                <th>Distinct Reporters (7d / Total)</th>
                <th>Reasons</th>
                <th>Current Disposition</th>
                <th>Triage Action</th>
              </tr>
            </thead>
            <tbody>
              {queue.map((item) => {
                const question = questions.find((q) => q.questionId === item.questionId);
                const note = notesByQid[item.questionId] ?? '';
                return (
                  <tr key={item.questionId}>
                    <td>
                      <div className="mono" style={{ fontWeight: 700 }}>
                        {item.questionId}
                      </div>
                      <div style={{ fontSize: '0.8rem', color: '#475569' }}>
                        {question?.statement.slice(0, 90) ?? 'Question not yet mirrored in editorialQuestions'}
                      </div>
                      {item.priorityThresholdReached && (
                        <span className="badge badge-red" style={{ marginTop: 4 }}>
                          PRIORITY THRESHOLD REACHED (7d ≥ 3)
                        </span>
                      )}
                    </td>
                    <td>
                      <strong>{item.recent7DayDistinctReporterCount}</strong> / {item.distinctReporterCount} distinct ({item.totalReports} total reports)
                    </td>
                    <td>
                      {Object.entries(item.reasonBreakdown).map(([reason, count]) => (
                        <div key={reason} style={{ fontSize: '0.78rem' }}>
                          {reason}: {count}
                        </div>
                      ))}
                    </td>
                    <td>
                      <span className="badge">{item.triage?.triageStatus ?? 'OPEN'}</span>
                    </td>
                    <td style={{ minWidth: 250 }}>
                      <input
                        className="input"
                        placeholder="Moderator resolution note..."
                        value={note}
                        onChange={(e) =>
                          setNotesByQid({ ...notesByQid, [item.questionId]: e.target.value })
                        }
                      />
                      <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginTop: 6 }}>
                        <button
                          type="button"
                          className="btn btn-danger"
                          onClick={async () => {
                            await onTriage(
                              question,
                              item.questionId,
                              'FLAGGED',
                              item.distinctReporterCount,
                              item.recent7DayDistinctReporterCount,
                              item.priorityThresholdReached,
                              note || 'Flagged for content verification.',
                            );
                            setNotice(`Flagged ${item.questionId}.`);
                          }}
                        >
                          Flag Question
                        </button>
                        <button
                          type="button"
                          className="btn"
                          onClick={async () => {
                            await onTriage(
                              question,
                              item.questionId,
                              'DISMISSED',
                              item.distinctReporterCount,
                              item.recent7DayDistinctReporterCount,
                              item.priorityThresholdReached,
                              note || 'Reviewed and confirmed accurate.',
                            );
                            setNotice(`Dismissed report cluster for ${item.questionId}.`);
                          }}
                        >
                          Dismiss
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

export function ContentPacksCompilerPage({
  questions,
  blueprints,
  existingPacks,
  baseUrl,
  claims,
  onPublishPack,
}: {
  questions: EditorialQuestion[];
  blueprints: EditorialMockBlueprint[];
  existingPacks: ContentPackCatalogDescriptor[];
  baseUrl: string;
  claims: AdminSessionClaims;
  onPublishPack: (descriptor: ContentPackCatalogDescriptor, changelog: string) => Promise<void>;
}) {
  const canPublish = hasPermission(claims, 'PUBLISH_PACKS');
  const verifiedQuestions = questions.filter(
    (q) => q.verificationStatus === 'VERIFIED' && q.publicationStatus === 'PUBLISHED',
  );
  const verifiedBlueprints = blueprints.filter((b) => b.publicationStatus === 'PUBLISHED');

  const [packId, setPackId] = useState('pack_core_verified');
  const [packVersion, setPackVersion] = useState(1);
  const [title, setTitle] = useState('CadrePrep Verified Core Pack');
  const [description, setDescription] = useState(
    'Verified peer-reviewed practice questions for Pakistan competitive exams.',
  );
  const [changelog, setChangelog] = useState('Initial verified release');
  const [minAppVersionCode, setMinAppVersionCode] = useState(1);
  const [compiled, setCompiled] = useState<CompiledPackArtifacts | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [status, setStatus] = useState<string | null>(null);

  async function handleCompile() {
    setError(null);
    setStatus(null);
    try {
      const result = await compileContentPackBundle({
        packId,
        packVersion,
        title,
        description,
        baseUrl,
        minAppVersionCode,
        sourceRevision: packVersion,
        questions: verifiedQuestions,
        blueprints: verifiedBlueprints,
        existingCatalog: existingPacks,
        publishedByUid: claims.uid,
      });
      setCompiled(result);
      setStatus(
        `Compiled ${result.descriptor.packId} v${result.descriptor.latestVersion} (${result.descriptor.sizeBytes} bytes gzip, SHA-256 ${result.sha256.slice(0, 16)}...).`,
      );
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Pack compilation failed.');
    }
  }

  return (
    <div>
      {error && <div className="banner banner-danger">{error}</div>}
      {status && <div className="banner banner-info">{status}</div>}

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Content Pack Compiler & Release Publisher</h3>
        <div style={{ fontSize: '0.84rem', color: '#475569', marginBottom: 12 }}>
          Eligible verified/published items: <strong>{verifiedQuestions.length}</strong> questions ·{' '}
          <strong>{verifiedBlueprints.length}</strong> blueprints. Draft, flagged, unverified, and unreviewed AI items are excluded automatically.
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr 120px 120px', gap: 10, marginBottom: 10 }}>
          <label>
            <span className="stat-label">Pack ID</span>
            <input className="input" value={packId} onChange={(e) => setPackId(e.target.value.trim())} />
          </label>
          <label>
            <span className="stat-label">Version</span>
            <input
              type="number"
              className="input"
              value={packVersion}
              onChange={(e) => setPackVersion(Math.max(1, Number(e.target.value)))}
            />
          </label>
          <label>
            <span className="stat-label">Min App Code</span>
            <input
              type="number"
              className="input"
              value={minAppVersionCode}
              onChange={(e) => setMinAppVersionCode(Math.max(1, Number(e.target.value)))}
            />
          </label>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10, marginBottom: 10 }}>
          <label>
            <span className="stat-label">Title</span>
            <input className="input" value={title} onChange={(e) => setTitle(e.target.value)} />
          </label>
          <label>
            <span className="stat-label">Changelog</span>
            <input className="input" value={changelog} onChange={(e) => setChangelog(e.target.value)} />
          </label>
        </div>

        <label style={{ display: 'block', marginBottom: 12 }}>
          <span className="stat-label">Description</span>
          <input className="input" value={description} onChange={(e) => setDescription(e.target.value)} />
        </label>

        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-primary" onClick={handleCompile}>
            Compile & Verify Gzip Bundle
          </button>
          {compiled && (
            <>
              <button
                type="button"
                className="btn"
                onClick={() =>
                  downloadBytes(
                    `${compiled.descriptor.packId}_v${compiled.descriptor.latestVersion}.json.gz`,
                    compiled.gzippedBytes,
                    'application/gzip',
                  )
                }
              >
                Download .json.gz Archive
              </button>
              <button
                type="button"
                className="btn"
                onClick={() =>
                  downloadBytes(
                    'catalog_manifest_entry.json',
                    new TextEncoder().encode(
                      JSON.stringify(compiled.catalogManifestEntry, null, 2),
                    ),
                    'application/json',
                  )
                }
              >
                Download Manifest JSON
              </button>
              {canPublish && (
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={async () => {
                    await onPublishPack(compiled.descriptor, changelog);
                    setStatus(
                      `Published ${compiled.descriptor.packId} v${compiled.descriptor.latestVersion} descriptor to Firestore contentPacks & contentVersions.`,
                    );
                  }}
                >
                  Publish Metadata to Firestore
                </button>
              )}
            </>
          )}
        </div>
      </div>

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Published Catalog Descriptors ({existingPacks.length})</h3>
        <table className="table">
          <thead>
            <tr>
              <th>Pack ID</th>
              <th>Latest Version</th>
              <th>SHA-256</th>
              <th>Size</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {existingPacks.map((p) => (
              <tr key={p.packId}>
                <td className="mono">{p.packId}</td>
                <td>v{p.latestVersion}</td>
                <td className="mono">{p.sha256.slice(0, 20)}...</td>
                <td>{p.sizeBytes} bytes</td>
                <td>
                  <span className="badge badge-green">{p.packStatus ?? 'PUBLISHED'}</span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

export function AuditLogsPage({ auditLogs }: { auditLogs: AdminAuditLog[] }) {
  return (
    <div className="card">
      <h3 style={{ marginTop: 0 }}>Immutable Editorial & Admin Audit History ({auditLogs.length})</h3>
      <table className="table">
        <thead>
          <tr>
            <th>Time</th>
            <th>Actor / Role</th>
            <th>Action</th>
            <th>Target</th>
            <th>Details</th>
          </tr>
        </thead>
        <tbody>
          {auditLogs.length === 0 ? (
            <tr>
              <td colSpan={5} style={{ color: '#475569' }}>
                No audit log events recorded yet.
              </td>
            </tr>
          ) : (
            auditLogs.map((log) => (
              <tr key={log.logId}>
                <td>{new Date(log.createdAtEpochMs).toLocaleString()}</td>
                <td className="mono">
                  {log.actorUid.slice(0, 12)} ({log.actorRole})
                </td>
                <td>
                  <span className="badge">{log.action}</span>
                </td>
                <td className="mono">
                  {log.targetType}/{log.targetId}
                </td>
                <td>{log.details}</td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );
}

export function AdminSettingsPage({
  claims,
  projectId,
  databaseId,
  onSeedCatalog,
}: {
  claims: AdminSessionClaims;
  projectId: string;
  databaseId: string;
  onSeedCatalog: () => Promise<void>;
}) {
  const [seededMsg, setSeededMsg] = useState<string | null>(null);
  return (
    <div className="card">
      <h3 style={{ marginTop: 0 }}>Admin Role & Environment Inspection</h3>
      {seededMsg && <div className="banner banner-info">{seededMsg}</div>}
      <p>
        <strong>Signed-in UID:</strong> <span className="mono">{claims.uid}</span>
      </p>
      <p>
        <strong>Custom Claim Role:</strong>{' '}
        <span className="badge badge-green">{claims.adminRole ?? 'NONE'}</span>
      </p>
      <p style={{ color: '#475569' }}>
        {claims.adminRole ? describeRoleCapabilities(claims.adminRole) : 'No admin capabilities assigned.'}
      </p>
      <p>
        <strong>Project ID:</strong> <span className="mono">{projectId}</span> ·{' '}
        <strong>Firestore Database:</strong> <span className="mono">{databaseId}</span>
      </p>
      <p style={{ fontSize: '0.84rem', color: '#475569' }}>
        Role assignment and revocation are strictly CLI-only via <span className="mono">scripts/admin/grant-admin.mjs</span> and <span className="mono">revoke-admin.mjs</span>. Admin users can never escalate or grant roles inside browser code.
      </p>
      {hasPermission(claims, 'MANAGE_TAXONOMY') && (
        <button
          type="button"
          className="btn btn-primary"
          onClick={async () => {
            await onSeedCatalog();
            setSeededMsg('Baseline 6 recruitment categories, 6 exams, 10 subjects, and topics seeded to Firestore.');
          }}
        >
          Seed Baseline Pakistan Exam Catalog
        </button>
      )}
    </div>
  );
}
