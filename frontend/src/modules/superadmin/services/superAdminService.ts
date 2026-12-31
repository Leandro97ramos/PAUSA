import { apiGet, apiPatch, apiPost } from '../../../shared/services/apiClient';
import type {
  ChangeStatusRequest,
  KioskSubscriptionItem,
  ListKiosksParams,
  PagedKiosksResponse,
  RenewSubscriptionRequest,
  SubscriptionHistoryEntry,
  UpdatePlanRequest,
} from '../types/superAdmin.types';

export const superAdminService = {
  listKiosks: (params: ListKiosksParams = {}) => {
    const qs = new URLSearchParams();
    if (params.estado) qs.set('estado', params.estado);
    if (params.venceEnDias !== undefined) qs.set('venceEnDias', String(params.venceEnDias));
    if (params.q && params.q.trim()) qs.set('q', params.q.trim());
    qs.set('page', String(params.page ?? 0));
    qs.set('size', String(params.size ?? 20));
    return apiGet<PagedKiosksResponse>(`/api/v1/super-admin/kioscos?${qs.toString()}`);
  },

  renew: (companyId: number, payload: RenewSubscriptionRequest) =>
    apiPost<KioskSubscriptionItem>(`/api/v1/super-admin/kioscos/${companyId}/renovar`, payload),

  updatePlan: (companyId: number, payload: UpdatePlanRequest) =>
    apiPatch<KioskSubscriptionItem>(`/api/v1/super-admin/kioscos/${companyId}/plan`, payload),

  changeStatus: (companyId: number, payload: ChangeStatusRequest) =>
    apiPost<KioskSubscriptionItem>(`/api/v1/super-admin/kioscos/${companyId}/estado`, payload),

  getHistory: (companyId: number) =>
    apiGet<SubscriptionHistoryEntry[]>(`/api/v1/super-admin/kioscos/${companyId}/historial`),
};
