import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { Pager, pageOf } from '../../../shared/ui/pager';
import { Modal } from '../../../shared/ui/modal';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { Dept, RegisteredStudent, StaffRow, SubjectView } from '../exam.models';

/** The subjects exams are held in, and the teachers who take each. */
@Component({
  selector: 'pm-exam-subjects',
  imports: [FormsModule, Modal, Pager],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
      <input type="search" class="form-control form-control-sm" style="max-width: 260px" placeholder="Search code or name" aria-label="Search subjects"
        [value]="q()" (input)="q.set($any($event.target).value)" />
      <select class="form-select form-select-sm" style="max-width: 200px" aria-label="Filter by department" [ngModel]="dept()" (ngModelChange)="dept.set($event)">
        <option value="">All departments</option>@for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }}</option> }</select>
      <span class="small text-body-secondary">{{ shown().length }} subject{{ shown().length === 1 ? '' : 's' }}</span>
      @if (canSetup()) { <button class="btn btn-primary btn-sm ms-auto" (click)="openForm(null)"><i class="bi bi-plus-lg me-1"></i>Add subject</button> }
    </div>
    <div class="table-responsive pm-card">
      <table class="table align-middle small mb-0">
        <thead><tr><th>Code</th><th>Subject</th><th>Department</th><th>Semester</th><th>Type</th><th>Teachers</th><th></th></tr></thead>
        <tbody>
          @for (s of shown(); track s.id) {
            <tr>
              <td class="fw-semibold">{{ s.code }}</td><td>{{ s.name }}</td>
              <td>{{ s.branchCode ?? 'All' }}</td><td>{{ s.semester ?? '-' }}</td>
              <td>@if (s.elective) { <span class="badge text-bg-info">Elective</span><div class="text-body-secondary">{{ s.registered }} registered</div> } @else { <span class="text-body-secondary">Common</span> }</td>
              <td>@for (t of s.teachers; track t.memberId) { <span class="badge text-bg-light border me-1">{{ t.name }}</span> } @empty { <span class="text-body-secondary">None yet</span> }</td>
              <td class="text-end text-nowrap">
                @if (s.elective) { <button class="btn btn-sm btn-outline-primary me-1" (click)="openStudents(s)">Students</button> }
                @if (canSetup()) {
                  <button class="btn btn-sm btn-outline-secondary me-1" (click)="openTeachers(s)">Teachers</button>
                  <button class="btn btn-sm btn-outline-secondary me-1" (click)="openForm(s)" aria-label="Edit subject"><i class="bi bi-pencil"></i></button>
                  <button class="btn btn-sm btn-outline-danger" (click)="remove(s)" aria-label="Delete subject"><i class="bi bi-trash"></i></button>
                }
              </td>
              </tr>
          } @empty { <tr><td colspan="7" class="text-center text-body-secondary py-4">No subjects yet.@if (canSetup()) { Add the first one. }</td></tr> }
        </tbody>
      </table>
    </div>

    <pm-modal [open]="formOpen()" [title]="editing() ? 'Edit subject' : 'Add a subject'" (closed)="formOpen.set(false)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <div class="row g-2">
        <div class="col-4"><label class="form-label small fw-semibold" for="sb-code">Code</label><input id="sb-code" class="form-control" [(ngModel)]="code" placeholder="CS301" /></div>
        <div class="col-8"><label class="form-label small fw-semibold" for="sb-name">Subject name</label><input id="sb-name" class="form-control" [(ngModel)]="name" placeholder="Data Structures" /></div>
        <div class="col-8"><label class="form-label small fw-semibold" for="sb-dept">Department</label>
          <select id="sb-dept" class="form-select" [(ngModel)]="branchId"><option value="">All departments (common subject)</option>
            @for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }} · {{ d.name }}</option> }</select></div>
        <div class="col-4"><label class="form-label small fw-semibold" for="sb-sem">Semester</label>
          <select id="sb-sem" class="form-select" [(ngModel)]="semester"><option [ngValue]="null">Any</option>@for (n of sems; track n) { <option [ngValue]="n">{{ n }}</option> }</select></div>
        <div class="col-12"><label class="form-check"><input type="checkbox" class="form-check-input" [(ngModel)]="elective" /> <span class="form-check-label">This is an <strong>elective</strong>: only the students registered for it get its exam</span></label></div>
      </div>
      <div pmFooter>
        <button class="btn btn-outline-secondary btn-sm" (click)="formOpen.set(false)">Cancel</button>
        <button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="save()">@if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> }Save</button>
      </div>
    </pm-modal>

    <pm-modal [open]="!!studentsFor()" [title]="'Students of ' + (studentsFor()?.code ?? '')" variant="drawer" (closed)="studentsFor.set(null)">
      <p class="small text-body-secondary">These students took the elective. Its exam goes only to them. The class teachers and the teacher of the subject keep this list.</p>
      @if (canEditList()) {
        <label class="form-label small fw-semibold" for="rg-rolls">Add students by roll number</label>
        <textarea id="rg-rolls" class="form-control form-control-sm mb-2" rows="2" placeholder="Paste roll numbers (one per line or separated by commas)" [ngModel]="rolls()" (ngModelChange)="rolls.set($event)"></textarea>
        <button class="btn btn-primary btn-sm mb-2" [disabled]="busy() || !rolls().trim()" (click)="addRolls()">Add</button>
        @if (skipped().length) { <ul class="small text-warning-emphasis ps-3">@for (m of skipped(); track $index) { <li>{{ m }}</li> }</ul> }
      }
      <div class="d-flex flex-wrap align-items-center gap-2 mb-1"><span class="small fw-semibold">{{ students().length }} registered</span>
        @if (students().length > 10) { <input type="search" class="form-control form-control-sm ms-auto" style="max-width: 220px" placeholder="Find a registered student" aria-label="Find a registered student" [ngModel]="sq()" (ngModelChange)="sq.set($event); spage.set(0)" /> }</div>
      <div class="table-responsive"><table class="table table-sm align-middle small mb-0">
        <tbody>@for (st of studentPage(); track st.id) { <tr><td class="fw-semibold">{{ st.rollNumber }}</td><td>{{ st.name }}</td><td class="text-body-secondary">{{ st.branchCode }} {{ st.batchYear }}@if (st.sectionName) { · {{ st.sectionName }} }</td>
          @if (canEditList()) { <td class="text-end"><button class="btn btn-sm btn-link text-danger p-0" (click)="removeStudent(st)" [attr.aria-label]="'Remove ' + st.name"><i class="bi bi-x-lg"></i></button></td> }</tr> }
          @empty { <tr><td class="text-body-secondary">{{ sq() ? 'No registered student matches.' : 'No student registered yet.' }}</td></tr> }</tbody></table></div>
      <pm-pager [total]="studentRows().length" [(page)]="spage" [(size)]="ssize" [sizes]="[25, 50, 100]" />
      <div pmFooter><button class="btn btn-primary btn-sm" (click)="studentsFor.set(null)">Close</button></div>
    </pm-modal>

    <pm-modal [open]="!!teachersFor()" [title]="'Teachers of ' + (teachersFor()?.code ?? '')" (closed)="teachersFor.set(null)">
      @if (teacherChoices().length) {
        <p class="small text-body-secondary">Tick the teachers who take {{ teachersFor()?.name }}. They can then upload its paper and enter its marks.</p>
        <div class="d-grid gap-1">
          @for (t of teacherChoices(); track t.memberId) {
            <label class="form-check small"><input type="checkbox" class="form-check-input" [checked]="chosen().has(t.memberId)" (change)="toggleTeacher(t.memberId)" />
              <span class="form-check-label">{{ t.fullName }} <span class="text-body-secondary">· {{ t.roleLabel }}@if (t.departments.length) { · {{ t.departments.join(', ') }} }</span></span></label>
          }
        </div>
      } @else {
        <p class="small mb-0">There are no teachers yet. Ask the examination head to add them under <strong>Staff &amp; roles</strong>.</p>
      }
      <div pmFooter>
        <button class="btn btn-outline-secondary btn-sm" (click)="teachersFor.set(null)">Cancel</button>
        <button class="btn btn-primary btn-sm" [disabled]="busy() || !teacherChoices().length" (click)="saveTeachers()">Save</button>
      </div>
    </pm-modal>`,
})
export class ExamSubjects implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  rows = signal<SubjectView[]>([]);
  depts = signal<Dept[]>([]);
  staff = signal<StaffRow[]>([]);
  q = signal('');
  dept = signal('');
  formOpen = signal(false);
  editing = signal<SubjectView | null>(null);
  teachersFor = signal<SubjectView | null>(null);
  chosen = signal<Set<string>>(new Set());
  busy = signal(false);
  error = signal('');
  code = '';
  name = '';
  branchId = '';
  semester: number | null = null;
  elective = false;
  studentsFor = signal<SubjectView | null>(null);
  students = signal<RegisteredStudent[]>([]);
  /** Search and pages for the registered list (an elective of a whole year can have hundreds). */
  sq = signal('');
  spage = signal(0);
  ssize = signal(25);
  studentRows = computed(() => { const q = this.sq().trim().toLowerCase(); return q ? this.students().filter(x => `${x.rollNumber} ${x.name}`.toLowerCase().includes(q)) : this.students(); });
  studentPage = computed(() => pageOf(this.studentRows(), this.spage(), this.ssize()));
  rolls = signal('');
  skipped = signal<string[]>([]);
  canEditList = computed(() => !!this.svc.me()?.permissions.setup || this.svc.me()?.role === 'TEACHER');
  readonly sems = [1, 2, 3, 4, 5, 6, 7, 8];
  canSetup = computed(() => !!this.svc.me()?.permissions.setup);
  shown = computed(() => {
    const q = this.q().trim().toLowerCase(), d = this.dept();
    return this.rows().filter(r => (!d || r.branchId === d) && (!q || r.code.toLowerCase().includes(q) || r.name.toLowerCase().includes(q)));
  });
  teacherChoices = computed(() => this.staff().filter(s => s.status === 'ACTIVE' && (s.role === 'TEACHER' || s.role === 'HOD')));

  ngOnInit(): void {
    this.load();
    this.svc.departments().subscribe(d => this.depts.set(d));
    if (this.canSetup()) this.svc.staff().subscribe({ next: s => this.staff.set(s), error: () => undefined });
  }

  load(): void { this.svc.subjects().subscribe(r => this.rows.set(r)); }

  openForm(s: SubjectView | null): void {
    this.editing.set(s); this.code = s?.code ?? ''; this.name = s?.name ?? ''; this.branchId = s?.branchId ?? ''; this.semester = s?.semester ?? null; this.elective = !!s?.elective;
    this.error.set(''); this.formOpen.set(true);
  }

  save(): void {
    if (!this.code.trim() || !this.name.trim()) { this.error.set('Enter the subject code and name.'); return; }
    this.busy.set(true);
    this.error.set('');
    const body = { code: this.code.trim(), name: this.name.trim(), branchId: this.branchId || null, semester: this.semester, elective: this.elective };
    const e = this.editing();
    (e ? this.svc.updateSubject(e.id, body) : this.svc.createSubject(body)).subscribe({
      next: () => { this.busy.set(false); this.formOpen.set(false); this.toast.success('Saved'); this.load(); this.svc.refreshMe(); },
      error: (er: AppError) => { this.busy.set(false); this.error.set(er.message); },
    });
  }

  openStudents(s: SubjectView): void { this.rolls.set(''); this.skipped.set([]); this.sq.set(''); this.spage.set(0); this.studentsFor.set(s); this.loadStudents(); }

  private loadStudents(): void {
    const s = this.studentsFor();
    if (s) this.svc.subjectStudents(s.id).subscribe({ next: r => this.students.set(r), error: () => this.students.set([]) });
  }

  addRolls(): void {
    const s = this.studentsFor();
    if (!s) return;
    this.busy.set(true);
    this.svc.registerStudents(s.id, this.rolls().split(/[\s,;]+/).map(x => x.trim()).filter(Boolean)).subscribe({
      next: r => { this.busy.set(false); this.skipped.set(r.skipped); this.rolls.set(''); this.toast.success(r.updated === 1 ? '1 student added' : `${r.updated} students added`); this.loadStudents(); this.load(); },
      error: () => this.busy.set(false),
    });
  }

  removeStudent(st: RegisteredStudent): void {
    const s = this.studentsFor();
    if (s) this.svc.unregisterStudent(s.id, st.id).subscribe(() => { this.loadStudents(); this.load(); });
  }

  openTeachers(s: SubjectView): void { this.chosen.set(new Set(s.teachers.map(t => t.memberId))); this.teachersFor.set(s); }

  toggleTeacher(id: string): void {
    const n = new Set(this.chosen());
    if (n.has(id)) n.delete(id); else n.add(id);
    this.chosen.set(n);
  }

  saveTeachers(): void {
    const s = this.teachersFor();
    if (!s) return;
    this.busy.set(true);
    this.svc.setTeachers(s.id, [...this.chosen()]).subscribe({
      next: () => { this.busy.set(false); this.teachersFor.set(null); this.toast.success('Teachers saved'); this.load(); },
      error: () => this.busy.set(false),
    });
  }

  async remove(s: SubjectView): Promise<void> {
    const r = await this.confirm.ask({ title: `Delete ${s.code}?`, message: s.name, confirmText: 'Delete', tone: 'danger' });
    if (r.ok) this.svc.deleteSubject(s.id).subscribe({ next: () => { this.toast.success('Subject deleted'); this.load(); this.svc.refreshMe(); } });
  }
}
