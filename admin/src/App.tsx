import { useCallback, useEffect, useState } from 'react';
import type { User } from 'firebase/auth';
import {
  AlertTriangle,
  BookOpen,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  FileCheck,
  FolderTree,
  History,
  LayoutDashboard,
  Layers,
  LogOut,
  Package,
  Settings,
  ShieldAlert,
} from 'lucide-react';
import { SEED_AUTHORITIES, SEED_EXAMS, SEED_SUBJECTS, SEED_TOPICS } from './domain/catalogSeed';
import { isCurrentAffairsReviewStale } from './domain/lifecycle';
import { hasPermission, isValidAdminClaims } from './domain/permissions';
import type { AdminSessionClaims } from './domain/types';
import {
  appendAdminAuditLog,
  approveAndPublishQuestion,
  loadEditorialWorkspace,
  moderateQuestionDisposition,
  publishPackDescriptorToCatalog,
  saveEditorialMockBlueprint,
  saveEditorialQuestionDraft,
  saveSubjectOrTopic,
  seedBaselineEditorialCatalog,
  updateExamPatternVerification,
  type EditorialWorkspaceSnapshot,
} from './firebase/editorialRepository';
import {
  getAdminFirebaseServices,
  getFirebaseWebConfigStatus,
  signInAdminWithGoogle,
  signOutAdmin,
  subscribeAdminAuth,
} from './firebase/firebaseClient';
import {
  CurrentAffairsQueuePage,
  ExaminationsPage,
  MockBlueprintsPage,
  TaxonomyPage,
} from './pages/CatalogAndSyllabusSection';
import {
  AdminSettingsPage,
  AuditLogsPage,
  ContentPacksCompilerPage,
  ReportModerationPage,
} from './pages/ModerationPacksAuditSection';
import { QuestionsDirectoryPage, ReviewQueuePage } from './pages/QuestionsSection';

type NavKey =
  | 'overview'
  | 'questions'
  | 'review'
  | 'taxonomy'
  | 'examinations'
  | 'current_affairs'
  | 'blueprints'
  | 'moderation'
  | 'packs'
  | 'audit'
  | 'settings';

const NAV_ITEMS: Array<{ key: NavKey; label: string; icon: typeof LayoutDashboard }> = [
  { key: 'overview', label: 'Overview', icon: LayoutDashboard },
  { key: 'questions', label: 'Questions Directory', icon: BookOpen },
  { key: 'review', label: 'Review Queue', icon: ClipboardCheck },
  { key: 'taxonomy', label: 'Subjects & Topics', icon: FolderTree },
  { key: 'examinations', label: 'Examinations & Syllabi', icon: Layers },
  { key: 'current_affairs', label: 'Current Affairs', icon: Clock },
  { key: 'blueprints', label: 'Mock Blueprints', icon: FileCheck },
  { key: 'moderation', label: 'Report Moderation', icon: AlertTriangle },
  { key: 'packs', label: 'Content Packs', icon: Package },
  { key: 'audit', label: 'Editorial History', icon: History },
  { key: 'settings', label: 'Admin Settings', icon: Settings },
];

const EMPTY_WORKSPACE: EditorialWorkspaceSnapshot = {
  authorities: SEED_AUTHORITIES.map((a) => ({
    ...a,
    updatedByUid: 'seed',
    updatedAtEpochMs: 0,
  })),
  exams: SEED_EXAMS.map((e) => ({
    ...e,
    updatedByUid: 'seed',
    updatedAtEpochMs: 0,
  })),
  subjects: SEED_SUBJECTS,
  topics: SEED_TOPICS,
  syllabi: [],
  questions: [],
  blueprints: [],
  revisions: [],
  reports: [],
  triageRecords: [],
  contentPacks: [],
  auditLogs: [],
};

