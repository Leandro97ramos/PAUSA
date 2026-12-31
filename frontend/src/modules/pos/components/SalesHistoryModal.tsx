import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, Loader2, ReceiptText, RotateCcw, Search, X } from 'lucide-react';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useSalesHistoryQuery } from '../hooks/usePos';
import { ReturnSaleModal } from './ReturnSaleModal';

type QuickStatusFilter = 'TODOS' | 'CONFIRMADA' | 'DEVUELTAS' | 'CON_F10';

interface SalesHistoryModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function SalesHistoryModal({ isOpen, onClose }: SalesHistoryModalProps) {
  const navigate = useNavigate();
  const [soloTurnoActual, setSoloTurnoActual] = useState(true);
  const [searchText, setSearchText] = useState('');
  const debouncedSearchText = useDebouncedValue(searchText, 200);
  const [metodoPagoId, setMetodoPagoId] = useState<string>('');
  const [quickFilter, setQuickFilter] = useState<QuickStatusFilter>('TODOS');
  const [page, setPage] = useState(0);
  const [returnSaleId, setReturnSaleId] = useState<number | null>(null);

  const { data: paymentCatalogue } = useCatalogue('METODOS_PAGO', false);
  const paymentMethods = paymentCatalogue?.items ?? [];

  const { data, isLoading, isFetching } = useSalesHistoryQuery(
    {
      soloTurnoActual,
      q: debouncedSearchText.trim() || undefined,
      metodoPagoId: metodoPagoId ? Number(metodoPagoId) : undefined,
      estado: quickFilter === 'CONFIRMADA' ? 'CONFIRMADA' : undefined,
      conDevolucion: quickFilter === 'DEVUELTAS' ? true : undefined,
      conF10: quickFilter === 'CON_F10' ? true : undefined,
      page,
      size: 20,
    },
    isOpen
  );
  const isWaitingSearch = searchText.trim() !== debouncedSearchText.trim() || isFetching;

  if (!isOpen) {
    return null;
  }

  const items = data?.items ?? [];
  const totalPages = data?.totalPages ?? 0;

  const handleOpenFullHistory = () => {
    onClose();
    navigate('/historial');
  };

