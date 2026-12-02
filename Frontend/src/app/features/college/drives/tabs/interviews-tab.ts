import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { InterviewScheduleService, canRemind } from '../../services/interview-schedule.service';
import { ApplicationService } from '../../services/application.service';
import { RoundService } from '../../services/round.service';
import { CollegeService } from '../../services/college.service';
import { ToastService } from '../../../../core/services/toast.service';
import { ConfirmService } from '../../../../shared/ui/confirm-dialog';
import { Application, Drive, Round, Slot, SlotStatus } from '../../../../core/models/college.models';
import { StatusBadge } from '../../../../shared/ui/status-badge';
import { EmptyState } from '../../../../shared/ui/states';
import { SlotForm } from '../../interviews/slot-form';
import { BulkBar } from '../../bulk/bulk-bar';
import { announceResult, fetchAll, matchRolls } from '../../bulk/bulk';

type Action = 'REMIND' | 'COMPLETED' | 'NO_SHOW' | 'CANCELLED';

const ASK: Record<Exclude<Action, 'REMIND'>, { title: string; button: string; message: string }> = {
  COMPLETED: { title: 'Mark as completed', button: 'Mark completed', message: 'The interview(s) are recorded as held.' },
  NO_SHOW: { title: 'Mark as no show', button: 'Mark no show', message: 'The student(s) did not turn up.' },
  CANCELLED: { title: 'Cancel', button: 'Cancel interview(s)', message: 'The student(s) are notified. A cancelled interview cannot be brought back; schedule a new one.' },
};

