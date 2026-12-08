import { SupportDialog } from '../../support/support-dialog';
import { Modal } from '../../../shared/ui/modal';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet, ActivatedRoute } from '@angular/router';
import { filter } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../../core/services/auth.service';
import { ThemeService } from '../../../core/services/theme.service';
import { AppError } from '../../../core/api';
import { ExamService } from '../exam.service';
import { ExamMe } from '../exam.models';

/**
 * The examination portal's typeface (Public Sans), loaded when the portal opens instead of in the global stylesheet: the production build inlines
 * global Google Fonts into the first download of every portal, and only this one uses it. Inter stays the fallback until it arrives.
 */
const PORTAL_FONT = 'https://fonts.googleapis.com/css2?family=Public+Sans:wght@400;500;600;700&display=swap';
function loadPortalFont(): void {
  if (typeof document === 'undefined' || document.querySelector(`link[href="${PORTAL_FONT}"]`)) return;
  const link = document.createElement('link');
  link.rel = 'stylesheet';
  link.href = PORTAL_FONT;
  document.head.appendChild(link);
}

interface NavItem { label: string; icon: string; route: string; show?: (m: ExamMe) => boolean; help: string; who: string; }

/** The menu, in the order the work is done. help / who: what the page does and who can change things there (the Guide shows both). */
const NAV: { section: string; items: NavItem[] }[] = [
  { section: 'Overview', items: [
    { label: 'Home', icon: 'bi-house-door', route: '/exam/home', help: 'What is left to set up, with a button for each step, and what each role can do.', who: 'Everyone' },
    { label: 'Messages', icon: 'bi-chat-left-text', route: '/exam/messages', help: 'Write to the examination team, read what they write, ask for help, and see automatic alerts. The head and coordinators can write to anyone; everybody else can write to the head and coordinators.', who: 'Everyone' },
    { label: 'My duty', icon: 'bi-person-workspace', route: '/exam/duty', show: m => (m.dutyCount ?? 0) > 0, help: 'The lab and the shift you are on duty in, the roll of the lab to call, and the buttons to ask the head for help.', who: 'The person on duty' },
  ] },
  { section: 'Exams', items: [
    { label: 'Invigilators', icon: 'bi-person-lines-fill', route: '/exam/duties', show: m => m.permissions.runExams || m.role === 'DEAN',
      help: 'Who is on duty in which lab, shift by shift: one to four people a lab, and "same for another shift" to repeat a shift. They are told and find the roll under My duty.', who: 'Head and coordinator' },
    { label: 'Live proctoring', icon: 'bi-broadcast', route: '/exam/live', show: m => m.role !== 'TEACHER',
      help: 'Every paper on now and every student writing it, refreshed by itself: who is writing, idle or done, who left the test or was flagged by the camera, with the proctoring log and screenshots. Filter by paper, department, year of study (1st year, final year, passed out) and programme. Full screen for the exam control room.',
      who: 'Head, coordinator and dean see every department; an HOD sees their own' },
    { label: 'Exam rounds', icon: 'bi-calendar-check', route: '/exam/cycles',
      help: 'Plan a round (Sessional 1, End semester...): add a paper per subject with its date, time, students and proctoring; teachers upload the questions; approve and publish. On the exam day and after: extra time, marking, lock the marks, release the results.',
      who: 'Head and coordinator plan and publish; teachers upload and mark their subject; dean and HOD follow' },
    { label: 'Notices', icon: 'bi-megaphone', route: '/exam/notices', show: m => m.permissions.runExams || m.role === 'DEAN' || m.role === 'HOD',
      help: 'Messages and files to the students of a round, a paper or a department, with who has read them.', who: 'Head and coordinator send and delete' },
  ] },
  { section: 'Set up', items: [
    { label: 'Departments', icon: 'bi-building', route: '/exam/departments', show: m => m.permissions.setup || m.role === 'DEAN' || m.role === 'HOD',
      help: 'The departments (branches) of the college, for example CSE or MECH. It is the same list as the placement cell\'s Settings, Branches & batches: a department added or renamed here shows there at once, and the other way round. A department still in use (students, sections, subjects...) cannot be deleted.',
      who: 'Head and coordinator' },
    { label: 'Sections', icon: 'bi-diagram-3', route: '/exam/sections',
      help: 'The sections (classes) of each department and batch, for example CSE 2027 Section A. Create, rename or delete them, choose each class teacher, and open Electives to register the students of a class for an elective subject.',
      who: 'Head and coordinator create and choose class teachers; a class teacher registers electives' },
    { label: 'Students', icon: 'bi-people', route: '/exam/students',
      help: 'Every student of the college (added by the placement cell). Put them in a section and semester: tick them, tick all that match, or paste roll numbers. The year of study (1st year, final year) is worked out from the batch and the course length; set the length for a student whose degree does not say it (lateral entry), and the month the academic year starts in.',
      who: 'Head and coordinator' },
    { label: 'Subjects', icon: 'bi-book', route: '/exam/subjects',
      help: 'The subjects with their teachers. A subject marked elective goes only to the students registered for it.',
      who: 'Head and coordinator' },
    { label: 'Labs', icon: 'bi-pc-display', route: '/exam/labs', show: m => m.permissions.setup || m.role === 'DEAN',
      help: 'Exam rooms and how many seats each has. Used to seat the students of a paper and print the list for the door.',
      who: 'Head and coordinator' },
  ] },
  { section: 'Administration', items: [
    { label: 'Staff & roles', icon: 'bi-person-badge', route: '/exam/staff', show: m => m.role === 'EXAM_HEAD' || m.role === 'EXAM_COORDINATOR' || m.role === 'DEAN',
      help: 'Who can sign in and what they may do: examination head, coordinator, dean, HOD, teacher. Add people, change their role or departments, give a new password, take access away.',
      who: 'Examination head' },
  ] },
];

