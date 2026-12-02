import { SupportDialog } from '../../support/support-dialog';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet, ActivatedRoute } from '@angular/router';
import { debounceTime, filter } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../../core/services/auth.service';
import { CollegeService } from '../services/college.service';
import { NotificationService } from '../../../core/services/notification.service';
import { ThemeService } from '../../../core/services/theme.service';
import { ChatService } from '../../../core/services/chat.service';
import { NotificationPanel } from '../../../shared/ui/notification-panel';
import { SettingsService } from '../services/settings.service';
import { MemberRole } from '../../../core/models/college.models';
import { GlobalSearch } from './global-search';

interface NavItem { label: string; icon: string; route: string; roles?: MemberRole[]; badge?: 'chat'; query?: Record<string, string>; }

const NAV: { section: string; items: NavItem[] }[] = [
  { section: 'Overview', items: [{ label: 'Dashboard', icon: 'bi-speedometer2', route: '/college/dashboard' }] },
  { section: 'Placements', items: [
    { label: 'Students', icon: 'bi-people', route: '/college/students' },
    { label: 'Companies', icon: 'bi-building', route: '/college/companies' },
    { label: 'Drives', icon: 'bi-briefcase', route: '/college/drives' },
    { label: 'Interviews', icon: 'bi-calendar3', route: '/college/interviews' },
    { label: 'Offers', icon: 'bi-award', route: '/college/offers' },
  ] },
  { section: 'Engage', items: [
    { label: 'Communication', icon: 'bi-megaphone', route: '/college/communication', badge: 'chat' },
    { label: 'Tests', icon: 'bi-journal-code', route: '/college/mock-tests' },
    { label: 'Code ground', icon: 'bi-trophy', route: '/college/code-ground' },
    { label: 'Off-campus', icon: 'bi-globe2', route: '/college/off-campus' },
    { label: 'Reports', icon: 'bi-bar-chart-line', route: '/college/reports' },
  ] },
  { section: 'Administration', items: [
    { label: 'Team & roles', icon: 'bi-person-badge', route: '/college/team' },
    { label: 'Audit log', icon: 'bi-journal-text', route: '/college/audit', roles: ['COLLEGE_ADMIN'] },
    { label: 'Settings', icon: 'bi-gear', route: '/college/settings', roles: ['COLLEGE_ADMIN'] },
  ] },
];

