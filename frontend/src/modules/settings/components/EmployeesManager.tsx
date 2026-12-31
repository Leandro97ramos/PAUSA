import { useMemo, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Eye,
  EyeOff,
  KeyRound,
  Loader2,
  Pencil,
  Plus,
  Search,
  ShieldCheck,
  Trash2,
  UserPlus,
  X,
} from 'lucide-react';
import { LazyLoadFooter } from '../../../shared/components/LazyLoadFooter';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import { apiGet, apiPatch, apiPost, apiPut } from '../../../shared/services/apiClient';

export type EmployeeRole = 'CAJERO' | 'ENCARGADO' | 'ADMIN';

export interface EmployeeItem {
  id: number;
  nombre: string;
  rol_operativo: EmployeeRole;
  visible: boolean;
  tiene_pin_rapido: boolean;
}

const employeesApi = {
  list: (includeHidden: boolean) =>
    apiGet<EmployeeItem[]>(`/api/v1/empleados?includeHidden=${includeHidden}`),
  create: (payload: {
    nombre: string;
    rol_operativo: EmployeeRole;
    pin_rapido?: string;
  }) => apiPost<EmployeeItem>('/api/v1/empleados', payload),
  update: (
    id: number,
    payload: {
      nombre?: string;
      rol_operativo?: EmployeeRole;
      pin_rapido?: string;
      limpiar_pin?: boolean;
      visible?: boolean;
    }
  ) => apiPut<EmployeeItem>(`/api/v1/empleados/${id}`, payload),
  deactivate: (id: number) => apiPatch<EmployeeItem>(`/api/v1/empleados/${id}/deactivate`, {}),
};

