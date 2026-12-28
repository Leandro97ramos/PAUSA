import { useState } from 'react';
import { ArrowLeftRight, CalendarClock, History, ReceiptText } from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { BusinessDaysHistoryTab } from '../components/BusinessDaysHistoryTab';
import { HistoryScopeBar } from '../components/HistoryScopeBar';
import { MovementsHistoryTab } from '../components/MovementsHistoryTab';
import { SalesHistoryTab } from '../components/SalesHistoryTab';
import type { HistoryScope, HistoryScopeState, HistoryTab } from '../types/history.types';

export function HistoryPage() {
  const { currentShift, currentDay, isShiftOpen, isDayOpen } = useShift();

  const [scope, setScope] = useState<HistoryScope>(() => {
    if (isShiftOpen) return 'turno';
    if (isDayOpen) return 'jornada';
    return 'historico';
  });
  const [activeTab, setActiveTab] = useState<HistoryTab>('ventas');
  const [desde, setDesde] = useState('');
  const [hasta, setHasta] = useState('');
  const [resetVersion, setResetVersion] = useState(0);

  const scopeState: HistoryScopeState = {
    scope,
    desde,
    hasta,
    activeTurnoId: isShiftOpen && currentShift?.turno_id != null ? currentShift.turno_id : null,
    activeJornadaId: isDayOpen && currentDay?.jornada?.id != null ? currentDay.jornada.id : null,
  };

  const activeTurnoLabel =
    isShiftOpen && currentShift?.turno_id != null
      ? `Turno #${currentShift.turno_id} · ${currentShift.tipo_turno ?? 'Activo'}`
      : null;

  const activeJornadaLabel =
    isDayOpen && currentDay?.jornada?.id != null
      ? `Jornada #${currentDay.jornada.id}`
      : null;

  const handleClearFilters = () => {
    setDesde('');
    setHasta('');
    setResetVersion((prev) => prev + 1);
  };

  const tabs: Array<{
    id: HistoryTab;
    label: string;
    icon: React.ComponentType<{ className?: string }>;
  }> = [
    { id: 'ventas', label: 'Ventas', icon: ReceiptText },
    { id: 'movimientos', label: 'Movimientos', icon: ArrowLeftRight },
    { id: 'jornadas', label: 'Jornadas y Turnos', icon: CalendarClock },
  ];

  return (
    <div className="min-w-0 space-y-5">
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <History className="h-6 w-6 shrink-0 text-emerald-600" />
            <h1 className="text-xl font-bold text-slate-900 sm:text-2xl">Historial</h1>
            <span className="shrink-0 rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+H
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Consulta unificada de ventas, movimientos de caja, retiros a caja fuerte, jornadas y turnos.
          </p>
        </div>
      </header>

      <HistoryScopeBar
        scope={scope}
        onScopeChange={setScope}
        desde={desde}
        hasta={hasta}
        onDesdeChange={setDesde}
        onHastaChange={setHasta}
        onClearFilters={handleClearFilters}
        activeTurnoLabel={activeTurnoLabel}
        activeJornadaLabel={activeJornadaLabel}
      />

      {/* Pestañas */}
      <div className="flex flex-nowrap gap-1 overflow-x-auto border-b border-slate-200">
        {tabs.map(({ id, label, icon: Icon }) => {
          const active = activeTab === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => setActiveTab(id)}
              className={`inline-flex shrink-0 items-center gap-2 whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-semibold transition-colors ${
                active
                  ? 'border-emerald-600 text-emerald-700'
                  : 'border-transparent text-slate-500 hover:text-slate-800'
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" />
              {label}
            </button>
          );
        })}
      </div>

      {activeTab === 'ventas' && (
        <SalesHistoryTab scopeState={scopeState} resetVersion={resetVersion} />
      )}

      {activeTab === 'movimientos' && (
        <MovementsHistoryTab scopeState={scopeState} resetVersion={resetVersion} />
      )}

      {activeTab === 'jornadas' && (
        <BusinessDaysHistoryTab scopeState={scopeState} resetVersion={resetVersion} />
      )}
    </div>
  );
}
