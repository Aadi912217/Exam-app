import { computeNormalizedStemHash } from './duplicateDetector';
import { validateQuestionEditorialFields } from './lifecycle';
import type {
  ContentPackCatalogDescriptor,
  EditorialMockBlueprint,
  EditorialQuestion,
} from './types';

export interface PackCompileInput {
  packId: string;
  packVersion: number;
  title: string;
  description: string;
  baseUrl: string;
  minAppVersionCode: number;
  sourceRevision: number;
  questions: EditorialQuestion[];
  blueprints: EditorialMockBlueprint[];
  existingCatalog?: ContentPackCatalogDescriptor[];
  publishedByUid?: string;
}

export interface CompiledPackArtifacts {
  compiledJsonString: string;
  gzippedBytes: Uint8Array;
  sha256: string;
  descriptor: ContentPackCatalogDescriptor;
  catalogManifestEntry: ContentPackCatalogDescriptor & {
    versions: Array<{
      version: number;
      downloadUrl: string;
      sha256: string;
      sizeBytes: number;
      uncompressedSizeBytes: number;
      questionCount: number;
      blueprintCount: number;
      minAppVersionCode: number;
      schemaVersion: number;
      sourceRevision: number;
      packStatus: 'PUBLISHED' | 'ROLLED_BACK';
    }>;
  };
}

async function gzipCompressBytes(rawBytes: Uint8Array): Promise<Uint8Array> {
  const probeBlob = typeof Blob !== 'undefined' ? new Blob([]) : null;
  if (
    typeof CompressionStream !== 'undefined' &&
    probeBlob &&
    typeof probeBlob.stream === 'function'
  ) {
    const copy = new Uint8Array(rawBytes.byteLength);
    copy.set(rawBytes);
    const cs = new CompressionStream('gzip');
    const stream = new Blob([copy.buffer]).stream().pipeThrough(cs);
    const buffer = await new Response(stream).arrayBuffer();
    return new Uint8Array(buffer);
  }
  const zlib = await import('node:zlib');
  return new Uint8Array(zlib.gzipSync(rawBytes, { level: 9 }));
}

