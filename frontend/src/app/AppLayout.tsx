import { useEffect, useMemo, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  ArrowLeftRight,
  BarChart3,
  Clock,
  History,
  Landmark,
  LogOut,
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
  Users,
  Vault,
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
import { QuickShiftSwitchModal } from '../modules/shifts/components/QuickShiftSwitchModal';
import { StartDayModal } from '../modules/shifts/components/StartDayModal';
import { QuickMovementModal } from '../shared/components/QuickMovementModal';
import { useKeyboardShortcuts } from '../shared/hooks/useKeyboardShortcuts';
import { formatCurrencyARS } from '../shared/utils/formatters';

interface NavModuleItem {
  to: string;
  label: string;
  shortcut: string;
  altKey: string;
  adminOnly?: boolean;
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
  const { user, logout } = useAuth();
  const [leftCollapsed, setLeftCollapsed] = useState<boolean>(() =>
    readStoredBoolean(LEFT_SIDEBAR_STORAGE_KEY)
  );
  const [rightCollapsed, setRightCollapsed] = useState<boolean>(() =>
    readStoredBoolean(RIGHT_SIDEBAR_STORAGE_KEY)
  );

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
  const {
    currentShift,
    cashDashboard,
    isShiftOpen,
    isDayOpen,
    openShiftModalVisible,
    closeShiftModalVisible,
    startDayModalVisible,
    handoverModalVisible,
    endDayModalVisible,
    quickSwitchModalVisible,
    quickMovementModalVisible,
    quickMovementDefaultIngreso,
    salesHistoryModalVisible,
    quickSalesTrayModalVisible,
    showOpenShiftModal,
    hideOpenShiftModal,
    showCloseShiftModal,
    hideCloseShiftModal,
    showStartDayModal,
    hideStartDayModal,
    showHandoverModal,
    hideHandoverModal,
    showEndDayModal,
    hideEndDayModal,
    showQuickSwitchModal,
    hideQuickSwitchModal,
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

  return (
    <div className="flex min-h-screen bg-slate-100 text-slate-900">
      {/* Panel Lateral Izquierdo: Navegación fija de módulos */}
      <aside
        className={`flex shrink-0 flex-col border-r border-slate-200 bg-slate-900 text-slate-100 transition-[width] duration-200 ease-in-out ${
          leftCollapsed ? 'w-16' : 'w-60'
        }`}
      >
        <div
          className={`flex items-center border-b border-slate-800 py-4 ${
            leftCollapsed ? 'justify-center px-2' : 'justify-between px-5'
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

        <nav className="flex-1 space-y-1 p-3" aria-label="Módulos principales">
          {visibleNavModules.map(({ to, label, shortcut, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              title={leftCollapsed ? `${label} (${shortcut})` : undefined}
              className={({ isActive }) =>
                `flex items-center rounded-lg py-2.5 text-sm font-medium transition-colors ${
                  leftCollapsed ? 'justify-center px-0' : 'justify-between px-3'
                } ${
                  isActive
                    ? 'bg-emerald-600 text-white'
                    : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                }`
              }
            >
              <span className="flex items-center gap-2.5">
                <Icon className="h-4 w-4 shrink-0" />
                {!leftCollapsed && <span className="truncate">{label}</span>}
              </span>
              {!leftCollapsed && (
                <kbd className="rounded bg-slate-800/80 px-1.5 py-0.5 text-[10px] font-semibold text-slate-300">
                  {shortcut}
                </kbd>
              )}
            </NavLink>
          ))}
        </nav>

        <div className={`space-y-2 border-t border-slate-800 text-xs ${leftCollapsed ? 'p-3' : 'p-4'}`}>
          <div className={`flex items-center ${leftCollapsed ? 'justify-center' : 'justify-between'}`}>
            {!leftCollapsed && (
              <div className="truncate">
                <p className="truncate font-semibold text-white">{user?.nombre ?? 'Usuario'}</p>
                <p className="text-[11px] text-slate-400">
                  @{user?.username} · {user?.rol}
                </p>
              </div>
            )}
            <button
              type="button"
              onClick={logout}
              title="Cerrar sesión"
              aria-label="Cerrar sesión"
              className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 hover:text-rose-400"
            >
              <LogOut className="h-4 w-4" />
            </button>
          </div>
        </div>
      </aside>

      {/* Área Central */}
      <main className="flex-1 overflow-y-auto p-6">
        <Outlet />
      </main>

      {/* Panel Lateral Derecho: Operativa Dinámica del Día (sin Estadísticas) */}
      <aside
        className={`hidden shrink-0 flex-col border-l border-slate-200 bg-white transition-[width] duration-200 ease-in-out xl:flex ${
          rightCollapsed ? 'w-14 items-center px-2 py-4' : 'w-72 p-4'
        }`}
        aria-label="Operativa del día"
      >
        {rightCollapsed ? (
          <>
            <button
              type="button"
              onClick={() => setRightCollapsed(false)}
              title="Desplegar operativa del día"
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
                  <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-amber-500 px-1 text-[9px] font-bold text-white">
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

              {isShiftOpen ? (
                <button
                  type="button"
                  onClick={showCloseShiftModal}
                  title="Cerrar Turno / Arqueo"
                  aria-label="Cerrar Turno"
                  className="flex h-9 w-9 items-center justify-center rounded-lg border border-rose-200 bg-rose-50 text-rose-600 hover:bg-rose-100"
                >
                  <Square className="h-4 w-4" />
                </button>
              ) : (
                <button
                  type="button"
                  onClick={showOpenShiftModal}
                  title="Abrir Turno"
                  aria-label="Abrir Turno"
                  className="flex h-9 w-9 items-center justify-center rounded-lg border border-emerald-200 bg-emerald-50 text-emerald-600 hover:bg-emerald-100"
                >
                  <Play className="h-4 w-4" />
                </button>
              )}

              <button
                type="button"
                onClick={showQuickSwitchModal}
                title="Cambio Rápido de Turno"
                aria-label="Cambio Rápido de Turno"
                className="flex h-9 w-9 items-center justify-center rounded-lg border border-slate-200 text-slate-500 hover:bg-slate-50"
              >
                <RefreshCw className="h-4 w-4" />
              </button>
            </div>
          </>
        ) : (
          <>
            <div className="border-b border-slate-200 pb-3">
              <div className="flex items-center justify-between gap-2">
                <h2 className="truncate text-sm font-bold uppercase tracking-wider text-slate-700">
                  Operativa del Día
                </h2>
                <div className="flex shrink-0 items-center gap-1.5">
                  <span
                    className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${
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
                    title="Plegar operativa del día"
                    aria-label="Plegar panel lateral derecho"
                    aria-expanded={true}
                    className="rounded-lg p-1 text-slate-400 transition-colors hover:bg-slate-100 hover:text-slate-700"
                  >
                    <PanelRightClose className="h-4 w-4" />
                  </button>
                </div>
              </div>
              <p className="mt-1 text-xs text-slate-500">
                {isShiftOpen && currentShift
                  ? `${currentShift.tipo_turno} · ${currentShift.horas_transcurridas} hs (${currentShift.empleado_nombre ?? currentShift.usuario})`
                  : 'Iniciá turno para habilitar caja y POS'}
              </p>
            </div>

            <div className="mt-4 space-y-3">
              <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
                <span className="text-xs text-slate-500">Ganado en el turno</span>
                <p className="text-lg font-bold text-slate-900">
                  {formatCurrencyARS(cashDashboard?.ganado_turno ?? 0)}
                </p>
              </div>
              <div className="grid grid-cols-2 gap-2">
                <div className="rounded-lg border border-emerald-200 bg-emerald-50/60 p-2.5">
                  <span className="text-[11px] text-emerald-800">Caja Efectivo</span>
                  <p className="text-sm font-bold text-emerald-950">
                    {formatCurrencyARS(cashDashboard?.efectivo_teorico ?? 0)}
                  </p>
                </div>
                <div className="rounded-lg border border-slate-200 bg-slate-50 p-2.5">
                  <span className="text-[11px] text-slate-500">Transferencias</span>
                  <p className="text-sm font-semibold text-slate-900">
                    {formatCurrencyARS(cashDashboard?.ventas_transferencia ?? 0)}
                  </p>
                </div>
              </div>
            </div>

            <div className="mt-6 space-y-2">
              <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Accesos Rápidos
              </span>

              <button
                type="button"
                onClick={showSalesHistoryModal}
                className="flex w-full items-center justify-between rounded-lg border border-slate-200 bg-white px-3 py-2 text-left text-xs font-semibold text-slate-800 hover:bg-slate-50"
              >
                <span className="flex items-center gap-2">
                  <ReceiptText className="h-4 w-4 text-emerald-600" />
                  Historial de Ventas
                </span>
                <kbd className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px]">F6</kbd>
              </button>

              <button
                type="button"
                onClick={showQuickSalesTrayModal}
                className="flex w-full items-center justify-between rounded-lg border border-slate-200 bg-white px-3 py-2 text-left text-xs font-semibold text-slate-800 hover:bg-slate-50"
              >
                <span className="flex items-center gap-2">
                  <Zap className="h-4 w-4 text-amber-500" />
                  Artículos Rápidos (F10)
                </span>
                {pendingQuickSales.length > 0 ? (
                  <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-bold text-amber-800">
                    {pendingQuickSales.length}
                  </span>
                ) : (
                  <kbd className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px]">F7</kbd>
                )}
              </button>

              <button
                type="button"
                onClick={() => showQuickMovementModal(false)}
                className="flex w-full items-center justify-between rounded-lg border border-slate-200 bg-white px-3 py-2 text-left text-xs font-semibold text-slate-800 hover:bg-slate-50"
              >
                <span className="flex items-center gap-2">
                  <ArrowLeftRight className="h-4 w-4 text-emerald-600" />
                  Realizar Movimiento
                </span>
                <kbd className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-bold">Alt+M</kbd>
              </button>

              <button
                type="button"
                onClick={() => navigate('/treasury')}
                className="flex w-full items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-left text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                <Vault className="h-4 w-4 text-slate-500" />
                Control de Cajas (Local / Externa)
              </button>

              {isDayOpen || isShiftOpen ? (
                <>
                  {isShiftOpen && (
                    <button
                      type="button"
                      onClick={showHandoverModal}
                      className="flex w-full items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-left text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
                    >
                      <RefreshCw className="h-4 w-4 text-emerald-600" />
                      Relevo Rápido
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={isDayOpen ? showEndDayModal : showCloseShiftModal}
                    className="flex w-full items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-left text-xs font-semibold text-rose-800 hover:bg-rose-100"
                  >
                    <Square className="h-4 w-4 text-rose-600" />
                    {isDayOpen ? 'Terminar Día' : 'Cerrar Turno / Arqueo'}
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  onClick={showStartDayModal}
                  className="flex w-full items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-left text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
                >
                  <Play className="h-4 w-4 text-emerald-600" />
                  Iniciar Día
                </button>
              )}
            </div>
          </>
        )}
      </aside>

      {/* Modales Globales */}
      <StartDayModal isOpen={startDayModalVisible} onClose={hideStartDayModal} />
      <HandoverModal isOpen={handoverModalVisible} onClose={hideHandoverModal} />
      <EndDayModal isOpen={endDayModalVisible} onClose={hideEndDayModal} />
      <OpenShiftModal isOpen={openShiftModalVisible} onClose={hideOpenShiftModal} />
      <CloseShiftModal isOpen={closeShiftModalVisible} onClose={hideCloseShiftModal} />
      <QuickShiftSwitchModal isOpen={quickSwitchModalVisible} onClose={hideQuickSwitchModal} />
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
    </div>
  );
}
