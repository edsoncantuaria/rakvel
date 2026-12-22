import { Component, inject, signal, OnInit } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { IconsModule } from '../../ui/icons.module';
import { TableComponent, Column } from '../../ui/table';

@Component({
  selector: 'rk-portal-stock',
  standalone: true,
  imports: [IconsModule, TableComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('portal.stock') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('portal.readonly') }}</p>
        </div>
      </div>
      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <rk-table [columns]="columns" [rows]="balances()" [pageSize]="15" />
      }
    </div>
  `,
})
export class PortalStockComponent implements OnInit {

  columns: Column[] = [];

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);

  balances = signal<Record<string, unknown>[]>([]);
  loading = signal(true);

  buildColumns() {
    void this.i18n.lang();
    this.columns = [
      { key: 'sku', label: this.i18n.t('common.sku'), sortable: true },
      { key: 'locationCode', label: this.i18n.t('common.address'), mono: true, sortable: true },
      { key: 'lotCode', label: this.i18n.t('common.lot'), mono: true },
      { key: 'expiryDate', label: this.i18n.t('common.expiry'), mono: true },
      { key: 'qty', label: this.i18n.t('common.qty'), numeric: true, sortable: true },
      { key: 'status', label: this.i18n.t('common.status'), sortable: true },
    ];
  }

  async ngOnInit() {
    this.buildColumns();
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<Record<string, unknown>[]>('/stock'));
      this.balances.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }
}
