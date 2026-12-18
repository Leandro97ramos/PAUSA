import { ArrowDownCircle, ArrowUpCircle, Clock, Landmark, Play, Square } from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { formatCurrencyARS } from '../../../shared/utils/formatters';

export function TreasuryDashboard() {
  const {
    isShiftOpen,
    cashDashboard,
    showOpenShiftModal,
    showCloseShiftModal,
    showQuickMovementModal,
  } = useShift();

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-200 pb-4">
        <div>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold text-slate-900">Tesorería y Caja Actual</h1>
            <span className="rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+C
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Control de efectivo físico, ingresos extra, gastos y arqueo en vivo (Módulos 01.2 y 01.8).
          </p>
        </div>

        {isShiftOpen && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => showQuickMovementModal(true)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
            >
              <ArrowUpCircle className="h-4 w-4" />+ Ingreso Extra
            </button>
            <button
              type="button"
              onClick={() => showQuickMovementModal(false)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700"
            >
              <ArrowDownCircle className="h-4 w-4" />- Registrar Gasto
            </button>
            <button
              type="button"
              onClick={showCloseShiftModal}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              <Square className="h-4 w-4" />
              Arqueo / Cerrar
            </button>
          </div>
        )}
      </header>

      {!isShiftOpen ? (
        <div className="rounded-xl border border-slate-200 bg-white p-10 text-center shadow-sm">
          <Clock className="mx-auto h-10 w-10 text-slate-400" />
          <h2 className="mt-3 text-lg font-bold text-slate-900">No hay una sesión de caja abierta</h2>
          <p className="mt-1 text-sm text-slate-500">
            Iniciá un turno para abrir automáticamente su sesión de caja 1:1 y registrar movimientos.
          </p>
          <button
            type="button"
            onClick={showOpenShiftModal}
            className="mt-5 inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700"
          >
            <Play className="h-4 w-4" />
            Abrir Turno y Caja
          </button>
        </div>
      ) : (
        <>
          {/* KPIs en Vivo */}
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
              <span className="text-xs font-semibold uppercase text-slate-500">Saldo Inicial</span>
              <p className="mt-1 text-xl font-bold text-slate-900">
                {formatCurrencyARS(cashDashboard?.saldo_inicial ?? 0)}
              </p>
            </div>

            <div className="rounded-xl border border-emerald-200 bg-emerald-50/50 p-4 shadow-sm">
              <span className="text-xs font-semibold uppercase text-emerald-700">
                Total Ingresos
              </span>
              <p className="mt-1 text-xl font-bold text-emerald-900">
                +{formatCurrencyARS(cashDashboard?.total_ingresos ?? 0)}
              </p>
              <span className="text-[11px] text-emerald-700">
                Ventas efvo. + abonos + ingresos manuales
              </span>
            </div>

            <div className="rounded-xl border border-rose-200 bg-rose-50/50 p-4 shadow-sm">
              <span className="text-xs font-semibold uppercase text-rose-700">Total Egresos</span>
              <p className="mt-1 text-xl font-bold text-rose-900">
                -{formatCurrencyARS(cashDashboard?.total_egresos ?? 0)}
              </p>
              <span className="text-[11px] text-rose-700">Gastos, retiros y devoluciones</span>
            </div>

            <div className="rounded-xl border border-slate-900 bg-slate-900 p-4 text-white shadow-sm">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase text-slate-300">
                  Efectivo Teórico
                </span>
                <Landmark className="h-4 w-4 text-emerald-400" />
              </div>
              <p className="mt-1 text-xl font-bold text-white">
                {formatCurrencyARS(cashDashboard?.efectivo_teorico ?? 0)}
              </p>
              <span className="text-[11px] text-slate-400">Esperado en cajón (RN-CAJ-01)</span>
            </div>
          </div>

          {/* Tabla Cronológica de Movimientos del Turno */}
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
            <div className="border-b border-slate-200 px-5 py-3.5">
              <h2 className="text-sm font-bold text-slate-800">
                Movimientos Manuales del Turno (#{cashDashboard?.caja_sesion_id})
              </h2>
            </div>

            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
                <tr>
                  <th className="px-4 py-3">Hora</th>
                  <th className="px-4 py-3">Tipo</th>
                  <th className="px-4 py-3">Destino</th>
                  <th className="px-4 py-3">Detalle / Motivo</th>
                  <th className="px-4 py-3">Referencia</th>
                  <th className="px-4 py-3 text-right">Monto</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {(cashDashboard?.movimientos ?? []).map((m) => (
                  <tr key={m.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3 font-mono text-xs text-slate-500">
                      {new Date(m.fecha_movimiento).toLocaleTimeString('es-AR')}
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-bold ${
                          m.es_ingreso
                            ? 'bg-emerald-100 text-emerald-800'
                            : 'bg-rose-100 text-rose-800'
                        }`}
                      >
                        {m.es_ingreso ? 'INGRESO' : 'EGRESO'}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold text-slate-700">{m.destino}</td>
                    <td className="px-4 py-3">
                      <p className="font-medium text-slate-900">{m.descripcion}</p>
                      {m.tipo_movimiento_nombre && (
                        <p className="text-xs text-slate-500">{m.tipo_movimiento_nombre}</p>
                      )}
                    </td>
                    <td className="px-4 py-3 font-mono text-xs text-slate-500">
                      {m.referencia_externa ?? '—'}
                    </td>
                    <td
                      className={`px-4 py-3 text-right font-bold ${
                        m.es_ingreso ? 'text-emerald-700' : 'text-rose-700'
                      }`}
                    >
                      {m.es_ingreso ? '+' : '-'}
                      {formatCurrencyARS(m.monto)}
                    </td>
                  </tr>
                ))}
                {(cashDashboard?.movimientos.length ?? 0) === 0 && (
                  <tr>
                    <td colSpan={6} className="px-4 py-8 text-center text-slate-500">
                      Aún no se registraron movimientos manuales en este turno. Presioná{' '}
                      <kbd className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs">
                        Alt+M
                      </kbd>{' '}
                      para cargar uno rápido.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </>
      )}
    </div>
  );
}
