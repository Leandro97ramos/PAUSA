import { useEffect, useState } from 'react';
import { CheckCircle2, Plus, Split, Trash2, X } from 'lucide-react';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useCustomersQuery } from '../../contacts/hooks/useContacts';
import { ChangeCalculator } from './ChangeCalculator';

interface PaymentLeg {
  id: string;
  metodoPagoConfigId: number;
  codigo: string;
  nombre: string;
  monto: number;
}

interface CombinedPaymentModalProps {
  isOpen: boolean;
  saleTotal: number;
  clienteId: number | null;
  onClienteIdChange: (next: string) => void;
  isSubmitting: boolean;
  onConfirm: (pagos: Array<{ metodo_pago_config_id: number; monto: number }>) => Promise<void>;
  onClose: () => void;
}

export function CombinedPaymentModal({
  isOpen,
  saleTotal,
  clienteId,
  onClienteIdChange,
  isSubmitting,
  onConfirm,
  onClose,
}: CombinedPaymentModalProps) {
  const { data: methodsCatalogue } = useCatalogue('METODOS_PAGO', false);
  const { data: customersList = [] } = useCustomersQuery({}, isOpen);
  const methods = methodsCatalogue?.items ?? [];

  const [nonCashLegs, setNonCashLegs] = useState<PaymentLeg[]>([]);
  const [selectedMethodId, setSelectedMethodId] = useState<number | ''>('');
  const [legAmountInput, setLegAmountInput] = useState<string>('');
  const [cashTenderedInput, setCashTenderedInput] = useState<string>('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setNonCashLegs([]);
      setSelectedMethodId('');
      setLegAmountInput('');
      setCashTenderedInput('');
      setErrorMsg(null);
    }
  }, [isOpen]);

  if (!isOpen) {
    return null;
  }

  const cashMethod = methods.find((m) => m.codigo === 'EFECTIVO');
  const nonCashMethods = methods.filter((m) => m.codigo !== 'EFECTIVO');

  const nonCashSum = nonCashLegs.reduce((acc, l) => acc + l.monto, 0);
  const remainingBalance = Math.max(0, Math.round((saleTotal - nonCashSum) * 100) / 100);
  const includesFiado = nonCashLegs.some((l) => l.codigo === 'FIADO');

  const handleAddNonCashLeg = () => {
    setErrorMsg(null);
    if (!selectedMethodId) {
      setErrorMsg('Seleccioná un medio electrónico o Cuenta Corriente.');
      return;
    }
    const method = nonCashMethods.find((m) => m.id === Number(selectedMethodId));
    if (!method) return;

    const amount = Number(legAmountInput) || 0;
    if (amount <= 0) {
      setErrorMsg('El monto del tramo debe ser mayor a $0.');
      return;
    }
    if (amount > remainingBalance) {
      setErrorMsg(
        `RN-POS-03: ${method.nombre} no puede superar el saldo pendiente (${formatCurrencyARS(
          remainingBalance
        )}) ni generar vuelto.`
      );
      return;
    }

    setNonCashLegs((prev) => [
      ...prev,
      {
        id: `${method.id}-${Date.now()}`,
        metodoPagoConfigId: method.id,
        codigo: method.codigo,
        nombre: method.nombre,
        monto: amount,
      },
    ]);
    setLegAmountInput('');
    setSelectedMethodId('');
  };

  const handleConfirm = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (includesFiado && !clienteId) {
      setErrorMsg('RN-POS-04: Las ventas con tramo en Cuenta Corriente (Fiado) exigen ID de cliente.');
      return;
    }

    const pagos: Array<{ metodo_pago_config_id: number; monto: number }> = nonCashLegs.map((l) => ({
      metodo_pago_config_id: l.metodoPagoConfigId,
      monto: l.monto,
    }));

    if (remainingBalance > 0) {
      if (!cashMethod) {
        setErrorMsg('No se encontró el método EFECTIVO en configuraciones.');
        return;
      }
      const tendered =
        cashTenderedInput.trim() === '' ? remainingBalance : Number(cashTenderedInput) || 0;
      if (tendered < remainingBalance) {
        setErrorMsg('El efectivo recibido es menor al saldo restante a cubrir.');
        return;
      }
      pagos.push({
        metodo_pago_config_id: cashMethod.id,
        monto: tendered,
      });
    }

    try {
      await onConfirm(pagos);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al procesar pago combinado');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-lg flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Split className="h-5 w-5 shrink-0 text-emerald-600" />
            <h2 className="truncate text-lg font-bold text-slate-900">Combinar Pagos (RN-POS-03)</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleConfirm} className="flex min-h-0 flex-1 flex-col overflow-hidden">
          <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
          {errorMsg && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
              {errorMsg}
            </div>
          )}

          <div className="grid grid-cols-1 gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3 sm:grid-cols-2">
            <div>
              <span className="text-sm text-slate-500">Total de la Venta</span>
              <p className="text-xl font-bold text-slate-900">{formatCurrencyARS(saleTotal)}</p>
            </div>
            <div>
              <span className="text-sm text-slate-500">Saldo Restante (a cubrir en Efectivo)</span>
              <p className="text-xl font-bold text-emerald-700">
                {formatCurrencyARS(remainingBalance)}
              </p>
            </div>
          </div>

          {/* Agregar tramo electrónico o Fiado */}
          <div className="space-y-2 rounded-lg border border-slate-200 p-3">
            <span className="block text-sm font-bold uppercase text-slate-600">
              1. Tramos Electrónicos / Cuenta Corriente (sin vuelto)
            </span>
            <div className="flex flex-col gap-2 sm:flex-row sm:flex-wrap">
              <select
                value={selectedMethodId}
                onChange={(e) =>
                  setSelectedMethodId(e.target.value ? Number(e.target.value) : '')
                }
                className="min-w-0 flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">Elegir medio...</option>
                {nonCashMethods.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.nombre}
                  </option>
                ))}
              </select>
              <input
                type="number"
                step={1}
                min={1}
                max={remainingBalance}
                value={legAmountInput}
                onChange={(e) => setLegAmountInput(e.target.value)}
                placeholder={`Máx ${remainingBalance}`}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-base font-semibold sm:w-32"
              />
              <button
                type="button"
                disabled={remainingBalance <= 0}
                onClick={handleAddNonCashLeg}
                className="inline-flex shrink-0 items-center justify-center gap-1 rounded-lg bg-slate-800 px-3 py-2 text-sm font-semibold text-white hover:bg-slate-700 disabled:opacity-40"
              >
                <Plus className="h-3.5 w-3.5" />
                Agregar
              </button>
            </div>

            {nonCashLegs.length > 0 && (
              <ul className="divide-y divide-slate-100 pt-2 text-base">
                {nonCashLegs.map((leg) => (
                  <li key={leg.id} className="flex items-center justify-between py-1.5">
                    <span className="font-medium text-slate-800">{leg.nombre}</span>
                    <div className="flex items-center gap-2">
                      <span className="font-bold text-slate-900">
                        {formatCurrencyARS(leg.monto)}
                      </span>
                      <button
                        type="button"
                        onClick={() =>
                          setNonCashLegs((prev) => prev.filter((item) => item.id !== leg.id))
                        }
                        className="rounded p-1 text-slate-400 hover:text-rose-600"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>

          {includesFiado && (
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">
                Cliente para Cuenta Corriente (Obligatorio RN-POS-04) *
              </label>
              <select
                required
                value={clienteId ?? ''}
                onChange={(e) => onClienteIdChange(e.target.value)}
                className="w-full rounded-lg border border-amber-300 bg-amber-50/40 px-3 py-2 text-sm"
              >
                <option value="">Seleccionar cliente...</option>
                {customersList.map((c) => (
                  <option key={c.id} value={String(c.id)}>
                    #{c.id} {c.nombre} —{' '}
                    {c.credito_activo
                      ? `Disp: ${formatCurrencyARS(c.credito_disponible)}`
                      : 'SUSPENDIDO'}
                  </option>
                ))}
              </select>
            </div>
          )}

          {/* Tramo final en Efectivo con Calculadora de Vuelto */}
          {remainingBalance > 0 && (
            <ChangeCalculator
              cashDue={remainingBalance}
              cashTenderedInput={cashTenderedInput}
              onCashTenderedChange={setCashTenderedInput}
            />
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
            <button
              type="submit"
              disabled={isSubmitting}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <CheckCircle2 className="h-4 w-4" />
              {isSubmitting ? 'Confirmando...' : 'Confirmar Cobro Combinado'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
