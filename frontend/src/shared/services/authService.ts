import { apiGet, apiPost } from './apiClient';

export interface AuthUser {
  id: number;
  company_id: number;
  username: string;
  nombre: string;
  rol: 'ADMIN' | 'CAJERO' | 'SUPER_ADMIN' | string;
}

export interface AuthTokenResponse {
  token: string;
  user: AuthUser;
}

export interface OperatorItem {
  id: number;
  username: string;
  nombre: string;
  rol: string;
  tiene_pin_configurado: boolean;
}

export const authService = {
  login: (username: string, password: string) =>
    apiPost<AuthTokenResponse>('/api/v1/auth/login', { username, password }),

  me: () => apiGet<AuthUser>('/api/v1/auth/me'),

  listOperators: () => apiGet<OperatorItem[]>('/api/v1/auth/operadores'),
};
