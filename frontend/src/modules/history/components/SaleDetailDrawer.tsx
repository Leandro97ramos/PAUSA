import { useState } from 'react';
import { RotateCcw, X, Zap } from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { QuickSaleReconciliationModal } from '../../pos/components/QuickSaleReconciliationModal';
import { ReturnSaleModal } from '../../pos/components/ReturnSaleModal';
import { useSaleDetailQuery } from '../../pos/hooks/usePos';

interface SaleDetailDrawerProps {
  saleId: number | null;
  onClose: () => void;
}

export function SaleDetailDrawer({ saleId, onClose }: SaleDetailDrawerProps) {
  const { data: sale, isLoading, isError, error } = useSaleDetailQuery(saleId);
  const [returnModalSaleId, setReturnModalSaleId] = useState<number | null>(null);
  const [reconcileOpen, setReconcileOpen] = useState(false);

  if (saleId == null) {
    return null;
  }

  const hasQuickItems = Boolean(sale?.items.some((item) => item.es_rapido));

  return (
    <>
      <div className="fixed inset-0 z-40 flex justify-end bg-slate-900/50">
        <div className="flex h-[100dvh] w-full max-w-2xl flex-col overflow-hidden bg-white shadow-2xl">
          <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
            <div className="min-w-0">
              <h2 className="truncate text-lg font-bold text-slate-900">
                Detalle de Venta #{saleId}
              </h2>
              {sale?.nro_comprobante && (
                <p className="text-xs font-mono text-slate-500">
                  Comprobante: {sale.nro_comprobante}
                </p>
              )}
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label="Cerrar detalle de venta"
              className="shrink-0 rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          <div className="min-h-0 flex-1 overflow-y-auto p-4 sm:p-6">
            {isLoading ? (
              <div className="py-12 text-center text-sm text-slate-500">
                Cargando detalle de venta...
              </div>
            ) : isError || !sale ? (
              <div className="rounded-lg border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
                {error instanceof Error ? error.message : 'No se pudo cargar el detalle de la venta.'}
              </div>
            ) : (
              <div className="space-y-6">
                {/* Resumen cabecera */}
                <div className="grid grid-cols-1 gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm sm:grid-cols-2 md:grid-cols-3">
                  <div>
                    <span className="text-xs text-slate-500">Fecha / Hora</span>
                    <p className="mt-0.5 font-semibold text-slate-900">
                      {new Date(sale.fecha).toLocaleString('es-AR')}
                    </p>
                  </div>
                  <div>
                    <span className="text-xs text-slate-500">Estado</span>
                    <p className="mt-0.5">
                      <span
                        className={`inline-flex rounded-full px-2 py-0.5 text-xs font-bold ${
                          sale.estado === 'CONFIRMADA'
                            ? 'bg-emerald-100 text-emerald-800'
                            : sale.estado === 'DEVUELTA_PARCIAL'
                              ? 'bg-amber-100 text-amber-800'
                              : 'bg-rose-100 text-rose-800'
                        }`}
                      >
                        {sale.estado}
                      </span>
                    </p>
                  </div>
                  <div>
                    <span className="text-xs text-slate-500">Total Venta</span>
                    <p className="mt-0.5 text-xl font-extrabold tabular-nums text-slate-900">
                      {formatCurrencyARS(sale.total)}
                    </p>
                  </div>
                  <div>
                    <span className="text-xs text-slate-500">Operador</span>
                    <p className="mt-0.5 font-semibold text-slate-800">
                      {sale.empleado_nombre ?? `Usuario #${sale.user_id}`}
                    </p>
                  </div>
                  <div>
                    <span className="text-xs text-slate-500">Cliente</span>
                    <p className="mt-0.5 font-semibold text-slate-800">
                      {sale.cliente_nombre ?? (sale.cliente_id ? `Cliente #${sale.cliente_id}` : 'Consumidor final')}
                    </p>
                  </div>
                  <div>
                    <span className="text-xs text-slate-500">Turno / Jornada</span>
                    <p className="mt-0.5 font-mono font-semibold text-slate-800">
                      T#{sale.turno_id}
                      {sale.jornada_id != null ? ` · J#${sale.jornada_id}` : ''}
                    </p>
                  </div>
                </div>

                {/* Ítems */}
                <div>
                  <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
                    Ítems ({sale.items.length})
                  </h3>
                  <div className="overflow-x-auto rounded-lg border border-slate-200">
                    <table className="min-w-full divide-y divide-slate-200 text-sm">
                      <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                        <tr>
                          <th className="px-3 py-2">Producto / Descripción</th>
                          <th className="px-3 py-2 text-center">Cant.</th>
                          <th className="px-3 py-2 text-center">Devuelto</th>
                          <th className="px-3 py-2 text-right">P. Unit.</th>
                          <th className="px-3 py-2 text-right">Subtotal</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {sale.items.map((item) => (
                          <tr key={item.id}>
                            <td className="px-3 py-2 font-medium text-slate-900">
                              <span>{item.nombre}</span>
                              {item.es_rapido && (
                                <span className="ml-1.5 inline-flex rounded bg-amber-100 px-1.5 py-0.5 text-xs font-bold text-amber-800">
                                  art. rápido
                                </span>
                              )}
                            </td>
                            <td className="px-3 py-2 text-center">{Number(item.cantidad)}</td>
                            <td className="px-3 py-2 text-center">
                              {Number(item.cantidad_devuelta) > 0 ? (
                                <span className="font-semibold text-rose-700">
                                  {Number(item.cantidad_devuelta)}
                                </span>
                              ) : (
                                <span className="text-slate-400">0</span>
                              )}
                            </td>
                            <td className="px-3 py-2 text-right">
                              {formatCurrencyARS(item.precio_unitario_aplicado)}
                            </td>
                            <td className="px-3 py-2 text-right font-semibold text-slate-900">
                              {formatCurrencyARS(item.subtotal)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>

                {/* Medios de pago */}
                <div>
                  <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
                    Medios de Pago
                  </h3>
                  <div className="space-y-1.5 rounded-lg border border-slate-200 bg-white p-3 text-sm">
                    {sale.pagos.map((p) => (
                      <div key={p.id} className="flex items-center justify-between">
                        <span className="font-medium text-slate-700">{p.metodo_nombre}</span>
                        <span className="text-base font-bold tabular-nums text-slate-900">
                          {formatCurrencyARS(p.monto)}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>

                {/* Devoluciones registradas */}
                {sale.devoluciones.length > 0 && (
                  <div>
                    <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-rose-600">
                      Devoluciones Registradas ({sale.devoluciones.length})
                    </h3>
                    <div className="space-y-2">
                      {sale.devoluciones.map((ret) => (
                        <div
                          key={ret.id}
                          className="rounded-lg border border-rose-200 bg-rose-50/60 p-3 text-sm"
                        >
                          <div className="flex items-center justify-between">
                            <span className="font-bold text-rose-900">
                              Devolución #{ret.id} · {ret.motivo_nombre ?? 'Sin motivo'}
                            </span>
                            <span className="font-bold text-rose-800">
                              -{formatCurrencyARS(ret.monto_devuelto)}
                            </span>
                          </div>
                          <p className="mt-1 text-rose-800/90">
                            {new Date(ret.fecha).toLocaleString('es-AR')} · Reintegro:{' '}
                            <strong>{ret.metodo_reintegro_nombre ?? ret.metodo_reintegro_codigo}</strong>{' '}
                            · Stock: {ret.reintegro_stock ? 'Reintegrado' : 'No reintegrado'}
                          </p>
                          {ret.observaciones && (
                            <p className="mt-0.5 italic text-rose-700">{ret.observaciones}</p>
                          )}
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>

          {sale && (
            <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-t border-slate-200 bg-slate-50 px-4 py-3 sm:px-6 sm:py-4">
              <div className="flex flex-wrap gap-2">
                {sale.estado !== 'ANULADA' && (
                  <button
                    type="button"
                    onClick={() => setReturnModalSaleId(sale.id)}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-rose-600 px-3.5 py-2 text-sm font-semibold text-white hover:bg-rose-700"
                  >
                    <RotateCcw className="h-3.5 w-3.5" />
                    Registrar Devolución
                  </button>
                )}
                {hasQuickItems && (
                  <button
                    type="button"
                    onClick={() => setReconcileOpen(true)}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-amber-300 bg-amber-50 px-3.5 py-2 text-sm font-semibold text-amber-900 hover:bg-amber-100"
                  >
                    <Zap className="h-3.5 w-3.5" />
                    Conciliar art. rápido
                  </button>
                )}
              </div>

              <button
                type="button"
                onClick={onClose}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100"
              >
                Cerrar
              </button>
            </div>
          )}
        </div>
      </div>

      <ReturnSaleModal saleId={returnModalSaleId} onClose={() => setReturnModalSaleId(null)} />
      <QuickSaleReconciliationModal
        isOpen={reconcileOpen}
        onClose={() => setReconcileOpen(false)}
      />
    </>
  );
}
