import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { WarehouseStore, Warehouse } from '../../core/warehouse.store';
import { IconsModule } from '../../ui/icons.module';

import { ComboComponent } from '../../ui/combo';

@Component({
  selector: 'rk-warehouses',
  standalone: true,
  imports: [FormsModule, IconsModule, ComboComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('wh.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.flow.storageDesc') }}</p>
        </div>
      </div>

      <div class="wh-grid">
        <!-- warehouses -->
        <section class="card label-card">
          <div class="label-body">
            <h2 class="section-title">{{ i18n.t('nav.warehouse') }}</h2>
            <div class="form-grid">
              <div class="field"><label>{{ i18n.t('wh.code') }}</label>
                <input class="input mono" [(ngModel)]="wCode" placeholder="SP1" /></div>
              <div class="field"><label>{{ i18n.t('wh.name') }}</label>
                <input class="input" [(ngModel)]="wName" /></div>
              <div class="field"><label>{{ i18n.t('wh.city') }}</label>
                <input class="input" [(ngModel)]="wCity" /></div>
              <div class="field"><label>{{ i18n.t('common.address') }}</label>
                <input class="input" [(ngModel)]="wAddress" /></div>
            </div>
            @if (wError()) { <div class="error-box" role="alert">{{ wError() }}</div> }
            <button type="button" class="btn btn-primary" (click)="createWarehouse()" [disabled]="busy()">
              <lucide-icon name="plus" size="14"/> {{ i18n.t('common.create') }}</button>

            <ul class="wh-list">
              @for (warehouse of warehouseStore.warehouses(); track warehouse.id) {
                <li (click)="warehouseStore.select(warehouse.id)"
                  [class.active]="warehouseStore.current()?.id === warehouse.id">
                  <span class="mono wh-code">{{ warehouse.code }}</span>
                  <span class="tiny">{{ warehouse.name }}</span>
                  <span class="tiny muted mono">{{ warehouse.locationCount ?? 0 }}</span>
                </li>
              }
            </ul>
          </div>
        </section>

        <!-- zones -->
        <section class="card label-card">
          <div class="label-body">
            <h2 class="section-title">{{ i18n.t('wh.zones') }}</h2>
            <p class="tiny muted" style="margin-top:0">{{ warehouseStore.current()?.name }}</p>
            <div class="form-grid">
              <div class="field"><label>{{ i18n.t('wh.zoneCode') }}</label>
                <input class="input mono" [(ngModel)]="zCode" placeholder="RSD" /></div>
              <div class="field"><label>{{ i18n.t('wh.zoneName') }}</label>
                <input class="input" [(ngModel)]="zName" /></div>
              <div class="field span2"><label>{{ i18n.t('loc.type') }}</label>
                <rk-combo [options]="zoneTypeOptions()" [value]="zType()" (change)="zType.set($event)" aria="zone type" /></div>
            </div>
            @if (zError()) { <div class="error-box" role="alert">{{ zError() }}</div> }
            <button type="button" class="btn btn-primary" (click)="createZone()" [disabled]="busy()">
              <lucide-icon name="plus" size="14"/> {{ i18n.t('common.create') }}</button>

            <ul class="wh-list">
              @for (zone of zones(); track zone.id) {
                <li>
                  <span class="mono wh-code">{{ zone.code }}</span>
                  <span class="tiny">{{ zone.name }}</span>
                  <span class="tag neutral">{{ zone.type }}</span>
                </li>
              } @empty {
                <li class="tiny muted">{{ i18n.t('common.empty') }}</li>
              }
            </ul>
          </div>
        </section>
      </div>
    </div>
  `,
  styles: [`
    .wh-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
    @media (max-width: 900px) { .wh-grid { grid-template-columns: 1fr; } }
    .wh-list { list-style: none; margin: 16px 0 0; padding: 0; }
    .wh-list li {
      display: flex; align-items: center; gap: 10px;
      padding: 8px 10px; border-bottom: 1px solid var(--line-soft);
      cursor: pointer; border-radius: var(--r-1);
      transition: background var(--t-fast) var(--ease);
    }
    .wh-list li:hover { background: var(--surface); }
    .wh-list li.active { background: var(--steel-soft); }
    .wh-code { font-weight: 700; color: var(--steel); min-width: 44px; }
  `],
})
export class WarehousesComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  warehouseStore = inject(WarehouseStore);
  toast = inject(ToastStore);

  zones = signal<{ id: number; code: string; name: string; type: string }[]>([]);
  busy = signal(false);

  wCode = signal('');
  wName = signal('');
  wCity = signal('');
  wAddress = signal('');
  wError = signal('');

  zCode = signal('');
  zName = signal('');
  zType = signal('RESERVE');
  zError = signal('');

  zoneTypeOptions = computed(() => [
    { value: 'RECEIVING', label: 'Receiving' },
    { value: 'RESERVE', label: 'Reserve' },
    { value: 'PICKING', label: 'Picking' },
    { value: 'QUARANTINE', label: 'Quarantine' },
    { value: 'SHIPPING', label: 'Expedition' },
    { value: 'COLD', label: 'Refrigerated' },
  ]);

  async ngOnInit() {
    await this.reload();
    const wh = this.warehouseStore.current();
    if (wh) await this.loadZones();
  }

  async reload() {
    await this.warehouseStore.load();
  }

  async loadZones() {
    const wh = this.warehouseStore.current();
    if (!wh) return;
    try {
      const list = await firstValueFrom(this.api.get<{ id: number; code: string; name: string; type: string }[]>(
        `/warehouses/${wh.id}/zones`));
      this.zones.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    }
  }

  async createWarehouse() {
    if (!this.wCode() || !this.wName()) {
      this.wError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.wError.set('');
    try {
      await firstValueFrom(this.api.post('/warehouses', {
        code: this.wCode(),
        name: this.wName(),
        city: this.wCity() || undefined,
        address: this.wAddress() || undefined,
      }));
      this.toast.ok(this.i18n.t('common.confirm'));
      this.wCode.set('');
      this.wName.set('');
      this.wCity.set('');
      this.wAddress.set('');
      await this.reload();
    } catch (e) {
      this.wError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async createZone() {
    const wh = this.warehouseStore.current();
    if (!wh || !this.zCode() || !this.zName()) {
      this.zError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.zError.set('');
    try {
      await firstValueFrom(this.api.post(`/warehouses/${wh.id}/zones`, {
        code: this.zCode(),
        name: this.zName(),
        type: this.zType(),
      }));
      this.toast.ok(this.i18n.t('common.confirm'));
      this.zCode.set('');
      this.zName.set('');
      await this.loadZones();
    } catch (e) {
      this.zError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
