import type { CandidateQuestionReport, ReportTriageRecord, ReportType } from './types';

export const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;
export const DISTINCT_REPORTER_PRIORITY_THRESHOLD = 3;

export interface AggregatedQuestionReportQueueItem {
  questionId: string;
  totalReports: number;
  distinctReporterCount: number;
  recent7DayDistinctReporterCount: number;
  priorityThresholdReached: boolean;
  latestReportEpochMs: number;
  reasonBreakdown: Partial<Record<ReportType, number>>;
  reports: CandidateQuestionReport[];
  triage?: ReportTriageRecord;
}

/**
 * Computes report triage priority directly inside the Admin Console using
 * candidate reports collected via collectionGroup('questionReports').
 *
 * Design transparency note (Phase 7A Spark Zero-Budget Architecture):
 * Because Firebase Spark excludes Cloud Functions background triggers,
 * distinct-reporter 7-day counting runs client-side in this privileged Admin CMS
 * and records `thresholdRuleApplied: 'CLIENT_ADMIN_7D_3_DISTINCT_REPORTERS'`
 * into `editorialReportTriage`.
 */
export function aggregateReportsByQuestion(
  reports: CandidateQuestionReport[],
  triageByQuestionId: Record<string, ReportTriageRecord> = {},
  nowEpochMs: number = Date.now(),
): AggregatedQuestionReportQueueItem[] {
  const windowStartMs = nowEpochMs - SEVEN_DAYS_MS;
  const grouped = new Map<string, CandidateQuestionReport[]>();

  for (const report of reports) {
    const bucket = grouped.get(report.questionId) ?? [];
    bucket.push(report);
    grouped.set(report.questionId, bucket);
  }

  const items: AggregatedQuestionReportQueueItem[] = [];

  for (const [questionId, group] of grouped.entries()) {
    const distinctReporters = new Set<string>();
    const recent7DayDistinctReporters = new Set<string>();
    const reasonBreakdown: Partial<Record<ReportType, number>> = {};
    let latestReportEpochMs = 0;

    for (const r of group) {
      distinctReporters.add(r.userId);
      if (r.createdAtEpochMs >= windowStartMs) {
        recent7DayDistinctReporters.add(r.userId);
      }
      reasonBreakdown[r.reportType] = (reasonBreakdown[r.reportType] ?? 0) + 1;
      if (r.createdAtEpochMs > latestReportEpochMs) {
        latestReportEpochMs = r.createdAtEpochMs;
      }
    }

    const recentDistinctCount = recent7DayDistinctReporters.size;
    items.push({
      questionId,
      totalReports: group.length,
      distinctReporterCount: distinctReporters.size,
      recent7DayDistinctReporterCount: recentDistinctCount,
      priorityThresholdReached: recentDistinctCount >= DISTINCT_REPORTER_PRIORITY_THRESHOLD,
      latestReportEpochMs,
      reasonBreakdown,
      reports: [...group].sort((a, b) => b.createdAtEpochMs - a.createdAtEpochMs),
      triage: triageByQuestionId[questionId],
    });
  }

  return items.sort((a, b) => {
    if (a.priorityThresholdReached !== b.priorityThresholdReached) {
      return a.priorityThresholdReached ? -1 : 1;
    }
    if (a.recent7DayDistinctReporterCount !== b.recent7DayDistinctReporterCount) {
      return b.recent7DayDistinctReporterCount - a.recent7DayDistinctReporterCount;
    }
    return b.latestReportEpochMs - a.latestReportEpochMs;
  });
}
