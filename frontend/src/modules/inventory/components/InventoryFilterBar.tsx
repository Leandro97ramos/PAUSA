import {
  AlertTriangle,
  ChevronDown,
  ChevronUp,
  RotateCcw,
  Search,
  SlidersHorizontal,
  X,
} from 'lucide-react';
import type { SupplierItem } from '../../contacts/types/contacts.types';
import type { ConfigItem } from '../../settings/types/config.types';
import {
  countActiveAdvancedFilters,
  DEFAULT_ADVANCED_FILTERS,
  SORT_OPTION_LABELS,
  type InventoryAdvancedFilters,
  type InventorySortOption,
  type StockFilter,
  type SupplierFilter,
} from '../utils/inventoryFilters';

interface InventoryFilterBarProps {
  search: string;
  onSearchChange: (value: string) => void;
  stockFilter: StockFilter;
  onStockFilterChange: (value: StockFilter) => void;
  includeHidden: boolean;
  onIncludeHiddenChange: (value: boolean) => void;
  advancedFilters: InventoryAdvancedFilters;
  onAdvancedFiltersChange: (next: InventoryAdvancedFilters) => void;
  isExpanded: boolean;
  onToggleExpanded: () => void;
  onClearAll: () => void;
  hasAnyActiveFilter: boolean;
  categories: ConfigItem[];
  brands: ConfigItem[];
  suppliers: SupplierItem[];
  locations: string[];
  counts: {
    todos: number;
    criticos: number;
    sinStock: number;
    shown: number;
    total: number;
    loaded: number;
  };
}

interface ActiveChip {
  key: string;
  label: string;
  onRemove: () => void;
}

const SORT_OPTIONS = Object.keys(SORT_OPTION_LABELS) as InventorySortOption[];

