import { useEffect, useState } from 'react';
import { Loader2, Plus, Search, X } from 'lucide-react';
import { DynamicSelect } from '../../../shared/components/DynamicSelect';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { resolvePriceForList, usePosProductSearch, useShowPosCostColumn } from '../hooks/usePos';
import type { PosCatalogProduct } from '../types/pos.types';
import { ProductThumbnail } from './ProductThumbnail';

interface SearchProductModalProps {
  isOpen: boolean;
  activeList: number;
  onSelectProduct: (product: PosCatalogProduct) => void;
  onClose: () => void;
}

/**
 * Buscador global predictivo del POS limitado a 10 artículos por página (US-POS-03).
 * Respeta el parámetro de sistema POS_SHOW_COST_COLUMN para mostrar/ocultar p. Costo.
 */
export function SearchProductModal({
  isOpen,
  activeList,
  onSelectProduct,
  onClose,
}: SearchProductModalProps) {
  const showCostColumn = useShowPosCostColumn();
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [categoriaId, setCategoriaId] = useState<number | null>(null);
  const [marcaId, setMarcaId] = useState<number | null>(null);
  const [page, setPage] = useState(0);
  const [selectedIndex, setSelectedIndex] = useState(0);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQuery(query);
    }, 180);
    return () => window.clearTimeout(timer);
  }, [query]);

  const isDebouncing = query !== debouncedQuery;
  const { data, isLoading, isFetching } = usePosProductSearch(
    {
      q: debouncedQuery,
      categoriaId,
      marcaId,
      page,
      size: 10,
    },
    isOpen
  );

  const items = data?.items ?? [];
  const showSkeleton = isLoading || isDebouncing || (isFetching && items.length === 0);
  const colCount = showCostColumn ? 6 : 5;

  useEffect(() => {
    setSelectedIndex(0);
  }, [debouncedQuery, categoriaId, marcaId, page]);

  useEffect(() => {
    if (!isOpen) {
      return;
    }
    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        onClose();
      } else if (e.key === 'ArrowDown') {
        e.preventDefault();
        setSelectedIndex((prev) => Math.min(Math.max(items.length - 1, 0), prev + 1));
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        setSelectedIndex((prev) => Math.max(0, prev - 1));
      } else if (e.key === 'Enter' && items[selectedIndex]) {
        e.preventDefault();
        onSelectProduct(items[selectedIndex]);
        onClose();
      }
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [isOpen, items, selectedIndex, onSelectProduct, onClose]);

  if (!isOpen) {
    return null;
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex h-[82dvh] max-h-[92dvh] w-full max-w-4xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="min-w-0">
            <h2 className="truncate text-lg font-bold text-slate-900">
              Buscador de Productos POS (Lista {activeList})
            </h2>
            <p className="text-xs text-slate-500">
              Máximo 10 resultados por vista · ↑/↓ y Enter para agregar con teclado
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="grid shrink-0 grid-cols-1 gap-3 border-b border-slate-200 bg-slate-50 p-3 sm:grid-cols-2 sm:p-4 md:grid-cols-4">
          <div className="relative sm:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-6 h-4 w-4 text-slate-400" />
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Código EAN o Detalle
            </label>
            <input
              type="text"
              autoFocus
              value={query}
              onChange={(e) => {
                setQuery(e.target.value);
                setPage(0);
              }}
              placeholder="Ej: Alfajor, Lays, 779..."
              className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-9 text-sm focus:border-emerald-500 focus:outline-none"
            />
            {(isFetching || isDebouncing) && (
              <Loader2
                aria-label="Cargando productos"
                className="pointer-events-none absolute right-3 top-6 h-4 w-4 animate-spin text-emerald-600"
              />
            )}
          </div>

          <DynamicSelect
            headerCode="CATEGORIAS"
            label="Categoría"
            value={categoriaId}
            onChange={(id) => {
              setCategoriaId(id);
              setPage(0);
            }}
            allowQuickAdd={false}
            placeholder="Todas"
          />

          <DynamicSelect
            headerCode="MARCAS"
            label="Marca"
            value={marcaId}
            onChange={(id) => {
              setMarcaId(id);
              setPage(0);
            }}
            allowQuickAdd={false}
            placeholder="Todas"
          />
        </div>

        <div className="relative min-h-0 flex-1 overflow-auto">
          <table className="min-w-full divide-y divide-slate-200 text-sm">
            <thead className="sticky top-0 z-10 bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600 shadow-sm">
              <tr>
                <th className="px-4 py-2.5">EAN</th>
                <th className="px-4 py-2.5">Artículo</th>
                <th className="px-4 py-2.5 text-right">Stock</th>
                {showCostColumn && <th className="px-4 py-2.5 text-right">P. Costo</th>}
                <th className="px-4 py-2.5 text-right">Precio L{activeList}</th>
                <th className="px-4 py-2.5 text-right">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {showSkeleton ? (
                Array.from({ length: 8 }).map((_, idx) => (
                  <tr key={`skeleton-${idx}`} className="animate-pulse">
                    <td className="px-4 py-3">
                      <div className="h-3.5 w-24 rounded bg-slate-200" />
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-2.5">
                        <div className="h-9 w-9 shrink-0 rounded-lg bg-slate-200" />
                        <div className="h-4 w-48 max-w-full rounded bg-slate-200" />
                      </div>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="ml-auto h-5 w-10 rounded-full bg-slate-200" />
                    </td>
                    {showCostColumn && (
                      <td className="px-4 py-3 text-right">
                        <div className="ml-auto h-3.5 w-16 rounded bg-slate-200" />
                      </td>
                    )}
                    <td className="px-4 py-3 text-right">
                      <div className="ml-auto h-4 w-20 rounded bg-slate-200" />
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="ml-auto flex justify-end">
                        <div className="h-7 w-20 rounded bg-emerald-100" />
                      </div>
                    </td>
                  </tr>
                ))
              ) : (
                <>
                  {items.map((item, idx) => (
                      <tr
                        key={item.id}
                        onClick={() => setSelectedIndex(idx)}
                        className={`cursor-pointer ${
                          idx === selectedIndex ? 'bg-emerald-50' : 'hover:bg-slate-50'
                        }`}
                      >
                        <td className="px-4 py-2.5 font-mono text-xs text-slate-600">
                          {item.codigo_barras}
                        </td>
                        <td className="px-4 py-2.5 font-semibold text-slate-900">
                          <div className="flex items-center gap-2.5">
                            <ProductThumbnail
                              src={item.imagen_url}
                              alt={item.nombre}
                              className="h-9 w-9"
                              iconClassName="h-4 w-4"
                            />
                            <span>{item.nombre}</span>
                          </div>
                        </td>
                        <td className="px-4 py-2.5 text-right">
                          <span
                            className={`rounded-full px-2 py-0.5 text-xs font-semibold ${
                              item.stock_critico
                                ? 'bg-rose-100 text-rose-800'
                                : 'bg-slate-100 text-slate-700'
                            }`}
                          >
                            {item.stock_actual}
                          </span>
                        </td>
                        {showCostColumn && (
                          <td className="px-4 py-2.5 text-right text-xs text-slate-500">
                            {formatCurrencyARS(item.precio_costo)}
                          </td>
                        )}
                        <td className="px-4 py-2.5 text-right font-bold text-emerald-800">
                          {formatCurrencyARS(resolvePriceForList(item, activeList))}
                        </td>
                        <td className="px-4 py-2.5 text-right">
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              onSelectProduct(item);
                              onClose();
                            }}
                            className="inline-flex items-center gap-1 rounded bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700"
                          >
                            <Plus className="h-3.5 w-3.5" />
                            Agregar
                          </button>
                        </td>
                      </tr>
                  ))}
                  {items.length === 0 && (
                    <tr>
                      <td
                        colSpan={colCount}
                        className="px-4 py-16 text-center text-slate-500"
                      >
                        Sin resultados para la búsqueda actual.
                      </td>
                    </tr>
                  )}
                </>
              )}
            </tbody>
          </table>
        </div>

        {/* Paginación de a 10 ítems */}
        <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-t border-slate-200 bg-slate-50/60 px-4 py-3 text-xs text-slate-600 sm:px-6">
          <span>
            Página {(data?.page ?? 0) + 1} de {Math.max(data?.totalPages ?? 1, 1)} (
            {data?.totalElements ?? 0} artículos)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={page === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="rounded border border-slate-300 px-3 py-1 disabled:opacity-40"
            >
              Anterior
            </button>
            <button
              type="button"
              disabled={!data || page + 1 >= data.totalPages}
              onClick={() => setPage((p) => p + 1)}
              className="rounded border border-slate-300 px-3 py-1 disabled:opacity-40"
            >
              Siguiente
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
