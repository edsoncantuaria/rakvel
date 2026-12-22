import { Component, inject, signal, OnInit } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { IconsModule } from '../../ui/icons.module';
import { TableComponent, Column } from '../../ui/table';

@Component({
  selector: 'rk-portal-orders',
  standalone: true,
  imports: [IconsModule, TableComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('portal.orders') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('portal.readonly') }}</p>
        </div>
      </div>
      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <rk-table [columns]="columns" [rows]="orders()" [pageSize]="15" />
      }
    </div>
  `,
})
export class PortalOrdersComponent implements OnInit {

  columns: Column[] = [];

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);

  orders = signal<Record<string, unknown>[]>([]);
  loading = signal(true);

  buildColumns() {
    void this.i18n.lang();
    this.columns = [
      { key: 'number', label: this.i18n.t('order.number'), sortable: true, mono: true },
      { key: 'carrierName', label: this.i18n.t('common.carrier'), sortable: true },
      { key: 'status', label: this.i18n.t('common.status'), sortable: true },
      { key: 'createdAt', label: this.i18n.t('common.date'), sortable: true },
      { key: 'shippedAt', label: this.i18n.t('order.window') },
    ];
  }

  async ngOnInit() {
    this.buildColumns();
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<Record<string, unknown>[]>('/orders'));
      this.orders.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }
}
