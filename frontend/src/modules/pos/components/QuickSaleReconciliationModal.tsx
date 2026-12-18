import { useState } from 'react';
import { CheckCircle2, Plus, Search, Trash2, X, Zap } from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { usePosMutations, usePosProductSearch, useQuickSalesQuery } from '../hooks/usePos';
import type { PosCatalogProduct, QuickSalePendingRecord } from '../types/pos.types';

interface QuickSaleReconciliationModalProps {
  isOpen: boolean;
  onClose: () => void;
}

interface DraftImputation {
  key: string;
  producto: PosCatalogProduct;
  cantidad: number;
  monto_imputado: number;
}

function statusBadge(estado: QuickSalePendingRecord['estado']) {
  switch (estado) {
    case 'EN_ESPERA':
      return { label: 'En espera', cls: 'bg-amber-100 text-amber-800' };
    case 'CONCILIADA':
      return { label: 'Conciliado', cls: 'bg-emerald-100 text-emerald-800' };
    case 'VENTA_SUELTA':
      return { label: 'Venta Suelta', cls: 'bg-slate-200 text-slate-700' };
  }
}

export function QuickSaleReconciliationModal({
  isOpen,
  onClose,
}: QuickSaleReconciliationModalProps) {
  const [filterEstado, setFilterEstado] = useState<'EN_ESPERA' | 'TODOS'>('EN_ESPERA');
  const { data: items = [], isLoading } = useQuickSalesQuery(filterEstado, isOpen);
  const { reconcileQuickSale } = usePosMutations();

  const [selectedQuickSale, setSelectedQuickSale] = useState<QuickSalePendingRecord | null>(null);
  const [productQuery, setProductQuery] = useState('');
  const [draftImputations, setDraftImputations] = useState<DraftImputation[]>([]);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [alerts, setAlerts] = useState<string[]>([]);

  const { data: catalogSearch } = usePosProductSearch(
    { q: productQuery, page: 0, size: 6 },
    isOpen && Boolean(selectedQuickSale) && productQuery.trim().length > 0
  );

  if (!isOpen) {
    return null;
  }

  const startReconcile = (record: QuickSalePendingRecord) => {
    setSelectedQuickSale(record);
    setDraftImputations([]);
    setProductQuery('');
    setErrorMsg(null);
    setAlerts([]);
  };

  const addProductToImputation = (product: PosCatalogProduct) => {
    setDraftImputations((prev) => [
      ...prev,
      {
        key: `${product.id}-${Date.now()}`,
        producto: product,
        cantidad: 1,
        monto_imputado: Number(product.precio_lista_1) || 0,
      },
    ]);
    setProductQuery('');
  };

  const sumDraft = draftImputations.reduce((acc, d) => acc + (Number(d.monto_imputado) || 0), 0);
  const saldoPendiente = selectedQuickSale?.saldo_pendiente ?? 0;
  const resto = Math.round((saldoPendiente - sumDraft) * 100) / 100;

  const handleMarkLooseSale = async () => {
    if (!selectedQuickSale) return;
    setErrorMsg(null);
    try {
      await reconcileQuickSale.mutateAsync({
        id: selectedQuickSale.id,
        payload: { accion: 'VENTA_SUELTA' },
      });
      setSelectedQuickSale(null);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al cerrar como Venta Suelta');
    }
  };

  const handleConfirmImputations = async () => {
    if (!selectedQuickSale) return;
    setErrorMsg(null);
    if (draftImputations.length === 0) {
      setErrorMsg('Agregá al menos 1 producto para imputar o elegí "Dejar como Venta Suelta".');
      return;
    }
    if (resto < 0) {
      setErrorMsg('El monto imputado excede el saldo pendiente de la venta rápida.');
      return;
    }

    try {
      const res = await reconcileQuickSale.mutateAsync({
        id: selectedQuickSale.id,
        payload: {
          accion: 'VINCULAR_PRODUCTOS',
          imputaciones: draftImputations.map((d) => ({
            producto_id: d.producto.id,
            cantidad: d.cantidad,
            monto_imputado: d.monto_imputado,
          })),
        },
      });
      setAlerts(res.alertas_stock);
      setSelectedQuickSale(null);
      setDraftImputations([]);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al conciliar venta rápida');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="flex max-h-[90vh] w-full max-w-4xl flex-col rounded-xl bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div className="flex items-center gap-2">
            <Zap className="h-5 w-5 text-amber-600" />
            <div>
              <h2 className="text-lg font-bold text-slate-900">
                Historial y Conciliación de Artículos Rápidos (F10)
              </h2>
              <p className="text-xs text-slate-500">
                Imputá en 1..N productos reales para descontar stock o cerralos como Venta Suelta
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {alerts.length > 0 && (
          <div className="mx-6 mt-4 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
            {alerts.map((a, i) => (
              <p key={i}>• {a}</p>
            ))}
          </div>
        )}

        {selectedQuickSale ? (
          <div className="flex-1 space-y-4 overflow-y-auto p-6">
            {errorMsg && (
              <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
                {errorMsg}
              </div>
            )}

            {/* Cabecera con Monto Original y Resto ($0 verde / exceso rojo) */}
            <div className="grid grid-cols-3 gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
              <div>
                <span className="text-xs text-slate-500">Descripción Venta #{selectedQuickSale.venta_id}</span>
                <p className="font-bold text-slate-900">{selectedQuickSale.descripcion_manual}</p>
              </div>
              <div>
                <span className="text-xs text-slate-500">Monto Original / Pendiente</span>
                <p className="text-base font-bold text-slate-900">
                  {formatCurrencyARS(selectedQuickSale.monto_original)} /{' '}
                  {formatCurrencyARS(selectedQuickSale.saldo_pendiente)}
                </p>
              </div>
              <div className="text-right">
                <span className="text-xs text-slate-500">Resto por Imputar</span>
                <p
                  className={`text-lg font-extrabold ${
                    resto === 0
                      ? 'text-emerald-700'
                      : resto < 0
                        ? 'text-rose-600'
                        : 'text-amber-700'
                  }`}
                >
                  {formatCurrencyARS(resto)}
                </p>
              </div>
            </div>

            {/* Buscador rápido de productos para imputar */}
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={productQuery}
                onChange={(e) => setProductQuery(e.target.value)}
                placeholder="Buscar producto del catálogo para imputar (ej. Caramelos, Turrón)..."
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-emerald-500 focus:outline-none"
              />
              {productQuery.trim() && (catalogSearch?.items.length ?? 0) > 0 && (
                <div className="mt-1 rounded-lg border border-slate-200 bg-white shadow-lg">
                  {catalogSearch!.items.map((p) => (
                    <button
                      key={p.id}
                      type="button"
                      onClick={() => addProductToImputation(p)}
                      className="flex w-full items-center justify-between px-4 py-2 text-left text-sm hover:bg-emerald-50"
                    >
                      <span>
                        <strong>{p.nombre}</strong>{' '}
                        <span className="font-mono text-xs text-slate-500">({p.codigo_barras})</span>
                      </span>
                      <span className="inline-flex items-center gap-1 text-xs font-bold text-emerald-700">
                        <Plus className="h-3.5 w-3.5" />
                        {formatCurrencyARS(p.precio_lista_1)}
                      </span>
                    </button>
                  ))}
                </div>
              )}
            </div>

            {/* Tabla 1..N productos a imputar */}
            <div className="rounded-lg border border-slate-200">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                  <tr>
                    <th className="px-4 py-2">Producto</th>
                    <th className="px-4 py-2 text-center">Cantidad a descontar</th>
                    <th className="px-4 py-2 text-right">Monto Imputado ($)</th>
                    <th className="px-4 py-2 text-right">Quitar</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {draftImputations.map((imp) => (
                    <tr key={imp.key}>
                      <td className="px-4 py-2 font-semibold text-slate-900">
                        {imp.producto.nombre}
                      </td>
                      <td className="px-4 py-2 text-center">
                        <input
                          type="number"
                          min="0.01"
                          step="0.01"
                          value={imp.cantidad}
                          onChange={(e) => {
                            const qty = Number(e.target.value) || 0;
                            setDraftImputations((prev) =>
                              prev.map((d) => (d.key === imp.key ? { ...d, cantidad: qty } : d))
                            );
                          }}
                          className="w-20 rounded border border-slate-300 px-2 py-1 text-center"
                        />
                      </td>
                      <td className="px-4 py-2 text-right">
                        <input
                          type="number"
                          min="0.01"
                          step="0.01"
                          value={imp.monto_imputado}
                          onChange={(e) => {
                            const m = Number(e.target.value) || 0;
                            setDraftImputations((prev) =>
                              prev.map((d) =>
                                d.key === imp.key ? { ...d, monto_imputado: m } : d
                              )
                            );
                          }}
                          className="w-28 rounded border border-slate-300 px-2 py-1 text-right font-semibold"
                        />
                      </td>
                      <td className="px-4 py-2 text-right">
                        <button
                          type="button"
                          onClick={() =>
                            setDraftImputations((prev) => prev.filter((d) => d.key !== imp.key))
                          }
                          className="rounded p-1 text-slate-400 hover:text-rose-600"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </td>
                    </tr>
                  ))}
                  {draftImputations.length === 0 && (
                    <tr>
                      <td colSpan={4} className="px-4 py-6 text-center text-xs text-slate-500">
                        Buscá productos arriba para desglosar esta venta rápida o elegí "Dejar como
                        Venta Suelta".
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-200 pt-4">
              <button
                type="button"
                onClick={() => setSelectedQuickSale(null)}
                className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                ← Volver a la bandeja
              </button>

              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  disabled={reconcileQuickSale.isPending}
                  onClick={handleMarkLooseSale}
                  className="rounded-lg border border-slate-300 bg-slate-100 px-4 py-2 text-sm font-semibold text-slate-800 hover:bg-slate-200 disabled:opacity-50"
                >
                  Dejar como Venta Suelta
                </button>
                <button
                  type="button"
                  disabled={reconcileQuickSale.isPending || resto < 0}
                  onClick={handleConfirmImputations}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                >
                  <CheckCircle2 className="h-4 w-4" />
                  Confirmar Conciliación
                </button>
              </div>
            </div>
          </div>
        ) : (
          <>
            <div className="flex items-center justify-between border-b border-slate-200 bg-slate-50 px-6 py-3">
              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => setFilterEstado('EN_ESPERA')}
                  className={`rounded-lg px-3 py-1.5 text-xs font-bold ${
                    filterEstado === 'EN_ESPERA'
                      ? 'bg-amber-600 text-white'
                      : 'bg-white text-slate-600 hover:bg-slate-100'
                  }`}
                >
                  Pendientes
                </button>
                <button
                  type="button"
                  onClick={() => setFilterEstado('TODOS')}
                  className={`rounded-lg px-3 py-1.5 text-xs font-bold ${
                    filterEstado === 'TODOS'
                      ? 'bg-slate-800 text-white'
                      : 'bg-white text-slate-600 hover:bg-slate-100'
                  }`}
                >
                  Todos los estados
                </button>
              </div>
              <span className="text-xs text-slate-500">{items.length} registro(s)</span>
            </div>

            <div className="flex-1 overflow-y-auto">
              {isLoading ? (
                <div className="p-8 text-center text-sm text-slate-500">Cargando bandeja F10...</div>
              ) : (
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                    <tr>
                      <th className="px-4 py-3">Venta / Hora</th>
                      <th className="px-4 py-3">Descripción Manual</th>
                      <th className="px-4 py-3 text-right">Monto Original</th>
                      <th className="px-4 py-3 text-right">Saldo Pendiente</th>
                      <th className="px-4 py-3 text-center">Estado</th>
                      <th className="px-4 py-3 text-right">Acción</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {items.map((item) => {
                      const badge = statusBadge(item.estado);
                      return (
                        <tr key={item.id} className="hover:bg-slate-50/70">
                          <td className="px-4 py-3 text-xs text-slate-600">
                            <span className="font-mono font-bold text-slate-800">
                              #{item.venta_id}
                            </span>{' '}
                            · {new Date(item.fecha_venta).toLocaleString('es-AR')}
                          </td>
                          <td className="px-4 py-3 font-semibold text-slate-900">
                            {item.descripcion_manual}
                          </td>
                          <td className="px-4 py-3 text-right font-medium text-slate-700">
                            {formatCurrencyARS(item.monto_original)}
                          </td>
                          <td className="px-4 py-3 text-right font-bold text-slate-900">
                            {formatCurrencyARS(item.saldo_pendiente)}
                          </td>
                          <td className="px-4 py-3 text-center">
                            <span
                              className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-bold ${badge.cls}`}
                            >
                              {badge.label}
                            </span>
                          </td>
                          <td className="px-4 py-3 text-right">
                            {item.estado === 'EN_ESPERA' ? (
                              <button
                                type="button"
                                onClick={() => startReconcile(item)}
                                className="rounded-lg bg-amber-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-amber-700"
                              >
                                Conciliar
                              </button>
                            ) : (
                              <span className="text-xs text-slate-400">
                                {item.imputaciones.length > 0
                                  ? `${item.imputaciones.length} prod.`
                                  : 'Cerrada'}
                              </span>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                    {items.length === 0 && (
                      <tr>
                        <td colSpan={6} className="px-4 py-10 text-center text-slate-500">
                          No hay artículos rápidos F10 en esta vista.
                        </td>
                      </tr>
                    )}
                  </tbody>
                </table>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
}
