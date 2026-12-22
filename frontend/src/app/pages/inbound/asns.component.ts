import { Component, computed, inject, signal, OnInit, viewChild, ElementRef, AfterViewInit } from '@angular/core';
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
import { CalendarComponent } from '../../ui/calendar';
import { TableComponent, Column } from '../../ui/table';

interface AsnItem {
  id: number;
  skuId: number;
  sku: string;
  description: string;
  expectedQty: number;
  receivedQty: number;
  received: boolean;
}

interface Asn {
  id: number;
  number: string;
  warehouseId: number;
  depositorId: number;
  depositorName: string;
  carrierName: string;
  expectedAt: string;
  status: string;
  reference?: string;
  items: AsnItem[];
  receiptId?: number;
}

interface Receipt {
  id: number;
  asnNumber: string;
  stagingLocation: string;
  status: string;
  lines: { id: number; sku: string; lotCode: string; expiryDate: string; qtyGood: number; qtyDamaged: number }[];
  divergences: { id: number; type: string; qty: number; reason: string; quarantine: boolean }[];
}

@Component({
  selector: 'rk-asns',
  standalone: true,
  imports: [FormsModule, DatePipe, IconsModule, ModalComponent, DrawerComponent,
    ComboComponent, CalendarComponent, TableComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('asn.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.flow.inboundDesc') }}</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <lucide-icon name="plus" size="15"/> {{ i18n.t('asn.new') }}
        </button>
      </div>

      <!-- receipt conference drawer takes priority when open -->
      @if (!receiptOpen()) {
        @if (loading()) {
          <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
        } @else if (error()) {
          <div class="error-box" role="alert">{{ error() }}</div>
          <button type="button" class="btn" (click)="load()">{{ i18n.t('common.retry') }}</button>
        } @else {
          <rk-table [columns]="columns" [rows]="tableRows()" [pageSize]="14" (rowClick)="openDetail($event)" />
        }
      }
    </div>

    <!-- new ASN modal -->
    @if (newOpen()) {
      <rk-modal class="wide" [title]="i18n.t('asn.new')" (close)="newOpen.set(false)">
        <div class="form-grid">
          <div class="field span2">
            <label>{{ i18n.t('common.depositor') }}</label>
            <rk-combo [options]="master.depositorOptions()" [value]="newDepositor()"
              (change)="onNewDepositor($event)" [placeholder]="i18n.t('common.depositor')" aria="depositor" />
          </div>
          <div class="field">
            <label>{{ i18n.t('common.carrier') }}</label>
            <input class="input" [(ngModel)]="newCarrier" />
          </div>
          <div class="field">
            <label>{{ i18n.t('asn.reference') }}</label>
            <input class="input" [(ngModel)]="newReference" />
          </div>
        </div>
        <h2 class="section-title">{{ i18n.t('asn.items') }}</h2>
        @for (item of newItems(); track $index) {
          <div class="filters" style="margin-bottom:8px">
            <rk-combo style="flex:2" [options]="master.skuOptions()" [value]="item.skuId"
              (change)="setItemSku($index, $event)" [placeholder]="i18n.t('common.sku')" aria="sku" />
            <input class="input mono" style="flex:1" inputmode="decimal"
              [value]="item.qty" (change)="setItemQty($index, $event)" aria-label="qty" />
            <button type="button" class="btn btn-ghost btn-sm" (click)="removeItem($index)" aria-label="remove">✕</button>
          </div>
        }
        <button type="button" class="btn btn-sm" (click)="addItem()">
          <lucide-icon name="plus" size="13"/> {{ i18n.t('order.addItem') }}</button>
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:16px">
          <button type="button" class="btn" (click)="newOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="createAsn()" [disabled]="busy()">
            {{ i18n.t('common.create') }}</button>
        </div>
      </rk-modal>
    }

    <!-- ASN detail drawer -->
    @if (detail(); as asn) {
      <rk-drawer [title]="asn.number" (close)="detail.set(null)">
        <dl class="kv" style="margin-bottom:16px">
          <dt>{{ i18n.t('common.depositor') }}</dt><dd>{{ asn.depositorName }}</dd>
          <dt>{{ i18n.t('common.carrier') }}</dt><dd>{{ asn.carrierName }}</dd>
          <dt>{{ i18n.t('asn.expectedAt') }}</dt><dd class="mono">{{ asn.expectedAt | date:'short' }}</dd>
          @if (asn.reference) { <dt>{{ i18n.t('asn.reference') }}</dt><dd>{{ asn.reference }}</dd> }
          <dt>{{ i18n.t('common.status') }}</dt>
          <dd><span class="tag" [class.info]="asn.status === 'SCHEDULED'"
            [class.warn]="asn.status === 'RECEIVING'" [class.ok]="asn.status === 'COMPLETED'">{{ asn.status }}</span></dd>
        </dl>

        <h2 class="section-title">{{ i18n.t('asn.items') }}</h2>
        <div class="table-wrap" style="margin-bottom:16px">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('common.sku') }}</th>
              <th class="num">{{ i18n.t('asn.expected') }}</th>
              <th class="num">{{ i18n.t('asn.received') }}</th>
            </tr></thead>
            <tbody>
              @for (item of asn.items; track item.id) {
                <tr>
                  <td><span class="mono">{{ item.sku }}</span>
                    <div class="tiny muted">{{ item.description }}</div></td>
                  <td class="num">{{ item.expectedQty }}</td>
                  <td class="num">{{ item.receivedQty }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        @if (asn.status === 'SCHEDULED' || asn.status === 'RECEIVING') {
          <div class="field">
            <label>{{ i18n.t('asn.staging') }}</label>
            <rk-combo [options]="master.anyLocationOptions()" [value]="staging()"
              (change)="staging.set($event)" [placeholder]="i18n.t('asn.staging')" aria="staging" />
          </div>
          <button type="button" class="btn btn-primary" style="width:100%" (click)="startReceipt()" [disabled]="busy()">
            <lucide-icon name="scan-barcode" size="15"/> {{ i18n.t('asn.startReceipt') }}</button>
        }
      </rk-drawer>
    }

    <!-- receipt conference drawer -->
    @if (receiptOpen() && receipt(); as receipt) {
      <rk-drawer [title]="i18n.t('asn.openReceipt') + ' · ' + receipt.asnNumber" (close)="closeDrawer()">
        <dl class="kv" style="margin-bottom:14px">
          <dt>{{ i18n.t('asn.staging') }}</dt><dd class="mono">{{ receipt.stagingLocation }}</dd>
          <dt>{{ i18n.t('common.status') }}</dt><dd>{{ receipt.status }}</dd>
        </dl>

        @if (receipt.lines.length > 0) {
          <h2 class="section-title">{{ i18n.t('asn.lines') }}</h2>
          <div class="table-wrap" style="margin-bottom:16px">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('common.sku') }}</th>
                <th>{{ i18n.t('common.lot') }}</th>
                <th>{{ i18n.t('common.expiry') }}</th>
                <th class="num">{{ i18n.t('asn.goodQty') }}</th>
                <th class="num">{{ i18n.t('asn.damagedQty') }}</th>
              </tr></thead>
              <tbody>
                @for (line of receipt.lines; track line.id) {
                  <tr>
                    <td class="mono">{{ line.sku }}</td>
                    <td class="mono">{{ line.lotCode || '—' }}</td>
                    <td class="mono">{{ line.expiryDate || '—' }}</td>
                    <td class="num mono">{{ line.qtyGood }}</td>
                    <td class="num mono">{{ line.qtyDamaged }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }

        @if (receipt.status === 'OPEN') {
          <!-- barcode scan field: autofocus, keeps focus after each read -->
          <div class="field">
            <label>{{ i18n.t('asn.readField') }}</label>
            <input #scanField class="input scan-input" [(ngModel)]="scanSku"
              (keydown.enter)="onScanEnter()" [placeholder]="i18n.t('asn.readHint')" autofocus />
            <span class="hint">{{ i18n.t('asn.readHint') }}</span>
          </div>
          <div class="form-grid">
            <div class="field">
              <label>{{ i18n.t('asn.goodQty') }}</label>
              <input class="input mono" inputmode="decimal" [(ngModel)]="qtyGood" />
            </div>
            <div class="field">
              <label>{{ i18n.t('asn.damagedQty') }}</label>
              <input class="input mono" inputmode="decimal" [(ngModel)]="qtyDamaged" />
            </div>
            <div class="field">
              <label>{{ i18n.t('common.lot') }}</label>
              <input class="input mono" [(ngModel)]="lotCode" />
            </div>
            <div class="field">
              <label>{{ i18n.t('common.expiry') }}</label>
              <button type="button" class="btn" (click)="expiryCal.set(!expiryCal())">
                {{ expiry() || '—' }}</button>
              @if (expiryCal()) {
                <rk-calendar [value]="expiry()" (pick)="onExpiry($event)" />
              }
            </div>
            <div class="field span2">
              <label>{{ i18n.t('asn.damageReason') }}</label>
              <input class="input" [(ngModel)]="damageReason" />
            </div>
          </div>
          <button type="button" class="btn btn-primary" style="width:100%" (click)="scan()" [disabled]="busy()">
            <lucide-icon name="scan-barcode" size="15"/> {{ i18n.t('common.confirm') }}</button>
          @if (scanError()) { <div class="error-box" role="alert">{{ scanError() }}</div> }
        }

        <h2 class="section-title" style="margin-top:18px">{{ i18n.t('asn.divergences') }}</h2>
        @if (receipt.divergences.length === 0) {
          <p class="tiny muted">{{ i18n.t('common.none') }}</p>
        } @else {
          <ul class="queue-list">
            @for (divergence of receipt.divergences; track divergence.id) {
              <li>
                <span class="tag" [class.warn]="divergence.type === 'SHORT'"
                  [class.info]="divergence.type === 'OVER'" [class.error]="divergence.type === 'DAMAGE'">
                  {{ divergence.type === 'SHORT' ? i18n.t('asn.divShort') : divergence.type === 'OVER' ? i18n.t('asn.divOver') : i18n.t('asn.divDamage') }}
                </span>
                <span class="mono">× {{ divergence.qty }}</span>
                <span class="tiny muted">{{ divergence.reason }}</span>
              </li>
            }
          </ul>
        }

        @if (receipt.status === 'OPEN') {
          <button type="button" class="btn btn-primary" style="width:100%;margin-top:18px"
            (click)="closeReceipt()" [disabled]="busy()">
            {{ i18n.t('asn.closeReceipt') }}</button>
        }
      </rk-drawer>
    }
  `,
  styles: [`
    .queue-list { list-style: none; margin: 0; padding: 0; }
    .queue-list li {
      display: flex; align-items: center; gap: 10px;
      padding: 7px 0; border-bottom: 1px solid var(--line-soft); font-size: 13px;
    }
  `],
})
export class AsnsComponent implements OnInit {
  // note: scan field re-focus handled by (keydown.enter) flow
  // the viewChild is used to re-focus after each scan
  scanFieldRef = viewChild<ElementRef<HTMLInputElement>>('scanField');

  columns: Column[] = [
    { key: 'number', label: 'ASN', sortable: true },
    { key: 'depositorName', label: '', sortable: true },
    { key: 'carrierName', label: '', sortable: true },
    { key: 'expectedAt', label: '', sortable: true },
    { key: 'status', label: '', sortable: true },
  ];

  i18n = inject(I18nService);
  api = inject(ApiService);
  warehouseStore = inject(WarehouseStore);
  master = inject(MasterStore);
  toast = inject(ToastStore);

  asns = signal<Asn[]>([]);
  loading = signal(true);
  error = signal('');
  busy = signal(false);

  newOpen = signal(false);
  newDepositor = signal('');
  newCarrier = signal('');
  newReference = signal('');
  newItems = signal<{ skuId: string; qty: number }[]>([{ skuId: '', qty: 0 }]);

  detail = signal<Asn | null>(null);
  staging = signal('');

  receiptOpen = signal(false);
  receipt = signal<Receipt | null>(null);
  scanSku = signal('');
  qtyGood = signal('');
  qtyDamaged = signal('');
  lotCode = signal('');
  expiry = signal('');
  expiryCal = signal(false);
  damageReason = signal('');
  scanError = signal('');

  tableRows = computed(() => this.asns() as unknown as Record<string, unknown>[]);

  columnsBuilt = computed(() => {
    void this.i18n.lang();
    this.columns[1].label = this.i18n.t('common.depositor');
    this.columns[2].label = this.i18n.t('common.carrier');
    this.columns[3].label = this.i18n.t('asn.expectedAt');
    this.columns[4].label = this.i18n.t('common.status');
    return this.columns;
  });

  async ngOnInit() {
    await Promise.all([this.master.loadDepositors(), this.master.loadLocations(), this.load()]);
  }

  async load() {
    this.loading.set(true);
    this.error.set('');
    try {
      const list = await firstValueFrom(this.api.get<Asn[]>('/asns'));
      this.asns.set(list);
    } catch (e) {
      this.error.set((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  openNew() {
    this.newItems.set([{ skuId: '', qty: 0 }]);
    this.newOpen.set(true);
  }

  onNewDepositor(value: string) {
    this.newDepositor.set(value);
    void this.master.loadSkus(Number(value));
  }

  addItem() {
    this.newItems.update(items => [...items, { skuId: '', qty: 0 }]);
  }

  removeItem(index: number) {
    this.newItems.update(items => items.filter((_, i) => i !== index));
  }

  setItemSku(index: number, value: string) {
    this.newItems.update(items => items.map((item, i) => i === index ? { ...item, skuId: value } : item));
  }

  setItemQty(index: number, e: Event) {
    const qty = parseFloat((e.target as HTMLInputElement).value.replace(',', '.')) || 0;
    this.newItems.update(items => items.map((item, i) => i === index ? { ...item, qty } : item));
  }

  async createAsn() {
    const wh = this.warehouseStore.current();
    if (!wh || !this.newDepositor() || !this.newCarrier()) {
      this.toast.error(this.i18n.t('common.required'));
      return;
    }
    const items = this.newItems().filter(i => i.skuId && i.qty > 0)
      .map(i => ({ skuId: Number(i.skuId), expectedQty: i.qty }));
    if (items.length === 0) {
      this.toast.error(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.post('/asns', {
        warehouseId: wh.id,
        depositorId: Number(this.newDepositor()),
        carrierName: this.newCarrier(),
        reference: this.newReference() || undefined,
        expectedAt: new Date(Date.now() + 86400000).toISOString(),
        items,
      }));
      this.toast.ok(this.i18n.t('order.created'));
      this.newOpen.set(false);
      await this.load();
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  openDetail(row: Record<string, unknown>) {
    const asn = this.asns().find(a => a.id === Number(row['id']));
    if (asn) this.detail.set(asn);
  }

  async startReceipt() {
    const asn = this.detail();
    if (!asn || !this.staging()) {
      this.toast.error(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    try {
      const receipt = await firstValueFrom(this.api.post<{ id: number }>('/receipts', {
        asnId: asn.id,
        stagingLocation: this.staging(),
      }));
      this.detail.set(null);
      const full = await firstValueFrom(this.api.get<Receipt>(`/receipts/${receipt.id}`));
      this.receipt.set(full);
      this.receiptOpen.set(true);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  onExpiry(iso: string) {
    this.expiry.set(iso);
    this.expiryCal.set(false);
  }

  async onScanEnter() {
    await this.scan();
  }

  async scan() {
    const receipt = this.receipt();
    if (!receipt || this.busy()) return;
    if (!this.scanSku() || !(Number(this.qtyGood()) > 0 || Number(this.qtyDamaged()) > 0)) {
      this.scanError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.scanError.set('');
    try {
      await firstValueFrom(this.api.post(`/receipts/${receipt.id}/scan`, {
        sku: this.scanSku(),
        qtyGood: Number(this.qtyGood()) || 0,
        qtyDamaged: Number(this.qtyDamaged()) || 0,
        lotCode: this.lotCode() || undefined,
        expiryDate: this.expiry() || undefined,
        reason: this.damageReason() || undefined,
      }));
      const full = await firstValueFrom(this.api.get<Receipt>(`/receipts/${receipt.id}`));
      this.receipt.set(full);
      // keep the scan field focused with the read cleared: scanner flow continues
      this.scanSku.set('');
      this.qtyGood.set('');
      this.qtyDamaged.set('');
      setTimeout(() => this.scanFieldRef()?.nativeElement.focus());
    } catch (e) {
      this.scanError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async closeReceipt() {
    const receipt = this.receipt();
    if (!receipt) return;
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.post(`/receipts/${receipt.id}/close`));
      this.toast.ok(this.i18n.t('asn.closed'));
      this.receiptOpen.set(false);
      this.receipt.set(null);
      await this.load();
    } catch (e) {
      const failure = e as ApiFailure;
      this.scanError.set(failure.code === 'no_putaway_location'
        ? this.i18n.t('asn.noPutaway') : failure.message);
    } finally {
      this.busy.set(false);
    }
  }

  closeDrawer() {
    this.receiptOpen.set(false);
    this.receipt.set(null);
    void this.load();
  }
}
