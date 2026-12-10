#!/usr/bin/env node
import {
  ALLOWED_ADMIN_ROLES,
  confirmAction,
  initializeAdminSdk,
  parseCliArgs,
  validateAdminRole,
  validateUid,
  writeCliAuditRecord,
} from './common.mjs';

function printUsage() {
  console.log(`Usage:
  node scripts/admin/grant-admin.mjs --uid <FIREBASE_UID> --role <ROLE> [--service-account <PATH>] [--project <PROJECT_ID>] [--yes]

Allowed roles:
  ${ALLOWED_ADMIN_ROLES.join(' | ')}

Authentication:
  Uses GOOGLE_APPLICATION_CREDENTIALS, --service-account <PATH>, or Application Default Credentials.
  Never commit service account JSON files into git.`);
}

async function main() {
  const args = parseCliArgs(process.argv.slice(2));
  if (args.help || args.h) {
    printUsage();
    return;
  }

  const uid = validateUid(args.uid);
  const role = validateAdminRole(args.role);

  const confirmed = await confirmAction(
    `Grant CadrePrep Admin claims { admin: true, adminRole: "${role}" } to UID "${uid}"?`,
    Boolean(args.yes),
  );
  if (!confirmed) {
    console.log('Aborted. No claims modified.');
    return;
  }

  const { auth, db, FieldValue } = await initializeAdminSdk({
    serviceAccountPath: typeof args['service-account'] === 'string' ? args['service-account'] : undefined,
    projectId: typeof args.project === 'string' ? args.project : undefined,
  });

  const user = await auth.getUser(uid);
  const existingClaims = user.customClaims || {};
  const nextClaims = {
    ...existingClaims,
    admin: true,
    adminRole: role,
    claimsUpdatedAtEpochMs: Date.now(),
  };

  await auth.setCustomUserClaims(uid, nextClaims);
  await auth.revokeRefreshTokens(uid);

  await writeCliAuditRecord({
    db,
    FieldValue,
    action: 'GRANT_ADMIN_CLAIMS',
    targetUid: uid,
    role,
    details: 'Provisioned Firebase Auth admin custom claims and revoked stale refresh tokens.',
  });

  console.log(`Success: ${uid} now holds admin=true, adminRole=${role}. User must refresh ID token / sign in again.`);
}

main().catch((err) => {
  console.error(`ERROR: ${err.message}`);
  process.exitCode = 1;
});
