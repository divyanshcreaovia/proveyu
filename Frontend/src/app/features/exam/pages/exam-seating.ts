import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { SeatingView } from '../exam.models';
import { Pager, pageOf } from '../../../shared/ui/pager';

/** The seats of one paper: choose the labs, arrange (students in roll number order), tell the students, and print the list for the lab door. */
@Component({
  selector: 'pm-exam-seating',
  imports: [DatePipe, FormsModule, RouterLink, Pager],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <a routerLink="/exam/cycles" class="small text-decoration-none"><i class="bi bi-arrow-left me-1"></i>Exam rounds</a>
    @if (v(); as s) {
      <div class="pm-card p-3 p-md-4 my-2 d-flex flex-wrap align-items-center gap-3">
        <div class="flex-grow-1 min-w-0"><h2 class="h5 fw-bold mb-0">Seating · {{ s.subjectCode }} {{ s.subjectName }}</h2>
          <div class="small text-body-secondary">{{ s.startsAt | date: 'EEE d MMM, h:mm a' }} – {{ s.endsAt | date: 'h:mm a' }}</div></div>
        <span class="badge text-bg-light border">{{ s.seated }} seated</span>
        @if (s.unseated) { <span class="badge text-bg-warning">{{ s.unseated }} without a seat</span> }
        @if (s.sentAt) { <span class="badge text-bg-success">Told to the students</span> }
      </div>

      @if (canRun()) {
        <div class="pm-card p-3 mb-3">
          <div class="fw-semibold small mb-1">Labs for this exam</div>
          @if (!s.labs.length) { <p class="small mb-0">No labs yet. Add them under <a routerLink="/exam/labs">Labs</a>.</p> }
          @else {
            <div class="d-flex flex-wrap gap-3 mb-2">@for (l of s.labs; track l.id) {
              <label class="form-check small"><input type="checkbox" class="form-check-input" [checked]="picked().has(l.id)" (change)="toggle(l.id)" /> <span class="form-check-label">{{ l.name }} <span class="text-body-secondary">({{ l.capacity }} seats)</span></span></label> }</div>
            <div class="small text-body-secondary mb-2">Students are seated in roll number order, filling the labs one after the other. A seat used by another exam at the same time is not given.</div>
            <div class="d-flex flex-wrap gap-2">
              <button class="btn btn-primary btn-sm" [disabled]="busy() || !picked().size" (click)="arrange(false)"><i class="bi bi-grid-3x3-gap me-1"></i>{{ s.seated ? 'Seat the students without a seat' : 'Arrange seats' }}</button>
              @if (s.seated) { <button class="btn btn-outline-secondary btn-sm" [disabled]="busy() || !picked().size" (click)="reshuffle()">Arrange everyone again</button> }
              @if (s.seated) { <button class="btn btn-success btn-sm ms-md-auto" [disabled]="busy()" (click)="send()"><i class="bi bi-send me-1"></i>{{ s.sentAt ? 'Send the seats again' : 'Tell the students their seats' }}</button> }
              @if (s.seated && !s.sentAt) { <button class="btn btn-outline-danger btn-sm" [disabled]="busy()" (click)="clear()">Clear</button> }
            </div>
          }
        </div>
      }

      <div class="d-flex flex-wrap gap-2 mb-2 align-items-center">
        <input type="search" class="form-control form-control-sm" style="max-width: 240px" placeholder="Find a student, lab or seat" aria-label="Find a student, lab or seat" [ngModel]="q()" (ngModelChange)="q.set($event); page.set(0)" />
        <button class="btn btn-outline-secondary btn-sm" (click)="print(s)" [disabled]="!s.seated"><i class="bi bi-printer me-1"></i>Print</button>
        <button class="btn btn-outline-secondary btn-sm" (click)="download(s)" [disabled]="!s.seated"><i class="bi bi-download me-1"></i>Excel / CSV</button>
      </div>
      <div class="table-responsive pm-card">
        <table class="table table-sm align-middle small mb-0">
          <thead><tr><th>Roll no</th><th>Student</th><th>Section</th><th>Lab</th><th>Seat</th></tr></thead>
          <tbody>@for (r of pageRows(); track r.studentId) {
            <tr><td class="fw-semibold">{{ r.rollNumber }}</td><td>{{ r.name }}</td><td>{{ r.sectionName ?? '-' }}</td>
              <td>{{ r.labName ?? '-' }}</td><td>@if (r.seatNo) { <strong>{{ r.seatNo }}</strong> } @else { <span class="text-warning-emphasis">Not seated</span> }</td></tr>
          } @empty { <tr><td colspan="5" class="text-center text-body-secondary py-4">{{ q() ? 'No student matches.' : 'No students.' }}</td></tr> }</tbody>
        </table>
      </div>
      <pm-pager [total]="rows().length" [(page)]="page" [(size)]="size" [sizes]="[25, 50, 100]" />
    } @else { <div class="text-center py-5"><span class="spinner-border"></span></div> }`,
})
export class ExamSeating implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  id = input.required<string>();
  v = signal<SeatingView | null>(null);
  picked = signal<Set<string>>(new Set());
  busy = signal(false);
  canRun = computed(() => !!this.svc.me()?.permissions.runExams);
  /** Search and pages: a paper of a whole year has 1000+ students. Print and download still use every student. */
  q = signal('');
  page = signal(0);
  size = signal(50);
  rows = computed(() => {
    const q = this.q().trim().toLowerCase(); const all = this.v()?.students ?? [];
    return q ? all.filter(r => `${r.rollNumber} ${r.name} ${r.labName ?? ''} ${r.seatNo ?? ''}`.toLowerCase().includes(q)) : all;
  });
  pageRows = computed(() => pageOf(this.rows(), this.page(), this.size()));

  ngOnInit(): void { this.svc.seating(this.id()).subscribe(s => { this.v.set(s); this.pickUsed(s); }); }

  /** The labs already used by this paper start ticked. */
  private pickUsed(s: SeatingView): void {
    const used = new Set(s.students.filter(r => r.labId).map(r => r.labId!));
    this.picked.set(used.size ? used : new Set(s.labs.length === 1 ? [s.labs[0].id] : []));
  }

  toggle(id: string): void { const n = new Set(this.picked()); if (n.has(id)) n.delete(id); else n.add(id); this.picked.set(n); }

  private ordered(): string[] { return (this.v()?.labs ?? []).filter(l => this.picked().has(l.id)).map(l => l.id); }

  private done(s: SeatingView, msg: string): void { this.busy.set(false); this.v.set(s); this.toast.success(msg); }

  arrange(reshuffle: boolean): void {
    this.busy.set(true);
    this.svc.arrangeSeats(this.id(), this.ordered(), reshuffle).subscribe({ next: s => this.done(s, 'Seats arranged'), error: (e: AppError) => { this.busy.set(false); this.toast.error(e.message); } });
  }

  async reshuffle(): Promise<void> {
    const told = !!this.v()?.sentAt;
    const r = await this.confirm.ask({ title: 'Arrange everyone again?', confirmText: 'Arrange again', tone: told ? 'danger' : 'primary',
      message: told ? 'Seats change for students who were already told. They are told their new seat when you send the seats again.' : 'Every student is given a seat again.' });
    if (r.ok) this.arrange(true);
  }

  async send(): Promise<void> {
    const r = await this.confirm.ask({ title: 'Tell the students their seats?', confirmText: 'Send', tone: 'primary', message: 'Each seated student gets a notification with the lab and seat, and sees it on the exam in Examinations.' });
    if (!r.ok) return;
    this.busy.set(true);
    this.svc.sendSeats(this.id()).subscribe({ next: s => this.done(s, 'Seats sent to the students'), error: () => this.busy.set(false) });
  }

  async clear(): Promise<void> {
    const r = await this.confirm.ask({ title: 'Clear the seating?', confirmText: 'Clear', tone: 'danger', message: 'All seats of this paper are removed.' });
    if (r.ok) this.svc.clearSeats(this.id()).subscribe(s => this.done(s, 'Seating cleared'));
  }

  download(s: SeatingView): void { this.svc.downloadSeats(this.id(), 'seating-' + s.subjectCode); }

  /** A clean sheet for the lab door, in its own window (the portal's menus stay out of it). */
  print(s: SeatingView): void {
    const esc = (x: string) => x.replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] as string));
    const labs = new Map<string, typeof s.students>();
    for (const r of s.students) { if (!r.seatNo) continue; const k = r.labName ?? '-'; labs.set(k, [...(labs.get(k) ?? []), r]); }
    const when = new Date(s.startsAt).toLocaleString([], { weekday: 'short', day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' });
    const body = [...labs.entries()].map(([lab, rows]) => `<h2>${esc(lab)}</h2><table><thead><tr><th>Seat</th><th>Roll no</th><th>Name</th><th>Section</th></tr></thead><tbody>${
      rows.sort((a, b) => (a.seatNo ?? 0) - (b.seatNo ?? 0)).map(r => `<tr><td>${r.seatNo}</td><td>${esc(r.rollNumber)}</td><td>${esc(r.name)}</td><td>${esc(r.sectionName ?? '')}</td></tr>`).join('')}</tbody></table>`).join('');
    const w = window.open('', '_blank');
    if (!w) { this.toast.error('Allow pop-ups to print the list.'); return; }
    w.document.write(`<!doctype html><title>Seating ${esc(s.subjectCode)}</title><style>body{font:14px Arial,sans-serif;margin:24px}h1{font-size:20px;margin:0 0 4px}h2{font-size:16px;margin:22px 0 6px;page-break-before:always}h2:first-of-type{page-break-before:auto}
      table{border-collapse:collapse;width:100%}th,td{border:1px solid #999;padding:5px 8px;text-align:left}th{background:#eee}</style><h1>${esc(s.subjectCode)} · ${esc(s.subjectName)}</h1><div>${esc(when)}</div>${body}`);
    w.document.close();
    w.focus();
    w.print();
  }
}
