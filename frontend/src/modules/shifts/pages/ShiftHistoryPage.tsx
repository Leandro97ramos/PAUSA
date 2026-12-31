import { useState } from 'react';
import { ChevronDown, ChevronRight, Clock, Moon, Play, RefreshCw, Square, Sun, Users } from 'lucide-react';
import { useAuth } from '../../../app/AuthContext';
import { useShift } from '../../../app/ShiftContext';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { EmployeesManager } from '../../settings/components/EmployeesManager';
import { JornadaSummaryCard } from '../components/JornadaSummaryCard';
import { useBusinessDaysQuery, useShiftHistory } from '../hooks/useShifts';

type ShiftsTab = 'jornadas' | 'turnos' | 'empleados';

export function ShiftHistoryPage() {
  const { user } = useAuth();
  const isAdmin = user?.rol === 'ADMIN';
  const {
    currentShift,
    currentDay,
    isShiftOpen,
    isDayOpen,
    showStartDayModal,
    showHandoverModal,
    showEndDayModal,
    showCloseShiftModal,
  } = useShift();

  const [tab, setTab] = useState<ShiftsTab>('jornadas');
  const [expandedDayId, setExpandedDayId] = useState<number | null>(null);
  const [page, setPage] = useState(0);

  const businessDaysQuery = useBusinessDaysQuery(tab === 'jornadas');
  const { data, isLoading, isError, error } = useShiftHistory(page, 15);

  const items = data?.items ?? [];
  const businessDays = businessDaysQuery.data ?? [];

  return (
    <div className="min-w-0 space-y-5">
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <h1 className="text-xl font-bold text-slate-900 sm:text-2xl">Jornadas y Turnos</h1>
            <span className="shrink-0 rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+T
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Control de día comercial (Iniciar / Terminar Día), relevo rápido con migración de caja y empleados (Módulo 01.3).
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {isDayOpen || isShiftOpen ? (
            <>
              {isShiftOpen && (
                <button
                  type="button"
                  onClick={showHandoverModal}
                  className="inline-flex items-center gap-2 rounded-lg border border-emerald-300 bg-emerald-50 px-4 py-2 text-sm font-semibold text-emerald-800 hover:bg-emerald-100"
                >
                  <RefreshCw className="h-4 w-4" />
                  Relevo rápido
                </button>
              )}
              <button
                type="button"
                onClick={isDayOpen ? showEndDayModal : showCloseShiftModal}
                className="inline-flex items-center gap-2 rounded-lg bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700"
              >
                {isDayOpen ? <Moon className="h-4 w-4" /> : <Square className="h-4 w-4" />}
                {isDayOpen ? 'Terminar Día' : 'Cerrar Turno'}
              </button>
            </>
          ) : (
            <button
              type="button"
              onClick={showStartDayModal}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
            >
              <Play className="h-4 w-4" />
              Iniciar Día
            </button>
          )}
        </div>
      </header>

      {/* Banner de Estado de Jornada y Turno */}
      <section
        className={`rounded-xl border p-5 shadow-sm ${
          isDayOpen || isShiftOpen
            ? 'border-emerald-200 bg-emerald-50/70'
            : 'border-amber-200 bg-amber-50/70'
        }`}
      >
        {isDayOpen && currentDay?.jornada && isShiftOpen && currentShift ? (
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex items-center gap-3">
              <Sun className="h-6 w-6 text-emerald-600" />
              <div>
                <h2 className="text-base font-bold text-emerald-950">
                  Jornada #{currentDay.jornada.id} ACTIVA · Turno {currentShift.tipo_turno}
                </h2>
                <p className="text-sm text-emerald-800">
                  Operador actual: <strong>{currentShift.empleado_nombre ?? currentShift.usuario}</strong> · Tiempo del turno:{' '}
                  <strong>{currentShift.horas_transcurridas} hs</strong> · Fondo turno:{' '}
                  <strong className="tabular-nums">{formatCurrencyARS(currentShift.saldo_inicial)}</strong>
                </p>
              </div>
            </div>
            <span className="rounded-full bg-emerald-600 px-3 py-1 text-xs font-bold text-white">
              DÍA ABIERTO
            </span>
          </div>
        ) : isShiftOpen && currentShift ? (
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex items-center gap-3">
              <Clock className="h-6 w-6 text-emerald-600" />
              <div>
                <h2 className="text-base font-bold text-emerald-950">
                  Turno #{currentShift.turno_id} EN CURSO — {currentShift.tipo_turno}
                </h2>
                <p className="text-sm text-emerald-800">
                  Operador: <strong>{currentShift.empleado_nombre ?? currentShift.usuario}</strong> · Fondo inicial:{' '}
                  <strong className="tabular-nums">{formatCurrencyARS(currentShift.saldo_inicial)}</strong>
                </p>
              </div>
            </div>
            <span className="rounded-full bg-emerald-600 px-3 py-1 text-xs font-bold text-white">
              ABIERTO
            </span>
          </div>
        ) : (
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-bold text-amber-950">Día comercial cerrado</h2>
              <p className="text-xs text-amber-800">
                Presioná <strong>Iniciar Día</strong> para abrir la jornada, el primer turno y la caja.
              </p>
            </div>
            <span className="shrink-0 rounded-full bg-amber-200 px-3 py-1 text-xs font-bold text-amber-900">
              CERRADO
            </span>
          </div>
        )}
      </section>

      {/* Tabs */}
      <div className="flex flex-nowrap gap-1 overflow-x-auto border-b border-slate-200">
        <button
          type="button"
          onClick={() => setTab('jornadas')}
          className={`shrink-0 whitespace-nowrap border-b-2 px-4 py-2 text-sm font-semibold transition ${
            tab === 'jornadas'
              ? 'border-emerald-600 text-emerald-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          Historial de Jornadas
        </button>
        <button
          type="button"
          onClick={() => setTab('turnos')}
          className={`shrink-0 whitespace-nowrap border-b-2 px-4 py-2 text-sm font-semibold transition ${
            tab === 'turnos'
              ? 'border-emerald-600 text-emerald-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          Historial de Turnos
        </button>
        {isAdmin && (
          <button
            type="button"
            onClick={() => setTab('empleados')}
            className={`inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap border-b-2 px-4 py-2 text-sm font-semibold transition ${
              tab === 'empleados'
                ? 'border-emerald-600 text-emerald-700'
                : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Users className="h-4 w-4 shrink-0" />
            Empleados
          </button>
        )}
      </div>

      {/* Tab: Jornadas */}
      {tab === 'jornadas' && (
        <div className="space-y-3">
          {businessDaysQuery.isLoading ? (
            <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500">
              Cargando historial de jornadas...
            </div>
          ) : businessDays.length === 0 ? (
            <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
              Todavía no hay jornadas comerciales registradas.
            </div>
          ) : (
            businessDays.map((summary) => {
              const isExpanded = expandedDayId === summary.jornada.id;
              const totalVentas = summary.ventas_por_medio_pago.reduce(
                (acc, pm) => acc + Number(pm.total ?? 0),
                0
              );
              return (
                <div
                  key={summary.jornada.id}
                  className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm"
                >
                  <button
                    type="button"
                    onClick={() => setExpandedDayId(isExpanded ? null : summary.jornada.id)}
                    className="flex w-full flex-wrap items-center justify-between gap-4 px-5 py-4 text-left hover:bg-slate-50/70"
                  >
                    <div className="flex items-center gap-3">
                      {isExpanded ? (
                        <ChevronDown className="h-4 w-4 text-slate-500" />
                      ) : (
                        <ChevronRight className="h-4 w-4 text-slate-500" />
                      )}
                      <div>
                        <p className="text-sm font-bold text-slate-900">
                          Jornada #{summary.jornada.id} ·{' '}
                          {new Date(summary.jornada.fecha_apertura).toLocaleDateString('es-AR')}
                        </p>
                        <p className="text-xs text-slate-500">
                          {summary.turnos.length} turno(s) · Abierta por {summary.abierta_por_nombre}
                        </p>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center gap-4 text-sm">
                      <div className="text-left sm:text-right">
                        <span className="block text-xs text-slate-500">Ventas</span>
                        <span className="text-base font-bold tabular-nums text-emerald-700">
                          {formatCurrencyARS(totalVentas)}
                        </span>
                      </div>
                      <div className="text-left sm:text-right">
                        <span className="block text-xs text-slate-500">Dif. Acum.</span>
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
                        className={`whitespace-nowrap rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                          summary.jornada.estado === 'ABIERTA'
                            ? 'bg-emerald-100 text-emerald-800'
                            : 'bg-slate-100 text-slate-700'
                        }`}
                      >
                        {summary.jornada.estado}
                      </span>
                    </div>
                  </button>

                  {isExpanded && (
                    <div className="border-t border-slate-200 bg-slate-50/40 p-5">
                      <JornadaSummaryCard summary={summary} />
                    </div>
                  )}
                </div>
              );
            })
          )}
        </div>
      )}

      {/* Tab: Turnos */}
      {tab === 'turnos' && (
        <>
          <div className="w-full overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
            {isLoading ? (
              <div className="p-6 text-sm text-slate-500">Cargando historial de turnos...</div>
            ) : isError ? (
              <div className="p-6 text-sm text-rose-600">
                {error instanceof Error ? error.message : 'Error al cargar historial'}
              </div>
            ) : (
              <table className="min-w-[740px] w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
                  <tr>
                    <th className="whitespace-nowrap px-4 py-3"># Turno</th>
                    <th className="whitespace-nowrap px-4 py-3">Operador / Tipo</th>
                    <th className="whitespace-nowrap px-4 py-3">Apertura / Cierre</th>
                    <th className="whitespace-nowrap px-4 py-3 text-right">Fondo Inicial</th>
                    <th className="whitespace-nowrap px-4 py-3 text-right">Teórico vs. Real</th>
                    <th className="whitespace-nowrap px-4 py-3 text-right">Diferencia</th>
                    <th className="whitespace-nowrap px-4 py-3 text-center">Estado Caja</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {items.map((item) => (
                    <tr key={item.turno_id} className="hover:bg-slate-50/70">
                      <td className="whitespace-nowrap px-4 py-3 font-mono text-sm font-bold text-slate-700">
                        #{item.turno_id}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3">
                        <p className="font-semibold text-slate-900">{item.empleado_nombre ?? item.usuario}</p>
                        <p className="text-xs text-slate-500">
                          {item.tipo_turno} ({item.duracion_horas} hs)
                        </p>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-sm tabular-nums text-slate-600">
                        <div>Ap: {new Date(item.fecha_apertura).toLocaleString('es-AR')}</div>
                        {item.fecha_cierre && (
                          <div>Ci: {new Date(item.fecha_cierre).toLocaleString('es-AR')}</div>
                        )}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-right text-base font-medium tabular-nums text-slate-800">
                        {item.saldo_inicial != null ? formatCurrencyARS(item.saldo_inicial) : '—'}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-right text-sm tabular-nums text-slate-700">
                        {item.saldo_final_teorico != null && item.saldo_final_real != null ? (
                          <>
                            <div>Teo: {formatCurrencyARS(item.saldo_final_teorico)}</div>
                            <div>Real: {formatCurrencyARS(item.saldo_final_real)}</div>
                          </>
                        ) : (
                          'En curso'
                        )}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-right text-base font-semibold tabular-nums">
                        {item.diferencia != null ? (
                          <span
                            className={
                              item.diferencia === 0
                                ? 'text-emerald-700'
                                : item.diferencia > 0
                                  ? 'text-blue-700'
                                  : 'text-rose-700'
                            }
                          >
                            {formatCurrencyARS(item.diferencia)}
                          </span>
                        ) : (
                          '—'
                        )}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-center">
                        <span
                          className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                            item.estado_caja === 'CERRADA'
                              ? 'bg-emerald-100 text-emerald-800'
                              : item.estado_caja === 'DESCUADRADA'
                                ? 'bg-amber-100 text-amber-800'
                                : 'bg-blue-100 text-blue-800'
                          }`}
                        >
                          {item.estado_caja ?? item.estado_turno}
                        </span>
                      </td>
                    </tr>
                  ))}
                  {items.length === 0 && (
                    <tr>
                      <td colSpan={7} className="px-4 py-8 text-center text-slate-500">
                        Todavía no hay turnos registrados.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            )}
          </div>

          {data && data.totalPages > 1 && (
            <div className="flex flex-wrap items-center justify-between gap-2 text-sm text-slate-600">
              <span>
                Página {data.page + 1} de {data.totalPages} ({data.totalElements} turnos)
              </span>
              <div className="flex gap-2">
                <button
                  type="button"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  className="rounded border border-slate-300 bg-white px-3 py-1 disabled:opacity-40"
                >
                  Anterior
                </button>
                <button
                  type="button"
                  disabled={page + 1 >= data.totalPages}
                  onClick={() => setPage((p) => p + 1)}
                  className="rounded border border-slate-300 bg-white px-3 py-1 disabled:opacity-40"
                >
                  Siguiente
                </button>
              </div>
            </div>
          )}
        </>
      )}

      {/* Tab: Empleados (ADMIN) */}
      {tab === 'empleados' && isAdmin && <EmployeesManager />}
    </div>
  );
}
