import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiService } from './api.service';
import { WarehouseStore } from './warehouse.store';

export interface Depositor {
  id: number;
  name: string;
  taxId: string;
  email?: string;
  phone?: string;
  address?: string;
  active?: boolean;
  contract?: {
    id: number;
    number: string;
    startsOn: string;
    endsOn: string;
    monthlyMinimum: number;
    active: boolean;
    tariffLines: { id: number; service: string; price: number }[];
  };
}

export interface Sku {
  id: number;
  code: string;
  description: string;
  ean?: string;
  unit: string;
  lotControlled: boolean;
  expiryControlled: boolean;
  abcClass?: string;
  palletFactor?: number;
}

export interface LocationRow {
  id: number;
  code: string;
  zone: string;
  zoneType: string;
  status: string;
  street: string;
  building: string;
  level: string;
  position: string;
  maxWeightKg?: number;
  maxVolumeM3?: number;
  tempMinC?: number | null;
  tempMaxC?: number | null;
}

/** Cached master data for combo options across pages. */
@Injectable({ providedIn: 'root' })
export class MasterStore {

  depositors = signal<Depositor[]>([]);
  skus = signal<Sku[]>([]);
  locations = signal<LocationRow[]>([]);

  warehouse = inject(WarehouseStore);
  api = inject(ApiService);

  depositorOptions = computed(() =>
    this.depositors().map(d => ({ value: String(d.id), label: d.name, detail: d.taxId })));

  skuOptions = computed(() =>
    this.skus().map(s => ({ value: String(s.id), label: s.code, detail: s.description })));

  storageLocationOptions = computed(() =>
    this.locations()
      .filter(l => ['PICKING', 'RESERVE', 'COLD'].includes(l.zoneType))
      .map(l => ({ value: l.code, label: l.code, detail: l.zone })));

  anyLocationOptions = computed(() =>
    this.locations().map(l => ({ value: l.code, label: l.code, detail: l.zone })));

  async loadDepositors(): Promise<Depositor[]> {
    const list = await firstValueFrom(this.api.get<Depositor[]>('/depositors'));
    this.depositors.set(list);
    return list;
  }

  async loadSkus(depositorId?: number): Promise<Sku[]> {
    const list = await firstValueFrom(this.api.get<Sku[]>('/skus',
      depositorId ? { depositorId } : undefined));
    this.skus.set(list);
    return list;
  }

  async loadLocations(warehouseId?: number): Promise<LocationRow[]> {
    const whId = warehouseId ?? this.warehouse.current()?.id;
    if (!whId) {
      this.locations.set([]);
      return [];
    }
    const res = await firstValueFrom(this.api.get<{ content: LocationRow[] }>(
      `/warehouses/${whId}/locations`, { size: 2000 }));
    this.locations.set(res.content);
    return res.content;
  }
}
