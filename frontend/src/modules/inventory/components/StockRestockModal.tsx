import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowRight,
  Barcode,
  Loader2,
  Minus,
  PackagePlus,
  Plus,
  Trash2,
  X,
} from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import type { SupplierItem } from '../../contacts/types/contacts.types';
import { ProductThumbnail } from '../../pos/components/ProductThumbnail';
import { useRestockProducts } from '../hooks/useInventory';
import { inventoryService } from '../services/inventoryService';
import type { ProductItem, RestockProductsResponse } from '../types/inventory.types';
import { resolveProductMargin } from '../utils/inventoryFilters';

export interface RestockInitialItem {
  product: ProductItem;
  cantidad: number;
}

interface StockRestockRow {
  product: ProductItem;
  cantidadRecibida: number;
  costoUnitario: string;
}

interface StockRestockModalProps {
  suppliers: SupplierItem[];
  initialProveedorId?: number | null;
  initialItems?: RestockInitialItem[];
  onClose: () => void;
  onSuccess?: (result: RestockProductsResponse) => void;
}

const MIN_QUERY_LENGTH = 2;
const SEARCH_DEBOUNCE_MS = 200;

export function StockRestockModal({
  suppliers,
  initialProveedorId = null,
  initialItems = [],
  onClose,
  onSuccess,
}: StockRestockModalProps) {
  const [proveedorId, setProveedorId] = useState<string>(
    initialProveedorId != null ? String(initialProveedorId) : ''
  );
  const [observacion, setObservacion] = useState('');
  const [actualizarPrecios, setActualizarPrecios] = useState(true);
  const [rows, setRows] = useState<StockRestockRow[]>(() =>
    initialItems.map((entry) => ({
      product: entry.product,
      cantidadRecibida: Math.max(1, Math.round(entry.cantidad)),
      costoUnitario: String(entry.product.precio_costo),
    }))
  );

  // Buscador rápido tipo POS
  const [searchInput, setSearchInput] = useState('');
  const debouncedInput = useDebouncedValue(searchInput, SEARCH_DEBOUNCE_MS);
  const debouncedQuery =
    debouncedInput.trim().length >= MIN_QUERY_LENGTH ? debouncedInput.trim() : '';
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const [dropdownListEl, setDropdownListEl] = useState<HTMLUListElement | null>(null);
  const [highlightedIndex, setHighlightedIndex] = useState(-1);
  const [isSearchingExact, setIsSearchingExact] = useState(false);
  const [searchError, setSearchError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const searchInputRef = useRef<HTMLInputElement | null>(null);
  const searchContainerRef = useRef<HTMLDivElement | null>(null);

  const restockMutation = useRestockProducts();

  // Foco automático en el buscador al abrir el modal
  useEffect(() => {
    window.setTimeout(() => {
      searchInputRef.current?.focus();
    }, 50);
  }, []);

  // Cerrar dropdown al hacer clic fuera
  useEffect(() => {
    if (!dropdownOpen) return;
    const handleClickOutside = (e: MouseEvent) => {
      if (
        searchContainerRef.current &&
        !searchContainerRef.current.contains(e.target as Node)
      ) {
        setDropdownOpen(false);
        setHighlightedIndex(-1);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [dropdownOpen]);

  const shouldQuery = debouncedQuery.length >= MIN_QUERY_LENGTH && dropdownOpen;
  const { data: searchData, isFetching: isFetchingSuggestions } = useQuery({
    queryKey: ['inventory', 'restock-search', debouncedQuery],
    queryFn: () =>
      inventoryService.listProducts({
        q: debouncedQuery,
        includeHidden: false,
        page: 0,
        size: 50,
      }),
    enabled: shouldQuery,
  });

  const suggestions = useMemo(() => searchData?.items ?? [], [searchData]);
  const isWaitingSearch =
    dropdownOpen &&
    searchInput.trim().length >= MIN_QUERY_LENGTH &&
    (searchInput.trim() !== debouncedQuery || isFetchingSuggestions);

  const {
    visibleItems: visibleSuggestions,
    hasMore: hasMoreSuggestions,
    sentinelRef: suggestionsSentinelRef,
  } = useLazyLoadList(suggestions, {
    batchSize: 25,
    resetKey: debouncedQuery,
    root: dropdownListEl,
    rootMargin: '80px',
  });

  useEffect(() => {
    setHighlightedIndex(-1);
  }, [debouncedQuery, suggestions.length]);

  const refocusSearch = useCallback(() => {
    window.setTimeout(() => {
      searchInputRef.current?.focus();
    }, 10);
  }, []);

  const addOrIncrementProduct = useCallback(
    (product: ProductItem) => {
      setSearchError(null);
      setSubmitError(null);
      setRows((prev) => {
        const existingIndex = prev.findIndex((r) => r.product.id === product.id);
        if (existingIndex >= 0) {
          return prev.map((row, idx) =>
            idx === existingIndex
              ? { ...row, cantidadRecibida: row.cantidadRecibida + 1 }
              : row
          );
        }
        return [
          ...prev,
          {
            product,
            cantidadRecibida: 1,
            costoUnitario: String(product.precio_costo),
          },
        ];
      });
      setSearchInput('');
      setDropdownOpen(false);
      setHighlightedIndex(-1);
      refocusSearch();
    },
    [refocusSearch]
  );

  const handleSearchSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSearchError(null);

    if (dropdownOpen && highlightedIndex >= 0 && visibleSuggestions[highlightedIndex]) {
      addOrIncrementProduct(visibleSuggestions[highlightedIndex]);
      return;
    }

    const code = searchInput.trim();
    if (!code) return;

    const exactInCache = suggestions.find(
      (p) => p.codigo_barras.toLowerCase() === code.toLowerCase()
    );
    if (exactInCache) {
      addOrIncrementProduct(exactInCache);
      return;
    }

    setIsSearchingExact(true);
    try {
      const res = await inventoryService.listProducts({
        q: code,
        includeHidden: false,
        page: 0,
        size: 20,
      });
      const exact = res.items.find(
        (p) => p.codigo_barras.toLowerCase() === code.toLowerCase()
      );
      if (exact) {
        addOrIncrementProduct(exact);
      } else if (res.items.length === 1) {
        addOrIncrementProduct(res.items[0]);
      } else if (res.items.length > 1) {
        setDropdownOpen(true);
        setHighlightedIndex(0);
      } else {
        setSearchError(`No se encontró ningún producto activo para "${code}".`);
      }
    } catch (err) {
      setSearchError(err instanceof Error ? err.message : 'Error al buscar el producto');
    } finally {
      setIsSearchingExact(false);
    }
  };

  const handleSearchKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Escape') {
      if (dropdownOpen) {
        e.preventDefault();
        setDropdownOpen(false);
        setHighlightedIndex(-1);
      }
      return;
    }
    if (e.key === 'ArrowDown') {
      if (visibleSuggestions.length === 0) return;
      e.preventDefault();
      if (!dropdownOpen) setDropdownOpen(true);
      setHighlightedIndex((prev) => (prev + 1 < visibleSuggestions.length ? prev + 1 : 0));
      return;
    }
    if (e.key === 'ArrowUp') {
      if (!dropdownOpen || visibleSuggestions.length === 0) return;
      e.preventDefault();
      setHighlightedIndex((prev) => (prev > 0 ? prev - 1 : visibleSuggestions.length - 1));
    }
  };

  const updateRowQuantity = (productId: number, nextQty: number) => {
    const safeInt = Number.isFinite(nextQty) ? Math.max(1, Math.floor(nextQty)) : 1;
    setRows((prev) =>
      prev.map((row) =>
        row.product.id === productId ? { ...row, cantidadRecibida: safeInt } : row
      )
    );
  };

  const updateRowCost = (productId: number, rawCost: string) => {
    setRows((prev) =>
      prev.map((row) =>
        row.product.id === productId ? { ...row, costoUnitario: rawCost } : row
      )
    );
  };

  const removeRow = (productId: number) => {
    setRows((prev) => prev.filter((row) => row.product.id !== productId));
  };

  const parseCost = (raw: string, fallback: number): number => {
    const parsed = Number(raw.replace(',', '.'));
    return Number.isFinite(parsed) && parsed >= 0 ? parsed : fallback;
  };

  const totals = useMemo(() => {
    let totalUnits = 0;
    let totalCost = 0;
    for (const row of rows) {
      const unitCost = parseCost(row.costoUnitario, row.product.precio_costo);
      totalUnits += row.cantidadRecibida;
      totalCost += row.cantidadRecibida * unitCost;
    }
    return { totalUnits, totalCost };
  }, [rows]);

  const handleConfirm = async () => {
    setSubmitError(null);
    if (rows.length === 0) {
      setSubmitError('Agregá al menos un producto para registrar el ingreso.');
      return;
    }

    const itemsPayload = [];
    for (const row of rows) {
      const parsedCost = Number(row.costoUnitario.replace(',', '.'));
      if (!Number.isFinite(parsedCost) || parsedCost < 0) {
        setSubmitError(`El costo unitario de "${row.product.nombre}" debe ser un número mayor o igual a 0.`);
        return;
      }
      const costChanged = Math.abs(parsedCost - row.product.precio_costo) > 0.0001;
      itemsPayload.push({
        productoId: row.product.id,
        cantidadRecibida: row.cantidadRecibida,
        nuevoPrecioCosto: costChanged ? parsedCost : undefined,
        actualizarPrecios,
      });
    }

    try {
      const res = await restockMutation.mutateAsync({
        proveedorId: proveedorId ? Number(proveedorId) : null,
        observacion: observacion.trim() || undefined,
        items: itemsPayload,
      });
      onSuccess?.(res);
      onClose();
    } catch (err) {
      setSubmitError(
        err instanceof Error ? err.message : 'No se pudo registrar el ingreso de mercadería.'
      );
    }
  };

  const showDropdown = dropdownOpen && searchInput.trim().length >= MIN_QUERY_LENGTH;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-5xl flex-col overflow-hidden rounded-2xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-emerald-100 text-emerald-700">
              <PackagePlus className="h-5 w-5" />
            </div>
            <div className="min-w-0">
              <h2 className="truncate text-lg font-bold text-slate-900">
                Ingreso Rápido de Mercadería
              </h2>
              <p className="text-xs text-slate-500">
                Escaneá códigos de barras o buscá productos para sumar stock y actualizar costos en una sola operación.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar modal"
            className="shrink-0 rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Body */}
        <div className="min-h-0 flex-1 space-y-4 overflow-y-auto px-4 py-4 sm:px-6">
          {/* Datos opcionales del remito */}
          <div className="grid grid-cols-1 gap-3 rounded-xl border border-slate-200 bg-slate-50/70 p-3.5 sm:grid-cols-2 md:grid-cols-3">
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-600">
                Proveedor (opcional)
              </label>
              <select
                value={proveedorId}
                onChange={(e) => setProveedorId(e.target.value)}
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-800 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
              >
                <option value="">Sin proveedor específico</option>
                {suppliers.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.nombre}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-600">
                Observación / Nro. Remito (opcional)
              </label>
              <input
                type="text"
                maxLength={100}
                value={observacion}
                onChange={(e) => setObservacion(e.target.value)}
                placeholder="Ej: Remito #1234"
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-800 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
              />
            </div>

            <div className="flex items-end">
              <label className="flex w-full cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50">
                <input
                  type="checkbox"
                  checked={actualizarPrecios}
                  onChange={(e) => setActualizarPrecios(e.target.checked)}
                  className="h-4 w-4 rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
                />
                <span>Recalcular precios de venta si cambia el costo</span>
              </label>
            </div>
          </div>

          {/* Buscador rápido tipo POS */}
          <div ref={searchContainerRef} className="relative">
            <form onSubmit={(e) => void handleSearchSubmit(e)} className="flex gap-2">
              <div className="relative flex-1">
                <Barcode className="pointer-events-none absolute left-3 top-2.5 h-5 w-5 text-slate-400" />
                <input
                  ref={searchInputRef}
                  type="text"
                  value={searchInput}
                  onChange={(e) => {
                    const next = e.target.value;
                    setSearchInput(next);
                    setSearchError(null);
                    setDropdownOpen(next.trim().length >= MIN_QUERY_LENGTH);
                  }}
                  onFocus={() => {
                    if (searchInput.trim().length >= MIN_QUERY_LENGTH) {
                      setDropdownOpen(true);
                    }
                  }}
                  onKeyDown={handleSearchKeyDown}
                  placeholder="Escanear código EAN + Enter o escribir nombre del producto..."
                  autoComplete="off"
                  className="w-full rounded-lg border border-slate-300 py-2 pl-10 pr-9 text-sm font-medium focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                />
                {(isWaitingSearch || isSearchingExact) && (
                  <Loader2 className="pointer-events-none absolute right-3 top-2.5 h-4 w-4 animate-spin text-slate-400" />
                )}
              </div>
              <button
                type="submit"
                disabled={isSearchingExact}
                className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-bold text-white hover:bg-slate-800 disabled:opacity-60"
              >
                Agregar
              </button>
            </form>

            {searchError && (
              <p className="mt-1.5 text-xs font-medium text-rose-600">{searchError}</p>
            )}

            {showDropdown && (
              <div className="absolute left-0 right-0 z-30 mt-1 overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xl">
                {isWaitingSearch && suggestions.length === 0 ? (
                  <ul className="divide-y divide-slate-100 py-1" aria-label="Buscando productos">
                    {Array.from({ length: 5 }).map((_, i) => (
                      <li
                        key={i}
                        className="flex animate-pulse items-center justify-between gap-3 px-4 py-2.5"
                      >
                        <div className="flex min-w-0 items-center gap-3">
                          <div className="h-9 w-9 shrink-0 rounded-lg bg-slate-200" />
                          <div className="space-y-1.5">
                            <div className="h-3.5 w-44 rounded bg-slate-200" />
                            <div className="h-3 w-28 rounded bg-slate-100" />
                          </div>
                        </div>
                        <div className="flex shrink-0 items-center gap-2">
                          <div className="h-5 w-16 rounded-full bg-slate-100" />
                          <div className="h-4 w-20 rounded bg-slate-200" />
                        </div>
                      </li>
                    ))}
                  </ul>
                ) : suggestions.length === 0 ? (
                  <div className="px-4 py-3 text-xs text-slate-500">
                    Sin coincidencias para "{searchInput.trim()}".
                  </div>
                ) : (
                  <ul
                    ref={setDropdownListEl}
                    className="max-h-64 divide-y divide-slate-100 overflow-y-auto"
                  >
                    {visibleSuggestions.map((item, idx) => (
                      <li
                        key={item.id}
                        onMouseEnter={() => setHighlightedIndex(idx)}
                        onMouseDown={(e) => {
                          e.preventDefault();
                          addOrIncrementProduct(item);
                        }}
                        className={`flex cursor-pointer items-center justify-between gap-3 px-4 py-2 text-left transition-colors ${
                          idx === highlightedIndex ? 'bg-emerald-50' : 'hover:bg-slate-50'
                        }`}
                      >
                        <div className="flex min-w-0 items-center gap-3">
                          <ProductThumbnail
                            src={item.imagen_url}
                            alt={item.nombre}
                            className="h-9 w-9"
                            iconClassName="h-4 w-4"
                          />
                          <div className="min-w-0">
                            <p className="truncate text-sm font-semibold text-slate-900">
                              {item.nombre}
                            </p>
                            <p className="font-mono text-xs text-slate-500">
                              {item.codigo_barras}
                            </p>
                          </div>
                        </div>
                        <div className="flex shrink-0 items-center gap-3 text-xs">
                          <span className="rounded-full bg-slate-100 px-2 py-0.5 font-medium text-slate-600">
                            Stock: {item.stock_actual}
                          </span>
                          <span className="font-semibold text-slate-800">
                            Costo: {formatCurrencyARS(item.precio_costo)}
                          </span>
                        </div>
                      </li>
                    ))}
                    {hasMoreSuggestions && (
                      <li
                        ref={suggestionsSentinelRef}
                        className="flex items-center justify-center gap-1.5 px-4 py-2 text-xs text-slate-500"
                      >
                        <Loader2 className="h-3.5 w-3.5 animate-spin text-emerald-600" />
                        Cargando más... ({visibleSuggestions.length} de {suggestions.length})
                      </li>
                    )}
                  </ul>
                )}
              </div>
            )}
          </div>

          {/* Tabla de ítems a ingresar */}
          <div className="overflow-hidden rounded-xl border border-slate-200">
            {rows.length === 0 ? (
              <div className="flex flex-col items-center justify-center px-6 py-10 text-center">
                <PackagePlus className="h-8 w-8 text-slate-300" />
                <p className="mt-2 text-sm font-medium text-slate-600">
                  Todavía no agregaste productos a este ingreso.
                </p>
                <p className="mt-0.5 text-xs text-slate-400">
                  Escaneá un código de barras o buscalo por nombre arriba. Si lo escaneás dos veces, suma +1 automáticamente.
                </p>
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
                    <tr>
                      <th className="p-3">Producto</th>
                      <th className="p-3">Stock</th>
                      <th className="p-3">Cantidad recibida</th>
                      <th className="p-3">Costo unitario ($)</th>
                      <th className="p-3 text-right">Subtotal</th>
                      <th className="p-3 text-right">Quitar</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {rows.map((row) => {
                      const currentCost = row.product.precio_costo;
                      const parsedCost = parseCost(row.costoUnitario, currentCost);
                      const costChanged = Math.abs(parsedCost - currentCost) > 0.0001;
                      const margin = resolveProductMargin(row.product);
                      const previewLista1 =
                        costChanged && actualizarPrecios && margin !== null
                          ? Math.round(parsedCost * (1 + margin / 100) * 100) / 100
                          : null;
                      const resultingStock = row.product.stock_actual + row.cantidadRecibida;
                      const lineSubtotal = row.cantidadRecibida * parsedCost;

                      return (
                        <tr key={row.product.id} className="hover:bg-slate-50/70">
                          <td className="p-3">
                            <div className="flex items-center gap-2.5">
                              <ProductThumbnail
                                src={row.product.imagen_url}
                                alt={row.product.nombre}
                                className="h-9 w-9"
                                iconClassName="h-4 w-4"
                              />
                              <div className="min-w-0">
                                <p className="max-w-[220px] truncate font-semibold text-slate-900">
                                  {row.product.nombre}
                                </p>
                                <p className="font-mono text-xs text-slate-500">
                                  {row.product.codigo_barras}
                                </p>
                              </div>
                            </div>
                          </td>

                          <td className="whitespace-nowrap p-3">
                            <div className="inline-flex items-center gap-1.5 text-xs font-semibold">
                              <span className="text-slate-500">{row.product.stock_actual}</span>
                              <ArrowRight className="h-3.5 w-3.5 text-slate-400" />
                              <span className="rounded-md bg-emerald-50 px-2 py-0.5 text-emerald-700">
                                {resultingStock}
                              </span>
                            </div>
                          </td>

                          <td className="p-3">
                            <div className="inline-flex items-center rounded-lg border border-slate-300 bg-white">
                              <button
                                type="button"
                                onClick={() =>
                                  updateRowQuantity(row.product.id, row.cantidadRecibida - 1)
                                }
                                disabled={row.cantidadRecibida <= 1}
                                aria-label="Restar 1 unidad"
                                className="px-2 py-1.5 text-slate-600 hover:bg-slate-100 disabled:opacity-40"
                              >
                                <Minus className="h-3.5 w-3.5" />
                              </button>
                              <input
                                type="number"
                                step={1}
                                min={1}
                                value={row.cantidadRecibida}
                                onChange={(e) =>
                                  updateRowQuantity(row.product.id, Number(e.target.value))
                                }
                                className="w-16 border-x border-slate-200 py-1 text-center text-sm font-bold text-slate-900 focus:outline-none"
                              />
                              <button
                                type="button"
                                onClick={() =>
                                  updateRowQuantity(row.product.id, row.cantidadRecibida + 1)
                                }
                                aria-label="Sumar 1 unidad"
                                className="px-2 py-1.5 text-slate-600 hover:bg-slate-100"
                              >
                                <Plus className="h-3.5 w-3.5" />
                              </button>
                            </div>
                          </td>

                          <td className="p-3">
                            <div className="space-y-1">
                              <div className="flex items-center gap-1.5">
                                <input
                                  type="number"
                                  step="0.01"
                                  min="0"
                                  value={row.costoUnitario}
                                  onChange={(e) => updateRowCost(row.product.id, e.target.value)}
                                  className={`w-28 rounded-lg border px-2.5 py-1 text-sm font-semibold focus:outline-none focus:ring-1 ${
                                    costChanged
                                      ? 'border-amber-400 bg-amber-50/50 text-amber-900 focus:border-amber-500 focus:ring-amber-500'
                                      : 'border-slate-300 bg-white text-slate-900 focus:border-emerald-500 focus:ring-emerald-500'
                                  }`}
                                />
                                {costChanged && (
                                  <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-bold text-amber-800">
                                    Costo actualizado
                                  </span>
                                )}
                              </div>
                              {costChanged && (
                                <p className="text-xs text-slate-600">
                                  {previewLista1 !== null ? (
                                    <>
                                      Nueva Lista 1:{' '}
                                      <span className="font-bold text-emerald-700">
                                        {formatCurrencyARS(previewLista1)}
                                      </span>
                                    </>
                                  ) : !actualizarPrecios ? (
                                    <span className="text-slate-500">
                                      Lista 1 sin cambios ({formatCurrencyARS(row.product.precio_lista_1)})
                                    </span>
                                  ) : null}
                                </p>
                              )}
                            </div>
                          </td>

                          <td className="whitespace-nowrap p-3 text-right text-base font-bold tabular-nums text-slate-900">
                            {formatCurrencyARS(lineSubtotal)}
                          </td>

                          <td className="p-3 text-right">
                            <button
                              type="button"
                              onClick={() => removeRow(row.product.id)}
                              title="Quitar fila"
                              className="rounded-md p-1.5 text-rose-600 hover:bg-rose-50"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {submitError && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-2.5 text-xs font-medium text-rose-700">
              {submitError}
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="flex shrink-0 flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-4 py-3 sm:gap-4 sm:px-6 sm:py-4">
          <div className="flex flex-wrap items-center gap-6">
            <div>
              <span className="block text-xs font-medium uppercase text-slate-500">
                Total unidades
              </span>
              <span className="text-xl font-bold tabular-nums text-slate-900">{totals.totalUnits} u.</span>
            </div>
            <div>
              <span className="block text-xs font-medium uppercase text-slate-500">
                Costo total del ingreso
              </span>
              <span className="text-xl font-bold tabular-nums text-emerald-700">
                {formatCurrencyARS(totals.totalCost)}
              </span>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100"
            >
              Cancelar
            </button>
            <button
              type="button"
              disabled={rows.length === 0 || restockMutation.isPending}
              onClick={() => void handleConfirm()}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-bold text-white hover:bg-emerald-700 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {restockMutation.isPending && <Loader2 className="h-4 w-4 animate-spin" />}
              Confirmar Ingreso
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
