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
import { RadioComponent } from '../../ui/controls';
import { TableComponent, Column } from '../../ui/table';

interface OrderItem {
  id: number;
  skuId: number;
  sku: string;
  description: string;
  qty: number;
  pickedQty: number;
}

interface Order {
  id: number;
  number: string;
  depositorId: number;
  depositorName: string;
  carrierName: string;
  priority: string;
  shipWindow?: string;
  status: string;
  notes?: string;
  items: OrderItem[];
}

@Component({
  selector: 'rk-orders',
  standalone: true,
  imports: [FormsModule, DatePipe, IconsModule, ModalComponent, DrawerComponent, ComboComponent, RadioComponent, TableComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('order.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.flow.outboundDesc') }}</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <lucide-icon name="plus" size="15"/> {{ i18n.t('order.new') }}</button>
      </div>

      <div class="filters">
        <div class="field" style="min-width:200px">
          <label>{{ i18n.t('common.status') }}</label>
          <rk-combo [options]="statusOptions()" [value]="statusFilter()" (change)="statusFilter.set($event); load()"
            aria="status" placeholder="{{ i18n.t('common.all') }}" />
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <rk-table [columns]="columns" [rows]="tableRows()" [pageSize]="14" (rowClick)="openDetail($event)" />
      }
    </div>

    <!-- new order -->
    @if (newOpen()) {
      <rk-modal class="wide" [title]="i18n.t('order.new')" (close)="newOpen.set(false)">
        <div class="form-grid">
          <div class="field span2">
            <label>{{ i18n.t('common.depositor') }}</label>
            <rk-combo [options]="master.depositorOptions()" [value]="newDepositor()"
              (change)="onNewDepositor($event)" aria="depositor" />
          </div>
          <div class="field"><label>{{ i18n.t('common.carrier') }}</label>
            <input class="input" [(ngModel)]="newCarrier" /></div>
          <div class="field span2"><label>{{ i18n.t('order.priority') }}</label>
            <div style="display:flex;flex-wrap:wrap;gap:14px;align-items:center;min-height:38px">
              @for (p of priorityValues; track p) {
                <span style="display:inline-flex;align-items:center;gap:6px">
                  <rk-radio [checked]="newPriority() === p" [aria]="p" (picked)="newPriority.set(p)" />
                  <span class="tiny mono">{{ p }}</span>
                </span>
              }
            </div>
          </div>
          <div class="field span2"><label>{{ i18n.t('order.window') }} <span class="muted">({{ i18n.t('common.optional') }})</span></label>
            <input class="input mono" [(ngModel)]="newWindow" placeholder="2026-12-24T14:00:00Z" /></div>
        </div>

        <h2 class="section-title">{{ i18n.t('asn.items') }}</h2>
        @for (item of newItems(); track $index) {
          <div class="filters" style="margin-bottom:8px">
            <rk-combo style="flex:2" [options]="master.skuOptions()" [value]="item.skuId"
              (change)="setItemSku($index, $event)" aria="sku" />
            <input class="input mono" style="flex:1" inputmode="decimal"
              [value]="item.qty" (change)="setItemQty($index, $event)" aria-label="qty" />
            <button type="button" class="btn btn-ghost btn-sm" (click)="removeItem($index)" aria-label="remove">✕</button>
          </div>
        }
        <button type="button" class="btn btn-sm" (click)="addItem()">
          <lucide-icon name="plus" size="13"/> {{ i18n.t('order.addItem') }}</button>

        @if (newError()) { <div class="error-box" role="alert">{{ newError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:16px">
          <button type="button" class="btn" (click)="newOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="create()" [disabled]="busy()">
            {{ i18n.t('common.create') }}</button>
        </div>
      </rk-modal>
    }

    <!-- order detail drawer -->
    @if (detail(); as order) {
      <rk-drawer [title]="order.number" (close)="detail.set(null)">
        <dl class="kv" style="margin-bottom:14px">
          <dt>{{ i18n.t('common.depositor') }}</dt><dd>{{ order.depositorName }}</dd>
          <dt>{{ i18n.t('common.carrier') }}</dt><dd>{{ order.carrierName }}</dd>
          <dt>{{ i18n.t('order.priority') }}</dt><dd>{{ order.priority }}</dd>
          @if (order.shipWindow) { <dt>{{ i18n.t('order.window') }}</dt><dd class="mono">{{ order.shipWindow | date:'short' }}</dd> }
          <dt>{{ i18n.t('common.status') }}</dt>
          <dd><span class="tag" [class.info]="order.status === 'DRAFT'" [class.ok]="order.status === 'SHIPPED'"
            [class.warn]="order.status === 'IN_PICKING'">{{ order.status }}</span></dd>
        </dl>

        <h2 class="section-title">{{ i18n.t('asn.items') }}</h2>
        <div class="table-wrap" style="margin-bottom:16px">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('common.sku') }}</th>
              <th class="num">{{ i18n.t('common.qty') }}</th>
              <th class="num">{{ i18n.t('asn.received') }}</th>
            </tr></thead>
            <tbody>
              @for (item of order.items; track item.id) {
                <tr>
                  <td><span class="mono">{{ item.sku }}</span></td>
                  <td class="num">{{ item.qty }}</td>
                  <td class="num">{{ item.pickedQty }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        @if (canCancel(order)) {
          <button type="button" class="btn btn-danger" style="width:100%" (click)="cancel(order)">
            {{ i18n.t('order.cancel') }}</button>
        }
      </rk-drawer>
    }
  `,
})
export class OrdersComponent implements OnInit {

  columns: Column[] = [];

  i18n = inject(I18nService);
  api = inject(ApiService);
  warehouseStore = inject(WarehouseStore);
  master = inject(MasterStore);
  toast = inject(ToastStore);

  orders = signal<Order[]>([]);
  loading = signal(true);
  busy = signal(false);
  statusFilter = signal('');

  newOpen = signal(false);
  newDepositor = signal('');
  newCarrier = signal('');
  newPriority = signal('NORMAL');
  newWindow = signal('');
  newItems = signal<{ skuId: string; qty: number }[]>([{ skuId: '', qty: 0 }]);
  newError = signal('');

  detail = signal<Order | null>(null);

  tableRows = computed(() => this.orders() as unknown as Record<string, unknown>[]);

  statusOptions = computed(() => ['', 'DRAFT', 'ALLOCATED', 'IN_PICKING', 'PICKED', 'PACKING', 'READY', 'SHIPPED', 'CANCELED']
    .map(s => ({ value: s, label: s || this.i18n.t('common.all') })));

  priorityValues = ['LOW', 'NORMAL', 'HIGH', 'URGENT'];

  buildColumns() {
    void this.i18n.lang();
    this.columns = [
      { key: 'number', label: this.i18n.t('order.number'), sortable: true },
      { key: 'depositorName', label: this.i18n.t('common.depositor'), sortable: true },
      { key: 'carrierName', label: this.i18n.t('common.carrier'), sortable: true },
      { key: 'priority', label: this.i18n.t('order.priority'), sortable: true },
      { key: 'status', label: this.i18n.t('common.status'), sortable: true },
    ];
  }

  async ngOnInit() {
    this.buildColumns();
    await Promise.all([this.master.loadDepositors(), this.load()]);
  }

  async load() {
    this.loading.set(true);
    try {
      const wh = this.warehouseStore.current();
      const list = await firstValueFrom(this.api.get<Order[]>('/orders', {
        status: this.statusFilter() || undefined,
        warehouseId: wh?.id,
      }));
      this.orders.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  openNew() {
    this.newItems.set([{ skuId: '', qty: 0 }]);
    this.newError.set('');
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

  async create() {
    const wh = this.warehouseStore.current();
    if (!wh || !this.newDepositor() || !this.newCarrier()) {
      this.newError.set(this.i18n.t('common.required'));
      return;
    }
    const items = this.newItems().filter(i => i.skuId && i.qty > 0)
      .map(i => ({ skuId: Number(i.skuId), qty: i.qty }));
    if (items.length === 0) {
      this.newError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.newError.set('');
    try {
      await firstValueFrom(this.api.post('/orders', {
        warehouseId: wh.id,
        depositorId: Number(this.newDepositor()),
        carrierName: this.newCarrier(),
        priority: this.newPriority(),
        shipWindow: this.newWindow() || undefined,
        items,
      }));
      this.toast.ok(this.i18n.t('order.created'));
      this.newOpen.set(false);
      await this.load();
    } catch (e) {
      this.newError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  openDetail(row: Record<string, unknown>) {
    const order = this.orders().find(o => o.id === Number(row['id']));
    if (order) this.detail.set(order);
  }

  canCancel(order: Order): boolean {
    return ['DRAFT', 'CANCELED'].includes(order.status) === false
      && !['SHIPPED', 'ALLOCATED', 'IN_PICKING', 'PICKED', 'PACKING', 'READY'].includes(order.status);
  }

  async cancel(order: Order) {
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.patch(`/orders/${order.id}`, { status: 'CANCELED' }));
      this.toast.ok(this.i18n.t('order.canceled'));
      this.detail.set(null);
      await this.load();
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
