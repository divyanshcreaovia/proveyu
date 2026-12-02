import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import type { Options } from 'highcharts';
import { AnalyticsService } from '../services/analytics.service';
import { CollegeService } from '../services/college.service';
import { ReportService } from '../services/report.service';
import { Dashboard, SetupStep, TodoItem } from '../../../core/models/college.models';
import { StatCard } from '../../../shared/ui/stat-card';
import { Chart } from '../../../shared/ui/chart';
import { ErrorState, Skeleton, EmptyState } from '../../../shared/ui/states';
import { TodoCard } from './todo-card';

@Component({
  selector: 'pm-college-dashboard',
  imports: [FormsModule, RouterLink, StatCard, Chart, Skeleton, ErrorState, EmptyState, TodoCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pm-dash-filters">
      <div>
        <label for="d-batch" class="form-label small mb-1">Batch</label>
        <select id="d-batch" class="form-select form-select-sm" [(ngModel)]="batch" (ngModelChange)="load()">
          <option [ngValue]="null">All batches</option>
          @for (b of data()?.batches ?? []; track b) { <option [ngValue]="b">{{ b }}</option> }
        </select>
      </div>
      <div><label for="d-from" class="form-label small mb-1">Offers from</label>
        <input id="d-from" type="date" class="form-control form-control-sm" [(ngModel)]="from" (change)="load()" /></div>
      <div><label for="d-to" class="form-label small mb-1">to</label>
        <input id="d-to" type="date" class="form-control form-control-sm" [(ngModel)]="to" (change)="load()" /></div>
      <div class="ms-md-auto d-flex gap-2 align-items-end">
        <button class="btn btn-sm btn-outline-secondary" (click)="reset()">Reset</button>
        <button class="btn btn-sm btn-outline-primary" (click)="exportSummary()"><i class="bi bi-download"></i> Placement summary</button>
      </div>
    </div>

    @if (error()) { <pm-error-state (retry)="load()" /> }
    @else if (!data()) { <pm-skeleton [rows]="8" [height]="60" /> }
    @else {
      @let k = data()!.kpis;
      @if (setup().length) {
        <section class="pm-dash-card pm-dash-top mb-3">
          <h2 class="pm-dash-h"><i class="bi bi-rocket-takeoff"></i> Set up your placement season ({{ setupDone() }} of {{ setup().length }} done)</h2>
          <div class="d-flex gap-2 flex-wrap">
            @for (s of setup(); track s.key) {
              @if (s.done) { <span class="btn btn-sm btn-outline-success disabled"><i class="bi bi-check2"></i> {{ s.label }}</span> }
              @else if (college.canWrite()) { <a [routerLink]="s.link" class="btn btn-sm btn-outline-primary">{{ s.label }}</a> }
              @else { <span class="btn btn-sm btn-outline-secondary disabled">{{ s.label }}</span> }
            }
          </div>
        </section>
      }
      @if (todo().length) {
        <section class="pm-dash-card pm-dash-top mb-3">
          <h2 class="pm-dash-h pm-dash-plain mb-0">Your pending work</h2>
          <p class="small text-body-secondary mb-2">Things that need action from the placement cell. Press one to go straight to it.</p>
          <!-- fewer than five tasks share the whole width -->
          <div class="pm-todo" [style.--todo-cols]="todoColumns()">
            @for (t of todo(); track t.key) { <pm-todo-card [item]="t" /> }
          </div>
        </section>
      }
      <div class="pm-dash-kpis">
        <pm-stat-card label="Total students" [value]="k.totalStudents" icon="bi-people" tone="blue" [hint]="k.eligibleStudents + ' eligible'" />
        <pm-stat-card label="Registered" [value]="k.registeredStudents" icon="bi-person-check" tone="violet" hint="applied to ≥ 1 drive" />
        <pm-stat-card label="Placed" [value]="k.placedStudents" icon="bi-trophy" tone="green" [hint]="k.placementPercent + '% of eligible'" />
        <pm-stat-card label="Placement %" [value]="k.placementPercent + '%'" icon="bi-percent" tone="green" />
        <pm-stat-card label="Average CTC" [value]="lpa(k.avgCtc)" icon="bi-cash-stack" tone="amber" [hint]="'Median ' + lpa(k.medianCtc)" />
        <pm-stat-card label="Highest CTC" [value]="lpa(k.highestCtc)" icon="bi-graph-up-arrow" tone="rose" />
        <pm-stat-card label="Active drives" [value]="k.activeDrives" icon="bi-briefcase" tone="blue" />
        <pm-stat-card label="Interviews (7 days)" [value]="k.upcomingInterviews" icon="bi-calendar-event" tone="violet" />
        <pm-stat-card label="Pending offers" [value]="k.pendingOffers" icon="bi-hourglass" tone="amber" [hint]="k.totalOffers + ' active offers'" />
      </div>

      <div class="row g-3 mt-1">
        <div class="col-xl-8"><section class="pm-dash-card"><h2 class="pm-dash-h">Branch-wise placement</h2>
          <pm-chart [options]="branchChart()" label="Branch-wise placement chart" /></section></div>
        <div class="col-xl-4"><section class="pm-dash-card"><h2 class="pm-dash-h">Placement funnel</h2>
          <pm-chart [options]="funnelChart()" label="Placement funnel" /></section></div>
        <div class="col-xl-6"><section class="pm-dash-card"><h2 class="pm-dash-h">Monthly offers trend</h2>
          <pm-chart [options]="trendChart()" label="Monthly offers trend" /></section></div>
        <div class="col-xl-6"><section class="pm-dash-card"><h2 class="pm-dash-h">CTC distribution (best offer per student)</h2>
          <pm-chart [options]="ctcChart()" label="CTC distribution" /></section></div>
        <div class="col-xl-8"><section class="pm-dash-card"><h2 class="pm-dash-h">Company-wise offers (top 10)</h2>
          @if (data()!.companyWise.length) { <pm-chart [options]="companyChart()" label="Company-wise offers" /> }
          @else { <pm-empty-state icon="bi-building" title="No offers yet" /> }</section></div>
        <div class="col-xl-4"><section class="pm-dash-card"><h2 class="pm-dash-h">Offers by tier</h2>
          <pm-chart [options]="tierChart()" label="Offers by tier" /></section></div>
      </div>
    }`,
  styles: [`
    .pm-dash-filters { display: flex; flex-wrap: wrap; gap: .75rem; align-items: flex-end; margin-bottom: 1rem; }
    .pm-dash-kpis { display: grid; gap: .75rem; grid-template-columns: repeat(auto-fill, minmax(190px, 1fr)); }
    .pm-dash-card { background: var(--pm-card-bg, #fff); border: 1px solid var(--pm-card-border, #e2e8f0); border-radius: 16px; box-shadow: var(--pm-card-shadow, 0 4px 16px rgba(0,0,0,.02)); padding: 1.5rem; height: 100%; }
    .pm-dash-plain::before { display: none !important; } /* no marker square from the theme */
    .pm-dash-top { height: auto; padding: 1.1rem 1.25rem; }
    /* at most five to a row, the rest below; fewer on narrower screens. Each item draws its right and bottom line, and the
       frame clips the outermost ones. */
    .pm-todo { display: grid; grid-template-columns: repeat(var(--todo-cols, 5), minmax(0, 1fr)); overflow: hidden; border: 1px solid var(--pm-card-border, #e2e8f0); border-radius: 12px; }
    .pm-todo pm-todo-card { box-shadow: 1px 0 0 var(--pm-card-border, #e2e8f0), 0 1px 0 var(--pm-card-border, #e2e8f0); }
    @media (max-width: 1199.98px) { .pm-todo { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
    @media (max-width: 991.98px) { .pm-todo { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
    @media (max-width: 575.98px) { .pm-todo { grid-template-columns: minmax(0, 1fr); } }
    .pm-dash-h { font-size: .9rem; font-weight: 700; margin-bottom: .5rem; }
  `],
})
export class CollegeDashboard implements OnInit {
  private analytics = inject(AnalyticsService);
  private reports = inject(ReportService);
  college = inject(CollegeService);
  data = signal<Dashboard | null>(null);
  error = signal(false);
  batch: number | null = null;
  from = '';
  to = '';

  setup = signal<SetupStep[]>([]);
  setupDone = computed(() => this.setup().filter(s => s.done).length);
  todo = signal<TodoItem[]>([]);
  todoColumns = computed(() => Math.min(this.todo().length, 5));

  ngOnInit(): void {
    this.load();
    this.analytics.todo().subscribe(t => {
      this.todo.set(t.items);
      // the checklist disappears once every step this person can do is done
      const mine = t.setup.filter(s => !s.adminOnly || this.college.isAdmin());
      this.setup.set(mine.every(s => s.done) ? [] : mine);
    });
  }

  load(): void {
    this.error.set(false);
    this.analytics.dashboard(this.batch, this.from || null, this.to || null).subscribe({
      next: d => this.data.set(d),
      error: () => this.error.set(true),
    });
  }
  reset(): void { this.batch = null; this.from = ''; this.to = ''; this.load(); }
  exportSummary(): void { this.reports.download('placement-summary', 'xlsx', this.batch).subscribe(); }
  lpa(v?: number | null): string { return v === null || v === undefined ? '-' : `${v} LPA`; }

  branchChart = computed<Options>(() => {
    const b = this.data()?.branchWise ?? [];
    return {
      chart: { type: 'column' }, xAxis: { categories: b.map(x => x.code) },
      yAxis: [{ title: { text: 'Students' } }, { title: { text: 'Placement %' }, opposite: true, max: 100 }],
      tooltip: { shared: true },
      series: [
        { type: 'column', name: 'Total', data: b.map(x => x.total) },
        { type: 'column', name: 'Placed', data: b.map(x => x.placed) },
        { type: 'spline', name: 'Placement %', yAxis: 1, data: b.map(x => x.percent), tooltip: { valueSuffix: '%' } },
      ],
    };
  });
  funnelChart = computed<Options>(() => {
    const f = this.data()?.funnel ?? [];
    return { chart: { type: 'bar' }, xAxis: { categories: f.map(x => x.stage) }, yAxis: { title: { text: undefined } }, legend: { enabled: false },
      plotOptions: { bar: { colorByPoint: true, dataLabels: { enabled: true } } }, series: [{ type: 'bar', name: 'Students', data: f.map(x => x.count) }] };
  });
  trendChart = computed<Options>(() => {
    const t = this.data()?.monthlyTrend ?? [];
    return { chart: { type: 'areaspline' }, xAxis: { categories: t.map(x => x.month) }, yAxis: { title: { text: undefined }, allowDecimals: false },
      series: [{ type: 'areaspline', name: 'Offers', data: t.map(x => x.offers), fillOpacity: .15 },
               { type: 'areaspline', name: 'Accepted', data: t.map(x => x.placed), fillOpacity: .15 }] };
  });
  ctcChart = computed<Options>(() => {
    const c = this.data()?.ctcDistribution ?? [];
    return { chart: { type: 'column' }, xAxis: { categories: c.map(x => x.label) }, yAxis: { title: { text: 'Students' }, allowDecimals: false },
      legend: { enabled: false }, series: [{ type: 'column', name: 'Students', data: c.map(x => x.count), color: '#7c3aed' }] };
  });
  companyChart = computed<Options>(() => {
    const c = this.data()?.companyWise ?? [];
    return { chart: { type: 'bar' }, xAxis: { categories: c.map(x => x.label) }, yAxis: { title: { text: 'Offers' }, allowDecimals: false },
      legend: { enabled: false }, series: [{ type: 'bar', name: 'Offers', data: c.map(x => x.count), color: '#16a34a' }] };
  });
  tierChart = computed<Options>(() => {
    const t = this.data()?.tierWise ?? [];
    return { chart: { type: 'pie' }, plotOptions: { pie: { innerSize: '55%', dataLabels: { enabled: true, format: '{point.name}: {point.y}' } } },
      series: [{ type: 'pie', name: 'Offers', data: t.map(x => ({ name: x.label, y: x.count })) }] };
  });
}
