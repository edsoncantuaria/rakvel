import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe, DecimalPipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { ConfirmStore } from '../../core/confirm.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent, DrawerComponent } from '../../ui/overlay';
import { TableComponent, Column } from '../../ui/table';
import { NumberFieldComponent } from '../../ui/controls';

interface InvoiceRow {
  id: number;
  number: string;
  depositorName: string;
  periodStart: string;
  periodEnd: string;
  status: string;
  total: number;
  paidTotal: number;
  outstanding: number;
  installments: number;
}

interface InvoiceDetail extends InvoiceRow {
  contractNumber: string;
  lines: { service: string; description: string; qty: number; unitPrice: number; amount: number; calcDetail: string }[];
  installmentsList: { number: number; dueDate: string; amount: number; paidTotal: number; status: string }[];
  payments: { id: number; amount: number; paidAt: string; method: string; provider: string; note: string }[];
}

@Component({
  selector: 'rk-invoices',
  standalone: true,
  imports: [FormsModule, DatePipe, DecimalPipe, IconsModule, DrawerComponent,
    TableComponent, NumberFieldComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('bill.invoice') + 's' }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.billTitle') }}</p>
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <rk-table [columns]="columns" [rows]="invoiceRows()" [pageSize]="14" (rowClick)="openDetail($event)" />
      }
    </div>

    <!-- invoice detail drawer -->
    @if (detail(); as invoice) {
      <rk-drawer [title]="invoice.number" (close)="detail.set(null)">
        <dl class="kv" style="margin-bottom:14px">
          <dt>{{ i18n.t('common.depositor') }}</dt><dd>{{ invoice.depositorName }}</dd>
          <dt>{{ i18n.t('bill.period') }}</dt><dd class="mono">{{ invoice.periodStart }} → {{ invoice.periodEnd }}</dd>
          <dt>{{ i18n.t('dep.contract') }}</dt><dd class="mono">{{ invoice.contractNumber }}</dd>
          <dt>{{ i18n.t('common.status') }}</dt>
          <dd><span class="tag" [class.ok]="invoice.status === 'ISSUED'" [class.error]="invoice.status === 'CANCELED'">{{ invoice.status }}</span></dd>
          <dt>{{ i18n.t('bill.paid') }}</dt><dd class="mono">{{ invoice.paidTotal | number:'1.2-2' }}</dd>
          <dt>{{ i18n.t('bill.outstanding') }}</dt><dd class="mono" style="font-weight:700">{{ invoice.outstanding | number:'1.2-2' }}</dd>
        </dl>

        <h2 class="section-title">{{ i18n.t('bill.memory') }}</h2>
        <div class="table-wrap" style="margin-bottom:16px">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('dep.tariffService') }}</th>
              <th class="num">{{ i18n.t('common.total') }}</th>
            </tr></thead>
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

        <h2 class="section-title">{{ i18n.t('bill.installments') }}</h2>
        <div class="table-wrap" style="margin-bottom:16px">
          <table class="rk">
            <thead><tr>
              <th>#</th>
              <th>{{ i18n.t('common.date') }}</th>
              <th class="num">{{ i18n.t('common.total') }}</th>
              <th class="num">{{ i18n.t('bill.paid') }}</th>
              <th>{{ i18n.t('common.status') }}</th>
            </tr></thead>
            <tbody>
              @for (installment of invoice.installmentsList; track installment.number) {
                <tr>
                  <td class="mono">{{ installment.number }}</td>
                  <td class="mono tiny">{{ installment.dueDate }}</td>
                  <td class="num">{{ installment.amount | number:'1.2-2' }}</td>
                  <td class="num">{{ installment.paidTotal | number:'1.2-2' }}</td>
                  <td><span class="tag" [class.ok]="installment.status === 'PAID'"
                    [class.warn]="installment.status === 'PARTIAL'">{{ installment.status }}</span></td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        <h2 class="section-title">{{ i18n.t('bill.payments') }}</h2>
        @if (invoice.payments.length === 0) {
          <p class="tiny muted">{{ i18n.t('common.none') }}</p>
        } @else {
          <ul class="pay-list">
            @for (payment of invoice.payments; track payment.id) {
              <li>
                <span class="mono">{{ payment.amount | number:'1.2-2' }}</span>
                <span class="tiny">{{ payment.method }} · {{ payment.provider }}</span>
                <span class="tiny muted">{{ payment.paidAt | date:'short' }}</span>
              </li>
            }
          </ul>
        }

        <hr style="border:none;border-top:1px solid var(--line-soft);margin:16px 0" />
        @if (invoice.status === 'ISSUED' && invoice.outstanding > 0) {
          <div class="form-grid">
            <div class="field"><label>{{ i18n.t('bill.amount') }}</label>
              <rk-number [(value)]="payAmount" [min]="0.01" [max]="invoice.outstanding" [decimals]="2" [stepValue]="10" aria="amount" /></div>
            <div class="field"><label>{{ i18n.t('bill.method') }}</label>
              <input class="input" [(ngModel)]="payMethod" /></div>
          </div>
          @if (actionError()) { <div class="error-box" role="alert">{{ actionError() }}</div> }
          <div style="display:flex;gap:8px;flex-wrap:wrap">
            <button type="button" class="btn btn-primary" (click)="pay(invoice)" [disabled]="busy()">
              {{ i18n.t('bill.registerPayment') }}</button>
            <button type="button" class="btn" (click)="charge(invoice)" [disabled]="busy()">
              <lucide-icon name="coins" size="14"/> {{ i18n.t('bill.charge') }}</button>
          </div>
        }
        @if (invoice.status === 'ISSUED') {
          <div style="display:flex;gap:8px;margin-top:10px">
            <button type="button" class="btn" (click)="sendEmail(invoice)" [disabled]="busy()">
              {{ i18n.t('bill.sendEmail') }}</button>
            <button type="button" class="btn btn-danger" (click)="cancel(invoice)" [disabled]="busy()">
              {{ i18n.t('bill.cancelInvoice') }}</button>
          </div>
        }
      </rk-drawer>
    }
  `,
  styles: [`
    .pay-list { list-style: none; margin: 0; padding: 0; }
    .pay-list li { display: flex; align-items: center; gap: 12px; padding: 7px 0; font-size: 13px; border-bottom: 1px solid var(--line-soft); }
  `],
})
export class InvoicesComponent implements OnInit {

  columns: Column[] = [];

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);
  confirm = inject(ConfirmStore);

  invoices = signal<InvoiceRow[]>([]);
  loading = signal(true);
  busy = signal(false);
  detail = signal<InvoiceDetail | null>(null);
  payAmount = signal(0);
  payMethod = signal('PIX');
  actionError = signal('');

  invoiceRows = computed(() => this.invoices() as unknown as Record<string, unknown>[]);

  buildColumns() {
    void this.i18n.lang();
    this.columns = [
      { key: 'number', label: this.i18n.t('bill.invoice'), sortable: true, mono: true },
      { key: 'depositorName', label: this.i18n.t('common.depositor'), sortable: true },
      { key: 'periodStart', label: this.i18n.t('common.period'), sortable: true },
      { key: 'total', label: this.i18n.t('common.total'), numeric: true, sortable: true },
      { key: 'paidTotal', label: this.i18n.t('bill.paid'), numeric: true },
      { key: 'outstanding', label: this.i18n.t('bill.outstanding'), numeric: true },
      { key: 'status', label: this.i18n.t('common.status'), sortable: true },
    ];
  }

  async ngOnInit() {
    this.buildColumns();
    await this.load();
  }

  async load() {
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<InvoiceRow[]>('/billing/invoices'));
      this.invoices.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  async openDetail(row: Record<string, unknown>) {
    const id = Number(row['id']);
    try {
      const detail = await firstValueFrom(this.api.get<InvoiceDetail>(`/billing/invoices/${id}`));
      detail.installmentsList = (detail as unknown as { installments: InvoiceDetail['installmentsList'] }).installments;
      this.detail.set(detail);
      this.payAmount.set(detail.outstanding);
      this.actionError.set('');
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    }
  }

  async pay(invoice: InvoiceDetail) {
    this.busy.set(true);
    this.actionError.set('');
    try {
      await firstValueFrom(this.api.post(`/billing/invoices/${invoice.id}/payments`, {
        amount: this.payAmount(),
        method: this.payMethod() || 'PIX',
      }));
      this.toast.ok(this.i18n.t('bill.paymentOk'));
      await this.load();
      const updated = await firstValueFrom(this.api.get<InvoiceDetail>(`/billing/invoices/${invoice.id}`));
      updated.installmentsList = (updated as unknown as { installments: InvoiceDetail['installmentsList'] }).installments;
      this.detail.set(updated);
    } catch (e) {
      this.actionError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async charge(invoice: InvoiceDetail) {
    this.busy.set(true);
    this.actionError.set('');
    try {
      const result = await firstValueFrom(this.api.post<{ mode: string; message?: string }>(
        `/billing/invoices/${invoice.id}/charge`));
      if (result.mode === 'manual') {
        this.toast.info(this.i18n.t('bill.chargeManual'));
      } else {
        this.toast.ok(this.i18n.t('bill.charged'));
      }
    } catch (e) {
      const failure = e as ApiFailure;
      this.actionError.set(failure.code === 'provider_not_configured'
        ? this.i18n.t('bill.chargeNotConfigured') : failure.message);
    } finally {
      this.busy.set(false);
    }
  }

  async sendEmail(invoice: InvoiceDetail) {
    this.busy.set(true);
    this.actionError.set('');
    try {
      await firstValueFrom(this.api.post(`/billing/invoices/${invoice.id}/send`));
      this.toast.ok(this.i18n.t('bill.emailSent'));
    } catch (e) {
      const failure = e as ApiFailure;
      this.actionError.set(['smtp_not_configured', 'smtp_send_failed', 'depositor_email_missing'].includes(failure.code)
        ? this.i18n.t('bill.emailFail') + ' (' + failure.message + ')' : failure.message);
    } finally {
      this.busy.set(false);
    }
  }

  async cancel(invoice: InvoiceDetail) {
    const ok = await this.confirm.ask(
      this.i18n.t('bill.cancelInvoice'),
      invoice.number + ' — ' + this.i18n.t('bill.canceled'),
      this.i18n.t('bill.cancelInvoice'), true);
    if (!ok) return;
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.post(`/billing/invoices/${invoice.id}/cancel`));
      this.toast.ok(this.i18n.t('bill.canceled'));
      this.detail.set(null);
      await this.load();
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
