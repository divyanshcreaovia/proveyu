import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subject, debounceTime } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { Modal } from '../../../shared/ui/modal';
import { Dept, PageOf, SectionView, SheetResult, StudentRow, StudentSummary, yearLabel } from '../exam.models';

/**
 * Which section and semester each student is in. Find students, tick them (or tick all that match, or paste roll numbers from Excel), then
 * set the section and semester in one go. A student can only go to a section of their own department and batch; the rest are listed back.
 */
@Component({
  selector: 'pm-exam-students',
  imports: [FormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <div class="d-flex flex-wrap align-items-center gap-2 small text-body-secondary mb-2">
      <i class="bi bi-calendar3"></i><span>The academic year starts in</span>
      @if (canSetup()) {
        <select class="form-select form-select-sm w-auto" aria-label="Month the academic year starts in" [ngModel]="startMonth()" (ngModelChange)="saveMonth($event)">
          @for (m of months; track m.n) { <option [ngValue]="m.n">{{ m.name }}</option> }</select>
      } @else { <strong class="text-body">{{ monthName() }}</strong> }
      <span>. The year of study of each student is counted from it.</span>
    </div>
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
      <div class="d-flex flex-wrap align-items-center gap-2 mt-2" role="group" aria-label="Year of study">
        <span class="small fw-semibold text-muted me-1">Year</span>
        @for (c of yearChips(); track c.key) {
          <button type="button" class="btn btn-sm" [class.btn-primary]="year() === c.key" [class.btn-outline-secondary]="year() !== c.key" [attr.aria-pressed]="year() === c.key"
                  [attr.data-year]="c.key" (click)="setYear(c.key)">{{ c.label }} <span class="opacity-75">{{ c.count }}</span></button>
        }
        @if ((summary()?.programmes?.length ?? 0) > 1) {
          <span class="d-flex align-items-center gap-2 ms-2 text-nowrap">
            <label class="small fw-semibold text-muted mb-0" for="st-prog">Programme</label>
            <select id="st-prog" class="form-select form-select-sm w-auto" [ngModel]="programme()" (ngModelChange)="programme.set($event); reload(0)">
              <option value="">All</option>@for (p of summary()!.programmes; track p.name) { <option [value]="p.name">{{ p.name }} ({{ p.students }})</option> }</select></span>
        }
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
          <button class="btn btn-link btn-sm p-0 ms-2" id="st-sheet" (click)="openSheet()"><i class="bi bi-file-earmark-arrow-up me-1"></i>Upload a sheet</button>
        </div>
        @if (paste()) {
          <div class="mt-2">
            <textarea class="form-control form-control-sm" rows="3" aria-label="Roll numbers" [ngModel]="rollText()" (ngModelChange)="rollText.set($event)"
              placeholder="Paste roll numbers from Excel (one per line, or separated by commas). They get the section and semester chosen below."></textarea>
          </div>
        }
        <div class="row g-2 align-items-end mt-1">
          <div class="col-md-3"><label class="form-label small fw-semibold" for="st-set-sec">Set section to</label>
            <select id="st-set-sec" class="form-select form-select-sm" [(ngModel)]="setSection">
              <option value="">Leave as it is</option><option value="__clear">Remove from section</option>
              @for (s of sections(); track s.id) { <option [value]="s.id">{{ s.branchCode }} {{ s.batchYear }} · Section {{ s.name }}</option> }</select></div>
          <div class="col-md-3"><label class="form-label small fw-semibold" for="st-set-sem">Set semester to</label>
            <select id="st-set-sem" class="form-select form-select-sm" [(ngModel)]="setSemester">
              <option value="">Leave as it is</option><option value="__clear">Remove semester</option>@for (n of sems; track n) { <option [value]="'' + n">Semester {{ n }}</option> }</select></div>
          <div class="col-md-3"><label class="form-label small fw-semibold" for="st-set-len">Set course length to</label>
            <select id="st-set-len" class="form-select form-select-sm" [(ngModel)]="setLength">
              <option value="">Leave as it is</option><option value="__clear">Work it out from the degree</option>@for (n of lengths; track n) { <option [value]="'' + n">{{ n }} year{{ n === 1 ? '' : 's' }}</option> }</select></div>
          <div class="col-md-3"><button class="btn btn-primary btn-sm w-100" [disabled]="busy() || (!selected().size && !rollText().trim()) || (!setSection && !setSemester && !setLength)" (click)="apply()">
            @if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> }Apply to {{ target() }}</button></div>
        </div>
        <div class="small text-body-secondary mt-2"><i class="bi bi-info-circle me-1"></i>The year of study (1st year, final year...) is worked out from the batch and the length of the course. The length comes from the degree
          (B.Tech 4 years, MBA 2 years, B.Arch and integrated courses 5 years). Set it here for a student whose degree does not say it, for example one who joined the second year directly.</div>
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
              <td><span class="badge" [class.text-bg-primary]="s.finalYear" [class.text-bg-light]="!s.finalYear" [class.border]="!s.finalYear"
                    [title]="(s.degree || 'No degree written') + ', ' + s.courseYears + ' year course' + (s.courseYearsSet ? ' (set by the examination office)' : '')">{{ label(s) }}</span>
                @if (s.courseYearsSet) { <i class="bi bi-pencil-fill ms-1 text-body-secondary" style="font-size: .65rem" aria-label="Course length set by the examination office"></i> }</td>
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
    }

    <pm-modal [open]="sheetOpen()" title="Set sections from a sheet" size="lg" (closed)="closeSheet()">
      <p class="small text-body-secondary">One row for each student: <code>roll_number</code>, <code>section</code> and/or <code>semester</code> (CSV or Excel, first row = column names).
        The section must already exist for the student's department and batch. A blank section or semester leaves what the student has now.
        <button type="button" class="btn btn-link btn-sm p-0 align-baseline" (click)="template()">Download a template</button></p>
      <input id="st-sheet-file" type="file" class="form-control form-control-sm mb-3" accept=".csv,.xlsx,.xls" (change)="pick($event)" />
      @if (sheetBusy()) { <div class="small text-body-secondary">Checking the sheet…</div> }
      @if (sheet(); as r) {
        <div class="d-flex flex-wrap gap-3 mb-2 small" role="status">
          <span><strong>{{ r.totalRows }}</strong> rows</span>
          <span class="text-success"><strong>{{ r.dryRun ? r.validRows : r.updated }}</strong> {{ r.dryRun ? 'ready to set' : 'set' }}</span>
          <span [class.text-danger]="r.errorRows">{{ r.errorRows }} with a problem</span>
        </div>
        @if (r.errors.length) {
          <div class="table-responsive border rounded mb-2" style="max-height: 180px; overflow:auto"><table class="table table-sm small mb-0">
            <thead><tr><th>Row</th><th>Problem</th></tr></thead>
            <tbody>@for (e of r.errors; track $index) { <tr><td>{{ e.row }}</td><td>{{ e.message }}</td></tr> }</tbody></table></div>
          <div class="small text-body-secondary mb-2">Rows with a problem are skipped. The rest are saved when you confirm.</div>
        }
        @if (r.dryRun && r.preview.length) {
          <div class="table-responsive border rounded" style="max-height: 220px; overflow:auto"><table class="table table-sm small mb-0">
            <thead><tr><th>Roll no</th><th>Name</th><th>Dept</th><th>Batch</th><th>Section</th><th>Semester</th></tr></thead>
            <tbody>@for (l of r.preview; track l.row) { <tr><td>{{ l.roll }}</td><td>{{ l.name }}</td><td>{{ l.department }}</td><td>{{ l.batchYear }}</td><td>{{ l.section ?? 'as it is' }}</td><td>{{ l.semester ?? 'as it is' }}</td></tr> }</tbody></table></div>
          @if (r.validRows > 100) { <div class="small text-body-secondary mt-1">First 100 of {{ r.validRows }} shown.</div> }
        }
      }
      <div pmFooter>
        <button type="button" class="btn btn-sm btn-outline-secondary" (click)="closeSheet()">{{ sheet() && !sheet()!.dryRun ? 'Close' : 'Cancel' }}</button>
        @if (sheet(); as r) { @if (r.dryRun) { <button type="button" id="st-sheet-save" class="btn btn-sm btn-primary" [disabled]="!r.validRows || sheetBusy()" (click)="saveSheet()">Set {{ r.validRows }} student{{ r.validRows === 1 ? '' : 's' }}</button> } }
      </div>
    </pm-modal>`,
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
  sheetOpen = signal(false);
  sheetBusy = signal(false);
  sheet = signal<SheetResult | null>(null);
  private sheetFile: File | null = null;
  year = signal('');
  programme = signal('');
  summary = signal<StudentSummary | null>(null);
  /** The chips: only the years that have students, then final year and passed out; the counts follow the other filters. */
  yearChips = computed(() => {
    const s = this.summary();
    const out: { key: string; label: string; count: number }[] = [{ key: '', label: 'All', count: s?.total ?? 0 }];
    if (!s) return out;
    for (let y = 1; y <= 8; y++) if (s.years[y]) out.push({ key: String(y), label: ['', '1st', '2nd', '3rd'][y] ?? `${y}th`, count: s.years[y] });
    if (s.finalYear) out.push({ key: 'final', label: 'Final year', count: s.finalYear });
    if (s.passed) out.push({ key: 'passed', label: 'Passed out', count: s.passed });
    return out;
  });
  selected = signal<Set<string>>(new Set());
  paste = signal(false);
  busy = signal(false);
  loading = signal(false);
  skipped = signal<string[]>([]);
  setSection = '';
  setSemester = '';
  setLength = '';
  readonly lengths = [1, 2, 3, 4, 5, 6];
  readonly months = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'].map((name, i) => ({ n: i + 1, name }));
  startMonth = signal(6);
  monthName = computed(() => this.months[this.startMonth() - 1]?.name ?? 'June');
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
    this.svc.settings().subscribe({ next: x => this.startMonth.set(x.academicYearStartMonth), error: () => undefined });
    this.reload(0);
  }

  /** The year of study of every student depends on this month, so the list is read again after it is saved. */
  saveMonth(m: number): void {
    const before = this.startMonth();
    this.startMonth.set(m);
    this.svc.saveSettings({ academicYearStartMonth: m }).subscribe({
      next: () => { this.toast.success(`The academic year starts in ${this.monthName()}`); this.reload(this.page().page); },
      error: () => this.startMonth.set(before),
    });
  }

  private rolls(): string[] { return this.rollText().split(/[\s,;]+/).map(r => r.trim()).filter(Boolean); }

  reload(p: number): void {
    this.loading.set(true);
    this.svc.students({ ...this.base(), year: this.year() || null, programme: this.programme() || null }, p, 25).subscribe({
      next: r => { this.page.set(r); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
    this.svc.studentSummary(this.base()).subscribe({
      next: s => {
        this.summary.set(s);
        // a year or programme that no longer has students (another filter changed) falls back to All
        if (this.year() && !this.yearChips().some(c => c.key === this.year())) { this.year.set(''); this.reload(0); }
        else if (this.programme() && !s.programmes.some(x => x.name === this.programme())) { this.programme.set(''); this.reload(0); }
      },
      error: () => undefined,
    });
  }

  private base() { return { q: this.q().trim(), branchId: this.branchId() || null, batchYear: this.batchYear(), sectionId: this.sectionId() || null, unassigned: this.unassigned() }; }

  openSheet(): void { this.sheet.set(null); this.sheetFile = null; this.sheetOpen.set(true); }
  closeSheet(): void { this.sheetOpen.set(false); }
  template(): void { this.svc.sectionsTemplate().subscribe(); }
  pick(ev: Event): void {
    const f = (ev.target as HTMLInputElement).files?.[0] ?? null;
    this.sheetFile = f; this.sheet.set(null);
    if (!f) return;
    this.sheetBusy.set(true);
    this.svc.importSections(f, true).subscribe({ next: r => { this.sheet.set(r); this.sheetBusy.set(false); }, error: () => this.sheetBusy.set(false) });
  }
  saveSheet(): void {
    if (!this.sheetFile) return;
    this.sheetBusy.set(true);
    this.svc.importSections(this.sheetFile, false).subscribe({
      next: r => { this.sheet.set(r); this.sheetBusy.set(false); this.toast.success(`${r.updated} student${r.updated === 1 ? '' : 's'} updated`); this.reload(this.page().page); },
      error: () => this.sheetBusy.set(false),
    });
  }

  setYear(key: string): void { this.year.set(key); this.reload(0); }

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
    const f = { ...this.base(), year: this.year() || null, programme: this.programme() || null };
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
    const clearSection = this.setSection === '__clear', clearSemester = this.setSemester === '__clear', clearLength = this.setLength === '__clear';
    this.busy.set(true);
    this.skipped.set([]);
    this.svc.assign({
      studentIds: [...this.selected()], rolls: this.rolls(),
      sectionId: this.setSection && !clearSection ? this.setSection : null, clearSection,
      semester: this.setSemester && !clearSemester ? Number(this.setSemester) : null, clearSemester,
      courseYears: this.setLength && !clearLength ? Number(this.setLength) : null, clearCourseYears: clearLength,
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
