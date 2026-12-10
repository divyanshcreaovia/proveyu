import { ResumeData, ResumeItem, ResumeSection, ResumeTheme, SectionType, TemplateKey, THEME_LIMITS } from '../resume.models';
import { dateRange, esc, link, rich, safeUrl } from './format';
import { FONT_STACKS } from './fonts';

export interface TemplateDef {
  key: TemplateKey;
  name: string;
  blurb: string;
  /** "best": one column, read perfectly by every ATS. "good": two columns, still read in the right order. */
  ats: 'best' | 'good';
  layout: 'single' | 'left' | 'right';
  /** Sections drawn in the side column of a two column template. */
  sideTypes: SectionType[];
  css: string;
}

/** What a template turns a resume into: an optional full width header, an optional side column, and the blocks that flow down the pages. */
export interface Parts {
  def: TemplateDef;
  css: string;
  head: string;
  side: string;
  blocks: string[];
}

// ---------------------------------------------------------------------------------------------------------------- shared css
export const BASE_CSS = `
.rs-page,.rs-page *{box-sizing:border-box;margin:0;padding:0}
.rs-page{position:relative;width:210mm;height:296.5mm;overflow:hidden;background:#fff;color:#1a1a1a;display:flex;flex-direction:column;padding:var(--mg);
  font-family:var(--ff);font-size:var(--fs);line-height:var(--lh);break-after:page;page-break-after:always;-webkit-print-color-adjust:exact;print-color-adjust:exact;--gap:3.2mm}
.rs-page:last-child{break-after:auto;page-break-after:auto}
.rs-measure .rs-page{height:auto;overflow:visible}
.rs-cols{flex:1;min-height:0;display:grid;grid-template-columns:minmax(0,1fr);grid-template-rows:minmax(0,1fr);align-items:stretch}
.rs-main{min-width:0;grid-column:1;grid-row:1}
.rs-blk{padding-bottom:var(--gap)}
.rs-row{display:flex;justify-content:space-between;align-items:baseline;gap:4mm}
.rs-row>:first-child{min-width:0}
.rs-t{font-weight:700}
.rs-d{white-space:nowrap;flex:none;font-size:.92em;color:#4b5563}
.rs-ul{list-style:none;padding-left:1.2mm;margin-top:.9mm}
.rs-ul li{display:flex;gap:2mm}
.rs-bl{flex:none}
.rs-bt{min-width:0}
.rs-ul li+li{margin-top:.4mm}
.rs-cont .rs-ul{margin-top:0}
.rs-p{margin-top:.7mm;white-space:pre-line}
.rs-sk+.rs-sk{margin-top:.5mm}
.rs-skl{font-weight:700}
.rs-link{color:inherit;text-decoration:none}
.rs-name{font-weight:700;line-height:1.15}
.rs-contact{margin-top:1.2mm;font-size:.95em}
.rs-line{display:flex;justify-content:space-between;align-items:baseline;gap:4mm}
.rs-split{padding-bottom:0}
.rs-side .rs-row,.rs-side .rs-line{display:block}
.rs-side .rs-d{display:block;white-space:normal}
`;

