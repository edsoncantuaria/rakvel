import { NgModule } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';
import {
  Warehouse, Forklift, ScanBarcode, PackageSearch, MapPinned, Boxes, PackageX,
  ClipboardCheck, ClipboardList, ShoppingCart, Layers, PackageOpen, Truck,
  Calculator, FileText, Plus, Building2, KeyRound, Webhook, Users, ScrollText,
  Settings, Search, ChevronsRight, ChevronRight, X, Check, AlertTriangle,
  RotateCcw, ArrowRightLeft, Lock, LockOpen, Printer, CircleCheck, LogOut,
  UserRound, CircleGauge, CalendarClock, Barcode, Package, TriangleAlert,
  Ban, CircleAlert, RefreshCw, Eye, TrendingUp, CircleDot, ArrowDown,
  CircleStop, HandCoins, BadgeCheck, Landmark, History, LayoutDashboard,
  SlidersHorizontal, Columns3,
} from 'lucide-angular';

/**
 * Icons used across the system (package icons only; the brand mark is the
 * only hand-drawn SVG and lives in ui/mark.ts).
 */
const RAKVEL_ICONS = {
  warehouse: Warehouse,
  forklift: Forklift,
  'scan-barcode': ScanBarcode,
  'package-search': PackageSearch,
  'map-pinned': MapPinned,
  boxes: Boxes,
  'package-x': PackageX,
  'clipboard-check': ClipboardCheck,
  'clipboard-list': ClipboardList,
  'shopping-cart': ShoppingCart,
  layers: Layers,
  'package-open': PackageOpen,
  truck: Truck,
  calculator: Calculator,
  'file-text': FileText,
  plus: Plus,
  'building-2': Building2,
  keyround: KeyRound,
  webhook: Webhook,
  users: Users,
  'scroll-text': ScrollText,
  settings: Settings,
  search: Search,
  'chevrons-right': ChevronsRight,
  'chevron-right': ChevronRight,
  x: X,
  check: Check,
  'alert-triangle': AlertTriangle,
  'rotate-ccw': RotateCcw,
  'arrow-right-left': ArrowRightLeft,
  lock: Lock,
  'lock-open': LockOpen,
  printer: Printer,
  'circle-check': CircleCheck,
  logout: LogOut,
  user: UserRound,
  gauge: CircleGauge,
  'calendar-clock': CalendarClock,
  barcode: Barcode,
  package: Package,
  warning: TriangleAlert,
  ban: Ban,
  'circle-alert': CircleAlert,
  refresh: RefreshCw,
  eye: Eye,
  trending: TrendingUp,
  dot: CircleDot,
  stop: CircleStop,
  coins: HandCoins,
  'badge-check': BadgeCheck,
  landmark: Landmark,
  history: History,
  dashboard: LayoutDashboard,
  sliders: SlidersHorizontal,
  columns: Columns3,
};

/** Import this once per page: imports: [IconsModule] */
@NgModule({
  imports: [LucideAngularModule.pick(RAKVEL_ICONS)],
  exports: [LucideAngularModule],
})
export class IconsModule {}
