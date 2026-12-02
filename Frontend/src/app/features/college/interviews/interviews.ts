import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { InterviewScheduleService, canRemind } from '../services/interview-schedule.service';
import { PlacementDriveService } from '../services/placement-drive.service';
import { Drive } from '../../../core/models/college.models';
import { CollegeService } from '../services/college.service';
import { ToastService } from '../../../core/services/toast.service';
import { Slot } from '../../../core/models/college.models';
import { StatusBadge } from '../../../shared/ui/status-badge';
import { Modal } from '../../../shared/ui/modal';

/** One company's interviews on one day: a single entry in the calendar. */
export interface CompanyDay { name: string; slots: Slot[]; status: Slot['status']; }

/** Groups a day's slots by company, students in time order. Struck through / green only when every slot of the company is so. */
export function byCompany(slots: Slot[]): CompanyDay[] {
  const groups = new Map<string, Slot[]>();
  for (const s of [...slots].sort((a, b) => a.startsAt.localeCompare(b.startsAt))) {
    const name = s.companyName ?? s.driveTitle ?? 'Interview';
    groups.set(name, [...(groups.get(name) ?? []), s]);
  }
  return [...groups].map(([name, list]) => ({
    name, slots: list,
    status: list.find(s => s.status === 'SCHEDULED')?.status ?? list.find(s => s.status === 'COMPLETED')?.status ?? list[0].status,
  }));
}

