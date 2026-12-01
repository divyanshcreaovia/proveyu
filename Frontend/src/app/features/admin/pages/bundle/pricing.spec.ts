import { INITIAL_STATE, billed, calc, market, quoteText } from './pricing';

describe('bundle pricing', () => {
  it('prices the default bundle: Pro, 500 students', () => {
    const q = calc(INITIAL_STATE);
    expect(q.sub).toBe(50000 + 500 * 599);
    expect(q.tot).toBe(q.sub);
  });
  it('charges the lower rate above 1,000 students and bills at least 100', () => {
    expect(calc({ ...INITIAL_STATE, n: 1500 }).sub).toBe(50000 + 1000 * 599 + 500 * 400);
    expect(billed(40)).toBe(100);
    expect(calc({ ...INITIAL_STATE, n: 0 }).n).toBe(100);
  });
  it('adds the exam plan with its minimum charge, and GST on top', () => {
    const small = calc({ ...INITIAL_STATE, n: 100, ex: true, sems: 1, pp: 1 });
    expect(small.rows.at(-1)).toEqual(['Exam plan, 1 semester × 1 papers × ₹45 per student (minimum)', 25000]);
    expect(calc({ ...INITIAL_STATE, gst: true }).tot).toBeCloseTo(calc(INITIAL_STATE).sub * 1.18);
  });
  it('totals the four parts bought separately', () => {
    expect(market(500).total).toBe(75000 + 500 * ((96 + 300 + 1250) / 3 + 1000 + (999 + 1788 + 1999) / 3));
    expect(quoteText(INITIAL_STATE)).toContain('Subtotal: ₹3,49,500');
  });
});
