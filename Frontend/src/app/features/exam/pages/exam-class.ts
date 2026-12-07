import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { ClassRegistration, ClassRow, SubjectView } from '../exam.models';

/** One class and one elective: tick the students of the class who took it, and save. */
@Component({
  selector: 'pm-exam-class',
  imports: [RouterLink, FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <a routerLink="/exam/sections" class="small text-decoration-none"><i class="bi bi-arrow-left me-1"></i>All sections</a>
    <div class="pm-card p-3 p-md-4 my-2">
      <h2 class="h5 fw-bold mb-1">{{ klass() ? klass()!.branchCode + ' · ' + klass()!.batchYear + ' · Section ' + klass()!.name : 'Class' }}</h2>
      <div class="small text-body-secondary mb-3">Choose an elective subject, then tick the students of this class who took it.</div>
      <div class="row g-2 align-items-end">
        <div class="col-md-6"><label class="form-label small fw-semibold" for="cl-subject">Elective subject</label>
          <select id="cl-subject" class="form-select" [ngModel]="subjectId()" (ngModelChange)="pick($event)">
            <option value="">Choose a subject</option>@for (s of electives(); track s.id) { <option [value]="s.id">{{ s.code }} · {{ s.name }}</option> }</select>
          @if (loaded() && !electives().length) { <div class="form-text">No elective subjects yet. The examination head marks a subject as an elective under Subjects.</div> }</div>
      </div>
    </div>
    @if (reg(); as r) {
      <div class="pm-card p-3 p-md-4">
        <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
          <strong class="small">{{ ticked().size }} of {{ r.students.length }} students took {{ r.subjectCode }}</strong>
          <button class="btn btn-link btn-sm p-0" (click)="all(true)">Select all</button><button class="btn btn-link btn-sm p-0" (click)="all(false)">Clear</button>
          <button class="btn btn-primary btn-sm ms-auto" [disabled]="busy() || !changed()" (click)="save()">@if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> }Save</button>
        </div>
        <div class="table-responsive"><table class="table table-sm align-middle small mb-0">
          <thead><tr><th style="width: 2rem"></th><th>Roll no</th><th>Student</th></tr></thead>
          <tbody>@for (s of r.students; track s.studentId) {
            <tr><td><input type="checkbox" class="form-check-input" [attr.aria-label]="'Took ' + r.subjectCode + ': ' + s.name" [checked]="ticked().has(s.studentId)" (change)="toggle(s.studentId)" /></td><td class="fw-semibold">{{ s.rollNumber }}</td><td>{{ s.name }}</td></tr>
          } @empty { <tr><td colspan="3" class="text-center text-body-secondary py-3">No students in this class yet.</td></tr> }</tbody></table></div>
      </div>
    }`,
})
export class ExamClass implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  sectionId = input.required<string>();
  klass = signal<ClassRow | null>(null);
  subjects = signal<SubjectView[]>([]);
  loaded = signal(false);
  subjectId = signal('');
  reg = signal<ClassRegistration | null>(null);
  ticked = signal<Set<string>>(new Set());
  private saved = signal<Set<string>>(new Set());
  busy = signal(false);
  electives = computed(() => this.subjects().filter(s => s.elective && (!s.branchId || !this.klass() || s.branchId === this.klass()!.branchId)));
  changed = computed(() => { const a = this.ticked(), b = this.saved(); return a.size !== b.size || [...a].some(x => !b.has(x)); });

  ngOnInit(): void {
    this.svc.classes().subscribe(cs => this.klass.set(cs.find(c => c.sectionId === this.sectionId()) ?? null));
    this.svc.subjects().subscribe({ next: s => { this.subjects.set(s); this.loaded.set(true); }, error: () => this.loaded.set(true) });
  }

  pick(id: string): void {
    this.subjectId.set(id);
    this.reg.set(null);
    if (id) this.svc.classRegistration(id, this.sectionId()).subscribe(r => this.show(r));
  }

  private show(r: ClassRegistration): void {
    this.reg.set(r);
    const t = new Set(r.students.filter(s => s.registered).map(s => s.studentId));
    this.ticked.set(t);
    this.saved.set(new Set(t));
  }

  toggle(id: string): void { const n = new Set(this.ticked()); if (n.has(id)) n.delete(id); else n.add(id); this.ticked.set(n); }
  all(on: boolean): void { this.ticked.set(new Set(on ? (this.reg()?.students ?? []).map(s => s.studentId) : [])); }

  save(): void {
    this.busy.set(true);
    this.svc.setClassRegistration(this.subjectId(), this.sectionId(), [...this.ticked()]).subscribe({
      next: r => { this.busy.set(false); this.show(r); this.toast.success('Saved'); },
      error: () => this.busy.set(false),
    });
  }
}
