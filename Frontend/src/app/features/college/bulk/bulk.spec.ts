import { of, throwError, firstValueFrom } from 'rxjs';
import { fetchAll, matchRolls, parseRolls, runEach } from './bulk';

describe('bulk helpers', () => {
  it('reads roll numbers in any separator, without repeats', () => {
    expect(parseRolls('22COMP001, 22comp002;22COMP001\n22COMP003\t22COMP004  ')).toEqual(['22COMP001', '22comp002', '22COMP003', '22COMP004']);
    expect(parseRolls('  \n ')).toEqual([]);
  });

  it('matches roll numbers ignoring case and reports the unknown ones', () => {
    const r = matchRolls([{ roll: 'A1' }, { roll: 'A2' }], ['a2', 'B9'], x => x.roll);
    expect(r.found).toEqual([{ roll: 'A2' }]);
    expect(r.missing).toEqual(['B9']);
  });

  it('collects every page', async () => {
    const data = Array.from({ length: 1203 }, (_, i) => i);
    const rows = await firstValueFrom(fetchAll(p => of({ content: data.slice(p * 500, (p + 1) * 500), totalElements: data.length })));
    expect(rows).toEqual(data);
  });

  it('keeps going when one item fails and names it', async () => {
    const r = await firstValueFrom(runEach([1, 2, 3], n => n === 2 ? throwError(() => ({ message: 'no' })) : of(n), n => `#${n}`));
    expect(r).toEqual({ updated: 2, skipped: ['#2: no'] });
  });
});