@Component({
  selector: 'pm-drive-interviews-tab',
  imports: [DatePipe, FormsModule, StatusBadge, EmptyState, SlotForm, BulkBar],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (college.canWrite()) {
      <div class="d-flex gap-2 mb-3 flex-wrap">
        <button class="btn btn-sm btn-primary" [disabled]="!candidates().length" (click)="openForm(null, false)"><i class="bi bi-calendar-plus"></i> Schedule interview</button>
        <button class="btn btn-sm btn-outline-primary" [disabled]="!unscheduled().length" (click)="openForm(null, true)">
          Bulk schedule those without an interview ({{ unscheduled().length }})</button>
      </div>
    }
    @if (slots().length) {
      <div class="d-flex flex-wrap gap-2 mb-2">
        <input type="search" class="form-control form-control-sm" style="max-width: 280px" placeholder="Search name, roll no, panel, room"
          aria-label="Search interviews" [ngModel]="find()" (ngModelChange)="find.set($event)" />
        <select class="form-select form-select-sm w-auto" aria-label="Interview status" [ngModel]="only()" (ngModelChange)="only.set($event); untick()">
          <option value="">All</option><option value="SCHEDULED">Scheduled</option><option value="COMPLETED">Completed</option>
          <option value="NO_SHOW">No show</option><option value="CANCELLED">Cancelled</option></select>
      </div>
    }
    @if (college.canWrite() && slots().length) {
      <pm-bulk-bar [count]="ticked().size" [total]="open().length" [busy]="busy()" [skipped]="skipped()" (selectAll)="tickAll()" (cleared)="untick()" (rolls)="tickRolls($event)">
        <button class="btn btn-sm btn-outline-secondary" [disabled]="!ticked().size" (click)="many('REMIND')"><i class="bi bi-bell"></i> Remind</button>
        <button class="btn btn-sm btn-outline-success" [disabled]="!ticked().size" (click)="many('COMPLETED')">Completed</button>
        <button class="btn btn-sm btn-outline-warning" [disabled]="!ticked().size" (click)="many('NO_SHOW')">No show</button>
        <button class="btn btn-sm btn-outline-danger" [disabled]="!ticked().size" (click)="many('CANCELLED')">Cancel</button>
      </pm-bulk-bar>
    }
    <div class="pm-it-list">
      @for (s of shown(); track s.id) {
        <div class="pm-it-row">
          @if (college.canWrite() && s.status === 'SCHEDULED') {
            <input type="checkbox" class="form-check-input" [attr.aria-label]="'Select interview of ' + s.studentName" [checked]="ticked().has(s.id)" (change)="tick(s.id)" />
          }
          <div class="pm-it-time"><strong>{{ s.startsAt | date: 'dd MMM' }}</strong><span>{{ s.startsAt | date: 'shortTime' }}–{{ s.endsAt | date: 'shortTime' }}</span></div>
          <div class="flex-grow-1 min-w-0 small"><strong>{{ s.studentName }}</strong> <span class="text-body-secondary">{{ s.rollNumber }}</span><br>
            <span class="text-body-secondary">{{ s.roundName ?? 'Interview' }} · {{ s.panelName ?? 'No panel' }} · {{ s.room ?? '' }}
              @if (s.meetingLink) { <a [href]="s.meetingLink" target="_blank" rel="noopener">link</a> } @if (s.rescheduleCount) { · rescheduled {{ s.rescheduleCount }}x }</span></div>
          <pm-status [value]="s.status" />
          @if (college.canWrite() && s.status === 'SCHEDULED') {
            <div class="btn-group btn-group-sm">
              <button class="btn btn-outline-secondary" (click)="openForm(s, false)" aria-label="Reschedule" title="Reschedule"><i class="bi bi-pencil"></i></button>
              @if (canRemind(s)) { <button class="btn btn-outline-secondary" (click)="remind(s)" aria-label="Send reminder" title="Send reminder"><i class="bi bi-bell"></i></button> }
              <button class="btn btn-outline-success" (click)="status(s, 'COMPLETED')" aria-label="Mark completed" title="Mark completed"><i class="bi bi-check2"></i></button>
              <button class="btn btn-outline-warning" (click)="status(s, 'NO_SHOW')" aria-label="No show" title="No show"><i class="bi bi-person-x"></i></button>
              <button class="btn btn-outline-danger" (click)="status(s, 'CANCELLED')" aria-label="Cancel" title="Cancel interview"><i class="bi bi-x"></i></button>
            </div>
          }
        </div>
      } @empty { <pm-empty-state icon="bi-calendar3" title="No interviews scheduled" text="Schedule interviews for students who are in process." /> }
    </div>
    <pm-slot-form [open]="formOpen()" [driveId]="drive().id" [slot]="editing()" [bulk]="bulkMode()" [applicants]="bulkMode() ? unscheduled() : candidates()" [rounds]="rounds()"
      (closed)="formOpen.set(false); load()" (saved)="formOpen.set(false); load()" />`,
  styles: [`
    .pm-it-row { display: flex; gap: .75rem; align-items: center; flex-wrap: wrap; padding: .65rem .8rem; background: var(--pm-card-bg, #fff);
      border: 1px solid var(--pm-card-border, #e2e8f0); border-radius: 14px; box-shadow: var(--pm-card-shadow, 0 4px 16px rgba(0,0,0,.02)); margin-bottom: .5rem; }
    .pm-it-time { display: flex; flex-direction: column; min-width: 92px; font-size: .8rem; }
  `],
})
export class DriveInterviewsTab implements OnInit {
  private svc = inject(InterviewScheduleService);
  private apps = inject(ApplicationService);
  private roundsSvc = inject(RoundService);
  college = inject(CollegeService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  drive = input.required<Drive>();
  slots = signal<Slot[]>([]);
  candidates = signal<Application[]>([]);
  rounds = signal<Round[]>([]);
  formOpen = signal(false);
  editing = signal<Slot | null>(null);
  bulkMode = signal(false);
  find = signal('');
  only = signal('');
  ticked = signal<ReadonlySet<string>>(new Set());
  busy = signal('');
  skipped = signal<string[]>([]);
  readonly canRemind = canRemind;

  shown = computed(() => {
    const q = this.find().trim().toLowerCase(), status = this.only();
    return this.slots().filter(s => (!status || s.status === status)
      && (!q || [s.studentName, s.rollNumber, s.panelName, s.room].some(v => v?.toLowerCase().includes(q))));
  });
  /** Only a scheduled interview can be acted on. */
  open = computed(() => this.shown().filter(s => s.status === 'SCHEDULED'));
  /** In process, with no interview still to be held. */
  unscheduled = computed(() => {
    const booked = new Set(this.slots().filter(s => s.status === 'SCHEDULED').map(s => s.applicationId));
    return this.candidates().filter(a => !booked.has(a.id));
  });

  ngOnInit(): void {
    this.load();
    fetchAll(p => this.apps.list(this.drive().id, null, '', p, 500)).subscribe(all =>
      this.candidates.set(all.filter(a => a.status === 'IN_PROCESS' || a.status === 'SHORTLISTED')));
    this.roundsSvc.list(this.drive().id).subscribe(r => this.rounds.set(r));
  }
  load(): void { this.svc.forDrive(this.drive().id).subscribe(s => this.slots.set(s)); }
  openForm(s: Slot | null, bulk: boolean): void { this.editing.set(s); this.bulkMode.set(bulk); this.formOpen.set(true); }

  tick(id: string): void { this.ticked.update(s => { const n = new Set(s); if (!n.delete(id)) n.add(id); return n; }); }
  tickAll(): void { this.ticked.set(new Set(this.open().map(s => s.id))); }
  untick(): void { this.ticked.set(new Set()); this.skipped.set([]); }
  tickRolls(rolls: string[]): void {
    const { found, missing } = matchRolls(this.slots().filter(s => s.status === 'SCHEDULED'), rolls, s => s.rollNumber);
    this.ticked.set(new Set(found.map(s => s.id)));
    this.skipped.set(missing.map(r => `${r}: no scheduled interview in this drive`));
    this.toast.info(`${found.length} of ${rolls.length} selected`);
  }

  private async ask(action: Exclude<Action, 'REMIND'>, who: string): Promise<{ ok: boolean; value: string }> {
    const a = ASK[action];
    return this.confirm.ask({ title: `${a.title}: ${who}?`, message: a.message, confirmText: a.button,
      inputLabel: action === 'CANCELLED' ? 'Reason (the student sees it, optional)' : undefined, tone: action === 'CANCELLED' ? 'danger' : 'primary' });
  }

  async status(s: Slot, st: SlotStatus): Promise<void> {
    const r = await this.ask(st as Exclude<Action, 'REMIND'>, s.studentName ?? 'this interview');
    if (r.ok) this.svc.setStatus(s.id, st, r.value || undefined).subscribe(() => { this.toast.success('Interview updated'); this.load(); });
  }
  remind(s: Slot): void { this.svc.remind(s.id).subscribe(() => this.toast.success('Reminder sent')); }

  async many(action: Action): Promise<void> {
    const ids = [...this.ticked()];
    let reason: string | undefined;
    if (action !== 'REMIND') {
      const r = await this.ask(action, `${ids.length} interview(s)`);
      if (!r.ok) return;
      reason = r.value || undefined;
    }
    this.busy.set(action === 'REMIND' ? 'Sending reminders…' : 'Updating…');
    this.svc.bulkAction(ids, action, reason).subscribe({
      next: res => {
        this.busy.set('');
        this.ticked.set(new Set());
        this.skipped.set(res.skipped);
        announceResult(this.toast, res, action === 'REMIND' ? 'reminder(s) sent' : 'updated');
        this.load();
      },
      error: () => this.busy.set(''),
    });
  }
}
