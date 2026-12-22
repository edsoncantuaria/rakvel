import { Injectable, computed, signal } from '@angular/core';
import { HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { ApiService } from './api.service';
import { firstValueFrom, Observable } from 'rxjs';

export interface SessionUser {
  email: string;
  name: string;
  role: 'ADMIN' | 'SUPERVISOR' | 'OPERATOR' | 'FINANCE' | 'DEPOSITOR';
  depositorId?: number | null;
}

@Injectable({ providedIn: 'root' })
export class AuthStore {

  readonly token = signal<string | null>(localStorage.getItem('rakvel.token'));
  readonly user = signal<SessionUser | null>(this.readUser());
  readonly needsSetup = signal<boolean | null>(null);

  readonly isLoggedIn = computed(() => !!this.token());
  readonly isDepositor = computed(() => this.user()?.role === 'DEPOSITOR');
  readonly role = computed(() => this.user()?.role ?? null);

  constructor(private api: ApiService) {}

  async loadSetupStatus(): Promise<boolean> {
    const status = await firstValueFrom(this.api.get<{ needsSetup: boolean }>('/auth/status'));
    this.needsSetup.set(status.needsSetup);
    return status.needsSetup;
  }

  async login(email: string, password: string): Promise<SessionUser> {
    const res = await firstValueFrom(this.api.post<{
      token: string; name: string; email: string;
      role: SessionUser['role']; depositorId: number | null;
    }>('/auth/login', { email, password }));
    return this.adopt(res);
  }

  async setup(email: string, password: string, name: string): Promise<SessionUser> {
    const res = await firstValueFrom(this.api.post<{
      token: string; name: string; email: string;
      role: SessionUser['role']; depositorId: number | null;
    }>('/auth/setup', { email, password, name }));
    return this.adopt(res);
  }

  logout() {
    localStorage.removeItem('rakvel.token');
    localStorage.removeItem('rakvel.user');
    this.token.set(null);
    this.user.set(null);
  }

  private adopt(res: { token: string; name: string; email: string; role: SessionUser['role']; depositorId: number | null }): SessionUser {
    const user: SessionUser = {
      email: res.email, name: res.name, role: res.role, depositorId: res.depositorId ?? null,
    };
    localStorage.setItem('rakvel.token', res.token);
    localStorage.setItem('rakvel.user', JSON.stringify(user));
    this.token.set(res.token);
    this.user.set(user);
    return user;
  }

  private readUser(): SessionUser | null {
    try {
      const raw = localStorage.getItem('rakvel.user');
      return raw ? JSON.parse(raw) as SessionUser : null;
    } catch {
      return null;
    }
  }
}

/** Adds the bearer token to every API request. */
@Injectable()
export class TokenInterceptor implements HttpInterceptor {
  constructor(private auth: AuthStore) {}

  intercept(req: HttpRequest<unknown>, next: HttpHandler): Observable<HttpEvent<unknown>> {
    const token = this.auth.token();
    if (token && req.url.includes('/api/')) {
      return next.handle(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
    }
    return next.handle(req);
  }
}

export function tokenInterceptorFactory(auth: AuthStore): TokenInterceptor {
  return new TokenInterceptor(auth);
}
