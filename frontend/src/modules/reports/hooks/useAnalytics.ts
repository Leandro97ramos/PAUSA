import { useQuery } from '@tanstack/react-query';
import { authService } from '../../../shared/services/authService';
import { reportsService } from '../services/reportsService';
import type { ReportsFilterParams } from '../types/reports.types';

export function useSalesSummaryQuery(params: ReportsFilterParams, enabled = true) {
  return useQuery({
    queryKey: ['reports', 'summary', params],
    queryFn: () => reportsService.getSalesSummary(params),
    enabled,
  });
}

export function useStockValuationQuery(enabled = true) {
  return useQuery({
    queryKey: ['reports', 'stock-valuation'],
    queryFn: reportsService.getStockValuation,
    enabled,
  });
}

export function useTopProductsQuery(params: ReportsFilterParams, enabled = true) {
  return useQuery({
    queryKey: ['reports', 'top-products', params],
    queryFn: () => reportsService.getTopProducts(params),
    enabled,
  });
}

export function useOperatorsForReportsQuery(enabled = true) {
  return useQuery({
    queryKey: ['auth', 'operators'],
    queryFn: authService.listOperators,
    enabled,
    staleTime: 2 * 60_000,
  });
}
