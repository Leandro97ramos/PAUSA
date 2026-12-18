import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { RefreshCw, Users, X } from 'lucide-react';
import { useAuth } from '../../../app/AuthContext';
import { authService } from '../../../shared/services/authService';

interface QuickShiftSwitchModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function QuickShiftSwitchModal({ isOpen, onClose }: QuickShiftSwitchModalProps) {
  const { user, quickSwitch } = useAuth();
  const { data: operators = [], isLoading } = useQuery({
    queryKey: ['auth', 'operators'],
    queryFn: authService.listOperators,
    enabled: isOpen,
  });

  const [selectedUserId, setSelectedUserId] = useState<number | ''>('');
  const [credential, setCredential] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (!isOpen) {
    return null;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (!selectedUserId) {
      setErrorMsg('Seleccioná el operador al que querés cambiar.');
      return;
    }

    setSubmitting(true);
    try {
      await quickSwitch(Number(selectedUserId), credential.trim() || undefined);
      setCredential('');
      setSelectedUserId('');
      onClose();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al cambiar de operador');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-md rounded-xl bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div className="flex items-center gap-2">
            <Users className="h-5 w-5 text-emerald-600" />
            <h2 className="text-lg font-bold text-slate-900">Cambio Rápido de Operador</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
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
            Operador actual: <strong className="text-slate-800">{user?.nombre}</strong>. Cambiá de
            usuario sin cerrar la pantalla activa (RN-TUR-04).
          </p>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Seleccionar Operador *
            </label>
            <select
              required
              disabled={isLoading}
              value={selectedUserId}
              onChange={(e) => setSelectedUserId(e.target.value ? Number(e.target.value) : '')}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
            >
              <option value="">{isLoading ? 'Cargando operadores...' : 'Elegir operador...'}</option>
              {operators.map((op) => (
                <option key={op.id} value={op.id}>
                  {op.nombre} (@{op.username} · {op.rol})
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              PIN rápido o Contraseña (Opcional)
            </label>
            <input
              type="password"
              value={credential}
              onChange={(e) => setCredential(e.target.value)}
              placeholder="Dejar en blanco para cambio ágil o ingresar PIN"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
            />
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
              disabled={submitting}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <RefreshCw className="h-4 w-4" />
              {submitting ? 'Cambiando...' : 'Cambiar Operador'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
