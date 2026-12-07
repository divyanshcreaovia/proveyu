import { AfterViewInit, ChangeDetectionStrategy, Component, DestroyRef, ElementRef, computed, effect, inject, input, output, signal, viewChild } from '@angular/core';
import { BoardCell, BoardDept, BoardPaper } from '../../exam.models';

/** Colours of the map. Status hues are the first three categorical slots (blue, aqua, orange), the set that stays apart for colour-blind readers; risk is
 *  a single red ramp, light to dark. Risk is also drawn as a shape (corner notch = watch, ring + slash = high), so it never depends on colour alone. */
const PALETTE = {
  light: { ink: '#191919', muted: '#666666', empty: '#b8bec8', W: '#257de0', S: '#00b894', I: '#f47230', T: '#f47230', clean: '#d9dde3', watch: '#f4a3a3', high: '#dc3c3d', sel: '#5f4b8b' },
  dark: { ink: '#efefef', muted: '#9c9c9c', empty: '#4a4f57', W: '#338ced', S: '#00a888', I: '#e76624', T: '#e76624', clean: '#3a3f47', watch: '#8a3a3b', high: '#eb6263', sel: '#b9a9e0' },
};

interface Spot { x: number; y: number; s: number; c: BoardCell; }

/**
 * The student map: one small square per student, grouped by department, so a thousand students (or several thousand) fit on one screen.
 * Drawn on a canvas (cheap to redraw every few seconds); hover shows who it is, click opens the student. The table below the map is the accessible view.
 */
