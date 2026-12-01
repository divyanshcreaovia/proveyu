import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BulkOfferResult, OfferService } from '../services/offer.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { Modal } from '../../../shared/ui/modal';
import { StatusBadge } from '../../../shared/ui/status-badge';
import { Application, Drive, Offer } from '../../../core/models/college.models';

export type Pool = 'SELECTED' | 'ALL';

/**
 * Who can get an offer from this drive here: applicants without an offer on it (a revoked one does not count). "SELECTED" keeps only
 * those selected in the process; "ALL" leaves out the withdrawn and rejected ones.
 */
export function offerCandidates(apps: Application[], offers: Offer[], pool: Pool): Application[] {
  const taken = new Set(offers.filter(o => o.status !== 'REVOKED').map(o => o.studentId));
  return apps.filter(a => !taken.has(a.studentId)
    && (pool === 'SELECTED' ? a.status === 'SELECTED' : a.status !== 'WITHDRAWN' && a.status !== 'REJECTED'));
}

/** Name, roll number or branch; several words must all match. */
export function matchStudents(list: Application[], query: string, branch: string): Application[] {
  const words = query.toLowerCase().split(/\s+/).filter(Boolean);
  return list.filter(a => (!branch || a.branchCode === branch)
    && words.every(w => `${a.studentName} ${a.rollNumber} ${a.branchCode ?? ''}`.toLowerCase().includes(w)));
}

