import { ChangeDetectionStrategy, Component, computed, input, output, signal } from '@angular/core';
import { BoardDept } from '../../exam.models';

/** Shared look: colours come from the board's CSS tokens (--cr-*), so light / dark switch in one place. */
const CHART_CSS = `
  :host { display: block; }
  .lg { display: flex; flex-wrap: wrap; gap: .25rem .9rem; font-size: .78rem; color: var(--cr-muted); margin-bottom: .4rem; }
  .lg i { display: inline-block; width: .7rem; height: .7rem; border-radius: 3px; margin-right: .3rem; vertical-align: -1px; }
  .lg b { color: var(--cr-ink); font-weight: 600; margin-left: .2rem; }
  .tip { font-size: .78rem; color: var(--cr-ink); min-height: 1.2em; margin-top: .25rem; }
  svg { display: block; width: 100%; overflow: visible; }
  text { fill: var(--cr-muted); font-size: 11px; font-family: Inter, system-ui, sans-serif; }
  .hit { fill: transparent; cursor: pointer; }
`;

export interface Segment { key: string; label: string; value: number; color: string; }

/** One bar for the whole exam: not started / writing / idle / submitted, with a legend that carries the numbers (identity is never colour alone). */
@Component({
  selector: 'pm-live-status-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="lg">@for (s of segments(); track s.key) { <span><i [style.background]="s.color"></i>{{ s.label }}<b>{{ s.value }}</b></span> }</div>
    <div class="bar" role="img" [attr.aria-label]="aria()">
      @for (s of shown(); track s.key) { <span [style.flex-grow]="s.value" [style.background]="s.color" [title]="s.label + ': ' + s.value"></span> }
    </div>`,
  styles: [CHART_CSS + `.bar { display: flex; gap: 2px; height: 14px; border-radius: 4px; overflow: hidden; background: var(--cr-track); } .bar span { min-width: 3px; }`],
})
export class LiveStatusBar {
  segments = input.required<Segment[]>();
  shown = computed(() => this.segments().filter(s => s.value > 0));
  aria = computed(() => this.segments().map(s => `${s.label} ${s.value}`).join(', '));
}

/** Proctoring events per minute over the last hour, two series stacked (left the test, camera / voice). A spike = many students at once. */
@Component({
  selector: 'pm-live-minutes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="lg"><span><i style="background: var(--cr-ev1)"></i>Left the test<b>{{ sum(left()) }}</b></span><span><i style="background: var(--cr-ev2)"></i>Camera / voice<b>{{ sum(camera()) }}</b></span></div>
    <svg [attr.viewBox]="'0 0 ' + W + ' ' + (H + 18)" role="img" [attr.aria-label]="'Events per minute, last hour: ' + sum(left()) + ' left the test, ' + sum(camera()) + ' camera or voice'">
      <line [attr.x1]="0" [attr.x2]="W" [attr.y1]="H" [attr.y2]="H" stroke="var(--cr-grid)" />
      <text [attr.x]="0" [attr.y]="H + 14">60 min ago</text><text [attr.x]="W" [attr.y]="H + 14" text-anchor="end">now</text>
      <text [attr.x]="0" y="9">{{ max() }}/min</text>
      @for (b of bars(); track $index) {
        @if (b.h1) { <rect [attr.x]="b.x" [attr.y]="H - b.h1" [attr.width]="bw" [attr.height]="b.h1" rx="1.5" fill="var(--cr-ev1)" /> }
        @if (b.h2) { <rect [attr.x]="b.x" [attr.y]="H - b.h1 - b.h2 - (b.h1 ? 1 : 0)" [attr.width]="bw" [attr.height]="b.h2" rx="1.5" fill="var(--cr-ev2)" /> }
        <rect class="hit" [attr.x]="b.x - 1" y="0" [attr.width]="bw + 2" [attr.height]="H" (mouseenter)="hover.set($index)" (mouseleave)="hover.set(null)" />
      }
    </svg>
    <div class="tip">@if (hover() !== null) { {{ 59 - hover()! }} min ago: {{ left()[hover()!] }} left the test, {{ camera()[hover()!] }} camera / voice } @else { &nbsp; }</div>`,
  styles: [CHART_CSS],
})
export class LiveMinutes {
  left = input.required<number[]>();
  camera = input.required<number[]>();
  readonly W = 600; readonly H = 90; readonly bw = 8;
  hover = signal<number | null>(null);
  max = computed(() => Math.max(1, ...this.left().map((v, i) => v + (this.camera()[i] ?? 0))));
  bars = computed(() => {
    const m = this.max(), step = this.W / this.left().length;
    return this.left().map((v, i) => ({ x: i * step + (step - this.bw) / 2, h1: v ? Math.max(2, v / m * (this.H - 12)) : 0, h2: this.camera()[i] ? Math.max(2, this.camera()[i] / m * (this.H - 12)) : 0 }));
  });
  sum = (a: number[]) => a.reduce((x, y) => x + y, 0);
}

