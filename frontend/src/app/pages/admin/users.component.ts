import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService, ApiFailure } from '../../core/api.service';
import { I18nService } from '../../core/i18n.service';
import { ToastStore } from '../../core/toast.store';
import { MasterStore } from '../../core/master.store';
import { IconsModule } from '../../ui/icons.module';
import {  } from 'lucide-angular';
import { ModalComponent } from '../../ui/overlay';
import { ComboComponent } from '../../ui/combo';

interface UserRow {
  id: number;
  email: string;
  name: string;
  role: string;
  active: boolean;
  depositorId?: number;
}

@Component({
  selector: 'rk-users',
  standalone: true,
  imports: [FormsModule, IconsModule, ModalComponent, ComboComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ i18n.t('user.title') }}</h1>
          <p class="sub muted tiny">RBAC · {{ i18n.t('portal.readonly') }}</p>
        </div>
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <lucide-icon name="plus" size="15"/> {{ i18n.t('user.new') }}</button>
      </div>

      @if (loading()) {
        <div class="loading"><span class="spinner"></span>{{ i18n.t('common.loading') }}</div>
      } @else {
        <div class="table-wrap">
          <table class="rk">
            <thead><tr>
              <th>{{ i18n.t('auth.email') }}</th>
              <th>{{ i18n.t('auth.name') }}</th>
              <th>{{ i18n.t('user.role') }}</th>
              <th>{{ i18n.t('common.status') }}</th>
            </tr></thead>
            <tbody>
              @for (user of users(); track user.id) {
                <tr>
                  <td class="mono tiny">{{ user.email }}</td>
                  <td>{{ user.name }}</td>
                  <td><span class="tag" [class.info]="user.role === 'ADMIN'"
                    [class.ok]="user.role === 'DEPOSITOR'">{{ i18n.t('role.' + user.role) }}</span></td>
                  <td><span class="tag" [class.ok]="user.active">{{ user.active ? '✓' : '—' }}</span></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>

    @if (newOpen()) {
      <rk-modal [title]="i18n.t('user.new')" (close)="newOpen.set(false)">
        <div class="form-grid">
          <div class="field"><label>{{ i18n.t('auth.name') }}</label>
            <input class="input" [(ngModel)]="nName" /></div>
          <div class="field"><label>{{ i18n.t('auth.email') }}</label>
            <input class="input" type="email" [(ngModel)]="nEmail" /></div>
          <div class="field"><label>{{ i18n.t('auth.password') }}</label>
            <input class="input" type="password" [(ngModel)]="nPassword" autocomplete="new-password" /></div>
          <div class="field"><label>{{ i18n.t('user.role') }}</label>
            <rk-combo [options]="roleOptions()" [value]="nRole()" (change)="onRole($event)" aria="role" /></div>
          @if (nRole() === 'DEPOSITOR') {
            <div class="field span2"><label>{{ i18n.t('common.depositor') }}</label>
              <rk-combo [options]="master.depositorOptions()" [value]="nDepositor()" (change)="nDepositor.set($event)" aria="depositor" /></div>
          }
        </div>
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
export class UsersComponent implements OnInit {

  i18n = inject(I18nService);
  api = inject(ApiService);
  master = inject(MasterStore);
  toast = inject(ToastStore);

  users = signal<UserRow[]>([]);
  loading = signal(true);
  busy = signal(false);

  newOpen = signal(false);
  nName = signal('');
  nEmail = signal('');
  nPassword = signal('');
  nRole = signal('OPERATOR');
  nDepositor = signal('');
  newError = signal('');

  roleOptions = computed(() => [
    { value: 'ADMIN', label: this.i18n.t('user.roleAdmin') },
    { value: 'SUPERVISOR', label: this.i18n.t('user.roleSupervisor') },
    { value: 'OPERATOR', label: this.i18n.t('user.roleOperator') },
    { value: 'FINANCE', label: this.i18n.t('user.roleFinance') },
    { value: 'DEPOSITOR', label: this.i18n.t('user.roleDepositor') },
  ]);

  async ngOnInit() {
    await Promise.all([this.master.loadDepositors(), this.load()]);
  }

  async load() {
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.get<UserRow[]>('/auth/users'));
      this.users.set(list);
    } catch (e) {
      this.toast.error((e as ApiFailure).message);
    } finally {
      this.loading.set(false);
    }
  }

  onRole(value: string) {
    this.nRole.set(value);
  }

  openNew() {
    this.newError.set('');
    this.newOpen.set(true);
  }

  async create() {
    if (!this.nName() || !this.nEmail() || this.nPassword().length < 8
      || (this.nRole() === 'DEPOSITOR' && !this.nDepositor())) {
      this.newError.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    this.newError.set('');
    try {
      await firstValueFrom(this.api.post('/auth/users', {
        name: this.nName(),
        email: this.nEmail(),
        password: this.nPassword(),
        role: this.nRole(),
        depositorId: this.nRole() === 'DEPOSITOR' ? Number(this.nDepositor()) : undefined,
      }));
      this.toast.ok(this.i18n.t('user.created'));
      this.newOpen.set(false);
      this.nName.set('');
      this.nEmail.set('');
      this.nPassword.set('');
      await this.load();
    } catch (e) {
      this.newError.set((e as ApiFailure).message);
    } finally {
      this.busy.set(false);
    }
  }
}
