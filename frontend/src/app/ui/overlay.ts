import { Component, input, output, signal, ElementRef, viewChild, HostListener, inject } from '@angular/core';
import { ConfirmStore } from '../core/confirm.store';
import { ToastStore } from '../core/toast.store';
import { I18nService } from '../core/i18n.service';

/** Accessible modal with focus trap and Esc. */
@Component({
  selector: 'rk-modal',
  standalone: true,
  template: `
    <div class="overlay" (click)="onOverlay($event)">
      <div class="modal" [class.wide]="wide()" role="dialog" aria-modal="true"
        [attr.aria-label]="title()" #dialog>
        <div class="modal-head">
          <h3>{{ title() }}</h3>
          <button type="button" class="btn btn-ghost btn-sm" (click)="close.emit()" aria-label="close">✕</button>
        </div>
        <div class="modal-body"><ng-content /></div>
      </div>
    </div>
  `,
})
export class ModalComponent {
  readonly title = input<string>('');
  readonly wide = input<boolean>(false);
  readonly close = output<void>();
  dialog = viewChild<ElementRef>('dialog');

  constructor() {
    setTimeout(() => this.dialog()?.nativeElement.querySelector('input,button,select,textarea')?.focus());
  }

  @HostListener('document:keydown.escape', ['$event'])
  onEsc(e: KeyboardEvent) {
    e.stopPropagation();
    this.close.emit();
  }

  // Focus trap
  @HostListener('document:keydown.tab', ['$event'])
  onTab(e: KeyboardEvent) {
    const root = this.dialog()?.nativeElement as HTMLElement | undefined;
    if (!root) return;
    const focusables = Array.from(root.querySelectorAll<HTMLElement>(
      'button,[href],input,select,textarea,[tabindex]:not([tabindex="-1"])'))
      .filter(el => !(el as HTMLButtonElement).disabled && el.offsetParent !== null);
    if (focusables.length === 0) return;
    const first = focusables[0];
    const last = focusables[focusables.length - 1];
    if (e.shiftKey && document.activeElement === first) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && document.activeElement === last) {
      e.preventDefault();
      first.focus();
    }
  }

  onOverlay(e: Event) {
    if (e.target === e.currentTarget) this.close.emit();
  }
}

/** Side drawer with focus trap and Esc. */
@Component({
  selector: 'rk-drawer',
  standalone: true,
  template: `
    <div class="drawer-overlay" (click)="onOverlay($event)">
      <div class="drawer" role="dialog" aria-modal="true" [attr.aria-label]="title()" #dialog>
        <div class="modal-head">
          <h3>{{ title() }}</h3>
          <button type="button" class="btn btn-ghost btn-sm" (click)="close.emit()" aria-label="close">✕</button>
        </div>
        <div class="modal-body" style="flex:1;overflow:auto"><ng-content /></div>
      </div>
    </div>
  `,
})
export class DrawerComponent {
  readonly title = input<string>('');
  readonly close = output<void>();
  dialog = viewChild<ElementRef>('dialog');

  constructor() {
    setTimeout(() => this.dialog()?.nativeElement.querySelector('input,button,select,textarea')?.focus());
  }

  @HostListener('document:keydown.escape', ['$event'])
  onEsc(e: KeyboardEvent) {
    e.stopPropagation();
    this.close.emit();
  }

  @HostListener('document:keydown.tab', ['$event'])
  onTab(e: KeyboardEvent) {
    const root = this.dialog()?.nativeElement as HTMLElement | undefined;
    if (!root) return;
    const focusables = Array.from(root.querySelectorAll<HTMLElement>(
      'button,[href],input,select,textarea,[tabindex]:not([tabindex="-1"])'))
      .filter(el => !(el as HTMLButtonElement).disabled && el.offsetParent !== null);
    if (focusables.length === 0) return;
    const first = focusables[0];
    const last = focusables[focusables.length - 1];
    if (e.shiftKey && document.activeElement === first) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && document.activeElement === last) {
      e.preventDefault();
      first.focus();
    }
  }

  onOverlay(e: Event) {
    if (e.target === e.currentTarget) this.close.emit();
  }
}

/** Toast stack. */
@Component({
  selector: 'rk-toasts',
  standalone: true,
  template: `
    <div class="toasts" aria-live="polite">
      @for (toast of store.toasts(); track toast.id) {
        <div class="toast" [class.ok]="toast.kind === 'ok'" [class.error]="toast.kind === 'error'"
          [class.info]="toast.kind === 'info'" (click)="store.dismiss(toast.id)" role="status">
          {{ toast.message }}
        </div>
      }
    </div>
  `,
})
export class ToastsComponent {
  store = inject(ToastStore);
}

/** Confirm dialog backed by ConfirmStore. */
@Component({
  selector: 'rk-confirm',
  standalone: true,
  template: `
    @if (store.current(); as req) {
      <div class="overlay">
        <div class="modal" role="alertdialog" aria-modal="true" [attr.aria-label]="req.title">
          <div class="modal-head"><h3>{{ req.title }}</h3></div>
          <div class="modal-body"><p style="margin:0;color:var(--ink-2)">{{ req.message }}</p></div>
          <div class="modal-foot">
            <button type="button" class="btn" (click)="store.answer(false)">{{ i18n.t('common.cancel') }}</button>
            <button type="button" class="btn" [class.btn-danger]="req.danger" (click)="store.answer(true)">
              {{ req.confirmLabel }}</button>
          </div>
        </div>
      </div>
    }
  `,
})
export class ConfirmComponent {
  store = inject(ConfirmStore);
  i18n = inject(I18nService);
}
