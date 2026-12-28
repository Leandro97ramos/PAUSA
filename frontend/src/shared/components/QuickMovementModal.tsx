import { useEffect, useMemo, useState } from 'react';
import { AlertTriangle, ArrowDownCircle, ArrowUpCircle, Clock, Save, X } from 'lucide-react';
import { useShift } from '../../app/ShiftContext';
import { CreatableConfigSelect } from '../../modules/settings/components/CreatableConfigSelect';
import { useTreasuryMutations } from '../../modules/treasury/hooks/useTreasury';
import { useCatalogue } from '../hooks/useSettings';
import { ApiClientError } from '../services/apiClient';
import { formatCurrencyARS } from '../utils/formatters';

interface QuickMovementModalProps {
  isOpen: boolean;
  defaultEsIngreso?: boolean;
  onClose: () => void;
}

export function QuickMovementModal({
  isOpen,
  defaultEsIngreso = false,
  onClose,
}: QuickMovementModalProps) {
  const { isShiftOpen, cashDashboard, showOpenShiftModal } = useShift();
  const { registerQuickMovement } = useTreasuryMutations();
  const { data: destinosCatalogue } = useCatalogue('DESTINOS_CAJA', false);
  const destinos = useMemo(() => destinosCatalogue?.items ?? [], [destinosCatalogue]);

  const [esIngreso, setEsIngreso] = useState<boolean>(defaultEsIngreso);
  const [monto, setMonto] = useState<string>('');
  const [destino, setDestino] = useState<string>('');
  const [descripcion, setDescripcion] = useState<string>('');
  const [motivoConfigId, setMotivoConfigId] = useState<number | null>(null);
  const [referenciaExterna, setReferenciaExterna] = useState<string>('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [insufficientCashWarning, setInsufficientCashWarning] = useState<string | null>(null);

  const pickDefaultDestino = (ingreso: boolean): string => {
    const preferredCode = ingreso ? 'CAJA_LOCAL' : 'PROVEEDOR';
    const found = destinos.find((d) => d.codigo === preferredCode);
    if (found) return found.nombre;
    return destinos[0]?.nombre ?? (ingreso ? 'Caja Local' : 'Proveedor');
  };

  useEffect(() => {
    if (isOpen) {
      setEsIngreso(defaultEsIngreso);
      setMonto('');
      setDestino(pickDefaultDestino(defaultEsIngreso));
      setDescripcion('');
      setMotivoConfigId(null);
      setReferenciaExterna('');
      setErrorMsg(null);
      setInsufficientCashWarning(null);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, defaultEsIngreso]);

  useEffect(() => {
    if (!isOpen || destinos.length === 0) return;
    if (!destino) {
      setDestino(pickDefaultDestino(esIngreso));
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, destinos, destino]);

  if (!isOpen) {
    return null;
  }

  const parsedMonto = Number(monto) || 0;
  const efectivoTeorico = cashDashboard?.efectivo_teorico ?? 0;
  const exceedsLiveCash = !esIngreso && isShiftOpen && parsedMonto > efectivoTeorico;

  const submitMovement = async (confirmarSinSaldo: boolean) => {
    setErrorMsg(null);

    if (parsedMonto <= 0) {
      setErrorMsg('El monto debe ser mayor a $0.');
      return;
    }
    if (!descripcion.trim() || !destino.trim()) {
      setErrorMsg('El destino y el detalle son obligatorios.');
      return;
    }

    try {
      await registerQuickMovement.mutateAsync({
        es_ingreso: esIngreso,
        monto: parsedMonto,
        destino: destino.trim(),
        descripcion: descripcion.trim(),
        tipo_movimiento_config_id: motivoConfigId ? Number(motivoConfigId) : null,
        referencia_externa: referenciaExterna.trim() || undefined,
        confirmar_sin_saldo: confirmarSinSaldo,
      });
      onClose();
    } catch (err) {
      if (
        err instanceof ApiClientError &&
        (err.code === 'CAJ_INSUFFICIENT_THEORETICAL_CASH' || err.status === 409)
      ) {
        setInsufficientCashWarning(err.message);
        return;
      }
      setErrorMsg(err instanceof Error ? err.message : 'Error al registrar movimiento');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-lg flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div
          className={`flex shrink-0 items-center justify-between gap-2 border-b px-4 py-3 sm:px-6 sm:py-4 ${
            esIngreso
              ? 'border-emerald-200 bg-emerald-50 text-emerald-950'
              : 'border-rose-200 bg-rose-50 text-rose-950'
          }`}
        >
          <div className="flex min-w-0 items-center gap-2">
            {esIngreso ? (
              <ArrowUpCircle className="h-5 w-5 shrink-0 text-emerald-600" />
            ) : (
              <ArrowDownCircle className="h-5 w-5 shrink-0 text-rose-600" />
            )}
            <h2 className="truncate text-lg font-bold">Realizar Movimiento Rápido (Alt+M)</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1 text-slate-500 hover:bg-white/60 hover:text-slate-800"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {!isShiftOpen ? (
          <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 text-center sm:p-6">
            <p className="text-sm text-slate-600">
              Para registrar ingresos o egresos de caja es obligatorio tener un turno{' '}
              <strong>ABIERTO</strong> (RN-TUR-01).
            </p>
            <div className="flex flex-wrap justify-center gap-2">
              <button
                type="button"
                onClick={onClose}
                className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700"
              >
                Cerrar
              </button>
              <button
                type="button"
                onClick={() => {
                  onClose();
                  showOpenShiftModal();
                }}
                className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
              >
                <Clock className="h-4 w-4" />
                Abrir Turno Ahora
              </button>
            </div>
          </div>
        ) : (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              void submitMovement(false);
            }}
            className="flex min-h-0 flex-1 flex-col overflow-hidden"
          >
            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
            {/* Switch Ingreso / Egreso */}
            <div className="grid grid-cols-2 gap-2 rounded-lg border border-slate-200 bg-slate-100 p-1">
              <button
                type="button"
                onClick={() => {
                  setEsIngreso(true);
                  setMotivoConfigId(null);
                  setDestino(pickDefaultDestino(true));
                  setInsufficientCashWarning(null);
                }}
                className={`flex items-center justify-center gap-2 rounded-md py-2 text-sm font-bold transition ${
                  esIngreso
                    ? 'bg-emerald-600 text-white shadow-sm'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                <ArrowUpCircle className="h-4 w-4" />
                Ingreso (+)
              </button>
              <button
                type="button"
                onClick={() => {
                  setEsIngreso(false);
                  setMotivoConfigId(null);
                  setDestino(pickDefaultDestino(false));
                  setInsufficientCashWarning(null);
                }}
                className={`flex items-center justify-center gap-2 rounded-md py-2 text-sm font-bold transition ${
                  !esIngreso
                    ? 'bg-rose-600 text-white shadow-sm'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                <ArrowDownCircle className="h-4 w-4" />
                Egreso (-)
              </button>
            </div>

            {errorMsg && (
              <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
                {errorMsg}
              </div>
            )}

            {/* Advertencia estructurada RN-CAJ-02 con botón "Confirmar igual" */}
            {insufficientCashWarning && (
              <div className="space-y-3 rounded-lg border border-amber-300 bg-amber-50 p-4 text-sm text-amber-950">
                <div className="flex items-start gap-2">
                  <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
                  <div>
                    <p className="font-bold">Efectivo teórico insuficiente (RN-CAJ-02)</p>
                    <p className="mt-0.5 text-xs text-amber-900">{insufficientCashWarning}</p>
                  </div>
                </div>
                <div className="flex justify-end gap-2">
                  <button
                    type="button"
                    onClick={() => setInsufficientCashWarning(null)}
                    className="rounded-lg border border-amber-300 bg-white px-3 py-1.5 text-xs font-semibold text-amber-900 hover:bg-amber-100"
                  >
                    Corregir monto
                  </button>
                  <button
                    type="button"
                    disabled={registerQuickMovement.isPending}
                    onClick={() => void submitMovement(true)}
                    className="rounded-lg bg-amber-600 px-3 py-1.5 text-xs font-bold text-white hover:bg-amber-700 disabled:opacity-50"
                  >
                    Confirmar igual
                  </button>
                </div>
              </div>
            )}

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  Monto ($) *
                </label>
                <input
                  type="number"
                  step={1}
                  min={1}
                  required
                  autoFocus
                  value={monto}
                  onChange={(e) => {
                    setMonto(e.target.value);
                    setInsufficientCashWarning(null);
                  }}
                  placeholder="0"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-base font-bold text-slate-900 focus:border-emerald-500 focus:outline-none"
                />
                {!esIngreso && (
                  <span className="mt-1 block text-[11px] text-slate-500">
                    Disponible teórico: <strong>{formatCurrencyARS(efectivoTeorico)}</strong>
                  </span>
                )}
              </div>

              <CreatableConfigSelect
                headerCode="DESTINOS_CAJA"
                valueMode="name"
                label="Destino / Origen"
                value={destino || null}
                onChange={(val) => setDestino(val ?? '')}
                required
                allowClear={false}
                placeholder="Seleccionar o crear destino..."
              />
            </div>

            {exceedsLiveCash && !insufficientCashWarning && (
              <p className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
                Aviso en vivo: el egreso supera el efectivo teórico actual (
                {formatCurrencyARS(efectivoTeorico)}). Al guardar se solicitará confirmación.
              </p>
            )}

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Detalle / Descripción *
              </label>
              <input
                type="text"
                required
                value={descripcion}
                onChange={(e) => setDescripcion(e.target.value)}
                placeholder={
                  esIngreso
                    ? 'Ej: Ingreso de cambio billetes chicos'
                    : 'Ej: Pago distribuidor panificados'
                }
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
              />
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <CreatableConfigSelect
                headerCode={esIngreso ? 'MOTIVO_INGRESO' : 'MOTIVO_EGRESO'}
                valueMode="id"
                label="Motivo catalogado (Opcional · RN-CAJ-03)"
                value={motivoConfigId}
                onChange={(id) => setMotivoConfigId(id)}
                placeholder="Sin especificar (rápido)"
              />

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  Comprobante / Ref. (Opcional)
                </label>
                <input
                  type="text"
                  value={referenciaExterna}
                  onChange={(e) => setReferenciaExterna(e.target.value)}
                  placeholder="Ej: FAC-C-00123"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                />
              </div>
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
                disabled={registerQuickMovement.isPending}
                className={`inline-flex items-center gap-2 rounded-lg px-5 py-2 text-sm font-semibold text-white disabled:opacity-50 ${
                  esIngreso
                    ? 'bg-emerald-600 hover:bg-emerald-700'
                    : 'bg-rose-600 hover:bg-rose-700'
                }`}
              >
                <Save className="h-4 w-4" />
                {registerQuickMovement.isPending
                  ? 'Guardando...'
                  : esIngreso
                    ? 'Registrar Ingreso'
                    : 'Registrar Egreso'}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
