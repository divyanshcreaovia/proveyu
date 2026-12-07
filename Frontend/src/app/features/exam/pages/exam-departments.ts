import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { DepartmentRow } from '../exam.models';

/**
 * The departments (branches) of the college. It is one list with the placement cell's Settings, Branches & batches: what is added or renamed here
 * shows there at once, and the other way round, so the examination department does not wait for the placement cell. A department still in use is
 * not deleted (the server says what uses it).
 */
@Component({
  selector: 'pm-exam-departments',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <p class="small text-body-secondary mb-3">The departments of your college, for example CSE or MECH. This is the same list as the placement cell's <strong>Settings, Branches &amp; batches</strong>:
      a department added or renamed here shows there at once, and the other way round.</p>
    @if (canSetup()) {
      <div class="pm-card p-3 mb-3">
        <h2 class="h6 fw-bold mb-1">{{ editing() ? 'Change ' + editing()!.code : 'Add a department' }}</h2>
        <p class="small text-body-secondary mb-2">The code is short (letters, numbers, - or _), for example <strong>CSE</strong>; it is shown everywhere. The name is written out in full.</p>
        @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
        <div class="row g-2 align-items-end">
          <div class="col-6 col-md-2"><label class="form-label small fw-semibold" for="dp-code">Code</label>
            <input id="dp-code" class="form-control form-control-sm" maxlength="30" [(ngModel)]="code" placeholder="CSE" (keyup.enter)="save()" /></div>
          <div class="col-md-6"><label class="form-label small fw-semibold" for="dp-name">Name</label>
            <input id="dp-name" class="form-control form-control-sm" maxlength="150" [(ngModel)]="name" placeholder="Computer Science & Engineering" (keyup.enter)="save()" /></div>
          <div class="col-md-4 d-flex gap-2"><button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="save()">{{ editing() ? 'Save' : 'Add department' }}</button>
            @if (editing()) { <button class="btn btn-outline-secondary btn-sm" (click)="reset()">Cancel</button> }</div>
        </div>
      </div>
    }
    <div class="table-responsive pm-card">
      <table class="table align-middle small mb-0">
        <thead><tr><th>Code</th><th>Name</th><th class="text-end">Students</th><th class="text-end">Sections</th><th class="text-end">Subjects</th>@if (canSetup()) { <th></th> }</tr></thead>
        <tbody>
          @for (d of rows(); track d.id) {
            <tr>
              <td class="fw-semibold">{{ d.code }}</td><td>{{ d.name }}</td>
              <td class="text-end">{{ d.students }}</td><td class="text-end">{{ d.sections }}</td><td class="text-end">{{ d.subjects }}</td>
              @if (canSetup()) {
                <td class="text-end text-nowrap">
                  <button class="btn btn-sm btn-outline-secondary me-1" (click)="edit(d)" [attr.aria-label]="'Edit department ' + d.code"><i class="bi bi-pencil"></i></button>
                  <button class="btn btn-sm btn-outline-danger" (click)="remove(d)" [attr.aria-label]="'Delete department ' + d.code"
                          [title]="d.usedBy.length ? 'In use: ' + d.usedBy.join(', ') : 'Delete'"><i class="bi bi-trash"></i></button>
                </td>
              }
            </tr>
          } @empty {
            <tr><td [attr.colspan]="canSetup() ? 6 : 5" class="text-center text-body-secondary py-4">{{ loaded() ? 'No departments yet.' : 'Loading…' }}@if (loaded() && canSetup()) { Add the first one above. }</td></tr>
          }
        </tbody>
      </table>
    </div>`,
})
export class ExamDepartments implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  rows = signal<DepartmentRow[]>([]);
  loaded = signal(false);
  editing = signal<DepartmentRow | null>(null);
  busy = signal(false);
  error = signal('');
  code = '';
  name = '';
  canSetup = computed(() => !!this.svc.me()?.permissions.setup);

  ngOnInit(): void { this.load(); }
  load(): void { this.svc.departmentRows().subscribe({ next: r => { this.rows.set(r); this.loaded.set(true); }, error: () => this.loaded.set(true) }); }
  edit(d: DepartmentRow): void { this.editing.set(d); this.code = d.code; this.name = d.name; this.error.set(''); }
  reset(): void { this.editing.set(null); this.code = ''; this.name = ''; this.error.set(''); }

  save(): void {
    const code = this.code.trim(), name = this.name.trim();
    if (!code || !name) { this.error.set('Enter the code and the name.'); return; }
    if (!/^[A-Za-z0-9_-]+$/.test(code)) { this.error.set('The code can have letters, numbers, - and _ only (no spaces).'); return; }
    this.busy.set(true);
    this.error.set('');
    const e = this.editing();
    (e ? this.svc.updateDepartment(e.id, { code, name }) : this.svc.addDepartment({ code, name })).subscribe({
      next: d => { this.busy.set(false); this.toast.success(e ? `${d.code} saved` : `${d.code} added`); this.reset(); this.load(); this.svc.refreshMe(); },
      error: (er: AppError) => { this.busy.set(false); this.error.set(er.message); },
    });
  }

  async remove(d: DepartmentRow): Promise<void> {
    if (d.usedBy.length) { this.toast.error(`${d.code} is still used by ${d.usedBy.join(', ')}. Move or remove those first.`); return; }
    const r = await this.confirm.ask({ title: `Delete ${d.code}?`, message: `${d.name} is removed from both the examination portal and the placement cell.`, confirmText: 'Delete', tone: 'danger' });
    if (r.ok) this.svc.deleteDepartment(d.id).subscribe({ next: () => { this.toast.success(`${d.code} deleted`); this.load(); this.svc.refreshMe(); }, error: () => this.load() });
  }
}
