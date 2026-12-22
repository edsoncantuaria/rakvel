import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { AuthStore } from '../../core/auth.store';
import { WarehouseStore } from '../../core/warehouse.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent } from '../../ui/overlay';
import { ComboComponent } from '../../ui/combo';
import { NumberFieldComponent } from '../../ui/controls';

interface Campaign {
  id: number;
  code: string;
  warehouseId: number;
  scopeType: string;
  scopeValue: string;
  tolerancePct: number;
  status: string;
  taskCount: number;
  pending: number;
  divergent: number;
}

interface CountTask {
  id: number;
  locationCode: string;
  sku: string;
  skuDescription: string;
  lotCode?: string;
  attempt: number;
  status: string;
  countedQty?: number | null;
  systemQty?: number | null;
}

interface Adjustment {
  id: number;
  sku: string;
  locationCode: string;
  lotCode?: string;
  systemQty: number;
  countedQty: number;
  diff: number;
  reason: string;
  approvedBy: string;
  approvedAt: string;
}

@Component({
  selector: 'rk-inventory',
  standalone: true,
  imports: [FormsModule, IconsModule, ModalComponent, ComboComponent, NumberFieldComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('inv.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('inv.blindCount') }} · {{ i18n.t('inv.recount') }}</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="newOpen.set(true)">
          <lucide-icon name="plus" size="15"/> {{ i18n.t('inv.newCampaign') }}</button>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('inv.newCampaign') }}</th>
              <th>{{ i18n.t('inv.scope') }}</th>
              <th class="num">{{ i18n.t('inv.tolerance') }}</th>
              <th class="num">{{ i18n.t('asn.items') }}</th>
              <th>{{ i18n.t('common.status') }}</th>
              <th></th>
            </tr></thead>
            <tbody>
              @for (campaign of campaigns(); track campaign.id) {
                <tr>
                  <td class="mono">{{ campaign.code }}</td>
                  <td>{{ campaign.scopeType }} · <span class="mono">{{ campaign.scopeValue }}</span></td>
                  <td class="num">{{ campaign.tolerancePct }}%</td>
                  <td class="num">
                    {{ campaign.taskCount }}
                    @if (campaign.divergent > 0) { <span class="tag error" style="margin-left:6px">{{ campaign.divergent }} {{ i18n.t('inv.divergent') }}</span> }
                  </td>
                  <td><span class="tag" [class.ok]="campaign.status === 'CLOSED'" [class.info]="campaign.status === 'OPEN'">{{ campaign.status }}</span></td>
                  <td><button type="button" class="btn btn-sm" (click)="openCampaign(campaign)">{{ i18n.t('common.details') }}</button></td>
                </tr>
              } @empty {
                <tr><td colspan="6"><div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('common.emptyCta') }}</div></td></tr>
              }
            </tbody>
          </table>
        </div>

        <section style="margin-top:26px">
          <h2 class="section-title">{{ i18n.t('inv.adjustments') }}</h2>
          @if (adjustments().length === 0) {
            <p class="tiny muted">{{ i18n.t('common.none') }}</p>
          } @else {
            <div class="table-wrap">
              <table class="rk">
                <thead><tr>
                  <th>{{ i18n.t('common.sku') }}</th>
                  <th>{{ i18n.t('common.address') }}</th>
                  <th class="num">{{ i18n.t('inv.systemQty') }}</th>
                  <th class="num">{{ i18n.t('inv.counted') }}</th>
                  <th class="num">Δ</th>
                  <th>{{ i18n.t('common.reason') }}</th>
                  <th>{{ i18n.t('audit.actor') }}</th>
                </tr></thead>
                <tbody>
                  @for (adjustment of adjustments(); track adjustment.id) {
                    <tr>
                      <td class="mono">{{ adjustment.sku }}</td>
                      <td class="mono tiny">{{ adjustment.locationCode }}</td>
                      <td class="num">{{ adjustment.systemQty }}</td>
                      <td class="num">{{ adjustment.countedQty }}</td>
                      <td class="num" [style.color]="adjustment.diff < 0 ? 'var(--error)' : 'var(--ok)'">{{ adjustment.diff > 0 ? '+' : '' }}{{ adjustment.diff }}</td>
                      <td class="tiny">{{ adjustment.reason }}</td>
                      <td class="tiny muted">{{ adjustment.approvedBy }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        </section>
      }
    </div>

    <!-- new campaign -->
    @if (newOpen()) {
      <rk-modal [title]="i18n.t('inv.newCampaign')" (close)="newOpen.set(false)">
        <div class="field"><label>{{ i18n.t('inv.scope') }}</label>
          <rk-combo [options]="scopeTypeOptions()" [value]="newScopeType()" (change)="onScopeType($event)" aria="scope type" /></div>
        <div class="field"><label>{{ i18n.t('inv.scopeValue') }}</label>
          @if (newScopeType() === 'ZONE') {
            <rk-combo [options]="zoneOptions()" [value]="newScopeValue()" (change)="newScopeValue.set($event)" aria="zone" />
          } @else {
            <input class="input mono" [(ngModel)]="scopeText" [placeholder]="newScopeType() === 'ABC' ? 'A, B or C' : 'SP1-R01-P01-N1-A'" />
          }
        </div>
        <div class="field"><label>{{ i18n.t('inv.tolerance') }}</label>
          <rk-number [(value)]="newTolerance" [min]="0" [max]="100" [decimals]="1" [stepValue]="0.5" aria="tolerance" /></div>
        @if (newError()) { <div class="error-box" role="alert">{{ newError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="newOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="create()" [disabled]="busy()">
            {{ i18n.t('common.create') }}</button>
        </div>
      </rk-modal>
    }

    <!-- campaign detail (blind count) -->
    @if (campaign(); as currentCampaign) {
      <rk-modal class="wide" [title]="currentCampaign.code + ' · ' + currentCampaign.scopeValue" (close)="campaign.set(null)">
        <div class="table-wrap" style="margin-bottom:16px">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('common.address') }}</th>
              <th>{{ i18n.t('common.sku') }}</th>
              <th class="num">{{ i18n.t('inv.attempt') }}</th>
              <th class="num">{{ i18n.t('inv.systemQty') }}</th>
              <th class="num">{{ i18n.t('inv.counted') }}</th>
              <th></th>
            </tr></thead>
            <tbody>
              @for (task of tasks(); track task.id) {
                <tr>
                  <td class="mono tiny">{{ task.locationCode }}</td>
                  <td><span class="mono tiny">{{ task.sku }}</span>
                    @if (task.attempt > 1) { <span class="tag warn" style="margin-left:6px">{{ i18n.t('inv.recount') }}</span> }</td>
                  <td class="num">{{ task.attempt }}</td>
                  <!-- blind count: system qty hidden until counted -->
                  <td class="num">{{ task.countedQty === null || task.countedQty === undefined ? '· · ·' : task.systemQty }}</td>
                  <td class="num">{{ task.countedQty ?? '—' }}</td>
                  <td>
                    @if (task.status === 'PENDING' || task.status === 'RECOUNT') {
                      <button type="button" class="btn btn-sm" (click)="countTarget.set(task); countedInput.set(0)">
                        {{ i18n.t('inv.submitCount') }}</button>
                    } @else if (task.status === 'DIVERGENT' && canApprove()) {
                      <button type="button" class="btn btn-danger btn-sm" (click)="adjustTarget.set(task); adjustReason.set('')">
                        {{ i18n.t('inv.adjust') }}</button>
                    } @else {
                      <span class="tag" [class.ok]="task.status === 'COUNTED' || task.status === 'ADJUSTED'"
                        [class.error]="task.status === 'DIVERGENT'">{{ task.status }}</span>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </rk-modal>
    }

    <!-- submit count modal -->
    @if (countTarget(); as task) {
      <rk-modal [title]="i18n.t('inv.blindCount') + ' · ' + task.locationCode" (close)="countTarget.set(null)">
        <p class="tiny muted" style="margin-top:0">{{ task.sku }} — {{ task.skuDescription }}</p>
        <div class="field"><label>{{ i18n.t('inv.counted') }}</label>
          <rk-number [(value)]="countedInput" [min]="0" [max]="999999" aria="counted qty" /></div>
        @if (countError()) { <div class="error-box" role="alert">{{ countError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="countTarget.set(null)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="submitCount()" [disabled]="busy()">
            {{ i18n.t('inv.submitCount') }}</button>
        </div>
      </rk-modal>
    }

    <!-- approve adjustment modal -->
    @if (adjustTarget(); as task) {
      <rk-modal [title]="i18n.t('inv.adjust') + ' · ' + task.sku" (close)="adjustTarget.set(null)">
        <dl class="kv" style="margin-bottom:12px">
          <dt>{{ i18n.t('inv.systemQty') }}</dt><dd class="mono">{{ task.systemQty }}</dd>
          <dt>{{ i18n.t('inv.counted') }}</dt><dd class="mono">{{ task.countedQty }}</dd>
        </dl>
        <div class="field"><label>{{ i18n.t('inv.adjustReason') }}</label>
          <input class="input" [(ngModel)]="adjustReason" /></div>
        @if (adjustError()) { <div class="error-box" role="alert">{{ adjustError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="adjustTarget.set(null)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-danger" (click)="approve()" [disabled]="busy()">
            {{ i18n.t('inv.adjust') }}</button>
        </div>
      </rk-modal>
    }
  `,
})
export class InventoryComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  auth = inject(AuthStore);
  warehouseStore = inject(WarehouseStore);
  toast = inject(ToastStore);

  campaigns = signal<Campaign[]>([]);
  adjustments = signal<Adjustment[]>([]);
  zones = signal<{ code: string; name: string }[]>([]);
  loading = signal(true);
  busy = signal(false);

  newOpen = signal(false);
  newScopeType = signal('ZONE');
  newScopeValue = signal('');
  scopeText = signal('');
  newTolerance = signal(2);
  newError = signal('');

  campaign = signal<Campaign | null>(null);
  tasks = signal<CountTask[]>([]);

  countTarget = signal<CountTask | null>(null);
  countedInput = signal(0);
  countError = signal('');

  adjustTarget = signal<CountTask | null>(null);
  adjustReason = signal('');
  adjustError = signal('');

  canApprove = computed(() => ['ADMIN', 'SUPERVISOR'].includes(this.auth.role() ?? ''));

  scopeTypeOptions = computed(() => [
    { value: 'ZONE', label: this.i18n.t('inv.scopeZone') },
    { value: 'LOCATION', label: this.i18n.t('inv.scopeLocation') },
    { value: 'ABC', label: this.i18n.t('inv.scopeAbc') },
  ]);

  zoneOptions = computed(() => this.zones().map(z => ({ value: z.code, label: z.code, detail: z.name })));

  async ngOnInit() {
    await this.load();
  }

  async load() {
    this.loading.set(true);
    const wh = this.warehouseStore.current();
    try {
      const [campaigns, adjustments, zones] = await Promise.all([
        firstValueFrom(this.api.get<Campaign[]>('/inventory/campaigns')),
        firstValueFrom(this.api.get<Adjustment[]>('/inventory/adjustments')),
        wh ? firstValueFrom(this.api.get<{ code: string; name: string }[]>(`/warehouses/${wh.id}/zones`)) : Promise.resolve([]),
      ]);
      this.campaigns.set(campaigns);
      this.adjustments.set(adjustments);
      this.zones.set(zones);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  onScopeType(value: string) {
    this.newScopeType.set(value);
    this.newScopeValue.set('');
  }

  async create() {
    const value = this.newScopeType() === 'ZONE' ? this.newScopeValue() : this.scopeText();
    if (!value) {
      this.newError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.newError.set('');
    try {
      await firstValueFrom(this.api.post('/inventory/campaigns', {
        warehouseId: this.warehouseStore.current()?.id,
        scopeType: this.newScopeType(),
        scopeValue: value,
        tolerancePct: this.newTolerance(),
      }));
      this.newOpen.set(false);
      await this.load();
    } catch (e) {
      const failure = e as ApiFailure;
      this.newError.set(failure.code === 'warehouse_required' || failure.message.includes('warehouse')
        ? failure.message : failure.message);
    } finally {
      this.busy.set(false);
    }
  }

  async openCampaign(campaign: Campaign) {
    this.campaign.set(campaign);
    const detail = await firstValueFrom(this.api.get<{ tasks: CountTask[] }>(
      `/inventory/campaigns/${campaign.id}`, { blind: String(true) }));
    this.tasks.set(detail.tasks);
  }

  async submitCount() {
    const task = this.countTarget();
    if (!task) return;
    this.busy.set(true);
    this.countError.set('');
    try {
      const result = await firstValueFrom(this.api.post<{ status: string }>(`/inventory/count-tasks/${task.id}/count`, {
        countedQty: this.countedInput(),
      }));
      if (result.status === 'RECOUNT') {
        this.toast.info(this.i18n.t('inv.recount'));
      } else {
        this.toast.ok(this.i18n.t('inv.counted'));
      }
      this.countTarget.set(null);
      const campaign = this.campaign();
      if (campaign) await this.openCampaign(campaign);
    } catch (e) {
      this.countError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async approve() {
    const task = this.adjustTarget();
    if (!task) return;
    if (!this.adjustReason()) {
      this.adjustError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.adjustError.set('');
    try {
      await firstValueFrom(this.api.post(`/inventory/count-tasks/${task.id}/adjust`, {
        reason: this.adjustReason(),
      }));
      this.toast.ok(this.i18n.t('inv.adjusted'));
      this.adjustTarget.set(null);
      const campaign = this.campaign();
      if (campaign) await this.openCampaign(campaign);
      await this.load();
    } catch (e) {
      this.adjustError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
