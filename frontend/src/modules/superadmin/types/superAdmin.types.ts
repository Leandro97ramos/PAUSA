export type SubscriptionStatus = 'TRIAL' | 'ACTIVA' | 'GRACIA' | 'SUSPENDIDA';

export interface SuperAdminKpis {
  total_kioscos: number;
  activos: number;
  en_trial: number;
  en_gracia: number;
  por_vencer_7d: number;
  suspendidos: number;
}

export interface PlanOption {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string | null;
  features: Record<string, boolean | number>;
}

export interface KioskSubscriptionItem {
  company_id: number;
  company_nombre: string;
  cuit: string | null;
  direccion: string | null;
  telefono: string | null;
  admin_email: string | null;
  admin_username: string | null;
  empleados_activos: number;
  suscripcion_id: number;
  plan_codigo: string;
  plan_nombre: string;
  estado_persistido: SubscriptionStatus;
  estado_efectivo: SubscriptionStatus;
  fecha_inicio: string;
  fecha_vencimiento: string;
  dias_gracia: number;
  dias_restantes: number;
  dias_gracia_restantes: number;
  solo_lectura: boolean;
  overrides_features: Record<string, boolean | number>;
  features_efectivas: Record<string, boolean | number>;
}

export interface PagedKiosksResponse {
  items: KioskSubscriptionItem[];
  page: number;
  size: number;
  total_elements: number;
  total_pages: number;
  kpis: SuperAdminKpis;
  planes_disponibles: PlanOption[];
}

export interface SubscriptionHistoryEntry {
  id: number;
  suscripcion_id: number;
  company_id: number;
  tipo_evento: string;
  plan_anterior_codigo: string | null;
  plan_nuevo_codigo: string | null;
  dias_agregados: number | null;
  referencia_pago: string | null;
  motivo: string | null;
  actor_user_id: number | null;
  actor_nombre: string | null;
  created_at: string;
}

export interface ListKiosksParams {
  estado?: string;
  venceEnDias?: number;
  q?: string;
  page?: number;
  size?: number;
}

export interface RenewSubscriptionRequest {
  dias: number;
  referencia_pago?: string;
  motivo?: string;
}

export interface UpdatePlanRequest {
  plan_codigo?: string;
  overrides_features?: Record<string, boolean | number>;
  motivo?: string;
}

export interface ChangeStatusRequest {
  estado: SubscriptionStatus;
  motivo: string;
}
