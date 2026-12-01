import { ChangeDetectionStrategy, Component, ElementRef, computed, effect, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { ToastService } from '../../../core/services/toast.service';
import {
  BundleState, FEATURES, INITIAL_STATE, MARKET, MAX_STUDENTS, MIN_STUDENTS, PLANS, PlanKey, STUDENT_CHIPS, billed, calc, examFeatures, inr,
  interviewsPerYear, market, num, quoteText,
} from './bundle/pricing';

/** Price a college's ProveYu bundle and compare it with buying the four parts from other vendors (?view=market). */
@Component({
  selector: 'pm-admin-bundle-calculator',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (view() !== 'market') {
      <div class="d-flex align-items-start justify-content-between flex-wrap gap-2 mb-3">
        <div>
          <h2 class="h5 fw-bold mb-1">Build a college’s ProveYu bundle</h2>
          <p class="small text-body-secondary mb-0">Choose students, plan and exam needs. The price and the feature list update as you go.</p>
        </div>
        <button type="button" class="btn btn-sm btn-outline-primary" (click)="show('market')"><i class="bi bi-bar-chart me-1"></i>Compare: ProveYu vs all others</button>
      </div>

      <div class="bc-grid">
        <div class="bc-col">
          <section class="bg-body border rounded-3 p-3">
            <h3 class="h6 fw-bold">How many students?</h3>
            <div class="d-flex align-items-center gap-2 mb-2">
              <input class="form-control bc-num" type="number" [min]="MIN" [max]="MAX" inputmode="numeric" aria-label="Number of students"
                     [value]="s().n || ''" (input)="set({ n: +$any($event.target).value || 0 })" (change)="clampStudents($event)" />
              <span class="small text-body-secondary">active students</span>
            </div>
            <input class="form-range" type="range" min="100" max="5000" step="50" aria-label="Students slider" [value]="slider()"
                   (input)="set({ n: +$any($event.target).value })" />
            <div class="d-flex flex-wrap gap-2 mt-2">
              @for (c of chips; track c) {
                <button type="button" class="btn btn-sm rounded-pill" [class.btn-primary]="s().n === c" [class.btn-outline-secondary]="s().n !== c"
                        [attr.aria-pressed]="s().n === c" (click)="set({ n: c })">{{ num(c) }}</button>
              }
            </div>
            <p class="small text-body-secondary mt-2 mb-0">Billing starts at 100 students. Only active student accounts are counted.</p>
          </section>

          <section class="bg-body border rounded-3 p-3">
            <h3 class="h6 fw-bold">Pick a plan</h3>
            <div class="bc-plans" role="radiogroup" aria-label="Plan">
              @for (k of planKeys; track k) {
                <label class="bc-plan" [class.bc-on]="s().plan === k">
                  <input type="radio" name="bc-plan" [value]="k" [checked]="s().plan === k" (change)="set({ plan: k })" />
                  <b>{{ plans[k].name }}</b>
                  <span class="small text-body-secondary d-block">{{ plans[k].blurb }}</span>
                  <em>{{ inr(plans[k].fee) }} + {{ inr(plans[k].r1) }} per student</em>
                </label>
              }
            </div>
          </section>

          <section class="bg-body border rounded-3 p-3">
            <h3 class="h6 fw-bold">Online exams</h3>
            <div class="form-check form-switch">
              <input class="form-check-input" type="checkbox" role="switch" id="bc-ex" [checked]="s().ex" (change)="set({ ex: $any($event.target).checked })" />
              <label class="form-check-label fw-semibold" for="bc-ex">Add Semester / Full Online Exam plan</label>
            </div>
            <p class="small text-body-secondary mt-2 mb-0">For colleges where all students take semester or monthly exams online. Without it, 20 company-style mock tests (MCQ + coding, easy to hard, TCS to Amazon level) and online exams (10 a year on Pro, 15 on Campus Max) are still included. The plan adds whole-college semester exams, billed per student per paper.</p>
            @if (s().ex) {
              <div class="d-flex flex-wrap gap-4 align-items-end mt-3">
                <div>
                  <div class="small text-body-secondary mb-1">Semesters</div>
                  <div class="d-flex gap-2" role="group" aria-label="Semesters">
                    @for (x of [1, 2]; track x) {
                      <button type="button" class="btn btn-sm rounded-pill px-3" [class.btn-primary]="s().sems === x" [class.btn-outline-secondary]="s().sems !== x"
                              [attr.aria-pressed]="s().sems === x" (click)="set({ sems: x })">{{ x }}</button>
                    }
                  </div>
                </div>
                <label class="small text-body-secondary">Papers per semester
                  <input class="form-control form-control-sm bc-papers mt-1" type="number" min="1" max="30" [value]="s().pp || ''"
                         (input)="set({ pp: papers($event) })" /></label>
              </div>
              <p class="small text-body-secondary mt-2 mb-0">{{ inr(quote().p.pp) }} per student per paper on {{ quote().p.name }} (minimum ₹39). Pick any number of papers per semester. Minimum exam plan charge ₹25,000.</p>
            }
          </section>

          <section class="bg-body border rounded-3 p-3">
            <h3 class="h6 fw-bold">What’s included</h3>
            <div class="bc-feats">
              @for (f of features(); track f.name) {
                <div class="bc-f" [class.bc-off]="!f.on">
                  <span class="bc-ic" aria-hidden="true">{{ f.on ? '✓' : '–' }}</span>
                  <div>
                    <b>{{ f.name }}</b>
                    @if (f.tag) { <span class="bc-tag">{{ f.tag }}</span> }
                    @if (!f.on) { <span class="bc-tag">Campus Max</span><span class="visually-hidden">not in this plan</span> }
                    <small>{{ f.text }}</small>
                  </div>
                </div>
              }
            </div>
            @if (s().ex) {
              <p class="small fw-bold text-body-secondary mt-3 mb-2">With the exam plan</p>
              <div class="bc-feats">
                @for (x of examList; track x[0]) { <div class="bc-f"><span class="bc-ic" aria-hidden="true">✓</span><div><b>{{ x[0] }}</b><small>{{ x[1] }}</small></div></div> }
              </div>
            }
          </section>
        </div>

        <aside class="bc-side" id="bc-summary">
          <section class="bg-body border rounded-3 overflow-hidden">
            <div class="bc-total" aria-live="polite">
              <small>{{ quote().p.name }} for {{ num(quote().n) }} students, 1 year{{ s().ex ? ' + exams' : '' }}</small>
              <strong>{{ inr(quote().tot) }}</strong>
              <span>{{ inr(quote().tot / quote().n) }} per student{{ s().gst ? ' incl. GST' : ' + GST' }}</span>
            </div>
            <ul class="bc-rows">
              @for (r of quote().rows; track $index) { <li><span>{{ r[0] }}</span><span>{{ inr(r[1]) }}</span></li> }
              <li class="bc-line"><span>Subtotal</span><span>{{ inr(quote().sub) }}</span></li>
              @if (s().gst) {
                <li><span>GST 18%</span><span>{{ inr(quote().gst) }}</span></li>
                <li class="bc-line"><span>Total</span><span>{{ inr(quote().tot) }}</span></li>
              }
              <li class="bc-line"><span>Cost per student, 1 year</span><span>{{ inr(quote().tot / quote().n) }}</span></li>
              <li><span>Per student per month</span><span>{{ inr(quote().tot / quote().n / 12) }}</span></li>
              <li><span>AI interviews included</span><span>{{ num(perYear() * quote().n) }} ({{ perYear() }} per student)</span></li>
              <li><span class="bc-formula">{{ num(quote().n) }} students × {{ inr(quote().tot / quote().n) }} = {{ inr(quote().tot) }}{{ s().gst ? ' incl. GST' : ' + GST' }}</span></li>
            </ul>
            <div class="bc-save">
              <span>All four parts bought separately</span><b>{{ inr(compare().total) }}</b>
              <span>{{ inr(compare().perStudent) }} per student, market average</span>
              @if (saving() >= 0) { <span>You save <b>{{ inr(saving()) }}</b> ({{ percent(saving()) }}%)</span> }
              @else { <span><b>{{ inr(-saving()) }}</b> more than the market average</span> }
            </div>
            <div class="px-3 pb-3 d-grid gap-2">
              <button type="button" class="btn btn-sm btn-outline-primary" (click)="show('market')">Compare: ProveYu vs all others</button>
              <div class="form-check"><input class="form-check-input" type="checkbox" id="bc-gst" [checked]="s().gst" (change)="set({ gst: $any($event.target).checked })" />
                <label class="form-check-label small text-body-secondary" for="bc-gst">Show price with 18% GST</label></div>
              <button type="button" class="btn btn-primary" (click)="copy()"><i class="bi bi-clipboard me-1"></i>{{ copied() ? 'Copied' : 'Copy quote' }}</button>
            </div>
          </section>
        </aside>
      </div>

      <div class="bc-bar"><span>{{ inr(quote().tot) }}</span><button type="button" (click)="toSummary()">See breakdown</button></div>
    } @else {
      <div class="mb-3">
        <button type="button" class="btn btn-sm btn-outline-primary mb-2" (click)="show(null)"><i class="bi bi-arrow-left me-1"></i>Back to calculator</button>
        <h2 class="h5 fw-bold mb-1">What colleges pay elsewhere</h2>
        <p class="small text-body-secondary mb-0">Listed prices from vendor pages, listings and one college’s own records, before GST. Dollar prices use ₹95 per $. Greyed rows are shown for reference and are not in the averages.</p>
      </div>
      <div class="bc-total bc-hero mb-3">
        <small>Buying all four parts separately, {{ num(students()) }} students, 1 year</small>
        <strong>{{ inr(compare().total) }}</strong>
        <span>{{ inr(compare().perStudent) }} per student a year, market average, before GST</span>
      </div>
      @for (c of categories; track c.name; let i = $index) {
        <section class="bg-body border rounded-3 p-3 mb-3">
          <h3 class="h6 fw-bold">{{ c.name }}</h3>
          <div class="table-responsive">
            <table class="table table-sm align-middle small mb-0">
              <thead><tr><th>Vendor</th><th>Listed price</th><th class="text-end">Per student a year</th><th class="text-end">For {{ num(students()) }} students</th><th>Source</th></tr></thead>
              <tbody>
                @for (r of c.vendors; track r.name) {
                  <tr [class.bc-ref]="!r.used">
                    <td>{{ r.name }}</td><td>{{ r.price }}</td>
                    <td class="text-end text-nowrap">{{ r.used && !c.flat ? inr(r.value!) : '–' }}</td>
                    <td class="text-end text-nowrap">{{ r.used ? inr(c.flat ? r.value! : r.value! * students()) : r.ref }}</td>
                    <td class="text-body-secondary">{{ r.source }}</td>
                  </tr>
                }
                <tr class="bc-sum">
                  <td colspan="2">{{ c.flat ? 'Used in the total (flat fee)' : 'Average of the ' + compare().parts[i].used + ' prices used' }}</td>
                  <td class="text-end">{{ c.flat ? '–' : inr(compare().parts[i].average) }}</td>
                  <td class="text-end">{{ inr(compare().parts[i].total) }}</td><td></td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
      }
      <section class="bg-body border rounded-3 p-3">
        <h3 class="h6 fw-bold">We vs all the others, {{ num(students()) }} students</h3>
        <div class="table-responsive">
          <table class="table table-sm align-middle small mb-0">
            <thead><tr><th></th><th class="text-end">All four, bought separately</th><th class="text-end">ProveYu Pro</th><th class="text-end">ProveYu Campus Max</th></tr></thead>
            <tbody>
              @for (r of versusRows(); track r[0]) { <tr><td>{{ r[0] }}</td><td class="text-end text-nowrap">{{ r[1] }}</td><td class="text-end">{{ r[2] }}</td><td class="text-end">{{ r[3] }}</td></tr> }
              <tr class="bc-sum"><td>Total for {{ num(students()) }} students</td><td class="text-end">{{ inr(compare().total) }}</td><td class="text-end">{{ inr(pro().sub) }}</td><td class="text-end">{{ inr(max().sub) }}</td></tr>
              <tr class="bc-sum"><td>Per student a year</td><td class="text-end">{{ inr(compare().perStudent) }}</td><td class="text-end">{{ inr(pro().sub / students()) }}</td><td class="text-end">{{ inr(max().sub / students()) }}</td></tr>
              <tr class="bc-win"><td>You save</td><td></td><td class="text-end">{{ savingText(pro().sub) }}</td><td class="text-end">{{ savingText(max().sub) }}</td></tr>
            </tbody>
          </table>
        </div>
        <p class="small text-body-secondary mt-2 mb-0">Market figures are the averages from the tables above. Coding practice uses PrepInsta’s published ceiling because most coding vendors do not publish a per-student price. The AI interview vendors also teach spoken English, while ProveYu’s AI interview is mock interviews only. ProveYu prices are before GST{{ s().ex ? ', with the exam plan added' : '' }}.</p>
      </section>
    }`,
  styles: [`
    :host { display: block; font-variant-numeric: tabular-nums; }
    .bc-grid { display: grid; grid-template-columns: minmax(0, 1fr) 360px; gap: 1rem; align-items: start; }
    .bc-col { display: grid; gap: 1rem; min-width: 0; }
    .bc-side { position: sticky; top: .5rem; min-width: 0; }
    .bc-num { width: 140px; font-size: 1.4rem; font-weight: 700; }
    .bc-papers { width: 90px; }
    .bc-plans { display: grid; grid-template-columns: 1fr 1fr; gap: .75rem; }
    .bc-plan { display: block; position: relative; border: 1.5px solid var(--bs-border-color); border-radius: 14px; padding: .9rem; cursor: pointer; margin: 0; }
    .bc-plan input { position: absolute; opacity: 0; }
    .bc-plan:focus-within { outline: 2px solid #0057ff; outline-offset: 2px; }
    .bc-plan b { display: block; font-size: 1.05rem; }
    .bc-plan em { display: block; font-style: normal; font-weight: 700; margin-top: .5rem; }
    .bc-plan.bc-on { border-color: #0057ff; background: rgba(0, 87, 255, .08); box-shadow: inset 0 0 0 1px #0057ff; }
    .bc-feats { display: grid; grid-template-columns: 1fr 1fr; gap: .7rem 1.1rem; }
    /* positioned: the screen-reader-only "not in this plan" text stays inside it, otherwise it stretched the whole window */
    .bc-f { position: relative; display: flex; gap: .6rem; align-items: flex-start; font-size: .9rem; }
    .bc-f small { display: block; font-size: .78rem; line-height: 1.35; color: var(--bs-secondary-color); }
    .bc-ic { flex: none; width: 22px; height: 22px; margin-top: 1px; border-radius: 50%; display: grid; place-items: center; font-size: .8rem; font-weight: 700; background: #0057ff; color: #fff; }
    .bc-off { opacity: .55; } .bc-off .bc-ic { background: var(--bs-secondary-bg); color: var(--bs-secondary-color); }
    .bc-tag { display: inline-block; margin-left: .35rem; padding: 0 .45rem; border-radius: 999px; font-size: .7rem; font-weight: 700; white-space: nowrap; background: rgba(0, 87, 255, .1); color: var(--pm-link, #0057ff); }
    .bc-total { padding: 1.1rem 1.2rem; color: #fff; background: linear-gradient(120deg, #0a3fbf, #0057ff); }
    .bc-total small { display: block; font-weight: 600; opacity: .9; font-size: .82rem; }
    .bc-total strong { display: block; font-size: clamp(2rem, 4vw, 2.6rem); font-weight: 800; letter-spacing: -.03em; line-height: 1.1; color: #fff; }
    .bc-total span { font-size: .85rem; }
    .bc-hero { border-radius: 20px; }
    .bc-rows { list-style: none; margin: 0; padding: .9rem 1.1rem; display: grid; gap: .45rem; font-size: .86rem; }
    .bc-rows li { display: flex; justify-content: space-between; gap: .75rem; }
    .bc-rows li span:first-child { color: var(--bs-secondary-color); }
    .bc-rows li span:last-child { text-align: right; }
    .bc-rows li.bc-line { border-top: 1px solid var(--bs-border-color); padding-top: .45rem; font-weight: 700; }
    .bc-rows .bc-formula { font-size: .78rem; text-align: left !important; }
    .bc-save { display: grid; gap: .15rem; padding: 0 1.1rem .75rem; font-size: .84rem; color: var(--bs-secondary-color); }
    .bc-save b { color: var(--bs-body-color); }
    .bc-ref td { color: var(--bs-secondary-color); }
    tr.bc-sum td { font-weight: 700; background: rgba(0, 87, 255, .07); }
    tr.bc-win td { font-weight: 800; background: rgba(22, 163, 74, .14); }
    .bc-bar { display: none; }
    @media (max-width: 1199.98px) {
      .bc-grid { grid-template-columns: minmax(0, 1fr); }
      .bc-side { position: static; }
      .bc-bar { display: flex; position: sticky; bottom: 0; z-index: 5; justify-content: space-between; align-items: center; margin-top: .75rem; padding: .6rem 1rem;
        border-radius: 14px; background: linear-gradient(120deg, #0a3fbf, #0057ff); color: #fff; font-weight: 800; font-size: 1.15rem; }
      .bc-bar button { all: unset; cursor: pointer; font-size: .85rem; font-weight: 700; text-decoration: underline; }
      .bc-bar button:focus-visible { outline: 2px solid #fff; outline-offset: 2px; }
    }
    @media (max-width: 767.98px) { .bc-feats, .bc-plans { grid-template-columns: 1fr; } }
    /* a screen too short for the whole summary: it scrolls with the page (no second scrollbar) and the total stays in a bottom bar */
    @media (min-width: 1200px) and (max-height: 899.98px) {
      .bc-side { position: static; }
      /* only under the left column, so it never covers the summary and its buttons */
      .bc-bar { display: flex; position: sticky; bottom: 0; z-index: 5; justify-content: space-between; align-items: center; margin: .75rem calc(360px + 1rem) 0 0; padding: .6rem 1rem;
        border-radius: 14px; background: linear-gradient(120deg, #0a3fbf, #0057ff); color: #fff; font-weight: 800; font-size: 1.15rem; }
      .bc-bar button { all: unset; cursor: pointer; font-size: .85rem; font-weight: 700; text-decoration: underline; }
      .bc-bar button:focus-visible { outline: 2px solid #fff; outline-offset: 2px; }
    }
  `],
})
export class AdminBundleCalculatorPage {
  private router = inject(Router);
  private toast = inject(ToastService);
  private host = inject<ElementRef<HTMLElement>>(ElementRef);
  /** ?view=market shows the comparison, so the browser's Back button returns to the calculator. */
  view = input<string>();

  readonly MIN = MIN_STUDENTS;
  readonly MAX = MAX_STUDENTS;
  readonly chips = STUDENT_CHIPS;
  readonly plans = PLANS;
  readonly planKeys = Object.keys(PLANS) as PlanKey[];
  readonly categories = MARKET;
  readonly examList = examFeatures();
  readonly inr = inr;
  readonly num = num;

  s = signal<BundleState>({ ...INITIAL_STATE });
  copied = signal(false);

  quote = computed(() => calc(this.s()));
  pro = computed(() => calc(this.s(), 'pro'));
  max = computed(() => calc(this.s(), 'max'));
  students = computed(() => billed(this.s().n));
  compare = computed(() => market(this.s().n));
  saving = computed(() => this.compare().total - this.quote().sub);
  perYear = computed(() => interviewsPerYear(this.quote().p));
  slider = computed(() => Math.min(Math.max(this.s().n, 100), 5000));
  features = computed(() => {
    const q = this.quote(), plan = this.s().plan;
    return FEATURES.map(f => {
      const value = f[plan];
      return { name: f.name, on: !!value, tag: typeof value === 'string' ? value : '', text: f.text + (f.extra ? f.extra(q) : '') };
    });
  });
  versusRows = computed<[string, string, string, string][]>(() => {
    const n = this.students(), ex = this.s().ex, parts = this.compare().parts;
    const interviews = (k: PlanKey) => `${interviewsPerYear(PLANS[k])} per student a year (${num(interviewsPerYear(PLANS[k]) * n)} in total)`;
    const tool = 'Complete placement management tool (ProveYu)';
    const ours: [string, string][] = [
      [tool, tool],
      [ex ? '10 online exams + whole-college exam plan' : '10 online exams + 20 company mock tests a year',
        ex ? '15 online exams + whole-college exam plan' : '15 online exams + 20 company mock tests a year'],
      ['Code ground, 374 problems', 'Same'],
      [interviews('pro'), interviews('max')],
    ];
    return parts.map((p, i) => [p.name, inr(p.total), ours[i][0], ours[i][1]]);
  });

  constructor() {
    // switching between the two views starts at the top of the page
    effect(() => { this.view(); this.host.nativeElement.closest('.pm-shell-content')?.scrollTo?.({ top: 0 }); });
  }

  set(change: Partial<BundleState>): void { this.s.update(s => ({ ...s, ...change })); }
  papers(ev: Event): number { return Math.max(0, +(ev.target as HTMLInputElement).value || 0); }
  clampStudents(ev: Event): void {
    const el = ev.target as HTMLInputElement;
    const n = Math.min(MAX_STUDENTS, Math.max(MIN_STUDENTS, +el.value || MIN_STUDENTS));
    el.value = String(n);
    this.set({ n });
  }
  percent(saving: number): number { return Math.round(saving / this.compare().total * 100); }
  savingText(price: number): string {
    const s = this.compare().total - price;
    return s >= 0 ? `${inr(s)} (${this.percent(s)}%)` : `${inr(-s)} more`;
  }
  show(view: 'market' | null): void { void this.router.navigate(['/admin/bundle-calculator'], { queryParams: view ? { view } : {} }); }
  toSummary(): void { this.host.nativeElement.querySelector('#bc-summary')?.scrollIntoView({ behavior: 'smooth' }); }

  async copy(): Promise<void> {
    const text = quoteText(this.s());
    try { await navigator.clipboard.writeText(text); }
    catch {
      // clipboard refused (older browser or plain http): copy through a hidden text box
      const area = document.createElement('textarea');
      area.value = text;
      document.body.appendChild(area);
      area.select();
      const ok = document.execCommand('copy');
      area.remove();
      if (!ok) { this.toast.error('Copy failed'); return; }
    }
    this.copied.set(true);
    setTimeout(() => this.copied.set(false), 1500);
  }
}
