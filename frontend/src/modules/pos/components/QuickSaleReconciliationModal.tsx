import { useState } from 'react';
import { CheckCircle2, Loader2, Minus, Plus, Search, Trash2, X, Zap } from 'lucide-react';
import { LazyLoadFooter } from '../../../shared/components/LazyLoadFooter';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { usePosMutations, usePosProductSearch, useQuickSalesQuery } from '../hooks/usePos';
import type {
  PosCatalogProduct,
  QuickSalePaymentMethodRecord,
  QuickSalePendingRecord,
} from '../types/pos.types';
import { ProductThumbnail } from './ProductThumbnail';

interface QuickSaleReconciliationModalProps {
  isOpen: boolean;
  onClose: () => void;
}

interface DraftImputation {
  key: string;
  producto: PosCatalogProduct;
  cantidad: number;
  precio_unitario: number;
}

function calcLineSubtotal(precioUnitario: number, cantidad: number): number {
  const safePrice = Number.isFinite(precioUnitario) && precioUnitario > 0 ? precioUnitario : 0;
  const safeQty = Number.isFinite(cantidad) && cantidad > 0 ? Math.trunc(cantidad) : 0;
  return Math.round(safePrice * safeQty * 100) / 100;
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

function paymentMethodBadgeClass(codigo: string): string {
  switch (codigo.toUpperCase()) {
    case 'EFECTIVO':
      return 'bg-emerald-100 text-emerald-800 border-emerald-200';
    case 'TRANSFERENCIA':
      return 'bg-sky-100 text-sky-800 border-sky-200';
    case 'DEBITO':
    case 'CREDITO':
      return 'bg-indigo-100 text-indigo-800 border-indigo-200';
    case 'FIADO':
    case 'ABONO':
      return 'bg-amber-100 text-amber-800 border-amber-200';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

function PaymentMethodBadges({
  mediosPago,
  align = 'left',
}: {
  mediosPago?: QuickSalePaymentMethodRecord[];
  align?: 'left' | 'right';
}) {
  const list = mediosPago ?? [];
  const alignClass = align === 'right' ? 'justify-end' : 'justify-start';
  if (list.length === 0) {
    return (
      <div className={`mt-1 flex flex-wrap gap-1 ${alignClass}`}>
        <span className="inline-flex rounded-full border border-slate-200 bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-500">
          Sin dato
        </span>
      </div>
    );
  }
  const isCombined = list.length > 1;
  return (
    <div className={`mt-1 flex flex-wrap gap-1 ${alignClass}`}>
      {list.map((p, idx) => (
        <span
          key={`${p.codigo}-${idx}`}
          className={`inline-flex items-center rounded-full border px-2 py-0.5 text-xs font-bold ${paymentMethodBadgeClass(
            p.codigo
          )}`}
        >
          {isCombined ? `${p.metodo} (${formatCurrencyARS(p.monto)})` : p.metodo}
        </span>
      ))}
    </div>
  );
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
  const debouncedProductQuery = useDebouncedValue(productQuery, 200);
  const [dropdownEl, setDropdownEl] = useState<HTMLDivElement | null>(null);
  const [listScrollEl, setListScrollEl] = useState<HTMLDivElement | null>(null);
  const [draftImputations, setDraftImputations] = useState<DraftImputation[]>([]);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [alerts, setAlerts] = useState<string[]>([]);

  const trimmedProductQuery = debouncedProductQuery.trim();
  const { data: catalogSearch, isFetching: isFetchingProducts } = usePosProductSearch(
    { q: trimmedProductQuery, page: 0, size: 50 },
    isOpen && Boolean(selectedQuickSale) && trimmedProductQuery.length > 0
  );
  const productSuggestions = catalogSearch?.items ?? [];
  const isWaitingProductSearch =
    productQuery.trim().length > 0 &&
    (productQuery.trim() !== trimmedProductQuery || isFetchingProducts);

  const {
    visibleItems: visibleProductSuggestions,
    hasMore: hasMoreProducts,
    sentinelRef: productsSentinelRef,
  } = useLazyLoadList(productSuggestions, {
    batchSize: 25,
    resetKey: trimmedProductQuery,
    root: dropdownEl,
    rootMargin: '80px',
  });

  const {
    visibleItems: visibleQuickSales,
    visibleCount: visibleQuickSalesCount,
    totalCount: totalQuickSalesCount,
    hasMore: hasMoreQuickSales,
    sentinelRef: quickSalesSentinelRef,
    loadMore: loadMoreQuickSales,
  } = useLazyLoadList(items, {
    batchSize: 25,
    resetKey: filterEstado,
    root: listScrollEl,
    rootMargin: '160px',
  });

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
    setErrorMsg(null);
    setDraftImputations((prev) => {
      const existingIdx = prev.findIndex((d) => d.producto.id === product.id);
      if (existingIdx >= 0) {
        const next = [...prev];
        next[existingIdx] = {
          ...next[existingIdx],
          cantidad: next[existingIdx].cantidad + 1,
        };
        return next;
      }
      return [
        ...prev,
        {
          key: `${product.id}-${Date.now()}`,
          producto: product,
          cantidad: 1,
          precio_unitario: Number(product.precio_lista_1) || 0,
        },
      ];
    });
    setProductQuery('');
  };

  const updateLineQuantity = (key: string, nextQty: number) => {
    const safeQty = Math.max(1, Math.trunc(nextQty));
    setDraftImputations((prev) =>
      prev.map((d) => (d.key === key ? { ...d, cantidad: safeQty } : d))
    );
  };

  const updateLineUnitPrice = (key: string, nextPrice: number) => {
    const safePrice = Number.isFinite(nextPrice) && nextPrice >= 0 ? nextPrice : 0;
    setDraftImputations((prev) =>
      prev.map((d) => (d.key === key ? { ...d, precio_unitario: safePrice } : d))
    );
  };

  const sumDraft =
    Math.round(
      draftImputations.reduce(
        (acc, d) => acc + calcLineSubtotal(d.precio_unitario, d.cantidad),
        0
      ) * 100
    ) / 100;
  const saldoPendiente = Number(selectedQuickSale?.saldo_pendiente ?? 0);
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

    const hasInvalidLine = draftImputations.some(
      (d) => d.cantidad < 1 || calcLineSubtotal(d.precio_unitario, d.cantidad) <= 0
    );
    if (hasInvalidLine) {
      setErrorMsg('Cada producto imputado debe tener cantidad entera ≥ 1 y precio unitario > $0.');
      return;
    }

    if (resto < 0) {
      setErrorMsg('El total imputado excede el saldo pendiente de la venta rápida.');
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
            monto_imputado: calcLineSubtotal(d.precio_unitario, d.cantidad),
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
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-4xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Zap className="h-5 w-5 shrink-0 text-amber-600" />
            <div className="min-w-0">
              <h2 className="truncate text-lg font-bold text-slate-900">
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
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {alerts.length > 0 && (
          <div className="mx-4 mt-3 shrink-0 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900 sm:mx-6">
            {alerts.map((a, i) => (
              <p key={i}>• {a}</p>
            ))}
          </div>
        )}

        {selectedQuickSale ? (
          <div className="flex min-h-0 flex-1 flex-col overflow-hidden">
            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
            {errorMsg && (
              <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
                {errorMsg}
              </div>
            )}

            {/* Cabecera con Monto Original, Total Imputado y Resto en vivo */}
            <div className="grid grid-cols-1 gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4 sm:grid-cols-4">
              <div>
                <span className="text-xs text-slate-500">
                  Venta #{selectedQuickSale.venta_id}
                </span>
                <p className="font-bold text-slate-900">{selectedQuickSale.descripcion_manual}</p>
              </div>
              <div>
                <span className="text-xs text-slate-500">Original / Pendiente</span>
                <p className="text-sm font-bold text-slate-900">
                  {formatCurrencyARS(selectedQuickSale.monto_original)} /{' '}
                  {formatCurrencyARS(saldoPendiente)}
                </p>
                <div className="mt-1">
                  <span className="block text-xs font-semibold uppercase tracking-wide text-slate-400">
                    Medio de pago
                  </span>
                  <PaymentMethodBadges mediosPago={selectedQuickSale.medios_pago} />
                </div>
              </div>
              <div>
                <span className="text-xs text-slate-500">Imputando Ahora</span>
                <p className="text-base font-extrabold text-slate-900">
                  {formatCurrencyARS(sumDraft)}
                </p>
              </div>
              <div className="sm:text-right">
                <span className="text-xs text-slate-500">Brecha Pendiente</span>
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
                <span className="text-xs font-medium text-slate-500">
                  {resto === 0
                    ? 'Conciliación completa'
                    : resto < 0
                      ? 'Excede el pendiente'
                      : 'Quedará en espera'}
                </span>
              </div>
            </div>

            {/* Buscador rápido de productos para imputar */}
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={productQuery}
                onChange={(e) => setProductQuery(e.target.value)}
                placeholder="Buscar producto del catálogo para imputar (ej. Agua, Doritos, 779...)..."
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-9 text-sm focus:border-emerald-500 focus:outline-none"
              />
              {isWaitingProductSearch && (
                <Loader2 className="pointer-events-none absolute right-3 top-2.5 h-4 w-4 animate-spin text-slate-400" />
              )}
              {productQuery.trim() && (
                <div
                  ref={setDropdownEl}
                  className="mt-1 max-h-60 overflow-y-auto rounded-lg border border-slate-200 bg-white shadow-lg"
                >
                  {isWaitingProductSearch && productSuggestions.length === 0 ? (
                    <div className="divide-y divide-slate-100 py-1" aria-label="Buscando productos">
                      {Array.from({ length: 4 }).map((_, i) => (
                        <div
                          key={i}
                          className="flex animate-pulse items-center justify-between gap-3 px-4 py-2.5"
                        >
                          <div className="flex min-w-0 items-center gap-2.5">
                            <div className="h-9 w-9 shrink-0 rounded-lg bg-slate-200" />
                            <div className="space-y-1.5">
                              <div className="h-3.5 w-40 rounded bg-slate-200" />
                              <div className="h-3 w-28 rounded bg-slate-100" />
                            </div>
                          </div>
                          <div className="h-4 w-16 rounded bg-slate-200" />
                        </div>
                      ))}
                    </div>
                  ) : productSuggestions.length === 0 ? (
                    <div className="px-4 py-3 text-xs text-slate-500">
                      Sin coincidencias para "{productQuery.trim()}".
                    </div>
                  ) : (
                    <>
                      {visibleProductSuggestions.map((p) => (
                        <button
                          key={p.id}
                          type="button"
                          onClick={() => addProductToImputation(p)}
                          className="flex w-full items-center justify-between gap-3 px-4 py-2 text-left text-sm hover:bg-emerald-50"
                        >
                          <span className="flex min-w-0 items-center gap-2.5">
                            <ProductThumbnail
                              src={p.imagen_url}
                              alt={p.nombre}
                              className="h-9 w-9"
                              iconClassName="h-4 w-4"
                            />
                            <span className="min-w-0">
                              <strong className="block truncate text-slate-900">{p.nombre}</strong>
                              <span className="font-mono text-xs text-slate-500">
                                {p.codigo_barras} · Stock: {p.stock_actual}
                              </span>
                            </span>
                          </span>
                          <span className="inline-flex shrink-0 items-center gap-1 text-xs font-bold text-emerald-700">
                            <Plus className="h-3.5 w-3.5" />
                            {formatCurrencyARS(p.precio_lista_1)}
                          </span>
                        </button>
                      ))}
                      {hasMoreProducts && (
                        <div
                          ref={productsSentinelRef}
                          className="flex items-center justify-center gap-1.5 border-t border-slate-100 px-4 py-2 text-xs text-slate-500"
                        >
                          <Loader2 className="h-3.5 w-3.5 animate-spin text-emerald-600" />
                          Cargando más... ({visibleProductSuggestions.length} de{' '}
                          {productSuggestions.length})
                        </div>
                      )}
                    </>
                  )}
                </div>
              )}
            </div>

            {/* Tabla 1..N productos a imputar (mismo funcionamiento que el carrito POS) */}
            <div className="overflow-x-auto rounded-lg border border-slate-200">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                  <tr>
                    <th className="px-4 py-2">Producto</th>
                    <th className="px-4 py-2 text-center">Cantidad</th>
                    <th className="px-4 py-2 text-right">P. Unitario ($)</th>
                    <th className="px-4 py-2 text-right">Subtotal</th>
                    <th className="px-4 py-2 text-right">Quitar</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {draftImputations.map((imp) => {
                    const lineSubtotal = calcLineSubtotal(imp.precio_unitario, imp.cantidad);
                    return (
                      <tr key={imp.key}>
                        <td className="px-4 py-2">
                          <div className="flex items-center gap-2.5">
                            <ProductThumbnail
                              src={imp.producto.imagen_url}
                              alt={imp.producto.nombre}
                              className="h-9 w-9"
                              iconClassName="h-4 w-4"
                            />
                            <div className="min-w-0">
                              <p className="font-semibold text-slate-900">{imp.producto.nombre}</p>
                              <p className="font-mono text-xs text-slate-500">
                                {imp.producto.codigo_barras}
                              </p>
                            </div>
                          </div>
                        </td>
                        <td className="px-4 py-2">
                          <div className="flex items-center justify-center gap-1">
                            <button
                              type="button"
                              disabled={imp.cantidad <= 1}
                              onClick={() => updateLineQuantity(imp.key, imp.cantidad - 1)}
                              className="rounded border border-slate-300 p-1 text-slate-600 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
                            >
                              <Minus className="h-3 w-3" />
                            </button>
                            <input
                              type="number"
                              min={1}
                              step={1}
                              value={imp.cantidad}
                              onChange={(e) => {
                                const parsed = parseInt(e.target.value, 10);
                                if (Number.isFinite(parsed) && parsed >= 1) {
                                  updateLineQuantity(imp.key, parsed);
                                }
                              }}
                              className="w-16 rounded border border-slate-300 px-2 py-1 text-center font-semibold"
                            />
                            <button
                              type="button"
                              onClick={() => updateLineQuantity(imp.key, imp.cantidad + 1)}
                              className="rounded border border-slate-300 p-1 text-slate-600 hover:bg-slate-100"
                            >
                              <Plus className="h-3 w-3" />
                            </button>
                          </div>
                        </td>
                        <td className="px-4 py-2 text-right">
                          <input
                            type="number"
                            min={1}
                            step={1}
                            value={imp.precio_unitario}
                            onChange={(e) => {
                              const parsed = parseFloat(e.target.value);
                              if (Number.isFinite(parsed) && parsed >= 0) {
                                updateLineUnitPrice(imp.key, parsed);
                              }
                            }}
                            className="w-24 rounded border border-slate-300 px-2 py-1 text-right font-semibold"
                          />
                        </td>
                        <td className="px-4 py-2 text-right font-bold text-slate-900">
                          {formatCurrencyARS(lineSubtotal)}
                        </td>
                        <td className="px-4 py-2 text-right">
                          <button
                            type="button"
                            onClick={() =>
                              setDraftImputations((prev) => prev.filter((d) => d.key !== imp.key))
                            }
                            className="rounded p-1 text-slate-400 hover:text-rose-600"
                            title="Quitar producto"
                          >
                            <Trash2 className="h-4 w-4" />
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                  {draftImputations.length === 0 && (
                    <tr>
                      <td colSpan={5} className="px-4 py-6 text-center text-xs text-slate-500">
                        Buscá productos arriba para desglosar esta venta rápida o elegí "Dejar como
                        Venta Suelta".
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>

            </div>

            <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-t border-slate-200 bg-slate-50 px-4 py-3 sm:px-6">
              <button
                type="button"
                onClick={() => setSelectedQuickSale(null)}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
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
                  disabled={
                    reconcileQuickSale.isPending || draftImputations.length === 0 || resto < 0
                  }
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
            <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-b border-slate-200 bg-slate-50 px-4 py-3 sm:px-6">
              <div className="flex flex-wrap gap-2">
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

            <div ref={setListScrollEl} className="min-h-0 flex-1 overflow-auto">
              {isLoading ? (
                <div className="p-8 text-center text-sm text-slate-500">Cargando bandeja F10...</div>
              ) : (
                <>
                  <table className="min-w-full divide-y divide-slate-200 text-sm">
                    <thead className="sticky top-0 z-10 bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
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
                      {visibleQuickSales.map((item) => {
                        const badge = statusBadge(item.estado);
                        return (
                          <tr key={item.id} className="hover:bg-slate-50/70">
                            <td className="px-4 py-3 text-sm text-slate-600">
                              <span className="font-mono font-bold text-slate-800">
                                #{item.venta_id}
                              </span>{' '}
                              · {new Date(item.fecha_venta).toLocaleString('es-AR')}
                            </td>
                            <td className="px-4 py-3 text-sm font-semibold text-slate-900">
                              {item.descripcion_manual}
                            </td>
                            <td className="px-4 py-3 text-right text-base font-medium tabular-nums text-slate-700">
                              <div>{formatCurrencyARS(item.monto_original)}</div>
                              <PaymentMethodBadges mediosPago={item.medios_pago} align="right" />
                            </td>
                            <td className="px-4 py-3 text-right text-base font-bold tabular-nums text-slate-900">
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
                  <LazyLoadFooter
                    visibleCount={visibleQuickSalesCount}
                    totalCount={totalQuickSalesCount}
                    hasMore={hasMoreQuickSales}
                    sentinelRef={quickSalesSentinelRef}
                    onLoadMore={loadMoreQuickSales}
                    itemLabel="registros F10"
                  />
                </>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
}