export const TEMPLATES: TemplateDef[] = [
  {
    key: 'classic', name: 'Classic', blurb: 'Centred name, serif type, ruled headings. The safest choice for any company.', ats: 'best', layout: 'single', sideTypes: [],
    css: `
.rs-t-classic{--gap:3mm}
.rs-t-classic .rs-hd{text-align:center;padding-bottom:3.5mm}
.rs-t-classic .rs-name{font-size:2.3em;letter-spacing:.03em;color:var(--ac)}
.rs-t-classic .rs-headline{font-style:italic;margin-top:.6mm}
.rs-t-classic .rs-h{font-size:1.05em;font-weight:700;text-transform:uppercase;letter-spacing:.07em;color:var(--ac);border-bottom:.3mm solid var(--ac);padding-bottom:.7mm;margin-bottom:1.8mm}
.rs-t-classic .rs-s{font-style:italic}`,
  },
  {
    key: 'modern', name: 'Modern', blurb: 'Tinted side column for skills and certificates, large coloured name.', ats: 'good', layout: 'left', sideTypes: ['skills', 'languages', 'certifications'],
    css: `
.rs-t-modern{--gap:3.4mm}
.rs-t-modern .rs-cols{grid-template-columns:50mm minmax(0,1fr)}
.rs-t-modern .rs-main{grid-column:2;grid-row:1;padding-left:6mm}
.rs-t-modern .rs-side{grid-column:1;grid-row:1;margin:calc(-1 * var(--mg)) 0 calc(-1 * var(--mg)) calc(-1 * var(--mg));padding:var(--mg) 5mm var(--mg) var(--mg);background:color-mix(in srgb,var(--ac) 9%,#fff)}
.rs-t-modern .rs-hd{padding-bottom:4mm}
.rs-t-modern .rs-name{font-size:2.5em;color:var(--ac)}
.rs-t-modern .rs-headline{margin-top:.8mm;font-size:1.1em;color:#374151}
.rs-t-modern .rs-h{font-size:1em;font-weight:700;text-transform:uppercase;letter-spacing:.07em;color:var(--ac);border-bottom:.25mm solid #d1d5db;padding-bottom:.8mm;margin-bottom:1.8mm}
.rs-t-modern .rs-side .rs-h{border-bottom:.35mm solid var(--ac)}
.rs-t-modern .rs-s{color:#374151}
.rs-t-modern .rs-side .rs-sblk{padding-bottom:5mm}`,
  },
  {
    key: 'minimal', name: 'Minimal', blurb: 'Light and airy. Small coloured headings, no lines, plenty of white space.', ats: 'best', layout: 'single', sideTypes: [],
    css: `
.rs-t-minimal{--gap:4.2mm}
.rs-t-minimal .rs-hd{padding-bottom:4.5mm}
.rs-t-minimal .rs-name{font-size:2.4em;letter-spacing:-.01em}
.rs-t-minimal .rs-headline{color:var(--ac);margin-top:.8mm;font-size:1.08em}
.rs-t-minimal .rs-contact{color:#4b5563}
.rs-t-minimal .rs-h{font-size:.82em;font-weight:700;text-transform:uppercase;letter-spacing:.07em;color:var(--ac);margin-bottom:2.2mm}
.rs-t-minimal .rs-s{color:#4b5563}`,
  },
  {
    key: 'professional', name: 'Professional', blurb: 'Full-width colour band with your name, a narrow side column for skills.', ats: 'good', layout: 'right', sideTypes: ['skills', 'languages', 'certifications', 'achievements'],
    css: `
.rs-t-professional{--gap:3.2mm}
.rs-t-professional .rs-head{margin:calc(-1 * var(--mg)) calc(-1 * var(--mg)) 5mm;padding:calc(var(--mg) * .9) var(--mg) 5mm;background:var(--ac);color:#fff}
.rs-t-professional .rs-name{font-size:2.4em;letter-spacing:.01em}
.rs-t-professional .rs-headline{margin-top:.6mm;font-size:1.1em;color:#e0e7ff}
.rs-t-professional .rs-contact{margin-top:2mm;color:#e0e7ff}
.rs-t-professional .rs-cols{grid-template-columns:minmax(0,1fr) 52mm}
.rs-t-professional .rs-side{grid-column:2;grid-row:1;margin-left:6mm;padding-left:5mm;border-left:.3mm solid #d1d5db}
.rs-t-professional .rs-h{font-size:1em;font-weight:700;text-transform:uppercase;letter-spacing:.07em;color:var(--ac);border-bottom:.25mm solid #d1d5db;padding-bottom:.8mm;margin-bottom:1.8mm}
.rs-t-professional .rs-s{color:#374151}
.rs-t-professional .rs-side .rs-sblk{padding-bottom:4.5mm}`,
  },
  {
    key: 'compact', name: 'Compact', blurb: 'Dense one-pager for freshers with a lot to show. Tight spacing, tinted headings.', ats: 'best', layout: 'single', sideTypes: [],
    css: `
.rs-t-compact{--gap:2.2mm}
.rs-t-compact .rs-hd{display:flex;justify-content:space-between;align-items:flex-end;gap:6mm;padding-bottom:3mm;border-bottom:.5mm solid var(--ac);margin-bottom:2.5mm}
.rs-t-compact .rs-hd-l{min-width:0}
.rs-t-compact .rs-name{font-size:2.1em;color:var(--ac)}
.rs-t-compact .rs-headline{margin-top:.4mm}
.rs-t-compact .rs-hd-r{text-align:right;font-size:.92em;line-height:1.45}
.rs-t-compact .rs-h{font-size:.95em;font-weight:700;text-transform:uppercase;letter-spacing:.07em;color:var(--ac);background:color-mix(in srgb,var(--ac) 10%,#fff);padding:.6mm 2mm;margin-bottom:1.4mm}
.rs-t-compact .rs-ul{margin-top:.5mm}
.rs-t-compact .rs-ul li+li{margin-top:.2mm}
.rs-t-compact .rs-s{color:#374151}`,
  },
];

