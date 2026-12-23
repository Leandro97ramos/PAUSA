import { useState } from 'react';
import {
  AlertTriangle,
  Package,
  Pencil,
  Percent,
  Plus,
  Search,
  Trash2,
  Upload,
} from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { ProductThumbnail } from '../../pos/components/ProductThumbnail';
import { BulkPriceUpdateModal } from '../components/BulkPriceUpdateModal';
import { ImportCsvModal } from '../components/ImportCsvModal';
import { ProductDrawer } from '../components/ProductDrawer';
import { StockAlerts } from '../components/StockAlerts';
import { useInventoryList, useDeactivateProduct } from '../hooks/useInventory';
import type { ProductItem, StockStatus } from '../types/inventory.types';

type StockFilter = 'TODOS' | 'CRITICOS' | 'SIN_STOCK';

function isCriticalStock(item: ProductItem): boolean {
  return (
    item.stock_minimo != null &&
    item.stock_minimo > 0 &&
    item.stock_actual <= item.stock_minimo
  );
}

function isOutOfStock(item: ProductItem): boolean {
  return item.stock_actual <= 0;
}

function resolveStockStatus(item: ProductItem): StockStatus {
  if (isOutOfStock(item)) return 'SIN_STOCK';
  if (isCriticalStock(item)) return 'CRITICO';
  return 'NORMAL';
}

