import { Component, computed, inject, input, output, signal } from '@angular/core';

import { I18nService } from '../core/i18n.service';

export interface Column {
  key: string;
  label: string;
  numeric?: boolean;
  mono?: boolean;
  sortable?: boolean;
  width?: string;
}

/**
 * Table with client-side sorting and pagination.
 * Rows are rendered by the host page through content projection? No —
 * this component renders primitive cells; rich rows use the `row` slot API:
 * host supplies [rows] and a template via rkTableRow directive is overkill —
 * we render cells from `fields(row)` mapping. Rich content pages build their
 * own table markup with the shared CSS classes instead.
 */
@Component({
  selector: 'rk-table',
  standalone: true,
  
  template: `
    <div class="table-wrap">
      <table class="rk">
        <thead>
          <tr>
            @for (col of columns(); track col.key) {
              <th [class.sortable]="col.sortable" [class.num]="col.numeric"
                [style.width]="col.width"
                (click)="col.sortable && toggleSort(col.key)"
                [attr.aria-sort]="sortKey() === col.key ? (sortDir() === 'asc' ? 'ascending' : 'descending') : null">
                {{ col.label }}
                @if (sortKey() === col.key) {
                  <span aria-hidden="true">{{ sortDir() === 'asc' ? '↑' : '↓' }}</span>
                }
              </th>
            }
          </tr>
        </thead>
        <tbody>
          @for (row of paged(); track rowKey($index, row)) {
            <tr (click)="rowClick.emit(row)" [class.active-row]="isSelected(row)"
              style="cursor:pointer">
              @for (col of columns(); track col.key) {
                <td [class.num]="col.numeric" [class.mono]="col.mono || col.key === 'code'">
                  {{ render(row, col) }}
                </td>
              }
            </tr>
          } @empty {
            <tr><td [attr.colspan]="columns().length">
              <div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('common.emptyCta') }}</div>
            </td></tr>
          }
        </tbody>
      </table>
      @if (filtered().length > pageSize()) {
        <div class="pager">
          <button type="button" class="btn btn-ghost btn-sm" (click)="page.set(page() - 1)"
            [disabled]="page() === 0">{{ i18n.t('common.prev') }}</button>
          {{ i18n.t('common.page') }} {{ page() + 1 }} {{ i18n.t('common.of') }} {{ totalPages() }}
          <button type="button" class="btn btn-ghost btn-sm" (click)="page.set(page() + 1)"
            [disabled]="page() >= totalPages() - 1">{{ i18n.t('common.next') }}</button>
        </div>
      }
    </div>
  `,
})
export class TableComponent {
  readonly columns = input.required<Column[]>();
  readonly rows = input<Record<string, unknown>[]>([]);
  readonly pageSize = input<number>(12);
  readonly selectedKey = input<string>('');
  readonly selectedKeyField = input<string>('id');
  readonly rowClick = output<Record<string, unknown>>();
  readonly rowKeyField = input<string>('id');

  sortKey = signal<string>('');
  sortDir = signal<'asc' | 'desc'>('asc');
  page = signal(0);

  i18n = inject(I18nService);

  totalPages = computed(() => Math.max(1, Math.ceil(this.filtered().length / this.pageSize())));

  filtered = computed(() => {
    void this.sortKey();
    void this.sortDir();
    const rows = this.rows() as Record<string, unknown>[];
    if (!this.sortKey()) return rows;
    const key = this.sortKey();
    const dir = this.sortDir() === 'asc' ? 1 : -1;
    return [...rows].sort((a, b) => {
      const va = a[key];
      const vb = b[key];
      if (typeof va === 'number' && typeof vb === 'number') return (va - vb) * dir;
      return String(va ?? '').localeCompare(String(vb ?? '')) * dir;
    });
  });

  paged = computed(() => {
    const start = this.page() * this.pageSize();
    return this.filtered().slice(start, start + this.pageSize());
  });

  isSelected(row: Record<string, unknown>): boolean {
    return !!this.selectedKey() && this.selectedKey() === String(row[this.selectedKeyField()]);
  }

  toggleSort(key: string) {
    if (this.sortKey() === key) {
      this.sortDir.set(this.sortDir() === 'asc' ? 'desc' : 'asc');
    } else {
      this.sortKey.set(key);
      this.sortDir.set('asc');
    }
  }

  rowKey(_index: number, row: Record<string, unknown>): string {
    return String(row[this.rowKeyField()] ?? Math.random());
  }

  render(row: Record<string, unknown>, col: Column): string {
    const value = row[col.key];
    if (value === null || value === undefined || value === '') return '—';
    if (typeof value === 'boolean') return value ? '✓' : '—';
    return String(value);
  }
}
