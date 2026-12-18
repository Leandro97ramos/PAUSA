import { useQuery } from '@tanstack/react-query';
import { apiGet } from '../services/apiClient';

export interface HealthResponse {
  status: string;
  service: string;
  version: string;
  timestamp: string;
}

export function useHealthCheck() {
  return useQuery({
    queryKey: ['health'],
    queryFn: () => apiGet<HealthResponse>('/api/v1/health'),
    retry: 1,
    refetchInterval: 30_000,
  });
}
