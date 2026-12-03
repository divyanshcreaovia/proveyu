import { Component } from '@angular/core';
import { RouterModule } from '@angular/router';

/** "Get started": choose the college or the student portal. Companies join a drive by invitation. */
@Component({
  selector: 'app-select-role',
  standalone: true,
  imports: [RouterModule],
  templateUrl: './select-role.html',
  styleUrl: '../portal-choice.scss',
})
export class SelectRole {
  /** Spotlight follows the pointer over a card. */
  spot(e: PointerEvent): void {
    const el = e.currentTarget as HTMLElement, r = el.getBoundingClientRect();
    el.style.setProperty('--mx', (e.clientX - r.left) + 'px'); el.style.setProperty('--my', (e.clientY - r.top) + 'px');
  }
}
