import { Component, input, model, output, signal, computed, ElementRef, viewChild, HostListener, inject } from '@angular/core';
import { I18nService } from '../core/i18n.service';

const DOW_KEYS = ['dow1', 'dow2', 'dow3', 'dow4', 'dow5', 'dow6', 'dow7'];

/**
 * Custom calendar (single date or range). No native date input.
 * value() = 'yyyy-MM-dd'; range mode fills value2() as the second bound.
 */
@Component({
  selector: 'rk-calendar',
  standalone: true,
  template: `
    <div class="cal" role="grid" [attr.aria-label]="aria()">
      <div class="cal-head">
        <button type="button" class="btn btn-ghost btn-sm" (click)="move(-1)" aria-label="previous month">&lsaquo;</button>
        <span>{{ monthLabel() }}</span>
        <button type="button" class="btn btn-ghost btn-sm" (click)="move(1)" aria-label="next month">&rsaquo;</button>
      </div>
      <div class="cal-grid">
        @for (d of dowLabels(); track $index) { <span class="cal-dow">{{ d }}</span> }
        @for (cell of cells(); track cell.iso) {
          <button type="button" class="cal-day"
            [class.muted]="!cell.inMonth"
            [class.selected]="cell.iso === value() || (range() && cell.iso === value2())"
            [class.in-range]="range() && inRange(cell.iso)"
            [class.today]="cell.iso === todayIso()"
            (click)="onPick(cell.iso)"
            [attr.aria-label]="cell.iso">{{ cell.day }}</button>
        }
      </div>
      @if (range()) {
        <div class="tiny muted" style="margin-top:8px">
          {{ bound1() }} → {{ bound2() || '…' }}
        </div>
      }
    </div>
  `,
})
export class CalendarComponent {
  readonly aria = input<string>('calendar');
  readonly range = input<boolean>(false);
  readonly value = model<string>('');
  readonly value2 = model<string>('');
  readonly pick = output<string>();

  view = signal<{ year: number; month: number }>(this.currentMonth());

  constructor(private i18n: I18nService) {}

  monthNames = computed(() => {
    void this.i18n.lang();
    const locale = this.i18n.lang() === 'pt' ? 'pt-BR' : this.i18n.lang() === 'es' ? 'es' : 'en-US';
    return Array.from({ length: 12 }, (_, i) =>
      new Intl.DateTimeFormat(locale, { month: 'long' }).format(new Date(2026, i, 1)));
  });

  dowLabels = computed(() => {
    void this.i18n.lang();
    const locale = this.i18n.lang() === 'pt' ? 'pt-BR' : this.i18n.lang() === 'es' ? 'es' : 'en-US';
    // Monday-first week
    return [1, 2, 3, 4, 5, 6, 0].map(d =>
      new Intl.DateTimeFormat(locale, { weekday: 'narrow' }).format(new Date(2026, 8, 6 + d)));
  });

  monthLabel = computed(() => {
    const view = this.view();
    void this.monthNames();
    return this.monthNames()[view.month] + ' ' + view.year;
  });

  bound1 = computed(() => this.value() || '—');
  bound2 = computed(() => this.value2() || '—');

  todayIso = computed(() => toIso(new Date()));

  cells = computed(() => {
    const { year, month } = this.view();
    const first = new Date(year, month, 1);
    // Monday-first offset
    const offset = (first.getDay() + 6) % 7;
    const cells: { iso: string; day: number; inMonth: boolean }[] = [];
    const start = new Date(year, month, 1 - offset);
    for (let i = 0; i < 42; i++) {
      const d = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
      cells.push({ iso: toIso(d), day: d.getDate(), inMonth: d.getMonth() === month });
    }
    return cells;
  });

  inRange(iso: string): boolean {
    const a = this.value();
    const b = this.value2();
    if (!a || !b) return false;
    const [lo, hi] = a <= b ? [a, b] : [b, a];
    return iso >= lo && iso <= hi;
  }

  move(delta: number) {
    const view = this.view();
    const month = view.month + delta;
    this.view.set({
      year: view.year + Math.floor(month / 12),
      month: ((month % 12) + 12) % 12,
    });
  }

  onPick(iso: string) {
    this.pickInternal(iso);
  }

  private pickInternal(iso: string) {
    if (!this.range()) {
      this.value.set(iso);
      this.value2.set('');
      this.pick.emit(iso);
      return;
    }
    if (!this.value() || (this.value() && this.value2())) {
      this.value.set(iso);
      this.value2.set('');
    } else if (iso >= this.value()) {
      this.value2.set(iso);
      this.pick.emit(iso);
    } else {
      this.value2.set(this.value());
      this.value.set(iso);
      this.pick.emit(this.value2());
    }
  }

  private currentMonth() {
    const now = new Date();
    return { year: now.getFullYear(), month: now.getMonth() };
  }
}

export function toIso(d: Date): string {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}
