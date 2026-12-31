import { useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Ban,
  BookOpen,
  Edit3,
  Loader2,
  Plus,
  Search,
  Truck,
  Users,
  Wallet,
} from 'lucide-react';
import { LazyLoadFooter } from '../../../shared/components/LazyLoadFooter';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { CustomerFormModal } from '../components/CustomerFormModal';
import { CustomerLedgerDrawer } from '../components/CustomerLedgerDrawer';
import { SupplierFormModal } from '../components/SupplierFormModal';
import { WhatsAppButton } from '../components/WhatsAppButton';
import {
  useContactsMutations,
  useCustomersQuery,
  useSuppliersQuery,
} from '../hooks/useContacts';
import type { CustomerItem, SupplierItem } from '../types/contacts.types';

export function ContactsPage() {
  const [searchParams] = useSearchParams();
  const initialTab = searchParams.get('tab') === 'suppliers' ? 'suppliers' : 'customers';
  const [activeTab, setActiveTab] = useState<'customers' | 'suppliers'>(initialTab);
  const [searchQuery, setSearchQuery] = useState('');
  const debouncedSearchQuery = useDebouncedValue(searchQuery, 200);
  const [soloConDeuda, setSoloConDeuda] = useState(false);
  const [includeHidden, setIncludeHidden] = useState(false);

  const [customerModalOpen, setCustomerModalOpen] = useState(false);
  const [editingCustomer, setEditingCustomer] = useState<CustomerItem | null>(null);
  const [ledgerCustomer, setLedgerCustomer] = useState<CustomerItem | null>(null);

  const [supplierModalOpen, setSupplierModalOpen] = useState(false);
  const [editingSupplier, setEditingSupplier] = useState<SupplierItem | null>(null);

  const customersQuery = useCustomersQuery(
    {
      q: debouncedSearchQuery.trim() || undefined,
      soloConDeuda,
      includeHidden,
    },
    activeTab === 'customers'
  );

  const suppliersQuery = useSuppliersQuery(
    {
      q: debouncedSearchQuery.trim() || undefined,
      includeHidden,
    },
    activeTab === 'suppliers'
  );

  const isWaitingSearch =
    searchQuery.trim() !== debouncedSearchQuery.trim() ||
    (activeTab === 'customers' ? customersQuery.isFetching : suppliersQuery.isFetching);

  const { deactivateCustomer, deactivateSupplier } = useContactsMutations();

  const customers = customersQuery.data ?? [];
  const suppliers = suppliersQuery.data ?? [];

  const customerKpis = useMemo(() => {
    const totalDeuda = customers.reduce(
      (acc, c) => acc + (c.saldo_actual > 0 ? c.saldo_actual : 0),
      0
    );
    const conDeuda = customers.filter((c) => c.saldo_actual > 0).length;
    const activos = customers.filter((c) => c.visible && c.credito_activo).length;
    return { totalDeuda, conDeuda, activos };
  }, [customers]);

  const {
    visibleItems: visibleCustomers,
    visibleCount: visibleCustomersCount,
    totalCount: totalCustomersCount,
    hasMore: hasMoreCustomers,
    sentinelRef: customersSentinelRef,
    loadMore: loadMoreCustomers,
  } = useLazyLoadList(customers, {
    batchSize: 25,
    resetKey: JSON.stringify([debouncedSearchQuery.trim(), soloConDeuda, includeHidden, activeTab]),
  });

  const {
    visibleItems: visibleSuppliers,
    visibleCount: visibleSuppliersCount,
    totalCount: totalSuppliersCount,
    hasMore: hasMoreSuppliers,
    sentinelRef: suppliersSentinelRef,
    loadMore: loadMoreSuppliers,
  } = useLazyLoadList(suppliers, {
    batchSize: 25,
    resetKey: JSON.stringify([debouncedSearchQuery.trim(), includeHidden, activeTab]),
  });

  return (
    <div className="min-w-0 space-y-5">
      {/* Header */}
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <h1 className="text-xl font-bold text-slate-900 sm:text-2xl">Contactos y Cuentas Corrientes</h1>
            <span className="shrink-0 rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+F
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Gestión de clientes al fiado, límites de crédito, cobros en caja, recordatorios por
            WhatsApp y directorio de proveedores (Módulo 01.5).
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          {activeTab === 'customers' ? (
            <button
              type="button"
              onClick={() => {
                setEditingCustomer(null);
                setCustomerModalOpen(true);
              }}
              className="inline-flex shrink-0 items-center gap-2 whitespace-nowrap rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
            >
              <Plus className="h-4 w-4 shrink-0" />
              Nuevo Cliente
            </button>
          ) : (
            <button
              type="button"
              onClick={() => {
                setEditingSupplier(null);
                setSupplierModalOpen(true);
              }}
              className="inline-flex shrink-0 items-center gap-2 whitespace-nowrap rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
            >
              <Plus className="h-4 w-4 shrink-0" />
              Nuevo Proveedor
            </button>
          )}
        </div>
      </header>

      {/* Tabs Clientes / Proveedores */}
      <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
        <div className="flex w-full overflow-x-auto rounded-xl border border-slate-200 bg-white p-1 shadow-sm sm:inline-flex sm:w-auto">
          <button
            type="button"
            onClick={() => setActiveTab('customers')}
            className={`inline-flex shrink-0 items-center gap-2 whitespace-nowrap rounded-lg px-4 py-2 text-sm font-bold transition ${
              activeTab === 'customers'
                ? 'bg-emerald-600 text-white'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <Users className="h-4 w-4 shrink-0" />
            Clientes y Fiados ({customers.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('suppliers')}
            className={`inline-flex shrink-0 items-center gap-2 whitespace-nowrap rounded-lg px-4 py-2 text-sm font-bold transition ${
              activeTab === 'suppliers'
                ? 'bg-emerald-600 text-white'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <Truck className="h-4 w-4 shrink-0" />
            Proveedores ({suppliers.length})
          </button>
        </div>

        {/* Buscador y Filtros */}
        <div className="flex flex-wrap items-center gap-2 sm:gap-3">
          <div className="relative w-full min-w-[200px] sm:w-auto sm:flex-1 lg:w-64 lg:flex-none">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={
                activeTab === 'customers'
                  ? 'Buscar cliente o teléfono...'
                  : 'Buscar proveedor, CUIT o teléfono...'
              }
              className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-9 text-sm font-medium focus:border-emerald-500 focus:outline-none"
            />
            {isWaitingSearch && (
              <Loader2 className="pointer-events-none absolute right-3 top-2.5 h-4 w-4 animate-spin text-slate-400" />
            )}
          </div>

          {activeTab === 'customers' && (
            <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm font-semibold text-slate-700">
              <input
                type="checkbox"
                checked={soloConDeuda}
                onChange={(e) => setSoloConDeuda(e.target.checked)}
                className="rounded text-emerald-600 focus:ring-emerald-500"
              />
              Solo con deuda
            </label>
          )}

          <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm font-semibold text-slate-700">
            <input
              type="checkbox"
              checked={includeHidden}
              onChange={(e) => setIncludeHidden(e.target.checked)}
              className="rounded text-emerald-600 focus:ring-emerald-500"
            />
            Mostrar dados de baja
          </label>
        </div>
      </div>

      {activeTab === 'customers' ? (
        <>
          {/* KPIs Cartera de Fiados */}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            <div className="min-w-0 rounded-xl border border-rose-200 bg-rose-50/50 p-4 shadow-sm">
              <span className="text-sm font-semibold uppercase text-rose-700">
                Total Fiado en la Calle
              </span>
              <p className="mt-1 text-2xl font-extrabold tabular-nums text-rose-900 sm:text-3xl">
                {formatCurrencyARS(customerKpis.totalDeuda)}
              </p>
              <span className="text-xs text-rose-700">
                {customerKpis.conDeuda} cliente(s) con saldo pendiente
              </span>
            </div>

            <div className="min-w-0 rounded-xl border border-emerald-200 bg-emerald-50/50 p-4 shadow-sm">
              <span className="text-sm font-semibold uppercase text-emerald-700">
                Clientes con Crédito Activo
              </span>
              <p className="mt-1 text-2xl font-extrabold tabular-nums text-emerald-900 sm:text-3xl">
                {customerKpis.activos}
              </p>
              <span className="text-xs text-emerald-700">
                Habilitados para comprar en FIADO (RN-POS-04)
              </span>
            </div>

            <div className="min-w-0 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
              <div className="flex items-center justify-between gap-2">
                <span className="text-sm font-semibold uppercase text-slate-500">
                  Clientes Listados
                </span>
                <Wallet className="h-4 w-4 shrink-0 text-slate-400" />
              </div>
              <p className="mt-1 text-2xl font-extrabold tabular-nums text-slate-900 sm:text-3xl">{customers.length}</p>
              <span className="text-xs text-slate-500">
                Hacé clic en &quot;Cuenta / Cobrar&quot; para ver su libro mayor
              </span>
            </div>
          </div>

          {/* Tabla de Clientes */}
          <div className="w-full overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
            <table className="min-w-[780px] w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
                <tr>
                  <th className="px-4 py-3">ID / Cliente</th>
                  <th className="whitespace-nowrap px-4 py-3">Estado Crédito</th>
                  <th className="whitespace-nowrap px-4 py-3 text-right">Saldo Actual</th>
                  <th className="whitespace-nowrap px-4 py-3">Límite / Disponible</th>
                  <th className="whitespace-nowrap px-4 py-3 text-right">Acciones</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {customersQuery.isLoading &&
                  Array.from({ length: 5 }).map((_, i) => (
                    <tr key={`cust-skel-${i}`} className="animate-pulse">
                      <td className="px-4 py-3">
                        <div className="h-4 w-44 rounded bg-slate-200" />
                      </td>
                      <td className="px-4 py-3">
                        <div className="h-5 w-20 rounded-full bg-slate-100" />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <div className="ml-auto h-4 w-24 rounded bg-slate-200" />
                      </td>
                      <td className="px-4 py-3">
                        <div className="h-3 w-40 rounded bg-slate-100" />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <div className="ml-auto h-7 w-28 rounded-lg bg-slate-100" />
                      </td>
                    </tr>
                  ))}
                {visibleCustomers.map((c) => {
                  const pct =
                    c.limite_credito > 0
                      ? Math.min(100, Math.max(0, (c.saldo_actual / c.limite_credito) * 100))
                      : c.saldo_actual > 0
                        ? 100
                        : 0;

                  return (
                    <tr
                      key={c.id}
                      className={`hover:bg-slate-50/70 ${!c.visible ? 'opacity-50' : ''}`}
                    >
                      <td className="min-w-[180px] px-4 py-3">
                        <div className="flex items-center gap-2">
                          <span className="shrink-0 rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs font-bold text-slate-600">
                            #{c.id}
                          </span>
                          <div className="min-w-0">
                            <p className="truncate text-base font-bold text-slate-900">{c.nombre}</p>
                            <p className="truncate text-xs text-slate-500">
                              {c.tipo_cliente_nombre ?? 'Particular'}
                              {c.telefono ? ` · ${c.telefono}` : ''}
                            </p>
                          </div>
                        </div>
                      </td>

                      <td className="whitespace-nowrap px-4 py-3">
                        <span
                          className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-bold ${
                            !c.visible
                              ? 'bg-slate-200 text-slate-700'
                              : c.credito_activo
                                ? 'bg-emerald-100 text-emerald-800'
                                : 'bg-rose-100 text-rose-800'
                          }`}
                        >
                          {!c.visible
                            ? 'BAJA LÓGICA'
                            : c.estado_credito_nombre ??
                              (c.credito_activo ? 'Activo' : 'Suspendido')}
                        </span>
                      </td>

                      <td
                        className={`whitespace-nowrap px-4 py-3 text-right text-base font-extrabold tabular-nums ${
                          c.saldo_actual > 0 ? 'text-rose-700' : 'text-emerald-700'
                        }`}
                      >
                        {formatCurrencyARS(c.saldo_actual)}
                      </td>

                      <td className="whitespace-nowrap px-4 py-3">
                        <div className="w-56 space-y-1">
                          <div className="flex justify-between gap-2 text-sm tabular-nums">
                            <span className="text-slate-500">
                              Lím: {formatCurrencyARS(c.limite_credito)}
                            </span>
                            <span className="font-semibold text-emerald-700">
                              Disp: {formatCurrencyARS(c.credito_disponible)}
                            </span>
                          </div>
                          <div className="h-2 w-full overflow-hidden rounded-full bg-slate-200">
                            <div
                              className={`h-full ${
                                pct >= 90
                                  ? 'bg-rose-600'
                                  : pct >= 65
                                    ? 'bg-amber-500'
                                    : 'bg-emerald-500'
                              }`}
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                        </div>
                      </td>

                      <td className="whitespace-nowrap px-4 py-3 text-right">
                        <div className="inline-flex items-center justify-end gap-1.5">
                          <button
                            type="button"
                            onClick={() => setLedgerCustomer(c)}
                            className="inline-flex shrink-0 items-center gap-1 whitespace-nowrap rounded-lg bg-slate-900 px-3 py-1.5 text-sm font-semibold text-white hover:bg-slate-800"
                          >
                            <BookOpen className="h-3.5 w-3.5 shrink-0" />
                            Cuenta / Cobrar
                          </button>

                          <WhatsAppButton
                            phone={c.telefono}
                            nombre={c.nombre}
                            saldoActual={c.saldo_actual}
                          />

                          <button
                            type="button"
                            onClick={() => {
                              setEditingCustomer(c);
                              setCustomerModalOpen(true);
                            }}
                            title="Editar cliente"
                            className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100"
                          >
                            <Edit3 className="h-3.5 w-3.5" />
                          </button>

                          {c.visible && (
                            <button
                              type="button"
                              onClick={() => {
                                if (
                                  window.confirm(
                                    `¿Dar de baja lógica al cliente "${c.nombre}"? Sus movimientos históricos se conservarán.`
                                  )
                                ) {
                                  deactivateCustomer.mutate(c.id);
                                }
                              }}
                              title="Dar de baja lógica"
                              className="rounded-lg border border-slate-200 p-1.5 text-slate-500 hover:border-rose-200 hover:bg-rose-50 hover:text-rose-600"
                            >
                              <Ban className="h-3.5 w-3.5" />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}

                {!customersQuery.isLoading && customers.length === 0 && (
                  <tr>
                    <td colSpan={5} className="px-4 py-10 text-center text-slate-500">
                      No se encontraron clientes registrados con los filtros actuales.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
            <LazyLoadFooter
              visibleCount={visibleCustomersCount}
              totalCount={totalCustomersCount}
              hasMore={hasMoreCustomers}
              sentinelRef={customersSentinelRef}
              onLoadMore={loadMoreCustomers}
              itemLabel="clientes"
            />
          </div>
        </>
      ) : (
        /* Tabla de Proveedores */
        <div className="w-full overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
          <table className="min-w-[700px] w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
              <tr>
                <th className="px-4 py-3">ID / Proveedor</th>
                <th className="whitespace-nowrap px-4 py-3">CUIT</th>
                <th className="whitespace-nowrap px-4 py-3">Contacto</th>
                <th className="px-4 py-3">Notas / Días de Visita</th>
                <th className="whitespace-nowrap px-4 py-3 text-right">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {suppliersQuery.isLoading &&
                Array.from({ length: 5 }).map((_, i) => (
                  <tr key={`supp-skel-${i}`} className="animate-pulse">
                    <td className="px-4 py-3">
                      <div className="h-4 w-44 rounded bg-slate-200" />
                    </td>
                    <td className="px-4 py-3">
                      <div className="h-4 w-28 rounded bg-slate-100" />
                    </td>
                    <td className="px-4 py-3">
                      <div className="h-4 w-32 rounded bg-slate-100" />
                    </td>
                    <td className="px-4 py-3">
                      <div className="h-4 w-36 rounded bg-slate-100" />
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="ml-auto h-7 w-24 rounded-lg bg-slate-100" />
                    </td>
                  </tr>
                ))}
              {visibleSuppliers.map((s) => (
                <tr
                  key={s.id}
                  className={`hover:bg-slate-50/70 ${!s.visible ? 'opacity-50' : ''}`}
                >
                  <td className="min-w-[180px] px-4 py-3">
                    <div className="flex items-center gap-2">
                      <span className="shrink-0 rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs font-bold text-slate-600">
                        #{s.id}
                      </span>
                      <div className="min-w-0">
                        <p className="truncate text-base font-bold text-slate-900">{s.nombre}</p>
                        {!s.visible && (
                          <span className="text-xs font-bold uppercase text-rose-600">
                            Dado de baja
                          </span>
                        )}
                      </div>
                    </div>
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 font-mono text-sm text-slate-600">{s.cuit ?? '—'}</td>
                  <td className="whitespace-nowrap px-4 py-3 text-sm text-slate-600">
                    <p>{s.telefono ?? '—'}</p>
                    {s.email && <p className="text-slate-400">{s.email}</p>}
                  </td>
                  <td className="min-w-[160px] px-4 py-3 text-sm text-slate-600">{s.notas ?? '—'}</td>
                  <td className="whitespace-nowrap px-4 py-3 text-right">
                    <div className="inline-flex items-center justify-end gap-1.5">
                      <WhatsAppButton
                        phone={s.telefono}
                        nombre={s.nombre}
                        customMessage={`Hola ${s.nombre}, te escribimos desde PAUSA para consultar pedido / lista actualizada.`}
                      />
                      <button
                        type="button"
                        onClick={() => {
                          setEditingSupplier(s);
                          setSupplierModalOpen(true);
                        }}
                        title="Editar proveedor"
                        className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100"
                      >
                        <Edit3 className="h-3.5 w-3.5" />
                      </button>
                      {s.visible && (
                        <button
                          type="button"
                          onClick={() => {
                            if (
                              window.confirm(
                                `¿Dar de baja lógica al proveedor "${s.nombre}"?`
                              )
                            ) {
                              deactivateSupplier.mutate(s.id);
                            }
                          }}
                          title="Dar de baja lógica"
                          className="rounded-lg border border-slate-200 p-1.5 text-slate-500 hover:border-rose-200 hover:bg-rose-50 hover:text-rose-600"
                        >
                          <Ban className="h-3.5 w-3.5" />
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
              {!suppliersQuery.isLoading && suppliers.length === 0 && (
                <tr>
                  <td colSpan={5} className="px-4 py-10 text-center text-slate-500">
                    No se encontraron proveedores registrados. Creá uno para vincularlo a tus
                    productos en Inventario.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
          <LazyLoadFooter
            visibleCount={visibleSuppliersCount}
            totalCount={totalSuppliersCount}
            hasMore={hasMoreSuppliers}
            sentinelRef={suppliersSentinelRef}
            onLoadMore={loadMoreSuppliers}
            itemLabel="proveedores"
          />
        </div>
      )}

      {/* Modales y Drawer */}
      <CustomerFormModal
        isOpen={customerModalOpen}
        customer={editingCustomer}
        onClose={() => setCustomerModalOpen(false)}
      />

      <SupplierFormModal
        isOpen={supplierModalOpen}
        supplier={editingSupplier}
        onClose={() => setSupplierModalOpen(false)}
      />

      <CustomerLedgerDrawer
        customer={ledgerCustomer}
        onClose={() => setLedgerCustomer(null)}
      />
    </div>
  );
}
