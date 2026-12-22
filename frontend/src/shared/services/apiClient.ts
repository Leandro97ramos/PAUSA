const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';
export const AUTH_TOKEN_STORAGE_KEY = 'pausa_jwt_token';

export class ApiClientError extends Error {
  readonly status: number;
  readonly code: string;
  readonly details: string[];

  constructor(status: number, code: string, message: string, details: string[] = []) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

async function request<T>(path: string, init?: RequestInit, skipJsonContentType = false): Promise<T> {
  const token = window.localStorage.getItem(AUTH_TOKEN_STORAGE_KEY);
  const authHeaders: Record<string, string> = token
    ? { Authorization: `Bearer ${token}` }
    : {};

  const baseHeaders: Record<string, string> = skipJsonContentType
    ? { ...authHeaders }
    : { 'Content-Type': 'application/json', ...authHeaders };

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers: {
      ...baseHeaders,
      ...(init?.headers ?? {}),
    },
  });

  if (!response.ok) {
    let message = `Error HTTP ${response.status}: ${response.statusText}`;
    let code = `HTTP_${response.status}`;
    let details: string[] = [];

    try {
      const errBody = (await response.json()) as {
        code?: string;
        message?: string;
        details?: string[];
      };
      if (errBody.code) code = errBody.code;
      if (errBody.details) details = errBody.details;
      if (errBody.message) {
        message = errBody.details?.length
          ? `${errBody.message} (${errBody.details.join(', ')})`
          : errBody.message;
      }
    } catch {
      // keep default HTTP message
    }

    if (
      response.status === 401 &&
      !path.startsWith('/api/v1/auth/login') &&
      !path.startsWith('/api/v1/auth/cambio-rapido')
    ) {
      window.dispatchEvent(new CustomEvent('pausa:unauthorized'));
    }

    throw new ApiClientError(response.status, code, message, details);
  }

  return response.json() as Promise<T>;
}

export function apiGet<T>(path: string): Promise<T> {
  return request<T>(path, { method: 'GET' });
}

export function apiPost<T>(path: string, body: unknown): Promise<T> {
  return request<T>(path, { method: 'POST', body: JSON.stringify(body) });
}

export function apiPut<T>(path: string, body: unknown): Promise<T> {
  return request<T>(path, { method: 'PUT', body: JSON.stringify(body) });
}

export function apiPatch<T>(path: string, body?: unknown): Promise<T> {
  return request<T>(path, {
    method: 'PATCH',
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
}

export function apiPostFormData<T>(path: string, formData: FormData): Promise<T> {
  return request<T>(path, { method: 'POST', body: formData }, true);
}
