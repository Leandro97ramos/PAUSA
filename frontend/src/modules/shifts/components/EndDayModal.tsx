import { useEffect, useMemo, useState } from 'react';
import { Calculator, CheckCircle2, ChevronDown, ChevronUp, Moon, Square, X } from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { useSettings } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useShiftMutations } from '../hooks/useShifts';
import type { JornadaSummaryResponse } from '../types/shifts.types';
import { JornadaSummaryCard } from './JornadaSummaryCard';

interface EndDayModalProps {
  isOpen: boolean;
  onClose: () => void;
}

const BASE_DENOMINATIONS = [20000, 10000, 2000, 1000, 500, 200, 100];

export function EndDayModal({ isOpen, onClose }: EndDayModalProps) {
  const { cashDashboard, currentShift, isShiftOpen } = useShift();
  const { endDay } = useShiftMutations();
  const { data: quickBillsCatalogue } = useSettings('BILLETES_RAPIDOS', false);

  const [showBills, setShowBills] = useState(false);
  const [billCounts, setBillCounts] = useState<Record<string, number>>({});
  const [directAmount, setDirectAmount] = useState('');
  const [observaciones, setObservaciones] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [summary, setSummary] = useState<JornadaSummaryResponse | null>(null);

  const efectivoTeorico = cashDashboard?.efectivo_teorico ?? currentShift?.saldo_inicial ?? 0;

  const denominations = useMemo(() => {
    const set = new Set<number>(BASE_DENOMINATIONS);
    for (const item of quickBillsCatalogue?.items ?? []) {
      const val = Number(item.atributos?.valor);
      if (Number.isFinite(val) && val > 0) set.add(val);
    }
    return Array.from(set).sort((a, b) => b - a);
  }, [quickBillsCatalogue]);

  const billsTotal = useMemo(
    () => denominations.reduce((acc, d) => acc + d * (billCounts[String(d)] ?? 0), 0),
    [denominations, billCounts]
  );

  useEffect(() => {
    if (!isOpen) return;
    setErrorMsg(null);
    setSummary(null);
    setShowBills(false);
    setBillCounts({});
    setDirectAmount('');
    setObservaciones('');
  }, [isOpen]);

  if (!isOpen) return null;

  const declaredCash = showBills && billsTotal > 0 ? billsTotal : Number(directAmount) || 0;
  const diff = declaredCash - efectivoTeorico;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (isShiftOpen && !showBills && directAmount.trim() === '') {
      setErrorMsg('Ingresá el efectivo final contado para cerrar el último turno.');
      return;
    }

    const filteredBills: Record<string, number> = {};
    for (const [k, v] of Object.entries(billCounts)) {
      if (v > 0) filteredBills[k] = v;
    }

    try {
      const result = await endDay.mutateAsync({
        saldo_final_real: isShiftOpen
          ? showBills && Object.keys(filteredBills).length > 0
            ? billsTotal
            : Number(directAmount)
          : null,
        detalle_billetes: isShiftOpen && showBills && Object.keys(filteredBills).length > 0 ? filteredBills : null,
        observaciones: observaciones.trim() || undefined,
      });
      setSummary(result);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al terminar el día');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-2xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Moon className="h-5 w-5 shrink-0 text-rose-600" />
            <h2 className="truncate text-lg font-bold text-slate-900">
              {summary ? 'Resumen Z Consolidado de la Jornada' : 'Terminar Día'}
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {summary ? (
          <div className="flex min-h-0 flex-1 flex-col overflow-hidden">
            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
              <div className="flex items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-900">
                <CheckCircle2 className="h-5 w-5 shrink-0 text-emerald-600" />
                <span>
                  Jornada <strong>#{summary.jornada.id}</strong> cerrada correctamente.
                </span>
              </div>

              <JornadaSummaryCard summary={summary} />
            </div>

            <div className="flex shrink-0 flex-wrap justify-end border-t border-slate-200 bg-slate-50/60 px-4 py-3 sm:px-6">
              <button
                type="button"
                onClick={onClose}
                className="rounded-lg bg-slate-900 px-5 py-2 text-sm font-semibold text-white hover:bg-slate-800"
              >
                Cerrar Resumen
              </button>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} autoComplete="off" className="flex min-h-0 flex-1 flex-col overflow-hidden">
            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
            {errorMsg && (
              <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
                {errorMsg}
              </div>
            )}

            {isShiftOpen ? (
              <>
                <div className="grid grid-cols-1 gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3 sm:grid-cols-2">
                  <div>
                    <span className="text-xs text-slate-500">Efectivo teórico actual</span>
                    <p className="text-lg font-bold text-slate-900">
                      {formatCurrencyARS(efectivoTeorico)}
                    </p>
                  </div>
                  <div>
                    <span className="text-xs text-slate-500">Diferencia proyectada</span>
                    <p
                      className={`text-lg font-bold ${
                        diff === 0 ? 'text-emerald-700' : diff > 0 ? 'text-blue-700' : 'text-rose-700'
                      }`}
                    >
                      {formatCurrencyARS(diff)}
                    </p>
                  </div>
                </div>

                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">
                    Efectivo físico final contado ($) *
                  </label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    required={!showBills}
                    autoFocus
                    value={showBills && billsTotal > 0 ? billsTotal : directAmount}
                    onChange={(e) => {
                      setShowBills(false);
                      setDirectAmount(e.target.value);
                    }}
                    placeholder="0.00"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2.5 text-lg font-bold text-slate-900 focus:border-rose-500 focus:outline-none"
                  />
                </div>

                <button
                  type="button"
                  onClick={() => setShowBills((v) => !v)}
                  className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-700 hover:underline"
                >
                  <Calculator className="h-3.5 w-3.5" />
                  Calculadora de billetes
                  {showBills ? <ChevronUp className="h-3.5 w-3.5" /> : <ChevronDown className="h-3.5 w-3.5" />}
                </button>

                {showBills && (
                  <div className="space-y-1.5 rounded-lg border border-slate-200 p-3">
                    {denominations.map((denom) => {
                      const qty = billCounts[String(denom)] ?? 0;
                      return (
                        <div key={denom} className="flex items-center justify-between gap-2 text-xs">
                          <span className="w-20 shrink-0 font-semibold text-slate-700 sm:w-24">{formatCurrencyARS(denom)}</span>
                          <input
                            type="number"
                            min="0"
                            step="1"
                            value={qty || ''}
                            placeholder="0"
                            onChange={(e) => {
                              const n = Math.max(0, parseInt(e.target.value || '0', 10) || 0);
                              setBillCounts((prev) => ({ ...prev, [String(denom)]: n }));
                            }}
                            className="w-16 rounded border border-slate-300 px-2 py-1 text-right font-mono sm:w-20"
                          />
                          <span className="w-20 shrink-0 text-right font-mono text-slate-600 sm:w-24">
                            {formatCurrencyARS(denom * qty)}
                          </span>
                        </div>
                      );
                    })}
                    <div className="flex justify-between border-t border-slate-200 pt-1.5 text-xs font-bold">
                      <span>Total contado</span>
                      <span className="text-emerald-700">{formatCurrencyARS(billsTotal)}</span>
                    </div>
                  </div>
                )}
              </>
            ) : (
              <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700">
                No hay turno abierto actualmente. Al confirmar, se cerrará la jornada comercial y se generará el resumen consolidado.
              </div>
            )}

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Observaciones de cierre del día
              </label>
              <input
                type="text"
                name="day_close_notes"
                autoComplete="off"
                value={observaciones}
                onChange={(e) => setObservaciones(e.target.value)}
                placeholder="Opcional: novedades del cierre..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-rose-500 focus:outline-none"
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
                disabled={endDay.isPending}
                className="inline-flex items-center gap-2 rounded-lg bg-rose-600 px-5 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-50"
              >
                <Square className="h-4 w-4" />
                {endDay.isPending ? 'Cerrando día...' : 'Confirmar y Ver Resumen Z'}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
