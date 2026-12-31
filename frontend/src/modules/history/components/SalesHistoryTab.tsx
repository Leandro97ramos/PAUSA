import { useEffect, useState } from 'react';
import { Clock, Eye, Loader2, RotateCcw, Search, Zap } from 'lucide-react';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import {
  useHistoryEmployeesQuery,
  useHistorySalesQuery,
} from '../hooks/useHistoryQueries';
import type { HistoryScopeState } from '../types/history.types';
import { toLocalEndOfDayIso, toLocalStartOfDayIso } from '../types/history.types';
import { SaleDetailDrawer } from './SaleDetailDrawer';

interface SalesHistoryTabProps {
  scopeState: HistoryScopeState;
  resetVersion: number;
}

export function SalesHistoryTab({ scopeState, resetVersion }: SalesHistoryTabProps) {
  const [searchText, setSearchText] = useState('');
  const debouncedSearchText = useDebouncedValue(searchText, 200);
  const [metodoPagoId, setMetodoPagoId] = useState('');
  const [estado, setEstado] = useState('TODOS');
  const [empleadoId, setEmpleadoId] = useState('');
  const [conDevolucion, setConDevolucion] = useState(false);
  const [conF10, setConF10] = useState(false);
  const [page, setPage] = useState(0);
  const [selectedSaleId, setSelectedSaleId] = useState<number | null>(null);

  const { data: paymentCatalogue } = useCatalogue('METODOS_PAGO', false);
  const { data: employees = [] } = useHistoryEmployeesQuery();
  const paymentMethods = paymentCatalogue?.items ?? [];

  useEffect(() => {
    setSearchText('');
    setMetodoPagoId('');
    setEstado('TODOS');
    setEmpleadoId('');
    setConDevolucion(false);
    setConF10(false);
    setPage(0);
  }, [resetVersion]);

  useEffect(() => {
    setPage(0);
  }, [scopeState.scope, scopeState.desde, scopeState.hasta, scopeState.activeTurnoId, scopeState.activeJornadaId]);

  const missingOpenScope =
    (scopeState.scope === 'turno' && scopeState.activeTurnoId == null) ||
    (scopeState.scope === 'jornada' && scopeState.activeJornadaId == null);

  const queryParams = {
    soloTurnoActual: scopeState.scope === 'turno',
    turnoId: scopeState.scope === 'turno' ? (scopeState.activeTurnoId ?? undefined) : undefined,
    jornadaId: scopeState.scope === 'jornada' ? (scopeState.activeJornadaId ?? undefined) : undefined,
    desde: scopeState.scope === 'historico' ? toLocalStartOfDayIso(scopeState.desde) : undefined,
    hasta: scopeState.scope === 'historico' ? toLocalEndOfDayIso(scopeState.hasta) : undefined,
    q: debouncedSearchText.trim() || undefined,
    metodoPagoId: metodoPagoId ? Number(metodoPagoId) : undefined,
    estado: estado !== 'TODOS' ? estado : undefined,
    empleadoId: empleadoId ? Number(empleadoId) : undefined,
    conDevolucion: conDevolucion || undefined,
    conF10: conF10 || undefined,
    page,
    size: 20,
  };

  const { data, isLoading, isFetching, isError, error } = useHistorySalesQuery(queryParams, !missingOpenScope);
  const isWaitingSearch = searchText.trim() !== debouncedSearchText.trim() || isFetching;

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
          Cambiá el alcance a <strong>Histórico</strong> para consultar ventas anteriores.
        </p>
      </div>
    );
  }

  const items = data?.items ?? [];
  const totalPages = data?.totalPages ?? 0;

  return (
    <div className="min-w-0 space-y-4">
      {/* Filtros de Ventas */}
      <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-3.5 shadow-sm sm:p-4">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={searchText}
              onChange={(e) => {
                setSearchText(e.target.value);
                setPage(0);
              }}
              placeholder="Comprobante, producto o cliente..."
              className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-9 text-sm focus:border-emerald-500 focus:outline-none"
            />
            {isWaitingSearch && (
              <Loader2 className="pointer-events-none absolute right-3 top-2.5 h-4 w-4 animate-spin text-slate-400" />
            )}
          </div>

          <select
            value={metodoPagoId}
            onChange={(e) => {
              setMetodoPagoId(e.target.value);
              setPage(0);
            }}
            aria-label="Medio de pago"
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
          >
            <option value="">Todos los medios de pago</option>
            {paymentMethods.map((m) => (
              <option key={m.id} value={m.id}>
                {m.nombre}
              </option>
            ))}
          </select>

          <select
            value={estado}
            onChange={(e) => {
              setEstado(e.target.value);
              setPage(0);
            }}
            aria-label="Estado de venta"
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
          >
            <option value="TODOS">Todos los estados</option>
            <option value="CONFIRMADA">CONFIRMADA</option>
            <option value="DEVUELTA_PARCIAL">DEVUELTA_PARCIAL</option>
            <option value="ANULADA">ANULADA</option>
          </select>

          <select
            value={empleadoId}
            onChange={(e) => {
              setEmpleadoId(e.target.value);
              setPage(0);
            }}
            aria-label="Empleado operador"
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
          >
            <option value="">Todos los empleados</option>
            {employees.map((emp) => (
              <option key={emp.id} value={emp.id}>
                {emp.nombre}
              </option>
            ))}
          </select>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => {
              setConDevolucion((prev) => !prev);
              setPage(0);
            }}
            className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-semibold transition-colors ${
              conDevolucion
                ? 'border-rose-300 bg-rose-100 text-rose-800'
                : 'border-slate-200 bg-slate-50 text-slate-600 hover:bg-slate-100'
            }`}
          >
            <RotateCcw className="h-3.5 w-3.5" />
            Con devolución
          </button>

          <button
            type="button"
            onClick={() => {
              setConF10((prev) => !prev);
              setPage(0);
            }}
            className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-semibold transition-colors ${
              conF10
                ? 'border-amber-300 bg-amber-100 text-amber-800'
                : 'border-slate-200 bg-slate-50 text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Zap className="h-3.5 w-3.5" />
            Con art. rápido
          </button>
        </div>
      </div>

      {/* Barra resumen */}
      <div className="grid grid-cols-1 gap-3 rounded-xl border border-emerald-200 bg-emerald-50/70 p-4 sm:grid-cols-2">
        <div className="min-w-0">
          <span className="text-sm font-semibold uppercase text-emerald-800">
            Cantidad de ventas
          </span>
          <p className="text-2xl font-extrabold tabular-nums text-emerald-950">{data?.totalElements ?? 0}</p>
        </div>
        <div className="min-w-0">
          <span className="text-sm font-semibold uppercase text-emerald-800">
            Monto total filtrado
          </span>
          <p className="text-2xl font-extrabold tabular-nums text-emerald-950">
            {formatCurrencyARS(data?.totalMonto ?? 0)}
          </p>
        </div>
      </div>

      {/* Tabla */}
      <div className="w-full overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
        {isLoading ? (
          <div className="divide-y divide-slate-100 p-4" aria-label="Cargando ventas">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="flex animate-pulse items-center justify-between gap-4 py-3">
                <div className="h-4 w-28 rounded bg-slate-200" />
                <div className="h-4 w-24 rounded bg-slate-200" />
                <div className="h-4 w-24 rounded bg-slate-100" />
                <div className="h-4 w-36 rounded bg-slate-100" />
                <div className="h-4 w-20 rounded bg-slate-200" />
                <div className="h-5 w-20 rounded-full bg-slate-100" />
              </div>
            ))}
          </div>
        ) : isError ? (
          <div className="p-8 text-center text-sm text-rose-600">
            {error instanceof Error ? error.message : 'Error al cargar ventas'}
          </div>
        ) : (
          <table className="min-w-[780px] w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
              <tr>
                <th className="whitespace-nowrap px-4 py-3">Fecha / Hora</th>
                <th className="whitespace-nowrap px-4 py-3">Comprobante</th>
                <th className="whitespace-nowrap px-4 py-3">Empleado</th>
                <th className="px-4 py-3">Medios de pago</th>
                <th className="whitespace-nowrap px-4 py-3 text-right">Total</th>
                <th className="whitespace-nowrap px-4 py-3 text-center">Estado</th>
                <th className="whitespace-nowrap px-4 py-3 text-right">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {items.map((sale) => (
                <tr key={sale.id} className="hover:bg-slate-50/70">
                  <td className="whitespace-nowrap px-4 py-3 text-sm tabular-nums text-slate-600">
                    {new Date(sale.fecha).toLocaleString('es-AR')}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-sm">
                    <div className="flex items-center gap-1.5">
                      <span className="font-mono font-bold text-slate-800">#{sale.id}</span>
                      {sale.nro_comprobante && (
                        <span className="font-mono text-slate-500">· {sale.nro_comprobante}</span>
                      )}
                      {sale.tiene_f10 && (
                        <span className="rounded bg-amber-100 px-1.5 py-0.5 text-xs font-bold text-amber-800">
                          art. rápido
                        </span>
                      )}
                    </div>
                    {sale.cliente_nombre && (
                      <div className="mt-0.5 text-xs text-slate-500">
                        Cliente: {sale.cliente_nombre}
                      </div>
                    )}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-sm font-medium text-slate-700">
                    {sale.empleado_nombre ?? `Usuario #${sale.user_id}`}
                  </td>
                  <td className="min-w-[160px] px-4 py-3 text-sm text-slate-600">
                    {sale.pagos
                      .map((p) => `${p.metodo_nombre}: ${formatCurrencyARS(p.monto)}`)
                      .join(' + ')}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-right text-base font-bold tabular-nums text-slate-900">
                    {formatCurrencyARS(sale.total)}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-center">
                    <span
                      className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-bold ${
                        sale.estado === 'CONFIRMADA'
                          ? 'bg-emerald-100 text-emerald-800'
                          : sale.estado === 'DEVUELTA_PARCIAL'
                            ? 'bg-amber-100 text-amber-800'
                            : 'bg-rose-100 text-rose-800'
                      }`}
                    >
                      {sale.estado}
                    </span>
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-right">
                    <button
                      type="button"
                      onClick={() => setSelectedSaleId(sale.id)}
                      className="inline-flex items-center gap-1 whitespace-nowrap rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <Eye className="h-3.5 w-3.5 shrink-0 text-emerald-600" />
                      Ver detalle
                    </button>
                  </td>
                </tr>
              ))}
              {items.length === 0 && (
                <tr>
                  <td colSpan={7} className="px-4 py-10 text-center text-slate-500">
                    No se encontraron ventas para los filtros seleccionados.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        )}
      </div>

      {totalPages > 1 && (
        <div className="flex flex-wrap items-center justify-between gap-2 text-sm text-slate-600">
          <span>
            Página {page + 1} de {totalPages} ({data?.totalElements ?? 0} ventas)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={page === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-medium hover:bg-slate-50 disabled:opacity-40"
            >
              Anterior
            </button>
            <button
              type="button"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage((p) => p + 1)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-medium hover:bg-slate-50 disabled:opacity-40"
            >
              Siguiente
            </button>
          </div>
        </div>
      )}

      <SaleDetailDrawer saleId={selectedSaleId} onClose={() => setSelectedSaleId(null)} />
    </div>
  );
}
