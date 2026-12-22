import { Component, inject, signal, OnInit, viewChild, ElementRef } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent } from '../../ui/overlay';
import { CheckComponent } from '../../ui/controls';

interface PutawayTask {
  id: number;
  asnNumber: string;
  sku: string;
  skuDescription: string;
  lotCode?: string;
  expiryDate?: string;
  qty: number;
  fromLocation: string;
  suggestedLocation: string;
  confirmedLocation?: string;
  status: string;
}

@Component({
  selector: 'rk-putaway',
  standalone: true,
  imports: [FormsModule, IconsModule, ModalComponent, CheckComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('putaway.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.proofSub') }}</p>
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else if (error()) {
        <div class="error-box" role="alert">{{ error() }}</div>
      } @else if (tasks().length === 0) {
        <div class="card">
          <div class="empty">
            <strong>{{ i18n.t('common.empty') }}</strong>
            {{ i18n.t('common.emptyCta') }}
          </div>
        </div>
      } @else {
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('common.sku') }}</th>
              <th class="num">{{ i18n.t('common.qty') }}</th>
              <th>{{ i18n.t('common.lot') }}</th>
              <th>{{ i18n.t('common.expiry') }}</th>
              <th>{{ i18n.t('putaway.suggested') }}</th>
              <th></th>
            </tr></thead>
            <tbody>
              @for (task of tasks(); track task.id) {
                <tr>
                  <td><span class="mono">{{ task.sku }}</span>
                    <div class="tiny muted">{{ task.skuDescription }}</div></td>
                  <td class="num">{{ task.qty }}</td>
                  <td class="mono tiny">{{ task.lotCode || '—' }}</td>
                  <td class="mono tiny">{{ task.expiryDate || '—' }}</td>
                  <td class="mono" style="color:var(--steel);font-weight:600">{{ task.suggestedLocation }}</td>
                  <td>
                    <button type="button" class="btn btn-primary btn-sm" (click)="openConfirm(task)">
                      {{ i18n.t('putaway.confirmLocation') }}</button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>

    <!-- confirm putaway modal: operator reads the label -->
    @if (current(); as task) {
      <rk-modal [title]="i18n.t('putaway.confirmLocation') + ' · ' + task.sku" (close)="current.set(null)">
        <dl class="kv" style="margin-bottom:14px">
          <dt>{{ i18n.t('common.qty') }}</dt><dd class="mono">{{ task.qty }}</dd>
          <dt>{{ i18n.t('common.lot') }}</dt><dd class="mono">{{ task.lotCode || '—' }}</dd>
          <dt>{{ i18n.t('putaway.suggested') }}</dt>
          <dd class="mono" style="color:var(--steel);font-weight:700">{{ task.suggestedLocation }}</dd>
        </dl>

        <button type="button" class="btn btn-sm" style="margin-bottom:10px"
          (click)="showSuggestions.set(!showSuggestions())">
          {{ i18n.t('putaway.suggestions') }}</button>
        @if (showSuggestions()) {
          <ul class="queue-list" style="margin-bottom:12px">
            @for (suggestion of suggestions(); track suggestion.locationCode) {
              <li>
                <span class="mono">{{ suggestion.locationCode }}</span>
                <span class="tiny muted">{{ suggestion.reason }}</span>
                <button type="button" class="btn btn-sm" (click)="chooseSuggestion(suggestion.locationCode)">
                  {{ i18n.t('common.confirm') }}</button>
              </li>
            }
          </ul>
        }

        <div class="field">
          <label>{{ i18n.t('putaway.readLabel') }}</label>
          <input #readField class="input scan-input" [(ngModel)]="confirmInput" autofocus
            (keydown.enter)="confirm()" />
        </div>
        <div class="field" style="flex-direction:row;align-items:center;gap:8px">
          <rk-check [(value)]="useSuggested" aria="use suggested" />
          <span class="tiny muted">{{ task.suggestedLocation }}</span>
        </div>

        @if (error()) { <div class="error-box" role="alert">{{ error() }}</div> }

        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:12px">
          <button type="button" class="btn" (click)="current.set(null)">{{ i18n.t('common.cancel') }}</button>
          <button type="button" class="btn btn-primary" (click)="confirm()" [disabled]="busy()">
            {{ i18n.t('putaway.confirmLocation') }}</button>
        </div>
      </rk-modal>
    }
  `,
  styles: [`
    .queue-list { list-style: none; margin: 0; padding: 0; }
    .queue-list li {
      display: flex; align-items: center; gap: 10px;
      padding: 7px 0; border-bottom: 1px solid var(--line-soft); font-size: 13px;
    }
  `],
})
export class PutawayComponent implements OnInit {

  readField = viewChild<ElementRef<HTMLInputElement>>('readField');

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);

  tasks = signal<PutawayTask[]>([]);
  loading = signal(true);
  error = signal('');
  busy = signal(false);
  current = signal<PutawayTask | null>(null);
  confirmInput = signal('');
  useSuggested = signal(true);
  showSuggestions = signal(false);
  suggestions = signal<{ locationCode: string; reason: string }[]>([]);

  async ngOnInit() {
    await this.load();
  }

  async load() {
    this.loading.set(true);
    this.error.set('');
    try {
      const list = await firstValueFrom(this.api.get<PutawayTask[]>('/putaway/tasks', { status: 'PENDING' }));
      this.tasks.set(list);
    } catch (e) {
      this.error.set((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  chooseSuggestion(locationCode: string) {
    this.confirmInput.set(locationCode);
    setTimeout(() => this.readField()?.nativeElement.focus());
  }

  async openConfirm(task: PutawayTask) {
    this.current.set(task);
    this.error.set('');
    this.confirmInput.set('');
    this.useSuggested.set(true);
    this.showSuggestions.set(true);
    try {
      const list = await firstValueFrom(this.api.get<{ locationCode: string; reason: string }[]>(
        `/putaway/tasks/${task.id}/suggestions`));
      this.suggestions.set(list);
    } catch {
      this.suggestions.set([]);
    }
    setTimeout(() => this.readField()?.nativeElement.focus());
  }

  async confirm() {
    const task = this.current();
    if (!task || this.busy()) return;
    const location = this.useSuggested() && !this.confirmInput() ? task.suggestedLocation : this.confirmInput().trim().toUpperCase();
    if (!location) {
      this.error.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.api.post(`/putaway/tasks/${task.id}/confirm`, { location }));
      this.toast.ok(this.i18n.t('putaway.done') + ' · ' + location);
      this.current.set(null);
      await this.load();
    } catch (e) {
      const failure = e as ApiFailure;
      this.error.set(failure.code === 'location_incompatible'
        ? this.i18n.t('putaway.incompatible') : failure.message);
    } finally {
      this.busy.set(false);
    }
  }
}
