import { useMemo, useState } from 'react';
import {
  CheckCircle2,
  ClipboardList,
  Package,
  PackagePlus,
  Pencil,
  Percent,
  Plus,
  RotateCcw,
  Trash2,
  Upload,
} from 'lucide-react';
import { LazyLoadFooter } from '../../../shared/components/LazyLoadFooter';
import { FeatureGate } from '../../../shared/components/subscription/FeatureGate';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { useSubscription } from '../../../shared/hooks/useSubscription';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useSuppliersQuery } from '../../contacts/hooks/useContacts';
import { ProductThumbnail } from '../../pos/components/ProductThumbnail';
import { BulkPriceUpdateModal } from '../components/BulkPriceUpdateModal';
import { ImportCsvModal } from '../components/ImportCsvModal';
import { InventoryFilterBar } from '../components/InventoryFilterBar';
import { ProductDrawer } from '../components/ProductDrawer';
import { StockAlerts } from '../components/StockAlerts';
import { StockRestockModal, type RestockInitialItem } from '../components/StockRestockModal';
import { SupplierOrderModal } from '../components/SupplierOrderModal';
import { useInventoryList, useDeactivateProduct, useReactivateProduct } from '../hooks/useInventory';
import type { ProductItem, RestockProductsResponse } from '../types/inventory.types';
import {
  countActiveAdvancedFilters,
  DEFAULT_ADVANCED_FILTERS,
  extractUniqueLocations,
  isCriticalStock,
  isOutOfStock,
  matchesAdvancedFilters,
  matchesProductSearch,
  resolveStockStatus,
  sortInventoryItems,
  type InventoryAdvancedFilters,
  type StockFilter,
} from '../utils/inventoryFilters';

const SEARCH_DEBOUNCE_MS = 200;

