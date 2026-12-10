import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  ALLOWED_ADMIN_ROLES,
  confirmAction,
  parseCliArgs,
  validateAdminRole,
  validateUid,
} from '../common.mjs';

test('parseCliArgs handles flags, key=value pairs, and positional args', () => {
  const parsed = parseCliArgs([
    '--uid',
    'user_123',
    '--role=CONTENT_REVIEWER',
    '--yes',
  ]);
  assert.equal(parsed.uid, 'user_123');
  assert.equal(parsed.role, 'CONTENT_REVIEWER');
  assert.equal(parsed.yes, true);
});

test('validateUid accepts valid Firebase UIDs and rejects malformed or short inputs', () => {
  assert.equal(validateUid('abc_123-XYZ'), 'abc_123-XYZ');
  assert.throws(() => validateUid(''), /Invalid --uid/);
  assert.throws(() => validateUid('a'), /Invalid --uid/);
  assert.throws(() => validateUid('bad uid with spaces'), /Invalid --uid/);
});

test('validateAdminRole accepts only the 4 RBAC roles', () => {
  for (const role of ALLOWED_ADMIN_ROLES) {
    assert.equal(validateAdminRole(role), role);
  }
  assert.throws(() => validateAdminRole('ADMIN'), /Invalid --role/);
  assert.throws(() => validateAdminRole('user'), /Invalid --role/);
});

test('confirmAction fails closed without TTY when --yes is not passed', async () => {
  assert.equal(await confirmAction('Confirm?', true), true);
  if (!process.stdin.isTTY) {
    await assert.rejects(() => confirmAction('Confirm?', false), /Interactive confirmation required/);
  }
});
