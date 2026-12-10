import { initializeApp, getApps, type FirebaseApp } from 'firebase/app';
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut,
  type Auth,
  type User,
} from 'firebase/auth';
import { getFirestore, type Firestore } from 'firebase/firestore';
import { ALLOWED_ROLES } from '../domain/permissions';
import type { AdminRole, AdminSessionClaims } from '../domain/types';

export const DEFAULT_FIRESTORE_DATABASE_ID =
  'ai-studio-android-cadrepre-e9dbdfa1-b2b3-4a75-9905-52ce1c02fedb';

export interface FirebaseWebConfigStatus {
  configured: boolean;
  missingKeys: string[];
  projectId: string;
  databaseId: string;
  packsBaseUrl: string;
}

export function getFirebaseWebConfigStatus(): FirebaseWebConfigStatus {
  const env = import.meta.env;
  const required = {
    VITE_FIREBASE_API_KEY: env.VITE_FIREBASE_API_KEY?.trim() ?? '',
    VITE_FIREBASE_AUTH_DOMAIN: env.VITE_FIREBASE_AUTH_DOMAIN?.trim() ?? '',
    VITE_FIREBASE_PROJECT_ID: env.VITE_FIREBASE_PROJECT_ID?.trim() ?? '',
    VITE_FIREBASE_APP_ID: env.VITE_FIREBASE_APP_ID?.trim() ?? '',
  };

  const missingKeys = Object.entries(required)
    .filter(([, value]) => !value)
    .map(([key]) => key);

  return {
    configured: missingKeys.length === 0,
    missingKeys,
    projectId: required.VITE_FIREBASE_PROJECT_ID || 'gen-lang-client-0115949129',
    databaseId: env.VITE_FIREBASE_FIRESTORE_DATABASE_ID?.trim() || DEFAULT_FIRESTORE_DATABASE_ID,
    packsBaseUrl:
      env.VITE_ADMIN_PACKS_BASE_URL?.trim() || 'https://gen-lang-client-0115949129.web.app/packs',
  };
}

let cachedApp: FirebaseApp | null = null;
let cachedAuth: Auth | null = null;
let cachedDb: Firestore | null = null;

export function getAdminFirebaseServices(): { app: FirebaseApp; auth: Auth; db: Firestore } | null {
  const status = getFirebaseWebConfigStatus();
  if (!status.configured) {
    return null;
  }

  if (!cachedApp) {
    const existing = getApps()[0];
    cachedApp =
      existing ??
      initializeApp({
        apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
        authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
        projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
        storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || undefined,
        messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || undefined,
        appId: import.meta.env.VITE_FIREBASE_APP_ID,
      });
  }
  if (!cachedAuth) {
    cachedAuth = getAuth(cachedApp);
  }
  if (!cachedDb) {
    cachedDb = getFirestore(cachedApp, status.databaseId);
  }
  return { app: cachedApp, auth: cachedAuth, db: cachedDb };
}

export async function extractAdminSessionClaims(
  user: User,
  forceRefresh = false,
): Promise<AdminSessionClaims> {
  const tokenResult = await user.getIdTokenResult(forceRefresh);
  const rawRole = tokenResult.claims.adminRole;
  const adminRole =
    typeof rawRole === 'string' && ALLOWED_ROLES.includes(rawRole as AdminRole)
      ? (rawRole as AdminRole)
      : null;

  return {
    uid: user.uid,
    email: user.email,
    displayName: user.displayName,
    admin: tokenResult.claims.admin === true,
    adminRole,
  };
}

export function subscribeAdminAuth(
  onUpdate: (user: User | null, claims: AdminSessionClaims | null, error?: string) => void,
): () => void {
  const services = getAdminFirebaseServices();
  if (!services) {
    onUpdate(null, null);
    return () => {};
  }

  return onAuthStateChanged(services.auth, async (user) => {
    if (!user) {
      onUpdate(null, null);
      return;
    }
    try {
      const claims = await extractAdminSessionClaims(user, true);
      onUpdate(user, claims);
    } catch (err) {
      onUpdate(
        user,
        null,
        err instanceof Error ? err.message : 'Failed to inspect Firebase ID token claims.',
      );
    }
  });
}

export async function signInAdminWithGoogle(): Promise<AdminSessionClaims> {
  const services = getAdminFirebaseServices();
  if (!services) {
    throw new Error('Firebase web configuration is missing. See .env.example setup instructions.');
  }
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: 'select_account' });
  const cred = await signInWithPopup(services.auth, provider);
  return extractAdminSessionClaims(cred.user, true);
}

export async function signOutAdmin(): Promise<void> {
  const services = getAdminFirebaseServices();
  if (!services) return;
  await signOut(services.auth);
}
