import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Play, Sun, X } from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { useSettings } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useShiftMutations } from '../hooks/useShifts';
import { shiftsService } from '../services/shiftsService';
import { suggestShiftTypeId } from '../utils/suggestShiftType';

interface StartDayModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function StartDayModal({ isOpen, onClose }: StartDayModalProps) {
  const { currentDay } = useShift();
  const { startDay } = useShiftMutations();
  const { data: shiftTypes } = useSettings('TIPO_TURNO', false);
  const employeesQuery = useQuery({
    queryKey: ['employees', 'active'],
    queryFn: shiftsService.listEmployees,
    enabled: isOpen,
  });

  const [tipoTurnoId, setTipoTurnoId] = useState<number | null>(null);
  const [empleadoId, setEmpleadoId] = useState<number | null>(null);
  const [pinRapido, setPinRapido] = useState('');
  const [fondoInicial, setFondoInicial] = useState('0');
  const [observaciones, setObservaciones] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (!isOpen) return;
    setErrorMsg(null);
    setPinRapido('');
    setObservaciones('');
    const suggested = currentDay?.ultimo_saldo_cierre ?? 0;
    setFondoInicial(String(suggested));
    if (employeesQuery.data?.length) {
      setEmpleadoId((prev) => prev ?? employeesQuery.data![0].id);
    }
    if (shiftTypes?.items?.length) {
      setTipoTurnoId(suggestShiftTypeId(shiftTypes.items));
    }
  }, [isOpen, currentDay?.ultimo_saldo_cierre, employeesQuery.data, shiftTypes?.items]);

  if (!isOpen) return null;

  const operators = employeesQuery.data ?? [];
  const selectedOp = operators.find((o) => o.id === empleadoId);
  const requiresPin = Boolean(selectedOp?.tiene_pin_rapido);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    if (!tipoTurnoId) {
      setErrorMsg('Seleccioná el tipo de turno para iniciar el día.');
      return;
    }
    if (!empleadoId) {
      setErrorMsg('Seleccioná el empleado que abre la caja.');
      return;
    }
    if (requiresPin && !pinRapido.trim()) {
      setErrorMsg('Ingresá el PIN rápido del empleado seleccionado.');
      return;
    }

    try {
      await startDay.mutateAsync({
        tipo_turno_config_id: tipoTurnoId,
        empleado_id: empleadoId,
        pin_rapido: requiresPin ? pinRapido.trim() : undefined,
        fondo_inicial: Number(fondoInicial) || 0,
        observaciones: observaciones.trim() || undefined,
      });
      onClose();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al iniciar el día');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-md flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Sun className="h-5 w-5 shrink-0 text-emerald-600" />
            <h2 className="truncate text-lg font-bold text-slate-900">Iniciar Día</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} autoComplete="off" className="flex min-h-0 flex-1 flex-col overflow-hidden">
          <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
          {errorMsg && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
              {errorMsg}
            </div>
          )}

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Tipo de Turno *
            </label>
            <select
              value={tipoTurnoId ?? ''}
              onChange={(e) => setTipoTurnoId(Number(e.target.value) || null)}
              required
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
            >
              <option value="">Elegir turno...</option>
              {(shiftTypes?.items ?? [])
                .filter((i) => i.visible !== false)
                .map((item) => (
                  <option key={item.id} value={item.id}>
                    {item.nombre}
                  </option>
                ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Empleado Operador *
            </label>
            <select
              value={empleadoId ?? ''}
              onChange={(e) => {
                setEmpleadoId(Number(e.target.value) || null);
                setPinRapido('');
              }}
              required
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
            >
              <option value="">Elegir empleado...</option>
              {operators.map((op) => (
                <option key={op.id} value={op.id}>
                  {op.nombre} ({op.rol_operativo}){op.tiene_pin_rapido ? ' · PIN' : ''}
                </option>
              ))}
            </select>
          </div>

          {requiresPin && (
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                PIN Rápido ({selectedOp?.nombre}) *
              </label>
              <input
                type="text"
                name="quick_pin_field"
                autoComplete="one-time-code"
                inputMode="numeric"
                maxLength={6}
                required
                value={pinRapido}
                onChange={(e) => setPinRapido(e.target.value.replace(/\D/g, ''))}
                placeholder="Ingresá PIN de 4 dígitos"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-mono tracking-widest [-webkit-text-security:disc] focus:border-emerald-500 focus:outline-none"
              />
            </div>
          )}

          <div>
            <div className="mb-1 flex flex-wrap items-center justify-between gap-1">
              <label className="text-xs font-semibold text-slate-700">
                Fondo Inicial de Caja ($) *
              </label>
              {(currentDay?.ultimo_saldo_cierre ?? 0) > 0 && (
                <span className="text-[11px] text-emerald-700">
                  Cierre anterior: {formatCurrencyARS(currentDay?.ultimo_saldo_cierre ?? 0)}
                </span>
              )}
            </div>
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
              Observaciones (opcional)
            </label>
            <textarea
              rows={2}
              name="day_open_notes"
              autoComplete="off"
              value={observaciones}
              onChange={(e) => setObservaciones(e.target.value)}
              placeholder="Ej: Apertura normal con cambio..."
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
              disabled={startDay.isPending}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <Play className="h-4 w-4" />
              {startDay.isPending ? 'Iniciando...' : 'Iniciar Día y Caja'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
