import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { shiftsService } from '../services/shiftsService';
import type { CloseShiftPayload, OpenShiftPayload } from '../types/shifts.types';

export function useCurrentShiftQuery(enabled = true) {
  return useQuery({
    queryKey: ['shifts', 'current'],
    queryFn: shiftsService.getCurrent,
    enabled,
    refetchInterval: 60_000,
  });
}

export function useShiftHistory(page: number, size = 15) {
  return useQuery({
    queryKey: ['shifts', 'history', page, size],
    queryFn: () => shiftsService.getHistory(page, size),
  });
}

export function useShiftMutations() {
  const queryClient = useQueryClient();

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['shifts'] });
    void queryClient.invalidateQueries({ queryKey: ['treasury'] });
  };

  const openShift = useMutation({
    mutationFn: (payload: OpenShiftPayload) => shiftsService.openShift(payload),
    onSuccess: invalidateAll,
  });

  const closeShift = useMutation({
    mutationFn: (payload: CloseShiftPayload) => shiftsService.closeShift(payload),
    onSuccess: invalidateAll,
  });

  return { openShift, closeShift };
}