export function InventoryPage() {
  const [search, setSearch] = useState('');
  const debouncedSearchRaw = useDebouncedValue(search, SEARCH_DEBOUNCE_MS);
  const debouncedSearch = debouncedSearchRaw.trim();
  const [stockFilter, setStockFilter] = useState<StockFilter>('TODOS');
  const [includeHidden, setIncludeHidden] = useState(false);
  const [advancedFilters, setAdvancedFilters] = useState<InventoryAdvancedFilters>(
    DEFAULT_ADVANCED_FILTERS
  );
  const [filtersExpanded, setFiltersExpanded] = useState(false);
  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [drawerProduct, setDrawerProduct] = useState<ProductItem | null | undefined>(undefined);
  const [showBulkModal, setShowBulkModal] = useState(false);
  const [showImportCsvModal, setShowImportCsvModal] = useState(false);
  const [showOrderModal, setShowOrderModal] = useState(false);
  const [restockModalState, setRestockModalState] = useState<{
    open: boolean;
    proveedorId: number | null;
    items: RestockInitialItem[];
  }>({ open: false, proveedorId: null, items: [] });
  const [restockBanner, setRestockBanner] = useState<RestockProductsResponse | null>(null);

  const { data: categoriesCatalogue } = useCatalogue('CATEGORIAS', false);
  const { data: brandsCatalogue } = useCatalogue('MARCAS', false);
  const { data: suppliers = [] } = useSuppliersQuery();
  const { subscription, isLoading: isSubLoading, hasFeature } = useSubscription();
  const catalogoMaestroDisabled =
    !isSubLoading && Boolean(subscription) && !hasFeature('catalogo_maestro');

  const categories = useMemo(
    () => categoriesCatalogue?.items ?? [],
    [categoriesCatalogue]
  );
  const brands = useMemo(() => brandsCatalogue?.items ?? [], [brandsCatalogue]);
  const brandNameById = useMemo(() => {
    const map = new Map<number, string>();
    for (const brand of brands) {
      map.set(brand.id, brand.nombre);
    }
    return map;
  }, [brands]);

  const { data, isLoading, isError, error } = useInventoryList(
    debouncedSearch,
    false,
    includeHidden,
    {
      categoriaId: advancedFilters.categoriaId,
      marcaId: advancedFilters.marcaId,
    }
  );
  const deactivateProduct = useDeactivateProduct();
  const reactivateProduct = useReactivateProduct();

  const items = useMemo(() => data?.items ?? [], [data]);
  const totalBackendElements = data?.totalElements ?? items.length;

  const locations = useMemo(
    () => extractUniqueLocations(items, advancedFilters.ubicacion),
    [items, advancedFilters.ubicacion]
  );

  // Mientras el debounce alcanza la búsqueda actual, filtramos en cliente para respuesta inmediata
  const searchActiveMismatch = search.trim() !== debouncedSearch;

  const baseFilteredItems = useMemo(
    () =>
      items.filter((item) => {
        if (searchActiveMismatch && !matchesProductSearch(item, search, brandNameById)) {
          return false;
        }
        return matchesAdvancedFilters(item, advancedFilters);
      }),
    [items, searchActiveMismatch, search, brandNameById, advancedFilters]
  );

  const cantidadTodos = baseFilteredItems.length;
  const cantidadCriticos = useMemo(
    () => baseFilteredItems.filter(isCriticalStock).length,
    [baseFilteredItems]
  );
  const cantidadSinStock = useMemo(
    () => baseFilteredItems.filter(isOutOfStock).length,
    [baseFilteredItems]
  );
  const cantidadParaPedir = useMemo(
    () =>
      items.filter((item) => item.visible && (isOutOfStock(item) || isCriticalStock(item))).length,
    [items]
  );

  const filteredItems = useMemo(() => {
    const byStock = baseFilteredItems.filter((item) => {
      if (stockFilter === 'CRITICOS') return isCriticalStock(item);
      if (stockFilter === 'SIN_STOCK') return isOutOfStock(item);
      return true;
    });
    return sortInventoryItems(byStock, advancedFilters.sortBy);
  }, [baseFilteredItems, stockFilter, advancedFilters.sortBy]);

  const lazyResetKey = useMemo(
    () =>
      JSON.stringify([
        debouncedSearch,
        search.trim(),
        stockFilter,
        includeHidden,
        advancedFilters,
      ]),
    [debouncedSearch, search, stockFilter, includeHidden, advancedFilters]
  );

  const {
    visibleItems: visibleInventoryItems,
    visibleCount: visibleInventoryCount,
    totalCount: totalInventoryCount,
    hasMore: hasMoreInventory,
    sentinelRef: inventorySentinelRef,
    loadMore: loadMoreInventory,
  } = useLazyLoadList(filteredItems, {
    batchSize: 25,
    resetKey: lazyResetKey,
  });

  const selectedProducts = filteredItems.filter((item) => selectedIds.includes(item.id));
  const valorizacionTotalVisible = useMemo(
    () =>
      items.reduce(
        (acc, item) => acc + item.precio_costo * Math.max(0, item.stock_actual),
        0
      ),
    [items]
  );
  const valorizacionFiltrada = useMemo(
    () =>
      filteredItems.reduce(
        (acc, item) => acc + item.precio_costo * Math.max(0, item.stock_actual),
        0
      ),
    [filteredItems]
  );

  const activeAdvancedCount = countActiveAdvancedFilters(advancedFilters);
  const isResultFiltered =
    search.trim() !== '' ||
    stockFilter !== 'TODOS' ||
    includeHidden ||
    activeAdvancedCount > 0;
  const isKpiFiltered =
    search.trim() !== '' || stockFilter !== 'TODOS' || activeAdvancedCount > 0;
  const showSuggestedColumn = stockFilter !== 'TODOS';

  const handleClearAllFilters = () => {
    setSearch('');
    setStockFilter('TODOS');
    setIncludeHidden(false);
    setAdvancedFilters(DEFAULT_ADVANCED_FILTERS);
    setSelectedIds([]);
  };

  const toggleSelection = (id: number) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const toggleAll = () => {
    if (selectedIds.length === filteredItems.length) {
      setSelectedIds([]);
    } else {
      setSelectedIds(filteredItems.map((i) => i.id));
    }
  };

  return (
    <div className="min-w-0 space-y-5">
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <Package className="h-6 w-6 shrink-0 text-emerald-700" />
            <h1 className="text-xl font-bold text-slate-900 sm:text-2xl">Inventario y Precios</h1>
            <span className="shrink-0 rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+S
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Catálogo maestro, 5 listas de precios y semáforo de stock (Módulo 01.4).
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setShowOrderModal(true)}
            className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-amber-300 bg-amber-50 px-3.5 py-2 text-sm font-semibold text-amber-900 hover:bg-amber-100"
          >
            <ClipboardList className="h-4 w-4 shrink-0" />
            Armar Pedido
            {cantidadParaPedir > 0 && (
              <span className="rounded-full bg-amber-600 px-1.5 py-0.5 text-xs font-bold text-white">
                {cantidadParaPedir}
              </span>
            )}
          </button>
          <button
            type="button"
            onClick={() =>
              setRestockModalState({ open: true, proveedorId: null, items: [] })
            }
            className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-emerald-300 bg-emerald-50 px-3.5 py-2 text-sm font-semibold text-emerald-800 hover:bg-emerald-100"
          >
            <PackagePlus className="h-4 w-4 shrink-0" />
            + Ingreso de Mercadería
          </button>
          <button
            type="button"
            onClick={() => setShowImportCsvModal(true)}
            className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Upload className="h-4 w-4 shrink-0" />
            Importar CSV
          </button>
          <button
            type="button"
            disabled={selectedIds.length === 0}
            onClick={() => setShowBulkModal(true)}
            className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
          >
            <Percent className="h-4 w-4 shrink-0" />
            Aumento Masivo ({selectedIds.length})
          </button>
          <button
            type="button"
            onClick={() => setDrawerProduct(null)}
            className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
          >
            <Plus className="h-4 w-4 shrink-0" />
            Nuevo Producto
          </button>
        </div>
      </header>

      {catalogoMaestroDisabled && (
        <FeatureGate feature="catalogo_maestro" variant="banner" />
      )}

      {restockBanner && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-900">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-600" />
            <span>
              Ingreso registrado: <strong>{restockBanner.productos_actualizados}</strong> producto(s),{' '}
              <strong>{restockBanner.total_unidades_ingresadas}</strong> unidades por un total estimado de{' '}
              <strong>{formatCurrencyARS(restockBanner.monto_total_estimado)}</strong>.
            </span>
          </div>
          <button
            type="button"
            onClick={() => setRestockBanner(null)}
            className="text-xs font-semibold text-emerald-700 hover:underline"
          >
            Ocultar
          </button>
        </div>
      )}

      {/* KPIs */}
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
        <div className="min-w-0 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-sm font-medium text-slate-500">Valor total en Stock</span>
            {isKpiFiltered && (
              <span className="rounded-full bg-emerald-50 px-2 py-0.5 text-xs font-semibold text-emerald-700">
                Según filtros
              </span>
            )}
          </div>
          <p className="mt-1 text-2xl font-extrabold tabular-nums text-slate-900">
            {formatCurrencyARS(isKpiFiltered ? valorizacionFiltrada : valorizacionTotalVisible)}
          </p>
          {isKpiFiltered && (
            <p className="mt-0.5 text-xs tabular-nums text-slate-500">
              Total listado visible: {formatCurrencyARS(valorizacionTotalVisible)}
            </p>
          )}
        </div>
        <div className="min-w-0 rounded-xl border border-amber-200 bg-amber-50/50 p-4 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-sm font-medium text-amber-800">Stock Crítico</span>
            {isKpiFiltered && (
              <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-800">
                Según filtros
              </span>
            )}
          </div>
          <p className="mt-1 text-2xl font-extrabold tabular-nums text-amber-900">
            {cantidadCriticos} artículos
          </p>
        </div>
        <div className="min-w-0 rounded-xl border border-rose-200 bg-rose-50/50 p-4 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-sm font-medium text-rose-800">Sin Stock</span>
            {isKpiFiltered && (
              <span className="rounded-full bg-rose-100 px-2 py-0.5 text-xs font-semibold text-rose-800">
                Según filtros
              </span>
            )}
          </div>
          <p className="mt-1 text-2xl font-extrabold tabular-nums text-rose-900">
            {cantidadSinStock} artículos
          </p>
        </div>
      </div>

      {/* Filtros */}
      <InventoryFilterBar
        search={search}
        onSearchChange={setSearch}
        stockFilter={stockFilter}
        onStockFilterChange={setStockFilter}
        includeHidden={includeHidden}
        onIncludeHiddenChange={setIncludeHidden}
        advancedFilters={advancedFilters}
        onAdvancedFiltersChange={setAdvancedFilters}
        isExpanded={filtersExpanded}
        onToggleExpanded={() => setFiltersExpanded((prev) => !prev)}
        onClearAll={handleClearAllFilters}
        hasAnyActiveFilter={isResultFiltered}
        categories={categories}
        brands={brands}
        suppliers={suppliers}
        locations={locations}
        counts={{
          todos: cantidadTodos,
          criticos: cantidadCriticos,
          sinStock: cantidadSinStock,
          shown: filteredItems.length,
          total: totalBackendElements,
          loaded: items.length,
        }}
      />

      {/* Tabla */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {isLoading ? (
          <p className="p-6 text-sm text-slate-500">Cargando inventario...</p>
        ) : isError ? (
          <p className="p-6 text-sm text-rose-600">
            {error instanceof Error ? error.message : 'Error al cargar inventario'}
          </p>
        ) : filteredItems.length === 0 ? (
          <p className="p-6 text-sm text-slate-500">
            {items.length === 0
              ? 'No hay productos cargados aún.'
              : 'No hay productos para el filtro seleccionado.'}
          </p>
        ) : (
          <div className="w-full overflow-x-auto">
            <table className="min-w-[780px] w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="whitespace-nowrap p-3">
                    <input
                      type="checkbox"
                      checked={selectedIds.length === filteredItems.length && filteredItems.length > 0}
                      onChange={toggleAll}
                    />
                  </th>
                  <th className="whitespace-nowrap p-3">EAN / Producto</th>
                  <th className="whitespace-nowrap p-3">Costo</th>
                  <th className="whitespace-nowrap p-3">Lista 1</th>
                  <th className="whitespace-nowrap p-3">Stock</th>
                  <th className="whitespace-nowrap p-3">Estado</th>
                  {showSuggestedColumn && <th className="whitespace-nowrap p-3">Sugerido a pedir</th>}
                  <th className="whitespace-nowrap p-3">Antig. Precio</th>
                  <th className="whitespace-nowrap p-3 text-right">Acciones</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {visibleInventoryItems.map((item) => {
                  const suggestedQty =
                    item.stock_ideal > 0 ? Math.max(0, item.stock_ideal - item.stock_actual) : null;
                  return (
                  <tr
                    key={item.id}
                    className={`hover:bg-slate-50 ${!item.visible ? 'opacity-50' : ''}`}
                  >
                    <td className="whitespace-nowrap p-3">
                      <input
                        type="checkbox"
                        checked={selectedIds.includes(item.id)}
                        onChange={() => toggleSelection(item.id)}
                      />
                    </td>
                    <td className="min-w-[200px] max-w-[280px] p-3">
                      <button
                        type="button"
                        onClick={() => setDrawerProduct(item)}
                        className="flex min-w-0 items-center gap-3 text-left hover:underline"
                      >
                        <ProductThumbnail
                          src={item.imagen_url}
                          alt={item.nombre}
                          className="h-10 w-10 shrink-0"
                          iconClassName="h-5 w-5"
                        />
                        <div className="min-w-0">
                          <p className="line-clamp-2 text-base font-semibold text-slate-900">{item.nombre}</p>
                          <p className="truncate font-mono text-xs text-slate-500">{item.codigo_barras}</p>
                        </div>
                      </button>
                    </td>
                    <td className="whitespace-nowrap p-3 text-base tabular-nums text-slate-600">{formatCurrencyARS(item.precio_costo)}</td>
                    <td className="whitespace-nowrap p-3 text-base font-bold tabular-nums text-slate-900">
                      {formatCurrencyARS(item.precio_lista_1)}
                    </td>
                    <td className="whitespace-nowrap p-3 text-base font-semibold tabular-nums text-slate-800">{item.stock_actual}</td>
                    <td className="whitespace-nowrap p-3">
                      <StockAlerts
                        status={resolveStockStatus(item)}
                        stockActual={item.stock_actual}
                        stockIdeal={item.stock_ideal}
                      />
                    </td>
                    {showSuggestedColumn && (
                      <td className="whitespace-nowrap p-3 text-sm font-semibold tabular-nums text-slate-700">
                        {suggestedQty !== null ? `${suggestedQty} u.` : '—'}
                      </td>
                    )}
                    <td className="whitespace-nowrap p-3 text-sm tabular-nums text-slate-600">
                      {item.dias_desde_cambio_precio} días
                    </td>
                    <td className="whitespace-nowrap p-3 text-right">
                      <div className="inline-flex items-center justify-end gap-1">
                        <button
                          type="button"
                          onClick={() => setDrawerProduct(item)}
                          title="Editar producto"
                          className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-sm font-medium text-slate-700 hover:bg-slate-100"
                        >
                          <Pencil className="h-3.5 w-3.5 text-slate-600" />
                          Editar
                        </button>
                        {item.visible ? (
                          <button
                            type="button"
                            disabled={deactivateProduct.isPending}
                            onClick={() => {
                              if (
                                window.confirm(
                                  `¿Querés eliminar (dar de baja lógica) el producto "${item.nombre}"? No se borrarán sus ventas históricas.`
                                )
                              ) {
                                deactivateProduct.mutate(item.id);
                              }
                            }}
                            title="Eliminar (baja lógica, visible = false)"
                            className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-sm font-medium text-rose-700 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-40"
                          >
                            <Trash2 className="h-3.5 w-3.5 text-rose-600" />
                            Eliminar
                          </button>
                        ) : (
                          <button
                            type="button"
                            disabled={reactivateProduct.isPending}
                            onClick={() => {
                              if (
                                window.confirm(
                                  `¿Querés reactivar el producto "${item.nombre}" para que vuelva a estar visible?`
                                )
                              ) {
                                reactivateProduct.mutate(item.id);
                              }
                            }}
                            title="Reactivar producto (visible = true)"
                            className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-sm font-semibold text-emerald-700 hover:bg-emerald-50 disabled:cursor-not-allowed disabled:opacity-40"
                          >
                            <RotateCcw className="h-3.5 w-3.5 text-emerald-600" />
                            Reactivar
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        {!isLoading && !isError && filteredItems.length > 0 && (
          <LazyLoadFooter
            visibleCount={visibleInventoryCount}
            totalCount={totalInventoryCount}
            hasMore={hasMoreInventory}
            sentinelRef={inventorySentinelRef}
            onLoadMore={loadMoreInventory}
            itemLabel="productos"
          />
        )}
      </div>

      {drawerProduct !== undefined && (
        <ProductDrawer product={drawerProduct} onClose={() => setDrawerProduct(undefined)} />
      )}

      {showBulkModal && (
        <BulkPriceUpdateModal
          selectedProducts={selectedProducts}
          onClose={() => {
            setShowBulkModal(false);
            setSelectedIds([]);
          }}
        />
      )}

      {showImportCsvModal && (
        <ImportCsvModal onClose={() => setShowImportCsvModal(false)} />
      )}

      {showOrderModal && (
        <SupplierOrderModal
          suppliers={suppliers}
          onClose={() => setShowOrderModal(false)}
        />
      )}

      {restockModalState.open && (
        <StockRestockModal
          suppliers={suppliers}
          initialProveedorId={restockModalState.proveedorId}
          initialItems={restockModalState.items}
          onClose={() =>
            setRestockModalState({ open: false, proveedorId: null, items: [] })
          }
          onSuccess={(summary) => setRestockBanner(summary)}
        />
      )}
    </div>
  );
}
