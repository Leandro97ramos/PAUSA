import { useEffect, useState } from 'react';
import { Plus, X, Zap } from 'lucide-react';

interface QuickItemModalProps {
  isOpen: boolean;
  onAddQuickItem: (descripcion: string, precioUnitario: number, cantidad: number) => void;
  onClose: () => void;
}

export function QuickItemModal({ isOpen, onAddQuickItem, onClose }: QuickItemModalProps) {
  const [descripcion, setDescripcion] = useState('');
  const [monto, setMonto] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setDescripcion('');
      setMonto('');
      setErrorMsg(null);
    }
  }, [isOpen]);

  if (!isOpen) {
    return null;
  }

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const parsedAmount = Number(monto);

    if (!descripcion.trim()) {
      setErrorMsg('Ingresá una descripción breve del artículo rápido.');
      return;
    }
    if (!Number.isFinite(parsedAmount) || parsedAmount <= 0) {
      setErrorMsg('El monto debe ser mayor a $0.');
      return;
    }

    // Artículo Rápido (F10): siempre se persiste con cantidad fija = 1
    onAddQuickItem(descripcion.trim(), parsedAmount, 1);
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-md flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-amber-200 bg-amber-50 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Zap className="h-5 w-5 shrink-0 text-amber-600" />
            <h2 className="truncate text-lg font-bold text-amber-950">Artículo Rápido al Vuelo (F10)</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-500 hover:bg-white/60 hover:text-slate-800"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col overflow-hidden">
          <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
          {errorMsg && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
              {errorMsg}
            </div>
          )}

          <p className="text-xs text-slate-500">
            Se cobrará por el monto total indicado y quedará en la bandeja de conciliación F10 como{' '}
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

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Monto ($) *
            </label>
            <input
              type="number"
              step="0.01"
              min="0.01"
              required
              value={monto}
              onChange={(e) => setMonto(e.target.value)}
              placeholder="5000.00"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-base font-bold focus:border-amber-500 focus:outline-none"
            />
          </div>

          </div>

          <div className="flex shrink-0 flex-wrap justify-end gap-2 border-t border-slate-200 bg-slate-50/60 px-4 py-3 sm:px-6">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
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
