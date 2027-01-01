import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, Clock, ShieldAlert, X } from 'lucide-react';
import { useAuth } from '../../../app/AuthContext';
import { useSubscription } from '../../hooks/useSubscription';
import {
  getBannerMinimizedKey,
  readSessionFlag,
  SUBSCRIPTION_BANNER_CHANGED_EVENT,
  writeSessionFlag,
} from '../../services/subscriptionApi';

export function SubscriptionBanner() {
  const { user } = useAuth();
  const { subscription, alertMode, diasRestantes, diasGraciaRestantes } = useSubscription();
  const [minimized, setMinimized] = useState(false);

  const minimizeKey =
    subscription && alertMode && alertMode !== 'SUSPENDIDA'
      ? getBannerMinimizedKey(subscription.company_id, alertMode)
      : null;

  useEffect(() => {
    const sync = () => {
      if (!minimizeKey) {
        setMinimized(false);
        return;
      }
      setMinimized(readSessionFlag(minimizeKey));
    };
    sync();
    window.addEventListener(SUBSCRIPTION_BANNER_CHANGED_EVENT, sync);
    return () => window.removeEventListener(SUBSCRIPTION_BANNER_CHANGED_EVENT, sync);
  }, [minimizeKey]);

  if (!subscription || !alertMode || user?.rol === 'SUPER_ADMIN') {
    return null;
  }

  if (alertMode === 'SUSPENDIDA') {
    return (
      <div
        role="alert"
        className="flex flex-wrap items-center justify-between gap-2 border-b border-rose-700 bg-rose-600 px-3 py-2 text-xs font-semibold text-white sm:px-4 sm:text-sm"
      >
        <div className="flex min-w-0 items-center gap-2">
          <ShieldAlert className="h-4 w-4 shrink-0" />
          <span className="truncate">
            Suscripción vencida — Modo solo lectura
          </span>
        </div>
        <Link
          to="/settings?tab=MI_PLAN"
          className="inline-flex shrink-0 items-center rounded-lg bg-white px-3 py-1 text-xs font-bold text-rose-700 shadow-sm hover:bg-rose-50"
        >
          Mi Plan
        </Link>
      </div>
    );
  }

  if (minimized) {
    return null;
  }

  const isGrace = alertMode === 'GRACIA';
  const daysText = isGrace
    ? diasGraciaRestantes === 1
      ? '1 día de gracia restante'
      : `${diasGraciaRestantes} días de gracia restantes`
    : diasRestantes === 0
      ? 'Vence hoy'
      : diasRestantes === 1
        ? '1 día restante de prueba'
        : `${diasRestantes} días restantes de prueba`;

  const message = isGrace
    ? `Tu suscripción venció — ${daysText}. Regularizá tu plan para evitar el modo solo lectura.`
    : `Período de prueba por finalizar — ${daysText}.`;

  const handleMinimize = () => {
    if (!minimizeKey) return;
    writeSessionFlag(minimizeKey, true);
    setMinimized(true);
    window.dispatchEvent(new CustomEvent(SUBSCRIPTION_BANNER_CHANGED_EVENT));
  };

  return (
    <div
      role="status"
      className="flex flex-wrap items-center justify-between gap-2 border-b border-amber-300 bg-amber-100 px-3 py-1.5 text-xs font-medium text-amber-950 sm:px-4"
    >
      <div className="flex min-w-0 items-center gap-2">
        {isGrace ? (
          <AlertTriangle className="h-4 w-4 shrink-0 text-amber-700" />
        ) : (
          <Clock className="h-4 w-4 shrink-0 text-amber-700" />
        )}
        <span className="truncate">{message}</span>
      </div>
      <div className="flex shrink-0 items-center gap-1.5">
        <Link
          to="/settings?tab=MI_PLAN"
          className="rounded-md border border-amber-400 bg-white px-2.5 py-1 text-xs font-bold text-amber-900 hover:bg-amber-50"
        >
          Mi Plan
        </Link>
        <button
          type="button"
          onClick={handleMinimize}
          title="Minimizar aviso (seguirá visible en el encabezado)"
          aria-label="Minimizar aviso de suscripción"
          className="rounded-md p-1 text-amber-800 hover:bg-amber-200/70"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      </div>
    </div>
  );
}

/**
 * Pill compacto persistente en el header cuando el banner de GRACIA o TRIAL (<= 5d) fue minimizado.
 */
export function SubscriptionHeaderPill() {
  const { user } = useAuth();
  const { subscription, alertMode, diasRestantes, diasGraciaRestantes } = useSubscription();
  const [minimized, setMinimized] = useState(false);

  const minimizeKey =
    subscription && alertMode && alertMode !== 'SUSPENDIDA'
      ? getBannerMinimizedKey(subscription.company_id, alertMode)
      : null;

  useEffect(() => {
    const sync = () => {
      if (!minimizeKey) {
        setMinimized(false);
        return;
      }
      setMinimized(readSessionFlag(minimizeKey));
    };
    sync();
    window.addEventListener(SUBSCRIPTION_BANNER_CHANGED_EVENT, sync);
    return () => window.removeEventListener(SUBSCRIPTION_BANNER_CHANGED_EVENT, sync);
  }, [minimizeKey]);

  if (!subscription || !alertMode || alertMode === 'SUSPENDIDA' || !minimized || user?.rol === 'SUPER_ADMIN') {
    return null;
  }

  const isGrace = alertMode === 'GRACIA';
  const label = isGrace
    ? `Gracia · ${diasGraciaRestantes}d`
    : `Prueba · ${diasRestantes}d`;

  const handleRestore = () => {
    if (!minimizeKey) return;
    writeSessionFlag(minimizeKey, false);
    setMinimized(false);
    window.dispatchEvent(new CustomEvent(SUBSCRIPTION_BANNER_CHANGED_EVENT));
  };

  return (
    <button
      type="button"
      onClick={handleRestore}
      title="Ver aviso de suscripción"
      className="inline-flex items-center gap-1 rounded-full border border-amber-300 bg-amber-100 px-2.5 py-0.5 text-xs font-bold text-amber-900 hover:bg-amber-200/80"
    >
      {isGrace ? (
        <AlertTriangle className="h-3 w-3 shrink-0 text-amber-700" />
      ) : (
        <Clock className="h-3 w-3 shrink-0 text-amber-700" />
      )}
      <span>{label}</span>
    </button>
  );
}
