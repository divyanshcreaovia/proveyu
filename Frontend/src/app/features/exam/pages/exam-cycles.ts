import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { Modal } from '../../../shared/ui/modal';
import { AppError } from '../../../core/api';
import { CYCLE_KINDS, CycleKind, CycleRow } from '../exam.models';

/** Exam rounds ("Sessional 1", "Mid semester"...): the list, and a small dialog to start a new one. */
@Component({
  selector: 'pm-exam-cycles',
  imports: [DatePipe, FormsModule, RouterLink, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
      <p class="small text-body-secondary mb-0 me-auto">An exam round is one set of exams, for example <strong>Sessional 1</strong> for the final year. Add a paper for each subject,
        then publish the whole round to the students in one click.</p>
      @if (canRun()) { <button class="btn btn-primary btn-sm" (click)="openNew()"><i class="bi bi-plus-lg me-1"></i>New exam round</button> }
    </div>
    <div class="row g-3">
      @for (c of rows(); track c.id) {
        <div class="col-md-6 col-xl-4">
          <a [routerLink]="['/exam/cycles', c.id]" class="pm-card p-3 h-100 d-block text-decoration-none text-body">
            <div class="d-flex align-items-start gap-2 mb-2">
              <div class="min-w-0 flex-grow-1"><div class="fw-bold text-truncate">{{ c.name }}</div><div class="small text-body-secondary">{{ c.kindLabel }} · {{ c.academicYear }}</div></div>
              <span class="badge" [class.text-bg-success]="c.status === 'PUBLISHED'" [class.text-bg-secondary]="c.status === 'DRAFT'" [class.text-bg-dark]="c.status === 'CLOSED'">{{ statusLabel(c.status) }}</span>
            </div>
            <div class="small">{{ c.papers }} paper{{ c.papers === 1 ? '' : 's' }}@if (c.papers) { · {{ c.approved }} approved }</div>
            @if (c.firstStart) { <div class="small text-body-secondary">{{ c.firstStart | date: 'd MMM' }} – {{ c.lastEnd | date: 'd MMM y' }}</div> }
            @if (c.status === 'DRAFT' && c.papers > c.approved) { <div class="small text-warning-emphasis mt-1"><i class="bi bi-hourglass-split me-1"></i>{{ c.papers - c.approved }} paper{{ c.papers - c.approved === 1 ? '' : 's' }} not approved yet</div> }
          </a>
        </div>
      } @empty {
        <div class="col-12"><div class="pm-card p-4 text-center text-body-secondary">{{ loaded() ? 'No exam rounds yet.' : 'Loading…' }}@if (loaded() && canRun()) { Start with <strong>New exam round</strong>. }</div></div>
      }
    </div>

    <pm-modal [open]="open()" title="New exam round" (closed)="open.set(false)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <div class="mb-2"><label class="form-label small fw-semibold" for="cy-kind">What kind of exam is it?</label>
        <select id="cy-kind" class="form-select" [ngModel]="kind()" (ngModelChange)="pickKind($event)">@for (k of kinds; track k.kind) { <option [value]="k.kind">{{ k.label }}</option> }</select></div>
      <div class="row g-2">
        <div class="col-8"><label class="form-label small fw-semibold" for="cy-name">Name</label><input id="cy-name" class="form-control" [(ngModel)]="name" placeholder="Sessional 1 · Final year" /></div>
        <div class="col-4"><label class="form-label small fw-semibold" for="cy-year">Academic year</label><input id="cy-year" class="form-control" [(ngModel)]="year" placeholder="2026-27" /></div>
      </div>
      <p class="form-text mb-0">You add the papers (subject, date, time and students) on the next page.</p>
      <div pmFooter>
        <button class="btn btn-outline-secondary btn-sm" (click)="open.set(false)">Cancel</button>
        <button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="create()">@if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> }Create and add papers</button>
      </div>
    </pm-modal>`,
})
export class ExamCycles implements OnInit {
  private svc = inject(ExamService);
  private router = inject(Router);
  readonly kinds = CYCLE_KINDS;
  rows = signal<CycleRow[]>([]);
  loaded = signal(false);
  open = signal(false);
  busy = signal(false);
  error = signal('');
  kind = signal<CycleKind>('SESSIONAL_1');
  name = '';
  year = academicYearNow();
  canRun = computed(() => !!this.svc.me()?.permissions.runExams);

  ngOnInit(): void { this.svc.cycles().subscribe({ next: r => { this.rows.set(r); this.loaded.set(true); }, error: () => this.loaded.set(true) }); }

  statusLabel = (s: string) => s === 'PUBLISHED' ? 'Published' : s === 'CLOSED' ? 'Closed' : 'Draft';

  openNew(): void { this.kind.set('SESSIONAL_1'); this.name = 'Sessional 1'; this.year = academicYearNow(); this.error.set(''); this.open.set(true); }

  pickKind(k: CycleKind): void {
    const old = CYCLE_KINDS.find(x => x.kind === this.kind())?.label;
    this.kind.set(k);
    if (!this.name.trim() || this.name === old) this.name = CYCLE_KINDS.find(x => x.kind === k)?.label ?? '';
  }

  create(): void {
    if (!this.name.trim() || !/^\d{4}-\d{2}$/.test(this.year.trim())) { this.error.set('Enter a name and the academic year like 2026-27.'); return; }
    this.busy.set(true);
    this.error.set('');
    this.svc.createCycle({ name: this.name.trim(), kind: this.kind(), academicYear: this.year.trim() }).subscribe({
      next: c => { this.busy.set(false); this.open.set(false); this.router.navigate(['/exam/cycles', c.id]); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }
}

/** The academic year that is running now (June to May), like "2026-27". */
export function academicYearNow(): string {
  const d = new Date();
  const start = d.getMonth() >= 5 ? d.getFullYear() : d.getFullYear() - 1;
  return `${start}-${String((start + 1) % 100).padStart(2, '0')}`;
}
