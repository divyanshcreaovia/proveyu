import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Subject, debounceTime } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EligibilityService } from '../../services/eligibility.service';
import { ApplicationService } from '../../services/application.service';
import { CollegeService } from '../../services/college.service';
import { ToastService } from '../../../../core/services/toast.service';
import { ConfirmService } from '../../../../shared/ui/confirm-dialog';
import { Drive, EligibilityPreview, EligibilityRow, Override, OverrideAction } from '../../../../core/models/college.models';
import { Column, DataTable } from '../../../../shared/ui/data-table';
import { StatusBadge } from '../../../../shared/ui/status-badge';
import { StatCard } from '../../../../shared/ui/stat-card';
import { BulkBar } from '../../bulk/bulk-bar';
import { MessageStudents } from '../../bulk/message-students';
import { BULK_LIMIT, announceResult, fetchAll, matchRolls } from '../../bulk/bulk';

/** Preview eligible / ineligible students with reasons, manage audited overrides and register students. */
@Component({
  selector: 'pm-eligibility-tab',
  imports: [FormsModule, DatePipe, DataTable, StatusBadge, StatCard, BulkBar, MessageStudents],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (p(); as pv) {
      <div class="pm-el-stats">
        <pm-stat-card label="Students" [value]="pv.totalStudents" icon="bi-people" />
        <pm-stat-card label="Eligible" [value]="pv.eligible" icon="bi-check2-circle" tone="green" />
        <pm-stat-card label="Not eligible" [value]="pv.ineligible" icon="bi-x-circle" tone="rose" />
        <pm-stat-card label="Registered" [value]="pv.applied" icon="bi-person-check" tone="violet" />
      </div>
    }
    <div class="d-flex flex-wrap gap-2 align-items-center my-3">
      <div class="btn-group btn-group-sm" role="group" aria-label="Filter">
        <button class="btn" [class.btn-primary]="filter() === null" [class.btn-outline-primary]="filter() !== null" (click)="setFilter(null)">All</button>
        <button class="btn" [class.btn-primary]="filter() === true" [class.btn-outline-primary]="filter() !== true" (click)="setFilter(true)">Eligible</button>
        <button class="btn" [class.btn-primary]="filter() === false" [class.btn-outline-primary]="filter() !== false" (click)="setFilter(false)">Not eligible</button>
      </div>
      <input type="search" class="form-control form-control-sm w-auto" placeholder="Search name or roll no" aria-label="Search students" [(ngModel)]="q" (ngModelChange)="q$.next()" />
      @if (college.canWrite() && open()) {
        <button class="btn btn-sm btn-outline-primary ms-auto" (click)="remindNotApplied()"><i class="bi bi-bell"></i> Remind eligible who have not applied</button>
      }
    </div>
    @if (college.canWrite() && open()) {
      <pm-bulk-bar [count]="selected().length" [total]="p()?.totalElements ?? 0" [busy]="busy()" [skipped]="skipped()"
        (selectAll)="selectAll()" (cleared)="clear()" (rolls)="selectRolls($event)">
        <button class="btn btn-sm btn-primary" [disabled]="!selected().length" (click)="register()"><i class="bi bi-person-plus"></i> Register selected ({{ selected().length }})</button>
        <button class="btn btn-sm btn-outline-success" [disabled]="!selected().length" (click)="overrideMany('INCLUDE')">Include</button>
        <button class="btn btn-sm btn-outline-danger" [disabled]="!selected().length" (click)="overrideMany('EXCLUDE')">Exclude</button>
        <button class="btn btn-sm btn-outline-secondary" [disabled]="!selected().length" (click)="messaging.set(selected())"><i class="bi bi-send"></i> Message</button>
      </pm-bulk-bar>
    }
    <pm-data-table [columns]="cols" [rows]="p()?.content ?? []" [total]="p()?.totalElements ?? 0" [page]="page()" [size]="size()" [loading]="loading()"
      [selectable]="college.canWrite() && open()" [(selected)]="selected" [rowId]="rowId" [cell]="cellTpl" (pageChange)="load($event)" (sizeChange)="size.set($event); load(0)"
      emptyTitle="No students match" emptyIcon="bi-filter-circle" />
    <ng-template #cellTpl let-row let-col="col">
      @switch (col.key) {
        @case ('name') { <div class="fw-semibold">{{ row.name }}</div><div class="small text-body-secondary">{{ row.rollNumber }} · {{ row.branchCode }} · {{ row.batchYear }}</div> }
        @case ('eligible') { @if (row.eligible) { <span class="text-success fw-semibold"><i class="bi bi-check-circle-fill"></i> Eligible</span> }
          @else { <span class="text-danger fw-semibold"><i class="bi bi-x-circle-fill"></i> No</span> }
          @if (row.overridden) { <span class="badge text-bg-warning ms-1">override</span> } }
        @case ('reasons') { <span class="small">{{ row.reasons.join('; ') || '-' }}</span> }
        @case ('applicationStatus') { @if (row.applicationStatus) { <pm-status [value]="row.applicationStatus" /> } @else { - } }
        @case ('actions') {
          @if (college.canWrite()) {
            <div class="btn-group btn-group-sm">
              @if (!row.eligible) { <button class="btn btn-outline-success" (click)="override(row, 'INCLUDE')" title="Include with override">Include</button> }
              @else { <button class="btn btn-outline-danger" (click)="override(row, 'EXCLUDE')" title="Exclude with override">Exclude</button> }
            </div>
          }
        }
        @default { {{ row[col.key] ?? '-' }} }
      }
    </ng-template>
    @if (overrides().length) {
      <section class="pm-el-card mt-3"><h3 class="h6">Overrides (audited)</h3>
        @for (o of overrides(); track o.id) {
          <div class="d-flex justify-content-between align-items-center small border-bottom py-2 gap-2">
            <span><span class="badge" [class.text-bg-success]="o.action === 'INCLUDE'" [class.text-bg-danger]="o.action === 'EXCLUDE'">{{ o.action }}</span>
              {{ o.rollNumber }} {{ o.studentName }} - {{ o.reason }} <span class="text-body-secondary">({{ o.createdAt | date: 'short' }})</span></span>
            @if (college.canWrite()) { <button class="btn btn-sm btn-link text-danger" (click)="removeOverride(o)">Remove</button> }
          </div>
        }
      </section>
    }
    <pm-message-students [open]="messaging().length > 0" [studentIds]="messaging()" [draftTitle]="draftTitle()" [draftBody]="draftBody()"
      (closed)="closeMessage()" (sent)="closeMessage()" />`,
  styles: [`.pm-el-stats { display: grid; grid-template-columns: repeat(auto-fill, minmax(160px, 1fr)); gap: .75rem; }
    .pm-el-card { background: var(--pm-card-bg, #fff); border: 1px solid var(--pm-card-border, #e2e8f0); border-radius: 16px; box-shadow: var(--pm-card-shadow, 0 4px 16px rgba(0,0,0,.02)); padding: 1.5rem; }`],
})
export class EligibilityTab implements OnInit {
  private svc = inject(EligibilityService);
  private apps = inject(ApplicationService);
  college = inject(CollegeService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  drive = input.required<Drive>();
  cols: Column[] = [{ key: 'name', label: 'Student' }, { key: 'cgpa', label: 'CGPA', hideSm: true }, { key: 'activeBacklogs', label: 'Backlogs', hideSm: true },
    { key: 'eligible', label: 'Eligible' }, { key: 'reasons', label: 'Reasons', hideSm: true }, { key: 'applicationStatus', label: 'Registered' }, { key: 'actions', label: '', align: 'end' }];
  p = signal<EligibilityPreview | null>(null);
  overrides = signal<Override[]>([]);
  filter = signal<boolean | null>(null);
  page = signal(0); size = signal(50); loading = signal(false);
  selected = signal<string[]>([]);
  busy = signal('');
  skipped = signal<string[]>([]);
  messaging = signal<string[]>([]);
  draftTitle = signal('');
  draftBody = signal('');
  q = '';
  q$ = new Subject<void>();
  rowId = (r: EligibilityRow) => r.studentId;

  constructor() { this.q$.pipe(debounceTime(300), takeUntilDestroyed()).subscribe(() => this.load(0)); }
  ngOnInit(): void { this.load(0); this.loadOverrides(); }

  setFilter(f: boolean | null): void { this.filter.set(f); this.clear(); this.load(0); }
  open(): boolean { return this.drive().status !== 'COMPLETED' && this.drive().status !== 'CANCELLED'; }
  private everyRow(eligible: boolean | null, q: string) {
    return fetchAll(p => this.svc.preview(this.drive().id, eligible, q, p, 500));
  }
  selectAll(): void { this.everyRow(this.filter(), this.q).subscribe(all => this.selected.set(all.map(r => r.studentId))); }
  selectRolls(rolls: string[]): void {
    this.everyRow(null, '').subscribe(all => {
      const { found, missing } = matchRolls(all, rolls, r => r.rollNumber);
      this.selected.set(found.map(r => r.studentId));
      this.skipped.set(missing.map(r => `${r}: no such student in your branches`));
      this.toast.info(`${found.length} of ${rolls.length} selected`);
    });
  }
  clear(): void { this.selected.set([]); this.skipped.set([]); }
  closeMessage(): void { this.messaging.set([]); this.draftTitle.set(''); this.draftBody.set(''); }

  /** One click for the usual nudge: everyone who may apply and has not. The text can be changed before sending. */
  remindNotApplied(): void {
    this.everyRow(true, '').subscribe(all => {
      const ids = all.filter(r => !r.applicationStatus).map(r => r.studentId);
      if (!ids.length) { this.toast.info('Every eligible student has already applied'); return; }
      if (ids.length > BULK_LIMIT) { this.toast.warning(`${ids.length} students: use Communication to message a whole batch or branch`); return; }
      const d = this.drive();
      const by = d.registrationDeadline ? ` before ${new Date(d.registrationDeadline).toLocaleString(undefined, { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' })}` : '';
      this.draftTitle.set(`Apply now: ${d.companyName ?? d.title}`);
      this.draftBody.set(`You are eligible for ${d.title} (${d.roleTitle}) but have not applied yet. Apply from Campus Drives in your portal${by}.`);
      this.messaging.set(ids);
    });
  }

  async overrideMany(action: OverrideAction): Promise<void> {
    const ids = this.selected();
    const r = await this.confirm.ask({ title: `${action === 'INCLUDE' ? 'Include' : 'Exclude'} ${ids.length} student(s)?`,
      message: 'Overrides bypass the eligibility rules and are recorded in the audit log.', inputLabel: 'Reason (min 5 characters)', inputRequired: true, inputMinLength: 5,
      tone: action === 'EXCLUDE' ? 'danger' : 'primary' });
    if (!r.ok) return;
    this.busy.set('Saving overrides…');
    this.svc.bulkOverride(this.drive().id, ids, action, r.value).subscribe({
      next: res => { this.busy.set(''); announceResult(this.toast, res, 'overridden'); this.skipped.set(res.skipped); this.selected.set([]); this.load(); this.loadOverrides(); },
      error: () => this.busy.set(''),
    });
  }
  load(page = this.page()): void {
    this.loading.set(true);
    this.svc.preview(this.drive().id, this.filter(), this.q, page, this.size()).subscribe({
      next: p => { this.p.set(p); this.page.set(page); this.loading.set(false); }, error: () => this.loading.set(false),
    });
  }
  loadOverrides(): void { this.svc.overrides(this.drive().id).subscribe(o => this.overrides.set(o)); }

  async override(row: EligibilityRow, action: OverrideAction): Promise<void> {
    const r = await this.confirm.ask({ title: `${action === 'INCLUDE' ? 'Include' : 'Exclude'} ${row.name}?`,
      message: 'Overrides bypass the eligibility rules and are recorded in the audit log.', inputLabel: 'Reason (min 5 characters)', inputRequired: true, inputMinLength: 5,
      tone: action === 'EXCLUDE' ? 'danger' : 'primary' });
    if (!r.ok) return;
    this.svc.addOverride(this.drive().id, row.studentId, action, r.value).subscribe(() => { this.toast.success('Override saved'); this.load(); this.loadOverrides(); });
  }
  removeOverride(o: Override): void { this.svc.removeOverride(o.id).subscribe(() => { this.load(); this.loadOverrides(); }); }

  async register(): Promise<void> {
    const ids = this.selected();
    // the selection may span pages, so eligibility is checked on every row, not only the ones on screen
    this.everyRow(null, '').subscribe(async all => {
      const chosen = new Set(ids);
      const ineligible = all.filter(r => chosen.has(r.studentId) && !r.eligible).length;
      let reason: string | undefined;
      if (ineligible) {
        const r = await this.confirm.ask({ title: `${ineligible} selected student(s) are not eligible`, message: 'Registering them creates an audited INCLUDE override.',
          inputLabel: 'Override reason (min 5 characters)', inputRequired: true, inputMinLength: 5 });
        if (!r.ok) return;
        reason = r.value;
      }
      this.busy.set(`Registering ${ids.length}…`);
      this.apps.add(this.drive().id, ids, reason).subscribe({
        next: res => {
          this.busy.set('');
          announceResult(this.toast, res, 'registered');
          this.skipped.set(res.skipped);
          this.selected.set([]); this.load(); this.loadOverrides();
        },
        error: () => this.busy.set(''),
      });
    });
  }
}