export function InventoryFilterBar({
  search,
  onSearchChange,
  stockFilter,
  onStockFilterChange,
  includeHidden,
  onIncludeHiddenChange,
  advancedFilters,
  onAdvancedFiltersChange,
  isExpanded,
  onToggleExpanded,
  onClearAll,
  hasAnyActiveFilter,
  categories,
  brands,
  suppliers,
  locations,
  counts,
}: InventoryFilterBarProps) {
  const activeAdvancedCount = countActiveAdvancedFilters(advancedFilters);

  const updateFilter = <K extends keyof InventoryAdvancedFilters>(
    key: K,
    value: InventoryAdvancedFilters[K]
  ) => {
    onAdvancedFiltersChange({ ...advancedFilters, [key]: value });
  };

  const activeChips: ActiveChip[] = [];

  if (advancedFilters.categoriaId !== null) {
    const catName =
      categories.find((c) => c.id === advancedFilters.categoriaId)?.nombre ??
      `#${advancedFilters.categoriaId}`;
    activeChips.push({
      key: 'categoria',
      label: `Categoría: ${catName}`,
      onRemove: () => updateFilter('categoriaId', null),
    });
  }

  if (advancedFilters.marcaId !== null) {
    const brandName =
      brands.find((b) => b.id === advancedFilters.marcaId)?.nombre ??
      `#${advancedFilters.marcaId}`;
    activeChips.push({
      key: 'marca',
      label: `Marca: ${brandName}`,
      onRemove: () => updateFilter('marcaId', null),
    });
  }

  if (advancedFilters.proveedorFilter === 'SIN_PROVEEDOR') {
    activeChips.push({
      key: 'proveedor',
      label: 'Proveedor: Sin proveedor',
      onRemove: () => updateFilter('proveedorFilter', 'ALL'),
    });
  } else if (advancedFilters.proveedorFilter !== 'ALL') {
    const supplierName =
      suppliers.find((s) => s.id === advancedFilters.proveedorFilter)?.nombre ??
      `#${advancedFilters.proveedorFilter}`;
    activeChips.push({
      key: 'proveedor',
      label: `Proveedor: ${supplierName}`,
      onRemove: () => updateFilter('proveedorFilter', 'ALL'),
    });
  }

  if (advancedFilters.ubicacion !== '') {
    activeChips.push({
      key: 'ubicacion',
      label: `Ubicación: ${advancedFilters.ubicacion}`,
      onRemove: () => updateFilter('ubicacion', ''),
    });
  }

  if (advancedFilters.sinPrecio) {
    activeChips.push({
      key: 'sinPrecio',
      label: 'Sin precio',
      onRemove: () => updateFilter('sinPrecio', false),
    });
  }

  if (advancedFilters.sinImagen) {
    activeChips.push({
      key: 'sinImagen',
      label: 'Sin imagen',
      onRemove: () => updateFilter('sinImagen', false),
    });
  }

  if (advancedFilters.sinStockMinimo) {
    activeChips.push({
      key: 'sinStockMinimo',
      label: 'Sin stock mínimo',
      onRemove: () => updateFilter('sinStockMinimo', false),
    });
  }

  if (advancedFilters.sortBy !== DEFAULT_ADVANCED_FILTERS.sortBy) {
    activeChips.push({
      key: 'sortBy',
      label: `Orden: ${SORT_OPTION_LABELS[advancedFilters.sortBy]}`,
      onRemove: () => updateFilter('sortBy', DEFAULT_ADVANCED_FILTERS.sortBy),
    });
  }

  const handleProveedorChange = (raw: string) => {
    let next: SupplierFilter = 'ALL';
    if (raw === 'SIN_PROVEEDOR') {
      next = 'SIN_PROVEEDOR';
    } else if (raw !== 'ALL') {
      const parsed = Number(raw);
      next = Number.isFinite(parsed) ? parsed : 'ALL';
    }
    updateFilter('proveedorFilter', next);
  };

  return (
    <div className="space-y-2.5">
      {/* Barra principal y panel desplegable */}
      <div className="rounded-xl border border-slate-200 bg-white p-3 shadow-sm">
        {/* Fila principal compacta */}
        <div className="flex flex-wrap items-center gap-2">
          <div className="relative w-full min-w-[200px] sm:w-auto sm:flex-1">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => onSearchChange(e.target.value)}
              placeholder="Buscar por código EAN, nombre o marca..."
              aria-label="Buscar productos"
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-8 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
            />
            {search && (
              <button
                type="button"
                onClick={() => onSearchChange('')}
                aria-label="Limpiar búsqueda"
                className="absolute right-2 top-2 rounded p-0.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
              >
                <X className="h-4 w-4" />
              </button>
            )}
          </div>

          <div
            className="flex flex-wrap items-center gap-1.5"
            role="group"
            aria-label="Filtrar por stock"
          >
            <button
              type="button"
              onClick={() => onStockFilterChange('TODOS')}
              className={`rounded-lg border px-3 py-2 text-xs font-semibold transition ${
                stockFilter === 'TODOS'
                  ? 'border-slate-900 bg-slate-900 text-white'
                  : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              Todos ({counts.todos})
            </button>
            <button
              type="button"
              onClick={() => onStockFilterChange('CRITICOS')}
              className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-2 text-xs font-semibold transition ${
                stockFilter === 'CRITICOS'
                  ? 'border-amber-500 bg-amber-100 text-amber-900'
                  : 'border-slate-300 bg-white text-slate-700 hover:bg-amber-50'
              }`}
            >
              <AlertTriangle className="h-3.5 w-3.5" />
              Críticos ({counts.criticos})
            </button>
            <button
              type="button"
              onClick={() => onStockFilterChange('SIN_STOCK')}
              className={`rounded-lg border px-3 py-2 text-xs font-semibold transition ${
                stockFilter === 'SIN_STOCK'
                  ? 'border-rose-500 bg-rose-100 text-rose-900'
                  : 'border-slate-300 bg-white text-slate-700 hover:bg-rose-50'
              }`}
            >
              Sin stock ({counts.sinStock})
            </button>
          </div>

          <button
            type="button"
            onClick={onToggleExpanded}
            aria-expanded={isExpanded}
            aria-controls="inventory-advanced-filters"
            className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-2 text-xs font-semibold transition ${
              isExpanded || activeAdvancedCount > 0
                ? 'border-emerald-600 bg-emerald-50 text-emerald-800'
                : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
            }`}
          >
            <SlidersHorizontal className="h-3.5 w-3.5" />
            <span>
              Filtros{activeAdvancedCount > 0 ? ` (${activeAdvancedCount})` : ''}
            </span>
            {isExpanded ? (
              <ChevronUp className="h-3.5 w-3.5" />
            ) : (
              <ChevronDown className="h-3.5 w-3.5" />
            )}
          </button>

          <label className="flex cursor-pointer select-none items-center gap-2 text-xs text-slate-600">
            <input
              type="checkbox"
              checked={includeHidden}
              onChange={(e) => onIncludeHiddenChange(e.target.checked)}
              className="rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
            />
            Mostrar ocultos
          </label>

          {hasAnyActiveFilter && (
            <button
              type="button"
              onClick={onClearAll}
              className="inline-flex items-center gap-1 rounded-lg px-2.5 py-2 text-xs font-semibold text-slate-600 transition hover:bg-slate-100 hover:text-slate-900"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              Limpiar filtros
            </button>
          )}
        </div>

        {/* Panel desplegable de filtros avanzados */}
        {isExpanded && (
          <div
            id="inventory-advanced-filters"
            className="mt-3 space-y-3 border-t border-slate-100 pt-3"
          >
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4 xl:grid-cols-5">
              <div>
                <label
                  htmlFor="filter-categoria"
                  className="mb-1 block text-[11px] font-semibold uppercase tracking-wide text-slate-500"
                >
                  Categoría
                </label>
                <select
                  id="filter-categoria"
                  value={advancedFilters.categoriaId ?? ''}
                  onChange={(e) =>
                    updateFilter(
                      'categoriaId',
                      e.target.value ? Number(e.target.value) : null
                    )
                  }
                  className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                >
                  <option value="">Todas</option>
                  {categories.map((cat) => (
                    <option key={cat.id} value={cat.id}>
                      {cat.nombre}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label
                  htmlFor="filter-marca"
                  className="mb-1 block text-[11px] font-semibold uppercase tracking-wide text-slate-500"
                >
                  Marca
                </label>
                <select
                  id="filter-marca"
                  value={advancedFilters.marcaId ?? ''}
                  onChange={(e) =>
                    updateFilter('marcaId', e.target.value ? Number(e.target.value) : null)
                  }
                  className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                >
                  <option value="">Todas</option>
                  {brands.map((brand) => (
                    <option key={brand.id} value={brand.id}>
                      {brand.nombre}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label
                  htmlFor="filter-proveedor"
                  className="mb-1 block text-[11px] font-semibold uppercase tracking-wide text-slate-500"
                >
                  Proveedor
                </label>
                <select
                  id="filter-proveedor"
                  value={String(advancedFilters.proveedorFilter)}
                  onChange={(e) => handleProveedorChange(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                >
                  <option value="ALL">Todos</option>
                  <option value="SIN_PROVEEDOR">Sin proveedor</option>
                  {suppliers.map((sup) => (
                    <option key={sup.id} value={sup.id}>
                      {sup.nombre}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label
                  htmlFor="filter-ubicacion"
                  className="mb-1 block text-[11px] font-semibold uppercase tracking-wide text-slate-500"
                >
                  Ubicación
                </label>
                <select
                  id="filter-ubicacion"
                  value={advancedFilters.ubicacion}
                  onChange={(e) => updateFilter('ubicacion', e.target.value)}
                  className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                >
                  <option value="">Todas</option>
                  {locations.map((loc) => (
                    <option key={loc} value={loc}>
                      {loc}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label
                  htmlFor="filter-sort"
                  className="mb-1 block text-[11px] font-semibold uppercase tracking-wide text-slate-500"
                >
                  Ordenar por
                </label>
                <select
                  id="filter-sort"
                  value={advancedFilters.sortBy}
                  onChange={(e) =>
                    updateFilter('sortBy', e.target.value as InventorySortOption)
                  }
                  className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                >
                  {SORT_OPTIONS.map((opt) => (
                    <option key={opt} value={opt}>
                      {SORT_OPTION_LABELS[opt]}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-x-5 gap-y-2 border-t border-slate-100 pt-2.5">
              <span className="text-[11px] font-semibold uppercase tracking-wide text-slate-500">
                Calidad de datos:
              </span>
              <label className="flex cursor-pointer select-none items-center gap-1.5 text-xs text-slate-700">
                <input
                  type="checkbox"
                  checked={advancedFilters.sinPrecio}
                  onChange={(e) => updateFilter('sinPrecio', e.target.checked)}
                  className="rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
                />
                Sin precio ($ 0 o sin costo)
              </label>
              <label className="flex cursor-pointer select-none items-center gap-1.5 text-xs text-slate-700">
                <input
                  type="checkbox"
                  checked={advancedFilters.sinImagen}
                  onChange={(e) => updateFilter('sinImagen', e.target.checked)}
                  className="rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
                />
                Sin imagen (url vacía)
              </label>
              <label className="flex cursor-pointer select-none items-center gap-1.5 text-xs text-slate-700">
                <input
                  type="checkbox"
                  checked={advancedFilters.sinStockMinimo}
                  onChange={(e) => updateFilter('sinStockMinimo', e.target.checked)}
                  className="rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
                />
                Sin stock mínimo configurado
              </label>
            </div>
          </div>
        )}
      </div>

      {/* Resumen visual de filtros activos y conteo */}
      <div className="flex flex-wrap items-center justify-between gap-2 px-1">
        <div className="flex min-w-0 flex-wrap items-center gap-1.5">
          {activeChips.map((chip) => (
            <span
              key={chip.key}
              className="inline-flex items-center gap-1 rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-0.5 text-[11px] font-medium text-emerald-800"
            >
              {chip.label}
              <button
                type="button"
                onClick={chip.onRemove}
                aria-label={`Quitar filtro ${chip.label}`}
                className="rounded-full p-0.5 text-emerald-700 hover:bg-emerald-100 hover:text-emerald-950"
              >
                <X className="h-3 w-3" />
              </button>
            </span>
          ))}
        </div>
        <p className="text-xs text-slate-500">
          Mostrando <span className="font-semibold text-slate-800">{counts.shown}</span> de{' '}
          <span className="font-semibold text-slate-800">{counts.total}</span> productos
          {counts.loaded < counts.total && (
            <span className="ml-1 text-[11px] text-amber-700">
              (primeros {counts.loaded} cargados)
            </span>
          )}
        </p>
      </div>
    </div>
  );
}
