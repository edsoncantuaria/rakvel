import { Component, inject, signal, OnInit, computed, viewChild, ElementRef } from '@angular/core';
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

interface Wave {
  id: number;
  code: string;
  criteria: string;
  status: string;
  allocationRule: string;
  pickTasks: number;
  picked: number;
}

interface PickTask {
  id: number;
  sequence: number;
  locationCode: string;
  sku: string;
  skuDescription: string;
  lotCode?: string;
  qty: number;
  orderNumber: string;
  status: string;
}

@Component({
  selector: 'rk-waves',
  standalone: true,
  imports: [FormsModule, IconsModule, ModalComponent, ComboComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('wave.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.flow.outboundDesc') }}</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <lucide-icon name="layers" size="15"/> {{ i18n.t('wave.new') }}</button>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('wave.new') }}</th>
              <th>{{ i18n.t('wave.criteria') }}</th>
              <th>{{ i18n.t('wave.rule') }}</th>
              <th class="num">{{ i18n.t('dash.pickProgress') }}</th>
              <th>{{ i18n.t('common.status') }}</th>
              <th></th>
            </tr></thead>
            <tbody>
              @for (wave of waves(); track wave.id) {
                <tr>
                  <td class="mono">{{ wave.code }}</td>
                  <td class="tiny">{{ wave.criteria }}</td>
                  <td><span class="tag info">{{ wave.allocationRule }}</span></td>
                  <td class="num">{{ wave.picked }}/{{ wave.pickTasks }}</td>
                  <td><span class="tag" [class.info]="wave.status === 'RELEASED'"
                    [class.warn]="wave.status === 'IN_PROGRESS'" [class.ok]="wave.status === 'DONE'">{{ wave.status }}</span></td>
                  <td><button type="button" class="btn btn-primary btn-sm" (click)="openWave(wave)">
                    {{ i18n.t('wave.pickList') }}</button></td>
                </tr>
              } @empty {
                <tr><td colspan="6"><div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('common.emptyCta') }}</div></td></tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>

    <!-- form wave -->
    @if (newOpen()) {
      <rk-modal [title]="i18n.t('wave.new')" (close)="newOpen.set(false)">
        <div class="form-grid">
          <div class="field"><label>{{ i18n.t('common.carrier') }} <span class="muted">({{ i18n.t('common.optional') }})</span></label>
            <input class="input" [(ngModel)]="wCarrier" /></div>
          <div class="field"><label>{{ i18n.t('order.priority') }}</label>
            <rk-combo [options]="priorityOptions()" [value]="wPriority()" (change)="wPriority.set($event)"
              aria="priority" placeholder="{{ i18n.t('common.all') }}" /></div>
          <div class="field"><label>{{ i18n.t('wave.rule') }}</label>
            <rk-combo [options]="ruleOptions()" [value]="wRule()" (change)="wRule.set($event)" aria="rule" /></div>
        </div>
        @if (wError()) { <div class="error-box" role="alert">{{ wError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="newOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="create()" [disabled]="busy()">
            {{ i18n.t('wave.new') }}</button>
        </div>
      </rk-modal>
    }

    <!-- pick list modal -->
    @if (wave(); as currentWave) {
      <rk-modal class="wide" [title]="currentWave.code + ' · ' + currentWave.criteria" (close)="wave.set(null)">
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('wave.sequence') }}</th>
              <th>{{ i18n.t('common.address') }}</th>
              <th>{{ i18n.t('common.sku') }}</th>
              <th>{{ i18n.t('common.lot') }}</th>
              <th class="num">{{ i18n.t('common.qty') }}</th>
              <th>{{ i18n.t('order.number') }}</th>
              <th></th>
            </tr></thead>
            <tbody>
              @for (task of tasks(); track task.id) {
                <tr [class.active-row]="task.status !== 'PENDING'">
                  <td class="mono">{{ task.sequence }}</td>
                  <td class="mono" style="font-weight:600;color:var(--steel)">{{ task.locationCode }}</td>
                  <td class="mono">{{ task.sku }}</td>
                  <td class="mono tiny">{{ task.lotCode || '—' }}</td>
                  <td class="num">{{ task.qty }}</td>
                  <td class="mono tiny">{{ task.orderNumber }}</td>
                  <td>
                    @if (task.status === 'PENDING') {
                      <button type="button" class="btn btn-primary btn-sm" (click)="openPick(task)">
                        {{ i18n.t('wave.confirmPick') }}</button>
                    } @else {
                      <span class="tag" [class.ok]="task.status === 'PICKED'" [class.error]="task.status === 'SHORT'">
                        {{ task.status }}</span>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </rk-modal>
    }

    <!-- confirm pick modal -->
    @if (pickTask(); as task) {
      <rk-modal [title]="i18n.t('wave.confirmPick') + ' #' + task.sequence" (close)="pickTask.set(null)">
        <dl class="kv" style="margin-bottom:12px">
          <dt>{{ i18n.t('common.address') }}</dt><dd class="mono" style="color:var(--steel);font-weight:700">{{ task.locationCode }}</dd>
          <dt>{{ i18n.t('common.sku') }}</dt><dd class="mono">{{ task.sku }}</dd>
          <dt>{{ i18n.t('common.lot') }}</dt><dd class="mono">{{ task.lotCode || '—' }}</dd>
          <dt>{{ i18n.t('common.qty') }}</dt><dd class="mono">{{ task.qty }}</dd>
        </dl>

        <div class="field">
          <label>{{ i18n.t('wave.readAddress') }}</label>
          <input #addressField class="input scan-input" [(ngModel)]="pAddress" (keydown.enter)="focusSku()" autofocus />
        </div>
        <div class="field">
          <label>{{ i18n.t('wave.readSku') }}</label>
          <input #skuField class="input scan-input" [(ngModel)]="pSku" (keydown.enter)="submitPick()" />
        </div>
        <div class="field">
          <label>{{ i18n.t('wave.pickedQty') }}</label>
          <input class="input mono" inputmode="decimal" [(ngModel)]="pQty" />
        </div>
        <div class="field">
          <label>{{ i18n.t('wave.shortPick') }} — {{ i18n.t('wave.shortReason') }} <span class="muted">({{ i18n.t('common.optional') }})</span></label>
          <input class="input" [(ngModel)]="pShortReason" />
        </div>

        @if (pError()) { <div class="error-box" role="alert">{{ pError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="pickTask.set(null)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="submitPick()" [disabled]="busy()">
            {{ i18n.t('wave.confirmPick') }}</button>
        </div>
      </rk-modal>
    }
  `,
})
export class WavesComponent implements OnInit {

  addressField = viewChild<ElementRef<HTMLInputElement>>('addressField');
  skuField = viewChild<ElementRef<HTMLInputElement>>('skuField');

  i18n = inject(I18nService);
  api = inject(ApiService);
  warehouseStore = inject(WarehouseStore);
  toast = inject(ToastStore);

  waves = signal<Wave[]>([]);
  loading = signal(true);
  busy = signal(false);

  newOpen = signal(false);
  wCarrier = signal('');
  wPriority = signal('');
  wRule = signal('FEFO');
  wError = signal('');

  wave = signal<Wave | null>(null);
  tasks = signal<PickTask[]>([]);

  pickTask = signal<PickTask | null>(null);
  pAddress = signal('');
  pSku = signal('');
  pQty = signal('');
  pShortReason = signal('');
  pError = signal('');

  priorityOptions = computed(() => ['', 'LOW', 'NORMAL', 'HIGH', 'URGENT']
    .map(p => ({ value: p, label: p || this.i18n.t('common.all') })));

  ruleOptions = computed(() => [
    { value: 'FEFO', label: 'FEFO' },
    { value: 'FIFO', label: 'FIFO' },
  ]);

  async ngOnInit() {
    await this.load();
  }

  async load() {
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<Wave[]>('/waves'));
      this.waves.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  openNew() {
    this.wError.set('');
    this.newOpen.set(true);
  }

  async create() {
    const wh = this.warehouseStore.current();
    if (!wh) return;
    this.busy.set(true);
    this.wError.set('');
    try {
      const result = await firstValueFrom(this.api.post<{ code: string }>('/waves', {
        warehouseId: wh.id,
        carrier: this.wCarrier() || undefined,
        priority: this.wPriority() || undefined,
        allocationRule: this.wRule(),
      }));
      this.toast.ok(this.i18n.t('wave.created'));
      this.newOpen.set(false);
      await this.load();
      const wave = this.waves().find(w => w.code === result.code);
      if (wave) this.openWave(wave);
    } catch (e) {
      const failure = e as ApiFailure;
      this.wError.set(failure.code === 'no_orders' ? this.i18n.t('wave.noOrders') : failure.message);
    } finally {
      this.busy.set(false);
    }
  }

  async openWave(wave: Wave) {
    this.wave.set(wave);
    const detail = await firstValueFrom(this.api.get<{ pickTasks: PickTask[] }>(`/waves/${wave.id}`));
    this.tasks.set(detail.pickTasks);
  }

  async openPick(task: PickTask) {
    // Replace the pick list with the confirmation dialog so only one dialog stays active.
    this.wave.set(null);
    this.pickTask.set(task);
    this.pAddress.set('');
    this.pSku.set('');
    this.pQty.set(String(task.qty));
    this.pShortReason.set('');
    this.pError.set('');
    setTimeout(() => this.addressField()?.nativeElement.focus());
  }

  focusSku() {
    this.skuField()?.nativeElement.focus();
  }

  async submitPick() {
    const task = this.pickTask();
    if (!task || this.busy()) return;
    this.busy.set(true);
    this.pError.set('');
    try {
      const result = await firstValueFrom(this.api.post<{ status: string }>(`/pick-tasks/${task.id}/confirm`, {
        location: this.pAddress().trim().toUpperCase(),
        sku: this.pSku().trim().toUpperCase(),
        qty: Number(this.pQty()) || 0,
        shortReason: this.pShortReason() || undefined,
      }));
      if (result.status === 'SHORT') {
        this.toast.error(this.i18n.t('wave.shortDone'));
      } else {
        this.toast.ok(this.i18n.t('wave.pickDone'));
      }
      this.pickTask.set(null);
      const wave = this.wave();
      if (wave) await this.openWave(wave);
      await this.load();
    } catch (e) {
      const failure = e as ApiFailure;
      this.pError.set(failure.code === 'wrong_location' ? this.i18n.t('wave.wrongAddress')
        : failure.code === 'wrong_sku' ? this.i18n.t('wave.wrongSku') : failure.message);
    } finally {
      this.busy.set(false);
    }
  }
}
