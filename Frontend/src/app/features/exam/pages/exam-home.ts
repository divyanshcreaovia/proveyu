import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ExamService } from '../exam.service';
import { EXAM_ROLES, HomeTodo } from '../exam.models';

interface Step { n: number; title: string; text: string; done: boolean; route?: string; action?: string; progress?: number; }

/** The first page: who you are, what is left to set up (with one button per step), and what each role can do. */
@Component({
  selector: 'pm-exam-home',
  imports: [RouterLink, DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    @if (exam.me(); as m) {
      <div class="pm-card exam-hero p-3 p-md-4 mb-3 d-flex flex-wrap align-items-center gap-3">
        <div class="flex-grow-1">
          <h2 class="h5 fw-bold mb-1">Welcome, {{ m.fullName }}</h2>
          <div class="text-body-secondary small">{{ m.designation || m.roleLabel }}, {{ m.collegeName }}</div>
        </div>
      </div>

      @if (todo(); as t) {
        @if (hasWork()) {
          <div class="pm-card p-3 p-md-4 mb-3" id="today-work">
            <h2 class="h6 fw-bold mb-2">Today's work</h2>
            @for (l of t.late; track l.cycleId) {
              <a [routerLink]="['/exam/cycles', l.cycleId]" class="d-flex align-items-center gap-2 p-2 border border-warning rounded-3 mb-2 text-decoration-none text-body">
                <i class="bi bi-person-plus text-warning"></i><span class="small flex-grow-1"><strong>{{ l.students }}</strong> student{{ l.students === 1 ? '' : 's' }} joined after <strong>{{ l.cycleName }}</strong> was published and are missing from its papers.</span><span class="small text-primary">Add them</span></a>
            }
            @if (t.today.length) {
              <div class="table-responsive mb-2"><table class="table table-sm align-middle small mb-0">
                <thead><tr><th>Paper today</th><th>Time</th><th>Students</th><th></th></tr></thead>
                <tbody>@for (p of t.today; track p.paperId) {
                  <tr><td><strong>{{ p.code }}</strong><span class="text-body-secondary"> · {{ p.subject }} · {{ p.cycleName }}</span></td>
                    <td>{{ p.startsAt | date: 'h:mm a' }} – {{ p.endsAt | date: 'h:mm a' }}</td><td>{{ p.students }}</td>
                    <td><span class="badge" [class.text-bg-success]="p.state === 'LIVE'" [class.text-bg-secondary]="p.state !== 'LIVE'">{{ p.state === 'LIVE' ? 'Running now' : p.state === 'ENDED' ? 'Ended' : 'Later today' }}</span></td></tr>
                }</tbody></table></div>
            }
            <div class="d-flex flex-wrap gap-2">
              @for (mp of t.marksPending; track mp.cycleId) { <a [routerLink]="['/exam/cycles', mp.cycleId]" class="btn btn-sm btn-outline-secondary">{{ mp.papers }} paper{{ mp.papers === 1 ? '' : 's' }} to lock, {{ mp.cycleName }}</a> }
              @if (t.waitingApproval) { <a routerLink="/exam/cycles" class="btn btn-sm btn-outline-secondary">{{ t.waitingApproval }} paper{{ t.waitingApproval === 1 ? '' : 's' }} waiting for approval</a> }
              @if (t.withoutSection) { <a routerLink="/exam/students" class="btn btn-sm btn-outline-secondary">{{ t.withoutSection }} student{{ t.withoutSection === 1 ? '' : 's' }} without a section</a> }
              @if (t.draftRounds) { <a routerLink="/exam/cycles" class="btn btn-sm btn-outline-secondary">{{ t.draftRounds }} round{{ t.draftRounds === 1 ? '' : 's' }} not published yet</a> }
            </div>
          </div>
        }
      }

      @if (m.permissions.setup && (!todo() || !setupDone())) {
        <div class="pm-card p-3 p-md-4 mb-3">
          <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
            <h2 class="h6 fw-bold mb-0">Get your college ready</h2>
            <span class="small text-body-secondary ms-auto">{{ doneCount() }} of {{ steps().length }} done</span>
          </div>
          <div class="progress mb-3" style="height: 6px" role="progressbar" [attr.aria-valuenow]="doneCount()" aria-valuemin="0" [attr.aria-valuemax]="steps().length">
            <div class="progress-bar" [style.width.%]="doneCount() * 100 / steps().length"></div>
          </div>
          <p class="small text-body-secondary">Do these once. After that, planning an exam only takes a few clicks.</p>
          <ol class="list-unstyled mb-0 d-grid gap-2">
            @for (s of steps(); track s.n) {
              <li class="d-flex align-items-center gap-3 p-2 border rounded-3" [class.bg-body-tertiary]="s.done">
                <span class="rounded-circle d-inline-grid flex-shrink-0 fw-bold" style="width: 2rem; height: 2rem; place-items: center"
                      [class.text-bg-success]="s.done" [class.text-bg-secondary]="!s.done">@if (s.done) { <i class="bi bi-check-lg"></i> } @else { {{ s.n }} }</span>
                <div class="flex-grow-1 min-w-0">
                  <div class="fw-semibold small">{{ s.title }}</div>
                  <div class="small text-body-secondary">{{ s.text }}</div>
                  @if (s.progress !== undefined && !s.done) {
                    <div class="progress mt-1" style="height: 4px; max-width: 260px"><div class="progress-bar bg-info" [style.width.%]="s.progress"></div></div>
                  }
                </div>
                @if (s.route) { <a [routerLink]="s.route" class="btn btn-sm" [class.btn-primary]="!s.done" [class.btn-outline-secondary]="s.done">{{ s.done ? 'Review' : s.action }}</a> }
              </li>
            }
            <li class="d-flex align-items-center gap-3 p-2 border border-primary rounded-3">
              <span class="rounded-circle d-inline-grid flex-shrink-0 text-bg-primary" style="width: 2rem; height: 2rem; place-items: center"><i class="bi bi-calendar-check"></i></span>
              <div class="flex-grow-1"><div class="fw-semibold small">Plan an exam round</div>
                <div class="small text-body-secondary">For example "Sessional 1" for every final year student, published to them in one click.</div></div>
              <a routerLink="/exam/cycles" class="btn btn-sm btn-primary">Exam rounds</a>
            </li>
          </ol>
        </div>
      } @else {
        <div class="row g-3 mb-3">
          @for (c of cards(); track c.label) {
            <div class="col-6 col-lg-3"><div class="pm-card p-3 h-100"><div class="text-body-secondary small">{{ c.label }}</div><div class="fs-3 fw-bold">{{ c.value }}</div></div></div>
          }
        </div>
        <div class="pm-card p-3 p-md-4 mb-3">
          <h2 class="h6 fw-bold">Your part</h2>
          <p class="small mb-0">{{ yourPart() }}</p>
        </div>
      }

      <div class="pm-card p-3 p-md-4">
        <h2 class="h6 fw-bold mb-3">Who can do what</h2>
        <div class="row g-2">
          @for (r of roles; track r.role) {
            <div class="col-md-6 col-xl">
              <div class="border rounded-3 p-2 h-100" [class.border-primary]="r.role === m.role">
                <div class="fw-semibold small">{{ r.label }}@if (r.role === m.role) { <span class="badge text-bg-primary ms-1">You</span> }</div>
                <div class="small text-body-secondary">{{ r.can }}</div>
              </div>
            </div>
          }
        </div>
      </div>
    }`,
})
export class ExamHome implements OnInit {
  readonly exam = inject(ExamService);
  todo = signal<HomeTodo | null>(null);
  hasWork = computed(() => { const t = this.todo(); return !!t && (t.today.length + t.marksPending.length + t.late.length + t.waitingApproval + t.withoutSection + t.draftRounds) > 0; });
  setupDone = computed(() => this.steps().length > 0 && this.steps().every(s => s.done));
  ngOnInit(): void { this.exam.todo().subscribe({ next: t => this.todo.set(t), error: () => this.todo.set(null) }); }
  readonly roles = EXAM_ROLES;

  steps = computed<Step[]>(() => {
    const s = this.exam.me()?.setup;
    const m = this.exam.me();
    if (!s || !m) return [];
    const pct = s.students ? Math.round(s.studentsMapped * 100 / s.students) : 0;
    return [
      { n: 1, title: 'Departments', done: s.departments > 0, route: '/exam/departments', action: 'Add departments',
        text: s.departments > 0 ? `${s.departments} departments. The same list as your placement cell's branches.` : 'No departments yet. Add them here (or the placement cell adds them in their Settings: it is one list).' },
      { n: 2, title: 'Create sections', done: s.sections > 0, route: '/exam/sections', action: 'Create sections',
        text: s.sections > 0 ? `${s.sections} sections created.` : 'For each department and batch, add the sections, for example A, B and C.' },
      { n: 3, title: 'Put students in sections', done: s.students > 0 && s.studentsMapped >= s.students, route: '/exam/students', action: 'Open students', progress: pct,
        text: s.students === 0 ? 'No students yet. They come from the placement cell\'s student list.' : `${s.studentsMapped} of ${s.students} students are in a section.` },
      { n: 4, title: 'Add subjects', done: s.subjects > 0, route: '/exam/subjects', action: 'Add subjects',
        text: s.subjects > 0 ? `${s.subjects} subjects added.` : 'The subjects exams are held in, with their code and semester.' },
      { n: 5, title: 'Add your team', done: s.teachers > 0, route: m.permissions.manageStaff ? '/exam/staff' : undefined, action: 'Add staff',
        text: s.teachers > 0 ? `${s.teachers} teachers can sign in.` : m.permissions.manageStaff ? 'Add the coordinator, dean, HODs and teachers. They get their own sign-in.' : 'The examination head adds the teachers.' },
    ];
  });
  doneCount = computed(() => this.steps().filter(s => s.done).length);
  cards = computed(() => {
    const s = this.exam.me()?.setup;
    return s ? [{ label: 'Departments', value: s.departments }, { label: 'Sections', value: s.sections }, { label: 'Subjects', value: s.subjects }, { label: 'Students', value: s.students }] : [];
  });
  yourPart = computed(() => {
    switch (this.exam.me()?.role) {
      case 'DEAN': return 'You see every department, its sections, subjects and staff. Exam plans and results will appear here for your sign-off.';
      case 'HOD': return 'You follow the exams of your own department. Exam plans and results of your department will appear here.';
      case 'TEACHER': return 'You upload papers and enter marks for the subjects you are given. Your subjects are listed under Subjects.';
      default: return '';
    }
  });
}
