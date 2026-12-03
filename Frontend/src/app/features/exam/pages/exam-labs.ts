import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { LabView } from '../exam.models';

/** The labs (rooms) where the online exams are written, with their number of seats. */
@Component({
  selector: 'pm-exam-labs',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    @if (canSetup()) {
      <div class="pm-card p-3 mb-3">
        <h2 class="h6 fw-bold mb-1">{{ editing() ? 'Change the lab' : 'Add a lab' }}</h2>
        <p class="small text-body-secondary mb-2">A lab is a room with computers. When you arrange seats for an exam, students are seated in the labs you choose, one seat each.</p>
        @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
        <div class="row g-2 align-items-end">
          <div class="col-md-5"><label class="form-label small fw-semibold" for="lb-name">Lab name</label><input id="lb-name" class="form-control form-control-sm" [(ngModel)]="name" placeholder="Computer Lab 1" (keyup.enter)="save()" /></div>
          <div class="col-6 col-md-3"><label class="form-label small fw-semibold" for="lb-cap">Seats</label><input id="lb-cap" type="number" min="1" max="2000" class="form-control form-control-sm" [(ngModel)]="capacity" (keyup.enter)="save()" /></div>
          <div class="col-6 col-md-4 d-flex gap-2"><button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="save()">{{ editing() ? 'Save' : 'Add lab' }}</button>
            @if (editing()) { <button class="btn btn-outline-secondary btn-sm" (click)="reset()">Cancel</button> }</div>
        </div>
      </div>
    }
    <div class="table-responsive pm-card">
      <table class="table align-middle small mb-0">
        <thead><tr><th>Lab</th><th>Seats</th>@if (canSetup()) { <th></th> }</tr></thead>
        <tbody>
          @for (l of rows(); track l.id) {
            <tr><td class="fw-semibold">{{ l.name }}</td><td>{{ l.capacity }}</td>
              @if (canSetup()) { <td class="text-end"><button class="btn btn-sm btn-outline-secondary me-1" (click)="edit(l)" aria-label="Edit lab"><i class="bi bi-pencil"></i></button>
                <button class="btn btn-sm btn-outline-danger" (click)="remove(l)" aria-label="Delete lab"><i class="bi bi-trash"></i></button></td> }</tr>
          } @empty { <tr><td [attr.colspan]="canSetup() ? 3 : 2" class="text-center text-body-secondary py-4">No labs yet.@if (canSetup()) { Add the first one above. }</td></tr> }
        </tbody>
      </table>
    </div>`,
})
export class ExamLabs implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  rows = signal<LabView[]>([]);
  editing = signal<LabView | null>(null);
  busy = signal(false);
  error = signal('');
  name = '';
  capacity: number | null = null;
  canSetup = computed(() => !!this.svc.me()?.permissions.setup);

  ngOnInit(): void { this.load(); }
  load(): void { this.svc.labs().subscribe(r => this.rows.set(r)); }
  edit(l: LabView): void { this.editing.set(l); this.name = l.name; this.capacity = l.capacity; this.error.set(''); }
  reset(): void { this.editing.set(null); this.name = ''; this.capacity = null; this.error.set(''); }

  save(): void {
    if (!this.name.trim() || !this.capacity || this.capacity < 1) { this.error.set('Enter the lab name and its number of seats.'); return; }
    this.busy.set(true);
    this.error.set('');
    const body = { name: this.name.trim(), capacity: Number(this.capacity) }, e = this.editing();
    (e ? this.svc.updateLab(e.id, body) : this.svc.createLab(body)).subscribe({
      next: () => { this.busy.set(false); this.toast.success('Saved'); this.reset(); this.load(); },
      error: (er: AppError) => { this.busy.set(false); this.error.set(er.message); },
    });
  }

  async remove(l: LabView): Promise<void> {
    const r = await this.confirm.ask({ title: `Delete ${l.name}?`, message: 'A lab where students are seated cannot be deleted.', confirmText: 'Delete', tone: 'danger' });
    if (r.ok) this.svc.deleteLab(l.id).subscribe(() => { this.toast.success('Lab deleted'); this.load(); });
  }
}
