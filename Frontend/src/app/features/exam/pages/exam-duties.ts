import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { Modal } from '../../../shared/ui/modal';
import { DutyRow, LabView, StaffRow } from '../exam.models';

interface Shift { key: string; startsAt: string; endsAt: string; labs: { labId: string; labName: string; rows: DutyRow[] }[]; }

/** The duty chart: who is in which lab in which shift. One to four people a lab; "copy" repeats a shift for the next one. */
@Component({
  selector: 'pm-exam-duties',
  imports: [FormsModule, DatePipe, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    @if (canRun()) {
      <div class="pm-card p-3 mb-3">
        <h2 class="h6 fw-bold mb-1">Put people on duty</h2>
        <p class="small text-body-secondary mb-2">Choose a lab, the people (one to four) and the shift. They are told, and they find the roll of the lab under <strong>My duty</strong>. They do not watch the live proctoring: they are the people in the room.</p>
        @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
        <div class="row g-2">
          <div class="col-md-3"><label class="form-label small fw-semibold" for="du-lab">Lab</label>
            <select id="du-lab" class="form-select form-select-sm" [ngModel]="labId()" (ngModelChange)="labId.set($event)"><option value="">Choose…</option>@for (l of labs(); track l.id) { <option [value]="l.id">{{ l.name }}</option> }</select></div>
          <div class="col-6 col-md-3"><label class="form-label small fw-semibold" for="du-from">From</label><input id="du-from" type="datetime-local" class="form-control form-control-sm" [ngModel]="from()" (ngModelChange)="from.set($event)" /></div>
          <div class="col-6 col-md-3"><label class="form-label small fw-semibold" for="du-to">To</label><input id="du-to" type="datetime-local" class="form-control form-control-sm" [ngModel]="to()" (ngModelChange)="to.set($event)" /></div>
          <div class="col-md-3"><label class="form-label small fw-semibold" for="du-note">Note (optional)</label><input id="du-note" class="form-control form-control-sm" maxlength="200" [ngModel]="note()" (ngModelChange)="note.set($event)" /></div>
        </div>
        <div class="mt-2"><div class="form-label small fw-semibold">People @if (picked().size) { <span class="text-body-secondary">({{ picked().size }} chosen)</span> }</div>
          <div class="d-flex flex-wrap gap-2" id="du-people">
            @for (s of staff(); track s.memberId) {
              <label class="border rounded-pill px-2 py-1 small d-inline-flex align-items-center gap-1" [class.border-primary]="picked().has(s.memberId)">
                <input type="checkbox" class="form-check-input mt-0" [checked]="picked().has(s.memberId)" (change)="toggle(s.memberId)" />{{ s.fullName }} <span class="text-body-secondary">{{ s.roleLabel }}</span></label>
            }
          </div></div>
        <button class="btn btn-primary btn-sm mt-3" id="du-add" [disabled]="busy() || !labId() || !from() || !to() || !picked().size" (click)="assign()"><i class="bi bi-person-plus me-1"></i>Give duty</button>
      </div>
    }

    @if (loading()) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
    @else if (!shifts().length) { <div class="pm-card p-4 text-center text-body-secondary small">No duty planned for the next 30 days.</div> }
    @for (s of shifts(); track s.key) {
      <div class="pm-card p-3 mb-3" [attr.data-shift]="s.key">
        <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
          <h3 class="h6 fw-bold mb-0"><i class="bi bi-clock me-1"></i>{{ s.startsAt | date: 'EEE d MMM, h:mm a' }} – {{ s.endsAt | date: 'h:mm a' }}</h3>
          @if (canRun()) { <button class="btn btn-sm btn-outline-secondary ms-auto" (click)="openCopy(s)"><i class="bi bi-files me-1"></i>Same for another shift</button> }
        </div>
        <div class="row g-2">
          @for (l of s.labs; track l.labId) {
            <div class="col-md-6 col-xl-4"><div class="border rounded-3 p-2 h-100">
              <div class="fw-semibold small mb-1"><i class="bi bi-pc-display me-1"></i>{{ l.labName }} <span class="text-body-secondary fw-normal">· {{ l.rows.length }} of 4</span></div>
              @for (r of l.rows; track r.id) {
                <div class="d-flex align-items-center small py-1"><span>{{ r.memberName }} <span class="text-body-secondary">{{ r.roleLabel }}</span></span>
                  @if (canRun()) { <button class="btn btn-sm btn-link text-danger ms-auto p-0" [attr.aria-label]="'Remove ' + r.memberName" (click)="remove(r)"><i class="bi bi-x-lg"></i></button> }</div>
              }
            </div></div>
          }
        </div>
      </div>
    }

    <pm-modal [open]="!!copyFrom()" title="Same duty for another shift" (closed)="copyFrom.set(null)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <p class="small text-body-secondary">Everybody on duty in the shift you chose goes to the same lab in the new shift. Anyone who would be in two labs at once is skipped.</p>
      <div class="row g-2">
        <div class="col-6"><label class="form-label small fw-semibold" for="cp-from">New shift from</label><input id="cp-from" type="datetime-local" class="form-control form-control-sm" [ngModel]="cFrom()" (ngModelChange)="cFrom.set($event)" /></div>
        <div class="col-6"><label class="form-label small fw-semibold" for="cp-to">to</label><input id="cp-to" type="datetime-local" class="form-control form-control-sm" [ngModel]="cTo()" (ngModelChange)="cTo.set($event)" /></div>
      </div>
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="copyFrom.set(null)">Cancel</button>
        <button class="btn btn-primary btn-sm" id="cp-go" [disabled]="busy() || !cFrom() || !cTo()" (click)="copy()">Copy</button></div>
    </pm-modal>`,
})
export class ExamDuties implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  canRun = computed(() => !!this.svc.me()?.permissions.runExams);
  labs = signal<LabView[]>([]);
  staff = signal<StaffRow[]>([]);
  rows = signal<DutyRow[]>([]);
  loading = signal(true);
  busy = signal(false);
  error = signal('');
  labId = signal('');
  from = signal('');
  to = signal('');
  note = signal('');
  picked = signal<Set<string>>(new Set());
  copyFrom = signal<Shift | null>(null);
  cFrom = signal('');
  cTo = signal('');

  shifts = computed<Shift[]>(() => {
    const by = new Map<string, Shift>();
    for (const r of this.rows()) {
      const key = r.startsAt + '|' + r.endsAt;
      let s = by.get(key); if (!s) { s = { key, startsAt: r.startsAt, endsAt: r.endsAt, labs: [] }; by.set(key, s); }
      let l = s.labs.find(x => x.labId === r.labId); if (!l) { l = { labId: r.labId, labName: r.labName, rows: [] }; s.labs.push(l); }
      l.rows.push(r);
    }
    return [...by.values()];
  });

  ngOnInit(): void {
    this.reload();
    if (this.canRun()) {
      this.svc.labs().subscribe(l => this.labs.set(l));
      this.svc.staff().subscribe(s => this.staff.set(s.filter(x => x.status === 'ACTIVE')));
    }
  }

  private reload(): void { this.svc.duties().subscribe({ next: r => { this.rows.set(r); this.loading.set(false); }, error: () => this.loading.set(false) }); }
  toggle(id: string): void { this.picked.update(s => { const n = new Set(s); if (n.has(id)) n.delete(id); else n.add(id); return n; }); }
  private iso(v: string): string { return new Date(v).toISOString(); }

  assign(): void {
    this.error.set(''); this.busy.set(true);
    this.svc.assignDuty({ labId: this.labId(), memberIds: [...this.picked()], startsAt: this.iso(this.from()), endsAt: this.iso(this.to()), note: this.note().trim() || undefined }).subscribe({
      next: r => { this.busy.set(false); this.picked.set(new Set()); this.toast.success(r.length === 0 ? 'They were already on duty' : `${r.length} ${r.length === 1 ? 'person' : 'people'} on duty and told`); this.reload(); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }

  async remove(r: DutyRow): Promise<void> {
    const a = await this.confirm.ask({ title: 'Take them off this duty?', message: `${r.memberName} is told that the duty in ${r.labName} is cancelled.`, confirmText: 'Remove', tone: 'danger' });
    if (!a.ok) return;
    this.svc.removeDuty(r.id).subscribe({ next: () => { this.toast.success('Removed'); this.reload(); }, error: (e: AppError) => this.toast.error(e.message) });
  }

  openCopy(s: Shift): void { this.error.set(''); this.cFrom.set(''); this.cTo.set(''); this.copyFrom.set(s); }

  copy(): void {
    const s = this.copyFrom(); if (!s) return;
    this.error.set(''); this.busy.set(true);
    this.svc.copyDuty({ fromStart: s.startsAt, fromEnd: s.endsAt, toStart: this.iso(this.cFrom()), toEnd: this.iso(this.cTo()) }).subscribe({
      next: c => { this.busy.set(false); this.copyFrom.set(null); this.toast.success(`${c.copied} copied` + (c.skipped ? `, ${c.skipped} skipped (${[...new Set(c.reasons)].join('; ')})` : '')); this.reload(); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }
}
