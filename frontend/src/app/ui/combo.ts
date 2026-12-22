import { Component, input, model, output, signal, computed, ElementRef, viewChild, HostListener, forwardRef } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

export interface ComboOption {
  value: string;
  label: string;
  detail?: string;
}

/**
 * Combobox with search and full keyboard support.
 * Arrow keys navigate, Enter selects, Esc closes, typing filters.
 */
@Component({
  selector: 'rk-combo',
  standalone: true,
  template: `
    <div class="combo">
      <button type="button" class="combo-box" (click)="open.set(!open())"
        [attr.aria-expanded]="open()" aria-haspopup="listbox"
        [attr.aria-label]="aria() || null" [disabled]="disabled">
        <span style="display:flex;justify-content:space-between;gap:8px;align-items:center;width:100%">
          <span [style.color]="value() ? 'inherit' : 'var(--ink-3)'">{{ currentLabel() || placeholder() }}</span>
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            stroke-width="2" aria-hidden="true"><path d="m6 9 6 6 6-6"/></svg>
        </span>
      </button>
      @if (open()) {
        <div class="combo-panel" role="listbox">
          <input class="input" style="margin:8px;width:calc(100% - 16px)" [value]="query()"
            (input)="onQuery($event)" #searchInput placeholder="{{ placeholder() }}"
            aria-label="filter" />
          @for (option of filtered(); track option.value; let i = $index) {
            <div class="combo-item" role="option" [class.active]="i === active()"
              [class.selected]="option.value === value()"
              (mouseenter)="active.set(i)" (click)="pick(option)">
              <span>{{ option.label }}</span>
              @if (option.detail) { <span class="combo-detail">{{ option.detail }}</span> }
            </div>
          } @empty {
            <div class="combo-empty">{{ emptyText() }}</div>
          }
        </div>
      }
    </div>
  `,
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => ComboComponent), multi: true }],
})
export class ComboComponent implements ControlValueAccessor {
  readonly options = input<ComboOption[]>([]);
  readonly placeholder = input<string>('');
  readonly aria = input<string>('');
  readonly emptyText = input<string>('No options');
  readonly disabled = false;
  readonly value = model<string>('');
  readonly change = output<string>();

  open = signal(false);
  query = signal('');
  active = signal(0);
  searchInput = viewChild<ElementRef<HTMLInputElement>>('searchInput');

  filtered = computed(() => {
    const q = this.query().toLowerCase();
    const list = this.options();
    if (!q) return list;
    return list.filter(o => o.label.toLowerCase().includes(q)
      || (o.detail ?? '').toLowerCase().includes(q)
      || o.value.toLowerCase().includes(q));
  });

  currentLabel = computed(() => this.options().find(o => o.value === this.value())?.label ?? '');

  private onChange: (v: string) => void = () => {};
  private onTouched: () => void = () => {};

  @HostListener('document:click', ['$event'])
  onDocClick(e: Event) {
    if (!(e.target as HTMLElement).closest('.combo')) {
      this.open.set(false);
    }
  }

  onQuery(e: Event) {
    this.query.set((e.target as HTMLInputElement).value);
    this.active.set(0);
  }

  pick(option: ComboOption) {
    this.value.set(option.value);
    this.onChange(option.value);
    this.change.emit(option.value);
    this.open.set(false);
    this.query.set('');
  }

  @HostListener('keydown', ['$event'])
  onKey(e: KeyboardEvent) {
    if (!this.open()) {
      if (e.key === 'Enter' || e.key === 'ArrowDown') {
        e.preventDefault();
        this.open.set(true);
        setTimeout(() => this.searchInput()?.nativeElement.focus());
      }
      return;
    }
    if (e.key === 'Escape') {
      e.stopPropagation();
      this.open.set(false);
    } else if (e.key === 'ArrowDown') {
      e.preventDefault();
      this.active.set(Math.min(this.active() + 1, this.filtered().length - 1));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      this.active.set(Math.max(this.active() - 1, 0));
    } else if (e.key === 'Enter') {
      e.preventDefault();
      const option = this.filtered()[this.active()];
      if (option) this.pick(option);
    }
  }

  writeValue(v: string): void { this.value.set(v ?? ''); }
  registerOnChange(fn: (v: string) => void): void { this.onChange = fn; }
  registerOnTouched(fn: () => void): void { this.onTouched = fn; }
  setDisabledState(isDisabled: boolean): void { void isDisabled; }
}