/** Interview calendar (month / week) across all drives: one entry per company per day; click it for its students. */
@Component({
  selector: 'pm-interviews',
  imports: [DatePipe, RouterLink, StatusBadge, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
      <div class="btn-group btn-group-sm">
        <button class="btn btn-outline-secondary" (click)="shift(-1)" aria-label="Previous"><i class="bi bi-chevron-left"></i></button>
        <button class="btn btn-outline-secondary" (click)="today()">Today</button>
        <button class="btn btn-outline-secondary" (click)="shift(1)" aria-label="Next"><i class="bi bi-chevron-right"></i></button>
      </div>
      <h2 class="h6 m-0 fw-bold">{{ heading() }}</h2>
      <div class="btn-group btn-group-sm ms-auto" role="group" aria-label="View">
        <button class="btn" [class.btn-primary]="view() === 'month'" [class.btn-outline-primary]="view() !== 'month'" (click)="setView('month')">Month</button>
        <button class="btn" [class.btn-primary]="view() === 'week'" [class.btn-outline-primary]="view() !== 'week'" (click)="setView('week')">Week</button>
      </div>
    </div>
    <div class="pm-cal" [class.pm-cal-week]="view() === 'week'" role="grid" aria-label="Interview calendar">
      @for (d of ['Mon','Tue','Wed','Thu','Fri','Sat','Sun']; track d) { <div class="pm-cal-dow d-none d-md-block" role="columnheader">{{ d }}</div> }
      @for (day of days(); track day.key) {
        <div class="pm-cal-day" [class.pm-cal-out]="!day.inMonth" [class.pm-cal-today]="day.today" role="gridcell" [attr.aria-label]="day.date | date: 'fullDate'">
          <div class="pm-cal-num"><span class="d-md-none">{{ day.date | date: 'EEE' }} </span>{{ day.date | date: 'd' }}</div>
          @for (dr of drivesOn(day.date); track dr.id) {
            <a class="pm-cal-drive" [routerLink]="['/college/drives', dr.id]" [attr.title]="'Drive date: ' + dr.title"><i class="bi bi-briefcase"></i> {{ dr.companyName ?? dr.title }}</a>
          }
          @for (c of day.companies; track c.name) {
            <button type="button" class="pm-cal-ev pm-cal-{{ c.status }}" (click)="open(day.key, c.name)" [attr.title]="c.name + ' · ' + c.slots.length + ' student(s)'">
              <span class="pm-cal-co">{{ c.name }}</span><span class="pm-cal-count">{{ c.slots.length }}</span></button>
          }
        </div>
      }
    </div>
    <pm-modal [open]="!!group()" size="xl" [title]="group() ? group()!.name + ' · ' + (group()!.date | date: 'fullDate') : ''" (closed)="sel.set(null)">
      @if (group(); as g) {
        <div class="d-flex justify-content-between align-items-center gap-2 mb-2">
          <span class="small text-body-secondary">{{ g.slots.length }} student(s)</span>
          @if (college.canWrite() && remindable(g.slots).length > 1) {
            <button type="button" class="btn btn-sm btn-primary" [disabled]="busy()" (click)="remindAll(g.slots)">
              <i class="bi bi-bell"></i> Remind all {{ remindable(g.slots).length }}</button>
          }
        </div>
        <div class="table-responsive">
          <table class="table table-sm align-middle small mb-0">
            <thead><tr><th>Time</th><th>Student</th><th>Drive</th><th>Round / panel</th><th>Where</th><th>Status</th><th></th></tr></thead>
            <tbody>
              @for (s of g.slots; track s.id) {
                <tr>
                  <td class="text-nowrap">{{ s.startsAt | date: 'shortTime' }} – {{ s.endsAt | date: 'shortTime' }}</td>
                  <td><strong>{{ s.studentName }}</strong><br><span class="text-body-secondary">{{ s.rollNumber }}</span></td>
                  <td><a [routerLink]="['/college/drives', s.driveId]" (click)="sel.set(null)">{{ s.driveTitle }}</a></td>
                  <td>{{ s.roundName ?? '-' }}<br><span class="text-body-secondary">{{ s.panelName ?? '-' }} {{ s.panelMembers ? '(' + s.panelMembers + ')' : '' }}</span></td>
                  <td>{{ s.room ?? (s.meetingLink ? '' : '-') }} @if (s.meetingLink) { <a [href]="s.meetingLink" target="_blank" rel="noopener">Join link</a> }</td>
                  <td><pm-status [value]="s.status" />
                    @if (s.reminderSentAt) { <br><small class="text-body-secondary">reminder sent {{ s.reminderSentAt | date: 'short' }}</small> }</td>
                  <td class="text-end">@if (canRemind(s)) {
                    <button class="btn btn-sm btn-outline-primary text-nowrap" (click)="remind(s)" [attr.aria-label]="'Send reminder to ' + s.studentName"><i class="bi bi-bell"></i> Remind</button> }</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
      <div pmFooter>@if (group(); as g) { <a class="btn btn-sm btn-primary" [routerLink]="['/college/drives', g.slots[0].driveId]">Manage in drive</a> }</div>
    </pm-modal>`,
  styles: [`
    .pm-cal { display: grid; grid-template-columns: repeat(7, 1fr); gap: 1px; background: var(--pm-card-border, #e2e8f0); border: 1px solid var(--pm-card-border, #e2e8f0); border-radius: 16px; overflow: hidden; box-shadow: var(--pm-card-shadow); }
    @media (max-width: 767.98px) { .pm-cal { grid-template-columns: 1fr; } .pm-cal-out { display: none; } }
    .pm-cal-dow { background: var(--pm-table-head, #f8fafc); color: var(--pm-muted, #64748b); letter-spacing: .05em; font-size: .72rem; font-weight: 600; text-align: center; padding: .35rem; text-transform: uppercase; }
    .pm-cal-day { background: var(--pm-card-bg, #fff); min-height: 104px; padding: .3rem; display: flex; flex-direction: column; gap: 2px; }
    .pm-cal-week .pm-cal-day { min-height: 340px; }
    .pm-cal-out { background: var(--bs-tertiary-bg); opacity: .6; }
    .pm-cal-today .pm-cal-num { background: #2563eb; color: #fff; border-radius: 999px; padding: 0 .4rem; align-self: flex-start; }
    .pm-cal-num { font-size: .75rem; font-weight: 600; }
    .pm-cal-drive { display: block; font-size: .68rem; padding: 2px 6px; border-radius: 4px; border: 1px dashed var(--bs-border-color); color: inherit; text-decoration: none;
      white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .pm-cal-ev { all: unset; font-size: .7rem; padding: 1px 4px; border-radius: 4px; cursor: pointer; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
      background: rgba(37,99,235,.14); color: #1d4ed8; box-sizing: border-box; }
    .pm-cal-ev:focus-visible { outline: 2px solid #2563eb; }
    .pm-cal-ev { display: flex; align-items: center; justify-content: space-between; gap: .3rem; padding: 3px 6px; font-weight: 600; }
    .pm-cal-co { overflow: hidden; text-overflow: ellipsis; min-width: 0; }
    .pm-cal-count { flex-shrink: 0; background: rgba(255,255,255,.75); border-radius: 999px; padding: 0 .35rem; font-size: .65rem; }
    .pm-cal-COMPLETED { background: rgba(22,163,74,.15); color: #15803d; } .pm-cal-CANCELLED, .pm-cal-NO_SHOW { background: rgba(225,29,72,.12); color: #be123c; text-decoration: line-through; }
  `],
})
export class Interviews implements OnInit {
  private svc = inject(InterviewScheduleService);
  private toast = inject(ToastService);
  college = inject(CollegeService);
  busy = signal(false);
  remindable(slots: Slot[]): Slot[] { return slots.filter(s => canRemind(s)); }
  remindAll(slots: Slot[]): void {
    this.busy.set(true);
    this.svc.bulkAction(this.remindable(slots).map(s => s.id), 'REMIND').subscribe({
      next: r => { this.busy.set(false); this.toast.success(`${r.updated} reminder(s) sent${r.skipped.length ? `, ${r.skipped.length} skipped` : ''}`); this.load(); },
      error: () => this.busy.set(false),
    });
  }
  view = signal<'month' | 'week'>('month');
  anchor = signal(new Date());
  slots = signal<Slot[]>([]);
  /** The company opened in the table: which day and which company. */
  sel = signal<{ day: string; name: string } | null>(null);
  /** Its students, read from the live slot list so a sent reminder shows at once. */
  group = computed(() => {
    const s = this.sel();
    const day = s && this.days().find(d => d.key === s.day);
    const company = day && day.companies.find(c => c.name === s!.name);
    return company ? { ...company, date: day!.date } : null;
  });

  range = computed(() => {
    const a = this.anchor();
    let start: Date, end: Date;
    if (this.view() === 'month') {
      const first = new Date(a.getFullYear(), a.getMonth(), 1);
      start = new Date(first); start.setDate(1 - ((first.getDay() + 6) % 7));
      end = new Date(start); end.setDate(start.getDate() + 42);
    } else {
      start = new Date(a.getFullYear(), a.getMonth(), a.getDate() - ((a.getDay() + 6) % 7));
      end = new Date(start); end.setDate(start.getDate() + 7);
    }
    return { start, end };
  });
  heading = computed(() => this.anchor().toLocaleDateString(undefined, this.view() === 'month' ? { month: 'long', year: 'numeric' } : { day: 'numeric', month: 'short', year: 'numeric' })
    + (this.view() === 'week' ? ' (week)' : ''));
  days = computed(() => {
    const { start, end } = this.range();
    const out: { key: string; date: Date; inMonth: boolean; today: boolean; companies: CompanyDay[] }[] = [];
    const todayKey = new Date().toDateString();
    for (const d = new Date(start); d < end; d.setDate(d.getDate() + 1)) {
      const date = new Date(d);
      out.push({ key: date.toDateString(), date, inMonth: this.view() === 'week' || date.getMonth() === this.anchor().getMonth(), today: date.toDateString() === todayKey,
        companies: byCompany(this.slots().filter(s => new Date(s.startsAt).toDateString() === date.toDateString())) });
    }
    return out;
  });

  ngOnInit(): void { this.load(); }
  private drivesSvc = inject(PlacementDriveService);
  driveDates = signal<Drive[]>([]);
  drivesOn(date: Date): Drive[] { const day = date.toLocaleDateString('en-CA'); return this.driveDates().filter(d => d.driveDate === day); }
  load(): void {
    const { start, end } = this.range();
    this.svc.calendar(start, end).subscribe(s => this.slots.set(s));
    this.drivesSvc.list({ from: start.toLocaleDateString('en-CA'), to: end.toLocaleDateString('en-CA') }, 0, 200)
      .subscribe(p => this.driveDates.set(p.content.filter(d => d.status !== 'CANCELLED')));
  }
  shift(n: number): void {
    const a = new Date(this.anchor());
    if (this.view() === 'month') a.setMonth(a.getMonth() + n); else a.setDate(a.getDate() + 7 * n);
    this.anchor.set(a); this.load();
  }
  today(): void { this.anchor.set(new Date()); this.load(); }
  setView(v: 'month' | 'week'): void { this.view.set(v); this.load(); }
  readonly canRemind = canRemind;
  open(day: string, name: string): void { this.sel.set({ day, name }); }
  remind(slot: Slot): void {
    this.svc.remind(slot.id).subscribe(updated => {
      this.slots.update(all => all.map(x => x.id === updated.id ? updated : x));
      this.toast.success('Reminder sent');
    });
  }
}
