import { ChangeDetectionStrategy, Component, DestroyRef, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ToastService } from '../../../core/services/toast.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog';
import { Skeleton } from '../../../shared/ui/states';
import { AtsReportView } from './ats-report';
import { LaidResume, ResumePreview } from './resume-preview';
import { ResumeService } from './resume.service';
import { TEMPLATES } from './engine/templates';
import {
  ACCENTS, AtsReport, DateFormat, FONT_OPTIONS, ResumeData, ResumeItem, ResumeSection, ResumeTheme, SECTION_LABELS, SectionType, TemplateKey,
  TEMPLATE_ACCENT, THEME_LIMITS, emptyItem, emptySection, normalizeData, normalizeTheme,
} from './resume.models';

interface Field { key: 'title' | 'subtitle' | 'location' | 'meta' | 'url' | 'text'; label: string; ph?: string; area?: boolean; }
interface TypeCfg { itemLabel: string; fields: Field[]; dates: 'range' | 'single' | 'none'; current: boolean; bullets: boolean; bulletHint?: string; }

const TYPE_CFG: Record<SectionType, TypeCfg> = {
  summary: { itemLabel: 'Summary', fields: [{ key: 'text', label: 'Summary', area: true, ph: '2 to 3 lines: who you are, your main skills, what you are looking for.' }], dates: 'none', current: false, bullets: false },
  education: { itemLabel: 'Education', fields: [{ key: 'title', label: 'College / school', ph: 'ABC Institute of Technology' }, { key: 'subtitle', label: 'Degree and branch', ph: 'B.Tech in Computer Science' },
    { key: 'location', label: 'City', ph: 'Pune' }, { key: 'meta', label: 'CGPA / percentage', ph: 'CGPA: 8.4' }], dates: 'range', current: false, bullets: true, bulletHint: 'Optional: coursework, rank, activities' },
  experience: { itemLabel: 'Experience', fields: [{ key: 'title', label: 'Role', ph: 'Software Engineering Intern' }, { key: 'subtitle', label: 'Company', ph: 'XYZ Labs' }, { key: 'location', label: 'City', ph: 'Remote' }],
    dates: 'range', current: true, bullets: true, bulletHint: 'Built ... which improved ... by 30%' },
  projects: { itemLabel: 'Project', fields: [{ key: 'title', label: 'Project name', ph: 'Placement Portal' }, { key: 'subtitle', label: 'Tech stack', ph: 'Angular, Spring Boot, MySQL' }, { key: 'url', label: 'Link (GitHub / live)', ph: 'github.com/you/project' }],
    dates: 'range', current: true, bullets: true, bulletHint: 'Designed ... used by 500 students' },
  skills: { itemLabel: 'Skill group', fields: [{ key: 'title', label: 'Group', ph: 'Languages' }, { key: 'text', label: 'Skills (comma separated)', ph: 'Java, Python, SQL' }], dates: 'none', current: false, bullets: false },
  certifications: { itemLabel: 'Certificate', fields: [{ key: 'title', label: 'Certificate', ph: 'AWS Cloud Practitioner' }, { key: 'subtitle', label: 'Issued by', ph: 'Amazon Web Services' }, { key: 'url', label: 'Link', ph: '' }],
    dates: 'single', current: false, bullets: false },
  achievements: { itemLabel: 'Achievement', fields: [{ key: 'title', label: 'Achievement', ph: 'Winner, Smart India Hackathon 2025' }, { key: 'subtitle', label: 'Details (optional)', ph: '' }], dates: 'single', current: false, bullets: false },
  languages: { itemLabel: 'Language', fields: [{ key: 'title', label: 'Language', ph: 'English' }, { key: 'subtitle', label: 'Level', ph: 'Fluent' }], dates: 'none', current: false, bullets: false },
  custom: { itemLabel: 'Entry', fields: [{ key: 'title', label: 'Title' }, { key: 'subtitle', label: 'Subtitle' }, { key: 'location', label: 'Place' }, { key: 'text', label: 'Description', area: true }],
    dates: 'range', current: true, bullets: true },
};

type SaveState = 'saved' | 'dirty' | 'saving' | 'error';

