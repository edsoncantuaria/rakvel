import { NgModule } from '@angular/core';
import { LucideAngularModule, LUCIDE_ICONS, LucideIconProvider } from 'lucide-angular';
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
export const RAKVEL_ICONS = {
  // PascalCase keys: the component looks up toPascalCase(template name).
  Warehouse: Warehouse,
  Forklift: Forklift,
  ScanBarcode: ScanBarcode,
  PackageSearch: PackageSearch,
  MapPinned: MapPinned,
  Boxes: Boxes,
  PackageX: PackageX,
  ClipboardCheck: ClipboardCheck,
  ClipboardList: ClipboardList,
  ShoppingCart: ShoppingCart,
  Layers: Layers,
  PackageOpen: PackageOpen,
  Truck: Truck,
  Calculator: Calculator,
  FileText: FileText,
  Plus: Plus,
  Building2: Building2,
  Keyround: KeyRound,
  Webhook: Webhook,
  Users: Users,
  ScrollText: ScrollText,
  Settings: Settings,
  Search: Search,
  ChevronsRight: ChevronsRight,
  ChevronRight: ChevronRight,
  X: X,
  Check: Check,
  AlertTriangle: AlertTriangle,
  RotateCcw: RotateCcw,
  ArrowRightLeft: ArrowRightLeft,
  Lock: Lock,
  LockOpen: LockOpen,
  Printer: Printer,
  CircleCheck: CircleCheck,
  Logout: LogOut,
  User: UserRound,
  UserRound: UserRound,
  CircleGauge: CircleGauge,
  CalendarClock: CalendarClock,
  Barcode: Barcode,
  Package: Package,
  TriangleAlert: TriangleAlert,
  Ban: Ban,
  CircleAlert: CircleAlert,
  Refresh: RefreshCw,
  Eye: Eye,
  TrendingUp: TrendingUp,
  CircleDot: CircleDot,
  CircleStop: CircleStop,
  Coins: HandCoins,
  BadgeCheck: BadgeCheck,
  Landmark: Landmark,
  History: History,
  LayoutDashboard: LayoutDashboard,
  SlidersHorizontal: SlidersHorizontal,
  Columns3: Columns3,
};

/** Element declarations for standalone components (imports: [IconsModule]). */
@NgModule({
  imports: [LucideAngularModule],
  exports: [LucideAngularModule],
})
export class IconsModule {}

/** Icon data provider, registered once at bootstrap (app.config). */
export const ICON_PROVIDERS = [
  { provide: LUCIDE_ICONS, multi: true, useValue: new LucideIconProvider(RAKVEL_ICONS) },
];
