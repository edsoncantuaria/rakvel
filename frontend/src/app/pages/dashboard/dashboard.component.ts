import { Component, computed, inject, signal, OnInit } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { WarehouseStore } from '../../core/warehouse.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { firstValueFrom } from 'rxjs';

interface ElevationStreet {
  [building: string]: { code: string; level: string; status: string; zoneType: string }[];
}

interface Overview {
  elevation: Record<string, ElevationStreet>;
  totals: { free: number; occupied: number; blocked: number; inventory: number; occupancyPct: number };
  docksToday: { id: number; dockCode: string; carrierName: string; startsAt: string; status: string }[];
  asnsReceiving: { number: string; depositorName: string; items: number }[];
  putawayPending: { id: number; sku: string; qty: number; suggestedLocation: string }[];
  putawayPendingCount: number;
  waves: { code: string; status: string; pickTasks: number; picked: number }[];
  expiring30: { sku: string; locationCode: string; lotCode: string; expiryDate: string; daysLeft: number; qty: number }[];
}

@Component({
  selector: 'rk-dashboard',
  standalone: true,
  imports: [FormsModule, DatePipe, IconsModule],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('dash.title') }}</h1>
          <p class="sub muted tiny">{{ warehouseStore.current()?.name }}</p>
        </div>
        <div class="head-stats">
          <div class="stat">
            <span class="stat-num mono">{{ data()?.totals?.occupancyPct ?? 0 }}%</span>
            <span class="tiny muted">{{ i18n.t('dash.occupancyPct') }}</span>
          </div>
          <div class="stat">
            <span class="stat-num mono">{{ data()?.putawayPendingCount ?? 0 }}</span>
            <span class="tiny muted">{{ i18n.t('dash.putawayQueue') }}</span>
          </div>
          <div class="stat">
            <span class="stat-num mono">{{ data()?.expiring30?.length ?? 0 }}</span>
            <span class="tiny muted">{{ i18n.t('dash.expiring') }}</span>
          </div>
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else if (error()) {
        <div class="error-box" role="alert">{{ error() }}</div>
      } @else {
        @if (data(); as d) {

        <!-- occupancy map: street elevation, fill scaleY cascade -->
        <section>
          <h2 class="section-title">{{ i18n.t('dash.occupancy') }}</h2>
          <p class="tiny muted" style="margin:0 0 10px">{{ i18n.t('dash.occupancySub') }}</p>
          <div class="card card-pad" style="overflow-x:auto">
            <div class="map">
              @for (street of streets(); track street.name) {
                <div class="map-street">
                  <span class="map-street-label mono">{{ street.name }}</span>
                  <div class="map-buildings">
                    @for (building of street.buildings; track building.name) {
                      <div class="map-building" [attr.title]="building.cells.length ? building.cells[0].code : ''">
                        <span class="mono tiny map-b-label">{{ building.name }}</span>
                        @for (cell of building.cells; track cell.code) {
                          <div class="map-cell" [class]="'cell-' + cell.status.toLowerCase()"
                            (click)="openCell(cell)" role="button" tabindex="0"
                            (keydown.enter)="openCell(cell)"
                            [attr.aria-label]="cell.code + ' ' + cell.status">
                            <div class="map-fill"></div>
                          </div>
                        }
                      </div>
                    }
                  </div>
                </div>
              } @empty {
                <div class="empty">
                  <strong>{{ i18n.t('common.empty') }}</strong>
                  {{ i18n.t('common.emptyCta') }}
                </div>
              }
            </div>
            <div class="map-legend tiny muted">
              <span><i class="lg lg-free"></i> {{ i18n.t('dash.free') }}</span>
              <span><i class="lg lg-occupied"></i> {{ i18n.t('dash.occupied') }}</span>
              <span><i class="lg lg-blocked"></i> {{ i18n.t('dash.blocked') }}</span>
              <span><i class="lg lg-inventory"></i> {{ i18n.t('dash.inventoryLoc') }}</span>
            </div>
          </div>
        </section>

        <!-- queues row -->
        <div class="dash-grid">
          <section class="card card-pad">
            <h2 class="section-title">{{ i18n.t('dash.docksToday') }}</h2>
            @if (d.docksToday.length === 0) {
              <p class="tiny muted">{{ i18n.t('dash.emptyDocks') }}</p>
            } @else {
              <ul class="queue-list">
                @for (dock of d.docksToday; track dock.id) {
                  <li>
                    <span class="mono">{{ dock.dockCode }}</span>
                    <span class="tiny">{{ dock.carrierName }}</span>
                    <span class="tiny muted mono">{{ dock.startsAt | date:'HH:mm' }}</span>
                  </li>
                }
              </ul>
            }
          </section>

          <section class="card card-pad">
            <h2 class="section-title">{{ i18n.t('dash.receiptQueue') }}</h2>
            @if (d.asnsReceiving.length === 0) {
              <p class="tiny muted">{{ i18n.t('dash.emptyQueue') }}</p>
            } @else {
              <ul class="queue-list">
                @for (asn of d.asnsReceiving; track asn.number) {
                  <li>
                    <span class="mono">{{ asn.number }}</span>
                    <span class="tiny">{{ asn.depositorName }}</span>
                    <span class="tiny muted">{{ asn.items }} {{ i18n.t('asn.items') }}</span>
                  </li>
                }
              </ul>
            }
          </section>

          <section class="card card-pad">
            <h2 class="section-title">{{ i18n.t('dash.putawayQueue') }}</h2>
            @if (d.putawayPending.length === 0) {
              <p class="tiny muted">{{ i18n.t('dash.emptyQueue') }}</p>
            } @else {
              <ul class="queue-list">
                @for (task of d.putawayPending; track task.id) {
                  <li>
                    <span class="mono">{{ task.sku }}</span>
                    <span class="tiny muted">× {{ task.qty }}</span>
                    <span class="mono tiny highlight-sug">→ {{ task.suggestedLocation }}</span>
                  </li>
                }
              </ul>
            }
          </section>

          <section class="card card-pad">
            <h2 class="section-title">{{ i18n.t('dash.waves') }}</h2>
            @if (d.waves.length === 0) {
              <p class="tiny muted">{{ i18n.t('dash.emptyQueue') }}</p>
            } @else {
              <ul class="queue-list">
                @for (wave of d.waves; track wave.code) {
                  <li>
                    <span class="mono">{{ wave.code }}</span>
                    <span class="tiny muted">{{ wave.picked }}/{{ wave.pickTasks }} {{ i18n.t('dash.pickProgress') }}</span>
                  </li>
                }
              </ul>
            }
          </section>

          <section class="card card-pad">
            <h2 class="section-title">{{ i18n.t('dash.expiring') }}</h2>
            @if (d.expiring30.length === 0) {
              <p class="tiny muted">{{ i18n.t('dash.emptyQueue') }}</p>
            } @else {
              <ul class="queue-list">
                @for (item of d.expiring30; track item.sku + item.locationCode) {
                  <li>
                    <span class="mono">{{ item.sku }}</span>
                    <span class="mono tiny">{{ item.locationCode }}</span>
                    <span class="tiny warn-text">{{ item.daysLeft }} {{ i18n.t('stock.daysLeft') }}</span>
                  </li>
                }
              </ul>
            }
          </section>
        </div>
        }
      }

      <!-- address contents on click -->
      @if (cellDetail(); as cell) {
        <div class="overlay" (click)="cellDetail.set(null)">
          <div class="modal" role="dialog" aria-modal="true">
            <div class="modal-head">
              <h3 class="mono">{{ cell.code }}</h3>
              <button type="button" class="btn btn-ghost btn-sm" (click)="cellDetail.set(null)">✕</button>
            </div>
            <div class="modal-body">
              <p class="tiny muted">{{ cell.zoneType }}</p>
              @if (cellLoading()) {
                <div class="loading"><span class="spinner"></span></div>
              } @else if (cellStock().length === 0) {
                <p class="muted">{{ i18n.t('dash.free') }}</p>
              } @else {
                <ul class="queue-list">
                  @for (s of cellStock(); track s.id) {
                    <li>
                      <span class="mono">{{ s.sku }}</span>
                      <span class="tiny">× {{ s.qty }}</span>
                      @if (s.lotCode) { <span class="tiny muted mono">{{ s.lotCode }}</span> }
                    </li>
                  }
                </ul>
              }
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .head-stats { display: flex; gap: 22px; }
    .stat { display: flex; flex-direction: column; align-items: flex-end; }
    .stat-num { font-size: 22px; font-weight: 600; }
    .map { display: flex; gap: 22px; min-width: 0; }
    .map-street { display: flex; flex-direction: column; gap: 6px; }
    .map-street-label { font-size: 10.5px; color: var(--steel); font-weight: 600; }
    .map-buildings { display: flex; gap: 8px; }
    .map-building {
      display: flex;
      flex-direction: column-reverse;
      gap: 2px;
      background: var(--surface);
      border: 1px solid var(--line-soft);
      border-radius: var(--r-1);
      padding: 4px;
    }
    .map-b-label { text-align: center; color: var(--ink-3); font-size: 9px; }
    .map-cell {
      width: 26px;
      height: 13px;
      background: var(--ground);
      border: 1px solid var(--line-soft);
      border-radius: 1px;
      overflow: hidden;
      cursor: pointer;
    }
    .map-fill {
      height: 100%;
      background: var(--line);
      transform: scaleY(0);
      transform-origin: bottom;
      animation: fill-rise 420ms var(--ease) forwards;
    }
    @keyframes fill-rise { to { transform: scaleY(1); } }
    .cell-free .map-fill { background: var(--line-soft); }
    .cell-occupied .map-fill { background: var(--ok); }
    .cell-blocked .map-fill { background: var(--error); }
    .cell-inventory .map-fill { background: var(--tag); }
    .map-cell:hover { outline: 1.5px solid var(--beam); }
    .map-legend { display: flex; gap: 16px; margin-top: 10px; align-items: center; }
    .lg { display: inline-block; width: 10px; height: 10px; border-radius: 2px; margin-right: 5px; vertical-align: -1px; }
    .lg-free { background: var(--line-soft); }
    .lg-occupied { background: var(--ok); }
    .lg-blocked { background: var(--error); }
    .lg-inventory { background: var(--tag); }
    .dash-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
      gap: 14px;
      margin-top: 22px;
    }
    .queue-list { list-style: none; margin: 0; padding: 0; }
    .queue-list li {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 7px 0;
      border-bottom: 1px solid var(--line-soft);
      font-size: 13px;
    }
    .queue-list li:last-child { border-bottom: none; }
    .warn-text { color: #7A5B00; font-weight: 600; }
    .highlight-sug { color: var(--steel); }
    @media (prefers-reduced-motion: reduce) {
      .map-fill { animation: none; transform: none; }
    }
  `],
})
export class DashboardComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  warehouseStore = inject(WarehouseStore);
  toast = inject(ToastStore);

  data = signal<Overview | null>(null);
  loading = signal(true);
  error = signal('');

  cellDetail = signal<{ code: string; zoneType: string } | null>(null);
  cellStock = signal<{ id: number; sku: string; qty: number; lotCode: string }[]>([]);
  cellLoading = signal(false);

  streets = computed(() => {
    const elevation = this.data()?.elevation ?? {};
    return Object.entries(elevation).map(([name, buildings]) => ({
      name,
      buildings: Object.entries(buildings).map(([bname, cells]) => ({
        name: bname,
        cells: cells.slice().sort((a, b) => Number(a.level.replace(/\D/g, '')) - Number(b.level.replace(/\D/g, ''))),
      })).sort((a, b) => a.name.localeCompare(b.name)),
    }));
  });

  async ngOnInit() {
    if (!this.warehouseStore.current()) {
      try {
        await this.warehouseStore.load();
      } catch {
        // load() below reports the error in the page panel
      }
    }
    await this.load();
  }

  async load() {
    const wh = this.warehouseStore.current();
    if (!wh) {
      this.error.set(this.i18n.t('common.error'));
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    this.error.set('');
    try {
      const overview = await firstValueFrom(this.api.get<Overview>('/dashboard/overview', { warehouseId: wh.id }));
      this.data.set(overview);
    } catch (e) {
      this.error.set((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  async openCell(cell: { code: string; zoneType: string }) {
    this.cellDetail.set(cell);
    this.cellLoading.set(true);
    this.cellStock.set([]);
    try {
      const balances = await firstValueFrom(this.api.get<{ sku: string; qty: number; lotCode: string; id: number }[]>(
        '/stock', { location: cell.code }));
      this.cellStock.set(balances);
    } catch {
      this.cellStock.set([]);
    } finally {
      this.cellLoading.set(false);
    }
  }
}
