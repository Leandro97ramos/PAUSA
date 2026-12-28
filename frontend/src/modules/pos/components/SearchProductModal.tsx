import { useEffect, useState } from 'react';
import { Layers, Plus, Search, X } from 'lucide-react';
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
  const [categoriaId, setCategoriaId] = useState<number | null>(null);
  const [marcaId, setMarcaId] = useState<number | null>(null);
  const [page, setPage] = useState(0);
  const [selectedIndex, setSelectedIndex] = useState(0);
  const [variantPrefix, setVariantPrefix] = useState<string | null>(null);

  const effectiveQuery = variantPrefix ?? query;
  const { data, isLoading } = usePosProductSearch(
    {
      q: effectiveQuery,
      categoriaId,
      marcaId,
      page,
      size: 10,
    },
    isOpen
  );

  const items = data?.items ?? [];

  useEffect(() => {
    setSelectedIndex(0);
  }, [effectiveQuery, categoriaId, marcaId, page]);

  useEffect(() => {
    if (!isOpen) {
      setVariantPrefix(null);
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
      <div className="flex max-h-[92dvh] w-full max-w-4xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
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
                setVariantPrefix(null);
                setQuery(e.target.value);
                setPage(0);
              }}
              placeholder="Ej: Alfajor, Lays, 779..."
              className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-3 text-sm focus:border-emerald-500 focus:outline-none"
            />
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

        {variantPrefix && (
          <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 bg-indigo-50 px-4 py-2 text-xs text-indigo-900 sm:px-6">
            <span className="flex items-center gap-1.5 font-semibold">
              <Layers className="h-3.5 w-3.5" />
              Árbol de Variantes activo para: "{variantPrefix}"
            </span>
            <button
              type="button"
              onClick={() => setVariantPrefix(null)}
              className="font-bold underline"
            >
              Ver todos
            </button>
          </div>
        )}

        <div className="min-h-0 flex-1 overflow-auto">
          {isLoading ? (
            <div className="p-8 text-center text-sm text-slate-500">Buscando artículos...</div>
          ) : (
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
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
                {items.map((item, idx) => {
                  const baseWord = item.nombre.split(' ')[0];
                  return (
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
                        <div className="inline-flex items-center gap-1">
                          {baseWord.length >= 3 && (
                            <button
                              type="button"
                              onClick={(e) => {
                                e.stopPropagation();
                                setVariantPrefix(baseWord);
                                setPage(0);
                              }}
                              title="Filtrar variantes similares"
                              className="rounded border border-slate-200 px-2 py-1 text-[11px] text-slate-600 hover:bg-slate-100"
                            >
                              Variantes
                            </button>
                          )}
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
                        </div>
                      </td>
                    </tr>
                  );
                })}
                {items.length === 0 && (
                  <tr>
                    <td
                      colSpan={showCostColumn ? 6 : 5}
                      className="px-4 py-8 text-center text-slate-500"
                    >
                      Sin resultados para la búsqueda actual.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          )}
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
