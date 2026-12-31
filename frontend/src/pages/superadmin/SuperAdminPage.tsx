import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertTriangle,
  CalendarClock,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  History,
  Layers,
  LogOut,
  RefreshCw,
  Search,
  ShieldCheck,
  SlidersHorizontal,
  Store,
  X,
  XCircle,
} from 'lucide-react';
import { useAuth } from '../../app/AuthContext';
import { useDebouncedValue } from '../../shared/hooks/useDebouncedValue';
import { superAdminService } from '../../modules/superadmin/services/superAdminService';
import type {
  KioskSubscriptionItem,
  PlanOption,
  SubscriptionHistoryEntry,
  SubscriptionStatus,
} from '../../modules/superadmin/types/superAdmin.types';

const BOOLEAN_FEATURE_META: Array<{ key: string; label: string }> = [
  { key: 'catalogo_maestro', label: 'Catálogo Maestro' },
  { key: 'reportes_bi', label: 'Reportes BI' },
  { key: 'caja_fuerte_sheets', label: 'Caja Fuerte + Sheets' },
  { key: 'ticket_termico', label: 'Ticket Térmico' },
  { key: 'tienda_online', label: 'Tienda Online' },
];

const LIMIT_META: Array<{ key: string; label: string }> = [
  { key: 'max_empleados', label: 'Máx. Empleados' },
  { key: 'max_sucursales', label: 'Máx. Sucursales' },
];

const STATUS_BADGE: Record<SubscriptionStatus, string> = {
  ACTIVA: 'border-emerald-200 bg-emerald-50 text-emerald-800',
  TRIAL: 'border-sky-200 bg-sky-50 text-sky-800',
  GRACIA: 'border-amber-200 bg-amber-50 text-amber-800',
  SUSPENDIDA: 'border-rose-200 bg-rose-50 text-rose-800',
};

const EVENT_BADGE: Record<string, { label: string; cls: string }> = {
  ALTA_TRIAL: { label: 'Alta Trial', cls: 'bg-sky-100 text-sky-800' },
  RENOVACION: { label: 'Renovación', cls: 'bg-emerald-100 text-emerald-800' },
  CAMBIO_PLAN: { label: 'Cambio de Plan', cls: 'bg-indigo-100 text-indigo-800' },
  OVERRIDE_FEATURE: { label: 'Override Feature', cls: 'bg-purple-100 text-purple-800' },
  SUSPENSION: { label: 'Suspensión', cls: 'bg-rose-100 text-rose-800' },
  REACTIVACION: { label: 'Reactivación', cls: 'bg-emerald-100 text-emerald-800' },
  GRACIA_AUTO: { label: 'Gracia', cls: 'bg-amber-100 text-amber-800' },
};

interface ToastState {
  type: 'success' | 'error';
  message: string;
}

