import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { Modal } from '../../../shared/ui/modal';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import {
  AudienceRule, CYCLE_KINDS, CycleDetail, CycleKind, Dept, PAPER_STATUS_LABEL, PROCTOR_PRESETS, PaperResultRow, PaperView, Proctoring, PublishCheck, SectionView, SubjectView, audienceText, proctorSummary,
  LateView,
} from '../exam.models';

interface Group { branchId: string; batchYear: number; all: boolean; sectionIds: Set<string>; }

/** One exam round: its papers, what is still missing before it can be published, and the one-click publish. */
@Component({
  selector: 'pm-exam-cycle',
  imports: [DatePipe, FormsModule, RouterLink, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    @if (detail(); as d) {
      <a routerLink="/exam/cycles" class="small text-decoration-none"><i class="bi bi-arrow-left me-1"></i>All exam rounds</a>
      <div class="pm-card p-3 p-md-4 my-2 d-flex flex-wrap align-items-center gap-3">
        <div class="flex-grow-1 min-w-0">
          <h2 class="h5 fw-bold mb-0 text-truncate">{{ d.cycle.name }}</h2>
          <div class="small text-body-secondary">{{ d.cycle.kindLabel }} · {{ d.cycle.academicYear }}</div>
        </div>
        <span class="badge fs-6" [class.text-bg-success]="d.cycle.status === 'PUBLISHED'" [class.text-bg-secondary]="d.cycle.status !== 'PUBLISHED'">{{ d.cycle.status === 'PUBLISHED' ? 'Published' : 'Draft' }}</span>
        @if (canRun()) {
          @if (d.cycle.status === 'DRAFT') {
            <button class="btn btn-primary" [disabled]="busy() || !check()?.ready" (click)="publish()"><i class="bi bi-send me-1"></i>Publish to students</button>
            <button class="btn btn-outline-secondary btn-sm" (click)="openEdit()" aria-label="Edit exam round"><i class="bi bi-pencil me-1"></i>Edit</button>
            <button class="btn btn-outline-danger btn-sm" (click)="removeCycle()" aria-label="Delete exam round"><i class="bi bi-trash"></i></button>
          } @else { <button class="btn btn-outline-secondary" [disabled]="busy()" (click)="withdraw()"><i class="bi bi-arrow-counterclockwise me-1"></i>Withdraw</button> }
        }
      </div>

      @if (canRun() && d.cycle.status === 'DRAFT') {
        <div class="pm-card p-3 mb-3" [class.border-success]="check()?.ready" [class.border-warning]="check() && !check()!.ready">
          @if (check(); as c) {
            @if (c.ready) {
              <div class="d-flex align-items-center gap-2"><i class="bi bi-check-circle-fill text-success fs-5"></i>
                <div><div class="fw-semibold small">Ready to publish</div><div class="small text-body-secondary">{{ c.papers.length }} paper{{ c.papers.length === 1 ? '' : 's' }} reach {{ c.totalStudents }} student{{ c.totalStudents === 1 ? '' : 's' }}. Each student is told once.</div></div></div>
            } @else {
              <div class="fw-semibold small mb-1"><i class="bi bi-exclamation-triangle-fill text-warning me-1"></i>Not ready to publish yet</div>
              <ul class="small mb-0 ps-3">@for (b of c.blockers; track $index) { <li>{{ b }}</li> }</ul>
            }
          } @else { <span class="small text-body-secondary">Checking…</span> }
        </div>
      }
      @if (canRun() && late(); as l) {
        @if (l.students > 0) {
          <div class="alert alert-warning small d-flex flex-wrap align-items-center gap-2" id="late-banner">
            <span><i class="bi bi-person-plus me-1"></i><strong>{{ l.students }} student{{ l.students === 1 ? '' : 's' }}</strong> joined after this round was published and {{ l.students === 1 ? 'is' : 'are' }} not in {{ l.papers.length }} paper{{ l.papers.length === 1 ? '' : 's' }} ({{ lateCodes(l) }}).</span>
            <button class="btn btn-sm btn-warning ms-auto" id="late-add" [disabled]="busy()" (click)="addLate()">Add {{ l.students === 1 ? 'them' : 'them all' }}</button>
          </div>
        }
      }
      @if (d.cycle.status === 'PUBLISHED') {
        <div class="alert alert-success small"><i class="bi bi-megaphone me-1"></i>This round is published. Students see the time-table in their <strong>Examinations</strong> tab.
          To change a paper, withdraw the round first (possible until a student starts a paper).</div>
      }

      @if (d.cycle.status === 'PUBLISHED') {
        <div class="d-flex align-items-center gap-2 mb-2">
          <h3 class="h6 fw-bold mb-0">Exam day and results</h3>
          <span class="ms-auto d-inline-flex gap-1">
            <button class="btn btn-outline-secondary btn-sm" id="hall-tickets" (click)="hallTickets()"><i class="bi bi-ticket-perforated me-1"></i>Hall tickets</button>
            <button class="btn btn-outline-secondary btn-sm" id="sheet-xlsx" (click)="sheet('xlsx')" title="Every student, every subject, in one Excel sheet"><i class="bi bi-file-earmark-spreadsheet me-1"></i>Result sheet</button>
            <button class="btn btn-outline-secondary btn-sm" id="sheet-pdf" (click)="sheet('pdf')" aria-label="Result sheet as PDF"><i class="bi bi-file-earmark-pdf"></i></button></span>
          @if (canRun() && lockable() > 0) { <button class="btn btn-outline-dark btn-sm" id="lock-all" [disabled]="busy()" (click)="lockAll()"><i class="bi bi-lock me-1"></i>Lock {{ lockable() }} ready paper{{ lockable() === 1 ? '' : 's' }}</button> }
          @if (canRun() && readyToRelease() > 0) { <button class="btn btn-success btn-sm" [disabled]="busy()" (click)="releaseAll()"><i class="bi bi-megaphone me-1"></i>Release {{ readyToRelease() }} locked paper{{ readyToRelease() === 1 ? '' : 's' }}</button> }
        </div>
        <div class="table-responsive pm-card mb-3">
          <table class="table align-middle small mb-0">
            <thead><tr><th>Subject</th><th>Took it</th><th>Not started</th><th>To mark</th><th class="d-none d-md-table-cell">Average</th><th>Marks</th><th></th></tr></thead>
            <tbody>
              @for (r of results(); track r.paperId) {
                <tr>
                  <td><strong>{{ r.subjectCode }}</strong><br><span class="text-body-secondary">{{ r.startsAt | date: 'd MMM, h:mm a' }}</span></td>
                  <td>{{ r.submitted + r.inProgress }} <span class="text-body-secondary">of {{ r.assigned }}</span></td>
                  <td [class.text-danger]="r.notStarted > 0 && closed(r)">{{ r.notStarted }}@if (closed(r) && r.notStarted > 0) { <span class="text-body-secondary"> absent</span> }</td>
                  <td [class.text-warning-emphasis]="r.pendingReview > 0">{{ r.pendingReview }}</td>
                  <td class="d-none d-md-table-cell">{{ r.averagePercent !== null && r.averagePercent !== undefined ? r.averagePercent + '%' : '-' }}</td>
                  <td>@if (r.released) { <span class="badge text-bg-success">Released</span> } @else if (r.locked) { <span class="badge text-bg-dark"><i class="bi bi-lock-fill me-1"></i>Locked</span> } @else { <span class="badge text-bg-secondary">Open</span> }</td>
                  <td class="text-end text-nowrap">
                    @if (canRun()) { <a [routerLink]="['/exam/papers', r.paperId, 'seating']" class="btn btn-sm btn-outline-secondary me-1"><i class="bi bi-grid-3x3-gap me-1"></i>Seating</a> }
                    <a [routerLink]="['/exam/papers', r.paperId]" class="btn btn-sm btn-outline-primary me-1">{{ closed(r) ? 'Students and marks' : 'Monitor' }}</a>
                    @if (canRun() && r.locked && !r.released) { <button class="btn btn-sm btn-success me-1" [disabled]="busy()" (click)="release([r.paperId], true)">Release</button> }
                    @if (canRun() && r.released) { <button class="btn btn-sm btn-outline-danger me-1" [disabled]="busy()" (click)="release([r.paperId], false)">Hide</button> }
                    <button class="btn btn-sm btn-outline-secondary" (click)="download(r)" aria-label="Marks sheet"><i class="bi bi-download"></i></button>
                  </td>
                </tr>
              } @empty { <tr><td colspan="7" class="text-center text-body-secondary py-3">{{ resultsLoaded() ? 'No paper of yours in this round.' : 'Loading…' }}</td></tr> }
            </tbody>
          </table>
        </div>
        <p class="small text-body-secondary mt-n2 mb-3"><i class="bi bi-info-circle me-1"></i>After the exam window ends: mark the written answers, lock the marks of each paper, then release the results. Students who never started show as absent.</p>
      }

      <div class="d-flex align-items-center gap-2 mb-2">
        <h3 class="h6 fw-bold mb-0">Papers</h3>
        @if (canRun() && d.cycle.status === 'DRAFT') { <button class="btn btn-primary btn-sm ms-auto" (click)="openPaper(null)"><i class="bi bi-plus-lg me-1"></i>Add paper</button> }
      </div>
      <div class="table-responsive pm-card">
        <table class="table align-middle small mb-0">
          <thead><tr><th>Subject</th><th>When</th><th>Students</th><th>Paper</th><th class="d-none d-lg-table-cell">Proctoring</th><th></th></tr></thead>
          <tbody>
            @for (p of d.papers; track p.id) {
              <tr>
                <td><strong>{{ p.subjectCode }}</strong><br><span class="text-body-secondary">{{ p.subjectName }}</span></td>
                <td>{{ p.startsAt | date: 'EEE d MMM' }}<br><span class="text-body-secondary">{{ p.startsAt | date: 'h:mm a' }} – {{ p.endsAt | date: 'h:mm a' }}</span></td>
                <td><strong>{{ p.students }}</strong>@for (a of p.audience; track $index) { <div class="text-body-secondary">{{ aText(a) }}</div> }</td>
                <td>
                  <span class="badge" [class.text-bg-success]="p.status === 'APPROVED'" [class.text-bg-warning]="p.status === 'SUBMITTED'" [class.text-bg-secondary]="p.status === 'AWAITING_PAPER'">{{ label(p.status) }}</span>
                  @if (p.testId) { <div class="text-body-secondary">{{ p.questions }} questions · {{ p.maxMarks }} marks · {{ p.durationMinutes }} min</div> }
                  @if (p.uploadedBy) { <div class="text-body-secondary">by {{ p.uploadedBy }}</div> }
                  @if (p.reviewNote) { <div class="text-danger"><i class="bi bi-chat-left-text me-1"></i>{{ p.reviewNote }}</div> }
                </td>
                <td class="d-none d-lg-table-cell text-body-secondary">{{ proctor(p.proctoring) }}</td>
                <td class="text-end text-nowrap">
                  @if (p.canUpload) {
                    <label class="btn btn-sm btn-outline-primary mb-0 me-1" [class.disabled]="busy()"><i class="bi bi-upload me-1"></i>{{ p.testId ? 'Replace paper' : 'Upload paper' }}
                      <input type="file" class="visually-hidden" accept=".xlsx,.json" (change)="upload(p, $event)" /></label>
                  }
                  @if (canRun() && d.cycle.status === 'PUBLISHED') { <button class="btn btn-sm btn-outline-secondary me-1" (click)="openAdd(p)"><i class="bi bi-person-plus me-1"></i>Add a student</button> }
                  @if (canRun() && d.cycle.status === 'DRAFT') {
                    @if (p.status === 'SUBMITTED') {
                      <button class="btn btn-sm btn-success me-1" (click)="approve(p)">Approve</button>
                      <button class="btn btn-sm btn-outline-danger me-1" (click)="sendBack(p)">Send back</button>
                    }
                    <button class="btn btn-sm btn-outline-secondary me-1" (click)="openPaper(p)" aria-label="Edit paper"><i class="bi bi-pencil"></i></button>
                    <button class="btn btn-sm btn-outline-danger" (click)="removePaper(p)" aria-label="Delete paper"><i class="bi bi-trash"></i></button>
                  }
                </td>
              </tr>
            } @empty { <tr><td colspan="6" class="text-center text-body-secondary py-4">No papers yet.@if (canRun() && d.cycle.status === 'DRAFT') { Add the first one with <strong>Add paper</strong>. }</td></tr> }
          </tbody>
        </table>
      </div>
      @if (!canRun()) { <p class="small text-body-secondary mt-2 mb-0">You see the papers of your department. A teacher uploads the paper of a subject given to them; the examination head or coordinator approves it.</p> }
      @else if (d.cycle.status === 'DRAFT') {
        <p class="small text-body-secondary mt-2 mb-0"><i class="bi bi-info-circle me-1"></i>The paper file is an Excel or JSON file with the questions, the same format as the placement tests. A teacher can upload it
          for their own subject; you approve it here. If you upload it yourself it is approved at once.</p>
      }
    } @else { <div class="text-center py-5"><span class="spinner-border"></span></div> }

    <pm-modal [open]="!!addFor()" [title]="'Add a student to ' + (addFor()?.subjectCode ?? '')" (closed)="addFor.set(null)">
      <p class="small text-body-secondary">For a student who joined late. The student is told, and sees the exam in Examinations.</p>
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <label class="form-label small fw-semibold" for="ad-roll">Roll number</label>
      <input id="ad-roll" class="form-control" [ngModel]="addRoll()" (ngModelChange)="addRoll.set($event)" (keyup.enter)="addStudent()" />
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="addFor.set(null)">Cancel</button><button class="btn btn-primary btn-sm" [disabled]="busy() || !addRoll().trim()" (click)="addStudent()">Add student</button></div>
    </pm-modal>

    <pm-modal [open]="paperOpen()" [title]="editing() ? 'Edit paper' : 'Add a paper'" size="lg" (closed)="paperOpen.set(false)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <div class="row g-2 mb-3">
        <div class="col-md-6"><label class="form-label small fw-semibold" for="pp-subject">Subject</label>
          <select id="pp-subject" class="form-select" [ngModel]="subjectId()" (ngModelChange)="onSubject($event)">
            <option value="" disabled>Choose a subject</option>@for (s of subjects(); track s.id) { <option [value]="s.id">{{ s.code }} · {{ s.name }}</option> }</select>
          @if (!subjects().length) { <div class="form-text">No subjects yet. Add them under <a routerLink="/exam/subjects" (click)="paperOpen.set(false)">Subjects</a>.</div> }</div>
        <div class="col-6 col-md-3"><label class="form-label small fw-semibold" for="pp-start">Starts</label><input id="pp-start" type="datetime-local" class="form-control" [(ngModel)]="startsAt" /></div>
        <div class="col-6 col-md-3"><label class="form-label small fw-semibold" for="pp-end">Students can start until</label><input id="pp-end" type="datetime-local" class="form-control" [(ngModel)]="endsAt" /></div>
      </div>

      @if (isElective()) { <div class="alert alert-info small py-2"><i class="bi bi-mortarboard me-1"></i><strong>Elective.</strong> The paper goes only to the students registered for this subject ({{ electiveCount() }} so far). You can limit it
        further to a department, batch or section, but you do not have to.</div> }
      <div class="small fw-semibold mb-1">{{ isElective() ? 'Limit it to (optional)' : 'Which students take it?' }}</div>
      @for (g of groups(); track $index; let gi = $index) {
        <div class="border rounded-3 p-2 mb-2">
          <div class="row g-2 align-items-end">
            <div class="col-5"><label class="form-label small mb-0" [attr.for]="'pp-dept' + gi">Department</label>
              <select class="form-select form-select-sm" [id]="'pp-dept' + gi" [ngModel]="g.branchId" (ngModelChange)="setGroup(gi, { branchId: $event, all: true, sectionIds: emptySet })">
                @for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }} · {{ d.name }}</option> }</select></div>
            <div class="col-4"><label class="form-label small mb-0" [attr.for]="'pp-batch' + gi">Batch (passing year)</label>
              <select class="form-select form-select-sm" [id]="'pp-batch' + gi" [ngModel]="g.batchYear" (ngModelChange)="setGroup(gi, { batchYear: +$event, all: true, sectionIds: emptySet })">
                @for (y of years; track y) { <option [ngValue]="y">{{ y }}</option> }</select></div>
            <div class="col-3 text-end">@if (groups().length > 1 || isElective()) { <button class="btn btn-sm btn-link text-danger" (click)="dropGroup(gi)">Remove</button> }</div>
          </div>
          <div class="mt-2 d-flex flex-wrap gap-3 small align-items-center">
            <label class="form-check mb-0"><input type="checkbox" class="form-check-input" [checked]="g.all" (change)="setGroup(gi, { all: true, sectionIds: emptySet })" /> <span class="form-check-label">All sections</span></label>
            @for (s of sectionsFor(g); track s.id) {
              <label class="form-check mb-0"><input type="checkbox" class="form-check-input" [checked]="g.sectionIds.has(s.id)" (change)="toggleSection(gi, s.id)" /> <span class="form-check-label">Section {{ s.name }}</span></label>
            } @empty { <span class="text-body-secondary">No sections created for this batch yet.</span> }
          </div>
        </div>
      }
      <button class="btn btn-sm btn-outline-secondary mb-3" (click)="addGroup()"><i class="bi bi-plus-lg me-1"></i>{{ isElective() && !groups().length ? 'Limit to a department, batch or section' : 'Add another department or batch' }}</button>

      <div class="small fw-semibold mb-1">How is it proctored?</div>
      <div class="d-flex flex-wrap gap-2 mb-2">
        @for (pr of presets; track pr.key) { <button type="button" class="btn btn-sm" [class.btn-primary]="presetKey() === pr.key" [class.btn-outline-secondary]="presetKey() !== pr.key" (click)="applyPreset(pr.value)" [title]="pr.hint">{{ pr.label }}</button> }
      </div>
      <div class="row g-1 small">
        <div class="col-md-6"><label class="form-check form-switch"><input class="form-check-input" type="checkbox" [ngModel]="proctorState().camera" (ngModelChange)="setProctor('camera', $event)" /> <span class="form-check-label">Camera: no face, more than one face, looking away</span></label></div>
        <div class="col-md-6"><label class="form-check form-switch"><input class="form-check-input" type="checkbox" [ngModel]="proctorState().voice" (ngModelChange)="setProctor('voice', $event)" /> <span class="form-check-label">Microphone: someone speaking</span></label></div>
        <div class="col-md-6"><label class="form-check form-switch"><input class="form-check-input" type="checkbox" [ngModel]="proctorState().tabSwitch" (ngModelChange)="setProctor('tabSwitch', $event)" /> <span class="form-check-label">Leaving the test (tab or app switch)</span></label></div>
        <div class="col-md-6"><label class="form-check form-switch"><input class="form-check-input" type="checkbox" [ngModel]="proctorState().screen" (ngModelChange)="setProctor('screen', $event)" /> <span class="form-check-label">Screen share with screenshots</span></label></div>
        <div class="col-md-6"><label class="form-check form-switch"><input class="form-check-input" type="checkbox" [ngModel]="proctorState().fullscreen" (ngModelChange)="setProctor('fullscreen', $event)" /> <span class="form-check-label">Full screen</span></label></div>
        @if (proctorState().tabSwitch) {
          <div class="col-md-6 d-flex align-items-center gap-2"><label class="mb-0" for="pp-mtw">Warnings before auto-submit</label>
            <input id="pp-mtw" type="number" min="0" max="10" class="form-control form-control-sm" style="width: 5rem" [ngModel]="proctorState().maxTabWarnings" (ngModelChange)="setProctor('maxTabWarnings', $event)" /></div>
        }
      </div>
      <div pmFooter>
        <button class="btn btn-outline-secondary btn-sm" (click)="paperOpen.set(false)">Cancel</button>
        <button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="savePaper()">@if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> }Save paper</button>
      </div>
    </pm-modal>

    <pm-modal [open]="editOpen()" title="Edit the exam round" (closed)="editOpen.set(false)">
      <div class="mb-3"><label class="form-label small fw-semibold" for="ec-kind">Kind</label>
        <select id="ec-kind" class="form-select" [ngModel]="editKind()" (ngModelChange)="editKind.set($event)">@for (k of kinds; track k.kind) { <option [ngValue]="k.kind">{{ k.label }}</option> }</select></div>
      <div class="mb-3"><label class="form-label small fw-semibold" for="ec-name">Name</label>
        <input id="ec-name" class="form-control" maxlength="150" [ngModel]="editName()" (ngModelChange)="editName.set($event)" /></div>
      <div class="mb-1"><label class="form-label small fw-semibold" for="ec-year">Academic year</label>
        <input id="ec-year" class="form-control" placeholder="2026-27" [ngModel]="editYear()" (ngModelChange)="editYear.set($event)" />
        @if (editYear() && !yearOk()) { <div class="small text-danger mt-1">Write it like 2026-27.</div> }</div>
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="editOpen.set(false)">Cancel</button>
        <button class="btn btn-primary btn-sm" [disabled]="busy() || !editName().trim() || !yearOk()" (click)="saveEdit()">Save changes</button></div>
    </pm-modal>`,
})
export class ExamCycle implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  private router = inject(Router);
  /** The route parameter (:id). */
  id = input.required<string>();
  readonly presets = PROCTOR_PRESETS;
  readonly emptySet = new Set<string>();
  readonly years = Array.from({ length: 8 }, (_, i) => new Date().getFullYear() - 1 + i);
  label = (s: keyof typeof PAPER_STATUS_LABEL) => PAPER_STATUS_LABEL[s];
  proctor = proctorSummary;
  aText = audienceText;
  detail = signal<CycleDetail | null>(null);
  results = signal<PaperResultRow[]>([]);
  resultsLoaded = signal(false);
  late = signal<LateView | null>(null);
  /** Papers whose window has ended and whose marks are not locked yet (the server skips a paper that still has answers to mark). */
  lockable = computed(() => this.results().filter(r => !r.locked && this.closed(r)).length);
  readyToRelease = computed(() => this.results().filter(r => r.locked && !r.released).length);
  check = signal<PublishCheck | null>(null);
  subjects = signal<SubjectView[]>([]);
  depts = signal<Dept[]>([]);
  sections = signal<SectionView[]>([]);
  busy = signal(false);
  error = signal('');
  paperOpen = signal(false);
  editing = signal<PaperView | null>(null);
  subjectId = signal('');
  isElective = computed(() => !!this.subjects().find(x => x.id === this.subjectId())?.elective);
  electiveCount = computed(() => this.subjects().find(x => x.id === this.subjectId())?.registered ?? 0);
  groups = signal<Group[]>([]);
  proctorState = signal<Proctoring>(PROCTOR_PRESETS[2].value);
  startsAt = '';
  endsAt = '';
  canRun = computed(() => !!this.svc.me()?.permissions.runExams);
  presetKey = computed(() => {
    const p = this.proctorState();
    return PROCTOR_PRESETS.find(x => x.value.camera === p.camera && x.value.voice === p.voice && x.value.tabSwitch === p.tabSwitch && x.value.screen === p.screen && x.value.fullscreen === p.fullscreen)?.key ?? '';
  });

  ngOnInit(): void {
    this.reload();
    this.svc.subjects().subscribe(s => this.subjects.set(s));
    this.svc.departments().subscribe(d => this.depts.set(d));
    this.svc.sections().subscribe(s => this.sections.set(s));
  }

  reload(): void {
    this.svc.cycle(this.id()).subscribe({ next: d => { this.detail.set(d); this.refreshCheck(d); }, error: () => this.router.navigateByUrl('/exam/cycles') });
  }

  private refreshCheck(d: CycleDetail): void {
    if (d.cycle.status === 'PUBLISHED') this.svc.results(this.id()).subscribe({ next: r => { this.results.set(r); this.resultsLoaded.set(true); }, error: () => this.resultsLoaded.set(true) });
    else this.results.set([]);
    if (this.canRun() && d.cycle.status === 'PUBLISHED') this.svc.late(this.id()).subscribe({ next: l => this.late.set(l), error: () => this.late.set(null) });
    else this.late.set(null);
    if (this.canRun() && d.cycle.status === 'DRAFT') this.svc.check(this.id()).subscribe({ next: c => this.check.set(c), error: () => this.check.set(null) });
    else this.check.set(null);
  }

  // ---- paper dialog
  openPaper(p: PaperView | null): void {
    this.editing.set(p);
    this.error.set('');
    this.subjectId.set(p?.subjectId ?? '');
    this.startsAt = p ? toLocal(p.startsAt) : '';
    this.endsAt = p ? toLocal(p.endsAt) : '';
    this.proctorState.set(p ? { ...p.proctoring } : { ...PROCTOR_PRESETS[2].value });
    this.groups.set(p ? p.audience.map(a => ({ branchId: a.branchId, batchYear: a.batchYear, all: a.sectionIds.length === 0, sectionIds: new Set(a.sectionIds) })) : [this.newGroup()]);
    this.paperOpen.set(true);
  }

  private newGroup(): Group {
    const last = this.groups().at(-1);
    return { branchId: last?.branchId ?? this.depts()[0]?.id ?? '', batchYear: last?.batchYear ?? this.years[1], all: true, sectionIds: new Set() };
  }

  /** An elective needs no student groups (the registered students are the audience); a common subject needs at least one. */
  onSubject(id: string): void {
    this.subjectId.set(id);
    if (this.isElective()) { if (!this.editing()) this.groups.set([]); } else if (!this.groups().length) this.groups.set([this.newGroup()]);
  }

  addGroup(): void { this.groups.update(g => [...g, this.newGroup()]); }
  dropGroup(i: number): void { this.groups.update(g => g.filter((_, k) => k !== i)); }
  setGroup(i: number, patch: Partial<Group>): void { this.groups.update(g => g.map((x, k) => k === i ? { ...x, ...patch, sectionIds: new Set(patch.sectionIds ?? x.sectionIds) } : x)); }
  sectionsFor(g: Group): SectionView[] { return this.sections().filter(s => s.branchId === g.branchId && s.batchYear === g.batchYear); }

  toggleSection(i: number, id: string): void {
    const g = this.groups()[i];
    const n = new Set(g.sectionIds);
    if (n.has(id)) n.delete(id); else n.add(id);
    this.setGroup(i, { sectionIds: n, all: n.size === 0 });
  }

  applyPreset(v: Proctoring): void { this.proctorState.set({ ...v }); }
  setProctor<K extends keyof Proctoring>(k: K, v: Proctoring[K]): void { this.proctorState.update(p => ({ ...p, [k]: v })); }

  savePaper(): void {
    const audience: AudienceRule[] = this.groups().map(g => ({ branchId: g.branchId, batchYear: g.batchYear, sectionIds: g.all ? [] : [...g.sectionIds] }));
    if (!this.subjectId() || !this.startsAt || !this.endsAt) { this.error.set('Choose the subject and when the exam starts and ends.'); return; }
    if (!audience.length && !this.isElective()) { this.error.set('Choose the students: a department and a batch.'); return; }
    if (audience.some(a => !a.branchId)) { this.error.set('Choose the department of the students.'); return; }
    const p = this.proctorState();
    const body = { subjectId: this.subjectId(), startsAt: new Date(this.startsAt).toISOString(), endsAt: new Date(this.endsAt).toISOString(), audience,
      proctoring: { ...p, maxTabWarnings: p.tabSwitch ? (p.maxTabWarnings ?? 2) : null, maxAiWarnings: p.camera || p.voice ? (p.maxAiWarnings ?? 5) : null } };
    this.busy.set(true);
    this.error.set('');
    const e = this.editing();
    (e ? this.svc.updatePaper(e.id, body) : this.svc.addPaper(this.id(), body)).subscribe({
      next: () => { this.busy.set(false); this.paperOpen.set(false); this.toast.success('Paper saved'); this.reload(); },
      error: (er: AppError) => { this.busy.set(false); this.error.set(er.message); },
    });
  }

  // ---- paper actions
  upload(p: PaperView, ev: Event): void {
    const input = ev.target as HTMLInputElement;
    const f = input.files?.[0];
    input.value = '';
    if (!f) return;
    this.busy.set(true);
    this.svc.uploadPaper(p.id, f).subscribe({
      next: r => { this.busy.set(false); this.toast.success(r.status === 'APPROVED' ? 'Paper uploaded and approved' : 'Paper uploaded. It waits for approval.'); this.reload(); },
      error: () => this.busy.set(false),
    });
  }

  approve(p: PaperView): void { this.svc.approvePaper(p.id).subscribe(() => { this.toast.success('Paper approved'); this.reload(); }); }

  async sendBack(p: PaperView): Promise<void> {
    const r = await this.confirm.ask({ title: `Send back ${p.subjectCode}?`, message: 'The paper is removed and the teacher uploads it again. Tell them what to fix.', confirmText: 'Send back', tone: 'danger',
      inputLabel: 'What should be fixed?', inputRequired: true, inputMinLength: 3 });
    if (r.ok) this.svc.rejectPaper(p.id, r.value).subscribe(() => { this.toast.success('Paper sent back'); this.reload(); });
  }

  async removePaper(p: PaperView): Promise<void> {
    const r = await this.confirm.ask({ title: `Delete the ${p.subjectCode} paper?`, message: 'Its questions are deleted too.', confirmText: 'Delete', tone: 'danger' });
    if (r.ok) this.svc.deletePaper(p.id).subscribe(() => { this.toast.success('Paper deleted'); this.reload(); });
  }

  // ---- a student who joined late
  addFor = signal<PaperView | null>(null);
  addRoll = signal('');
  openAdd(p: PaperView): void { this.addRoll.set(''); this.error.set(''); this.addFor.set(p); }

  addStudent(): void {
    const p = this.addFor(), roll = this.addRoll().trim();
    if (!p || !roll) return;
    this.busy.set(true);
    this.error.set('');
    this.svc.students({ q: roll }, 0, 10).subscribe({
      next: page => {
        const st = page.content.find(x => x.rollNumber.toLowerCase() === roll.toLowerCase());
        if (!st) { this.busy.set(false); this.error.set('No student with this roll number.'); return; }
        this.svc.addStudentToPaper(p.id, st.id).subscribe({
          next: n => { this.busy.set(false); this.addFor.set(null); this.toast.success(`${st.name} added. ${n} students have this paper now.`); this.reload(); },
          error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
        });
      },
      error: () => this.busy.set(false),
    });
  }

  // ---- exam day and results
  closed(r: PaperResultRow): boolean { return new Date(r.endsAt).getTime() <= Date.now(); }

  download(r: PaperResultRow): void { this.svc.downloadMarks(r.paperId, 'marks-' + r.subjectCode); }

  async release(paperIds: string[] | null, on: boolean): Promise<void> {
    const r = await this.confirm.ask({
      title: on ? 'Release the results?' : 'Hide the results?', confirmText: on ? 'Release' : 'Hide', tone: on ? 'primary' : 'danger',
      message: on ? 'The students who took the paper see their score, and each is told once. Students who were absent see nothing to open.' : 'The students cannot see their scores until you release them again.',
    });
    if (!r.ok) return;
    this.busy.set(true);
    this.svc.release(this.id(), paperIds, on).subscribe({
      next: out => { this.busy.set(false); const n = out.filter(o => o.changed).length; this.toast.success(n === 0 ? 'Nothing changed' : on ? `Results released for ${n} paper${n === 1 ? '' : 's'}` : 'Results hidden'); this.reload(); },
      error: () => this.busy.set(false),
    });
  }

  lateCodes(l: LateView): string { return l.papers.map(p => p.subjectCode).join(', '); }
  sheet(f: 'xlsx' | 'pdf'): void { this.svc.resultSheet(this.id(), f).subscribe(); }
  hallTickets(): void { this.svc.hallTickets(this.id()).subscribe(); }
  addLate(): void {
    this.busy.set(true);
    this.svc.addLate(this.id()).subscribe({
      next: a => { this.busy.set(false); this.toast.success(a.students === 0 ? 'Nobody was missing' : `${a.students} student${a.students === 1 ? '' : 's'} added and told`); this.reload(); },
      error: () => this.busy.set(false),
    });
  }
  async lockAll(): Promise<void> {
    const r = await this.confirm.ask({ title: 'Lock the marks of every ready paper?', confirmText: 'Lock', tone: 'primary',
      message: 'Papers that still have answers to mark are skipped and tell you why. A locked paper can be released to the students afterwards.' });
    if (!r.ok) return;
    this.busy.set(true);
    this.svc.lockAll(this.id()).subscribe({
      next: out => {
        this.busy.set(false); const n = out.filter(o => o.locked).length, skipped = out.filter(o => !o.locked && !o.alreadyLocked);
        this.toast.success(`${n} paper${n === 1 ? '' : 's'} locked` + (skipped.length ? `, ${skipped.length} skipped (${skipped.map(o => o.subjectCode + ': ' + (o.reason ?? '')).join('; ')})` : ''));
        this.reload();
      },
      error: () => this.busy.set(false),
    });
  }
  releaseAll(): Promise<void> { return this.release(null, true); }

  // ---- round actions
  async publish(): Promise<void> {
    const c = this.check();
    if (!c?.ready) return;
    const r = await this.confirm.ask({ title: `Publish ${this.detail()?.cycle.name}?`, confirmText: 'Publish', tone: 'primary',
      message: `${c.papers.length} paper${c.papers.length === 1 ? '' : 's'} open to ${c.totalStudents} student${c.totalStudents === 1 ? '' : 's'}. Each student is told once. You can withdraw the round until a student starts a paper.` });
    if (!r.ok) return;
    this.busy.set(true);
    this.svc.publish(this.id()).subscribe({
      next: d => { this.busy.set(false); this.detail.set(d); this.check.set(null); this.toast.success('Published. Students were notified.'); },
      error: () => { this.busy.set(false); this.reload(); },
    });
  }

  async withdraw(): Promise<void> {
    const r = await this.confirm.ask({ title: `Withdraw ${this.detail()?.cycle.name}?`, confirmText: 'Withdraw', tone: 'danger',
      message: 'Students stop seeing these exams and are told. You can publish again later. This is not possible once a student has started a paper.' });
    if (!r.ok) return;
    this.busy.set(true);
    this.svc.unpublish(this.id()).subscribe({
      next: d => { this.busy.set(false); this.detail.set(d); this.refreshCheck(d); this.toast.success('Withdrawn'); },
      error: () => this.busy.set(false),
    });
  }

  // ---- edit the round (draft only: a published round is withdrawn first)
  readonly kinds = CYCLE_KINDS;
  editOpen = signal(false);
  editName = signal('');
  editKind = signal<CycleKind>('SESSIONAL_1');
  editYear = signal('');
  yearOk = computed(() => /^\d{4}-\d{2}$/.test(this.editYear().trim()));

  openEdit(): void {
    const c = this.detail()?.cycle; if (!c) return;
    this.editName.set(c.name); this.editKind.set(c.kind); this.editYear.set(c.academicYear); this.editOpen.set(true);
  }

  saveEdit(): void {
    this.busy.set(true);
    this.svc.updateCycle(this.id(), { name: this.editName().trim(), kind: this.editKind(), academicYear: this.editYear().trim() }).subscribe({
      next: () => { this.busy.set(false); this.editOpen.set(false); this.toast.success('Exam round saved'); this.reload(); },
      error: () => this.busy.set(false), // the error toast comes from the HTTP interceptor
    });
  }

  async removeCycle(): Promise<void> {
    const r = await this.confirm.ask({ title: `Delete ${this.detail()?.cycle.name}?`, message: 'The round, its papers and their questions are deleted.', confirmText: 'Delete', tone: 'danger' });
    if (r.ok) this.svc.deleteCycle(this.id()).subscribe(() => { this.toast.success('Exam round deleted'); this.router.navigateByUrl('/exam/cycles'); });
  }
}

/** An ISO instant as the value of a datetime-local input, in the browser's time zone. */
function toLocal(iso: string): string {
  const d = new Date(iso);
  const z = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${z(d.getMonth() + 1)}-${z(d.getDate())}T${z(d.getHours())}:${z(d.getMinutes())}`;
}
