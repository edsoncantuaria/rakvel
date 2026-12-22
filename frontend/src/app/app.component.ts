import { Component, computed, HostListener, inject, signal } from '@angular/core';
import { Router, RouterOutlet, RouterLink, NavigationEnd, ActivatedRoute } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { I18nService } from './core/i18n.service';
import { AuthStore } from './core/auth.store';
import { WarehouseStore } from './core/warehouse.store';
import { ApiService, ApiFailure } from './core/api.service';
import { ToastStore } from './core/toast.store';
import { MarkComponent } from './ui/mark';
import { LangPickerComponent } from './ui/flags';
import { IconsModule } from './ui/icons.module';
import { ComboComponent, ComboOption } from './ui/combo';
import { ToastsComponent } from './ui/overlay';
import { ConfirmComponent } from './ui/overlay';
import { firstValueFrom } from 'rxjs';

interface Segment {
  id: string;
  labelKey: string;
  icon: string;
  match: RegExp;
  pages: { route: string; labelKey: string; icon: string }[];
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, MarkComponent, LangPickerComponent,
    IconsModule, ComboComponent, ToastsComponent, ConfirmComponent],
  template: `
    <!-- ==================== LANDING / AUTH (bare) ==================== -->
    @if (bareRoutes()) {
      <router-outlet />
    } @else if (auth.isLoggedIn()) {

      <!-- ==================== FLOW RAIL ==================== -->
      <header class="rail" role="banner">
        <a class="rail-brand" routerLink="/dashboard" aria-label="Rakvel">
          <rk-mark [size]="26" />
        </a>

        @if (!auth.isDepositor()) {
          <!-- warehouse tag selector (yellow label) -->
          <div class="wh-tag">
            <lucide-icon name="warehouse" size="15" aria-hidden="true"/>
            @if (warehouseStore.warehouses().length > 0) {
              <rk-combo class="wh-combo" [options]="warehouseOptions()"
                [value]="warehouseKey()"
                (change)="onWarehouse($event)"
                aria="{{ i18n.t('nav.warehouse') }}" placeholder="{{ i18n.t('nav.warehouse') }}" />
            } @else {
              <span class="tiny">{{ i18n.t('nav.warehouse') }}</span>
            }
          </div>

          <nav class="rail-flow" [attr.aria-label]="i18n.t('nav.index')">
            @for (segment of segments; track segment.id) {
              <a class="rail-item" [class.active]="segmentId() === segment.id"
                (click)="go(segment.pages[0].route)" href="#"
                (keydown.enter)="$event.preventDefault(); go(segment.pages[0].route)"
                (click)="$event.preventDefault()">
                {{ i18n.t(segment.labelKey) }}
              </a>
              @if (!$last) { <lucide-icon class="rail-chev" name="chevron-right" size="14" aria-hidden="true"/> }
            }
          </nav>
        } @else {
          <nav class="rail-flow" [attr.aria-label]="i18n.t('nav.index')">
            <a class="rail-item" [class.active]="url().startsWith('/portal')" (click)="go('/portal/stock')" href="#"
              (keydown.enter)="$event.preventDefault(); go('/portal/stock')" (click)="$event.preventDefault()">
              {{ i18n.t('nav.portal') }}</a>
          </nav>
        }

        <div class="rail-right">
          <button type="button" class="rail-search" (click)="searchOpen.set(true)"
            [attr.aria-label]="i18n.t('nav.search') + ' (Ctrl+K)'">
            <lucide-icon name="search" size="14" aria-hidden="true"/>
            <span>{{ i18n.t('nav.search') }}</span>
            <kbd class="mono">Ctrl K</kbd>
          </button>
          <rk-lang-picker class="rail-lang" [current]="i18n.lang()" (choose)="i18n.set($event)" />
          <div class="menu-anchor">
            <button type="button" class="rail-user" (click)="userMenu.set(!userMenu())"
              aria-haspopup="menu" [attr.aria-expanded]="userMenu()">
              <span class="monogram">{{ monogram() }}</span>
              <span class="tiny user-name">{{ auth.user()?.name }}</span>
            </button>
            @if (userMenu()) {
              <div class="menu-panel" role="menu">
                <div class="menu-label">{{ auth.user()?.email }} · {{ roleLabel() }}</div>
                @if (isAdmin()) {
                  <button type="button" class="menu-item" role="menuitem" (click)="go('/admin/warehouses'); userMenu.set(false)">
                    <lucide-icon name="warehouse" size="15"/> {{ i18n.t('wh.title') }}</button>
                  <button type="button" class="menu-item" role="menuitem" (click)="go('/admin/depositors'); userMenu.set(false)">
                    <lucide-icon name="building-2" size="15"/> {{ i18n.t('index.depositors') }}</button>
                  <button type="button" class="menu-item" role="menuitem" (click)="go('/admin/integrations'); userMenu.set(false)">
                    <lucide-icon name="webhook" size="15"/> {{ i18n.t('index.integrations') }}</button>
                  <button type="button" class="menu-item" role="menuitem" (click)="go('/admin/users'); userMenu.set(false)">
                    <lucide-icon name="users" size="15"/> {{ i18n.t('index.users') }}</button>
                  <button type="button" class="menu-item" role="menuitem" (click)="go('/admin/audit'); userMenu.set(false)">
                    <lucide-icon name="scroll-text" size="15"/> {{ i18n.t('index.audit') }}</button>
                  <button type="button" class="menu-item" role="menuitem" (click)="go('/admin/settings'); userMenu.set(false)">
                    <lucide-icon name="settings" size="15"/> {{ i18n.t('index.settings') }}</button>
                }
                <div class="menu-sep"></div>
                <button type="button" class="menu-item" role="menuitem" (click)="logout()">
                  <lucide-icon name="logout" size="15"/> {{ i18n.t('nav.logout') }}</button>
              </div>
            }
          </div>
        </div>
      </header>

      <!-- ==================== BODY: index contextual + content ==================== -->
      <div class="shell-body">
        @if (showIndex()) {
          <aside class="index" [class.collapsed]="indexCollapsed()">
            <button type="button" class="index-toggle" (click)="toggleIndex()"
              [attr.aria-expanded]="!indexCollapsed()"
              [attr.aria-label]="indexCollapsed() ? i18n.t('nav.index') : i18n.t('common.close')">
              <lucide-icon name="chevrons-right" size="15" [class.flip]="indexCollapsed()"/>
            </button>
            <nav class="index-list" [attr.aria-label]="i18n.t('nav.index')">
              @for (page of indexPages(); track page.route) {
                <a class="index-item" [class.active]="url().startsWith(page.route)"
                  [routerLink]="page.route" [title]="i18n.t(page.labelKey)">
                  <lucide-icon [name]="page.icon" size="15"/>
                  @if (!indexCollapsed()) { <span>{{ i18n.t(page.labelKey) }}</span> }
                </a>
              }
            </nav>
          </aside>
        }

        <main class="content" [attr.aria-busy]="false">
          <router-outlet />
        </main>
      </div>

      <!-- ==================== MOBILE BOTTOM BAR ==================== -->
      @if (!searchOpen()) {
        <nav class="mobile-bar" [attr.aria-label]="i18n.t('nav.index')">
          @if (auth.isDepositor()) {
            @for (page of portalPages(); track page.route) {
              <a [routerLink]="page.route" class="mb-item" [class.active]="url().startsWith(page.route)">
                <lucide-icon [name]="page.icon" size="18"/>
                <span>{{ i18n.t(page.labelKey) }}</span>
              </a>
            }
          } @else {
            @for (segment of segments; track segment.id) {
              <button type="button" class="mb-item" [class.active]="segmentId() === segment.id"
                (click)="mobileSheet.set(segment)">
                <lucide-icon [name]="segment.icon" size="18"/>
                <span>{{ i18n.t(segment.labelKey) }}</span>
              </button>
            }
          }
          <button type="button" class="mb-item" (click)="searchOpen.set(true)" [attr.aria-label]="i18n.t('nav.search')">
            <lucide-icon name="search" size="18"/><span>{{ i18n.t('nav.search') }}</span>
          </button>
        </nav>
      }

      <!-- mobile sheet: pages of the tapped segment -->
      @if (mobileSheet()) {
        <div class="overlay" (click)="mobileSheet.set(null)">
          <div class="mobile-sheet" role="dialog" aria-modal="true">
            @for (page of mobileSheet()!.pages; track page.route) {
              <a [routerLink]="page.route" class="combo-item" (click)="mobileSheet.set(null)">
                <lucide-icon [name]="page.icon" size="16"/> {{ i18n.t(page.labelKey) }}
              </a>
            }
          </div>
        </div>
      }

      <!-- ==================== GLOBAL SEARCH (Ctrl/Cmd+K) ==================== -->
      @if (searchOpen()) {
        <div class="overlay search-overlay" (click)="searchOpen.set(false)">
          <div class="search-palette" role="dialog" aria-modal="true" [attr.aria-label]="i18n.t('nav.search')">
            <input #searchField class="input search-field" [value]="searchQuery()"
              (input)="onSearch($event)" placeholder="{{ i18n.t('nav.searchHint') }}"
              [attr.aria-label]="i18n.t('nav.search')" autofocus />
            @if (searchResults().length > 0) {
              <div class="search-results">
                @for (r of searchResults(); track r.title + r.kind; let i = $index) {
                  <button type="button" class="combo-item" [class.active]="i === searchActive()"
                    (mouseenter)="searchActive.set(i)"
                    (click)="goResult(r.route)">
                    <span class="search-kind tag neutral">{{ r.kind }}</span>
                    <span class="search-title mono">{{ r.title }}</span>
                    <span class="combo-detail">{{ r.detail }}</span>
                  </button>
                }
              </div>
            } @else if (searchQuery().length > 0) {
              <div class="combo-empty">{{ i18n.t('common.none') }}</div>
            } @else {
              <div class="combo-empty">{{ i18n.t('nav.searchHint') }}</div>
            }
          </div>
        </div>
      }
    }
    <rk-toasts />
    <rk-confirm />
  `,
  styles: [`
    /* ---------- flow rail ---------- */
    .rail {
      display: flex;
      align-items: stretch;
      gap: 4px;
      background: var(--steel);
      color: #F6F5F2;
      height: var(--rail-h);
      padding: 0 10px;
      position: sticky;
      top: 0;
      z-index: 50;
    }
    .rail-brand { display: flex; align-items: center; padding: 0 6px; }
    .rail-brand:hover { text-decoration: none; }
    .wh-tag {
      display: flex;
      align-items: center;
      gap: 6px;
      background: var(--tag);
      color: var(--ink);
      border-radius: var(--r-1);
      padding: 4px 8px;
      margin: 7px 8px;
      min-width: 150px;
      max-width: 230px;
    }
    .wh-combo { flex: 1; }
    .wh-combo .combo-box {
      background: transparent;
      border: none;
      color: var(--ink);
      min-height: 24px;
      padding: 0;
      font-weight: 600;
      font-size: 12.5px;
    }
    .wh-combo .combo-box:focus { box-shadow: none; }
    .rail-flow {
      display: flex;
      align-items: stretch;
      gap: 2px;
      flex: 1;
      min-width: 0;
    }
    .rail-item {
      display: flex;
      align-items: center;
      padding: 0 16px;
      color: rgba(246, 245, 242, 0.82);
      font-size: 13.5px;
      font-weight: 600;
      text-decoration: none;
      position: relative;
      white-space: nowrap;
      transition: color var(--t-fast) var(--ease), background var(--t-fast) var(--ease);
    }
    .rail-item:hover { color: #FFFFFF; background: rgba(255, 255, 255, 0.06); }
    .rail-item.active { color: #FFFFFF; }
    .rail-item.active::after {
      content: "";
      position: absolute;
      left: 12px;
      right: 12px;
      bottom: 0;
      height: 3px;
      background: var(--beam);
      border-radius: 2px 2px 0 0;
    }
    .rail-chev { align-self: center; opacity: 0.45; }
    .rail-right { display: flex; align-items: center; gap: 8px; }
    .rail-search {
      display: flex;
      align-items: center;
      gap: 7px;
      background: rgba(255, 255, 255, 0.1);
      border: 1px solid rgba(255, 255, 255, 0.22);
      color: rgba(246, 245, 242, 0.85);
      border-radius: var(--r-1);
      padding: 5px 10px;
      font-size: 12.5px;
      cursor: pointer;
      min-height: 32px;
      transition: background var(--t-fast) var(--ease);
    }
    .rail-search:hover { background: rgba(255, 255, 255, 0.18); }
    .rail-search kbd {
      font-size: 10px;
      border: 1px solid rgba(255, 255, 255, 0.3);
      border-radius: 2px;
      padding: 1px 4px;
    }
    .rail-lang { display: flex; }
    .rail-lang .flag-btn.on { background: rgba(255,255,255,0.12); border-color: rgba(255,255,255,0.25); }
    .rail-user {
      display: flex;
      align-items: center;
      gap: 8px;
      background: none;
      border: none;
      color: inherit;
      cursor: pointer;
      padding: 4px 6px;
      border-radius: var(--r-1);
      font-family: inherit;
    }
    .rail-user:hover { background: rgba(255, 255, 255, 0.08); }
    .monogram {
      width: 28px;
      height: 28px;
      border-radius: var(--r-1);
      background: var(--tag);
      color: var(--ink);
      display: inline-flex;
      align-items: center;
      justify-content: center;
      font-weight: 700;
      font-size: 12.5px;
    }
    .user-name { max-width: 130px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

    /* ---------- body ---------- */
    .shell-body { display: flex; min-height: calc(100vh - var(--rail-h)); }
    .index {
      width: var(--index-w);
      background: var(--surface);
      border-right: 1px solid var(--line-soft);
      transition: width var(--t-med) var(--ease);
      flex: none;
      display: flex;
      flex-direction: column;
    }
    .index.collapsed { width: var(--index-w-collapsed); }
    .index-toggle {
      border: none;
      background: none;
      color: var(--ink-2);
      cursor: pointer;
      padding: 12px 14px;
      display: flex;
      align-self: flex-end;
      transition: transform var(--t-med) var(--ease), color var(--t-fast);
    }
    .index-toggle:hover { color: var(--ink); }
    .index-toggle .flip { transform: rotate(180deg); }
    .index-list { display: flex; flex-direction: column; padding: 0 6px; gap: 2px; }
    .index-item {
      display: flex;
      align-items: center;
      gap: 10px;
      color: var(--ink-2);
      text-decoration: none;
      font-size: 13px;
      padding: 8px 10px;
      border-radius: var(--r-1);
      border-left: 3px solid transparent;
      white-space: nowrap;
      transition: background var(--t-fast) var(--ease), color var(--t-fast) var(--ease),
        border-color var(--t-fast) var(--ease);
    }
    .index-item:hover { color: var(--ink); background: var(--surface-hi); }
    .index-item.active {
      color: var(--ink);
      background: var(--surface-hi);
      border-left-color: var(--beam);
      font-weight: 600;
    }
    .index.collapsed .index-item { justify-content: center; padding: 10px 8px; border-left-width: 0; }
    .index.collapsed .index-item.active { background: var(--steel-soft); }
    .content { flex: 1; min-width: 0; }

    /* ---------- mobile ---------- */
    .mobile-bar {
      display: none;
      position: fixed;
      bottom: 0;
      left: 0;
      right: 0;
      background: var(--steel);
      z-index: 60;
      padding: 4px 6px calc(4px + env(safe-area-inset-bottom));
    }
    .mb-item {
      flex: 1;
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 2px;
      background: none;
      border: none;
      color: rgba(246,245,242,0.72);
      font-size: 10.5px;
      padding: 6px 2px;
      min-height: 44px;
      cursor: pointer;
      text-decoration: none;
      border-top: 2px solid transparent;
      font-family: inherit;
    }
    .mb-item.active { color: #fff; border-top-color: var(--beam); }
    .mobile-sheet {
      position: fixed;
      left: 12px;
      right: 12px;
      bottom: calc(64px + env(safe-area-inset-bottom));
      background: var(--surface-hi);
      border: 1px solid var(--line);
      border-radius: var(--r-2);
      padding: 6px;
      z-index: 100;
      animation: combo-in var(--t-fast) var(--ease);
    }
    .mobile-sheet .combo-item { padding: 13px 12px; font-size: 14px; }

    /* ---------- search palette ---------- */
    .search-overlay { align-items: flex-start; padding-top: 12vh; }
    .search-palette {
      background: var(--surface-hi);
      border: 1px solid var(--line);
      border-radius: var(--r-2);
      width: min(640px, 100%);
      overflow: hidden;
      animation: pop-in var(--t-fast) var(--ease);
    }
    .search-field {
      border: none;
      border-bottom: 1px solid var(--line-soft);
      border-radius: 0;
      font-size: 15px;
      padding: 14px 16px;
      min-height: 48px;
    }
    .search-field:focus { box-shadow: none; }
    .search-results { max-height: 340px; overflow: auto; padding: 6px; }
    .search-kind { min-width: 74px; justify-content: center; }
    .search-title { flex: none; }

    @media (max-width: 860px) {
      .rail { height: 48px; }
      .rail-flow, .index { display: none; }
      .wh-tag { min-width: 110px; }
      .rail-search span, .rail-search kbd { display: none; }
      .rail-user .user-name { display: none; }
      .mobile-bar { display: flex; }
      .shell-body { min-height: calc(100vh - 48px); }
    }
  `],
})
export class AppComponent {

