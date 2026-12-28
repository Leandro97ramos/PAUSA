import { useQuery } from '@tanstack/react-query';
import { posService } from '../../pos/services/posService';
import type { SalesHistoryFilterParams } from '../../pos/types/pos.types';
import { shiftsService } from '../../shifts/services/shiftsService';
import type { BusinessDaysFilterParams } from '../../shifts/types/shifts.types';
import { treasuryService } from '../../treasury/services/treasuryService';
import type { CashMovementsFilterParams } from '../../treasury/types/treasury.types';

export function useHistorySalesQuery(params: SalesHistoryFilterParams, enabled = true) {
  return useQuery({
    queryKey: ['sales', 'history', params],
    queryFn: () => posService.listSales(params),
    enabled,
  });
}

export function useHistoryMovementsQuery(params: CashMovementsFilterParams, enabled = true) {
  return useQuery({
    queryKey: ['treasury', 'movements-history', params],
    queryFn: () => treasuryService.listMovements(params),
    enabled,
  });
}

export function useHistoryBusinessDaysQuery(params: BusinessDaysFilterParams, enabled = true) {
  return useQuery({
    queryKey: ['shifts', 'business-days', 'history', params],
    queryFn: () => shiftsService.listBusinessDays(params),
    enabled,
  });
}

export function useHistoryEmployeesQuery() {
  return useQuery({
    queryKey: ['shifts', 'employees'],
    queryFn: shiftsService.listEmployees,
  });
}
