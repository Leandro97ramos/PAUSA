import type { ProductItem, StockStatus } from '../types/inventory.types';

export type StockFilter = 'TODOS' | 'CRITICOS' | 'SIN_STOCK';

export type SupplierFilter = 'ALL' | 'SIN_PROVEEDOR' | number;

export type InventorySortOption =
  | 'NOMBRE_ASC'
  | 'NOMBRE_DESC'
  | 'STOCK_ASC'
  | 'STOCK_DESC'
  | 'PRECIO_ASC'
  | 'PRECIO_DESC'
  | 'MARGEN_ASC';

export interface InventoryAdvancedFilters {
  categoriaId: number | null;
  marcaId: number | null;
  proveedorFilter: SupplierFilter;
  ubicacion: string;
  sinPrecio: boolean;
  sinImagen: boolean;
  sinStockMinimo: boolean;
  sortBy: InventorySortOption;
}

export const DEFAULT_ADVANCED_FILTERS: InventoryAdvancedFilters = {
  categoriaId: null,
  marcaId: null,
  proveedorFilter: 'ALL',
  ubicacion: '',
  sinPrecio: false,
  sinImagen: false,
  sinStockMinimo: false,
  sortBy: 'NOMBRE_ASC',
};

export const SORT_OPTION_LABELS: Record<InventorySortOption, string> = {
  NOMBRE_ASC: 'Nombre (A–Z)',
  NOMBRE_DESC: 'Nombre (Z–A)',
  STOCK_ASC: 'Stock (menor a mayor)',
  STOCK_DESC: 'Stock (mayor a menor)',
  PRECIO_ASC: 'Precio final (menor a mayor)',
  PRECIO_DESC: 'Precio final (mayor a menor)',
  MARGEN_ASC: 'Margen (menor a mayor)',
};

export function isCriticalStock(item: ProductItem): boolean {
  return (
    item.stock_minimo != null &&
    item.stock_minimo > 0 &&
    item.stock_actual <= item.stock_minimo
  );
}

export function isOutOfStock(item: ProductItem): boolean {
  return item.stock_actual <= 0;
}

export function resolveStockStatus(item: ProductItem): StockStatus {
  if (isOutOfStock(item)) return 'SIN_STOCK';
  if (isCriticalStock(item)) return 'CRITICO';
  return 'NORMAL';
}

export function isMissingPrice(item: ProductItem): boolean {
  return item.precio_lista_1 <= 0 || item.precio_costo <= 0;
}

export function isMissingImage(item: ProductItem): boolean {
  return !item.imagen_url || item.imagen_url.trim() === '';
}

export function isMissingMinStock(item: ProductItem): boolean {
  return item.stock_minimo == null || item.stock_minimo <= 0;
}

/**
 * Obtiene el margen % de la Lista 1 del producto.
 * Si no viene explícito en listas_precios, lo calcula a partir de costo y precio_lista_1.
 */
export function resolveProductMargin(item: ProductItem): number | null {
  const list1 = item.listas_precios.find((l) => l.nro_lista === 1);
  if (list1?.margen_utilidad != null && Number.isFinite(Number(list1.margen_utilidad))) {
    return Number(list1.margen_utilidad);
  }
  if (item.precio_costo > 0 && item.precio_lista_1 >= 0) {
    return (item.precio_lista_1 / item.precio_costo - 1) * 100;
  }
  return null;
}

// Normalización y tokenización alineada con ProductSearchSpecification.java (POS/Ventas)
const MAX_SEARCH_TOKENS = 6;
const COMBINING_MARKS_REGEX = /\p{M}+/gu;
const EDGE_PUNCTUATION_REGEX = /^[.,;:/-]+|[.,;:/-]+$/g;
const SEPARATOR_CHARS_REGEX = /[-/()]/g;

export function normalizeSearchText(input: string | null | undefined): string {
  if (!input) return '';
  return input
    .normalize('NFD')
    .replace(COMBINING_MARKS_REGEX, '')
    .toLowerCase()
    .replace(SEPARATOR_CHARS_REGEX, ' ');
}

export function tokenizeSearchQuery(rawQuery: string): string[] {
  const trimmed = rawQuery.trim();
  if (!trimmed) return [];

  const unique = new Set<string>();
  for (const part of trimmed.split(/\s+/)) {
    const cleaned = normalizeSearchText(part).trim().replace(EDGE_PUNCTUATION_REGEX, '');
    if (cleaned) {
      unique.add(cleaned);
      if (unique.size >= MAX_SEARCH_TOKENS) break;
    }
  }
  return Array.from(unique);
}

