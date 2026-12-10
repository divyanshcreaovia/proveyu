import { ResumeData, ResumeTheme, TemplateKey } from '../resume.models';
import { ensureFonts } from './fonts';
import { buildParts, pageHtml, Parts } from './templates';

export interface Laid {
  /** One html string per A4 page. */
  pages: string[];
  /** The css every page needs. */
  css: string;
  /** The side column has more content than one page can hold (the rest is cut off). */
  sideOverflow: boolean;
  /** A single entry is taller than a page (it is cut off). */
  tooTall: boolean;
  /** Measured height of every block, and the room on the first and the next pages (px). For diagnosis. */
  heights: number[];
  caps: [number, number];
}

/**
 * Greedy page filling: put blocks on the current page until the next one does not fit, then start a new page.
 * Returns the index of the blocks on each page. A block taller than a whole page gets a page of its own.
 */
export function fill(heights: number[], firstCap: number, nextCap: number): number[][] {
  const pages: number[][] = [[]];
  let used = 0;
  let cap = firstCap;
  heights.forEach((h, i) => {
    const page = pages[pages.length - 1];
    if (page.length > 0 && used + h > cap + 0.5) {
      pages.push([]);
      used = 0;
      cap = nextCap;
    }
    pages[pages.length - 1].push(i);
    used += h;
  });
  return pages;
}

/** The pages as one complete document, the same markup the browser shows, ready for the PDF renderer. */
export function documentHtml(laid: Laid): string {
  return '<!doctype html><html><head><meta charset="utf-8"><title>Resume</title><style>@page{size:A4;margin:0}html,body{margin:0;padding:0;background:#fff}'
    + laid.css + '</style></head><body>' + laid.pages.join('') + '</body></html>';
}

/**
 * Lays the resume out on A4 pages by measuring it in the real browser. `host` is an element that is part of the page (inside the
 * preview's own shadow root, so no site style leaks in) and is hidden from view; it is emptied again afterwards.
 */
export async function layoutResume(host: HTMLElement, data: ResumeData, theme: ResumeTheme, key: TemplateKey): Promise<Laid> {
  await ensureFonts(theme.font);
  const parts: Parts = buildParts(data, theme, key);
  try {
    // 1. how tall is every block, set in the column width of this template
    host.innerHTML = `<style>${parts.css}</style><div class="rs-measure">${pageHtml(parts, theme, parts.blocks, true)}</div>`;
    const main = host.querySelector('.rs-measure .rs-main') as HTMLElement;
    const heights = Array.from(main.children).map(c => (c as HTMLElement).getBoundingClientRect().height);

    // 2. how much room is there for blocks on the first page (header, side column) and on the next ones
    host.innerHTML = `<style>${parts.css}</style>${pageHtml(parts, theme, [], true)}${pageHtml(parts, theme, [], false)}`;
    const mains = host.querySelectorAll('.rs-main');
    const firstCap = (mains[0] as HTMLElement).getBoundingClientRect().height;
    const nextCap = (mains[1] as HTMLElement).getBoundingClientRect().height;
    const side = host.querySelector('.rs-side') as HTMLElement | null;
    const sideOverflow = !!side && side.scrollHeight > side.clientHeight + 1;
    const tooTall = heights.some(h => h > Math.max(firstCap, nextCap) + 1);

    const groups = fill(heights, firstCap, nextCap);
    const pages = groups.map((idx, n) => pageHtml(parts, theme, idx.map(i => parts.blocks[i]), n === 0));
    return { pages, css: parts.css, sideOverflow, tooTall, heights, caps: [firstCap, nextCap] };
  } finally {
    host.innerHTML = '';
  }
}