/** One horizontal stacked bar per department (same colours as the status bar); click a department to focus the board on it. */
@Component({
  selector: 'pm-live-depts',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @for (d of depts(); track d.id; let i = $index) {
      <button type="button" class="row" [class.on]="selected() === i" (click)="picked.emit(i)" [attr.aria-label]="d.name + ': ' + d.writing + ' writing, ' + d.submitted + ' submitted, ' + d.notStarted + ' not started, ' + d.flagged + ' flagged'">
        <span class="code">{{ d.code }}</span>
        <span class="bar">
          @if (d.submitted) { <span [style.flex-grow]="d.submitted" style="background: var(--cr-s)"></span> }
          @if (d.writing) { <span [style.flex-grow]="d.writing" style="background: var(--cr-w)"></span> }
          @if (d.idle) { <span [style.flex-grow]="d.idle" style="background: var(--cr-i)"></span> }
          @if (d.notStarted) { <span [style.flex-grow]="d.notStarted" style="background: var(--cr-track)"></span> }
        </span>
        <span class="num">{{ d.submitted }}/{{ d.total }}@if (d.flagged) { <span class="flag"> · {{ d.flagged }} ⚑</span> }</span>
      </button>
    } @empty { <div class="tip">No department yet.</div> }`,
  styles: [CHART_CSS + `
    .row { all: unset; box-sizing: border-box; display: grid; grid-template-columns: minmax(4.2rem, 6.5rem) 1fr auto; gap: .6rem; align-items: center; width: 100%; padding: .3rem .4rem; border-radius: 8px; cursor: pointer; }
    .row:hover, .row.on { background: var(--cr-hover); } .row:focus-visible { outline: 2px solid var(--cr-focus); }
    .code { font-weight: 600; font-size: .82rem; color: var(--cr-ink); white-space: nowrap; }
    .bar { display: flex; gap: 2px; height: 10px; border-radius: 4px; overflow: hidden; background: var(--cr-track); } .bar span { min-width: 2px; }
    .num { font-size: .78rem; color: var(--cr-muted); font-variant-numeric: tabular-nums; } .flag { color: var(--cr-ink); font-weight: 600; }`],
})
export class LiveDepts {
  depts = input.required<BoardDept[]>();
  selected = input<number | null>(null);
  picked = output<number>();
}

/** How many writing students have how much time left: tells the office when the hall will empty. */
@Component({
  selector: 'pm-live-time-left',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg [attr.viewBox]="'0 0 ' + W + ' ' + (H + 18)" role="img" [attr.aria-label]="aria()">
      <line x1="0" [attr.x2]="W" [attr.y1]="H" [attr.y2]="H" stroke="var(--cr-grid)" />
      @for (b of bars(); track b.label) {
        <rect [attr.x]="b.x" [attr.y]="H - b.h" [attr.width]="b.w" [attr.height]="b.h" rx="3" fill="var(--cr-w)" />
        @if (b.v) { <text [attr.x]="b.x + b.w / 2" [attr.y]="H - b.h - 4" text-anchor="middle" style="fill: var(--cr-ink); font-weight: 600">{{ b.v }}</text> }
        <text [attr.x]="b.x + b.w / 2" [attr.y]="H + 14" text-anchor="middle">{{ b.label }}</text>
      }
    </svg>`,
  styles: [CHART_CSS],
})
export class LiveTimeLeft {
  buckets = input.required<number[]>();
  readonly W = 320; readonly H = 80;
  readonly labels = ['<5 min', '5–10', '10–20', '20–30', '30–60', '60+'];
  bars = computed(() => {
    const v = this.buckets(), m = Math.max(1, ...v), step = this.W / v.length, w = step - 10;
    return v.map((n, i) => ({ v: n, label: this.labels[i], x: i * step + 5, w, h: n ? Math.max(3, n / m * (this.H - 16)) : 0 }));
  });
  aria = computed(() => 'Time left of writing students: ' + this.buckets().map((n, i) => `${this.labels[i]} ${n}`).join(', '));
}
