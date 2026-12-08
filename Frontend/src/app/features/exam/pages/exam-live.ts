import { ChangeDetectionStrategy, Component, DestroyRef, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { Modal } from '../../../shared/ui/modal';
import { ProctorLogView } from '../../student/prep/proctor-log';
import { PROCTOR_LABELS } from '../../student/services/prep.service';
import { AppError } from '../../../core/api';
import { ThemeService } from '../../../core/services/theme.service';
import { Board, BoardCell, BoardDept, BoardEvent, BoardSlot, ProctorLog } from '../exam.models';
import { LiveMap } from './live/live-map';
import { LiveDepts, LiveMinutes, LiveStatusBar, LiveTimeLeft, Segment } from './live/live-charts';

type StatusFilter = 'ALL' | 'WRITING' | 'FLAGGED' | 'IDLE' | 'SUBMITTED' | 'NOT_STARTED';
type YearFilter = 'ALL' | 'FINAL' | 'OUT' | number;

/** The summary refreshes every TICK; the per-student cells every second tick (they are the big part of the answer). */
const TICK_MS = 5000;
const PAGE = 50;
const store = { get: (k: string) => { try { return localStorage.getItem(k); } catch { return null; } }, set: (k: string, v: string) => { try { localStorage.setItem(k, v); } catch { /* private mode */ } } };

/**
 * Control room for the examination head, coordinator, dean and HOD. Built for a thousand students and more: one square per student on a map, charts for
 * the whole exam, a short "needs a look" list instead of a card per student, and a searchable table as the full (and accessible) list. Full screen for a
 * projector, its own light / dark switch, optional sound and desktop alerts. The server filters by department, so an HOD sees only their own students.
 */
@Component({
  selector: 'pm-exam-live',
  imports: [DatePipe, FormsModule, RouterLink, Modal, ProctorLogView, LiveMap, LiveStatusBar, LiveMinutes, LiveDepts, LiveTimeLeft],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrls: ['../exam.scss', './live/control-room.scss'],
  template: `
    <div class="cr" #root [attr.data-bs-theme]="isDark() ? 'dark' : 'light'" [class.cr-dark]="isDark()" [class.cr-light]="!isDark()" [class.cr-full]="full()">
      @if (denied()) {
        <div class="cr-card cr-denied"><i class="bi bi-shield-lock" aria-hidden="true"></i>
          <div class="fw-semibold">The live board is not for your role</div>
          <div class="small">It is for the examination head, coordinator, dean and heads of department. Teachers can follow their own papers from Exam rounds.</div>
          <a routerLink="/exam/cycles" class="btn btn-outline-primary btn-sm mt-3">Exam rounds</a></div>
      } @else {
        <!-- toolbar -->
        <div class="cr-bar">
          <div class="cr-state"><span class="cr-dot" [class.off]="paused() || error()" aria-hidden="true"></span>
            <strong>{{ error() ? 'Connection lost' : paused() ? 'Paused' : 'Live' }}</strong><span class="cr-muted">updated {{ ageText() }}</span></div>
          <span class="cr-muted d-none d-md-inline"><i class="bi bi-building me-1"></i>{{ scopeText() }}</span>
          @if (full()) { <span class="cr-clock" aria-hidden="true">{{ clock() }}</span> }
          <div class="cr-tools">
            @if (full()) {
              <button type="button" class="cr-btn" id="cr-theme" (click)="toggleFullTheme()" [attr.aria-label]="isDark() ? 'Switch to light' : 'Switch to dark'" [title]="isDark() ? 'Switch to light' : 'Switch to dark'"><i class="bi" [class.bi-sun]="isDark()" [class.bi-moon-stars]="!isDark()"></i></button>
            }
            <button type="button" class="cr-btn" (click)="toggleAlerts()" [class.on]="alerts()" [attr.aria-pressed]="alerts()" [title]="alerts() ? 'Alerts on: a sound and a notification for each new high-risk student' : 'Alerts off'">
              <i class="bi" [class.bi-bell-fill]="alerts()" [class.bi-bell-slash]="!alerts()"></i></button>
            <button type="button" class="cr-btn" (click)="togglePause()" [title]="paused() ? 'Resume' : 'Pause'"><i class="bi" [class.bi-pause-fill]="!paused()" [class.bi-play-fill]="paused()"></i></button>
            <button type="button" class="cr-btn" (click)="load(true)" [disabled]="loading()" title="Refresh now"><i class="bi bi-arrow-repeat"></i></button>
            <button type="button" class="cr-btn cr-primary" (click)="toggleFull()" [attr.aria-pressed]="full()"><i class="bi" [class.bi-fullscreen]="!full()" [class.bi-fullscreen-exit]="full()"></i><span class="ms-1">{{ full() ? 'Exit full screen' : 'Full screen' }}</span></button>
          </div>
        </div>
        @if (error()) { <div class="cr-warn">Could not reach the server. Showing the data from {{ ageText() }}. Trying again by itself.</div> }

        @if (board(); as b) {
          <!-- what is on now, what is next, and the record of exams that are over -->
          <div class="cr-strip" id="cr-strip">
            <div class="cr-chips" role="group" aria-label="Board">
              <button type="button" id="cr-live" [class.on]="!isHistory()" (click)="setScope('live')"><i class="bi bi-broadcast me-1"></i>Live now</button>
              <button type="button" id="cr-past" [class.on]="isHistory()" (click)="openHistory()"><i class="bi bi-clock-history me-1"></i>Past exams</button>
            </div>
            @if (!isHistory()) {
              @for (sl of b.slots ?? []; track sl.id) {
                <button type="button" class="cr-slot" [attr.data-phase]="sl.phase" (click)="setScope(sl.id)" [title]="'Open ' + sl.code + ' on its own'">
                  <span class="cr-phase" [attr.data-p]="sl.phase">{{ sl.phase === 'UPCOMING' ? 'Next' : 'Ended' }}</span> {{ sl.code }}
                  <span class="cr-muted">{{ sl.startsAt | date: 'HH:mm' }}–{{ sl.endsAt | date: 'HH:mm' }}</span></button>
              }
              <button type="button" class="cr-link ms-auto" id="cr-around" (click)="setScope(scope() === 'all' ? 'live' : 'all')">{{ scope() === 'all' ? 'Only what is live' : 'Show the papers around this time too' }}</button>
            } @else {
              <label class="visually-hidden" for="cr-pick">Past exam</label>
              <select id="cr-pick" class="form-select form-select-sm cr-pick" [ngModel]="scope() === 'live' || scope() === 'all' ? '' : scope()" (ngModelChange)="pickPast($event)">
                <option value="">Choose an exam…</option>
                @for (pp of past(); track pp.id) { <option [value]="pp.id">{{ pp.code }} · {{ pp.name }} · {{ pp.startsAt | date: 'd MMM y, HH:mm' }}{{ pp.phase === 'LIVE' ? ' (on now)' : '' }}</option> }
              </select>
            }
          </div>
          @if (isHistory() && scope() !== 'live' && scope() !== 'all' && b.papers.length) {
            <div class="cr-warn" id="cr-record" role="note"><i class="bi bi-archive me-1"></i>This is the record of an exam that is {{ b.papers[0].phase === 'ENDED' ? 'over' : b.papers[0].phase === 'LIVE' ? 'on now' : 'yet to start' }}: {{ b.papers[0].code }}, {{ b.papers[0].startsAt | date: 'd MMM y, HH:mm' }}–{{ b.papers[0].endsAt | date: 'HH:mm' }}. It is for reading; it does not refresh.</div>
          }
          @if (!b.papers.length) {
            <div class="cr-card cr-denied"><i class="bi bi-broadcast" aria-hidden="true"></i>
              <div class="fw-semibold">{{ isHistory() ? 'Choose a past exam above' : 'No exam is on right now' }}</div>
              @if (!isHistory()) {
                <div class="small">{{ (b.slots ?? []).length ? 'Next: ' + nextText() + '. This page switches by itself when it starts.' : 'Only the exam that is being written now is shown here. This page keeps checking by itself.' }}</div>
              }
              <a routerLink="/exam/cycles" class="btn btn-outline-primary btn-sm mt-3">Exam rounds</a></div>
          } @else {
            <!-- stat tiles -->
            <div class="cr-kpis">
              @for (k of kpis(); track k.label) {
                <button type="button" class="cr-kpi" [class.alert]="k.alert" [class.on]="status() === k.filter" (click)="status.set(k.filter); page.set(0)">
                  <span class="cr-kpi-l">@if (k.icon) { <i class="bi {{ k.icon }} me-1"></i> }{{ k.label }}</span><span class="cr-kpi-v">{{ k.value }}</span>
                  @if (k.sub) { <span class="cr-kpi-s">{{ k.sub }}</span> }</button>
              }
            </div>
            <!-- one row of filters for everything below -->
            <div class="cr-filters">
              <!-- row 1: the papers -->
              <div class="cr-frow">
                <span class="cr-flabel">Paper</span>
                <div class="cr-chips" role="group" aria-label="Paper">
                  <button type="button" [class.on]="paper() === null" (click)="paper.set(null)">All papers</button>
                  @for (p of b.papers; track p.id; let i = $index) {
                    @if (visible(p.phase) && paperShown(i)) {
                      <button type="button" [class.on]="paper() === i" (click)="paper.set(i)">{{ p.code }}
                        <span class="cr-phase" [attr.data-p]="p.phase">{{ p.phase === 'LIVE' ? 'Live' : p.phase === 'UPCOMING' ? 'Soon' : 'Ended' }}</span></button>
                    }
                  }
                </div>
                @if (endedCount() > 0) {
                  <button type="button" class="cr-link" (click)="showEnded.set(!showEnded()); paper.set(null)">{{ showEnded() ? 'Hide' : 'Show' }} {{ endedCount() }} finished paper{{ endedCount() === 1 ? '' : 's' }}</button>
                }
              </div>
              <!-- row 2: the years -->
              @if (yearChips().length > 1) {
                <div class="cr-frow">
                  <span class="cr-flabel">Year</span>
                  <div class="cr-chips" role="group" aria-label="Year of study">
                    <button type="button" [class.on]="year() === 'ALL'" (click)="setYear('ALL')">All years</button>
                    @for (y of yearChips(); track y.key) {
                      <button type="button" [class.on]="year() === y.key" (click)="setYear(y.key)" [title]="y.title">{{ y.label }} <span class="cr-phase">{{ y.count }}</span></button>
                    }
                  </div>
                </div>
              }
              <!-- row 3: programme and department -->
              @if (b.programmes.length > 1 || b.depts.length > 1 || paper() !== null || dept() !== null || year() !== 'ALL' || prog() !== null || status() !== 'ALL') {
                <div class="cr-frow cr-frow-pick">
                  <span class="cr-flabel d-none d-md-inline"></span>
                  @if (b.programmes.length > 1) {
                    <select class="form-select form-select-sm cr-select" aria-label="Programme" [ngModel]="prog()" (ngModelChange)="setProg($event === '' || $event === null ? null : +$event)">
                      <option [ngValue]="null">All programmes</option>@for (g of b.programmes; track $index) { <option [ngValue]="$index">{{ g }}</option> }
                    </select>
                  }
                  @if (b.depts.length > 1) {
                    <select class="form-select form-select-sm cr-select" aria-label="Department" [ngModel]="dept()" (ngModelChange)="dept.set($event === '' || $event === null ? null : +$event)">
                      <option [ngValue]="null">All departments</option>@for (d of b.depts; track d.id; let i = $index) { <option [ngValue]="i">{{ d.code }} · {{ d.name }}</option> }
                    </select>
                  }
                  @if (paper() !== null || dept() !== null || year() !== 'ALL' || prog() !== null || status() !== 'ALL') { <button type="button" class="cr-link" (click)="clearFilters()">Clear filters</button> }
                </div>
              }
            </div>

            <div class="cr-grid">
              <div class="cr-main">
                <section class="cr-card cr-whole">
                  <div class="cr-head"><h2>Whole exam</h2><span class="cr-muted">{{ shownCells().length }} students</span></div>
                  <pm-live-status-bar [segments]="segments()" />
                </section>
                <section class="cr-card">
                  <div class="cr-head"><h2>Student map</h2>
                    <div class="cr-seg cr-seg-sm" role="group" aria-label="Colour the map by">
                      <button type="button" [class.on]="mapMode() === 'status'" (click)="mapMode.set('status')">Status</button>
                      <button type="button" [class.on]="mapMode() === 'risk'" (click)="mapMode.set('risk')">Risk</button>
                    </div>
                  </div>
                  <div class="cr-legend">
                    @if (mapMode() === 'status') {
                      <span><i class="sw sw-n"></i>Not started</span><span><i class="sw" style="background: var(--cr-w)"></i>Writing</span><span><i class="sw" style="background: var(--cr-i)"></i>Idle / time up</span>
                      <span><i class="sw" style="background: var(--cr-s)"></i>Submitted</span><span><i class="sw sw-watch"></i>Watch</span><span><i class="sw sw-high"></i>High risk</span>
                    } @else {
                      <span><i class="sw" style="background: var(--cr-clean)"></i>No events</span><span><i class="sw" style="background: var(--cr-watch)"></i>Watch (1–3)</span><span><i class="sw" style="background: var(--cr-high)"></i>High (4+)</span><span><i class="sw sw-n"></i>Not started</span>
                    }
                  </div>
                  @if (cellBoard(); as cb) {
                    <pm-live-map [cells]="shownCells()" [depts]="cb.depts" [papers]="cb.papers" [mode]="mapMode()" [dark]="isDark()" [big]="full()" (picked)="open($event)" (deptPicked)="dept.set($event)" />
                  } @else { <div class="cr-muted p-3">Loading the students…</div> }
                  <p class="cr-hint"><i class="bi bi-hand-index me-1"></i>Point at a square to see the student, click to open the proctoring log. Click a department name to focus on it.</p>
                </section>
                <section class="cr-card">
                  <div class="cr-head"><h2>All students</h2>
                    <input type="search" class="form-control form-control-sm cr-search" placeholder="Find by name or roll number" aria-label="Find a student" [ngModel]="q()" (ngModelChange)="q.set($event); page.set(0)" /></div>
                  <div class="table-responsive">
                    <table class="table table-sm align-middle mb-0 cr-table">
                      <thead><tr><th>Roll no</th><th>Student</th><th class="d-none d-md-table-cell">Dept</th><th>Paper</th><th>Status</th><th class="text-end">Left</th><th class="text-end">Cam</th><th class="text-end d-none d-lg-table-cell">Time left</th></tr></thead>
                      <tbody>
                        @for (c of pageRows(); track (c.a ?? '') + c.r + c.p) {
                          <tr [class.cr-row-high]="c.k >= 4" (click)="open(c)" [class.cr-click]="!!c.a">
                            <td class="fw-semibold">{{ c.r }}</td><td>{{ c.n }}</td><td class="d-none d-md-table-cell">{{ cellDept(c) }}</td><td>{{ cellPaper(c) }}</td>
                            <td><span class="cr-st" [attr.data-s]="c.s">{{ statusText(c) }}</span>@if (c.k >= 4) { <span class="cr-risk high"><i class="bi bi-exclamation-octagon-fill"></i> High</span> } @else if (c.k > 0) { <span class="cr-risk"><i class="bi bi-exclamation-triangle-fill"></i> Watch</span> }</td>
                            <td class="text-end">{{ c.t }}</td><td class="text-end">{{ c.c }}</td><td class="text-end d-none d-lg-table-cell">{{ left(c) }}</td>
                          </tr>
                        } @empty { <tr><td colspan="8" class="text-center cr-muted py-4">No student matches.</td></tr> }
                      </tbody>
                    </table>
                  </div>
                  @if (pages() > 1) {
                    <div class="cr-pager"><button type="button" class="cr-btn" [disabled]="page() === 0" (click)="page.set(page() - 1)" aria-label="Previous page"><i class="bi bi-chevron-left"></i></button>
                      <span class="cr-muted">Page {{ page() + 1 }} of {{ pages() }} · {{ tableRows().length }} students</span>
                      <button type="button" class="cr-btn" [disabled]="page() >= pages() - 1" (click)="page.set(page() + 1)" aria-label="Next page"><i class="bi bi-chevron-right"></i></button></div>
                  }
                </section>
              </div>

              <div class="cr-side">
                <section class="cr-card">
                  <div class="cr-head"><h2>Needs a look</h2><span class="cr-muted">top {{ attention().length }}</span></div>
                  @for (c of attention(); track (c.a ?? '') + c.r; let i = $index) {
                    <button type="button" class="cr-att" (click)="open(c)" [class.fresh]="freshHigh().has(c.a ?? '')">
                      <span class="cr-rank">{{ i + 1 }}</span>
                      <span class="flex-grow-1 min-w-0 text-start"><span class="d-block fw-semibold text-truncate">{{ c.n }}</span>
                        <span class="d-block cr-muted cr-small text-truncate">{{ c.r }} · {{ attDept(c) }} · {{ attPaper(c) }}</span></span>
                      <span class="cr-why">{{ reason(c) }}</span>
                    </button>
                  } @empty { <p class="cr-muted small mb-0">Nobody needs a look right now.</p> }
                </section>
                <section class="cr-card">
                  <div class="cr-head"><h2>Proctoring events per minute</h2></div>
                  <pm-live-minutes [left]="b.leftPerMinute" [camera]="b.cameraPerMinute" />
                </section>
                @if (yearsView().length > 1) {
                  <section class="cr-card">
                    <div class="cr-head"><h2>Years</h2><span class="cr-muted cr-small">submitted / total</span></div>
                    <pm-live-depts [depts]="yearsView()" [selected]="yearSelected()" (picked)="pickYear($event)" />
                  </section>
                }
                <section class="cr-card">
                  <div class="cr-head"><h2>Departments</h2><span class="cr-muted cr-small">submitted / total</span></div>
                  <pm-live-depts [depts]="deptsView()" [selected]="dept()" (picked)="dept.set(dept() === $event ? null : $event)" />
                </section>
                <section class="cr-card">
                  <div class="cr-head"><h2>Time left of students writing</h2></div>
                  <pm-live-time-left [buckets]="b.timeLeft" />
                </section>
                <section class="cr-card">
                  <div class="cr-head"><h2>Latest events</h2><span class="cr-muted cr-small">{{ b.feed.length }}</span></div>
                  <div class="cr-feed">
                    @for (f of feed(); track f.eventId) {
                      <button type="button" class="cr-ev" (click)="openEvent(f)">
                        <i class="bi" [class.bi-camera-video]="f.ai" [class.bi-box-arrow-up-right]="!f.ai" [style.color]="f.ai ? 'var(--cr-ev2)' : 'var(--cr-ev1)'" aria-hidden="true"></i>
                        <span class="flex-grow-1 min-w-0 text-start"><span class="d-block text-truncate">{{ f.student }}</span><span class="d-block cr-muted cr-small text-truncate">{{ label(f.kind) }} · {{ f.paper }}</span></span>
                        <span class="cr-muted cr-small">{{ f.at | date: 'h:mm:ss a' }}</span>
                      </button>
                    } @empty { <p class="cr-muted small mb-0">Nothing suspicious so far.</p> }
                  </div>
                </section>
              </div>
            </div>
          }
        } @else if (!error()) { <div class="text-center py-5"><span class="spinner-border"></span></div> }
      }

      <pm-modal [open]="!!log()" title="Proctoring log" (closed)="log.set(null)">
        @if (log(); as l) {
          <p class="small mb-2"><strong>{{ logFor() }}</strong> · left the test {{ tabEvents() }} time{{ tabEvents() === 1 ? '' : 's' }} (limit before auto-submit: {{ l.maxWarnings }}). Camera / microphone events: {{ l.aiWarnings ?? 0 }}.</p>
          <pm-proctor-log [log]="l" [image]="shot" [subject]="logFor()" />
        }
        <div pmFooter>
          @if (logPaper()) { <a class="btn btn-outline-secondary btn-sm" [routerLink]="['/exam/papers', logPaper()]">Open the paper</a> }
          <button class="btn btn-primary btn-sm" (click)="log.set(null)">Close</button>
        </div>
      </pm-modal>
    </div>`,
})
export class ExamLive implements OnInit {
  private svc = inject(ExamService);
  private theme = inject(ThemeService);
  private destroyRef = inject(DestroyRef);
  private root = viewChild<ElementRef<HTMLDivElement>>('root');

  board = signal<Board | null>(null);
  /** The last answer that had the cells (the map and table use its paper / department lists, so indexes always match). */
  cellBoard = signal<Board | null>(null);
  loading = signal(false);
  error = signal(false);
  denied = signal(false);
  paused = signal(false);
  full = signal(false);
  /** The board follows the portal's theme. Only in full screen (where the portal header is out of sight) can it be switched here; leaving full screen goes back to the portal's. */
  private fullTheme = signal<'light' | 'dark' | null>(null);
  alerts = signal(store.get('pm-live-alerts') === '1');
  mapMode = signal<'status' | 'risk'>('status');
  paper = signal<number | null>(null);
  dept = signal<number | null>(null);
  status = signal<StatusFilter>('ALL');
  /** Year of study: ALL, a number (1 = first year ...), FINAL (the last year of every course) or OUT (passed out). */
  year = signal<YearFilter>('ALL');
  prog = signal<number | null>(null);
  q = signal('');
  page = signal(0);
  freshHigh = signal<Set<string>>(new Set());
  log = signal<ProctorLog | null>(null);
  /** 'live' = only what is being written now; 'all' = the window around it; a paper id = the record of that one paper (an exam that is over). */
  scope = signal<string>('live');
  history = signal(false);
  past = signal<BoardSlot[]>([]);
  isHistory = computed(() => this.history());
  nextText = computed(() => { const sl = this.board()?.slots?.find(x => x.phase === 'UPCOMING'); return sl ? `${sl.code} at ${new Date(sl.startsAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}` : ''; });
  logFor = signal('The student');
  logPaper = signal('');
  private logAttempt = '';
  readonly shot = (eventId: string) => this.svc.proctorScreenshotUrl(this.logPaper(), this.logAttempt, eventId);
  private tick = signal(Date.now());
  private skew = 0;
  private fetchedAt = signal(Date.now());
  private ticks = 0;
  private seenHigh: Set<string> | null = null;

  isDark = computed(() => (this.full() ? this.fullTheme() : null) ? this.fullTheme() === 'dark' : this.theme.dark());
  private now = computed(() => this.tick() + this.skew);
  ageText = computed(() => { const s = Math.max(0, Math.round((this.tick() - this.fetchedAt()) / 1000)); return s < 3 ? 'just now' : s < 60 ? s + ' s ago' : Math.floor(s / 60) + ' min ago'; });
  clock = computed(() => new Date(this.now()).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' }));
  scopeText = computed(() => { const m = this.svc.me(); return !m ? '' : m.role === 'HOD' ? 'Your department: ' + m.departments.map(d => d.code).join(', ') : 'All departments'; });
  tabEvents = computed(() => this.log()?.events.filter(e => !e.ai).length ?? 0);

  /** Paper / department ids of the current filters, so they survive a refresh that reorders the lists. */
  private paperId = computed(() => { const i = this.paper(); return i === null ? null : this.board()?.papers[i]?.id ?? null; });
  private deptId = computed(() => { const i = this.dept(); return i === null ? null : this.board()?.depts[i]?.id ?? null; });

  /**
   * Papers that finished stay on the board for an hour (the office still locks and releases them), but while another paper is on they step aside, so a
   * second round is not mixed with the first one's numbers. "Show finished papers" brings them back.
   */
  showEnded = signal(false);
  private anyOn = computed(() => (this.board()?.papers ?? []).some(p => p.phase !== 'ENDED'));
  visible(phase: string): boolean { return phase !== 'ENDED' || this.showEnded() || !this.anyOn(); }
  endedCount = computed(() => this.anyOn() ? (this.board()?.papers ?? []).filter(p => p.phase === 'ENDED').length : 0);

  /** Cells after the paper and department filters (the map shows these). */
  shownCells = computed<BoardCell[]>(() => {
    const cb = this.cellBoard(); if (!cb?.cells) return [];
    const pid = this.paperId(), did = this.deptId();
    return cb.cells.filter(c => this.visible(cb.papers[c.p]?.phase ?? 'LIVE') && (!pid || cb.papers[c.p]?.id === pid) && (!did || cb.depts[c.d]?.id === did) && this.matchYear(c) && this.matchProg(c));
  });

  /** The department chart, counted from the cells that are shown (the server's per-department numbers include the finished papers). */
  deptsView = computed<BoardDept[]>(() => {
    const cb = this.cellBoard(); if (!cb?.cells) return this.board()?.depts ?? [];
    const pid = this.paperId();
    const out = cb.depts.map(d => ({ ...d, total: 0, notStarted: 0, writing: 0, idle: 0, submitted: 0, flagged: 0 }));
    for (const c of cb.cells) {
      if (!this.visible(cb.papers[c.p]?.phase ?? 'LIVE') || (pid && cb.papers[c.p]?.id !== pid) || !this.matchYear(c) || !this.matchProg(c)) continue;
      const d = out[c.d]; d.total++;
      if (c.s === 'N') d.notStarted++; else if (c.s === 'S') d.submitted++; else if (c.s === 'I') d.idle++; else d.writing++;
      if (c.k > 0) d.flagged++;
    }
    return out;
  });

  private counts = computed(() => {
    const cs = this.shownCells(); const n = { total: cs.length, N: 0, W: 0, I: 0, T: 0, S: 0, watch: 0, high: 0 };
    for (const c of cs) { n[c.s]++; if (c.k >= 4) n.high++; else if (c.k > 0) n.watch++; }
    return n;
  });

  kpis = computed(() => {
    const n = this.counts();
    return [
      { label: 'Students', value: n.total, filter: 'ALL' as StatusFilter, alert: false, icon: '', sub: this.papersOn() },
      { label: 'Writing', value: n.W + n.T, filter: 'WRITING' as StatusFilter, alert: false, icon: 'bi-pencil', sub: n.T ? n.T + ' time up' : '' },
      { label: 'Idle', value: n.I, filter: 'IDLE' as StatusFilter, alert: n.I > 0, icon: 'bi-hourglass-split', sub: 'nothing saved 5 min' },
      { label: 'Submitted', value: n.S, filter: 'SUBMITTED' as StatusFilter, alert: false, icon: 'bi-check2-circle', sub: n.total ? Math.round(n.S * 100 / n.total) + '%' : '' },
      { label: 'Not started', value: n.N, filter: 'NOT_STARTED' as StatusFilter, alert: false, icon: 'bi-circle', sub: '' },
      { label: 'Flagged', value: n.high + n.watch, filter: 'FLAGGED' as StatusFilter, alert: n.high > 0, icon: 'bi-exclamation-octagon', sub: `${n.high} high · ${n.watch} watch` },
    ];
  });

  segments = computed<Segment[]>(() => {
    const n = this.counts();
    return [{ key: 'S', label: 'Submitted', value: n.S, color: 'var(--cr-s)' }, { key: 'W', label: 'Writing', value: n.W, color: 'var(--cr-w)' },
      { key: 'I', label: 'Idle / time up', value: n.I + n.T, color: 'var(--cr-i)' }, { key: 'N', label: 'Not started', value: n.N, color: 'var(--cr-track)' }];
  });

  private papersOn = computed(() => { const n = this.board()?.papers.filter(p => p.phase !== 'ENDED').length ?? 0; return n === 1 ? '1 paper on' : `${n} papers on`; });

  tableRows = computed(() => {
    const q = this.q().trim().toLowerCase(), f = this.status();
    return this.shownCells().filter(c => this.matches(c, f) && (!q || (c.n + ' ' + (c.r ?? '')).toLowerCase().includes(q)))
      .sort((a, b) => b.k - a.k || (a.r ?? '').localeCompare(b.r ?? ''));
  });
  pages = computed(() => Math.max(1, Math.ceil(this.tableRows().length / PAGE)));
  pageRows = computed(() => this.tableRows().slice(this.page() * PAGE, this.page() * PAGE + PAGE));

  attention = computed(() => {
    const b = this.board(); if (!b) return [];
    const pid = this.paperId(), did = this.deptId();
    return b.attention.filter(c => this.visible(b.papers[c.p]?.phase ?? 'LIVE') && (!pid || b.papers[c.p]?.id === pid) && (!did || b.depts[c.d]?.id === did) && this.matchYear(c) && this.matchProg(c)).slice(0, 15);
  });
  feed = computed<BoardEvent[]>(() => {
    const b = this.board(); const pid = this.paperId();
    const phase = new Map((b?.papers ?? []).map(p => [p.id, p.phase]));
    // an event belongs to a student; the year and programme of that student decide whether it is shown
    const byAttempt = this.filtering() ? new Map((this.cellBoard()?.cells ?? []).filter(c => c.a).map(c => [c.a as string, c])) : null;
    return (b?.feed ?? []).filter(f => this.visible(phase.get(f.paperId) ?? 'LIVE') && (!pid || f.paperId === pid)
      && (!byAttempt || (() => { const c = byAttempt.get(f.attemptId); return !c || (this.matchYear(c) && this.matchProg(c)); })())).slice(0, 25);
  });

  // ---------------------------------------------------------------- year of study and programme
  private filtering = computed(() => this.year() !== 'ALL' || this.prog() !== null);
  matchYear(c: BoardCell): boolean {
    const y = this.year();
    return y === 'ALL' || (y === 'FINAL' ? c.f : y === 'OUT' ? c.y === 0 : c.y === y);
  }
  matchProg(c: BoardCell): boolean { const g = this.prog(); return g === null || c.g === g; }

  private static ordinal(n: number): string { const t = n % 100; return `${n}${t >= 11 && t <= 13 ? 'th' : ['th', 'st', 'nd', 'rd'][n % 10] ?? 'th'} year`; }

  /** The years that exist among the students on the board (the finished papers step aside like everywhere else), each with how many and who they are. */
  yearChips = computed(() => {
    const cb = this.cellBoard(); if (!cb?.cells) return [] as { key: YearFilter; label: string; count: number; title: string }[];
    const progs = cb.programmes;
    const groups = new Map<YearFilter, { n: number; who: Set<string> }>();
    const add = (k: YearFilter, c: BoardCell) => { const g = groups.get(k) ?? { n: 0, who: new Set<string>() }; g.n++; g.who.add(`${progs[c.g] ?? ''} ${c.b}`.trim()); groups.set(k, g); };
    for (const c of cb.cells) {
      if (!this.visible(cb.papers[c.p]?.phase ?? 'LIVE') || !this.matchProg(c)) continue;
      add(c.y === 0 ? 'OUT' : c.y, c);
      if (c.f) add('FINAL', c);
    }
    const nums = [...groups.keys()].filter((k): k is number => typeof k === 'number').sort((a, b) => a - b);
    const keys: YearFilter[] = [...nums, ...(groups.has('FINAL') ? ['FINAL' as YearFilter] : []), ...(groups.has('OUT') ? ['OUT' as YearFilter] : [])];
    const sorted = (g: { who: Set<string> }) => [...g.who].sort().join(', ');
    return keys.map(k => { const g = groups.get(k)!; return { key: k, count: g.n, title: sorted(g), label: k === 'FINAL' ? 'Final year' : k === 'OUT' ? 'Passed out' : k === 'ALL' ? 'All years' : ExamLive.ordinal(k) }; });
  });

  /** The Years chart: the same rows as the Departments chart, one per year of study, counted under the other filters. */
  yearsView = computed<BoardDept[]>(() => {
    const cb = this.cellBoard(); if (!cb?.cells) return [];
    const pid = this.paperId(), did = this.deptId();
    const rows = new Map<number, BoardDept>();
    for (const c of cb.cells) {
      if (!this.visible(cb.papers[c.p]?.phase ?? 'LIVE') || (pid && cb.papers[c.p]?.id !== pid) || (did && cb.depts[c.d]?.id !== did) || !this.matchProg(c)) continue;
      let r = rows.get(c.y);
      if (!r) { r = { id: 'y' + c.y, code: c.y === 0 ? 'Passed out' : ExamLive.ordinal(c.y), name: c.y === 0 ? 'Passed out' : ExamLive.ordinal(c.y), total: 0, notStarted: 0, writing: 0, idle: 0, submitted: 0, flagged: 0 }; rows.set(c.y, r); }
      r.total++;
      if (c.s === 'N') r.notStarted++; else if (c.s === 'S') r.submitted++; else if (c.s === 'I') r.idle++; else r.writing++;
      if (c.k > 0) r.flagged++;
    }
    return [...rows.entries()].sort((a, b) => (a[0] === 0 ? 99 : a[0]) - (b[0] === 0 ? 99 : b[0])).map(e => e[1]);
  });
  yearSelected = computed(() => { const y = this.year(); if (typeof y !== 'number' && y !== 'OUT') return null; const want = y === 'OUT' ? 'y0' : 'y' + y; const i = this.yearsView().findIndex(r => r.id === want); return i < 0 ? null : i; });
  pickYear(i: number): void { const r = this.yearsView()[i]; if (!r) return; const k: YearFilter = r.id === 'y0' ? 'OUT' : +r.id.slice(1); this.setYear(this.year() === k ? 'ALL' : k); }

  setYear(y: YearFilter): void { this.year.set(y); this.paper.set(null); this.page.set(0); }
  setProg(g: number | null): void { this.prog.set(g); this.paper.set(null); this.page.set(0); }

  /** A paper chip is shown only if some student of the paper is left under the filters (a year chosen leaves that year's papers). */
  private papersLeft = computed(() => {
    const cb = this.cellBoard(); const did = this.deptId();
    if (!cb?.cells || (!this.filtering() && !did)) return null;
    const set = new Set<number>();
    for (const c of cb.cells) if ((!did || cb.depts[c.d]?.id === did) && this.matchYear(c) && this.matchProg(c)) set.add(c.p);
    return set;
  });
  paperShown(i: number): boolean { const s = this.papersLeft(); return !s || s.has(i); }

  ngOnInit(): void {
    this.load(true);
    const clock = setInterval(() => this.tick.set(Date.now()), 1000);
    const poll = setInterval(() => { if (!this.paused() && !this.denied() && !this.history() && document.visibilityState === 'visible') this.load(++this.ticks % 2 === 0); }, TICK_MS);
    const visible = () => { if (document.visibilityState === 'visible' && !this.paused() && !this.denied() && !this.history()) this.load(true); };
    const fs = () => { this.full.set(!!document.fullscreenElement && document.fullscreenElement === this.root()?.nativeElement); if (!this.full()) this.fullTheme.set(null); };
    document.addEventListener('visibilitychange', visible);
    document.addEventListener('fullscreenchange', fs);
    this.destroyRef.onDestroy(() => { clearInterval(clock); clearInterval(poll); document.removeEventListener('visibilitychange', visible); document.removeEventListener('fullscreenchange', fs); });
  }

  /** Switch what the board shows: 'live', 'all' or a paper id. The filters of the old view are dropped, because paper and department indexes differ. */
  setScope(scope: string): void {
    this.history.set(false);
    this.openScope(scope);
  }
  private openScope(scope: string): void {
    this.scope.set(scope); this.paper.set(null); this.dept.set(null); this.page.set(0);
    this.board.set(null); this.cellBoard.set(null); this.seenHigh = null;
    this.load(true);
  }
  openHistory(): void {
    this.history.set(true); this.board.set(null); this.cellBoard.set(null); this.scope.set('live');
    this.svc.livePapers().subscribe({ next: l => this.past.set(l), error: () => this.past.set([]) });
    this.svc.board(false, 'all').subscribe({ next: b => { if (this.history() && !this.board() && this.scope() === 'live') this.board.set({ ...b, papers: [], slots: [], cells: null, attention: [] }); }, error: () => {} }); // keeps the strip on screen until a paper is picked
  }
  pickPast(id: string): void { if (id) this.openScope(id); }

  load(withCells: boolean): void {
    if (withCells) this.loading.set(true);
    const cb = this.cellBoard();
    // a new paper appeared since the last cells: fetch them now, so indexes match
    const need = withCells || !cb;
    const asked = this.scope();
    this.svc.board(need, asked).subscribe({
      next: b => {
        if (asked !== this.scope()) return; // the head switched view while this answer was on its way
        this.skew = new Date(b.serverNow).getTime() - Date.now();
        if (b.cells) this.cellBoard.set(b);
        else if (cb && (cb.papers.length !== b.papers.length || cb.depts.length !== b.depts.length)) { this.load(true); }
        this.board.set(b); this.fetchedAt.set(Date.now()); this.error.set(false); this.loading.set(false);
        this.checkAlerts(b);
        if (this.page() >= this.pages()) this.page.set(0);
      },
      error: (e: AppError) => { if (e?.status === 403) this.denied.set(true); else this.error.set(true); this.loading.set(false); },
    });
  }

  /** New high-risk students since the last answer: highlight them, and with alerts on, beep and show a desktop notification. */
  private checkAlerts(b: Board): void {
    const high = b.attention.filter(c => c.k >= 4 && c.a).map(c => c.a as string);
    const first = this.seenHigh === null;
    const fresh = first ? [] : high.filter(a => !this.seenHigh!.has(a));
    this.seenHigh = new Set([...(this.seenHigh ?? []), ...high]);
    this.freshHigh.set(new Set(fresh));
    if (!fresh.length || !this.alerts()) return;
    this.beep();
    const who = b.attention.filter(c => fresh.includes(c.a ?? '')).map(c => c.n);
    try { if ('Notification' in window && Notification.permission === 'granted') new Notification('High-risk student' + (who.length > 1 ? 's' : ''), { body: who.slice(0, 3).join(', ') + (who.length > 3 ? ` and ${who.length - 3} more` : ''), tag: 'pm-live' }); } catch { /* not supported */ }
  }

  private beep(): void {
    try {
      const a = new AudioContext(), o = a.createOscillator(), g = a.createGain();
      o.frequency.value = 880; g.gain.setValueAtTime(0.0001, a.currentTime); g.gain.exponentialRampToValueAtTime(0.2, a.currentTime + 0.02); g.gain.exponentialRampToValueAtTime(0.0001, a.currentTime + 0.35);
      o.connect(g).connect(a.destination); o.start(); o.stop(a.currentTime + 0.4); setTimeout(() => a.close(), 600);
    } catch { /* no audio */ }
  }

  toggleAlerts(): void {
    const on = !this.alerts();
    this.alerts.set(on); store.set('pm-live-alerts', on ? '1' : '0');
    if (on) { try { if ('Notification' in window && Notification.permission === 'default') void Notification.requestPermission(); } catch { /* not supported */ } this.beep(); }
  }

  toggleFullTheme(): void { this.fullTheme.set(this.isDark() ? 'light' : 'dark'); }
  togglePause(): void { this.paused.set(!this.paused()); if (!this.paused()) this.load(true); }
  clearFilters(): void { this.paper.set(null); this.dept.set(null); this.year.set('ALL'); this.prog.set(null); this.status.set('ALL'); this.q.set(''); this.page.set(0); }

  async toggleFull(): Promise<void> {
    const el = this.root()?.nativeElement;
    try {
      if (document.fullscreenElement) await document.exitFullscreen();
      else if (el?.requestFullscreen) await el.requestFullscreen();
    } catch { this.full.set(!this.full()); } // full screen refused (iframe, old browser): fill the window instead
  }

  private matches(c: BoardCell, f: StatusFilter): boolean {
    return f === 'ALL' || (f === 'WRITING' && (c.s === 'W' || c.s === 'T')) || (f === 'IDLE' && c.s === 'I') || (f === 'SUBMITTED' && c.s === 'S') || (f === 'NOT_STARTED' && c.s === 'N') || (f === 'FLAGGED' && c.k > 0);
  }

  statusText(c: BoardCell): string { return { N: 'Not started', W: 'Writing', I: 'Idle', T: 'Time up', S: c.x ? 'Auto-submitted' : 'Submitted' }[c.s]; }
  reason(c: BoardCell): string {
    const p: string[] = [];
    if (c.x) p.push('auto-submitted');
    if (c.t) p.push(`left ${c.t}×`);
    if (c.c) p.push(`camera ${c.c}`);
    if (c.s === 'I') p.push('idle');
    if (c.s === 'T') p.push('time up');
    return p.join(' · ');
  }
  left(c: BoardCell): string {
    if (c.s !== 'W' && c.s !== 'I' || !c.dl) return '–';
    const s = Math.floor(c.dl - this.now() / 1000);
    return s <= 0 ? 'Time up' : `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  }
  cellDept(c: BoardCell): string { return this.cellBoard()?.depts[c.d]?.code ?? ''; }
  cellPaper(c: BoardCell): string { return this.cellBoard()?.papers[c.p]?.code ?? ''; }
  attDept(c: BoardCell): string { return this.board()?.depts[c.d]?.code ?? ''; }
  attPaper(c: BoardCell): string { return this.board()?.papers[c.p]?.code ?? ''; }
  label(kind: string): string { return (PROCTOR_LABELS as Record<string, string>)[kind] ?? kind; }

  /** Opens a student's proctoring log; the cell may come from the cells answer or the summary (attention list), each with its own paper list. */
  open(c: BoardCell): void {
    if (!c.a) return;
    const fromCells = this.cellBoard()?.cells?.includes(c);
    const paper = (fromCells ? this.cellBoard() : this.board())?.papers[c.p];
    if (paper) this.openAttempt(paper.id, c.a, c.n);
  }
  openEvent(f: BoardEvent): void { this.openAttempt(f.paperId, f.attemptId, f.student); }
  private openAttempt(paperId: string, attemptId: string, name: string): void {
    this.logPaper.set(paperId); this.logAttempt = attemptId; this.logFor.set(name || 'The student');
    this.svc.proctorLog(paperId, attemptId).subscribe(l => this.log.set(l));
  }
}
