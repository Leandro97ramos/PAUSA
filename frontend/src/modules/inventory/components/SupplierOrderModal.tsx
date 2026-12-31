import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Barcode,
  Check,
  ClipboardList,
  Copy,
  Loader2,
  Minus,
  Phone,
  Plus,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { WhatsAppButton } from '../../contacts/components/WhatsAppButton';
import type { SupplierItem } from '../../contacts/types/contacts.types';
import { ProductThumbnail } from '../../pos/components/ProductThumbnail';
import { useInventoryList } from '../hooks/useInventory';
import { inventoryService } from '../services/inventoryService';
import type { ProductItem } from '../types/inventory.types';
import { isCriticalStock, isOutOfStock } from '../utils/inventoryFilters';

interface SupplierOrderModalProps {
  suppliers: SupplierItem[];
  onClose: () => void;
}

interface OrderRow {
  product: ProductItem;
  qty: number;
}

const MIN_QUERY_LENGTH = 2;
const SEARCH_DEBOUNCE_MS = 200;

function computeDefaultSuggestedQty(item: ProductItem): number {
  return item.stock_ideal > item.stock_actual
    ? Math.max(1, Math.ceil(item.stock_ideal - item.stock_actual))
    : 1;
}

function buildOrderMessage(
  supplierName: string | null,
  rows: OrderRow[]
): string {
  const header = supplierName
    ? `Pedido PAUSA (${supplierName}):`
    : 'Pedido PAUSA:';
  const lines = rows.map((entry) => `- ${entry.qty}x ${entry.product.nombre}`);
  return `${header}\n${lines.join('\n')}`;
}

