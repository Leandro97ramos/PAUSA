import { useEffect, useMemo, useRef, useState } from 'react';
import { Check, ChevronDown, Loader2, Plus, X } from 'lucide-react';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import { useCatalogue, useCreateConfigItem } from '../../../shared/hooks/useSettings';
import type { ConfigItem } from '../types/config.types';

interface BaseProps {
  headerCode: string;
  label?: string;
  placeholder?: string;
  allowCreate?: boolean;
  required?: boolean;
  disabled?: boolean;
  error?: string | null;
  allowClear?: boolean;
}

export type CreatableConfigSelectProps =
  | (BaseProps & {
      valueMode: 'id';
      value: number | null;
      onChange: (value: number | null, item?: ConfigItem) => void;
    })
  | (BaseProps & {
      valueMode: 'name';
      value: string | null;
      onChange: (value: string | null, item?: ConfigItem) => void;
    });

function normalizeSearch(text: string): string {
  return text
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/\p{M}+/gu, '');
}

/**
 * Combobox reutilizable conectado a un catálogo del Módulo 01.7 (configuracion_detalle).
 * - Soporta valueMode 'id' (FKs numéricas como marca/categoría/unidad/motivo) y 'name'
 *   (campos VARCHAR como ubicacion y destino).
 * - Filtra escribiendo y ofrece "+ Crear '<texto>'" cuando allowCreate=true y no hay coincidencia exacta.
 * - Preserva visible cualquier valor histórico oculto (visible=false) o importado por CSV al editar.
 */