function formatDate(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '—';
  return d.toLocaleDateString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '—';
  return d.toLocaleString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function SuperAdminPage() {
  const { user, logout } = useAuth();
  const queryClient = useQueryClient();

  const [estadoFilter, setEstadoFilter] = useState<string>('');
  const [onlyExpiring7d, setOnlyExpiring7d] = useState(false);
  const [searchInput, setSearchInput] = useState('');
  const debouncedSearch = useDebouncedValue(searchInput, 250);
  const [page, setPage] = useState(0);
  const size = 20;

  const [toast, setToast] = useState<ToastState | null>(null);
  const [renewTarget, setRenewTarget] = useState<KioskSubscriptionItem | null>(null);
  const [planTarget, setPlanTarget] = useState<KioskSubscriptionItem | null>(null);
  const [statusTarget, setStatusTarget] = useState<KioskSubscriptionItem | null>(null);
  const [historyTarget, setHistoryTarget] = useState<KioskSubscriptionItem | null>(null);

  useEffect(() => {
    setPage(0);
  }, [estadoFilter, onlyExpiring7d, debouncedSearch]);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(null), 4000);
    return () => window.clearTimeout(timer);
  }, [toast]);

  const showToast = (type: 'success' | 'error', message: string) => {
    setToast({ type, message });
  };

  const kiosksQuery = useQuery({
    queryKey: ['super-admin', 'kioscos', { estadoFilter, onlyExpiring7d, q: debouncedSearch, page, size }],
    queryFn: () =>
      superAdminService.listKiosks({
        estado: estadoFilter || undefined,
        venceEnDias: onlyExpiring7d ? 7 : undefined,
        q: debouncedSearch || undefined,
        page,
        size,
      }),
  });

  const historyQuery = useQuery({
    queryKey: ['super-admin', 'historial', historyTarget?.company_id],
    queryFn: () => superAdminService.getHistory(historyTarget!.company_id),
    enabled: Boolean(historyTarget),
  });

  const invalidateAll = (companyId?: number) => {
    void queryClient.invalidateQueries({ queryKey: ['super-admin', 'kioscos'] });
    if (companyId !== undefined) {
      void queryClient.invalidateQueries({ queryKey: ['super-admin', 'historial', companyId] });
    }
  };

  const renewMutation = useMutation({
    mutationFn: ({ companyId, dias, referencia_pago, motivo }: { companyId: number; dias: number; referencia_pago: string; motivo: string }) =>
      superAdminService.renew(companyId, {
        dias,
        referencia_pago: referencia_pago.trim() || undefined,
        motivo: motivo.trim() || undefined,
      }),
    onSuccess: (updated) => {
      invalidateAll(updated.company_id);
      setRenewTarget(null);
      showToast('success', `Suscripción de "${updated.company_nombre}" renovada hasta ${formatDate(updated.fecha_vencimiento)}.`);
    },
    onError: (err) => {
      showToast('error', err instanceof Error ? err.message : 'No se pudo renovar la suscripción.');
    },
  });

  const planMutation = useMutation({
    mutationFn: ({ companyId, plan_codigo, overrides_features, motivo }: { companyId: number; plan_codigo: string; overrides_features: Record<string, boolean | number>; motivo: string }) =>
      superAdminService.updatePlan(companyId, {
        plan_codigo,
        overrides_features,
        motivo: motivo.trim() || undefined,
      }),
    onSuccess: (updated) => {
      invalidateAll(updated.company_id);
      setPlanTarget(null);
      showToast('success', `Plan y overrides de "${updated.company_nombre}" actualizados (${updated.plan_codigo}).`);
    },
    onError: (err) => {
      showToast('error', err instanceof Error ? err.message : 'No se pudo actualizar el plan.');
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ companyId, estado, motivo }: { companyId: number; estado: SubscriptionStatus; motivo: string }) =>
      superAdminService.changeStatus(companyId, { estado, motivo }),
    onSuccess: (updated) => {
      invalidateAll(updated.company_id);
      setStatusTarget(null);
      showToast('success', `Estado de "${updated.company_nombre}" cambiado a ${updated.estado_efectivo}.`);
    },
    onError: (err) => {
      showToast('error', err instanceof Error ? err.message : 'No se pudo cambiar el estado.');
    },
  });

  const data = kiosksQuery.data;
  const kpis = data?.kpis;
  const planesDisponibles = data?.planes_disponibles ?? [];
  const items = data?.items ?? [];

  const hasActiveFilters = Boolean(estadoFilter || onlyExpiring7d || searchInput.trim());

  return (
    <div className="min-h-screen bg-slate-100 text-slate-900">
      {/* Header Privado SUPER_ADMIN */}
      <header className="sticky top-0 z-20 border-b border-slate-800 bg-slate-900 text-white shadow-sm">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <span className="inline-flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-600">
              <ShieldCheck className="h-5 w-5 text-white" />
            </span>
            <div>
              <h1 className="text-base font-bold tracking-tight sm:text-lg">
                PAUSA <span className="font-normal text-slate-400">· Panel Super-Admin</span>
              </h1>
              <p className="text-xs text-slate-400">
                Gestión comercial de kioscos, planes, overrides y trazabilidad
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <span className="hidden rounded-full border border-slate-700 bg-slate-800 px-3 py-1 text-xs font-medium text-slate-200 sm:inline-flex">
              {user?.nombre} · {user?.rol}
            </span>
            <button
              type="button"
              onClick={() => void kiosksQuery.refetch()}
              disabled={kiosksQuery.isFetching}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-semibold text-slate-100 hover:bg-slate-700 disabled:opacity-60"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${kiosksQuery.isFetching ? 'animate-spin' : ''}`} />
              Actualizar
            </button>
            <button
              type="button"
              onClick={logout}
              className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/40 bg-rose-500/10 px-3 py-1.5 text-xs font-semibold text-rose-200 hover:bg-rose-500/20"
            >
              <LogOut className="h-3.5 w-3.5" />
              Salir
            </button>
          </div>
        </div>
      </header>

      {/* Toast */}
      {toast && (
        <div className="fixed bottom-5 right-5 z-50 max-w-sm">
          <div
            className={`flex items-start gap-2.5 rounded-xl border px-4 py-3 text-sm font-medium shadow-lg ${
              toast.type === 'success'
                ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
                : 'border-rose-200 bg-rose-50 text-rose-900'
            }`}
          >
            {toast.type === 'success' ? (
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
            ) : (
              <XCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-600" />
            )}
            <span className="flex-1">{toast.message}</span>
            <button
              type="button"
              onClick={() => setToast(null)}
              className="text-slate-400 hover:text-slate-700"
              aria-label="Cerrar notificación"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>
      )}

      <main className="mx-auto max-w-7xl space-y-5 px-4 py-6 sm:px-6">
        {/* KPIs */}
        <section className="grid grid-cols-2 gap-3 md:grid-cols-5">
          <KpiCard
            label="Total Kioscos"
            value={kpis?.total_kioscos ?? 0}
            icon={<Store className="h-4 w-4 text-slate-600" />}
            accent="bg-slate-100"
          />
          <KpiCard
            label="Activos"
            value={kpis?.activos ?? 0}
            sub={kpis && kpis.en_gracia > 0 ? `+${kpis.en_gracia} en gracia` : undefined}
            icon={<CheckCircle2 className="h-4 w-4 text-emerald-600" />}
            accent="bg-emerald-50"
          />
          <KpiCard
            label="En Trial"
            value={kpis?.en_trial ?? 0}
            icon={<Clock className="h-4 w-4 text-sky-600" />}
            accent="bg-sky-50"
          />
          <KpiCard
            label="Por vencer (7d)"
            value={kpis?.por_vencer_7d ?? 0}
            icon={<CalendarClock className="h-4 w-4 text-amber-600" />}
            accent="bg-amber-50"
            onClick={() => {
              setEstadoFilter('');
              setOnlyExpiring7d(true);
            }}
          />
          <KpiCard
            label="Suspendidos"
            value={kpis?.suspendidos ?? 0}
            icon={<AlertTriangle className="h-4 w-4 text-rose-600" />}
            accent="bg-rose-50"
            onClick={() => {
              setOnlyExpiring7d(false);
              setEstadoFilter('SUSPENDIDA');
            }}
          />
        </section>

        {/* Barra de Filtros */}
        <section className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
          <div className="flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
            <div className="relative flex-1 md:max-w-md">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                placeholder="Buscar por nombre de kiosco, email, usuario o plan..."
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
              />
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <select
                value={estadoFilter}
                onChange={(e) => setEstadoFilter(e.target.value)}
                aria-label="Filtrar por estado"
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700 focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
              >
                <option value="">Todos los estados</option>
                <option value="ACTIVA">ACTIVA</option>
                <option value="TRIAL">TRIAL</option>
                <option value="GRACIA">GRACIA</option>
                <option value="SUSPENDIDA">SUSPENDIDA</option>
              </select>

              <button
                type="button"
                onClick={() => setOnlyExpiring7d((prev) => !prev)}
                className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-2 text-sm font-semibold transition-colors ${
                  onlyExpiring7d
                    ? 'border-amber-400 bg-amber-100 text-amber-900'
                    : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                }`}
              >
                <CalendarClock className="h-4 w-4" />
                Vencen en 7 días
              </button>

              {hasActiveFilters && (
                <button
                  type="button"
                  onClick={() => {
                    setEstadoFilter('');
                    setOnlyExpiring7d(false);
                    setSearchInput('');
                  }}
                  className="inline-flex items-center gap-1 rounded-lg px-2.5 py-2 text-xs font-semibold text-slate-500 hover:bg-slate-100 hover:text-slate-800"
                >
                  <X className="h-3.5 w-3.5" />
                  Limpiar
                </button>
              )}
            </div>
          </div>
        </section>

        {/* Tabla de Kioscos */}
        <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
          {kiosksQuery.isLoading ? (
            <div className="p-10 text-center text-sm text-slate-500">
              Cargando kioscos y suscripciones...
            </div>
          ) : kiosksQuery.isError ? (
            <div className="p-8 text-center text-sm text-rose-700">
              {kiosksQuery.error instanceof Error
                ? kiosksQuery.error.message
                : 'Error al cargar el listado de kioscos.'}
            </div>
          ) : items.length === 0 ? (
            <div className="p-10 text-center text-sm text-slate-500">
              No se encontraron kioscos para los filtros aplicados.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-500">
                  <tr>
                    <th className="px-4 py-3">Kiosco / Admin</th>
                    <th className="px-4 py-3">Plan y Overrides</th>
                    <th className="px-4 py-3">Estado</th>
                    <th className="px-4 py-3">Vencimiento</th>
                    <th className="px-4 py-3 text-center">Empleados</th>
                    <th className="px-4 py-3 text-right">Acciones</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {items.map((kiosk) => {
                    const overridesCount = Object.keys(kiosk.overrides_features ?? {}).length;
                    const maxEmp = kiosk.features_efectivas?.max_empleados;
                    return (
                      <tr key={kiosk.company_id} className="hover:bg-slate-50/80">
                        <td className="px-4 py-3">
                          <div className="font-semibold text-slate-900">
                            {kiosk.company_nombre}{' '}
                            <span className="text-xs font-normal text-slate-400">#{kiosk.company_id}</span>
                          </div>
                          <div className="text-xs text-slate-500">
                            {kiosk.admin_email ?? kiosk.admin_username ?? 'Sin admin registrado'}
                          </div>
                        </td>
                        <td className="px-4 py-3">
                          <div className="inline-flex items-center gap-1.5 font-semibold text-slate-800">
                            <Layers className="h-3.5 w-3.5 text-slate-400" />
                            {kiosk.plan_nombre}
                            <span className="rounded bg-slate-100 px-1.5 py-0.5 text-[11px] font-bold text-slate-600">
                              {kiosk.plan_codigo}
                            </span>
                          </div>
                          {overridesCount > 0 && (
                            <div className="mt-1 text-xs font-medium text-purple-700">
                              {overridesCount} override{overridesCount > 1 ? 's' : ''} activo{overridesCount > 1 ? 's' : ''}
                            </div>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <span
                            className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-bold ${STATUS_BADGE[kiosk.estado_efectivo]}`}
                          >
                            {kiosk.estado_efectivo}
                          </span>
                          {kiosk.estado_efectivo === 'GRACIA' && (
                            <div className="mt-1 text-xs text-amber-700">
                              {kiosk.dias_gracia_restantes}d gracia restantes
                            </div>
                          )}
                          {kiosk.solo_lectura && (
                            <div className="mt-1 text-xs font-medium text-rose-700">
                              Solo lectura
                            </div>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <div className="font-medium tabular-nums text-slate-800">
                            {formatDate(kiosk.fecha_vencimiento)}
                          </div>
                          <div className="text-xs text-slate-500">
                            {kiosk.estado_efectivo === 'ACTIVA' || kiosk.estado_efectivo === 'TRIAL'
                              ? `${kiosk.dias_restantes} día${kiosk.dias_restantes === 1 ? '' : 's'} restantes`
                              : kiosk.estado_efectivo === 'GRACIA'
                                ? 'Período de gracia'
                                : 'Vencida / suspendida'}
                          </div>
                        </td>
                        <td className="px-4 py-3 text-center tabular-nums">
                          <span className="font-semibold text-slate-800">{kiosk.empleados_activos}</span>
                          {maxEmp !== undefined && (
                            <span className="text-xs text-slate-500"> / {String(maxEmp)}</span>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <div className="flex flex-wrap items-center justify-end gap-1.5">
                            <button
                              type="button"
                              onClick={() => setRenewTarget(kiosk)}
                              className="rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1.5 text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
                            >
                              Renovar
                            </button>
                            <button
                              type="button"
                              onClick={() => setPlanTarget(kiosk)}
                              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                            >
                              <SlidersHorizontal className="h-3 w-3" />
                              Plan / Add-ons
                            </button>
                            <button
                              type="button"
                              onClick={() => setStatusTarget(kiosk)}
                              className={`rounded-lg border px-2.5 py-1.5 text-xs font-semibold ${
                                kiosk.estado_efectivo === 'SUSPENDIDA'
                                  ? 'border-sky-200 bg-sky-50 text-sky-800 hover:bg-sky-100'
                                  : 'border-rose-200 bg-rose-50 text-rose-800 hover:bg-rose-100'
                              }`}
                            >
                              {kiosk.estado_efectivo === 'SUSPENDIDA' ? 'Reactivar' : 'Suspender'}
                            </button>
                            <button
                              type="button"
                              onClick={() => setHistoryTarget(kiosk)}
                              title="Ver historial auditable"
                              aria-label={`Ver historial de ${kiosk.company_nombre}`}
                              className="inline-flex items-center justify-center rounded-lg border border-slate-200 bg-white p-1.5 text-slate-600 hover:bg-slate-100"
                            >
                              <History className="h-3.5 w-3.5" />
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}

          {/* Paginación */}
          {data && data.total_pages > 1 && (
            <div className="flex items-center justify-between border-t border-slate-200 bg-slate-50 px-4 py-2.5 text-xs text-slate-600">
              <span>
                Mostrando {items.length} de {data.total_elements} kioscos · Página {data.page + 1} de {data.total_pages}
              </span>
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold hover:bg-slate-100 disabled:opacity-40"
                >
                  <ChevronLeft className="h-3.5 w-3.5" />
                  Anterior
                </button>
                <button
                  type="button"
                  disabled={page + 1 >= data.total_pages}
                  onClick={() => setPage((p) => p + 1)}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold hover:bg-slate-100 disabled:opacity-40"
                >
                  Siguiente
                  <ChevronRight className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          )}
        </section>
      </main>

      {/* Modal Renovar */}
      {renewTarget && (
        <RenewModal
          kiosk={renewTarget}
          isSubmitting={renewMutation.isPending}
          onClose={() => setRenewTarget(null)}
          onSubmit={(dias, referencia_pago, motivo) =>
            renewMutation.mutate({ companyId: renewTarget.company_id, dias, referencia_pago, motivo })
          }
        />
      )}

      {/* Modal Cambiar Plan / Overrides */}
      {planTarget && (
        <PlanOverridesModal
          kiosk={planTarget}
          plans={planesDisponibles}
          isSubmitting={planMutation.isPending}
          onClose={() => setPlanTarget(null)}
          onSubmit={(plan_codigo, overrides_features, motivo) =>
            planMutation.mutate({ companyId: planTarget.company_id, plan_codigo, overrides_features, motivo })
          }
        />
      )}

      {/* Modal Suspender / Reactivar */}
      {statusTarget && (
        <StatusChangeModal
          kiosk={statusTarget}
          isSubmitting={statusMutation.isPending}
          onClose={() => setStatusTarget(null)}
          onSubmit={(estado, motivo) =>
            statusMutation.mutate({ companyId: statusTarget.company_id, estado, motivo })
          }
        />
      )}

      {/* Drawer Historial */}
      {historyTarget && (
        <HistoryDrawer
          kiosk={historyTarget}
          entries={historyQuery.data ?? []}
          isLoading={historyQuery.isLoading}
          isError={historyQuery.isError}
          onClose={() => setHistoryTarget(null)}
        />
      )}
    </div>
  );
}

function KpiCard({
  label,
  value,
  sub,
  icon,
  accent,
  onClick,
}: {
  label: string;
  value: number;
  sub?: string;
  icon: React.ReactNode;
  accent: string;
  onClick?: () => void;
}) {
  const baseClass =
    'rounded-xl border border-slate-200 bg-white p-4 shadow-sm transition-colors text-left';
  if (onClick) {
    return (
      <button type="button" onClick={onClick} className={`${baseClass} hover:border-slate-300 hover:bg-slate-50`}>
        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</span>
          <span className={`rounded-lg p-1.5 ${accent}`}>{icon}</span>
        </div>
        <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">{value}</p>
        {sub && <p className="mt-0.5 text-xs text-slate-500">{sub}</p>}
      </button>
    );
  }
  return (
    <div className={baseClass}>
      <div className="flex items-center justify-between gap-2">
        <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</span>
        <span className={`rounded-lg p-1.5 ${accent}`}>{icon}</span>
      </div>
      <p className="mt-2 text-2xl font-bold tabular-nums text-slate-900">{value}</p>
      {sub && <p className="mt-0.5 text-xs text-slate-500">{sub}</p>}
    </div>
  );
}

function ModalShell({
  title,
  subtitle,
  onClose,
  children,
}: {
  title: string;
  subtitle?: string;
  onClose: () => void;
  children: React.ReactNode;
}) {
  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-lg rounded-2xl border border-slate-200 bg-white shadow-2xl">
        <div className="flex items-start justify-between border-b border-slate-200 px-5 py-4">
          <div>
            <h2 className="text-base font-bold text-slate-900">{title}</h2>
            {subtitle && <p className="mt-0.5 text-xs text-slate-500">{subtitle}</p>}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar modal"
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
          >
            <X className="h-5 w-5" />
          </button>
        </div>
        <div className="p-5">{children}</div>
      </div>
    </div>
  );
}

