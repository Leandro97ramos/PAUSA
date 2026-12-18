import { apiGet, apiPost, apiPut } from '../../../shared/services/apiClient';
import type {
  CatalogueResponse,
  ConfigDetailItem,
  ConfigHeaderItem,
  CreateConfigDetailPayload,
  UpdateConfigDetailPayload,
} from '../types/settings.types';

export const settingsService = {
  listHeaders: () => apiGet<ConfigHeaderItem[]>('/api/v1/configuraciones/cabeceras'),

  getCatalogue: (headerCode: string, includeHidden = false) =>
    apiGet<CatalogueResponse>(
      `/api/v1/configuraciones/catalogo/${encodeURIComponent(headerCode)}?includeHidden=${includeHidden}`
    ),

  createDetail: (payload: CreateConfigDetailPayload) =>
    apiPost<ConfigDetailItem>('/api/v1/configuraciones/detalles', payload),

  updateDetail: (id: number, payload: UpdateConfigDetailPayload) =>
    apiPut<ConfigDetailItem>(`/api/v1/configuraciones/detalles/${id}`, payload),
};
