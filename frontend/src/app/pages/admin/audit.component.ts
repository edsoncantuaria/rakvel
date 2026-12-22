import { Component, inject, signal, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';

interface AuditRow {
  id: number;
  at: string;
  actor: string;
  action: string;
  entity: string;
  entityId: string;
  before: string;
  after: string;
}

@Component({
  selector: 'rk-audit',
  standalone: true,
  imports: [FormsModule, DatePipe, IconsModule],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('audit.title') }}</h1>
          <p class="sub muted tiny">{{ i18n.t('audit.before') }} → {{ i18n.t('audit.after') }}</p>
        </div>
        <div class="field" style="margin:0;min-width:240px">
          <input class="input" [(ngModel)]="query" (change)="load()" placeholder="{{ i18n.t('common.search') }}" />
        </div>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('audit.when') }}</th>
              <th>{{ i18n.t('audit.actor') }}</th>
              <th>{{ i18n.t('audit.action') }}</th>
              <th>{{ i18n.t('audit.entity') }}</th>
            </tr></thead>
            <tbody>
              @for (entry of entries(); track entry.id) {
                <tr (click)="open.set(entry)" style="cursor:pointer">
                  <td class="mono tiny">{{ entry.at | date:'short' }}</td>
                  <td class="tiny">{{ entry.actor }}</td>
                  <td><span class="tag neutral">{{ entry.action }}</span></td>
                  <td class="mono tiny">{{ entry.entity }} · {{ entry.entityId }}</td>
                </tr>
              } @empty {
                <tr><td colspan="4"><div class="empty"><strong>{{ i18n.t('common.empty') }}</strong></div></td></tr>
              }
            </tbody>
          </table>
        </div>
        <div class="pager" style="border:none;justify-content:center">
          <button type="button" class="btn btn-ghost btn-sm" (click)="page.set(page() - 1)" [disabled]="page() === 0">
            {{ i18n.t('common.prev') }}</button>
          <button type="button" class="btn btn-ghost btn-sm" (click)="page.set(page() + 1)" [disabled]="!hasMore()">
            {{ i18n.t('common.next') }}</button>
        </div>
      }

      @if (open(); as entry) {
        <div class="overlay" (click)="open.set(null)">
          <div class="modal" role="dialog" aria-modal="true">
            <div class="modal-head">
              <h3>{{ entry.action }} · <span class="mono">{{ entry.entity }} #{{ entry.entityId }}</span></h3>
              <button type="button" class="btn btn-ghost btn-sm" (click)="open.set(null)">✕</button>
            </div>
            <div class="modal-body">
              <p class="tiny muted">{{ entry.actor }} · {{ entry.at | date:'medium' }}</p>
              @if (entry.before) {
                <h2 class="section-title">{{ i18n.t('audit.before') }}</h2>
                <pre class="mono audit-pre">{{ entry.before }}</pre>
              }
              <h2 class="section-title">{{ i18n.t('audit.after') }}</h2>
              <pre class="mono audit-pre">{{ entry.after }}</pre>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .audit-pre {
      background: var(--surface);
      border: 1px solid var(--line-soft);
      border-radius: var(--r-1);
      padding: 10px;
      font-size: 11.5px;
      overflow-x: auto;
      white-space: pre-wrap;
      word-break: break-word;
      margin: 0 0 12px;
    }
  `],
})
export class AuditComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  toast = inject(ToastStore);

  entries = signal<AuditRow[]>([]);
  loading = signal(true);
  query = signal('');
  page = signal(0);
  hasMore = signal(false);
  open = signal<AuditRow | null>(null);

  async ngOnInit() {
    await this.load();
  }

  async load() {
    this.loading.set(true);
    try {
      const res = await firstValueFrom(this.api.get<{ content: AuditRow[]; totalPages: number }>(
        '/audit', { q: this.query() || undefined, page: this.page(), size: 30 }));
      this.entries.set(res.content);
      this.hasMore.set(res.totalPages > this.page() + 1);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }
}
