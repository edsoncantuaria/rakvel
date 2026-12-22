import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { IconsModule } from '../../ui/icons.module';
import { TableComponent, Column } from '../../ui/table';

interface PortalInvoice {
  number: string;
  periodStart: string;
  periodEnd: string;
  total: number;
  paidTotal: number;
  outstanding: number;
  lines: { service: string; description: string; calcDetail: string; amount: number }[];
}

@Component({
  selector: 'rk-portal-invoices',
  standalone: true,
  imports: [DecimalPipe, IconsModule, TableComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('portal.invoices') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.billSub') }}</p>
        </div>
      </div>
      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <rk-table [columns]="columns" [rows]="tableRows()" [pageSize]="15" (rowClick)="openDetail($event)" />
      }

      @if (detail(); as invoice) {
        <div class="overlay" (click)="detail.set(null)">
          <div class="modal" role="dialog" aria-modal="true">
            <div class="modal-head">
              <h3 class="mono">{{ invoice.number }}</h3>
              <button type="button" class="btn btn-ghost btn-sm" (click)="detail.set(null)">✕</button>
            </div>
            <div class="modal-body">
              <dl class="kv" style="margin-bottom:14px">
                <dt>{{ i18n.t('bill.period') }}</dt><dd class="mono">{{ invoice.periodStart }} → {{ invoice.periodEnd }}</dd>
                <dt>{{ i18n.t('common.total') }}</dt><dd class="mono">{{ invoice.total | number:'1.2-2' }}</dd>
                <dt>{{ i18n.t('bill.paid') }}</dt><dd class="mono">{{ invoice.paidTotal | number:'1.2-2' }}</dd>
                <dt>{{ i18n.t('bill.outstanding') }}</dt><dd class="mono">{{ invoice.outstanding | number:'1.2-2' }}</dd>
              </dl>
              <h2 class="section-title">{{ i18n.t('bill.memory') }}</h2>
              <div class="table-wrap">
                <table class="rk">
                  <tbody>
                    @for (line of invoice.lines; track line.service + line.description) {
                      <tr>
                        <td>{{ line.description }}
                          <div class="tiny muted mono">{{ line.calcDetail }}</div></td>
                        <td class="num">{{ line.amount | number:'1.2-2' }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      }
    </div>
  `,
})
export class PortalInvoicesComponent implements OnInit {

  columns: Column[] = [];

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);

  invoices = signal<PortalInvoice[]>([]);
  loading = signal(true);
  detail = signal<PortalInvoice | null>(null);

  tableRows = computed(() => this.invoices() as unknown as Record<string, unknown>[]);

  buildColumns() {
    void this.i18n.lang();
    this.columns = [
      { key: 'number', label: this.i18n.t('bill.invoice'), sortable: true, mono: true },
      { key: 'periodStart', label: this.i18n.t('common.period'), sortable: true },
      { key: 'total', label: this.i18n.t('common.total'), numeric: true, sortable: true },
      { key: 'paidTotal', label: this.i18n.t('bill.paid'), numeric: true },
      { key: 'outstanding', label: this.i18n.t('bill.outstanding'), numeric: true },
      { key: 'status', label: this.i18n.t('common.status'), sortable: true },
    ];
  }

  async ngOnInit() {
    this.buildColumns();
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<PortalInvoice[]>('/billing/invoices'));
      this.invoices.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  async openDetail(row: Record<string, unknown>) {
    try {
      const detail = await firstValueFrom(this.api.get<PortalInvoice>(`/billing/invoices/${row['id']}`));
      this.detail.set(detail);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    }
  }
}
