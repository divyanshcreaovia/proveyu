import { Component } from '@angular/core';
import { RouterModule } from '@angular/router';
import { PUBLIC_IMAGES } from '../../public-images';

/** "Sign in": choose the college, student or company portal; each has its own login page. */
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [RouterModule],
  templateUrl: './login.html',
  styleUrl: '../portal-choice.scss',
})
export class Login {
  readonly images = PUBLIC_IMAGES;

  /** The soft light on a card follows the pointer (decoration only). */
  spot(e: PointerEvent): void {
    const t = e.currentTarget as HTMLElement, r = t.getBoundingClientRect();
    t.style.setProperty('--mx', `${e.clientX - r.left}px`);
    t.style.setProperty('--my', `${e.clientY - r.top}px`);
  }
}