/**
 * Coincidencia multi-token por inicio de palabra, tolerante a tildes y puntuación,
 * buscando en nombre, marca y codigo_barras (o código de barras exacto).
 */
export function matchesProductSearch(
  item: ProductItem,
  rawQuery: string,
  brandNameById: Map<number, string>
): boolean {
  const trimmed = rawQuery.trim();
  if (!trimmed) return true;

  const tokens = tokenizeSearchQuery(trimmed);
  if (tokens.length === 0) return true;

  if (item.codigo_barras.toLowerCase() === trimmed.toLowerCase()) {
    return true;
  }

  const brandName = brandNameById.get(item.marca_config_id) ?? '';
  const haystack = ` ${normalizeSearchText(`${item.nombre} ${brandName} ${item.codigo_barras}`)}`;

  return tokens.every((token) => haystack.includes(` ${token}`));
}

export function countActiveAdvancedFilters(filters: InventoryAdvancedFilters): number {
  let count = 0;
  if (filters.categoriaId !== null) count += 1;
  if (filters.marcaId !== null) count += 1;
  if (filters.proveedorFilter !== 'ALL') count += 1;
  if (filters.ubicacion !== '') count += 1;
  if (filters.sinPrecio) count += 1;
  if (filters.sinImagen) count += 1;
  if (filters.sinStockMinimo) count += 1;
  if (filters.sortBy !== DEFAULT_ADVANCED_FILTERS.sortBy) count += 1;
  return count;
}

export function matchesAdvancedFilters(
  item: ProductItem,
  filters: InventoryAdvancedFilters
): boolean {
  if (filters.categoriaId !== null && item.categoria_config_id !== filters.categoriaId) {
    return false;
  }
  if (filters.marcaId !== null && item.marca_config_id !== filters.marcaId) {
    return false;
  }
  if (filters.proveedorFilter === 'SIN_PROVEEDOR') {
    if (item.proveedor_id !== null) return false;
  } else if (filters.proveedorFilter !== 'ALL') {
    if (item.proveedor_id !== filters.proveedorFilter) return false;
  }
  if (filters.ubicacion !== '') {
    const normalizedItemLoc = (item.ubicacion ?? '').trim();
    if (normalizedItemLoc !== filters.ubicacion) return false;
  }
  if (filters.sinPrecio && !isMissingPrice(item)) {
    return false;
  }
  if (filters.sinImagen && !isMissingImage(item)) {
    return false;
  }
  if (filters.sinStockMinimo && !isMissingMinStock(item)) {
    return false;
  }
  return true;
}

export function sortInventoryItems(
  items: ProductItem[],
  sortBy: InventorySortOption
): ProductItem[] {
  const sorted = [...items];
  sorted.sort((a, b) => {
    switch (sortBy) {
      case 'NOMBRE_ASC':
        return a.nombre.localeCompare(b.nombre, 'es', { sensitivity: 'base' });
      case 'NOMBRE_DESC':
        return b.nombre.localeCompare(a.nombre, 'es', { sensitivity: 'base' });
      case 'STOCK_ASC':
        return a.stock_actual - b.stock_actual;
      case 'STOCK_DESC':
        return b.stock_actual - a.stock_actual;
      case 'PRECIO_ASC':
        return a.precio_lista_1 - b.precio_lista_1;
      case 'PRECIO_DESC':
        return b.precio_lista_1 - a.precio_lista_1;
      case 'MARGEN_ASC': {
        const marginA = resolveProductMargin(a);
        const marginB = resolveProductMargin(b);
        if (marginA === null && marginB === null) {
          return a.nombre.localeCompare(b.nombre, 'es', { sensitivity: 'base' });
        }
        if (marginA === null) return 1;
        if (marginB === null) return -1;
        return marginA - marginB;
      }
    }
  });
  return sorted;
}

export function extractUniqueLocations(items: ProductItem[], currentSelected: string): string[] {
  const set = new Set<string>();
  for (const item of items) {
    const loc = item.ubicacion?.trim();
    if (loc) set.add(loc);
  }
  if (currentSelected.trim()) {
    set.add(currentSelected.trim());
  }
  return Array.from(set).sort((a, b) => a.localeCompare(b, 'es', { sensitivity: 'base' }));
}
