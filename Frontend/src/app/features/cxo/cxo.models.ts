/** Types of the CXO portal (mirror com.proveyu.cxo.domain.CxoModel). */

export type WidgetType = 'KPI' | 'BAR' | 'COLUMN' | 'LINE' | 'AREA' | 'DONUT' | 'TABLE';
export type Dimension = 'NONE' | 'BRANCH' | 'BATCH' | 'MONTH' | 'COMPANY' | 'STATUS' | 'TYPE' | 'TIER' | 'CTC_BAND' | 'TEST' | 'DIFFICULTY' | 'STAGE'
  | 'ROUND' | 'STUDENT' | 'ANNOUNCEMENT' | 'JOB' | 'YEAR' | 'LANGUAGE' | 'GENDER' | 'CGPA_BAND' | 'TOPIC' | 'BACKLOG' | 'TENTH_BAND' | 'TWELFTH_BAND'
  | 'CYCLE' | 'SUBJECT' | 'LAB' | 'SECTION' | 'SEMESTER' | 'ROLE' | 'PROGRAMME' | 'NOTICE'
  | 'DEGREE' | 'GAP' | 'DRIVE' | 'MODE' | 'LOCATION' | 'SOURCE' | 'PANEL' | 'INDUSTRY' | 'REASON' | 'READINESS' | 'ACTION' | 'ACTOR' | 'SCORE_BAND' | 'PROCTOR' | 'ENGAGEMENT';
export type Unit = 'COUNT' | 'PERCENT' | 'LPA' | 'SCORE' | 'CGPA';
export type WidgetSize = 'sm' | 'md' | 'lg';

/** Only some rows count: values of a split ("TCS", "Female", "Hard") or a CGPA range (dimension CGPA_BAND with min / max, inclusive). */
export interface WidgetFilter { dimension: Dimension; values: string[]; min?: number | null; max?: number | null; }

export interface WidgetSpec {
  id: string; title: string; type: WidgetType; metric: string; dimension: Dimension;
  batchYear?: number | null; batches?: number[] | null; branchCode?: string | null; from?: string | null; to?: string | null; limit?: number | null; size: WidgetSize;
  filters?: WidgetFilter[] | null;
}

/** How a filter reads on a card: "TCS", "Easy or Hard", "CGPA 8 and above" (the same words as the server's titles). */
export function describeFilter(f: WidgetFilter): string {
  if (f.min != null || f.max != null) {
    // CGPA out of 10, package in LPA, 10th / 12th in percent
    const pre = f.dimension === 'CTC_BAND' ? '' : f.dimension === 'TENTH_BAND' ? '10th ' : f.dimension === 'TWELFTH_BAND' ? '12th ' : 'CGPA ';
    const unit = f.dimension === 'CTC_BAND' ? ' LPA' : f.dimension === 'TENTH_BAND' || f.dimension === 'TWELFTH_BAND' ? '%' : '';
    return f.min != null && f.max != null ? `${pre}${f.min} to ${f.max}${unit}` : f.min != null ? `${pre}${f.min}${unit} and above` : `${pre}up to ${f.max}${unit}`;
  }
  const values = f.dimension === 'TYPE' ? (f.values ?? []).map(typeName) : (f.values ?? []);
  return values.join(' or ');
}

/** A drive / offer type as people say it: INTERNSHIP -> Internship, ON_CAMPUS -> On campus, PPO stays. */
export function typeName(v: string): string {
  if (!v || v === 'PPO') return v;
  const s = v.replace(/_/g, ' ').toLowerCase();
  return s.charAt(0).toUpperCase() + s.slice(1);
}

export interface DashboardSpec { title: string; summary?: string | null; widgets: WidgetSpec[]; }

export interface WidgetData {
  widgetId: string; unit: Unit; value: number | null; labels: string[]; values: (number | null)[];
  /** KPI only: the same number for the previous batch or the same period last year, and which one it is. */
  previous?: number | null; previousLabel?: string | null;
  /** A ranking cut to its top N: how many groups there are in all ("top 10 of 34"). */
  groups?: number | null;
}

export interface Insight { headline: string; bullets: string[]; }

export interface BuildStatus { step: 'understand' | 'plan' | 'query' | 'insight'; message: string; }

export interface BuildDone { spec: DashboardSpec; source: 'AI' | 'RULES'; cached: boolean; durationMs: number; notices?: string[]; }

/** The last dashboard on screen, kept in the browser so the next visit renders instantly. */
export interface Snapshot { spec: DashboardSpec; data: Record<string, WidgetData>; insight: Insight | null; savedId: string | null;
  prompt: string; source: 'AI' | 'RULES' | null; at: number; }

export interface MetricInfo { key: string; label: string; description: string; unit: Unit; dimensions: Dimension[]; drillable?: boolean; }

export interface Catalog { metrics: MetricInfo[]; branches: string[]; batches: number[]; suggestions: string[]; aiEnabled: boolean; }

export interface CxoMe { userId: string; fullName: string; email: string; designation?: string; collegeId: string; collegeName: string; }

export interface DashboardSummary { id: string; title: string; prompt?: string; widgets: number; pinned: boolean; updatedAt: string; }

export interface DashboardDetail { id: string; title: string; prompt?: string; spec: DashboardSpec; pinned: boolean; updatedAt: string; }

/** One event of the live build stream. */
export type BuildEvent =
  | { type: 'status'; data: BuildStatus }
  | { type: 'plan'; data: DashboardSpec }
  | { type: 'widget'; data: WidgetData }
  | { type: 'insight'; data: Insight }
  | { type: 'done'; data: BuildDone }
  | { type: 'error'; data: { message: string } };

// ---------------------------------------------------------------- drill-down, changes, forecast, benchmark, sharing

export interface DrillRow { name: string; roll: string | null; branch: string | null; batch: number | null; cgpa: number | null; status: string | null; placed: boolean; }
export interface Drill { rows: DrillRow[]; truncated: boolean; note: string | null; }

export interface Change { key: string; label: string; unit: Unit; current: number | null; previous: number | null; higherIsBetter: boolean; }
export interface ChangeReport {
  days: number; from: string; to: string; previousFrom: string; previousTo: string; changes: Change[];
  topCompanies: { name: string; count: number }[]; highlights: string[];
}

export interface ForecastPoint { month: string; placed: number | null; low: number | null; base: number | null; high: number | null; }
export interface Forecast {
  batch: number; asOf: string; until: string; eligible: number; placed: number; placedPercent: number; recent30: number; recent60: number; recent90: number;
  perMonthLow: number; perMonthBase: number; perMonthHigh: number; projectedLow: number; projectedBase: number; projectedHigh: number;
  projectedBasePercent: number; confidence: 'OK' | 'LOW'; series: ForecastPoint[]; lastYear: string | null; notes: string[];
}

export interface BenchmarkRow { label: string; values: string[]; note: string | null; }
export interface Benchmark { year: number; years: number[]; rows: BenchmarkRow[]; branchHeader: string[]; branches: string[][]; notes: string[]; }

export interface ShareLink { id: string; dashboardId: string; token: string | null; path: string | null; expiresAt: string; createdAt: string; views: number; revoked: boolean; }
export interface SharedBoard {
  title: string; college: string; sharedBy: string; spec: DashboardSpec; data: WidgetData[]; insight: Insight | null; expiresAt: string; generatedAt: string;
}
