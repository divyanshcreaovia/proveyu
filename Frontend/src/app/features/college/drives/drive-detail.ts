import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { PlacementDriveService } from '../services/placement-drive.service';
import { CollegeService } from '../services/college.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { Drive, DriveStatus } from '../../../core/models/college.models';
import { StatusBadge } from '../../../shared/ui/status-badge';
import { Skeleton, ErrorState } from '../../../shared/ui/states';
import { EligibilityTab } from './tabs/eligibility-tab';
import { ApplicantsTab } from './tabs/applicants-tab';
import { RoundsTab } from './tabs/rounds-tab';
import { DriveInterviewsTab } from './tabs/interviews-tab';
import { DriveOffersTab } from './tabs/offers-tab';
import { CompanyAccessTab } from './tabs/company-access-tab';
import { DriveDemo } from './drive-demo';

const NEXT: Record<DriveStatus, { to: DriveStatus; label: string; tone: string }[]> = {
  DRAFT: [{ to: 'PUBLISHED', label: 'Publish', tone: 'primary' }, { to: 'CANCELLED', label: 'Cancel drive', tone: 'outline-danger' }],
  PUBLISHED: [{ to: 'ONGOING', label: 'Mark ongoing', tone: 'primary' }, { to: 'DRAFT', label: 'Unpublish', tone: 'outline-secondary' },
    { to: 'CANCELLED', label: 'Cancel drive', tone: 'outline-danger' }],
  ONGOING: [{ to: 'COMPLETED', label: 'Complete drive', tone: 'success' }, { to: 'CANCELLED', label: 'Cancel drive', tone: 'outline-danger' }],
  COMPLETED: [], CANCELLED: [],
};

const count = (d: Drive, k: string) => d.applicationCounts[k] ?? 0;

/** 0 set up, 1 applications, 2 rounds, 3 offers, 4 done. */
export function driveStage(d: Drive): number {
  if (d.status === 'COMPLETED') return 4;
  if (d.status === 'DRAFT') return 0;
  if (d.status === 'PUBLISHED') return 1;
  return count(d, 'IN_PROCESS') || !(count(d, 'SELECTED') || d.offersCount) ? 2 : 3;
}

/** The one thing the placement cell would do next, from what the drive already has. */
export function driveNextStep(d: Drive): { text: string; tab?: string; action?: string } | null {
  const applied = count(d, 'APPLIED'), shortlisted = count(d, 'SHORTLISTED'), inProcess = count(d, 'IN_PROCESS'), selected = count(d, 'SELECTED');
  switch (d.status) {
    case 'DRAFT': return { text: 'Check who is eligible, then press Publish.', tab: 'Eligibility', action: 'See eligible students' };
    case 'PUBLISHED':
      if (!applied && !shortlisted) return { text: 'Waiting for students to apply. You can remind eligible students or register them.', tab: 'Eligibility', action: 'Open eligibility' };
      if (!d.roundsCount) return { text: 'Add the selection rounds.', tab: 'Rounds', action: 'Add rounds' };
      if (!shortlisted) return { text: `Shortlist the ${applied} applicant(s) who will take round 1.`, tab: 'Applicants', action: 'Shortlist' };
      return { text: `Start round 1 with ${shortlisted} shortlisted student(s).`, tab: 'Rounds', action: 'Open rounds' };
    case 'ONGOING':
      if (inProcess) return { text: `Record the round results (${inProcess} student(s) still in the process), then Complete & advance.`, tab: 'Rounds', action: 'Enter results' };
      if (selected && d.offersCount < selected) return { text: `Record offers for ${selected - d.offersCount} selected student(s).`, tab: 'Offers', action: 'Record offers' };
      return { text: 'Everything is recorded. Press Complete drive.' };
    default: return null;
  }
}