/** Campus Examination portal layout: the same look as the placement portal, with a menu that follows the person's role. */
@Component({
  selector: 'pm-exam-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, SupportDialog, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrls: ['../../college/layout/college-theme.scss', '../../college/layout/portal-refresh.scss', '../../college/layout/college-public.scss', '../../college/layout/college-dark.scss', './exam-accent.scss'],
  template: `
    <div class="pm-shell" [attr.data-bs-theme]="theme.dark() ? 'dark' : 'light'" [class.pm-shell-collapsed]="collapsed()">
      <nav class="pm-shell-side" [class.pm-shell-side-open]="mobileOpen()" aria-label="Examination navigation">
        <button type="button" class="pm-shell-brand" (click)="toggleRail()" [attr.title]="collapsed() ? 'Expand menu' : 'Collapse menu'"
                [attr.aria-label]="'ProveYu Examination: ' + (collapsed() ? 'expand menu' : 'collapse menu')" [attr.aria-expanded]="!collapsed()">
          <img src="images/proveyu-mark.png" alt="ProveYu" class="pm-shell-brand-mark" />
          @if (!collapsed()) { <span class="pm-shell-wordmark">Prove<span>Yu</span></span><span class="pm-shell-product">Exam</span> }
        </button>
        @for (g of nav(); track g.section) {
          @if (!collapsed()) { <div class="pm-shell-section">{{ g.section }}</div> }
          @for (i of g.items; track i.route) {
            <a [routerLink]="i.route" routerLinkActive="pm-shell-active" class="pm-shell-link" (click)="mobileOpen.set(false)" [attr.title]="collapsed() ? i.label : null">
              <i class="bi {{ i.icon }}" aria-hidden="true"></i>@if (!collapsed()) { <span class="flex-grow-1">{{ i.label }}</span> }
              @if (i.route === '/exam/messages' && exam.unreadCount() > 0) { <span class="badge rounded-pill text-bg-danger" aria-label="unread messages">{{ exam.unreadCount() }}</span> }
            </a>
          }
        }
        @if (!collapsed()) { <div class="pm-shell-section">Support</div> }
        <button type="button" class="pm-shell-link pm-shell-link-btn" (click)="support.set(true); mobileOpen.set(false)" [attr.title]="collapsed() ? 'Help & support: support@proveyu.com' : null">
          <i class="bi bi-life-preserver" aria-hidden="true"></i>@if (!collapsed()) { <span class="flex-grow-1 d-flex flex-column lh-sm">Help &amp; support<small class="opacity-75" style="font-size:.72rem">support&#64;proveyu.com</small></span> }
        </button>
        <button type="button" class="pm-shell-collapse d-none d-lg-flex" (click)="collapsed.set(!collapsed())" [attr.aria-label]="collapsed() ? 'Expand menu' : 'Collapse menu'">
          <i class="bi" [class.bi-chevron-double-left]="!collapsed()" [class.bi-chevron-double-right]="collapsed()"></i>
        </button>
      </nav>
      @if (mobileOpen()) { <div class="pm-shell-scrim d-lg-none" (click)="mobileOpen.set(false)"></div> }

      <div class="pm-shell-main">
        <header class="pm-shell-top">
          <button type="button" class="pm-shell-icon d-lg-none" (click)="mobileOpen.set(true)" aria-label="Open menu"><i class="bi bi-list"></i></button>
          <h1 class="pm-shell-title text-truncate">{{ title() }}</h1>
          <div class="ms-auto d-flex align-items-center gap-2">
            @if (exam.me(); as m) { <span class="d-none d-md-inline small text-body-secondary text-truncate" style="max-width: 260px" [title]="m.collegeName">{{ m.collegeName }}</span> }
            <button type="button" class="pm-shell-guide" (click)="guide.set(true)" aria-haspopup="dialog"><i class="bi bi-question-circle" aria-hidden="true"></i><span class="d-none d-md-inline">How it works</span></button>
            <button type="button" class="pm-shell-icon" (click)="theme.toggle()" [attr.aria-label]="theme.dark() ? 'Switch to light mode' : 'Switch to dark mode'">
              <i class="bi" [class.bi-moon-stars]="!theme.dark()" [class.bi-sun]="theme.dark()"></i></button>
            <div class="position-relative">
              <button type="button" class="pm-shell-user" (click)="menu.set(!menu())" [attr.aria-expanded]="menu()" aria-label="Account menu">
                <span class="pm-shell-avatar">{{ initials() }}</span>
                <span class="d-none d-xl-block text-start lh-sm"><span class="d-block small fw-semibold">{{ exam.me()?.fullName }}</span>
                  <small class="text-body-secondary">{{ exam.me()?.roleLabel }}</small></span>
              </button>
              @if (menu()) {
                <div class="pm-shell-pop pm-shell-menu shadow" role="menu">
                  <div class="pm-menu-head"><span class="pm-shell-avatar">{{ initials() }}</span>
                    <div class="min-w-0"><div class="pm-menu-name">{{ exam.me()?.fullName }}</div><div class="pm-menu-sub">{{ exam.me()?.email }}</div>
                      <div class="pm-menu-sub">{{ exam.me()?.roleLabel }}</div></div></div>
                  <button type="button" class="pm-menu-item pm-menu-danger" role="menuitem" (click)="auth.logout('/exam/login')"><i class="bi bi-box-arrow-right"></i>Sign out</button>
                </div>
              }
            </div>
          </div>
        </header>
        <main class="pm-shell-content" (click)="menu.set(false)">
          @if (failed()) {
            <div class="alert alert-danger">{{ failed() }} <button class="btn btn-sm btn-outline-danger ms-2" (click)="auth.logout('/exam/login')">Sign out</button></div>
          } @else if (exam.me()) { <router-outlet /> } @else { <div class="text-center py-5"><span class="spinner-border"></span></div> }
        </main>
      </div>
      <pm-support-dialog [open]="support()" (closed)="support.set(false)" />
      <pm-modal [open]="guide()" title="How the examination portal works" size="lg" (closed)="guide.set(false)">
        @if (exam.me(); as m) {
          <p class="small mb-3">You are signed in as <strong>{{ m.roleLabel }}</strong>. This is what each part of the menu does.
            @if (m.permissions.setup) { Set up once, in this order: <strong>Departments, Sections, Students, Subjects, Labs</strong>, then plan an exam round. }</p>
          @for (g of nav(); track g.section) {
            <h3 class="pm-guide-h">{{ g.section }}</h3>
            @for (i of g.items; track i.route) {
              <a class="pm-guide-row" [routerLink]="i.route" (click)="guide.set(false)">
                <i class="bi {{ i.icon }}" aria-hidden="true"></i>
                <span class="min-w-0"><span class="pm-guide-name">{{ i.label }}</span><span class="pm-guide-text">{{ i.help }}</span><span class="pm-guide-who">Who changes it: {{ i.who }}</span></span>
              </a>
            }
          }
        }
        <div pmFooter><button class="btn btn-primary btn-sm" (click)="guide.set(false)">Close</button></div>
      </pm-modal>
    </div>`,
  styles: [`

    :host { display: block; }
    .pm-shell { display: flex; height: 100vh; overflow: hidden; background: var(--pm-page-bg); color: var(--pm-text); font-family: 'Inter', sans-serif; }
    .pm-shell-side { width: 248px; flex-shrink: 0; background: var(--bs-body-bg); border-right: 1px solid var(--bs-border-color); overflow-y: auto;
      display: flex; flex-direction: column; padding: .75rem; transition: width .15s; }
    .pm-shell-collapsed .pm-shell-side { width: 72px; }
    @media (max-width: 991.98px) {
      .pm-shell-side { position: fixed; inset: 0 auto 0 0; z-index: 1045; transform: translateX(-105%); transition: transform .2s; width: 260px !important; }
      .pm-shell-side-open { transform: none; }
    }
    .pm-shell-scrim { position: fixed; inset: 0; background: rgba(15,23,42,.45); z-index: 1040; }
    .pm-shell-brand { display: flex; align-items: center; gap: .55rem; padding: .35rem .4rem .75rem; min-width: 0; text-decoration: none; }
    .pm-shell-brand-mark { width: 2.1rem; height: 2.1rem; object-fit: contain; flex-shrink: 0; }
    .pm-shell-wordmark { font-weight: 800; font-size: 1.12rem; letter-spacing: -.02em; color: var(--pm-heading); line-height: 1; }
    .pm-shell-wordmark span { background: linear-gradient(90deg, #5f4b8b, #b9a9e0); -webkit-background-clip: text; background-clip: text; color: transparent; }
    .pm-shell-product { font-size: .6rem; font-weight: 800; letter-spacing: .1em; text-transform: uppercase; padding: .2rem .45rem; border-radius: 6px;
      background: linear-gradient(90deg, #4d3d7d, #8f7fc4); color: #fff; line-height: 1; }
    .pm-shell-collapsed .pm-shell-brand { justify-content: center; }
    .pm-shell-section { font-size: .65rem; text-transform: uppercase; letter-spacing: .08em; color: var(--bs-secondary-color); font-weight: 700; padding: .9rem .6rem .35rem; }
    .pm-shell-link { display: flex; align-items: center; gap: .7rem; padding: .5rem .65rem; border-radius: .5rem; color: var(--bs-body-color);
      text-decoration: none; font-size: .875rem; white-space: nowrap; }
    .pm-shell-link-btn { border: 0; background: transparent; width: 100%; text-align: left; font: inherit; }
    .pm-shell-link:hover { background: var(--bs-secondary-bg); }
    .pm-shell-link:focus-visible { outline: 2px solid #5f4b8b; }
    .pm-shell-active { background: rgba(95,75,139,.12); color: #4d3d7d; font-weight: 600; }
    .pm-shell[data-bs-theme='dark'] .pm-shell-active { background: rgba(139,92,246,.32); color: #fff; }
    .pm-shell-link { position: relative; }
    .pm-nav-badge { min-width: 1.3rem; height: 1.3rem; padding: 0 .38rem; border-radius: 999px; background: #dc2626; color: #fff; font-size: .7rem;
      font-weight: 700; display: inline-grid; place-items: center; line-height: 1; }
    .pm-nav-badge-chat { background: #22c55e; }
    .pm-nav-badge-dot { position: absolute; top: .3rem; right: .55rem; min-width: .6rem; width: .6rem; height: .6rem; padding: 0; }
    .pm-shell-collapse { margin-top: auto; align-self: flex-end; border: 0; background: transparent; color: var(--bs-secondary-color); padding: .4rem; }
    /* Collapsed rail: every icon is a centred 44px square under the logo. */
    @media (min-width: 992px) {
      .pm-shell-collapsed .pm-shell-side { align-items: center; padding: .75rem 0; }
      .pm-shell-collapsed .pm-shell-brand { padding: .35rem 0 .75rem; }
      .pm-shell-collapsed .pm-shell-link { width: 44px; height: 44px; padding: 0; gap: 0; justify-content: center; margin-bottom: .2rem; flex-shrink: 0; }
      .pm-shell-collapsed .pm-shell-link > i { font-size: 1.05rem; line-height: 1; }
      .pm-shell-collapsed .pm-nav-badge-dot { top: .45rem; right: .45rem; }
      .pm-shell-collapsed .pm-shell-collapse { align-self: center; width: 44px; height: 44px; justify-content: center; align-items: center; border-radius: .5rem; }
      .pm-shell-collapsed .pm-shell-collapse:hover { background: var(--bs-secondary-bg); }
    }
    .pm-shell-main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
    .pm-shell-top { display: flex; align-items: center; gap: .75rem; padding: 1.1rem 1rem .9rem; background: transparent; }
    @media (min-width: 768px) { .pm-shell-top { padding: 1.25rem 1.5rem 1rem; } }
    .pm-shell-title { font-size: 1.75rem; font-weight: 700; margin: 0; min-width: 0; color: var(--pm-heading); letter-spacing: -0.02em; }
    @media (max-width: 575.98px) { .pm-shell-title { font-size: 1.3rem; } }
    .pm-shell-icon { width: 42px; height: 42px; border-radius: 50%; border: 0; background: var(--pm-card-bg); color: var(--pm-heading);
      display: inline-grid; place-items: center; box-shadow: 0 2px 8px rgba(15, 23, 42, .06); transition: box-shadow .2s, transform .2s; flex-shrink: 0; }
    .pm-shell-guide { display: inline-flex; align-items: center; gap: .4rem; height: 42px; padding: 0 .9rem; border-radius: 21px; border: 1px solid var(--pm-card-border); background: var(--pm-card-bg);
      color: var(--pm-heading); font-size: .85rem; font-weight: 600; cursor: pointer; flex-shrink: 0; }
    .pm-shell-guide:hover { border-color: var(--bs-primary); }
    .pm-shell-guide:focus-visible { outline: 2px solid var(--bs-primary); outline-offset: 2px; }
    .pm-guide-h { font-size: .8rem; font-weight: 600; color: var(--pm-muted, #5b6170); margin: 1rem 0 .35rem; }
    .pm-guide-row { display: flex; gap: .8rem; align-items: flex-start; padding: .6rem .7rem; border: 1px solid var(--pm-card-border); border-radius: 8px; margin-bottom: .45rem;
      color: inherit; text-decoration: none; }
    .pm-guide-row:hover { border-color: var(--bs-primary); }
    .pm-guide-row > i { font-size: 1.05rem; color: var(--bs-primary); margin-top: .1rem; }
    .pm-guide-name { display: block; font-weight: 600; font-size: .9rem; }
    .pm-guide-text { display: block; font-size: .84rem; line-height: 1.45; }
    .pm-guide-who { display: block; font-size: .78rem; color: var(--pm-muted, #5b6170); margin-top: .15rem; }
    .pm-shell-icon:hover { box-shadow: 0 6px 16px rgba(15, 23, 42, .1); transform: translateY(-1px); }
    .pm-shell-icon:focus-visible { outline: 2px solid #4f46e5; outline-offset: 2px; }
    .pm-shell-content { flex: 1; overflow-y: auto; padding: 0 1rem 1.5rem; }
    @media (min-width: 768px) { .pm-shell-content { padding: 0 1.5rem 2rem; } }
    .pm-shell-user { all: unset; display: flex; align-items: center; gap: .55rem; cursor: pointer; padding: .3rem .9rem .3rem .3rem; border-radius: 50px;
      background: var(--pm-card-bg); box-shadow: 0 2px 8px rgba(15, 23, 42, .06); }
    .pm-shell-user:focus-visible { outline: 2px solid #5f4b8b; }
    .pm-shell-avatar { width: 2.2rem; height: 2.2rem; border-radius: 50%; background: #16122b; color: #fff; display: grid; place-items: center; font-size: .75rem; font-weight: 700; }
    .pm-shell-pop { position: absolute; right: 0; top: calc(100% + .5rem); min-width: 240px; background: var(--pm-card-bg); border: 1px solid var(--pm-card-border);
      border-radius: 14px; z-index: 1030; overflow: hidden; box-shadow: 0 16px 40px rgba(15, 23, 42, .12) !important; }
    .pm-shell-menu { width: 270px; padding: .4rem; }
    .pm-menu-head { display: flex; align-items: center; gap: .7rem; padding: .7rem .7rem .8rem; margin-bottom: .3rem; border-bottom: 1px solid var(--pm-divider, #ebedf2); }
    .pm-menu-head .pm-shell-avatar { width: 2.6rem; height: 2.6rem; flex-shrink: 0; }
    .pm-menu-name { font-weight: 700; font-size: .9rem; color: var(--pm-heading); line-height: 1.25; }
    .pm-menu-sub { font-size: .78rem; color: var(--pm-muted, #64748b); overflow-wrap: anywhere; line-height: 1.3; }
    .pm-menu-item { all: unset; box-sizing: border-box; display: flex; align-items: center; gap: .7rem; width: 100%; padding: .6rem .75rem;
      border-radius: 10px; font-size: .875rem; font-weight: 500; color: var(--pm-text); cursor: pointer; text-decoration: none; }
    .pm-menu-item i { width: 1.1rem; text-align: center; font-size: 1rem; color: var(--pm-muted, #64748b); }
    .pm-menu-item:hover, .pm-menu-item:focus-visible { background: var(--pm-soft, #f1f5f9); color: var(--pm-heading); }
    .pm-menu-item:focus-visible { outline: 2px solid #4f46e5; outline-offset: -2px; }
    .pm-menu-sep { height: 1px; background: var(--pm-divider, #ebedf2); margin: .3rem .25rem; }
    .pm-menu-danger, .pm-menu-danger i { color: #dc2626; }
    .pm-menu-danger:hover, .pm-menu-danger:focus-visible { background: rgba(220, 38, 38, .08); color: #b91c1c; }
  `],
})
export class ExamShell implements OnInit {
  auth = inject(AuthService);
  exam = inject(ExamService);
  theme = inject(ThemeService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  private destroyRef = inject(DestroyRef);
  collapsed = signal(false);
  mobileOpen = signal(false);
  /** Help & support popup. */
  support = signal(false);
  /** The "How it works" guide: what each menu item does and who can change it. */
  guide = signal(false);
  menu = signal(false);
  title = signal('');
  failed = signal('');

  nav = computed(() => {
    const me = this.exam.me();
    return NAV.map(g => ({ ...g, items: g.items.filter(i => !i.show || (me && i.show(me))) })).filter(g => g.items.length);
  });
  initials = computed(() => (this.exam.me()?.fullName ?? '?').split(/\s+/).filter(w => !/^(dr|prof|mr|mrs|ms)\.?$/i.test(w)).map(p => p[0]).slice(0, 2).join('').toUpperCase());

  /** The logo expands / collapses the side menu; below 992px the menu is a drawer, so there it closes it. */
  toggleRail(): void {
    if (window.matchMedia?.('(min-width: 992px)').matches ?? true) this.collapsed.set(!this.collapsed());
    else this.mobileOpen.set(false);
  }

  constructor() {
    this.router.events.pipe(filter(e => e instanceof NavigationEnd), takeUntilDestroyed()).subscribe(() => this.updateTitle());
    loadPortalFont();
    // dialogs and toasts render outside the shell: this class lets them wear the portal's colours too (styles.scss)
    document.body.classList.add('pm-exam-portal');
    inject(DestroyRef).onDestroy(() => document.body.classList.remove('pm-exam-portal'));
  }

  ngOnInit(): void {
    this.updateTitle();
    this.exam.refreshUnread();
    const poll = setInterval(() => this.exam.refreshUnread(), 60000);
    this.destroyRef.onDestroy(() => clearInterval(poll));
    this.exam.loadMe().subscribe({ error: (e: AppError) => this.failed.set(e.message || 'Your examination access could not be loaded.') });
  }

  private updateTitle(): void {
    let r = this.route.snapshot;
    while (r.firstChild) r = r.firstChild;
    this.title.set(r.title ?? r.routeConfig?.title?.toString() ?? '');
  }
}
