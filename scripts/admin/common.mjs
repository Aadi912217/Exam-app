import { createRequire } from 'node:module';
import { existsSync, readFileSync } from 'node:fs';
import { createInterface } from 'node:readline/promises';
import { stdin as input, stdout as output } from 'node:process';

export const ALLOWED_ADMIN_ROLES = [
  'SUPER_ADMIN',
  'CONTENT_EDITOR',
  'CONTENT_REVIEWER',
  'REPORT_MODERATOR',
];

export const DEFAULT_FIRESTORE_DATABASE_ID =
  'ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb';

export function parseCliArgs(argv) {
  const result = { _: [] };
  for (let i = 0; i < argv.length; i += 1) {
    const token = argv[i];
    if (!token.startsWith('--')) {
      result._.push(token);
      continue;
    }
    const eqIndex = token.indexOf('=');
    if (eqIndex > 2) {
      const key = token.slice(2, eqIndex);
      result[key] = token.slice(eqIndex + 1);
      continue;
    }
    const key = token.slice(2);
    const next = argv[i + 1];
    if (!next || next.startsWith('--')) {
      result[key] = true;
    } else {
      result[key] = next;
      i += 1;
    }
  }
  return result;
}

export function validateUid(uid) {
  if (typeof uid !== 'string' || uid.trim().length < 4 || uid.trim().length > 128) {
    throw new Error('Invalid --uid: expected a non-empty Firebase Auth UID (4..128 chars).');
  }
  if (!/^[a-zA-Z0-9_:\-]+$/.test(uid.trim())) {
    throw new Error('Invalid --uid format.');
  }
  return uid.trim();
}

export function validateAdminRole(role) {
  if (typeof role !== 'string' || !ALLOWED_ADMIN_ROLES.includes(role.trim())) {
    throw new Error(
      `Invalid --role "${role}". Must be one of: ${ALLOWED_ADMIN_ROLES.join(', ')}`,
    );
  }
  return role.trim();
}

export async function confirmAction(promptText, autoYes = false) {
  if (autoYes) return true;
  if (!process.stdin.isTTY) {
    throw new Error(
      'Interactive confirmation required. Re-run with a TTY prompt or pass --yes explicitly.',
    );
  }
  const rl = createInterface({ input, output });
  try {
    const answer = await rl.question(`${promptText} [y/N]: `);
    return answer.trim().toLowerCase() === 'y' || answer.trim().toLowerCase() === 'yes';
  } finally {
    rl.close();
  }
}

export async function initializeAdminSdk({ serviceAccountPath, projectId } = {}) {
  const require = createRequire(import.meta.url);
  const { initializeApp, applicationDefault, cert, getApps } = require('firebase-admin/app');
  const { getAuth } = require('firebase-admin/auth');
  const { getFirestore, FieldValue } = require('firebase-admin/firestore');

  let credential;
  let resolvedProjectId = projectId || process.env.GOOGLE_CLOUD_PROJECT || process.env.GCLOUD_PROJECT;

  const saPath = serviceAccountPath || process.env.GOOGLE_APPLICATION_CREDENTIALS;
  if (saPath) {
    if (!existsSync(saPath)) {
      throw new Error(`Service account file not found at: ${saPath}`);
    }
    const raw = JSON.parse(readFileSync(saPath, 'utf8'));
    if (!raw.client_email || !raw.private_key) {
      throw new Error('Service account JSON missing required client_email or private_key.');
    }
    resolvedProjectId = resolvedProjectId || raw.project_id;
    credential = cert(raw);
  } else {
    credential = applicationDefault();
  }

  const app =
    getApps().length > 0
      ? getApps()[0]
      : initializeApp({
          credential,
          ...(resolvedProjectId ? { projectId: resolvedProjectId } : {}),
        });

  const auth = getAuth(app);
  const dbId = process.env.CADREPREP_FIRESTORE_DB_ID || DEFAULT_FIRESTORE_DATABASE_ID;
  const db = getFirestore(app, dbId);

  return { app, auth, db, FieldValue, databaseId: dbId };
}

export async function writeCliAuditRecord({ db, FieldValue, action, targetUid, role, details }) {
  const nowEpochMs = Date.now();
  const safeId = `cli_${action.toLowerCase()}_${targetUid}_${nowEpochMs}`;
  const summary = {
    action,
    targetUid,
    role: role ?? null,
    operator: process.env.USER || process.env.USERNAME || 'local-operator',
    details,
    createdAtEpochMs: nowEpochMs,
  };
  console.log('[AUDIT]', JSON.stringify(summary));

  try {
    await db
      .collection('adminAuditLogs')
      .doc(safeId)
      .set({
        logId: safeId,
        actorUid: 'cli_admin_operator',
        actorRole: 'CLI_PROVISIONER',
        action,
        targetType: 'ADMIN_USER_CLAIMS',
        targetId: targetUid,
        details: `${details}${role ? ` (role=${role})` : ''}`,
        createdAtEpochMs: nowEpochMs,
        createdAt: FieldValue.serverTimestamp(),
      });
  } catch (err) {
    console.warn(
      `[AUDIT WARNING] Custom claim updated, but Firestore audit log write failed (${err.message}).`,
    );
  }
}
