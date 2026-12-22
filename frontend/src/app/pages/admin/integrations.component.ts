import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { MasterStore } from '../../core/master.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent } from '../../ui/overlay';
import { ComboComponent } from '../../ui/combo';
import { CheckComponent } from '../../ui/controls';

interface ApiKey {
  id: number;
  name: string;
  prefix: string;
  scopes: string[];
  active: boolean;
  depositorName?: string;
  lastUsedAt?: string | null;
}

interface Webhook {
  id: number;
  url: string;
  events: string[];
  active: boolean;
  depositorName?: string;
}

interface Delivery {
  id: number;
  url: string;
  event: string;
  status: string;
  attempts: number;
  createdAt: string;
  lastResponse: string;
}

@Component({
  selector: 'rk-integrations',
  standalone: true,
  imports: [FormsModule, DatePipe, IconsModule, ModalComponent, ComboComponent, CheckComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('int.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('land.apiSub') }}</p>
        </div>
      </div>

      <!-- API keys -->
      <section style="margin-bottom:28px">
        <div class="toolbar">
          <h2 class="section-title" style="margin:0">{{ i18n.t('int.apiKeys') }}</h2>
          <button type="button" class="btn btn-primary" (click)="keyOpen.set(true)">
            <lucide-icon name="keyround" size="14"/> {{ i18n.t('int.newKey') }}</button>
        </div>
        @if (keys().length === 0) {
          <div class="card"><div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('common.emptyCta') }}</div></div>
        } @else {
          <div class="table-wrap">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('int.keyName') }}</th>
                <th>{{ i18n.t('common.depositor') }}</th>
                <th>{{ i18n.t('int.scopes') }}</th>
                <th>{{ i18n.t('common.status') }}</th>
                <th></th>
              </tr></thead>
              <tbody>
                @for (key of keys(); track key.id) {
                  <tr>
                    <td>{{ key.name }} <span class="mono tiny muted">{{ key.prefix }}…</span></td>
                    <td class="tiny">{{ key.depositorName }}</td>
                    <td>@for (scope of key.scopes; track scope) {<span class="tag info" style="margin-right:4px">{{ scope }}</span>}</td>
                    <td><span class="tag" [class.ok]="key.active">{{ key.active ? '✓' : '—' }}</span></td>
                    <td><button type="button" class="btn btn-sm" (click)="toggleKey(key)">
                      {{ key.active ? i18n.t('common.close') : '↺' }}</button></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>

      <!-- webhooks -->
      <section style="margin-bottom:28px">
        <div class="toolbar">
          <h2 class="section-title" style="margin:0">{{ i18n.t('int.webhooks') }}</h2>
          <button type="button" class="btn btn-primary" (click)="hookOpen.set(true)">
            <lucide-icon name="webhook" size="14"/> {{ i18n.t('int.newWebhook') }}</button>
        </div>
        @if (hooks().length === 0) {
          <div class="card"><div class="empty"><strong>{{ i18n.t('common.empty') }}</strong>{{ i18n.t('common.emptyCta') }}</div></div>
        } @else {
          <div class="table-wrap">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('int.url') }}</th>
                <th>{{ i18n.t('int.events') }}</th>
                <th>{{ i18n.t('common.status') }}</th>
                <th></th>
              </tr></thead>
              <tbody>
                @for (hook of hooks(); track hook.id) {
                  <tr>
                    <td class="mono tiny">{{ hook.url }}</td>
                    <td>@for (event of hook.events; track event) {<span class="tag neutral" style="margin-right:4px">{{ event }}</span>}</td>
                    <td><span class="tag" [class.ok]="hook.active">{{ hook.active ? '✓' : '—' }}</span></td>
                    <td><button type="button" class="btn btn-sm" (click)="toggleHook(hook)">
                      {{ hook.active ? i18n.t('common.close') : '↺' }}</button></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
        <p class="tiny muted" style="margin-top:8px">{{ i18n.t('int.howToVerify') }}</p>
      </section>

      <!-- deliveries -->
      <section>
        <div class="toolbar">
          <h2 class="section-title" style="margin:0">{{ i18n.t('int.deliveries') }}</h2>
          <button type="button" class="btn" (click)="process()" [disabled]="busy()">
            <lucide-icon name="refresh" size="14"/> {{ i18n.t('int.resend') }}</button>
        </div>
        @if (deliveries().length === 0) {
          <p class="tiny muted">{{ i18n.t('common.none') }}</p>
        } @else {
          <div class="table-wrap">
            <table class="rk">
              <thead><tr>
                <th>{{ i18n.t('int.events') }}</th>
                <th>{{ i18n.t('int.url') }}</th>
                <th>{{ i18n.t('common.status') }}</th>
                <th class="num">{{ i18n.t('int.attempts') }}</th>
                <th>{{ i18n.t('common.date') }}</th>
              </tr></thead>
              <tbody>
                @for (delivery of deliveries(); track delivery.id) {
                  <tr>
                    <td><span class="tag neutral">{{ delivery.event }}</span></td>
                    <td class="mono tiny">{{ delivery.url }}</td>
                    <td><span class="tag" [class.ok]="delivery.status === 'DELIVERED'"
                      [class.error]="delivery.status === 'FAILED'" [class.warn]="delivery.status === 'PENDING'">{{ delivery.status }}</span></td>
                    <td class="num">{{ delivery.attempts }}</td>
                    <td class="tiny muted">{{ delivery.createdAt | date:'short' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
    </div>

    <!-- new key -->
    @if (keyOpen()) {
      <rk-modal [title]="i18n.t('int.newKey')" (close)="keyOpen.set(false)">
        @if (createdKey()) {
          <div class="ok-box mono" style="word-break:break-all">{{ createdKey() }}</div>
          <p class="tiny" style="color:var(--beam);font-weight:600">{{ i18n.t('int.keyOnce') }}</p>
          <button type="button" class="btn btn-primary" style="width:100%" (click)="keyOpen.set(false)">
            {{ i18n.t('common.close') }}</button>
        } @else {
          <div class="field"><label>{{ i18n.t('int.keyName') }}</label>
            <input class="input" [(ngModel)]="kName" /></div>
          <div class="field"><label>{{ i18n.t('common.depositor') }}</label>
            <rk-combo [options]="master.depositorOptions()" [value]="kDepositor()" (change)="kDepositor.set($event)" aria="depositor" /></div>
          <div class="field"><label>{{ i18n.t('int.scopes') }}</label>
            @for (scope of scopes; track scope) {
              <label style="display:flex;align-items:center;gap:8px;margin-bottom:6px;font-size:13px">
                <rk-check [(value)]="scopeChecked[scope]" [aria]="scope" /> <span class="mono tiny">{{ scope }}</span>
              </label>
            }
          </div>
          @if (keyError()) { <div class="error-box" role="alert">{{ keyError() }}</div> }
          <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
            <button type="button" class="btn" (click)="keyOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
            <button type="button" class="btn btn-primary" (click)="createKey()" [disabled]="busy()">
              {{ i18n.t('common.create') }}</button>
          </div>
        }
      </rk-modal>
    }

    <!-- new webhook -->
    @if (hookOpen()) {
      <rk-modal [title]="i18n.t('int.newWebhook')" (close)="hookOpen.set(false)">
        @if (createdSecret()) {
          <div class="ok-box mono" style="word-break:break-all">{{ createdSecret() }}</div>
          <p class="tiny" style="color:var(--beam);font-weight:600">{{ i18n.t('int.secretOnce') }}</p>
          <button type="button" class="btn btn-primary" style="width:100%" (click)="hookOpen.set(false)">
            {{ i18n.t('common.close') }}</button>
        } @else {
          <div class="field"><label>{{ i18n.t('int.url') }}</label>
            <input class="input mono" [(ngModel)]="hUrl" placeholder="https://…" /></div>
          <div class="field"><label>{{ i18n.t('common.depositor') }} <span class="muted">({{ i18n.t('common.optional') }})</span></label>
            <rk-combo [options]="depositorOptionsWithAll()" [value]="hDepositor()" (change)="hDepositor.set($event)" aria="depositor" /></div>
          <div class="field"><label>{{ i18n.t('int.events') }}</label>
            @for (event of events; track event) {
              <label style="display:flex;align-items:center;gap:8px;margin-bottom:6px;font-size:13px">
                <rk-check [(value)]="eventChecked[event]" [aria]="event" /> <span class="mono tiny">{{ event }}</span>
              </label>
            }
          </div>
          @if (hookError()) { <div class="error-box" role="alert">{{ hookError() }}</div> }
          <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
            <button type="button" class="btn" (click)="hookOpen.set(false)">{{ i18n.t('common.cancel') }}</button>
            <button type="button" class="btn btn-primary" (click)="createHook()" [disabled]="busy()">
              {{ i18n.t('common.create') }}</button>
          </div>
        }
      </rk-modal>
    }
  `,
})
export class IntegrationsComponent implements OnInit {

  scopes = ['asn:write', 'orders:write', 'stock:read'];
  scopeChecked: Record<string, boolean> = { 'asn:write': true, 'orders:write': true, 'stock:read': false };
  events = ['asn.received', 'order.shipped', 'invoice.issued', 'stock.expiring'];
  eventChecked: Record<string, boolean> = {
    'asn.received': true, 'order.shipped': true, 'invoice.issued': true, 'stock.expiring': false,
  };

  i18n = inject(I18nService);
  api = inject(ApiService);
  master = inject(MasterStore);
  toast = inject(ToastStore);

  keys = signal<ApiKey[]>([]);
  hooks = signal<Webhook[]>([]);
  deliveries = signal<Delivery[]>([]);
  busy = signal(false);

  keyOpen = signal(false);
  kName = signal('');
  kDepositor = signal('');
  keyError = signal('');
  createdKey = signal('');

  hookOpen = signal(false);
  hUrl = signal('');
  hDepositor = signal('');
  hookError = signal('');
  createdSecret = signal('');

  depositorOptionsWithAll = computed(() => [
    { value: '', label: '— ' + this.i18n.t('common.all') },
    ...this.master.depositorOptions(),
  ]);

  async ngOnInit() {
    await Promise.all([this.master.loadDepositors(), this.load()]);
  }

  async load() {
    try {
      const [keys, hooks, deliveries] = await Promise.all([
        firstValueFrom(this.api.get<ApiKey[]>('/integrations/api-keys')),
        firstValueFrom(this.api.get<Webhook[]>('/integrations/webhooks')),
        firstValueFrom(this.api.get<{ content: Delivery[] }>('/integrations/deliveries')),
      ]);
      this.keys.set(keys);
      this.hooks.set(hooks);
      this.deliveries.set(deliveries.content);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    }
  }

  async createKey() {
    const selected = this.scopes.filter(s => this.scopeChecked[s]);
    if (!this.kName() || !this.kDepositor() || selected.length === 0) {
      this.keyError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.keyError.set('');
    try {
      const result = await firstValueFrom(this.api.post<{ key: string }>('/integrations/api-keys', {
        name: this.kName(),
        depositorId: Number(this.kDepositor()),
        scopes: selected,
      }));
      this.createdKey.set(result.key);
      await this.load();
    } catch (e) {
      this.keyError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async toggleKey(key: ApiKey) {
    try {
      await firstValueFrom(this.api.patch(`/integrations/api-keys/${key.id}`, { active: !key.active }));
      await this.load();
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    }
  }

  async createHook() {
    const selected = this.events.filter(ev => this.eventChecked[ev]);
    if (!this.hUrl() || selected.length === 0) {
      this.hookError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.hookError.set('');
    try {
      const result = await firstValueFrom(this.api.post<{ secret: string }>('/integrations/webhooks', {
        url: this.hUrl(),
        depositorId: this.hDepositor() ? Number(this.hDepositor()) : undefined,
        events: selected,
      }));
      this.createdSecret.set(result.secret);
      await this.load();
    } catch (e) {
      this.hookError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }

  async toggleHook(hook: Webhook) {
    try {
      await firstValueFrom(this.api.patch(`/integrations/webhooks/${hook.id}`, { active: !hook.active }));
      await this.load();
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    }
  }

  async process() {
    this.busy.set(true);
    try {
      const result = await firstValueFrom(this.api.post<{ processed: number }>('/integrations/deliveries/process'));
      this.toast.ok(`${result.processed} ✓`);
      await this.load();
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