export function EmployeesManager() {
  const queryClient = useQueryClient();
  const [includeHidden, setIncludeHidden] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const debouncedSearch = useDebouncedValue(searchQuery, 200);
  const [editing, setEditing] = useState<EmployeeItem | null>(null);
  const [showCreate, setShowCreate] = useState(false);

  const [nombre, setNombre] = useState('');
  const [rolOperativo, setRolOperativo] = useState<EmployeeRole>('CAJERO');
  const [pinRapido, setPinRapido] = useState('');
  const [limpiarPin, setLimpiarPin] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const employeesQuery = useQuery({
    queryKey: ['employees', includeHidden],
    queryFn: () => employeesApi.list(includeHidden),
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['employees'] });
  };

  const createMutation = useMutation({
    mutationFn: employeesApi.create,
    onSuccess: () => {
      invalidate();
      resetForm();
    },
    onError: (err) => setErrorMsg(err instanceof Error ? err.message : 'Error al crear empleado'),
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: Parameters<typeof employeesApi.update>[1] }) =>
      employeesApi.update(id, payload),
    onSuccess: () => {
      invalidate();
      resetForm();
    },
    onError: (err) => setErrorMsg(err instanceof Error ? err.message : 'Error al actualizar empleado'),
  });

  const deactivateMutation = useMutation({
    mutationFn: employeesApi.deactivate,
    onSuccess: invalidate,
  });

  const resetForm = () => {
    setShowCreate(false);
    setEditing(null);
    setNombre('');
    setRolOperativo('CAJERO');
    setPinRapido('');
    setLimpiarPin(false);
    setErrorMsg(null);
  };

  const startEdit = (emp: EmployeeItem) => {
    setShowCreate(false);
    setEditing(emp);
    setNombre(emp.nombre);
    setRolOperativo(emp.rol_operativo);
    setPinRapido('');
    setLimpiarPin(false);
    setErrorMsg(null);
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    if (editing) {
      updateMutation.mutate({
        id: editing.id,
        payload: {
          nombre: nombre.trim(),
          rol_operativo: rolOperativo,
          pin_rapido: !limpiarPin && pinRapido.trim() ? pinRapido.trim() : undefined,
          limpiar_pin: limpiarPin,
        },
      });
    } else {
      createMutation.mutate({
        nombre: nombre.trim(),
        rol_operativo: rolOperativo,
        pin_rapido: pinRapido.trim() || undefined,
      });
    }
  };

  const items = useMemo(() => employeesQuery.data ?? [], [employeesQuery.data]);
  const normalizedSearch = debouncedSearch.trim().toLowerCase();
  const isWaitingSearch = searchQuery.trim().toLowerCase() !== normalizedSearch;

  const filteredItems = useMemo(() => {
    if (!normalizedSearch) return items;
    return items.filter(
      (emp) =>
        emp.nombre.toLowerCase().includes(normalizedSearch) ||
        emp.rol_operativo.toLowerCase().includes(normalizedSearch)
    );
  }, [items, normalizedSearch]);

  const {
    visibleItems: visibleEmployees,
    visibleCount: visibleEmployeesCount,
    totalCount: totalEmployeesCount,
    hasMore: hasMoreEmployees,
    sentinelRef: employeesSentinelRef,
    loadMore: loadMoreEmployees,
  } = useLazyLoadList(filteredItems, {
    batchSize: 25,
    resetKey: `${includeHidden}|${normalizedSearch}`,
  });

  return (
    <div className="min-w-0 space-y-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <h3 className="text-base font-bold text-slate-900">Empleados / Operadores de Sucursal</h3>
          <p className="text-xs text-slate-500">
            Operadores de mostrador de esta sucursal. Rotan en los turnos sin cerrar la sesión del kiosco.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setIncludeHidden((v) => !v)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            {includeHidden ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />}
            {includeHidden ? 'Ocultar inactivos' : 'Ver inactivos'}
          </button>

          <button
            type="button"
            onClick={() => {
              resetForm();
              setShowCreate(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
          >
            <UserPlus className="h-3.5 w-3.5" />
            Nuevo Empleado
          </button>
        </div>
      </div>

      {(showCreate || editing) && (
        <form
          onSubmit={handleSubmit}
          autoComplete="off"
          className="space-y-3 rounded-xl border border-emerald-200 bg-emerald-50/40 p-4"
        >
          <div className="flex items-center justify-between">
            <h4 className="text-sm font-bold text-slate-900">
              {editing ? `Editar empleado: ${editing.nombre}` : 'Alta de empleado'}
            </h4>
            <button type="button" onClick={resetForm} className="text-slate-400 hover:text-slate-600">
              <X className="h-4 w-4" />
            </button>
          </div>

          {errorMsg && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800">
              {errorMsg}
            </div>
          )}

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">Nombre *</label>
              <input
                type="text"
                name="employee_name"
                autoComplete="off"
                required
                value={nombre}
                onChange={(e) => setNombre(e.target.value)}
                placeholder="Ej: Ana Gómez"
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm focus:border-emerald-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">Rol operativo *</label>
              <select
                value={rolOperativo}
                onChange={(e) => setRolOperativo(e.target.value as EmployeeRole)}
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm focus:border-emerald-500 focus:outline-none"
              >
                <option value="CAJERO">CAJERO</option>
                <option value="ENCARGADO">ENCARGADO</option>
                <option value="ADMIN">ADMIN</option>
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                {editing ? 'Nuevo PIN rápido (opcional)' : 'PIN rápido (4–6 dígitos, opcional)'}
              </label>
              <input
                type="text"
                name="quick_pin_field"
                autoComplete="one-time-code"
                inputMode="numeric"
                maxLength={6}
                disabled={limpiarPin}
                value={pinRapido}
                onChange={(e) => setPinRapido(e.target.value.replace(/\D/g, ''))}
                placeholder={editing?.tiene_pin_rapido ? '•••• (dejar vacío para conservar)' : 'Sin PIN'}
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-mono [-webkit-text-security:disc] focus:border-emerald-500 focus:outline-none disabled:bg-slate-100"
              />
            </div>
          </div>

          {editing?.tiene_pin_rapido && (
            <label className="inline-flex cursor-pointer items-center gap-2 text-xs text-slate-700">
              <input
                type="checkbox"
                checked={limpiarPin}
                onChange={(e) => {
                  setLimpiarPin(e.target.checked);
                  if (e.target.checked) setPinRapido('');
                }}
                className="rounded border-slate-300 text-rose-600 focus:ring-rose-500"
              />
              Quitar PIN rápido actual
            </label>
          )}

          <div className="flex flex-wrap justify-end gap-2">
            <button
              type="button"
              onClick={resetForm}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancelar
            </button>
            <button
              type="submit"
              disabled={createMutation.isPending || updateMutation.isPending}
              className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-1.5 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <Plus className="h-3.5 w-3.5" />
              {editing ? 'Guardar cambios' : 'Crear empleado'}
            </button>
          </div>
        </form>
      )}

      <div className="relative max-w-sm">
        <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
        <input
          type="text"
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder="Buscar empleado o rol..."
          className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-9 text-sm focus:border-emerald-500 focus:outline-none"
        />
        {isWaitingSearch && (
          <Loader2 className="pointer-events-none absolute right-3 top-2.5 h-4 w-4 animate-spin text-slate-400" />
        )}
      </div>

      <div className="w-full overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
        {employeesQuery.isLoading ? (
          <div className="divide-y divide-slate-100 p-4" aria-label="Cargando empleados">
            {Array.from({ length: 4 }).map((_, i) => (
              <div key={i} className="flex animate-pulse items-center justify-between gap-4 py-2.5">
                <div className="h-4 w-36 rounded bg-slate-200" />
                <div className="h-5 w-20 rounded-full bg-slate-100" />
                <div className="h-5 w-20 rounded-full bg-slate-100" />
                <div className="h-5 w-16 rounded-full bg-slate-100" />
              </div>
            ))}
          </div>
        ) : employeesQuery.isError ? (
          <div className="p-4 text-xs text-rose-600">
            {employeesQuery.error instanceof Error ? employeesQuery.error.message : 'Error al cargar empleados'}
          </div>
        ) : (
          <>
            <table className="min-w-[560px] w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                <tr>
                  <th className="px-4 py-2.5">Nombre</th>
                  <th className="whitespace-nowrap px-4 py-2.5">Rol operativo</th>
                  <th className="whitespace-nowrap px-4 py-2.5 text-center">PIN Rápido</th>
                  <th className="whitespace-nowrap px-4 py-2.5 text-center">Estado</th>
                  <th className="whitespace-nowrap px-4 py-2.5 text-right">Acciones</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {visibleEmployees.map((emp) => (
                <tr key={emp.id} className={!emp.visible ? 'bg-slate-50/70 opacity-70' : ''}>
                  <td className="px-4 py-2.5 font-semibold text-slate-900">{emp.nombre}</td>
                  <td className="whitespace-nowrap px-4 py-2.5">
                    <span
                      className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-xs font-semibold ${
                        emp.rol_operativo === 'ADMIN'
                          ? 'bg-indigo-100 text-indigo-800'
                          : emp.rol_operativo === 'ENCARGADO'
                            ? 'bg-amber-100 text-amber-800'
                            : 'bg-slate-100 text-slate-700'
                      }`}
                    >
                      {emp.rol_operativo === 'ADMIN' && <ShieldCheck className="h-3 w-3" />}
                      {emp.rol_operativo}
                    </span>
                  </td>
                  <td className="whitespace-nowrap px-4 py-2.5 text-center">
                    {emp.tiene_pin_rapido ? (
                      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-100 px-2 py-0.5 text-xs font-semibold text-emerald-800">
                        <KeyRound className="h-3 w-3" />
                        Configurado
                      </span>
                    ) : (
                      <span className="text-xs text-slate-400">Opcional</span>
                    )}
                  </td>
                  <td className="whitespace-nowrap px-4 py-2.5 text-center">
                    <span
                      className={`inline-flex rounded-full px-2 py-0.5 text-xs font-semibold ${
                        emp.visible ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-600'
                      }`}
                    >
                      {emp.visible ? 'Activo' : 'Oculto'}
                    </span>
                  </td>
                  <td className="whitespace-nowrap px-4 py-2.5 text-right">
                    <div className="inline-flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => startEdit(emp)}
                        title="Editar"
                        className="rounded p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-900"
                      >
                        <Pencil className="h-3.5 w-3.5" />
                      </button>
                      {emp.visible ? (
                        <button
                          type="button"
                          onClick={() => deactivateMutation.mutate(emp.id)}
                          title="Ocultar empleado (baja lógica)"
                          className="rounded p-1.5 text-rose-500 hover:bg-rose-50"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      ) : (
                        <button
                          type="button"
                          onClick={() =>
                            updateMutation.mutate({ id: emp.id, payload: { visible: true } })
                          }
                          title="Reactivar"
                          className="rounded px-2 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
                        >
                          Activar
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
                {filteredItems.length === 0 && (
                  <tr>
                    <td colSpan={5} className="px-4 py-6 text-center text-xs text-slate-500">
                      {items.length === 0
                        ? 'No hay empleados para mostrar.'
                        : `Sin coincidencias para "${searchQuery.trim()}".`}
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
            <LazyLoadFooter
              visibleCount={visibleEmployeesCount}
              totalCount={totalEmployeesCount}
              hasMore={hasMoreEmployees}
              sentinelRef={employeesSentinelRef}
              onLoadMore={loadMoreEmployees}
              itemLabel="empleados"
            />
          </>
        )}
      </div>
    </div>
  );
}
