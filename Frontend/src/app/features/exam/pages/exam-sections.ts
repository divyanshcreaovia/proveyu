import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { ClassRow, Dept, SectionView, StaffRow } from '../exam.models';

/**
 * Sections of each department and batch, which are also the classes: create them ("A, B, C" at once), rename or delete them, choose each class
 * teacher, and open a class to register its students for the electives. (Classes used to be a page of their own; /exam/classes now opens this one.)
 */
@Component({
  selector: 'pm-exam-sections',
  imports: [FormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <p class="small text-body-secondary mb-3">A section is one class of a department and batch, for example CSE 2027 Section A. Each class has a <strong>class teacher</strong>, who registers
      the class for the elective subjects.@if (canSetup()) { Create the sections here, then put students in them under Students. }</p>

    @if (canSetup()) {
      <div class="pm-card p-3 mb-3">
        <h2 class="h6 fw-bold mb-1">Add sections</h2>
        <p class="small text-body-secondary mb-2">Choose the department and the batch (the year the students pass out), then type the section names separated by commas.</p>
        @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
        <div class="row g-2 align-items-end">
          <div class="col-md-3"><label class="form-label small fw-semibold" for="sc-dept">Department</label>
            <select id="sc-dept" class="form-select form-select-sm" [(ngModel)]="branchId">
              <option value="" disabled>Choose</option>@for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }} · {{ d.name }}</option> }</select></div>
          <div class="col-md-3"><label class="form-label small fw-semibold" for="sc-batch">Batch (passing year)</label>
            <select id="sc-batch" class="form-select form-select-sm" [(ngModel)]="batchYear">@for (y of years; track y) { <option [ngValue]="y">{{ y }}</option> }</select></div>
          <div class="col-md-4"><label class="form-label small fw-semibold" for="sc-names">Section names</label>
            <input id="sc-names" class="form-control form-control-sm" [(ngModel)]="names" placeholder="A, B, C" (keyup.enter)="add()" /></div>
          <div class="col-md-2"><button class="btn btn-primary btn-sm w-100" [disabled]="busy()" (click)="add()"><i class="bi bi-plus-lg me-1"></i>Add</button></div>
        </div>
      </div>
    }
    <div class="d-flex flex-wrap gap-2 align-items-center mb-2">
      <select class="form-select form-select-sm" style="max-width: 240px" aria-label="Filter by department" [ngModel]="filterBranch()" (ngModelChange)="filterBranch.set($event)">
        <option value="">All departments</option>@for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }}</option> }</select>
      <span class="small text-body-secondary ms-auto">{{ shown().length }} section{{ shown().length === 1 ? '' : 's' }}</span>
    </div>
    @for (g of groups(); track g.key) {
      <div class="table-responsive pm-card mb-2">
        <table class="table align-middle small mb-0">
          <thead><tr><th style="width: 28%">{{ g.label }}</th><th style="width: 14%">Students</th><th>Class teacher</th><th></th></tr></thead>
          <tbody>
            @for (s of g.items; track s.id) {
              <tr>
                <td>
                  @if (renaming() === s.id) {
                    <div class="d-flex align-items-center gap-2">
                      <input class="form-control form-control-sm" style="width: 6rem" [(ngModel)]="newName" (keyup.enter)="rename(s)" (keyup.escape)="renaming.set(null)" aria-label="Section name" />
                      <button class="btn btn-sm btn-primary py-0" (click)="rename(s)">Save</button>
                      <button class="btn btn-sm btn-link p-0" (click)="renaming.set(null)">Cancel</button>
                    </div>
                  } @else { <strong>Section {{ s.name }}</strong> }
                </td>
                <td>{{ s.students }}</td>
                <td>
                  @if (classOf(s.id); as c) {
                    @if (canSetup()) {
                      <select class="form-select form-select-sm" style="max-width: 240px" [attr.aria-label]="'Class teacher of ' + s.branchCode + ' ' + s.batchYear + ' Section ' + s.name"
                              [ngModel]="c.classTeacherId ?? ''" (ngModelChange)="choose(c, $event)">
                        <option value="">Not chosen</option>@for (t of teachers(); track t.memberId) { <option [value]="t.memberId">{{ t.fullName }}</option> }</select>
                    } @else { {{ c.classTeacherName ?? 'Not chosen' }}@if (c.mine) { <span class="badge text-bg-primary ms-1">You</span> } }
                  } @else { <span class="text-body-secondary">–</span> }
                </td>
                <td class="text-end text-nowrap">
                  @if (classOf(s.id)) { <a [routerLink]="['/exam/classes', s.id]" class="btn btn-sm btn-outline-primary me-1" [attr.aria-label]="'Electives of Section ' + s.name">Electives</a> }
                  @if (canSetup() && renaming() !== s.id) {
                    <button class="btn btn-sm btn-link p-0 me-2" (click)="renaming.set(s.id); newName = s.name" aria-label="Rename section"><i class="bi bi-pencil"></i></button>
                    <button class="btn btn-sm btn-link text-danger p-0" (click)="remove(s)" aria-label="Delete section"><i class="bi bi-trash"></i></button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    } @empty {
      <div class="pm-card p-4 text-center text-body-secondary">{{ loaded() ? (isTeacher() ? 'No sections of your department yet.' : 'No sections yet.') : 'Loading…' }}
        @if (loaded() && canSetup()) { Add the first ones above, for example <strong>A, B, C</strong>. }</div>
    }`,
})
export class ExamSections implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  depts = signal<Dept[]>([]);
  sections = signal<SectionView[]>([]);
  classes = signal<ClassRow[]>([]);
  staff = signal<StaffRow[]>([]);
  loaded = signal(false);
  filterBranch = signal('');
  busy = signal(false);
  error = signal('');
  renaming = signal<string | null>(null);
  branchId = '';
  /** The batch is the year the students pass out: from last year's batch to five years ahead. */
  years = Array.from({ length: 8 }, (_, i) => new Date().getFullYear() - 1 + i);
  batchYear = new Date().getFullYear() + (new Date().getMonth() >= 5 ? 1 : 0);
  names = '';
  newName = '';
  canSetup = computed(() => !!this.svc.me()?.permissions.setup);
  isTeacher = computed(() => this.svc.me()?.role === 'TEACHER');
  teachers = computed(() => this.staff().filter(s => s.status === 'ACTIVE' && (s.role === 'TEACHER' || s.role === 'HOD')));
  private classById = computed(() => new Map(this.classes().map(c => [c.sectionId, c])));

  /**
   * Every section this person may see. A teacher can be the class teacher of a section outside their own department: that class comes only from the
   * class list, so it is added here, or the teacher could not reach the class they look after.
   */
  rows = computed<SectionView[]>(() => {
    const out = [...this.sections()];
    const have = new Set(out.map(s => s.id));
    for (const c of this.classes()) {
      if (!have.has(c.sectionId)) out.push({ id: c.sectionId, branchId: c.branchId, branchCode: c.branchCode, batchYear: c.batchYear, name: c.name, students: c.students });
    }
    return out.sort((a, b) => a.branchCode.localeCompare(b.branchCode) || b.batchYear - a.batchYear || a.name.localeCompare(b.name));
  });
  shown = computed(() => this.filterBranch() ? this.rows().filter(r => r.branchId === this.filterBranch()) : this.rows());
  groups = computed(() => {
    const m = new Map<string, { key: string; label: string; items: SectionView[] }>();
    for (const s of this.shown()) {
      const key = `${s.branchCode}-${s.batchYear}`;
      if (!m.has(key)) m.set(key, { key, label: `${s.branchCode} · Batch ${s.batchYear}`, items: [] });
      m.get(key)!.items.push(s);
    }
    return [...m.values()];
  });

  classOf(sectionId: string): ClassRow | undefined { return this.classById().get(sectionId); }

  ngOnInit(): void {
    this.svc.departments().subscribe(d => { this.depts.set(d); if (d.length === 1) this.branchId = d[0].id; });
    this.load();
    if (this.canSetup()) this.svc.staff().subscribe({ next: s => this.staff.set(s), error: () => undefined });
  }

  /** Sections and classes are loaded side by side; either one failing still shows the other. */
  load(): void {
    let pending = 2;
    const done = () => { if (--pending === 0) this.loaded.set(true); };
    this.svc.sections().subscribe({ next: r => { this.sections.set(r); done(); }, error: () => done() });
    this.svc.classes().subscribe({ next: r => { this.classes.set(r); done(); }, error: () => done() });
  }

  add(): void {
    const names = this.names.split(/[,\n;]/).map(n => n.trim()).filter(Boolean);
    if (!this.branchId) { this.error.set('Choose the department first.'); return; }
    if (!names.length) { this.error.set('Type at least one section name, for example A.'); return; }
    this.busy.set(true);
    this.error.set('');
    this.svc.createSections({ branchId: this.branchId, batchYear: this.batchYear, names }).subscribe({
      next: () => { this.busy.set(false); this.names = ''; this.toast.success('Sections saved'); this.load(); this.svc.refreshMe(); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }

  rename(s: SectionView): void {
    const n = this.newName.trim();
    if (!n || n === s.name) { this.renaming.set(null); return; }
    this.svc.renameSection(s.id, n).subscribe({ next: () => { this.renaming.set(null); this.toast.success('Saved'); this.load(); } });
  }

  async remove(s: SectionView): Promise<void> {
    if (s.students > 0) { this.toast.error(`${s.students} students are in Section ${s.name}. Move them to another section first.`); return; }
    const r = await this.confirm.ask({ title: `Delete Section ${s.name}?`, message: `${s.branchCode} · Batch ${s.batchYear}`, confirmText: 'Delete', tone: 'danger' });
    if (r.ok) this.svc.deleteSection(s.id).subscribe({ next: () => { this.toast.success('Section deleted'); this.load(); this.svc.refreshMe(); } });
  }

  /** The class teacher of a section (head and coordinator); the empty choice removes it. */
  choose(c: ClassRow, memberId: string): void {
    this.svc.setClassTeacher(c.sectionId, memberId || null).subscribe({ next: () => { this.toast.success('Class teacher saved'); this.load(); this.svc.refreshMe(); }, error: () => this.load() });
  }
}
