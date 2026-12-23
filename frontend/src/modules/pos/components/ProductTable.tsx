import { Minus, Plus, Trash2, Zap } from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import type { PosCartItem } from '../types/pos.types';

interface ProductTableProps {
  items: PosCartItem[];
  onUpdateQuantity: (lineKey: string, nextQty: number) => void;
  onUpdateUnitPrice: (lineKey: string, nextPrice: number) => void;
  onUpdateDiscount: (lineKey: string, nextDiscount: number) => void;
  onRemoveItem: (lineKey: string) => void;
}

export function ProductTable({
  items,
  onUpdateQuantity,
  onUpdateUnitPrice,
  onUpdateDiscount,
  onRemoveItem,
}: ProductTableProps) {
  return (
    <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
      <table className="min-w-full divide-y divide-slate-200 text-sm">
        <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
          <tr>
            <th className="px-4 py-3">Código / Tipo</th>
            <th className="px-4 py-3">Descripción</th>
            <th className="px-4 py-3 text-center">Cantidad</th>
            <th className="px-4 py-3 text-right">P. Unitario</th>
            <th className="px-4 py-3 text-right">Descuento ($)</th>
            <th className="px-4 py-3 text-right">Subtotal</th>
            <th className="px-4 py-3 text-right">Quitar</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100">
          {items.map((item) => {
            const subtotal = Math.max(0, item.cantidad * item.precio_unitario - item.descuento);
            return (
              <tr key={item.lineKey} className="hover:bg-slate-50/70">
                <td className="px-4 py-2.5 font-mono text-xs text-slate-600">
                  {item.es_rapido ? (
                    <span className="inline-flex items-center gap-1 rounded bg-amber-100 px-2 py-0.5 font-sans text-[11px] font-bold text-amber-800">
                      <Zap className="h-3 w-3" />
                      RÁPIDO F10
                    </span>
                  ) : (
                    item.codigo_barras ?? `#${item.producto_id}`
                  )}
                </td>
                <td className="px-4 py-2.5 font-semibold text-slate-900">
                  {item.nombre}
                  <span className="ml-2 text-[11px] font-normal text-slate-400">
                    (L{item.nro_lista})
                  </span>
                </td>
                <td className="px-4 py-2.5">
                  {item.es_rapido ? (
                    <div className="flex items-center justify-center">
                      <span
                        title="Los artículos rápidos F10 se registran por monto único (cantidad fija 1)"
                        className="rounded bg-amber-50 px-2.5 py-1 text-xs font-bold text-amber-800"
                      >
                        1
                      </span>
                    </div>
                  ) : (
                    <div className="flex items-center justify-center gap-1">
                      <button
                        type="button"
                        disabled={item.cantidad <= 1}
                        onClick={() =>
                          onUpdateQuantity(item.lineKey, Math.max(1, Math.round(item.cantidad) - 1))
                        }
                        className="rounded border border-slate-300 p-1 text-slate-600 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
                      >
                        <Minus className="h-3 w-3" />
                      </button>
                      <input
                        type="number"
                        min={1}
                        step={1}
                        value={item.cantidad}
                        onChange={(e) => {
                          const val = parseInt(e.target.value, 10);
                          if (Number.isFinite(val) && val >= 1) {
                            onUpdateQuantity(item.lineKey, val);
                          }
                        }}
                        className="w-16 rounded border border-slate-300 px-2 py-1 text-center font-semibold"
                      />
                      <button
                        type="button"
                        onClick={() =>
                          onUpdateQuantity(item.lineKey, Math.max(1, Math.round(item.cantidad)) + 1)
                        }
                        className="rounded border border-slate-300 p-1 text-slate-600 hover:bg-slate-100"
                      >
                        <Plus className="h-3 w-3" />
                      </button>
                    </div>
                  )}
                </td>
                <td className="px-4 py-2.5 text-right">
                  <input
                    type="number"
                    min={0}
                    step={1}
                    value={item.precio_unitario}
                    onChange={(e) => {
                      const val = parseFloat(e.target.value);
                      if (Number.isFinite(val) && val >= 0) {
                        onUpdateUnitPrice(item.lineKey, val);
                      }
                    }}
                    className="w-24 rounded border border-slate-300 px-2 py-1 text-right font-semibold"
                  />
                </td>
                <td className="px-4 py-2.5 text-right">
                  <input
                    type="number"
                    min={0}
                    step={1}
                    value={item.descuento}
                    onChange={(e) => {
                      const val = parseFloat(e.target.value);
                      onUpdateDiscount(item.lineKey, Number.isFinite(val) && val >= 0 ? val : 0);
                    }}
                    className="w-20 rounded border border-slate-300 px-2 py-1 text-right text-xs"
                  />
                </td>
                <td className="px-4 py-2.5 text-right font-bold text-slate-900">
                  {formatCurrencyARS(subtotal)}
                </td>
                <td className="px-4 py-2.5 text-right">
                  <button
                    type="button"
                    onClick={() => onRemoveItem(item.lineKey)}
                    className="rounded p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                    title="Quitar ítem"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </td>
              </tr>
            );
          })}
          {items.length === 0 && (
            <tr>
              <td colSpan={7} className="px-4 py-12 text-center text-slate-400">
                Escaneá un código de barras EAN, presioná <kbd className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs text-slate-600">F2</kbd> para buscar o <kbd className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs text-slate-600">F10</kbd> para artículo rápido.
              </td>
            </tr>
          )}
        </tbody>
      </table>
    </div>
  );
}