/** The resume editor: forms on the left, the live A4 preview on the right, autosave, PDF, ATS check and AI help. */
@Component({
  selector: 'pm-resume-editor',
  imports: [FormsModule, RouterLink, ResumePreview, AtsReportView, Skeleton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  // resume-fonts.scss only declares @font-face rules (global by nature); it is loaded with this page, not with the whole app.
  styleUrls: ['../student-pages.scss', './resume-fonts.scss'],
  styles: `
    .re-top { display: flex; gap: .75rem; align-items: center; flex-wrap: wrap; margin-bottom: 1rem; padding: .75rem 1rem; }
    .re-title { max-width: 320px; font-weight: 700; }
    .re-body { display: grid; grid-template-columns: minmax(380px, 470px) minmax(0, 1fr); gap: 1rem; align-items: start; }
    .re-left { overflow-y: auto; padding-right: .25rem; }
    .re-right { overflow-y: auto; border-radius: 12px; }
    /* Desktop: the page itself does not scroll. The bar on top stays, the form and the preview each scroll inside their own box. */
    @media (min-width: 992px) {
      :host { display: flex !important; flex-direction: column; flex: 1 1 auto; min-height: 0; } /* student-pages.scss makes :host a block */
      .re-top { flex: none; }
      .re-body { flex: 1 1 0; min-height: 0; grid-template-rows: minmax(0, 1fr); align-items: stretch; }
      .re-left, .re-right { min-height: 0; height: 100%; }
    }
    .re-num { display: flex; justify-content: space-between; align-items: center; gap: .5rem; }
    .re-num input { width: 5.5rem; }
    .re-tabs { display: flex; gap: .25rem; margin-bottom: .75rem; position: sticky; top: 0; z-index: 2; background: var(--pm-page-bg, #f8fafc); padding-bottom: .35rem; }
    .re-tabs button { flex: 1; border: 1px solid var(--pm-card-border); background: var(--pm-card-bg); border-radius: 999px; padding: .4rem .5rem; font-size: .85rem; font-weight: 600; color: var(--pm-heading); }
    .re-tabs button.on { background: var(--pm-primary); color: var(--pm-primary-text); border-color: var(--pm-primary); }
    .re-sec { border: 1px solid var(--pm-card-border); border-radius: 12px; background: var(--pm-card-bg); margin-bottom: .6rem; }
    .re-sec.off { opacity: .6; }
    .re-sec-h { display: flex; align-items: center; gap: .35rem; padding: .5rem .65rem; }
    .re-sec-h input { border: 0; background: transparent; font-weight: 700; flex: 1; min-width: 0; color: var(--pm-heading); padding: .15rem .25rem; }
    .re-sec-h input:focus { outline: 2px solid var(--pm-link); border-radius: 6px; }
    .re-ib { border: 0; background: transparent; color: var(--pm-muted); padding: .2rem .4rem; border-radius: 6px; line-height: 1; }
    .re-ib:hover:not(:disabled) { background: var(--pm-divider); color: var(--pm-heading); } .re-ib:disabled { opacity: .3; }
    .re-sec-b { padding: 0 .75rem .75rem; }
    .re-item { border: 1px solid var(--pm-card-border); border-radius: 10px; margin-top: .5rem; }
    .re-item-h { display: flex; align-items: center; gap: .35rem; padding: .35rem .5rem; cursor: pointer; font-size: .88rem; font-weight: 600; }
    .re-item-b { padding: .25rem .75rem .75rem; }
    .re-bul { display: flex; gap: .35rem; align-items: flex-start; margin-bottom: .35rem; }
    .re-bul textarea { flex: 1; resize: vertical; min-height: 2.4rem; }
    .re-ai { background: color-mix(in srgb, var(--pm-link) 8%, transparent); border: 1px solid color-mix(in srgb, var(--pm-link) 30%, transparent); border-radius: 8px; padding: .4rem .6rem; margin: 0 0 .5rem 0; font-size: .82rem; }
    .re-ai button { display: block; width: 100%; text-align: left; border: 0; background: transparent; padding: .3rem .25rem; border-radius: 6px; }
    .re-ai button:hover { background: var(--pm-divider); }
    .re-sw { width: 26px; height: 26px; border-radius: 50%; border: 2px solid #fff; box-shadow: 0 0 0 1px var(--pm-card-border); padding: 0; }
    .re-sw.on { box-shadow: 0 0 0 2px var(--pm-link); }
    .re-tpl { display: grid; grid-template-columns: repeat(auto-fill, minmax(118px, 1fr)); gap: .6rem; }
    .re-tpl button { border: 2px solid var(--pm-card-border); background: var(--pm-card-bg); border-radius: 12px; padding: .5rem; text-align: left; }
    .re-tpl button.on { border-color: var(--pm-link); }
    .re-tpl svg { width: 100%; height: auto; display: block; background: #fff; border: 1px solid #e5e7eb; border-radius: 4px; margin-bottom: .35rem; }
    .re-mobile { display: none; }
    @media (max-width: 991.98px) {
      .re-body { grid-template-columns: minmax(0, 1fr); }
      .re-mobile { display: flex; gap: .25rem; margin-bottom: .75rem; }
      .re-mobile button { flex: 1; }
      .re-hide { display: none; }
    }
  `,
  template: `
    @if (loading()) { <pm-skeleton [rows]="6" /> } @else if (loadFailed()) {
      <div class="st-card text-center"><p class="mb-2">This resume could not be opened.</p><a routerLink="/student/resume" class="btn btn-primary btn-sm">Back to my resumes</a></div>
    } @else {
      <div class="st-card re-top">
        <a routerLink="/student/resume" class="btn btn-sm btn-outline-secondary" aria-label="Back to my resumes"><i class="bi bi-arrow-left"></i></a>
        <input class="form-control form-control-sm re-title" maxlength="120" aria-label="Resume name" [(ngModel)]="title" (ngModelChange)="touch()" />
        <span class="small st-muted" aria-live="polite">
          @switch (saveState()) {
            @case ('saving') { <i class="bi bi-arrow-repeat"></i> Saving... }
            @case ('dirty') { Unsaved changes }
            @case ('error') { <span class="text-danger"><i class="bi bi-exclamation-triangle"></i> Not saved. <a href="javascript:void(0)" (click)="saveNow()">Try again</a></span> }
            @default { <i class="bi bi-check2-circle text-success"></i> Saved }
          }
        </span>
        <span class="ms-auto d-flex gap-2 flex-wrap">
          @if (score() !== null) { <button class="btn btn-sm btn-outline-secondary" (click)="tab.set('ats')" title="ATS score"><i class="bi bi-speedometer2"></i> ATS {{ score() }}</button> }
          <button class="btn btn-sm btn-outline-secondary" [disabled]="busy()" (click)="toLocker()" title="Saves a PDF in your document locker, so the placement cell sees this resume"><i class="bi bi-folder-plus"></i> Save to locker</button>
          <button class="btn btn-sm btn-primary" [disabled]="busy() || !laid()" (click)="download()"><i class="bi bi-download"></i> Download PDF</button>
        </span>
      </div>

      <div class="re-mobile">
        <button class="btn btn-sm" [class.btn-primary]="view() === 'edit'" [class.btn-outline-secondary]="view() !== 'edit'" (click)="view.set('edit')">Edit</button>
        <button class="btn btn-sm" [class.btn-primary]="view() === 'preview'" [class.btn-outline-secondary]="view() !== 'preview'" (click)="view.set('preview')">Preview</button>
      </div>

      <div class="re-body">
        <section class="re-left" [class.re-hide]="view() === 'preview'" aria-label="Edit resume">
          <div class="re-tabs" role="tablist">
            <button role="tab" [class.on]="tab() === 'content'" [attr.aria-selected]="tab() === 'content'" (click)="tab.set('content')">Content</button>
            <button role="tab" [class.on]="tab() === 'design'" [attr.aria-selected]="tab() === 'design'" (click)="tab.set('design')">Design</button>
            <button role="tab" [class.on]="tab() === 'ats'" [attr.aria-selected]="tab() === 'ats'" (click)="tab.set('ats')">ATS check</button>
          </div>

          @switch (tab()) {
            @case ('content') {
              <div class="re-sec">
                <div class="re-sec-h"><strong class="flex-grow-1 ps-1">Personal details</strong></div>
                <div class="re-sec-b row g-2">
                  <div class="col-12"><label class="form-label small mb-0" for="b-name">Full name</label><input id="b-name" class="form-control form-control-sm" maxlength="80" [(ngModel)]="data.basics.name" (ngModelChange)="touch()" /></div>
                  <div class="col-12"><label class="form-label small mb-0" for="b-head">Headline</label><input id="b-head" class="form-control form-control-sm" maxlength="100" placeholder="Final-year CSE student | Java and Angular developer" [(ngModel)]="data.basics.headline" (ngModelChange)="touch()" /></div>
                  <div class="col-sm-6"><label class="form-label small mb-0" for="b-mail">E-mail</label><input id="b-mail" type="email" class="form-control form-control-sm" maxlength="100" [(ngModel)]="data.basics.email" (ngModelChange)="touch()" /></div>
                  <div class="col-sm-6"><label class="form-label small mb-0" for="b-ph">Phone</label><input id="b-ph" class="form-control form-control-sm" maxlength="25" [(ngModel)]="data.basics.phone" (ngModelChange)="touch()" /></div>
                  <div class="col-sm-6"><label class="form-label small mb-0" for="b-loc">City</label><input id="b-loc" class="form-control form-control-sm" maxlength="60" [(ngModel)]="data.basics.location" (ngModelChange)="touch()" /></div>
                  <div class="col-sm-6"><label class="form-label small mb-0" for="b-web">Website / portfolio</label><input id="b-web" class="form-control form-control-sm" maxlength="150" [(ngModel)]="data.basics.website" (ngModelChange)="touch()" /></div>
                  <div class="col-sm-6"><label class="form-label small mb-0" for="b-li">LinkedIn</label><input id="b-li" class="form-control form-control-sm" maxlength="150" placeholder="linkedin.com/in/you" [(ngModel)]="data.basics.linkedin" (ngModelChange)="touch()" /></div>
                  <div class="col-sm-6"><label class="form-label small mb-0" for="b-gh">GitHub</label><input id="b-gh" class="form-control form-control-sm" maxlength="150" placeholder="github.com/you" [(ngModel)]="data.basics.github" (ngModelChange)="touch()" /></div>
                </div>
              </div>

              @for (sec of data.sections; track sec.id; let si = $index; let first = $first; let last = $last) {
                <div class="re-sec" [class.off]="!sec.visible">
                  <div class="re-sec-h">
                    <button class="re-ib" (click)="toggleSection(sec.id)" [attr.aria-label]="(isOpen(sec.id) ? 'Collapse ' : 'Expand ') + sec.title" [attr.aria-expanded]="isOpen(sec.id)"><i class="bi" [class.bi-chevron-down]="isOpen(sec.id)" [class.bi-chevron-right]="!isOpen(sec.id)"></i></button>
                    <input [(ngModel)]="sec.title" (ngModelChange)="touch()" maxlength="40" [attr.aria-label]="'Heading of the ' + sec.type + ' section'" />
                    <button class="re-ib" [disabled]="first" (click)="moveSection(si, -1)" aria-label="Move section up"><i class="bi bi-arrow-up"></i></button>
                    <button class="re-ib" [disabled]="last" (click)="moveSection(si, 1)" aria-label="Move section down"><i class="bi bi-arrow-down"></i></button>
                    <button class="re-ib" (click)="sec.visible = !sec.visible; touch()" [attr.aria-label]="sec.visible ? 'Hide section' : 'Show section'" [title]="sec.visible ? 'Shown on the resume' : 'Hidden from the resume'"><i class="bi" [class.bi-eye]="sec.visible" [class.bi-eye-slash]="!sec.visible"></i></button>
                    <button class="re-ib" (click)="removeSection(si)" aria-label="Delete section"><i class="bi bi-trash"></i></button>
                  </div>
                  @if (isOpen(sec.id)) {
                    <div class="re-sec-b">
                      @let cfg = cfgOf(sec.type);
                      @if (sec.type === 'summary') {
                        <div class="d-flex justify-content-end mb-1">
                          <button class="btn btn-sm btn-outline-primary" [disabled]="busy()" (click)="aiSummary(sec)"><i class="bi bi-stars"></i> Write with AI</button>
                        </div>
                      }
                      @for (it of sec.items; track it.id; let ii = $index; let ifirst = $first; let ilast = $last) {
                        <div class="re-item">
                          @if (sec.type !== 'summary') {
                            <div class="re-item-h" (click)="toggleItem(it.id)" role="button" tabindex="0" (keydown.enter)="toggleItem(it.id)" [attr.aria-expanded]="itemOpen(it.id)">
                              <i class="bi" [class.bi-chevron-down]="itemOpen(it.id)" [class.bi-chevron-right]="!itemOpen(it.id)"></i>
                              <span class="flex-grow-1 text-truncate">{{ it.title || it.subtitle || ('New ' + cfg.itemLabel.toLowerCase()) }}</span>
                              <button class="re-ib" [disabled]="ifirst" (click)="$event.stopPropagation(); moveItem(sec, ii, -1)" aria-label="Move up"><i class="bi bi-arrow-up"></i></button>
                              <button class="re-ib" [disabled]="ilast" (click)="$event.stopPropagation(); moveItem(sec, ii, 1)" aria-label="Move down"><i class="bi bi-arrow-down"></i></button>
                              <button class="re-ib" (click)="$event.stopPropagation(); removeItem(sec, ii)" aria-label="Delete entry"><i class="bi bi-x-lg"></i></button>
                            </div>
                          }
                          @if (sec.type === 'summary' || itemOpen(it.id)) {
                            <div class="re-item-b">
                              <div class="row g-2">
                                @for (f of cfg.fields; track f.key) {
                                  <div [class]="f.area || f.key === 'title' || f.key === 'text' ? 'col-12' : 'col-sm-6'">
                                    <label class="form-label small mb-0" [for]="it.id + f.key">{{ f.label }}</label>
                                    @if (f.area) {
                                      <textarea class="form-control form-control-sm" rows="3" maxlength="900" [id]="it.id + f.key" [placeholder]="f.ph ?? ''" [(ngModel)]="it[f.key]" (ngModelChange)="touch()"></textarea>
                                    } @else {
                                      <input class="form-control form-control-sm" maxlength="200" [id]="it.id + f.key" [placeholder]="f.ph ?? ''" [(ngModel)]="it[f.key]" (ngModelChange)="touch()" />
                                    }
                                  </div>
                                }
                                @if (cfg.dates === 'range') {
                                  <div class="col-sm-6"><label class="form-label small mb-0" [for]="it.id + 's'">From</label><input class="form-control form-control-sm" maxlength="20" placeholder="Jun 2024" [id]="it.id + 's'" [(ngModel)]="it.start" (ngModelChange)="touch()" /></div>
                                  <div class="col-sm-6"><label class="form-label small mb-0" [for]="it.id + 'e'">To</label>
                                    <input class="form-control form-control-sm" maxlength="20" placeholder="Aug 2024 or 2026" [id]="it.id + 'e'" [disabled]="it.current" [(ngModel)]="it.end" (ngModelChange)="touch()" /></div>
                                  @if (cfg.current) {
                                    <div class="col-12"><div class="form-check"><input class="form-check-input" type="checkbox" [id]="it.id + 'c'" [(ngModel)]="it.current" (ngModelChange)="touch()" /><label class="form-check-label small" [for]="it.id + 'c'">I still work here / this is ongoing</label></div></div>
                                  }
                                } @else if (cfg.dates === 'single') {
                                  <div class="col-sm-6"><label class="form-label small mb-0" [for]="it.id + 'e'">Date</label><input class="form-control form-control-sm" maxlength="20" placeholder="Mar 2025" [id]="it.id + 'e'" [(ngModel)]="it.end" (ngModelChange)="touch()" /></div>
                                }
                              </div>
                              @if (cfg.bullets) {
                                <div class="small fw-semibold mt-3 mb-1">Bullet points <span class="st-muted fw-normal">· start with a verb, add a number</span></div>
                                @for (b of it.bullets; track $index; let bi = $index) {
                                  <div class="re-bul">
                                    <textarea class="form-control form-control-sm" rows="2" maxlength="400" [attr.aria-label]="'Bullet ' + (bi + 1)" [placeholder]="cfg.bulletHint ?? ''" [ngModel]="b" (ngModelChange)="it.bullets[bi] = $event; touch()"></textarea>
                                    <button class="re-ib" [disabled]="busy() || b.trim().length < 6" (click)="aiBullet(it, bi)" aria-label="Improve this bullet with AI" title="Improve with AI"><i class="bi bi-stars"></i></button>
                                    <button class="re-ib" (click)="it.bullets.splice(bi, 1); touch()" aria-label="Delete bullet"><i class="bi bi-x-lg"></i></button>
                                  </div>
                                  @if (ai()?.key === it.id + ':' + bi) {
                                    <div class="re-ai">
                                      @if (ai()!.options.length === 0) { <span><i class="bi bi-hourglass-split"></i> Writing better versions...</span> } @else {
                                        <div class="st-muted mb-1">Pick one to replace your bullet:</div>
                                        @for (o of ai()!.options; track o) { <button (click)="applyBullet(it, bi, o)">{{ o }}</button> }
                                      }
                                      <button class="text-muted small" (click)="ai.set(null)">Close</button>
                                    </div>
                                  }
                                }
                                <button class="btn btn-sm btn-outline-secondary" (click)="it.bullets.push(''); touch()"><i class="bi bi-plus"></i> Add bullet</button>
                              }
                            </div>
                          }
                        </div>
                      }
                      @if (sec.type !== 'summary' || sec.items.length === 0) {
                        <button class="btn btn-sm btn-outline-primary mt-2" (click)="addItem(sec)"><i class="bi bi-plus-lg"></i> Add {{ cfg.itemLabel.toLowerCase() }}</button>
                      }
                    </div>
                  }
                </div>
              }

              <div class="st-card mt-3">
                <label class="form-label small fw-semibold" for="add-sec">Add a section</label>
                <div class="d-flex gap-2">
                  <select id="add-sec" class="form-select form-select-sm" #pick>
                    @for (t of sectionTypes; track t) { <option [value]="t">{{ labels[t] }}</option> }
                  </select>
                  <button class="btn btn-sm btn-outline-primary" (click)="addSection(pick.value)"><i class="bi bi-plus-lg"></i> Add</button>
                </div>
              </div>
            }

            @case ('design') {
              <div class="st-card mb-3">
                <h2 class="h6 st-h">Template</h2>
                <div class="re-tpl">
                  @for (t of templates; track t.key) {
                    <button [class.on]="templateKey() === t.key" (click)="setTemplate(t.key)" [attr.aria-pressed]="templateKey() === t.key">
                      <svg viewBox="0 0 60 80" aria-hidden="true">
                        @switch (t.key) {
                          @case ('classic') { <rect x="16" y="6" width="28" height="4" fill="#334155"/><rect x="12" y="13" width="36" height="1.6" fill="#94a3b8"/>
                            <rect x="6" y="22" width="48" height="1.2" fill="#334155"/><rect x="6" y="26" width="40" height="1.6" fill="#cbd5e1"/><rect x="6" y="30" width="44" height="1.6" fill="#cbd5e1"/>
                            <rect x="6" y="40" width="48" height="1.2" fill="#334155"/><rect x="6" y="44" width="42" height="1.6" fill="#cbd5e1"/><rect x="6" y="48" width="36" height="1.6" fill="#cbd5e1"/><rect x="6" y="52" width="44" height="1.6" fill="#cbd5e1"/> }
                          @case ('modern') { <rect x="0" y="0" width="19" height="80" fill="#ccfbf1"/><rect x="24" y="7" width="26" height="4.5" fill="#0f766e"/><rect x="24" y="14" width="30" height="1.6" fill="#94a3b8"/>
                            <rect x="3" y="12" width="13" height="1.2" fill="#0f766e"/><rect x="3" y="16" width="11" height="1.6" fill="#94a3b8"/><rect x="3" y="20" width="12" height="1.6" fill="#94a3b8"/>
                            <rect x="24" y="26" width="30" height="1.2" fill="#0f766e"/><rect x="24" y="30" width="30" height="1.6" fill="#cbd5e1"/><rect x="24" y="34" width="26" height="1.6" fill="#cbd5e1"/>
                            <rect x="24" y="44" width="30" height="1.2" fill="#0f766e"/><rect x="24" y="48" width="28" height="1.6" fill="#cbd5e1"/> }
                          @case ('minimal') { <rect x="6" y="7" width="26" height="4.5" fill="#111827"/><rect x="6" y="14" width="20" height="1.6" fill="#64748b"/>
                            <rect x="6" y="24" width="12" height="1.2" fill="#64748b"/><rect x="6" y="29" width="46" height="1.6" fill="#cbd5e1"/><rect x="6" y="33" width="40" height="1.6" fill="#cbd5e1"/>
                            <rect x="6" y="44" width="12" height="1.2" fill="#64748b"/><rect x="6" y="49" width="44" height="1.6" fill="#cbd5e1"/><rect x="6" y="53" width="36" height="1.6" fill="#cbd5e1"/> }
                          @case ('professional') { <rect x="0" y="0" width="60" height="18" fill="#1e3a8a"/><rect x="6" y="5" width="26" height="4" fill="#fff"/><rect x="6" y="12" width="36" height="1.4" fill="#bfdbfe"/>
                            <rect x="6" y="24" width="30" height="1.2" fill="#1e3a8a"/><rect x="6" y="28" width="30" height="1.6" fill="#cbd5e1"/><rect x="6" y="32" width="26" height="1.6" fill="#cbd5e1"/><rect x="6" y="42" width="30" height="1.2" fill="#1e3a8a"/><rect x="6" y="46" width="28" height="1.6" fill="#cbd5e1"/>
                            <rect x="41" y="22" width=".6" height="50" fill="#cbd5e1"/><rect x="44" y="24" width="12" height="1.2" fill="#1e3a8a"/><rect x="44" y="28" width="11" height="1.6" fill="#cbd5e1"/><rect x="44" y="32" width="10" height="1.6" fill="#cbd5e1"/> }
                          @case ('compact') { <rect x="5" y="6" width="22" height="4" fill="#334155"/><rect x="38" y="6" width="17" height="1.4" fill="#94a3b8"/><rect x="38" y="9" width="17" height="1.4" fill="#94a3b8"/><rect x="5" y="14" width="50" height=".8" fill="#334155"/>
                            <rect x="5" y="18" width="50" height="3" fill="#e2e8f0"/><rect x="5" y="23" width="48" height="1.4" fill="#cbd5e1"/><rect x="5" y="26" width="44" height="1.4" fill="#cbd5e1"/><rect x="5" y="29" width="46" height="1.4" fill="#cbd5e1"/>
                            <rect x="5" y="34" width="50" height="3" fill="#e2e8f0"/><rect x="5" y="39" width="48" height="1.4" fill="#cbd5e1"/><rect x="5" y="42" width="40" height="1.4" fill="#cbd5e1"/><rect x="5" y="45" width="46" height="1.4" fill="#cbd5e1"/> }
                        }
                      </svg>
                      <div class="fw-bold small">{{ t.name }}</div>
                      <div class="st-muted" style="font-size:.7rem">{{ t.ats === 'best' ? 'Best for ATS' : 'ATS safe' }}</div>
                    </button>
                  }
                </div>
                <p class="small st-muted mt-2 mb-0">{{ currentBlurb() }}</p>
              </div>

              <div class="st-card">
                <h2 class="h6 st-h">Colour and type</h2>
                <div class="d-flex gap-2 flex-wrap align-items-center mb-3" role="group" aria-label="Accent colour">
                  @for (c of accents; track c) { <button class="re-sw" [style.background]="c" [class.on]="theme().accent === c" (click)="setTheme({ accent: c })" [attr.aria-label]="'Colour ' + c"></button> }
                  <input type="color" class="form-control form-control-color form-control-sm" [value]="theme().accent" (input)="setTheme({ accent: $any($event.target).value })" aria-label="Custom colour" />
                </div>
                <div class="row g-3">
                  <div class="col-sm-6"><label class="form-label small mb-0" for="d-font">Font</label>
                    <select id="d-font" class="form-select form-select-sm" [ngModel]="theme().font" (ngModelChange)="setTheme({ font: $event })">@for (f of fonts; track f.key) { <option [value]="f.key">{{ f.label }}</option> }</select></div>
                  <div class="col-sm-6"><label class="form-label small mb-0" for="d-date">Date format</label>
                    <select id="d-date" class="form-select form-select-sm" [ngModel]="theme().dateFormat" (ngModelChange)="setTheme({ dateFormat: $event })">@for (f of dateFormats; track f) { <option [value]="f">{{ f }}</option> }</select></div>
                  <div class="col-12"><div class="re-num"><label class="form-label small mb-0" for="d-size">Font size (pt)</label>
                    <input type="number" class="form-control form-control-sm" [min]="LIMITS.fontSize[0]" [max]="LIMITS.fontSize[1]" step="0.1" [value]="theme().fontSize" (change)="setNum('fontSize', $any($event.target))" aria-label="Font size in points" /></div>
                    <input id="d-size" type="range" class="form-range" [min]="LIMITS.fontSize[0]" [max]="LIMITS.fontSize[1]" step="0.5" [ngModel]="theme().fontSize" (ngModelChange)="setTheme({ fontSize: +$event })" /></div>
                  <div class="col-12"><div class="re-num"><label class="form-label small mb-0" for="d-lh">Line spacing</label>
                    <input type="number" class="form-control form-control-sm" [min]="LIMITS.lineHeight[0]" [max]="LIMITS.lineHeight[1]" step="0.05" [value]="theme().lineHeight" (change)="setNum('lineHeight', $any($event.target))" aria-label="Line spacing" /></div>
                    <input id="d-lh" type="range" class="form-range" [min]="LIMITS.lineHeight[0]" [max]="LIMITS.lineHeight[1]" step="0.05" [ngModel]="theme().lineHeight" (ngModelChange)="setTheme({ lineHeight: +$event })" /></div>
                  <div class="col-12"><div class="re-num"><label class="form-label small mb-0" for="d-mg">Page margin (mm)</label>
                    <input type="number" class="form-control form-control-sm" [min]="LIMITS.margin[0]" [max]="LIMITS.margin[1]" step="1" [value]="theme().margin" (change)="setNum('margin', $any($event.target))" aria-label="Page margin in millimetres" /></div>
                    <input id="d-mg" type="range" class="form-range" [min]="LIMITS.margin[0]" [max]="LIMITS.margin[1]" step="1" [ngModel]="theme().margin" (ngModelChange)="setTheme({ margin: +$event })" /></div>
                </div>
              </div>
            }

            @case ('ats') {
              <div class="st-card mb-3">
                <h2 class="h6 st-h">ATS check</h2>
                <p class="small st-muted">Recruiters use software (an ATS) that reads your resume before a person does. This checks that it can read yours, and how well it matches a job.</p>
                <label class="form-label small fw-semibold" for="jd">Job description (optional)</label>
                <textarea id="jd" class="form-control form-control-sm" rows="5" maxlength="8000" placeholder="Paste the job description here to see which keywords you are missing." [(ngModel)]="jd"></textarea>
                <button class="btn btn-primary btn-sm mt-2" [disabled]="busy() || !laid()" (click)="runAts()">
                  @if (atsBusy()) { <span class="spinner-border spinner-border-sm"></span> Checking... } @else { <i class="bi bi-speedometer2"></i> Check my resume }
                </button>
              </div>
              @if (report()) { <div class="st-card"><pm-ats-report [report]="report()" /></div> }
            }
          }
        </section>

        <section class="re-right" [class.re-hide]="view() === 'edit'" aria-label="Preview">
          <pm-resume-preview [data]="data" [theme]="theme()" [template]="templateKey()" [rev]="rev()" (laidOut)="laid.set($event)" />
        </section>
      </div>
    }`,
})
export class ResumeEditor implements OnInit, OnDestroy {
  private api = inject(ResumeService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);
  private destroyRef = inject(DestroyRef);

  readonly templates = TEMPLATES;
  readonly accents = ACCENTS;
  readonly fonts = FONT_OPTIONS;
  readonly dateFormats: DateFormat[] = ['MMM YYYY', 'MM/YYYY', 'YYYY'];
  readonly labels = SECTION_LABELS;
  readonly sectionTypes: SectionType[] = ['education', 'experience', 'projects', 'skills', 'certifications', 'achievements', 'languages', 'custom', 'summary'];

  id = '';
  title = '';
  jd = '';
  data: ResumeData = normalizeData(null);
  loading = signal(true);
  loadFailed = signal(false);
  templateKey = signal<TemplateKey>('classic');
  theme = signal<ResumeTheme>(normalizeTheme(null));
  rev = signal(0);
  tab = signal<'content' | 'design' | 'ats'>('content');
  view = signal<'edit' | 'preview'>('edit');
  saveState = signal<SaveState>('saved');
  laid = signal<LaidResume | null>(null);
  report = signal<AtsReport | null>(null);
  atsBusy = signal(false);
  busy = signal(false);
  ai = signal<{ key: string; options: string[] } | null>(null);
  private open = signal<Set<string>>(new Set());
  private openItems = signal<Set<string>>(new Set());
  private saveTimer: ReturnType<typeof setTimeout> | null = null;
  private inFlight = false;
  private again = false;

  score = computed(() => this.report()?.score ?? null);
  currentBlurb = computed(() => TEMPLATES.find(t => t.key === this.templateKey())?.blurb ?? '');

  cfgOf = (t: SectionType): TypeCfg => TYPE_CFG[t];

  ngOnInit(): void {
    this.id = this.route.snapshot.paramMap.get('id') ?? '';
    this.api.get(this.id).subscribe({
      next: r => {
        this.title = r.title;
        this.templateKey.set(r.templateKey);
        this.theme.set(normalizeTheme(r.theme));
        this.data = normalizeData(r.data);
        this.report.set(r.atsReport ?? null);
        this.open.set(new Set(this.data.sections.filter(s => s.items.length > 0).slice(0, 2).map(s => s.id)));
        this.loading.set(false);
      },
      error: () => { this.loading.set(false); this.loadFailed.set(true); },
    });
    const warn = (e: BeforeUnloadEvent): void => { if (this.saveState() !== 'saved') e.preventDefault(); };
    window.addEventListener('beforeunload', warn);
    this.destroyRef.onDestroy(() => window.removeEventListener('beforeunload', warn));
  }

  ngOnDestroy(): void {
    if (this.saveTimer) clearTimeout(this.saveTimer);
    if (this.saveState() === 'dirty' || this.saveState() === 'error') void this.saveNow();
  }

  // ------------------------------------------------------------------ editing
  touch(): void {
    this.rev.update(v => v + 1);
    this.saveState.set('dirty');
    if (this.saveTimer) clearTimeout(this.saveTimer);
    this.saveTimer = setTimeout(() => void this.saveNow(), 1500);
  }

  setTemplate(k: TemplateKey): void {
    const t = this.theme();
    if (t.accent.toLowerCase() === TEMPLATE_ACCENT[this.templateKey()]) this.theme.set({ ...t, accent: TEMPLATE_ACCENT[k] });
    this.templateKey.set(k);
    this.touch();
  }

  readonly LIMITS = THEME_LIMITS;

  /** A value typed into a number box: kept inside the allowed range, and the box shows the value that was really used. */
  setNum(key: 'fontSize' | 'lineHeight' | 'margin', input: HTMLInputElement): void {
    const raw = parseFloat(input.value);
    const [min, max] = THEME_LIMITS[key];
    if (!Number.isFinite(raw)) { input.value = String(this.theme()[key]); return; }
    const v = Math.round(Math.min(max, Math.max(min, raw)) * 100) / 100;
    input.value = String(v);
    this.setTheme({ [key]: v });
  }

  setTheme(p: Partial<ResumeTheme>): void {
    this.theme.update(t => ({ ...t, ...p }));
    this.touch();
  }

  isOpen(id: string): boolean { return this.open().has(id); }
  toggleSection(id: string): void { this.open.update(s => { const n = new Set(s); if (!n.delete(id)) n.add(id); return n; }); }
  itemOpen(id: string): boolean { return this.openItems().has(id); }
  toggleItem(id: string): void { this.openItems.update(s => { const n = new Set(s); if (!n.delete(id)) n.add(id); return n; }); }

  addSection(type: string): void {
    const sec = emptySection(type as SectionType);
    if (sec.type === 'summary' && this.data.sections.some(s => s.type === 'summary')) { this.toast.info('You already have a summary.'); return; }
    if (sec.type === 'summary') this.data.sections.unshift(sec); else this.data.sections.push(sec);
    this.addItem(sec);
    this.open.update(s => new Set(s).add(sec.id));
  }

  async removeSection(i: number): Promise<void> {
    const s = this.data.sections[i];
    if (s.items.length > 0) {
      const r = await this.confirm.ask({ title: 'Delete section?', message: `"${s.title}" and its ${s.items.length} ${s.items.length === 1 ? 'entry' : 'entries'} will be removed. To keep them, hide the section with the eye button instead.`, confirmText: 'Delete', tone: 'danger' });
      if (!r.ok) return;
    }
    this.data.sections.splice(i, 1);
    this.touch();
  }

  moveSection(i: number, d: number): void { this.swap(this.data.sections, i, d); }
  moveItem(sec: ResumeSection, i: number, d: number): void { this.swap(sec.items, i, d); }

  private swap<T>(list: T[], i: number, d: number): void {
    const j = i + d;
    if (j < 0 || j >= list.length) return;
    [list[i], list[j]] = [list[j], list[i]];
    this.touch();
  }

  addItem(sec: ResumeSection): void {
    const it = emptyItem();
    sec.items.push(it);
    if (sec.type === 'experience' || sec.type === 'projects') it.bullets.push('');
    this.openItems.update(s => new Set(s).add(it.id));
    this.open.update(s => new Set(s).add(sec.id));
    this.touch();
  }

  removeItem(sec: ResumeSection, i: number): void {
    sec.items.splice(i, 1);
    this.touch();
  }

  // ------------------------------------------------------------------ saving
  async saveNow(): Promise<void> {
    if (this.saveTimer) { clearTimeout(this.saveTimer); this.saveTimer = null; }
    if (this.inFlight) { this.again = true; return; }
    this.inFlight = true;
    this.saveState.set('saving');
    try {
      const rev = this.rev();
      await firstValueFrom(this.api.save(this.id, { title: this.title.trim() || 'My resume', templateKey: this.templateKey(), theme: this.theme(), data: this.data }));
      this.saveState.set(rev === this.rev() ? 'saved' : 'dirty');
    } catch {
      this.saveState.set('error');
    } finally {
      this.inFlight = false;
      if (this.again) { this.again = false; void this.saveNow(); }
    }
  }

  /** Makes sure the server has the latest text before it is used (PDF, ATS, AI summary). */
  private async flush(): Promise<boolean> {
    if (this.saveState() === 'saved') return true;
    await this.saveNow();
    while (this.inFlight) await new Promise(r => setTimeout(r, 50));
    return this.saveState() === 'saved' || this.saveState() === 'dirty';
  }

  // ------------------------------------------------------------------ PDF, locker
  async download(): Promise<void> {
    const html = this.laid()?.html;
    if (!html || !(await this.flush())) return;
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.downloadPdf(this.id, html, (this.title.trim() || 'resume').replace(/[^\w.-]+/g, '_') + '.pdf'));
      this.toast.success('PDF downloaded');
    } catch (e) {
      if (e instanceof HttpErrorResponse && e.status === 503) { this.toast.info('The PDF service is busy. Opening the print dialog: choose "Save as PDF".'); this.printFallback(html); }
      else this.toast.error('The PDF could not be made. Please try again.');
    } finally { this.busy.set(false); }
  }

  private printFallback(html: string): void {
    const w = window.open('', '_blank');
    if (!w) { this.toast.error('Allow pop-ups to print this resume.'); return; }
    w.document.open();
    w.document.write(html);
    w.document.close();
    w.addEventListener('load', () => w.print());
    setTimeout(() => { try { w.print(); } catch { /* the load handler already printed */ } }, 800);
  }

  async toLocker(): Promise<void> {
    const html = this.laid()?.html;
    if (!html || !(await this.flush())) return;
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.saveToLocker(this.id, html));
      this.toast.success('Saved to your document locker as your resume.');
    } catch (e) {
      this.toast.error(e instanceof HttpErrorResponse && e.status === 503 ? 'The PDF service is not available right now.' : 'It could not be saved to the locker.');
    } finally { this.busy.set(false); }
  }

  // ------------------------------------------------------------------ ATS
  async runAts(): Promise<void> {
    const html = this.laid()?.html;
    if (!html || !(await this.flush())) return;
    this.atsBusy.set(true);
    try {
      this.report.set(await firstValueFrom(this.api.ats(this.id, this.jd.trim(), html)));
    } catch { this.toast.error('The ATS check failed. Please try again.'); }
    finally { this.atsBusy.set(false); }
  }

  // ------------------------------------------------------------------ AI
  async aiBullet(it: ResumeItem, bi: number): Promise<void> {
    const key = it.id + ':' + bi;
    this.ai.set({ key, options: [] });
    try {
      const options = await firstValueFrom(this.api.improveBullet([it.title, it.subtitle].filter(Boolean).join(' - '), it.bullets[bi], this.jd.trim()));
      if (this.ai()?.key === key) this.ai.set({ key, options });
    } catch (e) {
      this.ai.set(null);
      this.toast.error(e instanceof HttpErrorResponse && e.status === 429 ? 'Too many AI requests. Wait a minute.' : 'The AI could not improve this bullet.');
    }
  }

  applyBullet(it: ResumeItem, bi: number, text: string): void {
    it.bullets[bi] = text;
    this.ai.set(null);
    this.touch();
  }

  async aiSummary(sec: ResumeSection): Promise<void> {
    const item = sec.items[0] ?? (sec.items.push(emptyItem()), sec.items[0]);
    if (item.text.trim()) {
      const r = await this.confirm.ask({ title: 'Replace your summary?', message: 'The AI will write a new summary from the rest of your resume.', confirmText: 'Replace', tone: 'primary' });
      if (!r.ok) return;
    }
    if (!(await this.flush())) return;
    this.busy.set(true);
    try {
      item.text = await firstValueFrom(this.api.writeSummary(this.id));
      this.touch();
    } catch (e) {
      this.toast.error(e instanceof HttpErrorResponse && e.error?.message ? e.error.message : 'The AI could not write the summary.');
    } finally { this.busy.set(false); }
  }
}
