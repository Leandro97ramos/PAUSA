import { useMemo, useState } from 'react';
import { Plus } from 'lucide-react';
import { useCatalogue, useCreateConfigItem } from '../hooks/useSettings';
import type { ConfigItem } from '../../modules/settings/types/config.types';

interface DynamicSelectProps {
  headerCode: string;
  label: string;
  value: number | null;
  onChange: (id: number | null, item?: ConfigItem) => void;
  placeholder?: string;
  allowQuickAdd?: boolean;
  required?: boolean;
}

/**
 * Selector dinámico conectado al Módulo 01.7 (useSettings.ts).
 * Soporta alta rápida in-situ cuando el usuario escribe un ítem nuevo (US-CFG-03).
 */
export function DynamicSelect({
  headerCode,
  label,
  value,
  onChange,
  placeholder = 'Seleccionar...',
  allowQuickAdd = true,
  required = false,
}: DynamicSelectProps) {
  const { data, isLoading } = useCatalogue(headerCode);
  const createMutation = useCreateConfigItem(headerCode);
  const [quickInput, setQuickInput] = useState('');
  const [showQuickAdd, setShowQuickAdd] = useState(false);
  const [quickError, setQuickError] = useState<string | null>(null);

  const items = data?.items ?? [];

  const filteredItems = useMemo(() => {
    const q = quickInput.trim().toLowerCase();
    if (!q) return items;
    return items.filter((item) => item.nombre.toLowerCase().includes(q));
  }, [items, quickInput]);

  const exactMatch = useMemo(() => {
    const q = quickInput.trim().toLowerCase();
    return items.some((item) => item.nombre.toLowerCase() === q);
  }, [items, quickInput]);

  const handleQuickCreate = async () => {
    const name = quickInput.trim();
    if (!name) return;
    setQuickError(null);
    try {
      const created = await createMutation.mutateAsync({ nombre: name });
      onChange(created.id, created);
      setQuickInput('');
      setShowQuickAdd(false);
    } catch (err) {
      setQuickError(err instanceof Error ? err.message : 'Error al crear ítem');
    }
  };

  return (
    <div className="space-y-1">
      <div className="flex items-center justify-between">
        <label className="block text-xs font-semibold text-slate-700">
          {label} {required && <span className="text-rose-500">*</span>}
        </label>
        {allowQuickAdd && (
          <button
            type="button"
            onClick={() => setShowQuickAdd((prev) => !prev)}
            className="inline-flex items-center gap-0.5 text-[11px] font-medium text-emerald-700 hover:underline"
          >
            <Plus className="h-3 w-3" />
            Nuevo
          </button>
        )}
      </div>

      <select
        value={value ?? ''}
        required={required}
        disabled={isLoading}
        onChange={(e) => {
          const id = e.target.value ? Number(e.target.value) : null;
          const found = items.find((i) => i.id === id);
          onChange(id, found);
        }}
        className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none disabled:bg-slate-100"
      >
        <option value="">{isLoading ? 'Cargando...' : placeholder}</option>
        {filteredItems.map((item) => (
          <option key={item.id} value={item.id}>
            {item.nombre}
          </option>
        ))}
      </select>

      {showQuickAdd && (
        <div className="space-y-1 pt-1">
          <div className="flex items-center gap-2">
            <input
              type="text"
              value={quickInput}
              onChange={(e) => {
                setQuickInput(e.target.value);
                setQuickError(null);
              }}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  void handleQuickCreate();
                }
              }}
              placeholder={`Agregar en ${label.toLowerCase()}...`}
              className="flex-1 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs focus:border-emerald-500 focus:outline-none"
            />
            <button
              type="button"
              disabled={!quickInput.trim() || exactMatch || createMutation.isPending}
              onClick={() => void handleQuickCreate()}
              className="rounded-lg bg-emerald-600 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              {createMutation.isPending ? '...' : '+ Crear'}
            </button>
          </div>
          {quickError && <p className="text-[11px] text-rose-600">{quickError}</p>}
        </div>
      )}
    </div>
  );
}
