export interface ConfigItem {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string | null;
  parentId: number | null;
  systemParameter: boolean;
  atributos: Record<string, unknown> | null;
  visible: boolean;
}

export interface CatalogueResponse {
  tipo: string;
  items: ConfigItem[];
}

export interface ConfigHeader {
  id: number;
  tipo: string;
  nombre: string;
  codigo: string;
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
