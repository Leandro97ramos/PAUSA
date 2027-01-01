import { Link } from 'react-router-dom';
import { Lock, Settings } from 'lucide-react';
import { useSubscription } from '../../hooks/useSubscription';
import {
  getDisabledFeatureReason,
  SUBSCRIPTION_FEATURES_MAP,
  type SubscriptionFeatureKey,
} from '../../services/subscriptionApi';

interface FeatureGateProps {
  feature: SubscriptionFeatureKey;
  title?: string;
  description?: string;
  variant?: 'card' | 'banner' | 'inline';
  className?: string;
  children?: React.ReactNode;
}

export function FeatureGate({
  feature,
  title,
  description,
  variant = 'card',
  className = '',
  children,
}: FeatureGateProps) {
  const { subscription, isLoading, isError, hasFeature, refetch } = useSubscription();

  if (isLoading) {
    if (variant === 'card') {
      return (
        <div
          className={`mx-auto max-w-xl rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500 shadow-sm ${className}`}
        >
          Verificando permisos de tu plan...
        </div>
      );
    }
    return null;
  }

  if (isError && !subscription) {
    if (variant === 'card') {
      return (
        <div
          className={`mx-auto max-w-xl space-y-3 rounded-2xl border border-rose-200 bg-rose-50 p-6 text-center text-sm text-rose-800 ${className}`}
        >
          <p>No se pudo verificar el estado de tu plan en este momento.</p>
          <button
            type="button"
            onClick={() => void refetch()}
            className="rounded-lg border border-rose-300 bg-white px-4 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
          >
            Reintentar
          </button>
        </div>
      );
    }
    return null;
  }

  if (hasFeature(feature)) {
    return <>{children}</>;
  }

  const meta = SUBSCRIPTION_FEATURES_MAP[feature];
  const displayTitle = title ?? meta.label;
  const displayDescription = description ?? meta.description;
  const reasonText = getDisabledFeatureReason(
    feature,
    subscription?.plan.codigo,
    subscription?.plan.nombre
  );

  if (variant === 'inline') {
    return (
      <div
        className={`inline-flex flex-wrap items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs text-slate-600 ${className}`}
        title={`${displayTitle}: ${reasonText}`}
      >
        <Lock className="h-3.5 w-3.5 shrink-0 text-slate-400" />
        <span className="font-semibold text-slate-700">Módulo deshabilitado</span>
        <span className="hidden sm:inline text-slate-500">· {reasonText}</span>
        <Link
          to="/settings?tab=MI_PLAN"
          className="font-semibold text-emerald-700 hover:underline"
        >
          Mi Plan
        </Link>
      </div>
    );
  }

  if (variant === 'banner') {
    return (
      <div
        className={`flex flex-col gap-3 rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm sm:flex-row sm:items-center sm:justify-between ${className}`}
        role="note"
      >
        <div className="flex min-w-0 items-start gap-3">
          <span className="mt-0.5 inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-slate-200/80 text-slate-600">
            <Lock className="h-4 w-4" />
          </span>
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              <span className="font-bold text-slate-900">{displayTitle}</span>
              <span className="rounded-full border border-slate-300 bg-white px-2 py-0.5 text-[11px] font-bold uppercase tracking-wide text-slate-600">
                Módulo deshabilitado
              </span>
            </div>
            <p className="mt-0.5 text-xs font-medium text-slate-700">{reasonText}</p>
            <p className="mt-0.5 text-xs text-slate-500">{displayDescription}</p>
          </div>
        </div>

        <Link
          to="/settings?tab=MI_PLAN"
          className="inline-flex shrink-0 items-center justify-center gap-1.5 self-start whitespace-nowrap rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-bold text-slate-800 shadow-sm transition hover:border-emerald-300 hover:bg-emerald-50 hover:text-emerald-800 sm:self-center"
        >
          <Settings className="h-3.5 w-3.5 text-emerald-700" />
          Configuración → Mi Plan
        </Link>
      </div>
    );
  }

  return (
    <div
      className={`mx-auto max-w-xl rounded-2xl border border-slate-200 bg-white p-6 text-center shadow-sm sm:p-10 ${className}`}
    >
      <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-slate-100 text-slate-500">
        <Lock className="h-7 w-7" />
      </div>

      <span className="mt-4 inline-flex items-center gap-1.5 rounded-full border border-slate-300 bg-slate-50 px-3 py-1 text-xs font-bold uppercase tracking-wide text-slate-700">
        <Lock className="h-3 w-3" />
        Módulo deshabilitado
      </span>

      <h1 className="mt-3 text-xl font-bold text-slate-900">{displayTitle}</h1>

      <p className="mt-2 text-sm font-semibold text-slate-700">{reasonText}</p>
      <p className="mt-1.5 text-sm leading-relaxed text-slate-500">{displayDescription}</p>

      <div className="mt-6 flex flex-wrap items-center justify-center gap-2.5">
        <Link
          to="/settings?tab=MI_PLAN"
          className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2.5 text-sm font-bold text-white shadow-sm transition hover:bg-emerald-700"
        >
          <Settings className="h-4 w-4" />
          Ir a Configuración → Mi Plan
          <kbd className="rounded bg-emerald-700/80 px-1.5 py-0.5 text-[11px] font-semibold text-emerald-100">
            Alt+G
          </kbd>
        </Link>
      </div>
    </div>
  );
}