  segments: Segment[] = [
    {
      id: 'inbound',
      labelKey: 'nav.inbound',
      icon: 'forklift',
      match: /\/inbound|\/dashboard/,
      pages: [
        { route: '/inbound/docks', labelKey: 'index.docks', icon: 'calendar-clock' },
        { route: '/inbound/asns', labelKey: 'index.asns', icon: 'scan-barcode' },
        { route: '/inbound/putaway', labelKey: 'index.putaway', icon: 'map-pinned' },
      ],
    },
    {
      id: 'storage',
      labelKey: 'nav.storage',
      icon: 'boxes',
      match: /\/storage/,
      pages: [
        { route: '/storage/stock', labelKey: 'index.stock', icon: 'package-search' },
        { route: '/storage/locations', labelKey: 'index.locations', icon: 'map-pinned' },
        { route: '/storage/inventory', labelKey: 'index.inventory', icon: 'clipboard-check' },
      ],
    },
    {
      id: 'outbound',
      labelKey: 'nav.outbound',
      icon: 'truck',
      match: /\/outbound/,
      pages: [
        { route: '/outbound/orders', labelKey: 'index.orders', icon: 'shopping-cart' },
        { route: '/outbound/waves', labelKey: 'index.waves', icon: 'layers' },
        { route: '/outbound/packing', labelKey: 'index.packing', icon: 'package-open' },
        { route: '/outbound/shipping', labelKey: 'index.shipping', icon: 'truck' },
      ],
    },
    {
      id: 'billing',
      labelKey: 'nav.billing',
      icon: 'calculator',
      match: /\/billing/,
      pages: [
        { route: '/billing/preview', labelKey: 'index.preview', icon: 'calculator' },
        { route: '/billing/invoices', labelKey: 'index.invoices', icon: 'file-text' },
        { route: '/billing/vas', labelKey: 'index.vas', icon: 'coins' },
      ],
    },
  ];

