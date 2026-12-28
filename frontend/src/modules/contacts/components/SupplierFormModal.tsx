import { useEffect, useState, type FormEvent } from 'react';
import { Save, Truck, X } from 'lucide-react';
import { useContactsMutations } from '../hooks/useContacts';
import type { SupplierItem } from '../types/contacts.types';

interface SupplierFormModalProps {
  isOpen: boolean;
  supplier: SupplierItem | null;
  onClose: () => void;
}

export function SupplierFormModal({ isOpen, supplier, onClose }: SupplierFormModalProps) {
  const isEditing = Boolean(supplier);
  const { createSupplier, updateSupplier } = useContactsMutations();

  const [nombre, setNombre] = useState('');
  const [telefono, setTelefono] = useState('');
  const [cuit, setCuit] = useState('');
  const [email, setEmail] = useState('');
  const [notas, setNotas] = useState('');
  const [visible, setVisible] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setNombre(supplier?.nombre ?? '');
      setTelefono(supplier?.telefono ?? '');
      setCuit(supplier?.cuit ?? '');
      setEmail(supplier?.email ?? '');
      setNotas(supplier?.notas ?? '');
      setVisible(supplier?.visible ?? true);
      setErrorMsg(null);
    }
  }, [isOpen, supplier]);

  if (!isOpen) return null;

  const isPending = createSupplier.isPending || updateSupplier.isPending;

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    if (!nombre.trim()) {
      setErrorMsg('El nombre o razón social del proveedor es obligatorio.');
      return;
    }

    try {
      if (isEditing && supplier) {
        await updateSupplier.mutateAsync({
          id: supplier.id,
          payload: {
            nombre: nombre.trim(),
            telefono: telefono.trim(),
            cuit: cuit.trim(),
            email: email.trim(),
            notas: notas.trim(),
            visible,
          },
        });
      } else {
        await createSupplier.mutateAsync({
          nombre: nombre.trim(),
          telefono: telefono.trim() || undefined,
          cuit: cuit.trim() || undefined,
          email: email.trim() || undefined,
          notas: notas.trim() || undefined,
        });
      }
      onClose();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al guardar el proveedor');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-lg flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2">
            <Truck className="h-5 w-5 shrink-0 text-emerald-600" />
            <h2 className="truncate text-lg font-bold text-slate-900">
              {isEditing ? `Editar Proveedor: ${supplier?.nombre}` : 'Nuevo Proveedor'}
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

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Nombre / Razón Social *
            </label>
            <input
              type="text"
              required
              autoFocus
              value={nombre}
              onChange={(e) => setNombre(e.target.value)}
              placeholder="Ej: Distribuidora Mayorista Sur"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
            />
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Teléfono / WhatsApp
              </label>
              <input
                type="tel"
                value={telefono}
                onChange={(e) => setTelefono(e.target.value)}
                placeholder="+54911..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">CUIT</label>
              <input
                type="text"
                value={cuit}
                onChange={(e) => setCuit(e.target.value)}
                placeholder="30-12345678-9"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Email</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="pedidos@distribuidora.com"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Notas / Días de Visita y Rubros
            </label>
            <textarea
              rows={2}
              value={notas}
              onChange={(e) => setNotas(e.target.value)}
              placeholder="Ej: Visita martes y viernes · Bebidas y snacks"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
            />
          </div>

          {isEditing && !supplier?.visible && (
            <label className="flex items-center gap-2 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs font-semibold text-amber-900">
              <input
                type="checkbox"
                checked={visible}
                onChange={(e) => setVisible(e.target.checked)}
                className="rounded text-emerald-600 focus:ring-emerald-500"
              />
              Reactivar proveedor (volver a mostrar en selectores de inventario)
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
              {isPending ? 'Guardando...' : 'Guardar Proveedor'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