export function InventoryPage() {
  const [search, setSearch] = useState('');
  const [stockFilter, setStockFilter] = useState<StockFilter>('TODOS');
  const [includeHidden, setIncludeHidden] = useState(false);
  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [drawerProduct, setDrawerProduct] = useState<ProductItem | null | undefined>(undefined);
  const [showBulkModal, setShowBulkModal] = useState(false);
  const [showImportCsvModal, setShowImportCsvModal] = useState(false);

  const { data, isLoading, isError, error } = useInventoryList(search, false, includeHidden);
  const deactivateProduct = useDeactivateProduct();

  const items = data?.items ?? [];
  const filteredItems = items.filter((item) => {
    if (stockFilter === 'CRITICOS') return isCriticalStock(item);
    if (stockFilter === 'SIN_STOCK') return isOutOfStock(item);
    return true;
  });
  const selectedProducts = filteredItems.filter((item) => selectedIds.includes(item.id));
  const valorizacionTotalStock = items.reduce(
    (acc, item) => acc + item.precio_costo * Math.max(0, item.stock_actual),
    0
  );
  const cantidadCriticos = items.filter(isCriticalStock).length;
  const cantidadSinStock = items.filter(isOutOfStock).length;
  const showSuggestedColumn = stockFilter !== 'TODOS';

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
    <div className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-200 pb-4">
        <div>
          <div className="flex items-center gap-3">
            <Package className="h-6 w-6 text-emerald-700" />
            <h1 className="text-2xl font-bold text-slate-900">Inventario y Precios</h1>
            <span className="rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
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
            onClick={() => setShowImportCsvModal(true)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Upload className="h-4 w-4" />
            Importar CSV
          </button>
          <button
            type="button"
            disabled={selectedIds.length === 0}
            onClick={() => setShowBulkModal(true)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
          >
            <Percent className="h-4 w-4" />
            Aumento Masivo ({selectedIds.length})
          </button>
          <button
            type="button"
            onClick={() => setDrawerProduct(null)}
            className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
          >
            <Plus className="h-4 w-4" />
            Nuevo Producto
          </button>
        </div>
      </header>

      {/* KPIs */}
      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <span className="text-xs font-medium text-slate-500">Valor total en Stock</span>
          <p className="mt-1 text-xl font-bold text-slate-900">
            {formatCurrencyARS(valorizacionTotalStock)}
          </p>
        </div>
        <div className="rounded-xl border border-amber-200 bg-amber-50/50 p-4 shadow-sm">
          <span className="text-xs font-medium text-amber-800">Stock Crítico</span>
          <p className="mt-1 text-xl font-bold text-amber-900">
            {cantidadCriticos} artículos
          </p>
        </div>
        <div className="rounded-xl border border-rose-200 bg-rose-50/50 p-4 shadow-sm">
          <span className="text-xs font-medium text-rose-800">Sin Stock</span>
          <p className="mt-1 text-xl font-bold text-rose-900">
            {cantidadSinStock} artículos
          </p>
        </div>
      </div>

      {/* Filtros */}
      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-slate-200 bg-white p-3 shadow-sm">
        <div className="relative flex-1">
          <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Buscar por código EAN o nombre..."
            className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-emerald-500 focus:outline-none"
          />
        </div>
        <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Filtrar por stock">
          <button
            type="button"
            onClick={() => setStockFilter('TODOS')}
            className={`rounded-lg border px-3 py-2 text-xs font-semibold transition ${
              stockFilter === 'TODOS'
                ? 'border-slate-900 bg-slate-900 text-white'
                : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
            }`}
          >
            Todos ({items.length})
          </button>
          <button
            type="button"
            onClick={() => setStockFilter('CRITICOS')}
            className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-2 text-xs font-semibold transition ${
              stockFilter === 'CRITICOS'
                ? 'border-amber-500 bg-amber-100 text-amber-900'
                : 'border-slate-300 bg-white text-slate-700 hover:bg-amber-50'
            }`}
          >
            <AlertTriangle className="h-3.5 w-3.5" />
            Críticos ({cantidadCriticos})
          </button>
          <button
            type="button"
            onClick={() => setStockFilter('SIN_STOCK')}
            className={`rounded-lg border px-3 py-2 text-xs font-semibold transition ${
              stockFilter === 'SIN_STOCK'
                ? 'border-rose-500 bg-rose-100 text-rose-900'
                : 'border-slate-300 bg-white text-slate-700 hover:bg-rose-50'
            }`}
          >
            Sin stock ({cantidadSinStock})
          </button>
        </div>
        <label className="flex items-center gap-2 text-xs text-slate-600">
          <input
            type="checkbox"
            checked={includeHidden}
            onChange={(e) => setIncludeHidden(e.target.checked)}
          />
          Mostrar ocultos
        </label>
      </div>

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
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="p-3">
                    <input
                      type="checkbox"
                      checked={selectedIds.length === filteredItems.length && filteredItems.length > 0}
                      onChange={toggleAll}
                    />
                  </th>
                  <th className="p-3">EAN / Producto</th>
                  <th className="p-3">Costo</th>
                  <th className="p-3">Lista 1</th>
                  <th className="p-3">Stock</th>
                  <th className="p-3">Estado</th>
                  {showSuggestedColumn && <th className="p-3">Sugerido a pedir</th>}
                  <th className="p-3">Antig. Precio</th>
                  <th className="p-3 text-right">Acciones</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {filteredItems.map((item) => {
                  const suggestedQty =
                    item.stock_ideal > 0 ? Math.max(0, item.stock_ideal - item.stock_actual) : null;
                  return (
                  <tr
                    key={item.id}
                    className={`hover:bg-slate-50 ${!item.visible ? 'opacity-50' : ''}`}
                  >
                    <td className="p-3">
                      <input
                        type="checkbox"
                        checked={selectedIds.includes(item.id)}
                        onChange={() => toggleSelection(item.id)}
                      />
                    </td>
                    <td className="p-3">
                      <button
                        type="button"
                        onClick={() => setDrawerProduct(item)}
                        className="flex items-center gap-3 text-left hover:underline"
                      >
                        <ProductThumbnail
                          src={item.imagen_url}
                          alt={item.nombre}
                          className="h-10 w-10"
                          iconClassName="h-5 w-5"
                        />
                        <div className="min-w-0">
                          <p className="font-semibold text-slate-900">{item.nombre}</p>
                          <p className="font-mono text-xs text-slate-500">{item.codigo_barras}</p>
                        </div>
                      </button>
                    </td>
                    <td className="p-3 text-slate-600">{formatCurrencyARS(item.precio_costo)}</td>
                    <td className="p-3 font-bold text-slate-900">
                      {formatCurrencyARS(item.precio_lista_1)}
                    </td>
                    <td className="p-3 font-semibold text-slate-800">{item.stock_actual}</td>
                    <td className="p-3">
                      <StockAlerts
                        status={resolveStockStatus(item)}
                        stockActual={item.stock_actual}
                        stockIdeal={item.stock_ideal}
                      />
                    </td>
                    {showSuggestedColumn && (
                      <td className="p-3 text-xs font-semibold text-slate-700">
                        {suggestedQty !== null ? `${suggestedQty} u.` : '—'}
                      </td>
                    )}
                    <td className="p-3 text-xs text-slate-600">
                      {item.dias_desde_cambio_precio} días
                    </td>
                    <td className="p-3 text-right">
                      <div className="inline-flex items-center justify-end gap-1">
                        <button
                          type="button"
                          onClick={() => setDrawerProduct(item)}
                          title="Editar producto"
                          className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100"
                        >
                          <Pencil className="h-3.5 w-3.5 text-slate-600" />
                          Editar
                        </button>
                        <button
                          type="button"
                          disabled={!item.visible || deactivateProduct.isPending}
                          onClick={() => {
                            if (
                              window.confirm(
                                `¿Querés eliminar (dar de baja lógica) el producto "${item.nombre}"? No se borrarán sus ventas históricas.`
                              )
                            ) {
                              deactivateProduct.mutate(item.id);
                            }
                          }}
                          title={
                            item.visible
                              ? 'Eliminar (baja lógica, visible = false)'
                              : 'Producto eliminado (oculto)'
                          }
                          className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-medium text-rose-700 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-40"
                        >
                          <Trash2 className="h-3.5 w-3.5 text-rose-600" />
                          Eliminar
                        </button>
                      </div>
                    </td>
                  </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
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
    </div>
  );
}
