import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { AlertTriangle, Barcode, LayoutGrid, List, Loader2 } from 'lucide-react';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { resolvePriceForList, usePosProductSearch } from '../hooks/usePos';
import { posService } from '../services/posService';
import type { PosCatalogProduct } from '../types/pos.types';
import { ProductThumbnail } from './ProductThumbnail';

const MIN_QUERY_LENGTH = 2;
const DEBOUNCE_MS = 200;
const MAX_SUGGESTIONS = 20;

type ViewMode = 'list' | 'grid';

interface PosProductAutocompleteProps {
  inputRef: React.RefObject<HTMLInputElement>;
  activeList: number;
  onSelectProduct: (product: PosCatalogProduct) => void;
  onOpenFullSearch: () => void;
  onError: (message: string | null) => void;
}

/**
 * Buscador híbrido de POS:
 * - Escáner / EAN exacto + Enter: agrega directo al carrito y refoca.
 * - Texto predictivo multi-token (>= 2 chars, debounce 200 ms): despliega hasta 20 coincidencias
 *   con miniatura referenciada, toggle Lista / Grilla de variantes, navegación completa por teclado
 *   (↑/↓/Enter/Esc) y alerta visual no bloqueante de stock (RN-POS-01..02).
 */
export function PosProductAutocomplete({
  inputRef,
  activeList,
  onSelectProduct,
  onOpenFullSearch,
  onError,
}: PosProductAutocompleteProps) {
  const [inputValue, setInputValue] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [isOpen, setIsOpen] = useState(false);
  const [highlightedIndex, setHighlightedIndex] = useState(-1);
  const [isSubmittingExact, setIsSubmittingExact] = useState(false);
  const [viewMode, setViewMode] = useState<ViewMode>('list');

  const containerRef = useRef<HTMLDivElement | null>(null);
  const listRef = useRef<HTMLUListElement | null>(null);
  const gridRef = useRef<HTMLDivElement | null>(null);

  const { data: brandsCatalogue } = useCatalogue('MARCAS', false);
  const brandNameById = useMemo(() => {
    const map = new Map<number, string>();
    for (const item of brandsCatalogue?.items ?? []) {
      map.set(item.id, item.nombre);
    }
    return map;
  }, [brandsCatalogue]);

  // Debounce corto para no saturar el backend mientras se escribe
  useEffect(() => {
    const trimmed = inputValue.trim();
    if (trimmed.length < MIN_QUERY_LENGTH) {
      setDebouncedQuery('');
      return;
    }
    const timer = window.setTimeout(() => {
      setDebouncedQuery(trimmed);
    }, DEBOUNCE_MS);
    return () => window.clearTimeout(timer);
  }, [inputValue]);

  const shouldSearch = debouncedQuery.length >= MIN_QUERY_LENGTH;
  const { data, isFetching } = usePosProductSearch(
    { q: debouncedQuery, page: 0, size: MAX_SUGGESTIONS },
    shouldSearch && isOpen
  );

  const items = useMemo(() => data?.items ?? [], [data]);

  // Resetear el índice resaltado cuando cambian los resultados o la query
  useEffect(() => {
    setHighlightedIndex(-1);
  }, [debouncedQuery, items.length]);

  // Mantener visible el ítem resaltado al navegar con flechas (lista o grilla)
  useEffect(() => {
    if (highlightedIndex < 0) return;
    const container = viewMode === 'list' ? listRef.current : gridRef.current;
    const activeEl = container?.children[highlightedIndex] as HTMLElement | undefined;
    activeEl?.scrollIntoView({ block: 'nearest' });
  }, [highlightedIndex, viewMode]);

  // Cerrar desplegable al hacer clic fuera
  useEffect(() => {
    if (!isOpen) return;
    const handleClickOutside = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setIsOpen(false);
        setHighlightedIndex(-1);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [isOpen]);

  const refocusInput = useCallback(() => {
    window.setTimeout(() => {
      inputRef.current?.focus();
    }, 10);
  }, [inputRef]);

  const handleChooseProduct = useCallback(
    (product: PosCatalogProduct) => {
      onError(null);
      onSelectProduct(product);
      setInputValue('');
      setDebouncedQuery('');
      setIsOpen(false);
      setHighlightedIndex(-1);
      refocusInput();
    },
    [onError, onSelectProduct, refocusInput]
  );

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    onError(null);

    // Si hay un ítem resaltado en el desplegable, agregarlo directamente
    if (isOpen && highlightedIndex >= 0 && items[highlightedIndex]) {
      handleChooseProduct(items[highlightedIndex]);
      return;
    }

    const code = inputValue.trim();
    if (!code) return;

    // Si el escáner/usuario envió Enter y el resultado exacto ya está en cache local
    const cachedExact = items.find(
      (p) => p.codigo_barras.toLowerCase() === code.toLowerCase()
    );
    if (cachedExact) {
      handleChooseProduct(cachedExact);
      return;
    }

    setIsSubmittingExact(true);
    try {
      const res = await posService.searchCatalogProducts({
        q: code,
        page: 0,
        size: MAX_SUGGESTIONS,
      });
      const exact = res.items.find(
        (p) => p.codigo_barras.toLowerCase() === code.toLowerCase()
      );
      if (exact) {
        handleChooseProduct(exact);
      } else if (res.items.length === 1) {
        handleChooseProduct(res.items[0]);
      } else if (res.items.length > 1) {
        setDebouncedQuery(code);
        setIsOpen(true);
        setHighlightedIndex(0);
      } else {
        // Sin coincidencias: abrir el desplegable o el buscador completo si el texto es muy corto
        if (code.length >= MIN_QUERY_LENGTH) {
          setDebouncedQuery(code);
          setIsOpen(true);
        } else {
          onOpenFullSearch();
        }
      }
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Error al buscar producto');
    } finally {
      setIsSubmittingExact(false);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Escape') {
      if (isOpen) {
        e.preventDefault();
        setIsOpen(false);
        setHighlightedIndex(-1);
      }
      return;
    }

    if (e.key === 'ArrowDown') {
      if (items.length === 0) return;
      e.preventDefault();
      if (!isOpen) setIsOpen(true);
      setHighlightedIndex((prev) => (prev + 1 < items.length ? prev + 1 : 0));
      return;
    }

    if (e.key === 'ArrowUp') {
      if (!isOpen || items.length === 0) return;
      e.preventDefault();
      setHighlightedIndex((prev) => (prev > 0 ? prev - 1 : items.length - 1));
    }
  };

  const showDropdown = isOpen && inputValue.trim().length >= MIN_QUERY_LENGTH;
  const isWaitingDebounce =
    showDropdown && inputValue.trim() !== debouncedQuery;
  const isLoadingDropdown = showDropdown && (isWaitingDebounce || isFetching);

  return (
    <div ref={containerRef} className="relative min-w-0 flex-1">
      <form onSubmit={(e) => void handleSubmit(e)} className="relative flex min-w-0 gap-2">
        <div className="relative min-w-0 flex-1">
          <Barcode className="pointer-events-none absolute left-3 top-3 h-5 w-5 text-slate-400" />
          <input
            ref={inputRef}
            type="text"
            value={inputValue}
            onChange={(e) => {
              const next = e.target.value;
              setInputValue(next);
              setIsOpen(next.trim().length >= MIN_QUERY_LENGTH);
            }}
            onFocus={() => {
              if (inputValue.trim().length >= MIN_QUERY_LENGTH) {
                setIsOpen(true);
              }
            }}
            onKeyDown={handleKeyDown}
            placeholder="Escanear código EAN o escribir nombre del producto..."
            autoComplete="off"
            aria-autocomplete="list"
            aria-expanded={showDropdown}
            aria-controls="pos-autocomplete-listbox"
            className="w-full rounded-lg border border-slate-300 py-2.5 pl-10 pr-9 text-base font-medium focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
          {(isLoadingDropdown || isSubmittingExact) && (
            <Loader2
              className="pointer-events-none absolute right-3 top-3 h-4 w-4 animate-spin text-slate-400"
              aria-hidden="true"
            />
          )}
        </div>
        <button
          type="submit"
          disabled={isSubmittingExact}
          className="shrink-0 rounded-lg bg-slate-900 px-4 py-2.5 text-sm font-bold text-white hover:bg-slate-800 disabled:opacity-60"
        >
          Agregar
        </button>
      </form>

      {showDropdown && (
        <div className="absolute left-0 right-0 z-40 mt-1.5 overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xl">
          {isLoadingDropdown && items.length === 0 ? (
            viewMode === 'list' ? (
              <ul aria-label="Buscando productos" className="divide-y divide-slate-100">
                {Array.from({ length: 5 }).map((_, idx) => (
                  <li
                    key={`auto-skeleton-list-${idx}`}
                    className="flex animate-pulse items-center justify-between gap-3 px-3 py-2 sm:px-4"
                  >
                    <div className="flex min-w-0 flex-1 items-center gap-3">
                      <div className="h-10 w-10 shrink-0 rounded-lg bg-slate-200" />
                      <div className="min-w-0 flex-1 space-y-1.5">
                        <div className="h-4 w-48 max-w-full rounded bg-slate-200" />
                        <div className="h-3 w-32 rounded bg-slate-100" />
                      </div>
                    </div>
                    <div className="flex shrink-0 items-center gap-3">
                      <div className="h-5 w-16 rounded-full bg-slate-200" />
                      <div className="h-4 w-16 rounded bg-emerald-100" />
                    </div>
                  </li>
                ))}
              </ul>
            ) : (
              <div
                aria-label="Buscando productos"
                className="grid grid-cols-2 gap-2.5 p-3 sm:grid-cols-3 md:grid-cols-4"
              >
                {Array.from({ length: 4 }).map((_, idx) => (
                  <div
                    key={`auto-skeleton-grid-${idx}`}
                    className="animate-pulse rounded-xl border border-slate-200 bg-white p-2.5"
                  >
                    <div className="mb-2 h-24 w-full rounded-lg bg-slate-200" />
                    <div className="h-3.5 w-full rounded bg-slate-200" />
                    <div className="mt-1.5 h-3.5 w-2/3 rounded bg-slate-100" />
                    <div className="mt-2.5 flex items-center justify-between">
                      <div className="h-4 w-16 rounded bg-emerald-100" />
                      <div className="h-4 w-10 rounded-full bg-slate-200" />
                    </div>
                    <div className="mt-1.5 h-3 w-20 rounded bg-slate-100" />
                  </div>
                ))}
              </div>
            )
          ) : items.length === 0 ? (
            <div className="px-4 py-3 text-sm text-slate-500">
              Sin coincidencias para <span className="font-semibold text-slate-700">"{inputValue.trim()}"</span>.
            </div>
          ) : (
            <>
              {/* Encabezado compacto con toggle Lista / Grilla (Variantes con imagen) */}
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 bg-slate-50/90 px-3 py-2 sm:px-3.5">
                <span className="text-xs font-medium text-slate-500">
                  {items.length} {items.length === 1 ? 'resultado' : 'resultados'}
                  {data && data.totalElements > items.length
                    ? ` (de ${data.totalElements})`
                    : ''}
                  {' · '}Lista {activeList}
                </span>

                <div
                  className="inline-flex rounded-lg border border-slate-200 bg-white p-0.5 shadow-sm"
                  role="group"
                  aria-label="Cambiar vista de resultados"
                >
                  <button
                    type="button"
                    onMouseDown={(e) => {
                      e.preventDefault();
                      setViewMode('list');
                    }}
                    aria-pressed={viewMode === 'list'}
                    className={`inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold transition-colors ${
                      viewMode === 'list'
                        ? 'bg-emerald-600 text-white'
                        : 'text-slate-600 hover:bg-slate-100'
                    }`}
                  >
                    <List className="h-3.5 w-3.5" />
                    Lista
                  </button>
                  <button
                    type="button"
                    onMouseDown={(e) => {
                      e.preventDefault();
                      setViewMode('grid');
                    }}
                    aria-pressed={viewMode === 'grid'}
                    className={`inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold transition-colors ${
                      viewMode === 'grid'
                        ? 'bg-emerald-600 text-white'
                        : 'text-slate-600 hover:bg-slate-100'
                    }`}
                  >
                    <LayoutGrid className="h-3.5 w-3.5" />
                    Grilla
                  </button>
                </div>
              </div>

              {viewMode === 'list' ? (
                <ul
                  ref={listRef}
                  id="pos-autocomplete-listbox"
                  role="listbox"
                  className="max-h-72 divide-y divide-slate-100 overflow-y-auto sm:max-h-96"
                >
                  {items.map((item, idx) => {
                    const isHighlighted = idx === highlightedIndex;
                    const price = resolvePriceForList(item, activeList);
                    const brandName = brandNameById.get(item.marca_config_id);
                    const isOutOfStock = item.stock_actual <= 0;
                    const isCritical = !isOutOfStock && item.stock_critico;

                    return (
                      <li
                        key={item.id}
                        role="option"
                        aria-selected={isHighlighted}
                        onMouseEnter={() => setHighlightedIndex(idx)}
                        onMouseDown={(e) => {
                          // Evitar que el blur del input cierre antes del clic
                          e.preventDefault();
                          handleChooseProduct(item);
                        }}
                        className={`flex cursor-pointer items-center justify-between gap-2 px-3 py-2 text-left transition-colors sm:gap-3 sm:px-4 ${
                          isHighlighted ? 'bg-emerald-50' : 'hover:bg-slate-50'
                        }`}
                      >
                        <div className="flex min-w-0 flex-1 items-center gap-3">
                          <ProductThumbnail
                            src={item.imagen_url}
                            alt={item.nombre}
                            className="h-10 w-10"
                            iconClassName="h-5 w-5"
                          />
                          <div className="min-w-0 flex-1">
                            <p className="truncate text-base font-semibold text-slate-900">
                              {item.nombre}
                            </p>
                            <p className="mt-0.5 flex flex-wrap items-center gap-x-2 text-xs text-slate-500">
                              <span className="font-mono">{item.codigo_barras}</span>
                              {brandName && (
                                <>
                                  <span>·</span>
                                  <span>{brandName}</span>
                                </>
                              )}
                            </p>
                          </div>
                        </div>

                        <div className="flex shrink-0 items-center gap-3">
                          {isOutOfStock ? (
                            <span
                              title="RN-POS-01: Se puede vender igual (genera alerta de auditoría)"
                              className="inline-flex items-center gap-1 rounded-full border border-rose-200 bg-rose-50 px-2 py-0.5 text-xs font-semibold text-rose-700"
                            >
                              <AlertTriangle className="h-3 w-3" />
                              Stock: {item.stock_actual}
                            </span>
                          ) : isCritical ? (
                            <span className="inline-flex items-center gap-1 rounded-full border border-amber-200 bg-amber-50 px-2 py-0.5 text-xs font-semibold text-amber-800">
                              <AlertTriangle className="h-3 w-3" />
                              Stock: {item.stock_actual}
                            </span>
                          ) : (
                            <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600">
                              Stock: {item.stock_actual}
                            </span>
                          )}

                          <span className="min-w-[4.5rem] text-right text-base font-bold text-emerald-700">
                            {formatCurrencyARS(price)}
                          </span>
                        </div>
                      </li>
                    );
                  })}
                </ul>
              ) : (
                <div
                  ref={gridRef}
                  id="pos-autocomplete-listbox"
                  role="listbox"
                  className="grid max-h-80 grid-cols-2 gap-2.5 overflow-y-auto p-3 sm:max-h-[28rem] sm:grid-cols-3 md:grid-cols-4"
                >
                  {items.map((item, idx) => {
                    const isHighlighted = idx === highlightedIndex;
                    const price = resolvePriceForList(item, activeList);
                    const isOutOfStock = item.stock_actual <= 0;
                    const isCritical = !isOutOfStock && item.stock_critico;

                    return (
                      <button
                        key={item.id}
                        type="button"
                        role="option"
                        aria-selected={isHighlighted}
                        onMouseEnter={() => setHighlightedIndex(idx)}
                        onMouseDown={(e) => {
                          e.preventDefault();
                          handleChooseProduct(item);
                        }}
                        className={`flex flex-col rounded-xl border p-2.5 text-left transition-all ${
                          isHighlighted
                            ? 'border-emerald-500 bg-emerald-50 ring-1 ring-emerald-500'
                            : 'border-slate-200 bg-white hover:border-emerald-300 hover:bg-slate-50'
                        }`}
                      >
                        <ProductThumbnail
                          src={item.imagen_url}
                          alt={item.nombre}
                          className="mb-2 h-24 w-full"
                          iconClassName="h-8 w-8"
                        />

                        <p className="line-clamp-2 min-h-[2.25rem] text-sm font-semibold leading-snug text-slate-900">
                          {item.nombre}
                        </p>

                        <div className="mt-2 flex items-center justify-between gap-1">
                          <span className="text-base font-bold text-emerald-700">
                            {formatCurrencyARS(price)}
                          </span>

                          {isOutOfStock ? (
                            <span
                              title="RN-POS-01: Se puede vender igual (genera alerta de auditoría)"
                              className="inline-flex items-center gap-0.5 rounded-full border border-rose-200 bg-rose-50 px-1.5 py-0.5 text-xs font-semibold text-rose-700"
                            >
                              <AlertTriangle className="h-3 w-3" />
                              {item.stock_actual}
                            </span>
                          ) : isCritical ? (
                            <span className="inline-flex items-center gap-0.5 rounded-full border border-amber-200 bg-amber-50 px-1.5 py-0.5 text-xs font-semibold text-amber-800">
                              <AlertTriangle className="h-3 w-3" />
                              {item.stock_actual}
                            </span>
                          ) : (
                            <span className="rounded-full bg-slate-100 px-1.5 py-0.5 text-xs font-medium text-slate-600">
                              Stk: {item.stock_actual}
                            </span>
                          )}
                        </div>

                        <p className="mt-1 truncate font-mono text-xs text-slate-400">
                          {item.codigo_barras}
                        </p>
                      </button>
                    );
                  })}
                </div>
              )}
            </>
          )}
        </div>
      )}
    </div>
  );
}
