import { useEffect, useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { AlertTriangle, Calculator, ChevronDown, ChevronUp, RefreshCw, X } from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { useQuickSalesQuery } from '../../pos/hooks/usePos';
import { useSettings } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useShiftMutations } from '../hooks/useShifts';
import { shiftsService } from '../services/shiftsService';
import { suggestShiftTypeId } from '../utils/suggestShiftType';

interface HandoverModalProps {
  isOpen: boolean;
  onClose: () => void;
}

const BASE_DENOMINATIONS = [20000, 10000, 2000, 1000, 500, 200, 100];

export function HandoverModal({ isOpen, onClose }: HandoverModalProps) {
  const { cashDashboard, currentShift } = useShift();
  const { handover } = useShiftMutations();
  const { data: shiftTypes } = useSettings('TIPO_TURNO', false);
  const { data: quickBillsCatalogue } = useSettings('BILLETES_RAPIDOS', false);
  const { data: pendingQuickSales = [] } = useQuickSalesQuery('EN_ESPERA', isOpen);
  const employeesQuery = useQuery({
    queryKey: ['employees', 'active'],
    queryFn: shiftsService.listEmployees,
    enabled: isOpen,
  });

  const [showBills, setShowBills] = useState(false);
  const [billCounts, setBillCounts] = useState<Record<string, number>>({});
  const [saldoReal, setSaldoReal] = useState('');
  const [observacionesCierre, setObservacionesCierre] = useState('');
  const [tipoTurnoId, setTipoTurnoId] = useState<number | null>(null);
  const [empleadoEntranteId, setEmpleadoEntranteId] = useState<number | null>(null);
  const [pinRapido, setPinRapido] = useState('');
  const [migrarCaja, setMigrarCaja] = useState(true);
  const [saldoInicialEntrante, setSaldoInicialEntrante] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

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
    setShowBills(false);
    setBillCounts({});
    setSaldoReal(String(efectivoTeorico));
    setObservacionesCierre('');
    setPinRapido('');
    setMigrarCaja(true);
    setSaldoInicialEntrante('');
    if (shiftTypes?.items?.length) {
      setTipoTurnoId(suggestShiftTypeId(shiftTypes.items));
    }
    setEmpleadoEntranteId(null);
  }, [isOpen, efectivoTeorico, shiftTypes?.items]);

  if (!isOpen) return null;

  const operators = employeesQuery.data ?? [];
  const selectedIncoming = operators.find((o) => o.id === empleadoEntranteId);
  const requiresPin = Boolean(selectedIncoming?.tiene_pin_rapido);

  const declaredCash = showBills && billsTotal > 0 ? billsTotal : Number(saldoReal) || 0;
  const diff = declaredCash - efectivoTeorico;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (!tipoTurnoId) {
      setErrorMsg('Seleccioná el tipo de turno entrante.');
      return;
    }
    if (!empleadoEntranteId) {
      setErrorMsg('Seleccioná el empleado entrante.');
      return;
    }
    if (requiresPin && !pinRapido.trim()) {
      setErrorMsg('Ingresá el PIN rápido del empleado entrante.');
      return;
    }

    const filteredBills: Record<string, number> = {};
    for (const [k, v] of Object.entries(billCounts)) {
      if (v > 0) filteredBills[k] = v;
    }

    try {
      await handover.mutateAsync({
        saldo_final_real: showBills && Object.keys(filteredBills).length > 0 ? billsTotal : Number(saldoReal),
        detalle_billetes: showBills && Object.keys(filteredBills).length > 0 ? filteredBills : null,
        observaciones_cierre: observacionesCierre.trim() || undefined,
        tipo_turno_config_id: tipoTurnoId,
        empleado_entrante_id: empleadoEntranteId,
        pin_rapido: requiresPin ? pinRapido.trim() : undefined,
        migrar_caja: migrarCaja,
        saldo_inicial_entrante: !migrarCaja && saldoInicialEntrante.trim() !== '' ? Number(saldoInicialEntrante) : null,
      });
      onClose();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al realizar el relevo rápido');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <RefreshCw className="h-5 w-5 shrink-0 text-emerald-600" />
            <h2 className="truncate text-lg font-bold text-slate-900">Relevo Rápido de Turno</h2>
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

          {pendingQuickSales.length > 0 && (
            <div className="flex items-start gap-2 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
              <span>
                Aviso (RN-TUR-05): hay <strong>{pendingQuickSales.length}</strong> artículo(s) rápido(s) F10 en estado{' '}
                <code>EN_ESPERA</code>. Podés relevar igual.
              </span>
            </div>
          )}

          {/* Sección 1: Cierre Saliente */}
          <div className="space-y-3 rounded-lg border border-slate-200 bg-slate-50 p-4">
            <div className="flex flex-wrap items-center justify-between gap-1 text-xs">
              <span className="font-bold uppercase tracking-wider text-slate-600">
                Salida: {currentShift?.empleado_nombre ?? currentShift?.usuario} ({currentShift?.tipo_turno})
              </span>
              <span className="font-semibold text-slate-800">
                Teórico: {formatCurrencyARS(efectivoTeorico)}
              </span>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  Efectivo real contado ($) *
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  required
                  value={showBills && billsTotal > 0 ? billsTotal : saldoReal}
                  onChange={(e) => {
                    setShowBills(false);
                    setSaldoReal(e.target.value);
                  }}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-base font-bold text-slate-900 focus:border-emerald-500 focus:outline-none"
                />
              </div>
              <div className="flex flex-col justify-end rounded-lg border border-slate-200 bg-white px-3 py-2">
                <span className="text-xs text-slate-500">Diferencia</span>
                <span
                  className={`text-base font-bold tabular-nums ${
                    diff === 0 ? 'text-emerald-700' : diff > 0 ? 'text-blue-700' : 'text-rose-700'
                  }`}
                >
                  {formatCurrencyARS(diff)}
                </span>
              </div>
            </div>

            <button
              type="button"
              onClick={() => setShowBills((v) => !v)}
              className="inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-700 hover:underline"
            >
              <Calculator className="h-3.5 w-3.5" />
              Calculadora de billetes
              {showBills ? <ChevronUp className="h-3.5 w-3.5" /> : <ChevronDown className="h-3.5 w-3.5" />}
            </button>

            {showBills && (
              <div className="space-y-1.5 rounded-lg border border-slate-200 bg-white p-3">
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

            <input
              type="text"
              name="shift_closing_notes"
              autoComplete="off"
              value={observacionesCierre}
              onChange={(e) => setObservacionesCierre(e.target.value)}
              placeholder="Observación de cierre saliente (opcional)"
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs focus:border-emerald-500 focus:outline-none"
            />
          </div>

          {/* Sección 2: Entrada */}
          <div className="space-y-3 rounded-lg border border-emerald-200 bg-emerald-50/40 p-4">
            <span className="block text-xs font-bold uppercase tracking-wider text-emerald-900">
              Entrada: Nuevo Turno y Operador
            </span>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  Tipo de turno entrante *
                </label>
                <select
                  value={tipoTurnoId ?? ''}
                  onChange={(e) => setTipoTurnoId(Number(e.target.value) || null)}
                  required
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                >
                  <option value="">Elegir...</option>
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
                  Empleado entrante *
                </label>
                <select
                  value={empleadoEntranteId ?? ''}
                  onChange={(e) => {
                    setEmpleadoEntranteId(Number(e.target.value) || null);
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
            </div>

            {requiresPin && (
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  PIN Rápido ({selectedIncoming?.nombre}) *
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
                  placeholder="PIN de 4 dígitos"
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-mono tracking-widest [-webkit-text-security:disc] focus:border-emerald-500 focus:outline-none"
                />
              </div>
            )}

            <label className="flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-800">
              <input
                type="checkbox"
                checked={migrarCaja}
                onChange={(e) => setMigrarCaja(e.target.checked)}
                className="rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
              />
              Migrar efectivo actual ({formatCurrencyARS(declaredCash)}) al siguiente turno
            </label>

            {!migrarCaja && (
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  Saldo inicial ajustado para el entrante ($) *
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  required
                  value={saldoInicialEntrante}
                  onChange={(e) => setSaldoInicialEntrante(e.target.value)}
                  placeholder={String(declaredCash)}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-bold text-slate-900 focus:border-emerald-500 focus:outline-none"
                />
              </div>
            )}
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
              disabled={handover.isPending}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <RefreshCw className="h-4 w-4" />
              {handover.isPending ? 'Relevando...' : 'Confirmar Relevo'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
