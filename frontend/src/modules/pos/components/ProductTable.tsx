import { Minus, Plus, Trash2, Zap } from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import type { PosCartItem } from '../types/pos.types';
import { ProductThumbnail } from './ProductThumbnail';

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
    <div className="flex min-h-[180px] flex-1 flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm lg:min-h-0">
      <div className="min-h-0 flex-1 overflow-auto">
        <table className="min-w-[680px] w-full divide-y divide-slate-200 text-base">
          <thead className="sticky top-0 z-10 bg-slate-50 text-left text-sm font-semibold uppercase tracking-wider text-slate-600">
            <tr>
              <th className="whitespace-nowrap px-3 py-2.5">Código / Tipo</th>
              <th className="px-3 py-2.5">Descripción</th>
              <th className="whitespace-nowrap px-3 py-2.5 text-center">Cantidad</th>
              <th className="whitespace-nowrap px-3 py-2.5 text-right">P. Unitario</th>
              <th className="whitespace-nowrap px-3 py-2.5 text-right">Descuento ($)</th>
              <th className="whitespace-nowrap px-3 py-2.5 text-right">Subtotal</th>
              <th className="whitespace-nowrap px-3 py-2.5 text-right">Quitar</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {items.map((item) => {
              const subtotal = Math.max(0, item.cantidad * item.precio_unitario - item.descuento);
              return (
                <tr key={item.lineKey} className="hover:bg-slate-50/70">
                  <td className="whitespace-nowrap px-3 py-2 font-mono text-sm text-slate-600">
                    {item.es_rapido ? (
                      <span className="inline-flex items-center gap-1 rounded bg-amber-100 px-2 py-0.5 font-sans text-xs font-bold text-amber-800">
                        <Zap className="h-3 w-3 shrink-0" />
                        RÁPIDO F10
                      </span>
                    ) : (
                      item.codigo_barras ?? `#${item.producto_id}`
                    )}
                  </td>
                  <td className="min-w-[190px] max-w-[280px] px-3 py-2">
                    <div className="flex min-w-0 items-center gap-2.5">
                      {item.es_rapido ? (
                        <div
                          aria-hidden="true"
                          className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-amber-200 bg-amber-50 text-amber-600"
                        >
                          <Zap className="h-4 w-4" />
                        </div>
                      ) : (
                        <ProductThumbnail
                          src={item.imagen_url}
                          alt={item.nombre}
                          className="h-9 w-9"
                          iconClassName="h-4 w-4"
                        />
                      )}
                      <div className="min-w-0">
                        <span className="line-clamp-2 text-base font-semibold text-slate-900">
                          {item.nombre}
                        </span>
                        {item.nro_lista !== 1 && (
                          <span className="mt-0.5 inline-flex rounded bg-slate-100 px-1.5 py-0.5 text-xs font-semibold text-slate-600">
                            Lista {item.nro_lista}
                          </span>
                        )}
                      </div>
                    </div>
                  </td>
                  <td className="whitespace-nowrap px-3 py-2">
                    {item.es_rapido ? (
                      <div className="flex items-center justify-center">
                        <span
                          title="Los artículos rápidos F10 se registran por monto único (cantidad fija 1)"
                          className="rounded bg-amber-50 px-2.5 py-1 text-base font-bold text-amber-800"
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
                          className="shrink-0 rounded border border-slate-300 p-1.5 text-slate-600 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
                        >
                          <Minus className="h-3.5 w-3.5" />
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
                          className="w-16 shrink-0 rounded border border-slate-300 px-1.5 py-1 text-center text-base font-semibold"
                        />
                        <button
                          type="button"
                          onClick={() =>
                            onUpdateQuantity(item.lineKey, Math.max(1, Math.round(item.cantidad)) + 1)
                          }
                          className="shrink-0 rounded border border-slate-300 p-1.5 text-slate-600 hover:bg-slate-100"
                        >
                          <Plus className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    )}
                  </td>
                  <td className="whitespace-nowrap px-3 py-2 text-right">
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
                      className="w-28 shrink-0 rounded border border-slate-300 px-2 py-1 text-right text-base font-semibold"
                    />
                  </td>
                  <td className="whitespace-nowrap px-3 py-2 text-right">
                    <input
                      type="number"
                      min={0}
                      step={1}
                      value={item.descuento}
                      onChange={(e) => {
                        const val = parseFloat(e.target.value);
                        onUpdateDiscount(item.lineKey, Number.isFinite(val) && val >= 0 ? val : 0);
                      }}
                      className="w-24 shrink-0 rounded border border-slate-300 px-2 py-1 text-right text-sm font-medium"
                    />
                  </td>
                  <td className="whitespace-nowrap px-3 py-2 text-right text-base font-bold text-slate-900">
                    {formatCurrencyARS(subtotal)}
                  </td>
                  <td className="whitespace-nowrap px-3 py-2 text-right">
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
                <td colSpan={7} className="px-4 py-10 text-center text-base text-slate-400">
                  Escaneá un código de barras EAN, presioná <kbd className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-sm text-slate-600">F2</kbd> para buscar o <kbd className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-sm text-slate-600">F10</kbd> para artículo rápido.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