/** One offer for many students of a drive: search, filter, tick, then record them together. */
@Component({
  selector: 'pm-bulk-offer-form',
  imports: [FormsModule, Modal, StatusBadge],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <pm-modal [open]="open()" title="Record offers" size="lg" (closed)="close()">
      @if (result(); as r) {
        <div class="alert small" [class.alert-success]="!r.errors.length" [class.alert-warning]="r.errors.length" role="status">
          <strong>{{ r.created }}</strong> offer(s) recorded@if (r.errors.length) {, <strong>{{ r.errors.length }}</strong> not recorded}.
        </div>
        @if (r.errors.length) {
          <ul class="small mb-0 bo-errors">@for (e of r.errors; track $index) { <li>{{ e }}</li> }</ul>
          <p class="small text-body-secondary mt-2 mb-0">To override the placement policy for one student, use "Single offer".</p>
        }
      } @else {
        <div class="d-flex flex-wrap gap-2 mb-2">
          <input type="search" class="form-control form-control-sm bo-search" placeholder="Search name, roll no or branch" aria-label="Search students"
                 [ngModel]="query()" (ngModelChange)="query.set($event)" name="bo-q" />
          <select class="form-select form-select-sm w-auto" aria-label="Which students" [ngModel]="pool()" (ngModelChange)="pool.set($event)">
            <option value="SELECTED">Selected ({{ selectedCount() }})</option>
            <option value="ALL">All applicants ({{ allCount() }})</option>
          </select>
          <select class="form-select form-select-sm w-auto" aria-label="Branch" [ngModel]="branch()" (ngModelChange)="branch.set($event)">
            <option value="">All branches</option>@for (b of branches(); track b) { <option [value]="b">{{ b }}</option> }
          </select>
        </div>
        <div class="d-flex justify-content-between align-items-center small mb-1 flex-wrap gap-1">
          <label class="d-flex align-items-center gap-2 m-0"><input type="checkbox" class="form-check-input m-0" [checked]="allShownPicked()"
            [disabled]="!shown().length" (change)="toggleShown()" /> Select all shown ({{ shown().length }})</label>
          <span><strong>{{ picked().size }}</strong> chosen
            @if (picked().size) { <button type="button" class="btn btn-link btn-sm p-0 ms-1 align-baseline" (click)="picked.set(emptySet())">Clear</button> }</span>
        </div>
        <div class="border rounded-3 mb-3 bo-list" role="group" aria-label="Students">
          @for (a of shown(); track a.studentId) {
            <label class="bo-row">
              <input type="checkbox" class="form-check-input m-0" [checked]="picked().has(a.studentId)" (change)="toggle(a.studentId)" />
              <span class="bo-roll">{{ a.rollNumber }}</span>
              <span class="bo-name">{{ a.studentName }}</span>
              <span class="text-body-secondary">{{ a.branchCode }}</span>
              <pm-status [value]="a.status" />
            </label>
          } @empty {
            <div class="small text-body-secondary text-center p-3">
              {{ pool() === 'SELECTED' && !selectedCount() ? 'No selected student is waiting for an offer. Choose "All applicants" to pick from everyone.' : 'No student matches.' }}</div>
          }
        </div>
        @if (pool() === 'ALL') { <p class="small text-body-secondary">A student who gets an offer is marked Selected on this drive.</p> }

        <form id="pm-bulk-offer" class="row g-2" (ngSubmit)="save()">
          <div class="col-md-8"><label class="form-label small fw-semibold" for="bo-role">Role *</label><input id="bo-role" class="form-control form-control-sm" [(ngModel)]="m.roleTitle" name="role" maxlength="150" /></div>
          <div class="col-md-4"><label class="form-label small fw-semibold" for="bo-ctc">CTC (LPA) *</label><input id="bo-ctc" type="number" step="0.01" min="0" class="form-control form-control-sm" [(ngModel)]="m.ctcLpa" name="ctc" /></div>
          <div class="col-md-4"><label class="form-label small fw-semibold" for="bo-date">Offer date</label><input id="bo-date" type="date" class="form-control form-control-sm" [(ngModel)]="m.offerDate" name="od" /></div>
          <div class="col-md-4"><label class="form-label small fw-semibold" for="bo-join">Joining date</label><input id="bo-join" type="date" class="form-control form-control-sm" [(ngModel)]="m.joiningDate" name="jd" /></div>
          <div class="col-md-4"><label class="form-label small fw-semibold" for="bo-rem">Remarks</label><input id="bo-rem" class="form-control form-control-sm" [(ngModel)]="m.remarks" name="rem" maxlength="500" /></div>
        </form>
      }
      <div pmFooter>
        @if (result()) {
          <button type="button" class="btn btn-primary" (click)="close()">Done</button>
        } @else {
          <button type="button" class="btn btn-outline-secondary" (click)="close()">Cancel</button>
          <button type="submit" form="pm-bulk-offer" class="btn btn-primary" [disabled]="busy() || !picked().size">
            @if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> Recording… } @else { Record {{ picked().size || '' }} offer(s) }</button>
        }
      </div>
    </pm-modal>`,
  styles: [`
    .bo-search { flex: 1 1 14rem; width: auto; }
    .bo-list { max-height: min(34vh, 320px); overflow-y: auto; }
    .bo-row { display: grid; grid-template-columns: auto minmax(5.5rem, auto) 1fr auto auto; align-items: center; gap: .6rem; padding: .35rem .6rem;
      font-size: .82rem; margin: 0; cursor: pointer; }
    .bo-row + .bo-row { border-top: 1px solid var(--bs-border-color); }
    .bo-row:hover { background: var(--bs-tertiary-bg); }
    .bo-roll { font-variant-numeric: tabular-nums; }
    .bo-name { font-weight: 600; min-width: 0; overflow-wrap: anywhere; }
    .bo-errors { max-height: 40vh; overflow-y: auto; }
    /* phone: name on top, roll number and branch under it, so the name is not squeezed into a narrow column */
    @media (max-width: 575.98px) {
      .bo-row { grid-template-columns: auto auto 1fr auto; row-gap: 0; }
      .bo-row > input { grid-column: 1; grid-row: 1 / span 2; }
      .bo-name { grid-column: 2 / span 2; grid-row: 1; }
      .bo-roll { grid-column: 2; grid-row: 2; color: var(--bs-secondary-color); }
      .bo-row > span.text-body-secondary { grid-column: 3; grid-row: 2; }
      .bo-row > pm-status { grid-column: 4; grid-row: 1 / span 2; }
    }
  `],
})
export class BulkOfferForm {
  private svc = inject(OfferService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  open = input(false);
  drive = input.required<Drive>();
  applicants = input<Application[]>([]);
  offers = input<Offer[]>([]);
  closed = output<void>();
  /** At least one offer was recorded: the lists behind the dialog are out of date. */
  saved = output<void>();

  query = signal('');
  branch = signal('');
  pool = signal<Pool>('SELECTED');
  picked = signal<ReadonlySet<string>>(new Set<string>());
  busy = signal(false);
  result = signal<BulkOfferResult | null>(null);
  m = this.blank();

  selectedCount = computed(() => offerCandidates(this.applicants(), this.offers(), 'SELECTED').length);
  allCount = computed(() => offerCandidates(this.applicants(), this.offers(), 'ALL').length);
  private candidates = computed(() => offerCandidates(this.applicants(), this.offers(), this.pool()));
  branches = computed(() => [...new Set(this.candidates().map(a => a.branchCode).filter((b): b is string => !!b))].sort());
  shown = computed(() => matchStudents(this.candidates(), this.query(), this.branch()));
  allShownPicked = computed(() => this.shown().length > 0 && this.shown().every(a => this.picked().has(a.studentId)));

  constructor() {
    effect(() => {
      if (!this.open()) return;
      untracked(() => {
        const d = this.drive();
        this.query.set(''); this.branch.set(''); this.picked.set(new Set()); this.result.set(null); this.busy.set(false);
        this.pool.set(this.selectedCount() ? 'SELECTED' : 'ALL');
        this.m = { ...this.blank(), roleTitle: d.roleTitle ?? '', ctcLpa: d.ctcLpa ?? null };
      });
    });
  }

  blank() {
    return { roleTitle: '', ctcLpa: null as number | null, offerDate: new Date().toISOString().slice(0, 10), joiningDate: '', remarks: '' };
  }
  emptySet(): ReadonlySet<string> { return new Set<string>(); }

  toggle(id: string): void {
    this.picked.update(set => { const n = new Set(set); if (!n.delete(id)) n.add(id); return n; });
  }
  toggleShown(): void {
    const remove = this.allShownPicked();
    this.picked.update(set => { const n = new Set(set); for (const a of this.shown()) { if (remove) n.delete(a.studentId); else n.add(a.studentId); } return n; });
  }

  close(): void { if (!this.busy()) this.closed.emit(); }

  async save(): Promise<void> {
    const ids = [...this.picked()];
    if (this.busy() || !ids.length) return;
    if (!this.m.roleTitle.trim() || this.m.ctcLpa === null || String(this.m.ctcLpa) === '') { this.toast.warning('Fill the role and the CTC'); return; }
    const ok = await this.confirm.ask({ title: `Record ${ids.length} offer(s)?`, confirmText: 'Record offers',
      message: `${this.m.roleTitle.trim()} · ${this.m.ctcLpa} LPA. Each of the ${ids.length} student(s) gets a notification and an e-mail.` });
    if (!ok.ok) return;
    this.busy.set(true);
    this.svc.createBulk({ driveId: this.drive().id, studentIds: ids, roleTitle: this.m.roleTitle.trim(), ctcLpa: Number(this.m.ctcLpa),
      ctcBreakup: this.drive().ctcBreakup ?? null, offerDate: this.m.offerDate || null, joiningDate: this.m.joiningDate || null,
      remarks: this.m.remarks || null }).subscribe({
      next: r => { this.busy.set(false); this.result.set(r); if (r.created) this.saved.emit(); },
      error: () => this.busy.set(false),
    });
  }
}