export const templateDef = (key: TemplateKey): TemplateDef => TEMPLATES.find(t => t.key === key) ?? TEMPLATES[0];

// ---------------------------------------------------------------------------------------------------------------- html
const filled = (it: ResumeItem): boolean => !!(it.title.trim() || it.subtitle.trim() || it.text.trim() || it.meta.trim() || it.location.trim() || it.bullets.some(b => b.trim()));

function contacts(d: ResumeData): string[] {
  const b = d.basics;
  const out: string[] = [];
  if (b.email.trim()) out.push(link('mailto:' + b.email.trim(), b.email.trim()));
  if (b.phone.trim()) out.push(esc(b.phone.trim()));
  if (b.location.trim()) out.push(esc(b.location.trim()));
  for (const v of [b.linkedin, b.github, b.website]) if (v.trim()) out.push(safeUrl(v) ? link(v) : esc(v.trim()));
  return out;
}

function header(d: ResumeData, key: TemplateKey): string {
  const b = d.basics;
  if (!b.name.trim() && !b.headline.trim() && contacts(d).length === 0) return '';
  const name = b.name.trim() ? `<div class="rs-name">${esc(b.name.trim())}</div>` : '';
  const headline = b.headline.trim() ? `<div class="rs-headline">${esc(b.headline.trim())}</div>` : '';
  const sep = key === 'minimal' ? ' · ' : ' | ';
  const c = contacts(d);
  if (key === 'compact') {
    return `<div class="rs-hd"><div class="rs-hd-l">${name}${headline}</div><div class="rs-hd-r">${c.join('<br>')}</div></div>`;
  }
  const contact = c.length ? `<div class="rs-contact">${c.join(sep)}</div>` : '';
  return `<div class="rs-hd">${name}${headline}${contact}</div>`;
}

function itemParts(type: SectionType, it: ResumeItem, theme: ResumeTheme): { head: string; bullets: string[] } {
  const dates = esc(dateRange(it, theme.dateFormat));
  const bullets = it.bullets.map(b => b.trim()).filter(Boolean).map(b => `<li><span class="rs-bl">\u2022</span><span class="rs-bt">${rich(b)}</span></li>`);
  const url = safeUrl(it.url);
  const title = esc(it.title.trim()) + (url ? ` <span class="rs-d">· ${link(it.url)}</span>` : '');
  const right = [it.location.trim(), it.meta.trim()].filter(Boolean).map(esc).join(' · ');
  if (type === 'achievements' || type === 'languages') {
    const text = [it.title.trim() && `<span class="rs-t">${esc(it.title.trim())}</span>`, it.subtitle.trim() && esc(it.subtitle.trim()), it.text.trim() && rich(it.text.trim())].filter(Boolean);
    return { head: `<div class="rs-line"><div>${text.join(' – ')}</div>${dates ? `<div class="rs-d">${dates}</div>` : ''}</div>`, bullets };
  }
  if (type === 'certifications') {
    const sub = it.subtitle.trim() ? ` – ${esc(it.subtitle.trim())}` : '';
    return { head: `<div class="rs-row"><div><span class="rs-t">${title}</span>${sub}</div>${dates ? `<div class="rs-d">${dates}</div>` : ''}</div>`, bullets };
  }
  const sub = it.subtitle.trim();
  // With no subtitle there is no second line to hold the place / grade, so they join the date on the first line.
  const first = sub ? dates : [dates, right].filter(Boolean).join(' \u00b7 ');
  let head = `<div class="rs-row"><div class="rs-t">${title}</div>${first ? `<div class="rs-d">${first}</div>` : ''}</div>`;
  if (sub) head += `<div class="rs-row"><div class="rs-s">${esc(sub)}</div>${right ? `<div class="rs-d">${right}</div>` : ''}</div>`;
  if (it.text.trim()) head += `<p class="rs-p">${rich(it.text.trim())}</p>`;
  return { head, bullets };
}

