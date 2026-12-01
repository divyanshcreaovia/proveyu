/** Prices, features, market data and the arithmetic of the bundle calculator (admin > Bundle calculator). Pure functions. */

export type PlanKey = 'pro' | 'max';
export interface Plan { name: string; fee: number; r1: number; r2: number; iv: number; ex: number; pp: number; blurb: string; }

export const PLANS: Record<PlanKey, Plan> = {
  pro: { name: 'Pro', fee: 50000, r1: 599, r2: 400, iv: 2, ex: 10, pp: 45, blurb: 'Placement, practice and exams in one place.' },
  max: { name: 'Campus Max', fee: 75000, r1: 799, r2: 600, iv: 3, ex: 15, pp: 39,
    blurb: 'Everything in Pro, plus CXO dashboards, branding, 3 AI interviews a month and a lower exam rate.' },
};

export interface BundleState { n: number; plan: PlanKey; ex: boolean; sems: number; pp: number; gst: boolean; }
export const INITIAL_STATE: BundleState = { n: 500, plan: 'pro', ex: false, sems: 2, pp: 6, gst: false };

export const MIN_STUDENTS = 100;
export const MAX_STUDENTS = 20000;
export const STUDENT_CHIPS = [100, 250, 500, 1000, 2000, 3000];

export const inr = (v: number): string => '₹' + Math.round(v).toLocaleString('en-IN');
export const num = (v: number): string => v.toLocaleString('en-IN');
export const billed = (n: number): number => Math.max(MIN_STUDENTS, n || 0);
/** AI interviews each student gets in a year. */
export const interviewsPerYear = (p: Plan): number => p.iv * 12;

export interface Quote { p: Plan; n: number; rows: [string, number][]; sub: number; gst: number; tot: number; }

export function calc(s: BundleState, plan: PlanKey = s.plan): Quote {
  const p = PLANS[plan], n = billed(s.n), a = Math.min(n, 1000), b = Math.max(0, n - 1000);
  const rows: [string, number][] = [['Platform fee', p.fee], [`${a} students × ${inr(p.r1)}`, a * p.r1]];
  if (b) rows.push([`${b} students × ${inr(p.r2)}`, b * p.r2]);
  let sub = p.fee + a * p.r1 + b * p.r2;
  if (s.ex) {
    const papers = Math.max(1, s.pp || 1);
    let e = n * s.sems * papers * p.pp;
    let label = `Exam plan, ${s.sems}${s.sems === 2 ? ' semesters' : ' semester'} × ${papers} papers × ${inr(p.pp)} per student`;
    if (e < 25000) { e = 25000; label += ' (minimum)'; }
    rows.push([label, e]);
    sub += e;
  }
  return { p, n, rows, sub, gst: sub * 0.18, tot: s.gst ? sub * 1.18 : sub };
}

// ------------------------------------------------------------------ features
export interface Feature { name: string; text: string; pro: boolean | string; max: boolean | string; extra?: (q: Quote) => string; }

export const FEATURES: Feature[] = [
  { name: 'Complete placement management tool (ProveYu)', text: 'Whole placement workflow in one place: drives, eligibility, rounds, interviews, offers, audit log', pro: true, max: true },
  { name: 'Recruiter Drive Room', text: 'Companies run their own drives and scorecards', pro: true, max: true },
  { name: 'NIRF/NAAC-style reports', text: '7 reports in xlsx, CSV, PDF, with scheduled e-mail on Max', pro: true, max: true },
  { name: 'Off-campus jobs and NOC', text: 'NOC approval as PDF on college letterhead', pro: true, max: true },
  { name: '20 company-style mock tests a year', text: 'MCQ + coding in every test, easy to hard, set to real hiring-test standards from TCS to Amazon level', pro: true, max: true },
  { name: 'Online exams a year', text: 'College exams run online with camera, mic and tab proctoring and live monitoring', pro: '10 exams a year', max: '15 exams a year' },
  { name: 'Support platform 24x7', text: 'Raise and track issues any time, day or night, for the placement cell', pro: true, max: true },
  { name: 'Camera, mic and tab proctoring', text: 'Live monitor, screenshots, proctoring log', pro: true, max: true },
  { name: 'Code ground', text: '374 curated DSA problems, 16 topics, 4 languages, leaderboard, daily problem', pro: true, max: true },
  { name: 'AI mock interview', text: 'Voice or typed answers with a report. Students can buy extra interviews whenever they need.', pro: '2 a month', max: '3 a month',
    extra: q => ` Included: ${q.p.iv} a month for each student, ${interviewsPerYear(q.p)} a year, ${num(interviewsPerYear(q.p) * q.n)} interviews in total for ${num(q.n)} students.` },
  { name: 'CXO AI dashboards', text: 'Leaders ask a question, get a dashboard', pro: false, max: true },
  { name: 'Branding and scheduled reports', text: 'College logo, reports e-mailed on a schedule', pro: false, max: true },
];

