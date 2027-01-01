import { CheckCircle2, Clock, Layers, Lock, ShieldAlert } from 'lucide-react';
import { useSubscription } from '../../../shared/hooks/useSubscription';
import {
  getDisabledFeatureReason,
  SUBSCRIPTION_FEATURES_CATALOG,
  type SubscriptionEstado,
} from '../../../shared/services/subscriptionApi';

const STATUS_STYLES: Record<SubscriptionEstado, { label: string; badge: string }> = {
  ACTIVA: { label: 'Activa', badge: 'border-emerald-200 bg-emerald-50 text-emerald-800' },
  TRIAL: { label: 'En Prueba (Trial)', badge: 'border-sky-200 bg-sky-50 text-sky-800' },
  GRACIA: { label: 'Período de Gracia', badge: 'border-amber-200 bg-amber-50 text-amber-800' },
  SUSPENDIDA: { label: 'Suspendida (Solo Lectura)', badge: 'border-rose-200 bg-rose-50 text-rose-800' },
};

function formatDate(iso: string | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '—';
  return d.toLocaleDateString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

export function MyPlanPanel() {
  const { subscription, isLoading, isError, refetch } = useSubscription();

  if (isLoading) {
    return <div className="p-6 text-sm text-slate-500">Cargando información de tu plan...</div>;
  }

  if (isError || !subscription) {
    return (
      <div className="space-y-3 rounded-xl border border-rose-200 bg-rose-50 p-5 text-sm text-rose-800">
        <p>No se pudo cargar la información de tu suscripción.</p>
        <button
          type="button"
          onClick={() => void refetch()}
          className="rounded-lg border border-rose-300 bg-white px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
        >
          Reintentar
        </button>
      </div>
    );
  }

  const statusMeta = STATUS_STYLES[subscription.estado];
  const maxEmpleados = subscription.features?.max_empleados;
  const maxSucursales = subscription.features?.max_sucursales;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-200 pb-4">
        <div className="flex items-center gap-3">
          <span className="inline-flex h-10 w-10 items-center justify-center rounded-xl bg-emerald-100 text-emerald-700">
            <Layers className="h-5 w-5" />
          </span>
          <div>
            <h2 className="text-lg font-bold text-slate-900">{subscription.plan.nombre}</h2>
            <p className="text-xs text-slate-500">Código: {subscription.plan.codigo}</p>
          </div>
        </div>
        <span className={`rounded-full border px-3 py-1 text-xs font-bold ${statusMeta.badge}`}>
          {statusMeta.label}
        </span>
      </div>

      {subscription.solo_lectura && (
        <div className="flex items-start gap-2.5 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
          <ShieldAlert className="mt-0.5 h-5 w-5 shrink-0 text-rose-600" />
          <div>
            <p className="font-bold">Modo solo lectura activo</p>
            <p className="mt-0.5 text-xs">
              Podés consultar historial, clientes y datos guardados. Regularizá tu suscripción para volver a registrar ventas y ediciones.
            </p>
          </div>
        </div>
      )}

      {subscription.estado === 'GRACIA' && (
        <div className="flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
          <Clock className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
          <div>
            <p className="font-bold">
              Estás en período de gracia ({subscription.dias_gracia_restantes} día
              {subscription.dias_gracia_restantes === 1 ? '' : 's'} restante
              {subscription.dias_gracia_restantes === 1 ? '' : 's'})
            </p>
            <p className="mt-0.5 text-xs">
              Renová tu plan antes de que venza el plazo para evitar el bloqueo de escritura.
            </p>
          </div>
        </div>
      )}

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
          <span className="text-xs text-slate-500">Vencimiento</span>
          <p className="mt-1 text-sm font-bold tabular-nums text-slate-900">
            {formatDate(subscription.fecha_vencimiento)}
          </p>
        </div>
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
          <span className="text-xs text-slate-500">Días restantes</span>
          <p className="mt-1 text-sm font-bold tabular-nums text-slate-900">
            {subscription.estado === 'GRACIA'
              ? `${subscription.dias_gracia_restantes}d gracia`
              : `${subscription.dias_restantes} días`}
          </p>
        </div>
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
          <span className="text-xs text-slate-500">Máx. empleados</span>
          <p className="mt-1 text-sm font-bold tabular-nums text-slate-900">
            {maxEmpleados !== undefined ? String(maxEmpleados) : '—'}
          </p>
        </div>
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
          <span className="text-xs text-slate-500">Máx. sucursales</span>
          <p className="mt-1 text-sm font-bold tabular-nums text-slate-900">
            {maxSucursales !== undefined ? String(maxSucursales) : '—'}
          </p>
        </div>
      </div>

      <div>
        <h3 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-500">
          Estado de los módulos de tu plan
        </h3>
        <ul className="divide-y divide-slate-100 rounded-xl border border-slate-200 bg-white">
          {SUBSCRIPTION_FEATURES_CATALOG.map((meta) => {
            const enabled = subscription.features?.[meta.key] === true;
            const disabledReason = enabled
              ? null
              : getDisabledFeatureReason(
                  meta.key,
                  subscription.plan.codigo,
                  subscription.plan.nombre
                );
            return (
              <li
                key={meta.key}
                className={`flex flex-col gap-2 px-4 py-3 text-sm sm:flex-row sm:items-center sm:justify-between ${
                  enabled ? '' : 'bg-slate-50/70'
                }`}
              >
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <span
                      className={
                        enabled ? 'font-semibold text-slate-900' : 'font-semibold text-slate-500'
                      }
                    >
                      {meta.label}
                    </span>
                    <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] text-slate-500">
                      {meta.key}
                    </span>
                  </div>
                  <p className="mt-0.5 text-xs text-slate-500">{meta.description}</p>
                  {disabledReason && (
                    <p className="mt-0.5 text-xs font-medium text-amber-800">{disabledReason}</p>
                  )}
                </div>

                {enabled ? (
                  <span className="inline-flex shrink-0 items-center gap-1 self-start rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-xs font-bold text-emerald-800 sm:self-center">
                    <CheckCircle2 className="h-3.5 w-3.5" />
                    Habilitado
                  </span>
                ) : (
                  <span className="inline-flex shrink-0 items-center gap-1 self-start rounded-full border border-slate-300 bg-white px-2.5 py-1 text-xs font-bold text-slate-600 sm:self-center">
                    <Lock className="h-3.5 w-3.5 text-slate-400" />
                    Deshabilitado
                  </span>
                )}
              </li>
            );
          })}
        </ul>
      </div>
    </div>
  );
}