  return (
    <>
      <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
        <div className="flex max-h-[92dvh] w-full max-w-4xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
          <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
            <div className="flex min-w-0 items-center gap-2">
              <ReceiptText className="h-5 w-5 shrink-0 text-emerald-600" />
              <h2 className="truncate text-lg font-bold text-slate-900">Historial de Ventas y Devoluciones</h2>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={handleOpenFullHistory}
                className="inline-flex items-center gap-1 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-800 transition-colors hover:bg-emerald-100"
              >
                Ver historial completo
                <ArrowRight className="h-3.5 w-3.5" />
              </button>
              <button
                type="button"
                onClick={onClose}
                className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
          </div>

          <div className="shrink-0 space-y-2.5 border-b border-slate-200 bg-slate-50 px-4 py-3 sm:px-6">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="inline-flex rounded-lg border border-slate-200 bg-white p-0.5 text-xs font-semibold">
                <button
                  type="button"
                  onClick={() => {
                    setSoloTurnoActual(true);
                    setPage(0);
                  }}
                  className={`rounded-md px-3 py-1 transition-colors ${
                    soloTurnoActual
                      ? 'bg-emerald-600 text-white'
                      : 'text-slate-600 hover:bg-slate-100'
                  }`}
                >
                  Turno actual
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setSoloTurnoActual(false);
                    setPage(0);
                  }}
                  className={`rounded-md px-3 py-1 transition-colors ${
                    !soloTurnoActual
                      ? 'bg-slate-800 text-white'
                      : 'text-slate-600 hover:bg-slate-100'
                  }`}
                >
                  Histórico
                </button>
              </div>
              <span className="text-xs font-medium text-slate-600">
                {data?.totalElements ?? 0} venta(s)
                {data?.totalMonto != null && (
                  <>
                    {' '}
                    · <strong className="text-slate-900">{formatCurrencyARS(data.totalMonto)}</strong>
                  </>
                )}
              </span>
            </div>

            <div className="grid grid-cols-1 gap-2 sm:grid-cols-12">
              <div className="relative sm:col-span-5">
                <Search className="pointer-events-none absolute left-2.5 top-2 h-3.5 w-3.5 text-slate-400" />
                <input
                  type="text"
                  value={searchText}
                  onChange={(e) => {
                    setSearchText(e.target.value);
                    setPage(0);
                  }}
                  placeholder="Comprobante, producto o cliente..."
                  className="w-full rounded-lg border border-slate-300 bg-white py-1.5 pl-8 pr-8 text-xs focus:border-emerald-500 focus:outline-none"
                />
                {isWaitingSearch && (
                  <Loader2 className="pointer-events-none absolute right-2.5 top-2 h-3.5 w-3.5 animate-spin text-slate-400" />
                )}
              </div>

              <div className="sm:col-span-3">
                <select
                  value={metodoPagoId}
                  onChange={(e) => {
                    setMetodoPagoId(e.target.value);
                    setPage(0);
                  }}
                  aria-label="Filtrar por medio de pago"
                  className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs focus:border-emerald-500 focus:outline-none"
                >
                  <option value="">Todos los medios</option>
                  {paymentMethods.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.nombre}
                    </option>
                  ))}
                </select>
              </div>

              <div className="sm:col-span-4">
                <select
                  value={quickFilter}
                  onChange={(e) => {
                    setQuickFilter(e.target.value as QuickStatusFilter);
                    setPage(0);
                  }}
                  aria-label="Filtrar por estado"
                  className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs focus:border-emerald-500 focus:outline-none"
                >
                  <option value="TODOS">Estado: Todos</option>
                  <option value="CONFIRMADA">Confirmadas</option>
                  <option value="DEVUELTAS">Devueltas</option>
                  <option value="CON_F10">Con art. rápido</option>
                </select>
              </div>
            </div>
          </div>

          <div className="min-h-0 flex-1 overflow-auto">
            {isLoading ? (
              <div className="divide-y divide-slate-100 p-4" aria-label="Cargando ventas">
                {Array.from({ length: 6 }).map((_, i) => (
                  <div key={i} className="flex animate-pulse items-center justify-between gap-4 py-3">
                    <div className="h-4 w-16 rounded bg-slate-200" />
                    <div className="h-4 w-28 rounded bg-slate-100" />
                    <div className="h-4 w-40 rounded bg-slate-200" />
                    <div className="h-4 w-24 rounded bg-slate-100" />
                    <div className="h-4 w-20 rounded bg-slate-200" />
                  </div>
                ))}
              </div>
            ) : (
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                  <tr>
                    <th className="px-4 py-3"># Venta</th>
                    <th className="px-4 py-3">Fecha / Hora</th>
                    <th className="px-4 py-3">Ítems</th>
                    <th className="px-4 py-3">Pagos</th>
                    <th className="px-4 py-3 text-right">Total</th>
                    <th className="px-4 py-3 text-center">Estado</th>
                    <th className="px-4 py-3 text-right">Acciones</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {items.map((sale) => (
                    <tr key={sale.id} className="hover:bg-slate-50/70">
                      <td className="px-4 py-3 font-mono text-sm font-bold text-slate-700">
                        <div>#{sale.id}</div>
                        {sale.nro_comprobante && (
                          <div className="text-xs font-normal text-slate-500">
                            {sale.nro_comprobante}
                          </div>
                        )}
                      </td>
                      <td className="px-4 py-3 text-sm text-slate-600">
                        {new Date(sale.fecha).toLocaleString('es-AR')}
                        {sale.cliente_nombre && (
                          <div className="text-xs font-medium text-slate-500">
                            {sale.cliente_nombre}
                          </div>
                        )}
                      </td>
                      <td className="px-4 py-3 text-sm text-slate-700">
                        {sale.items.map((i) => `${i.cantidad}x ${i.nombre}`).join(', ')}
                        {sale.tiene_f10 && (
                          <span className="ml-1.5 inline-flex rounded bg-amber-100 px-1.5 py-0.5 text-xs font-bold text-amber-800">
                            art. rápido
                          </span>
                        )}
                      </td>
                      <td className="px-4 py-3 text-sm text-slate-600">
                        {sale.pagos.map((p) => `${p.metodo_nombre}: ${formatCurrencyARS(p.monto)}`).join(' + ')}
                      </td>
                      <td className="px-4 py-3 text-right text-base font-bold tabular-nums text-slate-900">
                        {formatCurrencyARS(sale.total)}
                      </td>
                      <td className="px-4 py-3 text-center">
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
                      <td className="px-4 py-3 text-right">
                        {sale.estado !== 'ANULADA' && (
                          <button
                            type="button"
                            onClick={() => setReturnSaleId(sale.id)}
                            className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-800 hover:bg-rose-100"
                          >
                            <RotateCcw className="h-3.5 w-3.5" />
                            Devolver
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                  {items.length === 0 && (
                    <tr>
                      <td colSpan={7} className="px-4 py-10 text-center text-slate-500">
                        No hay ventas registradas en este filtro.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            )}
          </div>

          {totalPages > 1 && (
            <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-t border-slate-200 bg-slate-50 px-4 py-2.5 text-xs text-slate-600 sm:px-6">
              <span>
                Página {page + 1} de {totalPages}
              </span>
              <div className="flex gap-2">
                <button
                  type="button"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  className="rounded border border-slate-300 bg-white px-2.5 py-1 font-medium hover:bg-slate-100 disabled:opacity-40"
                >
                  Anterior
                </button>
                <button
                  type="button"
                  disabled={page + 1 >= totalPages}
                  onClick={() => setPage((p) => p + 1)}
                  className="rounded border border-slate-300 bg-white px-2.5 py-1 font-medium hover:bg-slate-100 disabled:opacity-40"
                >
                  Siguiente
                </button>
              </div>
            </div>
          )}
        </div>
      </div>

      <ReturnSaleModal saleId={returnSaleId} onClose={() => setReturnSaleId(null)} />
    </>
  );
}
