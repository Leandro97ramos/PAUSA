import { useState } from 'react';
import { ReceiptText, RotateCcw, X } from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useSalesHistoryQuery } from '../hooks/usePos';
import { ReturnSaleModal } from './ReturnSaleModal';

interface SalesHistoryModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function SalesHistoryModal({ isOpen, onClose }: SalesHistoryModalProps) {
  const [soloTurnoActual, setSoloTurnoActual] = useState(true);
  const [page, setPage] = useState(0);
  const [returnSaleId, setReturnSaleId] = useState<number | null>(null);

  const { data, isLoading } = useSalesHistoryQuery({ soloTurnoActual, page }, isOpen);

  if (!isOpen) {
    return null;
  }

  const items = data?.items ?? [];

  return (
    <>
      <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
        <div className="flex max-h-[90vh] w-full max-w-4xl flex-col rounded-xl bg-white shadow-2xl">
          <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
            <div className="flex items-center gap-2">
              <ReceiptText className="h-5 w-5 text-emerald-600" />
              <h2 className="text-lg font-bold text-slate-900">Historial de Ventas y Devoluciones</h2>
            </div>
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          <div className="flex items-center justify-between border-b border-slate-200 bg-slate-50 px-6 py-3">
            <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-semibold text-slate-700">
              <input
                type="checkbox"
                checked={soloTurnoActual}
                onChange={(e) => {
                  setSoloTurnoActual(e.target.checked);
                  setPage(0);
                }}
                className="rounded border-slate-300 text-emerald-600"
              />
              Mostrar solo ventas del turno actual
            </label>
            <span className="text-xs text-slate-500">{data?.totalElements ?? 0} venta(s)</span>
          </div>

          <div className="flex-1 overflow-y-auto">
            {isLoading ? (
              <div className="p-8 text-center text-sm text-slate-500">Cargando ventas...</div>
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
                      <td className="px-4 py-3 font-mono text-xs font-bold text-slate-700">
                        #{sale.id}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {new Date(sale.fecha).toLocaleString('es-AR')}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-700">
                        {sale.items.map((i) => `${i.cantidad}x ${i.nombre}`).join(', ')}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {sale.pagos.map((p) => `${p.metodo_nombre}: ${formatCurrencyARS(p.monto)}`).join(' + ')}
                      </td>
                      <td className="px-4 py-3 text-right font-bold text-slate-900">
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
        </div>
      </div>

      <ReturnSaleModal saleId={returnSaleId} onClose={() => setReturnSaleId(null)} />
    </>
  );
}
