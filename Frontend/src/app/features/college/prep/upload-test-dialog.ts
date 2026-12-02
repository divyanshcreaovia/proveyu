import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminTest, ExamSettings, PrepService, TestMode } from '../../student/services/prep.service';
import { CollegeService } from '../services/college.service';
import { Modal } from '../../../shared/ui/modal';
import { FileUpload } from '../../../shared/ui/file-upload';
import { ToastService } from '../../../core/services/toast.service';
import { AppError } from '../../../core/api';

/**
 * Upload a test and say what it is in one step: a practice test (open to all students any time) or a company test (one attempt in a time
 * window, for the batches and branches you choose, results hidden until released). It is saved as a draft; the college checks it and publishes.
 */
@Component({
  selector: 'pm-upload-test',
  imports: [FormsModule, Modal, FileUpload],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <pm-modal [open]="open()" title="Upload a test" size="lg" (closed)="close()">
      <h3 class="h6 fw-bold mb-1">1. Test file</h3>
      <p class="small text-body-secondary mb-2">Excel (.xlsx: multiple-choice and written questions) or JSON (also coding questions), up to 2 MB. One test per file.</p>
      <pm-file-upload accept=".xlsx,.json" [maxMb]="2" [disabled]="busy()" label="Choose an Excel or JSON test file, or drag it here" (fileSelected)="file.set($event)" />
      @if (file(); as f) { <p class="small mt-2 mb-0"><i class="bi bi-file-earmark-check text-success me-1"></i><strong>{{ f.name }}</strong></p> }

      <h3 class="h6 fw-bold mt-4 mb-2">2. What kind of test is it?</h3>
      <div class="btn-group w-100 mb-2" role="radiogroup" aria-label="Test type">
        <button type="button" class="btn" [class.btn-primary]="mode() === 'PRACTICE'" [class.btn-outline-primary]="mode() !== 'PRACTICE'"
          role="radio" [attr.aria-checked]="mode() === 'PRACTICE'" (click)="mode.set('PRACTICE')"><i class="bi bi-journal-code me-1"></i>Practice test</button>
        <button type="button" class="btn" [class.btn-primary]="mode() === 'EXAM'" [class.btn-outline-primary]="mode() !== 'EXAM'"
          role="radio" [attr.aria-checked]="mode() === 'EXAM'" (click)="mode.set('EXAM')"><i class="bi bi-building me-1"></i>Company test</button>
      </div>

      @if (mode() === 'PRACTICE') {
        <p class="small text-body-secondary mb-0">Open any time once published; students can retake it.</p>
      } @else {
        <p class="small text-body-secondary">One attempt per student, only inside the time window. Results stay hidden until you release them; shuffling and proctoring can be changed later in <strong>Settings</strong>.</p>
        <div class="row g-2 mb-3">
          <div class="col-sm-6"><label class="form-label small fw-semibold mb-1" for="ut-start">Starts</label>
            <input id="ut-start" type="datetime-local" class="form-control form-control-sm" [(ngModel)]="start" /></div>
          <div class="col-sm-6"><label class="form-label small fw-semibold mb-1" for="ut-end">Ends (everyone's test is submitted by then)</label>
            <input id="ut-end" type="datetime-local" class="form-control form-control-sm" [(ngModel)]="end" /></div>
        </div>
      }
      <h3 class="h6 fw-bold mt-4 mb-1">3. Who is it for?</h3>
      <p class="small text-body-secondary mb-2">Tick nothing to give it to all your students.</p>
      <fieldset class="mb-0">
        <legend class="form-label small fw-semibold mb-1">Batch (passing year) <span class="fw-normal text-body-secondary">(none ticked = all batches)</span></legend>
        <div class="ut-checks">
          @for (y of years(); track y) {
            <label class="form-check small"><input class="form-check-input" type="checkbox" [checked]="batches().has(y)" (change)="toggle(batches, y)" /> {{ y }}</label>
          }
        </div>
      </fieldset>
      <fieldset class="mb-0 mt-3">
        <legend class="form-label small fw-semibold mb-1">Branches <span class="fw-normal text-body-secondary">(none ticked = all branches)</span></legend>
        <div class="ut-checks">
          @for (b of college.branches(); track b.id) {
            <label class="form-check small"><input class="form-check-input" type="checkbox" [checked]="branches().has(b.id)" (change)="toggle(branches, b.id)" />
              {{ b.code }} · {{ b.name }}</label>
          }
        </div>
      </fieldset>
      @if (error()) { <div class="alert alert-danger small mt-3 mb-0" role="alert">{{ error() }}</div> }
      <div pmFooter class="d-flex w-100 gap-2 justify-content-end">
        <button class="btn btn-sm btn-outline-secondary" (click)="close()">Cancel</button>
        <button class="btn btn-sm btn-primary" [disabled]="busy() || !file()" (click)="submit()">
          @if (busy()) { <span class="spinner-border spinner-border-sm me-1"></span> } <i class="bi bi-upload me-1"></i>Upload as draft</button>
      </div>
    </pm-modal>`,
  styles: [`.ut-checks { display: flex; flex-wrap: wrap; gap: .25rem 1rem; max-height: 140px; overflow: auto; }`],
})
export class UploadTestDialog {
  private prep = inject(PrepService);
  private toast = inject(ToastService);
  readonly college = inject(CollegeService);
  open = input(false);
  uploaded = output<AdminTest>();
  closed = output<void>();

  private fu = viewChild(FileUpload);
  file = signal<File | null>(null);
  mode = signal<TestMode>('PRACTICE');
  start = '';
  end = '';
  branches = signal(new Set<string>());
  batches = signal(new Set<number>());
  busy = signal(false);
  error = signal('');
  years = computed(() => {
    const ys = new Set(this.college.batches().map(b => b.gradYear));
    const now = new Date().getFullYear();
    for (let y = now - 1; y <= now + 5; y++) ys.add(y);
    return [...ys].sort();
  });

  constructor() {
    effect(() => { // a fresh form each time it opens
      if (!this.open()) return;
      if (!this.college.branches().length) this.college.loadReference();
      this.file.set(null);
      this.fu()?.reset();
      this.mode.set('PRACTICE');
      this.start = ''; this.end = '';
      this.branches.set(new Set()); this.batches.set(new Set());
      this.error.set('');
    });
  }

  toggle<T>(set: ReturnType<typeof signal<Set<T>>>, v: T): void {
    set.update(s => { const n = new Set(s); if (n.has(v)) n.delete(v); else n.add(v); return n; });
  }

  close(): void { if (!this.busy()) this.closed.emit(); }

  submit(): void {
    const f = this.file();
    if (!f) return;
    const company = this.mode() === 'EXAM';
    if (company) {
      if (!this.start || !this.end) { this.error.set('Choose when the test starts and ends.'); return; }
      if (new Date(this.end) <= new Date(this.start)) { this.error.set('The test must end after it starts.'); return; }
    }
    this.busy.set(true);
    this.error.set('');
    (f.name.toLowerCase().endsWith('.xlsx') ? this.prep.collegeUploadExcel(f) : this.prep.collegeUpload(f)).subscribe({
      next: t => {
        const audience = this.branches().size > 0 || this.batches().size > 0;
        if (!company && !audience) { this.finish(t); return; } // a practice test for every student needs no settings
        const body: ExamSettings = {
          mode: company ? 'EXAM' : 'PRACTICE',
          startsAt: company ? new Date(this.start).toISOString() : null, endsAt: company ? new Date(this.end).toISOString() : null,
          branchIds: [...this.branches()], batchYears: [...this.batches()],
          shuffleQuestions: false, shuffleOptions: false, showAnswers: true, resultsReleased: !company,
        };
        this.prep.examSettings(t.id, body).subscribe({
          next: saved => this.finish(saved),
          error: (e: AppError) => { // the test is saved: say so, and that the settings still have to be set
            this.toast.warning(`"${t.title}" was uploaded as a draft, but the settings were not saved (${e.message}). Open Settings to set them.`);
            this.finish(t, false);
          },
        });
      },
      error: (e: AppError) => { this.busy.set(false); this.error.set(e.message); },
    });
  }

  private finish(t: AdminTest, say = true): void {
    this.busy.set(false);
    if (say) this.toast.success(`"${t.title}" uploaded as a draft. Check it, then press Publish.`);
    this.uploaded.emit(t);
  }
}
