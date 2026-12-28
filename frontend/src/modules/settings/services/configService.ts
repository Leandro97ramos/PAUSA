import { apiGet, apiPost, apiPut } from '../../../shared/services/apiClient';
import type {
  CatalogueResponse,
  ConfigHeader,
  ConfigItem,
  ConfigType,
  CreateConfigHeaderPayload,
  CreateConfigItemPayload,
  UpdateConfigItemPayload,
} from '../types/config.types';

function toSlugCode(name: string): string {
  return name
    .trim()
    .toUpperCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^A-Z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 50);
}

export const configService = {
  getTypes: () => apiGet<ConfigType[]>('/api/v1/configuraciones/tipos'),

  getHeaders: () => apiGet<ConfigHeader[]>('/api/v1/configuraciones/cabeceras'),

  createHeader: (payload: CreateConfigHeaderPayload) =>
    apiPost<ConfigHeader>('/api/v1/configuraciones/cabeceras', {
      tipoId: payload.tipoId,
      nombre: payload.nombre.trim(),
      codigo: payload.codigo?.trim() || toSlugCode(payload.nombre),
    }),

  getCatalogue: (headerCode: string, includeHidden = false) =>
    apiGet<CatalogueResponse>(
      `/api/v1/configuraciones/catalogo/${encodeURIComponent(headerCode)}?includeHidden=${includeHidden}`
    ),

  getSystemParameters: async () => {
    const res = await apiGet<CatalogueResponse>(
      '/api/v1/configuraciones/catalogo/PARAMETROS_SISTEMA?includeHidden=true'
    );
    return res.items;
  },

  createItem: (headerCode: string, payload: CreateConfigItemPayload) =>
    apiPost<ConfigItem>('/api/v1/configuraciones/detalles', {
      headerCode,
      global: false,
      nombre: payload.nombre,
      codigo: payload.codigo?.trim() || toSlugCode(payload.nombre),
      descripcion: payload.descripcion,
      parentId: payload.parentId,
      atributos: payload.atributos ?? {},
    }),

  updateItem: (id: number, payload: UpdateConfigItemPayload) =>
    apiPut<ConfigItem>(`/api/v1/configuraciones/detalles/${id}`, payload),

  setVisibility: (id: number, visible: boolean) =>
    apiPut<ConfigItem>(`/api/v1/configuraciones/detalles/${id}`, { visible }),
};
