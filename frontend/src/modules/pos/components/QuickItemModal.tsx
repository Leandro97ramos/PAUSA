import { useEffect, useState } from 'react';
import { Plus, X, Zap } from 'lucide-react';

interface QuickItemModalProps {
  isOpen: boolean;
  onAddQuickItem: (descripcion: string, precioUnitario: number, cantidad: number) => void;
  onClose: () => void;
}

export function QuickItemModal({ isOpen, onAddQuickItem, onClose }: QuickItemModalProps) {
  const [descripcion, setDescripcion] = useState('');
  const [precio, setPrecio] = useState('');
  const [cantidad, setCantidad] = useState('1');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setDescripcion('');
      setPrecio('');
      setCantidad('1');
      setErrorMsg(null);
    }
  }, [isOpen]);

  if (!isOpen) {
    return null;
  }

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const parsedPrice = Number(precio);
    const parsedQty = Number(cantidad) || 1;

    if (!descripcion.trim()) {
      setErrorMsg('Ingresá una descripción breve del artículo rápido.');
      return;
    }
    if (!Number.isFinite(parsedPrice) || parsedPrice <= 0) {
      setErrorMsg('El precio debe ser mayor a $0.');
      return;
    }

    onAddQuickItem(descripcion.trim(), parsedPrice, parsedQty);
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-md rounded-xl bg-white shadow-2xl">
        <div className="flex items-center justify-between rounded-t-xl border-b border-amber-200 bg-amber-50 px-6 py-4">
          <div className="flex items-center gap-2">
            <Zap className="h-5 w-5 text-amber-600" />
            <h2 className="text-lg font-bold text-amber-950">Artículo Rápido al Vuelo (F10)</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-500 hover:bg-white/60 hover:text-slate-800"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4 p-6">
          {errorMsg && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
              {errorMsg}
            </div>
          )}

          <p className="text-xs text-slate-500">
            Se cobrará en esta venta y quedará en la bandeja de conciliación F10 como{' '}
            <strong>En espera</strong> para imputar luego a productos o cerrar como Venta Suelta.
          </p>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Descripción *
            </label>
            <input
              type="text"
              required
              autoFocus
              value={descripcion}
              onChange={(e) => setDescripcion(e.target.value)}
              placeholder="Ej: Bolsa golosinas surtidas"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Precio Unitario ($) *
              </label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                required
                value={precio}
                onChange={(e) => setPrecio(e.target.value)}
                placeholder="3500.00"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-base font-bold focus:border-amber-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">Cantidad *</label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                required
                value={cantidad}
                onChange={(e) => setCantidad(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-base font-semibold focus:border-amber-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end gap-2 border-t border-slate-200 pt-4">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="inline-flex items-center gap-1.5 rounded-lg bg-amber-600 px-5 py-2 text-sm font-semibold text-white hover:bg-amber-700"
            >
              <Plus className="h-4 w-4" />
              Sumar al Carrito
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
