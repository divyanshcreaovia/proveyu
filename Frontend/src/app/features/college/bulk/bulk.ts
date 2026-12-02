import { EMPTY, Observable, catchError, concatMap, expand, from, map, of, reduce, tap, toArray } from 'rxjs';
import { Page } from '../../../core/api';
import { BulkResult } from '../../../core/models/college.models';
import { ToastService } from '../../../core/services/toast.service';

/** The most records one bulk request may carry (the server enforces the same limit). */
export const BULK_LIMIT = 2000;

/** Every row of a server-paged list, page after page: what "select all 500" needs. */
export function fetchAll<T>(page: (index: number) => Observable<Pick<Page<T>, 'content' | 'totalElements'>>): Observable<T[]> {
  let index = 0, seen = 0;
  return page(0).pipe(
    expand(p => {
      seen += p.content.length;
      return p.content.length && seen < p.totalElements ? page(++index) : EMPTY;
    }),
    reduce((all, p) => all.concat(p.content), [] as T[]),
  );
}

/** Roll numbers pasted from an e-mail or an Excel column: separated by new lines, commas, semicolons, tabs or spaces. */
export function parseRolls(text: string): string[] {
  const seen = new Map<string, string>();
  for (const part of text.split(/[\s,;]+/)) {
    const roll = part.trim();
    if (roll && !seen.has(roll.toLowerCase())) seen.set(roll.toLowerCase(), roll);
  }
  return [...seen.values()];
}

export function matchRolls<T>(rows: T[], rolls: string[], rollOf: (row: T) => string | undefined): { found: T[]; missing: string[] } {
  const byRoll = new Map(rows.map(r => [(rollOf(r) ?? '').toLowerCase(), r]));
  const found: T[] = [], missing: string[] = [];
  for (const roll of rolls) {
    const row = byRoll.get(roll.toLowerCase());
    if (row) found.push(row); else missing.push(roll);
  }
  return { found, missing };
}

/**
 * Runs one request per item, one after the other (for actions that have no bulk endpoint, such as file uploads).
 * A failure is noted against its item and the rest carry on.
 */
export function runEach<T>(items: T[], action: (item: T) => Observable<unknown>, label: (item: T) => string,
                           progress?: (done: number, total: number) => void): Observable<BulkResult> {
  let done = 0;
  return from(items).pipe(
    concatMap(item => action(item).pipe(
      map(() => null),
      catchError((e: { message?: string }) => of(`${label(item)}: ${e?.message ?? 'failed'}`)),
      tap(() => progress?.(++done, items.length)),
    )),
    toArray(),
    map(results => {
      const skipped = results.filter((r): r is string => r !== null);
      return { updated: results.length - skipped.length, skipped };
    }),
  );
}

export function announceResult(toast: ToastService, result: BulkResult, verb: string): void {
  const text = `${result.updated} ${verb}${result.skipped.length ? `, ${result.skipped.length} skipped (see the list)` : ''}`;
  if (result.updated) toast.success(text); else toast.warning(text);
}