export function SupplierOrderModal({
  suppliers,
  onClose,
}: SupplierOrderModalProps) {
  const [selectedSupplierId, setSelectedSupplierId] = useState<string>('');
  const [rows, setRows] = useState<OrderRow[]>([]);
  const [copied, setCopied] = useState(false);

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

  const searchInputRef = useRef<HTMLInputElement | null>(null);
  const searchContainerRef = useRef<HTMLDivElement | null>(null);

  // Productos activos para detectar sugeridos (críticos / sin stock)
  const { data: catalogData } = useInventoryList('', false, false);

  const allSuggested = useMemo(() => {
    const active = (catalogData?.items ?? []).filter((item) => item.visible);
    return active
      .filter((item) => isOutOfStock(item) || isCriticalStock(item))
      .sort((a, b) => a.stock_actual - b.stock_actual);
  }, [catalogData]);

  const activeSupplier = useMemo(() => {
    if (!selectedSupplierId) return null;
    const id = Number(selectedSupplierId);
    return suppliers.find((s) => s.id === id) ?? null;
  }, [selectedSupplierId, suppliers]);

  const supplierSuggested = useMemo(() => {
    if (!activeSupplier) return [];
    return allSuggested.filter((item) => item.proveedor_id === activeSupplier.id);
  }, [allSuggested, activeSupplier]);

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
    queryKey: ['inventory', 'order-search', debouncedQuery],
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
      setRows((prev) => {
        const idx = prev.findIndex((r) => r.product.id === product.id);
        if (idx >= 0) {
          return prev.map((row, i) =>
            i === idx ? { ...row, qty: row.qty + 1 } : row
          );
        }
        return [...prev, { product, qty: 1 }];
      });
      setSearchInput('');
      setDropdownOpen(false);
      setHighlightedIndex(-1);
      refocusSearch();
    },
    [refocusSearch]
  );

  const loadSuggestedItems = (itemsToLoad: ProductItem[]) => {
    if (itemsToLoad.length === 0) return;
    setRows((prev) => {
      const next = [...prev];
      const existingIds = new Set(next.map((r) => r.product.id));
      for (const item of itemsToLoad) {
        if (!existingIds.has(item.id)) {
          next.push({
            product: item,
            qty: computeDefaultSuggestedQty(item),
          });
          existingIds.add(item.id);
        }
      }
      return next;
    });
  };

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
      setSearchError(
        err instanceof Error ? err.message : 'Error al buscar el producto'
      );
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
      setHighlightedIndex((prev) =>
        prev + 1 < visibleSuggestions.length ? prev + 1 : 0
      );
      return;
    }
    if (e.key === 'ArrowUp') {
      if (!dropdownOpen || visibleSuggestions.length === 0) return;
      e.preventDefault();
      setHighlightedIndex((prev) =>
        prev > 0 ? prev - 1 : visibleSuggestions.length - 1
      );
    }
  };

  const updateRowQty = (productId: number, nextQty: number) => {
    const safeInt = Number.isFinite(nextQty) ? Math.max(1, Math.floor(nextQty)) : 1;
    setRows((prev) =>
      prev.map((row) =>
        row.product.id === productId ? { ...row, qty: safeInt } : row
      )
    );
  };

  const removeRow = (productId: number) => {
    setRows((prev) => prev.filter((row) => row.product.id !== productId));
  };

  const totalUnits = useMemo(
    () => rows.reduce((acc, r) => acc + r.qty, 0),
    [rows]
  );

  const estimatedTotal = useMemo(
    () => rows.reduce((acc, r) => acc + r.qty * r.product.precio_costo, 0),
    [rows]
  );

  const orderMessage = useMemo(
    () => buildOrderMessage(activeSupplier?.nombre ?? null, rows),
    [activeSupplier, rows]
  );

  const handleCopy = async () => {
    if (rows.length === 0) return;
    try {
      await navigator.clipboard.writeText(orderMessage);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2000);
    } catch {
      // Fallback silencioso si el navegador bloquea clipboard sin HTTPS
    }
  };

  const showDropdown = dropdownOpen && searchInput.trim().length >= MIN_QUERY_LENGTH;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-4xl flex-col overflow-hidden rounded-2xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-amber-100 text-amber-800">
              <ClipboardList className="h-5 w-5" />
            </div>
            <div className="min-w-0">
              <h2 className="truncate text-lg font-bold text-slate-900">
                Pedido a Proveedores
              </h2>
              <p className="text-xs text-slate-500">
                Elegí el proveedor, agregá productos manualmente o cargá los sugeridos por stock crítico.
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
          {/* Selector de proveedor + carga opcional de sugeridos */}
          <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-3.5">
            <label className="mb-1 block text-xs font-semibold text-slate-600">
              Proveedor del pedido
            </label>
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="w-full flex-1 sm:min-w-[240px]">
                <select
                  value={selectedSupplierId}
                  onChange={(e) => setSelectedSupplierId(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-800 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                >
                  <option value="">Sin proveedor / Pedido general</option>
                  {suppliers.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.nombre}
                    </option>
                  ))}
                </select>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                {activeSupplier && supplierSuggested.length > 0 && (
                  <button
                    type="button"
                    onClick={() => loadSuggestedItems(supplierSuggested)}
                    className="inline-flex h-[38px] items-center gap-1.5 rounded-lg border border-amber-300 bg-amber-50 px-3 text-xs font-semibold text-amber-900 hover:bg-amber-100"
                  >
                    <Sparkles className="h-3.5 w-3.5 text-amber-600" />
                    + Cargar sugeridos de {activeSupplier.nombre} ({supplierSuggested.length})
                  </button>
                )}
                {allSuggested.length > 0 && (
                  <button
                    type="button"
                    onClick={() => loadSuggestedItems(allSuggested)}
                    className="inline-flex h-[38px] items-center gap-1.5 rounded-lg border border-amber-300 bg-white px-3 text-xs font-semibold text-amber-900 hover:bg-amber-50"
                  >
                    <Sparkles className="h-3.5 w-3.5 text-amber-600" />
                    + Cargar productos sugeridos ({allSuggested.length})
                  </button>
                )}
              </div>
            </div>
            {activeSupplier && (
              <p className="mt-1.5 flex items-center gap-1 text-xs text-slate-500">
                <Phone className="h-3 w-3" />
                {activeSupplier.telefono
                  ? activeSupplier.telefono
                  : 'Sin teléfono cargado'}
              </p>
            )}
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
                  placeholder="Buscar por nombre o código de barras para agregar al pedido..."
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

          {/* Lista de ítems del pedido */}
          <div className="overflow-hidden rounded-xl border border-slate-200">
            {rows.length === 0 ? (
              <div className="flex flex-col items-center justify-center px-6 py-10 text-center">
                <ClipboardList className="h-8 w-8 text-slate-300" />
                <p className="mt-2 text-sm font-medium text-slate-600">
                  La lista del pedido está vacía.
                </p>
                <p className="mt-0.5 text-xs text-slate-400">
                  Agregá productos desde el buscador o presioná "+ Cargar productos sugeridos".
                </p>
              </div>
            ) : (
              <>
                <div className="flex items-center justify-between border-b border-slate-200 bg-slate-50 px-4 py-2">
                  <span className="text-xs font-semibold text-slate-600">
                    {rows.length} {rows.length === 1 ? 'producto' : 'productos'} en el pedido
                  </span>
                  <button
                    type="button"
                    onClick={() => setRows([])}
                    className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    Vaciar lista
                  </button>
                </div>

                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="border-b border-slate-100 bg-white text-xs uppercase text-slate-500">
                      <tr>
                        <th className="p-3">Producto</th>
                        <th className="p-3">Stock (Act / Mín / Ideal)</th>
                        <th className="p-3">Cantidad</th>
                        <th className="p-3 text-right">Costo est.</th>
                        <th className="w-16 p-3 text-right">Quitar</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {rows.map(({ product, qty }) => {
                        const out = isOutOfStock(product);
                        const critical = !out && isCriticalStock(product);
                        return (
                          <tr key={product.id} className="hover:bg-slate-50/70">
                            <td className="p-3">
                              <div className="flex items-center gap-2.5">
                                <ProductThumbnail
                                  src={product.imagen_url}
                                  alt={product.nombre}
                                  className="h-9 w-9"
                                  iconClassName="h-4 w-4"
                                />
                                <div className="min-w-0">
                                  <p className="max-w-[260px] truncate font-semibold text-slate-900">
                                    {product.nombre}
                                  </p>
                                  <p className="font-mono text-xs text-slate-500">
                                    {product.codigo_barras}
                                  </p>
                                </div>
                              </div>
                            </td>

                            <td className="whitespace-nowrap p-3 text-xs">
                              {out && (
                                <span className="mr-1.5 rounded-full bg-rose-100 px-2 py-0.5 font-semibold text-rose-700">
                                  Sin stock
                                </span>
                              )}
                              {critical && (
                                <span className="mr-1.5 rounded-full bg-amber-100 px-2 py-0.5 font-semibold text-amber-800">
                                  Crítico
                                </span>
                              )}
                              <span className="font-semibold text-slate-800">
                                {product.stock_actual}
                              </span>
                              <span className="text-slate-400">
                                {' '}
                                / {product.stock_minimo} / {product.stock_ideal}
                              </span>
                            </td>

                            <td className="p-3">
                              <div className="inline-flex items-center rounded-lg border border-slate-300 bg-white">
                                <button
                                  type="button"
                                  disabled={qty <= 1}
                                  onClick={() => updateRowQty(product.id, qty - 1)}
                                  aria-label="Restar 1 unidad"
                                  className="px-2 py-1 text-slate-600 hover:bg-slate-100 disabled:opacity-40"
                                >
                                  <Minus className="h-3.5 w-3.5" />
                                </button>
                                <input
                                  type="number"
                                  step={1}
                                  min={1}
                                  value={qty}
                                  onChange={(e) =>
                                    updateRowQty(product.id, Number(e.target.value))
                                  }
                                  className="w-16 border-x border-slate-200 py-1 text-center text-sm font-bold text-slate-900 focus:outline-none"
                                />
                                <button
                                  type="button"
                                  onClick={() => updateRowQty(product.id, qty + 1)}
                                  aria-label="Sumar 1 unidad"
                                  className="px-2 py-1 text-slate-600 hover:bg-slate-100"
                                >
                                  <Plus className="h-3.5 w-3.5" />
                                </button>
                              </div>
                            </td>

                            <td className="whitespace-nowrap p-3 text-right font-semibold text-slate-800">
                              {formatCurrencyARS(qty * product.precio_costo)}
                            </td>

                            <td className="p-3 text-right">
                              <button
                                type="button"
                                onClick={() => removeRow(product.id)}
                                title="Quitar producto"
                                aria-label={`Quitar ${product.nombre}`}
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
              </>
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="flex shrink-0 flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-4 py-3 sm:gap-4 sm:px-6 sm:py-4">
          <div className="flex flex-wrap items-center gap-6">
            <div>
              <span className="block text-xs font-medium uppercase text-slate-500">
                Total unidades
              </span>
              <span className="text-xl font-bold tabular-nums text-slate-900">{totalUnits} u.</span>
            </div>
            <div>
              <span className="block text-xs font-medium uppercase text-slate-500">
                Costo estimado
              </span>
              <span className="text-xl font-bold tabular-nums text-emerald-700">
                {formatCurrencyARS(estimatedTotal)}
              </span>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={rows.length === 0}
              onClick={() => void handleCopy()}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
            >
              {copied ? (
                <>
                  <Check className="h-3.5 w-3.5 text-emerald-600" />
                  ¡Copiado!
                </>
              ) : (
                <>
                  <Copy className="h-3.5 w-3.5" />
                  Copiar pedido
                </>
              )}
            </button>

            <WhatsAppButton
              phone={activeSupplier?.telefono}
              nombre={activeSupplier?.nombre ?? 'Proveedor'}
              customMessage={orderMessage}
              label="Enviar por WhatsApp"
              disabled={rows.length === 0}
              disabledTooltip="Agregá al menos un producto para enviar el pedido"
            />

            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              Cerrar
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
