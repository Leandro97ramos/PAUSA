export interface ConfigHeaderItem {
  id: number;
  codigo: string;
  nombre: string;
}

export interface ConfigDetailItem {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string | null;
  parentId: number | null;
  systemParameter: boolean;
  companyId: number | null;
  atributos: Record<string, unknown>;
  visible: boolean;
}

export interface CatalogueResponse {
  tipo: string;
  items: ConfigDetailItem[];
}

export interface CreateConfigDetailPayload {
  headerCode: string;
  global: boolean;
  nombre: string;
  codigo: string;
  descripcion?: string;
  atributos?: Record<string, unknown>;
}

export interface UpdateConfigDetailPayload {
  nombre?: string;
  codigo?: string;
  descripcion?: string;
  atributos?: Record<string, unknown>;
  visible?: boolean;
}