  portalSegment: Segment | null = {
    id: 'portal',
    labelKey: 'nav.portal',
    icon: 'package',
    match: /\/portal/,
    pages: [
      { route: '/portal/stock', labelKey: 'index.portalStock', icon: 'package-search' },
      { route: '/portal/orders', labelKey: 'index.portalOrders', icon: 'shopping-cart' },
      { route: '/portal/invoices', labelKey: 'index.portalInvoices', icon: 'file-text' },
    ],
  };

  i18n = inject(I18nService);
  auth = inject(AuthStore);
  warehouseStore = inject(WarehouseStore);
  api = inject(ApiService);
  toast = inject(ToastStore);
  router = inject(Router);

  url = toSignal(this.router.events.pipe(
    filter((e): e is NavigationEnd => e instanceof NavigationEnd),
    map(e => e.urlAfterRedirects),
  ), { initialValue: this.router.url });

  bareRoutes = computed(() => this.url() === '/' || this.url().startsWith('/login'));

  indexCollapsed = signal(localStorage.getItem('rakvel.index') === 'collapsed');
  userMenu = signal(false);
  searchOpen = signal(false);
  searchQuery = signal('');
  searchResults = signal<{ kind: string; title: string; detail: string; route: string }[]>([]);
  searchActive = signal(0);
  mobileSheet = signal<Segment | null>(null);

