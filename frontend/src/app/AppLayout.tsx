import { useEffect, useMemo, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  ArrowLeftRight,
  BarChart3,
  Clock,
  History,
  Landmark,
  Lock,
  LogOut,
  Menu,
  Package,
  PanelLeftClose,
  PanelLeftOpen,
  PanelRightClose,
  PanelRightOpen,
  Play,
  ReceiptText,
  RefreshCw,
  Settings,
  ShoppingCart,
  Square,
  User,
  Users,
  Vault,
  X,
  Zap,
} from 'lucide-react';
import { useAuth } from './AuthContext';
import { useShift } from './ShiftContext';
import { QuickSaleReconciliationModal } from '../modules/pos/components/QuickSaleReconciliationModal';
import { SalesHistoryModal } from '../modules/pos/components/SalesHistoryModal';
import { useQuickSalesQuery } from '../modules/pos/hooks/usePos';
import { CloseShiftModal } from '../modules/shifts/components/CloseShiftModal';
import { EndDayModal } from '../modules/shifts/components/EndDayModal';
import { HandoverModal } from '../modules/shifts/components/HandoverModal';
import { OpenShiftModal } from '../modules/shifts/components/OpenShiftModal';
import { StartDayModal } from '../modules/shifts/components/StartDayModal';
import { QuickMovementModal } from '../shared/components/QuickMovementModal';
import {
  SubscriptionBanner,
  SubscriptionHeaderPill,
} from '../shared/components/subscription/SubscriptionBanner';
import { SubscriptionStatusModal } from '../shared/components/subscription/SubscriptionStatusModal';
import { UiScaleControl } from '../shared/components/UiScaleControl';
import { useKeyboardShortcuts } from '../shared/hooks/useKeyboardShortcuts';
import { useSubscription } from '../shared/hooks/useSubscription';
import type { SubscriptionFeatureKey } from '../shared/services/subscriptionApi';
import { formatCurrencyARS } from '../shared/utils/formatters';

interface NavModuleItem {
  to: string;
  label: string;
  shortcut: string;
  altKey: string;
  adminOnly?: boolean;
  featureKey?: SubscriptionFeatureKey;
  icon: React.ComponentType<{ className?: string }>;
}

const NAV_MODULES: NavModuleItem[] = [
  { to: '/pos', label: 'Ventas', shortcut: 'Alt+V', altKey: 'v', icon: ShoppingCart },
  { to: '/inventory', label: 'Inventario', shortcut: 'Alt+S', altKey: 's', icon: Package },
  { to: '/treasury', label: 'Tesorería', shortcut: 'Alt+C', altKey: 'c', icon: Landmark },
  { to: '/shifts', label: 'Turnos', shortcut: 'Alt+T', altKey: 't', icon: Clock },
  { to: '/historial', label: 'Historial', shortcut: 'Alt+H', altKey: 'h', icon: History },
  { to: '/contacts', label: 'Contactos', shortcut: 'Alt+F', altKey: 'f', icon: Users },
  {
    to: '/reports',
    label: 'Reportes',
    shortcut: 'Alt+R',
    altKey: 'r',
    adminOnly: true,
    featureKey: 'reportes_bi',
    icon: BarChart3,
  },
  { to: '/settings', label: 'Configuración', shortcut: 'Alt+G', altKey: 'g', icon: Settings },
];

const LEFT_SIDEBAR_STORAGE_KEY = 'pausa.layout.leftSidebarCollapsed';
const RIGHT_SIDEBAR_STORAGE_KEY = 'pausa.layout.rightSidebarCollapsed';

function readStoredBoolean(key: string): boolean {
  try {
    return window.localStorage.getItem(key) === 'true';
  } catch {
    return false;
  }
}

