import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { Modal } from '../../../shared/ui/modal';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { ProctorLogView } from '../../student/prep/proctor-log';
import { Pager, pageOf } from '../../../shared/ui/pager';
import { ExamMonitor, MonitorRow, PaperResultRow, ProctorLog, QuestionResult, ReviewView } from '../exam.models';

type Filter = 'ALL' | 'WRITING' | 'SUBMITTED' | 'NOT_STARTED' | 'TO_MARK' | 'FLAGGED';

/** One paper on the exam day and after: who is writing, who is absent, extra time, marking the written answers, and locking the marks. */
@Component({
  selector: 'pm-exam-paper',
  imports: [DatePipe, FormsModule, RouterLink, Modal, ProctorLogView, Pager],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    @if (mon(); as m) {
      <a [routerLink]="back()" class="small text-decoration-none"><i class="bi bi-arrow-left me-1"></i>Back to the exam round</a>
      <div class="pm-card p-3 p-md-4 my-2 d-flex flex-wrap align-items-center gap-3">
        <div class="flex-grow-1 min-w-0">
          <h2 class="h5 fw-bold mb-0 text-truncate">{{ m.title }}</h2>
          <div class="small text-body-secondary">{{ m.startsAt | date: 'EEE d MMM, h:mm a' }} – {{ m.endsAt | date: endFormat() }} · <span [class.text-success]="live()" [class.fw-semibold]="live()">{{ live() ? 'Open now' : closed() ? 'Closed' : 'Not started' }}</span></div>
        </div>
        @if (row(); as r) {
          @if (r.locked) { <span class="badge text-bg-dark"><i class="bi bi-lock-fill me-1"></i>Marks locked</span> }
          @if (r.released) { <span class="badge text-bg-success">Results released</span> }
        }
        <button class="btn btn-outline-secondary btn-sm" (click)="refresh()" [disabled]="loading()"><i class="bi bi-arrow-repeat me-1"></i>Refresh</button>
        <button class="btn btn-outline-secondary btn-sm" (click)="download()"><i class="bi bi-download me-1"></i>Marks sheet</button>
      </div>

      <div class="row g-2 mb-3">
        @for (c of cards(); track c.label) {
          <div class="col-6 col-md"><button type="button" class="pm-card p-3 w-100 text-start" [class.border-primary]="filter() === c.filter" (click)="filter.set(c.filter); page.set(0)">
            <div class="small text-body-secondary">{{ c.label }}</div><div class="fs-4 fw-bold">{{ c.value }}</div></button></div>
        }
      </div>

      @if (canRun()) {
        <div class="pm-card p-3 mb-3 d-flex flex-wrap align-items-center gap-2">
          @if (row()?.locked) {
            <i class="bi bi-lock-fill"></i><span class="small flex-grow-1">The marks are locked. {{ row()?.released ? 'The results are released to the students.' : 'You can release the results from the exam round page.' }}</span>
            <button class="btn btn-outline-secondary btn-sm" [disabled]="busy()" (click)="unlock()">Reopen marks</button>
          } @else {
            <i class="bi bi-unlock"></i><span class="small flex-grow-1">{{ lockHint() }}</span>
            <button class="btn btn-primary btn-sm" [disabled]="busy() || !canLock()" (click)="lock()"><i class="bi bi-lock me-1"></i>Lock marks</button>
          }
        </div>
      }

      <div class="d-flex flex-wrap gap-2 align-items-center mb-2">
        <input type="search" class="form-control form-control-sm" style="max-width: 240px" placeholder="Find a student" aria-label="Find a student" [ngModel]="q()" (ngModelChange)="q.set($event); page.set(0)" />
        @for (f of filters; track f.key) { <button class="btn btn-sm" [class.btn-primary]="filter() === f.key" [class.btn-outline-secondary]="filter() !== f.key" (click)="filter.set(f.key); page.set(0)">{{ f.label }}</button> }
        <span class="small text-body-secondary ms-auto">{{ shown().length }} of {{ m.rows.length }}</span>
      </div>
      <div class="table-responsive pm-card">
        <table class="table align-middle small mb-0">
          <thead><tr><th>Roll no</th><th>Student</th><th>Status</th><th class="d-none d-md-table-cell">Answered</th><th>Score</th><th class="d-none d-lg-table-cell">Left the test</th><th class="d-none d-lg-table-cell">Camera / mic</th><th></th></tr></thead>
          <tbody>
            @for (r of pageRows(); track r.studentId) {
              <tr>
                <td class="fw-semibold">{{ r.rollNumber }}</td><td>{{ r.studentName }}@if (r.extraMinutes) { <span class="badge text-bg-light border ms-1">+{{ r.extraMinutes }} min</span> }</td>
                <td><span class="badge" [class.text-bg-success]="r.status === 'SUBMITTED'" [class.text-bg-primary]="r.status === 'IN_PROGRESS'" [class.text-bg-warning]="r.status === 'TIME_UP'" [class.text-bg-secondary]="r.status === 'NOT_STARTED'">{{ statusLabel(r) }}</span>
                  @if (r.autoSubmitReason) { <div class="text-danger">Auto-submitted</div> }</td>
                <td class="d-none d-md-table-cell">@if (r.attemptId) { {{ r.answered }} / {{ r.questions }} } @else { - }</td>
                <td>@if (r.status === 'SUBMITTED' && r.score !== null && r.score !== undefined) { <strong>{{ r.score }}</strong> / {{ r.maxScore }}@if (r.reviewStatus === 'PENDING') { <div class="text-warning-emphasis">to mark</div> } } @else { - }</td>
                <td class="d-none d-lg-table-cell" [class.text-danger]="r.tabSwitches > 0">{{ r.tabSwitches }}</td>
                <td class="d-none d-lg-table-cell" [class.text-danger]="r.aiWarnings > 0">{{ r.aiWarnings }}</td>
                <td class="text-end text-nowrap">
                  @if (canRun() && r.status === 'NOT_STARTED' && !closed()) { <button class="btn btn-sm btn-outline-danger me-1" (click)="removeStudent(r)" [attr.aria-label]="'Take ' + r.studentName + ' off this paper'">Remove</button> }
                  @if (canRun() && r.attemptId && (r.status === 'IN_PROGRESS' || r.status === 'TIME_UP')) { <button class="btn btn-sm btn-outline-primary me-1" (click)="openExtend(r)">Extra time</button> }
                  @if (canRun() && r.attemptId && r.status === 'SUBMITTED' && !locked()) { <button class="btn btn-sm btn-outline-primary me-1" data-reopen (click)="openReopen(r)" title="Let the student continue, with their answers kept">Open again</button> }
                  @if (canRun() && r.status !== 'SUBMITTED' && !closed()) { <button class="btn btn-sm btn-outline-secondary me-1" data-check (click)="openCheck(r)" title="Ask the invigilator of the lab to look at this student"><i class="bi bi-person-exclamation"></i> Check</button> }
                  @if (r.status === 'SUBMITTED') { <button class="btn btn-sm me-1" [class.btn-warning]="canMark() && r.reviewStatus === 'PENDING'" [class.btn-outline-secondary]="!canMark() || r.reviewStatus !== 'PENDING'" (click)="openReview(r)">{{ canMark() && r.reviewStatus === 'PENDING' ? 'Mark' : 'Answers' }}</button> }
                  @if (r.attemptId && (r.tabSwitches > 0 || r.aiWarnings > 0)) { <button class="btn btn-sm btn-outline-secondary" (click)="openLog(r)" aria-label="Proctoring log"><i class="bi bi-shield-exclamation"></i></button> }
                </td>
              </tr>
            } @empty { <tr><td colspan="8" class="text-center text-body-secondary py-4">No students match.</td></tr> }
          </tbody>
        </table>
      </div>
      <pm-pager [total]="shown().length" [(page)]="page" [(size)]="size" [sizes]="[25, 50, 100]" />
      <p class="small text-body-secondary mt-2 mb-0"><i class="bi bi-info-circle me-1"></i>{{ closed() ? 'Students who never started are absent.' : 'This page updates by itself while the exam is on.' }}</p>
    } @else { <div class="text-center py-5"><span class="spinner-border"></span></div> }

    <pm-modal [open]="!!extendFor()" [title]="(reopening() ? 'Open the attempt again for ' : 'Extra time for ') + (extendFor()?.studentName ?? '')" (closed)="extendFor.set(null)">
      <p class="small text-body-secondary">{{ reopening() ? 'The paper closed too early (the computer crashed, the power went, or it was submitted by mistake). The answers already given are kept and the clock starts again with the minutes you choose.' : 'The student gets the extra minutes on top of their time, also after the exam window.' }}</p>
      <div class="d-flex flex-wrap gap-2">@for (n of [5, 10, 15, 30, 60]; track n) { <button class="btn btn-sm" [class.btn-primary]="minutes() === n" [class.btn-outline-secondary]="minutes() !== n" (click)="minutes.set(n)">{{ n }} min</button> }</div>
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="extendFor.set(null)">Cancel</button><button class="btn btn-primary btn-sm" id="ex-go" [disabled]="busy()" (click)="extend()">{{ reopening() ? 'Open again with ' + minutes() + ' minutes' : 'Give ' + minutes() + ' minutes' }}</button></div>
    </pm-modal>

    <pm-modal [open]="!!checkFor()" [title]="'Ask an invigilator to check ' + (checkFor()?.studentName ?? '')" (closed)="checkFor.set(null)">
      <p class="small text-body-secondary">Whoever is on duty in this student's lab gets a message with the seat and your note, and can go and look.</p>
      <textarea id="ck-note" class="form-control form-control-sm" rows="3" maxlength="500" placeholder="For example: camera shows two faces" [ngModel]="checkNote()" (ngModelChange)="checkNote.set($event)"></textarea>
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="checkFor.set(null)">Cancel</button><button class="btn btn-primary btn-sm" id="ck-go" [disabled]="busy()" (click)="check()">Send</button></div>
    </pm-modal>

    <pm-modal [open]="!!review()" [title]="(review()?.studentName ?? '') + (review()?.rollNumber ? ' · ' + review()?.rollNumber : '')" variant="drawer" (closed)="review.set(null)">
      @if (review(); as v) {
        <div class="small text-body-secondary mb-3">Score {{ v.result.score }} / {{ v.result.maxScore }}. @if (locked()) { <strong>The marks are locked.</strong> } @else if (!canMark()) { You can read the answers here. } @else { Give marks to each written answer. }</div>
        @for (q of textQuestions(); track q.id) {
          <div class="border rounded-3 p-3 mb-3">
            <div class="fw-semibold small mb-1">{{ q.text }}</div>
            <div class="small p-2 bg-body-tertiary rounded-2 mb-2" style="white-space: pre-wrap">{{ q.answerText || '(no answer)' }}</div>
            <div class="d-flex align-items-center gap-2 small">
              <label [attr.for]="'mk-' + q.id" class="mb-0">Marks</label>
              <input [id]="'mk-' + q.id" type="number" min="0" [max]="q.marks" step="0.5" class="form-control form-control-sm" style="width: 6rem" [disabled]="locked() || !canMark()" [ngModel]="given()[q.id]" (ngModelChange)="setMark(q.id, $event)" />
              <span class="text-body-secondary">out of {{ q.marks }}</span>@if (q.pendingReview) { <span class="badge text-bg-warning ms-auto">to mark</span> }
            </div>
          </div>
        } @empty { <p class="small text-body-secondary">This paper has no written questions. Choice questions are marked by the system.</p> }
        <div class="small text-body-secondary">Choice questions: {{ choiceScore() }} marks from {{ choiceCount() }} question{{ choiceCount() === 1 ? '' : 's' }}, marked by the system.</div>
      }
      <div pmFooter>
        <button class="btn btn-outline-secondary btn-sm" (click)="review.set(null)">Close</button>
        @if (canMark() && !locked() && textQuestions().length) { <button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="saveMarks()">Save marks</button> }
      </div>
    </pm-modal>

    <pm-modal [open]="!!log()" title="Proctoring log" (closed)="log.set(null)">
      @if (log(); as l) {
        <p class="small mb-2">Left the test {{ tabEvents() }} time{{ tabEvents() === 1 ? '' : 's' }} (limit before auto-submit: {{ l.maxWarnings }}). Camera / microphone events: {{ l.aiWarnings ?? 0 }}.</p>
        <pm-proctor-log [log]="l" [image]="shot" [subject]="logFor()" />
      }
      <div pmFooter><button class="btn btn-primary btn-sm" (click)="log.set(null)">Close</button></div>
    </pm-modal>`,
})
export class ExamPaper implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  private destroyRef = inject(DestroyRef);
  id = input.required<string>();
  readonly filters: { key: Filter; label: string }[] = [{ key: 'ALL', label: 'All' }, { key: 'WRITING', label: 'Writing' }, { key: 'SUBMITTED', label: 'Submitted' }, { key: 'NOT_STARTED', label: 'Not started' }, { key: 'TO_MARK', label: 'To mark' }, { key: 'FLAGGED', label: 'Flagged' }];
  mon = signal<ExamMonitor | null>(null);
  row = signal<PaperResultRow | null>(null);
  cycleId = signal('');
  loading = signal(false);
  busy = signal(false);
  filter = signal<Filter>('ALL');
  q = signal('');
  /** The table shows one page at a time: a paper can be given to a whole year (1000+ students). */
  page = signal(0);
  size = signal(50);
  extendFor = signal<MonitorRow | null>(null);
  minutes = signal(10);
  review = signal<ReviewView | null>(null);
  given = signal<Record<string, number | null>>({});
  log = signal<ProctorLog | null>(null);
  /** Whose log is open, and the loader of its camera snapshots. */
  logFor = signal('The student');
  logAttempt = '';
  readonly shot = (eventId: string) => this.svc.proctorScreenshotUrl(this.id(), this.logAttempt, eventId);
  private now = signal(Date.now());
  canRun = computed(() => !!this.svc.me()?.permissions.runExams);
  canMark = computed(() => this.canRun() || this.svc.me()?.role === 'TEACHER');
  locked = computed(() => !!this.row()?.locked);
  back = computed(() => this.cycleId() ? ['/exam/cycles', this.cycleId()] : ['/exam/cycles']);
  live = computed(() => { const m = this.mon(); return !!m?.startsAt && this.now() >= new Date(m.startsAt).getTime() && (!m.endsAt || this.now() < new Date(m.endsAt).getTime()); });
  closed = computed(() => { const m = this.mon(); return !!m?.endsAt && this.now() >= new Date(m.endsAt).getTime(); });

  cards = computed(() => {
    const m = this.mon();
    return m ? [{ label: 'Given to', value: m.eligible, filter: 'ALL' as Filter }, { label: this.closed() ? 'Absent' : 'Not started', value: m.notStarted, filter: 'NOT_STARTED' as Filter },
      { label: 'Writing', value: m.inProgress, filter: 'WRITING' as Filter }, { label: 'Submitted', value: m.submitted, filter: 'SUBMITTED' as Filter }, { label: 'To mark', value: m.pendingReview, filter: 'TO_MARK' as Filter }] : [];
  });

  shown = computed(() => {
    const q = this.q().trim().toLowerCase(), f = this.filter();
    return (this.mon()?.rows ?? []).filter(r => (!q || (r.studentName + ' ' + (r.rollNumber ?? '')).toLowerCase().includes(q)) && (f === 'ALL' || (f === 'WRITING' && (r.status === 'IN_PROGRESS' || r.status === 'TIME_UP'))
      || (f === 'SUBMITTED' && r.status === 'SUBMITTED') || (f === 'NOT_STARTED' && r.status === 'NOT_STARTED') || (f === 'TO_MARK' && r.reviewStatus === 'PENDING') || (f === 'FLAGGED' && (r.tabSwitches > 0 || r.aiWarnings > 0 || !!r.autoSubmitReason))));
  });

  pageRows = computed(() => pageOf(this.shown(), this.page(), this.size()));

  /** The marks can be locked: the window has ended, nobody is writing and every written answer is marked. */
  canLock = computed(() => { const m = this.mon(); return !!m && this.closed() && m.inProgress === 0 && m.pendingReview === 0; });

  /** What to tell the person about locking: why they cannot yet, or that everything is ready. */
  lockHint = computed(() => {
    const m = this.mon();
    if (!m) return '';
    if (!this.closed()) return 'You can lock the marks after the exam window ends.';
    if (m.inProgress > 0) return `${m.inProgress} student${m.inProgress === 1 ? ' is' : 's are'} still writing.`;
    if (m.pendingReview > 0) return `${m.pendingReview} written answer${m.pendingReview === 1 ? ' is' : 's are'} not marked yet.`;
    return 'Everything is marked. Lock the marks, then release the results from the exam round page.';
  });

  textQuestions = computed<QuestionResult[]>(() => this.review()?.result.questions.filter(q => q.type === 'TEXT') ?? []);
  choiceCount = computed(() => (this.review()?.result.questions.filter(q => q.type !== 'TEXT').length ?? 0));
  choiceScore = computed(() => (this.review()?.result.questions.filter(q => q.type !== 'TEXT').reduce((s, q) => s + Number(q.marksAwarded), 0) ?? 0));
  tabEvents = computed(() => (this.log()?.events.filter(e => !e.ai).length ?? 0));

  ngOnInit(): void {
    this.refresh();
    const clock = setInterval(() => this.now.set(Date.now()), 1000);
    // live exam: the page follows the exam by itself, only while it is open on screen and the exam is on
    const poll = setInterval(() => { if (document.visibilityState === 'visible' && (this.live() || (this.mon()?.inProgress ?? 0) > 0)) this.refresh(true); }, 20000);
    this.destroyRef.onDestroy(() => { clearInterval(clock); clearInterval(poll); });
  }

  refresh(quiet = false): void {
    if (!quiet) this.loading.set(true);
    this.svc.monitor(this.id()).subscribe({ next: m => { this.mon.set(m); this.loading.set(false); this.loadRow(); }, error: () => this.loading.set(false) });
  }

  /** The lock / release state of this paper (from the exam round's results list). */
  private loadRow(): void {
    const c = this.cycleId();
    const find = (id: string) => this.svc.results(id).subscribe(rs => { const r = rs.find(x => x.paperId === this.id()); if (r) this.row.set(r); });
    if (c) { find(c); return; }
    this.svc.cycles().subscribe(cs => { for (const cy of cs.filter(x => x.status === 'PUBLISHED')) this.svc.results(cy.id).subscribe(rs => { const r = rs.find(x => x.paperId === this.id()); if (r) { this.cycleId.set(cy.id); this.row.set(r); } }); });
  }

  statusLabel(r: MonitorRow): string {
    return r.status === 'NOT_STARTED' ? (this.closed() ? 'Absent' : 'Not started') : r.status === 'IN_PROGRESS' ? 'Writing' : r.status === 'TIME_UP' ? 'Time up' : 'Submitted';
  }

  /** The end time shows its day too when the window closes on another day than it opens. */
  endFormat(): string {
    const m = this.mon();
    return m?.startsAt && m.endsAt && new Date(m.startsAt).toDateString() !== new Date(m.endsAt).toDateString() ? 'EEE d MMM, h:mm a' : 'h:mm a';
  }

  eventLabel(kind: string): string {
    const map: Record<string, string> = { TAB_HIDDEN: 'Switched tab or app', WINDOW_BLUR: 'Another window took the focus', SHARE_STOPPED: 'Stopped sharing the screen', FULLSCREEN_EXIT: 'Left full screen',
      NO_FACE: 'No face in the camera', MULTIPLE_FACES: 'More than one face', LOOKING_AWAY: 'Looking away', VOICE: 'Someone was speaking' };
    return map[kind] ?? kind.replaceAll('_', ' ').toLowerCase();
  }

  download(): void { this.svc.downloadMarks(this.id(), 'marks-' + (this.mon()?.title ?? 'paper').replace(/[^\w-]+/g, '-')); }

  // ---- extra time
  reopening = signal(false);
  checkFor = signal<MonitorRow | null>(null);
  checkNote = signal('');
  openExtend(r: MonitorRow): void { this.reopening.set(false); this.minutes.set(10); this.extendFor.set(r); }
  openReopen(r: MonitorRow): void { this.reopening.set(true); this.minutes.set(15); this.extendFor.set(r); }
  openCheck(r: MonitorRow): void { this.checkNote.set(''); this.checkFor.set(r); }

  check(): void {
    const r = this.checkFor(); if (!r) return;
    this.busy.set(true);
    this.svc.askToCheck(this.id(), r.studentId, this.checkNote().trim()).subscribe({
      next: x => { this.busy.set(false); this.checkFor.set(null); this.toast.success(`${x.recipients} invigilator${x.recipients === 1 ? '' : 's'} asked to check ${r.studentName}`); },
      error: () => this.busy.set(false),
    });
  }

  extend(): void {
    const r = this.extendFor();
    if (!r?.attemptId) return;
    this.busy.set(true);
    const reopen = this.reopening();
    (reopen ? this.svc.reopenAttempt(this.id(), r.attemptId, this.minutes()) : this.svc.extend(this.id(), r.attemptId, this.minutes())).subscribe({
      next: () => { this.busy.set(false); this.extendFor.set(null); this.toast.success(reopen ? `${r.studentName} can continue, with ${this.minutes()} minutes` : `${this.minutes()} minutes added for ${r.studentName}`); this.refresh(true); },
      error: () => this.busy.set(false),
    });
  }

  // ---- marking
  openReview(r: MonitorRow): void {
    if (!r.attemptId) return;
    this.svc.review(this.id(), r.attemptId).subscribe(v => { this.given.set(Object.fromEntries(v.result.questions.filter(q => q.type === 'TEXT').map(q => [q.id, q.pendingReview ? null : Number(q.marksAwarded)]))); this.review.set(v); });
  }

  setMark(id: string, v: number | null): void { this.given.update(g => ({ ...g, [id]: v === null || (v as unknown) === '' ? null : Number(v) })); }

  saveMarks(): void {
    const v = this.review();
    if (!v) return;
    const marks: Record<string, number> = {};
    for (const q of this.textQuestions()) {
      const m = this.given()[q.id];
      if (m === null || m === undefined) continue;
      if (m < 0 || m > q.marks) { this.toast.error(`Marks for a question must be between 0 and ${q.marks}.`); return; }
      marks[q.id] = m;
    }
    if (!Object.keys(marks).length) { this.toast.error('Enter the marks first.'); return; }
    this.busy.set(true);
    this.svc.mark(this.id(), v.attemptId, marks).subscribe({
      next: nv => { this.busy.set(false); this.review.set(nv); this.toast.success('Marks saved'); this.refresh(true); },
      error: (e: AppError) => { this.busy.set(false); this.toast.error(e.message); },
    });
  }

  // ---- lock
  async lock(): Promise<void> {
    const r = await this.confirm.ask({ title: 'Lock the marks?', message: 'Nobody can change a mark after this, until you reopen them. You release the results afterwards.', confirmText: 'Lock marks', tone: 'primary' });
    if (!r.ok) return;
    this.busy.set(true);
    this.svc.lock(this.id()).subscribe({ next: row => { this.busy.set(false); this.row.set(row); this.toast.success('Marks locked'); }, error: () => this.busy.set(false) });
  }

  async unlock(): Promise<void> {
    const r = await this.confirm.ask({ title: 'Reopen the marks?', message: 'The results are hidden from the students again while you change marks.', confirmText: 'Reopen', tone: 'danger' });
    if (!r.ok) return;
    this.busy.set(true);
    this.svc.unlock(this.id()).subscribe({ next: row => { this.busy.set(false); this.row.set(row); this.toast.success('Marks reopened'); }, error: () => this.busy.set(false) });
  }

  /** Takes a student who has not started off this paper (wrong audience, a student who left the course). */
  async removeStudent(r: MonitorRow): Promise<void> {
    const c = await this.confirm.ask({ title: `Take ${r.studentName} off this paper?`, message: 'The student no longer sees this exam. You can add the student again from the exam round page.', confirmText: 'Remove', tone: 'danger' });
    if (!c.ok) return;
    this.busy.set(true);
    this.svc.removeStudentFromPaper(this.id(), r.studentId).subscribe({
      next: () => { this.busy.set(false); this.toast.success(`${r.studentName} removed from this paper`); this.refresh(true); },
      error: () => this.busy.set(false),
    });
  }

  openLog(r: MonitorRow): void {
    if (!r.attemptId) return;
    this.logAttempt = r.attemptId; this.logFor.set(r.studentName || 'The student');
    this.svc.proctorLog(this.id(), r.attemptId).subscribe(l => this.log.set(l));
  }
}
