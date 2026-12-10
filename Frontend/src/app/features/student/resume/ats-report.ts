import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { AtsCheck, AtsReport } from './resume.models';

/** The ATS result: the score, what was checked and how to fix it, and the keywords of the job description. */
@Component({
  selector: 'pm-ats-report',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../student-pages.scss',
  styles: `
    .ring { --p: 0; width: 92px; height: 92px; border-radius: 50%; display: grid; place-items: center; flex: none;
      background: conic-gradient(var(--c) calc(var(--p) * 1%), var(--pm-divider, #e5e7eb) 0); }
    .ring > div { width: 72px; height: 72px; border-radius: 50%; background: var(--pm-card-bg, #fff); display: grid; place-items: center; text-align: center; line-height: 1.1; }
    .ring b { font-size: 1.5rem; } .ring small { font-size: .65rem; color: var(--pm-muted, #64748b); }
    .grp { font-size: .72rem; text-transform: uppercase; letter-spacing: .08em; color: var(--pm-muted, #64748b); font-weight: 700; margin: 1rem 0 .35rem; }
    .chk { display: flex; gap: .55rem; padding: .35rem 0; border-bottom: 1px solid var(--pm-divider, #e5e7eb); font-size: .85rem; }
    .chk:last-child { border-bottom: 0; }
    .ic { flex: none; width: 1.3rem; text-align: center; }
    .ok { color: #16a34a; } .mid { color: #d97706; } .bad { color: #dc2626; }
    .tip { color: var(--pm-muted, #64748b); font-size: .8rem; margin: .15rem 0 0; }
    .kw { display: inline-block; padding: .12rem .55rem; border-radius: 999px; font-size: .75rem; margin: 0 .25rem .3rem 0; }
    .kw-y { background: #dcfce7; color: #166534; } .kw-n { background: #fee2e2; color: #991b1b; }
  `,
  template: `
    @if (report(); as r) {
      <div class="d-flex align-items-center gap-3 mb-2">
        <div class="ring" [style.--p]="r.score" [style.--c]="color()"><div><div><b>{{ r.score }}</b><br><small>/ 100</small></div></div></div>
        <div>
          <div class="fw-bold fs-5">{{ r.band }}</div>
          <div class="small st-muted">{{ r.words }} words{{ r.pages ? ' · ' + r.pages + (r.pages === 1 ? ' page' : ' pages') : '' }}.
            {{ r.fromPdf ? 'Checked on the real PDF, the way an ATS reads it.' : 'Checked on your resume text. Download the PDF to also test how it is read.' }}</div>
        </div>
      </div>

      @if (r.keywords.applicable) {
        <div class="grp">Job description keywords · {{ r.keywords.matched }} of {{ r.keywords.total }}</div>
        @for (k of r.keywords.found; track k) { <span class="kw kw-y"><i class="bi bi-check2"></i> {{ k }}</span> }
        @for (k of r.keywords.missing; track k) { <span class="kw kw-n"><i class="bi bi-x"></i> {{ k }}</span> }
        @if (r.keywords.missing.length) { <p class="tip">Add the red keywords only if you really have that skill: in Skills and in your project bullets.</p> }
      } @else { <p class="small st-muted mb-0">Paste a job description to also get the keyword match.</p> }

      @for (g of groups(); track g.name) {
        <div class="grp">{{ g.name }}</div>
        @for (c of g.checks; track c.key) {
          <div class="chk">
            <i class="bi ic" [class]="icon(c)" aria-hidden="true"></i>
            <div class="flex-grow-1">
              <div><strong>{{ c.label }}</strong> <span class="st-muted">· {{ c.detail }}</span></div>
              @for (t of c.tips; track t) { <div class="tip">{{ t }}</div> }
            </div>
            <span class="st-muted small">{{ c.earned }}/{{ c.max }}</span>
          </div>
        }
      }
    }`,
})
export class AtsReportView {
  report = input<AtsReport | null>(null);
  color = computed(() => { const s = this.report()?.score ?? 0; return s >= 80 ? '#16a34a' : s >= 60 ? '#65a30d' : s >= 40 ? '#d97706' : '#dc2626'; });
  groups = computed(() => {
    const map = new Map<string, AtsCheck[]>();
    for (const c of this.report()?.checks ?? []) map.set(c.group, [...(map.get(c.group) ?? []), c]);
    return [...map].map(([name, checks]) => ({ name, checks }));
  });
  icon(c: AtsCheck): string {
    return c.status === 'PASS' ? 'bi-check-circle-fill ok' : c.status === 'WARN' ? 'bi-exclamation-circle-fill mid' : 'bi-x-circle-fill bad';
  }
}
