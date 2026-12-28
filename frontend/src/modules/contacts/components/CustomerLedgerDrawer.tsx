import { useEffect, useMemo, useState, type FormEvent } from 'react';
import {
  ArrowDownLeft,
  ArrowUpRight,
  ChevronDown,
  ChevronUp,
  Clock,
  CreditCard,
  Play,
  ReceiptText,
  X,
} from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useSaleDetailQuery } from '../../pos/hooks/usePos';
import { useContactsMutations, useCustomerMovementsQuery } from '../hooks/useContacts';
import type { CustomerItem } from '../types/contacts.types';
import { WhatsAppButton } from './WhatsAppButton';

interface CustomerLedgerDrawerProps {
  customer: CustomerItem | null;
  onClose: () => void;
}

function ExpandedSaleItems({ saleId }: { saleId: number }) {
  const { data: sale, isLoading } = useSaleDetailQuery(saleId);

  if (isLoading) {
    return <p className="mt-2 text-[11px] text-slate-500">Cargando detalle de venta #{saleId}...</p>;
  }
  if (!sale) {
    return null;
  }

  return (
    <div className="mt-2 rounded-lg border border-slate-200 bg-white p-2.5 text-xs">
      <p className="mb-1.5 font-semibold text-slate-700">
        Detalle de Venta #{sale.id} ({sale.items.length} ítem/s)
      </p>
      <ul className="divide-y divide-slate-100">
        {sale.items.map((item) => (
          <li key={item.id} className="flex items-center justify-between py-1">
            <span className="text-slate-700">
              {item.cantidad} x {item.nombre}
            </span>
            <span className="font-semibold text-slate-900">
              {formatCurrencyARS(item.subtotal)}
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}

export function CustomerLedgerDrawer({ customer, onClose }: CustomerLedgerDrawerProps) {
  const { isShiftOpen, showOpenShiftModal } = useShift();
  const { data: paymentCatalogue } = useCatalogue('METODOS_PAGO', false);
  const { data: movements = [], isLoading: loadingMovements } = useCustomerMovementsQuery(
    customer?.id ?? null
  );
  const { registerPayment } = useContactsMutations();

  const [liveCustomer, setLiveCustomer] = useState<CustomerItem | null>(customer);
  const [montoInput, setMontoInput] = useState('');
  const [metodoPagoId, setMetodoPagoId] = useState<number | ''>('');
  const [descripcion, setDescripcion] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [lastReceiptMsg, setLastReceiptMsg] = useState<string | null>(null);
  const [expandedSaleId, setExpandedSaleId] = useState<number | null>(null);

  useEffect(() => {
    setLiveCustomer(customer);
    setMontoInput(customer && customer.saldo_actual > 0 ? String(customer.saldo_actual) : '');
    setDescripcion('');
    setErrorMsg(null);
    setLastReceiptMsg(null);
    setExpandedSaleId(null);
  }, [customer]);

  const validMethods = useMemo(
    () => (paymentCatalogue?.items ?? []).filter((m) => m.codigo !== 'FIADO'),
    [paymentCatalogue]
  );

  useEffect(() => {
    if (metodoPagoId === '' && validMethods.length > 0) {
      const cash = validMethods.find((m) => m.codigo === 'EFECTIVO') ?? validMethods[0];
      setMetodoPagoId(cash.id);
    }
  }, [metodoPagoId, validMethods]);

  if (!liveCustomer) return null;

  const usagePct =
    liveCustomer.limite_credito > 0
      ? Math.min(100, Math.max(0, (liveCustomer.saldo_actual / liveCustomer.limite_credito) * 100))
      : liveCustomer.saldo_actual > 0
        ? 100
        : 0;

  const handlePaymentSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setLastReceiptMsg(null);

    const parsedMonto = Number(montoInput);
    if (!parsedMonto || parsedMonto <= 0) {
      setErrorMsg('Ingresá un monto de abono mayor a $0.');
      return;
    }
    if (!metodoPagoId) {
      setErrorMsg('Seleccioná el medio de pago recibido.');
      return;
    }

    try {
      const res = await registerPayment.mutateAsync({
        customerId: liveCustomer.id,
        payload: {
          monto: parsedMonto,
          metodo_pago_config_id: Number(metodoPagoId),
          descripcion: descripcion.trim() || undefined,
        },
      });
      setLiveCustomer(res.cliente);
      setMontoInput(res.cliente.saldo_actual > 0 ? String(res.cliente.saldo_actual) : '');
      setDescripcion('');
      setLastReceiptMsg(
        `Abono #${res.movimiento.id} por ${formatCurrencyARS(res.movimiento.monto)} (${
          res.movimiento.metodo_pago_nombre ?? 'Pago'
        }) impactado en Tesorería. Nuevo saldo: ${formatCurrencyARS(res.cliente.saldo_actual)}.`
      );
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al registrar el abono');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/50">
      <div className="flex h-[100dvh] w-full max-w-2xl flex-col overflow-hidden bg-white shadow-2xl">
        {/* Cabecera */}
        <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:gap-3 sm:px-6 sm:py-4">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="truncate text-lg font-bold text-slate-900">{liveCustomer.nombre}</h2>
              <span
                className={`shrink-0 rounded-full px-2.5 py-0.5 text-[11px] font-bold ${
                  liveCustomer.credito_activo
                    ? 'bg-emerald-100 text-emerald-800'
                    : 'bg-rose-100 text-rose-800'
                }`}
              >
                {liveCustomer.estado_credito_nombre ??
                  (liveCustomer.credito_activo ? 'ACTIVO' : 'SUSPENDIDO')}
              </span>
            </div>
            <p className="text-xs text-slate-500">
              Cliente #{liveCustomer.id}
              {liveCustomer.tipo_cliente_nombre ? ` · ${liveCustomer.tipo_cliente_nombre}` : ''}
              {liveCustomer.telefono ? ` · ${liveCustomer.telefono}` : ''}
            </p>
          </div>

          <div className="flex shrink-0 items-center gap-2">
            <WhatsAppButton
              phone={liveCustomer.telefono}
              nombre={liveCustomer.nombre}
              saldoActual={liveCustomer.saldo_actual}
            />
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100"
            >
              <X className="h-5 w-5" />
            </button>
          </div>
        </div>

        <div className="min-h-0 flex-1 space-y-5 overflow-y-auto p-4 sm:p-6">
          {/* Resumen de Saldo y Límite */}
          <div className="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <div>
                <span className="text-xs font-semibold text-slate-500">Saldo Actual (Deuda)</span>
                <p
                  className={`text-xl font-extrabold ${
                    liveCustomer.saldo_actual > 0 ? 'text-rose-700' : 'text-emerald-700'
                  }`}
                >
                  {formatCurrencyARS(liveCustomer.saldo_actual)}
                </p>
              </div>
              <div>
                <span className="text-xs font-semibold text-slate-500">Límite Autorizado</span>
                <p className="text-xl font-bold text-slate-900">
                  {formatCurrencyARS(liveCustomer.limite_credito)}
                </p>
              </div>
              <div>
                <span className="text-xs font-semibold text-slate-500">Crédito Disponible</span>
                <p className="text-xl font-bold text-emerald-800">
                  {formatCurrencyARS(liveCustomer.credito_disponible)}
                </p>
              </div>
            </div>

            <div>
              <div className="mb-1 flex justify-between text-[11px] font-semibold text-slate-600">
                <span>Uso de línea de crédito</span>
                <span>{usagePct.toFixed(0)}%</span>
              </div>
              <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-200">
                <div
                  className={`h-full transition-all ${
                    usagePct >= 90
                      ? 'bg-rose-600'
                      : usagePct >= 65
                        ? 'bg-amber-500'
                        : 'bg-emerald-500'
                  }`}
                  style={{ width: `${usagePct}%` }}
                />
              </div>
            </div>
          </div>

          {/* Formulario de Cobro / Abono (RN-FIA-02) */}
          <div className="rounded-xl border border-emerald-200 bg-emerald-50/40 p-4">
            <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
              <h3 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <CreditCard className="h-4 w-4 text-emerald-600" />
                Registrar Cobro / Abono en Cuenta Corriente
              </h3>
              {liveCustomer.saldo_actual > 0 && isShiftOpen && (
                <button
                  type="button"
                  onClick={() => setMontoInput(String(liveCustomer.saldo_actual))}
                  className="text-xs font-semibold text-emerald-700 hover:underline"
                >
                  Cargar saldo total ({formatCurrencyARS(liveCustomer.saldo_actual)})
                </button>
              )}
            </div>

            {!isShiftOpen ? (
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2.5 text-xs text-amber-900">
                <span className="flex items-center gap-2">
                  <Clock className="h-4 w-4 text-amber-600" />
                  Para cobrar un abono e impactarlo en Tesorería debés tener un turno abierto
                  (RN-FIA-02).
                </span>
                <button
                  type="button"
                  onClick={showOpenShiftModal}
                  className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-3 py-1.5 font-semibold text-white hover:bg-emerald-700"
                >
                  <Play className="h-3.5 w-3.5" />
                  Abrir Turno
                </button>
              </div>
            ) : (
              <form onSubmit={handlePaymentSubmit} className="space-y-3">
                {errorMsg && (
                  <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800">
                    {errorMsg}
                  </div>
                )}

                {lastReceiptMsg && (
                  <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-emerald-300 bg-emerald-100/70 px-3 py-2 text-xs font-medium text-emerald-950">
                    <span>{lastReceiptMsg}</span>
                    <WhatsAppButton
                      phone={liveCustomer.telefono}
                      nombre={liveCustomer.nombre}
                      customMessage={`Hola ${liveCustomer.nombre}, registramos tu pago en PAUSA. Tu nuevo saldo en cuenta corriente es ${formatCurrencyARS(liveCustomer.saldo_actual)}. ¡Gracias!`}
                      compact
                    />
                  </div>
                )}

                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-slate-700">
                      Monto a Abonar ($) *
                    </label>
                    <input
                      type="number"
                      step="0.01"
                      min="0.01"
                      required
                      value={montoInput}
                      onChange={(e) => setMontoInput(e.target.value)}
                      placeholder="0.00"
                      className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-bold text-slate-900 focus:border-emerald-500 focus:outline-none"
                    />
                  </div>

                  <div>
                    <label className="mb-1 block text-xs font-semibold text-slate-700">
                      Medio de Pago (impacta en Caja) *
                    </label>
                    <select
                      value={metodoPagoId}
                      required
                      onChange={(e) =>
                        setMetodoPagoId(e.target.value ? Number(e.target.value) : '')
                      }
                      className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    >
                      <option value="">Seleccionar medio...</option>
                      {validMethods.map((m) => (
                        <option key={m.id} value={m.id}>
                          {m.nombre}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <div className="flex flex-col gap-2 sm:flex-row">
                  <input
                    type="text"
                    value={descripcion}
                    onChange={(e) => setDescripcion(e.target.value)}
                    placeholder="Concepto / observación opcional (ej: Entrega quincena)"
                    className="min-w-0 flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs focus:border-emerald-500 focus:outline-none"
                  />
                  <button
                    type="submit"
                    disabled={registerPayment.isPending}
                    className="shrink-0 rounded-lg bg-emerald-600 px-4 py-2 text-xs font-bold text-white hover:bg-emerald-700 disabled:opacity-50"
                  >
                    {registerPayment.isPending ? 'Registrando...' : 'Confirmar Abono'}
                  </button>
                </div>
              </form>
            )}
          </div>

          {/* Historial del Libro Mayor */}
          <div className="space-y-2.5">
            <h3 className="flex items-center gap-2 text-sm font-bold text-slate-800">
              <ReceiptText className="h-4 w-4 text-slate-500" />
              Libro Mayor de Movimientos ({movements.length})
            </h3>

            {loadingMovements ? (
              <p className="py-6 text-center text-xs text-slate-500">Cargando movimientos...</p>
            ) : movements.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
                Este cliente aún no registra cargos por ventas al fiado ni abonos.
              </div>
            ) : (
              <div className="space-y-2">
                {movements.map((mov) => {
                  const isCargo = mov.tipo_movimiento === 'CARGO';
                  const isExpanded = mov.venta_id !== null && expandedSaleId === mov.venta_id;

                  return (
                    <div
                      key={mov.id}
                      className="rounded-xl border border-slate-200 bg-slate-50/70 p-3 text-xs"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="flex items-center gap-2">
                          <span
                            className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-bold ${
                              isCargo
                                ? 'bg-rose-100 text-rose-800'
                                : 'bg-emerald-100 text-emerald-800'
                            }`}
                          >
                            {isCargo ? (
                              <ArrowUpRight className="h-3 w-3" />
                            ) : (
                              <ArrowDownLeft className="h-3 w-3" />
                            )}
                            {mov.tipo_movimiento}
                          </span>
                          <span className="font-semibold text-slate-900">
                            {mov.descripcion ??
                              (isCargo ? `Venta #${mov.venta_id}` : 'Abono a cuenta')}
                          </span>
                          {mov.metodo_pago_nombre && (
                            <span className="rounded bg-slate-200 px-1.5 py-0.5 text-[10px] font-semibold text-slate-700">
                              {mov.metodo_pago_nombre}
                            </span>
                          )}
                        </div>

                        <span
                          className={`text-sm font-extrabold ${
                            isCargo ? 'text-rose-700' : 'text-emerald-700'
                          }`}
                        >
                          {isCargo ? '+' : '-'}
                          {formatCurrencyARS(mov.monto)}
                        </span>
                      </div>

                      <div className="mt-1.5 flex items-center justify-between text-[11px] text-slate-500">
                        <span>
                          {new Date(mov.fecha).toLocaleString('es-AR')}
                          {mov.caja_sesion_id ? ` · Sesión Caja #${mov.caja_sesion_id}` : ''}
                        </span>

                        {mov.venta_id !== null && (
                          <button
                            type="button"
                            onClick={() =>
                              setExpandedSaleId(isExpanded ? null : mov.venta_id)
                            }
                            className="inline-flex items-center gap-1 font-semibold text-emerald-700 hover:underline"
                          >
                            {isExpanded ? (
                              <>
                                Ocultar ítems <ChevronUp className="h-3 w-3" />
                              </>
                            ) : (
                              <>
                                Ver productos Venta #{mov.venta_id}{' '}
                                <ChevronDown className="h-3 w-3" />
                              </>
                            )}
                          </button>
                        )}
                      </div>

                      {isExpanded && mov.venta_id !== null && (
                        <ExpandedSaleItems saleId={mov.venta_id} />
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
