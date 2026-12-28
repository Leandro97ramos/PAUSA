import { useMemo, useState } from 'react';
import { AlertTriangle, Calculator, CheckCircle2, Square, X } from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { useSettings } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useShiftMutations } from '../hooks/useShifts';
import type { CloseShiftResponse } from '../types/shifts.types';

interface CloseShiftModalProps {
  isOpen: boolean;
  onClose: () => void;
}

const BASE_DENOMINATIONS = [20000, 10000, 2000, 1000, 500, 200, 100];

export function CloseShiftModal({ isOpen, onClose }: CloseShiftModalProps) {
  const { cashDashboard, currentShift } = useShift();
  const { closeShift } = useShiftMutations();
  const { data: quickBillsCatalogue } = useSettings('BILLETES_RAPIDOS', false);

  const [mode, setMode] = useState<'DIRECTO' | 'BILLETES'>('DIRECTO');
  const [directAmount, setDirectAmount] = useState<string>('');
  const [billCounts, setBillCounts] = useState<Record<string, number>>({});
  const [observaciones, setObservaciones] = useState<string>('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [closeSummary, setCloseSummary] = useState<CloseShiftResponse | null>(null);

  const denominations = useMemo(() => {
    const set = new Set<number>(BASE_DENOMINATIONS);
    for (const item of quickBillsCatalogue?.items ?? []) {
      const val = Number(item.atributos?.valor);
      if (Number.isFinite(val) && val > 0) {
        set.add(val);
      }
    }
    return Array.from(set).sort((a, b) => b - a);
  }, [quickBillsCatalogue]);

  const calculatedBillsTotal = useMemo(() => {
    return denominations.reduce((acc, denom) => {
      const count = billCounts[String(denom)] ?? 0;
      return acc + denom * count;
    }, 0);
  }, [denominations, billCounts]);

  if (!isOpen) {
    return null;
  }

  const efectivoTeorico = cashDashboard?.efectivo_teorico ?? currentShift?.saldo_inicial ?? 0;
  const declaredValue = mode === 'BILLETES' ? calculatedBillsTotal : Number(directAmount) || 0;
  const liveDifference = declaredValue - efectivoTeorico;

  const handleCloseAndReset = () => {
    setDirectAmount('');
    setBillCounts({});
    setObservaciones('');
    setErrorMsg(null);
    setCloseSummary(null);
    onClose();
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (mode === 'DIRECTO' && directAmount.trim() === '') {
      setErrorMsg('Ingresá el saldo real contado en caja.');
      return;
    }

    const filteredBills: Record<string, number> = {};
    for (const [k, v] of Object.entries(billCounts)) {
      if (v > 0) filteredBills[k] = v;
    }

    try {
      const res = await closeShift.mutateAsync({
        saldo_final_real: mode === 'DIRECTO' ? Number(directAmount) : calculatedBillsTotal,
        detalle_billetes: mode === 'BILLETES' ? filteredBills : null,
        observaciones: observaciones.trim() || undefined,
      });
      setCloseSummary(res);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al cerrar el turno');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-lg flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <h2 className="truncate text-lg font-bold text-slate-900">Cierre de Turno y Arqueo de Caja</h2>
          <button
            type="button"
            onClick={handleCloseAndReset}
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {closeSummary ? (
          <div className="flex min-h-0 flex-1 flex-col overflow-hidden">
            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
              <div className="flex items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 p-4 text-emerald-900">
                <CheckCircle2 className="h-5 w-5 shrink-0 text-emerald-600" />
                <div>
                  <p className="font-bold">Turno #{closeSummary.turno_id} cerrado correctamente</p>
                  <p className="text-xs">
                    Estado de sesión de caja: <strong>{closeSummary.estado_caja}</strong>
                  </p>
                </div>
              </div>

              <div className="grid grid-cols-1 gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs sm:grid-cols-3">
                <div>
                  <span className="text-slate-500">Efectivo Teórico</span>
                  <p className="text-sm font-bold text-slate-900">
                    {formatCurrencyARS(closeSummary.saldo_final_teorico)}
                  </p>
                </div>
                <div>
                  <span className="text-slate-500">Efectivo Declarado</span>
                  <p className="text-sm font-bold text-slate-900">
                    {formatCurrencyARS(closeSummary.saldo_final_real)}
                  </p>
                </div>
                <div>
                  <span className="text-slate-500">Diferencia</span>
                  <p
                    className={`text-sm font-bold ${
                      closeSummary.diferencia === 0 ? 'text-emerald-700' : 'text-amber-700'
                    }`}
                  >
                    {formatCurrencyARS(closeSummary.diferencia)}
                  </p>
                </div>
              </div>

              {closeSummary.advertencias.length > 0 && (
                <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
                  <p className="mb-1 flex items-center gap-1 font-semibold">
                    <AlertTriangle className="h-4 w-4 text-amber-600" />
                    Avisos informativos del cierre (RN-TUR-05):
                  </p>
                  <ul className="list-inside list-disc space-y-0.5">
                    {closeSummary.advertencias.map((w, idx) => (
                      <li key={idx}>{w}</li>
                    ))}
                  </ul>
                </div>
              )}
            </div>

            <div className="flex shrink-0 flex-wrap justify-end border-t border-slate-200 bg-slate-50/60 px-4 py-3 sm:px-6">
              <button
                type="button"
                onClick={handleCloseAndReset}
                className="rounded-lg bg-slate-900 px-5 py-2 text-sm font-semibold text-white hover:bg-slate-800"
              >
                Finalizar
              </button>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col overflow-hidden">
            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
            {errorMsg && (
              <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
                {errorMsg}
              </div>
            )}

            {/* Resumen visible (RN-CAJ-04: no arqueo ciego en MVP 1) */}
            <div className="grid grid-cols-1 gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3 sm:grid-cols-2">
              <div>
                <span className="text-xs text-slate-500">Efectivo Teórico Esperado</span>
                <p className="text-lg font-bold text-slate-900">
                  {formatCurrencyARS(efectivoTeorico)}
                </p>
              </div>
              <div>
                <span className="text-xs text-slate-500">Diferencia Proyectada</span>
                <p
                  className={`text-lg font-bold ${
                    liveDifference === 0
                      ? 'text-emerald-700'
                      : liveDifference > 0
                        ? 'text-blue-700'
                        : 'text-rose-700'
                  }`}
                >
                  {formatCurrencyARS(liveDifference)}
                </p>
              </div>
            </div>

            {/* Selector de modo de carga */}
            <div className="flex rounded-lg border border-slate-200 bg-slate-100 p-1 text-xs font-semibold">
              <button
                type="button"
                onClick={() => setMode('DIRECTO')}
                className={`flex-1 rounded-md py-2 transition ${
                  mode === 'DIRECTO' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600'
                }`}
              >
                Monto Directo
              </button>
              <button
                type="button"
                onClick={() => setMode('BILLETES')}
                className={`inline-flex flex-1 items-center justify-center gap-1.5 rounded-md py-2 transition ${
                  mode === 'BILLETES' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600'
                }`}
              >
                <Calculator className="h-3.5 w-3.5" />
                Calculadora de Billetes
              </button>
            </div>

            {mode === 'DIRECTO' ? (
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  Efectivo Físico Contado ($) *
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  required
                  autoFocus
                  value={directAmount}
                  onChange={(e) => setDirectAmount(e.target.value)}
                  placeholder="0.00"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2.5 text-lg font-bold text-slate-900 focus:border-emerald-500 focus:outline-none"
                />
              </div>
            ) : (
              <div className="space-y-2 rounded-lg border border-slate-200 p-3">
                <div className="max-h-52 space-y-2 overflow-y-auto pr-1">
                  {denominations.map((denom) => {
                    const count = billCounts[String(denom)] ?? 0;
                    return (
                      <div key={denom} className="flex items-center justify-between gap-3 text-sm">
                        <span className="w-28 font-semibold text-slate-700">
                          {formatCurrencyARS(denom)}
                        </span>
                        <input
                          type="number"
                          min="0"
                          step="1"
                          value={count || ''}
                          placeholder="0"
                          onChange={(e) => {
                            const qty = Math.max(0, parseInt(e.target.value || '0', 10) || 0);
                            setBillCounts((prev) => ({ ...prev, [String(denom)]: qty }));
                          }}
                          className="w-24 rounded border border-slate-300 px-2 py-1 text-right font-mono text-sm"
                        />
                        <span className="w-28 text-right font-mono text-xs text-slate-600">
                          {formatCurrencyARS(denom * count)}
                        </span>
                      </div>
                    );
                  })}
                </div>
                <div className="flex items-center justify-between border-t border-slate-200 pt-2 text-sm font-bold">
                  <span>Total Contado:</span>
                  <span className="text-emerald-700">
                    {formatCurrencyARS(calculatedBillsTotal)}
                  </span>
                </div>
              </div>
            )}

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Observaciones de cierre
              </label>
              <input
                type="text"
                value={observaciones}
                onChange={(e) => setObservaciones(e.target.value)}
                placeholder="Opcional: notas sobre diferencias o novedades..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
              />
            </div>

            </div>

            <div className="flex shrink-0 flex-wrap justify-end gap-2 border-t border-slate-200 bg-slate-50/60 px-4 py-3 sm:px-6">
              <button
                type="button"
                onClick={handleCloseAndReset}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Cancelar
              </button>
              <button
                type="submit"
                disabled={closeShift.isPending}
                className="inline-flex items-center gap-2 rounded-lg bg-rose-600 px-5 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-50"
              >
                <Square className="h-4 w-4" />
                {closeShift.isPending ? 'Cerrando...' : 'Confirmar Cierre de Turno'}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
