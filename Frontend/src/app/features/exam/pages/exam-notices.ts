import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ExamService } from '../exam.service';
import { Modal } from '../../../shared/ui/modal';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { AppError } from '../../../core/api';
import { AudienceRule, CycleRow, Dept, NoticeRow, NoticeScope, PaperView, SectionView, fileSize } from '../exam.models';

interface Group { branchId: string; batchYear: number; all: boolean; sectionIds: Set<string>; }

/** Notices to students, with files: "the exam is in Lab 2", the seating list, instructions. Choose who gets it, write it, attach files, send. */
@Component({
  selector: 'pm-exam-notices',
  imports: [DatePipe, FormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../exam.scss',
  template: `
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
      <p class="small text-body-secondary mb-0 me-auto">Notices appear in the student's <strong>Examinations</strong> page and in the bell. Files you attach can be opened by the students who got the notice.</p>
      @if (canSend()) { <button class="btn btn-primary btn-sm" (click)="openNew()"><i class="bi bi-megaphone me-1"></i>New notice</button> }
    </div>
    <div class="d-grid gap-2">
      @for (n of rows(); track n.id) {
        <article class="pm-card p-3">
          <div class="d-flex flex-wrap align-items-start gap-2">
            <div class="flex-grow-1 min-w-0"><div class="fw-bold">{{ n.title }}</div>
              <div class="small text-body-secondary">{{ n.createdAt | date: 'd MMM y, h:mm a' }} · by {{ n.createdBy ?? 'the examination department' }} · <i class="bi bi-people"></i> {{ n.scopeLabel }}</div></div>
            <span class="badge text-bg-light border" title="Opened by">{{ n.read }} of {{ n.recipients }} opened</span>
            @if (canSend()) { <button class="btn btn-sm btn-outline-danger" (click)="remove(n)" aria-label="Delete notice"><i class="bi bi-trash"></i></button> }
          </div>
          <p class="small mt-2 mb-1" style="white-space: pre-wrap">{{ n.body }}</p>
          @if (n.files.length) { <div class="d-flex flex-wrap gap-2">@for (f of n.files; track f.id) { <button class="btn btn-sm btn-outline-secondary" (click)="open(n, f.id, f.name)"><i class="bi bi-paperclip me-1"></i>{{ f.name }} <span class="text-body-secondary">{{ size(f.size) }}</span></button> }</div> }
        </article>
      } @empty { <div class="pm-card p-4 text-center text-body-secondary">{{ loaded() ? 'No notices sent yet.' : 'Loading…' }}</div> }
    </div>

    <pm-modal [open]="formOpen()" title="New notice" size="lg" (closed)="formOpen.set(false)">
      @if (error()) { <div class="alert alert-danger small py-2" role="alert">{{ error() }}</div> }
      <div class="mb-2"><label class="form-label small fw-semibold" for="nt-title">Title</label><input id="nt-title" class="form-control" maxlength="200" [(ngModel)]="title" placeholder="CS301 exam: Lab 2, report by 9:30 AM" /></div>
      <div class="mb-3"><label class="form-label small fw-semibold" for="nt-body">Message</label><textarea id="nt-body" class="form-control" rows="4" [(ngModel)]="body" placeholder="Write the notice for the students."></textarea></div>

      <div class="small fw-semibold mb-1">Who gets it?</div>
      <div class="d-flex flex-wrap gap-2 mb-2" role="radiogroup" aria-label="Audience">
        @for (o of scopes; track o.key) { <button type="button" class="btn btn-sm" [class.btn-primary]="scope() === o.key" [class.btn-outline-secondary]="scope() !== o.key" role="radio" [attr.aria-checked]="scope() === o.key" (click)="scope.set(o.key)">{{ o.label }}</button> }
      </div>
      @if (scope() === 'CYCLE') { <select class="form-select form-select-sm mb-2" aria-label="Exam round" [ngModel]="cycleId()" (ngModelChange)="cycleId.set($event)"><option value="">Choose the exam round</option>@for (c of cycles(); track c.id) { <option [value]="c.id">{{ c.name }} · {{ c.academicYear }}</option> }</select> }
      @if (scope() === 'PAPER') {
        <div class="row g-2 mb-2"><div class="col-md-5"><select class="form-select form-select-sm" aria-label="Exam round" [ngModel]="cycleId()" (ngModelChange)="pickCycle($event)"><option value="">Exam round</option>@for (c of cycles(); track c.id) { <option [value]="c.id">{{ c.name }}</option> }</select></div>
          <div class="col-md-7"><select class="form-select form-select-sm" aria-label="Paper" [ngModel]="paperId()" (ngModelChange)="paperId.set($event)"><option value="">Paper</option>@for (p of papers(); track p.id) { <option [value]="p.id">{{ p.subjectCode }} · {{ p.subjectName }}</option> }</select></div></div>
      }
      @if (scope() === 'RULES') {
        @for (g of groups(); track $index; let gi = $index) {
          <div class="border rounded-3 p-2 mb-2"><div class="row g-2 align-items-end">
            <div class="col-5"><select class="form-select form-select-sm" aria-label="Department" [ngModel]="g.branchId" (ngModelChange)="setGroup(gi, { branchId: $event, all: true, sectionIds: emptySet })">@for (d of depts(); track d.id) { <option [value]="d.id">{{ d.code }} · {{ d.name }}</option> }</select></div>
            <div class="col-4"><select class="form-select form-select-sm" aria-label="Batch" [ngModel]="g.batchYear" (ngModelChange)="setGroup(gi, { batchYear: +$event, all: true, sectionIds: emptySet })">@for (y of years; track y) { <option [ngValue]="y">{{ y }}</option> }</select></div>
            <div class="col-3 text-end">@if (groups().length > 1) { <button class="btn btn-sm btn-link text-danger" (click)="dropGroup(gi)">Remove</button> }</div></div>
            <div class="mt-2 d-flex flex-wrap gap-3 small align-items-center">
              <label class="form-check mb-0"><input type="checkbox" class="form-check-input" [checked]="g.all" (change)="setGroup(gi, { all: true, sectionIds: emptySet })" /> <span class="form-check-label">All sections</span></label>
              @for (s of sectionsFor(g); track s.id) { <label class="form-check mb-0"><input type="checkbox" class="form-check-input" [checked]="g.sectionIds.has(s.id)" (change)="toggleSection(gi, s.id)" /> <span class="form-check-label">Section {{ s.name }}</span></label> }
            </div></div>
        }
        <button class="btn btn-sm btn-outline-secondary mb-2" (click)="addGroup()"><i class="bi bi-plus-lg me-1"></i>Add another department or batch</button>
      }

      <div class="small fw-semibold mb-2 mt-3">Files (optional, up to 4)</div>
      <label class="btn btn-sm btn-outline-primary mb-1"><i class="bi bi-paperclip me-1"></i>Attach files<input type="file" class="visually-hidden" multiple accept=".pdf,.doc,.docx,.png,.jpg,.jpeg,.xlsx,.xls,.csv" (change)="pickFiles($event)" /></label>
      <div class="small text-body-secondary mt-2 mb-1">PDF, Word, Excel, CSV or an image, up to 10 MB each.</div>
      @for (f of files(); track $index) { <div class="small d-flex align-items-center gap-2"><i class="bi bi-file-earmark"></i>{{ f.name }} <span class="text-body-secondary">{{ size(f.size) }}</span><button class="btn btn-sm btn-link text-danger p-0 ms-1" (click)="dropFile($index)" aria-label="Remove file"><i class="bi bi-x-lg"></i></button></div> }
      <div pmFooter><button class="btn btn-outline-secondary btn-sm" (click)="formOpen.set(false)">Cancel</button><button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="send()">@if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> }Send notice</button></div>
    </pm-modal>`,
})
export class ExamNotices implements OnInit {
  private svc = inject(ExamService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  readonly emptySet = new Set<string>();
  readonly scopes: { key: NoticeScope; label: string }[] = [{ key: 'ALL', label: 'All students' }, { key: 'CYCLE', label: 'An exam round' }, { key: 'PAPER', label: 'One paper' }, { key: 'RULES', label: 'Department, batch, section' }];
  readonly years = Array.from({ length: 8 }, (_, i) => new Date().getFullYear() - 1 + i);
  size = fileSize;
  rows = signal<NoticeRow[]>([]);
  loaded = signal(false);
  formOpen = signal(false);
  busy = signal(false);
  error = signal('');
  scope = signal<NoticeScope>('ALL');
  cycles = signal<CycleRow[]>([]);
  papers = signal<PaperView[]>([]);
  cycleId = signal('');
  paperId = signal('');
  depts = signal<Dept[]>([]);
  sections = signal<SectionView[]>([]);
  groups = signal<Group[]>([]);
  files = signal<File[]>([]);
  title = '';
  body = '';
  canSend = computed(() => !!this.svc.me()?.permissions.runExams);

  ngOnInit(): void {
    this.load();
    if (this.canSend()) {
      this.svc.cycles().subscribe(c => this.cycles.set(c));
      this.svc.departments().subscribe(d => this.depts.set(d));
      this.svc.sections().subscribe(s => this.sections.set(s));
    }
  }

  load(): void { this.svc.notices().subscribe({ next: r => { this.rows.set(r); this.loaded.set(true); }, error: () => this.loaded.set(true) }); }

  openNew(): void {
    this.title = ''; this.body = ''; this.scope.set('ALL'); this.cycleId.set(''); this.paperId.set(''); this.papers.set([]); this.files.set([]); this.error.set('');
    this.groups.set([{ branchId: this.depts()[0]?.id ?? '', batchYear: this.years[1], all: true, sectionIds: new Set() }]);
    this.formOpen.set(true);
  }

  pickCycle(id: string): void { this.cycleId.set(id); this.paperId.set(''); this.papers.set([]); if (id) this.svc.cycle(id).subscribe(d => this.papers.set(d.papers)); }
  addGroup(): void { const l = this.groups().at(-1); this.groups.update(g => [...g, { branchId: l?.branchId ?? '', batchYear: l?.batchYear ?? this.years[1], all: true, sectionIds: new Set() }]); }
  dropGroup(i: number): void { this.groups.update(g => g.filter((_, k) => k !== i)); }
  setGroup(i: number, patch: Partial<Group>): void { this.groups.update(g => g.map((x, k) => k === i ? { ...x, ...patch, sectionIds: new Set(patch.sectionIds ?? x.sectionIds) } : x)); }
  sectionsFor(g: Group): SectionView[] { return this.sections().filter(s => s.branchId === g.branchId && s.batchYear === g.batchYear); }
  toggleSection(i: number, id: string): void { const n = new Set(this.groups()[i].sectionIds); if (n.has(id)) n.delete(id); else n.add(id); this.setGroup(i, { sectionIds: n, all: n.size === 0 }); }

  pickFiles(ev: Event): void {
    const input = ev.target as HTMLInputElement;
    const picked = Array.from(input.files ?? []);
    input.value = '';
    const all = [...this.files(), ...picked];
    if (all.length > 4) { this.error.set('At most 4 files.'); return; }
    if (all.some(f => f.size > 10 * 1048576)) { this.error.set('Each file can be up to 10 MB.'); return; }
    this.error.set('');
    this.files.set(all);
  }

  dropFile(i: number): void { this.files.update(f => f.filter((_, k) => k !== i)); }

  send(): void {
    if (!this.title.trim() || !this.body.trim()) { this.error.set('Write the title and the message.'); return; }
    const scope = this.scope();
    if (scope === 'CYCLE' && !this.cycleId()) { this.error.set('Choose the exam round.'); return; }
    if (scope === 'PAPER' && !this.paperId()) { this.error.set('Choose the paper.'); return; }
    const rules: AudienceRule[] = scope === 'RULES' ? this.groups().map(g => ({ branchId: g.branchId, batchYear: g.batchYear, sectionIds: g.all ? [] : [...g.sectionIds] })) : [];
    this.busy.set(true);
    this.error.set('');
    this.svc.sendNotice({ title: this.title.trim(), body: this.body.trim(), scope, cycleId: scope === 'CYCLE' ? this.cycleId() : undefined, paperId: scope === 'PAPER' ? this.paperId() : undefined, rules, files: this.files() }).subscribe({
      next: n => { this.busy.set(false); this.formOpen.set(false); this.toast.success(`Notice sent to ${n.recipients} student${n.recipients === 1 ? '' : 's'}`); this.load(); },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }

  open(n: NoticeRow, fileId: string, name: string): void { this.svc.noticeFile(n.id, fileId, name); }

  async remove(n: NoticeRow): Promise<void> {
    const r = await this.confirm.ask({ title: 'Delete this notice?', message: 'Students will not see it any more. Their bell messages stay.', confirmText: 'Delete', tone: 'danger' });
    if (r.ok) this.svc.deleteNotice(n.id).subscribe(() => { this.toast.success('Notice deleted'); this.load(); });
  }
}
