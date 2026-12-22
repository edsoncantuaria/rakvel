import { Component, input } from '@angular/core';

/**
 * Rakvel brand mark: pallet-rack frame — two steel uprights and three
 * orange beams, one highlighted position. Used in logo, favicon, landing.
 */
@Component({
  selector: 'rk-mark',
  standalone: true,
  template: `
    <svg [attr.width]="size()" [attr.height]="size()" viewBox="0 0 32 32" role="img" aria-label="Rakvel">
      <!-- uprights (steel blue) -->
      <rect x="2" y="1" width="4.5" height="30" rx="1" fill="#1D4270"/>
      <rect x="25.5" y="1" width="4.5" height="30" rx="1" fill="#1D4270"/>
      <!-- beams (orange) -->
      <rect x="6.5" y="3" width="19" height="3" rx="1" fill="#D2561A"/>
      <rect x="6.5" y="14.5" width="19" height="3" rx="1" fill="#D2561A"/>
      <rect x="6.5" y="26" width="19" height="3" rx="1" fill="#D2561A"/>
      <!-- highlighted pallet position (tag yellow) on middle level -->
      <rect x="9" y="9.5" width="9" height="4" rx="1" fill="#F2C230"/>
    </svg>
  `,
})
export class MarkComponent {
  readonly size = input<number>(28);
}
