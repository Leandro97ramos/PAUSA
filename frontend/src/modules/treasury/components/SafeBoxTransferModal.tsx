import { useEffect, useState, type FormEvent } from 'react';
import { AlertTriangle, CheckCircle2, ShieldCheck, Vault, X } from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { ApiClientError } from '../../../shared/services/apiClient';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useTreasuryMutations } from '../hooks/useTreasury';

interface SafeBoxTransferModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function SafeBoxTransferModal({ isOpen, onClose }: SafeBoxTransferModalProps) {
  const { cashDashboard } = useShift();
  const { registerSafeBoxWithdrawal } = useTreasuryMutations();

  const [monto, setMonto] = useState('');
  const [observaciones, setObservaciones] = useState('');
  const [stepTwoConfirm, setStepTwoConfirm] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [insufficientCashWarning, setInsufficientCashWarning] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setMonto('');
      setObservaciones('');
      setStepTwoConfirm(false);
      setErrorMsg(null);
      setInsufficientCashWarning(null);
    }
  }, [isOpen]);

  if (!isOpen) return null;

  const parsedMonto = Number(monto) || 0;
  const efectivoTeorico = cashDashboard?.efectivo_teorico ?? 0;
  const exceedsLiveCash = parsedMonto > efectivoTeorico;

  const submitWithdrawal = async (confirmarSinSaldo: boolean) => {
    setErrorMsg(null);
    if (parsedMonto <= 0) {
      setErrorMsg('El monto a retirar hacia Caja Fuerte debe ser mayor a $0.');
      return;
    }

    try {
      await registerSafeBoxWithdrawal.mutateAsync({
        monto: parsedMonto,
        observaciones: observaciones.trim() || undefined,
        confirmar_sin_saldo: confirmarSinSaldo,
      });
      onClose();
    } catch (err) {
      if (
        err instanceof ApiClientError &&
        (err.code === 'CAJ_INSUFFICIENT_THEORETICAL_CASH' || err.status === 409)
      ) {
        setInsufficientCashWarning(err.message);
        return;
      }
      setErrorMsg(err instanceof Error ? err.message : 'Error al registrar retiro a Caja Fuerte');
    }
  };

  const handlePrimarySubmit = (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    if (parsedMonto <= 0) {
      setErrorMsg('El monto a retirar debe ser mayor a $0.');
      return;
    }
    if (!stepTwoConfirm) {
      setStepTwoConfirm(true);
      return;
    }
    void submitWithdrawal(false);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-lg flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 bg-slate-900 px-4 py-3 text-white sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Vault className="h-5 w-5 shrink-0 text-emerald-400" />
            <h2 className="truncate text-lg font-bold">Retiro a Caja Fuerte (Módulo 01.9)</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-800 hover:text-white"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handlePrimarySubmit} className="flex min-h-0 flex-1 flex-col overflow-hidden">
          <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
          {errorMsg && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
              {errorMsg}
            </div>
          )}

          {/* Advertencia no bloqueante RN-CAJ-02 con confirmación explícita "Confirmar igual" */}
          {insufficientCashWarning && (
            <div className="space-y-3 rounded-lg border border-amber-300 bg-amber-50 p-4 text-sm text-amber-950">
              <div className="flex items-start gap-2">
                <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
                <div>
                  <p className="font-bold">Efectivo teórico superado (RN-CAJ-02)</p>
                  <p className="mt-0.5 text-xs text-amber-900">{insufficientCashWarning}</p>
                </div>
              </div>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => {
                    setInsufficientCashWarning(null);
                    setStepTwoConfirm(false);
                  }}
                  className="rounded-lg border border-amber-300 bg-white px-3 py-1.5 text-xs font-semibold text-amber-900 hover:bg-amber-100"
                >
                  Corregir monto
                </button>
                <button
                  type="button"
                  disabled={registerSafeBoxWithdrawal.isPending}
                  onClick={() => void submitWithdrawal(true)}
                  className="rounded-lg bg-amber-600 px-3.5 py-1.5 text-xs font-bold text-white hover:bg-amber-700 disabled:opacity-50"
                >
                  Confirmar igual
                </button>
              </div>
            </div>
          )}

          <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs text-slate-600">
            <div className="flex items-center justify-between">
              <span>Efectivo teórico actual en cajón:</span>
              <strong className="text-sm text-slate-900">
                {formatCurrencyARS(efectivoTeorico)}
              </strong>
            </div>
            <p className="mt-1 text-[11px] text-slate-500">
              El retiro descuenta de inmediato del cajón y se encola como{' '}
              <code>PENDIENTE_SYNC</code> para sincronizar con Google Sheets (RN-CAJ-05).
            </p>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Monto a Extraer hacia Caja Fuerte ($) *
            </label>
            <input
              type="number"
              step="0.01"
              min="0.01"
              required
              autoFocus
              value={monto}
              onChange={(e) => {
                setMonto(e.target.value);
                setStepTwoConfirm(false);
                setInsufficientCashWarning(null);
              }}
              placeholder="Ej: 50000.00"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-lg font-extrabold text-slate-900 focus:border-emerald-500 focus:outline-none"
            />
          </div>

          {exceedsLiveCash && !insufficientCashWarning && (
            <p className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
              Aviso en vivo: el retiro ({formatCurrencyARS(parsedMonto)}) supera el efectivo teórico
              actual ({formatCurrencyARS(efectivoTeorico)}). Podrás confirmarlo igual en el
              siguiente paso.
            </p>
          )}

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Observaciones / Responsable (Opcional)
            </label>
            <input
              type="text"
              value={observaciones}
              onChange={(e) => setObservaciones(e.target.value)}
              placeholder="Ej: Retiro parcial turno tarde, guardado en buzón"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
            />
          </div>

          {stepTwoConfirm && !insufficientCashWarning && (
            <div className="flex items-center gap-2 rounded-lg border border-emerald-300 bg-emerald-50 px-3.5 py-2.5 text-xs font-semibold text-emerald-900">
              <ShieldCheck className="h-4 w-4 shrink-0 text-emerald-600" />
              <span>
                Confirmación en 2 pasos: ¿Confirmás retirar{' '}
                <strong>{formatCurrencyARS(parsedMonto)}</strong> del cajón hacia Caja Fuerte?
              </span>
            </div>
          )}

          </div>

          <div className="flex shrink-0 flex-wrap justify-end gap-2 border-t border-slate-200 bg-slate-50/60 px-4 py-3 sm:px-6">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancelar
            </button>
            {!insufficientCashWarning && (
              <button
                type="submit"
                disabled={registerSafeBoxWithdrawal.isPending}
                className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-bold text-white hover:bg-emerald-700 disabled:opacity-50"
              >
                <CheckCircle2 className="h-4 w-4" />
                {registerSafeBoxWithdrawal.isPending
                  ? 'Guardando...'
                  : stepTwoConfirm
                    ? 'Sí, Confirmar Retiro'
                    : 'Continuar'}
              </button>
            )}
          </div>
        </form>
      </div>
    </div>
  );
}
