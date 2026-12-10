import type { EditorialQuestion } from './types';

export function normalizeStem(statement: string): string {
  return statement.trim().toLowerCase().replace(/\s+/g, ' ');
}

export async function sha256Hex(text: string): Promise<string> {
  const bytes = new TextEncoder().encode(text);
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

export async function computeNormalizedStemHash(statement: string): Promise<string> {
  return sha256Hex(normalizeStem(statement));
}

function tokenize(text: string): Set<string> {
  const tokens = normalizeStem(text)
    .replace(/[^a-z0-9\s]/g, ' ')
    .split(/\s+/)
    .filter((t) => t.length >= 3);
  return new Set(tokens);
}

export function jaccardTokenSimilarity(a: string, b: string): number {
  const setA = tokenize(a);
  const setB = tokenize(b);
  if (setA.size === 0 || setB.size === 0) return 0;
  let intersection = 0;
  for (const token of setA) {
    if (setB.has(token)) intersection += 1;
  }
  const union = setA.size + setB.size - intersection;
  return union === 0 ? 0 : intersection / union;
}

export interface DuplicateMatchWarning {
  questionId: string;
  statement: string;
  matchType: 'EXACT_STEM_HASH' | 'HIGH_SIMILARITY';
  similarityScore: number;
}

export async function detectQuestionDuplicates(
  candidateStatement: string,
  existingQuestions: EditorialQuestion[],
  ignoreQuestionId?: string,
  similarityThreshold: number = 0.68,
): Promise<DuplicateMatchWarning[]> {
  const normalized = normalizeStem(candidateStatement);
  if (!normalized) return [];

  const candidateHash = await sha256Hex(normalized);
  const warnings: DuplicateMatchWarning[] = [];

  for (const existing of existingQuestions) {
    if (ignoreQuestionId && existing.questionId === ignoreQuestionId) continue;

    const existingHash = existing.normalizedStemHash || (await computeNormalizedStemHash(existing.statement));
    if (existingHash === candidateHash) {
      warnings.push({
        questionId: existing.questionId,
        statement: existing.statement,
        matchType: 'EXACT_STEM_HASH',
        similarityScore: 1,
      });
      continue;
    }

    const score = jaccardTokenSimilarity(normalized, existing.statement);
    if (score >= similarityThreshold) {
      warnings.push({
        questionId: existing.questionId,
        statement: existing.statement,
        matchType: 'HIGH_SIMILARITY',
        similarityScore: Number(score.toFixed(2)),
      });
    }
  }

  return warnings.sort((a, b) => b.similarityScore - a.similarityScore);
}
