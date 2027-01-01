import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertTriangle, Clock, ShieldAlert, X } from 'lucide-react';
import { useAuth } from '../../../app/AuthContext';
import { useSubscription } from '../../hooks/useSubscription';
import {
  getModalDismissedKey,
  MODAL_CLOSED_EVENT,
  readSessionFlag,
  writeSessionFlag,
} from '../../services/subscriptionApi';

export function SubscriptionStatusModal() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const { subscription, alertMode, diasRestantes, diasGraciaRestantes } = useSubscription();
  const [isOpen, setIsOpen] = useState(false);

  const dismissKey =
    subscription && alertMode
      ? getModalDismissedKey(subscription.company_id, alertMode)
      : null;

  useEffect(() => {
    if (!subscription || !alertMode || !dismissKey || user?.rol === 'SUPER_ADMIN') {
      setIsOpen(false);
      return;
    }
    const alreadyDismissed = readSessionFlag(dismissKey);
    setIsOpen(!alreadyDismissed);
  }, [subscription, alertMode, dismissKey, user?.rol]);

  const handleClose = useCallback(() => {
    if (dismissKey) {
      writeSessionFlag(dismissKey, true);
    }
    setIsOpen(false);
    window.dispatchEvent(new CustomEvent(MODAL_CLOSED_EVENT));
  }, [dismissKey]);

  const handleGoToPlan = useCallback(() => {
    if (dismissKey) {
      writeSessionFlag(dismissKey, true);
    }
    setIsOpen(false);
    navigate('/settings?tab=MI_PLAN');
  }, [dismissKey, navigate]);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        handleClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, handleClose]);

  if (!isOpen || !subscription || !alertMode || user?.rol === 'SUPER_ADMIN') {
    return null;
  }

  const isSuspended = alertMode === 'SUSPENDIDA';
  const isGrace = alertMode === 'GRACIA';

  const config = isSuspended
    ? {
        icon: <ShieldAlert className="h-6 w-6 text-rose-600" />,
        iconBg: 'bg-rose-100',
        border: 'border-rose-200',
        title: 'Tu suscripción está vencida',
        subtitle: `${subscription.plan.nombre} · Modo solo lectura activo`,
        description:
          'No podés registrar ventas ni modificar productos, clientes o caja hasta regularizar el pago. Podés seguir consultando normalmente tu historial, reportes y datos guardados sin perder información.',
        ctaClass: 'bg-rose-600 hover:bg-rose-700 text-white',
        ctaLabel: 'Ir a Mi Plan / Renovar',
      }
    : isGrace
      ? {
          icon: <AlertTriangle className="h-6 w-6 text-amber-600" />,
          iconBg: 'bg-amber-100',
          border: 'border-amber-200',
          title: 'Suscripción vencida — Período de gracia',
          subtitle:
            diasGraciaRestantes === 1
              ? 'Te queda 1 día de gracia antes del modo solo lectura'
              : `Te quedan ${diasGraciaRestantes} días de gracia antes del modo solo lectura`,
          description:
            'El sistema sigue operando con normalidad durante el período de gracia. Regularizá tu plan desde "Mi Plan" para evitar interrupciones en el punto de venta.',
          ctaClass: 'bg-amber-600 hover:bg-amber-700 text-white',
          ctaLabel: 'Ver Mi Plan',
        }
      : {
          icon: <Clock className="h-6 w-6 text-amber-600" />,
          iconBg: 'bg-amber-100',
          border: 'border-amber-200',
          title: 'Tu período de prueba está por finalizar',
          subtitle:
            diasRestantes === 0
              ? 'Tu prueba vence hoy'
              : diasRestantes === 1
                ? 'Te queda 1 día de prueba'
                : `Te quedan ${diasRestantes} días de prueba`,
          description:
            'Elegí un plan antes de que finalice la prueba para continuar operando sin pasar a modo solo lectura.',
          ctaClass: 'bg-emerald-600 hover:bg-emerald-700 text-white',
          ctaLabel: 'Ver Mi Plan',
        };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4 backdrop-blur-[1px]"
      onClick={handleClose}
      role="dialog"
      aria-modal="true"
      aria-labelledby="subscription-status-modal-title"
    >
      <div
        className={`w-full max-w-md rounded-2xl border ${config.border} bg-white shadow-2xl`}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-3 px-5 pt-5">
          <div className="flex items-center gap-3">
            <span className={`inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-xl ${config.iconBg}`}>
              {config.icon}
            </span>
            <div>
              <h2
                id="subscription-status-modal-title"
                className="text-base font-bold text-slate-900"
              >
                {config.title}
              </h2>
              <p className="text-xs font-semibold text-slate-600">{config.subtitle}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={handleClose}
            aria-label="Cerrar aviso"
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <p className="px-5 py-4 text-sm leading-relaxed text-slate-600">{config.description}</p>

        <div className="flex flex-wrap items-center justify-end gap-2 border-t border-slate-100 bg-slate-50/70 px-5 py-3.5 rounded-b-2xl">
          <button
            type="button"
            onClick={handleClose}
            className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100"
          >
            Entendido
          </button>
          <button
            type="button"
            onClick={handleGoToPlan}
            className={`rounded-lg px-4 py-2 text-sm font-semibold transition-colors ${config.ctaClass}`}
          >
            {config.ctaLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
