import { DateFormat, ResumeItem } from '../resume.models';

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** Escapes text for HTML. Everything the student types goes through this before it is put on the page. */
export function esc(s: string | null | undefined): string {
  return (s ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

/** Escaped text where **word** is bold. The only formatting the editor allows. */
export function rich(s: string | null | undefined): string {
  return esc(s).replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
}

/** A link target that is safe to put in href (http / https / mailto only), or '' when the text is not a link. */
export function safeUrl(u: string | null | undefined): string {
  const v = (u ?? '').trim();
  if (!v || /\s/.test(v)) return '';
  if (/^https?:\/\//i.test(v) || /^mailto:/i.test(v)) return v;
  if (/^[a-z][a-z0-9+.-]*:/i.test(v)) return '';
  return /^[\w-]+(\.[\w-]+)+(\/\S*)?$/i.test(v) ? 'https://' + v : '';
}

/** The link as shown on paper: no scheme, no trailing slash. */
export function shortUrl(u: string): string {
  return u.replace(/^(https?:\/\/|mailto:)/i, '').replace(/^www\./i, '').replace(/\/$/, '');
}

export function link(u: string | null | undefined, label?: string): string {
  const href = safeUrl(u);
  if (!href) return esc(label ?? u ?? '');
  return `<a class="rs-link" href="${esc(href)}">${esc(label ?? shortUrl(href))}</a>`;
}

/**
 * Any of "2024-06", "06/2024", "Jun 2024", "June 2024" or "2024" is shown in the format the student chose ("Jun 2024", "06/2024", "2024").
 * Text that is none of these (e.g. "Summer 2024") is shown as typed.
 */
export function fmtDate(v: string | null | undefined, f: DateFormat): string {
  const s = (v ?? '').trim();
  let year = '', month = 0;
  let m: RegExpExecArray | null;
  if ((m = /^(\d{4})-(\d{1,2})$/.exec(s))) { year = m[1]; month = Number(m[2]); }
  else if ((m = /^(\d{1,2})[/.-](\d{4})$/.exec(s))) { year = m[2]; month = Number(m[1]); }
  else if ((m = /^([A-Za-z]{3,9})\.?,?\s+(\d{4})$/.exec(s))) {
    const idx = MONTHS.findIndex(x => m![1].toLowerCase().startsWith(x.toLowerCase()));
    if (idx >= 0) { year = m[2]; month = idx + 1; }
  } else if (/^\d{4}$/.test(s)) { return s; }
  if (!year || month < 1 || month > 12) return s;
  const mm = String(month).padStart(2, '0');
  return f === 'YYYY' ? year : f === 'MM/YYYY' ? `${mm}/${year}` : `${MONTHS[month - 1]} ${year}`;
}

export function dateRange(it: Pick<ResumeItem, 'start' | 'end' | 'current'>, f: DateFormat): string {
  const a = fmtDate(it.start, f);
  const b = it.current ? 'Present' : fmtDate(it.end, f);
  if (a && b) return `${a} – ${b}`;
  return a || b;
}
