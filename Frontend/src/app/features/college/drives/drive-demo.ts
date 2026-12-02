import { ChangeDetectionStrategy, Component, ElementRef, signal, viewChild } from '@angular/core';
import { Modal } from '../../../shared/ui/modal';
import { DEMO_CHAPTERS, DEMO_VIDEO, DemoChapter } from './drive-demo-chapters';

/**
 * "Watch demo": a screen recording of one drive run from creation to completion, on a made-up college. The file is
 * already encoded 1.5x faster than it was recorded, so it plays at normal speed; each step can be jumped to. The video is only fetched when opened.
 */
@Component({
  selector: 'pm-drive-demo',
  imports: [Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button type="button" class="btn btn-sm btn-outline-primary" (click)="show()"><i class="bi bi-play-circle"></i> Watch demo</button>
    <pm-modal [open]="open()" size="xl" title="How to run a drive, from start to finish" (closed)="close()">
      <!-- built only while open: a closed dialog's content would otherwise still exist and download the video -->
      @if (!open()) {
      } @else if (failed()) {
        <div class="alert alert-warning small mb-0" role="alert">The demo video could not be loaded. Check your connection and open it again.</div>
      } @else {
        <video #player class="pm-demo-video" [src]="src" controls autoplay muted playsinline preload="metadata"
          (loadedmetadata)="applySpeed()" (play)="applySpeed()" (timeupdate)="track()" (error)="failed.set(true)"
          aria-label="Screen recording showing every step of a placement drive, with captions"></video>
      }
      <div class="pm-demo-foot">
      <ol class="pm-demo-steps" aria-label="Jump to a step">
        @for (c of chapters; track c.title; let i = $index) {
          <li [class.done]="i < current()" [class.now]="current() === i">
            <button type="button" [title]="c.title" [attr.aria-label]="(i + 1) + '. ' + c.title" [attr.aria-current]="current() === i ? 'step' : null" (click)="jump(c)">
              <span class="pm-demo-dot">@if (i < current()) { <i class="bi bi-check2" aria-hidden="true"></i> } @else { {{ i + 1 }} }</span>
              <span class="pm-demo-label">{{ c.short }}</span>
            </button>
          </li>
        }
      </ol>
        <div class="pm-demo-speed" role="group" aria-label="Playback speed">
          @for (s of speeds; track s) {
            <button type="button" [class.on]="speed() === s" [attr.aria-pressed]="speed() === s" (click)="setSpeed(s)">{{ s }}x</button>
          }
        </div>
      </div>
    </pm-modal>`,
  styles: [`
    /* A wide dialog: the picture gets all the height the screen has, and the steps and speed share one line under it. */
    :host ::ng-deep .pm-modal.pm-modal-xl { width: min(1400px, 96vw); border-radius: 18px; }
    /* object-view-box adds an empty strip under the 1280x720 picture itself (1280x810 in all). The browser draws its controls
       there at any screen size, so they never cover the captions. */
    .pm-demo-video { display: block; width: 100%; height: min(calc((min(1400px, 96vw) - 2.5rem) * .633), calc(100vh - 224px)); min-height: 200px;
      object-view-box: inset(0 0 -90px 0); object-fit: contain; background: #0f172a; border-radius: 14px; box-shadow: 0 10px 30px -12px rgba(15, 23, 42, .45); }
    .pm-demo-foot { display: flex; align-items: center; gap: .75rem; margin-top: .7rem; }
    .pm-demo-speed { display: flex; flex-shrink: 0; gap: .1rem; padding: .2rem; border-radius: 999px; background: var(--bs-tertiary-bg); font-size: .78rem; }
    .pm-demo-speed button { border: 0; background: transparent; color: inherit; font-weight: 700; padding: .25rem .6rem; border-radius: 999px; }
    .pm-demo-speed button.on { background: var(--pm-demo-accent, #0b2a6b); color: #fff; }
    /* one row, a line joining the numbers; on a phone the row scrolls sideways inside the dialog */
    .pm-demo-steps { display: flex; flex: 1; min-width: 0; list-style: none; margin: 0; padding: .1rem 0 .15rem; overflow-x: auto; }
    .pm-demo-steps li { position: relative; flex: 1 0 5rem; min-width: 0; }
    .pm-demo-steps li + li::before { content: ''; position: absolute; top: 1.2rem; right: calc(50% + 1.15rem); left: calc(-50% + 1.15rem); height: 2px; background: var(--bs-border-color); }
    .pm-demo-steps li.done::before, .pm-demo-steps li.now::before { background: #16a34a; }
    .pm-demo-steps button { display: flex; flex-direction: column; align-items: center; gap: .3rem; width: 100%; border: 0; background: transparent; color: var(--bs-secondary-color);
      padding: .35rem .15rem; border-radius: 10px; font-size: .76rem; font-weight: 600; }
    .pm-demo-steps button:hover { background: var(--bs-tertiary-bg); color: var(--bs-body-color); }
    .pm-demo-steps button:focus-visible, .pm-demo-speed button:focus-visible { outline: 2px solid #2563eb; outline-offset: -2px; }
    .pm-demo-dot { display: grid; place-items: center; width: 1.7rem; height: 1.7rem; border-radius: 50%; border: 2px solid var(--bs-border-color); background: var(--bs-body-bg); font-size: .75rem; }
    .pm-demo-label { white-space: nowrap; }
    li.done .pm-demo-dot { border-color: #16a34a; background: #16a34a; color: #fff; }
    li.now button { color: var(--bs-body-color); }
    li.now .pm-demo-dot { border-color: var(--pm-demo-accent, #0b2a6b); background: var(--pm-demo-accent, #0b2a6b); color: #fff; box-shadow: 0 0 0 4px rgba(37, 99, 235, .18); }
    :host-context([data-bs-theme=dark]) { --pm-demo-accent: #3b82f6; }
    @media (max-width: 767.98px) { .pm-demo-video { height: calc((96vw - 2.5rem) * .633); } .pm-demo-foot { flex-direction: column-reverse; align-items: stretch; gap: .5rem; } .pm-demo-speed { align-self: flex-end; } }
  `],
})
export class DriveDemo {
  readonly src = DEMO_VIDEO;
  readonly chapters = DEMO_CHAPTERS;
  readonly speeds = [1, 1.5, 2];
  open = signal(false);
  failed = signal(false);
  speed = signal(1);
  current = signal(0);
  private player = viewChild<ElementRef<HTMLVideoElement>>('player');

  show(): void { this.failed.set(false); this.current.set(0); this.open.set(true); }
  close(): void {
    this.player()?.nativeElement.pause();
    this.open.set(false);
  }
  setSpeed(s: number): void { this.speed.set(s); this.applySpeed(); }

  applySpeed(): void {
    const v = this.player()?.nativeElement;
    if (v) v.playbackRate = this.speed();
  }
  jump(c: DemoChapter): void {
    const v = this.player()?.nativeElement;
    if (!v) return;
    v.currentTime = c.at;
    void v.play()?.catch(() => undefined);
  }
  track(): void {
    const t = this.player()?.nativeElement.currentTime ?? 0;
    this.current.set(chapterAt(this.chapters, t));
  }
}

/** Which step is on screen at this second of the video. */
export function chapterAt(chapters: DemoChapter[], seconds: number): number {
  let found = 0;
  chapters.forEach((c, i) => { if (seconds >= c.at - 0.25) found = i; });
  return found;
}
