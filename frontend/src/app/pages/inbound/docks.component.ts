import { Component, computed, inject, signal, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { WarehouseStore } from '../../core/warehouse.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent, DrawerComponent } from '../../ui/overlay';
import { ComboComponent, ComboOption } from '../../ui/combo';
import { CalendarComponent, toIso } from '../../ui/calendar';
import { SwitchComponent } from '../../ui/controls';

interface Dock {
  id: number;
  code: string;
  name: string;
  receiving: boolean;
  shipping: boolean;
  active: boolean;
}

interface Appointment {
  id: number;
  dockId: number;
  dockCode: string;
  carrierName: string;
  startsAt: string;
  endsAt: string;
  status: string;
}

@Component({
  selector: 'rk-docks',
  standalone: true,
  imports: [FormsModule, DatePipe, IconsModule, ModalComponent, DrawerComponent,
    ComboComponent, CalendarComponent, SwitchComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('dock.title') }}</h1>
          <p class="sub muted tiny">{{ warehouseStore.current()?.name }}</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="openDock()">
          <lucide-icon name="plus" size="15"/> {{ i18n.t('dock.newDock') }}
        </button>
      </div>

      <section class="card card-pad" style="margin-bottom:18px">
        <h2 class="section-title">{{ i18n.t('dock.schedule') }}</h2>
        <form class="filters" (submit)="$event.preventDefault(); schedule()" #f="ngForm">
          <div class="field">
            <label>{{ i18n.t('common.carrier') }}</label>
            <input class="input" name="carrier" [(ngModel)]="apCarrier" required />
          </div>
          <div class="field">
            <label>{{ i18n.t('dock.window') }}</label>
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
              <button type="button" class="btn" (click)="calOpen.set(!calOpen())">
                {{ apDate() || '—' }} <lucide-icon name="calendar-clock" size="14"/>
              </button>
              <rk-combo [options]="hourOptions" [value]="apStartHour()" (change)="apStartHour.set($event)" aria="start hour" />
              <rk-combo [options]="minuteOptions" [value]="apStartMin()" (change)="apStartMin.set($event)" aria="start minute" />
              <span class="tiny muted">→</span>
              <rk-combo [options]="hourOptions" [value]="apEndHour()" (change)="apEndHour.set($event)" aria="end hour" />
              <rk-combo [options]="minuteOptions" [value]="apEndMin()" (change)="apEndMin.set($event)" aria="end minute" />
            </div>
            @if (calOpen()) {
              <rk-calendar [value]="apDate()" (pick)="onDate($event)" />
            }
          </div>
          <div class="field">
            <label>{{ i18n.t('nav.warehouse') }} · {{ i18n.t('dock.dockCode') }}</label>
            <rk-combo [options]="dockOptions()" [value]="apDock()" (change)="apDock.set($event)"
              [placeholder]="i18n.t('dock.dockCode')" aria="dock" />
          </div>
          <button type="submit" class="btn btn-primary" [disabled]="busy()">
            {{ i18n.t('dock.schedule') }}</button>
        </form>
        @if (apError()) { <div class="error-box" role="alert">{{ apError() }}</div> }
      </section>

      <section style="margin-bottom:24px">
        <h2 class="section-title">{{ i18n.t('dash.docksToday') }}</h2>
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('dock.dockCode') }}</th>
              <th>{{ i18n.t('common.carrier') }}</th>
              <th>{{ i18n.t('dock.window') }}</th>
              <th>{{ i18n.t('common.status') }}</th>
            </tr></thead>
            <tbody>
              @for (a of todayAppointments(); track a.id) {
                <tr>
                  <td class="mono">{{ a.dockCode }}</td>
                  <td>{{ a.carrierName }}</td>
                  <td class="mono">{{ a.startsAt | date:'HH:mm' }} → {{ a.endsAt | date:'HH:mm' }}</td>
                  <td><span class="tag" [class.info]="a.status === 'SCHEDULED'"
                    [class.ok]="a.status === 'DONE'">{{ a.status }}</span></td>
                </tr>
              } @empty {
                <tr><td colspan="4"><div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('dash.emptyDocks') }}</div></td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <section>
        <h2 class="section-title">{{ i18n.t('dock.newDock') }}</h2>
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('dock.dockCode') }}</th>
              <th>{{ i18n.t('dock.dockName') }}</th>
              <th>{{ i18n.t('dock.receiving') }}</th>
              <th>{{ i18n.t('dock.shipping') }}</th>
            </tr></thead>
            <tbody>
              @for (d of docks(); track d.id) {
                <tr>
                  <td class="mono">{{ d.code }}</td>
                  <td>{{ d.name }}</td>
                  <td>@if (d.receiving) {<lucide-icon name="check" size="14"/>}</td>
                  <td>@if (d.shipping) {<lucide-icon name="check" size="14"/>}</td>
                </tr>
              } @empty {
                <tr><td colspan="4"><div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('common.emptyCta') }}</div></td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </div>

    <!-- create dock modal -->
    @if (dockModal()) {
      <rk-modal [title]="i18n.t('dock.newDock')" (close)="dockModal.set(false)">
        <div class="field">
          <label>{{ i18n.t('dock.dockCode') }}</label>
          <input class="input mono" [(ngModel)]="newDockCode" />
        </div>
        <div class="field">
          <label>{{ i18n.t('dock.dockName') }}</label>
          <input class="input" [(ngModel)]="newDockName" />
        </div>
        <div class="field"><label>{{ i18n.t('dock.receiving') }}</label>
          <rk-switch [(value)]="newDockReceiving" aria="receiving" /></div>
        <div class="field"><label>{{ i18n.t('dock.shipping') }}</label>
          <rk-switch [(value)]="newDockShipping" aria="shipping" /></div>
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:8px">
          <button type="button" class="btn" (click)="dockModal.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="createDock()" [disabled]="busy()">
            {{ i18n.t('common.create') }}</button>
        </div>
      </rk-modal>
    }
  `,
})
export class DocksComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  warehouseStore = inject(WarehouseStore);
  toast = inject(ToastStore);

  docks = signal<Dock[]>([]);
  appointments = signal<Appointment[]>([]);
  dockModal = signal(false);
  calOpen = signal(false);
  busy = signal(false);

  newDockCode = signal('');
  newDockName = signal('');
  newDockReceiving = signal(true);
  newDockShipping = signal(false);

  apDock = signal('');
  apCarrier = signal('');
  apDate = signal(toIso(new Date()));
  apStartHour = signal('09');
  apStartMin = signal('00');
  apEndHour = signal('11');
  apEndMin = signal('00');
  apError = signal('');

  hourOptions: ComboOption[] = Array.from({ length: 24 }, (_, i) => ({
    value: String(i).padStart(2, '0'),
    label: String(i).padStart(2, '0') + 'h',
  }));

  minuteOptions: ComboOption[] = ['00', '15', '30', '45'].map(m => ({ value: m, label: m + 'm' }));

  dockOptions = computed<ComboOption[]>(() =>
    this.docks().filter(d => d.receiving).map(d => ({
      value: String(d.id), label: d.code, detail: d.name,
    })));

  todayAppointments = computed(() => this.appointments());

  async ngOnInit() {
    await this.load();
  }

  async load() {
    const wh = this.warehouseStore.current();
    if (!wh) return;
    const [docks, aps] = await Promise.all([
      firstValueFrom(this.api.get<Dock[]>(`/warehouses/${wh.id}/docks`)),
      firstValueFrom(this.api.get<Appointment[]>('/appointments', { day: this.apDate() })),
    ]);
    this.docks.set(docks);
    this.appointments.set(aps);
    if (!this.apDock() && docks.length > 0) {
      this.apDock.set(String(docks.find(d => d.receiving)?.id ?? docks[0].id));
    }
  }

  onDate(iso: string) {
    this.apDate.set(iso);
    this.calOpen.set(false);
    void this.load();
  }

  openDock() {
    this.dockModal.set(true);
  }

  async createDock() {
    const wh = this.warehouseStore.current();
    if (!wh || !this.newDockCode() || !this.newDockName()) return;
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.post(`/warehouses/${wh.id}/docks`, {
        code: this.newDockCode(),
        name: this.newDockName(),
        receiving: this.newDockReceiving(),
        shipping: this.newDockShipping(),
      }));
      this.toast.ok(this.i18n.t('common.confirm'));
      this.dockModal.set(false);
      this.newDockCode.set('');
      this.newDockName.set('');
      await this.load();
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async schedule() {
    this.apError.set('');
    const dock = this.docks().find(d => String(d.id) === this.apDock());
    if (!dock || !this.apCarrier() || !this.apDate()) {
      this.apError.set(this.i18n.t('common.required'));
      return;
    }
    const start = `${this.apDate()}T${this.apStartHour()}:${this.apStartMin()}:00Z`;
    const end = `${this.apDate()}T${this.apEndHour()}:${this.apEndMin()}:00Z`;
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.post('/appointments', {
        dockId: dock.id,
        carrierName: this.apCarrier(),
        startsAt: start,
        endsAt: end,
      }));
      this.toast.ok(this.i18n.t('common.confirm'));
      this.apCarrier.set('');
      await this.load();
    } catch (e) {
      const failure = e as ApiFailure;
      this.apError.set(failure.code === 'dock_conflict'
        ? this.i18n.t('dock.conflict') : failure.message);
    } finally {
      this.busy.set(false);
    }
  }
}
