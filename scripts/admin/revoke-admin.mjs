#!/usr/bin/env node
import {
  confirmAction,
  initializeAdminSdk,
  parseCliArgs,
  validateUid,
  writeCliAuditRecord,
} from './common.mjs';

function printUsage() {
  console.log(`Usage:
  node scripts/admin/revoke-admin.mjs --uid <FIREBASE_UID> [--service-account <PATH>] [--project <PROJECT_ID>] [--yes]`);
}

async function main() {
  const args = parseCliArgs(process.argv.slice(2));
  if (args.help || args.h) {
    printUsage();
    return;
  }

  const uid = validateUid(args.uid);
  const confirmed = await confirmAction(
    `Revoke ALL CadrePrep admin custom claims for UID "${uid}"?`,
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
  const existingClaims = { ...(user.customClaims || {}) };
  const priorRole = existingClaims.adminRole || null;
  delete existingClaims.admin;
  delete existingClaims.adminRole;
  delete existingClaims.claimsUpdatedAtEpochMs;

  await auth.setCustomUserClaims(
    uid,
    Object.keys(existingClaims).length > 0 ? existingClaims : null,
  );
  await auth.revokeRefreshTokens(uid);

  await writeCliAuditRecord({
    db,
    FieldValue,
    action: 'REVOKE_ADMIN_CLAIMS',
    targetUid: uid,
    role: priorRole,
    details: 'Revoked Firebase Auth admin custom claims and invalidated active refresh tokens.',
  });

  console.log(`Success: Revoked admin claims for ${uid}.`);
}

main().catch((err) => {
  console.error(`ERROR: ${err.message}`);
  process.exitCode = 1;
});
