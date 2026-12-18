import type { StockStatus } from '../types/inventory.types';

interface StockAlertsProps {
  status: StockStatus;
  stockActual: number;
  stockIdeal: number;
}

export function StockAlerts({ status, stockActual, stockIdeal }: StockAlertsProps) {
  const toRestock = Math.max(0, stockIdeal - stockActual);

  const badgeClass =
    status === 'SIN_STOCK'
      ? 'bg-rose-100 text-rose-800 border-rose-200'
      : status === 'CRITICO'
        ? 'bg-amber-100 text-amber-800 border-amber-200'
        : 'bg-emerald-100 text-emerald-800 border-emerald-200';

  const label =
    status === 'SIN_STOCK' ? 'Sin Stock' : status === 'CRITICO' ? 'Crítico' : 'OK';

  return (
    <div className="flex flex-col items-start gap-0.5">
      <span className={`inline-flex rounded-full border px-2 py-0.5 text-[11px] font-semibold ${badgeClass}`}>
        {label}
      </span>
      {status !== 'NORMAL' && toRestock > 0 && (
        <span className="text-[10px] text-slate-500">Reponer: +{toRestock}</span>
      )}
    </div>
  );
}
