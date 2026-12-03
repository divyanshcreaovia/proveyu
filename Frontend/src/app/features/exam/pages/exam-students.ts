import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subject, debounceTime } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { Dept, PageOf, SectionView, StudentRow, yearLabel } from '../exam.models';

/**
 * Which section and semester each student is in. Find students, tick them (or tick all that match, or paste roll numbers from Excel), then
 * set the section and semester in one go. A student can only go to a section of their own department and batch; the rest are listed back.
 */
@Component({
  selector: 'pm-exam-students',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <div class="pm-card p-3 mb-3">
      <div class="row g-2 align-items-end">
        <div class="col-md-3"><label class="form-label small fw-semibold" for="st-q">Find a student</label>
          <input id="st-q" type="search" class="form-control form-control-sm" placeholder="Name or roll number" [ngModel]="q()" (ngModelChange)="q.set($event); typing$.next()" /></div>
        <div class="col-6 col-md-2"><label class="form-label small fw-semibold" for="st-dept">Department</label>
          <select id="st-dept" class="form-select form-select-sm" [ngModel]="branchId()" (ngModelChange)="branchId.set($event); reload(0)">
            <option value="">All</option>@for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }}</option> }</select></div>
        <div class="col-6 col-md-2"><label class="form-label small fw-semibold" for="st-batch">Batch</label>
          <select id="st-batch" class="form-select form-select-sm" [ngModel]="batchYear()" (ngModelChange)="batchYear.set($event); reload(0)">
            <option [ngValue]="null">All</option>@for (y of years; track y) { <option [ngValue]="y">{{ y }}</option> }</select></div>
        <div class="col-6 col-md-2"><label class="form-label small fw-semibold" for="st-sec">Section</label>
          <select id="st-sec" class="form-select form-select-sm" [ngModel]="sectionId()" (ngModelChange)="sectionId.set($event); reload(0)">
            <option value="">All</option>@for (s of sections(); track s.id) { <option [value]="s.id">{{ s.branchCode }} {{ s.batchYear }} · {{ s.name }}</option> }</select></div>
        <div class="col-6 col-md-3"><div class="form-check small mb-1"><input id="st-un" type="checkbox" class="form-check-input" [ngModel]="unassigned()" (ngModelChange)="unassigned.set($event); reload(0)" />
          <label for="st-un" class="form-check-label">Only students without a section</label></div></div>
      </div>
    </div>

    @if (canSetup()) {
      <div class="pm-card p-3 mb-3" [class.border-primary]="selected().size">
        <div class="d-flex flex-wrap align-items-center gap-2">
          <strong class="small" aria-live="polite">{{ selected().size }} selected</strong>
          @if (page().total > page().content.length && selected().size < page().total) {
            <button class="btn btn-link btn-sm p-0" [disabled]="busy()" (click)="selectAll()">Select all {{ page().total }} that match</button>
          }
          @if (selected().size) { <button class="btn btn-link btn-sm p-0 text-body-secondary" (click)="selected.set(emptySet)">Clear</button> }
          <button class="btn btn-link btn-sm p-0 ms-2" (click)="paste.set(!paste())"><i class="bi bi-clipboard-check me-1"></i>Paste roll numbers</button>
        </div>
        @if (paste()) {
          <div class="mt-2">
            <textarea class="form-control form-control-sm" rows="3" aria-label="Roll numbers" [ngModel]="rollText()" (ngModelChange)="rollText.set($event)"
              placeholder="Paste roll numbers from Excel (one per line, or separated by commas). They get the section and semester chosen below."></textarea>
          </div>
        }
        <div class="row g-2 align-items-end mt-1">
          <div class="col-md-4"><label class="form-label small fw-semibold" for="st-set-sec">Set section to</label>
            <select id="st-set-sec" class="form-select form-select-sm" [(ngModel)]="setSection">
              <option value="">Leave as it is</option><option value="__clear">Remove from section</option>
              @for (s of sections(); track s.id) { <option [value]="s.id">{{ s.branchCode }} {{ s.batchYear }} · Section {{ s.name }}</option> }</select></div>
          <div class="col-md-3"><label class="form-label small fw-semibold" for="st-set-sem">Set semester to</label>
            <select id="st-set-sem" class="form-select form-select-sm" [(ngModel)]="setSemester">
              <option value="">Leave as it is</option><option value="__clear">Remove semester</option>@for (n of sems; track n) { <option [value]="'' + n">Semester {{ n }}</option> }</select></div>
          <div class="col-md-3"><button class="btn btn-primary btn-sm w-100" [disabled]="busy() || (!selected().size && !rollText().trim()) || (!setSection && !setSemester)" (click)="apply()">
            @if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> }Apply to {{ target() }}</button></div>
        </div>
        @if (skipped().length) {
          <details class="mt-2 small" open>
            <summary class="text-warning-emphasis fw-semibold">{{ skipped().length }} not changed</summary>
            <ul class="mb-0 mt-1" style="max-height: 9rem; overflow: auto">@for (s of skipped(); track $index) { <li>{{ s }}</li> }</ul>
          </details>
        }
      </div>
    }

    <div class="table-responsive pm-card">
      <table class="table align-middle table-hover small mb-0">
        <thead><tr>
          @if (canSetup()) { <th style="width: 2rem"><input type="checkbox" class="form-check-input" aria-label="Select all on this page" [checked]="pageAllTicked()" (change)="togglePage()" /></th> }
          <th>Roll no</th><th>Name</th><th>Dept</th><th>Batch</th><th>Year of study</th><th>Section</th><th>Semester</th></tr></thead>
        <tbody>
          @for (s of page().content; track s.id) {
            <tr>
              @if (canSetup()) { <td><input type="checkbox" class="form-check-input" [attr.aria-label]="'Select ' + s.name" [checked]="selected().has(s.id)" (change)="toggle(s.id)" /></td> }
              <td class="fw-semibold">{{ s.rollNumber }}</td><td>{{ s.name }}</td><td>{{ s.branchCode }}</td><td>{{ s.batchYear }}</td>
              <td><span class="badge" [class.text-bg-primary]="s.finalYear" [class.text-bg-light]="!s.finalYear" [class.border]="!s.finalYear">{{ label(s) }}</span></td>
              <td>@if (s.sectionName) { {{ s.sectionName }} } @else { <span class="text-warning-emphasis">Not set</span> }</td>
              <td>{{ s.semester ?? '-' }}</td>
            </tr>
          } @empty { <tr><td [attr.colspan]="canSetup() ? 8 : 7" class="text-center text-body-secondary py-4">{{ loading() ? 'Loading…' : 'No students match.' }}</td></tr> }
        </tbody>
      </table>
    </div>
    @if (page().total > page().size) {
      <div class="d-flex align-items-center justify-content-end gap-2 mt-2 small">
        <span class="text-body-secondary">{{ from() }}–{{ to() }} of {{ page().total }}</span>
        <button class="btn btn-sm btn-outline-secondary" [disabled]="page().page === 0" (click)="reload(page().page - 1)" aria-label="Previous page"><i class="bi bi-chevron-left"></i></button>
        <button class="btn btn-sm btn-outline-secondary" [disabled]="to() >= page().total" (click)="reload(page().page + 1)" aria-label="Next page"><i class="bi bi-chevron-right"></i></button>
      </div>
    }`,
})
export class ExamStudents implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  readonly typing$ = new Subject<void>();
  readonly emptySet = new Set<string>();
  readonly sems = [1, 2, 3, 4, 5, 6, 7, 8];
  readonly years = Array.from({ length: 8 }, (_, i) => new Date().getFullYear() - 2 + i);
  label = yearLabel;
  depts = signal<Dept[]>([]);
  sections = signal<SectionView[]>([]);
  page = signal<PageOf<StudentRow>>({ content: [], total: 0, page: 0, size: 25 });
  q = signal('');
  branchId = signal('');
  batchYear = signal<number | null>(null);
  sectionId = signal('');
  unassigned = signal(false);
  selected = signal<Set<string>>(new Set());
  paste = signal(false);
  busy = signal(false);
  loading = signal(false);
  skipped = signal<string[]>([]);
  setSection = '';
  setSemester = '';
  rollText = signal('');
  canSetup = computed(() => !!this.svc.me()?.permissions.setup);
  from = computed(() => this.page().page * this.page().size + 1);
  to = computed(() => Math.min(this.page().total, (this.page().page + 1) * this.page().size));
  pageAllTicked = computed(() => this.page().content.length > 0 && this.page().content.every(s => this.selected().has(s.id)));
  target = computed(() => {
    const rolls = this.rolls().length;
    const n = this.selected().size + rolls;
    return n === 1 ? '1 student' : `${n} students`;
  });

  constructor() {
    this.typing$.pipe(debounceTime(350), takeUntilDestroyed()).subscribe(() => this.reload(0));
  }

  ngOnInit(): void {
    this.svc.departments().subscribe(d => this.depts.set(d));
    this.svc.sections().subscribe(s => this.sections.set(s));
    this.reload(0);
  }

  private rolls(): string[] { return this.rollText().split(/[\s,;]+/).map(r => r.trim()).filter(Boolean); }

  reload(p: number): void {
    this.loading.set(true);
    this.svc.students({ q: this.q().trim(), branchId: this.branchId() || null, batchYear: this.batchYear(), sectionId: this.sectionId() || null, unassigned: this.unassigned() }, p, 25).subscribe({
      next: r => { this.page.set(r); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
  }

  toggle(id: string): void {
    const n = new Set(this.selected());
    if (n.has(id)) n.delete(id); else n.add(id);
    this.selected.set(n);
  }

  togglePage(): void {
    const n = new Set(this.selected());
    if (this.pageAllTicked()) this.page().content.forEach(s => n.delete(s.id)); else this.page().content.forEach(s => n.add(s.id));
    this.selected.set(n);
  }

  /** Every student that matches the filters, not only this page: fetch the pages and tick them all. */
  selectAll(): void {
    this.busy.set(true);
    const f = { q: this.q().trim(), branchId: this.branchId() || null, batchYear: this.batchYear(), sectionId: this.sectionId() || null, unassigned: this.unassigned() };
    const ids: string[] = [];
    const next = (p: number): void => {
      this.svc.students(f, p, 200).subscribe({
        next: r => {
          r.content.forEach(s => ids.push(s.id));
          if ((p + 1) * 200 < r.total) next(p + 1); else { this.selected.set(new Set(ids)); this.busy.set(false); }
        },
        error: () => this.busy.set(false),
      });
    };
    next(0);
  }

  apply(): void {
    const clearSection = this.setSection === '__clear', clearSemester = this.setSemester === '__clear';
    this.busy.set(true);
    this.skipped.set([]);
    this.svc.assign({
      studentIds: [...this.selected()], rolls: this.rolls(),
      sectionId: this.setSection && !clearSection ? this.setSection : null, clearSection,
      semester: this.setSemester && !clearSemester ? Number(this.setSemester) : null, clearSemester,
    }).subscribe({
      next: r => {
        this.busy.set(false);
        this.skipped.set(r.skipped);
        if (r.updated === 0) this.toast.error('No student was changed. The reasons are listed below.');
        else this.toast.success(r.updated === 1 ? '1 student updated' : `${r.updated} students updated`);
        this.selected.set(new Set()); this.rollText.set('');
        this.reload(this.page().page);
        this.svc.sections().subscribe(s => this.sections.set(s));
        this.svc.refreshMe();
      },
      error: () => this.busy.set(false),
    });
  }
}
