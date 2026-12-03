import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { ClassRow, StaffRow } from '../exam.models';

/** Classes (a section of a department and batch) and their class teachers. The class teacher registers the class for the electives. */
@Component({
  selector: 'pm-exam-classes',
  imports: [RouterLink, FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <p class="small text-body-secondary">A class is a section of a department and batch. Its <strong>class teacher</strong> knows which student took which elective subject, and registers them. The
      teacher of a subject keeps that subject's list.@if (canSetup()) { Choose each class teacher here. }</p>
    <div class="table-responsive pm-card">
      <table class="table align-middle small mb-0">
        <thead><tr><th>Class</th><th>Students</th><th>Class teacher</th><th></th></tr></thead>
        <tbody>
          @for (c of rows(); track c.sectionId) {
            <tr>
              <td><strong>{{ c.branchCode }} · {{ c.batchYear }}</strong> · Section {{ c.name }}</td>
              <td>{{ c.students }}</td>
              <td>
                @if (canSetup()) {
                  <select class="form-select form-select-sm" style="max-width: 240px" [attr.aria-label]="'Class teacher of ' + c.branchCode + ' ' + c.batchYear + ' ' + c.name" [ngModel]="c.classTeacherId ?? ''" (ngModelChange)="choose(c, $event)">
                    <option value="">Not chosen</option>@for (t of teachers(); track t.memberId) { <option [value]="t.memberId">{{ t.fullName }}</option> }</select>
                } @else { {{ c.classTeacherName ?? 'Not chosen' }} }
              </td>
              <td class="text-end"><a [routerLink]="['/exam/classes', c.sectionId]" class="btn btn-sm btn-outline-primary">Electives</a></td>
            </tr>
          } @empty { <tr><td colspan="4" class="text-center text-body-secondary py-4">{{ loaded() ? (isTeacher() ? 'You are not the class teacher of any class.' : 'No classes yet. Create sections first.') : 'Loading…' }}</td></tr> }
        </tbody>
      </table>
    </div>`,
})
export class ExamClasses implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  rows = signal<ClassRow[]>([]);
  staff = signal<StaffRow[]>([]);
  loaded = signal(false);
  canSetup = computed(() => !!this.svc.me()?.permissions.setup);
  isTeacher = computed(() => this.svc.me()?.role === 'TEACHER');
  teachers = computed(() => this.staff().filter(s => s.status === 'ACTIVE' && (s.role === 'TEACHER' || s.role === 'HOD')));

  ngOnInit(): void {
    this.load();
    if (this.canSetup()) this.svc.staff().subscribe({ next: s => this.staff.set(s), error: () => undefined });
  }

  load(): void { this.svc.classes().subscribe({ next: r => { this.rows.set(r); this.loaded.set(true); }, error: () => this.loaded.set(true) }); }

  choose(c: ClassRow, memberId: string): void {
    this.svc.setClassTeacher(c.sectionId, memberId || null).subscribe({ next: () => { this.toast.success('Class teacher saved'); this.load(); this.svc.refreshMe(); }, error: () => this.load() });
  }
}
