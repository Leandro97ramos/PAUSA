import { useEffect, useMemo, useState } from 'react';
import { ChevronDown, ChevronRight, Clock, FileSpreadsheet, X } from 'lucide-react';
import { LazyLoadFooter } from '../../../shared/components/LazyLoadFooter';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { JornadaSummaryCard } from '../../shifts/components/JornadaSummaryCard';
import type { JornadaSummaryResponse } from '../../shifts/types/shifts.types';
import {
  useHistoryBusinessDaysQuery,
  useHistoryEmployeesQuery,
} from '../hooks/useHistoryQueries';
import type { HistoryScopeState } from '../types/history.types';
import { toLocalEndOfDayIso, toLocalStartOfDayIso } from '../types/history.types';

interface BusinessDaysHistoryTabProps {
  scopeState: HistoryScopeState;
  resetVersion: number;
}

export function BusinessDaysHistoryTab({ scopeState, resetVersion }: BusinessDaysHistoryTabProps) {
  const [estado, setEstado] = useState<'TODAS' | 'ABIERTA' | 'CERRADA'>('TODAS');
  const [empleadoId, setEmpleadoId] = useState('');
  const [soloConDiferencia, setSoloConDiferencia] = useState(false);
  const [expandedDayId, setExpandedDayId] = useState<number | null>(null);
  const [summaryModalDay, setSummaryModalDay] = useState<JornadaSummaryResponse | null>(null);

  const { data: employees = [] } = useHistoryEmployeesQuery();

  useEffect(() => {
    setEstado('TODAS');
    setEmpleadoId('');
    setSoloConDiferencia(false);
  }, [resetVersion]);

  const missingOpenScope =
    (scopeState.scope === 'turno' && scopeState.activeTurnoId == null) ||
    (scopeState.scope === 'jornada' && scopeState.activeJornadaId == null);

  const { data: businessDays = [], isLoading, isError, error } = useHistoryBusinessDaysQuery(
    {
      turnoId: scopeState.scope === 'turno' ? (scopeState.activeTurnoId ?? undefined) : undefined,
      jornadaId: scopeState.scope === 'jornada' ? (scopeState.activeJornadaId ?? undefined) : undefined,
      desde: scopeState.scope === 'historico' ? toLocalStartOfDayIso(scopeState.desde) : undefined,
      hasta: scopeState.scope === 'historico' ? toLocalEndOfDayIso(scopeState.hasta) : undefined,
      estado,
      empleadoId: empleadoId ? Number(empleadoId) : undefined,
      soloConDiferencia: soloConDiferencia || undefined,
    },
    !missingOpenScope
  );

  const lazyResetKey = useMemo(
    () =>
      JSON.stringify([
        scopeState.scope,
        scopeState.desde,
        scopeState.hasta,
        scopeState.activeTurnoId,
        scopeState.activeJornadaId,
        estado,
        empleadoId,
        soloConDiferencia,
      ]),
    [scopeState, estado, empleadoId, soloConDiferencia]
  );

  const {
    visibleItems: visibleBusinessDays,
    visibleCount: visibleBusinessDaysCount,
    totalCount: totalBusinessDaysCount,
    hasMore: hasMoreBusinessDays,
    sentinelRef: businessDaysSentinelRef,
    loadMore: loadMoreBusinessDays,
  } = useLazyLoadList(businessDays, {
    batchSize: 25,
    resetKey: lazyResetKey,
  });

  if (missingOpenScope) {
    return (
      <div className="rounded-xl border border-amber-200 bg-amber-50/70 p-10 text-center">
        <Clock className="mx-auto h-9 w-9 text-amber-600" />
        <h3 className="mt-3 text-base font-bold text-amber-950">
          {scopeState.scope === 'turno'
            ? 'No hay un turno abierto en este momento'
            : 'No hay una jornada comercial abierta en este momento'}
        </h3>
        <p className="mt-1 text-sm text-amber-800">
          Cambiá el alcance a <strong>Histórico</strong> para consultar jornadas y turnos anteriores.
        </p>
      </div>
    );
  }

  return (
    <div className="min-w-0 space-y-4">
      {/* Filtros */}
      <div className="flex flex-wrap items-center gap-2.5 rounded-xl border border-slate-200 bg-white p-3.5 shadow-sm sm:p-4">
        <select
          value={estado}
          onChange={(e) => setEstado(e.target.value as 'TODAS' | 'ABIERTA' | 'CERRADA')}
          aria-label="Estado de jornada"
          className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none sm:w-auto"
        >
          <option value="TODAS">Todas</option>
          <option value="ABIERTA">Abiertas</option>
          <option value="CERRADA">Cerradas</option>
        </select>

        <select
          value={empleadoId}
          onChange={(e) => setEmpleadoId(e.target.value)}
          aria-label="Empleado operador"
          className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none sm:w-auto"
        >
          <option value="">Todos los empleados</option>
          {employees.map((emp) => (
            <option key={emp.id} value={emp.id}>
              {emp.nombre}
            </option>
          ))}
        </select>

        <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm font-semibold text-slate-700">
          <input
            type="checkbox"
            checked={soloConDiferencia}
            onChange={(e) => setSoloConDiferencia(e.target.checked)}
            className="rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
          />
          Solo con diferencia de caja
        </label>

        <span className="ml-auto text-xs font-medium text-slate-500">
          {businessDays.length} jornada(s)
        </span>
      </div>

      {/* Lista jerárquica expandible */}
      {isLoading ? (
        <div className="space-y-3" aria-label="Cargando jornadas">
          {Array.from({ length: 4 }).map((_, i) => (
            <div
              key={i}
              className="flex animate-pulse items-center justify-between gap-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm"
            >
              <div className="space-y-2">
                <div className="h-4 w-56 rounded bg-slate-200" />
                <div className="h-3 w-40 rounded bg-slate-100" />
              </div>
              <div className="flex items-center gap-4">
                <div className="h-6 w-20 rounded bg-slate-200" />
                <div className="h-6 w-20 rounded bg-slate-200" />
                <div className="h-8 w-28 rounded-lg bg-slate-100" />
              </div>
            </div>
          ))}
        </div>
      ) : isError ? (
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700">
          {error instanceof Error ? error.message : 'Error al cargar jornadas'}
        </div>
      ) : businessDays.length === 0 ? (
        <div className="rounded-xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          No se encontraron jornadas para los filtros seleccionados.
        </div>
      ) : (
        <div className="space-y-3">
          {visibleBusinessDays.map((summary) => {
            const isExpanded = expandedDayId === summary.jornada.id;
            return (
              <div
                key={summary.jornada.id}
                className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm"
              >
                <div className="flex flex-col gap-3 px-4 py-3.5 hover:bg-slate-50/70 sm:px-5 sm:py-4 lg:flex-row lg:items-center lg:justify-between">
                  <button
                    type="button"
                    onClick={() => setExpandedDayId(isExpanded ? null : summary.jornada.id)}
                    className="flex min-w-0 flex-1 items-center gap-3 text-left"
                  >
                    {isExpanded ? (
                      <ChevronDown className="h-4 w-4 shrink-0 text-slate-500" />
                    ) : (
                      <ChevronRight className="h-4 w-4 shrink-0 text-slate-500" />
                    )}
                    <div className="min-w-0">
                      <p className="text-sm font-bold text-slate-900">
                        Jornada #{summary.jornada.id} ·{' '}
                        {new Date(summary.jornada.fecha_apertura).toLocaleString('es-AR')}
                        {summary.jornada.fecha_cierre
                          ? ` → ${new Date(summary.jornada.fecha_cierre).toLocaleString('es-AR')}`
                          : ' (En curso)'}
                      </p>
                      <p className="text-xs text-slate-500">
                        {summary.turnos.length} turno(s) · Abierta por {summary.abierta_por_nombre}
                        {summary.cerrada_por_nombre ? ` · Cerrada por ${summary.cerrada_por_nombre}` : ''}
                      </p>
                    </div>
                  </button>

                  <div className="flex flex-wrap items-center gap-3 text-sm sm:gap-4">
                    <div className="text-left sm:text-right">
                      <span className="block text-xs text-slate-500">Fondo Inicial</span>
                      <span className="text-base font-semibold tabular-nums text-slate-800">
                        {formatCurrencyARS(summary.jornada.fondo_inicial)}
                      </span>
                    </div>
                    <div className="text-left sm:text-right">
                      <span className="block text-xs text-slate-500">Saldo Final</span>
                      <span className="text-base font-bold tabular-nums text-slate-900">
                        {summary.jornada.saldo_final_consolidado != null
                          ? formatCurrencyARS(summary.jornada.saldo_final_consolidado)
                          : '—'}
                      </span>
                    </div>
                    <div className="text-left sm:text-right">
                      <span className="block text-xs text-slate-500">Dif. Acumulada</span>
                      <span
                        className={`text-base font-bold tabular-nums ${
                          summary.diferencia_acumulada === 0
                            ? 'text-emerald-700'
                            : summary.diferencia_acumulada > 0
                              ? 'text-blue-700'
                              : 'text-rose-700'
                        }`}
                      >
                        {formatCurrencyARS(summary.diferencia_acumulada)}
                      </span>
                    </div>
                    <span
                      className={`whitespace-nowrap rounded-full px-2.5 py-0.5 text-xs font-bold ${
                        summary.jornada.estado === 'ABIERTA'
                          ? 'bg-emerald-100 text-emerald-800'
                          : 'bg-slate-200 text-slate-700'
                      }`}
                    >
                      {summary.jornada.estado}
                    </span>
                    <button
                      type="button"
                      onClick={() => setSummaryModalDay(summary)}
                      className="inline-flex shrink-0 items-center gap-1 whitespace-nowrap rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-1.5 font-semibold text-emerald-800 hover:bg-emerald-100"
                    >
                      <FileSpreadsheet className="h-3.5 w-3.5 shrink-0" />
                      Ver Resumen Z
                    </button>
                  </div>
                </div>

                {isExpanded && (
                  <div className="w-full overflow-x-auto border-t border-slate-200 bg-slate-50/50 p-3 sm:p-4">
                    <table className="min-w-[720px] w-full divide-y divide-slate-200 rounded-lg bg-white text-sm">
                      <thead className="bg-slate-100 text-left text-xs font-semibold uppercase text-slate-600">
                        <tr>
                          <th className="whitespace-nowrap px-3 py-2"># Turno</th>
                          <th className="whitespace-nowrap px-3 py-2">Tipo de Turno</th>
                          <th className="whitespace-nowrap px-3 py-2">Empleado Operador</th>
                          <th className="whitespace-nowrap px-3 py-2">Horario</th>
                          <th className="whitespace-nowrap px-3 py-2 text-right">Inicial / Heredado</th>
                          <th className="whitespace-nowrap px-3 py-2 text-right">Teórico</th>
                          <th className="whitespace-nowrap px-3 py-2 text-right">Real</th>
                          <th className="whitespace-nowrap px-3 py-2 text-right">Diferencia</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {summary.turnos.map((t) => (
                          <tr key={t.turno_id}>
                            <td className="whitespace-nowrap px-3 py-2 font-mono font-bold text-slate-700">
                              #{t.turno_id}
                            </td>
                            <td className="whitespace-nowrap px-3 py-2 font-semibold text-slate-900">
                              {t.tipo_turno}
                            </td>
                            <td className="whitespace-nowrap px-3 py-2 text-slate-700">
                              {t.empleado_nombre ?? t.usuario}
                            </td>
                            <td className="whitespace-nowrap px-3 py-2 tabular-nums text-slate-600">
                              {new Date(t.fecha_apertura).toLocaleString('es-AR')}
                              {t.fecha_cierre
                                ? ` → ${new Date(t.fecha_cierre).toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit' })}`
                                : ' (Abierto)'}
                            </td>
                            <td className="whitespace-nowrap px-3 py-2 text-right tabular-nums">
                              <div className="font-medium text-slate-800">
                                {t.saldo_inicial != null ? formatCurrencyARS(t.saldo_inicial) : '—'}
                              </div>
                              {t.saldo_heredado != null && (
                                <div className="text-xs text-slate-500">
                                  Heredado: {formatCurrencyARS(t.saldo_heredado)}
                                </div>
                              )}
                            </td>
                            <td className="whitespace-nowrap px-3 py-2 text-right tabular-nums text-slate-700">
                              {t.saldo_final_teorico != null
                                ? formatCurrencyARS(t.saldo_final_teorico)
                                : '—'}
                            </td>
                            <td className="whitespace-nowrap px-3 py-2 text-right font-semibold tabular-nums text-slate-900">
                              {t.saldo_final_real != null
                                ? formatCurrencyARS(t.saldo_final_real)
                                : '—'}
                            </td>
                            <td
                              className={`whitespace-nowrap px-3 py-2 text-right font-bold tabular-nums ${
                                t.diferencia == null
                                  ? 'text-slate-400'
                                  : t.diferencia === 0
                                    ? 'text-emerald-700'
                                    : t.diferencia > 0
                                      ? 'text-blue-700'
                                      : 'text-rose-700'
                              }`}
                            >
                              {t.diferencia != null ? formatCurrencyARS(t.diferencia) : '—'}
                            </td>
                          </tr>
                        ))}
                        {summary.turnos.length === 0 && (
                          <tr>
                            <td colSpan={8} className="px-3 py-4 text-center text-slate-500">
                              Sin turnos registrados en esta jornada.
                            </td>
                          </tr>
                        )}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            );
          })}
          <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
            <LazyLoadFooter
              visibleCount={visibleBusinessDaysCount}
              totalCount={totalBusinessDaysCount}
              hasMore={hasMoreBusinessDays}
              sentinelRef={businessDaysSentinelRef}
              onLoadMore={loadMoreBusinessDays}
              itemLabel="jornadas"
              className="border-t-0"
            />
          </div>
        </div>
      )}

      {/* Modal Resumen Z Consolidado */}
      {summaryModalDay && (
        <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
          <div className="flex max-h-[92dvh] w-full max-w-3xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
            <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
              <div className="min-w-0">
                <h2 className="truncate text-lg font-bold text-slate-900">
                  Resumen Z Consolidado — Jornada #{summaryModalDay.jornada.id}
                </h2>
                <p className="text-xs text-slate-500">
                  Estado: <strong>{summaryModalDay.jornada.estado}</strong>
                </p>
              </div>
              <button
                type="button"
                onClick={() => setSummaryModalDay(null)}
                aria-label="Cerrar resumen Z"
                className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="min-h-0 flex-1 overflow-y-auto p-4 sm:p-6">
              <JornadaSummaryCard summary={summaryModalDay} />
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
