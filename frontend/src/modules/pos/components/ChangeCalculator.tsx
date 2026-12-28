import { Banknote } from 'lucide-react';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';

interface ChangeCalculatorProps {
  cashDue: number;
  cashTenderedInput: string;
  onCashTenderedChange: (next: string) => void;
}

/**
 * Calculadora de vuelto usando billetes rápidos dinámicos (BILLETES_RAPIDOS de 01.7).
 * Solo aplica al tramo en EFECTIVO según RN-POS-03.
 */
export function ChangeCalculator({
  cashDue,
  cashTenderedInput,
  onCashTenderedChange,
}: ChangeCalculatorProps) {
  const { data: billsCatalogue } = useCatalogue('BILLETES_RAPIDOS', false);
  const quickBills = (billsCatalogue?.items ?? [])
    .map((item) => ({
      id: item.id,
      label: item.nombre,
      valor: Number(item.atributos?.valor) || 0,
    }))
    .filter((b) => b.valor > 0);

  const tendered = cashTenderedInput.trim() === '' ? cashDue : Number(cashTenderedInput) || 0;
  const vuelto = Math.max(0, tendered - cashDue);
  const faltante = Math.max(0, cashDue - tendered);

  const addQuickBill = (amount: number) => {
    const current = Number(cashTenderedInput) || 0;
    onCashTenderedChange(String(current + amount));
  };

  return (
    <div className="space-y-2.5 rounded-xl border border-emerald-200 bg-emerald-50/50 p-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-emerald-900">
          <Banknote className="h-4 w-4 text-emerald-600" />
          Calculadora de Vuelto (Efectivo)
        </span>
        <button
          type="button"
          onClick={() => onCashTenderedChange(String(cashDue))}
          className="rounded border border-emerald-300 bg-white px-2 py-0.5 text-[11px] font-semibold text-emerald-800 hover:bg-emerald-100"
        >
          Exacto ({formatCurrencyARS(cashDue)})
        </button>
      </div>

      {/* Billetes rápidos desde configuración */}
      {quickBills.length > 0 && (
        <div className="flex flex-wrap gap-1.5">
          {quickBills.map((bill) => (
            <button
              key={bill.id}
              type="button"
              onClick={() => addQuickBill(bill.valor)}
              className="rounded-lg border border-emerald-300 bg-white px-2.5 py-1 text-xs font-bold text-emerald-900 shadow-sm hover:bg-emerald-100"
            >
              +{bill.label}
            </button>
          ))}
          {cashTenderedInput !== '' && (
            <button
              type="button"
              onClick={() => onCashTenderedChange('')}
              className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-[11px] font-medium text-slate-600 hover:bg-slate-100"
            >
              Limpiar
            </button>
          )}
        </div>
      )}

      <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
        <div>
          <label className="mb-1 block text-[11px] font-semibold text-emerald-900">
            Recibido en Efectivo ($)
          </label>
          <input
            type="number"
            min={0}
            step={1}
            value={cashTenderedInput}
            onChange={(e) => onCashTenderedChange(e.target.value)}
            placeholder={String(cashDue)}
            className="w-full rounded-lg border border-emerald-300 bg-white px-3 py-1.5 text-sm font-bold text-slate-900 focus:border-emerald-600 focus:outline-none"
          />
        </div>

        <div className="flex flex-col justify-end rounded-lg bg-white px-3 py-1.5 text-right shadow-sm">
          <span className="text-[11px] text-slate-500">
            {faltante > 0 ? 'Faltante' : 'Vuelto a entregar'}
          </span>
          <span
            className={`text-base font-extrabold ${
              faltante > 0 ? 'text-rose-600' : 'text-emerald-700'
            }`}
          >
            {formatCurrencyARS(faltante > 0 ? faltante : vuelto)}
          </span>
        </div>
      </div>
    </div>
  );
}