async function sha256BytesHex(bytes: Uint8Array): Promise<string> {
  const copy = new Uint8Array(bytes.byteLength);
  copy.set(bytes);
  const digest = await crypto.subtle.digest('SHA-256', copy.buffer);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

export async function compileContentPackBundle(
  input: PackCompileInput,
): Promise<CompiledPackArtifacts> {
  if (!input.packId.trim() || !/^[a-zA-Z0-9_-]+$/.test(input.packId)) {
    throw new Error('packId must match ^[a-zA-Z0-9_-]+$.');
  }
  if (!input.title.trim()) {
    throw new Error('Pack title is required.');
  }
  if (input.packVersion < 1 || !Number.isInteger(input.packVersion)) {
    throw new Error('packVersion must be an integer >= 1.');
  }
  if (!input.baseUrl.startsWith('https://')) {
    throw new Error('Pack hosting baseUrl must use https://.');
  }
  if (input.questions.length === 0 && input.blueprints.length === 0) {
    throw new Error('At least 1 verified published question or mock blueprint is required.');
  }

  const seenQuestionIds = new Set<string>();
  const seenStemHashes = new Set<string>();
  const subjectsCovered = new Set<string>();
  const examsCovered = new Set<string>();

  for (const q of input.questions) {
    if (q.verificationStatus !== 'VERIFIED' || q.publicationStatus !== 'PUBLISHED') {
      throw new Error(
        `Question ${q.questionId} is ${q.verificationStatus}/${q.publicationStatus}; only VERIFIED/PUBLISHED items can be compiled.`,
      );
    }
    if (q.isAiDraft && !q.aiReviewedByHuman) {
      throw new Error(
        `Question ${q.questionId} is an unreviewed AI draft and cannot be compiled.`,
      );
    }
    const fieldErrors = validateQuestionEditorialFields(q);
    if (fieldErrors.length > 0) {
      throw new Error(`Question ${q.questionId}: ${fieldErrors.join(' ')}`);
    }
    if (seenQuestionIds.has(q.questionId)) {
      throw new Error(`Duplicate questionId ${q.questionId}.`);
    }
    seenQuestionIds.add(q.questionId);

    const stemHash = q.normalizedStemHash || (await computeNormalizedStemHash(q.statement));
    if (seenStemHashes.has(stemHash)) {
      throw new Error(`Duplicate normalized stem detected at ${q.questionId}.`);
    }
    seenStemHashes.add(stemHash);
    subjectsCovered.add(q.subjectId);
    q.examMappings.forEach((m) => examsCovered.add(m.examId));
  }

  for (const bp of input.blueprints) {
    const validStatus =
      bp.verificationStatus === 'VERIFIED' ||
      bp.verificationStatus === 'VERIFIED_PUBLIC_PATTERN' ||
      bp.verificationStatus === 'PRACTICE_SIMULATION';
    if (!validStatus || bp.publicationStatus !== 'PUBLISHED') {
      throw new Error(
        `Blueprint ${bp.blueprintId} is ${bp.verificationStatus}/${bp.publicationStatus}; ineligible for public pack.`,
      );
    }
    if (bp.sections.length === 0) {
      throw new Error(`Blueprint ${bp.blueprintId} must include at least 1 section.`);
    }
    const secSum = bp.sections.reduce((acc, s) => acc + s.questionCount, 0);
    if (secSum !== bp.totalQuestions) {
      throw new Error(
        `Blueprint ${bp.blueprintId} totalQuestions (${bp.totalQuestions}) does not match section sum (${secSum}).`,
      );
    }
    if (bp.examId) examsCovered.add(bp.examId);
    bp.sections.forEach((s) => {
      s.filterSubjectIds.forEach((sid) => subjectsCovered.add(sid));
      if (s.filterExamId) examsCovered.add(s.filterExamId);
    });
  }

  const packType: ContentPackCatalogDescriptor['packType'] =
    input.questions.length > 0 && input.blueprints.length > 0
      ? 'COMBINED'
      : input.blueprints.length > 0
        ? 'MOCK_BLUEPRINTS'
        : 'QUESTIONS';

  const nowMs = Date.now();
  const payload = {
    schemaVersion: 1,
    packId: input.packId,
    packVersion: input.packVersion,
    packType,
    title: input.title.trim(),
    description: input.description.trim(),
    minAppVersionCode: input.minAppVersionCode,
    sourceRevision: input.sourceRevision,
    generatedAtEpochMs: nowMs,
    questions: input.questions.map((q) => ({
      questionId: q.questionId,
      statement: q.statement.trim(),
      options: q.options.map((o) => ({
        optionId: o.optionId,
        label: o.label,
        text: o.text.trim(),
        orderIndex: o.orderIndex,
      })),
      correctOptionId: q.correctOptionId,
      explanation: q.explanation.trim(),
      distractorExplanation: q.distractorExplanation.trim(),
      subjectId: q.subjectId,
      topicId: q.topicId,
      difficulty: q.difficulty,
      language: q.language,
      sourceReference: q.sourceReference.trim(),
      sourceTitle: q.sourceTitle.trim(),
      sourceLocation: q.sourceLocation?.trim() || null,
      verificationStatus: q.verificationStatus,
      publicationStatus: q.publicationStatus,
      contentVersion: q.contentVersion,
      createdAtEpochMs: q.createdAtEpochMs,
      lastVerifiedAtEpochMs: q.reviewedAtEpochMs ?? q.updatedAtEpochMs,
      effectiveDateEpochMs: q.effectiveDateEpochMs ?? null,
      publishedAtEpochMs: q.publishedAtEpochMs ?? null,
      reviewDueAtEpochMs: q.reviewDueAtEpochMs ?? null,
      associatedExamMappings: q.examMappings,
    })),
    blueprints: input.blueprints.map((bp) => ({
      blueprintId: bp.blueprintId,
      examId: bp.examId ?? null,
      authorityId: bp.authorityId ?? null,
      title: bp.title,
      description: bp.description,
      blueprintType:
        bp.blueprintType === 'OFFICIAL_VERIFIED' ? 'OFFICIAL_PATTERN' : 'PRACTICE_SIMULATION',
      verificationStatus: bp.verificationStatus,
      publicationStatus: bp.publicationStatus,
      durationSeconds: bp.durationSeconds,
      totalQuestions: bp.totalQuestions,
      defaultPositiveMarks: bp.defaultPositiveMarks,
      defaultNegativeMarks: bp.defaultNegativeMarks,
      unattemptedMarks: bp.unattemptedMarks,
      passingPercentage: bp.passingPercentage ?? null,
      contentVersion: bp.contentVersion,
      createdAtEpochMs: bp.updatedAtEpochMs,
      updatedAtEpochMs: bp.updatedAtEpochMs,
      sources: bp.sources,
      sections: bp.sections,
    })),
  };

  const compiledJsonString = JSON.stringify(payload);
  const rawBytes = new TextEncoder().encode(compiledJsonString);
  const gzippedBytes = await gzipCompressBytes(rawBytes);
  const sha256 = await sha256BytesHex(gzippedBytes);

  const fileName = `${input.packId}_v${input.packVersion}.json.gz`;
  const downloadUrl = `${input.baseUrl.replace(/\/$/, '')}/${fileName}`;

  const descriptor: ContentPackCatalogDescriptor = {
    packId: input.packId,
    title: input.title.trim(),
    description: input.description.trim(),
    packType,
    isFree: true,
    latestVersion: input.packVersion,
    downloadUrl,
    sha256,
    sizeBytes: gzippedBytes.byteLength,
    uncompressedSizeBytes: rawBytes.byteLength,
    questionCount: input.questions.length,
    blueprintCount: input.blueprints.length,
    minAppVersionCode: input.minAppVersionCode,
    schemaVersion: 1,
    sourceRevision: input.sourceRevision,
    packStatus: 'PUBLISHED',
    subjectsCovered: Array.from(subjectsCovered).sort(),
    examsCovered: Array.from(examsCovered).sort(),
    publishedByUid: input.publishedByUid,
    updatedAtEpochMs: nowMs,
  };

  return {
    compiledJsonString,
    gzippedBytes,
    sha256,
    descriptor,
    catalogManifestEntry: {
      ...descriptor,
      versions: [
        {
          version: input.packVersion,
          downloadUrl,
          sha256,
          sizeBytes: gzippedBytes.byteLength,
          uncompressedSizeBytes: rawBytes.byteLength,
          questionCount: input.questions.length,
          blueprintCount: input.blueprints.length,
          minAppVersionCode: input.minAppVersionCode,
          schemaVersion: 1,
          sourceRevision: input.sourceRevision,
          packStatus: 'PUBLISHED',
        },
      ],
    },
  };
}