export function CreatableConfigSelect(props: CreatableConfigSelectProps) {
  const {
    headerCode,
    valueMode,
    value,
    label,
    placeholder = 'Seleccionar o buscar...',
    allowCreate = true,
    required = false,
    disabled = false,
    error = null,
  } = props;

  const canClear = props.allowClear ?? !required;

  const containerRef = useRef<HTMLDivElement | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);

  const [isOpen, setIsOpen] = useState(false);
  const [query, setQuery] = useState('');
  const debouncedQuery = useDebouncedValue(query, 200);
  const [listboxEl, setListboxEl] = useState<HTMLDivElement | null>(null);
  const [highlightedIndex, setHighlightedIndex] = useState(-1);
  const [createError, setCreateError] = useState<string | null>(null);

  const { data: activeCatalogue, isLoading } = useCatalogue(headerCode, false);
  const activeItems = useMemo(() => activeCatalogue?.items ?? [], [activeCatalogue]);

  // En modo 'id', si el valor seleccionado no está entre los activos, consultamos con includeHidden=true
  // para recuperar su nombre histórico y no perder el dato al editar.
  const isMissingActiveId =
    valueMode === 'id' &&
    value !== null &&
    !isLoading &&
    !activeItems.some((i) => i.id === value);

  const { data: allCatalogue } = useCatalogue(headerCode, true, isMissingActiveId);

  const createMutation = useCreateConfigItem(headerCode);

  // Resolver la etiqueta actual seleccionada (activo o histórico/CSV)
  const selectedMeta = useMemo((): {
    label: string;
    isHistorical: boolean;
    item?: ConfigItem;
  } | null => {
    if (valueMode === 'id') {
      if (value === null) return null;
      const activeMatch = activeItems.find((i) => i.id === value);
      if (activeMatch) {
        return { label: activeMatch.nombre, isHistorical: false, item: activeMatch };
      }
      const hiddenMatch = (allCatalogue?.items ?? []).find((i) => i.id === value);
      if (hiddenMatch) {
        return { label: hiddenMatch.nombre, isHistorical: true, item: hiddenMatch };
      }
      return { label: `#${value}`, isHistorical: true };
    }

    const rawName = (value ?? '').trim();
    if (!rawName) return null;
    const normalizedTarget = normalizeSearch(rawName);
    const activeMatch = activeItems.find(
      (i) => normalizeSearch(i.nombre) === normalizedTarget
    );
    if (activeMatch) {
      return { label: activeMatch.nombre, isHistorical: false, item: activeMatch };
    }
    return { label: rawName, isHistorical: true };
  }, [valueMode, value, activeItems, allCatalogue]);

  // Sincronizar texto visible del input cuando está cerrado
  useEffect(() => {
    if (!isOpen) {
      setQuery(selectedMeta?.label ?? '');
      setHighlightedIndex(-1);
    }
  }, [isOpen, selectedMeta]);

  // Cerrar al hacer clic afuera
  useEffect(() => {
    if (!isOpen) return;
    const handleOutside = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setIsOpen(false);
        setCreateError(null);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, [isOpen]);

  const normalizedQuery = normalizeSearch(query);
  const normalizedDebouncedQuery = normalizeSearch(debouncedQuery);
  const isWaitingFilter = isOpen && normalizedQuery !== normalizedDebouncedQuery;

  const filteredItems = useMemo(() => {
    if (!normalizedDebouncedQuery) return activeItems;
    return activeItems.filter((item) =>
      normalizeSearch(item.nombre).includes(normalizedDebouncedQuery)
    );
  }, [activeItems, normalizedDebouncedQuery]);

  const {
    visibleItems: visibleFilteredItems,
    hasMore: hasMoreItems,
    sentinelRef: itemsSentinelRef,
  } = useLazyLoadList(filteredItems, {
    batchSize: 25,
    resetKey: `${headerCode}|${isOpen}|${normalizedDebouncedQuery}`,
    root: listboxEl,
    rootMargin: '80px',
  });

  const hasExactMatch = useMemo(() => {
    if (!normalizedQuery) return true;
    return activeItems.some((item) => normalizeSearch(item.nombre) === normalizedQuery);
  }, [activeItems, normalizedQuery]);

  const showCreateOption =
    allowCreate && query.trim().length > 0 && !hasExactMatch && !disabled;

  const totalOptionsCount = visibleFilteredItems.length + (showCreateOption ? 1 : 0);

  const emitSelectItem = (item: ConfigItem) => {
    setCreateError(null);
    if (props.valueMode === 'id') {
      props.onChange(item.id, item);
    } else {
      props.onChange(item.nombre, item);
    }
    setIsOpen(false);
    setQuery(item.nombre);
  };

  const emitClear = () => {
    setCreateError(null);
    if (props.valueMode === 'id') {
      props.onChange(null, undefined);
    } else {
      props.onChange(null, undefined);
    }
    setQuery('');
    setIsOpen(false);
  };

  const handleCreate = async () => {
    const trimmed = query.trim();
    if (!trimmed || createMutation.isPending) return;
    setCreateError(null);
    try {
      const created = await createMutation.mutateAsync({ nombre: trimmed });
      emitSelectItem(created);
    } catch (err) {
      setCreateError(err instanceof Error ? err.message : 'Error al crear ítem');
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Escape') {
      e.preventDefault();
      setIsOpen(false);
      setCreateError(null);
      return;
    }

    if (e.key === 'ArrowDown') {
      e.preventDefault();
      if (!isOpen) {
        setIsOpen(true);
        setHighlightedIndex(0);
        return;
      }
      if (totalOptionsCount > 0) {
        setHighlightedIndex((prev) => (prev + 1 < totalOptionsCount ? prev + 1 : 0));
      }
      return;
    }

    if (e.key === 'ArrowUp') {
      e.preventDefault();
      if (!isOpen || totalOptionsCount === 0) return;
      setHighlightedIndex((prev) => (prev > 0 ? prev - 1 : totalOptionsCount - 1));
      return;
    }

    if (e.key === 'Enter' && isOpen) {
      e.preventDefault();
      if (highlightedIndex >= 0 && highlightedIndex < visibleFilteredItems.length) {
        emitSelectItem(visibleFilteredItems[highlightedIndex]);
      } else if (
        showCreateOption &&
        (highlightedIndex === visibleFilteredItems.length || visibleFilteredItems.length === 0)
      ) {
        void handleCreate();
      } else if (filteredItems.length === 1) {
        emitSelectItem(filteredItems[0]);
      }
    }
  };

  const isSelectedItem = (item: ConfigItem): boolean => {
    if (valueMode === 'id') return value === item.id;
    return normalizeSearch(value ?? '') === normalizeSearch(item.nombre);
  };

  const displayError = error || createError;

  return (
    <div ref={containerRef} className="relative space-y-1">
      {label && (
        <label className="block text-xs font-semibold text-slate-700">
          {label} {required && <span className="text-rose-500">*</span>}
        </label>
      )}

      <div className="relative">
        <input
          ref={inputRef}
          type="text"
          role="combobox"
          aria-expanded={isOpen}
          aria-autocomplete="list"
          disabled={disabled || isLoading}
          value={query}
          placeholder={isLoading ? 'Cargando...' : placeholder}
          onFocus={() => {
            if (disabled) return;
            setIsOpen(true);
            setQuery('');
          }}
          onChange={(e) => {
            setQuery(e.target.value);
            setCreateError(null);
            setHighlightedIndex(0);
            if (!isOpen) setIsOpen(true);
          }}
          onKeyDown={handleKeyDown}
          className={`w-full rounded-lg border bg-white py-2 pl-3 pr-14 text-sm text-slate-900 focus:outline-none focus:ring-1 disabled:cursor-not-allowed disabled:bg-slate-100 ${
            displayError
              ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500'
              : 'border-slate-300 focus:border-emerald-500 focus:ring-emerald-500'
          }`}
        />

        <div className="absolute right-2 top-1/2 flex -translate-y-1/2 items-center gap-0.5">
          {createMutation.isPending || isWaitingFilter ? (
            <Loader2 className="h-4 w-4 animate-spin text-emerald-600" />
          ) : (
            <>
              {canClear && selectedMeta && !disabled && (
                <button
                  type="button"
                  tabIndex={-1}
                  aria-label="Limpiar selección"
                  onMouseDown={(e) => {
                    e.preventDefault();
                    emitClear();
                  }}
                  className="rounded p-0.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              )}
              <button
                type="button"
                tabIndex={-1}
                disabled={disabled || isLoading}
                aria-label="Desplegar opciones"
                onMouseDown={(e) => {
                  e.preventDefault();
                  if (disabled || isLoading) return;
                  if (isOpen) {
                    setIsOpen(false);
                  } else {
                    setIsOpen(true);
                    setQuery('');
                    inputRef.current?.focus();
                  }
                }}
                className="rounded p-0.5 text-slate-400 hover:text-slate-700"
              >
                <ChevronDown className="h-4 w-4" />
              </button>
            </>
          )}
        </div>
      </div>

      {selectedMeta?.isHistorical && !isOpen && (
        <p className="text-xs text-amber-700">
          Valor histórico / no activo en catálogo actual (se conserva al guardar).
        </p>
      )}

      {displayError && <p className="text-xs text-rose-600">{displayError}</p>}

      {isOpen && (
        <div
          ref={setListboxEl}
          role="listbox"
          className="absolute left-0 right-0 z-50 mt-1 max-h-56 overflow-y-auto rounded-lg border border-slate-200 bg-white py-1 shadow-lg"
        >
          {selectedMeta?.isHistorical && !normalizedQuery && (
            <div className="flex items-center justify-between border-b border-slate-100 bg-amber-50/60 px-3 py-1.5 text-xs text-amber-900">
              <span className="truncate font-medium">
                {selectedMeta.label}{' '}
                <span className="text-xs font-normal text-amber-700">(valor actual)</span>
              </span>
              <Check className="h-3.5 w-3.5 shrink-0 text-amber-700" />
            </div>
          )}

          {visibleFilteredItems.map((item, idx) => {
            const selected = isSelectedItem(item);
            const highlighted = idx === highlightedIndex;
            return (
              <button
                key={item.id}
                type="button"
                role="option"
                aria-selected={selected}
                onMouseEnter={() => setHighlightedIndex(idx)}
                onMouseDown={(e) => {
                  e.preventDefault();
                  emitSelectItem(item);
                }}
                className={`flex w-full items-center justify-between px-3 py-1.5 text-left text-sm transition-colors ${
                  highlighted
                    ? 'bg-emerald-50 text-emerald-900'
                    : selected
                      ? 'bg-slate-50 font-semibold text-slate-900'
                      : 'text-slate-700 hover:bg-slate-50'
                }`}
              >
                <span className="truncate">{item.nombre}</span>
                {selected && <Check className="h-3.5 w-3.5 shrink-0 text-emerald-600" />}
              </button>
            );
          })}

          {hasMoreItems && (
            <div
              ref={itemsSentinelRef}
              className="flex items-center justify-center gap-1.5 px-3 py-1.5 text-xs text-slate-500"
            >
              <Loader2 className="h-3 w-3 animate-spin text-emerald-600" />
              Cargando más... ({visibleFilteredItems.length} de {filteredItems.length})
            </div>
          )}

          {filteredItems.length === 0 && !showCreateOption && (
            <div className="px-3 py-2 text-xs text-slate-500">Sin resultados</div>
          )}

          {showCreateOption && (
            <button
              type="button"
              role="option"
              aria-selected={highlightedIndex === visibleFilteredItems.length}
              disabled={createMutation.isPending}
              onMouseEnter={() => setHighlightedIndex(visibleFilteredItems.length)}
              onMouseDown={(e) => {
                e.preventDefault();
                void handleCreate();
              }}
              className={`flex w-full items-center gap-1.5 border-t border-slate-100 px-3 py-2 text-left text-xs font-semibold text-emerald-700 transition-colors ${
                highlightedIndex === visibleFilteredItems.length
                  ? 'bg-emerald-50'
                  : 'hover:bg-emerald-50'
              }`}
            >
              <Plus className="h-3.5 w-3.5 shrink-0" />
              <span className="truncate">
                {createMutation.isPending
                  ? `Creando "${query.trim()}"...`
                  : `Crear "${query.trim()}"`}
              </span>
            </button>
          )}
        </div>
      )}
    </div>
  );
}