export const examFeatures = (): [string, string][] => [
  ['Whole-college online exams', 'Every student can take semester papers online'],
  ['Proctoring on every paper', 'Camera, mic, tab-switch checks and screenshots'],
  ['Papers per semester of your choice', `Priced per student per paper: ${inr(PLANS.pro.pp)} on Pro, ${inr(PLANS.max.pp)} on Campus Max`],
  ['Marks register', 'Results and CSV register for the exam cell'],
];

// ------------------------------------------------------------------ market data
/** value = rupees per student per year (or a flat yearly fee); used = counted in the averages; otherwise shown for reference. */
export interface Vendor { name: string; price: string; value: number | null; used: boolean; ref: string; source: string; }
export interface Category { name: string; flat: boolean; vendors: Vendor[]; }

const v = (name: string, price: string, value: number | null, used: boolean, ref: string, source: string): Vendor => ({ name, price, value, used, ref, source });

export const MARKET: Category[] = [
  { name: 'Placement management', flat: true, vendors: [
    v('ADREM Campus Placement Suite', '₹75,000 per year, flat', 75000, true, '', 'Itechguides listing'),
    v('Ken42, Skynet, Placecom, Superset', 'Quote only', null, false, 'Quote only', 'Vendors, comparison guide'),
  ] },
  { name: 'Online exams and proctoring', flat: false, vendors: [
    v('EzExam', '₹8 per student per month', 96, true, '', 'Vendor pricing page'),
    v('PaperShala', 'About ₹300 per student per year', 300, true, '', 'Capterra, 200-student plan'),
    v('Mettl', '₹1,250 per student per year, live proctoring', 1250, true, '', 'One college order, 2021'),
    v('SpeedExam', '$240 a year for 500 attempts', null, false, '₹22,800 a year plan', 'Capterra'),
    v('Eklavvya', 'From $600 a year', null, false, 'From ₹57,000 a year', 'Software Advice'),
    v('ExamOnline', 'From $3 per exam', null, false, '₹285 per student per exam', 'SourceForge'),
  ] },
  { name: 'Coding practice', flat: false, vendors: [
    v('PrepInsta, college rate', 'Under ₹1,000 per student (ceiling)', 1000, true, '', '2022 press release'),
    v('CodeTantra', 'Campus-wide licence, ₹7,16,800 a year, seats not stated', null, false, '₹7,16,800 a year', 'One college’s software list'),
    v('Codio', '$48 to $90 per student, US universities', null, false, '₹4,560 to ₹8,550 per student', 'Vendor pricing'),
    v('iamneo, Hitbullseye', 'Quote only', null, false, 'Quote only', 'Vendors'),
  ] },
  { name: 'AI interview and communication', flat: false, vendors: [
    v('TalkBetter', '₹999 per student per year', 999, true, '', 'Developer listing'),
    v('SpeakX for Colleges', '₹149 per learner per month, billed yearly', 1788, true, '', 'Comparison guide'),
    v('TalkDrill Campus Pro', '₹1,999 per student per year', 1999, true, '', 'Vendor pricing page'),
    v('TalkDrill Campus Pro+', '₹4,899 per student per year, premium tier', null, false, '₹4,899 per student', 'Vendor pricing page'),
    v('Eklavvya, FloCareer', 'Custom quote', null, false, 'Quote only', 'Vendors'),
  ] },
];

export interface MarketTotal { parts: { name: string; total: number; average: number; used: number }[]; total: number; perStudent: number; }

/** What the four parts cost when bought separately, for n students. */
export function market(students: number): MarketTotal {
  const n = billed(students);
  const parts = MARKET.map(c => {
    const values = c.vendors.filter(x => x.used).map(x => x.value as number);
    const average = values.reduce((s, x) => s + x, 0) / values.length;
    return { name: c.name, total: c.flat ? average : average * n, average, used: values.length };
  });
  const total = parts.reduce((s, p) => s + p.total, 0);
  return { parts, total, perStudent: total / n };
}

export function quoteText(s: BundleState): string {
  const c = calc(s), m = market(c.n), per = interviewsPerYear(c.p);
  return `ProveYu quote: ${c.p.name}, ${c.n} students, 1 year\n`
    + c.rows.map(([label, value]) => `${label}: ${inr(value)}\n`).join('')
    + `Subtotal: ${inr(c.sub)}\nGST 18%: ${inr(c.gst)}\nTotal incl. GST: ${inr(c.sub + c.gst)}\n\nCost to the college per student:\n`
    + `${inr(c.sub / c.n)} per student a year + GST (${inr((c.sub + c.gst) / c.n)} incl. GST)\n${inr(c.sub / c.n / 12)} per student a month + GST\n\n`
    + `Includes: 20 company-style mock tests a year (MCQ + coding, easy to hard, TCS to Amazon level), ${c.p.ex} online exams a year, and `
    + `${num(per * c.n)} AI interviews a year (${c.p.iv} a month, ${per} per student).\n\n`
    + `Same four parts bought separately (market average): ${inr(m.total)}, ${inr(m.perStudent)} per student`;
}
