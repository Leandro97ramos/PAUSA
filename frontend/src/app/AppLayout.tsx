import { useMemo } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  ArrowLeftRight,
  BarChart3,
  Clock,
  Landmark,
  LogOut,
  Package,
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
import { OpenShiftModal } from '../modules/shifts/components/OpenShiftModal';
import { QuickShiftSwitchModal } from '../modules/shifts/components/QuickShiftSwitchModal';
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

export function AppLayout() {
  const navigate = useNavigate();
  const { user, logout } = useAuth();
  const {
    currentShift,
    cashDashboard,
    isShiftOpen,
    openShiftModalVisible,
    closeShiftModalVisible,
    quickSwitchModalVisible,
    quickMovementModalVisible,
    quickMovementDefaultIngreso,
    salesHistoryModalVisible,
    quickSalesTrayModalVisible,
    showOpenShiftModal,
    hideOpenShiftModal,
    showCloseShiftModal,
    hideCloseShiftModal,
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
      <aside className="flex w-60 shrink-0 flex-col border-r border-slate-200 bg-slate-900 text-slate-100">
        <div className="border-b border-slate-800 px-5 py-4">
          <span className="text-lg font-bold tracking-tight text-white">PAUSA</span>
          <span className="block text-xs text-slate-400">Gestión de Kiosco</span>
        </div>

        <nav className="flex-1 space-y-1 p-3" aria-label="Módulos principales">
          {visibleNavModules.map(({ to, label, shortcut, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              className={({ isActive }) =>
                `flex items-center justify-between rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                  isActive
                    ? 'bg-emerald-600 text-white'
                    : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                }`
              }
            >
              <span className="flex items-center gap-2.5">
                <Icon className="h-4 w-4" />
                {label}
              </span>
              <kbd className="rounded bg-slate-800/80 px-1.5 py-0.5 text-[10px] font-semibold text-slate-300">
                {shortcut}
              </kbd>
            </NavLink>
          ))}
        </nav>

        <div className="space-y-2 border-t border-slate-800 p-4 text-xs">
          <div className="flex items-center justify-between">
            <div className="truncate">
              <p className="truncate font-semibold text-white">{user?.nombre ?? 'Usuario'}</p>
              <p className="text-[11px] text-slate-400">
                @{user?.username} · {user?.rol}
              </p>
            </div>
            <button
              type="button"
              onClick={logout}
              title="Cerrar sesión"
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
        className="hidden w-72 shrink-0 flex-col border-l border-slate-200 bg-white p-4 xl:flex"
        aria-label="Operativa del día"
      >
        <div className="border-b border-slate-200 pb-3">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-700">
              Operativa del Día
            </h2>
            <span
              className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${
                isShiftOpen
                  ? 'bg-emerald-100 text-emerald-800'
                  : 'bg-amber-100 text-amber-800'
              }`}
            >
              {isShiftOpen ? 'ABIERTO' : 'SIN TURNO'}
            </span>
          </div>
          <p className="mt-1 text-xs text-slate-500">
            {isShiftOpen && currentShift
              ? `${currentShift.tipo_turno} · ${currentShift.horas_transcurridas} hs (${currentShift.usuario})`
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

          {isShiftOpen ? (
            <button
              type="button"
              onClick={showCloseShiftModal}
              className="flex w-full items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-left text-xs font-semibold text-rose-800 hover:bg-rose-100"
            >
              <Square className="h-4 w-4 text-rose-600" />
              Cerrar Turno / Arqueo
            </button>
          ) : (
            <button
              type="button"
              onClick={showOpenShiftModal}
              className="flex w-full items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-left text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
            >
              <Play className="h-4 w-4 text-emerald-600" />
              Abrir Turno
            </button>
          )}

          <button
            type="button"
            onClick={showQuickSwitchModal}
            className="flex w-full items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-left text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw className="h-4 w-4 text-slate-500" />
            Cambio Rápido de Turno
          </button>
        </div>
      </aside>

      {/* Modales Globales */}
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
