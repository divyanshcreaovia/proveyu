import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { OfferService, OfferFilter } from '../services/offer.service';
import { CollegeService } from '../services/college.service';
import { Offer, OfferStatus } from '../../../core/models/college.models';
import { Column, DataTable } from '../../../shared/ui/data-table';
import { StatusBadge } from '../../../shared/ui/status-badge';
import { OfferForm } from './offer-form';
import { OFFER_ACTION, OfferActions } from './offer-actions';
import { BulkBar } from '../bulk/bulk-bar';
import { announceResult, fetchAll, matchRolls, runEach } from '../bulk/bulk';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';

@Component({
  selector: 'pm-offers',
  imports: [FormsModule, DatePipe, RouterLink, DataTable, StatusBadge, OfferForm, OfferActions, BulkBar],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="d-flex flex-wrap gap-2 align-items-center mb-3">
      <input type="search" class="form-control form-control-sm w-auto" placeholder="Student or company…" aria-label="Search offers" [(ngModel)]="f.q" (change)="load(0)" />
      <select class="form-select form-select-sm w-auto" aria-label="Status" [(ngModel)]="f.status" (change)="clear(); load(0)">
        <option [ngValue]="null">All statuses</option>@for (s of statuses; track s) { <option [ngValue]="s">{{ s }}</option> }</select>
      <select class="form-select form-select-sm w-auto" aria-label="Batch" [(ngModel)]="f.batchYear" (change)="clear(); load(0)">
        <option [ngValue]="null">All batches</option>@for (b of college.batches(); track b.id) { <option [ngValue]="b.gradYear">{{ b.gradYear }}</option> }</select>
      <div class="ms-auto d-flex gap-2">
        <div class="btn-group btn-group-sm"><button class="btn btn-outline-secondary" (click)="svc.export('xlsx', f).subscribe()">Excel</button>
          <button class="btn btn-outline-secondary" (click)="svc.export('csv', f).subscribe()">CSV</button>
          <button class="btn btn-outline-secondary" (click)="svc.export('pdf', f).subscribe()">PDF</button></div>
        @if (college.canWrite()) { <button class="btn btn-sm btn-primary" (click)="formOpen.set(true)"><i class="bi bi-plus-lg"></i> Off-campus / manual offer</button> }
      </div>
    </div>
    @if (college.canWrite()) {
      <pm-bulk-bar [count]="selected().length" [total]="total()" [busy]="busy()" [skipped]="skipped()"
        (selectAll)="selectAll()" (cleared)="clear()" (rolls)="selectRolls($event)">
        @for (s of bulkStatuses; track s) {
          <button class="btn btn-sm" [class.btn-outline-success]="s === 'ACCEPTED' || s === 'JOINED'" [class.btn-outline-secondary]="s === 'DECLINED'"
            [class.btn-outline-danger]="s === 'REVOKED'" [disabled]="!selected().length" (click)="many(s)">{{ labels[s] }}</button>
        }
        <label class="btn btn-sm btn-outline-primary mb-0" title="Pick many PDF files, each named with the student's roll number">
          <i class="bi bi-upload"></i> Offer letters
          <input type="file" accept=".pdf" multiple class="visually-hidden" (change)="letters($event)" /></label>
      </pm-bulk-bar>
    }
    <pm-data-table [columns]="cols" [rows]="rows()" [total]="total()" [page]="page()" [size]="size()" [loading]="loading()" [cell]="cellTpl"
      [selectable]="college.canWrite()" [(selected)]="selected"
      (pageChange)="load($event)" (sizeChange)="size.set($event); load(0)" emptyIcon="bi-award" emptyTitle="No offers yet" emptyText="Offers recorded in drives appear here." />
    <ng-template #cellTpl let-row let-col="col">
      @switch (col.key) {
        @case ('student') { <div class="fw-semibold">{{ row.studentName }}</div><div class="small text-body-secondary">{{ row.rollNumber }} · {{ row.branchCode }} · {{ row.batchYear }}</div> }
        @case ('company') { <div>{{ row.companyName }}</div><div class="small text-body-secondary">@if (row.driveId) { <a [routerLink]="['/college/drives', row.driveId]">{{ row.driveTitle }}</a> } @else { Off-campus } · {{ row.roleTitle }}</div> }
        @case ('ctc') { {{ row.ctcLpa }} LPA @if (row.tierName) { <span class="badge text-bg-light border">{{ row.tierName }}</span> } }
        @case ('dates') { <span class="small">{{ row.offerDate | date: 'mediumDate' }}@if (row.joiningDate) { → {{ row.joiningDate | date: 'mediumDate' }} }</span> }
        @case ('status') { <pm-status [value]="row.status" /> }
        @case ('actions') { <pm-offer-actions [offer]="row" (changed)="load()" /> }
      }
    </ng-template>
    <pm-offer-form [open]="formOpen()" (closed)="formOpen.set(false)" (saved)="formOpen.set(false); load(0)" />`,
})
export class Offers implements OnInit {
  svc = inject(OfferService);
  college = inject(CollegeService);
  statuses: OfferStatus[] = ['OFFERED', 'ACCEPTED', 'DECLINED', 'JOINED', 'REVOKED'];
  cols: Column[] = [{ key: 'student', label: 'Student' }, { key: 'company', label: 'Company / role' }, { key: 'ctc', label: 'CTC' },
    { key: 'dates', label: 'Offer → joining', hideSm: true }, { key: 'status', label: 'Status' }, { key: 'actions', label: '', align: 'end' }];
  f: OfferFilter = { q: '', status: null, batchYear: null };
  rows = signal<Offer[]>([]); total = signal(0); page = signal(0); size = signal(20); loading = signal(false);
  formOpen = signal(false);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  selected = signal<string[]>([]);
  busy = signal('');
  skipped = signal<string[]>([]);
  readonly labels = OFFER_ACTION;
  readonly bulkStatuses: OfferStatus[] = ['ACCEPTED', 'JOINED', 'DECLINED', 'REVOKED'];

  clear(): void { this.selected.set([]); this.skipped.set([]); }
  private everyRow(filter: OfferFilter) { return fetchAll(p => this.svc.list(filter, p, 500)); }
  selectAll(): void { this.everyRow(this.f).subscribe(all => this.selected.set(all.map(o => o.id))); }
  selectRolls(rolls: string[]): void {
    this.everyRow(this.f).subscribe(all => {
      const wanted = new Set(rolls.map(r => r.toLowerCase()));
      const found = all.filter(o => wanted.has((o.rollNumber ?? '').toLowerCase()));
      this.selected.set(found.map(o => o.id));
      this.skipped.set(matchRolls(all, rolls, o => o.rollNumber).missing.map(r => `${r}: no offer in this list`));
      this.toast.info(`${found.length} offer(s) selected`);
    });
  }
  async many(status: OfferStatus): Promise<void> {
    const ids = this.selected();
    const r = await this.confirm.ask({ title: `${this.labels[status]}: ${ids.length} offer(s)?`, confirmText: this.labels[status],
      message: 'Students are notified and their placement status is recalculated. Offers that cannot change are listed.',
      inputLabel: 'Remarks', inputRequired: status === 'REVOKED', tone: status === 'REVOKED' ? 'danger' : 'primary' });
    if (!r.ok) return;
    this.busy.set('Updating…');
    this.svc.bulkStatus(ids, status, r.value || undefined).subscribe({
      next: res => { this.busy.set(''); announceResult(this.toast, res, 'updated'); this.skipped.set(res.skipped); this.selected.set([]); this.load(); },
      error: () => this.busy.set(''),
    });
  }
  /** Many PDF letters at once: the file name carries the roll number, and the letter goes to that student's current offer. */
  letters(ev: Event): void {
    const el = ev.target as HTMLInputElement;
    const files = [...(el.files ?? [])];
    el.value = '';
    if (!files.length) return;
    this.busy.set('Matching files…');
    this.everyRow({}).subscribe(all => {
      const live = all.filter(o => o.status !== 'REVOKED' && o.status !== 'DECLINED');
      const matched: { file: File; offerId: string }[] = [];
      const unmatched: string[] = [];
      for (const file of files) {
        const parts = file.name.replace(/\.pdf$/i, '').toLowerCase().split(/[\s_()-]+/);
        const name = file.name.replace(/\.pdf$/i, '').toLowerCase();
        const offers = live.filter(o => { const roll = (o.rollNumber ?? '').toLowerCase(); return roll && (name === roll || parts.includes(roll)); });
        if (offers.length === 1) matched.push({ file, offerId: offers[0].id });
        else unmatched.push(`${file.name}: ${offers.length ? 'this student has more than one offer, upload it on the offer row' : 'no offer found for a roll number in the file name'}`);
      }
      if (!matched.length) { this.busy.set(''); this.skipped.set(unmatched); this.toast.warning('No file could be matched to an offer'); return; }
      runEach(matched, m => this.svc.uploadLetter(m.offerId, m.file), m => m.file.name, (done, total) => this.busy.set(`Uploading ${done} of ${total}…`))
        .subscribe(res => {
          this.busy.set('');
          const result = { updated: res.updated, skipped: [...unmatched, ...res.skipped] };
          announceResult(this.toast, result, 'letter(s) uploaded');
          this.skipped.set(result.skipped);
          this.load();
        });
    });
  }

  /** ?status=OFFERED: arrive already filtered (link from the dashboard). */
  status = input<string>();
  ngOnInit(): void {
    const wanted = this.statuses.find(x => x === this.status());
    if (wanted) this.f.status = wanted;
    this.load(0);
  }
  load(page = this.page()): void {
    this.loading.set(true);
    this.svc.list(this.f, page, this.size()).subscribe({
      next: p => { this.rows.set(p.content); this.total.set(p.totalElements); this.page.set(page); this.loading.set(false); }, error: () => this.loading.set(false),
    });
  }
}
