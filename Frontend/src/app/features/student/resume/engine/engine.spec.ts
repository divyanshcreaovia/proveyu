import { describe, expect, it } from 'vitest';
import { fill } from './paginate';
import { dateRange, esc, fmtDate, rich, safeUrl } from './format';
import { buildParts, pageStyle } from './templates';
import { normalizeData, normalizeTheme, emptyItem, emptySection } from '../resume.models';

describe('fill (page splitting)', () => {
  it('keeps blocks in order and starts a new page when the next one does not fit', () => {
    expect(fill([300, 300, 300, 300], 700, 1000)).toEqual([[0, 1], [2, 3]]);
  });
  it('uses the smaller room of the first page (header, side column)', () => {
    expect(fill([300, 300, 300], 500, 1000)).toEqual([[0], [1, 2]]);
  });
  it('gives a block taller than a page a page of its own instead of looping', () => {
    expect(fill([100, 1500, 100], 1000, 1000)).toEqual([[0], [1], [2]]);
  });
  it('is empty-safe', () => { expect(fill([], 1000, 1000)).toEqual([[]]); });
});

describe('text safety', () => {
  it('escapes html', () => { expect(esc('<img src=x onerror=alert(1)> & "q"')).toBe('&lt;img src=x onerror=alert(1)&gt; &amp; &quot;q&quot;'); });
  it('allows only **bold** as formatting', () => { expect(rich('a **b** <i>c</i>')).toBe('a <strong>b</strong> &lt;i&gt;c&lt;/i&gt;'); });
  it('accepts http(s) and bare domains, refuses script links', () => {
    expect(safeUrl('github.com/me')).toBe('https://github.com/me');
    expect(safeUrl('https://x.dev/a')).toBe('https://x.dev/a');
    expect(safeUrl('javascript:alert(1)')).toBe('');
    expect(safeUrl('data:text/html,hi')).toBe('');
    expect(safeUrl('not a link')).toBe('');
  });
});

describe('dates', () => {
  it('shows any common input in the chosen format', () => {
    expect(fmtDate('2024-06', 'MMM YYYY')).toBe('Jun 2024');
    expect(fmtDate('June 2024', 'MM/YYYY')).toBe('06/2024');
    expect(fmtDate('6/2024', 'YYYY')).toBe('2024');
    expect(fmtDate('2026', 'MMM YYYY')).toBe('2026');
    expect(fmtDate('Summer 2024', 'MMM YYYY')).toBe('Summer 2024');
  });
  it('builds ranges and "Present"', () => {
    expect(dateRange({ start: '2024-06', end: '2024-08', current: false }, 'MMM YYYY')).toBe('Jun 2024 – Aug 2024');
    expect(dateRange({ start: '2024-06', end: '', current: true }, 'MMM YYYY')).toBe('Jun 2024 – Present');
    expect(dateRange({ start: '', end: '2026', current: false }, 'MMM YYYY')).toBe('2026');
  });
});

describe('templates', () => {
  const data = normalizeData({ basics: { name: 'Riya <b>', email: 'r@x.com' } as never, sections: [] });
  const projects = emptySection('projects');
  const p = emptyItem();
  p.title = 'Portal';
  p.bullets = ['one', 'two', 'three', 'four', 'five', 'six', 'seven'];
  projects.items.push(p);
  data.sections.push(projects);
  const empty = emptySection('education');
  data.sections.push(empty);

  for (const key of ['classic', 'modern', 'minimal', 'professional', 'compact'] as const) {
    it(`${key}: puts the name first, escapes it, skips empty sections and splits a long entry`, () => {
      const parts = buildParts(data, normalizeTheme(null), key);
      const all = parts.head + parts.blocks.join('');
      expect(all).toContain('Riya &lt;b&gt;');
      expect(all).not.toContain('Riya <b>');
      expect(all.indexOf('Riya')).toBeLessThan(all.indexOf('Portal'));
      expect(all).not.toContain('Education');
      expect(parts.blocks.filter(b => b.includes('rs-blk rs-cont"'))).toHaveLength(1);
      expect(all).toContain('•');
    });
  }
});

describe('page settings typed by hand', () => {
  const t = (o: object) => pageStyle({ ...normalizeTheme({}), ...o } as any);
  it('accepts 9 pt, 1.15 spacing and an 8 mm margin as they are', () => {
    expect(t({ fontSize: 9, lineHeight: 1.15, margin: 8 })).toContain('--fs:9pt;--lh:1.15;--mg:8mm');
  });
  it('accepts values below the old slider limits', () => {
    expect(t({ fontSize: 8, lineHeight: 1, margin: 5 })).toContain('--fs:8pt;--lh:1;--mg:5mm');
  });
  it('keeps absurd values inside the limits', () => {
    expect(t({ fontSize: 40, lineHeight: 9, margin: 90 })).toContain('--fs:12pt;--lh:1.8;--mg:25mm');
    expect(t({ fontSize: 1, lineHeight: 0, margin: -3 })).toContain('--fs:8pt;--lh:1;--mg:5mm');
  });
});