@Component({
  selector: 'pm-drive-detail',
  imports: [RouterLink, DatePipe, StatusBadge, Skeleton, ErrorState, EligibilityTab, ApplicantsTab, RoundsTab, DriveInterviewsTab, DriveOffersTab, CompanyAccessTab, DriveDemo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="d-flex justify-content-between align-items-center gap-2 flex-wrap">
      <a routerLink="/college/drives" class="small"><i class="bi bi-arrow-left"></i> All drives</a>
      <pm-drive-demo />
    </div>
    @if (failed()) { <pm-error-state (retry)="load()" /> }
    @else if (!drive()) { <pm-skeleton [rows]="8" /> }
    @else {
      @let d = drive()!;
      <header class="pm-dd-head">
        <div class="min-w-0">
          <h2 class="h5 fw-bold mb-1 text-truncate">{{ d.title }}</h2>
          <div class="small text-body-secondary d-flex flex-wrap gap-2 align-items-center">
            <pm-status [value]="d.status" /><span>{{ d.companyName }}</span>·<span>{{ d.roleTitle }}</span>·
            <span>{{ d.ctcLpa ? d.ctcLpa + ' LPA' : '' }}{{ d.stipendMonthly ? ' ₹' + d.stipendMonthly + '/mo' : '' }}</span>
            @if (d.tierName) { <span class="badge text-bg-light border">{{ d.tierName }}</span> }
            @if (d.registrationDeadline) { ·<span>Apply by {{ d.registrationDeadline | date: 'medium' }}</span> }
          </div>
        </div>
        @if (college.canWrite() && d.canManage !== false) {
          <div class="d-flex flex-wrap gap-2">
            @if (d.status !== 'COMPLETED' && d.status !== 'CANCELLED') { <a class="btn btn-sm btn-outline-secondary" [routerLink]="['/college/drives', d.id, 'edit']"><i class="bi bi-pencil"></i> Edit</a> }
            <button class="btn btn-sm btn-outline-secondary" (click)="clone()"><i class="bi bi-copy"></i> Clone</button>
            @for (n of next(d.status); track n.to) { <button class="btn btn-sm btn-{{ n.tone }}" (click)="transition(n.to)">{{ n.label }}</button> }
            @if (d.status !== 'ONGOING') { <button class="btn btn-sm btn-outline-danger" (click)="remove()" aria-label="Delete drive"><i class="bi bi-trash"></i></button> }
          </div>
        }
      </header>
      @if (college.canWrite() && d.canManage === false) {
        <div class="alert alert-secondary small py-2"><i class="bi bi-info-circle"></i> This drive is open to branches outside your access, so publishing, rounds and
          company access are done by the TPO. You can work with the students of your branches.</div>
      }
      @if (d.status !== 'CANCELLED') {
        <nav class="pm-dd-steps" aria-label="Drive progress">
          <ol>
            @for (s of stages; track s; let i = $index) {
              <li [class.done]="i < stage(d)" [class.now]="i === stage(d)" [attr.aria-current]="i === stage(d) ? 'step' : null">
                <span class="pm-dd-dot">@if (i < stage(d)) { <i class="bi bi-check2"></i> } @else { {{ i + 1 }} }</span>{{ s }}</li>
            }
          </ol>
          @if (college.canWrite() && d.canManage !== false && nextStep(d); as n) {
            <div class="pm-dd-next"><span><strong>Next:</strong> {{ n.text }}</span>
              @if (n.tab && n.tab !== tab()) { <button type="button" class="btn btn-sm btn-outline-primary" (click)="tab.set(n.tab)">{{ n.action }}</button> }</div>
          }
        </nav>
      }
      <ul class="nav nav-tabs small mb-3 flex-nowrap overflow-auto" role="tablist">
        @for (t of tabs; track t) {
          <li class="nav-item"><button class="nav-link text-nowrap" role="tab" [class.active]="tab() === t" [attr.aria-selected]="tab() === t" (click)="tab.set(t)">{{ t }}</button></li>
        }
      </ul>
      @switch (tab()) {
        @case ('Overview') {
          <div class="row g-3">
            <div class="col-lg-8"><section class="pm-dd-card">
              <h3 class="h6">Job description</h3><p class="small pm-dd-pre">{{ d.jobDescription || 'Not provided.' }}</p>
              @if (d.skills.length) { <h3 class="h6">Skills</h3><p>@for (s of d.skills; track s) { <span class="badge rounded-pill text-bg-secondary me-1">{{ s }}</span> }</p> }
              @if (d.ctcBreakup) { <h3 class="h6">CTC breakup</h3><p class="small pm-dd-pre">{{ d.ctcBreakup }}</p> }
            </section></div>
            <div class="col-lg-4"><section class="pm-dd-card small">
              <dl class="mb-0">
                <dt>Type</dt><dd>{{ nice(d.driveType) }}</dd>
                <dt>Mode / venue</dt><dd>{{ nice(d.mode ?? '') }} · {{ d.venue || 'TBD' }}</dd>
                <dt>Location</dt><dd>{{ d.location || '-' }}</dd>
                <dt>Drive date</dt><dd>{{ d.driveDate || 'TBD' }}</dd>
                <dt>Bond</dt><dd>{{ d.bondMonths ? d.bondMonths + ' months' : 'None' }} {{ d.bondDetails ?? '' }}</dd>
                <dt>Eligibility</dt><dd>CGPA ≥ {{ d.eligibility.minCgpa ?? 'any' }} · 10th ≥ {{ d.eligibility.minTenth ?? 'any' }} · 12th ≥ {{ d.eligibility.minTwelfth ?? 'any' }}
                  · backlogs ≤ {{ d.eligibility.maxActiveBacklogs ?? 'any' }} · batches {{ d.eligibility.batchYears?.length ? d.eligibility.batchYears!.join(', ') : 'all' }}
                  · branches {{ branchCodes(d) }}</dd>
                <dt>Pipeline</dt><dd>@for (e of counts(d); track e[0]) { <span class="me-2">{{ nice(e[0]) }}: <strong>{{ e[1] }}</strong></span> } @empty { No applicants yet }</dd>
                <dt>Rounds / offers</dt><dd>{{ d.roundsCount }} rounds · {{ d.offersCount }} offers</dd>
              </dl>
            </section></div>
          </div>
        }
        @case ('Eligibility') { <pm-eligibility-tab [drive]="d" /> }
        @case ('Applicants') { <pm-applicants-tab [drive]="d" (changed)="load()" /> }
        @case ('Rounds') { <pm-rounds-tab [drive]="d" (changed)="load()" /> }
        @case ('Interviews') { <pm-drive-interviews-tab [drive]="d" /> }
        @case ('Offers') { <pm-drive-offers-tab [drive]="d" (changed)="load()" /> }
        @case ('Company access') { <pm-company-access-tab [drive]="d" /> }
      }
    }`,
  styles: [`
    .pm-dd-head { display: flex; flex-wrap: wrap; gap: .75rem; justify-content: space-between; align-items: flex-start; margin: .5rem 0 1rem; }
    /* long drive titles wrap on a phone instead of running out of the card */
    .pm-dd-head > .min-w-0 { min-width: 0; max-width: 100%; overflow-wrap: anywhere; }
    @media (max-width: 575.98px) { .pm-dd-head h2 { white-space: normal !important; } }
    .pm-dd-card { background: var(--pm-card-bg, #fff); border: 1px solid var(--pm-card-border, #e2e8f0); border-radius: 16px; box-shadow: var(--pm-card-shadow, 0 4px 16px rgba(0,0,0,.02)); padding: 1.5rem; height: 100%; }
    .pm-dd-steps { margin-bottom: 1rem; }
    .pm-dd-steps ol { display: flex; gap: .25rem 1.25rem; flex-wrap: wrap; list-style: none; padding: 0; margin: 0 0 .5rem; font-size: .8rem; color: var(--bs-secondary-color); }
    .pm-dd-steps li { display: flex; align-items: center; gap: .4rem; }
    .pm-dd-dot { width: 1.4rem; height: 1.4rem; border-radius: 50%; display: grid; place-items: center; background: var(--bs-secondary-bg); font-weight: 700; font-size: .72rem; }
    .pm-dd-steps li.done .pm-dd-dot { background: #15803d; color: #fff; }
    .pm-dd-steps li.now { color: var(--bs-body-color); font-weight: 700; } .pm-dd-steps li.now .pm-dd-dot { background: #2563eb; color: #fff; }
    .pm-dd-next { display: flex; flex-wrap: wrap; gap: .5rem; align-items: center; justify-content: space-between; font-size: .85rem; padding: .55rem .8rem;
      border: 1px solid var(--pm-card-border, #e2e8f0); border-radius: 12px; background: var(--pm-card-bg, #fff); }
    .pm-dd-pre { white-space: pre-wrap; } dt { color: var(--bs-secondary-color); font-weight: 500; } dd { margin-bottom: .6rem; }
  `],
})
export class DriveDetail implements OnInit {
  private svc = inject(PlacementDriveService);
  college = inject(CollegeService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  private router = inject(Router);
  id = input.required<string>();
  /** ?show=Rounds: open the drive on that tab (links from the dashboard). */
  show = input<string>();
  drive = signal<Drive | null>(null);
  failed = signal(false);
  tabs = ['Overview', 'Eligibility', 'Applicants', 'Rounds', 'Interviews', 'Offers', 'Company access'];
  tab = signal('Overview');

  ngOnInit(): void {
    const wanted = this.show();
    if (wanted && this.tabs.includes(wanted)) this.tab.set(wanted);
    this.load();
  }
  load(): void {
    this.failed.set(false);
    this.svc.get(this.id()).subscribe({ next: d => this.drive.set(d), error: () => this.failed.set(true) });
  }
  next(s: DriveStatus) { return NEXT[s]; }
  readonly stages = ['Set up', 'Applications', 'Selection rounds', 'Offers', 'Completed'];
  nice(v: string): string { return v.charAt(0) + v.slice(1).toLowerCase().replace(/_/g, ' '); }
  stage(d: Drive): number { return driveStage(d); }
  nextStep(d: Drive) { return driveNextStep(d); }
  counts(d: Drive): [string, number][] { return Object.entries(d.applicationCounts); }
  branchCodes(d: Drive): string {
    const ids = d.eligibility.branchIds ?? [];
    return ids.length ? this.college.branches().filter(b => ids.includes(b.id)).map(b => b.code).join(', ') : 'all';
  }

  async transition(to: DriveStatus): Promise<void> {
    const msgs: Partial<Record<DriveStatus, string>> = {
      PUBLISHED: 'Eligible students will be notified in-app and by e-mail and can start applying.',
      CANCELLED: 'Applicants will be notified. This cannot be undone.', COMPLETED: 'No further changes to rounds will be possible.',
    };
    const r = await this.confirm.ask({ title: `${to === 'DRAFT' ? 'Unpublish' : 'Move to ' + to.toLowerCase()}?`, message: msgs[to] ?? 'Change the drive status.',
      tone: to === 'CANCELLED' ? 'danger' : 'primary', inputLabel: to === 'CANCELLED' ? 'Reason (shared with applicants)' : undefined, inputRequired: to === 'CANCELLED' });
    if (!r.ok) return;
    this.svc.transition(this.id(), to, r.value || undefined).subscribe(d => { this.drive.set(d); this.toast.success(`Drive is now ${d.status.toLowerCase()}`); });
  }
  clone(): void { this.svc.clone(this.id()).subscribe(d => { this.toast.success('Drive cloned as draft'); this.router.navigate(['/college/drives', d.id, 'edit']); }); }
  async remove(): Promise<void> {
    const r = await this.confirm.ask({ title: 'Move drive to trash?', message: 'You can restore it from the Trash view.', tone: 'danger', confirmText: 'Move to trash' });
    if (r.ok) this.svc.remove(this.id()).subscribe(() => { this.toast.success('Drive moved to trash'); this.router.navigateByUrl('/college/drives'); });
  }
}
