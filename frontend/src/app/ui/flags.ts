import { Component, input } from '@angular/core';
import { LANGS, Lang } from '../core/i18n.dictionaries';
import { output } from '@angular/core';

/**
 * Inline SVG flags (own drawing, no emoji, no CDN):
 * EN = US flag simplified; PT = Brazil; ES = Spain.
 */
@Component({
  selector: 'rk-flag',
  standalone: true,
  template: `
    @switch (lang()) {
      @case ('pt') {
        <svg [attr.width]="size()" [attr.height]="size() * 0.7" viewBox="0 0 20 14" role="img" aria-label="Português (Brasil)">
          <rect width="20" height="14" fill="#1E7A46"/>
          <polygon points="10,1.6 18.4,7 10,12.4 1.6,7" fill="#F2C230"/>
          <circle cx="10" cy="7" r="3.1" fill="#1D4270"/>
          <path d="M7.2 6.2a3.1 3.1 0 0 1 5.6 1.4" fill="none" stroke="#F6F5F2" stroke-width="0.5"/>
        </svg>
      }
      @case ('es') {
        <svg [attr.width]="size()" [attr.height]="size() * 0.7" viewBox="0 0 20 14" role="img" aria-label="Español">
          <rect width="20" height="14" fill="#C4402C"/>
          <rect y="4" width="20" height="6" fill="#F2C230"/>
        </svg>
      }
      @default {
        <svg [attr.width]="size()" [attr.height]="size() * 0.7" viewBox="0 0 20 14" role="img" aria-label="English">
          <rect width="20" height="14" fill="#1D4270"/>
          <path d="M0 0l20 14M20 0L0 14" stroke="#F6F5F2" stroke-width="2.4"/>
          <path d="M0 0l20 14M20 0L0 14" stroke="#A1301F" stroke-width="1"/>
          <path d="M10 0v14M0 7h20" stroke="#F6F5F2" stroke-width="3.4"/>
          <path d="M10 0v14M0 7h20" stroke="#A1301F" stroke-width="1.8"/>
        </svg>
      }
    }
  `,
})
export class FlagComponent {
  readonly lang = input<Lang>('en');
  readonly size = input<number>(18);
}

/** Language picker with flags. */
@Component({
  selector: 'rk-lang-picker',
  standalone: true,
  imports: [FlagComponent],
  template: `
    <div class="menu-anchor">
      @for (l of langs; track l.id) {
        <button type="button" class="flag-btn" [class.on]="current() === l.id"
          (click)="choose.emit(l.id)" [attr.aria-label]="l.label" [title]="l.label">
          <rk-flag [lang]="l.id" [size]="20" />
        </button>
      }
    </div>
  `,
  styles: [`
    :host { display: inline-flex; }
    .flag-btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      padding: 5px;
      background: transparent;
      border: 1px solid transparent;
      border-radius: var(--r-1);
      cursor: pointer;
      opacity: 0.55;
      transition: opacity var(--t-fast) var(--ease), border-color var(--t-fast) var(--ease);
    }
    .flag-btn:hover { opacity: 0.9; }
    .flag-btn.on { opacity: 1; border-color: var(--line); background: var(--surface-hi); }
  `],
})
export class LangPickerComponent {
  readonly langs = LANGS;
  readonly current = input<Lang>('en');
  readonly choose = output<Lang>();
}
