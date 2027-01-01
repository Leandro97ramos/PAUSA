import { apiGet } from './apiClient';

export type SubscriptionEstado = 'TRIAL' | 'ACTIVA' | 'GRACIA' | 'SUSPENDIDA';

export type SubscriptionFeatureKey =
  | 'catalogo_maestro'
  | 'reportes_bi'
  | 'caja_fuerte_sheets'
  | 'ticket_termico'
  | 'tienda_online';

export interface SubscriptionFeatureMeta {
  key: SubscriptionFeatureKey;
  label: string;
  description: string;
  requiredPlanCode: 'BASE' | 'PRO' | 'ONLINE';
  requiredPlanName: string;
  includedInPlans: ReadonlyArray<'TRIAL' | 'BASE' | 'PRO' | 'ONLINE'>;
}

export const SUBSCRIPTION_FEATURES_CATALOG: ReadonlyArray<SubscriptionFeatureMeta> = [
  {
    key: 'catalogo_maestro',
    label: 'Catálogo Maestro',
    description: 'Catálogo compartido de productos, códigos de barras y sincronización entre sucursales.',
    requiredPlanCode: 'PRO',
    requiredPlanName: 'PAUSA Pro',
    includedInPlans: ['TRIAL', 'PRO', 'ONLINE'],
  },
  {
    key: 'reportes_bi',
    label: 'Reportes BI y Estadísticas',
    description: 'Tablero de rentabilidad real, valorización de stock, ranking de productos y medios de pago.',
    requiredPlanCode: 'PRO',
    requiredPlanName: 'PAUSA Pro',
    includedInPlans: ['TRIAL', 'PRO', 'ONLINE'],
  },
  {
    key: 'caja_fuerte_sheets',
    label: 'Caja Fuerte + Google Sheets',
    description: 'Sincronización automática y manual de retiros a Caja Fuerte con tu planilla de Google Sheets.',
    requiredPlanCode: 'PRO',
    requiredPlanName: 'PAUSA Pro',
    includedInPlans: ['TRIAL', 'PRO', 'ONLINE'],
  },
  {
    key: 'ticket_termico',
    label: 'Ticket Térmico',
    description: 'Emisión e impresión de comprobantes y tickets de mostrador en impresoras térmicas.',
    requiredPlanCode: 'BASE',
    requiredPlanName: 'PAUSA Base',
    includedInPlans: ['TRIAL', 'BASE', 'PRO', 'ONLINE'],
  },
  {
    key: 'tienda_online',
    label: 'Tienda Online',
    description: 'Catálogo web omnicanal para recibir pedidos en línea sincronizados con tu inventario.',
    requiredPlanCode: 'ONLINE',
    requiredPlanName: 'PAUSA Online',
    includedInPlans: ['ONLINE'],
  },
];

export const SUBSCRIPTION_FEATURES_MAP: Record<SubscriptionFeatureKey, SubscriptionFeatureMeta> =
  SUBSCRIPTION_FEATURES_CATALOG.reduce(
    (acc, item) => {
      acc[item.key] = item;
      return acc;
    },
    {} as Record<SubscriptionFeatureKey, SubscriptionFeatureMeta>
  );

export function getDisabledFeatureReason(
  featureKey: SubscriptionFeatureKey,
  planCodigo: string | null | undefined,
  planNombre: string | null | undefined
): string {
  const meta = SUBSCRIPTION_FEATURES_MAP[featureKey];
  const normalizedPlan = planCodigo?.toUpperCase() as
    | 'TRIAL'
    | 'BASE'
    | 'PRO'
    | 'ONLINE'
    | undefined;
  const planLabel = planNombre ?? planCodigo ?? 'tu plan actual';

  if (normalizedPlan && meta.includedInPlans.includes(normalizedPlan)) {
    return `Deshabilitado manualmente en tu suscripción actual (${planLabel}).`;
  }
  return `No incluido en ${planLabel}. Disponible en ${meta.requiredPlanName}.`;
}

export interface CurrentSubscription {
  company_id: number;
  plan: {
    codigo: string;
    nombre: string;
  };
  estado: SubscriptionEstado;
  fecha_inicio: string;
  fecha_vencimiento: string;
  dias_restantes: number;
  dias_gracia_restantes: number;
  solo_lectura: boolean;
  features: Record<string, boolean | number>;
}

export const SUBSCRIPTION_SESSION_PREFIX = 'pausa.subscription.';
export const SUBSCRIPTION_BANNER_CHANGED_EVENT = 'pausa:subscription-banner-changed';
export const MODAL_CLOSED_EVENT = 'pausa:modal-closed';

export type SubscriptionAlertMode = 'SUSPENDIDA' | 'GRACIA' | 'TRIAL';

export function resolveSubscriptionAlertMode(
  sub: CurrentSubscription | null | undefined
): SubscriptionAlertMode | null {
  if (!sub) return null;
  if (sub.solo_lectura || sub.estado === 'SUSPENDIDA') return 'SUSPENDIDA';
  if (sub.estado === 'GRACIA') return 'GRACIA';
  if (sub.estado === 'TRIAL' && sub.dias_restantes <= 5) return 'TRIAL';
  return null;
}

export function getModalDismissedKey(companyId: number, mode: SubscriptionAlertMode): string {
  return `${SUBSCRIPTION_SESSION_PREFIX}modalDismissed:${companyId}:${mode}`;
}

export function getBannerMinimizedKey(companyId: number, mode: SubscriptionAlertMode): string {
  return `${SUBSCRIPTION_SESSION_PREFIX}bannerMinimized:${companyId}:${mode}`;
}

export function readSessionFlag(key: string): boolean {
  try {
    return window.sessionStorage.getItem(key) === 'true';
  } catch {
    return false;
  }
}

export function writeSessionFlag(key: string, value: boolean): void {
  try {
    if (value) {
      window.sessionStorage.setItem(key, 'true');
    } else {
      window.sessionStorage.removeItem(key);
    }
  } catch {
    // Ignorar errores de almacenamiento (ej. modo privado)
  }
}

export function clearSubscriptionSessionStorage(): void {
  try {
    const keysToRemove: string[] = [];
    for (let i = 0; i < window.sessionStorage.length; i++) {
      const key = window.sessionStorage.key(i);
      if (key && key.startsWith(SUBSCRIPTION_SESSION_PREFIX)) {
        keysToRemove.push(key);
      }
    }
    keysToRemove.forEach((k) => window.sessionStorage.removeItem(k));
  } catch {
    // Ignorar errores de almacenamiento
  }
}

export const subscriptionApi = {
  getCurrent: () => apiGet<CurrentSubscription>('/api/v1/suscripcion/actual'),
};
