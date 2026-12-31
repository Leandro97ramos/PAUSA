import { useEffect, useState } from 'react';
import { Minus, Plus, RotateCcw, X } from 'lucide-react';
import { DynamicSelect } from '../../../shared/components/DynamicSelect';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useCustomersQuery } from '../../contacts/hooks/useContacts';
import { usePosMutations, useSaleDetailQuery } from '../hooks/usePos';

interface ReturnSaleModalProps {
  saleId: number | null;
  onClose: () => void;
}

const ALLOWED_REFUND_CODES = new Set(['EFECTIVO', 'TRANSFERENCIA', 'FIADO', 'ABONO']);

export function ReturnSaleModal({ saleId, onClose }: ReturnSaleModalProps) {
  const { data: sale, isLoading } = useSaleDetailQuery(saleId);
  const { data: paymentMethods } = useCatalogue('METODOS_PAGO', false);
  const { registerReturn } = usePosMutations();

  const [motivoId, setMotivoId] = useState<number | null>(null);
  const [metodoReintegroId, setMetodoReintegroId] = useState<number | ''>('');
  const [selectedClienteId, setSelectedClienteId] = useState<string>('');
  const [reintegrarStock, setReintegrarStock] = useState<boolean>(true);
  const [observaciones, setObservaciones] = useState<string>('');
  const [returnQuantities, setReturnQuantities] = useState<Record<number, number>>({});
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const refundMethods = (paymentMethods?.items ?? []).filter((m) =>
    ALLOWED_REFUND_CODES.has(m.codigo.toUpperCase())
  );
  const selectedRefundMethod =
    refundMethods.find((m) => m.id === Number(metodoReintegroId)) ?? null;
  const isCreditAbono =
    selectedRefundMethod != null &&
    (selectedRefundMethod.codigo.toUpperCase() === 'FIADO' ||
      selectedRefundMethod.codigo.toUpperCase() === 'ABONO');

  const { data: customersList = [], isLoading: isLoadingCustomers } = useCustomersQuery(
    { includeHidden: false },
    saleId != null && isCreditAbono
  );

  useEffect(() => {
    if (sale) {
      setMotivoId(null);
      setReintegrarStock(true);
      setObservaciones('');
      setErrorMsg(null);
      setSelectedClienteId(sale.cliente_id != null ? String(sale.cliente_id) : '');

      const initialQty: Record<number, number> = {};
      for (const item of sale.items) {
        const remaining = Math.max(0, Math.round(Number(item.cantidad) - Number(item.cantidad_devuelta)));
        initialQty[item.id] = remaining;
      }
      setReturnQuantities(initialQty);

      const cashOption = (paymentMethods?.items ?? []).find((m) => m.codigo === 'EFECTIVO');
      setMetodoReintegroId(cashOption ? cashOption.id : '');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [sale?.id]);

  useEffect(() => {
    if (sale && metodoReintegroId === '') {
      const cashOption = (paymentMethods?.items ?? []).find((m) => m.codigo === 'EFECTIVO');
      if (cashOption) {
        setMetodoReintegroId(cashOption.id);
      }
    }
  }, [sale, paymentMethods, metodoReintegroId]);

  if (saleId == null) {
    return null;
  }

  const missingCreditClient = isCreditAbono && !selectedClienteId.trim();
  const originalClientNotInList =
    sale?.cliente_id != null && !customersList.some((c) => c.id === sale.cliente_id);

  const selectedLines = (sale?.items ?? [])
    .map((item) => {
      const available = Math.max(0, Math.round(Number(item.cantidad) - Number(item.cantidad_devuelta)));
      const qty = Math.min(available, Math.max(0, Math.trunc(returnQuantities[item.id] ?? 0)));
      const unitNet = Number(item.subtotal) / Number(item.cantidad);
      const montoReintegro = Math.round(qty * unitNet * 100) / 100;
      return {
        detalle_venta_id: item.id,
        cantidad: qty,
        monto_reintegro: montoReintegro,
      };
    })
    .filter((l) => l.cantidad > 0 && l.monto_reintegro > 0);

  const totalRefund = selectedLines.reduce((acc, l) => acc + l.monto_reintegro, 0);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (!motivoId) {
      setErrorMsg('Seleccioná el motivo obligatorio de devolución (RN-POS-06).');
      return;
    }
    if (!metodoReintegroId) {
      setErrorMsg('Seleccioná el medio de reintegro.');
      return;
    }
    if (missingCreditClient) {
      setErrorMsg('Debe seleccionar un cliente para acreditar en cuenta corriente.');
      return;
    }
    if (selectedLines.length === 0) {
      setErrorMsg('Seleccioná al menos 1 unidad para devolver.');
      return;
    }

    try {
      await registerReturn.mutateAsync({
        saleId,
        payload: {
          motivo_devolucion_config_id: motivoId,
          metodo_reintegro_config_id: Number(metodoReintegroId),
          reintegrar_stock: reintegrarStock,
          observaciones: observaciones.trim() || undefined,
          cliente_id: isCreditAbono && selectedClienteId.trim() ? Number(selectedClienteId) : undefined,
          items_devueltos: selectedLines,
        },
      });
      onClose();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al registrar devolución');
    }
  };

  return (
    <div className="fixed inset-0 z-[60] flex items-center justify-center overflow-y-auto bg-slate-900/60 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-2xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <RotateCcw className="h-5 w-5 shrink-0 text-rose-600" />
            <div className="min-w-0">
              <h2 className="truncate text-lg font-bold text-slate-900">
                Devolución / Anulación de Venta #{saleId}
              </h2>
              <p className="text-xs text-slate-500">
                Sin PIN de supervisor · Motivo, medio de reintegro y selector de stock (RN-POS-06)
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {isLoading || !sale ? (
          <div className="p-8 text-center text-sm text-slate-500">Cargando detalle de venta...</div>
        ) : (
          <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col overflow-hidden">
            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
            {errorMsg && (
              <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
                {errorMsg}
              </div>
            )}

            <div className="grid gap-3 sm:grid-cols-2">
              <DynamicSelect
                headerCode="MOTIVO_DEVOLUCION"
                label="Motivo de Devolución"
                value={motivoId}
                onChange={(id) => setMotivoId(id)}
                allowQuickAdd={false}
                required
              />

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  Medio de Reintegro *
                </label>
                <select
                  required
                  value={metodoReintegroId}
                  onChange={(e) =>
                    setMetodoReintegroId(e.target.value ? Number(e.target.value) : '')
                  }
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                >
                  <option value="">Elegir medio...</option>
                  {refundMethods.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.codigo === 'FIADO' ? 'Abono en Cuenta Corriente' : m.nombre}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {isCreditAbono && (
              <div className="rounded-lg border border-amber-200 bg-amber-50 p-3.5">
                <label className="mb-1 block text-xs font-bold text-amber-950">
                  Cliente para acreditar en Cuenta Corriente *
                </label>
                <p className="mb-2 text-[11px] text-amber-800">
                  {sale.cliente_id != null
                    ? `Cliente original de la venta: ${sale.cliente_nombre ?? `Cliente #${sale.cliente_id}`}. Podés mantenerlo o elegir otro cliente activo.`
                    : 'La venta original no tenía cliente asignado. Seleccioná obligatoriamente un cliente para acreditar el saldo.'}
                </p>
                <select
                  required
                  value={selectedClienteId}
                  onChange={(e) => setSelectedClienteId(e.target.value)}
                  disabled={isLoadingCustomers}
                  className="w-full rounded-lg border border-amber-300 bg-white px-3 py-2 text-sm focus:border-amber-500 focus:outline-none disabled:opacity-60"
                >
                  <option value="">
                    {isLoadingCustomers ? 'Cargando clientes...' : 'Seleccionar cliente...'}
                  </option>
                  {originalClientNotInList && sale.cliente_id != null && (
                    <option value={String(sale.cliente_id)}>
                      #{sale.cliente_id} {sale.cliente_nombre ?? 'Cliente original'}
                    </option>
                  )}
                  {customersList.map((c) => (
                    <option key={c.id} value={String(c.id)}>
                      #{c.id} {c.nombre}
                    </option>
                  ))}
                </select>
              </div>
            )}

            <label className="flex cursor-pointer items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-4 py-3">
              <div>
                <span className="block text-sm font-semibold text-slate-900">
                  Reintegrar mercadería al stock
                </span>
                <span className="text-xs text-slate-500">
                  Desmarcar si el producto está abierto, vencido o defectuoso.
                </span>
              </div>
              <input
                type="checkbox"
                checked={reintegrarStock}
                onChange={(e) => setReintegrarStock(e.target.checked)}
                className="h-4 w-4 rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
              />
            </label>

            {/* Selección por ítem */}
            <div className="overflow-x-auto rounded-lg border border-slate-200">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                  <tr>
                    <th className="px-3 py-2">Ítem</th>
                    <th className="px-3 py-2 text-center">Vendidas / Disp.</th>
                    <th className="px-3 py-2 text-center">Cant. a Devolver</th>
                    <th className="px-3 py-2 text-right">Subtotal Línea</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {sale.items.map((item) => {
                    const available = Math.max(
                      0,
                      Math.round(Number(item.cantidad) - Number(item.cantidad_devuelta))
                    );
                    const val = returnQuantities[item.id] ?? 0;
                    return (
                      <tr key={item.id}>
                        <td className="px-3 py-2 font-medium text-slate-900">{item.nombre}</td>
                        <td className="px-3 py-2 text-center text-xs text-slate-600">
                          {Math.round(Number(item.cantidad))} / <strong>{available}</strong>
                        </td>
                        <td className="px-3 py-2">
                          <div className="flex items-center justify-center gap-1">
                            <button
                              type="button"
                              disabled={available <= 0 || val <= 0}
                              onClick={() =>
                                setReturnQuantities((prev) => ({
                                  ...prev,
                                  [item.id]: Math.max(0, val - 1),
                                }))
                              }
                              className="rounded border border-slate-300 p-1 text-slate-600 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
                            >
                              <Minus className="h-3 w-3" />
                            </button>
                            <input
                              type="number"
                              min={0}
                              max={available}
                              step={1}
                              disabled={available <= 0}
                              value={val}
                              onChange={(e) => {
                                const parsed = parseInt(e.target.value || '0', 10);
                                const next = Math.min(
                                  available,
                                  Math.max(0, Number.isFinite(parsed) ? parsed : 0)
                                );
                                setReturnQuantities((prev) => ({ ...prev, [item.id]: next }));
                              }}
                              className="w-16 rounded border border-slate-300 px-2 py-1 text-center font-semibold disabled:bg-slate-100"
                            />
                            <button
                              type="button"
                              disabled={available <= 0 || val >= available}
                              onClick={() =>
                                setReturnQuantities((prev) => ({
                                  ...prev,
                                  [item.id]: Math.min(available, val + 1),
                                }))
                              }
                              className="rounded border border-slate-300 p-1 text-slate-600 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
                            >
                              <Plus className="h-3 w-3" />
                            </button>
                          </div>
                        </td>
                        <td className="px-3 py-2 text-right font-semibold text-slate-800">
                          {formatCurrencyARS(item.subtotal)}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Observaciones
              </label>
              <input
                type="text"
                value={observaciones}
                onChange={(e) => setObservaciones(e.target.value)}
                placeholder="Detalle opcional de la devolución..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            </div>

            <div className="flex shrink-0 flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-4 py-3 sm:px-6">
              <div>
                <span className="text-xs text-slate-500">Total a Reintegrar</span>
                <p className="text-lg font-extrabold text-rose-700">
                  {formatCurrencyARS(totalRefund)}
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={onClose}
                  className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  disabled={registerReturn.isPending || selectedLines.length === 0 || missingCreditClient}
                  className="rounded-lg bg-rose-600 px-5 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-50"
                >
                  {registerReturn.isPending ? 'Procesando...' : 'Confirmar Devolución'}
                </button>
              </div>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