export function App() {
  const configStatus = getFirebaseWebConfigStatus();
  const [user, setUser] = useState<User | null>(null);
  const [claims, setClaims] = useState<AdminSessionClaims | null>(null);
  const [authReady, setAuthReady] = useState(!configStatus.configured);
  const [authError, setAuthError] = useState<string | null>(null);
  const [nav, setNav] = useState<NavKey>('overview');
  const [workspace, setWorkspace] = useState<EditorialWorkspaceSnapshot>(EMPTY_WORKSPACE);
  const [loadingData, setLoadingData] = useState(false);

  useEffect(() => {
    const unsub = subscribeAdminAuth((nextUser, nextClaims, err) => {
      setUser(nextUser);
      setClaims(nextClaims);
      setAuthError(err ?? null);
      setAuthReady(true);
    });
    return () => unsub();
  }, []);

  const refreshWorkspace = useCallback(async () => {
    const services = getAdminFirebaseServices();
    if (!services || !isValidAdminClaims(claims)) return;
    setLoadingData(true);
    try {
      const snap = await loadEditorialWorkspace(
        services.db,
        hasPermission(claims, 'MODERATE_REPORTS'),
      );
      setWorkspace({
        ...snap,
        authorities: snap.authorities.length ? snap.authorities : EMPTY_WORKSPACE.authorities,
        exams: snap.exams.length ? snap.exams : EMPTY_WORKSPACE.exams,
        subjects: snap.subjects.length ? snap.subjects : EMPTY_WORKSPACE.subjects,
        topics: snap.topics.length ? snap.topics : EMPTY_WORKSPACE.topics,
      });
    } catch (e) {
      setAuthError(e instanceof Error ? e.message : 'Failed to load editorial collections.');
    } finally {
      setLoadingData(false);
    }
  }, [claims]);

  useEffect(() => {
    refreshWorkspace();
  }, [refreshWorkspace]);

  if (!configStatus.configured) {
    return (
      <div style={{ maxWidth: 760, margin: '64px auto', padding: '0 24px' }}>
        <div className="card">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <ShieldAlert size={26} color="#b45309" />
            <h1 style={{ margin: 0, fontSize: '1.45rem' }}>CadrePrep Editorial CMS — Not Configured</h1>
          </div>
          <p style={{ color: '#475569' }}>
            Firebase web app credentials are not configured in this environment. No placeholder or mock editorial data will be loaded.
          </p>
          <div className="banner banner-warn">
            <strong>Missing Environment Keys:</strong>{' '}
            <span className="mono">{configStatus.missingKeys.join(', ')}</span>
          </div>
          <p style={{ fontSize: '0.9rem' }}>
            To activate the console locally or for hosting:
          </p>
          <ol style={{ fontSize: '0.9rem', color: '#334155' }}>
            <li>
              Copy <span className="mono">admin/.env.example</span> to{' '}
              <span className="mono">admin/.env.local</span> and populate public Firebase Web App config keys.
            </li>
            <li>
              Assign an admin custom claim via CLI:{' '}
              <span className="mono">
                node scripts/admin/grant-admin.mjs --uid &lt;FIREBASE_UID&gt; --role SUPER_ADMIN --yes
              </span>
            </li>
            <li>Sign in with Google using that provisioned Firebase account.</li>
          </ol>
        </div>
      </div>
    );
  }

  if (!authReady) {
    return (
      <div style={{ padding: 48, textAlign: 'center', color: '#475569' }}>
        Verifying Firebase Authentication and Admin Custom Claims...
      </div>
    );
  }

  if (!user || !isValidAdminClaims(claims)) {
    return (
      <div style={{ maxWidth: 580, margin: '72px auto', padding: '0 24px' }}>
        <div className="card">
          <h1 style={{ marginTop: 0, fontSize: '1.45rem' }}>CadrePrep Internal Editorial CMS</h1>
          <p style={{ color: '#475569' }}>
            Restricted to authorized CadrePrep editorial, peer-review, and moderation personnel with provisioned Firebase Auth custom claims.
          </p>
          {authError && <div className="banner banner-danger">{authError}</div>}
          {user && !isValidAdminClaims(claims) && (
            <div className="banner banner-danger">
              Signed in as <span className="mono">{user.email ?? user.uid}</span>, but this account lacks valid{' '}
              <span className="mono">admin: true</span> and <span className="mono">adminRole</span> custom claims.
            </div>
          )}
          <div style={{ display: 'flex', gap: 10, marginTop: 16 }}>
            <button
              type="button"
              className="btn btn-primary"
              onClick={async () => {
                setAuthError(null);
                try {
                  await signInAdminWithGoogle();
                } catch (e) {
                  setAuthError(e instanceof Error ? e.message : 'Google Sign-In failed.');
                }
              }}
            >
              Sign in with Google
            </button>
            {user && (
              <button type="button" className="btn" onClick={() => signOutAdmin()}>
                Sign Out
              </button>
            )}
          </div>
        </div>
      </div>
    );
  }

  const services = getAdminFirebaseServices();
  if (!services || !claims) return null;

  const publishedCount = workspace.questions.filter(
    (q) => q.verificationStatus === 'VERIFIED' && q.publicationStatus === 'PUBLISHED',
  ).length;
  const underReviewCount = workspace.questions.filter(
    (q) => q.verificationStatus === 'UNDER_REVIEW',
  ).length;
  const staleCaCount = workspace.questions.filter((q) => isCurrentAffairsReviewStale(q)).length;

  return (
    <div className="layout">
      <aside className="sidebar">
        <div>
          <h1 className="brand-title">CadrePrep CMS</h1>
          <div className="brand-subtitle">Editorial & Release Console</div>
        </div>
        {NAV_ITEMS.map(({ key, label, icon: Icon }) => (
          <button
            key={key}
            type="button"
            className={`nav-btn ${nav === key ? 'active' : ''}`}
            onClick={() => setNav(key)}
          >
            <Icon size={17} />
            <span>{label}</span>
          </button>
        ))}
        <div style={{ marginTop: 'auto', paddingTop: 16, borderTop: '1px solid #1e293b' }}>
          <div className="mono" style={{ color: '#94a3b8', marginBottom: 8 }}>
            {claims.adminRole}
          </div>
          <button type="button" className="nav-btn" onClick={() => signOutAdmin()}>
            <LogOut size={16} />
            <span>Sign Out</span>
          </button>
        </div>
      </aside>

      <main className="main-pane">
        <div className="topbar">
          <div>
            <h2 style={{ margin: 0 }}>{NAV_ITEMS.find((i) => i.key === nav)?.label}</h2>
            <div style={{ fontSize: '0.82rem', color: '#475569' }}>
              {claims.email ?? claims.uid} · Database:{' '}
              <span className="mono">{configStatus.databaseId}</span>
            </div>
          </div>
          <button type="button" className="btn" disabled={loadingData} onClick={refreshWorkspace}>
            {loadingData ? 'Refreshing...' : 'Refresh Data'}
          </button>
        </div>

        {nav === 'overview' && (
          <div>
            <div className="grid-cards">
              <div className="card">
                <div className="stat-label">Verified & Published MCQs</div>
                <div className="stat-value">{publishedCount}</div>
              </div>
              <div className="card">
                <div className="stat-label">Under Peer Review</div>
                <div className="stat-value">{underReviewCount}</div>
              </div>
              <div className="card">
                <div className="stat-label">Stale Current Affairs</div>
                <div className="stat-value">{staleCaCount}</div>
              </div>
              <div className="card">
                <div className="stat-label">Published Content Packs</div>
                <div className="stat-value">{workspace.contentPacks.length}</div>
              </div>
              <div className="card">
                <div className="stat-label">Candidate Reports Loaded</div>
                <div className="stat-value">{workspace.reports.length}</div>
              </div>
            </div>

            <div className="card">
              <h3 style={{ marginTop: 0 }}>Governance Invariants Active</h3>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8, fontSize: '0.88rem' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <CheckCircle2 size={17} color="#059669" />
                  <span>Author cannot verify or publish their own drafted questions (enforced in UI & Firestore rules).</span>
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <CheckCircle2 size={17} color="#059669" />
                  <span>All 6 recruitment tracks remain strictly independent; unverified patterns remain nullable.</span>
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <CheckCircle2 size={17} color="#059669" />
                  <span>Compiled packs are free offline `.json.gz` bundles verified by SHA-256 checksums.</span>
                </div>
              </div>
            </div>
          </div>
        )}

        {nav === 'questions' && (
          <QuestionsDirectoryPage
            questions={workspace.questions}
            subjects={workspace.subjects}
            topics={workspace.topics}
            exams={workspace.exams}
            revisions={workspace.revisions}
            claims={claims}
            onSaveDraft={async (question, isNew, submitForReview) => {
              await saveEditorialQuestionDraft(
                services.db,
                claims,
                question,
                isNew,
                submitForReview,
              );
              await refreshWorkspace();
            }}
          />
        )}

        {nav === 'review' && (
          <ReviewQueuePage
            questions={workspace.questions}
            subjects={workspace.subjects}
            topics={workspace.topics}
            claims={claims}
            onApprove={async (question, publishImmediately) => {
              await approveAndPublishQuestion(services.db, claims, question, publishImmediately);
              await refreshWorkspace();
            }}
            onFlag={async (question, reason) => {
              await moderateQuestionDisposition(
                services.db,
                claims,
                question,
                question.questionId,
                'FLAGGED',
                0,
                0,
                false,
                reason,
              );
              await refreshWorkspace();
            }}
          />
        )}

        {nav === 'taxonomy' && (
          <TaxonomyPage
            subjects={workspace.subjects}
            topics={workspace.topics}
            claims={claims}
            onSaveSubject={async (subj) => {
              await saveSubjectOrTopic(services.db, claims, 'SUBJECT', subj);
              await refreshWorkspace();
            }}
            onSaveTopic={async (topic) => {
              await saveSubjectOrTopic(services.db, claims, 'TOPIC', topic);
              await refreshWorkspace();
            }}
          />
        )}

        {nav === 'examinations' && (
          <ExaminationsPage
            authorities={workspace.authorities}
            exams={workspace.exams}
            syllabi={workspace.syllabi}
            claims={claims}
            onUpdateExam={async (exam) => {
              await updateExamPatternVerification(services.db, claims, exam);
              await refreshWorkspace();
            }}
          />
        )}

        {nav === 'current_affairs' && <CurrentAffairsQueuePage questions={workspace.questions} />}

        {nav === 'blueprints' && (
          <MockBlueprintsPage
            blueprints={workspace.blueprints}
            subjects={workspace.subjects}
            exams={workspace.exams}
            claims={claims}
            onSaveBlueprint={async (bp, isNew) => {
              await saveEditorialMockBlueprint(services.db, claims, bp, isNew);
              await refreshWorkspace();
            }}
          />
        )}

        {nav === 'moderation' && (
          <ReportModerationPage
            reports={workspace.reports}
            triageRecords={workspace.triageRecords}
            questions={workspace.questions}
            claims={claims}
            onTriage={async (q, qid, status, dCount, r7Count, reached, notes) => {
              await moderateQuestionDisposition(
                services.db,
                claims,
                q,
                qid,
                status,
                dCount,
                r7Count,
                reached,
                notes,
              );
              await refreshWorkspace();
            }}
          />
        )}

        {nav === 'packs' && (
          <ContentPacksCompilerPage
            questions={workspace.questions}
            blueprints={workspace.blueprints}
            existingPacks={workspace.contentPacks}
            baseUrl={configStatus.packsBaseUrl}
            claims={claims}
            onPublishPack={async (descriptor, changelog) => {
              await publishPackDescriptorToCatalog(services.db, claims, descriptor, changelog);
              await appendAdminAuditLog(
                services.db,
                claims,
                'PACK_MANIFEST_UPDATED',
                'contentPack',
                descriptor.packId,
                `Catalog descriptor updated for v${descriptor.latestVersion}`,
              );
              await refreshWorkspace();
            }}
          />
        )}

        {nav === 'audit' && <AuditLogsPage auditLogs={workspace.auditLogs} />}

        {nav === 'settings' && (
          <AdminSettingsPage
            claims={claims}
            projectId={configStatus.projectId}
            databaseId={configStatus.databaseId}
            onSeedCatalog={async () => {
              await seedBaselineEditorialCatalog(services.db, claims);
              await refreshWorkspace();
            }}
          />
        )}
      </main>
    </div>
  );
}

export default App;