@Component({
  selector: 'pm-live-map',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="lm" #wrap>
      <canvas #cv (mousemove)="move($event)" (mouseleave)="hover.set(null)" (click)="click($event)" role="img" [attr.aria-label]="label()"></canvas>
      @if (hover(); as h) {
        <div class="lm-tip" [style.left.px]="h.left" [style.top.px]="h.top">
          <strong>{{ h.c.n }}</strong><span class="lm-dim ms-1">{{ h.c.r }}</span><br />
          {{ statusText(h.c) }} · {{ papers()[h.c.p]?.code }}<br />
          @if (h.c.t || h.c.c) { <span>Left the test {{ h.c.t }} · camera / voice {{ h.c.c }}</span> } @else { <span class="lm-dim">No proctoring events</span> }
        </div>
      }
      @if (!cells().length) { <div class="lm-empty">No students to show.</div> }
    </div>`,
  styles: [`
    .lm { position: relative; width: 100%; }
    canvas { display: block; width: 100%; cursor: pointer; }
    .lm-tip { position: absolute; z-index: 5; pointer-events: none; transform: translate(-50%, calc(-100% - 10px)); white-space: nowrap; font-size: .78rem; line-height: 1.35;
      padding: .45rem .6rem; border-radius: 8px; background: var(--cr-tip-bg); color: var(--cr-tip-ink); box-shadow: 0 8px 24px rgba(0,0,0,.25); }
    .lm-dim { opacity: .7; }
    .lm-empty { padding: 2rem; text-align: center; color: var(--cr-muted); font-size: .9rem; }
  `],
})
export class LiveMap implements AfterViewInit {
  cells = input.required<BoardCell[]>();
  depts = input.required<BoardDept[]>();
  papers = input.required<BoardPaper[]>();
  mode = input<'status' | 'risk'>('status');
  dark = input(false);
  /** Bigger squares in full screen. */
  big = input(false);
  picked = output<BoardCell>();
  deptPicked = output<number>();

  private wrap = viewChild.required<ElementRef<HTMLDivElement>>('wrap');
  private cv = viewChild.required<ElementRef<HTMLCanvasElement>>('cv');
  private destroyRef = inject(DestroyRef);
  private width = signal(800);
  private spots: Spot[] = [];
  private labels: { y: number; h: number; d: number }[] = [];
  hover = signal<{ c: BoardCell; left: number; top: number } | null>(null);

  label = computed(() => `Map of ${this.cells().length} students. ${this.cells().filter(c => c.s === 'W' || c.s === 'I').length} writing, ${this.cells().filter(c => c.k >= 4).length} high risk. The table below lists every student.`);

  constructor() {
    effect(() => { this.cells(); this.depts(); this.mode(); this.dark(); this.big(); this.width(); queueMicrotask(() => this.draw()); });
  }

  ngAfterViewInit(): void {
    const ro = new ResizeObserver(e => this.width.set(Math.floor(e[0].contentRect.width)));
    ro.observe(this.wrap().nativeElement);
    this.destroyRef.onDestroy(() => ro.disconnect());
  }

  statusText(c: BoardCell): string {
    const base = { N: 'Not started', W: 'Writing', I: 'Idle (nothing saved for 5 min)', T: 'Time up, not submitted', S: c.x ? 'Auto-submitted' : 'Submitted' }[c.s];
    return c.k >= 4 ? base + ' · high risk' : c.k > 0 ? base + ' · watch' : base;
  }

  private size(n: number): number {
    const b = this.big() ? 4 : 0;
    return (n <= 150 ? 22 : n <= 500 ? 18 : n <= 1500 ? 15 : n <= 4000 ? 10 : 7) + b;
  }

  private draw(): void {
    const canvas = this.cv().nativeElement;
    const W = Math.max(280, this.width());
    const pal = this.dark() ? PALETTE.dark : PALETTE.light;
    const cells = this.cells();
    const labelW = W < 520 ? 0 : 120, groupGap = 14, labelH = W < 520 ? 18 : 0;
    const groups = new Map<number, BoardCell[]>();
    for (const c of cells) { if (!groups.has(c.d)) groups.set(c.d, []); groups.get(c.d)!.push(c); }
    const order = [...groups.keys()].sort((a, b) => (this.depts()[a]?.code ?? '').localeCompare(this.depts()[b]?.code ?? ''));
    // the biggest squares (up to the preferred size) that keep the whole map within the height budget: in full screen everything fits on one screen
    // full screen: whatever is left below the map's top edge; normal page: about two thirds of the window
    const top = this.cv().nativeElement.getBoundingClientRect().top;
    const budget = this.big() ? Math.max(200, window.innerHeight - Math.max(0, top) - 24) : Math.max(220, window.innerHeight * 0.62);
    const height = (sz: number, gp: number) => { const cols = Math.max(1, Math.floor((W - labelW) / (sz + gp))); let h = 4; for (const d of order) h += labelH + Math.ceil(groups.get(d)!.length / cols) * (sz + gp) + groupGap; return h; };
    let s = this.size(cells.length);
    while (s > 5 && height(s, s >= 10 ? 3 : 2) > budget) s--;
    const gap = s >= 10 ? 3 : 2;
    const cols = Math.max(1, Math.floor((W - labelW) / (s + gap)));
    const H = height(s, gap);
    const dpr = window.devicePixelRatio || 1;
    canvas.width = W * dpr; canvas.height = H * dpr; canvas.style.height = H + 'px';
    const g = canvas.getContext('2d')!;
    g.setTransform(dpr, 0, 0, dpr, 0, 0);
    g.clearRect(0, 0, W, H);
    this.spots = []; this.labels = [];
    let y = 4;
    for (const d of order) {
      const list = groups.get(d)!;
      const dept = this.depts()[d];
      const rows = Math.ceil(list.length / cols);
      // department label: code, then "writing / total"
      g.fillStyle = pal.ink; g.font = '600 13px Inter, system-ui, sans-serif'; g.textBaseline = 'top';
      const writing = list.filter(c => c.s === 'W' || c.s === 'I').length;
      if (labelW) {
        g.fillText(dept?.code ?? '-', 0, y);
        g.fillStyle = pal.muted; g.font = '12px Inter, system-ui, sans-serif';
        g.fillText(`${writing} writing / ${list.length}`, 0, y + 17);
      } else {
        g.fillText(`${dept?.code ?? '-'}  ·  ${writing} writing / ${list.length}`, 0, y);
      }
      this.labels.push({ y, h: labelH + rows * (s + gap), d });
      const top = y + labelH;
      list.forEach((c, i) => {
        const x = labelW + (i % cols) * (s + gap), yy = top + Math.floor(i / cols) * (s + gap);
        this.cell(g, pal, c, x, yy, s);
        this.spots.push({ x, y: yy, s, c });
      });
      y = top + rows * (s + gap) + groupGap;
    }
  }

  private cell(g: CanvasRenderingContext2D, pal: typeof PALETTE.light, c: BoardCell, x: number, y: number, s: number): void {
    const r = Math.min(3, s / 4);
    const path = () => { g.beginPath(); g.roundRect(x, y, s, s, r); };
    if (c.s === 'N') { // not started: an empty outline
      path(); g.strokeStyle = pal.empty; g.lineWidth = 1; g.stroke();
      return;
    }
    if (this.mode() === 'risk') g.fillStyle = c.k >= 4 ? pal.high : c.k > 0 ? pal.watch : pal.clean;
    else g.fillStyle = pal[c.s];
    path(); g.fill();
    if (this.mode() === 'status' && c.k > 0) {
      g.fillStyle = pal.ink; g.strokeStyle = pal.ink;
      if (c.k >= 4) { // high: ring and a slash
        g.lineWidth = s >= 10 ? 2 : 1.5; path(); g.stroke();
        g.beginPath(); g.moveTo(x + s * .25, y + s * .75); g.lineTo(x + s * .75, y + s * .25); g.stroke();
      } else { // watch: a corner notch
        g.beginPath(); g.moveTo(x + s * .5, y); g.lineTo(x + s, y); g.lineTo(x + s, y + s * .5); g.closePath(); g.fill();
      }
    }
    if (c.s === 'T' && s >= 10) { g.fillStyle = pal.ink; g.fillRect(x + s * .3, y + s * .45, s * .4, Math.max(1.5, s * .1)); } // time up: a dash
  }

  private at(e: MouseEvent): Spot | null {
    const r = this.cv().nativeElement.getBoundingClientRect();
    const x = e.clientX - r.left, y = e.clientY - r.top;
    for (const p of this.spots) if (x >= p.x - 1 && x <= p.x + p.s + 1 && y >= p.y - 1 && y <= p.y + p.s + 1) return p;
    return null;
  }

  move(e: MouseEvent): void {
    const p = this.at(e);
    this.hover.set(p ? { c: p.c, left: p.x + p.s / 2, top: p.y } : null);
  }

  click(e: MouseEvent): void {
    const p = this.at(e);
    if (p) { this.picked.emit(p.c); return; }
    const r = this.cv().nativeElement.getBoundingClientRect();
    const y = e.clientY - r.top, x = e.clientX - r.left;
    const l = this.labels.find(z => y >= z.y && y <= z.y + z.h);
    if (l && x < 120) this.deptPicked.emit(l.d);
  }
}
