import { ChangeDetectionStrategy, Component, OnInit, inject, input, output, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Subject, debounceTime } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ApplicationService } from '../../services/application.service';
import { CollegeService } from '../../services/college.service';
import { ToastService } from '../../../../core/services/toast.service';
import { ConfirmService } from '../../../../shared/ui/confirm-dialog';
import { Application, ApplicationStatus, Drive } from '../../../../core/models/college.models';
import { Column, DataTable } from '../../../../shared/ui/data-table';
import { StatusBadge } from '../../../../shared/ui/status-badge';
import { BulkBar } from '../../bulk/bulk-bar';
import { MessageStudents } from '../../bulk/message-students';
import { announceResult, fetchAll, matchRolls } from '../../bulk/bulk';

const VERB: Record<string, string> = { SHORTLISTED: 'Shortlist', WAITLISTED: 'Waitlist', REJECTED: 'Reject' };

@Component({
  selector: 'pm-applicants-tab',
  imports: [FormsModule, DatePipe, DataTable, StatusBadge, BulkBar, MessageStudents],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="d-flex flex-wrap gap-2 align-items-center mb-3">
      <select class="form-select form-select-sm w-auto" aria-label="Status" [(ngModel)]="status" (change)="clear(); load(0)">
        <option [ngValue]="null">All statuses</option>@for (s of statuses; track s) { <option [ngValue]="s">{{ label(s) }}</option> }</select>
      <input type="search" class="form-control form-control-sm w-auto" placeholder="Search name or roll no" aria-label="Search applicants" [(ngModel)]="q" (ngModelChange)="q$.next()" />
      <div class="btn-group btn-group-sm"><button class="btn btn-outline-secondary" (click)="svc.export(drive().id, 'xlsx').subscribe()">Excel</button>
        <button class="btn btn-outline-secondary" (click)="svc.export(drive().id, 'pdf').subscribe()">PDF</button></div>
    </div>
    <div class="alert alert-light border small py-2"><i class="bi bi-info-circle"></i> Students apply from their portal (Campus Drives) or you can register them from the
      <strong>Eligibility</strong> tab. Shortlisted applicants enter round 1 when you start it.</div>
    @if (college.canWrite()) {
      <pm-bulk-bar [count]="selected().length" [total]="total()" [busy]="busy()" [skipped]="skipped()"
        (selectAll)="selectAll()" (cleared)="clear()" (rolls)="selectRolls($event)">
        <button class="btn btn-sm btn-outline-primary" [disabled]="!selected().length" (click)="bulk('SHORTLISTED')">Shortlist</button>
        <button class="btn btn-sm btn-outline-warning" [disabled]="!selected().length" (click)="bulk('WAITLISTED')">Waitlist</button>
        <button class="btn btn-sm btn-outline-danger" [disabled]="!selected().length" (click)="bulk('REJECTED')">Reject</button>
        <button class="btn btn-sm btn-outline-secondary" [disabled]="!selected().length" (click)="message()"><i class="bi bi-send"></i> Message</button>
      </pm-bulk-bar>
    }
    <pm-data-table [columns]="cols" [rows]="rows()" [total]="total()" [page]="page()" [size]="size()" [loading]="loading()" [selectable]="college.canWrite()"
      [(selected)]="selected" [cell]="cellTpl" (pageChange)="load($event)" (sizeChange)="size.set($event); load(0)"
      emptyTitle="No applicants yet" emptyText="Publish the drive so eligible students can apply, or register students from the Eligibility tab." emptyIcon="bi-person-lines-fill" />
    <ng-template #cellTpl let-row let-col="col">
      @switch (col.key) {
        @case ('student') { <div class="fw-semibold">{{ row.studentName }}</div><div class="small text-body-secondary">{{ row.rollNumber }} · {{ row.email }}</div> }
        @case ('status') { <pm-status [value]="row.status" /> @if (row.currentRound) { <small class="text-body-secondary ms-1">R{{ row.currentRound }}</small> } }
        @case ('source') { <span class="small">{{ label(row.source) }}</span> }
        @case ('appliedAt') { <span class="small">{{ row.appliedAt | date: 'mediumDate' }}</span> }
        @default { {{ row[col.key] ?? '-' }} }
      }
    </ng-template>
    <pm-message-students [open]="messaging().length > 0" [studentIds]="messaging()" [draftTitle]="drive().title" (closed)="messaging.set([])" (sent)="messaging.set([])" />`,
})
export class ApplicantsTab implements OnInit {
  svc = inject(ApplicationService);
  college = inject(CollegeService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  drive = input.required<Drive>();
  changed = output<void>();
  statuses: ApplicationStatus[] = ['APPLIED', 'SHORTLISTED', 'WAITLISTED', 'IN_PROCESS', 'SELECTED', 'REJECTED', 'WITHDRAWN'];
  cols: Column[] = [{ key: 'student', label: 'Student' }, { key: 'branchCode', label: 'Branch', hideSm: true }, { key: 'cgpa', label: 'CGPA', hideSm: true },
    { key: 'status', label: 'Status' }, { key: 'source', label: 'Source', hideSm: true }, { key: 'appliedAt', label: 'Applied', hideSm: true }];
  status: ApplicationStatus | null = null; q = '';
  q$ = new Subject<void>();
  rows = signal<Application[]>([]); total = signal(0); page = signal(0); size = signal(50); loading = signal(false);
  selected = signal<string[]>([]);
  busy = signal('');
  skipped = signal<string[]>([]);
  messaging = signal<string[]>([]);

  constructor() { this.q$.pipe(debounceTime(300), takeUntilDestroyed()).subscribe(() => this.load(0)); }
  ngOnInit(): void { this.load(0); }

  label(v: string): string { return v === 'TPO' ? v : v.charAt(0) + v.slice(1).toLowerCase().replace(/_/g, ' '); }

  load(page = this.page()): void {
    this.loading.set(true);
    this.svc.list(this.drive().id, this.status, this.q, page, this.size()).subscribe({
      next: p => { this.rows.set(p.content); this.total.set(p.totalElements); this.page.set(page); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
  }
  private everyRow(status: ApplicationStatus | null, q: string) {
    return fetchAll(p => this.svc.list(this.drive().id, status, q, p, 500));
  }
  selectAll(): void {
    this.everyRow(this.status, this.q).subscribe(all => this.selected.set(all.map(a => a.id)));
  }
  selectRolls(rolls: string[]): void {
    this.everyRow(null, '').subscribe(all => {
      const { found, missing } = matchRolls(all, rolls, a => a.rollNumber);
      this.selected.set(found.map(a => a.id));
      this.skipped.set(missing.map(r => `${r}: not an applicant of this drive`));
      this.toast.info(`${found.length} of ${rolls.length} selected`);
    });
  }
  clear(): void { this.selected.set([]); this.skipped.set([]); }

  message(): void {
    this.everyRow(null, '').subscribe(all => {
      const chosen = new Set(this.selected());
      this.messaging.set(all.filter(a => chosen.has(a.id)).map(a => a.studentId));
    });
  }

  async bulk(status: ApplicationStatus): Promise<void> {
    const ids = this.selected();
    const r = await this.confirm.ask({ title: `${VERB[status]} ${ids.length} applicant(s)?`, message: 'Students are notified in-app (and by e-mail when shortlisted).',
      inputLabel: 'Remarks (optional)', confirmText: VERB[status], tone: status === 'REJECTED' ? 'danger' : 'primary' });
    if (!r.ok) return;
    this.busy.set('Updating…');
    this.svc.bulkStatus(ids, status, r.value || undefined).subscribe({
      next: res => {
        this.busy.set('');
        announceResult(this.toast, res, 'updated');
        this.skipped.set(res.skipped);
        this.selected.set([]); this.load(); this.changed.emit();
      },
      error: () => this.busy.set(''),
    });
  }
}
