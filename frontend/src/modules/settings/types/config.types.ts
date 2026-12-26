export interface ConfigItem {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string | null;
  parentId: number | null;
  systemParameter: boolean;
  companyId?: number | null;
  atributos: Record<string, unknown> | null;
  visible: boolean;
}

export interface CatalogueResponse {
  tipo: string;
  items: ConfigItem[];
}

export interface ConfigType {
  id: number;
  nombre: string;
  esCatalogo: boolean;
}

export interface ConfigHeader {
  id: number;
  codigo: string;
  nombre: string;
  tipoId: number;
  tipoNombre: string | null;
  esCatalogo: boolean;
}

export interface CreateConfigHeaderPayload {
  tipoId: number;
  nombre: string;
  codigo?: string;
}

export interface CreateConfigItemPayload {
  nombre: string;
  codigo?: string;
  descripcion?: string;
  parentId?: number | null;
  atributos?: Record<string, unknown> | null;
}

export interface UpdateConfigItemPayload {
  nombre: string;
  descripcion?: string;
  parentId?: number | null;
  atributos?: Record<string, unknown> | null;
}
