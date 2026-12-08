import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Modal } from '../../../shared/ui/modal';
import { FormsModule } from '@angular/forms';
import { SettingsService } from '../services/settings.service';
import { CollegeService } from '../services/college.service';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { Batch, Branch, BreakdownRow, Programme, UnlistedDegree, CollegeProfile, EmailTemplate, Policy, Tier, MailSettings } from '../../../core/models/college.models';
import { FileUpload } from '../../../shared/ui/file-upload';
import { Skeleton } from '../../../shared/ui/states';
import { EmailPreview } from './email-preview';

@Component({
  selector: 'pm-college-settings',
  imports: [FormsModule, FileUpload, Skeleton, EmailPreview, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ul class="nav nav-tabs small mb-3 flex-nowrap overflow-auto" role="tablist">
      @for (t of tabs; track t) { <li class="nav-item"><button class="nav-link text-nowrap" role="tab" [class.active]="tab() === t" (click)="tab.set(t)">{{ t }}</button></li> }
    </ul>
    <section class="pm-st-card">
      @switch (tab()) {
        @case ('Profile & branding') {
          @if (!profile()) { <pm-skeleton /> } @else {
            <form class="row g-3" (ngSubmit)="saveProfile()">
              <div class="col-md-8"><label class="form-label small fw-semibold" for="st-name">College name</label><input id="st-name" class="form-control" [(ngModel)]="p.collegeName" name="n" /></div>
              <div class="col-md-4"><label class="form-label small fw-semibold" for="st-code">AICTE / UGC code</label><input id="st-code" class="form-control" [value]="profile()!.aicteCode" disabled /></div>
              <div class="col-md-6"><label class="form-label small fw-semibold" for="st-uni">University</label><input id="st-uni" class="form-control" [(ngModel)]="p.university" name="u" /></div>
              <div class="col-md-3"><label class="form-label small fw-semibold" for="st-city">City</label><input id="st-city" class="form-control" [(ngModel)]="p.city" name="c" /></div>
              <div class="col-md-3"><label class="form-label small fw-semibold" for="st-state">State</label><input id="st-state" class="form-control" [(ngModel)]="p.state" name="s" /></div>
              <div class="col-md-6"><label class="form-label small fw-semibold" for="st-web">Website</label><input id="st-web" class="form-control" [(ngModel)]="p.website" name="w" /></div>
              <div class="col-md-3"><label class="form-label small fw-semibold" for="st-ay">Academic year</label><input id="st-ay" class="form-control" [(ngModel)]="p.currentAcademicYear" name="ay" placeholder="2025-26" /></div>
              <div class="col-md-3"><label class="form-label small fw-semibold" for="st-color">Brand colour</label><input id="st-color" type="color" class="form-control form-control-color" [(ngModel)]="p.brandColor" name="bc" /></div>
              <div class="col-md-6"><label class="form-label small fw-semibold" for="st-tpo">TPO name</label><input id="st-tpo" class="form-control" [(ngModel)]="p.tpoName" name="tn" /></div>
              <div class="col-md-6"><label class="form-label small fw-semibold" for="st-tph">TPO phone</label><input id="st-tph" class="form-control" [(ngModel)]="p.tpoPhone" name="tp" /></div>
              <div class="col-12 text-end"><button class="btn btn-primary btn-sm">Save profile</button></div>
            </form>
            <hr><h3 class="h6">Logo</h3>
            <div class="d-flex gap-3 align-items-center flex-wrap">
              @if (logo()) { <img [src]="logo()" alt="College logo" class="pm-st-logo" /> }
              <div class="flex-grow-1"><pm-file-upload accept=".png,.jpg,.jpeg" [maxMb]="2" label="Upload logo (PNG/JPG, max 2 MB)" (fileSelected)="uploadLogo($event)" /></div>
            </div>
          }
        }
        @case ('Placement policy') {
          @if (policy(); as pol) {
            <form (ngSubmit)="savePolicy()" class="row g-3">
              <fieldset class="col-12"><legend class="form-label small fw-semibold">Policy mode</legend>
                @for (o of policyModes; track o.v) {
                  <div class="form-check"><input class="form-check-input" type="radio" [id]="'pm' + o.v" name="mode" [value]="o.v" [(ngModel)]="pol.policyMode" />
                    <label class="form-check-label small" [for]="'pm' + o.v"><strong>{{ o.l }}</strong> - {{ o.d }}</label></div>
                }</fieldset>
              <div class="col-md-4"><label class="form-label small fw-semibold" for="po-max">Max active applications per student</label>
                <input id="po-max" type="number" min="1" class="form-control" [(ngModel)]="pol.maxApplications" name="ma" placeholder="Unlimited" /></div>
              <div class="col-md-4"><label class="form-label small fw-semibold" for="po-off">Max offers per student</label>
                <input id="po-off" type="number" min="1" max="10" class="form-control" [(ngModel)]="pol.maxOffers" name="mo" /></div>
              <div class="col-md-4"><label class="form-label small fw-semibold" for="po-hike">Min CTC hike for upgrade (%)</label>
                <input id="po-hike" type="number" min="0" class="form-control" [(ngModel)]="pol.upgradeMinHikePercent" name="h" /></div>
              @if (pol.policyMode === 'TIER_UPGRADE') {
                <div class="col-12 d-flex align-items-center gap-2 flex-wrap">
                  <div class="form-check m-0"><input id="po-same" type="checkbox" class="form-check-input" [(ngModel)]="sameTierOn" name="st" />
                    <label for="po-same" class="form-check-label small">Also allow a drive of the <strong>same tier</strong> when its CTC is higher by at least</label></div>
                  <input type="number" min="1" max="500" class="form-control form-control-sm" style="width: 90px" aria-label="Same tier minimum CTC hike (%)"
                    [(ngModel)]="sameTierPercent" name="stp" [disabled]="!sameTierOn" />
                  <span class="small">%</span>
                  <div class="form-text w-100 mt-0">A lower tier is never allowed, and the maximum offers per student still applies.</div>
                </div>
              }
              <div class="col-12 form-check ms-2"><input id="po-block" type="checkbox" class="form-check-input" [(ngModel)]="pol.blockAfterAccept" name="b" />
                <label for="po-block" class="form-check-label small">Block further applications after a student accepts an offer (one-offer mode)</label></div>
              <div class="col-md-8"><label class="form-label small fw-semibold" for="po-offc">Off-campus jobs (posted by ProveYu)</label>
                <select id="po-offc" class="form-select" [(ngModel)]="pol.offCampusPolicy" name="oc">
                  <option value="ALLOW">Students may apply</option>
                  <option value="BLOCK_PLACED">Placed students may not apply</option>
                  <option value="DISABLED">Turned off for our students</option>
                </select>
                <div class="form-text">You see your students' off-campus applications and offers under Off-campus.</div></div>
              <div class="col-12 text-end"><button class="btn btn-primary btn-sm">Save policy</button></div>
            </form>
          }
        }
        @case ('Branches & batches') {
          <div class="row g-4">
            <div class="col-lg-6"><h3 class="h6">Branches</h3>
              @for (b of branches(); track b.id) {
                <div class="d-flex align-items-center gap-2 border-bottom py-2 small pm-st-row" role="button" tabindex="0" (click)="show('branch', b.id, b.code + ' · ' + b.name)" (keydown.enter)="show('branch', b.id, b.code + ' · ' + b.name)" [attr.aria-label]="'Breakdown of ' + b.name"><span class="badge text-bg-secondary">{{ b.code }}</span><span class="flex-grow-1">{{ b.name }}</span>
                  <span class="text-body-secondary">{{ b.students }} students</span>
                  <button class="btn btn-sm btn-link text-danger" [disabled]="b.students > 0" (click)="$event.stopPropagation(); deleteBranch(b)" aria-label="Delete branch"><i class="bi bi-trash"></i></button></div>
              }
              <div class="small text-body-secondary mt-1">{{ total() }} students in all. Click a row to see the breakdown.</div>
              <form class="d-flex gap-2 mt-2" (ngSubmit)="addBranch()">
                <input class="form-control form-control-sm" style="max-width:110px" placeholder="e.g. IT" aria-label="Branch code" [(ngModel)]="nb.code" name="bc" />
                <input class="form-control form-control-sm" placeholder="e.g. Information Technology" aria-label="Branch name" [(ngModel)]="nb.name" name="bn" />
                <button class="btn btn-sm btn-outline-primary" [disabled]="!nb.code || !nb.name">Add</button></form>
            </div>
            <div class="col-lg-6"><h3 class="h6 mb-0">Batches</h3><p class="small text-body-secondary mb-1">Close a batch to stop new students joining it. The students already in it, their drives and exams stay as they are.</p>
              @for (b of batches(); track b.id) {
                <div class="d-flex align-items-center gap-2 border-bottom py-2 small pm-st-row" role="button" tabindex="0" (click)="show('batch', '' + b.gradYear, b.gradYear + ' · ' + b.label)" (keydown.enter)="show('batch', '' + b.gradYear, b.gradYear + ' · ' + b.label)" [attr.aria-label]="'Breakdown of batch ' + b.gradYear"><strong>{{ b.gradYear }}</strong><span class="flex-grow-1">{{ b.label }}</span>
                  <span class="text-body-secondary">{{ b.students }} students</span>
                  <div class="form-check form-switch m-0 d-flex align-items-center gap-2" (click)="$event.stopPropagation()" [title]="b.active ? 'Open: new students can be added to this batch' : 'Closed: no new students; the ones already in it stay as they are'"><input class="form-check-input" type="checkbox" [checked]="b.active" (change)="toggleBatch(b)" [attr.aria-label]="'Open for new students ' + b.gradYear" /><span class="text-body-secondary">{{ b.active ? 'Open' : 'Closed' }}</span></div>
                  <button class="btn btn-sm btn-link text-danger" (click)="$event.stopPropagation(); deleteBatch(b)" aria-label="Delete batch"><i class="bi bi-trash"></i></button></div>
              }
              @if (unlistedBatches().length) {
                <div class="alert alert-warning small py-2 mt-2 mb-0" role="status"><strong>{{ unlistedCount() }} students are in batches that are not in this list.</strong> Add a batch to manage it here.
                  <div class="d-flex flex-wrap gap-2 mt-1">@for (u of unlistedBatches(); track u.year) {
                    <button type="button" class="btn btn-sm btn-outline-secondary py-0" (click)="addListedBatch(u.year)" [attr.aria-label]="'Add batch ' + u.year">+ {{ u.year }} <span class="text-body-secondary">({{ u.students }})</span></button> }</div></div>
              }
              <form class="d-flex gap-2 mt-2" (ngSubmit)="addBatch()">
                <input type="number" class="form-control form-control-sm" style="max-width:110px" placeholder="e.g. 2026" aria-label="Graduation year" [(ngModel)]="nbt.gradYear" name="by" />
                <input class="form-control form-control-sm" placeholder="e.g. Batch 2026" aria-label="Batch label" [(ngModel)]="nbt.label" name="bl" />
                <button class="btn btn-sm btn-outline-primary" [disabled]="!nbt.gradYear">Add</button></form>
            </div>
            <div class="col-12"><h3 class="h6 mb-1">Programmes</h3>
              <p class="small text-body-secondary mb-2">The degrees of your college and how many years each lasts (B.Tech 4, MBA 2, B.Arch 5...). The examination portal uses this to tell which year of study every student is in. A degree that is not listed is worked out from its name.</p>
              <div class="row g-3"><div class="col-lg-6">
              @for (g of programmes(); track g.id) {
                <div class="d-flex align-items-center gap-2 border-bottom py-2 small pm-st-row" role="button" tabindex="0" (click)="show('programme', g.name, g.name)" (keydown.enter)="show('programme', g.name, g.name)" [attr.aria-label]="'Breakdown of ' + g.name"><span class="flex-grow-1">{{ g.name }}</span>
                  <span class="text-body-secondary">{{ g.students }} students</span>
                  <select class="form-select form-select-sm w-auto" (click)="$event.stopPropagation()" [attr.aria-label]="'Years of ' + g.name" [ngModel]="g.courseYears" (ngModelChange)="setYears(g, +$event)">
                    @for (n of yearOptions; track n) { <option [ngValue]="n">{{ n }} {{ n === 1 ? 'year' : 'years' }}</option> }</select>
                  <button class="btn btn-sm btn-link text-danger" [disabled]="g.students > 0" [title]="g.students > 0 ? 'Students have this degree' : 'Delete'" (click)="$event.stopPropagation(); deleteProgramme(g)" aria-label="Delete programme"><i class="bi bi-trash"></i></button></div>
              } @empty { <div class="small text-body-secondary py-2">No programme listed yet.</div> }
              <div class="small text-body-secondary mt-1">Counts are for the whole college.</div>
              <form class="d-flex gap-2 mt-2" (ngSubmit)="addProgramme()">
                <input class="form-control form-control-sm" placeholder="e.g. B.Tech" aria-label="Programme name" [(ngModel)]="np.name" name="pn" />
                <select class="form-select form-select-sm w-auto" aria-label="Years" [(ngModel)]="np.courseYears" name="py">@for (n of yearOptions; track n) { <option [ngValue]="n">{{ n }} {{ n === 1 ? 'year' : 'years' }}</option> }</select>
                <button class="btn btn-sm btn-outline-primary" [disabled]="!np.name.trim()">Add</button></form>
              </div>
              <div class="col-lg-6">
                <div class="small fw-semibold mb-1">Degrees on students that are not in the list</div>
                @for (u of unlisted(); track u.degree) {
                  <div class="d-flex align-items-center gap-2 border-bottom py-1 small"><span class="flex-grow-1">{{ u.degree }}</span><span class="text-body-secondary">{{ u.students }} students · {{ u.suggestedYears }} {{ u.suggestedYears === 1 ? 'year' : 'years' }}</span>
                    <button class="btn btn-sm btn-outline-primary py-0" (click)="adopt([u.degree])">Add</button></div>
                } @empty { <div class="small text-body-secondary py-1">Every degree written on a student is in the list.</div> }
                @if (unlisted().length > 1) { <button class="btn btn-sm btn-primary mt-2" (click)="adoptAll()">Add all {{ unlisted().length }} with the suggested years</button> }
              </div></div>
            </div>
          </div>
        }
        @case ('Tiers') {
          <p class="small text-body-secondary">Drives are tiered by CTC (higher rank = better). The dream policy lets placed students apply only to higher tiers.</p>
          <div class="table-responsive"><table class="table table-sm align-middle small">
            <thead><tr><th>Name</th><th>Rank</th><th>Min CTC (LPA)</th><th></th></tr></thead>
            <tbody>@for (t of tiers(); track $index) {
              <tr><td><input class="form-control form-control-sm" aria-label="Tier name" [(ngModel)]="t.name" /></td>
                <td><input type="number" min="1" class="form-control form-control-sm" style="width:80px" aria-label="Rank" [(ngModel)]="t.tierRank" /></td>
                <td><input type="number" min="0" step="0.5" class="form-control form-control-sm" style="width:110px" aria-label="Min CTC" [(ngModel)]="t.minCtcLpa" /></td>
                <td><button class="btn btn-sm btn-link text-danger" (click)="tiers.set(removeAt(tiers(), $index))" aria-label="Remove tier"><i class="bi bi-x-lg"></i></button></td></tr>
            }</tbody></table></div>
          <div class="d-flex justify-content-between"><button class="btn btn-sm btn-outline-secondary" (click)="addTier()">Add tier</button>
            <button class="btn btn-sm btn-primary" (click)="saveTiers()">Save tiers</button></div>
        }
        @case ('E-mail templates') {
          <form class="row g-2 align-items-end mb-2" (ngSubmit)="saveMail()">
            <div class="col-md-5"><label class="form-label small fw-semibold" for="st-from">Sender name</label>
              <input id="st-from" class="form-control form-control-sm" maxlength="100" placeholder="e.g. LTCE Placement Cell" [(ngModel)]="mail.fromName" name="fn" /></div>
            <div class="col-md-5"><label class="form-label small fw-semibold" for="st-reply">Replies go to</label>
              <input id="st-reply" type="email" class="form-control form-control-sm" maxlength="190" placeholder="tpo@yourcollege.edu.in" [(ngModel)]="mail.replyTo" name="rt" /></div>
            <div class="col-md-2 text-end"><button class="btn btn-sm btn-primary w-100">Save</button></div>
          </form>
          <p class="small text-body-secondary border-bottom pb-3">Students see this name on your e-mails and their reply reaches this address. The sending address stays ProveYu's, so delivery is not affected.</p>
          <p class="small text-body-secondary">Placeholders: <code>{{ '{{studentName}}' }}</code>, <code>{{ '{{companyName}}' }}</code>, <code>{{ '{{roleTitle}}' }}</code>, <code>{{ '{{ctc}}' }}</code>,
            <code>{{ '{{deadline}}' }}</code>, <code>{{ '{{when}}' }}</code>, <code>{{ '{{where}}' }}</code>, <code>{{ '{{roundName}}' }}</code>, <code>{{ '{{collegeName}}' }}</code>.</p>
          @for (t of templates(); track t.key) {
            <details class="border rounded-3 p-2 mb-2" (toggle)="setOpen(t.key, $any($event.target).open)"><summary class="small fw-semibold">{{ t.key }} @if (t.customized) { <span class="badge text-bg-info">custom</span> }</summary>
              <div class="row g-3 mt-0">
                <div class="col-xl-6">
                  <label class="form-label small" [for]="'tsub' + t.key">Subject</label><input [id]="'tsub' + t.key" class="form-control form-control-sm mb-2" [(ngModel)]="t.subject" />
                  <label class="form-label small" [for]="'tbody' + t.key">Body (HTML)</label><textarea [id]="'tbody' + t.key" class="form-control form-control-sm font-monospace mb-2" rows="9" [(ngModel)]="t.body"></textarea>
                  <div class="d-flex gap-2 justify-content-end">@if (t.customized) { <button class="btn btn-sm btn-outline-secondary" (click)="resetTemplate(t)">Reset to default</button> }
                    <button class="btn btn-sm btn-primary" (click)="saveTemplate(t)">Save</button></div>
                </div>
                <div class="col-xl-6">
                  <div class="form-label small mb-1">Preview <span class="text-body-secondary">(sample data, updates as you type)</span></div>
                  @if (openTemplates().has(t.key)) {
                    <pm-email-preview [templateKey]="t.key" [subject]="t.subject" [body]="t.body" [collegeName]="profile()?.collegeName ?? ''"
                      [fromName]="mail.fromName" [replyTo]="mail.replyTo" />
                  }
                </div>
              </div></details>
          }
        }
      }
      <pm-modal [open]="!!bd()" [title]="bd()?.title ?? ''" size="lg" (closed)="bd.set(null)">
        @if (bd(); as d) {
          <div class="d-flex align-items-baseline gap-3 mb-3"><span class="display-6 fw-semibold">{{ bdTotal() }}</span><span class="text-body-secondary">students{{ d.kind === 'batch' && !isListed(d.key) ? ' · batch not in the batch list' : '' }}</span></div>
          <div class="row g-4">
            @for (sec of bdSections(); track sec.title) {
              <div class="col-md-6"><h3 class="h6">{{ sec.title }}</h3>
                @for (r of sec.rows; track r.label) {
                  <div class="small mb-2"><div class="d-flex justify-content-between"><span>{{ r.label }}</span><span class="fw-semibold">{{ r.n }} <span class="text-body-secondary fw-normal">· {{ r.pct }}%</span></span></div>
                    <div class="progress" style="height:6px" role="img" [attr.aria-label]="r.label + ' ' + r.n"><div class="progress-bar" [style.width.%]="r.pct"></div></div></div>
                } @empty { <div class="small text-body-secondary">No students.</div> }
                <div class="small text-body-secondary border-top pt-1">Total {{ sec.total }}</div></div>
            }
          </div>
        }
        <div pmFooter>
          @if (bd(); as d) { @if (d.kind !== 'programme') { <button type="button" class="btn btn-sm btn-primary" (click)="viewStudents()">View these students</button> } }
          <button type="button" class="btn btn-sm btn-outline-secondary" (click)="bd.set(null)">Close</button>
        </div>
      </pm-modal>
    </section>`,
  styles: [`.pm-st-row { cursor: pointer; border-radius: .4rem; } .pm-st-row:hover { background: var(--bs-tertiary-bg, rgba(0,0,0,.03)); } .pm-st-card { background: var(--pm-card-bg, #fff); border: 1px solid var(--pm-card-border, #e2e8f0); border-radius: 16px; box-shadow: var(--pm-card-shadow, 0 4px 16px rgba(0,0,0,.02)); padding: 1.5rem; max-width: 1100px; }
    .pm-st-logo { width: 96px; height: 96px; object-fit: contain; border: 1px solid var(--bs-border-color); border-radius: .6rem; }`],
})
export class CollegeSettings implements OnInit {
  private svc = inject(SettingsService);
  private college = inject(CollegeService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  private router = inject(Router);
  tabs = ['Profile & branding', 'Placement policy', 'Branches & batches', 'Tiers', 'E-mail templates'];
  tab = signal(this.tabs[0]);
  profile = signal<CollegeProfile | null>(null);
  logo = signal<string | null>(null);
  policy = signal<Policy | null>(null);
  branches = signal<Branch[]>([]);
  batches = signal<Batch[]>([]);
  programmes = signal<Programme[]>([]);
  unlisted = signal<UnlistedDegree[]>([]);
  readonly yearOptions = [1, 2, 3, 4, 5, 6, 7, 8];
  np = { name: '', courseYears: 4 };
  rows = signal<BreakdownRow[]>([]);
  bd = signal<{ kind: 'branch' | 'batch' | 'programme'; key: string; title: string } | null>(null);
  total = computed(() => this.rows().reduce((a, r) => a + r.students, 0));
  /** Batches that students are in but the batch list does not have. */
  unlistedBatches = computed(() => {
    const listed = new Set(this.batches().map(b => b.gradYear));
    const m = new Map<number, number>();
    for (const r of this.rows()) if (!listed.has(r.batchYear)) m.set(r.batchYear, (m.get(r.batchYear) ?? 0) + r.students);
    return [...m].map(([year, students]) => ({ year, students })).sort((a, b) => a.year - b.year);
  });
  unlistedCount = computed(() => this.unlistedBatches().reduce((a, u) => a + u.students, 0));
  private static key = (s: string) => s.toLowerCase().replace(/[^a-z0-9]/g, '');
  private match(r: BreakdownRow): boolean {
    const d = this.bd(); if (!d) return false;
    if (d.kind === 'branch') return r.branchId === d.key;
    if (d.kind === 'batch') return String(r.batchYear) === d.key;
    return CollegeSettings.key(r.programme) === CollegeSettings.key(d.key);
  }
  bdTotal = computed(() => this.rows().filter(r => this.match(r)).reduce((a, r) => a + r.students, 0));
  /** The window's two lists: the chosen branch / batch / programme counted by each of the other two. */
  bdSections = computed(() => {
    const d = this.bd(); if (!d) return [];
    const rows = this.rows().filter(r => this.match(r));
    const total = rows.reduce((a, r) => a + r.students, 0) || 1;
    const by = (title: string, label: (r: BreakdownRow) => string, order: (a: string, b: string) => number) => {
      const m = new Map<string, number>();
      for (const r of rows) m.set(label(r), (m.get(label(r)) ?? 0) + r.students);
      const list = [...m].map(([label, n]) => ({ label, n, pct: Math.round(n * 100 / total) })).sort((a, b) => order(a.label, b.label));
      return { title, rows: list, total: list.reduce((a, r) => a + r.n, 0) };
    };
    const branchName = (r: BreakdownRow) => { const b = this.branches().find(x => x.id === r.branchId); return b ? `${b.code} · ${b.name}` : 'No branch'; };
    const batchName = (r: BreakdownRow) => `${r.batchYear}${this.batches().some(x => x.gradYear === r.batchYear) ? '' : ' (not in the batch list)'}`;
    const prog = (r: BreakdownRow) => r.programme;
    const asc = (a: string, b: string) => a.localeCompare(b, undefined, { numeric: true });
    if (d.kind === 'branch') return [by('By batch', batchName, asc), by('By programme', prog, asc)];
    if (d.kind === 'batch') return [by('By branch', branchName, asc), by('By programme', prog, asc)];
    return [by('By branch', branchName, asc), by('By batch', batchName, asc)];
  });
  isListed(year: string): boolean { return this.batches().some(b => String(b.gradYear) === year); }
  show(kind: 'branch' | 'batch' | 'programme', key: string, title: string): void { this.bd.set({ kind, key, title }); }
  viewStudents(): void {
    const d = this.bd(); if (!d) return;
    this.bd.set(null);
    this.router.navigate(['/college/students'], { queryParams: d.kind === 'branch' ? { branchId: d.key } : { batchYear: d.key } });
  }
  addListedBatch(year: number): void { this.svc.saveBatch({ gradYear: year, label: `Batch ${year}`, active: true }).subscribe(() => { this.toast.success(`Batch ${year} added`); this.loadBB(); }); }
  tiers = signal<Tier[]>([]);
  templates = signal<EmailTemplate[]>([]);
  p: Partial<CollegeProfile> = {};
  mail: MailSettings = { fromName: '', replyTo: '' };
  saveMail(): void {
    this.svc.saveMail(this.mail).subscribe(m => { this.mail = { fromName: m.fromName ?? '', replyTo: m.replyTo ?? '' }; this.toast.success('E-mail settings saved'); });
  }
  nb = { code: '', name: '' };
  nbt = { gradYear: null as number | null, label: '' };
  policyModes = [
    { v: 'OPEN', l: 'Open', d: 'Placed students can keep applying (only max offers applies).' },
    { v: 'ONE_OFFER', l: 'One student, one offer', d: 'Students with an offer cannot apply further.' },
    { v: 'TIER_UPGRADE', l: 'Dream policy', d: 'Placed students may apply only to higher-tier drives (e.g. Normal → Dream → Super Dream).' },
  ];

  ngOnInit(): void {
    this.svc.profile().subscribe(p => { this.profile.set(p); this.p = { ...p, brandColor: p.brandColor ?? '#2563eb' }; if (p.hasLogo) this.svc.logoUrl().subscribe(u => this.logo.set(u)); });
    this.svc.policy().subscribe(p => this.showPolicy(p));
    this.loadBB();
    this.svc.tiers().subscribe(t => this.tiers.set(t.map(x => ({ ...x }))));
    this.svc.mail().subscribe(m => this.mail = { fromName: m.fromName ?? '', replyTo: m.replyTo ?? '' });
    this.svc.templates().subscribe(t => this.templates.set(t.map(x => ({ ...x }))));
  }
  loadBB(): void { this.svc.branches().subscribe(b => this.branches.set(b)); this.svc.batches().subscribe(b => this.batches.set(b)); this.loadProgrammes(); this.svc.studentBreakdown().subscribe(r => this.rows.set(r)); this.college.loadReference(); }
  loadProgrammes(): void { this.svc.programmes().subscribe(g => this.programmes.set(g)); this.svc.unlistedDegrees().subscribe(u => this.unlisted.set(u)); }
  addProgramme(): void { this.svc.addProgramme({ name: this.np.name.trim(), courseYears: this.np.courseYears }).subscribe(() => { this.np = { name: '', courseYears: this.np.courseYears }; this.loadProgrammes(); }); }
  setYears(g: Programme, years: number): void { this.svc.updateProgramme(g.id, { name: g.name, courseYears: years }).subscribe({ next: () => { this.toast.success(`${g.name} is ${years} ${years === 1 ? 'year' : 'years'}`); this.loadProgrammes(); }, error: () => this.loadProgrammes() }); }
  async deleteProgramme(g: Programme): Promise<void> {
    const r = await this.confirm.ask({ title: `Delete ${g.name}?`, message: 'Students are not changed. A degree that is not listed is worked out from its name.', tone: 'danger' });
    if (r.ok) this.svc.deleteProgramme(g.id).subscribe(() => this.loadProgrammes());
  }
  adopt(degrees: string[]): void { this.svc.adoptDegrees(degrees).subscribe(a => { this.toast.success(`${a.length} programme${a.length === 1 ? '' : 's'} added`); this.loadProgrammes(); }); }
  adoptAll(): void { this.adopt(this.unlisted().map(u => u.degree)); }
  removeAt<T>(arr: T[], i: number): T[] { return arr.filter((_, j) => j !== i); }

  saveProfile(): void {
    this.svc.saveProfile({ collegeName: this.p.collegeName, university: this.p.university, city: this.p.city, state: this.p.state, website: this.p.website || undefined,
      tpoName: this.p.tpoName, tpoPhone: this.p.tpoPhone || undefined, currentAcademicYear: this.p.currentAcademicYear || undefined, brandColor: this.p.brandColor })
      .subscribe(p => { this.profile.set(p); this.toast.success('Profile saved'); this.college.loadMe().subscribe(); });
  }
  uploadLogo(f: File): void { this.svc.uploadLogo(f).subscribe(() => { this.toast.success('Logo updated'); this.svc.logoUrl().subscribe(u => this.logo.set(u)); }); }
  /** "Same tier" checkbox and its percentage; the server keeps one value, null when off. */
  sameTierOn = false;
  sameTierPercent: number | null = 50;
  private showPolicy(p: Policy): void {
    this.sameTierOn = p.sameTierMinHikePercent != null;
    this.sameTierPercent = p.sameTierMinHikePercent ?? 50;
    this.policy.set({ ...p });
  }

  savePolicy(): void {
    const pol = this.policy()!;
    if (this.sameTierOn && !(Number(this.sameTierPercent) >= 1 && Number(this.sameTierPercent) <= 500)) { this.toast.warning('Enter a same-tier hike between 1 and 500%'); return; }
    this.svc.savePolicy({ ...pol, maxApplications: pol.maxApplications || null, sameTierMinHikePercent: this.sameTierOn ? Number(this.sameTierPercent) : null })
      .subscribe(p => { this.showPolicy(p); this.toast.success('Placement policy saved'); });
  }
  addBranch(): void { this.svc.addBranch({ code: this.nb.code.trim(), name: this.nb.name.trim() }).subscribe(() => { this.nb = { code: '', name: '' }; this.loadBB(); }); }
  async deleteBranch(b: Branch): Promise<void> {
    const r = await this.confirm.ask({ title: `Delete branch ${b.code}?`, message: 'Only empty branches can be deleted.', tone: 'danger' });
    if (r.ok) this.svc.deleteBranch(b.id).subscribe(() => this.loadBB());
  }
  addBatch(): void {
    this.svc.saveBatch({ gradYear: Number(this.nbt.gradYear), label: this.nbt.label || `Batch ${this.nbt.gradYear}`, active: true })
      .subscribe(() => { this.nbt = { gradYear: null, label: '' }; this.loadBB(); });
  }
  toggleBatch(b: Batch): void { this.svc.saveBatch({ gradYear: b.gradYear, label: b.label, active: !b.active }, b.id).subscribe(() => this.loadBB()); }
  deleteBatch(b: Batch): void { this.svc.deleteBatch(b.id).subscribe(() => this.loadBB()); }
  addTier(): void { const max = Math.max(0, ...this.tiers().map(t => t.tierRank)); this.tiers.update(t => [...t, { id: null, name: '', tierRank: max + 1, minCtcLpa: 0 }]); }
  saveTiers(): void {
    this.svc.saveTiers(this.tiers().map(t => ({ ...t, tierRank: Number(t.tierRank), minCtcLpa: Number(t.minCtcLpa) })))
      .subscribe(t => { this.tiers.set(t.map(x => ({ ...x }))); this.toast.success('Tiers saved'); this.college.loadReference(); });
  }
  openTemplates = signal<ReadonlySet<string>>(new Set());
  setOpen(key: string, open: boolean): void {
    this.openTemplates.update(keys => { const next = new Set(keys); if (open) next.add(key); else next.delete(key); return next; });
  }
  saveTemplate(t: EmailTemplate): void { this.svc.saveTemplate(t).subscribe(() => { t.customized = true; this.toast.success('Template saved'); }); }
  resetTemplate(t: EmailTemplate): void { this.svc.resetTemplate(t.key).subscribe(() => this.svc.templates().subscribe(x => this.templates.set(x.map(y => ({ ...y }))))); }
}
