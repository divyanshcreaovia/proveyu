import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { TodoItem } from '../../../core/models/college.models';

interface Copy { icon: string; title: (n: number) => string; help: string; action: string; }

const s = (n: number, one: string, many = one + 's') => (n === 1 ? one : many);

/** Each task in plain words: what is waiting, why, and what to press. */
export const TODO_COPY: Record<string, Copy> = {
  interviewsToday: { icon: 'bi-calendar-day', title: n => `${n} ${s(n, 'interview')} today`,
    help: 'Check the panels and rooms, and send a reminder if needed.', action: 'Open calendar' },
  interviewsToClose: { icon: 'bi-person-check', title: n => `Did the student come? ${n} ${s(n, 'interview')} to mark`,
    help: 'The interview time is over. Mark each one Completed or No show.', action: 'Mark attendance' },
  resultsPending: { icon: 'bi-pencil-square', title: n => `${n} ${s(n, 'student')} waiting for a round result`,
    help: 'A selection round is running. Enter Pass or Fail, then press Complete & advance.', action: 'Enter results' },
  nocWaiting: { icon: 'bi-file-earmark-check', title: n => `${n} NOC ${s(n, 'request')} from students`,
    help: 'Students with an off-campus offer are waiting for your approval.', action: 'Approve or reject' },
  offersWaiting: { icon: 'bi-hourglass-split', title: n => `${n} ${s(n, 'offer')} not answered yet`,
    help: 'The offer is recorded, but the student has not accepted or declined it.', action: 'See these offers' },
  documentsToVerify: { icon: 'bi-folder-check', title: n => `${n} student ${s(n, 'document')} to check`,
    help: 'Students uploaded documents. Open each one and verify or reject it.', action: 'Check documents' },
  deadlinesSoon: { icon: 'bi-alarm', title: n => `Last date to apply is near for ${n} ${s(n, 'drive')}`,
    help: 'Registration closes within 3 days. Remind students who have not applied.', action: 'Remind students' },
  draftDrives: { icon: 'bi-eye-slash', title: n => `${n} ${s(n, 'drive')} students cannot see yet`,
    help: 'Saved as draft. Check the details and press Publish.', action: 'Open and publish' },
  followUps: { icon: 'bi-telephone', title: n => `Follow up with ${n} ${s(n, 'company', 'companies')}`,
    help: 'The follow-up date you set has arrived.', action: 'Open company' },
};

@Component({
  selector: 'pm-todo-card',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article>
      <h3><i class="bi" [class]="'bi ' + copy().icon" aria-hidden="true"></i><span>{{ copy().title(item().count) }}</span></h3>
      <p>{{ copy().help }}</p>
      @if (item().places.length) {
        <ul [attr.aria-label]="copy().title(item().count)">
          @for (p of item().places; track p.link) {
            <li><button type="button" [title]="p.name" [attr.aria-label]="copy().action + ': ' + p.name" (click)="open(p.link)">
              <span class="name">{{ p.name }}</span>
              @if (p.count > 1) { <span class="num">{{ p.count }}</span> }
              <i class="bi bi-chevron-right" aria-hidden="true"></i>
            </button></li>
          }
        </ul>
        @if (item().morePlaces) { <a class="more" [routerLink]="path()" [queryParams]="query()">and {{ item().morePlaces }} more</a> }
      }
      <button type="button" class="act" (click)="open(item().places[0]?.link ?? item().link)">{{ copy().action }} <i class="bi bi-arrow-right" aria-hidden="true"></i></button>
    </article>`,
  styles: [`
    :host { display: block; min-width: 0; padding: .75rem .9rem; }
    article { display: flex; flex-direction: column; height: 100%; }
    h3 { display: flex; gap: .45rem; font-size: .82rem; font-weight: 700; line-height: 1.35; margin: 0 0 .25rem; color: var(--pm-heading, inherit); }
    h3 i { color: var(--bs-secondary-color); font-weight: 400; }
    p { font-size: .73rem; line-height: 1.45; color: var(--bs-secondary-color); margin: 0 0 .5rem; }
    /* about four names, then the list scrolls inside the card; the half-visible fifth shows there is more */
    ul { list-style: none; margin: 0 0 .4rem; padding: 0 .15rem 0 0; max-height: 7.55rem; overflow-y: auto; overscroll-behavior: contain; scrollbar-width: thin; }
    li + li { border-top: 1px solid var(--pm-card-border, #e2e8f0); }
    li button { display: flex; align-items: center; gap: .4rem; width: 100%; border: 0; background: transparent; color: inherit; text-align: left; padding: .28rem .3rem; border-radius: 6px; font-size: .75rem; }
    li button:hover { background: var(--bs-tertiary-bg); }
    .name { flex: 1; min-width: 0; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; line-clamp: 2; overflow: hidden; line-height: 1.35; }
    .num { font-weight: 700; font-variant-numeric: tabular-nums; }
    li i { font-size: .65rem; color: var(--bs-secondary-color); }
    .more { font-size: .73rem; margin-bottom: .4rem; }
    .act { margin-top: auto; align-self: flex-start; border: 0; background: transparent; padding: 0; color: var(--bs-link-color); font-size: .76rem; font-weight: 700; }
    .act:hover { text-decoration: underline; }
    button:focus-visible { outline: 2px solid #2563eb; outline-offset: 1px; }
  `],
})
export class TodoCard {
  private router = inject(Router);
  item = input.required<TodoItem>();
  copy = computed(() => TODO_COPY[this.item().key]
    ?? { icon: 'bi-list-check', title: (n: number) => `${n} ${this.item().label}`, help: '', action: 'Open' });
  path = computed(() => this.item().link.split('?')[0]);
  query = computed(() => Object.fromEntries(new URLSearchParams(this.item().link.split('?')[1] ?? '')));
  /** The server's links carry their query string. */
  open(link: string): void { void this.router.navigateByUrl(link); }
}