export function AppLayout() {
  const navigate = useNavigate();
  const location = useLocation();
  const { user, logout } = useAuth();
  const { subscription, isLoading: isSubLoading, hasFeature } = useSubscription();

  const [leftCollapsed, setLeftCollapsed] = useState<boolean>(() =>
    readStoredBoolean(LEFT_SIDEBAR_STORAGE_KEY)
  );
  const [rightCollapsed, setRightCollapsed] = useState<boolean>(() =>
    readStoredBoolean(RIGHT_SIDEBAR_STORAGE_KEY)
  );
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [mobileRightDrawerOpen, setMobileRightDrawerOpen] = useState(false);

  useEffect(() => {
    try {
      window.localStorage.setItem(LEFT_SIDEBAR_STORAGE_KEY, String(leftCollapsed));
    } catch {
      // Ignorar errores de almacenamiento (ej. modo privado)
    }
  }, [leftCollapsed]);

  useEffect(() => {
    try {
      window.localStorage.setItem(RIGHT_SIDEBAR_STORAGE_KEY, String(rightCollapsed));
    } catch {
      // Ignorar errores de almacenamiento (ej. modo privado)
    }
  }, [rightCollapsed]);

  useEffect(() => {
    setMobileNavOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    if (!mobileNavOpen && !mobileRightDrawerOpen) return;
    const handleEscape = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setMobileNavOpen(false);
        setMobileRightDrawerOpen(false);
      }
    };
    window.addEventListener('keydown', handleEscape);
    return () => window.removeEventListener('keydown', handleEscape);
  }, [mobileNavOpen, mobileRightDrawerOpen]);

  const {
    currentShift,
    currentDay,
    cashDashboard,
    isShiftOpen,
    isDayOpen,
    openShiftModalVisible,
    closeShiftModalVisible,
    startDayModalVisible,
    handoverModalVisible,
    endDayModalVisible,
    quickMovementModalVisible,
    quickMovementDefaultIngreso,
    salesHistoryModalVisible,
    quickSalesTrayModalVisible,
    hideOpenShiftModal,
    showCloseShiftModal,
    hideCloseShiftModal,
    showStartDayModal,
    hideStartDayModal,
    showHandoverModal,
    hideHandoverModal,
    showEndDayModal,
    hideEndDayModal,
    showQuickMovementModal,
    hideQuickMovementModal,
    showSalesHistoryModal,
    hideSalesHistoryModal,
    showQuickSalesTrayModal,
    hideQuickSalesTrayModal,
  } = useShift();

  const { data: pendingQuickSales = [] } = useQuickSalesQuery('EN_ESPERA', true);

  const visibleNavModules = useMemo(
    () => NAV_MODULES.filter((m) => !m.adminOnly || user?.rol === 'ADMIN'),
    [user?.rol]
  );

  const isNavFeatureLocked = (featureKey?: SubscriptionFeatureKey) =>
    Boolean(featureKey && !isSubLoading && subscription && !hasFeature(featureKey));

  const shortcuts = useMemo(
    () => [
      ...NAV_MODULES.map((item) => ({
        key: item.altKey,
        altKey: true,
        action: () => navigate(item.to),
      })),
      {
        key: 'm',
        altKey: true,
        action: () => showQuickMovementModal(false),
      },
    ],
    [navigate, showQuickMovementModal]
  );

  useKeyboardShortcuts(shortcuts);

  const operatorLabel = currentShift?.empleado_nombre ?? currentShift?.usuario ?? user?.nombre ?? 'Usuario';

  const runRightDrawerAction = (action: () => void) => {
    setMobileRightDrawerOpen(false);
    action();
  };

  const renderOperativaContent = (onAction: (action: () => void) => void) => (
    <>
      <p className="text-xs text-slate-500">
        {isShiftOpen && currentShift
          ? `${currentShift.tipo_turno} · ${currentShift.horas_transcurridas} hs (${currentShift.empleado_nombre ?? currentShift.usuario})`
          : 'Iniciá turno para habilitar caja y POS'}
      </p>

      <div className="mt-3 space-y-2.5">
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
          <span className="text-xs text-slate-500">Ganado en el turno</span>
          <p className="text-xl font-bold tabular-nums text-slate-900">
            {formatCurrencyARS(cashDashboard?.ganado_turno ?? 0)}
          </p>
        </div>
        <div className="grid grid-cols-2 gap-2">
          <div className="min-w-0 rounded-lg border border-emerald-200 bg-emerald-50/60 p-2.5">
            <span className="block truncate text-xs text-emerald-800">Caja Efectivo</span>
            <p className="truncate text-base font-bold tabular-nums text-emerald-950">
              {formatCurrencyARS(cashDashboard?.efectivo_teorico ?? 0)}
            </p>
          </div>
          <div className="min-w-0 rounded-lg border border-slate-200 bg-slate-50 p-2.5">
            <span className="block truncate text-xs text-slate-500">Transferencias</span>
            <p className="truncate text-base font-bold tabular-nums text-slate-900">
              {formatCurrencyARS(cashDashboard?.ventas_transferencia ?? 0)}
            </p>
          </div>
        </div>
      </div>

      <div className="mt-5 space-y-2">
        <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
          Accesos Rápidos
        </span>

        <button
          type="button"
          onClick={() => onAction(showSalesHistoryModal)}
          className="flex w-full items-center justify-between gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2 text-left text-sm font-semibold text-slate-800 hover:bg-slate-50"
        >
          <span className="flex min-w-0 items-center gap-2">
            <ReceiptText className="h-4 w-4 shrink-0 text-emerald-600" />
            <span className="truncate">Historial de Ventas</span>
          </span>
          <kbd className="shrink-0 rounded bg-slate-100 px-1.5 py-0.5 text-xs">F6</kbd>
        </button>

        <button
          type="button"
          onClick={() => onAction(showQuickSalesTrayModal)}
          className="flex w-full items-center justify-between gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2 text-left text-sm font-semibold text-slate-800 hover:bg-slate-50"
        >
          <span className="flex min-w-0 items-center gap-2">
            <Zap className="h-4 w-4 shrink-0 text-amber-500" />
            <span className="truncate">Artículos Rápidos (F10)</span>
          </span>
          {pendingQuickSales.length > 0 ? (
            <span className="shrink-0 rounded-full bg-amber-100 px-2 py-0.5 text-xs font-bold text-amber-800">
              {pendingQuickSales.length}
            </span>
          ) : (
            <kbd className="shrink-0 rounded bg-slate-100 px-1.5 py-0.5 text-xs">F7</kbd>
          )}
        </button>

        <button
          type="button"
          onClick={() => onAction(() => showQuickMovementModal(false))}
          className="flex w-full items-center justify-between gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2 text-left text-sm font-semibold text-slate-800 hover:bg-slate-50"
        >
          <span className="flex min-w-0 items-center gap-2">
            <ArrowLeftRight className="h-4 w-4 shrink-0 text-emerald-600" />
            <span className="truncate">Realizar Movimiento</span>
          </span>
          <kbd className="shrink-0 rounded bg-slate-100 px-1.5 py-0.5 text-xs font-bold">Alt+M</kbd>
        </button>

        <button
          type="button"
          onClick={() => onAction(() => navigate('/treasury'))}
          className="flex w-full items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-left text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          <Vault className="h-4 w-4 shrink-0 text-slate-500" />
          <span className="truncate">Control de Cajas (Local / Externa)</span>
        </button>

        {isDayOpen || isShiftOpen ? (
          <>
            {isShiftOpen && (
              <button
                type="button"
                onClick={() => onAction(showHandoverModal)}
                className="flex w-full items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-left text-sm font-semibold text-emerald-800 hover:bg-emerald-100"
              >
                <RefreshCw className="h-4 w-4 shrink-0 text-emerald-600" />
                <span className="truncate">Relevo Rápido</span>
              </button>
            )}
            <button
              type="button"
              onClick={() => onAction(isDayOpen ? showEndDayModal : showCloseShiftModal)}
              className="flex w-full items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-left text-sm font-semibold text-rose-800 hover:bg-rose-100"
            >
              <Square className="h-4 w-4 shrink-0 text-rose-600" />
              <span className="truncate">
                {isDayOpen ? 'Terminar Día' : 'Cerrar Turno / Arqueo'}
              </span>
            </button>
          </>
        ) : (
          <button
            type="button"
            onClick={() => onAction(showStartDayModal)}
            className="flex w-full items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-left text-sm font-semibold text-emerald-800 hover:bg-emerald-100"
          >
            <Play className="h-4 w-4 shrink-0 text-emerald-600" />
            <span className="truncate">Iniciar Día</span>
          </button>
        )}
      </div>
    </>
  );

  return (
    <div className="flex min-h-[100dvh] w-full bg-slate-100 text-slate-900 lg:h-[100dvh] lg:overflow-hidden">
      {/* Sidebar Izquierdo Desktop (>= lg) */}
      <aside
        className={`hidden shrink-0 flex-col border-r border-slate-200 bg-slate-900 text-slate-100 transition-[width] duration-200 ease-in-out lg:flex ${
          leftCollapsed ? 'w-16' : 'w-56'
        }`}
      >
        <div
          className={`flex shrink-0 items-center border-b border-slate-800 py-3.5 ${
            leftCollapsed ? 'justify-center px-2' : 'justify-between px-4'
          }`}
        >
          {!leftCollapsed && (
            <div className="min-w-0">
              <span className="text-lg font-bold tracking-tight text-white">PAUSA</span>
              <span className="block truncate text-xs text-slate-400">Gestión de Kiosco</span>
            </div>
          )}
          <button
            type="button"
            onClick={() => setLeftCollapsed((prev) => !prev)}
            title={leftCollapsed ? 'Desplegar menú lateral' : 'Plegar menú lateral'}
            aria-label={leftCollapsed ? 'Desplegar menú lateral izquierdo' : 'Plegar menú lateral izquierdo'}
            aria-expanded={!leftCollapsed}
            className="rounded-lg p-1.5 text-slate-400 transition-colors hover:bg-slate-800 hover:text-white"
          >
            {leftCollapsed ? (
              <PanelLeftOpen className="h-4 w-4" />
            ) : (
              <PanelLeftClose className="h-4 w-4" />
            )}
          </button>
        </div>

        <nav className="flex-1 space-y-1 overflow-y-auto p-2.5" aria-label="Módulos principales">
          {visibleNavModules.map(({ to, label, shortcut, featureKey, icon: Icon }) => {
            const locked = isNavFeatureLocked(featureKey);
            return (
              <NavLink
                key={to}
                to={to}
                title={
                  locked
                    ? `${label} — Módulo deshabilitado (${shortcut})`
                    : leftCollapsed
                      ? `${label} (${shortcut})`
                      : undefined
                }
                className={({ isActive }) =>
                  `relative flex items-center rounded-lg py-2 text-sm font-medium transition-colors ${
                    leftCollapsed ? 'justify-center px-0' : 'justify-between px-3'
                  } ${
                    isActive
                      ? locked
                        ? 'bg-slate-700 text-slate-200'
                        : 'bg-emerald-600 text-white'
                      : locked
                        ? 'text-slate-400 opacity-65 hover:bg-slate-800/70 hover:text-slate-200'
                        : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                  }`
                }
              >
                <span className="flex min-w-0 items-center gap-2.5">
                  <Icon className="h-4 w-4 shrink-0" />
                  {!leftCollapsed && <span className="truncate">{label}</span>}
                </span>
                {leftCollapsed && locked && (
                  <Lock className="absolute right-1.5 top-1.5 h-2.5 w-2.5 text-amber-400" />
                )}
                {!leftCollapsed &&
                  (locked ? (
                    <Lock className="h-3.5 w-3.5 shrink-0 text-amber-400" aria-label="Módulo deshabilitado" />
                  ) : (
                    <kbd className="shrink-0 rounded bg-slate-800/80 px-1.5 py-0.5 text-xs font-semibold text-slate-300">
                      {shortcut}
                    </kbd>
                  ))}
              </NavLink>
            );
          })}
        </nav>

        <div className={`shrink-0 space-y-2 border-t border-slate-800 text-sm ${leftCollapsed ? 'p-3' : 'p-3.5'}`}>
          <div className={`flex items-center ${leftCollapsed ? 'justify-center' : 'justify-between gap-2'}`}>
            {!leftCollapsed && (
              <div className="min-w-0">
                <p className="truncate text-sm font-semibold text-white">{user?.nombre ?? 'Usuario'}</p>
                <p className="truncate text-xs text-slate-400">
                  @{user?.username} · {user?.rol}
                </p>
              </div>
            )}
            <button
              type="button"
              onClick={logout}
              title="Cerrar sesión"
              aria-label="Cerrar sesión"
              className="shrink-0 rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 hover:text-rose-400"
            >
              <LogOut className="h-4 w-4" />
            </button>
          </div>
        </div>
      </aside>

      {/* Drawer de Navegación Móvil / Tablet (< lg) */}
      {mobileNavOpen && (
        <>
          <div
            className="fixed inset-0 z-40 bg-slate-900/50 lg:hidden"
            onClick={() => setMobileNavOpen(false)}
            aria-hidden="true"
          />
          <aside
            className="fixed inset-y-0 left-0 z-50 flex w-64 max-w-[85vw] flex-col bg-slate-900 text-slate-100 shadow-2xl lg:hidden"
            aria-label="Menú de navegación"
          >
            <div className="flex shrink-0 items-center justify-between border-b border-slate-800 px-4 py-3.5">
              <div className="min-w-0">
                <span className="text-lg font-bold tracking-tight text-white">PAUSA</span>
                <span className="block truncate text-xs text-slate-400">Gestión de Kiosco</span>
              </div>
              <button
                type="button"
                onClick={() => setMobileNavOpen(false)}
                aria-label="Cerrar menú"
                className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 hover:text-white"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <nav className="flex-1 space-y-1 overflow-y-auto p-3" aria-label="Módulos principales">
              {visibleNavModules.map(({ to, label, shortcut, featureKey, icon: Icon }) => {
                const locked = isNavFeatureLocked(featureKey);
                return (
                  <NavLink
                    key={to}
                    to={to}
                    onClick={() => setMobileNavOpen(false)}
                    title={locked ? `${label} — Módulo deshabilitado` : undefined}
                    className={({ isActive }) =>
                      `flex items-center justify-between rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                        isActive
                          ? locked
                            ? 'bg-slate-700 text-slate-200'
                            : 'bg-emerald-600 text-white'
                          : locked
                            ? 'text-slate-400 opacity-65 hover:bg-slate-800/70 hover:text-slate-200'
                            : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                      }`
                    }
                  >
                    <span className="flex min-w-0 items-center gap-2.5">
                      <Icon className="h-4 w-4 shrink-0" />
                      <span className="truncate">{label}</span>
                    </span>
                    {locked ? (
                      <Lock className="h-3.5 w-3.5 shrink-0 text-amber-400" aria-label="Módulo deshabilitado" />
                    ) : (
                      <kbd className="shrink-0 rounded bg-slate-800/80 px-1.5 py-0.5 text-xs font-semibold text-slate-300">
                        {shortcut}
                      </kbd>
                    )}
                  </NavLink>
                );
              })}
            </nav>

            <div className="shrink-0 border-t border-slate-800 p-4 text-sm">
              <div className="flex items-center justify-between gap-2">
                <div className="min-w-0">
                  <p className="truncate text-sm font-semibold text-white">{user?.nombre ?? 'Usuario'}</p>
                  <p className="truncate text-xs text-slate-400">
                    @{user?.username} · {user?.rol}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    setMobileNavOpen(false);
                    logout();
                  }}
                  title="Cerrar sesión"
                  aria-label="Cerrar sesión"
                  className="shrink-0 rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 hover:text-rose-400"
                >
                  <LogOut className="h-4 w-4" />
                </button>
              </div>
            </div>
          </aside>
        </>
      )}

      {/* Columna Central */}
      <div className="flex min-w-0 flex-1 flex-col lg:min-h-0">
        {/* Banner Global de Suscripción (fijo/no cerrable en SUSPENDIDA, minimizable en GRACIA/TRIAL<=5d) */}
        <div className="sticky top-0 z-20 shrink-0">
          <SubscriptionBanner />
          {/* Header Superior Compacto y Flexible */}
          <header className="border-b border-slate-200 bg-white/95 px-3 py-2 backdrop-blur sm:px-4">
          <div className="flex min-w-0 flex-wrap items-center justify-between gap-x-3 gap-y-2">
            {/* Izquierda: Hamburguesa + Badges de Jornada, Turno y Operador */}
            <div className="flex min-w-0 flex-wrap items-center gap-1.5 sm:gap-2">
              <button
                type="button"
                onClick={() => setMobileNavOpen(true)}
                aria-label="Abrir menú de navegación"
                className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-slate-200 bg-white text-slate-700 hover:bg-slate-100 lg:hidden"
              >
                <Menu className="h-4 w-4" />
              </button>

              <span className="text-sm font-extrabold tracking-tight text-slate-900 lg:hidden">
                PAUSA
              </span>

              {/* Badge Jornada */}
              {isDayOpen && currentDay?.jornada ? (
                <span className="inline-flex items-center gap-1 rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
                  <span className="hidden sm:inline">Jornada</span>#{currentDay.jornada.id}
                </span>
              ) : (
                <span className="inline-flex items-center rounded-full border border-slate-200 bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-600">
                  <span className="sm:hidden">Sin día</span>
                  <span className="hidden sm:inline">Sin jornada</span>
                </span>
              )}

              {/* Badge Turno */}
              {isShiftOpen && currentShift ? (
                <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-900">
                  <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-emerald-600" />
                  <span className="max-w-[8rem] truncate sm:max-w-none">{currentShift.tipo_turno}</span>
                  <span className="hidden font-medium text-emerald-800 md:inline">
                    · {currentShift.horas_transcurridas} hs
                  </span>
                </span>
              ) : (
                <span className="inline-flex items-center gap-1.5 rounded-full border border-amber-200 bg-amber-100 px-2.5 py-0.5 text-xs font-bold text-amber-800">
                  <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-amber-500" />
                  Sin turno
                </span>
              )}

              {/* Badge Empleado Operador */}
              <span
                title={`Operador: ${operatorLabel}`}
                className="inline-flex min-w-0 items-center gap-1 rounded-full border border-slate-200 bg-slate-50 px-2.5 py-0.5 text-xs font-medium text-slate-700"
              >
                <User className="h-3 w-3 shrink-0 text-slate-400" />
                <span className="max-w-[10rem] truncate sm:max-w-[12rem]">{operatorLabel}</span>
              </span>

              {/* Pill compacto persistente si el banner de GRACIA/TRIAL fue minimizado */}
              <SubscriptionHeaderPill />
            </div>

            {/* Derecha: Acciones de Jornada/Turno + Densidad S/M/L + Botón Operativa (< xl) */}
            <div className="flex flex-wrap items-center gap-1.5 sm:gap-2">
              {isDayOpen || isShiftOpen ? (
                <>
                  {isShiftOpen && (
                    <button
                      type="button"
                      onClick={showHandoverModal}
                      className="inline-flex items-center gap-1 rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-sm font-semibold text-emerald-800 transition-colors hover:bg-emerald-100"
                    >
                      <RefreshCw className="h-3.5 w-3.5 shrink-0 text-emerald-600" />
                      <span>
                        Relevo<span className="hidden md:inline"> Rápido</span>
                      </span>
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={isDayOpen ? showEndDayModal : showCloseShiftModal}
                    className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1 text-sm font-semibold text-rose-800 transition-colors hover:bg-rose-100"
                  >
                    <Square className="h-3.5 w-3.5 shrink-0 text-rose-600" />
                    {isDayOpen ? (
                      <span>
                        Terminar<span className="hidden sm:inline"> Día</span>
                      </span>
                    ) : (
                      <span>
                        Cerrar<span className="hidden sm:inline"> Turno</span>
                      </span>
                    )}
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  onClick={showStartDayModal}
                  className="inline-flex items-center gap-1 rounded-lg border border-emerald-600 bg-emerald-600 px-2.5 py-1 text-sm font-semibold text-white transition-colors hover:bg-emerald-700"
                >
                  <Play className="h-3.5 w-3.5 shrink-0" />
                  <span>Iniciar Día</span>
                </button>
              )}

              {/* Selector de Densidad (S / M / L + ajuste fino) */}
              <UiScaleControl />

              {/* Trigger Drawer Actividad (< xl) */}
              <button
                type="button"
                onClick={() => setMobileRightDrawerOpen(true)}
                aria-label="Abrir panel de actividad"
                className="relative inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-sm font-semibold text-slate-700 hover:bg-slate-50 xl:hidden"
              >
                <PanelRightOpen className="h-3.5 w-3.5 shrink-0 text-slate-600" />
                <span className="hidden sm:inline">Actividad</span>
                {pendingQuickSales.length > 0 && (
                  <span className="flex h-5 min-w-5 items-center justify-center rounded-full bg-amber-500 px-1 text-xs font-bold text-white">
                    {pendingQuickSales.length}
                  </span>
                )}
              </button>
            </div>
          </div>
          </header>
        </div>

        {/* Área Central */}
        <main className="flex min-w-0 flex-1 flex-col overflow-x-hidden p-3 sm:p-4 lg:min-h-0 lg:overflow-y-auto lg:p-5">
          <Outlet />
        </main>
      </div>

      {/* Panel Lateral Derecho Desktop (>= xl) */}
      <aside
        className={`hidden shrink-0 flex-col overflow-y-auto border-l border-slate-200 bg-white transition-[width] duration-200 ease-in-out xl:flex ${
          rightCollapsed ? 'w-14 items-center px-2 py-3' : 'w-64 p-3.5'
        }`}
        aria-label="Actividad"
      >
        {rightCollapsed ? (
          <>
            <button
              type="button"
              onClick={() => setRightCollapsed(false)}
              title="Desplegar actividad"
              aria-label="Desplegar panel lateral derecho"
              aria-expanded={false}
              className="rounded-lg p-1.5 text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900"
            >
              <PanelRightOpen className="h-4 w-4" />
            </button>

            <span
              title={isShiftOpen ? 'Turno ABIERTO' : 'SIN TURNO'}
              className={`mt-3 h-2.5 w-2.5 rounded-full ${
                isShiftOpen ? 'bg-emerald-500' : 'bg-amber-500'
              }`}
            />

            <div className="mt-5 flex w-full flex-col items-center space-y-2 border-t border-slate-200 pt-4">
              <button
                type="button"
                onClick={showSalesHistoryModal}
                title="Historial de Ventas (F6)"
                aria-label="Historial de Ventas"
                className="flex h-9 w-9 items-center justify-center rounded-lg border border-slate-200 bg-white text-emerald-600 hover:bg-slate-50"
              >
                <ReceiptText className="h-4 w-4" />
              </button>

              <button
                type="button"
                onClick={showQuickSalesTrayModal}
                title="Artículos Rápidos (F10 / F7)"
                aria-label="Artículos Rápidos"
                className="relative flex h-9 w-9 items-center justify-center rounded-lg border border-slate-200 bg-white text-amber-500 hover:bg-slate-50"
              >
                <Zap className="h-4 w-4" />
                {pendingQuickSales.length > 0 && (
                  <span className="absolute -right-1.5 -top-1.5 flex h-5 min-w-5 items-center justify-center rounded-full bg-amber-500 px-1 text-xs font-bold text-white">
                    {pendingQuickSales.length}
                  </span>
                )}
              </button>

              <button
                type="button"
                onClick={() => showQuickMovementModal(false)}
                title="Realizar Movimiento (Alt+M)"
                aria-label="Realizar Movimiento"
                className="flex h-9 w-9 items-center justify-center rounded-lg border border-slate-200 bg-white text-emerald-600 hover:bg-slate-50"
              >
                <ArrowLeftRight className="h-4 w-4" />
              </button>

              <button
                type="button"
                onClick={() => navigate('/treasury')}
                title="Control de Cajas (Local / Externa)"
                aria-label="Control de Cajas"
                className="flex h-9 w-9 items-center justify-center rounded-lg border border-slate-200 text-slate-500 hover:bg-slate-50"
              >
                <Vault className="h-4 w-4" />
              </button>

              {isDayOpen || isShiftOpen ? (
                <>
                  {isShiftOpen && (
                    <button
                      type="button"
                      onClick={showHandoverModal}
                      title="Relevo Rápido"
                      aria-label="Relevo Rápido"
                      className="flex h-9 w-9 items-center justify-center rounded-lg border border-emerald-200 bg-emerald-50 text-emerald-600 hover:bg-emerald-100"
                    >
                      <RefreshCw className="h-4 w-4" />
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={isDayOpen ? showEndDayModal : showCloseShiftModal}
                    title={isDayOpen ? 'Terminar Día' : 'Cerrar Turno / Arqueo'}
                    aria-label={isDayOpen ? 'Terminar Día' : 'Cerrar Turno'}
                    className="flex h-9 w-9 items-center justify-center rounded-lg border border-rose-200 bg-rose-50 text-rose-600 hover:bg-rose-100"
                  >
                    <Square className="h-4 w-4" />
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  onClick={showStartDayModal}
                  title="Iniciar Día"
                  aria-label="Iniciar Día"
                  className="flex h-9 w-9 items-center justify-center rounded-lg border border-emerald-200 bg-emerald-50 text-emerald-600 hover:bg-emerald-100"
                >
                  <Play className="h-4 w-4" />
                </button>
              )}
            </div>
          </>
        ) : (
          <>
            <div className="shrink-0 border-b border-slate-200 pb-3">
              <div className="flex items-center justify-between gap-2">
                <h2 className="truncate text-sm font-bold uppercase tracking-wider text-slate-700">
                  Actividad
                </h2>
                <div className="flex shrink-0 items-center gap-1.5">
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs font-bold ${
                      isShiftOpen
                        ? 'bg-emerald-100 text-emerald-800'
                        : 'bg-amber-100 text-amber-800'
                    }`}
                  >
                    {isShiftOpen ? 'ABIERTO' : 'SIN TURNO'}
                  </span>
                  <button
                    type="button"
                    onClick={() => setRightCollapsed(true)}
                    title="Plegar actividad"
                    aria-label="Plegar panel lateral derecho"
                    aria-expanded={true}
                    className="rounded-lg p-1 text-slate-400 transition-colors hover:bg-slate-100 hover:text-slate-700"
                  >
                    <PanelRightClose className="h-4 w-4" />
                  </button>
                </div>
              </div>
            </div>

            <div className="mt-2">{renderOperativaContent((action) => action())}</div>
          </>
        )}
      </aside>

      {/* Drawer Lateral Derecho Móvil / Tablet (< xl) */}
      {mobileRightDrawerOpen && (
        <>
          <div
            className="fixed inset-0 z-30 bg-slate-900/50 xl:hidden"
            onClick={() => setMobileRightDrawerOpen(false)}
            aria-hidden="true"
          />
          <aside
            className="fixed inset-y-0 right-0 z-40 flex w-full max-w-md flex-col bg-white shadow-2xl xl:hidden"
            aria-label="Actividad"
          >
            <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3">
              <div className="flex min-w-0 items-center gap-2">
                <h2 className="truncate text-sm font-bold uppercase tracking-wider text-slate-700">
                  Actividad
                </h2>
                <span
                  className={`shrink-0 rounded-full px-2 py-0.5 text-xs font-bold ${
                    isShiftOpen
                      ? 'bg-emerald-100 text-emerald-800'
                      : 'bg-amber-100 text-amber-800'
                  }`}
                >
                  {isShiftOpen ? 'ABIERTO' : 'SIN TURNO'}
                </span>
              </div>
              <button
                type="button"
                onClick={() => setMobileRightDrawerOpen(false)}
                aria-label="Cerrar panel de actividad"
                className="shrink-0 rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-800"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="min-h-0 flex-1 overflow-y-auto p-4">
              {renderOperativaContent(runRightDrawerAction)}
            </div>
          </aside>
        </>
      )}

      {/* Modales Globales */}
      <StartDayModal isOpen={startDayModalVisible} onClose={hideStartDayModal} />
      <HandoverModal isOpen={handoverModalVisible} onClose={hideHandoverModal} />
      <EndDayModal isOpen={endDayModalVisible} onClose={hideEndDayModal} />
      <OpenShiftModal isOpen={openShiftModalVisible} onClose={hideOpenShiftModal} />
      <CloseShiftModal isOpen={closeShiftModalVisible} onClose={hideCloseShiftModal} />
      <QuickMovementModal
        isOpen={quickMovementModalVisible}
        defaultEsIngreso={quickMovementDefaultIngreso}
        onClose={hideQuickMovementModal}
      />
      <SalesHistoryModal isOpen={salesHistoryModalVisible} onClose={hideSalesHistoryModal} />
      <QuickSaleReconciliationModal
        isOpen={quickSalesTrayModalVisible}
        onClose={hideQuickSalesTrayModal}
      />
      <SubscriptionStatusModal />
    </div>
  );
}
