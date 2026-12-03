import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { Dept, SectionView } from '../exam.models';

/** Sections (divisions) of each department and batch. Type "A, B, C" once and all three are created. */
@Component({
  selector: 'pm-exam-sections',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    @if (canSetup()) {
      <div class="pm-card p-3 mb-3">
        <h2 class="h6 fw-bold mb-1">Add sections</h2>
        <p class="small text-body-secondary mb-2">Choose the department and the batch (the year the students pass out), then type the section names separated by commas.</p>
        @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
        <div class="row g-2 align-items-end">
          <div class="col-md-3"><label class="form-label small fw-semibold" for="sc-dept">Department</label>
            <select id="sc-dept" class="form-select form-select-sm" [(ngModel)]="branchId">
              <option value="" disabled>Choose</option>@for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }} · {{ d.name }}</option> }</select></div>
          <div class="col-md-3"><label class="form-label small fw-semibold" for="sc-batch">Batch (passing year)</label>
            <select id="sc-batch" class="form-select form-select-sm" [(ngModel)]="batchYear">@for (y of years; track y) { <option [ngValue]="y">{{ y }}</option> }</select></div>
          <div class="col-md-4"><label class="form-label small fw-semibold" for="sc-names">Section names</label>
            <input id="sc-names" class="form-control form-control-sm" [(ngModel)]="names" placeholder="A, B, C" (keyup.enter)="add()" /></div>
          <div class="col-md-2"><button class="btn btn-primary btn-sm w-100" [disabled]="busy()" (click)="add()"><i class="bi bi-plus-lg me-1"></i>Add</button></div>
        </div>
      </div>
    }
    <div class="d-flex flex-wrap gap-2 align-items-center mb-2">
      <select class="form-select form-select-sm" style="max-width: 240px" aria-label="Filter by department" [ngModel]="filterBranch()" (ngModelChange)="filterBranch.set($event)">
        <option value="">All departments</option>@for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }}</option> }</select>
      <span class="small text-body-secondary ms-auto">{{ shown().length }} section{{ shown().length === 1 ? '' : 's' }}</span>
    </div>
    @for (g of groups(); track g.key) {
      <div class="pm-card p-3 mb-2">
        <div class="fw-semibold small mb-2">{{ g.label }}</div>
        <div class="d-flex flex-wrap gap-2">
          @for (s of g.items; track s.id) {
            <div class="border rounded-3 px-2 py-1 d-flex align-items-center gap-2 small">
              @if (renaming() === s.id) {
                <input class="form-control form-control-sm" style="width: 6rem" [(ngModel)]="newName" (keyup.enter)="rename(s)" (keyup.escape)="renaming.set(null)" aria-label="Section name" />
                <button class="btn btn-sm btn-primary py-0" (click)="rename(s)">Save</button>
              } @else {
                <strong>Section {{ s.name }}</strong><span class="text-body-secondary">{{ s.students }} student{{ s.students === 1 ? '' : 's' }}</span>
                @if (canSetup()) {
                  <button class="btn btn-sm btn-link p-0" (click)="renaming.set(s.id); newName = s.name" aria-label="Rename section"><i class="bi bi-pencil"></i></button>
                  <button class="btn btn-sm btn-link text-danger p-0" (click)="remove(s)" aria-label="Delete section"><i class="bi bi-trash"></i></button>
                }
              }
            </div>
          }
        </div>
      </div>
    } @empty {
      <div class="pm-card p-4 text-center text-body-secondary">No sections yet.@if (canSetup()) { Add the first ones above, for example <strong>A, B, C</strong>. }</div>
    }`,
})
export class ExamSections implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  depts = signal<Dept[]>([]);
  rows = signal<SectionView[]>([]);
  filterBranch = signal('');
  busy = signal(false);
  error = signal('');
  renaming = signal<string | null>(null);
  branchId = '';
  /** The batch is the year the students pass out: from last year's batch to five years ahead. */
  years = Array.from({ length: 8 }, (_, i) => new Date().getFullYear() - 1 + i);
  batchYear = new Date().getFullYear() + (new Date().getMonth() >= 5 ? 1 : 0);
  names = '';
  newName = '';
  canSetup = computed(() => !!this.svc.me()?.permissions.setup);
  shown = computed(() => this.filterBranch() ? this.rows().filter(r => r.branchId === this.filterBranch()) : this.rows());
  groups = computed(() => {
    const m = new Map<string, { key: string; label: string; items: SectionView[] }>();
    for (const s of this.shown()) {
      const key = `${s.branchCode}-${s.batchYear}`;
      if (!m.has(key)) m.set(key, { key, label: `${s.branchCode} · Batch ${s.batchYear}`, items: [] });
      m.get(key)!.items.push(s);
    }
    return [...m.values()];
  });

  ngOnInit(): void {
    this.svc.departments().subscribe(d => { this.depts.set(d); if (d.length === 1) this.branchId = d[0].id; });
    this.load();
  }

  load(): void { this.svc.sections().subscribe(r => this.rows.set(r)); }

  add(): void {
    const names = this.names.split(/[,\n;]/).map(n => n.trim()).filter(Boolean);
    if (!this.branchId) { this.error.set('Choose the department first.'); return; }
    if (!names.length) { this.error.set('Type at least one section name, for example A.'); return; }
    this.busy.set(true);
    this.error.set('');
    this.svc.createSections({ branchId: this.branchId, batchYear: this.batchYear, names }).subscribe({
      next: () => { this.busy.set(false); this.names = ''; this.toast.success('Sections saved'); this.load(); this.svc.refreshMe(); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }

  rename(s: SectionView): void {
    const n = this.newName.trim();
    if (!n || n === s.name) { this.renaming.set(null); return; }
    this.svc.renameSection(s.id, n).subscribe({ next: () => { this.renaming.set(null); this.toast.success('Saved'); this.load(); } });
  }

  async remove(s: SectionView): Promise<void> {
    if (s.students > 0) { this.toast.error(`${s.students} students are in Section ${s.name}. Move them to another section first.`); return; }
    const r = await this.confirm.ask({ title: `Delete Section ${s.name}?`, message: `${s.branchCode} · Batch ${s.batchYear}`, confirmText: 'Delete', tone: 'danger' });
    if (r.ok) this.svc.deleteSection(s.id).subscribe({ next: () => { this.toast.success('Section deleted'); this.load(); this.svc.refreshMe(); } });
  }
}
