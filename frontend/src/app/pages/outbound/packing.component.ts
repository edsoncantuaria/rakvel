import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { WarehouseStore } from '../../core/warehouse.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent } from '../../ui/overlay';
import { ComboComponent } from '../../ui/combo';
import { NumberFieldComponent } from '../../ui/controls';
import { toIso } from '../../ui/calendar';

interface PackOrder {
  id: number;
  number: string;
  depositorName: string;
  carrierName: string;
  status: string;
  items: { id: number; sku: string; qty: number; pickedQty: number }[];
}

interface LabelData {
  code: string;
  svg: string | SafeHtml;
  zpl: string;
  title: string;
  addressLine: string;
  weightKg: number;
  dimensions: string;
}

@Component({
  selector: 'rk-packing',
  standalone: true,
  imports: [FormsModule, IconsModule, ModalComponent, ComboComponent, NumberFieldComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('pack.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('pack.zpl') }} · Code 128</p>
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else if (orders().length === 0) {
        <div class="card">
          <div class="empty">
            <strong>{{ i18n.t('common.empty') }}</strong>
            {{ i18n.t('wave.noOrders') }}
          </div>
        </div>
      } @else {
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('order.number') }}</th>
              <th>{{ i18n.t('common.depositor') }}</th>
              <th>{{ i18n.t('common.carrier') }}</th>
              <th>{{ i18n.t('common.status') }}</th>
              <th></th>
            </tr></thead>
            <tbody>
              @for (order of orders(); track order.id) {
                <tr>
                  <td class="mono">{{ order.number }}</td>
                  <td>{{ order.depositorName }}</td>
                  <td>{{ order.carrierName }}</td>
                  <td><span class="tag" [class.warn]="order.status === 'PACKING'" [class.info]="order.status === 'READY'">{{ order.status }}</span></td>
                  <td>
                    <button type="button" class="btn btn-primary btn-sm" (click)="openOrder(order)">
                      <lucide-icon name="package-open" size="13"/> {{ i18n.t('pack.newVolume') }}</button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }

      <section style="margin-top:26px">
        <h2 class="section-title">{{ i18n.t('ship.title') }}</h2>
        @if (shipments().length === 0) {
          <p class="tiny muted">{{ i18n.t('common.none') }}</p>
        } @else {
          <div class="table-wrap">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('pack.manifest') }}</th>
                <th>{{ i18n.t('order.number') }}</th>
                <th>{{ i18n.t('common.carrier') }}</th>
                <th>{{ i18n.t('common.status') }}</th>
                <th></th>
              </tr></thead>
              <tbody>
                @for (shipment of shipments(); track shipment.id) {
                  <tr>
                    <td class="mono">{{ shipment.manifestCode }}</td>
                    <td class="mono">{{ shipment.orderNumber }}</td>
                    <td>{{ shipment.carrierName }}</td>
                    <td><span class="tag" [class.info]="shipment.status === 'READY'" [class.ok]="shipment.status === 'DISPATCHED'">{{ shipment.status }}</span></td>
                    <td>
                      @if (shipment.status === 'READY') {
                        <button type="button" class="btn btn-sm" (click)="dispatch(shipment.id)">
                          <lucide-icon name="truck" size="13"/> {{ i18n.t('pack.dispatch') }}</button>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
    </div>

    <!-- volumes modal (hidden while the label preview is open) -->
    @if (!label() && order(); as currentOrder) {
      <rk-modal class="wide" [title]="i18n.t('pack.title') + ' · ' + currentOrder.number" (close)="order.set(null)">
        @if (volumes().length > 0) {
          <div class="table-wrap" style="margin-bottom:14px">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('pack.label') }}</th>
                <th class="num">{{ i18n.t('pack.weight') }}</th>
                <th>{{ i18n.t('pack.dimensions') }}</th>
                <th></th>
              </tr></thead>
              <tbody>
                @for (volume of volumes(); track volume.id) {
                  <tr>
                    <td class="mono">{{ volume.code }}</td>
                    <td class="num">{{ volume.weightKg }}</td>
                    <td class="mono tiny">{{ volume.lengthCm }}×{{ volume.widthCm }}×{{ volume.heightCm }}</td>
                    <td><button type="button" class="btn btn-sm" (click)="showLabel(volume.id)">
                      <lucide-icon name="printer" size="13"/> {{ i18n.t('pack.label') }}</button></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }

        <h2 class="section-title">{{ i18n.t('pack.newVolume') }}</h2>
        <div class="form-grid">
          <div class="field"><label>{{ i18n.t('pack.weight') }}</label>
            <rk-number [(value)]="vWeight" [min]="0.1" [max]="50000" [decimals]="2" [stepValue]="0.5" aria="weight" /></div>
          <div class="field"><label>{{ i18n.t('pack.dimensions') }}</label>
            <div style="display:flex;gap:6px;align-items:center">
              <rk-number [(value)]="vLength" [min]="1" [max]="600" aria="length" />
              <span class="muted">×</span>
              <rk-number [(value)]="vWidth" [min]="1" [max]="600" aria="width" />
              <span class="muted">×</span>
              <rk-number [(value)]="vHeight" [min]="1" [max]="600" aria="height" />
            </div>
          </div>
        </div>
        <button type="button" class="btn" (click)="addVolume()" [disabled]="busy()">
          <lucide-icon name="plus" size="13"/> {{ i18n.t('pack.newVolume') }}</button>

        <hr style="border:none;border-top:1px solid var(--line-soft);margin:18px 0" />
        <div class="field" style="max-width:320px">
          <label>{{ i18n.t('dock.dockCode') }} ({{ i18n.t('ship.title') }})</label>
          <rk-combo [options]="dockOptions()" [value]="readyDock()" (change)="readyDock.set($event)" aria="dock" />
        </div>
        @if (orderError()) { <div class="error-box" role="alert">{{ orderError() }}</div> }
        <button type="button" class="btn btn-primary" style="width:100%" (click)="ready()" [disabled]="busy()">
          <lucide-icon name="truck" size="15"/> {{ i18n.t('pack.ready') }}</button>
      </rk-modal>
    }

    <!-- label preview modal -->
    @if (label(); as labelData) {
      <rk-modal [title]="i18n.t('pack.label') + ' · ' + labelData.code" (close)="label.set(null)">
        <div class="label-preview" [innerHtml]="labelData.svg"></div>
        <dl class="kv" style="margin:12px 0">
          <dt>{{ i18n.t('pack.label') }}</dt><dd class="mono">{{ labelData.addressLine }}</dd>
          <dt>{{ i18n.t('pack.weight') }}</dt><dd class="mono">{{ labelData.weightKg }} kg</dd>
          <dt>{{ i18n.t('pack.dimensions') }}</dt><dd class="mono">{{ labelData.dimensions }}</dd>
        </dl>
        <button type="button" class="btn btn-primary" style="width:100%" (click)="downloadZpl(labelData)">
          <lucide-icon name="printer" size="15"/> {{ i18n.t('pack.zpl') }}</button>
      </rk-modal>
    }
  `,
  styles: [`
    .label-preview { border: 1px solid var(--line); border-radius: var(--r-2); padding: 14px; background: #fff; }
    .label-preview :is(svg) { width: 100%; height: auto; display: block; }
  `],
})
export class PackingComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  warehouseStore = inject(WarehouseStore);
  toast = inject(ToastStore);
  sanitizer = inject(DomSanitizer);

  orders = signal<PackOrder[]>([]);
  shipments = signal<{ id: number; manifestCode: string; orderNumber: string; carrierName: string; status: string }[]>([]);
  docks = signal<{ id: number; code: string; name: string }[]>([]);
  loading = signal(true);
  busy = signal(false);

  order = signal<PackOrder | null>(null);
  volumes = signal<{ id: number; code: string; weightKg: number; lengthCm: number; widthCm: number; heightCm: number }[]>([]);
  vWeight = signal(10);
  vLength = signal(60);
  vWidth = signal(40);
  vHeight = signal(30);
  readyDock = signal('');
  orderError = signal('');

  label = signal<LabelData | null>(null);

  dockOptions = computed(() =>
    this.docks().filter(d => d.code).map(d => ({ value: String(d.id), label: d.code, detail: d.name })));

  async ngOnInit() {
    await this.load();
  }

  async load() {
    this.loading.set(true);
    const wh = this.warehouseStore.current();
    try {
      const [picked, packing, ready, docks] = await Promise.all([
        firstValueFrom(this.api.get<PackOrder[]>('/orders', { status: 'PICKED', warehouseId: wh?.id })),
        firstValueFrom(this.api.get<PackOrder[]>('/orders', { status: 'PACKING', warehouseId: wh?.id })),
        firstValueFrom(this.api.get<{ id: number; manifestCode: string; orderNumber: string; carrierName: string; status: string }[]>('/shipments')),
        wh ? firstValueFrom(this.api.get<{ id: number; code: string; name: string }[]>(`/warehouses/${wh.id}/docks`)) : Promise.resolve([]),
      ]);
      this.orders.set([...picked, ...packing]);
      this.shipments.set(ready);
      this.docks.set(docks);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  async openOrder(order: PackOrder) {
    this.order.set(order);
    this.orderError.set('');
    this.volumes.set([]);
    try {
      const list = await firstValueFrom(this.api.get<{ id: number; code: string; weightKg: number; lengthCm: number; widthCm: number; heightCm: number }[]>(
        `/orders/${order.id}/volumes`));
      this.volumes.set(list);
    } catch (e) {
      this.orderError.set((e as ApiFailure).message);
    }
  }

  async addVolume() {
    const order = this.order();
    if (!order) return;
    this.busy.set(true);
    this.orderError.set('');
    try {
      await firstValueFrom(this.api.post(`/orders/${order.id}/volumes`, {
        weightKg: this.vWeight(),
        lengthCm: this.vLength(),
        widthCm: this.vWidth(),
        heightCm: this.vHeight(),
      }));
      const list = await firstValueFrom(this.api.get<{ id: number; code: string; weightKg: number; lengthCm: number; widthCm: number; heightCm: number }[]>(
        `/orders/${order.id}/volumes`));
      this.volumes.set(list);
      this.toast.ok(this.i18n.t('pack.volumeAdded'));
    } catch (e) {
      this.orderError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async showLabel(volumeId: number) {
    try {
      const label = await firstValueFrom(this.api.get<LabelData>(`/volumes/${volumeId}/label`));
      this.label.set({ ...label, svg: this.sanitizer.bypassSecurityTrustHtml(label.svg as string) });
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    }
  }

  downloadZpl(label: LabelData) {
    const blob = new Blob([label.zpl], { type: 'text/plain' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${label.code}.zpl`;
    a.click();
    URL.revokeObjectURL(url);
    this.toast.ok(this.i18n.t('common.download') + ' · ' + label.code + '.zpl');
  }

  async ready() {
    const order = this.order();
    if (!order) return;
    this.busy.set(true);
    this.orderError.set('');
    try {
      await firstValueFrom(this.api.post(`/orders/${order.id}/ready`, {
        dockId: this.readyDock() ? Number(this.readyDock()) : undefined,
      }));
      this.toast.ok(this.i18n.t('pack.ready'));
      this.order.set(null);
      await this.load();
    } catch (e) {
      this.orderError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async dispatch(shipmentId: number) {
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.post(`/shipments/${shipmentId}/dispatch`));
      this.toast.ok(this.i18n.t('pack.dispatched'));
      await this.load();
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
