import { Component, inject, signal, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';

@Component({
  selector: 'rk-settings',
  standalone: true,
  imports: [FormsModule, IconsModule],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('set.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('set.fefo') }}</p>
        </div>
      </div>

      <div class="card card-pad" style="max-width:520px">
        <div class="field">
          <label>{{ i18n.t('set.fefo') }}</label>
          <input class="input mono" [(ngModel)]="thresholds" placeholder="30,60,90" />
          <span class="hint">{{ i18n.t('stock.fefo') }}</span>
        </div>
        @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }
        <button type="button" class="btn btn-primary" (click)="save()" [disabled]="busy()">
          {{ i18n.t('common.save') }}</button>
      </div>
    </div>
  `,
})
export class SettingsComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);

  thresholds = signal('30,60,90');
  busy = signal(false);
  error = signal('');

  async ngOnInit() {
    try {
      const settings = await firstValueFrom(this.api.get<{ 'fefo.alert.days': number[] }>('/settings'));
      this.thresholds.set((settings['fefo.alert.days'] ?? [30, 60, 90]).join(','));
    } catch {
      this.thresholds.set('30,60,90');
    }
  }

  async save() {
    const value = this.thresholds().replace(/\s/g, '');
    if (!/^(\d+(,\d+)*)?$/.test(value)) {
      this.error.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.api.put('/settings/fefo.alert.days', { value }));
      this.toast.ok(this.i18n.t('set.saved'));
    } catch (e) {
      this.error.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