  segmentId = computed(() => {
    const url = this.url();
    const seg = this.segments.find(s => s.match.test(url));
    return seg?.id ?? null;
  });

  activeSegment = computed(() => this.segments.find(s => s.id === this.segmentId()) ?? null);

  monogram = computed(() => (this.auth.user()?.name ?? 'R').charAt(0).toUpperCase());

  roleLabel = computed(() => {
    const role = this.auth.role();
    return role ? this.i18n.t('role.' + role) : '';
  });

  isAdmin = computed(() => ['ADMIN', 'SUPERVISOR'].includes(this.auth.role() ?? ''));

  warehouseKey = computed(() => String(this.warehouseStore.current()?.id ?? ''));

  portalPages = computed(() => this.portalSegment?.pages ?? []);

  indexPages = computed(() => this.auth.isDepositor()
    ? this.portalSegment?.pages ?? []
    : this.activeSegment()?.pages ?? []);

  showIndex = computed(() => this.auth.isDepositor()
    ? !!this.portalSegment
    : !!this.activeSegment());

  warehouseOptions = computed<ComboOption[]>(() =>
    this.warehouseStore.warehouses().map(w => ({
      value: String(w.id),
      label: w.code,
      detail: w.name,
    })));

  constructor() {
    this.router.events.pipe(filter(e => e instanceof NavigationEnd)).subscribe(() => {
      this.userMenu.set(false);
      this.mobileSheet.set(null);
    });
    if (this.auth.isLoggedIn() && !this.auth.isDepositor()) {
      void this.warehouseStore.load();
    }
  }

