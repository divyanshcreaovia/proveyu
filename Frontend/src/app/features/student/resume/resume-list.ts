import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { EmptyState, Skeleton } from '../../../shared/ui/states';
import { FileUpload } from '../../../shared/ui/file-upload';
import { AtsReportView } from './ats-report';
import { TEMPLATES } from './engine/templates';
import { AtsReport, ResumeSummary, TemplateKey } from './resume.models';
import { ResumeService } from './resume.service';

/** My resumes: create one (from the college profile, blank, or an old PDF), open, copy, delete, and check any PDF against ATS rules. */
@Component({
  selector: 'pm-resume-list',
  imports: [DatePipe, FormsModule, RouterLink, Skeleton, EmptyState, FileUpload, AtsReportView],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: '../student-pages.scss',
  styles: `.tpl-pick { display: flex; gap: .4rem; flex-wrap: wrap; } .tpl-pick button { border: 1px solid var(--pm-card-border); background: var(--pm-card-bg); border-radius: 999px; padding: .25rem .8rem; font-size: .82rem; font-weight: 600; color: var(--pm-heading); }
    .tpl-pick button.on { background: var(--pm-primary); color: var(--pm-primary-text); border-color: var(--pm-primary); }
    .score { font-weight: 800; border-radius: 999px; padding: .15rem .6rem; font-size: .78rem; }`,
  template: `
    <div class="row g-3">
      <div class="col-lg-8">
        @if (loading()) { <pm-skeleton [rows]="4" /> } @else {
          @for (r of resumes(); track r.id) {
            <div class="st-row">
              <i class="bi bi-file-earmark-person fs-3" aria-hidden="true"></i>
              <a class="flex-grow-1 min-w-0 text-decoration-none" [routerLink]="['/student/resume', r.id]">
                <strong class="st-h d-block text-truncate">{{ r.title }}</strong>
                <span class="small st-muted">{{ nameOf(r.templateKey) }} template · edited {{ r.updatedAt | date: 'medium' }}</span>
              </a>
              @if (r.atsScore !== null && r.atsScore !== undefined) {
                <span class="score" [style.background]="tint(r.atsScore)" [style.color]="ink(r.atsScore)" title="Last ATS score">ATS {{ r.atsScore }}</span>
              }
              <a class="btn btn-sm btn-primary" [routerLink]="['/student/resume', r.id]"><i class="bi bi-pencil"></i> Edit</a>
              <button class="btn btn-sm btn-outline-secondary" (click)="copy(r)" aria-label="Duplicate"><i class="bi bi-copy"></i></button>
              <button class="btn btn-sm btn-outline-danger" (click)="remove(r)" aria-label="Delete"><i class="bi bi-trash"></i></button>
            </div>
          } @empty { <pm-empty-state icon="bi-file-earmark-person" title="No resume yet" text="Make a clean, ATS-friendly resume in a few minutes. Your college details are filled in for you." /> }
        }
      </div>

      <div class="col-lg-4">
        <div class="st-card mb-3">
          <h2 class="h6 st-h">New resume</h2>
          <label class="form-label small fw-semibold" for="rs-title">Name</label>
          <input id="rs-title" class="form-control form-control-sm mb-2" maxlength="120" placeholder="e.g. Software developer resume" [(ngModel)]="title" />
          <div class="small fw-semibold mb-1">Template</div>
          <div class="tpl-pick mb-3" role="group" aria-label="Template">
            @for (t of templates; track t.key) { <button [class.on]="tpl() === t.key" (click)="tpl.set(t.key)" [attr.aria-pressed]="tpl() === t.key">{{ t.name }}</button> }
          </div>
          <div class="d-grid gap-2">
            <button class="btn btn-primary btn-sm" [disabled]="busy()" (click)="create(true)"><i class="bi bi-person-check"></i> Start with my college details</button>
            <button class="btn btn-outline-secondary btn-sm" [disabled]="busy()" (click)="create(false)"><i class="bi bi-file-earmark"></i> Start blank</button>
          </div>
          <hr>
          <div class="small fw-semibold mb-1">Already have a resume?</div>
          <pm-file-upload accept=".pdf" [maxMb]="5" [disabled]="busy()" hint="PDF with selectable text · max 5 MB" (fileSelected)="importPdf($event)" />
          <p class="small st-muted mt-2 mb-0">We read the PDF and fill the editor. Always check every section afterwards.</p>
        </div>

        <div class="st-card">
          <h2 class="h6 st-h">Check any resume for ATS</h2>
          <p class="small st-muted">Upload a PDF to see how an applicant tracking system reads it.</p>
          <textarea class="form-control form-control-sm mb-2" rows="3" maxlength="8000" placeholder="Job description (optional)" aria-label="Job description" [(ngModel)]="jd"></textarea>
          <pm-file-upload accept=".pdf" [maxMb]="5" [disabled]="busy()" hint="PDF · max 5 MB" (fileSelected)="check($event)" />
        </div>
      </div>

      @if (report()) {
        <div class="col-12"><div class="st-card"><h2 class="h6 st-h">ATS result for your uploaded PDF</h2><pm-ats-report [report]="report()" /></div></div>
      }
    </div>`,
})
export class ResumeList implements OnInit {
  private api = inject(ResumeService);
  private router = inject(Router);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);

  readonly templates = TEMPLATES;
  resumes = signal<ResumeSummary[]>([]);
  loading = signal(true);
  busy = signal(false);
  tpl = signal<TemplateKey>('classic');
  report = signal<AtsReport | null>(null);
  title = '';
  jd = '';

  ngOnInit(): void { this.load(); }

  load(): void { this.api.list().subscribe({ next: r => { this.resumes.set(r); this.loading.set(false); }, error: () => this.loading.set(false) }); }

  nameOf(k: TemplateKey): string { return TEMPLATES.find(t => t.key === k)?.name ?? k; }
  tint(s: number): string { return s >= 80 ? '#dcfce7' : s >= 60 ? '#ecfccb' : s >= 40 ? '#fef3c7' : '#fee2e2'; }
  ink(s: number): string { return s >= 80 ? '#166534' : s >= 60 ? '#3f6212' : s >= 40 ? '#92400e' : '#991b1b'; }

  async create(prefill: boolean): Promise<void> {
    this.busy.set(true);
    try {
      const r = await firstValueFrom(this.api.create({ title: this.title.trim() || 'My resume', templateKey: this.tpl(), prefill }));
      void this.router.navigate(['/student/resume', r.id]);
    } finally { this.busy.set(false); }
  }

  async importPdf(file: File): Promise<void> {
    this.busy.set(true);
    try {
      const data = await firstValueFrom(this.api.importPdf(file));
      const r = await firstValueFrom(this.api.create({ title: this.title.trim() || file.name.replace(/\.pdf$/i, '').slice(0, 100), templateKey: this.tpl(), prefill: false, data }));
      this.toast.info('Imported. Please check every section.');
      void this.router.navigate(['/student/resume', r.id]);
    } finally { this.busy.set(false); }
  }

  async check(file: File): Promise<void> {
    this.busy.set(true);
    try { this.report.set(await firstValueFrom(this.api.atsUpload(file, this.jd.trim()))); } finally { this.busy.set(false); }
  }

  async copy(r: ResumeSummary): Promise<void> {
    this.busy.set(true);
    try { await firstValueFrom(this.api.duplicate(r.id)); this.load(); this.toast.success('Resume duplicated'); } finally { this.busy.set(false); }
  }

  async remove(r: ResumeSummary): Promise<void> {
    const c = await this.confirm.ask({ title: 'Delete this resume?', message: `"${r.title}" will be deleted for good.`, confirmText: 'Delete', tone: 'danger' });
    if (!c.ok) return;
    await firstValueFrom(this.api.remove(r.id));
    this.load();
  }
}
