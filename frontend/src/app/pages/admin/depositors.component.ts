import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe, DecimalPipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent } from '../../ui/overlay';
import { ComboComponent } from '../../ui/combo';
import { NumberFieldComponent, CheckComponent } from '../../ui/controls';
import { MasterStore } from '../../core/master.store';
import { Sku } from '../../core/master.store';
import { CalendarComponent } from '../../ui/calendar';

interface TariffLine {
  service: string;
  price: number;
}

interface DepositorRow {
  id: number;
  name: string;
  taxId: string;
  email?: string;
  phone?: string;
  address?: string;
  active: boolean;
  contract?: {
    number: string;
    startsOn: string;
    endsOn: string;
    monthlyMinimum: number;
    tariffLines: { id: number; service: string; price: number }[];
  };
}

@Component({
  selector: 'rk-depositors',
  standalone: true,
  imports: [FormsModule, DecimalPipe, IconsModule, ModalComponent, CheckComponent,
    ComboComponent, NumberFieldComponent, CalendarComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('dep.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('dep.contract') }} · {{ i18n.t('dep.tariffs') }}</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <lucide-icon name="plus" size="15"/> {{ i18n.t('dep.new') }}</button>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else if (depositors().length === 0) {
        <div class="card">
          <div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('common.emptyCta') }}</div>
        </div>
      } @else {
        @for (depositor of depositors(); track depositor.id) {
          <div class="card label-card" style="margin-bottom:14px">
            <div class="label-body">
              <div class="toolbar" style="margin-bottom:8px">
                <div>
                  <strong style="font-size:15px">{{ depositor.name }}</strong>
                  <div class="tiny muted mono">{{ depositor.taxId }}</div>
                </div>
                <div style="display:flex;gap:8px;align-items:center">
                  @if (!depositor.contract) {
                    <button type="button" class="btn btn-sm" (click)="openContract(depositor)">
                      <lucide-icon name="file-text" size="13"/> {{ i18n.t('dep.newContract') }}</button>
                  }
                  <button type="button" class="btn btn-sm" (click)="openSkus(depositor)">
                    <lucide-icon name="package" size="13"/> {{ i18n.t('skus.new') }}</button>
                </div>
              </div>
              <dl class="kv">
                @if (depositor.email) { <dt>{{ i18n.t('auth.email') }}</dt><dd>{{ depositor.email }}</dd> }
                @if (depositor.phone) { <dt>{{ i18n.t('dep.phone') }}</dt><dd>{{ depositor.phone }}</dd> }
                @if (depositor.contract; as contract) {
                  <dt>{{ i18n.t('dep.contract') }}</dt>
                  <dd class="mono">{{ contract.number }} · {{ contract.startsOn }} → {{ contract.endsOn }}
                    · {{ i18n.t('dep.minimum') }} {{ contract.monthlyMinimum | number:'1.2-2' }}</dd>
                  <dt>{{ i18n.t('dep.tariffs') }}</dt>
                  <dd>
                    @for (tariff of contract.tariffLines; track tariff.id) {
                      <span class="tag neutral" style="margin:2px 4px 2px 0">
                        {{ tariff.service }} <strong class="mono">{{ tariff.price | number:'1.2-4' }}</strong></span>
                    }
                  </dd>
                }
              </dl>
            </div>
          </div>
        }
      }
    </div>

    <!-- new depositor -->
    @if (newOpen()) {
      <rk-modal [title]="i18n.t('dep.new')" (close)="newOpen.set(false)">
        <div class="field"><label>{{ i18n.t('common.depositor') }}</label>
          <input class="input" [(ngModel)]="nName" /></div>
        <div class="form-grid">
          <div class="field"><label>{{ i18n.t('dep.taxId') }}</label>
            <input class="input mono" [(ngModel)]="nTaxId" /></div>
          <div class="field"><label>{{ i18n.t('dep.phone') }}</label>
            <input class="input" [(ngModel)]="nPhone" /></div>
          <div class="field span2"><label>{{ i18n.t('auth.email') }}</label>
            <input class="input" type="email" [(ngModel)]="nEmail" /></div>
          <div class="field span2"><label>{{ i18n.t('common.address') }}</label>
            <input class="input" [(ngModel)]="nAddress" /></div>
        </div>
        @if (newError()) { <div class="error-box" role="alert">{{ newError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="newOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="create()" [disabled]="busy()">
            {{ i18n.t('common.create') }}</button>
        </div>
      </rk-modal>
    }

    <!-- SKU registration -->
    @if (skuDepositor(); as depositor) {
      <rk-modal class="wide" [title]="i18n.t('skus.title') + ' · ' + depositor.name" (close)="skuDepositor.set(null)">
        @if (skus().length > 0) {
          <div class="table-wrap" style="margin-bottom:14px">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('common.sku') }}</th>
                <th>{{ i18n.t('skus.ean') }}</th>
                <th>{{ i18n.t('common.unit') }}</th>
                <th>{{ i18n.t('common.lot') }}</th>
                <th>{{ i18n.t('common.expiry') }}</th>
              </tr></thead>
              <tbody>
                @for (sku of skus(); track sku.id) {
                  <tr>
                    <td class="mono">{{ sku.code }}<div class="tiny muted">{{ sku.description }}</div></td>
                    <td class="mono tiny">{{ sku.ean || '—' }}</td>
                    <td>{{ sku.unit }}</td>
                    <td>@if (sku.lotControlled) {✓}</td>
                    <td>@if (sku.expiryControlled) {✓}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }

        <h2 class="section-title">{{ i18n.t('skus.new') }}</h2>
        <div class="form-grid">
          <div class="field"><label>{{ i18n.t('common.sku') }}</label>
            <input class="input mono" [(ngModel)]="sCode" /></div>
          <div class="field"><label>{{ i18n.t('common.description') }}</label>
            <input class="input" [(ngModel)]="sDesc" /></div>
          <div class="field"><label>{{ i18n.t('skus.ean') }}</label>
            <input class="input mono" [(ngModel)]="sEan" /></div>
          <div class="field"><label>{{ i18n.t('common.unit') }}</label>
            <input class="input" [(ngModel)]="sUnit" /></div>
          <div class="field"><label>{{ i18n.t('skus.palletFactor') }}</label>
            <rk-number [(value)]="sPallet" [min]="0.0001" [max]="1" [decimals]="4" [stepValue]="0.01" aria="pallet factor" /></div>
          <div class="field" style="flex-direction:row;align-items:center;gap:10px">
            <rk-check [(value)]="sLot" aria="lot control" /> <span class="tiny">{{ i18n.t('skus.lotControlled') }}</span>
          </div>
          <div class="field" style="flex-direction:row;align-items:center;gap:10px">
            <rk-check [(value)]="sExpiry" aria="expiry control" /> <span class="tiny">{{ i18n.t('skus.expiryControlled') }}</span>
          </div>
        </div>
        @if (sError()) { <div class="error-box" role="alert">{{ sError() }}</div> }
        <button type="button" class="btn btn-primary" (click)="createSku()" [disabled]="busy()">
          {{ i18n.t('skus.new') }}</button>
      </rk-modal>
    }

    <!-- new contract -->
    @if (contractDepositor(); as depositor) {
      <rk-modal class="wide" [title]="i18n.t('dep.newContract') + ' · ' + depositor.name" (close)="contractDepositor.set(null)">
        <div class="form-grid">
          <div class="field"><label>{{ i18n.t('dep.startsOn') }}</label>
            <button type="button" class="btn" (click)="calOpen.set(!calOpen())">{{ cStart() || '—' }}</button>
            @if (calOpen()) { <rk-calendar [value]="cStart()" (pick)="onStart($event)" /> }</div>
          <div class="field"><label>{{ i18n.t('dep.endsOn') }}</label>
            <button type="button" class="btn" (click)="calEndOpen.set(!calEndOpen())">{{ cEnd() || '—' }}</button>
            @if (calEndOpen()) { <rk-calendar [value]="cEnd()" (pick)="onEnd($event)" /> }</div>
          <div class="field"><label>{{ i18n.t('dep.minimum') }}</label>
            <rk-number [(value)]="cMinimum" [min]="0" [max]="9999999" [decimals]="2" [stepValue]="100" aria="minimum" /></div>
        </div>

        <h2 class="section-title">{{ i18n.t('dep.tariffs') }}</h2>
        @for (tariff of tariffLines(); track $index) {
          <div class="filters" style="margin-bottom:8px">
            <rk-combo style="flex:2" [options]="serviceOptions()" [value]="tariff.service"
              (change)="setTariffService($index, $event)" aria="service" />
            <input class="input mono" style="flex:1" inputmode="decimal" [value]="tariff.price"
              (change)="setTariffPrice($index, $event)" aria-label="price" />
            <button type="button" class="btn btn-ghost btn-sm" (click)="removeTariff($index)" aria-label="remove">✕</button>
          </div>
        }
        <button type="button" class="btn btn-sm" (click)="addTariff()">
          <lucide-icon name="plus" size="13"/> {{ i18n.t('dep.addTariff') }}</button>

        @if (contractError()) { <div class="error-box" role="alert">{{ contractError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:16px">
          <button type="button" class="btn" (click)="contractDepositor.set(null)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="createContract()" [disabled]="busy()">
            {{ i18n.t('common.create') }}</button>
        </div>
      </rk-modal>
    }
  `,
})
export class DepositorsComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);
  master = inject(MasterStore);

  depositors = signal<DepositorRow[]>([]);
  loading = signal(true);
  busy = signal(false);

  newOpen = signal(false);
  nName = signal('');
  nTaxId = signal('');
  nEmail = signal('');
  nPhone = signal('');
  nAddress = signal('');
  newError = signal('');

  contractDepositor = signal<DepositorRow | null>(null);
  cStart = signal('');
  cEnd = signal('');
  calOpen = signal(false);
  calEndOpen = signal(false);
  cMinimum = signal(0);
  tariffLines = signal<TariffLine[]>([{ service: 'STORAGE_PALLET_DAY', price: 2 }]);
  contractError = signal('');

  skuDepositor = signal<DepositorRow | null>(null);
  skus = signal<Sku[]>([]);
  sCode = signal('');
  sDesc = signal('');
  sEan = signal('');
  sUnit = signal('UN');
  sLot = signal(false);
  sExpiry = signal(true);
  sPallet = signal(0.01);
  sError = signal('');

  serviceOptions = computed(() => [
    { value: 'STORAGE_PALLET_DAY', label: 'Storage pallet-day' },
    { value: 'STORAGE_M3_DAY', label: 'Storage m³-day' },
    { value: 'RECEIVING_UNIT', label: 'Receiving per unit' },
    { value: 'RECEIVING_PALLET', label: 'Receiving per pallet' },
    { value: 'PICKING_LINE', label: 'Picking per line' },
    { value: 'PICKING_UNIT', label: 'Picking per unit' },
    { value: 'HANDLING_VAS', label: 'Handling / VAS' },
  ]);

  async ngOnInit() {
    await this.load();
  }

  async load() {
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<DepositorRow[]>('/depositors'));
      this.depositors.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  openNew() {
    this.newError.set('');
    this.newOpen.set(true);
  }

  async create() {
    if (!this.nName() || !this.nTaxId()) {
      this.newError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.newError.set('');
    try {
      await firstValueFrom(this.api.post('/depositors', {
        name: this.nName(),
        taxId: this.nTaxId(),
        email: this.nEmail() || undefined,
        phone: this.nPhone() || undefined,
        address: this.nAddress() || undefined,
      }));
      this.toast.ok(this.i18n.t('dep.created'));
      this.newOpen.set(false);
      this.nName.set('');
      this.nTaxId.set('');
      await this.load();
    } catch (e) {
      this.newError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async openSkus(depositor: DepositorRow) {
    this.skuDepositor.set(depositor);
    this.sError.set('');
    await this.master.loadSkus(depositor.id);
    this.skus.set(this.master.skus());
  }

  async createSku() {
    const depositor = this.skuDepositor();
    if (!depositor || !this.sCode() || !this.sDesc()) {
      this.sError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.sError.set('');
    try {
      await firstValueFrom(this.api.post('/skus' + '?depositorId=' + depositor.id, {
        code: this.sCode(),
        description: this.sDesc(),
        ean: this.sEan() || undefined,
        unit: this.sUnit(),
        palletFactor: this.sPallet(),
        lotControlled: this.sLot(),
        expiryControlled: this.sExpiry(),
      }));
      this.toast.ok(this.i18n.t('skus.created'));
      this.sCode.set('');
      this.sDesc.set('');
      this.sEan.set('');
      await this.master.loadSkus(depositor.id);
      this.skus.set(this.master.skus());
    } catch (e) {
      this.sError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  openContract(depositor: DepositorRow) {
    const now = new Date();
    this.cStart.set(`${now.getFullYear()}-01-01`);
    this.cEnd.set(`${now.getFullYear() + 1}-12-31`);
    this.tariffLines.set([{ service: 'STORAGE_PALLET_DAY', price: 2 }]);
    this.contractError.set('');
    this.contractDepositor.set(depositor);
  }

  onStart(iso: string) {
    this.cStart.set(iso);
    this.calOpen.set(false);
  }

  onEnd(iso: string) {
    this.cEnd.set(iso);
    this.calEndOpen.set(false);
  }

  addTariff() {
    this.tariffLines.update(lines => [...lines, { service: 'PICKING_LINE', price: 1 }]);
  }

  removeTariff(index: number) {
    this.tariffLines.update(lines => lines.filter((_, i) => i !== index));
  }

  setTariffService(index: number, value: string) {
    this.tariffLines.update(lines => lines.map((line, i) => i === index ? { ...line, service: value } : line));
  }

  setTariffPrice(index: number, e: Event) {
    const price = parseFloat((e.target as HTMLInputElement).value.replace(',', '.')) || 0;
    this.tariffLines.update(lines => lines.map((line, i) => i === index ? { ...line, price } : line));
  }

  async createContract() {
    const depositor = this.contractDepositor();
    if (!depositor || !this.cStart() || !this.cEnd() || this.tariffLines().length === 0) {
      this.contractError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.contractError.set('');
    try {
      await firstValueFrom(this.api.post(`/depositors/${depositor.id}/contract`, {
        startsOn: this.cStart(),
        endsOn: this.cEnd(),
        monthlyMinimum: this.cMinimum(),
        tariffLines: this.tariffLines(),
      }));
      this.toast.ok(this.i18n.t('dep.contractCreated'));
      this.contractDepositor.set(null);
      await this.load();
    } catch (e) {
      this.contractError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
