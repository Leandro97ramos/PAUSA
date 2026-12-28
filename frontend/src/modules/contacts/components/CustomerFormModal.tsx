import { useEffect, useState, type FormEvent } from 'react';
import { Save, UserPlus, X } from 'lucide-react';
import { DynamicSelect } from '../../../shared/components/DynamicSelect';
import { useContactsMutations } from '../hooks/useContacts';
import type { CustomerItem } from '../types/contacts.types';

interface CustomerFormModalProps {
  isOpen: boolean;
  customer: CustomerItem | null;
  onClose: () => void;
}

export function CustomerFormModal({ isOpen, customer, onClose }: CustomerFormModalProps) {
  const isEditing = Boolean(customer);
  const { createCustomer, updateCustomer } = useContactsMutations();

  const [nombre, setNombre] = useState('');
  const [telefono, setTelefono] = useState('');
  const [tipoClienteId, setTipoClienteId] = useState<number | null>(null);
  const [estadoCreditoId, setEstadoCreditoId] = useState<number | null>(null);
  const [limiteCredito, setLimiteCredito] = useState('10000');
  const [visible, setVisible] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setNombre(customer?.nombre ?? '');
      setTelefono(customer?.telefono ?? '');
      setTipoClienteId(customer?.tipo_cliente_config_id ?? null);
      setEstadoCreditoId(customer?.estado_credito_config_id ?? null);
      setLimiteCredito(String(customer?.limite_credito ?? 15000));
      setVisible(customer?.visible ?? true);
      setErrorMsg(null);
    }
  }, [isOpen, customer]);

  if (!isOpen) return null;

  const isPending = createCustomer.isPending || updateCustomer.isPending;

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (!nombre.trim()) {
      setErrorMsg('El nombre del cliente es obligatorio.');
      return;
    }

    const parsedLimit = Number(limiteCredito);
    if (Number.isNaN(parsedLimit) || parsedLimit < 0) {
      setErrorMsg('El límite de crédito debe ser mayor o igual a $0.');
      return;
    }

    try {
      if (isEditing && customer) {
        await updateCustomer.mutateAsync({
          id: customer.id,
          payload: {
            nombre: nombre.trim(),
            telefono: telefono.trim(),
            tipo_cliente_config_id: tipoClienteId,
            estado_credito_config_id: estadoCreditoId,
            limite_credito: parsedLimit,
            visible,
          },
        });
      } else {
        await createCustomer.mutateAsync({
          nombre: nombre.trim(),
          telefono: telefono.trim() || undefined,
          tipo_cliente_config_id: tipoClienteId,
          estado_credito_config_id: estadoCreditoId,
          limite_credito: parsedLimit,
        });
      }
      onClose();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al guardar el cliente');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-lg flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <UserPlus className="h-5 w-5 shrink-0 text-emerald-600" />
            <h2 className="truncate text-lg font-bold text-slate-900">
              {isEditing ? `Editar Cliente: ${customer?.nombre}` : 'Nuevo Cliente / Cuenta Corriente'}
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

        <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col overflow-hidden">
          <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
          {errorMsg && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800">
              {errorMsg}
            </div>
          )}

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Nombre completo *
              </label>
              <input
                type="text"
                required
                autoFocus
                value={nombre}
                onChange={(e) => setNombre(e.target.value)}
                placeholder="Ej: Gastón Pérez"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Teléfono WhatsApp
              </label>
              <input
                type="tel"
                value={telefono}
                onChange={(e) => setTelefono(e.target.value)}
                placeholder="Ej: +5491123456789"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <DynamicSelect
              headerCode="TIPO_CLIENTE"
              label="Tipo de Cliente"
              value={tipoClienteId}
              onChange={(id) => setTipoClienteId(id)}
              placeholder="Vecino / Particular..."
            />

            <DynamicSelect
              headerCode="ESTADO_CREDITO"
              label="Estado de Crédito (RN-POS-04)"
              value={estadoCreditoId}
              onChange={(id) => setEstadoCreditoId(id)}
              allowQuickAdd={false}
              placeholder="Activo (por defecto)"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Límite de Crédito Autorizado ($) *
            </label>
            <input
              type="number"
              step="0.01"
              min="0"
              required
              value={limiteCredito}
              onChange={(e) => setLimiteCredito(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-base font-bold text-slate-900 focus:border-emerald-500 focus:outline-none"
            />
            <span className="mt-1 block text-[11px] text-slate-500">
              El POS bloqueará ventas al fiado que superen este límite o si el estado no es ACTIVO.
            </span>
          </div>

          {isEditing && !customer?.visible && (
            <label className="flex items-center gap-2 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs font-semibold text-amber-900">
              <input
                type="checkbox"
                checked={visible}
                onChange={(e) => setVisible(e.target.checked)}
                className="rounded text-emerald-600 focus:ring-emerald-500"
              />
              Reactivar cliente (volver a mostrar como visible)
            </label>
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
              disabled={isPending}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <Save className="h-4 w-4" />
              {isPending ? 'Guardando...' : 'Guardar Cliente'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
