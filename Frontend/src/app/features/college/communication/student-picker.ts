import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, model, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subject, debounceTime, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { StudentService } from '../services/student.service';
import { Batch, Branch, Student } from '../../../core/models/college.models';

/** Search the college's students and tick the ones to write to. The choice stays while searching and filtering. */
@Component({
  selector: 'pm-student-picker',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <input type="search" class="form-control form-control-sm mb-2" placeholder="Search name, roll no or e-mail" aria-label="Search students to send to"
           [ngModel]="q" (ngModelChange)="q = $event; search()" name="sp-q" [ngModelOptions]="{ standalone: true }" />
    <div class="d-flex gap-2 mb-2">
      <select class="form-select form-select-sm" aria-label="Filter students by branch" [ngModel]="branchId" (ngModelChange)="branchId = $event; search()" [ngModelOptions]="{ standalone: true }">
        <option value="">All branches</option>@for (b of branches(); track b.id) { <option [value]="b.id">{{ b.code }}</option> }</select>
      <select class="form-select form-select-sm" aria-label="Filter students by batch" [ngModel]="batchYear" (ngModelChange)="batchYear = $event; search()" [ngModelOptions]="{ standalone: true }">
        <option value="">All batches</option>@for (b of batches(); track b.id) { <option [value]="b.gradYear">{{ b.gradYear }}</option> }</select>
    </div>
    <div class="d-flex justify-content-between align-items-center small mb-1 flex-wrap gap-1">
      <label class="d-flex align-items-center gap-2 m-0"><input type="checkbox" class="form-check-input m-0" [checked]="allShown()" [disabled]="!found().length"
        (change)="toggleShown()" /> Select all shown ({{ found().length }}{{ total() > found().length ? ' of ' + total() : '' }})</label>
      <span><strong>{{ selected().size }}</strong> chosen
        @if (selected().size) { <button type="button" class="btn btn-link btn-sm p-0 ms-1 align-baseline" (click)="clear()">Clear</button> }</span>
    </div>
    <div class="border rounded-3 sp-list" role="group" aria-label="Students">
      @for (s of found(); track s.id) {
        <label class="sp-row">
          <input type="checkbox" class="form-check-input m-0" [checked]="selected().has(s.id)" (change)="toggle(s.id)" />
          <span class="sp-name">{{ s.firstName }} {{ s.lastName }}<small class="d-block text-body-secondary">{{ s.rollNumber }} · {{ s.branchCode }} · {{ s.batchYear }}</small></span>
        </label>
      } @empty { <div class="small text-body-secondary text-center p-3">{{ loading() ? 'Searching…' : 'No student matches.' }}</div> }
    </div>
    @if (selected().size > 500) { <div class="small text-danger">At most 500 students can be chosen at a time.</div> }
    @if (total() > found().length) { <div class="form-text">Showing the first {{ found().length }}. Search or filter to find the others.</div> }`,
  styles: [`
    :host { display: block; }
    .sp-list { max-height: 260px; overflow-y: auto; }
    .sp-row { position: relative; display: flex; align-items: center; gap: .6rem; padding: .35rem .6rem; font-size: .85rem; margin: 0; cursor: pointer; }
    .sp-row + .sp-row { border-top: 1px solid var(--bs-border-color); }
    .sp-row:hover { background: var(--bs-tertiary-bg); }
    .sp-name { font-weight: 600; min-width: 0; overflow-wrap: anywhere; } .sp-name small { font-weight: 400; }
  `],
})
export class StudentPicker implements OnInit {
  private students = inject(StudentService);
  branches = input<Branch[]>([]);
  batches = input<Batch[]>([]);
  /** Ids of the ticked students (two-way). */
  selected = model<ReadonlySet<string>>(new Set<string>());

  q = '';
  branchId = '';
  batchYear: number | '' = '';
  found = signal<Student[]>([]);
  total = signal(0);
  loading = signal(true);
  allShown = computed(() => this.found().length > 0 && this.found().every(s => this.selected().has(s.id)));
  private query = new Subject<void>();

  constructor() {
    this.query.pipe(
      debounceTime(250),
      switchMap(() => this.students.list({ q: this.q.trim() || undefined, branchId: this.branchId || undefined,
        batchYear: this.batchYear ? Number(this.batchYear) : undefined }, 0, 100)),
      takeUntilDestroyed(),
    ).subscribe(p => { this.found.set(p.content); this.total.set(p.totalElements); this.loading.set(false); });
  }
  ngOnInit(): void { this.search(); }
  search(): void { this.loading.set(true); this.query.next(); }

  toggle(id: string): void {
    this.selected.update(set => { const n = new Set(set); if (!n.delete(id)) n.add(id); return n; });
  }
  toggleShown(): void {
    const remove = this.allShown();
    this.selected.update(set => { const n = new Set(set); for (const s of this.found()) { if (remove) n.delete(s.id); else n.add(s.id); } return n; });
  }
  clear(): void { this.selected.set(new Set()); }
}
