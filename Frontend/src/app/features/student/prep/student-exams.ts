import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FULL_PROCTORING, PrepService, StudentExam, StudentNotice, TestCard } from '../services/prep.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { EmptyState, Skeleton } from '../../../shared/ui/states';
import { enterFullscreen, exitFullscreen } from '../../../shared/fullscreen';
import { ScreenProctor, SHARE_PROBLEM_TEXT, ShareProblem } from './screen-proctor';
import { ToastService } from '../../../core/services/toast.service';
import { CameraProctor } from './camera-proctor';
import { ProctorPrecheck } from './proctor-precheck';

type Status = 'LIVE' | 'UPCOMING' | 'DONE';

/**
 * Examinations: the exams of the examination department given to this student (a published exam round). The test itself is the proctored engine, started
 * exactly like a placement test: the camera / microphone check, the screen share and full screen only when the examination department switched them on.
 */
@Component({
  selector: 'pm-student-exams',
  imports: [DatePipe, RouterLink, EmptyState, Skeleton, ProctorPrecheck],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../student-pages.scss',
  template: `
    <section class="st-card p-3 p-md-4 mb-3">
      <span class="prep-eyebrow"><i class="bi bi-mortarboard" aria-hidden="true"></i>Examinations</span>
      <h2 class="h5 st-h mb-1">Your exams</h2>
      <p class="small st-muted mb-0">Exams set by your college's examination department. Each opens at its start time, can be taken once, and closes at its end time.
        @if (!desktop) { <strong class="d-block mt-1">Some exams need a laptop or desktop computer.</strong> }</p>
    </section>

    @if (notices().length) {
      <section class="st-card p-3 mb-3" aria-label="Notices">
        <h3 class="h6 st-h mb-2"><i class="bi bi-megaphone me-1"></i>Notices from the examination department @if (unread()) { <span class="badge text-bg-danger ms-1">{{ unread() }} new</span> }</h3>
        <div class="d-grid gap-2">
          @for (n of shownNotices(); track n.id) {
            <article class="border rounded-3 p-2" [class.border-primary]="!n.read">
              <button type="button" class="btn btn-link text-start p-0 w-100 text-decoration-none d-flex align-items-start gap-2" (click)="toggleNotice(n)" [attr.aria-expanded]="openId() === n.id">
                @if (!n.read) { <span class="badge rounded-pill text-bg-primary mt-1">New</span> }
                <span class="flex-grow-1"><span class="fw-semibold d-block">{{ n.title }}</span><span class="small st-muted">{{ n.createdAt | date: 'd MMM, h:mm a' }} · {{ n.from }}@if (n.files.length) { · <i class="bi bi-paperclip"></i> {{ n.files.length }} }</span></span>
                <i class="bi" [class.bi-chevron-down]="openId() !== n.id" [class.bi-chevron-up]="openId() === n.id"></i>
              </button>
              @if (openId() === n.id) {
                <p class="small mt-2 mb-2" style="white-space: pre-wrap">{{ n.body }}</p>
                @if (n.files.length) { <div class="d-flex flex-wrap gap-2">@for (f of n.files; track f.id) { <button type="button" class="btn btn-sm btn-outline-secondary" (click)="openFile(n, f.id, f.name)"><i class="bi bi-download me-1"></i>{{ f.name }}</button> }</div> }
              }
            </article>
          }
        </div>
        @if (notices().length > 3) { <button class="btn btn-link btn-sm p-0 mt-2" (click)="allNotices.set(!allNotices())">{{ allNotices() ? 'Show fewer' : 'Show all ' + notices().length + ' notices' }}</button> }
      </section>
    }

    @if (loading()) { <pm-skeleton [rows]="4" /> }
    @else if (!exams().length) { <pm-empty-state icon="bi-mortarboard" title="No exams yet" text="When your examination department publishes an exam round for you, the time-table appears here." /> }
    @else {
      @for (g of groups(); track g.key) {
        @if (g.items.length) {
          <h3 class="h6 st-h mt-3 mb-2">{{ g.label }} <span class="badge text-bg-light border ms-1">{{ g.items.length }}</span></h3>
          <div class="d-grid gap-2">
            @for (e of g.items; track e.paperId) {
              <article class="st-card p-3" [class.border-success]="g.key === 'LIVE'">
                <div class="d-flex flex-wrap align-items-start gap-3">
                  <div class="flex-grow-1 min-w-0">
                    <div class="small st-muted">{{ e.cycleName }} · {{ e.kindLabel }}</div>
                    <div class="fw-bold">{{ e.subjectCode }} · {{ e.subjectName }}</div>
                    <div class="small mt-1"><i class="bi bi-calendar-event me-1"></i>{{ e.card.startsAt | date: 'EEE d MMM, h:mm a' }} – {{ e.card.endsAt | date: endFormat(e.card.startsAt, e.card.endsAt) }}</div>
                    <div class="small st-muted"><i class="bi bi-clock me-1"></i>{{ e.card.durationMinutes }} minutes · {{ e.card.questionCount }} questions · {{ e.card.totalMarks }} marks</div>
                    <div class="small st-muted"><i class="bi bi-shield-check me-1"></i>{{ watched(e.card) }}</div>
                    @if (e.seatLab) { <div class="small mt-1"><span class="badge text-bg-success"><i class="bi bi-pc-display me-1"></i>{{ e.seatLab }} · Seat {{ e.seatNo }}</span></div> }
                  </div>
                  <div class="text-end">
                    @switch (g.key) {
                      @case ('LIVE') {
                        @if (e.card.inProgressAttemptId) { <button class="btn btn-success" (click)="open(e.card, true)"><i class="bi bi-play-fill me-1"></i>Resume exam</button> }
                        @else { <button class="btn btn-success" [disabled]="starting()" (click)="open(e.card, false)"><i class="bi bi-play-fill me-1"></i>Start exam</button> }
                        <div class="small st-muted mt-1">Closes {{ e.card.endsAt | date: endFormat(e.card.startsAt, e.card.endsAt) }}</div>
                        <button type="button" class="btn btn-sm btn-outline-secondary mt-1" (click)="hallTicket(e.cycleId)"><i class="bi bi-ticket-perforated me-1"></i>Hall ticket</button>
                      }
                      @case ('UPCOMING') { <span class="badge text-bg-secondary">{{ opensIn(e.card) }}</span>
                        <div class="mt-1"><button type="button" class="btn btn-sm btn-outline-secondary" (click)="hallTicket(e.cycleId)"><i class="bi bi-ticket-perforated me-1"></i>Hall ticket</button></div> }
                      @default {
                        @if (e.card.lastAttemptId) {
                          @if (e.card.resultsReleased !== false && e.card.bestScore !== null && e.card.bestScore !== undefined) {
                            <div class="fw-bold fs-5">{{ e.card.bestScore }} <span class="small st-muted fw-normal">/ {{ e.card.totalMarks }}@if (e.card.bestPercent !== null && e.card.bestPercent !== undefined) { · {{ e.card.bestPercent }}% }</span></div>
                          }
                          <a class="btn btn-sm btn-outline-secondary" [routerLink]="['/student/prep/result', e.card.lastAttemptId]">{{ e.card.resultsReleased === false ? 'Submitted' : 'View result' }}</a>
                          @if (e.card.resultsReleased === false) { <div class="small st-muted mt-1">Results are announced by the examination department</div> }
                        } @else { <span class="badge text-bg-light border">Absent</span> }
                      }
                    }
                  </div>
                </div>
              </article>
            }
          </div>
        }
      }
    }
    @if (precheck()) { <pm-proctor-precheck [startLabel]="precheckLabel()" (confirmed)="precheckDone(true)" (cancelled)="precheckDone(false)" /> }`,
})
export class StudentExams implements OnInit {
  hallTicket(cycleId: string): void { this.prep.hallTicket(cycleId).subscribe(); }
  /** The end time shows its day too when the window closes on another day than it opens (else "12:21 AM" looks like it is already over). */
  endFormat(start: string | null | undefined, end: string | null | undefined): string {
    return start && end && new Date(start).toDateString() !== new Date(end).toDateString() ? 'EEE d MMM, h:mm a' : 'h:mm a';
  }
  endFormatOptions(start: string | null | undefined, end: string | null | undefined): Intl.DateTimeFormatOptions {
    return start && end && new Date(start).toDateString() !== new Date(end).toDateString()
      ? { weekday: 'short', day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' } : { hour: 'numeric', minute: '2-digit' };
  }

  private prep = inject(PrepService);
  private router = inject(Router);
  private confirm = inject(ConfirmService);
  private screen = inject(ScreenProctor);
  private toast = inject(ToastService);
  private camera = inject(CameraProctor);
  private destroyRef = inject(DestroyRef);
  readonly desktop = ScreenProctor.supported();
  loading = signal(true);
  starting = signal(false);
  exams = signal<StudentExam[]>([]);
  notices = signal<StudentNotice[]>([]);
  allNotices = signal(false);
  openId = signal('');
  unread = computed(() => this.notices().filter(n => !n.read).length);
  shownNotices = computed(() => this.allNotices() ? this.notices() : this.notices().slice(0, 3));
  precheck = signal(false);
  precheckLabel = signal('Share screen and start');
  private precheckAnswer: ((ok: boolean) => void) | null = null;
  /** Ticks every second, so an exam opens and closes on time without a reload. */
  private now = signal(Date.now());

  groups = computed(() => {
    const by: Record<Status, StudentExam[]> = { LIVE: [], UPCOMING: [], DONE: [] };
    for (const e of this.exams()) by[this.statusOf(e.card)].push(e);
    by.DONE.sort((a, b) => new Date(b.card.endsAt ?? 0).getTime() - new Date(a.card.endsAt ?? 0).getTime());
    return [{ key: 'LIVE' as const, label: 'Open now', items: by.LIVE }, { key: 'UPCOMING' as const, label: 'Upcoming', items: by.UPCOMING }, { key: 'DONE' as const, label: 'Completed', items: by.DONE }];
  });

  ngOnInit(): void {
    this.reload();
    let last = Date.now();
    const timer = setInterval(() => {
      this.now.set(Date.now());
      const crossed = this.exams().some(e => e.card.examStatus && this.statusOf(e.card) !== this.serverStatus(e.card));
      if (crossed && Date.now() - last > 5000) { last = Date.now(); this.reload(); }
    }, 1000);
    this.destroyRef.onDestroy(() => clearInterval(timer));
  }

  /** Opening a notice marks it read. */
  toggleNotice(n: StudentNotice): void {
    this.openId.set(this.openId() === n.id ? '' : n.id);
    if (!n.read && this.openId() === n.id) this.prep.readExamNotice(n.id).subscribe({ next: () => this.notices.update(l => l.map(x => x.id === n.id ? { ...x, read: true } : x)), error: () => undefined });
  }

  openFile(n: StudentNotice, fileId: string, name: string): void { this.prep.examNoticeFile(n.id, fileId, name); }

  private reload(): void {
    this.prep.examNotices().subscribe({ next: r => this.notices.set(r), error: () => undefined });
    this.prep.exams().subscribe({ next: r => { this.exams.set(r); this.loading.set(false); }, error: () => this.loading.set(false) });
  }

  private serverStatus(t: TestCard): Status { return t.examStatus === 'UPCOMING' ? 'UPCOMING' : t.examStatus === 'LIVE' && !t.attempts ? 'LIVE' : 'DONE'; }

  /** On this computer's clock; an exam already taken is completed whatever the time. */
  statusOf(t: TestCard): Status {
    if (t.attempts > 0) return 'DONE';
    const now = this.now();
    if (t.startsAt && now < new Date(t.startsAt).getTime()) return 'UPCOMING';
    if (t.endsAt && now >= new Date(t.endsAt).getTime() && !t.inProgressAttemptId) return 'DONE';
    return 'LIVE';
  }

  opensIn(t: TestCard): string {
    const ms = new Date(t.startsAt!).getTime() - this.now();
    if (ms > 3600_000) return 'Opens ' + new Date(t.startsAt!).toLocaleString([], { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' });
    const s = Math.max(0, Math.ceil(ms / 1000));
    return `Opens in ${Math.floor(s / 60)}m ${String(s % 60).padStart(2, '0')}s`;
  }

  /** What the examination department watches during this exam, in words. */
  watched(t: TestCard): string {
    const c = t.proctoring ?? FULL_PROCTORING;
    const parts = [c.camera && 'camera', c.voice && 'microphone', c.screen && 'screen share', c.fullscreen && 'full screen', c.tabSwitch && 'leaving the test'].filter(Boolean) as string[];
    return parts.length ? 'Monitored: ' + parts.join(', ') : 'No proctoring';
  }

  async open(t: TestCard, resume: boolean): Promise<void> {
    const cfg = t.proctoring ?? FULL_PROCTORING;
    if (cfg.screen && !this.desktop) { this.toast.error(SHARE_PROBLEM_TEXT.UNSUPPORTED); return; }
    if (!resume) {
      const rules: string[] = [];
      if (cfg.screen) rules.push('you share your ENTIRE screen');
      if (t.aiProctoring) rules.push(`your ${cfg.camera && cfg.voice ? 'camera and microphone stay' : cfg.camera ? 'camera stays' : 'microphone stays'} on (you turn ${cfg.camera && cfg.voice ? 'them' : 'it'} on and agree on the next screen)`);
      const leave = !cfg.tabSwitch ? ''
        : ` Do not leave the test: each time you switch tab or app ${cfg.screen ? 'a screenshot is saved with the time' : 'it is recorded with the time'}. `
          + (cfg.maxTabWarnings > 0 ? `${cfg.maxTabWarnings} warning${cfg.maxTabWarnings > 1 ? 's' : ''}, and the next time` : 'The first time')
          + ' the test is submitted automatically.';
      const r = await this.confirm.ask({
        title: `Start "${t.title}"?`,
        message: `${cfg.screen ? 'You will share your ENTIRE screen, then the' : 'The'} exam opens${cfg.fullscreen ? ' in full screen' : ''} and the ${t.durationMinutes}-minute timer starts.`
          + (rules.length ? ` This exam is proctored: ${rules.join('; ')}.` : '')
          + leave + ' Answers save automatically, and the exam submits itself when time is up.'
          + ` You can take it only once, and it closes at ${new Date(t.endsAt!).toLocaleString([], this.endFormatOptions(t.startsAt, t.endsAt))}.`,
        confirmText: t.aiProctoring ? 'Continue' : cfg.screen ? 'Share screen and start' : 'Start',
      });
      if (!r.ok) return;
    }
    // Camera + microphone before the screen share and the timer: their permission dialogs must not appear during the exam.
    this.camera.use(cfg.camera, cfg.voice);
    this.precheckLabel.set(cfg.screen ? 'Share screen and start' : 'Start');
    if (t.aiProctoring && !(await this.askCamera())) { this.camera.stop(); return; }
    // Share before the attempt starts, so a refused share does not start the timer. Must run inside the click.
    if (cfg.screen) {
      try {
        await this.screen.start();
      } catch (p) {
        this.camera.stop();
        this.toast.error(SHARE_PROBLEM_TEXT[p as ShareProblem] ?? SHARE_PROBLEM_TEXT.DENIED);
        return;
      }
    }
    if (cfg.fullscreen) void enterFullscreen();
    this.starting.set(true);
    this.prep.start(t.id).subscribe({
      next: a => {
        this.starting.set(false);
        if (!t.aiProctoring) { this.router.navigate(['/student/test', a.attemptId]); return; }
        this.prep.consent(a.attemptId).subscribe({ next: () => this.router.navigate(['/student/test', a.attemptId]), error: () => this.router.navigate(['/student/test', a.attemptId]) });
      },
      error: () => { this.starting.set(false); exitFullscreen(); this.screen.stop(); this.camera.stop(); this.reload(); },
    });
  }

  private askCamera(): Promise<boolean> {
    this.precheck.set(true);
    return new Promise(res => this.precheckAnswer = res);
  }

  precheckDone(ok: boolean): void {
    this.precheck.set(false);
    this.precheckAnswer?.(ok);
    this.precheckAnswer = null;
  }
}
