import { useState } from 'react';
import { Clock, Play, RefreshCw, Square } from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useShiftHistory } from '../hooks/useShifts';

export function ShiftHistoryPage() {
  const {
    currentShift,
    isShiftOpen,
    showOpenShiftModal,
    showCloseShiftModal,
    showQuickSwitchModal,
  } = useShift();
  const [page, setPage] = useState(0);
  const { data, isLoading, isError, error } = useShiftHistory(page, 15);

  const items = data?.items ?? [];

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-200 pb-4">
        <div>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold text-slate-900">Gestión e Historial de Turnos</h1>
            <span className="rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+T
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Apertura, cambio rápido de operador, arqueo de cierre y auditoría histórica (Módulo 01.3).
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={showQuickSwitchModal}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw className="h-4 w-4 text-slate-600" />
            Cambio Rápido Operador
          </button>

          {isShiftOpen ? (
            <button
              type="button"
              onClick={showCloseShiftModal}
              className="inline-flex items-center gap-2 rounded-lg bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700"
            >
              <Square className="h-4 w-4" />
              Cerrar Turno Actual
            </button>
          ) : (
            <button
              type="button"
              onClick={showOpenShiftModal}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
            >
              <Play className="h-4 w-4" />
              Abrir Turno
            </button>
          )}
        </div>
      </header>

      {/* Banner de Estado de Turno Activo */}
      <section
        className={`rounded-xl border p-5 shadow-sm ${
          isShiftOpen
            ? 'border-emerald-200 bg-emerald-50/70'
            : 'border-amber-200 bg-amber-50/70'
        }`}
      >
        {isShiftOpen && currentShift ? (
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex items-center gap-3">
              <Clock className="h-6 w-6 text-emerald-600" />
              <div>
                <h2 className="text-base font-bold text-emerald-950">
                  Turno #{currentShift.turno_id} EN CURSO — {currentShift.tipo_turno}
                </h2>
                <p className="text-xs text-emerald-800">
                  Operador: <strong>{currentShift.usuario}</strong> · Tiempo transcurrido:{' '}
                  <strong>{currentShift.horas_transcurridas} hs</strong> · Fondo inicial:{' '}
                  <strong>{formatCurrencyARS(currentShift.saldo_inicial)}</strong>
                </p>
              </div>
            </div>
            <span className="rounded-full bg-emerald-600 px-3 py-1 text-xs font-bold text-white">
              ABIERTO
            </span>
          </div>
        ) : (
          <div className="flex items-center justify-between gap-4">
            <div>
              <h2 className="text-base font-bold text-amber-950">Sin turno abierto actualmente</h2>
              <p className="text-xs text-amber-800">
                Debés abrir un turno para habilitar los movimientos de tesorería y el punto de venta.
              </p>
            </div>
            <span className="rounded-full bg-amber-200 px-3 py-1 text-xs font-bold text-amber-900">
              CERRADO
            </span>
          </div>
        )}
      </section>

      {/* Tabla de Historial */}
      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
        {isLoading ? (
          <div className="p-6 text-sm text-slate-500">Cargando historial de turnos...</div>
        ) : isError ? (
          <div className="p-6 text-sm text-rose-600">
            {error instanceof Error ? error.message : 'Error al cargar historial'}
          </div>
        ) : (
          <table className="min-w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
              <tr>
                <th className="px-4 py-3"># Turno</th>
                <th className="px-4 py-3">Operador / Tipo</th>
                <th className="px-4 py-3">Apertura / Cierre</th>
                <th className="px-4 py-3 text-right">Fondo Inicial</th>
                <th className="px-4 py-3 text-right">Teórico vs. Real</th>
                <th className="px-4 py-3 text-right">Diferencia</th>
                <th className="px-4 py-3 text-center">Estado Caja</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {items.map((item) => (
                <tr key={item.turno_id} className="hover:bg-slate-50/70">
                  <td className="px-4 py-3 font-mono text-xs font-bold text-slate-700">
                    #{item.turno_id}
                  </td>
                  <td className="px-4 py-3">
                    <p className="font-semibold text-slate-900">{item.usuario}</p>
                    <p className="text-xs text-slate-500">
                      {item.tipo_turno} ({item.duracion_horas} hs)
                    </p>
                  </td>
                  <td className="px-4 py-3 text-xs text-slate-600">
                    <div>
                      Ap: {new Date(item.fecha_apertura).toLocaleString('es-AR')}
                    </div>
                    {item.fecha_cierre && (
                      <div>
                        Ci: {new Date(item.fecha_cierre).toLocaleString('es-AR')}
                      </div>
                    )}
                  </td>
                  <td className="px-4 py-3 text-right font-medium text-slate-800">
                    {item.saldo_inicial != null ? formatCurrencyARS(item.saldo_inicial) : '—'}
                  </td>
                  <td className="px-4 py-3 text-right text-xs text-slate-700">
                    {item.saldo_final_teorico != null && item.saldo_final_real != null ? (
                      <>
                        <div>Teo: {formatCurrencyARS(item.saldo_final_teorico)}</div>
                        <div>Real: {formatCurrencyARS(item.saldo_final_real)}</div>
                      </>
                    ) : (
                      'En curso'
                    )}
                  </td>
                  <td className="px-4 py-3 text-right font-semibold">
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
                  <td className="px-4 py-3 text-center">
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
        <div className="flex items-center justify-between text-xs text-slate-600">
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
    </div>
  );
}
