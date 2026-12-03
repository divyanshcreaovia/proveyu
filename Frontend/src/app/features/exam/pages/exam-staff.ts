import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { Modal } from '../../../shared/ui/modal';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { Dept, EXAM_ROLES, ExamRole, StaffCreated, StaffRow } from '../exam.models';

/** The examination staff: the head adds people with a role, gets the sign-in details to hand over, and can change roles, reset a password or remove access. */
@Component({
  selector: 'pm-exam-staff',
  imports: [DatePipe, FormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    @if (!canSee()) {
      <div class="alert alert-light border"><i class="bi bi-lock me-1"></i>Your role does not include the staff list. The examination head, coordinator and dean can see it.</div>
    } @else {
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
      <input type="search" class="form-control form-control-sm" style="max-width: 280px" placeholder="Search name or e-mail" aria-label="Search staff"
        [value]="q()" (input)="q.set($any($event.target).value)" />
      <span class="small text-body-secondary">{{ shown().length }} {{ shown().length === 1 ? 'person' : 'people' }}</span>
      @if (canManage()) { <button class="btn btn-primary btn-sm ms-auto" (click)="openAdd()"><i class="bi bi-person-plus me-1"></i>Add staff</button> }
    </div>
    @if (!canManage()) {
      <div class="alert alert-light border small"><i class="bi bi-info-circle me-1"></i>Only the examination head can add people or change roles. You can see who is on the team.</div>
    }
    <div class="table-responsive pm-card">
      <table class="table align-middle small mb-0">
        <thead><tr><th>Person</th><th>Role</th><th class="d-none d-md-table-cell">Departments</th><th class="d-none d-lg-table-cell">Last sign-in</th><th>Status</th>@if (canManage()) { <th></th> }</tr></thead>
        <tbody>
          @for (s of shown(); track s.memberId) {
            <tr>
              <td><strong>{{ s.fullName }}</strong><br><span class="text-body-secondary">{{ s.email }}@if (s.designation) { · {{ s.designation }} }</span></td>
              <td><span class="badge text-bg-light border">{{ s.roleLabel }}</span></td>
              <td class="d-none d-md-table-cell">{{ s.departments.length ? s.departments.join(', ') : 'All' }}</td>
              <td class="d-none d-lg-table-cell">{{ s.lastLoginAt ? (s.lastLoginAt | date: 'd MMM, h:mm a') : 'Never' }}</td>
              <td>@if (s.status === 'ACTIVE') { <span class="badge text-bg-success">Active</span> } @else { <span class="badge text-bg-danger">Removed</span> }</td>
              @if (canManage()) {
                <td class="text-end text-nowrap">
                  <button class="btn btn-sm btn-outline-secondary me-1" (click)="openEdit(s)">Edit</button>
                  <button class="btn btn-sm btn-outline-secondary me-1" (click)="reset(s)" title="Give a new temporary password" aria-label="Give a new temporary password"><i class="bi bi-key"></i></button>
                  @if (s.status === 'ACTIVE') { <button class="btn btn-sm btn-outline-danger" (click)="toggle(s, false)" [disabled]="s.userId === me()?.userId">Remove</button> }
                  @else { <button class="btn btn-sm btn-outline-success" (click)="toggle(s, true)">Restore</button> }
                </td>
              }
            </tr>
          } @empty { <tr><td [attr.colspan]="canManage() ? 6 : 5" class="text-center text-body-secondary py-4">No staff yet.</td></tr> }
        </tbody>
      </table>
    </div>

    }

    <pm-modal [open]="formOpen()" [title]="editing() ? 'Change ' + editing()!.fullName : 'Add a staff member'" size="lg" (closed)="formOpen.set(false)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      @if (!editing()) {
        <div class="row g-2 mb-3">
          <div class="col-md-6"><label class="form-label small fw-semibold" for="sf-name">Full name</label>
            <input id="sf-name" class="form-control" [(ngModel)]="name" autocomplete="off" /></div>
          <div class="col-md-6"><label class="form-label small fw-semibold" for="sf-email">E-mail (their sign-in)</label>
            <input id="sf-email" type="email" class="form-control" [(ngModel)]="email" autocomplete="off" /></div>
        </div>
      }
      <div class="small fw-semibold mb-2">What will they do?</div>
      <div class="row g-2 mb-3" role="radiogroup" aria-label="Role">
        @for (r of roles; track r.role) {
          <div class="col-md-6">
            <button type="button" class="btn role-card w-100 text-start h-100" [class.btn-primary]="role() === r.role" [class.btn-outline-secondary]="role() !== r.role"
              role="radio" [attr.aria-checked]="role() === r.role" (click)="role.set(r.role)">
              <span class="d-block fw-semibold small">{{ r.label }}</span><span class="d-block small opacity-75">{{ r.can }}</span>
            </button>
          </div>
        }
      </div>
      @if (role() === 'HOD' || role() === 'TEACHER') {
        <div class="mb-3">
          <div class="small fw-semibold mb-1">{{ role() === 'HOD' ? 'Which department?' : 'Which department(s)? (optional)' }}</div>
          <div class="d-flex flex-wrap gap-3">
            @for (d of depts(); track d.id) {
              <label class="form-check small"><input type="checkbox" class="form-check-input" [checked]="picked().has(d.id)" (change)="toggleDept(d.id)" /> <span class="form-check-label">{{ d.code }} · {{ d.name }}</span></label>
            } @empty { <span class="small text-body-secondary">No departments yet. Your placement cell adds them in their Settings.</span> }
          </div>
        </div>
      }
      <div class="mb-1"><label class="form-label small fw-semibold" for="sf-desig">Designation (optional)</label>
        <input id="sf-desig" class="form-control" [(ngModel)]="designation" placeholder="Professor, Assistant Professor…" /></div>
      <div pmFooter>
        <button class="btn btn-outline-secondary btn-sm" (click)="formOpen.set(false)">Cancel</button>
        <button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="save()">@if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> }{{ editing() ? 'Save' : 'Add and show sign-in details' }}</button>
      </div>
    </pm-modal>

    <pm-modal [open]="!!created()" title="Share these sign-in details" (closed)="created.set(null)">
      @if (created(); as c) {
        <p class="small">Give these to <strong>{{ c.staff.fullName }}</strong>. The password is shown <strong>only now</strong>. They sign in at <strong>/exam/login</strong> and can change it
          with "Forgot password".</p>
        <div class="border rounded-3 p-3 small bg-body-tertiary">
          <div class="d-flex justify-content-between gap-2"><span class="text-body-secondary">Sign in at</span><span class="user-select-all">{{ origin }}/exam/login</span></div>
          <div class="d-flex justify-content-between gap-2"><span class="text-body-secondary">E-mail</span><span class="user-select-all">{{ c.staff.email }}</span></div>
          <div class="d-flex justify-content-between gap-2"><span class="text-body-secondary">Temporary password</span><strong class="user-select-all font-monospace">{{ c.temporaryPassword }}</strong></div>
        </div>
      }
      <div pmFooter>
        <button class="btn btn-outline-secondary btn-sm" (click)="copy()"><i class="bi bi-clipboard me-1"></i>Copy details</button>
        <button class="btn btn-primary btn-sm" (click)="created.set(null)">Done</button>
      </div>
    </pm-modal>`,
})
export class ExamStaff implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  readonly me = this.svc.me;
  readonly roles = EXAM_ROLES;
  readonly origin = window.location.origin;
  rows = signal<StaffRow[]>([]);
  depts = signal<Dept[]>([]);
  q = signal('');
  formOpen = signal(false);
  editing = signal<StaffRow | null>(null);
  created = signal<StaffCreated | null>(null);
  busy = signal(false);
  error = signal('');
  role = signal<ExamRole>('TEACHER');
  picked = signal<Set<string>>(new Set());
  name = '';
  email = '';
  designation = '';

  canManage = computed(() => !!this.me()?.permissions.manageStaff);
  canSee = computed(() => ['EXAM_HEAD', 'EXAM_COORDINATOR', 'DEAN'].includes(this.me()?.role ?? ''));
  shown = computed(() => {
    const q = this.q().trim().toLowerCase();
    return q ? this.rows().filter(r => [r.fullName, r.email, r.roleLabel].some(v => v.toLowerCase().includes(q))) : this.rows();
  });

  ngOnInit(): void {
    if (!this.canSee()) return;
    this.load();
    this.svc.departments().subscribe(d => this.depts.set(d));
  }

  load(): void { this.svc.staff().subscribe(r => this.rows.set(r)); }

  openAdd(): void {
    this.editing.set(null); this.name = ''; this.email = ''; this.designation = ''; this.role.set('TEACHER'); this.picked.set(new Set()); this.error.set(''); this.formOpen.set(true);
  }

  openEdit(s: StaffRow): void {
    this.editing.set(s); this.designation = s.designation ?? ''; this.role.set(s.role); this.picked.set(new Set(s.departmentIds)); this.error.set(''); this.formOpen.set(true);
  }

  toggleDept(id: string): void {
    const n = new Set(this.picked());
    if (n.has(id)) n.delete(id); else n.add(id);
    this.picked.set(n);
  }

  save(): void {
    const departmentIds = this.role() === 'HOD' || this.role() === 'TEACHER' ? [...this.picked()] : [];
    if (this.role() === 'HOD' && !departmentIds.length) { this.error.set('Choose the department of the HOD.'); return; }
    this.busy.set(true);
    this.error.set('');
    const e = this.editing();
    if (e) {
      this.svc.updateStaff(e.memberId, { role: this.role(), designation: this.designation.trim() || undefined, departmentIds }).subscribe({
        next: () => { this.busy.set(false); this.formOpen.set(false); this.toast.success('Saved'); this.load(); },
        error: (er: AppError) => { this.busy.set(false); this.error.set(er.message); },
      });
      return;
    }
    if (!this.name.trim() || !/^\S+@\S+\.\S+$/.test(this.email.trim())) { this.busy.set(false); this.error.set('Enter the name and a valid e-mail.'); return; }
    this.svc.addStaff({ fullName: this.name.trim(), email: this.email.trim(), role: this.role(), designation: this.designation.trim() || undefined, departmentIds }).subscribe({
      next: c => { this.busy.set(false); this.formOpen.set(false); this.created.set(c); this.load(); this.svc.refreshMe(); },
      error: (er: AppError) => { this.busy.set(false); this.error.set(er.message); },
    });
  }

  async reset(s: StaffRow): Promise<void> {
    const r = await this.confirm.ask({ title: `New password for ${s.fullName}?`, message: 'Their old password stops working. You get a new temporary password to hand over.', confirmText: 'Reset password', tone: 'primary' });
    if (r.ok) this.svc.resetPassword(s.memberId).subscribe(c => this.created.set(c));
  }

  async toggle(s: StaffRow, active: boolean): Promise<void> {
    const r = await this.confirm.ask({
      title: `${active ? 'Restore' : 'Remove'} ${s.fullName}?`, confirmText: active ? 'Restore' : 'Remove', tone: active ? 'primary' : 'danger',
      message: active ? 'They can sign in again.' : 'They are signed out at once and can no longer open the examination portal. You can restore them later.',
    });
    if (r.ok) this.svc.setStaffActive(s.memberId, active).subscribe({ next: () => { this.toast.success(active ? 'Access restored' : 'Access removed'); this.load(); this.svc.refreshMe(); } });
  }

  copy(): void {
    const c = this.created();
    if (!c) return;
    const text = `ProveYu Examination sign-in\nSign in at: ${this.origin}/exam/login\nE-mail: ${c.staff.email}\nTemporary password: ${c.temporaryPassword}`;
    navigator.clipboard?.writeText(text).then(() => this.toast.success('Copied'), () => this.toast.error('Could not copy. Select the text instead.'));
  }
}