function skillRows(items: ResumeItem[]): string {
  return items.map(it => {
    const label = it.title.trim();
    const text = it.text.split(/[,\n]/).map(s => s.trim()).filter(Boolean).join(', ');
    return `<div class="rs-sk">${label ? `<span class="rs-skl">${esc(label)}:</span> ` : ''}${rich(text)}</div>`;
  }).join('');
}

/** The blocks of one section. The heading travels with the first block, so a heading is never left alone at the bottom of a page. */
function sectionBlocks(sec: ResumeSection, theme: ResumeTheme, wrap: (inner: string, cls?: string) => string): string[] {
  const items = sec.items.filter(filled);
  if (!items.length || !sec.visible) return [];
  const heading = `<div class="rs-h">${esc(sec.title.trim() || sec.type)}</div>`;
  if (sec.type === 'summary') return [wrap(heading + items.map(i => `<p class="rs-p">${rich(i.text.trim() || i.title.trim())}</p>`).join(''))];
  if (sec.type === 'skills') return [wrap(heading + skillRows(items))];
  const out: string[] = [];
  items.forEach((it, i) => {
    const { head, bullets } = itemParts(sec.type, it, theme);
    const lead = i === 0 ? heading : '';
    if (bullets.length <= 6) {
      out.push(wrap(lead + head + (bullets.length ? `<ul class="rs-ul">${bullets.join('')}</ul>` : '')));
    } else {
      // A long entry may break across pages after its third bullet.
      out.push(wrap(lead + head + `<ul class="rs-ul">${bullets.slice(0, 3).join('')}</ul>`, ' rs-split'));
      out.push(wrap(`<ul class="rs-ul">${bullets.slice(3).join('')}</ul>`, ' rs-cont'));
    }
  });
  return out;
}

export function buildParts(data: ResumeData, theme: ResumeTheme, key: TemplateKey): Parts {
  const def = templateDef(key);
  const blk = (inner: string, cls = ''): string => `<div class="rs-blk${cls}">${inner}</div>`;
  const sblk = (inner: string): string => `<div class="rs-sblk">${inner}</div>`;
  const hd = header(data, def.key);
  const blocks: string[] = [];
  let head = '';
  if (def.key === 'professional') head = hd ? `<div class="rs-head">${hd.replace('class="rs-hd"', 'class="rs-hd-in"')}</div>` : '';
  else if (hd) blocks.push(blk(hd));
  let side = '';
  for (const sec of data.sections) {
    if (def.layout !== 'single' && def.sideTypes.includes(sec.type)) side += sectionBlocks(sec, theme, sblk).join('');
    else blocks.push(...sectionBlocks(sec, theme, blk));
  }
  return { def, css: BASE_CSS + def.css, head, side, blocks };
}

export function pageStyle(theme: ResumeTheme): string {
  const size = Math.min(THEME_LIMITS.fontSize[1], Math.max(THEME_LIMITS.fontSize[0], theme.fontSize));
  const lh = Math.min(THEME_LIMITS.lineHeight[1], Math.max(THEME_LIMITS.lineHeight[0], theme.lineHeight));
  const mg = Math.min(THEME_LIMITS.margin[1], Math.max(THEME_LIMITS.margin[0], theme.margin));
  const accent = /^#[0-9a-f]{6}$/i.test(theme.accent) ? theme.accent : '#1f2937';
  return `--ac:${accent};--ff:${FONT_STACKS[theme.font] ?? FONT_STACKS.inter};--fs:${size}pt;--lh:${lh};--mg:${mg}mm`;
}

export function pageHtml(parts: Parts, theme: ResumeTheme, blocks: string[], first: boolean): string {
  const hasSide = parts.def.layout !== 'single';
  return `<div class="rs-page rs-t-${parts.def.key}" style="${pageStyle(theme)}">${first ? parts.head : ''}<div class="rs-cols"><div class="rs-main">${blocks.join('')}</div>`
    + `${hasSide ? `<div class="rs-side">${first ? parts.side : ''}</div>` : ''}</div></div>`;
}


