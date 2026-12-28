import { useState } from 'react';
import { Clock, Play, X } from 'lucide-react';
import { DynamicSelect } from '../../../shared/components/DynamicSelect';
import { useAuth } from '../../../app/AuthContext';
import { useShiftMutations } from '../hooks/useShifts';

interface OpenShiftModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function OpenShiftModal({ isOpen, onClose }: OpenShiftModalProps) {
  const { user } = useAuth();
  const { openShift } = useShiftMutations();

  const [tipoTurnoId, setTipoTurnoId] = useState<number | null>(null);
  const [fondoInicial, setFondoInicial] = useState<string>('0');
  const [observaciones, setObservaciones] = useState<string>('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  if (!isOpen) {
    return null;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (!tipoTurnoId) {
      setErrorMsg('Seleccioná el tipo de turno para iniciar.');
      return;
    }

    try {
      await openShift.mutateAsync({
        tipo_turno_config_id: Number(tipoTurnoId),
        fondo_caja_inicial: Number(fondoInicial) || 0,
        observaciones: observaciones.trim() || undefined,
      });
      setObservaciones('');
      onClose();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al abrir el turno');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-md flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Clock className="h-5 w-5 shrink-0 text-emerald-600" />
            <h2 className="truncate text-lg font-bold text-slate-900">Abrir Nuevo Turno</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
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

          <div className="rounded-lg bg-slate-50 p-3 text-xs text-slate-600">
            Operador entrante: <strong className="text-slate-900">{user?.nombre}</strong> ({user?.rol})
          </div>

          <div>
            <DynamicSelect
              headerCode="TIPO_TURNO"
              label="Tipo de Turno"
              value={tipoTurnoId}
              onChange={(id) => setTipoTurnoId(id)}
              allowQuickAdd={false}
              required
              placeholder="Elegir turno (Mañana, Tarde, Noche...)"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Fondo de Caja Inicial ($) *
            </label>
            <input
              type="number"
              step="0.01"
              min="0"
              required
              value={fondoInicial}
              onChange={(e) => setFondoInicial(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-base font-bold text-slate-900 focus:border-emerald-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Observaciones de apertura
            </label>
            <textarea
              rows={2}
              value={observaciones}
              onChange={(e) => setObservaciones(e.target.value)}
              placeholder="Ej: Cambio recibido conforme..."
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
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
              disabled={openShift.isPending}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <Play className="h-4 w-4" />
              {openShift.isPending ? 'Abriendo...' : 'Abrir Turno y Caja'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
