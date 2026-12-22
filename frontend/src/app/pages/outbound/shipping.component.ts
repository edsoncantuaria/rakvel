import { Component, inject, signal, OnInit } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent } from '../../ui/overlay';
import { TableComponent, Column } from '../../ui/table';

interface ManifestLine {
  shipmentId: number;
  orderNumber: string;
  depositorName: string;
  carrier: string;
  status: string;
  volumeCount: number;
  totalWeightKg: number;
  volumes: { code: string; weightKg: number; dimensions: string }[];
}

@Component({
  selector: 'rk-shipping',
  standalone: true,
  imports: [IconsModule, ModalComponent, TableComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('ship.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('pack.manifest') }} · {{ i18n.t('pack.dispatch') }}</p>
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <rk-table [columns]="columns" [rows]="shipments()" [pageSize]="14" (rowClick)="openManifest($event)" />
      }

      @if (manifestCode()) {
        <rk-modal class="wide" [title]="i18n.t('pack.manifest') + ' · ' + manifestCode()" (close)="manifestCode.set(null)">
          @for (line of manifest(); track line.shipmentId) {
            <div class="card card-pad" style="margin-bottom:12px">
              <div class="toolbar" style="margin-bottom:8px">
                <strong class="mono">{{ line.orderNumber }}</strong>
                <span class="tiny muted">{{ line.depositorName }} · {{ line.carrier }}</span>
                <span class="tag" [class.ok]="line.status === 'DISPATCHED'">{{ line.status }}</span>
              </div>
              <div class="table-wrap">
                <table class="rk">
                  <thead><tr>
                    <th>{{ i18n.t('pack.label') }}</th>
                    <th class="num">{{ i18n.t('pack.weight') }}</th>
                    <th>{{ i18n.t('pack.dimensions') }}</th>
                  </tr></thead>
                  <tbody>
                    @for (volume of line.volumes; track volume.code) {
                      <tr>
                        <td class="mono">{{ volume.code }}</td>
                        <td class="num">{{ volume.weightKg }} kg</td>
                        <td class="mono tiny">{{ volume.dimensions }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
          }
        </rk-modal>
      }
    </div>
  `,
})
export class ShippingComponent implements OnInit {

  columns: Column[] = [];

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);

  shipments = signal<Record<string, unknown>[]>([]);
  loading = signal(true);

  manifestCode = signal<string | null>(null);
  manifest = signal<ManifestLine[]>([]);

  buildColumns() {
    void this.i18n.lang();
    this.columns = [
      { key: 'manifestCode', label: this.i18n.t('pack.manifest'), sortable: true, mono: true },
      { key: 'orderNumber', label: this.i18n.t('order.number'), sortable: true, mono: true },
      { key: 'carrierName', label: this.i18n.t('common.carrier'), sortable: true },
      { key: 'status', label: this.i18n.t('common.status'), sortable: true },
      { key: 'dispatchedAt', label: this.i18n.t('common.date') },
    ];
  }

  async ngOnInit() {
    this.buildColumns();
    await this.load();
  }

  async load() {
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<Record<string, unknown>[]>('/shipments'));
      this.shipments.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  async openManifest(row: Record<string, unknown>) {
    const code = String(row['manifestCode']);
    try {
      const lines = await firstValueFrom(this.api.get<ManifestLine[]>(`/manifests/${code}`));
      this.manifest.set(lines);
      this.manifestCode.set(code);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    }
  }
}
