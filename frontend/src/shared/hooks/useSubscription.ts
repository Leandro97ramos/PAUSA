import { useCallback } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useAuth } from '../../app/AuthContext';
import {
  resolveSubscriptionAlertMode,
  subscriptionApi,
} from '../services/subscriptionApi';

export function useSubscription() {
  const { isAuthenticated, user } = useAuth();
  const enabled = isAuthenticated && user?.rol !== 'SUPER_ADMIN';

  const query = useQuery({
    queryKey: ['subscription', 'actual', user?.company_id],
    queryFn: subscriptionApi.getCurrent,
    enabled,
    staleTime: 5 * 60 * 1000,
    retry: 1,
  });

  const subscription = enabled ? (query.data ?? null) : null;
  const estado = subscription?.estado ?? null;
  const diasRestantes = subscription?.dias_restantes ?? 0;
  const diasGraciaRestantes = subscription?.dias_gracia_restantes ?? 0;
  const isReadOnly = Boolean(subscription?.solo_lectura || estado === 'SUSPENDIDA');
  const isTrialEndingSoon = estado === 'TRIAL' && diasRestantes <= 5;
  const alertMode = user?.rol === 'SUPER_ADMIN' ? null : resolveSubscriptionAlertMode(subscription);

  const hasFeature = useCallback(
    (key: string): boolean => {
      if (user?.rol === 'SUPER_ADMIN') return true;
      const val = subscription?.features?.[key];
      return val === true;
    },
    [subscription?.features, user?.rol]
  );

  const getLimit = useCallback(
    (key: string): number | null => {
      const val = subscription?.features?.[key];
      return typeof val === 'number' ? val : null;
    },
    [subscription?.features]
  );

  return {
    subscription,
    estado,
    diasRestantes,
    diasGraciaRestantes,
    isReadOnly,
    isTrialEndingSoon,
    alertMode,
    hasFeature,
    getLimit,
    isLoading: enabled ? query.isLoading : false,
    isError: enabled ? query.isError : false,
    refetch: query.refetch,
  };
}
