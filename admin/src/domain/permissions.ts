import type { AdminRole, AdminSessionClaims } from './types';

export const ALLOWED_ROLES: AdminRole[] = [
  'SUPER_ADMIN',
  'CONTENT_EDITOR',
  'CONTENT_REVIEWER',
  'REPORT_MODERATOR',
];

export type AdminPermission =
  | 'READ_EDITORIAL'
  | 'AUTHOR_CONTENT'
  | 'SUBMIT_FOR_REVIEW'
  | 'REVIEW_AND_PUBLISH_CONTENT'
  | 'PUBLISH_PACKS'
  | 'MODERATE_REPORTS'
  | 'MANAGE_TAXONOMY'
  | 'VIEW_AUDIT_LOGS'
  | 'VIEW_SETTINGS';

const ROLE_PERMISSIONS: Record<AdminRole, Set<AdminPermission>> = {
  SUPER_ADMIN: new Set([
    'READ_EDITORIAL',
    'AUTHOR_CONTENT',
    'SUBMIT_FOR_REVIEW',
    'REVIEW_AND_PUBLISH_CONTENT',
    'PUBLISH_PACKS',
    'MODERATE_REPORTS',
    'MANAGE_TAXONOMY',
    'VIEW_AUDIT_LOGS',
    'VIEW_SETTINGS',
  ]),
  CONTENT_EDITOR: new Set([
    'READ_EDITORIAL',
    'AUTHOR_CONTENT',
    'SUBMIT_FOR_REVIEW',
    'MANAGE_TAXONOMY',
    'VIEW_AUDIT_LOGS',
    'VIEW_SETTINGS',
  ]),
  CONTENT_REVIEWER: new Set([
    'READ_EDITORIAL',
    'AUTHOR_CONTENT',
    'SUBMIT_FOR_REVIEW',
    'REVIEW_AND_PUBLISH_CONTENT',
    'PUBLISH_PACKS',
    'MODERATE_REPORTS',
    'MANAGE_TAXONOMY',
    'VIEW_AUDIT_LOGS',
    'VIEW_SETTINGS',
  ]),
  REPORT_MODERATOR: new Set([
    'READ_EDITORIAL',
    'MODERATE_REPORTS',
    'VIEW_AUDIT_LOGS',
    'VIEW_SETTINGS',
  ]),
};

export function isValidAdminClaims(claims: AdminSessionClaims | null): claims is AdminSessionClaims & { adminRole: AdminRole } {
  return Boolean(
    claims &&
      claims.admin === true &&
      claims.adminRole !== null &&
      ALLOWED_ROLES.includes(claims.adminRole),
  );
}

export function hasPermission(
  claims: AdminSessionClaims | null,
  permission: AdminPermission,
): boolean {
  if (!isValidAdminClaims(claims)) {
    return false;
  }
  return ROLE_PERMISSIONS[claims.adminRole].has(permission);
}

export function describeRoleCapabilities(role: AdminRole): string {
  switch (role) {
    case 'SUPER_ADMIN':
      return 'Full editorial, independent peer review (cannot self-approve own items), pack publishing, and moderation authority.';
    case 'CONTENT_EDITOR':
      return 'Creates and edits questions, mock blueprints, subjects, topics, and drafts; submits items for peer review.';
    case 'CONTENT_REVIEWER':
      return 'Verifies and publishes peer-authored questions, approves blueprints, compiles and publishes offline content packs.';
    case 'REPORT_MODERATOR':
      return 'Triages candidate question reports, flags or retires problematic items, and logs moderation dispositions.';
  }
}
