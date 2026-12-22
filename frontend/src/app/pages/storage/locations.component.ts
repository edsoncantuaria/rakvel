import { Component, inject, signal, OnInit, computed } from '@angular/core';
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
import { TableComponent, Column } from '../../ui/table';
import { NumberFieldComponent } from '../../ui/controls';


@Component({
  selector: 'rk-locations',
  standalone: true,
  imports: [FormsModule, IconsModule, ModalComponent, ComboComponent, TableComponent, NumberFieldComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('loc.title') }}</h1>
          <p class="sub muted tiny mono">{{ warehouseStore.current()?.code }}-RSD-R03-P02-N1-A</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="generateOpen.set(true)">
          <lucide-icon name="plus" size="15"/> {{ i18n.t('loc.generate') }}</button>
      </div>

      <div class="filters">
        <div class="field" style="min-width:180px">
          <label>{{ i18n.t('loc.zone') }}</label>
          <rk-combo [options]="zoneOptions()" [value]="zoneFilter()" (change)="zoneFilter.set($event); load()"
            aria="zone" placeholder="{{ i18n.t('common.all') }}" />
        </div>
        <div class="field" style="min-width:180px">
          <label>{{ i18n.t('common.status') }}</label>
          <rk-combo [options]="statusOptions()" [value]="statusFilter()" (change)="statusFilter.set($event); load()"
            aria="status" placeholder="{{ i18n.t('common.all') }}" />
        </div>
        <div class="field" style="min-width:180px">
          <label>{{ i18n.t('common.search') }}</label>
          <input class="input mono" [(ngModel)]="query" (change)="load()" placeholder="R03-P02…" />
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <rk-table [columns]="columns" [rows]="rows()" [pageSize]="20" />
      }
    </div>

    <!-- batch generation -->
    @if (generateOpen()) {
      <rk-modal [title]="i18n.t('loc.generate')" (close)="generateOpen.set(false)">
        <div class="form-grid">
          <div class="field span2"><label>{{ i18n.t('loc.zone') }}</label>
            <rk-combo [options]="storageZoneOptions()" [value]="gZone()" (change)="gZone.set($event)" aria="zone" /></div>
          <div class="field"><label>{{ i18n.t('loc.streets') }}</label>
            <rk-number [(value)]="gStreets" [min]="1" [max]="200" aria="streets" /></div>
          <div class="field"><label>{{ i18n.t('loc.buildings') }}</label>
            <rk-number [(value)]="gBuildings" [min]="1" [max]="200" aria="buildings" /></div>
          <div class="field"><label>{{ i18n.t('loc.levels') }}</label>
            <rk-number [(value)]="gLevels" [min]="1" [max]="20" aria="levels" /></div>
          <div class="field"><label>{{ i18n.t('loc.positions') }}</label>
            <input class="input mono" [(ngModel)]="gPositions" placeholder="A,B" /></div>
          <div class="field"><label>{{ i18n.t('loc.maxWeight') }}</label>
            <rk-number [(value)]="gWeight" [decimals]="1" [stepValue]="100" [min]="0" aria="max weight" /></div>
          <div class="field"><label>{{ i18n.t('loc.maxVolume') }}</label>
            <rk-number [(value)]="gVolume" [decimals]="1" [stepValue]="0.5" [min]="0" aria="max volume" /></div>
        </div>
        @if (gError()) { <div class="error-box" role="alert">{{ gError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="generateOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="generate()" [disabled]="busy()">
            {{ i18n.t('loc.generate') }}</button>
        </div>
      </rk-modal>
    }
  `,
})
export class LocationsComponent implements OnInit {

  columns: Column[] = [];

  i18n = inject(I18nService);
  api = inject(ApiService);
  warehouseStore = inject(WarehouseStore);
  toast = inject(ToastStore);

  rows = signal<Record<string, unknown>[]>([]);
  zones = signal<{ id: number; code: string; name: string; type: string }[]>([]);
  loading = signal(true);
  busy = signal(false);

  zoneFilter = signal('');
  statusFilter = signal('');
  query = signal('');

  generateOpen = signal(false);
  gZone = signal('');
  gStreets = signal(2);
  gBuildings = signal(6);
  gLevels = signal(4);
  gPositions = signal('A');
  gWeight = signal(1200);
  gVolume = signal(2.4);
  gError = signal('');

  zoneOptions = computed(() =>
    this.zones().map(z => ({ value: String(z.id), label: z.code, detail: z.name })));

  storageZoneOptions = computed(() =>
    this.zones().map(z => ({ value: z.code, label: z.code, detail: z.name })));

  statusOptions = computed(() => ['FREE', 'OCCUPIED', 'BLOCKED', 'INVENTORY']
    .map(s => ({ value: s, label: s })));

  buildColumns() {
    void this.i18n.lang();
    this.columns = [
      { key: 'code', label: this.i18n.t('common.address'), sortable: true, mono: true },
      { key: 'zone', label: this.i18n.t('loc.zone'), sortable: true },
      { key: 'zoneType', label: this.i18n.t('loc.type'), sortable: true },
      { key: 'status', label: this.i18n.t('common.status'), sortable: true },
      { key: 'maxWeightKg', label: this.i18n.t('loc.maxWeight'), numeric: true },
      { key: 'maxVolumeM3', label: this.i18n.t('loc.maxVolume'), numeric: true },
    ];
  }

  async ngOnInit() {
    this.buildColumns();
    await this.load();
  }

  async load() {
    const wh = this.warehouseStore.current();
    if (!wh) return;
    this.loading.set(true);
    try {
      const [locations, zones] = await Promise.all([
        firstValueFrom(this.api.get<{ content: Record<string, unknown>[] }>(`/warehouses/${wh.id}/locations`, {
          q: this.query() || undefined,
          zoneId: this.zoneFilter() || undefined,
          status: this.statusFilter() || undefined,
          size: 500,
        })),
        firstValueFrom(this.api.get<{ id: number; code: string; name: string; type: string }[]>(`/warehouses/${wh.id}/zones`)),
      ]);
      this.rows.set(locations.content);
      this.zones.set(zones);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  async generate() {
    const wh = this.warehouseStore.current();
    if (!wh || !this.gZone() || !this.gPositions()) {
      this.gError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.gError.set('');
    try {
      const result = await firstValueFrom(this.api.post<{ created: number; skipped: number }>(
        `/warehouses/${wh.id}/locations/generate`, {
          zoneCode: this.gZone(),
          streets: this.gStreets(),
          buildings: this.gBuildings(),
          levels: this.gLevels(),
          positions: this.gPositions(),
          maxWeightKg: this.gWeight(),
          maxVolumeM3: this.gVolume(),
        }));
      this.toast.ok(`${result.created} ${this.i18n.t('loc.generated')} · ${result.skipped} ${this.i18n.t('loc.skipped')}`);
      this.generateOpen.set(false);
      await this.load();
    } catch (e) {
      this.gError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
