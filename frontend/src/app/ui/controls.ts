import { Component, input, model, output, signal, forwardRef, effect } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

/** Custom switch (no native input). */
@Component({
  selector: 'rk-switch',
  standalone: true,
  template: `
    <button type="button" class="switch" [class.on]="value()"
      role="switch" [attr.aria-checked]="value()"
      [attr.aria-label]="aria() || null"
      (click)="toggle()" [disabled]="disabled">
    </button>
  `,
  styles: [`:host { display: inline-flex; }`],
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => SwitchComponent), multi: true }],
})
export class SwitchComponent implements ControlValueAccessor {
  readonly aria = input<string>('');
  value = model<boolean>(false);
  disabled = false;
  private onChange: (v: boolean) => void = () => {};
  private onTouched: () => void = () => {};

  toggle() {
    if (this.disabled) return;
    this.value.set(!this.value());
    this.onChange(this.value());
    this.onTouched();
  }

  writeValue(v: boolean): void { this.value.set(!!v); }
  registerOnChange(fn: (v: boolean) => void): void { this.onChange = fn; }
  registerOnTouched(fn: () => void): void { this.onTouched = fn; }
  setDisabledState(isDisabled: boolean): void { this.disabled = isDisabled; }
}

/** Custom checkbox. */
@Component({
  selector: 'rk-check',
  standalone: true,
  template: `
    <button type="button" class="check" [class.on]="value()"
      role="checkbox" [attr.aria-checked]="value()"
      [attr.aria-label]="aria() || null"
      (click)="toggle()" [disabled]="disabled">
      @if (value()) {
        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="3" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M20 6 9 17l-5-5"/>
        </svg>
      }
    </button>
  `,
  styles: [`:host { display: inline-flex; }`],
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => CheckComponent), multi: true }],
})
export class CheckComponent implements ControlValueAccessor {
  readonly aria = input<string>('');
  value = model<boolean>(false);
  disabled = false;
  private onChange: (v: boolean) => void = () => {};
  private onTouched: () => void = () => {};

  toggle() {
    if (this.disabled) return;
    this.value.set(!this.value());
    this.onChange(this.value());
    this.onTouched();
  }

  writeValue(v: boolean): void { this.value.set(!!v); }
  registerOnChange(fn: (v: boolean) => void): void { this.onChange = fn; }
  registerOnTouched(fn: () => void): void { this.onTouched = fn; }
  setDisabledState(isDisabled: boolean): void { this.disabled = isDisabled; }
}

/** Custom radio option. */
@Component({
  selector: 'rk-radio',
  standalone: true,
  template: `
    <button type="button" class="radio" [class.on]="checked()"
      role="radio" [attr.aria-checked]="checked()"
      [attr.aria-label]="aria() || null"
      (click)="pick()" [disabled]="disabled()" [attr.aria-label]="aria() || null">
    </button>
  `,
  styles: [`:host { display: inline-flex; }`],
})
export class RadioComponent {
  readonly aria = input<string>('');
  readonly checked = input<boolean>(false);
  readonly disabled = input<boolean>(false);
  readonly picked = output<void>();

  pick() {
    if (!this.disabled()) this.picked.emit();
  }
}

/** Numeric field with step buttons. */
@Component({
  selector: 'rk-number',
  standalone: true,
  template: `
    <span class="stepper">
      <button type="button" (click)="step(-1)" [disabled]="disabled || value() <= min()"
        aria-label="decrease" tabindex="-1">&minus;</button>
      <input type="text" inputmode="decimal" class="mono"
        [value]="text()" (input)="onInput($event)" (focus)="onFocus()"
        (blur)="onBlur()" [disabled]="disabled"
        [attr.aria-label]="aria() || null" />
      <button type="button" (click)="step(1)" [disabled]="disabled || value() >= max()"
        aria-label="increase" tabindex="-1">+</button>
    </span>
  `,
  styles: [`:host { display: inline-flex; }`],
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => NumberFieldComponent), multi: true }],
})
export class NumberFieldComponent implements ControlValueAccessor {
  readonly aria = input<string>('');
  readonly min = input<number>(0);
  readonly max = input<number>(999999);
  readonly stepValue = input<number>(1);
  readonly decimals = input<number>(0);
  value = model<number>(0);
  disabled = false;
  focused = signal(false);
  text = signal('0');
  private onChange: (v: number) => void = () => {};
  private onTouched: () => void = () => {};

  constructor() {
    // Keep free typing untouched while focused; format only when the field is not being edited.
    effect(() => {
      const v = this.value();
      if (!this.focused()) {
        this.text.set(this.format(v));
      }
    });
  }

  format(v: number): string {
    return this.decimals() > 0 ? v.toFixed(this.decimals()) : String(v);
  }

  display(): string {
    return this.text();
  }

  onFocus() {
    this.focused.set(true);
  }

  step(dir: number) {
    const next = Math.min(this.max(), Math.max(this.min(), this.value() + dir * this.stepValue()));
    this.value.set(next);
    this.text.set(this.format(next));
    this.onChange(next);
    this.onTouched();
  }

  onInput(e: Event) {
    const raw = (e.target as HTMLInputElement).value;
    this.text.set(raw);
    const parsed = parseFloat(raw.replace(',', '.'));
    const value = isNaN(parsed) ? this.min() : Math.min(this.max(), Math.max(this.min(), parsed));
    this.value.set(value);
    this.onChange(value);
    this.onTouched();
  }

  onBlur() {
    this.focused.set(false);
    this.text.set(this.format(this.value()));
    this.onTouched();
  }

  writeValue(v: number | null): void {
    const next = v ?? 0;
    this.value.set(next);
    this.text.set(this.format(next));
  }
  registerOnChange(fn: (v: number) => void): void { this.onChange = fn; }
  registerOnTouched(fn: () => void): void { this.onTouched = fn; }
  setDisabledState(isDisabled: boolean): void { this.disabled = isDisabled; }
}
