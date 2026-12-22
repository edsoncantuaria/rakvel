import { Injectable, signal, computed } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiService } from './api.service';

export interface Warehouse {
  id: number;
  code: string;
  name: string;
  city?: string;
  locationCount?: number;
  occupiedCount?: number;
}

/** Selected warehouse (yellow tag in the rail), persisted per session. */
@Injectable({ providedIn: 'root' })
export class WarehouseStore {

  readonly warehouses = signal<Warehouse[]>([]);
  readonly currentId = signal<number | null>(Number(localStorage.getItem('rakvel.wh') || 0) || null);
  readonly current = computed<Warehouse | null>(() =>
    this.warehouses().find(w => w.id === this.currentId()) ?? this.warehouses()[0] ?? null);

  constructor(private api: ApiService) {}

  async load(): Promise<Warehouse[]> {
    const list = await firstValueFrom(this.api.get<Warehouse[]>('/warehouses'));
    this.warehouses.set(list);
    if (!this.current() && list.length) {
      this.select(list[0].id);
    }
    return list;
  }

  select(id: number) {
    this.currentId.set(id);
    localStorage.setItem('rakvel.wh', String(id));
  }
}
