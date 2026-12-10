#!/usr/bin/env node
import { initializeAdminSdk, parseCliArgs, validateUid } from './common.mjs';

function printUsage() {
  console.log(`Usage:
  node scripts/admin/inspect-admin.mjs --uid <FIREBASE_UID> [--service-account <PATH>] [--project <PROJECT_ID>]`);
}

async function main() {
  const args = parseCliArgs(process.argv.slice(2));
  if (args.help || args.h) {
    printUsage();
    return;
  }

  const uid = validateUid(args.uid);
  const { auth } = await initializeAdminSdk({
    serviceAccountPath: typeof args['service-account'] === 'string' ? args['service-account'] : undefined,
    projectId: typeof args.project === 'string' ? args.project : undefined,
  });

  const user = await auth.getUser(uid);
  const claims = user.customClaims || {};

  console.log(
    JSON.stringify(
      {
        uid: user.uid,
        email: user.email || null,
        emailVerified: user.emailVerified,
        disabled: user.disabled,
        isAdmin: claims.admin === true,
        adminRole: claims.adminRole || null,
        claimsUpdatedAtEpochMs: claims.claimsUpdatedAtEpochMs || null,
        tokensValidAfterTime: user.tokensValidAfterTime || null,
      },
      null,
      2,
    ),
  );
}

main().catch((err) => {
  console.error(`ERROR: ${err.message}`);
  process.exitCode = 1;
});
