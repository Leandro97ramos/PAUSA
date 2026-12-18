import { useState } from 'react';
import { Percent, X } from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useBulkPriceUpdate } from '../hooks/useInventory';
import type {
  BulkPricePreviewItem,
  RoundingDirection,
  RoundingUnit,
} from '../types/inventory.types';

interface BulkPriceUpdateModalProps {
  selectedIds: number[];
  onClose: () => void;
}

export function BulkPriceUpdateModal({ selectedIds, onClose }: BulkPriceUpdateModalProps) {
  const [percentage, setPercentage] = useState('10');
  const [direction, setDirection] = useState<RoundingDirection>('ARRIBA');
  const [unit, setUnit] = useState<RoundingUnit>('DECENA');
  const [motivo, setMotivo] = useState('AUMENTO_MASIVO_PORCENTAJE');
  const [preview, setPreview] = useState<BulkPricePreviewItem[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const mutation = useBulkPriceUpdate();

  const buildPayload = (previewOnly: boolean) => ({
    product_ids: selectedIds,
    percentage_increase: Number(percentage) || 0,
    direccion: direction,
    unidad: direction === 'NINGUNO' ? undefined : unit,
    motivo: motivo.trim() || 'AUMENTO_MASIVO_PORCENTAJE',
    preview_only: previewOnly,
  });

  const handlePreview = async () => {
    setError(null);
    try {
      const items = await mutation.mutateAsync(buildPayload(true));
      setPreview(items);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al calcular previsualización');
    }
  };

  const handleConfirm = async () => {
    setError(null);
    try {
      await mutation.mutateAsync(buildPayload(false));
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al aplicar aumento masivo');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-2xl rounded-2xl bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div className="flex items-center gap-2">
            <Percent className="h-5 w-5 text-emerald-700" />
            <h2 className="text-lg font-bold text-slate-900">
              Aumento Masivo ({selectedIds.length} productos)
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-500 hover:bg-slate-100"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="space-y-4 p-6">
          {error && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {error}
            </div>
          )}

          <div className="grid gap-3 sm:grid-cols-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700">Aumento (%)</label>
              <input
                type="number"
                step="0.1"
                value={percentage}
                onChange={(e) => {
                  setPercentage(e.target.value);
                  setPreview(null);
                }}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700">Redondeo</label>
              <select
                value={direction}
                onChange={(e) => {
                  setDirection(e.target.value as RoundingDirection);
                  setPreview(null);
                }}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="ARRIBA">Hacia Arriba</option>
                <option value="ABAJO">Hacia Abajo</option>
                <option value="MAS_CERCANO">Más Cercano</option>
                <option value="NINGUNO">Sin Redondeo</option>
              </select>
            </div>
            {direction !== 'NINGUNO' && (
              <div>
                <label className="block text-xs font-semibold text-slate-700">Unidad</label>
                <select
                  value={unit}
                  onChange={(e) => {
                    setUnit(e.target.value as RoundingUnit);
                    setPreview(null);
                  }}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                >
                  <option value="DECENA">Decena ($10)</option>
                  <option value="CINCUENTENA">Cincuentena ($50)</option>
                  <option value="CENTENA">Centena ($100)</option>
                </select>
              </div>
            )}
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700">Motivo</label>
            <input
              type="text"
              value={motivo}
              onChange={(e) => setMotivo(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          {preview && (
            <div className="max-h-60 overflow-y-auto rounded-lg border border-slate-200">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 text-slate-600">
                  <tr>
                    <th className="px-3 py-2">Producto</th>
                    <th className="px-3 py-2">Lista 1 Actual</th>
                    <th className="px-3 py-2">Lista 1 Nueva</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {preview.map((item) => (
                    <tr key={item.productId}>
                      <td className="px-3 py-2 font-medium text-slate-900">{item.nombre}</td>
                      <td className="px-3 py-2 text-slate-500">
                        {formatCurrencyARS(item.lista1Anterior)}
                      </td>
                      <td className="px-3 py-2 font-bold text-emerald-700">
                        {formatCurrencyARS(item.lista1Nuevo)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <footer className="flex justify-end gap-2 border-t border-slate-200 bg-slate-50 px-6 py-3.5">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700"
          >
            Cancelar
          </button>
          <button
            type="button"
            onClick={handlePreview}
            disabled={mutation.isPending}
            className="rounded-lg border border-emerald-600 bg-white px-4 py-2 text-sm font-semibold text-emerald-700 hover:bg-emerald-50"
          >
            Previsualizar
          </button>
          <button
            type="button"
            onClick={handleConfirm}
            disabled={mutation.isPending}
            className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
          >
            Confirmar Aumento
          </button>
        </footer>
      </div>
    </div>
  );
}