function RenewModal({
  kiosk,
  isSubmitting,
  onClose,
  onSubmit,
}: {
  kiosk: KioskSubscriptionItem;
  isSubmitting: boolean;
  onClose: () => void;
  onSubmit: (dias: number, referenciaPago: string, motivo: string) => void;
}) {
  const [dias, setDias] = useState(30);
  const [referenciaPago, setReferenciaPago] = useState('');
  const [motivo, setMotivo] = useState('');
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!Number.isFinite(dias) || dias < 1 || dias > 730) {
      setError('La cantidad de días debe estar entre 1 y 730.');
      return;
    }
    setError(null);
    onSubmit(Math.trunc(dias), referenciaPago, motivo);
  };

  return (
    <ModalShell
      title="Renovar Suscripción"
      subtitle={`${kiosk.company_nombre} · Vence actualmente ${formatDate(kiosk.fecha_vencimiento)}`}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="flex flex-wrap gap-2">
          {[30, 90, 180, 365].map((preset) => (
            <button
              key={preset}
              type="button"
              onClick={() => setDias(preset)}
              className={`rounded-lg border px-3 py-1.5 text-xs font-semibold ${
                dias === preset
                  ? 'border-emerald-500 bg-emerald-50 text-emerald-800'
                  : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              +{preset} días
            </button>
          ))}
        </div>

        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">Días a agregar (1 a 730)</label>
          <input
            type="number"
            min={1}
            max={730}
            required
            value={dias}
            onChange={(e) => setDias(Number(e.target.value))}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
          <p className="mt-1 text-xs text-slate-500">
            Si la cuenta está vigente se suma desde el vencimiento actual; si está vencida, desde hoy.
          </p>
        </div>

        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">Referencia de pago</label>
          <input
            type="text"
            value={referenciaPago}
            onChange={(e) => setReferenciaPago(e.target.value)}
            placeholder="Ej: MP-984512304 / Transferencia CBU"
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
        </div>

        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">Motivo / observación</label>
          <textarea
            rows={2}
            value={motivo}
            onChange={(e) => setMotivo(e.target.value)}
            placeholder="Ej: Pago mensual por Mercado Pago"
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
        </div>

        {error && (
          <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-medium text-rose-800">
            {error}
          </div>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Cancelar
          </button>
          <button
            type="submit"
            disabled={isSubmitting}
            className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-60"
          >
            {isSubmitting ? 'Renovando...' : 'Confirmar Renovación'}
          </button>
        </div>
      </form>
    </ModalShell>
  );
}

function PlanOverridesModal({
  kiosk,
  plans,
  isSubmitting,
  onClose,
  onSubmit,
}: {
  kiosk: KioskSubscriptionItem;
  plans: PlanOption[];
  isSubmitting: boolean;
  onClose: () => void;
  onSubmit: (planCodigo: string, overrides: Record<string, boolean | number>, motivo: string) => void;
}) {
  const [planCodigo, setPlanCodigo] = useState(kiosk.plan_codigo);
  const [boolOverrides, setBoolOverrides] = useState<Record<string, 'inherit' | 'true' | 'false'>>(() => {
    const initial: Record<string, 'inherit' | 'true' | 'false'> = {};
    for (const f of BOOLEAN_FEATURE_META) {
      const val = kiosk.overrides_features?.[f.key];
      initial[f.key] = val === true ? 'true' : val === false ? 'false' : 'inherit';
    }
    return initial;
  });
  const [limitOverrides, setLimitOverrides] = useState<Record<string, string>>(() => {
    const initial: Record<string, string> = {};
    for (const l of LIMIT_META) {
      const val = kiosk.overrides_features?.[l.key];
      initial[l.key] = typeof val === 'number' ? String(val) : '';
    }
    return initial;
  });
  const [motivo, setMotivo] = useState('');

  const selectedPlan = useMemo(
    () => plans.find((p) => p.codigo === planCodigo),
    [plans, planCodigo]
  );

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const overrides: Record<string, boolean | number> = {};
    for (const f of BOOLEAN_FEATURE_META) {
      const mode = boolOverrides[f.key];
      if (mode === 'true') overrides[f.key] = true;
      if (mode === 'false') overrides[f.key] = false;
    }
    for (const l of LIMIT_META) {
      const raw = limitOverrides[l.key]?.trim();
      if (raw) {
        const parsed = Number(raw);
        if (Number.isFinite(parsed) && parsed > 0) {
          overrides[l.key] = Math.trunc(parsed);
        }
      }
    }
    onSubmit(planCodigo, overrides, motivo);
  };

  return (
    <ModalShell
      title="Cambiar Plan y Overrides"
      subtitle={`${kiosk.company_nombre} · Plan actual: ${kiosk.plan_codigo}`}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">Plan comercial</label>
          <select
            value={planCodigo}
            onChange={(e) => setPlanCodigo(e.target.value)}
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          >
            {plans.map((p) => (
              <option key={p.codigo} value={p.codigo}>
                {p.nombre} ({p.codigo})
              </option>
            ))}
          </select>
        </div>

        <div className="space-y-2">
          <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
            Feature Flags (Add-ons / Overrides)
          </p>
          <div className="divide-y divide-slate-100 rounded-lg border border-slate-200">
            {BOOLEAN_FEATURE_META.map((feat) => {
              const inherited = selectedPlan?.features?.[feat.key] === true;
              return (
                <div key={feat.key} className="flex items-center justify-between gap-2 px-3 py-2 text-xs">
                  <div>
                    <span className="font-semibold text-slate-800">{feat.label}</span>
                    <span className="ml-2 text-slate-400">
                      (Plan: {inherited ? 'ON' : 'OFF'})
                    </span>
                  </div>
                  <select
                    value={boolOverrides[feat.key]}
                    onChange={(e) =>
                      setBoolOverrides((prev) => ({
                        ...prev,
                        [feat.key]: e.target.value as 'inherit' | 'true' | 'false',
                      }))
                    }
                    className="rounded border border-slate-300 bg-white px-2 py-1 text-xs font-medium"
                  >
                    <option value="inherit">Heredar plan</option>
                    <option value="true">Forzar ON</option>
                    <option value="false">Forzar OFF</option>
                  </select>
                </div>
              );
            })}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          {LIMIT_META.map((lim) => {
            const inheritedVal = selectedPlan?.features?.[lim.key];
            return (
              <div key={lim.key}>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  {lim.label} <span className="font-normal text-slate-400">(Plan: {String(inheritedVal ?? '—')})</span>
                </label>
                <input
                  type="number"
                  min={1}
                  placeholder="Heredar del plan"
                  value={limitOverrides[lim.key]}
                  onChange={(e) =>
                    setLimitOverrides((prev) => ({ ...prev, [lim.key]: e.target.value }))
                  }
                  className="w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                />
              </div>
            );
          })}
        </div>

        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">Motivo del cambio</label>
          <textarea
            rows={2}
            value={motivo}
            onChange={(e) => setMotivo(e.target.value)}
            placeholder="Ej: Add-on Catálogo Maestro habilitado por separado"
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Cancelar
          </button>
          <button
            type="submit"
            disabled={isSubmitting}
            className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-60"
          >
            {isSubmitting ? 'Guardando...' : 'Guardar Cambios'}
          </button>
        </div>
      </form>
    </ModalShell>
  );
}

function StatusChangeModal({
  kiosk,
  isSubmitting,
  onClose,
  onSubmit,
}: {
  kiosk: KioskSubscriptionItem;
  isSubmitting: boolean;
  onClose: () => void;
  onSubmit: (estado: SubscriptionStatus, motivo: string) => void;
}) {
  const defaultNext: SubscriptionStatus =
    kiosk.estado_efectivo === 'SUSPENDIDA' ? 'ACTIVA' : 'SUSPENDIDA';
  const [estado, setEstado] = useState<SubscriptionStatus>(defaultNext);
  const [motivo, setMotivo] = useState('');
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!motivo.trim()) {
      setError('El motivo es obligatorio para registrar la auditoría.');
      return;
    }
    setError(null);
    onSubmit(estado, motivo.trim());
  };

  return (
    <ModalShell
      title={estado === 'SUSPENDIDA' ? 'Suspender Suscripción' : 'Cambiar Estado de Suscripción'}
      subtitle={`${kiosk.company_nombre} · Estado efectivo actual: ${kiosk.estado_efectivo}`}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">Nuevo estado</label>
          <select
            value={estado}
            onChange={(e) => setEstado(e.target.value as SubscriptionStatus)}
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          >
            <option value="SUSPENDIDA">SUSPENDIDA (Solo lectura)</option>
            <option value="ACTIVA">ACTIVA</option>
            <option value="TRIAL">TRIAL</option>
            <option value="GRACIA">GRACIA</option>
          </select>
        </div>

        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">Motivo obligatorio</label>
          <textarea
            rows={3}
            required
            value={motivo}
            onChange={(e) => setMotivo(e.target.value)}
            placeholder={
              estado === 'SUSPENDIDA'
                ? 'Ej: Falta de pago tras período de gracia'
                : 'Ej: Comprobante verificado y reactivado'
            }
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
        </div>

        {error && (
          <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-medium text-rose-800">
            {error}
          </div>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Cancelar
          </button>
          <button
            type="submit"
            disabled={isSubmitting}
            className={`rounded-lg px-4 py-2 text-sm font-semibold text-white disabled:opacity-60 ${
              estado === 'SUSPENDIDA'
                ? 'bg-rose-600 hover:bg-rose-700'
                : 'bg-emerald-600 hover:bg-emerald-700'
            }`}
          >
            {isSubmitting ? 'Aplicando...' : 'Confirmar Estado'}
          </button>
        </div>
      </form>
    </ModalShell>
  );
}

function HistoryDrawer({
  kiosk,
  entries,
  isLoading,
  isError,
  onClose,
}: {
  kiosk: KioskSubscriptionItem;
  entries: SubscriptionHistoryEntry[];
  isLoading: boolean;
  isError: boolean;
  onClose: () => void;
}) {
  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-slate-900/50">
      <div className="flex h-full w-full max-w-md flex-col bg-white shadow-2xl">
        <div className="flex items-start justify-between border-b border-slate-200 px-5 py-4">
          <div>
            <h2 className="text-base font-bold text-slate-900">Historial Auditable</h2>
            <p className="text-xs text-slate-500">
              {kiosk.company_nombre} (#{kiosk.company_id})
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar historial"
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-5">
          {isLoading ? (
            <p className="text-center text-sm text-slate-500">Cargando historial...</p>
          ) : isError ? (
            <p className="text-center text-sm text-rose-700">Error al consultar el historial.</p>
          ) : entries.length === 0 ? (
            <p className="text-center text-sm text-slate-500">
              Todavía no hay eventos registrados para este kiosco.
            </p>
          ) : (
            <ol className="space-y-3">
              {entries.map((entry) => {
                const badge = EVENT_BADGE[entry.tipo_evento] ?? {
                  label: entry.tipo_evento,
                  cls: 'bg-slate-100 text-slate-700',
                };
                return (
                  <li key={entry.id} className="rounded-xl border border-slate-200 bg-slate-50/70 p-3.5 text-xs">
                    <div className="flex items-center justify-between gap-2">
                      <span className={`rounded-full px-2 py-0.5 font-bold ${badge.cls}`}>
                        {badge.label}
                      </span>
                      <span className="tabular-nums text-slate-400">
                        {formatDateTime(entry.created_at)}
                      </span>
                    </div>

                    {(entry.plan_anterior_codigo || entry.plan_nuevo_codigo) && (
                      <p className="mt-2 font-medium text-slate-700">
                        Plan: {entry.plan_anterior_codigo ?? '—'} → {entry.plan_nuevo_codigo ?? '—'}
                        {entry.dias_agregados ? ` (+${entry.dias_agregados} días)` : ''}
                      </p>
                    )}

                    {entry.referencia_pago && (
                      <p className="mt-1 text-slate-600">
                        Ref. pago: <span className="font-mono font-semibold">{entry.referencia_pago}</span>
                      </p>
                    )}

                    {entry.motivo && (
                      <p className="mt-1 text-slate-700">{entry.motivo}</p>
                    )}

                    <p className="mt-2 text-[11px] text-slate-400">
                      Actor: {entry.actor_nombre ?? (entry.actor_user_id ? `Usuario #${entry.actor_user_id}` : 'Sistema')}
                    </p>
                  </li>
                );
              })}
            </ol>
          )}
        </div>
      </div>
    </div>
  );
}
