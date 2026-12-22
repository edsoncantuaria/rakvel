import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { WarehouseStore } from '../../core/warehouse.store';
import { MasterStore } from '../../core/master.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent, DrawerComponent } from '../../ui/overlay';
import { ComboComponent } from '../../ui/combo';
import { TableComponent, Column } from '../../ui/table';

interface Balance {
  id: number;
  skuId: number;
  sku: string;
  depositorName: string;
  locationCode: string;
  lotCode: string | null;
  expiryDate: string | null;
  status: string;
  qty: number;
  pallets: number;
}

interface Movement {
  id: number;
  at: string;
  type: string;
  fromLocation: string;
  toLocation: string;
  lotCode: string;
  qty: number;
  reference: string;
  actor: string;
  note: string;
}

@Component({
  selector: 'rk-stock',
  standalone: true,
  imports: [FormsModule, DatePipe, IconsModule, ModalComponent, DrawerComponent, ComboComponent, TableComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('stock.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.flow.storageDesc') }}</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap">
          <button type="button" class="btn" (click)="openTransfer()">
            <lucide-icon name="arrow-right-left" size="14"/> {{ i18n.t('stock.transfer') }}</button>
          <button type="button" class="btn" (click)="openBlock()">
            <lucide-icon name="lock" size="14"/> {{ i18n.t('stock.blockLot') }}</button>
        </div>
      </div>

      <div class="filters">
        <div class="field" style="min-width:220px">
          <label>{{ i18n.t('common.sku') }}</label>
          <rk-combo [options]="skuOptions()" [value]="skuFilter()" (change)="skuFilter.set($event); load()"
            aria="sku filter" placeholder="{{ i18n.t('common.all') }}" />
        </div>
        <div class="field" style="min-width:160px">
          <label>{{ i18n.t('common.address') }}</label>
          <input class="input mono" [(ngModel)]="locationFilter" (change)="load()"
            placeholder="SP1-R01-…" />
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else if (error()) {
        <div class="error-box" role="alert">{{ error() }}</div>
      } @else {
        <rk-table [columns]="columns" [rows]="tableRows()" [pageSize]="15" (rowClick)="openKardex($event)" />
        <p class="tiny muted" style="margin-top:8px">{{ i18n.t('stock.kardex') }}: clique na linha do SKU.</p>
      }

      <!-- FEFO alerts -->
      @if (fefo(); as alerts) {
        <section style="margin-top:26px">
          <h2 class="section-title">{{ i18n.t('stock.fefo') }}</h2>
          <div class="dash-grid">
            @for (group of alerts; track group.key) {
              <div class="card card-pad">
                <h3 style="font-size:13px;margin-bottom:8px">{{ group.key }}</h3>
                @if (group.rows.length === 0) {
                  <p class="tiny muted">{{ i18n.t('common.none') }}</p>
                } @else {
                  <ul class="queue-list">
                    @for (row of group.rows; track row.skuId + row.locationCode) {
                      <li>
                        <span class="mono tiny">{{ row.sku }}</span>
                        <span class="mono tiny muted">{{ row.locationCode }}</span>
                        <span class="tiny warn-text">{{ row.daysLeft }} {{ i18n.t('stock.daysLeft') }}</span>
                      </li>
                    }
                  </ul>
                }
              </div>
            }
          </div>
        </section>
      }
    </div>

    <!-- transfer modal -->
    @if (transferOpen()) {
      <rk-modal [title]="i18n.t('stock.transfer')" (close)="transferOpen.set(false)">
        <div class="field"><label>{{ i18n.t('common.sku') }}</label>
          <rk-combo [options]="skuOptions()" [value]="tSku()" (change)="onTransferSku($event)" aria="sku" /></div>
        <div class="form-grid">
          <div class="field"><label>{{ i18n.t('stock.fromAddress') }}</label>
            <input class="input mono" [(ngModel)]="tFrom" /></div>
          <div class="field"><label>{{ i18n.t('stock.toAddress') }}</label>
            <input class="input mono" [(ngModel)]="tTo" /></div>
          <div class="field"><label>{{ i18n.t('common.qty') }}</label>
            <input class="input mono" inputmode="decimal" [(ngModel)]="tQty" /></div>
          <div class="field"><label>{{ i18n.t('common.lot') }}</label>
            <input class="input mono" [(ngModel)]="tLot" /></div>
        </div>
        @if (tError()) { <div class="error-box" role="alert">{{ tError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="transferOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="transfer()" [disabled]="busy()">
            {{ i18n.t('stock.transfer') }}</button>
        </div>
      </rk-modal>
    }

    <!-- block lot modal -->
    @if (blockOpen()) {
      <rk-modal [title]="i18n.t('stock.blockLot')" (close)="blockOpen.set(false)">
        <div class="field"><label>{{ i18n.t('common.sku') }}</label>
          <rk-combo [options]="skuOptions()" [value]="bSku()" (change)="onBlockSku($event)" aria="sku" /></div>
        <div class="field"><label>{{ i18n.t('common.lot') }}</label>
          <input class="input mono" [(ngModel)]="bLot" /></div>
        <div class="field"><label>{{ i18n.t('stock.blockReason') }}</label>
          <input class="input" [(ngModel)]="bReason" /></div>
        @if (bError()) { <div class="error-box" role="alert">{{ bError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="blockOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-danger" (click)="block()" [disabled]="busy()">
            <lucide-icon name="lock" size="14"/> {{ i18n.t('stock.blockLot') }}</button>
        </div>
      </rk-modal>
    }

    <!-- kardex drawer -->
    @if (kardexSku(); as sku) {
      <rk-drawer [title]="i18n.t('stock.kardex') + ' · ' + sku.code" (close)="kardexSku.set(null)">
        @if (kardexLoading()) {
          <div class="loading"><span class="spinner"></span></div>
        } @else {
          <div class="table-wrap">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('common.date') }}</th>
                <th></th>
                <th>{{ i18n.t('common.address') }}</th>
                <th class="num">{{ i18n.t('common.qty') }}</th>
              </tr></thead>
              <tbody>
                @for (m of kardex(); track m.id) {
                  <tr>
                    <td class="mono tiny">{{ m.at | date:'short' }}</td>
                    <td><span class="tag" [class.ok]="m.type === 'PUTAWAY' || m.type === 'RECEIPT'"
                      [class.warn]="m.type === 'PICK'" [class.error]="m.type === 'ADJUST_OUT' || m.type === 'BLOCK'">
                      {{ m.type }}</span></td>
                    <td class="mono tiny">{{ m.fromLocation }} @if (m.toLocation && m.toLocation !== m.fromLocation) {→ {{ m.toLocation }}}</td>
                    <td class="num">{{ m.qty }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </rk-drawer>
    }
  `,
  styles: [`
    .queue-list { list-style: none; margin: 0; padding: 0; }
    .queue-list li { display: flex; align-items: center; gap: 10px; padding: 6px 0; font-size: 12.5px; }
    .warn-text { color: #7A5B00; font-weight: 600; }
  `],
})
export class StockComponent implements OnInit {

  columns: Column[] = [];

  i18n = inject(I18nService);
  api = inject(ApiService);
  master = inject(MasterStore);
  warehouseStore = inject(WarehouseStore);
  toast = inject(ToastStore);

  balances = signal<Balance[]>([]);
  loading = signal(true);
  error = signal('');
  busy = signal(false);

  skuFilter = signal('');
  locationFilter = signal('');

  transferOpen = signal(false);
  tSku = signal('');
  tFrom = signal('');
  tTo = signal('');
  tQty = signal('');
  tLot = signal('');
  tError = signal('');

  blockOpen = signal(false);
  bSku = signal('');
  bLot = signal('');
  bReason = signal('');
  bError = signal('');

  kardexSku = signal<{ id: number; code: string } | null>(null);
  kardex = signal<Movement[]>([]);
  kardexLoading = signal(false);

  fefo = signal<{ key: string; rows: { skuId: number; sku: string; locationCode: string; daysLeft: number }[] }[]>([]);

  skuOptions = computed(() => this.master.skuOptions());

  tableRows = computed(() => this.balances() as unknown as Record<string, unknown>[]);

  buildColumns() {
    void this.i18n.lang();
    this.columns = [
      { key: 'sku', label: this.i18n.t('common.sku'), sortable: true },
      { key: 'depositorName', label: this.i18n.t('common.depositor'), sortable: true },
      { key: 'locationCode', label: this.i18n.t('common.address'), sortable: true, mono: true },
      { key: 'lotCode', label: this.i18n.t('common.lot'), mono: true },
      { key: 'expiryDate', label: this.i18n.t('common.expiry'), mono: true },
      { key: 'qty', label: this.i18n.t('common.qty'), numeric: true, sortable: true },
      { key: 'status', label: this.i18n.t('common.status'), sortable: true },
    ];
  }

  async ngOnInit() {
    this.buildColumns();
    await Promise.all([this.master.loadDepositors(), this.master.loadSkus(), this.load()]);
  }

  async load() {
    this.loading.set(true);
    this.error.set('');
    try {
      const list = await firstValueFrom(this.api.get<Balance[]>('/stock', {
        skuId: this.skuFilter() || undefined,
        location: this.locationFilter() || undefined,
      }));
      this.balances.set(list);
      const alerts = await firstValueFrom(this.api.get<Record<string, { skuId: number; sku: string; locationCode: string; daysLeft: number }[]>>(
        '/stock/fefo-alerts'));
      this.fefo.set(Object.entries(alerts).map(([key, rows]) => ({ key, rows: rows as { skuId: number; sku: string; locationCode: string; daysLeft: number }[] })));
    } catch (e) {
      this.error.set((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  openTransfer() {
    this.tError.set('');
    this.transferOpen.set(true);
  }

  onTransferSku(value: string) {
    this.tSku.set(value);
    const balance = this.balances().find(b => String(b.skuId) === value);
    if (balance) {
      this.tFrom.set(balance.locationCode);
      this.tLot.set(balance.lotCode ?? '');
    }
  }

  async transfer() {
    if (!this.tSku() || !this.tFrom() || !this.tTo() || !Number(this.tQty())) {
      this.tError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.tError.set('');
    try {
      await firstValueFrom(this.api.post('/stock/transfer', {
        skuId: Number(this.tSku()),
        fromLocation: this.tFrom().toUpperCase(),
        toLocation: this.tTo().toUpperCase(),
        lotCode: this.tLot() || undefined,
        qty: Number(this.tQty()),
      }));
      this.toast.ok(this.i18n.t('stock.transferred'));
      this.transferOpen.set(false);
      await this.load();
    } catch (e) {
      this.tError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  openBlock() {
    this.bError.set('');
    this.blockOpen.set(true);
  }

  onBlockSku(value: string) {
    this.bSku.set(value);
  }

  async block() {
    if (!this.bSku() || !this.bLot() || !this.bReason()) {
      this.bError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.bError.set('');
    try {
      await firstValueFrom(this.api.post('/stock/lots/block', {
        skuId: Number(this.bSku()),
        lotCode: this.bLot(),
        reason: this.bReason(),
      }));
      this.toast.ok(this.i18n.t('stock.blockedOk'));
      this.blockOpen.set(false);
    } catch (e) {
      this.bError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async openKardex(row: Record<string, unknown>) {
    const skuId = Number(row['skuId']);
    const sku = this.master.skus().find(s => s.id === skuId);
    this.kardexSku.set({ id: skuId, code: sku?.code ?? String(row['sku']) });
    this.kardexLoading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<Movement[]>('/stock/kardex', { skuId }));
      this.kardex.set(list);
    } catch {
      this.kardex.set([]);
    } finally {
      this.kardexLoading.set(false);
    }
  }
}
