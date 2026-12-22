import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe, DecimalPipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { MasterStore } from '../../core/master.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ComboComponent } from '../../ui/combo';
import { CalendarComponent, toIso } from '../../ui/calendar';
import { NumberFieldComponent } from '../../ui/controls';

interface CalcLine {
  service: string;
  description: string;
  qty: number;
  unitPrice: number;
  amount: number;
  calcDetail: string;
}

interface Calculation {
  depositorName: string;
  contractNumber: string;
  periodStart: string;
  periodEnd: string;
  lines: CalcLine[];
  subtotal: number;
  minimumApplied: number;
  total: number;
}

@Component({
  selector: 'rk-billing-preview',
  standalone: true,
  imports: [FormsModule, DecimalPipe, IconsModule, ComboComponent, CalendarComponent, NumberFieldComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('bill.preview') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.billSub') }}</p>
        </div>
      </div>

      <div class="card card-pad" style="margin-bottom:18px">
        <div class="filters" style="margin-bottom:0">
          <div class="field" style="min-width:240px">
            <label>{{ i18n.t('common.depositor') }}</label>
            <rk-combo [options]="master.depositorOptions()" [value]="depositor()" (change)="depositor.set($event)"
              aria="depositor" />
          </div>
          <div class="field">
            <label>{{ i18n.t('bill.period') }}</label>
            <div style="display:flex;gap:8px;align-items:center">
              <button type="button" class="btn" (click)="calOpen.set(!calOpen())">
                {{ start() || '—' }} → {{ end() || '—' }}</button>
            </div>
            @if (calOpen()) {
              <rk-calendar [range]="true" [value]="start()" [value2]="end()" (pick)="onPeriod()" />
            }
          </div>
          <button type="button" class="btn btn-primary" (click)="calculate()" [disabled]="busy()">
            <lucide-icon name="calculator" size="14"/> {{ i18n.t('bill.calc') }}</button>
        </div>
      </div>

      @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }

      @if (calculation(); as calc) {
        <div class="card">
          <div class="toolbar" style="padding:14px 16px;border-bottom:1px solid var(--line-soft)">
            <div>
              <strong>{{ calc.depositorName }}</strong>
              <div class="tiny muted mono">{{ calc.contractNumber }} · {{ calc.periodStart }} → {{ calc.periodEnd }}</div>
            </div>
            <div style="text-align:right">
              <div class="stat-num mono" style="font-size:22px;font-weight:600">{{ calc.total | number:'1.2-2' }}</div>
              <span class="tiny muted">{{ i18n.t('common.total') }}</span>
            </div>
          </div>

          <h2 class="section-title" style="padding:12px 16px 0">{{ i18n.t('bill.memory') }}</h2>
          <div class="table-wrap" style="border:none">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('dep.tariffService') }}</th>
                <th class="num">{{ i18n.t('common.qty') }}</th>
                <th class="num">{{ i18n.t('dep.tariffPrice') }}</th>
                <th class="num">{{ i18n.t('common.total') }}</th>
              </tr></thead>
              <tbody>
                @for (line of calc.lines; track line.service + line.description) {
                  <tr>
                    <td>
                      <strong>{{ line.description }}</strong>
                      <div class="tiny muted mono">{{ line.calcDetail }}</div>
                    </td>
                    <td class="num">{{ line.qty | number:'1.0-4' }}</td>
                    <td class="num">{{ line.unitPrice | number:'1.2-4' }}</td>
                    <td class="num" style="font-weight:600">{{ line.amount | number:'1.2-2' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <div style="padding:12px 16px;border-top:1px solid var(--line-soft)">
            <dl class="kv">
              <dt>{{ i18n.t('bill.subtotal') }}</dt><dd class="mono">{{ calc.subtotal | number:'1.2-2' }}</dd>
              @if (calc.minimumApplied > 0) {
                <dt>{{ i18n.t('bill.minimum') }}</dt><dd class="mono">{{ calc.minimumApplied | number:'1.2-2' }}</dd>
              }
              <dt>{{ i18n.t('common.total') }}</dt><dd class="mono" style="font-weight:700">{{ calc.total | number:'1.2-2' }}</dd>
            </dl>
          </div>

          <div style="padding:0 16px 16px">
            <div class="field" style="max-width:200px"><label>{{ i18n.t('bill.installments') }}</label>
              <rk-number [(value)]="installments" [min]="1" [max]="12" aria="installments" /></div>
            @if (issueError()) { <div class="error-box" role="alert">{{ issueError() }}</div> }
            <button type="button" class="btn btn-primary" (click)="issue()" [disabled]="busy()">
              <lucide-icon name="file-text" size="15"/> {{ i18n.t('bill.issue') }}</button>
          </div>
        </div>
      } @else if (!busy() && !error()) {
        <div class="card">
          <div class="empty">
            <strong>{{ i18n.t('bill.preview') }}</strong>
            {{ i18n.t('common.emptyCta') }}
          </div>
        </div>
      }
    </div>
  `,
})
export class BillingPreviewComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  master = inject(MasterStore);
  toast = inject(ToastStore);

  depositor = signal('');
  start = signal('');
  end = signal('');
  calOpen = signal(false);
  busy = signal(false);
  error = signal('');
  issueError = signal('');
  calculation = signal<Calculation | null>(null);
  installments = signal(1);

  async ngOnInit() {
    await this.master.loadDepositors();
    // default period: current month
    const now = new Date();
    const monthStart = new Date(now.getFullYear(), now.getMonth(), 1);
    const monthEnd = new Date(now.getFullYear(), now.getMonth() + 1, 0);
    this.start.set(toIso(monthStart));
    this.end.set(toIso(monthEnd));
    if (this.master.depositorOptions().length > 0) {
      this.depositor.set(this.master.depositorOptions()[0].value);
      await this.calculate();
    }
  }

  onPeriod() {
    // value/value2 already bound via calendar model
  }

  async calculate() {
    if (!this.depositor() || !this.start() || !this.end()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      const calc = await firstValueFrom(this.api.post<Calculation>('/billing/preview', {
        depositorId: Number(this.depositor()),
        start: this.start(),
        end: this.end(),
      }));
      this.calculation.set(calc);
    } catch (e) {
      this.calculation.set(null);
      this.error.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async issue() {
    this.busy.set(true);
    this.issueError.set('');
    try {
      const invoice = await firstValueFrom(this.api.post<{ number: string }>('/billing/invoices', {
        depositorId: Number(this.depositor()),
        start: this.start(),
        end: this.end(),
        installments: this.installments(),
      }));
      this.toast.ok(this.i18n.t('bill.issued') + ' · ' + invoice.number);
    } catch (e) {
      this.issueError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