@Component({
  selector: 'pm-college-shell',
  imports: [SupportDialog, RouterOutlet, RouterLink, RouterLinkActive, NotificationPanel, GlobalSearch],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrls: ['./college-theme.scss', './portal-refresh.scss', './college-public.scss', './college-dark.scss', './college-accent.scss'],
  template: `
    <div class="pm-shell" [attr.data-bs-theme]="theme.dark() ? 'dark' : 'light'" [class.pm-shell-collapsed]="collapsed()">
      <nav class="pm-shell-side" [class.pm-shell-side-open]="mobileOpen()" aria-label="College navigation">
        <button type="button" class="pm-shell-brand" (click)="toggleRail()" [attr.title]="collapsed() ? 'Expand menu' : 'Collapse menu'"
                [attr.aria-label]="'ProveYu Campus: ' + (collapsed() ? 'expand menu' : 'collapse menu')" [attr.aria-expanded]="!collapsed()">
          <img src="images/proveyu-mark.png" alt="ProveYu" class="pm-shell-brand-mark" />
          @if (!collapsed()) { <span class="pm-shell-wordmark">Prove<span>Yu</span></span><span class="pm-shell-product">Campus</span> }
        </button>
        @for (g of nav(); track g.section) {
          @if (!collapsed()) { <div class="pm-shell-section">{{ g.section }}</div> }
          @for (i of g.items; track i.route) {
            <a [routerLink]="i.route" [queryParams]="i.badge === 'chat' && chat.totalUnread() ? { tab: 'chat' } : null" routerLinkActive="pm-shell-active"
              class="pm-shell-link" (click)="mobileOpen.set(false)" [attr.title]="collapsed() ? i.label : null">
              <i class="bi {{ i.icon }}" aria-hidden="true"></i>@if (!collapsed()) { <span class="flex-grow-1">{{ i.label }}</span> }
              @if (i.badge === 'chat' && chat.totalUnread(); as n) {
                <span class="pm-nav-badge pm-nav-badge-chat" [class.pm-nav-badge-dot]="collapsed()" [attr.aria-label]="n + ' unread messages'"
                  [attr.title]="n + ' unread chat message(s)'">{{ collapsed() ? '' : (n > 99 ? '99+' : n) }}</span> }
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
            <pm-global-search />
            <button type="button" class="pm-shell-icon" (click)="theme.toggle()" [attr.aria-label]="theme.dark() ? 'Switch to light mode' : 'Switch to dark mode'">
              <i class="bi" [class.bi-moon-stars]="!theme.dark()" [class.bi-sun]="theme.dark()"></i></button>
            <div class="position-relative">
              <button type="button" class="pm-shell-icon position-relative" (click)="toggleBell()" aria-label="Notifications" [attr.aria-expanded]="bell()">
                <i class="bi bi-bell"></i>
                @if (notifications.unread(); as n) { <span class="pm-bell-badge" [attr.aria-label]="n + ' unread notifications'">{{ n > 9 ? '9+' : n }}</span> }
              </button>
              @if (bell()) {
                <div class="pm-shell-pop pm-shell-bell shadow" role="dialog" aria-label="Notifications"><pm-notification-panel /></div>
              }
            </div>
            <div class="position-relative">
              <button type="button" class="pm-shell-user" (click)="menu.set(!menu())" [attr.aria-expanded]="menu()" aria-label="Account menu">
                <span class="pm-shell-avatar">{{ initials() }}</span>
                <span class="d-none d-xl-block text-start lh-sm"><span class="d-block small fw-semibold">{{ college.me()?.fullName }}</span>
                  <small class="text-body-secondary">{{ roleLabel() }}</small></span>
              </button>
              @if (menu()) {
                <div class="pm-shell-pop pm-shell-menu shadow" role="menu">
                  <div class="pm-menu-head"><span class="pm-shell-avatar">{{ initials() }}</span>
                    <div class="min-w-0"><div class="pm-menu-name">{{ college.me()?.fullName }}</div><div class="pm-menu-sub">{{ college.me()?.email }}</div>
                      <div class="pm-menu-sub">{{ roleLabel() }}</div></div></div>
                  <a routerLink="/college/team" class="pm-menu-item" role="menuitem" (click)="menu.set(false)"><i class="bi bi-person-badge"></i>Team & roles</a>
                  @if (college.isAdmin()) { <a routerLink="/college/settings" class="pm-menu-item" role="menuitem" (click)="menu.set(false)"><i class="bi bi-gear"></i>Settings</a> }
                  <div class="pm-menu-sep"></div>
                  <button type="button" class="pm-menu-item pm-menu-danger" role="menuitem" (click)="auth.logout('/college/login')"><i class="bi bi-box-arrow-right"></i>Sign out</button>
                </div>
              }
            </div>
          </div>
        </header>
        <main class="pm-shell-content" (click)="menu.set(false); bell.set(false)">
          @if (college.me()) { <router-outlet /> } @else { <div class="text-center py-5"><span class="spinner-border"></span></div> }
        </main>
      </div>
      <pm-support-dialog [open]="support()" (closed)="support.set(false)" />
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
    .pm-shell-wordmark span { background: linear-gradient(90deg, #0b5cff, #00c2ff); -webkit-background-clip: text; background-clip: text; color: transparent; }
    .pm-shell-product { font-size: .6rem; font-weight: 800; letter-spacing: .1em; text-transform: uppercase; padding: .2rem .45rem; border-radius: 6px;
      background: linear-gradient(90deg, #0b5cff, #00b4ff); color: #fff; line-height: 1; }
    .pm-shell-collapsed .pm-shell-brand { justify-content: center; }
    .pm-shell-section { font-size: .65rem; text-transform: uppercase; letter-spacing: .08em; color: var(--bs-secondary-color); font-weight: 700; padding: .9rem .6rem .35rem; }
    .pm-shell-link { display: flex; align-items: center; gap: .7rem; padding: .5rem .65rem; border-radius: .5rem; color: var(--bs-body-color);
      text-decoration: none; font-size: .875rem; white-space: nowrap; }
    .pm-shell-link-btn { border: 0; background: transparent; width: 100%; text-align: left; font: inherit; }
    .pm-shell-link:hover { background: var(--bs-secondary-bg); }
    .pm-shell-link:focus-visible { outline: 2px solid #2563eb; }
    .pm-shell-active { background: rgba(37,99,235,.12); color: #2563eb; font-weight: 600; }
    .pm-shell[data-bs-theme='dark'] .pm-shell-active { background: rgba(59,130,246,.32); color: #fff; }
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
    .pm-shell-icon:hover { box-shadow: 0 6px 16px rgba(15, 23, 42, .1); transform: translateY(-1px); }
    .pm-shell-icon:focus-visible { outline: 2px solid #4f46e5; outline-offset: 2px; }
    .pm-shell-content { flex: 1; overflow-y: auto; padding: 0 1rem 1.5rem; }
    @media (min-width: 768px) { .pm-shell-content { padding: 0 1.5rem 2rem; } }
    .pm-shell-user { all: unset; display: flex; align-items: center; gap: .55rem; cursor: pointer; padding: .3rem .9rem .3rem .3rem; border-radius: 50px;
      background: var(--pm-card-bg); box-shadow: 0 2px 8px rgba(15, 23, 42, .06); }
    .pm-shell-user:focus-visible { outline: 2px solid #2563eb; }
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
    .pm-shell-bell { width: min(420px, 94vw); }
    .pm-bell-badge { position: absolute; top: -3px; right: -3px; min-width: 1.2rem; height: 1.2rem; padding: 0 .3rem; border-radius: 999px;
      background: #ef4444; color: #fff; font-size: .66rem; font-weight: 800; line-height: 1.2rem; text-align: center;
      box-shadow: 0 0 0 2px var(--pm-card-bg); font-variant-numeric: tabular-nums; }
  `],
})
export class CollegeShell implements OnInit {
  auth = inject(AuthService);
  college = inject(CollegeService);
  notifications = inject(NotificationService);
  theme = inject(ThemeService);
  chat = inject(ChatService);
  private settings = inject(SettingsService);
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);
  private route = inject(ActivatedRoute);
  collapsed = signal(false);
  /** Help & support popup. */
  support = signal(false);
  mobileOpen = signal(false);
  menu = signal(false);
  bell = signal(false);
  title = signal('');
  logo = signal<string | null>(null);

  nav = computed(() => {
    const role = this.college.me()?.role;
    return NAV.map(g => ({ ...g, items: g.items.filter(i => !i.roles || (role && i.roles.includes(role))) })).filter(g => g.items.length);
  });
  initials = computed(() => (this.college.me()?.fullName ?? '?').split(' ').map(p => p[0]).slice(0, 2).join('').toUpperCase());
  roleLabel = computed(() => ({ COLLEGE_ADMIN: 'TPO / Admin', COLLEGE_COORDINATOR: 'Coordinator', COLLEGE_VIEWER: 'Viewer' }[this.college.me()?.role ?? 'COLLEGE_VIEWER']));

  /** The logo expands / collapses the side menu; below 992px the menu is a drawer, so there it closes it. */
  toggleRail(): void {
    if (window.matchMedia?.('(min-width: 992px)').matches ?? true) this.collapsed.set(!this.collapsed());
    else this.mobileOpen.set(false);
  }

  constructor() {
    this.router.events.pipe(filter(e => e instanceof NavigationEnd), takeUntilDestroyed()).subscribe(() => this.updateTitle());
  }

  ngOnInit(): void {
    this.updateTitle();
    this.college.loadMe().subscribe(me => {
      if (me.approvalStatus !== 'APPROVED') { this.router.navigateByUrl('/college/pending-approval'); return; }
      this.college.loadReference();
      if (me.hasLogo) this.settings.logoUrl().subscribe(u => this.logo.set(u));
      if (me.brandColor) document.documentElement.style.setProperty('--pm-brand', me.brandColor);
    });
    this.notifications.load().subscribe();
    // live chat socket for the whole portal session, so unread badges update on every page
    this.chat.connect();
    // a new notification is pushed over the same socket: load the list once (bursts collapse into one load), no polling
    this.chat.notificationPing.pipe(debounceTime(400), takeUntilDestroyed(this.destroyRef)).subscribe(() => this.notifications.load().subscribe({ error: () => undefined }));
    const poll = setInterval(() => this.chat.refreshUnread(), 60_000); // fallback if the socket is down
    this.destroyRef.onDestroy(() => { clearInterval(poll); this.chat.disconnect(); });
  }

  toggleBell(): void {
    this.bell.set(!this.bell());
    if (this.bell()) this.notifications.load().subscribe();
  }

  private updateTitle(): void {
    let r = this.route.snapshot;
    while (r.firstChild) r = r.firstChild;
    this.title.set(r.title ?? r.routeConfig?.title?.toString() ?? '');
  }
}
