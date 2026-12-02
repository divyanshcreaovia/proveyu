import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { parseRolls } from './bulk';

/**
 * The strip above a list for working on many rows: how many are ticked, "select all" across pages, picking by pasted
 * roll numbers, the actions (projected), progress, and what was skipped and why.
 */
@Component({
  selector: 'pm-bulk-bar',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pm-bulk" [class.pm-bulk-on]="count()">
      <div class="d-flex flex-wrap align-items-center gap-2">
        <strong class="small" aria-live="polite">{{ count() }} selected</strong>
        @if (total() > count()) {
          <button type="button" class="btn btn-sm btn-link p-0" [disabled]="!!busy()" (click)="selectAll.emit()">Select all {{ total() }}</button>
        }
        @if (count()) { <button type="button" class="btn btn-sm btn-link p-0 text-body-secondary" (click)="cleared.emit()">Clear</button> }
        @if (rollPaste()) {
          <button type="button" class="btn btn-sm btn-link p-0" [attr.aria-expanded]="pasting()" (click)="pasting.set(!pasting())">
            <i class="bi bi-clipboard-check"></i> Select by roll numbers</button>
        }
        @if (busy()) { <span class="small text-body-secondary"><span class="spinner-border spinner-border-sm me-1"></span>{{ busy() }}</span> }
        <div class="ms-auto d-flex flex-wrap gap-2"><ng-content /></div>
      </div>
      @if (pasting()) {
        <div class="mt-2">
          <textarea class="form-control form-control-sm" rows="3" aria-label="Roll numbers" [(ngModel)]="text"
            placeholder="Paste roll numbers from the company's list or an Excel column (one per line, or comma separated)"></textarea>
          <button type="button" class="btn btn-sm btn-outline-primary mt-2" [disabled]="!text.trim()" (click)="pick()">Select these</button>
        </div>
      }
      @if (skipped().length) {
        <details class="mt-2 small" open>
          <summary class="text-warning-emphasis fw-semibold">{{ skipped().length }} skipped</summary>
          <ul class="pm-bulk-skipped mb-0 mt-1">@for (s of skipped(); track $index) { <li>{{ s }}</li> }</ul>
        </details>
      }
    </div>`,
  styles: [`
    .pm-bulk { border: 1px dashed var(--pm-card-border, #e2e8f0); border-radius: 12px; padding: .55rem .8rem; margin-bottom: .75rem; }
    .pm-bulk-on { border-style: solid; background: var(--pm-card-bg, #fff); box-shadow: var(--pm-card-shadow, 0 4px 16px rgba(0,0,0,.02)); }
    .pm-bulk-skipped { max-height: 9rem; overflow: auto; padding-left: 1.1rem; overflow-wrap: anywhere; }
  `],
})
export class BulkBar {
  count = input(0);
  total = input(0);
  busy = input('');
  skipped = input<string[]>([]);
  rollPaste = input(true);
  selectAll = output<void>();
  cleared = output<void>();
  rolls = output<string[]>();
  pasting = signal(false);
  text = '';

  pick(): void {
    const rolls = parseRolls(this.text);
    if (!rolls.length) return;
    this.rolls.emit(rolls);
    this.text = '';
    this.pasting.set(false);
  }
}
