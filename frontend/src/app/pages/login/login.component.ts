import { Component, inject, signal, OnInit } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { I18nService } from '../../core/i18n.service';
import { AuthStore } from '../../core/auth.store';
import { WarehouseStore } from '../../core/warehouse.store';
import { ApiFailure } from '../../core/api.service';
import { MarkComponent } from '../../ui/mark';
import { LangPickerComponent } from '../../ui/flags';

@Component({
  selector: 'rk-login',
  standalone: true,
  imports: [RouterLink, FormsModule, MarkComponent, LangPickerComponent],
  template: `
    <div class="login-wrap">
      <header class="login-top">
        <a routerLink="/" class="login-brand" aria-label="Rakvel">
          <rk-mark [size]="24" /><span>Rakvel</span>
        </a>
        <rk-lang-picker [current]="i18n.lang()" (choose)="i18n.set($event)" />
      </header>

      <main class="login-card card" role="main">
        <h1>{{ i18n.t(needsSetup() ? 'auth.setupTitle' : 'auth.loginTitle') }}</h1>
        @if (needsSetup()) {
          <p class="muted">{{ i18n.t('auth.setupSub') }}</p>
        }

        <form (ngSubmit)="submit()" novalidate>
          @if (needsSetup()) {
            <div class="field" [class.invalid]="!!error() && !name()">
              <label for="name">{{ i18n.t('auth.name') }}</label>
              <input class="input" id="name" name="name" [(ngModel)]="name" autocomplete="name" required />
              @if (error() && !name()) { <span class="field-error">{{ i18n.t('common.required') }}</span> }
            </div>
          }
          <div class="field" [class.invalid]="!!error() && !email()">
            <label for="email">{{ i18n.t('auth.email') }}</label>
            <input class="input" id="email" name="email" type="email" [(ngModel)]="email"
              autocomplete="email" required />
            @if (error() && !email()) { <span class="field-error">{{ i18n.t('common.required') }}</span> }
          </div>
          <div class="field" [class.invalid]="!!error() && !password()">
            <label for="password">{{ i18n.t('auth.password') }}</label>
            <input class="input" id="password" name="password" type="password" [(ngModel)]="password"
              autocomplete="current-password" required />
            @if (error() && !password()) { <span class="field-error">{{ i18n.t('common.required') }}</span> }
          </div>

          @if (error()) {
            <div class="error-box" role="alert">{{ error() }}</div>
          }

          <button type="submit" class="btn btn-primary" style="width:100%" [disabled]="busy()">
            {{ needsSetup() ? i18n.t('auth.setup') : i18n.t('auth.login') }}
          </button>
        </form>

        <p class="tiny muted" style="margin-top:16px;text-align:center">
          <a routerLink="/">{{ i18n.t('auth.backLanding') }}</a>
        </p>
      </main>
    </div>
  `,
  styles: [`
    .login-wrap {
      min-height: 100vh;
      display: flex;
      flex-direction: column;
      background: var(--ground);
    }
    .login-top {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 16px 24px;
    }
    .login-brand {
      display: flex;
      align-items: center;
      gap: 8px;
      font-weight: 700;
      font-size: 16px;
      color: var(--ink);
      text-decoration: none;
    }
    .login-card {
      width: min(420px, calc(100vw - 32px));
      margin: 8vh auto 32px;
      padding: 28px;
      animation: pop-in var(--t-med) var(--ease);
    }
    .login-card h1 { font-size: 19px; margin-bottom: 4px; }
  `],
})
export class LoginComponent implements OnInit {

  i18n = inject(I18nService);
  auth = inject(AuthStore);
  warehouseStore = inject(WarehouseStore);
  router = inject(Router);

  needsSetup = signal(false);
  busy = signal(false);
  error = signal('');
  name = signal('');
  email = signal('');
  password = signal('');

  async ngOnInit() {
    try {
      this.needsSetup.set(await this.auth.loadSetupStatus());
      if (!this.needsSetup() && this.auth.isLoggedIn()) {
        this.afterLogin();
      }
    } catch {
      this.needsSetup.set(false);
    }
  }

  async submit() {
    if (this.busy()) return;
    this.error.set('');
    if (!this.email() || !this.password() || (this.needsSetup() && !this.name())) {
      this.error.set(this.i18n.t('common.required'));
      return;
    }
    this.busy.set(true);
    try {
      if (this.needsSetup()) {
        await this.auth.setup(this.email(), this.password(), this.name());
      } else {
        await this.auth.login(this.email(), this.password());
      }
      this.afterLogin();
    } catch (e) {
      const failure = e as ApiFailure;
      this.error.set(failure.code === 'bad_credentials'
        ? this.i18n.t('auth.badLogin') : this.i18n.t('auth.badSetup'));
    } finally {
      this.busy.set(false);
    }
  }

  private afterLogin() {
    const role = this.auth.role();
    if (role === 'DEPOSITOR') {
      void this.router.navigateByUrl('/portal/stock');
    } else {
      void this.warehouseStore.load();
      if (role === 'FINANCE') {
        void this.router.navigateByUrl('/billing/invoices');
      } else {
        void this.router.navigateByUrl('/dashboard');
      }
    }
  }
}