  @HostListener('document:keydown', ['$event'])
  onKey(e: KeyboardEvent) {
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
      e.preventDefault();
      this.searchOpen.set(true);
      setTimeout(() => (document.querySelector('.search-field') as HTMLInputElement)?.focus());
    } else if (this.searchOpen()) {
      if (e.key === 'Escape') this.searchOpen.set(false);
      if (e.key === 'ArrowDown') {
        e.preventDefault();
        this.searchActive.set(Math.min(this.searchActive() + 1, this.searchResults().length - 1));
      }
      if (e.key === 'ArrowUp') {
        e.preventDefault();
        this.searchActive.set(Math.max(this.searchActive() - 1, 0));
      }
      if (e.key === 'Enter') {
        const result = this.searchResults()[this.searchActive()];
        if (result) this.goResult(result.route);
      }
    }
  }

  onSearch(e: Event) {
    const q = (e.target as HTMLInputElement).value;
    this.searchQuery.set(q);
    this.searchActive.set(0);
    if (q.length < 2) {
      this.searchResults.set([]);
      return;
    }
    void firstValueFrom(this.api.get<{ results: { kind: string; title: string; detail: string; route: string }[] }>(
      '/search', { q })).then(res => this.searchResults.set(res.results)).catch((err: ApiFailure) => {
        void err;
      });
  }

  goResult(route: string) {
    this.searchOpen.set(false);
    this.searchQuery.set('');
    this.router.navigateByUrl(route);
  }

  onWarehouse(value: string) {
    this.warehouseStore.select(Number(value));
  }

  go(route: string) {
    this.router.navigateByUrl(route);
  }

  toggleIndex() {
    const next = !this.indexCollapsed();
    this.indexCollapsed.set(next);
    localStorage.setItem('rakvel.index', next ? 'collapsed' : 'open');
  }

  logout() {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}
