import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { ToastService } from '../../../core/services/toast.service';
import { AppError } from '../../../core/api';
import { Modal } from '../../../shared/ui/modal';
import { ExamRole, HELP_KINDS, MsgPerson, MsgRow, MsgTalk } from '../exam.models';

/**
 * Messages between the examination staff: one inbox for what people write, help requests, "please check this student" asks and the portal's own alerts.
 * The head and the coordinators can write to anyone; everybody else can write to the head and the coordinators.
 */
@Component({
  selector: 'pm-exam-messages',
  imports: [FormsModule, DatePipe, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
      <div class="btn-group btn-group-sm" role="group" aria-label="Which messages">
        <button type="button" class="btn" [class.btn-primary]="box() === 'inbox'" [class.btn-outline-secondary]="box() !== 'inbox'" (click)="setBox('inbox')">Inbox @if (unread()) { <span class="badge text-bg-danger ms-1">{{ unread() }}</span> }</button>
        <button type="button" class="btn" [class.btn-primary]="box() === 'sent'" [class.btn-outline-secondary]="box() !== 'sent'" (click)="setBox('sent')">Sent</button>
      </div>
      @if (unread()) { <button class="btn btn-link btn-sm" (click)="readAll()">Mark all as read</button> }
      <span class="ms-auto d-flex gap-2">
        <button class="btn btn-outline-danger btn-sm" id="msg-help" (click)="openHelp()"><i class="bi bi-life-preserver me-1"></i>Ask for help</button>
        <button class="btn btn-primary btn-sm" id="msg-new" (click)="openNew()"><i class="bi bi-pencil-square me-1"></i>New message</button>
      </span>
    </div>

    <div class="row g-3">
      <div class="col-lg-5">
        <div class="pm-card">
          @if (loading()) { <div class="p-4 text-center"><span class="spinner-border spinner-border-sm"></span></div> }
          @else if (!rows().length) { <div class="p-4 text-center text-body-secondary small"><i class="bi bi-inbox fs-3 d-block mb-1"></i>{{ box() === 'inbox' ? 'No messages yet.' : 'You have not sent anything yet.' }}</div> }
          @else {
            <div class="list-group list-group-flush">
              @for (m of rows(); track m.id) {
                <button type="button" class="list-group-item list-group-item-action text-start" [class.active-thread]="open()?.threadId === m.threadId" (click)="show(m)">
                  <div class="d-flex align-items-center gap-2">
                    @if (!m.read) { <span class="badge rounded-pill text-bg-primary">New</span> }
                    <span class="badge" [class.text-bg-danger]="m.kind === 'HELP'" [class.text-bg-warning]="m.kind === 'CHECK'" [class.text-bg-secondary]="m.kind === 'ALERT'" [class.text-bg-light]="m.kind === 'MESSAGE'">{{ kindLabel(m.kind) }}</span>
                    <span class="small text-body-secondary ms-auto">{{ m.createdAt | date: 'd MMM, h:mm a' }}</span>
                  </div>
                  <div class="fw-semibold small mt-1 text-truncate" [class.fw-bold]="!m.read">{{ m.subject }}</div>
                  <div class="small text-body-secondary text-truncate">{{ m.mine ? 'You' : m.senderName }}: {{ m.body }}</div>
                  @if (m.replies) { <div class="small text-body-secondary"><i class="bi bi-reply me-1"></i>{{ m.replies }} repl{{ m.replies === 1 ? 'y' : 'ies' }}</div> }
                </button>
              }
            </div>
          }
        </div>
      </div>
      <div class="col-lg-7">
        @if (open(); as t) {
          <div class="pm-card p-3" id="msg-talk">
            <h2 class="h6 fw-bold mb-3">{{ t.subject }}</h2>
            <div class="d-grid gap-2 mb-3">
              @for (i of t.items; track i.id) {
                <div class="border rounded-3 p-2" [class.bg-body-tertiary]="i.mine">
                  <div class="small"><strong>{{ i.mine ? 'You' : i.senderName }}</strong> <span class="text-body-secondary">{{ i.senderRole ? '· ' + i.senderRole + ' ' : '' }}· {{ i.createdAt | date: 'd MMM, h:mm a' }}</span></div>
                  <div class="small mt-1" style="white-space: pre-wrap">{{ i.body }}</div>
                </div>
              }
            </div>
            @if (t.kind !== 'ALERT') {
              <label class="form-label small fw-semibold" for="msg-reply">Reply</label>
              <textarea id="msg-reply" class="form-control form-control-sm mb-2" rows="3" maxlength="4000" [ngModel]="reply()" (ngModelChange)="reply.set($event)"></textarea>
              <button class="btn btn-primary btn-sm" id="msg-reply-send" [disabled]="busy() || !reply().trim()" (click)="sendReply()"><i class="bi bi-send me-1"></i>Send reply</button>
            } @else { <p class="small text-body-secondary mb-0">This is an automatic message from the portal.</p> }
          </div>
        } @else { <div class="pm-card p-4 text-center text-body-secondary small"><i class="bi bi-chat-left-text fs-3 d-block mb-1"></i>Choose a message to read it.</div> }
      </div>
    </div>

    <pm-modal [open]="newOpen()" title="New message" (closed)="newOpen.set(false)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <div class="mb-3">
        <label class="form-label small fw-semibold" for="mg-to">To</label>
        <select id="mg-to" class="form-select form-select-sm" [ngModel]="to()" (ngModelChange)="to.set($event)">
          <option value="HEADS">The examination head and coordinators</option>
          @if (canWriteAll()) { <option value="ALL">Everyone on the examination staff</option> <option value="ROLE">Everyone with a role…</option> }
          <option value="PEOPLE">Chosen people…</option>
        </select>
      </div>
      @if (to() === 'ROLE') {
        <div class="mb-3"><label class="form-label small fw-semibold" for="mg-role">Role</label>
          <select id="mg-role" class="form-select form-select-sm" [ngModel]="role()" (ngModelChange)="role.set($event)">@for (r of roles; track r.v) { <option [ngValue]="r.v">{{ r.l }}</option> }</select></div>
      }
      @if (to() === 'PEOPLE') {
        <div class="mb-3"><div class="form-label small fw-semibold">People</div>
          <div class="border rounded-3 p-2" style="max-height: 11rem; overflow: auto">
            @for (p of people(); track p.userId) {
              <label class="d-flex align-items-center gap-2 small py-1"><input type="checkbox" class="form-check-input mt-0" [checked]="picked().has(p.userId)" (change)="toggle(p.userId)" />{{ p.name }} <span class="text-body-secondary">{{ p.roleLabel }}</span></label>
            }
          </div></div>
      }
      <div class="mb-3"><label class="form-label small fw-semibold" for="mg-subject">Subject</label><input id="mg-subject" class="form-control form-control-sm" maxlength="200" [ngModel]="subject()" (ngModelChange)="subject.set($event)" /></div>
      <div class="mb-1"><label class="form-label small fw-semibold" for="mg-body">Message</label><textarea id="mg-body" class="form-control form-control-sm" rows="5" maxlength="4000" [ngModel]="body()" (ngModelChange)="body.set($event)"></textarea></div>
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="newOpen.set(false)">Cancel</button>
        <button class="btn btn-primary btn-sm" id="mg-send" [disabled]="busy() || !subject().trim() || !body().trim()" (click)="send()">Send</button></div>
    </pm-modal>

    <pm-modal [open]="helpOpen()" title="Ask for help or report a problem" (closed)="helpOpen.set(false)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <p class="small text-body-secondary">The examination head and the coordinators are told at once, and they answer here.</p>
      <div class="d-flex flex-wrap gap-2 mb-3">
        @for (k of kinds; track k.value) {
          <button type="button" class="btn btn-sm" [class.btn-danger]="helpKind() === k.value" [class.btn-outline-secondary]="helpKind() !== k.value" (click)="helpKind.set(k.value)"><i class="bi {{ k.icon }} me-1"></i>{{ k.label }}</button>
        }
      </div>
      <div class="mb-1"><label class="form-label small fw-semibold" for="hp-text">What is happening?</label><textarea id="hp-text" class="form-control form-control-sm" rows="4" maxlength="2000" [ngModel]="helpText()" (ngModelChange)="helpText.set($event)"></textarea></div>
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="helpOpen.set(false)">Cancel</button>
        <button class="btn btn-danger btn-sm" id="hp-send" [disabled]="busy() || !helpText().trim()" (click)="sendHelp()">Send to the head</button></div>
    </pm-modal>`,
  styles: [`.active-thread { background: var(--bs-primary-bg-subtle); }`],
})
export class ExamMessages implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  readonly kinds = HELP_KINDS;
  readonly roles: { v: ExamRole; l: string }[] = [{ v: 'TEACHER', l: 'Teachers' }, { v: 'HOD', l: 'Heads of department' }, { v: 'DEAN', l: 'Deans' }, { v: 'EXAM_COORDINATOR', l: 'Coordinators' }, { v: 'EXAM_HEAD', l: 'Examination head' }];
  box = signal<'inbox' | 'sent'>('inbox');
  rows = signal<MsgRow[]>([]);
  loading = signal(true);
  open = signal<MsgTalk | null>(null);
  unread = computed(() => this.rows().filter(r => !r.read && !r.mine).length);
  busy = signal(false);
  error = signal('');
  reply = signal('');
  people = signal<MsgPerson[]>([]);
  canWriteAll = computed(() => !!this.svc.me()?.permissions.runExams);
  newOpen = signal(false);
  to = signal('HEADS');
  role = signal<ExamRole>('TEACHER');
  picked = signal<Set<string>>(new Set());
  subject = signal('');
  body = signal('');
  helpOpen = signal(false);
  helpKind = signal('OTHER');
  helpText = signal('');

  ngOnInit(): void { this.load(); this.svc.people().subscribe({ next: p => this.people.set(p), error: () => undefined }); }

  kindLabel(k: string): string { return k === 'HELP' ? 'Help' : k === 'CHECK' ? 'Please check' : k === 'ALERT' ? 'Portal' : 'Message'; }

  setBox(b: 'inbox' | 'sent'): void { this.box.set(b); this.open.set(null); this.load(); }

  private load(keep?: string): void {
    this.loading.set(true);
    this.svc.inbox(this.box()).subscribe({
      next: r => { this.rows.set(r); this.loading.set(false); this.svc.refreshUnread(); if (keep) { const m = r.find(x => x.threadId === keep); if (m) this.show(m); } },
      error: () => this.loading.set(false),
    });
  }

  show(m: MsgRow): void {
    this.svc.talk(m.threadId).subscribe({ next: t => { this.open.set(t); this.reply.set(''); this.rows.update(l => l.map(x => x.threadId === m.threadId ? { ...x, read: true } : x)); this.svc.refreshUnread(); }, error: (e: AppError) => this.toast.error(e.message) });
  }

  readAll(): void { this.svc.markAllRead().subscribe(() => this.load()); }

  sendReply(): void {
    const t = this.open(); if (!t) return;
    this.busy.set(true);
    this.svc.reply(t.threadId, this.reply().trim()).subscribe({
      next: () => { this.busy.set(false); this.toast.success('Reply sent'); this.load(t.threadId); },
      error: (e: AppError) => { this.busy.set(false); this.toast.error(e.message); },
    });
  }

  openNew(): void { this.error.set(''); this.to.set('HEADS'); this.picked.set(new Set()); this.subject.set(''); this.body.set(''); this.newOpen.set(true); }
  toggle(id: string): void { this.picked.update(s => { const n = new Set(s); if (n.has(id)) n.delete(id); else n.add(id); return n; }); }

  send(): void {
    this.error.set(''); this.busy.set(true);
    this.svc.sendMessage({ mode: this.to(), role: this.to() === 'ROLE' ? this.role() : undefined, userIds: this.to() === 'PEOPLE' ? [...this.picked()] : undefined, subject: this.subject().trim(), body: this.body().trim() }).subscribe({
      next: r => { this.busy.set(false); this.newOpen.set(false); this.toast.success(`Sent to ${r.recipients} ${r.recipients === 1 ? 'person' : 'people'}`); this.box.set('sent'); this.load(); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }

  openHelp(): void { this.error.set(''); this.helpKind.set('OTHER'); this.helpText.set(''); this.helpOpen.set(true); }

  sendHelp(): void {
    this.error.set(''); this.busy.set(true);
    this.svc.askHelp({ category: this.helpKind(), text: this.helpText().trim() }).subscribe({
      next: () => { this.busy.set(false); this.helpOpen.set(false); this.toast.success('The examination head and coordinators have been told'); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }
}
