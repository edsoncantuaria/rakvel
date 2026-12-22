import { Component, inject, signal, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe, DecimalPipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { MasterStore } from '../../core/master.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent } from '../../ui/overlay';
import { ComboComponent } from '../../ui/combo';
import { CalendarComponent } from '../../ui/calendar';
import { NumberFieldComponent } from '../../ui/controls';
import { toIso } from '../../ui/calendar';

interface VasEntry {
  id: number;
  depositorName: string;
  day: string;
  description: string;
  qty: number;
  billed: boolean;
}

@Component({
  selector: 'rk-vas',
  standalone: true,
  imports: [FormsModule, DecimalPipe, IconsModule, ModalComponent,
    ComboComponent, CalendarComponent, NumberFieldComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('vas.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.billLine4') }}</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="newOpen.set(true)">
          <lucide-icon name="plus" size="15"/> {{ i18n.t('vas.new') }}</button>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else if (entries().length === 0) {
        <div class="card">
          <div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('common.emptyCta') }}</div>
        </div>
      } @else {
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('common.depositor') }}</th>
              <th>{{ i18n.t('vas.day') }}</th>
              <th>{{ i18n.t('vas.desc') }}</th>
              <th class="num">{{ i18n.t('common.qty') }}</th>
              <th>{{ i18n.t('vas.billed') }}</th>
            </tr></thead>
            <tbody>
              @for (entry of entries(); track entry.id) {
                <tr>
                  <td>{{ entry.depositorName }}</td>
                  <td class="mono">{{ entry.day }}</td>
                  <td>{{ entry.description }}</td>
                  <td class="num">{{ entry.qty | number:'1.0-3' }}</td>
                  <td><span class="tag" [class.ok]="entry.billed">{{ entry.billed ? '✓' : i18n.t('common.no') }}</span></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>

    @if (newOpen()) {
      <rk-modal [title]="i18n.t('vas.new')" (close)="newOpen.set(false)">
        <div class="field"><label>{{ i18n.t('common.depositor') }}</label>
          <rk-combo [options]="master.depositorOptions()" [value]="newDepositor()" (change)="newDepositor.set($event)" aria="depositor" /></div>
        <div class="field"><label>{{ i18n.t('vas.day') }}</label>
          <button type="button" class="btn" (click)="calOpen.set(!calOpen())">{{ newDay() || '—' }}</button>
          @if (calOpen()) { <rk-calendar [value]="newDay()" (pick)="onDay($event)" /> }</div>
        <div class="field"><label>{{ i18n.t('vas.desc') }}</label>
          <input class="input" [(ngModel)]="newDesc" /></div>
        <div class="field"><label>{{ i18n.t('common.qty') }}</label>
          <rk-number [(value)]="newQty" [min]="0.001" [max]="999999" [decimals]="3" [stepValue]="1" aria="qty" /></div>
        @if (newError()) { <div class="error-box" role="alert">{{ newError() }}</div> }
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
          <button type="button" class="btn" (click)="newOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="create()" [disabled]="busy()">
            {{ i18n.t('common.create') }}</button>
        </div>
      </rk-modal>
    }
  `,
})
export class VasComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  master = inject(MasterStore);
  toast = inject(ToastStore);

  entries = signal<VasEntry[]>([]);
  loading = signal(true);
  busy = signal(false);

  newOpen = signal(false);
  newDepositor = signal('');
  newDay = signal(toIso(new Date()));
  calOpen = signal(false);
  newDesc = signal('');
  newQty = signal(1);
  newError = signal('');

  async ngOnInit() {
    await Promise.all([this.master.loadDepositors(), this.load()]);
  }

  async load() {
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<VasEntry[]>('/billing/service-entries'));
      this.entries.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  onDay(iso: string) {
    this.newDay.set(iso);
    this.calOpen.set(false);
  }

  async create() {
    if (!this.newDepositor() || !this.newDay() || !this.newDesc()) {
      this.newError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.newError.set('');
    try {
      await firstValueFrom(this.api.post('/billing/service-entries', {
        depositorId: Number(this.newDepositor()),
        day: this.newDay(),
        description: this.newDesc(),
        qty: this.newQty(),
      }));
      this.toast.ok(this.i18n.t('vas.created'));
      this.newOpen.set(false);
      this.newDesc.set('');
      await this.load();
    } catch (e) {
      this.newError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
