import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { AppError } from '../../../core/api';
import { Modal } from '../../../shared/ui/modal';
import { HELP_KINDS, MyDuty, Roll } from '../exam.models';

/**
 * My duty: where I sit and when, the roll of the lab (present / absent for every seat), and the buttons to ask the examination head for help. An invigilator does not
 * watch the live proctoring: they are the person in the room, and tell the head when something is wrong.
 */
@Component({
  selector: 'pm-exam-duty',
  imports: [DatePipe, FormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    @if (loading()) { <div class="text-center py-5"><span class="spinner-border"></span></div> }
    @else if (!duties().length) {
      <div class="pm-card p-4 text-center text-body-secondary"><i class="bi bi-person-workspace fs-2 d-block mb-2"></i>
        <div class="fw-semibold">No duty for you yet</div><div class="small">When the examination head puts you on duty in a lab, it appears here and you are told.</div></div>
    }
    @for (d of duties(); track d.id) {
      <div class="pm-card p-3 p-md-4 mb-3" [class.border-success]="d.state === 'NOW'" [attr.data-duty]="d.id">
        <div class="d-flex flex-wrap align-items-center gap-2">
          <h2 class="h6 fw-bold mb-0"><i class="bi bi-pc-display me-1"></i>{{ d.labName }}</h2>
          <span class="badge" [class.text-bg-success]="d.state === 'NOW'" [class.text-bg-secondary]="d.state !== 'NOW'">{{ d.state === 'NOW' ? 'On duty now' : d.state === 'UPCOMING' ? 'Coming up' : 'Finished' }}</span>
          <span class="small text-body-secondary ms-auto">{{ d.startsAt | date: 'EEE d MMM, h:mm a' }} – {{ d.endsAt | date: 'h:mm a' }}</span>
        </div>
        @if (d.withYou.length) { <div class="small text-body-secondary mt-1"><i class="bi bi-people me-1"></i>With you: {{ d.withYou.join(', ') }}</div> }
        @if (d.note) { <div class="small mt-1"><i class="bi bi-info-circle me-1"></i>{{ d.note }}</div> }
        <div class="table-responsive mt-2">
          <table class="table table-sm small align-middle mb-2">
            <thead><tr><th>Paper in this lab</th><th>Time</th><th>Students seated</th></tr></thead>
            <tbody>@for (p of d.papers; track p.paperId) { <tr><td><strong>{{ p.code }}</strong> <span class="text-body-secondary">{{ p.subject }}</span></td><td>{{ p.startsAt | date: 'h:mm a' }} – {{ p.endsAt | date: 'h:mm a' }}</td><td>{{ p.seated }}</td></tr> }
              @empty { <tr><td colspan="3" class="text-body-secondary">No student is seated in this lab for this time yet.</td></tr> }</tbody>
          </table>
        </div>
        <div class="d-flex flex-wrap gap-2">
          <button class="btn btn-sm btn-primary" [attr.data-roll]="d.id" (click)="toggleRoll(d)"><i class="bi bi-card-checklist me-1"></i>{{ rollFor() === d.id ? 'Hide the roll' : 'Call the roll' }}</button>
          <button class="btn btn-sm btn-outline-danger" [attr.data-help]="d.id" (click)="openHelp(d)"><i class="bi bi-life-preserver me-1"></i>Ask for help</button>
        </div>
        @if (rollFor() === d.id && roll(); as r) {
          <div class="mt-3" id="roll-table">
            <div class="d-flex align-items-center gap-2 mb-2 small">
              <strong>{{ present() }}</strong> present · <strong>{{ absent() }}</strong> absent · <strong>{{ r.rows.length - present() - absent() }}</strong> not marked
              @if (!r.open) { <span class="badge text-bg-warning ms-2">The roll opens 30 minutes before the duty</span> }
              <button class="btn btn-sm btn-outline-secondary ms-auto" (click)="reloadRoll()"><i class="bi bi-arrow-clockwise"></i></button>
            </div>
            <div class="table-responsive"><table class="table table-sm align-middle small mb-0">
              <thead><tr><th>Seat</th><th>Student</th><th>Paper</th><th>Exam</th><th>Roll call</th></tr></thead>
              <tbody>
                @for (s of r.rows; track s.paperId + s.studentId) {
                  <tr>
                    <td>{{ s.seatNo }}</td><td>{{ s.studentName }}<br><span class="text-body-secondary">{{ s.rollNumber }}</span></td><td>{{ s.code }}</td>
                    <td><span class="badge" [class.text-bg-secondary]="s.attempt === 'NOT_STARTED'" [class.text-bg-success]="s.attempt === 'WRITING'" [class.text-bg-primary]="s.attempt === 'SUBMITTED'">{{ s.attempt === 'NOT_STARTED' ? 'Not started' : s.attempt === 'WRITING' ? 'Writing' : 'Submitted' }}</span></td>
                    <td class="text-nowrap">
                      <button class="btn btn-sm" [class.btn-success]="s.roll === 'PRESENT'" [class.btn-outline-success]="s.roll !== 'PRESENT'" [disabled]="!r.open" (click)="mark(s.paperId, s.studentId, 'PRESENT', s.roll)">Present</button>
                      <button class="btn btn-sm ms-1" [class.btn-danger]="s.roll === 'ABSENT'" [class.btn-outline-danger]="s.roll !== 'ABSENT'" [disabled]="!r.open" (click)="mark(s.paperId, s.studentId, 'ABSENT', s.roll)">Absent</button>
                    </td>
                  </tr>
                }
              </tbody></table></div>
          </div>
        }
      </div>
    }

    <pm-modal [open]="!!helpFor()" [title]="'Ask for help' + (helpFor() ? ' in ' + helpFor()!.labName : '')" (closed)="helpFor.set(null)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <div class="d-flex flex-wrap gap-2 mb-3">
        @for (k of kinds; track k.value) { <button type="button" class="btn btn-sm" [class.btn-danger]="helpKind() === k.value" [class.btn-outline-secondary]="helpKind() !== k.value" (click)="helpKind.set(k.value)"><i class="bi {{ k.icon }} me-1"></i>{{ k.label }}</button> }
      </div>
      <label class="form-label small fw-semibold" for="dh-text">What is happening?</label>
      <textarea id="dh-text" class="form-control form-control-sm" rows="4" maxlength="2000" [ngModel]="helpText()" (ngModelChange)="helpText.set($event)"></textarea>
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="helpFor.set(null)">Cancel</button>
        <button class="btn btn-danger btn-sm" id="dh-send" [disabled]="busy() || !helpText().trim()" (click)="sendHelp()">Send to the head</button></div>
    </pm-modal>`,
})
export class ExamDuty implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private destroy = inject(DestroyRef);
  readonly kinds = HELP_KINDS;
  duties = signal<MyDuty[]>([]);
  loading = signal(true);
  rollFor = signal('');
  roll = signal<Roll | null>(null);
  present = computed(() => this.roll()?.rows.filter(r => r.roll === 'PRESENT').length ?? 0);
  absent = computed(() => this.roll()?.rows.filter(r => r.roll === 'ABSENT').length ?? 0);
  helpFor = signal<MyDuty | null>(null);
  helpKind = signal('NETWORK');
  helpText = signal('');
  busy = signal(false);
  error = signal('');

  ngOnInit(): void {
    this.svc.myDuties().subscribe({ next: d => { this.duties.set(d); this.loading.set(false); const now = d.find(x => x.state === 'NOW'); if (now) this.toggleRoll(now); }, error: () => this.loading.set(false) });
    // the exam status of the students changes while the room is writing
    const t = setInterval(() => { if (this.rollFor()) this.reloadRoll(); }, 20000);
    this.destroy.onDestroy(() => clearInterval(t));
  }

  toggleRoll(d: MyDuty): void {
    if (this.rollFor() === d.id) { this.rollFor.set(''); this.roll.set(null); return; }
    this.rollFor.set(d.id); this.roll.set(null); this.reloadRoll();
  }

  reloadRoll(): void { const id = this.rollFor(); if (id) this.svc.roll(id).subscribe({ next: r => { if (this.rollFor() === id) this.roll.set(r); }, error: (e: AppError) => this.toast.error(e.message) }); }

  /** Pressing the same button again clears the mark. */
  mark(paperId: string, studentId: string, status: 'PRESENT' | 'ABSENT', now: string | null): void {
    this.svc.markRoll(this.rollFor(), { paperId, studentId, status: now === status ? 'CLEAR' : status }).subscribe({ next: () => this.reloadRoll(), error: (e: AppError) => this.toast.error(e.message) });
  }

  openHelp(d: MyDuty): void { this.error.set(''); this.helpKind.set('NETWORK'); this.helpText.set(''); this.helpFor.set(d); }

  sendHelp(): void {
    const d = this.helpFor(); if (!d) return;
    this.busy.set(true); this.error.set('');
    this.svc.askHelp({ category: this.helpKind(), text: this.helpText().trim(), labId: d.labId }).subscribe({
      next: () => { this.busy.set(false); this.helpFor.set(null); this.toast.success('The examination head and coordinators have been told'); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }
}
