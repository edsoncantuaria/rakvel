import { Routes } from '@angular/router';
import { LandingComponent } from './pages/landing/landing.component';
import { LoginComponent } from './pages/login/login.component';
import { authGuard, depositorPortalGuard, staffGuard, financeGuard } from './core/guards';

export const routes: Routes = [
  { path: '', component: LandingComponent },
  { path: 'login', component: LoginComponent },
  { path: 'dashboard', canActivate: [staffGuard], loadComponent: () => import('./pages/dashboard/dashboard.component').then(m => m.DashboardComponent) },
  // inbound
  { path: 'inbound/docks', canActivate: [staffGuard], loadComponent: () => import('./pages/inbound/docks.component').then(m => m.DocksComponent) },
  { path: 'inbound/asns', canActivate: [staffGuard], loadComponent: () => import('./pages/inbound/asns.component').then(m => m.AsnsComponent) },
  { path: 'inbound/putaway', canActivate: [staffGuard], loadComponent: () => import('./pages/inbound/putaway.component').then(m => m.PutawayComponent) },
  // storage
  { path: 'storage/stock', canActivate: [staffGuard], loadComponent: () => import('./pages/storage/stock.component').then(m => m.StockComponent) },
  { path: 'storage/locations', canActivate: [staffGuard], loadComponent: () => import('./pages/storage/locations.component').then(m => m.LocationsComponent) },
  { path: 'storage/inventory', canActivate: [staffGuard], loadComponent: () => import('./pages/storage/inventory.component').then(m => m.InventoryComponent) },
  // outbound
  { path: 'outbound/orders', canActivate: [staffGuard], loadComponent: () => import('./pages/outbound/orders.component').then(m => m.OrdersComponent) },
  { path: 'outbound/waves', canActivate: [staffGuard], loadComponent: () => import('./pages/outbound/waves.component').then(m => m.WavesComponent) },
  { path: 'outbound/packing', canActivate: [staffGuard], loadComponent: () => import('./pages/outbound/packing.component').then(m => m.PackingComponent) },
  { path: 'outbound/shipping', canActivate: [staffGuard], loadComponent: () => import('./pages/outbound/shipping.component').then(m => m.ShippingComponent) },
  // billing
  { path: 'billing/preview', canActivate: [financeGuard], loadComponent: () => import('./pages/billing/preview.component').then(m => m.BillingPreviewComponent) },
  { path: 'billing/invoices', canActivate: [financeGuard], loadComponent: () => import('./pages/billing/invoices.component').then(m => m.InvoicesComponent) },
  { path: 'billing/vas', canActivate: [financeGuard], loadComponent: () => import('./pages/billing/vas.component').then(m => m.VasComponent) },
  // admin
  { path: 'admin/warehouses', canActivate: [authGuard], loadComponent: () => import('./pages/admin/warehouses.component').then(m => m.WarehousesComponent) },
  { path: 'admin/depositors', canActivate: [authGuard], loadComponent: () => import('./pages/admin/depositors.component').then(m => m.DepositorsComponent) },
  { path: 'admin/integrations', canActivate: [authGuard], loadComponent: () => import('./pages/admin/integrations.component').then(m => m.IntegrationsComponent) },
  { path: 'admin/users', canActivate: [authGuard], loadComponent: () => import('./pages/admin/users.component').then(m => m.UsersComponent) },
  { path: 'admin/audit', canActivate: [authGuard], loadComponent: () => import('./pages/admin/audit.component').then(m => m.AuditComponent) },
  { path: 'admin/settings', canActivate: [authGuard], loadComponent: () => import('./pages/admin/settings.component').then(m => m.SettingsComponent) },
  // depositor portal
  { path: 'portal/stock', canActivate: [depositorPortalGuard], loadComponent: () => import('./pages/portal/portal-stock.component').then(m => m.PortalStockComponent) },
  { path: 'portal/orders', canActivate: [depositorPortalGuard], loadComponent: () => import('./pages/portal/portal-orders.component').then(m => m.PortalOrdersComponent) },
  { path: 'portal/invoices', canActivate: [depositorPortalGuard], loadComponent: () => import('./pages/portal/portal-invoices.component').then(m => m.PortalInvoicesComponent) },
  { path: '**', redirectTo: '' },
];
