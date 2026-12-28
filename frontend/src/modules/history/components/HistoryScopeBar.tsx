import { Calendar, Clock, FilterX, History, Sun } from 'lucide-react';
import type { HistoryScope } from '../types/history.types';

interface HistoryScopeBarProps {
  scope: HistoryScope;
  onScopeChange: (scope: HistoryScope) => void;
  desde: string;
  hasta: string;
  onDesdeChange: (value: string) => void;
  onHastaChange: (value: string) => void;
  onClearFilters: () => void;
  activeTurnoLabel: string | null;
  activeJornadaLabel: string | null;
}

export function HistoryScopeBar({
  scope,
  onScopeChange,
  desde,
  hasta,
  onDesdeChange,
  onHastaChange,
  onClearFilters,
  activeTurnoLabel,
  activeJornadaLabel,
}: HistoryScopeBarProps) {
  const options: Array<{
    value: HistoryScope;
    label: string;
    icon: React.ComponentType<{ className?: string }>;
  }> = [
    { value: 'turno', label: 'Turno actual', icon: Clock },
    { value: 'jornada', label: 'Jornada actual', icon: Sun },
    { value: 'historico', label: 'Histórico', icon: History },
  ];

  return (
    <section className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white p-3.5 shadow-sm sm:p-4">
      <div className="flex min-w-0 flex-wrap items-center gap-2.5 sm:gap-3">
        <span className="text-xs font-bold uppercase tracking-wider text-slate-500">
          Alcance:
        </span>
        <div className="flex flex-wrap items-center gap-1 rounded-lg border border-slate-200 bg-slate-100 p-1">
          {options.map(({ value, label, icon: Icon }) => {
            const active = scope === value;
            return (
              <button
                key={value}
                type="button"
                onClick={() => onScopeChange(value)}
                className={`inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
                  active
                    ? 'bg-emerald-600 text-white shadow-sm'
                    : 'text-slate-600 hover:bg-white/70 hover:text-slate-900'
                }`}
              >
                <Icon className="h-3.5 w-3.5 shrink-0" />
                {label}
              </button>
            );
          })}
        </div>

        {scope === 'turno' && (
          <span
            className={`rounded-full px-2.5 py-1 text-xs font-medium ${
              activeTurnoLabel
                ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                : 'bg-amber-50 text-amber-800 border border-amber-200'
            }`}
          >
            {activeTurnoLabel ?? 'Sin turno abierto'}
          </span>
        )}

        {scope === 'jornada' && (
          <span
            className={`rounded-full px-2.5 py-1 text-xs font-medium ${
              activeJornadaLabel
                ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                : 'bg-amber-50 text-amber-800 border border-amber-200'
            }`}
          >
            {activeJornadaLabel ?? 'Sin jornada abierta'}
          </span>
        )}
      </div>

      <div className="flex flex-wrap items-center gap-2">
        {scope === 'historico' && (
          <>
            <label className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600">
              <Calendar className="h-3.5 w-3.5 text-slate-400" />
              Desde
              <input
                type="date"
                value={desde}
                onChange={(e) => onDesdeChange(e.target.value)}
                className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800 focus:border-emerald-500 focus:outline-none"
              />
            </label>
            <label className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600">
              Hasta
              <input
                type="date"
                value={hasta}
                onChange={(e) => onHastaChange(e.target.value)}
                className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800 focus:border-emerald-500 focus:outline-none"
              />
            </label>
          </>
        )}

        <button
          type="button"
          onClick={onClearFilters}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 transition-colors hover:bg-slate-50"
        >
          <FilterX className="h-3.5 w-3.5" />
          Limpiar filtros
        </button>
      </div>
    </section>
  );
}
