import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NotificationService } from '../../../core/services/notification.service';
import { ToastService } from '../../../core/services/toast.service';
import { Modal } from '../../../shared/ui/modal';
import { BULK_LIMIT } from './bulk';

/** A message to exactly the ticked students: an announcement on their portal, the bell and / or e-mail. */
@Component({
  selector: 'pm-message-students',
  imports: [FormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <pm-modal [open]="open()" [title]="'Message ' + studentIds().length + ' student(s)'" (closed)="closed.emit()">
      @if (studentIds().length > limit) {
        <div class="alert alert-warning small">One message can go to at most {{ limit }} students. Select fewer, or use Communication for a whole batch or branch.</div>
      }
      <label class="form-label small fw-semibold" for="ms-title">Title *</label>
      <input id="ms-title" class="form-control form-control-sm mb-2" maxlength="200" [(ngModel)]="title" />
      <label class="form-label small fw-semibold" for="ms-body">Message *</label>
      <textarea id="ms-body" class="form-control form-control-sm mb-2" rows="5" maxlength="10000" [(ngModel)]="body"></textarea>
      <div class="small fw-semibold mb-1">Send as</div>
      <div class="form-check small"><input id="ms-portal" class="form-check-input" type="checkbox" [(ngModel)]="inPortal" />
        <label for="ms-portal" class="form-check-label">Announcements page of the student portal</label></div>
      <div class="form-check small"><input id="ms-bell" class="form-check-input" type="checkbox" [(ngModel)]="bell" />
        <label for="ms-bell" class="form-check-label">Notification (bell at the top)</label></div>
      <div class="form-check small"><input id="ms-mail" class="form-check-input" type="checkbox" [(ngModel)]="sendEmail" />
        <label for="ms-mail" class="form-check-label">E-mail</label></div>
      <div pmFooter>
        <button type="button" class="btn btn-sm btn-outline-secondary" (click)="closed.emit()">Cancel</button>
        <button type="button" class="btn btn-sm btn-primary" [disabled]="busy() || studentIds().length > limit" (click)="send()">Send</button>
      </div>
    </pm-modal>`,
})
export class MessageStudents {
  private svc = inject(NotificationService);
  private toast = inject(ToastService);
  readonly limit = BULK_LIMIT;
  open = input(false);
  studentIds = input<string[]>([]);
  /** Suggested text, e.g. for a reminder; the sender can change it. */
  draftTitle = input('');
  draftBody = input('');
  closed = output<void>();
  sent = output<void>();
  busy = signal(false);
  title = ''; body = ''; inPortal = true; bell = true; sendEmail = false;

  constructor() {
    effect(() => {
      if (!this.open()) return;
      this.title = this.draftTitle(); this.body = this.draftBody(); this.inPortal = true; this.bell = true; this.sendEmail = false;
    });
  }

  send(): void {
    if (!this.title.trim() || !this.body.trim()) { this.toast.warning('Write a title and a message'); return; }
    if (!this.inPortal && !this.bell && !this.sendEmail) { this.toast.warning('Choose at least one way to send it'); return; }
    this.busy.set(true);
    this.svc.announce({ title: this.title.trim(), body: this.body.trim(), filter: { studentIds: this.studentIds() },
      sendEmail: this.sendEmail, inPortal: this.inPortal, bell: this.bell }).subscribe({
      next: a => { this.busy.set(false); this.toast.success(`Sent to ${a.recipientCount} student(s)`); this.sent.emit(); },
      error: () => this.busy.set(false),
    });
  }
}
