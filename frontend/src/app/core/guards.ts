import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthStore } from './auth.store';

export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  if (!auth.isLoggedIn()) {
    return router.navigateByUrl('/login');
  }
  return true;
};

export const staffGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  if (!auth.isLoggedIn()) return router.navigateByUrl('/login');
  if (auth.isDepositor()) return router.navigateByUrl('/portal/stock');
  if (auth.role() === 'FINANCE') return router.navigateByUrl('/billing/invoices');
  return true;
};

export const financeGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  if (!auth.isLoggedIn()) return router.navigateByUrl('/login');
  if (auth.isDepositor()) return router.navigateByUrl('/portal/invoices');
  if (!['ADMIN', 'SUPERVISOR', 'FINANCE'].includes(auth.role() ?? '')) {
    return router.navigateByUrl('/dashboard');
  }
  return true;
};

export const depositorPortalGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  if (!auth.isLoggedIn()) return router.navigateByUrl('/login');
  if (!auth.isDepositor()) return router.navigateByUrl('/dashboard');
  return true;
};
