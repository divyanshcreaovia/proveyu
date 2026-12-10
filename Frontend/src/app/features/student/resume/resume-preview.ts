import { ChangeDetectionStrategy, Component, DestroyRef, ElementRef, ViewEncapsulation, computed, effect, inject, input, output, signal, viewChild } from '@angular/core';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { documentHtml, Laid, layoutResume } from './engine/paginate';
import { ResumeData, ResumeTheme, TemplateKey } from './resume.models';

export interface LaidResume { laid: Laid; html: string; }

/**
 * Live A4 preview. The resume is measured and split into pages in the browser (engine/paginate.ts); the very same pages are what the
 * server turns into the PDF, so what you see here is what is printed. It lives in its own shadow root, so the site's styles cannot change it.
 */
@Component({
  selector: 'pm-resume-preview',
  changeDetection: ChangeDetectionStrategy.OnPush,
  encapsulation: ViewEncapsulation.ShadowDom,
  styles: `
    :host { display: block; }
    .wrap { background: #e5e7eb; padding: 14px; border-radius: 12px; min-height: 200px; }
    .pages { width: 210mm; margin: 0 auto; }
    .pages .rs-page { box-shadow: 0 2px 10px rgba(15, 23, 42, .22); margin: 0 0 14px; }
    .probe { position: absolute; left: -10000px; top: 0; width: 210mm; visibility: hidden; pointer-events: none; }
    .count { font: 12px/1.4 system-ui, sans-serif; color: #475569; text-align: center; margin-top: 6px; }
    .warn { font: 12px/1.4 system-ui, sans-serif; background: #fef3c7; color: #92400e; border-radius: 8px; padding: 6px 10px; margin-bottom: 10px; }
  `,
  template: `
    <div class="wrap" #wrap>
      @if (laid()?.sideOverflow) { <div class="warn">The side column is longer than a page. Move something out of it or remove a line.</div> }
      @if (laid()?.tooTall) { <div class="warn">One entry is taller than a page and is cut off. Shorten it.</div> }
      <div class="pages" [style.zoom]="zoom()" [innerHTML]="html()"></div>
      @if (laid(); as l) { <div class="count">{{ l.pages.length }} {{ l.pages.length === 1 ? 'page' : 'pages' }} · A4</div> }
    </div>
    <div class="probe" #probe aria-hidden="true"></div>`,
})
export class ResumePreview {
  data = input.required<ResumeData>();
  theme = input.required<ResumeTheme>();
  template = input.required<TemplateKey>();
  /** Bumped by the editor after every change: the data object is edited in place. */
  rev = input(0);
  laidOut = output<LaidResume>();

  private sanitizer = inject(DomSanitizer);
  private probe = viewChild.required<ElementRef<HTMLElement>>('probe');
  private wrap = viewChild.required<ElementRef<HTMLElement>>('wrap');

  laid = signal<Laid | null>(null);
  private width = signal(800);
  private seq = 0;
  private timer: ReturnType<typeof setTimeout> | null = null;

  html = computed<SafeHtml>(() => {
    const l = this.laid();
    return this.sanitizer.bypassSecurityTrustHtml(l ? `<style>${l.css}</style>${l.pages.join('')}` : '');
  });
  /** The page is 210mm (793.7px) wide; it shrinks to fit narrow screens, never grows. */
  zoom = computed(() => Math.min(1, Math.max(0.3, (this.width() - 28) / 793.7)));

  constructor() {
    effect(() => {
      this.data(); this.theme(); this.template(); this.rev();
      if (this.timer) clearTimeout(this.timer);
      this.timer = setTimeout(() => void this.layout(), 120);
    });
    effect(onCleanup => {
      const el = this.wrap().nativeElement;
      const ro = new ResizeObserver(() => this.width.set(el.clientWidth));
      ro.observe(el);
      this.width.set(el.clientWidth);
      onCleanup(() => ro.disconnect());
    });
    inject(DestroyRef).onDestroy(() => { if (this.timer) clearTimeout(this.timer); this.seq++; });
  }

  private async layout(): Promise<void> {
    const mine = ++this.seq;
    const laid = await layoutResume(this.probe().nativeElement, this.data(), this.theme(), this.template());
    if (mine !== this.seq) return; // a newer change arrived while measuring
    this.laid.set(laid);
    this.laidOut.emit({ laid, html: documentHtml(laid) });
  }
}
